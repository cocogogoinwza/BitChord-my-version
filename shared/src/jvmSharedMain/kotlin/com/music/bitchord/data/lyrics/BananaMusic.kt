package com.music.bitchord.data.lyrics

import com.music.bitchord.data.DebugLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object BananaMusic {

    private const val TAG = "BananaMusic"
    private const val ENDPOINT = "https://my-tidal-addon.onrender.com/taylor_swift131989/am/lyrics"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    suspend fun lyrics(
        title: String,
        artist: String,
        album: String? = null,
        isrc: String? = null,
        isDolbyAtmos: Boolean = false,
    ): List<LyricLine>? = withContext(Dispatchers.IO) {
        val url = ENDPOINT.toHttpUrl().newBuilder()
            .apply {
                isrc?.trim()?.takeIf { it.isNotEmpty() }?.let { addQueryParameter("isrc", it) }
            }
            .addQueryParameter("title", title)
            .addQueryParameter("artist", artist)
            .apply {
                album?.trim()?.takeIf { it.isNotEmpty() }?.let { addQueryParameter("album", it) }
            }
            .build()

        val rawBody = runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { res ->
                if (res.isSuccessful) {
                    res.body.string()
                } else {
                    DebugLog.w(TAG, "HTTP ${res.code} for $url")
                    null
                }
            }
        }.onFailure { err ->
            DebugLog.w(TAG, "Request failed for $url: ${err.message}")
        }.getOrNull() ?: return@withContext null

        parse(rawBody, isDolbyAtmos)
    }

    internal fun parse(rawBody: String, isDolbyAtmos: Boolean = false): List<LyricLine>? {
        val response = runCatching { lyricsJson.decodeFromString<Response>(rawBody) }
            .getOrNull() ?: return null

        response.ttml?.takeIf { it.isNotBlank() }?.let { ttml ->
            val parsed = ProviderLyrics.parse(ttml, isDolbyAtmos)
            if (!parsed.isNullOrEmpty()) return parsed
        }

        return response.plain?.takeIf { it.isNotBlank() }?.let { plain ->
            plain.lineSequence()
                .map(String::trim)
                .filter(String::isNotEmpty)
                .map { LyricLine(0L, it) }
                .toList()
                .takeIf { it.isNotEmpty() }
        }
    }

    @Serializable
    data class Response(
        val id: String? = null,
        @SerialName("matched_title") val matchedTitle: String? = null,
        @SerialName("matched_artist") val matchedArtist: String? = null,
        @SerialName("matched_album") val matchedAlbum: String? = null,
        @SerialName("sync_type") val syncType: String? = null,
        val ttml: String? = null,
        val plain: String? = null,
    )
}
