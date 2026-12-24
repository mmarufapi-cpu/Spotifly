package com.example.data.innertube

import com.example.model.HomeFeed
import com.example.model.HomeShelf
import com.example.model.ImportSource
import com.example.model.MoodGenreChip
import com.example.model.SearchResultPage
import com.example.model.SearchSuggestion
import com.example.model.SpotiflyPalette
import com.example.model.Track
import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses YouTube Music InnerTube JSON into named Home shelves, songs, search suggestions,
 * moods & genres chips, and continuation tokens (matching the Laya PDF architecture).
 */
object InnertubeParser {

    fun parseSuggestions(root: JSONObject, query: String): List<SearchSuggestion> {
        val out = LinkedHashMap<String, SearchSuggestion>()
        val cleanedQuery = query.trim().lowercase()

        val contents = root.optJSONArray("contents")
        if (contents != null) {
            for (s in 0 until contents.length()) {
                val section = contents.optJSONObject(s)
                    ?.optJSONObject("searchSuggestionsSectionRenderer") ?: continue
                val items = section.optJSONArray("contents") ?: continue
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val renderer = obj.optJSONObject("searchSuggestionRenderer")
                        ?: obj.optJSONObject("historySuggestionRenderer")
                    if (renderer != null) {
                        val text = readRunsText(renderer.optJSONObject("suggestion"))
                            ?: renderer.optJSONObject("navigationEndpoint")
                                ?.optJSONObject("searchEndpoint")
                                ?.optString("query")
                            ?: continue
                        val trimmed = text.trim()
                        if (trimmed.isNotEmpty() && trimmed.lowercase() != cleanedQuery) {
                            out.putIfAbsent(trimmed.lowercase(), SearchSuggestion(text = trimmed, isQuery = true))
                        }
                        continue
                    }
                    // Also handle direct artist/song entity suggestions in YT Music dropdown
                    val entity = obj.optJSONObject("musicResponsiveListItemRenderer")
                    if (entity != null) {
                        val flexCols = entity.optJSONArray("flexColumns")
                        val title = flexCols?.optJSONObject(0)
                            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                            ?.optJSONObject("text")
                            ?.let { readRunsText(it) }
                            ?.trim()
                            ?: continue
                        if (title.isNotEmpty() && title.lowercase() != cleanedQuery) {
                            out.putIfAbsent(title.lowercase(), SearchSuggestion(text = title, isQuery = false))
                        }
                    }
                }
            }
        }
        return out.values.take(8)
    }

    fun parseSearchSongs(root: JSONObject): SearchResultPage {
        val songs = mutableListOf<Track>()
        val seenIds = mutableSetOf<String>()
        collectSongsRecursively(root, seenIds, songs, maxCount = 30)
        return SearchResultPage(
            songs = songs,
            continuationToken = findContinuationToken(root),
        )
    }

    fun parseHomeFeed(root: JSONObject): HomeFeed {
        val shelves = mutableListOf<HomeShelf>()
        collectShelvesRecursively(root, shelves)
        // Deduplicate shelves by lowercase title while keeping distinct songs in each
        val merged = LinkedHashMap<String, MutableList<Track>>()
        val displayTitles = HashMap<String, String>()
        for (shelf in shelves) {
            if (shelf.items.isEmpty()) continue
            val key = shelf.title.trim().lowercase()
            displayTitles.putIfAbsent(key, shelf.title.trim())
            val bucket = merged.getOrPut(key) { mutableListOf() }
            val existingIds = bucket.map { it.videoId }.toMutableSet()
            for (t in shelf.items) {
                if (existingIds.add(t.videoId)) bucket.add(t)
            }
        }
        val finalShelves = merged.mapNotNull { (k, items) ->
            if (items.isEmpty()) null else HomeShelf(title = displayTitles[k] ?: "Recommended", items = items)
        }
        return HomeFeed(
            shelves = finalShelves,
            continuationToken = findContinuationToken(root),
        )
    }

    fun parseMoodsAndGenres(root: JSONObject): List<MoodGenreChip> {
        val chips = LinkedHashMap<String, MoodGenreChip>()
        collectMoodButtons(root, chips)
        return chips.values.take(24)
    }

    private fun collectMoodButtons(node: Any?, out: MutableMap<String, MoodGenreChip>) {
        if (node == null || out.size >= 28) return
        when (node) {
            is JSONObject -> {
                val btn = node.optJSONObject("musicNavigationButtonRenderer")
                if (btn != null) {
                    val label = readRunsText(btn.optJSONObject("buttonText"))?.trim().orEmpty()
                    val browseEp = btn.optJSONObject("clickCommand")?.optJSONObject("browseEndpoint")
                    val browseId = browseEp?.optString("browseId").orEmpty()
                    val params = browseEp?.optString("params").orEmpty()
                    val stripeColor = btn.optJSONObject("solid")?.optLong("leftStripeColor", 0L) ?: 0L
                    if (label.isNotEmpty() && browseId.isNotEmpty()) {
                        val key = label.lowercase()
                        if (key !in out) {
                            out[key] = MoodGenreChip(
                                label = label,
                                browseId = browseId,
                                params = params,
                                accentArgb = stripeColor,
                            )
                        }
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectMoodButtons(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectMoodButtons(node.opt(i), out)
                }
            }
        }
    }

    private fun collectShelvesRecursively(node: Any?, out: MutableList<HomeShelf>) {
        if (node == null || out.size >= 24) return
        when (node) {
            is JSONObject -> {
                val shelf = node.optJSONObject("musicCarouselShelfRenderer")
                if (shelf != null) {
                    val header = shelf.optJSONObject("header")
                        ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                    val title = readRunsText(header?.optJSONObject("title"))
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: "Recommended"
                    val items = mutableListOf<Track>()
                    val seen = mutableSetOf<String>()
                    shelf.optJSONArray("contents")?.let { arr ->
                        collectSongsRecursively(arr, seen, items, maxCount = 24)
                    }
                    if (items.isNotEmpty()) {
                        out.add(HomeShelf(title = title, items = items))
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectShelvesRecursively(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectShelvesRecursively(node.opt(i), out)
                }
            }
        }
    }

    private fun collectSongsRecursively(
        node: Any?,
        seenIds: MutableSet<String>,
        out: MutableList<Track>,
        maxCount: Int,
    ) {
        if (node == null || out.size >= maxCount) return
        when (node) {
            is JSONObject -> {
                val responsive = node.optJSONObject("musicResponsiveListItemRenderer")
                if (responsive != null) {
                    parseResponsiveItem(responsive)?.let { t ->
                        if (seenIds.add(t.videoId)) out.add(t)
                    }
                    return
                }
                val twoRow = node.optJSONObject("musicTwoRowItemRenderer")
                if (twoRow != null) {
                    parseTwoRowItem(twoRow)?.let { t ->
                        if (seenIds.add(t.videoId)) out.add(t)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < maxCount) {
                    collectSongsRecursively(node.opt(keys.next()), seenIds, out, maxCount)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= maxCount) break
                    collectSongsRecursively(node.opt(i), seenIds, out, maxCount)
                }
            }
        }
    }

    private fun parseResponsiveItem(obj: JSONObject): Track? {
        val videoId = obj.optJSONObject("playlistItemData")?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: obj.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: return null

        val flexColumns = obj.optJSONArray("flexColumns") ?: return null
        val title = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.let { readRunsText(it) }
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val metaParts = mutableListOf<String>()
        if (flexColumns.length() > 1) {
            val raw = flexColumns.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.let { readRunsText(it) }
                .orEmpty()
            raw.split("•").map { it.trim() }.filter { it.isNotEmpty() }.forEach { metaParts.add(it) }
        }

        val cleanedMeta = metaParts.filterNot {
            val lower = it.lowercase()
            lower == "song" || lower == "video" || lower == "single" || lower == "ep" ||
                lower == "album" || lower.contains("views") || lower.contains("plays") ||
                lower.contains("subscribers")
        }
        val durationSecs = cleanedMeta.firstNotNullOfOrNull { parseDurationLabel(it) } ?: 0
        val nonDurationMeta = cleanedMeta.filter { parseDurationLabel(it) == null }
        val artist = nonDurationMeta.getOrNull(0)?.removeSuffix(" - Topic")?.ifBlank { null } ?: "YouTube Music"
        val album = nonDurationMeta.getOrNull(1)?.ifBlank { null } ?: "YouTube Music"

        val fixedSecs = obj.optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")
            ?.let { parseDurationLabel(readRunsText(it)) } ?: 0

        val rawThumb = extractBestThumbnail(
            obj.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )
        val id = "live_$videoId"
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            secs = if (fixedSecs > 0) fixedSecs else durationSecs,
            thumbnailUrl = upgradeThumb(videoId, rawThumb),
            videoId = videoId,
            source = ImportSource.YOUTUBE_MUSIC,
            sourceUrl = "https://music.youtube.com/watch?v=$videoId",
            tint = SpotiflyPalette.tintForKey(id),
        )
    }

    private fun parseTwoRowItem(obj: JSONObject): Track? {
        val videoId = obj.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: return null

        val title = readRunsText(obj.optJSONObject("title"))?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val subRaw = readRunsText(obj.optJSONObject("subtitle")).orEmpty()
        val parts = subRaw.split("•").map { it.trim() }.filter {
            val l = it.lowercase()
            it.isNotEmpty() && l != "song" && l != "video" && l != "single" && l != "ep" &&
                !l.contains("views") && !l.contains("plays")
        }
        val artist = parts.firstOrNull()?.removeSuffix(" - Topic")?.ifBlank { null } ?: "YouTube Music"
        val rawThumb = extractBestThumbnail(
            obj.optJSONObject("thumbnailRenderer")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
        )
        val id = "live_$videoId"
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = "YouTube Music",
            secs = 0,
            thumbnailUrl = upgradeThumb(videoId, rawThumb),
            videoId = videoId,
            source = ImportSource.YOUTUBE_MUSIC,
            sourceUrl = "https://music.youtube.com/watch?v=$videoId",
            tint = SpotiflyPalette.tintForKey(id),
        )
    }

    fun extractVideoRenderers(root: JSONObject, maxCount: Int = 20): List<Track> {
        val seenIds = mutableSetOf<String>()
        val out = mutableListOf<Track>()
        val vrs = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "videoRenderer", vrs, maxCount = maxCount + 6)
        for (r in vrs) {
            if (out.size >= maxCount) break
            val vid = r.optString("videoId").takeIf { it.length == 11 } ?: continue
            if (!seenIds.add(vid)) continue
            val title = readRunsText(r.optJSONObject("title"))?.trim()?.takeIf { it.isNotBlank() } ?: continue
            val artist = (readRunsText(r.optJSONObject("ownerText"))
                ?: readRunsText(r.optJSONObject("longBylineText"))
                ?: "YouTube")
                .removeSuffix(" - Topic")
            val secs = parseDurationLabel(readRunsText(r.optJSONObject("lengthText"))) ?: 0
            val rawThumb = extractBestThumbnail(r.optJSONObject("thumbnail"))
            val id = "live_$vid"
            out.add(
                Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = "YouTube",
                    secs = secs,
                    thumbnailUrl = upgradeThumb(vid, rawThumb),
                    videoId = vid,
                    source = ImportSource.YOUTUBE,
                    sourceUrl = "https://www.youtube.com/watch?v=$vid",
                    tint = SpotiflyPalette.tintForKey(id),
                )
            )
        }
        return out
    }

    private fun findContinuationToken(node: Any?): String? {
        if (node == null) return null
        when (node) {
            is JSONObject -> {
                val direct = node.optJSONObject("nextContinuationData")?.optString("continuation")
                    ?.takeIf { it.isNotBlank() }
                if (direct != null) return direct
                val keys = node.keys()
                while (keys.hasNext()) {
                    findContinuationToken(node.opt(keys.next()))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findContinuationToken(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun collectObjectsByKey(
        node: Any?,
        targetKey: String,
        out: MutableList<JSONObject>,
        maxCount: Int,
    ) {
        if (out.size >= maxCount || node == null) return
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    node.optJSONObject(targetKey)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < maxCount) {
                    val k = keys.next()
                    if (k != targetKey) collectObjectsByKey(node.opt(k), targetKey, out, maxCount)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= maxCount) break
                    collectObjectsByKey(node.opt(i), targetKey, out, maxCount)
                }
            }
        }
    }

    fun readRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().ifBlank { null }
    }

    private fun extractBestThumbnail(thumbnailObj: JSONObject?): String? {
        val arr = thumbnailObj?.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val u = item.optString("url")
            val w = item.optInt("width", 0)
            if (u.isNotBlank() && w >= bestWidth) {
                bestWidth = w
                bestUrl = u
            }
        }
        return bestUrl
    }

    fun upgradeThumb(videoId: String, rawUrl: String?): String {
        val cleaned = rawUrl?.substringBefore("?")?.takeIf { it.isNotBlank() }
        if (cleaned != null) {
            if (cleaned.contains("googleusercontent.com") || cleaned.contains("ggpht.com")) {
                return cleaned
                    .replace(Regex("=w\\d+-h\\d+[^\"&]*"), "=w544-h544-l90-rj")
                    .replace(Regex("=s\\d+[^\"&]*"), "=s544")
            }
            return cleaned
        }
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    fun parseDurationLabel(label: String?): Int? {
        if (label.isNullOrBlank()) return null
        val parts = label.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }
}
