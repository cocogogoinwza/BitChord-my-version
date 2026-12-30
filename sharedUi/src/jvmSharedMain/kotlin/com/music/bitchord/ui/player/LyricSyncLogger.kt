package com.music.bitchord.ui.player

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Temporary diagnostic ring buffer for capturing lyric sync traces directly to
 * Downloads/lyric_sync.txt without adb logcat. All disk I/O runs strictly on
 * [Dispatchers.IO]; callers on the main thread only enqueue formatted strings.
 */
object LyricSyncLogger {
    const val FILE_NAME = "lyric_sync.txt"
    private const val MAX_LINES = 3_000
    private const val FLUSH_INTERVAL_MS = 2_500L

    @Volatile
    var writer: ((String) -> Unit)? = null

    private val queue = ConcurrentLinkedQueue<String>()
    private val queueSize = AtomicInteger(0)
    private val dirty = AtomicBoolean(false)
    private val flushing = AtomicBoolean(false)
    private val tickerStarted = AtomicBoolean(false)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun isEnabled(): Boolean = writer != null

    fun log(message: String) {
        if (writer == null) return
        val line = "${LocalTime.now().format(timeFmt)} $message"
        enqueue(line)
    }

    fun markSession(reason: String, trackKey: String, detail: String? = null) {
        if (writer == null) return
        val extra = detail?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
        val line = "=== $reason ${LocalDateTime.now().format(dateTimeFmt)} track=$trackKey$extra ==="
        enqueue(line)
    }

    private fun enqueue(line: String) {
        queue.add(line)
        var count = queueSize.incrementAndGet()
        while (count > MAX_LINES) {
            if (queue.poll() != null) {
                count = queueSize.decrementAndGet()
            } else {
                break
            }
        }
        dirty.set(true)
        ensureTicker()
    }

    private fun ensureTicker() {
        if (tickerStarted.compareAndSet(false, true)) {
            ioScope.launch {
                while (true) {
                    delay(FLUSH_INTERVAL_MS)
                    if (dirty.get()) {
                        flushInternal()
                    }
                }
            }
        }
    }

    fun flushNow() {
        if (writer == null || !dirty.get()) return
        ioScope.launch { flushInternal() }
    }

    private fun flushInternal() {
        if (!flushing.compareAndSet(false, true)) return
        try {
            if (!dirty.compareAndSet(true, false)) return
            val sb = StringBuilder(queueSize.get().coerceAtLeast(16) * 96)
            for (entry in queue) {
                sb.append(entry).append('\n')
            }
            val text = sb.toString()
            if (text.isNotEmpty()) {
                runCatching { writer?.invoke(text) }
            }
        } finally {
            flushing.set(false)
        }
    }
}
