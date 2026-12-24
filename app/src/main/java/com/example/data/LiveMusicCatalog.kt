package com.example.data

import com.example.data.repository.YtMusicRepository
import com.example.model.HomeShelf
import com.example.model.MoodGenreChip
import com.example.model.SettingsState
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class LiveHomeFeed(
    val shelves: List<HomeShelf> = emptyList(),
    val newReleases: List<Track> = emptyList(),
    val moodGenres: List<MoodGenreChip> = emptyList(),
    val continuationToken: String? = null,
    val quickPicks: List<Track> = emptyList(),
    val trending: List<Track> = emptyList(),
    val discoverMore: List<Track> = emptyList(),
) {
    val allTracks: List<Track>
        get() = (shelves.flatMap { it.items } + newReleases + quickPicks + trending + discoverMore)
            .distinctBy { it.videoId }
}

data class LiveSearchResult(
    val tracks: List<Track> = emptyList(),
    val error: String? = null,
)

/**
 * High-level music catalog backed directly by YtMusicRepository (Laya PDF architecture).
 * Personalizes shelves from onboarding preferences (languages, genres, liked artists, moods)
 * and filters out disliked genres cleanly.
 */
class LiveMusicCatalog {

    suspend fun fetchHomeFeed(settings: SettingsState = SettingsState()): LiveHomeFeed =
        withContext(Dispatchers.IO) {
            val dislikedTokens = settings.dislikedGenres.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

            fun isAllowed(track: Track): Boolean {
                if (dislikedTokens.isEmpty()) return true
                val haystack = "${track.title} ${track.artist} ${track.album}".lowercase()
                return dislikedTokens.none { token ->
                    // Whole-word or clear substring match to avoid over-filtering
                    token.length >= 3 && haystack.contains(token)
                }
            }

            // Fire Laya PDF endpoints in parallel for snappy Home load
            val (homeRes, exploreRes, newRelRes, moodsRes) = coroutineScope {
                val h = async { YtMusicRepository.home() }
                val e = async { YtMusicRepository.explore() }
                val nr = async { YtMusicRepository.newReleases() }
                val mg = async { YtMusicRepository.moodsAndGenres() }
                listOf(h.await(), e.await(), nr.await(), mg.await())
            }

            @Suppress("UNCHECKED_CAST")
            val homeFeed = (homeRes as Result<com.example.model.HomeFeed>).getOrNull()
            @Suppress("UNCHECKED_CAST")
            val exploreFeed = (exploreRes as Result<com.example.model.HomeFeed>).getOrNull()
            @Suppress("UNCHECKED_CAST")
            val newReleasesFeed = (newRelRes as Result<com.example.model.HomeFeed>).getOrNull()
            @Suppress("UNCHECKED_CAST")
            val moodsList = (moodsRes as Result<List<MoodGenreChip>>).getOrNull().orEmpty()

            val collectedShelves = LinkedHashMap<String, HomeShelf>()

            fun addShelf(title: String, rawItems: List<Track>, prepend: Boolean = false) {
                val filtered = rawItems.filter(::isAllowed).distinctBy { it.videoId }
                if (filtered.isEmpty()) return
                val key = title.trim().lowercase()
                if (key in collectedShelves) return
                if (prepend) {
                    val temp = LinkedHashMap<String, HomeShelf>()
                    temp[key] = HomeShelf(title.trim(), filtered)
                    temp.putAll(collectedShelves)
                    collectedShelves.clear()
                    collectedShelves.putAll(temp)
                } else {
                    collectedShelves[key] = HomeShelf(title.trim(), filtered)
                }
            }

            // 1. Real personalized shelves derived from user's Onboarding selections
            val tasteQueries = buildPersonalizedQueries(settings)
            if (tasteQueries.isNotEmpty()) {
                val personalizedBatches = coroutineScope {
                    tasteQueries.take(3).map { (shelfTitle, q) ->
                        async {
                            val tracks = YtMusicRepository.searchSongs(q, limit = 12).getOrNull()?.songs.orEmpty()
                            shelfTitle to tracks
                        }
                    }.awaitAll()
                }
                for ((shelfTitle, tracks) in personalizedBatches) {
                    addShelf(shelfTitle, tracks, prepend = false)
                }
            }

            // 2. Real YouTube Music Home & Explore named shelves (preserved as-is!)
            homeFeed?.shelves.orEmpty().forEach { s -> addShelf(s.title, s.items) }
            exploreFeed?.shelves.orEmpty().forEach { s -> addShelf(s.title, s.items) }

            // 3. Fallback trending Bangla/Global shelves if YT Music home returned empty
            if (collectedShelves.size < 3) {
                val defaults = listOf(
                    "Trending Bangla" to "bangla trending songs official audio",
                    "Global Top Hits" to "top hits songs official audio",
                    "Late Night Indie" to "bangla indie folk songs",
                )
                val extras = coroutineScope {
                    defaults.map { (title, q) ->
                        async { title to YtMusicRepository.searchSongs(q, limit = 12).getOrNull()?.songs.orEmpty() }
                    }.awaitAll()
                }
                for ((title, tracks) in extras) {
                    addShelf(title, tracks)
                }
            }

            val newReleasesTracks = (newReleasesFeed?.shelves?.flatMap { it.items }.orEmpty())
                .filter(::isAllowed)
                .distinctBy { it.videoId }
                .take(16)

            val allShelves = HomeDial.arrangedForHome(collectedShelves.values.toList())
            val allTracks = (allShelves.flatMap { it.items } + newReleasesTracks).distinctBy { it.videoId }

            LiveHomeFeed(
                shelves = allShelves,
                newReleases = newReleasesTracks,
                moodGenres = moodsList,
                continuationToken = homeFeed?.continuationToken ?: exploreFeed?.continuationToken,
                quickPicks = allTracks.take(6),
                trending = allTracks.drop(6).take(8).ifEmpty { allTracks.take(8) },
                discoverMore = allTracks.drop(14).take(10).ifEmpty { allTracks.reversed().take(6) },
            )
        }

    suspend fun fetchMoreHome(continuationToken: String): Pair<List<HomeShelf>, String?> =
        withContext(Dispatchers.IO) {
            val res = YtMusicRepository.moreHome(continuationToken).getOrNull() ?: return@withContext emptyList<HomeShelf>() to null
            res.shelves to res.continuationToken
        }

    suspend fun fetchMoodTracks(chip: MoodGenreChip): List<Track> = withContext(Dispatchers.IO) {
        val browseFeed = YtMusicRepository.browseMoodGenre(chip.browseId, chip.params).getOrNull()
        val items = browseFeed?.shelves?.flatMap { it.items }.orEmpty().distinctBy { it.videoId }
        if (items.isNotEmpty()) items.take(20)
        else YtMusicRepository.searchSongs("${chip.label} music songs", limit = 16).getOrNull()?.songs.orEmpty()
    }

    suspend fun searchTracks(query: String, limit: Int = 24): LiveSearchResult = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return@withContext LiveSearchResult()

        val result = YtMusicRepository.searchSongs(cleaned, limit = limit).getOrNull()
        val songs = result?.songs.orEmpty()
        if (songs.isNotEmpty()) {
            LiveSearchResult(tracks = songs)
        } else {
            LiveSearchResult(
                tracks = emptyList(),
                error = "No songs found for \"$cleaned\". Check your connection or try another search.",
            )
        }
    }

    private fun buildPersonalizedQueries(settings: SettingsState): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val lang = settings.preferredLanguages.firstOrNull()
        val artist = settings.preferredArtists.firstOrNull()
        val genre = settings.preferredGenres.firstOrNull()
        val mood = settings.preferredMoods.firstOrNull()

        if (!artist.isNullOrBlank()) {
            val secondArtist = settings.preferredArtists.getOrNull(1)
            val q = if (!secondArtist.isNullOrBlank()) "$artist $secondArtist best songs" else "$artist top songs"
            list.add("Because you like $artist" to q)
        }
        if (!genre.isNullOrBlank() || !lang.isNullOrBlank()) {
            val labelParts = listOfNotNull(lang, genre).joinToString(" ")
            list.add("$labelParts picks" to "$labelParts songs official audio")
        }
        if (!mood.isNullOrBlank()) {
            val q = listOfNotNull(lang, mood, "songs").joinToString(" ")
            list.add("$mood vibe" to q)
        }
        return list
    }
}
