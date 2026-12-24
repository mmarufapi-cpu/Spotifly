package com.example.playback

import android.content.Context
import java.io.File

/**
 * 512 MB LRU disk audio cache (Laya code pack Step 11).
 * Lives inside app-private cacheDir so no storage permission is required.
 */
object AudioCache {
    private const val DIR_NAME = "laya_audio_cache"
    const val MAX_CACHE_BYTES = 512L * 1024L * 1024L // 512 MB

    fun dir(context: Context): File =
        File(context.applicationContext.cacheDir, DIR_NAME).apply { mkdirs() }

    fun cachedFileFor(context: Context, videoId: String): File? {
        if (videoId.isBlank()) return null
        val f = File(dir(context), "$videoId.audio")
        return if (f.exists() && f.length() > 16_384L) {
            f.setLastModified(System.currentTimeMillis())
            f
        } else null
    }

    fun targetFileFor(context: Context, videoId: String): File =
        File(dir(context), "$videoId.audio")

    fun sizeBytes(context: Context): Long {
        val d = dir(context)
        return d.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
    }

    fun evictIfNeeded(context: Context) {
        val files = dir(context).listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= MAX_CACHE_BYTES) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    fun clear(context: Context): Boolean {
        val d = dir(context)
        var ok = true
        d.listFiles()?.forEach { f -> if (!f.delete()) ok = false }
        return ok
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> String.format("%.1f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> String.format("%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> "${safe / 1024L} KB"
            else -> "$safe B"
        }
    }
}
