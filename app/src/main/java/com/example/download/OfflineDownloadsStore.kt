package com.example.download

import android.content.Context
import com.example.model.ImportSource
import com.example.model.SpotiflyPalette
import com.example.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class OfflineTrack(
    val videoId: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val secs: Int,
    val thumbnailUrl: String,
    val filePath: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
) {
    fun toTrack(): Track {
        val id = trackId.ifBlank { "live_$videoId" }
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = album.ifBlank { "Offline" },
            secs = secs,
            thumbnailUrl = thumbnailUrl,
            videoId = videoId,
            source = ImportSource.YOUTUBE_MUSIC,
            sourceUrl = "https://music.youtube.com/watch?v=$videoId",
            tint = SpotiflyPalette.tintForKey(id),
        )
    }
}

/**
 * Persistent singleton store tracking offline downloaded songs and active download progress.
 */
object OfflineDownloadsStore {
    private const val PREFS_NAME = "spotifly_offline_downloads"
    private const val KEY_LIST = "downloads_v1"

    private val lock = Any()
    private val _downloads = MutableStateFlow<List<OfflineTrack>>(emptyList())
    val downloads: StateFlow<List<OfflineTrack>> = _downloads.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val progress: StateFlow<Map<String, Int>> = _progress.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_LIST, null)
            val loaded = if (raw.isNullOrBlank()) emptyList() else runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val path = obj.optString("filePath", "")
                        val f = File(path)
                        if (path.isBlank() || !f.exists() || f.length() == 0L) continue
                        add(
                            OfflineTrack(
                                videoId = obj.optString("videoId", ""),
                                trackId = obj.optString("trackId", ""),
                                title = obj.optString("title", ""),
                                artist = obj.optString("artist", ""),
                                album = obj.optString("album", "Offline"),
                                secs = obj.optInt("secs", 0),
                                thumbnailUrl = obj.optString("thumbnailUrl", ""),
                                filePath = path,
                                sizeBytes = f.length(),
                                downloadedAtMs = obj.optLong("downloadedAtMs", 0L),
                            )
                        )
                    }
                }.sortedByDescending { it.downloadedAtMs }
            }.getOrDefault(emptyList())
            _downloads.value = loaded
            initialized = true
        }
    }

    fun downloadsDir(context: Context): File {
        val base = context.applicationContext.getExternalFilesDir("downloads")
            ?: File(context.applicationContext.filesDir, "downloads")
        base.mkdirs()
        return base
    }

    fun localFileFor(context: Context, videoId: String): File? {
        init(context)
        val entry = _downloads.value.firstOrNull { it.videoId == videoId } ?: return null
        val f = File(entry.filePath)
        return if (f.exists() && f.length() > 0L) f else null
    }

    fun isDownloaded(context: Context, videoId: String): Boolean =
        localFileFor(context, videoId) != null

    fun setProgress(videoId: String, percent: Int) {
        synchronized(lock) {
            val next = _progress.value.toMutableMap()
            if (percent < 0 || percent > 100) next.remove(videoId) else next[videoId] = percent
            _progress.value = next
        }
    }

    fun clearProgress(videoId: String) {
        synchronized(lock) {
            if (videoId in _progress.value) {
                _progress.value = _progress.value - videoId
            }
        }
    }

    fun recordCompleted(context: Context, track: OfflineTrack) {
        init(context)
        synchronized(lock) {
            val next = listOf(track) + _downloads.value.filterNot { it.videoId == track.videoId }
            _downloads.value = next
            save(context, next)
            _progress.value = _progress.value - track.videoId
        }
    }

    fun remove(context: Context, videoId: String) {
        init(context)
        synchronized(lock) {
            val target = _downloads.value.firstOrNull { it.videoId == videoId }
            if (target != null) {
                runCatching { File(target.filePath).delete() }
            }
            val next = _downloads.value.filterNot { it.videoId == videoId }
            _downloads.value = next
            save(context, next)
            _progress.value = _progress.value - videoId
        }
    }

    fun clearAll(context: Context) {
        init(context)
        synchronized(lock) {
            _downloads.value.forEach { runCatching { File(it.filePath).delete() } }
            downloadsDir(context).listFiles()?.forEach { runCatching { it.delete() } }
            _downloads.value = emptyList()
            _progress.value = emptyMap()
            save(context, emptyList())
        }
    }

    fun totalBytes(): Long = _downloads.value.sumOf { it.sizeBytes }

    private fun save(context: Context, list: List<OfflineTrack>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runCatching {
            val arr = JSONArray()
            list.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("videoId", d.videoId)
                        put("trackId", d.trackId)
                        put("title", d.title)
                        put("artist", d.artist)
                        put("album", d.album)
                        put("secs", d.secs)
                        put("thumbnailUrl", d.thumbnailUrl)
                        put("filePath", d.filePath)
                        put("sizeBytes", d.sizeBytes)
                        put("downloadedAtMs", d.downloadedAtMs)
                    }
                )
            }
            prefs.edit().putString(KEY_LIST, arr.toString()).apply()
        }
    }
}
