package com.music.bitchord.playback

import android.os.SystemClock
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.sources.SourceStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Which copy of a track is being served, remembered for as long as the track
 * is being served from it.
 *
 * ExoPlayer opens a source many times over one play: the initial read, a seek
 * past the buffer, a resume, and — the one that matters here — the
 * continuation fetch when playback reaches the end of what the cache holds.
 * Every one of those goes back through the resolving data source, and until
 * this existed, every one of them was free to come back with a *different*
 * answer.
 *
 * That is not a hypothetical. Measured on this device: a track started on
 * YouTube with 57 seconds pre-buffered, played to the end of those 57 seconds,
 * and its continuation fetch resolved — correctly, by its own lights — to a
 * module's 320kbps AAC instead. The player was handed the middle of an MP4
 * where it expected the rest of a WebM, and `MatroskaExtractor` threw
 * `EOFException`:
 *
 * ```
 *   12:09:04  first audio          (YouTube Opus, buffered position 57761)
 *   12:10:12  Source error
 *             Caused by: java.io.EOFException
 *               at MatroskaExtractor.read
 * ```
 *
 * Two sources cannot share one cache entry, and [AudioCache]'s key factory
 * cannot tell them apart: it runs *before* the resolve, off the
 * `bitchord://watch?v=…` URI, and at that point which server will answer is
 * not yet known. So the fix goes the other way round — the entry does not
 * learn who is filling it, the resolver is held to whoever filled it first.
 *
 * [QualityUpgrade] already worked this way for the streams it swaps in, for
 * exactly the same reason, and the reasoning simply hadn't been carried back
 * to the first resolve.
 *
 * ### Why a time limit
 *
 * A module's stream URL is signed and expires — around five hours, on the
 * catalogues in use here. Holding one indefinitely would eventually hand the
 * player a dead URL rather than a wrong one, which is no better. [TTL_MS] is
 * far inside every expiry seen, so a choice is either reused while it is
 * certainly still good or made again from scratch.
 */
object StreamChoice {

    private class Choice(
        val stream: SourceStream,
        val at: Long,
        val expiresAtMs: Long,
        val substituted: Boolean,
    )

    private val chosen = ConcurrentHashMap<String, Choice>()

    /**
     * The stream already serving [videoId], or null if this is the first read
     * for it — or the last one was long enough ago that its URL is no longer
     * worth trusting.
     */
    fun of(videoId: String): SourceStream? {
        val choice = chosen[videoId] ?: return null
        if (SystemClock.elapsedRealtime() >= choice.expiresAtMs) {
            chosen.remove(videoId, choice)
            return null
        }
        return choice.stream
    }

    /**
     * Records [stream] as the one copy of [videoId] this play is reading.
     *
     * @param substituted whether this came from a source standing in for
     *   YouTube rather than from YouTube itself. Only the resolver knows, and
     *   only [refuseSubstitutes] needs it — a substitution that turns out to be
     *   unplayable has somewhere else to fall back to, and a YouTube stream
     *   that fails has not.
     */
    fun remember(
        videoId: String,
        stream: SourceStream,
        substituted: Boolean,
        ttlMs: Long = TTL_MS,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (chosen.size >= MAX_REMEMBERED) {
            chosen.entries.removeIf { now >= it.value.expiresAtMs }
            if (chosen.size >= MAX_REMEMBERED) {
                chosen.minByOrNull { it.value.at }?.let { chosen.remove(it.key) }
            }
        }
        chosen[videoId] = Choice(stream, at = now, expiresAtMs = now + ttlMs, substituted = substituted)
    }

    /**
     * Whether the copy currently serving [videoId] came from a source standing
     * in for YouTube.
     *
     * Read on the recovery path, before [forget], to tell a track that died on
     * a substitution from one that died on YouTube's own stream. The two have
     * opposite right answers: the first should stop substituting, the second
     * has nothing better to try.
     */
    fun isSubstitute(videoId: String): Boolean = chosen[videoId]?.substituted == true

    /** Whether [videoId] has been settled on YouTube's own copy; false when nothing has been chosen. */
    fun isYouTube(videoId: String): Boolean = chosen[videoId]?.substituted == false

    /**
     * Releases [videoId] to be resolved afresh.
     *
     * Called when the bytes behind the choice are gone or were never any good:
     * the queue moved past the track, its cache entry was discarded after a
     * read error, or [QualityUpgrade] replaced the whole stream with a better
     * one.
     */
    fun forget(videoId: String) {
        chosen.remove(videoId)
    }

    /**
     * Releases every choice [drop] says no longer stands — a lowered quality
     * ceiling, which an addon pinned under the old one must not outlive.
     *
     * Only safe for tracks nothing is reading yet. A track already being read
     * has a half-filled cache entry that only its own stream may finish, which
     * is why the caller passes the tracks around the playhead in [keep].
     */
    fun forgetWhere(keep: Set<String>, drop: (SourceStream) -> Boolean) {
        chosen.entries.removeIf { (videoId, choice) -> videoId !in keep && drop(choice.stream) }
    }

    /**
     * Tracks whose substituted stream refused to serve its bytes, and when the
     * cooling-off period expires.
     */
    private val refusedSubstitutes = ConcurrentHashMap<String, Long>()

    /**
     * Stops [videoId] being substituted for [REFUSAL_MS] (or [TRANSIENT_REFUSAL_MS]
     * for transient timeout/network/429/5xx faults), sending it to YouTube instead.
     */
    fun refuseSubstitutes(videoId: String, transient: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (refusedSubstitutes.size >= MAX_REMEMBERED) {
            refusedSubstitutes.entries.removeIf { now >= it.value }
            if (refusedSubstitutes.size >= MAX_REMEMBERED) refusedSubstitutes.clear()
        }
        val windowMs = if (transient) TRANSIENT_REFUSAL_MS else REFUSAL_MS
        refusedSubstitutes[videoId] = now + windowMs
        TrackLog.d(
            "BitChord",
            "substitute cooldown for $videoId: ${windowMs / 1000}s (transient=$transient)",
            about = videoId,
        )
    }

    /** Whether a substitution has broken [videoId] recently enough to still count. */
    fun substitutesRefused(videoId: String): Boolean {
        val expiresAt = refusedSubstitutes[videoId] ?: return false
        if (SystemClock.elapsedRealtime() < expiresAt) return true
        refusedSubstitutes.remove(videoId, expiresAt)
        return false
    }

    /** Long enough to outlast any one play, far short of any signed URL's life. */
    const val TTL_MS = 15 * 60 * 1000L

    /** Short pin for transient fallback/misses so addons get retried soon. */
    const val TRANSIENT_TTL_MS = 45_000L

    /** Cooling-off period after a permanent substitute failure. */
    private const val REFUSAL_MS = 10 * 60 * 1000L

    /** Short cooldown after a transient timeout, network, 429, or 5xx failure. */
    private const val TRANSIENT_REFUSAL_MS = 45_000L

    private const val MAX_REMEMBERED = 32
}
