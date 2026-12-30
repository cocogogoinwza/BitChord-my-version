package com.music.bitchord.playback

import android.util.Base64
import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.drm.ExoMediaDrm
import androidx.media3.exoplayer.drm.MediaDrmCallback
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.util.UUID

@UnstableApi
class AppleMusicDrmCallback(
    private val devToken: String,
    private val userToken: String,
    private val adamId: String,
    private val keyUri: String,
    private val licenseUrl: String = "",
    private val certUrl: String = "https://play.itunes.apple.com/WebObjects/MZPlay.woa/wa/widevineCert",
) : MediaDrmCallback {

    companion object {
        private const val TAG = "AppleDRM"
        val WIDEVINE_UUID: UUID = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")

        /** สร้างกล่อง Widevine PSSH (v0) จาก Key ID 16 ไบต์ (hex) */
        fun buildWidevinePssh(kidHex: String): ByteArray {
            val kid = ByteArray(kidHex.length / 2) { i ->
                kidHex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            val initData = byteArrayOf(0x12, kid.size.toByte()) + kid
            val boxSize = 32 + initData.size
            val buf = ByteBuffer.allocate(boxSize)
            buf.putInt(boxSize)
            buf.put("pssh".toByteArray(Charsets.US_ASCII))
            buf.putInt(0)
            buf.putLong(WIDEVINE_UUID.mostSignificantBits)
            buf.putLong(WIDEVINE_UUID.leastSignificantBits)
            buf.putInt(initData.size)
            buf.put(initData)
            return buf.array()
        }
    }

    fun fetchServiceCert(): ByteArray? {
        return try {
            val conn = (URL(certUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer ${devToken.trim()}")
                setRequestProperty("Media-User-Token", userToken.trim())
                setRequestProperty("Origin", "https://music.apple.com")
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            Log.d(TAG, "Cert HTTP ${conn.responseCode}, len=${bytes.size}")
            bytes
        } catch (e: Exception) {
            Log.e(TAG, "Cert fetch failed", e)
            null
        }
    }

    override fun executeProvisionRequest(
        uuid: UUID,
        request: ExoMediaDrm.ProvisionRequest,
    ): MediaDrmCallback.Response {
        val url = "${request.defaultUrl}&signedRequest=${String(request.data, Charsets.UTF_8)}"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        return MediaDrmCallback.Response(conn.inputStream.use { it.readBytes() })
    }

    override fun executeKeyRequest(
        uuid: UUID,
        request: ExoMediaDrm.KeyRequest,
    ): MediaDrmCallback.Response {
        val challengeB64 = Base64.encodeToString(request.data, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("adamId", adamId)
            put("uri", keyUri)
            put("challenge", challengeB64)
            put("key-system", "com.widevine.alpha")
            put("isLibrary", false)
            put("user-initiated", true)
        }.toString()

        val targetUrl = request.licenseServerUrl.takeIf { it.isNotBlank() }
            ?: licenseUrl.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Missing Widevine license URL in DRM config/manifest")
        Log.d(TAG, "POST $targetUrl (adamId=$adamId)")
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            if (devToken.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${devToken.trim()}")
            }
            if (userToken.isNotBlank()) {
                setRequestProperty("Media-User-Token", userToken.trim())
            }
            setRequestProperty("Origin", "https://music.apple.com")
            setRequestProperty("Referer", "https://music.apple.com/")
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        Log.d(TAG, "License HTTP $code: ${body.take(300)}")

        val json = JSONObject(body)
        if (json.has("license")) {
            return MediaDrmCallback.Response(Base64.decode(json.getString("license"), Base64.DEFAULT))
        }
        throw IllegalStateException("No 'license' in response: $body")
    }
}
