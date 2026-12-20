package com.music.bitchord.playback.widevine

import android.content.Context
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

object AppleMusicDecryptor {
    private const val PROXY_KEYS_URL = "https://coco-am-proxy.onrender.com/my-secret-1234/am-keys"
    private val http = OkHttpClient.Builder()
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .addHeader("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15")
                    .build()
            )
        }
        .build()

    @Volatile private var cachedDevToken: String? = null
    @Volatile private var cachedUserToken: String? = null

    private val decryptInFlight = ConcurrentHashMap<String, CompletableDeferred<File?>>()
    private val decryptMutex = Mutex()
    private val catalogCopyBySongId = ConcurrentHashMap<String, String>()

    @Volatile private var activeBgDecryptCall: Call? = null
    @Volatile private var activeBgDecryptSongId: String? = null

    private fun preemptBgDecrypt(keepSongId: String?) {
        if (activeBgDecryptSongId != null && activeBgDecryptSongId != keepSongId) {
            activeBgDecryptCall?.cancel()
        }
    }

    private fun ensureTokens(): Pair<String, String>? {
        val d = cachedDevToken
        val u = cachedUserToken
        if (!d.isNullOrEmpty() && !u.isNullOrEmpty()) return d to u

        return try {
            val raw = http.newCall(Request.Builder().url(PROXY_KEYS_URL).build())
                .execute().body?.string().orEmpty()
            val json = JSONObject(raw)
            val dev = json.optString("devToken").trim()
            val usr = json.optString("userToken").trim()
            if (dev.isNotEmpty() && usr.isNotEmpty()) {
                cachedDevToken = dev
                cachedUserToken = usr
                dev to usr
            } else null
        } catch (e: Exception) {
            Log.e("AMCENC", "fetch tokens failed: ${e.message}")
            null
        }
    }

    private fun resolveCatalogId(libraryId: String, devToken: String, userToken: String): String? {
        if (!libraryId.startsWith("i.")) return null
        return try {
            val resp = http.newCall(
                Request.Builder()
                    .url("https://amp-api-edge.music.apple.com/v1/me/library/songs/$libraryId?include=catalog")
                    .addHeader("Authorization", "Bearer $devToken")
                    .addHeader("Music-User-Token", userToken)
                    .addHeader("Origin", "https://music.apple.com")
                    .build()
            ).execute()
            val body = resp.body?.string().orEmpty()
            val data = JSONObject(body).optJSONArray("data") ?: return null
            if (data.length() == 0) return null
            val cat = data.getJSONObject(0)
                .optJSONObject("relationships")?.optJSONObject("catalog")
                ?.optJSONArray("data")
            if (cat == null || cat.length() == 0) null else cat.getJSONObject(0).getString("id")
        } catch (e: Exception) {
            Log.w("AMCENC", "resolveCatalogId failed for $libraryId: ${e.message}")
            null
        }
    }

    fun resolveMediaPlaylist(url: String, devToken: String, userToken: String): Pair<String, String> {
        fun fetchText(target: String): String = http.newCall(
            Request.Builder().url(target)
                .addHeader("Authorization", "Bearer $devToken")
                .addHeader("Cookie", "media-user-token=$userToken")
                .build()
        ).execute().body?.string().orEmpty()

        val text = fetchText(url)
        if (!text.contains("#EXT-X-STREAM-INF")) return url to text

        val lines = text.lines()
        var bestBw = -1
        var bestUrl = ""
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val next = lines.getOrNull(i + 1)?.trim() ?: continue
                if (next.isNotEmpty() && !next.startsWith("#") && bw >= bestBw) {
                    bestBw = bw
                    bestUrl = if (next.startsWith("http")) next
                    else url.substring(0, url.lastIndexOf('/') + 1) + next
                }
            }
        }
        return if (bestUrl.isEmpty()) url to text else bestUrl to fetchText(bestUrl)
    }

    fun deriveContentKey(
        adamId: String,
        keyUri: String,
        devToken: String,
        userToken: String
    ): String? = WidevineCdm().getContentKey(keyUri) { challengeB64 ->
        val body = JSONObject().apply {
            put("challenge", challengeB64)
            put("key-system", "com.widevine.alpha")
            put("uri", keyUri)
            put("adamId", adamId)
            put("isLibrary", false)
            put("user-initiated", true)
        }.toString()
        val resp = http.newCall(
            Request.Builder()
                .url("https://play.itunes.apple.com/WebObjects/MZPlay.woa/wa/acquireWebPlaybackLicense")
                .post(body.toRequestBody("application/json".toMediaType()))
                .addHeader("Authorization", "Bearer $devToken")
                .addHeader("Cookie", "media-user-token=$userToken")
                .addHeader("Media-User-Token", userToken)
                .addHeader("Origin", "https://music.apple.com")
                .build()
        ).execute()
        val raw = resp.body?.string().orEmpty()
        val licenseB64 = JSONObject(raw).getString("license")
        Base64.decode(licenseB64, Base64.DEFAULT)
    }

    suspend fun decryptToFile(
        context: Context,
        adamId: String,
        hlsUrl: String,
        foreground: Boolean = true
    ): File? = withContext(Dispatchers.IO) {
        val safeId = adamId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val out = File(context.cacheDir, "clear_$safeId.mp4")
        if (out.exists() && out.length() > 0) return@withContext out

        val existing = decryptInFlight[adamId]
        if (existing != null) {
            if (foreground) preemptBgDecrypt(keepSongId = adamId)
            return@withContext existing.await()
        }
        if (foreground) preemptBgDecrypt(keepSongId = adamId)

        val deferred = CompletableDeferred<File?>()
        decryptInFlight[adamId] = deferred

        val result = try {
            decryptMutex.lock()
            try {
                run inner@ {
                val (devToken, userToken) = ensureTokens() ?: run {
                    Log.e("AMCENC", "missing tokens from proxy")
                    return@inner null
                }

                // ถ้าเป็น Library ID ลองแปลงเป็น Catalog ID ก่อนสำหรับขอ license
                val licenseAdamId = if (adamId.startsWith("i.")) {
                    catalogCopyBySongId[adamId] ?: resolveCatalogId(adamId, devToken, userToken)?.also {
                        catalogCopyBySongId[adamId] = it
                    } ?: adamId
                } else adamId

                val t0 = System.currentTimeMillis()
                val (mediaUrl, m3u8Text) = resolveMediaPlaylist(hlsUrl, devToken, userToken)

                val keyUri = Regex("""#EXT-X-KEY:[^\n]*URI="([^"]+)"""").find(m3u8Text)?.groupValues?.get(1)
                    ?: run {
                        Log.e("AMCENC", "no EXT-X-KEY in m3u8 for $adamId")
                        return@inner null
                    }

                val keyHex = deriveContentKey(licenseAdamId, keyUri, devToken, userToken) ?: run {
                    Log.e("AMCENC", "no key for $adamId (licenseId=$licenseAdamId)")
                    return@inner null
                }

                val base = mediaUrl.substring(0, mediaUrl.lastIndexOf('/') + 1)
                val mapUri = Regex("""#EXT-X-MAP:URI="([^"]+)"""").find(m3u8Text)?.groupValues?.get(1)
                    ?: m3u8Text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                    ?: return@inner null
                val fileUri = (if (mapUri.startsWith("http")) mapUri else base + mapUri).substringBefore('?')

                val call = http.newCall(
                    Request.Builder().url(fileUri)
                        .addHeader("Authorization", "Bearer $devToken")
                        .addHeader("Cookie", "media-user-token=$userToken")
                        .build()
                )
                if (!foreground) {
                    activeBgDecryptCall = call
                    activeBgDecryptSongId = adamId
                }
                val encrypted = try {
                    call.execute().body?.bytes()
                } finally {
                    if (!foreground && activeBgDecryptSongId == adamId) {
                        activeBgDecryptCall = null
                        activeBgDecryptSongId = null
                    }
                } ?: return@inner null

                val dec = CencDecryptor(keyHex)
                val tmp = File(context.cacheDir, "${out.name}.tmp")
                tmp.writeBytes(dec.decryptWhole(encrypted))
                tmp.renameTo(out)
                MediaCacheManager.trim(context)
                Log.i("AMCENC", "decrypted $adamId (lic=$licenseAdamId) in=${encrypted.size} out=${out.length()} (${System.currentTimeMillis() - t0}ms) ${if (foreground) "fg" else "bg"}")
                out
                }
            } finally {
                decryptMutex.unlock()
            }
        } catch (e: Exception) {
            Log.e("AMCENC", "decrypt failed for $adamId: ${e.message}", e)
            null
        } finally {
            decryptInFlight.remove(adamId)
        }

        deferred.complete(result)
        result
    }
}
