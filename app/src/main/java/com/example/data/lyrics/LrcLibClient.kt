package com.example.data.lyrics

import com.example.data.innertube.InnertubeApi
import com.example.model.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

/**
 * Synced LRC lyrics client backed by LRCLIB (Laya code pack Step 16).
 */
object LrcLibClient {
    private val lineRegex = Regex("^\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})](.*)$")

    suspend fun fetchSyncedLyrics(title: String, artist: String): List<LyricLine> =
        withContext(Dispatchers.IO) {
            val cleanTitle = title.trim()
            val cleanArtist = artist.trim()
            if (cleanTitle.isEmpty()) return@withContext emptyList()
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanTitle)
                .addQueryParameter("artist_name", cleanArtist)
                .build()
            runCatching {
                InnertubeApi.okHttpClient.newCall(Request.Builder().url(url).get().build())
                    .execute().use { res ->
                        if (!res.isSuccessful) return@use emptyList()
                        val raw = res.body?.string().orEmpty()
                        val lrc = JSONObject(raw).optString("syncedLyrics").takeIf { it.isNotBlank() }
                            ?: return@use emptyList()
                        parseLrc(lrc)
                    }
            }.getOrDefault(emptyList())
        }

    fun parseLrc(lrcText: String): List<LyricLine> =
        lrcText.lineSequence().mapNotNull { line ->
            val m = lineRegex.matchEntire(line.trim()) ?: return@mapNotNull null
            val frac = m.groupValues[3]
            val millis = if (frac.length == 2) frac.toLong() * 10 else frac.toLong()
            LyricLine(
                timeMs = (m.groupValues[1].toLong() * 60 + m.groupValues[2].toLong()) * 1000L + millis,
                text = m.groupValues[4].trim(),
            )
        }.toList()
}
