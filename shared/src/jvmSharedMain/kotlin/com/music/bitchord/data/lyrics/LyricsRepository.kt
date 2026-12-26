package com.music.bitchord.data.lyrics

import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Where the player gets its lyrics.
 *
 * Sources tried in [order] — the user's own priority list in Settings,
 * defaulting to [LyricsSource.offered]; a [hidden][LyricsSource.hidden] one is
 * never asked, whatever the saved settings say:
 *
 *  - [LrcRed] — Apple Music TTML filed by ISRC, and the catalogue
 *    [BiniLyrics] itself answers from.
 *  - [BetterLyrics] and [BiniLyrics] — Apple Music TTML,
 *    per-syllable, from independent hosts so one having a bad day
 *    doesn't cost the timing.
 *  - [LyricsPlus] — the YouLy+ backend; finest timing of the lot, flakiest hosting.
 *  - [SimpMusicLyrics] — keyed on the video id, so it can't fetch the wrong edit.
 *  - [Unison] — contributed rather than licensed; thin, and occasionally the
 *    only place a track exists.
 *  - [LrcLib], [KuGou] — line-synced only, but between them
 *    almost always up, and [KuGou] carries a lot that the others don't.
 *
 * Every enabled source is asked *at the same time*, but their answers are
 * taken in [order]: the loop awaits them one at a time in that sequence, so a
 * lower-priority source finishing first never preempts one still pending
 * ahead of it. Asked one after another instead, a miss on each source would
 * cost its own round trip before the next was even tried, and a track with no
 * lyrics anywhere would spend the best part of a minute finding that out with
 * eight of them. Run together, a miss costs whatever the slowest one needed
 * to still be waited on took.
 *
 * A word-timed answer wins outright. Failing that, a line-timed one is taken
 * from the highest-priority source that had it — better a whole line lighting
 * up in sync than the right animation on lyrics that don't exist.
 *
 * ### Matching on the recording
 *
 * Everything above matches a *name*, and a name is ambiguous in a way that
 * matters: a single and its album cut share a title, an artist and very nearly
 * a length, and routinely differ in the words. An ISRC names one recording and
 * settles it. Two sources accept one — [BiniLyrics] and [LyricsPlus] — and
 * [BiniLyrics] is also the one that hands them out, reporting the ISRC of
 * whatever its own search matched.
 *
 * So the recording is settled *before* anybody is asked for words: one small
 * search against [BiniLyrics], whose answer is a name every other source can
 * use. It costs a round trip at the head of the lookup, which is why it is
 * capped at [IDENTIFY_TIMEOUT_MS] and why its result is kept against the video
 * id — a track asked about twice pays for this once. A downloaded or local file
 * can skip it entirely: its own tags name the recording, which is what the
 * [isrc] parameter is for.
 *
 * Only run when the user has [LyricsSource.BINI_LYRICS] enabled. It is a
 * request to a third party like any other, and a source somebody has turned off
 * is a source this app does not contact — not even for something it would only
 * use to help the sources they left on.
 */
object LyricsRepository {

    /** Lyrics, and which source they turned out to come from. */
    data class Result(val source: LyricsSource, val lines: List<LyricLine>)

    /** Scope แยกสำหรับให้ซอร์สที่เหลือค้นหาต่อในพื้นหลังจนครบโดยไม่หน่วงหน้าจอ */
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeSweepJob = AtomicReference<Job?>(null)

    /**
     * [sources] is the user's pick from Settings; anything not in it is not
     * contacted at all. An empty set means no lyrics, which is the same answer
     * as switching the feature off. [order] is tried first-to-last; a source
     * missing from it (an upgrade that added one after the order was last
     * saved) falls in after everything named, in [LyricsSource]'s own order.
     *
     * [prioritizeSyllableSync] decides what happens once *something* has come
     * back: off, the highest-priority source's own answer is taken as-is,
     * word-synced or not — priority is priority, and second-guessing it with
     * more network calls after it has already answered is not what "first"
     * was supposed to mean. On, a merely line-synced answer is kept only as a
     * fallback, and the search keeps going through the rest of [order] for a
     * word-synced one, taking the top-priority source that has one.
     */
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
        /** Called from the provider job itself, including for lazily-started providers. */
        onSourceStarted: ((LyricsSource) -> Unit)? = null,
        /**
         * Reports a completed provider attempt. A null result is a genuine miss;
         * a cancelled race loser is deliberately not reported as one.
         */
        onSourceResult: ((LyricsSource, Result?) -> Unit)? = null,
        /** Lets callers turn a cancelled race loser back into "not fetched". */
        onSourceCancelled: ((LyricsSource) -> Unit)? = null,
        cancelPreviousSweep: Boolean = true,
    ): Result? {
        if (cancelPreviousSweep) activeSweepJob.getAndSet(null)?.cancel()
        // A hand-picked provider (one source) is the drawer's business, not
        // an answer another device should be handed for this track.
        if (sources.size <= 1) {
            return lookup(videoId, title, artist, durationMs, album, sources, order, prioritizeSyllableSync, isrc, isDolbyAtmos, qualityTier, onSourceStarted, onSourceResult, onSourceCancelled, cancelPreviousSweep)
        }
        val answer = kotlinx.coroutines.CompletableDeferred<Result?>()
        recent[videoId] = answer
        return try {
            lookup(videoId, title, artist, durationMs, album, sources, order, prioritizeSyllableSync, isrc, isDolbyAtmos, qualityTier, onSourceStarted, onSourceResult, onSourceCancelled, cancelPreviousSweep)
                .also { answer.complete(it) }
        } catch (error: Throwable) {
            // Cancelled or failed: nothing to share, and a waiting device
            // should look elsewhere rather than be told "no lyrics".
            recent.remove(videoId, answer)
            answer.cancel()
            throw error
        }
    }

    /**
     * This track's automatic lookup, finished or still running, if one was
     * made recently: what BitChord Connect hands a paired computer, so the
     * same song is not looked up once per device. Null when nothing was
     * asked; the deferred is cancelled if the lookup it stands for was.
     */
    fun recent(videoId: String): kotlinx.coroutines.Deferred<Result?>? = recent[videoId]

    /** The last [SHARED] automatic lookups, by video id; see [recent]. */
    private const val SHARED = 30
    private val recent: MutableMap<String, kotlinx.coroutines.CompletableDeferred<Result?>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, kotlinx.coroutines.CompletableDeferred<Result?>>(SHARED, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: Map.Entry<String, kotlinx.coroutines.CompletableDeferred<Result?>>,
                ) = size > SHARED
            },
        )

    private suspend fun lookup(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        sources: Set<LyricsSource>,
        order: List<LyricsSource>,
        prioritizeSyllableSync: Boolean,
        isrc: String?,
        isDolbyAtmos: Boolean,
        qualityTier: String,
        onSourceStarted: ((LyricsSource) -> Unit)?,
        onSourceResult: ((LyricsSource, Result?) -> Unit)?,
        onSourceCancelled: ((LyricsSource) -> Unit)?,
        cancelPreviousSweep: Boolean,
    ): Result? = coroutineScope {
        val sequence = (order + LyricsSource.offered)
            .distinct()
            .filter { it in sources && !it.hidden }

        // Every source but [SimpMusicLyrics] is asked for a name, and
        // YouTube's is not the name anyone catalogued. Cleaned once, here,
        // rather than by whichever source thought to do it for itself.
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

        pick(racing.map { (source, job) -> source to suspend { job.await() } }, prioritizeSyllableSync)
    }

    /**
     * The first word-synced result in [racing] order; failing that, the first
     * line-synced one; failing that, the first plain one. Without
     * [prioritizeSyllableSync], the first timed result wins outright.
     *
     * Plain and line-synced are kept apart: a plain result that happened to
     * arrive first must not shadow a line-synced one further down the order.
     */
    internal suspend fun pick(
        racing: List<Pair<LyricsSource, suspend () -> Result?>>,
        prioritizeSyllableSync: Boolean,
    ): Result? {
        var lineSynced: Result? = null
        var plain: Result? = null
        for ((source, await) in racing) {
            // If we already found a line-synced or better result, skip Genius completely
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


    // --- Restored personal GitHub Dolby Atmos lyrics ---
    private const val GITHUB_TTML_BASE =
        "https://raw.githubusercontent.com/cocogogoinwza/my-atmos-lyrics/main/"

    private val INVALID_FILENAME_CHARS = Regex("""[\\/:*?"<>|]+""")
    private val WHITESPACE_RUN = Regex("""\s+""")

    private fun sanitizeFileNamePart(raw: String): String =
        raw
            .replace(INVALID_FILENAME_CHARS, "_")
            .replace(WHITESPACE_RUN, " ")
            .trim()
            .take(120)

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")


    private val ATMOS_TAG = Regex("""\s*[(\[](?:(?:dolby\s*)?atmos|spatial\s*audio|apple\s*digital\s*master)[)\]]""", RegexOption.IGNORE_CASE)

    private val INDEX_NOISE_TAG = Regex(
        """[\(\[]\s*(?:from the vault|feat\..*?|ft\..*?|deluxe|explicit|dolby atmos|spatial audio)\s*[\)\]]""",
        RegexOption.IGNORE_CASE,
    )

    @Volatile
    private var cachedGitHubIndex: Map<String, String>? = null
    private var cachedGitHubFiles: Map<String, String>? = null

    private fun String.cleanAlbumForSearch(): String? =
        replace(ATMOS_TAG, "").trim().takeIf { it.isNotEmpty() }

    private fun String.normalizeIndexKey(): String =
        lowercase()
            .replace(INDEX_NOISE_TAG, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private suspend fun resolveIsrcFromIndex(
        title: String,
        artist: String,
        get: suspend (String) -> String?,
    ): String? {
        val index = cachedGitHubIndex ?: run {
            val raw = runCatching { get("${GITHUB_TTML_BASE}index.json") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: return null
            val parsed = runCatching {
                val obj = JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = obj.optString(k)
                        if (v.isNotBlank()) put(k, v)
                    }
                }
            }.getOrNull() ?: return null
            cachedGitHubIndex = parsed
            parsed
        }
 
        val tKey = title.normalizeIndexKey()
        val aKey = artist.normalizeIndexKey()
        return index["$tKey|$aKey"] ?: index[tKey]
    }

    private suspend fun resolveFilenameFromFilesJson(
        code: String,
        get: suspend (String) -> String?,
    ): String? {
        val files = cachedGitHubFiles ?: run {
            val raw = runCatching { get("${GITHUB_TTML_BASE}files.json") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: return null
            val parsed = runCatching {
                val obj = JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = obj.optString(k)
                        if (v.isNotBlank()) put(k.uppercase(), v)
                    }
                }
            }.getOrNull() ?: return null
            cachedGitHubFiles = parsed
            parsed
        }
        return files[code.uppercase()]
    }

    private suspend fun tryLoadGitHubTtml(
        title: String,
        album: String?,
        code: String,
        isDolbyAtmos: Boolean,
        get: suspend (String) -> String?,
    ): List<LyricLine>? {
        val exactFile = resolveFilenameFromFilesJson(code, get)
        val safeTitle = sanitizeFileNamePart(title)
        val safeAlbum = sanitizeFileNamePart(album.orEmpty())
        val baseName = "$safeTitle - $safeAlbum [$code]"
        val candidates = buildList {
            if (exactFile != null) {
                add(exactFile to exactFile.endsWith("_atmos.ttml", ignoreCase = true))
            }
            add("${baseName}_atmos.ttml" to true)
            add("$baseName.ttml" to false)
        }.distinctBy { it.first }.map { (fileName, isAtmosFile) ->
            "$GITHUB_TTML_BASE${encodePathSegment(fileName)}" to isAtmosFile
        }

        for ((url, isAtmosFile) in candidates) {
            val rawTtml = runCatching { get(url) }.getOrNull() ?: continue
            if (rawTtml.isBlank()) continue
            val parsed = TtmlLyrics.parse(
                rawTtml,
                applySpatialOffset = isDolbyAtmos && (isAtmosFile || TtmlLyrics.hasSpatialOffset(rawTtml)),
            )
            if (parsed.isNotEmpty()) return parsed
        }
        return null
    }

    private suspend fun fetchFromPersonalGitHub(
        title: String,
        artist: String,
        album: String?,
        isrc: String?,
        isDolbyAtmos: Boolean,
        get: suspend (String) -> String?,
    ): List<LyricLine>? {
        val directIsrc = isrc?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        if (directIsrc != null) {
            tryLoadGitHubTtml(title, album, directIsrc, isDolbyAtmos, get)?.let { return it }
        }

        val indexedIsrc = resolveIsrcFromIndex(title, artist, get)?.trim()?.uppercase()
            ?.takeIf { it.isNotEmpty() && it != directIsrc }
            ?: return null

        return tryLoadGitHubTtml(title, album, indexedIsrc, isDolbyAtmos, get)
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
            LyricsSource.MY_GITHUB -> fetchFromPersonalGitHub(title, artist, album, isrc, isDolbyAtmos, get)
            LyricsSource.BANANA_MUSIC -> BananaMusic.lyrics(title, artist, album, isrc, isDolbyAtmos)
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
        // An instrumental's "pure music, please enjoy" is no lyrics, whoever relays it.
        return found?.takeUnless(KuGou::isInstrumentalNotice)
    }

    /**
     * Whichever source won, its lines get the same last pass: the answering
     * vocal split off the lead so it can be drawn under it. Done here rather
     * than in each parser because most of them write it as a bracket and only
     * [TtmlLyrics] knows it structurally — [withBackgroundVocals] leaves that
     * one's own split alone.
     */
    private fun result(source: LyricsSource, lines: List<LyricLine>) =
        Result(source, lines.withBackgroundVocals())

    /**
     * Longest the lookup will wait to find out which recording this is.
     *
     * Short on purpose. Knowing the recording makes every match better, but not
     * knowing it only puts things back where they were a release ago, and a
     * lyrics panel sitting empty because one host is having a slow morning is a
     * worse failure than a fuzzy match.
     */
    private const val IDENTIFY_TIMEOUT_MS = 3_000L

    /**
     * The one request made before the race: which recording is this?
     *
     * Skipped entirely when the source that answers it is switched off, and
     * given up on rather than waited out — see [IDENTIFY_TIMEOUT_MS]. What it
     * finds is remembered, so a track pays for this once rather than once per
     * lookup, and the hit is handed back so [BiniLyrics] need not search twice.
     */
    private suspend fun identify(
        cacheKey: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        sequence: List<LyricsSource>,
        isDolbyAtmos: Boolean,
    ): BiniLyrics.Hit? {
        if (LyricsSource.BINI_LYRICS !in sequence && LyricsSource.MY_GITHUB !in sequence) return null
        val hit = withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) {
            runCatching {
                BiniLyrics.identify(title, artist, durationMs, album, isDolbyAtmos = isDolbyAtmos)
            }.getOrNull()
        }
        if (hit == null) return null
        remember(cacheKey, hit.isrc)
        return hit
    }

    /** How many recordings to keep in hand; see [isrcs]. */
    private const val REMEMBERED = 100

    /**
     * The recording behind a video id, once something has worked it out.
     *
     * Bounded, least-recently-used, and in memory only. This is a shortcut,
     * not a store: losing it costs one fuzzy match, which is what every lookup
     * did before any of this, and keeping it on disk would mean keeping a
     * wrong answer on disk too.
     */
    private val isrcs: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(REMEMBERED, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > REMEMBERED
        },
    )

    private fun remember(cacheKey: String, isrc: String?) {
        if (isrc.isNullOrBlank() || cacheKey.isEmpty()) return
        isrcs.put(cacheKey, isrc)
    }

    /**
     * Documents fetched during one lookup, by URL, so two sources after the
     * same file make one request between them. That is the ordinary case, not
     * an edge: [BiniLyrics]' search answers with an [LrcRed] URL, and [LrcRed],
     * handed the ISRC that search found, asks for exactly that URL too.
     *
     * Each download runs in the lookup's own scope rather than the asking
     * source's, so the source that started it losing the race doesn't take
     * the other one's copy down with it; [cancel] ends whatever is left.
     */
    private class SharedDocuments(private val scope: CoroutineScope) {
        private val inFlight = ConcurrentHashMap<String, Deferred<String?>>()

        suspend fun get(url: String): String? =
            inFlight.computeIfAbsent(url) { scope.async(Dispatchers.IO) { lyricsGet(url) } }.await()

        fun cancel() = inFlight.values.forEach { it.cancel() }
    }
}
