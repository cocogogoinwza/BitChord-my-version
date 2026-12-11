package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Word-timed lyrics from BetterLyrics — the backend behind the YouTube Music
 * browser extension of the same name.
 */
object BetterLyrics {

    private const val BASE = "https://lyrics-api.boidu.dev/getLyrics"
    private const val PORTATO = "https://lyrics-api.boidu.dev/qq/getLyrics"

    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)
    private val EXTRA_TAG = Regex("""\s*[(\[][^)\]]*[)\]]""")

    suspend fun lyrics(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
    ): List<LyricLine>? = fetchWithFallback(BASE, title, artist, durationMs, album)

    /** QQ Music's karaoke timings through BetterLyrics' Portato endpoint. */
    suspend fun portato(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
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

        // ลำดับการค้นหาแบบไล่ระดับ (Fallback) เหมือน ArchiveTune ของ Ruka
        val attempts = linkedSetOf<QueryAttempt>().apply {
            // 1. ตรงเป๊ะทุกอย่าง (ชื่อเพลง + ศิลปิน + เวลา + อัลบั้ม)
            add(QueryAttempt(title, artist, seconds, cleanAlbum))
            // 2. ตัดชื่ออัลบั้มออก (แก้ปัญหาอัลบั้มเวอร์ชัน Dolby Atmos / Deluxe ชื่อไม่ตรง)
            if (cleanAlbum != null) {
                add(QueryAttempt(title, artist, seconds, null))
            }
            // 3. ใช้ชื่อศิลปินหลักคนเดียว + ตัดอัลบั้ม (แก้ปัญหาเพลง Feat. ที่ฐานข้อมูลเก็บแค่ศิลปินหลัก)
            if (primaryArtist != artist) {
                add(QueryAttempt(title, primaryArtist, seconds, null))
            }
            // 4. ตัดความยาววินาทีออก (แก้ปัญหาไฟล์ Atmos ความยาวต่างจากเวอร์ชันปกติ 1-3 วินาที)
            if (seconds != null) {
                add(QueryAttempt(title, primaryArtist, null, null))
            }
            // 5. ตัดวงเล็บต่อท้ายชื่อเพลงออกทั้งหมด
            if (bareTitle != title) {
                add(QueryAttempt(bareTitle, primaryArtist, seconds, null))
                add(QueryAttempt(bareTitle, primaryArtist, null, null))
            }
        }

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

        val body = lyricsGet(url.toString()) ?: return null
        return ProviderLyrics.parse(body)
    }

    private data class QueryAttempt(
        val title: String,
        val artist: String,
        val seconds: Long?,
        val album: String?,
    )
}
