package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ImportCandidate
import com.example.model.ImportSource
import com.example.model.PlayerStyle
import com.example.model.PlaylistData
import com.example.model.SettingsState
import com.example.model.SpotiflyPalette
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

sealed interface ImportOutcome {
    data class TracksImported(
        val tracks: List<Track>,
        val playlistName: String? = null,
    ) : ImportOutcome

    data class SearchResults(
        val candidates: List<ImportCandidate>,
    ) : ImportOutcome

    data class Error(val message: String) : ImportOutcome
}

data class DirectAudioResult(
    val streamUrl: String?,
    val userAgent: String,
    val durationSecs: Int?,
)

data class PersistedLibrary(
    val tracks: List<Track> = emptyList(),
    val playlists: List<PlaylistData> = emptyList(),
    val likedTrackIds: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val settings: SettingsState = SettingsState(),
    val lastTrackId: String = "",
    val lastVideoId: String = "",
    val lastPositionSecs: Int = 0,
)

class MusicImportRepository(context: Context) {
    private val libraryFile = File(context.filesDir, "spotifly_library.json")
    private val lyricsCacheFile = File(context.filesDir, "spotifly_lyrics_cache.json")
    private val lyricsCacheLock = Any()
    private var lyricsCacheMap: LinkedHashMap<String, String>? = null

    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private val androidVrUa =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private val lyricsUa = "Spotifly/1.0 (https://spotifly.app; Android Music Player)"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val lyricsClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun loadLibrary(): PersistedLibrary {
        if (!libraryFile.exists()) return PersistedLibrary()
        return runCatching {
            val root = JSONObject(libraryFile.readText())
            val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
            val tracks = buildList {
                for (i in 0 until tracksArr.length()) {
                    val o = tracksArr.getJSONObject(i)
                    val id = o.getString("id")
                    val srcName = o.optString("source", ImportSource.YOUTUBE.name)
                    val src = ImportSource.entries.firstOrNull { it.name == srcName } ?: ImportSource.YOUTUBE
                    add(
                        Track(
                            id = id,
                            title = o.getString("title"),
                            artist = o.optString("artist", "Unknown Artist"),
                            album = o.optString("album", src.label),
                            secs = o.optInt("secs", 0),
                            thumbnailUrl = o.optString("thumbnailUrl", ""),
                            videoId = o.getString("videoId"),
                            source = src,
                            sourceUrl = o.optString("sourceUrl", ""),
                            tint = SpotiflyPalette.tintForKey(id),
                        )
                    )
                }
            }

            val playlistsArr = root.optJSONArray("playlists") ?: JSONArray()
            val playlists = buildList {
                for (i in 0 until playlistsArr.length()) {
                    val o = playlistsArr.getJSONObject(i)
                    val id = o.getString("id")
                    val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                    val ids = buildList {
                        for (j in 0 until idsArr.length()) add(idsArr.getString(j))
                    }
                    add(
                        PlaylistData(
                            id = id,
                            name = o.getString("name"),
                            trackIds = ids,
                            wash = SpotiflyPalette.tintForKey(id),
                        )
                    )
                }
            }

            val likedArr = root.optJSONArray("likedTrackIds") ?: JSONArray()
            val liked = buildSet {
                for (i in 0 until likedArr.length()) add(likedArr.getString(i))
            }

            val recentArr = root.optJSONArray("recentSearches") ?: JSONArray()
            val recents = buildList {
                for (i in 0 until recentArr.length()) add(recentArr.getString(i))
            }

            val sObj = root.optJSONObject("settings")
            val settings = if (sObj != null) {
                val src = ImportSource.entries.firstOrNull {
                    it.name == sObj.optString("defaultImportSource", ImportSource.YOUTUBE.name)
                } ?: ImportSource.YOUTUBE
                val style = PlayerStyle.entries.firstOrNull {
                    it.name == sObj.optString("playerStyle", PlayerStyle.CLASSIC.name)
                } ?: PlayerStyle.CLASSIC
                val dialSource = com.example.model.HomeDialSource.entries.firstOrNull {
                    it.name == sObj.optString("homeDialSource", com.example.model.HomeDialSource.YOUTUBE.name)
                } ?: com.example.model.HomeDialSource.YOUTUBE
                fun readStringList(key: String): List<String> {
                    val arr = sObj.optJSONArray(key) ?: return emptyList()
                    return buildList {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }
                SettingsState(
                    defaultImportSource = src,
                    playerStyle = style,
                    qualityIndex = sObj.optInt("qualityIndex", 0),
                    fadeIndex = sObj.optInt("fadeIndex", 1),
                    gapless = sObj.optBoolean("gapless", true),
                    loud = sObj.optBoolean("loud", false),
                    explicit = sObj.optBoolean("explicit", true),
                    offline = sObj.optBoolean("offline", false),
                    cellular = sObj.optBoolean("cellular", true),
                    notify = sObj.optBoolean("notify", true),
                    darkMode = sObj.optBoolean("darkMode", false),
                    userName = sObj.optString("userName", ""),
                    avatarIndex = sObj.optInt("avatarIndex", -1),
                    customAvatarUri = sObj.optString("customAvatarUri", ""),
                    hasCompletedOnboarding = sObj.optBoolean("hasCompletedOnboarding", false),
                    preferredLanguages = readStringList("preferredLanguages"),
                    preferredGenres = readStringList("preferredGenres"),
                    dislikedGenres = readStringList("dislikedGenres"),
                    preferredArtists = readStringList("preferredArtists"),
                    preferredMoods = readStringList("preferredMoods"),
                    homeDialSource = dialSource,
                )
            } else SettingsState()

            val lastTrackId = root.optString("lastTrackId", "")
            val lastVideoId = root.optString("lastVideoId", "")
            val lastPositionSecs = root.optInt("lastPositionSecs", 0).coerceAtLeast(0)

            PersistedLibrary(tracks, playlists, liked, recents, settings, lastTrackId, lastVideoId, lastPositionSecs)
        }.getOrElse { PersistedLibrary() }
    }

    fun saveLibrary(library: PersistedLibrary) {
        runCatching {
            val root = JSONObject()
            val tracksArr = JSONArray()
            library.tracks.forEach { t ->
                tracksArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("album", t.album)
                        put("secs", t.secs)
                        put("thumbnailUrl", t.thumbnailUrl)
                        put("videoId", t.videoId)
                        put("source", t.source.name)
                        put("sourceUrl", t.sourceUrl)
                    }
                )
            }
            root.put("tracks", tracksArr)

            val playlistsArr = JSONArray()
            library.playlists.forEach { p ->
                playlistsArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("trackIds", JSONArray(p.trackIds))
                    }
                )
            }
            root.put("playlists", playlistsArr)
            root.put("likedTrackIds", JSONArray(library.likedTrackIds.toList()))
            root.put("recentSearches", JSONArray(library.recentSearches))
            root.put(
                "settings",
                JSONObject().apply {
                    put("defaultImportSource", library.settings.defaultImportSource.name)
                    put("playerStyle", library.settings.playerStyle.name)
                    put("qualityIndex", library.settings.qualityIndex)
                    put("fadeIndex", library.settings.fadeIndex)
                    put("gapless", library.settings.gapless)
                    put("loud", library.settings.loud)
                    put("explicit", library.settings.explicit)
                    put("offline", library.settings.offline)
                    put("cellular", library.settings.cellular)
                    put("notify", library.settings.notify)
                    put("darkMode", library.settings.darkMode)
                    put("userName", library.settings.userName)
                    put("avatarIndex", library.settings.avatarIndex)
                    put("customAvatarUri", library.settings.customAvatarUri)
                    put("hasCompletedOnboarding", library.settings.hasCompletedOnboarding)
                    put("preferredLanguages", JSONArray(library.settings.preferredLanguages))
                    put("preferredGenres", JSONArray(library.settings.preferredGenres))
                    put("dislikedGenres", JSONArray(library.settings.dislikedGenres))
                    put("preferredArtists", JSONArray(library.settings.preferredArtists))
                    put("preferredMoods", JSONArray(library.settings.preferredMoods))
                    put("homeDialSource", library.settings.homeDialSource.name)
                }
            )
            root.put("lastTrackId", library.lastTrackId)
            root.put("lastVideoId", library.lastVideoId)
            root.put("lastPositionSecs", library.lastPositionSecs.coerceAtLeast(0))
            libraryFile.writeText(root.toString())
        }
    }

    suspend fun importFromInput(rawInput: String, preferPlaylist: Boolean = false): ImportOutcome = withContext(Dispatchers.IO) {
        val input = rawInput.trim()
        if (input.isEmpty()) {
            return@withContext ImportOutcome.Error("Paste a song or playlist link, or enter a name to search.")
        }

        return@withContext when {
            isYouTubeUrl(input) -> importYouTubeUrl(input, preferPlaylist = preferPlaylist)
            SpotifyImportHelper.isSpotifyUrl(input) -> importSpotifyUrl(input)
            isHttpUrl(input) -> ImportOutcome.Error("Could not import from this link.")
            else -> searchYouTubeTracksAndPlaylists(input)
        }
    }

    private suspend fun importSpotifyUrl(rawUrl: String): ImportOutcome {
        return SpotifyImportHelper.importSpotify(
            rawInput = rawUrl,
            resolveFinalUrl = ::resolveSpotifyRedirect,
            fetchHtml = { url -> fetchText(url, desktopUa) },
            fetchJson = ::fetchJson,
            findPlayableYouTube = ::findBestYouTubeMatchForSpotify,
        )
    }

    private fun resolveSpotifyRedirect(rawUrl: String): String? {
        val candidate = if (rawUrl.startsWith("http://", ignoreCase = true) ||
            rawUrl.startsWith("https://", ignoreCase = true)
        ) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        if (!candidate.startsWith("https://", ignoreCase = true)) return null
        return runCatching {
            val req = Request.Builder()
                .url(candidate)
                .header("User-Agent", desktopUa)
                .build()
            client.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                if (finalUrl.startsWith("https://", ignoreCase = true) &&
                    finalUrl.contains("spotify.com", ignoreCase = true)
                ) {
                    finalUrl
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun findBestYouTubeMatchForSpotify(title: String, artist: String): YouTubeResolvedMatch? {
        val query = listOf(title, artist, "audio").filter { it.isNotBlank() }.joinToString(" ").trim()
        if (query.isBlank()) return null
        val html = fetchText("https://www.youtube.com/results?search_query=${encode(query)}", desktopUa)
            ?: return null
        val jsonStr = extractYtInitialData(html) ?: return null
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return null
        val renderers = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "videoRenderer", renderers, maxCount = 8)
        if (renderers.isEmpty()) return null

        val lowerTitle = title.lowercase()
        val titleTokens = lowerTitle.split(Regex("[^a-z0-9\\u0980-\\u09FF]+")).filter { it.length >= 2 }
        val artistTokens = artist.lowercase()
            .split(Regex("[^a-z0-9\\u0980-\\u09FF]+"))
            .filter { it.length >= 2 }
        val avoidWords = listOf("remix", "slowed", "reverb", "8d", "cover", "live", "karaoke", "reaction", "shorts")

        val best = renderers.mapNotNull { r ->
            val vid = r.optString("videoId").takeIf { it.length == 11 } ?: return@mapNotNull null
            val rTitle = readRunsText(r.optJSONObject("title")).orEmpty().lowercase()
            val rArtist = (readRunsText(r.optJSONObject("ownerText"))
                ?: readRunsText(r.optJSONObject("longBylineText"))
                ?: "").lowercase()
            val secs = extractVideoRendererDuration(r) ?: 0
            // Skip clips/shorts under 45s or marathon compilations over 15 min when known
            if (secs in 1..44 || secs > 900) return@mapNotNull null

            var score = 0
            if (rTitle.contains(lowerTitle)) score += 12
            score += titleTokens.count { rTitle.contains(it) } * 3
            score += artistTokens.count { rTitle.contains(it) || rArtist.contains(it) } * 2
            if (rTitle.contains("official audio") || rTitle.contains("audio")) score += 4
            if (rArtist.contains("topic") || rArtist.contains("vevo")) score += 3
            for (word in avoidWords) {
                if (!lowerTitle.contains(word) && rTitle.contains(word)) {
                    score -= 4
                }
            }
            Triple(score, vid, r)
        }.maxByOrNull { it.first } ?: return null

        val r = best.third
        val vid = best.second
        val secs = extractVideoRendererDuration(r) ?: 0
        val rawThumb = extractBestThumbnail(r.optJSONObject("thumbnail"))
        return YouTubeResolvedMatch(
            videoId = vid,
            secs = secs,
            thumbnailUrl = cleanYoutubeThumbFallback(vid, rawThumb),
        )
    }

    suspend fun importPlaylistCandidate(candidate: ImportCandidate): ImportOutcome = withContext(Dispatchers.IO) {
        val pid = candidate.playlistId
        if (pid.isNullOrBlank()) {
            return@withContext ImportOutcome.Error("Could not load playlist.")
        }
        fetchYouTubePlaylist(pid, candidate.source, candidate.sourceUrl)
    }

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        videoId: String = "",
    ): String? = withContext(Dispatchers.IO) {
        val cacheKey = buildLyricsCacheKey(title, artist, videoId)
        getCachedLyrics(cacheKey)?.let { return@withContext it }

        val normalizedTitle = title
            .replace(Regex("【[^]]*】"), " ")
            .replace(Regex("\\([^)]*(official|video|audio|lyric|lyrical|hd|4k|8k|mv|visualizer|full\\s*song|full\\s*video|from\\s|remix|slowed|reverb|bass|status|cover|live|acoustic|prod\\.|music\\s*video|new\\s*song|bengali|bangla|hindi|punjabi|latest|20\\d\\d)[^)]*\\)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\[[^]]*(official|video|audio|lyric|lyrical|hd|4k|8k|mv|visualizer|full\\s*song|full\\s*video|remix|slowed|reverb|cover|live|music\\s*video|20\\d\\d)[^]]*\\]", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(ft\\.?|feat\\.?|featuring)\\b.*", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(official\\s*(music\\s*)?video|official\\s*audio|lyrical\\s*(full\\s*)?video|lyric\\s*video|full\\s*song|full\\s*video|full\\s*audio|video\\s*song|audio\\s*song|music\\s*video|hd\\s*video|4k\\s*video|8k\\s*video|whatsapp\\s*status|new\\s*(bangla|bengali|hindi|punjabi)\\s*song)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val beforePipe = normalizedTitle.substringBefore("|").substringBefore("//").substringBefore("।").trim()
        val rawDashParts = beforePipe.split(Regex("\\s*[-–—:]\\s*"), limit = 3)
            .map { it.trim(' ', '-', '–', '—', '"', '\'', '•', '·', ':') }
            .filter { it.length >= 2 && !isJunkTitlePart(it) }
        val cleanArtist = artist
            .removeSuffix(" - Topic")
            .removeSuffix(" VEVO")
            .removeSuffix(" Official")
            .removeSuffix(" Music")
            .substringBefore(",")
            .substringBefore("&")
            .substringBefore("|")
            .replace(Regex("\\b(ft\\.?|feat\\.?)\\b.*", RegexOption.IGNORE_CASE), "")
            .trim()

        val titleCandidates = buildList {
            // Prefer non-junk left part first ("Khulne Do - Full Video" -> "Khulne Do"),
            // then alternate part if two meaningful segments exist ("Artist - Song").
            rawDashParts.forEach { add(it) }
            if (beforePipe.isNotBlank() && !isJunkTitlePart(beforePipe)) add(beforePipe)
            if (normalizedTitle.isNotBlank() && !isJunkTitlePart(normalizedTitle)) add(normalizedTitle)
            val fallbackHead = title.substringBefore("|").substringBefore(" - ").trim()
            if (fallbackHead.length >= 2 && !isJunkTitlePart(fallbackHead)) add(fallbackHead)
        }.map { it.trim(' ', '-', '–', '—', '"', '\'', '•', '·', ':') }
            .filter { it.length >= 2 && !isJunkTitlePart(it) }
            .distinct()

        val artistCandidates = buildList {
            if (rawDashParts.size >= 2) {
                rawDashParts.filter { !isGenericChannelName(it) }.forEach { add(it) }
            }
            if (cleanArtist.isNotBlank() && !isGenericChannelName(cleanArtist)) {
                add(cleanArtist)
            }
        }.map { it.trim(' ', '-', '–', '—', '"', '\'') }
            .filter { it.length >= 2 && !isJunkTitlePart(it) }
            .distinct()

        val primaryTitle = titleCandidates.firstOrNull().orEmpty()
        val primaryArtist = if (cleanArtist.isNotBlank() && !isGenericChannelName(cleanArtist)) {
            cleanArtist
        } else {
            artistCandidates.firstOrNull().orEmpty()
        }

        // 1. lrclib search FIRST (fast fuzzy matching across plain & synced lyrics)
        val searchQueries = buildList {
            if (primaryTitle.isNotBlank() && primaryArtist.isNotBlank() && !primaryTitle.equals(primaryArtist, ignoreCase = true)) {
                add("$primaryTitle $primaryArtist")
            }
            titleCandidates.take(3).forEach { add(it) }
        }.distinct()

        for (q in searchQueries) {
            val searchText = fetchLyricsText("https://lrclib.net/api/search?q=${encode(q)}") ?: continue
            val arr = runCatching { JSONArray(searchText) }.getOrNull() ?: continue
            val best = pickBestLrcLibMatch(arr, titleCandidates, artistCandidates)
            if (!best.isNullOrBlank()) {
                saveCachedLyrics(cacheKey, best)
                return@withContext best
            }
        }

        // 2. lrclib exact get lookup fallback
        for (t in titleCandidates.take(2)) {
            for (a in artistCandidates.take(2)) {
                if (t.equals(a, ignoreCase = true)) continue
                val exactUrl = "https://lrclib.net/api/get?track_name=${encode(t)}&artist_name=${encode(a)}"
                val exactText = fetchLyricsText(exactUrl) ?: continue
                val exactJson = runCatching { JSONObject(exactText) }.getOrNull()
                val found = extractLrcLibLyrics(exactJson)
                if (!found.isNullOrBlank()) {
                    saveCachedLyrics(cacheKey, found)
                    return@withContext found
                }
            }
        }

        // 3. api.lyrics.ovh fallback (works well for English / global hits)
        for (t in titleCandidates.take(2)) {
            for (a in artistCandidates.take(2)) {
                if (t.equals(a, ignoreCase = true)) continue
                val url = "https://api.lyrics.ovh/v1/${encodeSegment(a)}/${encodeSegment(t)}"
                val body = fetchLyricsText(url) ?: continue
                val json = runCatching { JSONObject(body) }.getOrNull()
                val raw = json?.optString("lyrics")?.takeIf { it.isNotBlank() && it != "null" }?.trim()
                if (!raw.isNullOrBlank() && raw.length > 20) {
                    saveCachedLyrics(cacheKey, raw)
                    return@withContext raw
                }
            }
        }

        // 4. YouTube captions / timedtext fallback (covers YouTube-only, Bengali, Hindi & regional songs)
        if (videoId.length == 11) {
            val captions = fetchYouTubeCaptionsAsLyrics(videoId)
            if (!captions.isNullOrBlank()) {
                saveCachedLyrics(cacheKey, captions)
                return@withContext captions
            }
        }
        null
    }

    private fun buildLyricsCacheKey(title: String, artist: String, videoId: String): String {
        return videoId.trim().ifBlank { "${title.trim().lowercase()}|${artist.trim().lowercase()}" }
    }

    private fun loadLyricsCacheLocked(): LinkedHashMap<String, String> {
        lyricsCacheMap?.let { return it }
        val map = LinkedHashMap<String, String>(64, 0.75f, true)
        if (lyricsCacheFile.exists()) {
            runCatching {
                val json = JSONObject(lyricsCacheFile.readText())
                val keys = json.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = json.optString(k)
                    if (v.isNotBlank()) map[k] = v
                }
            }
        }
        lyricsCacheMap = map
        return map
    }

    private fun getCachedLyrics(key: String): String? {
        if (key.isBlank()) return null
        return synchronized(lyricsCacheLock) {
            loadLyricsCacheLocked()[key]
        }
    }

    private fun saveCachedLyrics(key: String, lyrics: String) {
        if (key.isBlank() || lyrics.isBlank()) return
        synchronized(lyricsCacheLock) {
            val map = loadLyricsCacheLocked()
            map[key] = lyrics
            while (map.size > 500) {
                val oldest = map.entries.iterator()
                if (oldest.hasNext()) {
                    oldest.next()
                    oldest.remove()
                } else break
            }
            runCatching {
                val json = JSONObject()
                for ((k, v) in map) json.put(k, v)
                lyricsCacheFile.writeText(json.toString())
            }
        }
    }

    private fun isJunkTitlePart(part: String): Boolean {
        val cleaned = part.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return true
        val exactJunk = setOf(
            "full video", "full song", "full audio", "official video", "official audio",
            "official music video", "music video", "lyrical", "lyrical video", "lyric video",
            "video song", "audio song", "hd", "4k", "8k", "mv", "visualizer", "promo",
            "teaser", "trailer", "jukebox", "remix", "unplugged", "status", "whatsapp status",
            "lyrics", "ost", "bgm", "slowed", "reverb", "slowed reverb", "cover", "live",
            "hd video", "4k video", "official", "audio", "video", "song", "new song",
        )
        return cleaned in exactJunk || isGenericChannelName(cleaned)
    }

    private fun isGenericChannelName(name: String): Boolean {
        val lower = name.lowercase()
        val labelWords = listOf(
            "t-series", "t series", "saregama", "svf", "zeemusic", "zee music", "zee music company",
            "sony music", "sonymusic", "yrf", "tips official", "tips music", "shemaroo",
            "speed records", "eros now", "desimelodies", "desi melodies", "voila digi",
            "g-series", "g series", "cd choice", "eagle music", "laser vision", "soundtek",
            "anupam", "jaaz multimedia", "chorki", "hoichoi", "dhruba music", "cmv",
            "records", "entertainment", "productions", "production", "official channel",
            "youtube", "audio", "lyrics", "vevo", "series", "studio", "studios",
            "media", "label", "music bangla", "bangla music", "coke studio", "company",
        )
        return labelWords.any { lower.contains(it) }
    }

    private fun pickBestLrcLibMatch(
        arr: JSONArray,
        titleCandidates: List<String>,
        artistCandidates: List<String>,
    ): String? {
        val titleTokens = titleCandidates.flatMap { it.lowercase().split(Regex("[^\\p{L}\\p{N}]+")) }
            .filter { it.length >= 2 }.toSet()
        val artistTokens = artistCandidates.flatMap { it.lowercase().split(Regex("[^\\p{L}\\p{N}]+")) }
            .filter { it.length >= 2 }.toSet()

        var bestLyrics: String? = null
        var bestScore = Int.MIN_VALUE
        val limit = minOf(arr.length(), 15)
        for (i in 0 until limit) {
            val item = arr.optJSONObject(i) ?: continue
            val lyrics = extractLrcLibLyrics(item) ?: continue
            val trackName = item.optString("trackName", "").lowercase()
            val artistName = item.optString("artistName", "").lowercase()
            val nameMatch = titleCandidates.any {
                val c = it.lowercase()
                trackName == c || trackName.contains(c) || c.contains(trackName)
            }
            val tokenOverlap = titleTokens.count { trackName.contains(it) }
            val artistOverlap = artistTokens.count { artistName.contains(it) }
            val score = (if (nameMatch) 50 else 0) + (tokenOverlap * 8) + (artistOverlap * 6) - i
            if (score > bestScore && (nameMatch || tokenOverlap > 0 || arr.length() == 1)) {
                bestScore = score
                bestLyrics = lyrics
            }
        }
        return bestLyrics
    }

    private fun fetchYouTubeCaptionsAsLyrics(videoId: String): String? {
        var captionTracks: JSONArray? = null

        // Try ANDROID_VR player response first
        val vrPayload = JSONObject().apply {
            put("videoId", videoId)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "ANDROID_VR")
                        put("clientVersion", "1.60.19")
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                    }
                )
            )
        }
        val vrResp = postJson("https://www.youtube.com/youtubei/v1/player", vrPayload, androidVrUa)
        captionTracks = vrResp?.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks")

        // Fallback: parse captionTracks from watch HTML
        if (captionTracks == null || captionTracks.length() == 0) {
            val html = fetchText("https://www.youtube.com/watch?v=$videoId", desktopUa)
            if (!html.isNullOrBlank()) {
                val m = Pattern.compile("\"captionTracks\"\\s*:\\s*(\\[.*?\\])", Pattern.DOTALL).matcher(html)
                if (m.find()) {
                    captionTracks = runCatching { JSONArray(m.group(1)) }.getOrNull()
                }
            }
        }
        if (captionTracks == null || captionTracks.length() == 0) return null

        // Pick best caption track: prefer manual (non-asr) tracks in English/Bengali/Hindi, else any
        var bestBaseUrl: String? = null
        var bestRank = -1
        for (i in 0 until captionTracks.length()) {
            val ct = captionTracks.optJSONObject(i) ?: continue
            val baseUrl = ct.optString("baseUrl").replace("\\u0026", "&").trim()
            if (baseUrl.isBlank()) continue
            val kind = ct.optString("kind", "")
            val lang = ct.optString("languageCode", "").lowercase()
            val isManual = kind != "asr"
            val rank = (if (isManual) 20 else 5) + when {
                lang.startsWith("bn") || lang.startsWith("en") || lang.startsWith("hi") -> 10
                else -> 0
            }
            if (rank > bestRank) {
                bestRank = rank
                bestBaseUrl = baseUrl
            }
        }
        val url = bestBaseUrl ?: return null

        // Fetch json3 format first
        val jsonUrl = if (url.contains("fmt=")) url else "$url&fmt=json3"
        val jsonBody = fetchText(jsonUrl, desktopUa)
        if (!jsonBody.isNullOrBlank() && jsonBody.trimStart().startsWith("{")) {
            val parsed = parseJson3Captions(jsonBody)
            if (!parsed.isNullOrBlank()) return parsed
        }

        // Fallback: XML timedtext
        val xmlBody = if (jsonBody != null && jsonBody.contains("<text")) jsonBody else fetchText(url, desktopUa)
        if (!xmlBody.isNullOrBlank()) {
            val parsed = parseXmlCaptions(xmlBody)
            if (!parsed.isNullOrBlank()) return parsed
        }
        return null
    }

    private fun parseJson3Captions(body: String): String? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val events = root.optJSONArray("events") ?: return null
        val lines = mutableListOf<String>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val segs = ev.optJSONArray("segs") ?: continue
            val sb = StringBuilder()
            for (j in 0 until segs.length()) {
                sb.append(segs.optJSONObject(j)?.optString("utf8", "").orEmpty())
            }
            val cleaned = cleanCaptionLine(sb.toString())
            if (cleaned.isNotBlank() && lines.lastOrNull() != cleaned) {
                lines.add(cleaned)
            }
        }
        val joined = lines.joinToString("\n").trim()
        return joined.takeIf { it.length >= 25 }
    }

    private fun parseXmlCaptions(xml: String): String? {
        val m = Pattern.compile("<text[^>]*>(.*?)</text>", Pattern.DOTALL).matcher(xml)
        val lines = mutableListOf<String>()
        while (m.find()) {
            val raw = m.group(1).orEmpty()
            val cleaned = cleanCaptionLine(raw)
            if (cleaned.isNotBlank() && lines.lastOrNull() != cleaned) {
                lines.add(cleaned)
            }
        }
        val joined = lines.joinToString("\n").trim()
        return joined.takeIf { it.length >= 25 }
    }

    private fun cleanCaptionLine(raw: String): String {
        val decoded = decodeHtmlEntities(raw)
            .replace(Regex("<[^>]+>"), " ")
            .replace("♪", "")
            .replace("♫", "")
            .replace(Regex("\\[(music|applause|laughter|instrumental|cheering|singing|গান|মিউজিক|সঙ্গীত).*?]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return decoded
    }

    private fun decodeHtmlEntities(text: String): String {
        var out = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        out = Regex("&#(\\d+);").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0xFFFF) code.toChar().toString() else m.value
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0xFFFF) code.toChar().toString() else m.value
        }
        return out
    }

    private fun extractLrcLibLyrics(obj: JSONObject?): String? {
        if (obj == null) return null
        val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        if (!plain.isNullOrBlank()) return plain.trim()
        return stripLrcTimestamps(obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" })
    }

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value.trim(), "UTF-8").replace("+", "%20")

    private fun stripLrcTimestamps(synced: String?): String? {
        if (synced.isNullOrBlank()) return null
        return synced.lines()
            .map { it.replace(Regex("^\\[\\d+:\\d+(?:\\.\\d+)?]\\s*"), "").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .takeIf { it.isNotBlank() }
    }

    suspend fun resolveDirectAudio(videoId: String, qualityIndex: Int = 0): DirectAudioResult = withContext(Dispatchers.IO) {
        data class ClientSpec(val ua: String, val clientJson: JSONObject)

        val clients = listOf(
            ClientSpec(
                ua = androidVrUa,
                clientJson = JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.60.19")
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("androidSdkVersion", 32)
                },
            ),
            ClientSpec(
                ua = "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)",
                clientJson = JSONObject().apply {
                    put("clientName", "IOS")
                    put("clientVersion", "19.45.4")
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.1.0.22B83")
                    put("hl", "en")
                    put("gl", "US")
                },
            ),
            ClientSpec(
                ua = "com.google.android.youtube/19.44.38 (Linux; U; Android 14; en_US) gzip",
                clientJson = JSONObject().apply {
                    put("clientName", "ANDROID")
                    put("clientVersion", "19.44.38")
                    put("androidSdkVersion", 34)
                    put("hl", "en")
                    put("gl", "US")
                },
            ),
        )

        var bestDuration: Int? = null
        for (spec in clients) {
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                put("context", JSONObject().put("client", spec.clientJson))
            }
            val resp = postJson("https://www.youtube.com/youtubei/v1/player", payload, spec.ua) ?: continue
            val status = resp.optJSONObject("playabilityStatus")?.optString("status")
            val duration = resp.optJSONObject("videoDetails")?.optString("lengthSeconds")?.toIntOrNull()
            if (duration != null && duration > 0) bestDuration = duration
            if (status == "OK") {
                val url = pickBestAudioUrl(resp.optJSONObject("streamingData"), qualityIndex)
                if (!url.isNullOrBlank()) {
                    return@withContext DirectAudioResult(url, spec.ua, bestDuration)
                }
            }
        }
        DirectAudioResult(null, androidVrUa, bestDuration ?: fetchAccurateDuration(videoId, null, null))
    }

    private fun pickBestAudioUrl(streamingData: JSONObject?, qualityIndex: Int): String? {
        if (streamingData == null) return null
        val adaptive = streamingData.optJSONArray("adaptiveFormats")
        data class AudioCandidate(val url: String, val isMp4Aac: Boolean, val bitrate: Int)
        val candidates = buildList {
            if (adaptive != null) {
                for (i in 0 until adaptive.length()) {
                    val fmt = adaptive.optJSONObject(i) ?: continue
                    val mime = fmt.optString("mimeType")
                    val url = fmt.optString("url")
                    if (!mime.startsWith("audio/") || url.isBlank()) continue
                    add(AudioCandidate(url, mime.contains("audio/mp4"), fmt.optInt("bitrate", 0)))
                }
            }
        }
        if (candidates.isNotEmpty()) {
            // Prefer MP4/AAC because Android MediaPlayer plays/seeks AAC-in-MP4 with zero crackling
            val mp4Only = candidates.filter { it.isMp4Aac }
            val pool = if (mp4Only.isNotEmpty()) mp4Only else candidates
            val chosen = when (qualityIndex) {
                1 -> pool.maxByOrNull { it.bitrate } // Highest bitrate AAC
                2 -> pool.filter { it.bitrate >= 40_000 }.minByOrNull { it.bitrate }
                    ?: pool.minByOrNull { it.bitrate } // Data saver
                else -> pool.filter { it.bitrate in 96_000..160_000 }.maxByOrNull { it.bitrate }
                    ?: pool.maxByOrNull { it.bitrate } // Stable high quality
            }
            if (chosen != null) return chosen.url
        }
        val muxed = streamingData.optJSONArray("formats") ?: return null
        for (i in 0 until muxed.length()) {
            val url = muxed.optJSONObject(i)?.optString("url")
            if (!url.isNullOrBlank()) return url
        }
        return null
    }

    private fun isHttpUrl(input: String): Boolean {
        val lower = input.lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("spotify:")
    }

    private fun isYouTubeUrl(input: String): Boolean {
        val lower = input.lowercase()
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    private fun importYouTubeUrl(url: String, preferPlaylist: Boolean = false): ImportOutcome {
        val normalizedUrl = url
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u003f", "?")
            .replace("\\/", "/")
            .trim()
        val detectedSource = if (normalizedUrl.contains("music.youtube.com", ignoreCase = true)) {
            ImportSource.YOUTUBE_MUSIC
        } else {
            ImportSource.YOUTUBE
        }

        val videoId = extractYouTubeVideoId(normalizedUrl)
        val playlistId = extractYouTubePlaylistId(normalizedUrl)
        val isDedicatedPlaylistUrl = normalizedUrl.contains("/playlist", ignoreCase = true)

        // Only import as a full playlist when the link is explicitly a playlist page,
        // there is no specific videoId, or the caller explicitly requested playlist import.
        val shouldImportPlaylist = playlistId != null && (preferPlaylist || isDedicatedPlaylistUrl || videoId == null)
        if (shouldImportPlaylist && playlistId != null) {
            val playlistOutcome = fetchYouTubePlaylist(playlistId, detectedSource, normalizedUrl, seedVideoId = videoId)
            if (playlistOutcome is ImportOutcome.TracksImported) {
                return playlistOutcome
            }
            if (videoId == null) {
                return playlistOutcome
            }
        }

        if (videoId == null) {
            return ImportOutcome.Error("Could not find a valid song or playlist in this link.")
        }

        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
        val oembed = fetchJson("https://www.youtube.com/oembed?url=${encode(canonicalUrl)}&format=json")
        val vrDetails = if (oembed == null) fetchVideoDetailsFromPlayer(videoId) else null

        if (oembed == null && vrDetails == null) {
            return ImportOutcome.Error("Could not load song details. Check your network connection.")
        }

        val rawTitle = oembed?.optString("title")?.takeIf { it.isNotBlank() }
            ?: vrDetails?.optString("title")?.takeIf { it.isNotBlank() }
            ?: "Track"
        val rawAuthor = (oembed?.optString("author_name")?.takeIf { it.isNotBlank() }
            ?: vrDetails?.optString("author")?.takeIf { it.isNotBlank() }
            ?: detectedSource.label)
            .removeSuffix(" - Topic")
            .trim()
        val oembedThumb = oembed?.optString("thumbnail_url").orEmpty()
            .ifBlank { extractBestThumbnail(vrDetails?.optJSONObject("thumbnail")).orEmpty() }
        val thumb = resolveHighResVideoThumbnail(videoId, oembedThumb)
        val vrDuration = vrDetails?.optString("lengthSeconds")?.toIntOrNull()?.takeIf { it > 0 }
        val duration = vrDuration ?: fetchAccurateDuration(videoId, rawTitle, rawAuthor) ?: 0

        val id = UUID.randomUUID().toString()
        val track = Track(
            id = id,
            title = rawTitle,
            artist = rawAuthor,
            album = detectedSource.label,
            secs = duration,
            thumbnailUrl = thumb,
            videoId = videoId,
            source = detectedSource,
            sourceUrl = canonicalUrl,
            tint = SpotiflyPalette.tintForKey(id),
        )
        return ImportOutcome.TracksImported(listOf(track))
    }

    private fun fetchVideoDetailsFromPlayer(videoId: String): JSONObject? {
        val playerPayload = JSONObject().apply {
            put("videoId", videoId)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "ANDROID_VR")
                        put("clientVersion", "1.60.19")
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                    }
                )
            )
        }
        return postJson("https://www.youtube.com/youtubei/v1/player", playerPayload, androidVrUa)
            ?.optJSONObject("videoDetails")
    }

    private fun fetchYouTubePlaylist(
        playlistId: String,
        source: ImportSource,
        sourceUrl: String,
        seedVideoId: String? = null,
    ): ImportOutcome {
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        val webClient = JSONObject().apply {
            put("clientName", "WEB")
            put("clientVersion", "2.20241126.01.00")
            put("hl", "en")
            put("gl", "US")
        }
        val webPayload = JSONObject().apply {
            put("browseId", browseId)
            put("context", JSONObject().put("client", webClient))
        }

        var bestResult: ImportOutcome.TracksImported? = null
        var firstAlert: String? = null

        fun consider(candidate: ImportOutcome.TracksImported?) {
            if (candidate == null) return
            if (bestResult == null || candidate.tracks.size > bestResult!!.tracks.size) {
                bestResult = candidate
            }
        }

        fun fetchWithContinuations(
            initialRoot: JSONObject,
            endpointUrl: String,
            clientObj: JSONObject,
        ): ImportOutcome.TracksImported? {
            val combined = mutableListOf<Track>()
            val seen = mutableSetOf<String>()
            var title = extractPlaylistTitle(initialRoot)
            var currentRoot: JSONObject? = initialRoot
            var pages = 0

            while (currentRoot != null && pages < 4) {
                val parsed = parsePlaylistFromRoot(currentRoot, source, sourceUrl, titleHint = title)
                if (parsed != null) {
                    if (title == "Imported Playlist" && !parsed.playlistName.isNullOrBlank()) {
                        title = parsed.playlistName
                    }
                    parsed.tracks.forEach { t ->
                        if (seen.add(t.videoId)) combined.add(t.copy(album = title))
                    }
                }
                val token = extractContinuationToken(currentRoot)
                if (token.isNullOrBlank() || combined.size >= 250) break
                val contPayload = JSONObject().apply {
                    put("continuation", token)
                    put("context", JSONObject().put("client", clientObj))
                }
                currentRoot = postJson(endpointUrl, contPayload, desktopUa)
                pages += 1
            }
            if (combined.isEmpty()) return null
            return ImportOutcome.TracksImported(tracks = combined, playlistName = title)
        }

        // Try 1: YouTube WEB /youtubei/v1/browse (+ continuations for big playlists)
        val browseJson = postJson("https://www.youtube.com/youtubei/v1/browse", webPayload, desktopUa)
        if (browseJson != null) {
            firstAlert = firstAlert ?: extractPlaylistErrorAlert(browseJson)
            consider(fetchWithContinuations(browseJson, "https://www.youtube.com/youtubei/v1/browse", webClient))
        }

        // Try 2: Desktop playlist HTML page (if browse returned 0 or only 1 song)
        if ((bestResult?.tracks?.size ?: 0) <= 1) {
            val html = fetchText("https://www.youtube.com/playlist?list=$playlistId", desktopUa)
            if (html != null) {
                val jsonStr = extractYtInitialData(html)
                if (jsonStr != null) {
                    val root = runCatching { JSONObject(jsonStr) }.getOrNull()
                    if (root != null) {
                        firstAlert = firstAlert ?: extractPlaylistErrorAlert(root)
                        consider(fetchWithContinuations(root, "https://www.youtube.com/youtubei/v1/browse", webClient))
                    }
                }
            }
        }

        // Try 3: Mix / Watch queue via /youtubei/v1/next (handles RD... mixes & watch+list links)
        if ((bestResult?.tracks?.size ?: 0) <= 1) {
            val nextPayload = JSONObject().apply {
                put("playlistId", playlistId)
                if (!seedVideoId.isNullOrBlank()) put("videoId", seedVideoId)
                put("context", JSONObject().put("client", webClient))
            }
            val nextJson = postJson("https://www.youtube.com/youtubei/v1/next", nextPayload, desktopUa)
            if (nextJson != null) {
                consider(fetchWithContinuations(nextJson, "https://www.youtube.com/youtubei/v1/next", webClient))
            }
        }

        // Try 4: YouTube Music WEB_REMIX /youtubei/v1/browse (albums/playlists on music.youtube.com)
        if ((bestResult?.tracks?.size ?: 0) <= 1) {
            val remixClient = JSONObject().apply {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20241126.01.00")
                put("hl", "en")
                put("gl", "US")
            }
            val remixPayload = JSONObject().apply {
                put("browseId", browseId)
                put("context", JSONObject().put("client", remixClient))
            }
            val remixJson = postJson("https://music.youtube.com/youtubei/v1/browse", remixPayload, desktopUa)
            if (remixJson != null) {
                consider(fetchWithContinuations(remixJson, "https://music.youtube.com/youtubei/v1/browse", remixClient))
            }
        }

        bestResult?.let { return it }
        if (firstAlert != null) return ImportOutcome.Error(firstAlert!!)
        return ImportOutcome.Error("Could not load this playlist. Make sure the playlist is Public or Unlisted.")
    }

    private fun extractContinuationToken(root: JSONObject): String? {
        val contItems = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "continuationItemRenderer", contItems, maxCount = 4)
        for (c in contItems) {
            val token = c.optJSONObject("continuationEndpoint")
                ?.optJSONObject("continuationCommand")
                ?.optString("token")
                ?.takeIf { it.isNotBlank() }
            if (token != null) return token
        }
        val nextData = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "nextContinuationData", nextData, maxCount = 2)
        for (n in nextData) {
            val token = n.optString("continuation").takeIf { it.isNotBlank() }
            if (token != null) return token
        }
        return null
    }

    private fun extractPlaylistErrorAlert(root: JSONObject): String? {
        val alerts = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "alertRenderer", alerts, maxCount = 5)
        collectObjectsByKey(root, "alertWithButtonRenderer", alerts, maxCount = 5)
        for (a in alerts) {
            val msg = readRunsText(a.optJSONObject("text")) ?: continue
            if (msg.contains("private", ignoreCase = true) ||
                msg.contains("does not exist", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true)
            ) {
                return "This playlist is private or unavailable. Set it to Public or Unlisted to import."
            }
        }
        return null
    }

    private fun parsePlaylistFromRoot(
        root: JSONObject,
        source: ImportSource,
        sourceUrl: String,
        titleHint: String? = null,
    ): ImportOutcome.TracksImported? {
        val extractedTitle = extractPlaylistTitle(root)
        val playlistTitle = if (extractedTitle == "Imported Playlist" && !titleHint.isNullOrBlank()) {
            titleHint
        } else extractedTitle
        val tracks = mutableListOf<Track>()
        val seenVideoIds = mutableSetOf<String>()

        fun addClassicRenderers(renderers: List<JSONObject>) {
            for (r in renderers) {
                val vid = r.optString("videoId")
                if (vid.length != 11 || !seenVideoIds.add(vid)) continue
                val title = readRunsText(r.optJSONObject("title"))
                    ?: readRunsText(r.optJSONObject("headline"))
                    ?: "Track"
                val artist = (readRunsText(r.optJSONObject("shortBylineText"))
                    ?: readRunsText(r.optJSONObject("longBylineText"))
                    ?: readRunsText(r.optJSONObject("ownerText"))
                    ?: source.label)
                    .removeSuffix(" - Topic")
                val secs = r.optString("lengthSeconds").toIntOrNull()
                    ?: parseDurationLabel(readRunsText(r.optJSONObject("lengthText")))
                    ?: 0
                val thumbRaw = extractBestThumbnail(r.optJSONObject("thumbnail"))
                val id = UUID.randomUUID().toString()
                tracks.add(
                    Track(
                        id = id,
                        title = title,
                        artist = artist,
                        album = playlistTitle,
                        secs = secs,
                        thumbnailUrl = cleanYoutubeThumbFallback(vid, thumbRaw),
                        videoId = vid,
                        source = source,
                        sourceUrl = sourceUrl,
                        tint = SpotiflyPalette.tintForKey(id),
                    )
                )
            }
        }

        // 1. Classic playlistVideoRenderer / playlistPanelVideoRenderer (most complete for real playlists)
        val panelAndList = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "playlistVideoRenderer", panelAndList, maxCount = 250)
        collectObjectsByKey(root, "playlistPanelVideoRenderer", panelAndList, maxCount = 250)
        addClassicRenderers(panelAndList)

        // 2. Modern YouTube lockupViewModel
        val lockups = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "lockupViewModel", lockups, maxCount = 250)
        for (l in lockups) {
            val contentType = l.optString("contentType")
            if (contentType == "LOCKUP_CONTENT_TYPE_PLAYLIST") continue
            val vid = l.optString("contentId")
            if (vid.length != 11 || !seenVideoIds.add(vid)) continue

            val lockupMeta = l.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
            val title = lockupMeta?.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
                ?: continue
            val artist = extractLockupArtist(lockupMeta) ?: source.label
            val thumbView = l.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
            val secs = extractLockupDurationSecs(thumbView) ?: 0
            val thumbRaw = extractBestSourceUrl(thumbView?.optJSONObject("image"))
            val thumb = cleanYoutubeThumbFallback(vid, thumbRaw)

            val id = UUID.randomUUID().toString()
            tracks.add(
                Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = playlistTitle,
                    secs = secs,
                    thumbnailUrl = thumb,
                    videoId = vid,
                    source = source,
                    sourceUrl = sourceUrl,
                    tint = SpotiflyPalette.tintForKey(id),
                )
            )
        }

        // 3. YouTube Music musicResponsiveListItemRenderer fallback
        if (tracks.isEmpty()) {
            val ytMusicItems = mutableListOf<JSONObject>()
            collectObjectsByKey(root, "musicResponsiveListItemRenderer", ytMusicItems, maxCount = 250)
            for (item in ytMusicItems) {
                val vid = item.optJSONObject("playlistItemData")?.optString("videoId")
                    ?: item.optJSONObject("overlay")
                        ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                        ?.optJSONObject("content")
                        ?.optJSONObject("musicPlayButtonRenderer")
                        ?.optJSONObject("playNavigationEndpoint")
                        ?.optJSONObject("watchEndpoint")
                        ?.optString("videoId")
                    ?: ""
                if (vid.length != 11 || !seenVideoIds.add(vid)) continue

                val cols = item.optJSONArray("flexColumns")
                val title = cols?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
                    ?.let { readRunsText(it) }
                    ?.takeIf { it.isNotBlank() } ?: "Track"
                val artist = cols?.optJSONObject(1)
                    ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                    ?.optJSONObject("text")
                    ?.let { readRunsText(it) }
                    ?.split(" • ")
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() } ?: source.label
                val thumbRaw = extractBestThumbnail(
                    item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")
                )
                val fixedCols = item.optJSONArray("fixedColumns")
                val durLabel = fixedCols?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
                    ?.optJSONObject("text")
                    ?.let { readRunsText(it) }
                val secs = parseDurationLabel(durLabel) ?: 0

                val id = UUID.randomUUID().toString()
                tracks.add(
                    Track(
                        id = id,
                        title = title,
                        artist = artist,
                        album = playlistTitle,
                        secs = secs,
                        thumbnailUrl = cleanYoutubeThumbFallback(vid, thumbRaw),
                        videoId = vid,
                        source = source,
                        sourceUrl = sourceUrl,
                        tint = SpotiflyPalette.tintForKey(id),
                    )
                )
            }
        }

        // 4. Mobile YouTube / compact fallback renderers
        if (tracks.isEmpty()) {
            val mobileRenderers = mutableListOf<JSONObject>()
            collectObjectsByKey(root, "videoWithContextRenderer", mobileRenderers, maxCount = 250)
            collectObjectsByKey(root, "compactVideoRenderer", mobileRenderers, maxCount = 250)
            addClassicRenderers(mobileRenderers)
        }

        if (tracks.isEmpty()) return null
        return ImportOutcome.TracksImported(tracks = tracks, playlistName = playlistTitle)
    }

    private fun extractPlaylistTitle(root: JSONObject): String {
        val metaTitle = root.optJSONObject("metadata")
            ?.optJSONObject("playlistMetadataRenderer")
            ?.optString("title")
            ?.takeIf { it.isNotBlank() }
        if (metaTitle != null) return metaTitle

        val headers = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "playlistHeaderRenderer", headers, maxCount = 2)
        for (h in headers) {
            val t = readRunsText(h.optJSONObject("title"))
            if (!t.isNullOrBlank()) return t
        }

        val panelHeaders = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "playlistPanelRenderer", panelHeaders, maxCount = 2)
        for (p in panelHeaders) {
            val t = p.optString("title").takeIf { it.isNotBlank() }
                ?: readRunsText(p.optJSONObject("titleText"))
            if (!t.isNullOrBlank()) return t
        }

        return "Imported Playlist"
    }

    private fun extractLockupArtist(lockupMeta: JSONObject?): String? {
        val rows = lockupMeta?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows") ?: return null
        for (i in 0 until rows.length()) {
            val parts = rows.optJSONObject(i)?.optJSONArray("metadataParts") ?: continue
            val text = parts.optJSONObject(0)?.optJSONObject("text")?.optString("content")
            if (!text.isNullOrBlank() && !text.equals("Playlist", ignoreCase = true)) {
                return text.removeSuffix(" - Topic")
            }
        }
        return null
    }

    private fun extractLockupDurationSecs(thumbView: JSONObject?): Int? {
        val overlays = thumbView?.optJSONArray("overlays") ?: return null
        for (i in 0 until overlays.length()) {
            val o = overlays.optJSONObject(i) ?: continue
            val bottom = o.optJSONObject("thumbnailBottomOverlayViewModel")
            if (bottom != null) {
                val badges = bottom.optJSONArray("badges") ?: continue
                for (j in 0 until badges.length()) {
                    val text = badges.optJSONObject(j)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text")
                    val parsed = parseDurationLabel(text)
                    if (parsed != null) return parsed
                }
            }
            val badgeModel = o.optJSONObject("thumbnailOverlayBadgeViewModel")
            if (badgeModel != null) {
                val badges = badgeModel.optJSONArray("thumbnailBadges") ?: continue
                for (j in 0 until badges.length()) {
                    val text = badges.optJSONObject(j)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text")
                    val parsed = parseDurationLabel(text)
                    if (parsed != null) return parsed
                }
            }
        }
        return null
    }

    private fun extractBestSourceUrl(imageObj: JSONObject?): String? {
        val sources = imageObj?.optJSONArray("sources") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until sources.length()) {
            val item = sources.optJSONObject(i) ?: continue
            val u = item.optString("url")
            val w = item.optInt("width", 0)
            if (u.isNotBlank() && w >= bestWidth) {
                bestWidth = w
                bestUrl = u
            }
        }
        return bestUrl
    }

    private fun searchYouTubeTracksAndPlaylists(query: String): ImportOutcome {
        val html = fetchText("https://www.youtube.com/results?search_query=${encode(query)}", desktopUa)
            ?: return ImportOutcome.Error("Could not search right now. Check your connection.")
        val jsonStr = extractYtInitialData(html)
            ?: return ImportOutcome.Error("No results found for \"$query\".")
        val root = runCatching { JSONObject(jsonStr) }.getOrNull()
            ?: return ImportOutcome.Error("No results found for \"$query\".")

        val playlistCandidates = mutableListOf<ImportCandidate>()
        val seenPlaylists = mutableSetOf<String>()

        // Modern playlist results use lockupViewModel
        val lockups = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "lockupViewModel", lockups, maxCount = 12)
        for (l in lockups) {
            if (playlistCandidates.size >= 4) break
            if (l.optString("contentType") != "LOCKUP_CONTENT_TYPE_PLAYLIST") continue
            val pid = l.optString("contentId")
            if (pid.isBlank() || !seenPlaylists.add(pid)) continue

            val lockupMeta = l.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
            val title = lockupMeta?.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() }
                ?: continue
            val author = extractLockupArtist(lockupMeta) ?: "Playlist"

            val primaryThumb = l.optJSONObject("contentImage")
                ?.optJSONObject("collectionThumbnailViewModel")
                ?.optJSONObject("primaryThumbnail")
                ?.optJSONObject("thumbnailViewModel")
            val thumbUrl = extractBestSourceUrl(primaryThumb?.optJSONObject("image")) ?: ""
            val badgeText = primaryThumb?.optJSONArray("overlays")
                ?.optJSONObject(0)
                ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                ?.optJSONArray("thumbnailBadges")
                ?.optJSONObject(0)
                ?.optJSONObject("thumbnailBadgeViewModel")
                ?.optString("text")
            val count = Regex("(\\d+)").find(badgeText ?: "")?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

            playlistCandidates.add(
                ImportCandidate(
                    videoId = "pl_$pid",
                    title = title,
                    artist = author,
                    album = title,
                    secs = 0,
                    thumbnailUrl = upgradeGoogleThumbSize(thumbUrl),
                    source = ImportSource.YOUTUBE,
                    sourceUrl = "https://www.youtube.com/playlist?list=$pid",
                    isPlaylist = true,
                    playlistId = pid,
                    songCount = count,
                )
            )
        }

        // Legacy playlistRenderer fallback
        if (playlistCandidates.isEmpty()) {
            val playlistRenderers = mutableListOf<JSONObject>()
            collectObjectsByKey(root, "playlistRenderer", playlistRenderers, maxCount = 4)
            for (r in playlistRenderers) {
                val pid = r.optString("playlistId")
                if (pid.isBlank() || !seenPlaylists.add(pid)) continue
                val title = readRunsText(r.optJSONObject("title")) ?: continue
                val author = (readRunsText(r.optJSONObject("longBylineText"))
                    ?: readRunsText(r.optJSONObject("shortBylineText"))
                    ?: "Playlist")
                    .removeSuffix(" - Topic")
                val count = r.optString("videoCount").toIntOrNull() ?: 0
                val rawThumb = extractBestThumbnail(r.optJSONObject("thumbnailRenderer")?.optJSONObject("playlistVideoThumbnailRenderer")?.optJSONObject("thumbnail"))
                    ?: extractBestThumbnail(r.optJSONArray("thumbnails")?.optJSONObject(0))
                    ?: ""
                playlistCandidates.add(
                    ImportCandidate(
                        videoId = "pl_$pid",
                        title = title,
                        artist = author,
                        album = title,
                        secs = 0,
                        thumbnailUrl = upgradeGoogleThumbSize(rawThumb),
                        source = ImportSource.YOUTUBE,
                        sourceUrl = "https://www.youtube.com/playlist?list=$pid",
                        isPlaylist = true,
                        playlistId = pid,
                        songCount = count,
                    )
                )
            }
        }

        val videoRenderers = mutableListOf<JSONObject>()
        collectObjectsByKey(root, "videoRenderer", videoRenderers, maxCount = 10)
        val songCandidates = videoRenderers.mapNotNull { r ->
            val vid = r.optString("videoId")
            if (vid.isBlank()) return@mapNotNull null
            val title = readRunsText(r.optJSONObject("title")) ?: return@mapNotNull null
            val artist = (readRunsText(r.optJSONObject("ownerText"))
                ?: readRunsText(r.optJSONObject("longBylineText"))
                ?: ImportSource.YOUTUBE.label)
                .removeSuffix(" - Topic")
            val secs = extractVideoRendererDuration(r) ?: 0
            val rawThumb = extractBestThumbnail(r.optJSONObject("thumbnail"))
            ImportCandidate(
                videoId = vid,
                title = title,
                artist = artist,
                album = ImportSource.YOUTUBE.label,
                secs = secs,
                thumbnailUrl = cleanYoutubeThumbFallback(vid, rawThumb),
                source = ImportSource.YOUTUBE,
                sourceUrl = "https://www.youtube.com/watch?v=$vid",
            )
        }

        val combined = playlistCandidates + songCandidates
        if (combined.isEmpty()) {
            return ImportOutcome.Error("No songs or playlists found for \"$query\".")
        }
        return ImportOutcome.SearchResults(combined)
    }

    private fun extractVideoRendererDuration(r: JSONObject): Int? {
        val direct = parseDurationLabel(readRunsText(r.optJSONObject("lengthText")))
        if (direct != null) return direct

        val overlays = r.optJSONArray("thumbnailOverlays") ?: return null
        for (i in 0 until overlays.length()) {
            val timeText = overlays.optJSONObject(i)
                ?.optJSONObject("thumbnailOverlayTimeStatusRenderer")
                ?.optJSONObject("text")
            val parsed = parseDurationLabel(readRunsText(timeText))
            if (parsed != null) return parsed
        }
        return null
    }

    private fun fetchAccurateDuration(
        videoId: String,
        titleHint: String?,
        artistHint: String?,
    ): Int? {
        // 1. Try ANDROID_VR player metadata
        val playerPayload = JSONObject().apply {
            put("videoId", videoId)
            put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject().apply {
                        put("clientName", "ANDROID_VR")
                        put("clientVersion", "1.60.19")
                        put("deviceMake", "Oculus")
                        put("deviceModel", "Quest 3")
                        put("osName", "Android")
                        put("osVersion", "12L")
                        put("androidSdkVersion", 32)
                    }
                )
            )
        }
        val playerJson = postJson("https://www.youtube.com/youtubei/v1/player", playerPayload, androidVrUa)
        val vrSecs = playerJson?.optJSONObject("videoDetails")?.optString("lengthSeconds")?.toIntOrNull()
        if (vrSecs != null && vrSecs > 0) return vrSecs

        // 2. Try desktop watch page lengthSeconds / approxDurationMs
        val watchHtml = fetchText("https://www.youtube.com/watch?v=$videoId", desktopUa)
        if (watchHtml != null) {
            val lenSec = Regex("\"lengthSeconds\":\"(\\d+)\"").find(watchHtml)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (lenSec != null && lenSec > 0) return lenSec
            val approxMs = Regex("\"approxDurationMs\":\"(\\d+)\"").find(watchHtml)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (approxMs != null && approxMs > 0L) return (approxMs / 1000L).toInt()
        }

        // 3. Fallback: YouTube search for the videoId or title+artist -> read videoRenderer lengthText
        val queries = listOfNotNull(
            videoId,
            if (!titleHint.isNullOrBlank()) "$titleHint ${artistHint.orEmpty()}".trim() else null,
        )
        for (q in queries) {
            val sh = fetchText("https://www.youtube.com/results?search_query=${encode(q)}", desktopUa) ?: continue
            val jsonStr = extractYtInitialData(sh) ?: continue
            val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: continue
            val vrs = mutableListOf<JSONObject>()
            collectObjectsByKey(root, "videoRenderer", vrs, maxCount = 6)
            val exact = vrs.firstOrNull { it.optString("videoId") == videoId } ?: vrs.firstOrNull()
            val parsed = exact?.let { extractVideoRendererDuration(it) }
            if (parsed != null && parsed > 0) return parsed
        }
        return null
    }

    private fun resolveHighResVideoThumbnail(videoId: String, fallbackUrl: String): String {
        val candidates = listOf(
            "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            "https://i.ytimg.com/vi/$videoId/sddefault.jpg",
        )
        for (url in candidates) {
            if (headOk(url)) return url
        }
        return cleanYoutubeThumbFallback(videoId, fallbackUrl)
    }

    private fun cleanYoutubeThumbFallback(videoId: String, rawUrl: String?): String {
        val cleaned = rawUrl?.substringBefore("?")?.takeIf { it.isNotBlank() }
        if (cleaned != null) return upgradeGoogleThumbSize(cleaned)
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    private fun upgradeGoogleThumbSize(url: String): String {
        if (url.contains("googleusercontent.com") || url.contains("ggpht.com")) {
            return url.replace(Regex("=w\\d+-h\\d+[^\"&]*"), "=w720-h720-l90-rj")
                .replace(Regex("=s\\d+[^\"&]*"), "=s720")
        }
        return url
    }

    private fun extractBestThumbnail(thumbnailObj: JSONObject?): String? {
        val arr = thumbnailObj?.optJSONArray("thumbnails") ?: return null
        if (arr.length() == 0) return null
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

    private fun headOk(url: String): Boolean {
        return runCatching {
            val req = Request.Builder().url(url).head().build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun extractYouTubeVideoId(url: String): String? {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val vParam = parsed?.getQueryParameter("v")
        if (!vParam.isNullOrBlank() && vParam.length == 11) return vParam

        val patterns = listOf(
            "[?&]v=([a-zA-Z0-9_-]{11})",
            "youtu\\.be/([a-zA-Z0-9_-]{11})",
            "youtube\\.com/shorts/([a-zA-Z0-9_-]{11})",
            "youtube\\.com/embed/([a-zA-Z0-9_-]{11})",
            "youtube\\.com/live/([a-zA-Z0-9_-]{11})",
        )
        for (p in patterns) {
            val m = Pattern.compile(p).matcher(url)
            if (m.find()) return m.group(1)
        }
        return null
    }

    private fun extractYouTubePlaylistId(url: String): String? {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val qParam = parsed?.getQueryParameter("list")?.takeIf { it.isNotBlank() }
        if (qParam != null) return qParam
        val m = Pattern.compile("[?&]list=([a-zA-Z0-9_-]+)").matcher(url)
        return if (m.find()) m.group(1) else null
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
                    if (braceCount == 0) {
                        return html.substring(startIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun collectObjectsByKey(
        node: Any?,
        targetKey: String,
        out: MutableList<JSONObject>,
        maxCount: Int = 30,
    ) {
        if (out.size >= maxCount) return
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    node.optJSONObject(targetKey)?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != targetKey) {
                        collectObjectsByKey(node.opt(key), targetKey, out, maxCount)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectObjectsByKey(node.opt(i), targetKey, out, maxCount)
                }
            }
        }
    }

    private fun readRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text") ?: "")
        }
        return sb.toString().ifBlank { null }
    }

    private fun parseDurationLabel(label: String?): Int? {
        if (label.isNullOrBlank()) return null
        val parts = label.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private fun fetchJson(url: String): JSONObject? {
        val text = fetchText(url, desktopUa) ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun postJson(url: String, payload: JSONObject, ua: String): JSONObject? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: return@use null
                    JSONObject(body)
                } else null
            }
        }.getOrNull()
    }

    private fun fetchText(url: String, ua: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun fetchLyricsText(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", lyricsUa)
                .header("Lrclib-Client", lyricsUa)
                .header("Accept", "application/json")
                .build()
            lyricsClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 1) return@withContext emptyList()
        com.example.data.repository.YtMusicRepository.searchSuggestions(cleaned)
            .getOrDefault(emptyList())
            .map { it.text }
    }

    private fun collectSuggestions(node: Any?, out: MutableSet<String>) {
        if (out.size >= 8 || node == null) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("searchSuggestionRenderer")
                    ?: node.optJSONObject("historySuggestionRenderer")
                if (renderer != null) {
                    val runs = renderer.optJSONObject("suggestion")?.optJSONArray("runs")
                    if (runs != null) {
                        val sb = StringBuilder()
                        for (i in 0 until runs.length()) {
                            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
                        }
                        val text = sb.toString().trim()
                        if (text.isNotEmpty()) out.add(text)
                    } else {
                        val q = renderer.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("searchEndpoint")
                            ?.optString("query", "")
                            ?.trim()
                        if (!q.isNullOrEmpty()) out.add(q)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < 8) {
                    collectSuggestions(node.opt(keys.next()), out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= 8) break
                    collectSuggestions(node.opt(i), out)
                }
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
