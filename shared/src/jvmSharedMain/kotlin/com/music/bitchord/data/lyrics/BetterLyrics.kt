package com.music.bitchord.data.lyrics

import com.music.bitchord.data.DebugLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object BetterLyrics {

    private const val TAG = "BetterLyrics"
    private const val BASE = "https://lyrics-api.boidu.dev/getLyrics"
    private const val KUGOU = "https://lyrics-api.boidu.dev/kugou/getLyrics"
    private const val PORTATO = "https://lyrics-api.boidu.dev/qq/getLyrics"

    private val cleanClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val ATMOS_ONLY_TAG = Regex("""\s*[(\[](?:(?:dolby\s*)?atmos|spatial\s*audio|apple\s*digital\s*master)[)\]]""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isDolbyAtmos: Boolean = false,
    ): List<LyricLine>? =
        fetchWithFallback(BASE, title, artist, durationMs, album, isDolbyAtmos)
            ?.takeIf { it.isNotEmpty() }
            ?: fetchWithFallback(KUGOU, title, artist, durationMs, album, isDolbyAtmos)

    suspend fun portato(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isDolbyAtmos: Boolean = false,
    ): List<LyricLine>? = fetchWithFallback(PORTATO, title, artist, durationMs, album, isDolbyAtmos)

    private suspend fun fetchWithFallback(
        endpoint: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        isDolbyAtmos: Boolean,
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        val seconds = (durationMs / 1000).takeIf { it > 0 }
        val cleanTitle = title.replace(ATMOS_ONLY_TAG, "").replace(Regex("""\s+"""), " ").trim().ifEmpty { title }
        val cleanAlbum = album?.replace(ATMOS_ONLY_TAG, "")?.trim()?.takeIf { it.isNotBlank() }
        val primaryArtist = artist.split(ARTIST_SPLIT).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: artist
        val bareTitle = cleanTitle.replace(EXTRA_TAG, " ").substringBefore(" - ").replace(Regex("""\s+"""), " ").trim()
            .ifEmpty { cleanTitle }

        val attempts = linkedSetOf<QueryAttempt>().apply {
            add(QueryAttempt(cleanTitle, artist, seconds, cleanAlbum))
            add(QueryAttempt(cleanTitle, artist, seconds, null))
            if (isDolbyAtmos) {
                add(QueryAttempt(cleanTitle, artist, null, null))
            }
            add(QueryAttempt(cleanTitle, primaryArtist, seconds, null))
            // ส่ง seconds แนบไปด้วยเสมอในรอบ bareTitle กัน API เดาชื่อเพลงมั่ว
            add(QueryAttempt(bareTitle, primaryArtist, seconds, null))
        }

        var stereoFallback: List<LyricLine>? = null

        val result = withTimeoutOrNull(8000L) {
            for (attempt in attempts) {
                val response = queryOnce(endpoint, attempt, isDolbyAtmos) ?: continue
                val parsed = response.lines
                if (parsed.isEmpty()) continue

                // ถ้าไม่ได้เล่น Atmos หรือไฟล์ที่ได้มี spatialOffset จริง ให้ส่งกลับทันที
                if (!isDolbyAtmos || response.hasSpatialOffset) {
                    return@withTimeoutOrNull parsed
                }

                // เก็บตัวสำรอง Stereo ไว้ แล้วลองหาตัว Atmos ต่อภายในเวลาที่เหลือ
                if (stereoFallback == null) {
                    stereoFallback = parsed
                }
            }
            stereoFallback
        }

        result ?: stereoFallback
    }

    private fun queryOnce(endpoint: String, q: QueryAttempt, isDolbyAtmos: Boolean): QueryResult? {
        val url = endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("s", q.title)
            .addQueryParameter("a", q.artist)
            .apply {
                q.seconds?.let { addQueryParameter("d", it.toString()) }
                q.album?.let { addQueryParameter("al", it) }
            }
            .build()

        val rawBody = runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            cleanClient.newCall(request).execute().use { res ->
                if (res.isSuccessful) {
                    res.body?.string()
                } else {
                    DebugLog.w(TAG, "HTTP ${res.code} for $url")
                    null
                }
            }
        }.onFailure { err ->
            DebugLog.w(TAG, "Request failed for $url: ${err.message}")
        }.getOrNull() ?: return null

        val detailed = ProviderLyrics.parseDetailed(rawBody, isDolbyAtmos) ?: return null
        val hasSpatial = detailed.spatialOffset != null || rawBody.contains("spatialOffset", ignoreCase = true)
        return QueryResult(detailed.lines, hasSpatial)
    }

    private data class QueryResult(
        val lines: List<LyricLine>,
        val hasSpatialOffset: Boolean,
    )

    private data class QueryAttempt(
        val title: String,
        val artist: String,
        val seconds: Long?,
        val album: String?,
    )
}
