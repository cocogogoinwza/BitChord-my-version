package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.Collections
import java.util.Locale

object BiniLyrics {

    private const val BASE = "https://lyrics-api.binimum.org/"

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val ATMOS_ONLY_TAG = Regex("""\s*[(\[](?:(?:dolby\s*)?atmos|spatial\s*audio|apple\s*digital\s*master)[)\]]""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    // แคชไฟล์ TTML ชั่วคราวตอนสแกนหา spatialOffset จะได้ไม่ต้องโหลดซ้ำ 2 รอบ
    private val ttmlCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > 32
        }
    )

    private fun String.hasSpatialOffset(): Boolean =
        TtmlLyrics.hasSpatialOffset(this) || contains("spatialOffset", ignoreCase = true)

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

        // จำกัดเวลาค้นหาทั้งหมดไม่ให้เกิน 8 วิ ถ้าเกินให้คืนค่า stereoFallback ที่เจอทันที
        val atmosOrDirectHit = withTimeoutOrNull(8000L) {
            // 1. ถ้ามี ISRC ส่งมา ให้เช็กก่อน
            if (!isrc.isNullOrBlank()) {
                val isrcHit = queryByIsrc(isrc)
                if (isrcHit != null) {
                    if (!isDolbyAtmos) return@withTimeoutOrNull isrcHit
                    val url = isrcHit.lyricsUrl
                    if (!url.isNullOrBlank() && fetchTtmlCached(url)?.hasSpatialOffset() == true) {
                        return@withTimeoutOrNull isrcHit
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
                    // ลองค้นแบบไม่ล็อก duration เผื่อเวอร์ชัน Atmos ยาวต่างจาก Stereo 1-2 วิ
                    add(SearchAttempt(cleanTitle, artist, null, 0L))
                }
                add(SearchAttempt(cleanTitle, primaryArtist, null, durationMs))
                // บังคับส่ง durationMs จริงเสมอ แม้จะเป็นรอบ bareTitle เพื่อกันไปหยิบเพลงอื่นที่ชื่อคล้ายกัน
                add(SearchAttempt(bareTitle, primaryArtist, null, durationMs))
            }

            for (attempt in attempts) {
                val results = queryMetadataResults(attempt)
                if (results.isEmpty()) continue

                // เก็บตัวสำรอง Stereo ไว้ก่อนเสมอตั้งแต่รอบแรกที่เจอ (ใช้ durationMs จริงในการคัดกรองเสมอ)
                if (stereoFallback == null) {
                    stereoFallback = best(results, cleanTitle, artist, durationMs)
                }

                // ถ้าไม่ได้เล่น Atmos เจอแล้วคืนค่าทันที
                if (!isDolbyAtmos && stereoFallback != null) {
                    return@withTimeoutOrNull stereoFallback
                }

                // ถ้าเล่น Atmos ให้สแกนหาตัวที่มี spatialOffset
                if (isDolbyAtmos) {
                    val atmosHit = pickAtmosHit(results, cleanTitle, artist, durationMs)
                    if (atmosHit != null) return@withTimeoutOrNull atmosHit
                }
            }

            stereoFallback
        }

        atmosOrDirectHit ?: stereoFallback
    }

    private suspend fun pickAtmosHit(
        results: List<Hit>,
        title: String,
        artist: String,
        durationMs: Long,
    ): Hit? {
        val candidates = results.filter { !it.lyricsUrl.isNullOrBlank() }
        if (candidates.isEmpty()) return null

        val sorted = candidates.sortedByDescending {
            val type = it.timingType?.lowercase().orEmpty()
            "syllable" in type || "word" in type
        }

        // เช็กสูงสุด 5 อันดับแรกที่ซิงก์ระดับคำ เผื่อมีหลายเวอร์ชัน (Explicit / Deluxe / Atmos) ซ้อนกัน
        for ((idx, hit) in sorted.take(5).withIndex()) {
            val safeIsrc = hit.isrc?.takeIf { it.isNotBlank() }
                ?: "ZZSYN${idx.toString().padStart(7, '0')}"
            val singleCheck = listOf(
                LrcRed.Hit(isrc = safeIsrc, title = hit.trackName, artist = hit.artistName, duration = hit.duration?.toDouble())
            )
            // บังคับเช็กความยาวเพลงเสมอ ไม่ fallback เป็น 0L เพื่อกันข้ามไปเอาเพลงอื่น
            if (LrcRed.best(singleCheck, title, artist, durationMs) == null) continue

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
        // แปะรหัสชั่วคราวที่ไม่ซ้ำกันให้ทุกตัว เผื่อผลลัพธ์จาก API ไม่มี ISRC (null) จะได้ไม่ชนกันเอง
        val indexed = prioritized.mapIndexed { idx, hit ->
            val safeIsrc = hit.isrc?.takeIf { it.isNotBlank() }
                ?: "ZZSYN${idx.toString().padStart(7, '0')}"
            hit to LrcRed.Hit(
                isrc = safeIsrc,
                title = hit.trackName,
                artist = hit.artistName,
                duration = hit.duration?.toDouble(),
            )
        }
        val match = LrcRed.best(indexed.map { it.second }, title, artist, durationMs) ?: return null
        return indexed.firstOrNull { it.second.isrc == match.isrc }?.first
    }

    suspend fun lyricsFor(
        hit: Hit,
        get: suspend (String) -> String? = { lyricsGet(it) },
        isDolbyAtmos: Boolean = false,
    ): Match? = withContext(Dispatchers.IO) {
        val document = hit.lyricsUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val ttml = fetchTtmlCached(document, get) ?: return@withContext null
        val lines = TtmlLyrics.parse(ttml, applySpatialOffset = isDolbyAtmos)
            .takeIf { it.isNotEmpty() } ?: return@withContext null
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
    ): Match? = identify(title, artist, durationMs, album, isrc, isDolbyAtmos)
        ?.let { lyricsFor(it, get, isDolbyAtmos) }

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
