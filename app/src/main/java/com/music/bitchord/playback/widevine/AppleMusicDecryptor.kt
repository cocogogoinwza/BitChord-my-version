package com.music.bitchord.playback.widevine

import android.content.Context
import android.util.Base64
import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

object AppleMusicDecryptor {
    private val http = OkHttpClient()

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

    fun decryptToFile(
        context: Context,
        adamId: String,
        hlsUrl: String,
        keyUri: String,
        devToken: String,
        userToken: String
    ): File? {
        val safeId = adamId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val out = File(context.cacheDir, "clear_$safeId.mp4")
        if (out.exists() && out.length() > 0) return out

        return try {
            val t0 = System.currentTimeMillis()
            val keyHex = deriveContentKey(adamId, keyUri, devToken, userToken) ?: run {
                Log.e("AMCENC", "no key for $adamId")
                return null
            }

            // ดึงไฟล์ m3u8 เพื่อหาชื่อไฟล์ fMP4 (ใน #EXT-X-MAP)
            val m3u8Text = http.newCall(
                Request.Builder().url(hlsUrl)
                    .addHeader("Authorization", "Bearer $devToken")
                    .addHeader("Cookie", "media-user-token=$userToken")
                    .build()
            ).execute().body?.string().orEmpty()

            val base = hlsUrl.substring(0, hlsUrl.lastIndexOf('/') + 1)
            val mapUri = Regex("""#EXT-X-MAP:URI="([^"]+)"""").find(m3u8Text)?.groupValues?.get(1)
                ?: m3u8Text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                ?: return null
            val fileUri = (if (mapUri.startsWith("http")) mapUri else base + mapUri).substringBefore('?')

            val encrypted = http.newCall(
                Request.Builder().url(fileUri)
                    .addHeader("Authorization", "Bearer $devToken")
                    .addHeader("Cookie", "media-user-token=$userToken")
                    .build()
            ).execute().body?.bytes() ?: return null

            val dec = CencDecryptor(keyHex)
            val tmp = File(context.cacheDir, "${out.name}.tmp")
            tmp.writeBytes(dec.decryptWhole(encrypted))
            tmp.renameTo(out)
            Log.i("AMCENC", "decrypted $adamId in=${encrypted.size} out=${out.length()} (${System.currentTimeMillis() - t0}ms)")
            out
        } catch (e: Exception) {
            Log.e("AMCENC", "decrypt failed for $adamId: ${e.message}", e)
            null
        }
    }
}
