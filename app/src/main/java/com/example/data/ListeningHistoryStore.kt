package com.example.data

import android.content.Context
import com.example.model.ImportSource
import com.example.model.SpotiflyPalette
import com.example.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class PlayHistoryEntry(
    val videoId: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String = "",
    val playCount: Int,
    val totalListenMs: Long,
    val lastPlayedAtMs: Long,
) {
    fun toTrack(): Track {
        val id = trackId.ifBlank { "live_$videoId" }
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = "YouTube Music",
            secs = 0,
            thumbnailUrl = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
            videoId = videoId,
            source = ImportSource.YOUTUBE_MUSIC,
            sourceUrl = "https://music.youtube.com/watch?v=$videoId",
            tint = SpotiflyPalette.tintForKey(id),
        )
    }
}

class ListeningHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _history = MutableStateFlow(loadInternal())
    val history: StateFlow<List<PlayHistoryEntry>> = _history.asStateFlow()

    fun recordPlay(
        videoId: String,
        trackId: String,
        title: String,
        artist: String,
        thumbnailUrl: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (videoId.isBlank()) return
        synchronized(lock) {
            val current = _history.value.toMutableList()
            val idx = current.indexOfFirst { it.videoId == videoId }
            val updated = if (idx >= 0) {
                val prev = current.removeAt(idx)
                prev.copy(
                    trackId = trackId.ifBlank { prev.trackId },
                    title = title.ifBlank { prev.title },
                    artist = artist.ifBlank { prev.artist },
                    thumbnailUrl = thumbnailUrl.ifBlank { prev.thumbnailUrl },
                    playCount = prev.playCount + 1,
                    lastPlayedAtMs = nowMs,
                )
            } else {
                PlayHistoryEntry(
                    videoId = videoId,
                    trackId = trackId,
                    title = title,
                    artist = artist,
                    thumbnailUrl = thumbnailUrl,
                    playCount = 1,
                    totalListenMs = 0L,
                    lastPlayedAtMs = nowMs,
                )
            }
            current.add(0, updated)
            val trimmed = current.take(MAX_ENTRIES)
            _history.value = trimmed
            saveInternal(trimmed)
        }
    }

    fun addListenDuration(
        videoId: String,
        deltaMs: Long,
        persistNow: Boolean = false,
    ) {
        if (videoId.isBlank() || deltaMs <= 0L) return
        synchronized(lock) {
            val current = _history.value.toMutableList()
            val idx = current.indexOfFirst { it.videoId == videoId }
            if (idx < 0) return
            val prev = current[idx]
            current[idx] = prev.copy(totalListenMs = prev.totalListenMs + deltaMs)
            _history.value = current
            if (persistNow) {
                saveInternal(current)
            }
        }
    }

    fun recents(limit: Int = 36): List<Track> =
        _history.value.sortedByDescending { it.lastPlayedAtMs }.take(limit).map { it.toTrack() }

    fun mostPlayed(limit: Int = 36): List<Track> =
        _history.value.sortedWith(
            compareByDescending<PlayHistoryEntry> { it.playCount }
                .thenByDescending { it.totalListenMs }
        ).take(limit).map { it.toTrack() }

    fun topArtists(limit: Int = 20): List<String> =
        _history.value.groupBy { it.artist.trim() }
            .filterKeys { it.isNotEmpty() && !it.equals("YouTube Music", true) && !it.equals("Unknown Artist", true) }
            .entries
            .sortedByDescending { (_, s) -> s.sumOf { it.playCount } }
            .take(limit)
            .map { it.key }

    fun flush() {
        synchronized(lock) {
            saveInternal(_history.value)
        }
    }

    fun clear() {
        synchronized(lock) {
            _history.value = emptyList()
            prefs.edit().remove(KEY_ENTRIES).apply()
        }
    }

    private fun loadInternal(): List<PlayHistoryEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val videoId = obj.optString("videoId", "")
                    if (videoId.isBlank()) continue
                    add(
                        PlayHistoryEntry(
                            videoId = videoId,
                            trackId = obj.optString("trackId", ""),
                            title = obj.optString("title", ""),
                            artist = obj.optString("artist", ""),
                            thumbnailUrl = obj.optString("thumbnailUrl", ""),
                            playCount = obj.optInt("playCount", 1).coerceAtLeast(1),
                            totalListenMs = obj.optLong("totalListenMs", 0L).coerceAtLeast(0L),
                            lastPlayedAtMs = obj.optLong("lastPlayedAtMs", 0L).coerceAtLeast(0L),
                        )
                    )
                }
            }.sortedByDescending { it.lastPlayedAtMs }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }

    private fun saveInternal(entries: List<PlayHistoryEntry>) {
        runCatching {
            val arr = JSONArray()
            entries.take(MAX_ENTRIES).forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("videoId", e.videoId)
                        put("trackId", e.trackId)
                        put("title", e.title)
                        put("artist", e.artist)
                        put("thumbnailUrl", e.thumbnailUrl)
                        put("playCount", e.playCount)
                        put("totalListenMs", e.totalListenMs)
                        put("lastPlayedAtMs", e.lastPlayedAtMs)
                    }
                )
            }
            prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "spotifly_listening_history"
        const val KEY_ENTRIES = "entries_v1"
        const val MAX_ENTRIES = 300
    }
}
