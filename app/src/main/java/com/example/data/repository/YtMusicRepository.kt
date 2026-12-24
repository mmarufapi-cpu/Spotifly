package com.example.data.repository

import com.example.data.innertube.InnertubeApi
import com.example.data.innertube.InnertubeParser
import com.example.model.HomeFeed
import com.example.model.MoodGenreChip
import com.example.model.SearchResultPage
import com.example.model.SearchSuggestion
import com.example.model.Track
import org.json.JSONObject
import java.net.URLEncoder

/**
 * YouTube Music repository implementing the exact endpoints from the Laya code pack:
 * home, moreHome (continuation), explore, newReleases, moodsAndGenres, searchSongs, searchSuggestions.
 */
object YtMusicRepository {
    private const val SONGS_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ=="

    suspend fun home(params: String? = null): Result<HomeFeed> = runCatching {
        InnertubeParser.parseHomeFeed(InnertubeApi.browse("FEmusic_home", params))
    }

    suspend fun moreHome(token: String): Result<HomeFeed> = runCatching {
        InnertubeParser.parseHomeFeed(InnertubeApi.browseContinuation(token))
    }

    suspend fun explore(): Result<HomeFeed> = runCatching {
        InnertubeParser.parseHomeFeed(InnertubeApi.browse("FEmusic_explore"))
    }

    suspend fun newReleases(): Result<HomeFeed> = runCatching {
        InnertubeParser.parseHomeFeed(InnertubeApi.browse("FEmusic_new_releases"))
    }

    suspend fun moodsAndGenres(): Result<List<MoodGenreChip>> = runCatching {
        InnertubeParser.parseMoodsAndGenres(InnertubeApi.browse("FEmusic_moods_and_genres"))
    }

    suspend fun browseMoodGenre(browseId: String, params: String): Result<HomeFeed> = runCatching {
        InnertubeParser.parseHomeFeed(
            InnertubeApi.browse(browseId, params.ifBlank { null })
        )
    }

    suspend fun searchSongs(query: String, limit: Int = 24): Result<SearchResultPage> = runCatching {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return@runCatching SearchResultPage(emptyList())

        val seenIds = mutableSetOf<String>()
        val collected = mutableListOf<Track>()
        var continuation: String? = null

        // Primary: YT Music Songs-filtered search
        runCatching {
            val filtered = InnertubeParser.parseSearchSongs(InnertubeApi.search(cleaned, SONGS_PARAMS))
            continuation = filtered.continuationToken
            for (t in filtered.songs) {
                if (seenIds.add(t.videoId)) collected.add(t)
            }
        }

        // Secondary: Unfiltered YT Music search if sparse
        if (collected.size < 8) {
            runCatching {
                val unfiltered = InnertubeParser.parseSearchSongs(InnertubeApi.search(cleaned, null))
                if (continuation == null) continuation = unfiltered.continuationToken
                for (t in unfiltered.songs) {
                    if (seenIds.add(t.videoId)) collected.add(t)
                }
            }
        }

        // Final fallback: Desktop YouTube HTML ytInitialData
        if (collected.isEmpty()) {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val html = InnertubeApi.fetchDesktopHtml("https://www.youtube.com/results?search_query=$encoded")
            val jsonStr = html?.let { extractYtInitialData(it) }
            val ytRoot = jsonStr?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (ytRoot != null) {
                for (t in InnertubeParser.extractVideoRenderers(ytRoot, maxCount = limit)) {
                    if (seenIds.add(t.videoId)) collected.add(t)
                }
            }
        }

        SearchResultPage(songs = collected.take(limit), continuationToken = continuation)
    }

    suspend fun searchSuggestions(input: String): Result<List<SearchSuggestion>> = runCatching {
        val cleaned = input.trim()
        if (cleaned.isBlank()) return@runCatching emptyList()

        val merged = LinkedHashMap<String, SearchSuggestion>()

        // Primary: YouTube Music InnerTube get_search_suggestions
        runCatching {
            val items = InnertubeParser.parseSuggestions(InnertubeApi.searchSuggestions(cleaned), cleaned)
            items.forEach { merged.putIfAbsent(it.text.lowercase(), it) }
        }

        // Reliable fallback / top-up: Google YouTube suggestqueries (great for Bangla & English)
        if (merged.size < 4) {
            val fallback = InnertubeApi.fetchGoogleSuggestQueries(cleaned)
            val lowerQ = cleaned.lowercase()
            fallback.forEach { text ->
                val t = text.trim()
                if (t.isNotEmpty() && t.lowercase() != lowerQ) {
                    merged.putIfAbsent(t.lowercase(), SearchSuggestion(text = t, isQuery = true))
                }
            }
        }

        merged.values.take(8)
    }

    private fun extractYtInitialData(html: String): String? {
        val marker = "var ytInitialData = "
        val altMarker = "window[\"ytInitialData\"] = "
        val startIdx = html.indexOf(marker).takeIf { it >= 0 }?.plus(marker.length)
            ?: html.indexOf(altMarker).takeIf { it >= 0 }?.plus(altMarker.length)
            ?: return null

        var braceCount = 0
        var inString = false
        var escaped = false
        for (i in startIdx until html.length) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') braceCount++
                else if (c == '}') {
                    braceCount--
                    if (braceCount == 0) return html.substring(startIdx, i + 1)
                }
            }
        }
        return null
    }
}
