package com.music.bitchord.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

object LyricsRepository {

    data class Result(val source: LyricsSource, val lines: List<LyricLine>)

    private const val GITHUB_TTML_BASE =
        "https://raw.githubusercontent.com/cocogogoinwza/my-atmos-lyrics/main"

    /** Scope แยกสำหรับให้ซอร์สที่เหลือค้นหาต่อในพื้นหลังจนครบโดยไม่หน่วงหน้าจอ */
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeSweepJob = AtomicReference<Job?>(null)

    private val ATMOS_TAG = Regex("""\s*[(\[](?:(?:dolby\s*)?atmos|spatial\s*audio|apple\s*digital\s*master)[)\]]""", RegexOption.IGNORE_CASE)

    private fun String.cleanAlbumForSearch(): String? =
        replace(ATMOS_TAG, "").trim().takeIf { it.isNotEmpty() }

    suspend fun lyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        sources: Set<LyricsSource> = LyricsSource.entries.toSet(),
        order: List<LyricsSource> = LyricsSource.entries,
        prioritizeSyllableSync: Boolean = false,
        isrc: String? = null,
        isDolbyAtmos: Boolean = false,
        qualityTier: String = "STANDARD",
        onSourceStarted: ((LyricsSource) -> Unit)? = null,
        onSourceResult: ((LyricsSource, Result?) -> Unit)? = null,
        onSourceCancelled: ((LyricsSource) -> Unit)? = null,
        cancelPreviousSweep: Boolean = true,
    ): Result? {
        if (cancelPreviousSweep) activeSweepJob.getAndSet(null)?.cancel()

        val sequence = (order + LyricsSource.offered)
            .distinct()
            .filter { it in sources && !it.hidden }

        val searchTitle = title.forLyricsSearch()
        val searchArtist = artist.artistForLyricsSearch()
        val searchAlbum = album?.cleanAlbumForSearch()

        val cacheKey = "$videoId:$qualityTier:$isDolbyAtmos"
        val known = isrc?.takeIf { it.isNotBlank() } ?: isrcs[cacheKey]

        val hit = if (known == null) {
            identify(cacheKey, searchTitle, searchArtist, durationMs, searchAlbum, sequence, isDolbyAtmos)
        } else {
            null
        }
        val recording = known ?: hit?.isrc?.takeIf { it.isNotBlank() }

        // ด่านแรกสุด: เช็กคลังส่วนตัวบน GitHub ก่อนถ้ามี ISRC
        if (!recording.isNullOrBlank()) {
            val targetSource = sequence.firstOrNull {
                it == LyricsSource.BINI_LYRICS || it == LyricsSource.LRC_RED
            } ?: sequence.firstOrNull()

            if (targetSource != null) {
                onSourceStarted?.invoke(targetSource)
                val githubLines = fetchFromPersonalGitHub(recording, isDolbyAtmos)
                if (!githubLines.isNullOrEmpty()) {
                    val found = result(targetSource, githubLines)
                    onSourceResult?.invoke(targetSource, found)
                    return found
                }
            }
        }

        val sweepJob = SupervisorJob()
        val sweepScope = CoroutineScope(sweepJob + Dispatchers.IO)
        if (cancelPreviousSweep) activeSweepJob.set(sweepJob)

        val documents = SharedDocuments(sweepScope)

        val racing: List<Pair<LyricsSource, Deferred<Result?>>> = sequence.map { source ->
            val startMode = if (source == LyricsSource.GENIUS) CoroutineStart.LAZY else CoroutineStart.DEFAULT
            source to sweepScope.async(start = startMode) {
                onSourceStarted?.invoke(source)
                try {
                    val found = fetch(
                        source,
                        videoId,
                        cacheKey,
                        searchTitle,
                        searchArtist,
                        durationMs,
                        searchAlbum,
                        recording,
                        hit,
                        isDolbyAtmos,
                        documents::get,
                    )?.let { result(source, it) }
                    onSourceResult?.invoke(source, found)
                    found
                } catch (cancelled: CancellationException) {
                    onSourceCancelled?.invoke(source)
                    throw cancelled
                } catch (_: Exception) {
                    onSourceResult?.invoke(source, null)
                    null
                }
            }
        }

        backgroundScope.launch(sweepJob) {
            racing
                .filter { it.first != LyricsSource.GENIUS }
                .forEach { (_, job) ->
                    runCatching { job.await() }
                }
        }

        return pick(racing.map { (source, job) -> source to suspend { job.await() } }, prioritizeSyllableSync)
    }

    private suspend fun fetchFromPersonalGitHub(
        isrc: String,
        isDolbyAtmos: Boolean,
    ): List<LyricLine>? {
        val cleanIsrc = isrc.trim().uppercase()
        if (cleanIsrc.isEmpty()) return null

        val candidates = if (isDolbyAtmos) {
            listOf(
                "$GITHUB_TTML_BASE/${cleanIsrc}_atmos.ttml",
                "$GITHUB_TTML_BASE/$cleanIsrc.ttml",
            )
        } else {
            listOf(
                "$GITHUB_TTML_BASE/$cleanIsrc.ttml",
                "$GITHUB_TTML_BASE/${cleanIsrc}_atmos.ttml",
            )
        }

        for (url in candidates) {
            val rawTtml = runCatching { lyricsGet(url) }.getOrNull() ?: continue
            if (rawTtml.isBlank()) continue
            val parsed = TtmlLyrics.parse(rawTtml, applySpatialOffset = isDolbyAtmos)
            if (parsed.isNotEmpty()) return parsed
        }
        return null
    }

    internal suspend fun pick(
        racing: List<Pair<LyricsSource, suspend () -> Result?>>,
        prioritizeSyllableSync: Boolean,
    ): Result? {
        var lineSynced: Result? = null
        var plain: Result? = null
        for ((source, await) in racing) {
            if ((lineSynced ?: plain) != null && source == LyricsSource.GENIUS) continue

            val found = runCatching { await() }.getOrNull() ?: continue
            if (found.lines.any { it.isWordSynced }) return found
            if (found.lines.any { it.timeMs > 0 }) {
                if (!prioritizeSyllableSync) return found
                if (lineSynced == null) lineSynced = found
            } else if (plain == null) {
                plain = found
            }
        }
        return lineSynced ?: plain
    }

    private suspend fun fetch(
        source: LyricsSource,
        videoId: String,
        cacheKey: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        isrc: String?,
        hit: BiniLyrics.Hit?,
        isDolbyAtmos: Boolean,
        get: suspend (String) -> String?,
    ): List<LyricLine>? {
        val found = when (source) {
            LyricsSource.LRC_RED -> LrcRed.lyrics(title, artist, durationMs, isrc, get, isDolbyAtmos)
            LyricsSource.BETTER_LYRICS -> BetterLyrics.lyrics(title, artist, durationMs, album, isDolbyAtmos)
            LyricsSource.BETTER_LYRICS_PORTATO -> BetterLyrics.portato(title, artist, durationMs, album, isDolbyAtmos)
            LyricsSource.LYRICS_PLUS -> LyricsPlus.lyrics(title, artist, durationMs, album, isrc)
            LyricsSource.BINI_LYRICS ->
                (hit?.let { BiniLyrics.lyricsFor(it, get, isDolbyAtmos) }
                    ?: BiniLyrics.lyrics(title, artist, durationMs, album, isrc, get, isDolbyAtmos))
                    ?.also { remember(cacheKey, it.isrc) }
                    ?.lines
            LyricsSource.UNISON -> Unison.lyrics(title, artist, videoId, isrc)
            LyricsSource.SIMP_MUSIC -> SimpMusicLyrics.lyrics(videoId, durationMs)
            LyricsSource.YOUTUBE_TRANSCRIPT -> YouTubeTranscriptLyrics.lyrics(videoId)
            LyricsSource.YOUTUBE_MUSIC -> YouTubeMusicLyrics.lyrics(videoId)
            LyricsSource.LRCLIB -> LrcLib.lyrics(title, artist, durationMs)
            LyricsSource.KUGOU -> KuGou.lyrics(title, artist, durationMs, album)
            LyricsSource.MEGALOBIZ -> Megalobiz.lyrics(title, artist)
            LyricsSource.GENIUS -> Genius.lyrics(title, artist)
        }
        return found?.takeUnless(KuGou::isInstrumentalNotice)
    }

    private fun result(source: LyricsSource, lines: List<LyricLine>) =
        Result(source, lines.withBackgroundVocals())

    private const val IDENTIFY_TIMEOUT_MS = 8_000L

    private suspend fun identify(
        cacheKey: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        sequence: List<LyricsSource>,
        isDolbyAtmos: Boolean,
    ): BiniLyrics.Hit? {
        if (LyricsSource.BINI_LYRICS !in sequence) return null
        val hit = withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) {
            runCatching {
                BiniLyrics.identify(title, artist, durationMs, album, isDolbyAtmos = isDolbyAtmos)
            }.getOrNull()
        }
        if (hit == null) return null
        remember(cacheKey, hit.isrc)
        return hit
    }

    private const val REMEMBERED = 100

    private val isrcs: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(REMEMBERED, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > REMEMBERED
        },
    )

    private fun remember(cacheKey: String, isrc: String?) {
        if (isrc.isNullOrBlank() || cacheKey.isEmpty()) return
        isrcs.put(cacheKey, isrc)
    }

    private class SharedDocuments(private val scope: CoroutineScope) {
        private val inFlight = ConcurrentHashMap<String, Deferred<String?>>()

        suspend fun get(url: String): String? =
            inFlight.computeIfAbsent(url) { scope.async(Dispatchers.IO) { lyricsGet(url) } }.await()

        fun cancel() = inFlight.values.forEach { it.cancel() }
    }
}
