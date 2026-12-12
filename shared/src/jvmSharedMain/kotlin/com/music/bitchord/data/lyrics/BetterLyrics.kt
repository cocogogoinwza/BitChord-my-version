package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object BetterLyrics {

    private const val BASE = "https://lyrics-api.boidu.dev/getLyrics"
    private const val PORTATO = "https://lyrics-api.boidu.dev/qq/getLyrics"

    // สร้าง Client แยกอิสระแบบ ViviMusic ไม่ใช้ Http.client ร่วมกับ YouTube
    private val cleanClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    suspend fun lyrics(
        suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isDolbyAtmos: Boolean = false,
    ): List<LyricLine>? = fetchWithFallback(BASE, title, artist, durationMs, album)

    suspend fun portato(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isDolbyAtmos: Boolean = false,
    ): List<LyricLine>? = fetchWithFallback(PORTATO, title, artist, durationMs, album)

    private suspend fun fetchWithFallback(
        endpoint: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        val seconds = (durationMs / 1000).takeIf { it > 0 }
        val cleanAlbum = album?.takeIf { it.isNotBlank() }
        val primaryArtist = artist.split(ARTIST_SPLIT).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: artist
        val bareTitle = title.replace(EXTRA_TAG, " ").substringBefore(" - ").replace(Regex("""\s+"""), " ").trim()
            .ifEmpty { title }

        val attempts = linkedSetOf(
            // 1. ค้นหาตรงตัวตามแบบ ViviMusic
            QueryAttempt(title, artist, seconds, cleanAlbum),
            // 2. สำรอง: ตัดชื่ออัลบั้มออก (เผื่อเพลง Atmos / Deluxe)
            QueryAttempt(title, artist, seconds, null),
            // 3. สำรอง: ตัดวงเล็บชื่อเพลง + ใช้ศิลปินหลัก + ตัดเวลา
            QueryAttempt(bareTitle, primaryArtist, null, null)
        )

        for (attempt in attempts) {
            val result = queryOnce(endpoint, attempt)
            if (!result.isNullOrEmpty()) return@withContext result
        }
        null
    }

    private fun queryOnce(endpoint: String, q: QueryAttempt): List<LyricLine>? {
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
                if (res.isSuccessful) res.body?.string() else null
            }
        }.getOrNull() ?: return null

        // ส่งให้ ProviderLyrics แกะ JSON คีย์ "ttml" และแปลงเป็นเนื้อเพลงอัตโนมัติ
        return ProviderLyrics.parse(rawBody)
    }

    private data class QueryAttempt(
        val title: String,
        val artist: String,
        val seconds: Long?,
        val album: String?,
    )
}
