package com.example.data

import com.example.model.ImportSource
import com.example.model.SpotiflyPalette
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.regex.Pattern

internal data class SpotifyResource(
    val type: String, // "track", "playlist", "album"
    val id: String,
    val canonicalUrl: String,
)

internal data class SpotifyTrackMeta(
    val title: String,
    val artist: String,
    val album: String,
    val secs: Int,
    val coverUrl: String,
    val sourceUrl: String,
)

internal data class YouTubeResolvedMatch(
    val videoId: String,
    val secs: Int,
    val thumbnailUrl: String,
)

internal object SpotifyImportHelper {
    private val resourceRegex = Regex(
        "open\\.spotify\\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?(track|playlist|album)/([A-Za-z0-9]{15,30})",
        RegexOption.IGNORE_CASE,
    )
    private val uriRegex = Regex(
        "^spotify:(track|playlist|album):([A-Za-z0-9]{15,30})$",
        RegexOption.IGNORE_CASE,
    )
    private val nextDataRegex = Pattern.compile(
        "<script[^>]*id=[\"']__NEXT_DATA__[\"'][^>]*>(.*?)</script>",
        Pattern.DOTALL or Pattern.CASE_INSENSITIVE,
    )

    fun isSpotifyUrl(input: String): Boolean {
        val lower = input.trim().lowercase()
        return lower.startsWith("spotify:") ||
            lower.contains("open.spotify.com/") ||
            lower.contains("play.spotify.com/") ||
            lower.contains("spotify.link/") ||
            lower.contains("spoti.fi/")
    }

    fun parseResource(rawUrl: String): SpotifyResource? {
        val clean = rawUrl.trim()
        uriRegex.find(clean)?.let { m ->
            val type = m.groupValues[1].lowercase()
            val id = m.groupValues[2]
            return SpotifyResource(type, id, "https://open.spotify.com/$type/$id")
        }
        val normalized = clean.replace("play.spotify.com/", "open.spotify.com/", ignoreCase = true)
        resourceRegex.find(normalized)?.let { m ->
            val type = m.groupValues[1].lowercase()
            val id = m.groupValues[2]
            return SpotifyResource(type, id, "https://open.spotify.com/$type/$id")
        }
        return null
    }

    suspend fun importSpotify(
        rawInput: String,
        resolveFinalUrl: (String) -> String?,
        fetchHtml: (String) -> String?,
        fetchJson: (String) -> JSONObject?,
        findPlayableYouTube: (title: String, artist: String) -> YouTubeResolvedMatch?,
    ): ImportOutcome = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        val initialResource = parseResource(trimmed)
        val resource = if (initialResource != null) {
            initialResource
        } else if (trimmed.contains("spotify.link/", ignoreCase = true) ||
            trimmed.contains("spoti.fi/", ignoreCase = true)
        ) {
            val resolved = resolveFinalUrl(trimmed)
            resolved?.let { parseResource(it) }
        } else {
            null
        } ?: return@withContext ImportOutcome.Error(
            "Open a Spotify song, album, or playlist link to import."
        )

        val embedHtml = fetchHtml("https://open.spotify.com/embed/${resource.type}/${resource.id}")
        val entity = embedHtml?.let { extractEmbedEntity(it) }

        val (collectionName, spotifyTracks) = when {
            entity != null -> parseEntityTracks(resource, entity)
            else -> fetchFallbackMetadata(resource, fetchHtml, fetchJson)
        }

        if (spotifyTracks.isEmpty()) {
            return@withContext ImportOutcome.Error(
                "Could not read Spotify tracks. Make sure the link is public and try again."
            )
        }

        val limited = spotifyTracks.take(30)
        val semaphore = Semaphore(4)
        val importedTracks = coroutineScope {
            limited.map { sp ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val yt = findPlayableYouTube(sp.title, sp.artist) ?: return@withPermit null
                        val id = UUID.randomUUID().toString()
                        Track(
                            id = id,
                            title = sp.title,
                            artist = sp.artist.ifBlank { ImportSource.SPOTIFY.label },
                            album = sp.album.ifBlank { collectionName ?: ImportSource.SPOTIFY.label },
                            secs = if (sp.secs > 0) sp.secs else yt.secs,
                            thumbnailUrl = sp.coverUrl.ifBlank { yt.thumbnailUrl },
                            videoId = yt.videoId,
                            source = ImportSource.SPOTIFY,
                            sourceUrl = sp.sourceUrl.ifBlank { resource.canonicalUrl },
                            tint = SpotiflyPalette.tintForKey(id),
                        )
                    }
                }
            }.awaitAll().filterNotNull()
        }

        if (importedTracks.isEmpty()) {
            return@withContext ImportOutcome.Error(
                "Could not find playable audio for this Spotify link right now."
            )
        }

        val finalPlaylistName = if (resource.type == "playlist" || resource.type == "album") {
            collectionName?.takeIf { it.isNotBlank() }
                ?: if (resource.type == "album") "Spotify Album" else "Spotify Playlist"
        } else {
            null
        }
        ImportOutcome.TracksImported(tracks = importedTracks, playlistName = finalPlaylistName)
    }

    private fun extractEmbedEntity(html: String): JSONObject? {
        val matcher = nextDataRegex.matcher(html)
        if (!matcher.find()) return null
        val jsonText = matcher.group(1)?.trim() ?: return null
        return runCatching {
            val root = JSONObject(jsonText)
            root.optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity")
        }.getOrNull()
    }

    private fun parseEntityTracks(
        resource: SpotifyResource,
        entity: JSONObject,
    ): Pair<String?, List<SpotifyTrackMeta>> {
        val entityTitle = cleanText(entity.optString("name").ifBlank { entity.optString("title") })
        val entityCover = extractLargestCover(entity.optJSONObject("visualIdentity"))
            ?: extractLargestCover(entity.optJSONObject("coverArt"))
            ?: ""

        if (resource.type == "track") {
            val title = entityTitle.ifBlank { return null to emptyList() }
            val artist = extractArtistNames(entity)
            val secs = (entity.optLong("duration", 0L) / 1000L).toInt().coerceAtLeast(0)
            return null to listOf(
                SpotifyTrackMeta(
                    title = title,
                    artist = artist,
                    album = ImportSource.SPOTIFY.label,
                    secs = secs,
                    coverUrl = entityCover,
                    sourceUrl = resource.canonicalUrl,
                )
            )
        }

        val listArr = entity.optJSONArray("trackList") ?: JSONArray()
        val albumLabel = entityTitle.ifBlank {
            if (resource.type == "album") "Spotify Album" else "Spotify Playlist"
        }
        val tracks = buildList {
            for (i in 0 until listArr.length()) {
                val item = listArr.optJSONObject(i) ?: continue
                val title = cleanText(item.optString("title"))
                if (title.isBlank()) continue
                val artist = cleanText(item.optString("subtitle"))
                val secs = (item.optLong("duration", 0L) / 1000L).toInt().coerceAtLeast(0)
                val uri = item.optString("uri")
                val trackUrl = parseResource(uri)?.canonicalUrl ?: resource.canonicalUrl
                add(
                    SpotifyTrackMeta(
                        title = title,
                        artist = artist,
                        album = albumLabel,
                        secs = secs,
                        coverUrl = entityCover,
                        sourceUrl = trackUrl,
                    )
                )
            }
        }
        return entityTitle.ifBlank { null } to tracks
    }

    private fun fetchFallbackMetadata(
        resource: SpotifyResource,
        fetchHtml: (String) -> String?,
        fetchJson: (String) -> JSONObject?,
    ): Pair<String?, List<SpotifyTrackMeta>> {
        val oembed = fetchJson("https://open.spotify.com/oembed?url=${java.net.URLEncoder.encode(resource.canonicalUrl, "UTF-8")}")
        val pageHtml = fetchHtml(resource.canonicalUrl)
        val oembedTitle = cleanText(oembed?.optString("title").orEmpty())
        val oembedThumb = oembed?.optString("thumbnail_url").orEmpty()

        if (resource.type == "track") {
            val ogTitle = pageHtml?.let { extractMetaContent(it, "og:title") }.orEmpty().ifBlank { oembedTitle }
            val ogDesc = pageHtml?.let { extractMetaContent(it, "og:description") }.orEmpty()
            val ogImage = pageHtml?.let { extractMetaContent(it, "og:image") }.orEmpty().ifBlank { oembedThumb }
            if (ogTitle.isBlank()) return null to emptyList()
            // Spotify og:description typically looks like "Artist · Album · 2024" or "Listen to Song on Spotify. Artist · Song · 2024."
            val artist = ogDesc
                .substringAfter("Spotify. ", ogDesc)
                .substringBefore(" · ")
                .substringBefore("·")
                .trim()
                .takeIf { it.isNotBlank() && it.length <= 80 && !it.contains("Listen to", ignoreCase = true) }
                .orEmpty()
            return null to listOf(
                SpotifyTrackMeta(
                    title = ogTitle,
                    artist = artist,
                    album = ImportSource.SPOTIFY.label,
                    secs = 0,
                    coverUrl = ogImage,
                    sourceUrl = resource.canonicalUrl,
                )
            )
        }

        // Playlist / album fallback: scan og:music:song meta tags
        if (pageHtml == null) return null to emptyList()
        val collectionTitle = extractMetaContent(pageHtml, "og:title").ifBlank { oembedTitle }.ifBlank { null }
        val collectionCover = extractMetaContent(pageHtml, "og:image").ifBlank { oembedThumb }
        val songUrls = Regex("<meta[^>]+name=[\"']music:song[\"'][^>]+content=[\"'](https://open\\.spotify\\.com/track/[A-Za-z0-9]{15,30})[\"']", RegexOption.IGNORE_CASE)
            .findAll(pageHtml)
            .map { it.groupValues[1] }
            .distinct()
            .take(20)
            .toList()
        val tracks = songUrls.mapNotNull { url ->
            val info = fetchJson("https://open.spotify.com/oembed?url=${java.net.URLEncoder.encode(url, "UTF-8")}")
                ?: return@mapNotNull null
            val t = cleanText(info.optString("title"))
            if (t.isBlank()) return@mapNotNull null
            val thumb = info.optString("thumbnail_url").ifBlank { collectionCover }
            SpotifyTrackMeta(
                title = t,
                artist = "",
                album = collectionTitle ?: ImportSource.SPOTIFY.label,
                secs = 0,
                coverUrl = thumb,
                sourceUrl = url,
            )
        }
        return collectionTitle to tracks
    }

    private fun extractArtistNames(entity: JSONObject): String {
        val artistsArr = entity.optJSONArray("artists")
        if (artistsArr != null && artistsArr.length() > 0) {
            val names = buildList {
                for (i in 0 until artistsArr.length()) {
                    val n = cleanText(artistsArr.optJSONObject(i)?.optString("name").orEmpty())
                    if (n.isNotBlank()) add(n)
                }
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return cleanText(entity.optString("subtitle"))
    }

    private fun extractLargestCover(obj: JSONObject?): String? {
        if (obj == null) return null
        val sources = obj.optJSONArray("sources")
            ?: obj.optJSONArray("image")
            ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until sources.length()) {
            val s = sources.optJSONObject(i) ?: continue
            val url = s.optString("url").takeIf { it.startsWith("https://") } ?: continue
            val w = s.optInt("width", s.optInt("maxWidth", 0))
            if (w >= bestWidth) {
                bestWidth = w
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun extractMetaContent(html: String, propertyName: String): String {
        val escaped = Regex.escape(propertyName)
        val p1 = Regex("<meta[^>]+(?:property|name)=[\"']$escaped[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        val p2 = Regex("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']$escaped[\"']", RegexOption.IGNORE_CASE)
        val raw = p1.find(html)?.groupValues?.getOrNull(1)
            ?: p2.find(html)?.groupValues?.getOrNull(1)
            ?: return ""
        return decodeHtmlEntities(raw).trim()
    }

    private fun cleanText(value: String): String =
        decodeHtmlEntities(value).replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    private fun decodeHtmlEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}
