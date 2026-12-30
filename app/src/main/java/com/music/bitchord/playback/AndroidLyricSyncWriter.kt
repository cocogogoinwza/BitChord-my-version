package com.music.bitchord.playback

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.music.bitchord.ui.player.LyricSyncLogger
import java.io.File

/**
 * Android writer for [LyricSyncLogger], executed strictly on Dispatchers.IO.
 * Writes to Downloads/lyric_sync.txt via MediaStore.Downloads on API 29+, and
 * falls back to app-specific external downloads dir on API < 29 or on failure.
 */
internal object AndroidLyricSyncWriter {
    @Volatile
    private var cachedUri: Uri? = null

    fun install(context: Context) {
        val appContext = context.applicationContext
        LyricSyncLogger.writer = { content -> writeSafely(appContext, content) }
    }

    private fun writeSafely(context: Context, content: String) {
        try {
            val bytes = content.toByteArray(Charsets.UTF_8)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                writeMediaStoreDownloads(context, bytes)
            ) {
                return
            }
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            dir.mkdirs()
            val target = File(dir, LyricSyncLogger.FILE_NAME)
            val temp = File(dir, "${LyricSyncLogger.FILE_NAME}.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                runCatching { temp.delete() }
            }
        } catch (_: Throwable) {
            // Best-effort temporary diagnostic writer; never crash the app.
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeMediaStoreDownloads(context: Context, bytes: ByteArray): Boolean {
        val resolver = context.contentResolver
        cachedUri?.let { existing ->
            if (writeToUri(resolver, existing, bytes)) return true
            cachedUri = null
        }

        val queriedUri = try {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                arrayOf(LyricSyncLogger.FILE_NAME, "${Environment.DIRECTORY_DOWNLOADS}%"),
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(idCol))
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }

        if (queriedUri != null && writeToUri(resolver, queriedUri, bytes)) {
            cachedUri = queriedUri
            return true
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, LyricSyncLogger.FILE_NAME)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val inserted = try {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        } catch (_: Throwable) {
            null
        } ?: return false

        val wrote = try {
            writeToUri(resolver, inserted, bytes)
        } finally {
            runCatching {
                resolver.update(
                    inserted,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null,
                )
            }
        }
        if (wrote) {
            cachedUri = inserted
        }
        return wrote
    }

    private fun writeToUri(resolver: ContentResolver, uri: Uri, bytes: ByteArray): Boolean {
        val modes = arrayOf("wt", "rwt", "w")
        for (mode in modes) {
            try {
                val stream = resolver.openOutputStream(uri, mode) ?: return false
                stream.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                return true
            } catch (_: IllegalArgumentException) {
                continue
            } catch (_: Throwable) {
                return false
            }
        }
        return false
    }
}
