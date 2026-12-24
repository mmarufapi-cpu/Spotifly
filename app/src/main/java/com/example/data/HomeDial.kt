package com.example.data

import com.example.model.DialEntry
import com.example.model.HomeDialSource
import com.example.model.HomeShelf
import com.example.model.Track
import kotlin.math.ln

data class HomeDialResult(
    val quickPickTrackIds: List<String>,
    val recentPlayedTrackIds: List<String>,
    val rankedArtistKeys: List<String>,
)

/**
 * Personalized SpeedDial, ArtistDial & Shelf Ranking (Laya code pack Step 9).
 */
object HomeDial {
    const val MAX_ITEMS = 36

    fun shelfRank(title: String): Int {
        val t = title.lowercase()
        return when {
            "speed dial" in t -> 0
            "listen again" in t -> 1
            "forgotten favorite" in t || "forgotten favourite" in t -> 2
            "quick pick" in t -> 3
            "picked for you" in t || "recommended" in t -> 4
            "new release" in t -> 5
            else -> 6
        }
    }

    fun newReleaseIds(shelves: List<HomeShelf>): Set<String> =
        shelves.filter {
            val t = it.title.lowercase()
            "release" in t || "new music" in t
        }.flatMap { it.items }.map { it.videoId }.toSet()

    fun buildPool(
        source: HomeDialSource,
        shelves: List<HomeShelf>,
        recents: List<Track>,
        mostPlayed: List<Track>,
        hiddenIds: Set<String> = emptySet(),
        pinnedIds: Set<String> = emptySet(),
    ): List<DialEntry> {
        val newReleases = newReleaseIds(shelves)
        val ranked = shelves.groupBy { shelfRank(it.title) }
        val raw = when (source) {
            HomeDialSource.HISTORY -> recents + mostPlayed + shelves.flatMap { it.items }
            HomeDialSource.YOUTUBE ->
                ranked[0].orEmpty().flatMap { it.items } +
                    ranked[1].orEmpty().flatMap { it.items } +
                    recents + mostPlayed +
                    ranked[2].orEmpty().flatMap { it.items } +
                    ranked[3].orEmpty().flatMap { it.items } +
                    ranked[4].orEmpty().flatMap { it.items } +
                    ranked[5].orEmpty().flatMap { it.items } +
                    ranked[6].orEmpty().flatMap { it.items }
        }
        val unique = raw.filterNot { it.videoId in hiddenIds }.distinctBy { it.videoId }
        return (unique.filter { it.videoId in pinnedIds } + unique.filterNot { it.videoId in pinnedIds })
            .take(MAX_ITEMS)
            .map {
                DialEntry(
                    song = it,
                    pinned = it.videoId in pinnedIds,
                    isNewRelease = it.videoId in newReleases,
                )
            }
    }

    fun arrangedForHome(
        shelves: List<HomeShelf>,
        savedOrder: List<String> = emptyList(),
        hiddenTitles: Set<String> = emptySet(),
    ): List<HomeShelf> {
        val rankMap = savedOrder.withIndex().associate { it.value to it.index }
        return shelves
            .filterNot { it.title in hiddenTitles }
            .sortedWith(compareBy({ rankMap[it.title] ?: Int.MAX_VALUE }, { shelfRank(it.title) }))
    }

    fun buildArtistDial(
        mostPlayedArtists: List<String>,
        preferredArtists: List<String>,
        shelves: List<HomeShelf>,
        hiddenArtists: Set<String> = emptySet(),
        limit: Int = 24,
    ): List<String> {
        val hiddenLower = hiddenArtists.map { it.lowercase() }.toSet()
        return (mostPlayedArtists + preferredArtists + shelves.flatMap { it.items }.map { it.artist })
            .map { it.trim().removeSuffix(" - Topic") }
            .filter {
                it.isNotEmpty() &&
                    it.length <= 42 &&
                    !it.equals("YouTube Music", true) &&
                    !it.equals("YouTube", true) &&
                    !it.equals("Unknown Artist", true) &&
                    it.lowercase() !in hiddenLower
            }
            .distinctBy { it.lowercase() }
            .take(limit)
    }

    fun build(
        tracks: List<Track>,
        history: List<PlayHistoryEntry>,
        nowMs: Long = System.currentTimeMillis(),
    ): HomeDialResult {
        if (tracks.isEmpty()) {
            return HomeDialResult(emptyList(), emptyList(), emptyList())
        }
        if (history.isEmpty()) {
            return HomeDialResult(
                quickPickTrackIds = tracks.take(6).map { it.id },
                recentPlayedTrackIds = emptyList(),
                rankedArtistKeys = tracks.map { it.artist.lowercase() }.distinct(),
            )
        }

        val byVideoId = history.associateBy { it.videoId }
        val byTrackId = history.associateBy { it.trackId }

        fun entryFor(track: Track): PlayHistoryEntry? =
            byVideoId[track.videoId] ?: byTrackId[track.id]

        val quickPickIds = tracks
            .sortedByDescending { track ->
                val e = entryFor(track) ?: return@sortedByDescending 0.0
                val playScore = ln(1.0 + e.playCount.toDouble()) * 3.0
                val listenScore = ln(1.0 + (e.totalListenMs / 30_000.0)) * 2.0
                val hoursAgo = ((nowMs - e.lastPlayedAtMs).coerceAtLeast(0L)) / 3_600_000.0
                val recencyBoost = 1.0 / (1.0 + hoursAgo / 24.0)
                playScore + listenScore + recencyBoost * 2.5
            }
            .take(6)
            .map { it.id }

        val recentIds = history
            .mapNotNull { e ->
                tracks.firstOrNull { it.videoId == e.videoId || (e.trackId.isNotBlank() && it.id == e.trackId) }?.id
            }
            .distinct()
            .take(5)

        val artistScores = mutableMapOf<String, Double>()
        history.forEach { e ->
            val key = e.artist.trim().lowercase()
            if (key.isEmpty()) return@forEach
            val score = e.playCount * 2.0 + (e.totalListenMs / 60_000.0)
            artistScores[key] = (artistScores[key] ?: 0.0) + score
        }

        val rankedArtists = tracks
            .map { it.artist.lowercase() }
            .distinct()
            .sortedByDescending { artistScores[it] ?: 0.0 }

        return HomeDialResult(
            quickPickTrackIds = quickPickIds,
            recentPlayedTrackIds = recentIds,
            rankedArtistKeys = rankedArtists,
        )
    }
}
