package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.Collections

object BiniLyrics {

    private const val BASE = "https://lyrics-api.binimum.org/"

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val ATMOS_ONLY_TAG = Regex("""\s*[(\[](?:dolby\s*)?atmos|spatial\s*audio|apple\s*digital\s*master[)\]]""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    // แคชไฟล์ TTML ชั่วคราวตอนสแกนหา spatialOffset จะได้ไม่ต้องโหลดซ้ำ 2 รอบ
    private val ttmlCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > 32
        }
    )

    private fun String.hasSpatialOffset(): Boolean =
        contains("spatialOffset", ignoreCase = true)

    private suspend fun fetchTtmlCached(
        url: String,
        get: suspend (String) -> String? = { lyricsGet(it) },
    ): String? {
        ttmlCache[url]?.let { return it }
        val fetched = get(url) ?: return null
        ttmlCache[url] = fetched
        return fetched
    }

    data class Match(val isrc: String?, val lines: List<LyricLine>)

    internal suspend fun identify(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
        isDolbyAtmos: Boolean = false,
    ): Hit? = withContext(Dispatchers.IO) {
        var stereoFallback: Hit? = null

        // 1. ถ้ามี ISRC ส่งมา ให้เช็กก่อน (แต่ถ้าเล่น Atmos อยู่ ต้องเช็กด้วยว่ามี spatialOffset จริงไหม)
        if (!isrc.isNullOrBlank()) {
            val isrcHit = queryByIsrc(isrc)
            if (isrcHit != null) {
                if (!isDolbyAtmos) return@withContext isrcHit
                val url = isrcHit.lyricsUrl
                if (!url.isNullOrBlank() && fetchTtmlCached(url)?.hasSpatialOffset() == true) {
                    return@withContext isrcHit
                }
                stereoFallback = isrcHit
            }
        }

        val cleanTitle = title.replace(ATMOS_ONLY_TAG, "").replace(Regex("""\s+"""), " ").trim().ifEmpty { title }
        val cleanAlbum = album?.replace(ATMOS_ONLY_TAG, "")?.trim()?.takeIf { it.isNotBlank() }
        val primaryArtist = artist.split(ARTIST_SPLIT).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: artist
        val bareTitle = cleanTitle.replace(EXTRA_TAG, " ").substringBefore(" - ").replace(Regex("""\s+"""), " ").trim()
            .ifEmpty { cleanTitle }

        val attempts = linkedSetOf<SearchAttempt>().apply {
            add(SearchAttempt(cleanTitle, artist, cleanAlbum, durationMs))
            add(SearchAttempt(cleanTitle, artist, null, durationMs))
            if (isDolbyAtmos) {
                add(SearchAttempt(cleanTitle, artist, cleanAlbum, 0L))
                add(SearchAttempt(cleanTitle, artist, null, 0L))
            }
            add(SearchAttempt(cleanTitle, primaryArtist, null, durationMs))
            add(SearchAttempt(cleanTitle, primaryArtist, null, 0L))
            add(SearchAttempt(bareTitle, primaryArtist, null, durationMs))
            add(SearchAttempt(bareTitle, primaryArtist, null, 0L))
        }

        for (attempt in attempts) {
            val results = queryMetadataResults(attempt)
            if (results.isEmpty()) continue

            // ถ้าเล่น Atmos ให้สแกนหาตัวที่มี spatialOffset จากรายการที่ชื่อตรงกันก่อนเสมอ
            if (isDolbyAtmos) {
                val atmosHit = pickAtmosHit(results, attempt.title, attempt.artist, attempt.durationMs)
                if (atmosHit != null) return@withContext atmosHit
            }

            if (stereoFallback == null) {
                stereoFallback = best(results, attempt.title, attempt.artist, attempt.durationMs)
            }
            if (!isDolbyAtmos && stereoFallback != null) {
                return@withContext stereoFallback
            }
        }

        stereoFallback
    }

    private suspend fun pickAtmosHit(
        results: List<Hit>,
        title: String,
        artist: String,
        durationMs: Long,
    ): Hit? {
        val candidates = results.filter { !it.lyricsUrl.isNullOrBlank() }
        if (candidates.isEmpty()) return null

        // จัดลำดับให้ตัวที่ซิงก์ระดับคำขึ้นก่อน และกรองเฉพาะตัวที่ชื่อเพลง/ศิลปินตรงเกณฑ์
        val sorted = candidates.sortedByDescending {
            val type = it.timingType?.lowercase().orEmpty()
            "syllable" in type || "word" in type
        }

        for (hit in sorted.take(5)) {
            val singleCheck = listOf(
                LrcRed.Hit(isrc = hit.isrc, title = hit.trackName, artist = hit.artistName, duration = hit.duration?.toDouble())
            )
            // เช็กว่าชื่อเพลงและศิลปินตรงกับเพลงที่เปิดอยู่จริง (ไม่หยิบเพลงอื่นมั่ว)
            if (LrcRed.best(singleCheck, title, artist, durationMs) == null && durationMs > 0L) {
                if (LrcRed.best(singleCheck, title, artist, 0L) == null) continue
            }

            val url = hit.lyricsUrl ?: continue
            val ttml = fetchTtmlCached(url) ?: continue
            if (ttml.hasSpatialOffset()) {
                return hit
            }
        }
        return null
    }

    private fun queryByIsrc(isrc: String): Hit? {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("isrc", isrc)
            .build()
        val body = lyricsGet(url.toString()) ?: return null
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull() ?: return null
        return response.results.orEmpty().firstOrNull { !it.lyricsUrl.isNullOrBlank() }
            ?: response.results.orEmpty().firstOrNull()
    }

    private fun queryMetadataResults(q: SearchAttempt): List<Hit> {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("track", q.title)
            .addQueryParameter("artist", q.artist)
            .apply {
                if (!q.album.isNullOrBlank()) addQueryParameter("album", q.album)
                val seconds = q.durationMs / 1000
                if (seconds > 0) addQueryParameter("duration", seconds.toString())
            }
            .build()

        val body = lyricsGet(url.toString()) ?: return emptyList()
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull() ?: return emptyList()
        return response.results.orEmpty()
    }

    fun best(results: List<Hit>, title: String, artist: String, durationMs: Long): Hit? {
        val validResults = results.filter { !it.lyricsUrl.isNullOrBlank() }.ifEmpty { results }
        val prioritized = validResults.sortedByDescending {
            val type = it.timingType?.lowercase().orEmpty()
            "syllable" in type || "word" in type
        }
        val asLrcRed = prioritized.map {
            LrcRed.Hit(isrc = it.isrc, title = it.trackName, artist = it.artistName, duration = it.duration?.toDouble())
        }
        val match = LrcRed.best(asLrcRed, title, artist, durationMs) ?: return null
        return prioritized.firstOrNull { it.isrc == match.isrc && it.lyricsUrl == validResults.firstOrNull { v -> v.isrc == match.isrc }?.lyricsUrl }
            ?: prioritized.firstOrNull { it.isrc == match.isrc }
    }

    suspend fun lyricsFor(
        hit: Hit,
        get: suspend (String) -> String? = { lyricsGet(it) },
    ): Match? = withContext(Dispatchers.IO) {
        val document = hit.lyricsUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val ttml = fetchTtmlCached(document, get) ?: return@withContext null
        val lines = TtmlLyrics.parse(ttml).takeIf { it.isNotEmpty() } ?: return@withContext null
        Match(hit.isrc?.takeIf { it.isNotBlank() }, lines)
    }

    suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
        get: suspend (String) -> String? = { lyricsGet(it) },
        isDolbyAtmos: Boolean = false,
    ): Match? = identify(title, artist, durationMs, album, isrc, isDolbyAtmos)?.let { lyricsFor(it, get) }

    private data class SearchAttempt(
        val title: String,
        val artist: String,
        val album: String?,
        val durationMs: Long,
    )

    @Serializable
    data class Response(
        val total: Int? = null,
        val source: String? = null,
        val results: List<Hit>? = null,
    )

    @Serializable
    data class Hit(
        @SerialName("track_name") val trackName: String? = null,
        @SerialName("artist_name") val artistName: String? = null,
        @SerialName("album_name") val albumName: String? = null,
        val duration: Int? = null,
        val isrc: String? = null,
        @SerialName("timing_type") val timingType: String? = null,
        val lyricsUrl: String? = null,
    )
}
