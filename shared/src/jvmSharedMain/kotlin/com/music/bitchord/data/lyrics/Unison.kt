package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl

object Unison {

    private const val BASE = "https://unison.boidu.dev/lyrics"
    private val ARTIST_SPLIT = Regex("""\s*(?:,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+with\s+|\s+x\s+)\s*""", RegexOption.IGNORE_CASE)

    suspend fun lyrics(
        title: String,
        artist: String,
        videoId: String? = null,
        isrc: String? = null,
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        val cleanIsrc = isrc?.trim()?.takeIf { it.isNotEmpty() }
        val cleanVideoId = videoId?.trim()?.takeIf { it.isNotEmpty() }
        val primaryArtist = artist.split(ARTIST_SPLIT).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: artist

        // 1. ค้นหาด้วย ชื่อเพลง + ศิลปิน + ISRC + เลข YT Music (ไม่ส่งเวลา)
        if (cleanIsrc != null || cleanVideoId != null) {
            queryOnce(title, artist, cleanVideoId, cleanIsrc)?.let { return@withContext it }
        }

        // 2. ค้นหาด้วย ชื่อเพลง + ศิลปิน (ไม่ส่งเวลา)
        queryOnce(title, artist, null, null)?.let { return@withContext it }

        // 3. ลองใช้ชื่อศิลปินหลักคนเดียว (กรณีเพลง Feat.)
        if (primaryArtist != artist) {
            queryOnce(title, primaryArtist, null, null)?.let { return@withContext it }
        }

        null
    }

    private fun queryOnce(
        title: String,
        artist: String,
        videoId: String?,
        isrc: String?,
    ): List<LyricLine>? {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("song", title)
            .addQueryParameter("artist", artist)
            .apply {
                if (!isrc.isNullOrBlank()) addQueryParameter("isrc", isrc)
                if (!videoId.isNullOrBlank()) addQueryParameter("videoId", videoId)
            }
            .build()

        val body = lyricsGet(url.toString()) ?: return null
        val response = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull()
            ?: return null
        if (response.success != true) return null
        return linesOf(response.data ?: return null)
    }

    /** The three shapes, told apart by what the entry says it is. */
    fun linesOf(data: Entry): List<LyricLine>? {
        val text = data.lyrics?.takeIf { it.isNotBlank() } ?: return null
        val lines = when {
            data.format.equals(TTML, ignoreCase = true) -> TtmlLyrics.parse(text)
            data.syncType.equals(PLAIN, ignoreCase = true) -> plain(text)
            else -> EnhancedLrc.parse(text).takeIf { it.isNotEmpty() } ?: LrcLib.parseLrc(text)
        }
        return lines.takeIf { it.isNotEmpty() }
    }

    private fun plain(text: String): List<LyricLine> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { LyricLine(timeMs = 0, text = it) }
        .toList()

    private const val TTML = "ttml"
    private const val PLAIN = "plain"

    @Serializable
    data class Response(
        val success: Boolean? = null,
        val data: Entry? = null,
    )

    @Serializable
    data class Entry(
        val song: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val lyrics: String? = null,
        val format: String? = null,
        val syncType: String? = null,
        val confidence: String? = null,
        val voteCount: Int? = null,
    )
}
