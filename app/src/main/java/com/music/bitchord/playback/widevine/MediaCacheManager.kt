package com.music.bitchord.playback.widevine

import android.content.Context
import java.io.File

object MediaCacheManager {
    private fun mediaFiles(context: Context): List<File> =
        context.cacheDir.listFiles()?.filter { it.isFile && it.name.startsWith("clear_") }.orEmpty()

    fun currentBytes(context: Context): Long = mediaFiles(context).sumOf { it.length() }

    fun trim(context: Context, capBytes: Long = 512L * 1024L * 1024L) { // 512 MB default
        val files = mediaFiles(context).sortedBy { it.lastModified() }
        if (files.size <= 1) return
        val newest = files.last()
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= capBytes) break
            if (f === newest) continue
            val len = f.length()
            if (f.delete()) total -= len
        }
    }
}
