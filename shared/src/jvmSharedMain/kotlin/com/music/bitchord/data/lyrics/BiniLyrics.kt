package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl

object BiniLyrics {

    private const val BASE = "https://lyrics-api.binimum.org/"

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    data class Match(val isrc: String?, val lines: List<LyricLine>)

        internal suspend fun identify(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
        isDolbyAtmos: Boolean = false,
    ): Hit? = withContext(Dispatchers.IO) {
        if (!isrc.isNullOrBlank()) {
            queryByIsrc(isrc)?.let { return@withContext it }
        }

        val cleanAlbum = album?.takeIf { it.isNotBlank() }
        val primaryArtist = artist.split(ARTIST_SPLIT).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: artist
        val bareTitle = title.replace(EXTRA_TAG, " ").substringBefore(" - ").replace(Regex("""\s+"""), " ").trim()
            .ifEmpty { title }

        // ลำดับการค้นหา: เก็บ durationMs ไว้ทุกสเต็ปเพื่อล็อกแทร็ก Dolby Atmos ที่มีความยาวตรงกัน
        val attempts = linkedSetOf(
            SearchAttempt(title, artist, cleanAlbum, durationMs),
            SearchAttempt(title, artist, null, durationMs),
            SearchAttempt(bareTitle, primaryArtist, null, durationMs),
            SearchAttempt(bareTitle, primaryArtist, null, 0L)
        )

        for (attempt in attempts) {
            val hit = queryByMetadata(attempt)
            if (hit != null) return@withContext hit
        }
        null
    }

    private fun queryByIsrc(isrc: String): Hit? {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("isrc", isrc)
            .build()
        val body = lyricsGet(url.toString()) ?: return null
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull() ?: return null
        return response.results.orEmpty().firstOrNull()
    }

    private fun queryByMetadata(q: SearchAttempt): Hit? {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("track", q.title)
            .addQueryParameter("artist", q.artist)
            .apply {
                if (!q.album.isNullOrBlank()) addQueryParameter("album", q.album)
                val seconds = q.durationMs / 1000
                if (seconds > 0) addQueryParameter("duration", seconds.toString())
            }
            .build()

        val body = lyricsGet(url.toString()) ?: return null
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull() ?: return null
        return best(response.results.orEmpty(), q.title, q.artist, q.durationMs)
    }

    fun best(results: List<Hit>, title: String, artist: String, durationMs: Long): Hit? {
        val asLrcRed = results.map {
            LrcRed.Hit(isrc = it.isrc, title = it.trackName, artist = it.artistName, duration = it.duration?.toDouble())
        }
        val match = LrcRed.best(asLrcRed, title, artist, durationMs) ?: return null
        return results.firstOrNull { it.isrc == match.isrc }
    }

    suspend fun lyricsFor(
        hit: Hit,
        get: suspend (String) -> String? = { lyricsGet(it) },
    ): Match? = withContext(Dispatchers.IO) {
        val document = hit.lyricsUrl?.takeIf { it.isNotBlank() } ?: return@withContext null
        val ttml = get(document) ?: return@withContext null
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
