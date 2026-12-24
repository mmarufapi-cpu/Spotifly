package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DialEntry
import com.example.model.HomeDialSource
import com.example.model.HomeShelf
import com.example.model.MoodGenreChip
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.model.Track
import com.example.ui.components.TopScreenHeader
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyDivider
import com.example.ui.theme.SpotiflyFieldBg
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySurface

/**
 * Home screen faithful to the Laya code pack:
 *  - Personalized greeting + Taste preferences shortcut
 *  - Live Moods & Genres filter strip (FEmusic_moods_and_genres)
 *  - Speed Dial (HomeDial.buildPool with YOUTUBE / HISTORY toggle & New badge)
 *  - Artist Dial (HomeDial.buildArtistDial horizontal circular artists row)
 *  - Recently Played / Listen Again
 *  - New Releases carousel (FEmusic_new_releases)
 *  - Real named YouTube Music shelves (FEmusic_home + FEmusic_explore + personalized shelves)
 *  - Load more continuation button (YtMusicRepository.moreHome)
 */
@Composable
fun HomeScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onOpenPreferences: () -> Unit,
    onRefreshFeed: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleDialSource: () -> Unit,
    onSelectMoodChip: (MoodGenreChip) -> Unit,
    onPlayStreamTrack: (Track, List<Track>) -> Unit,
    onOpenLiveMenu: (Track) -> Unit,
    onOpenArtistByName: (String) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val libraryTracks = state.tracks
    val currentVideoId = libraryTracks.getOrNull(state.currentTrackIndex)?.videoId
    val tracksById = remember(libraryTracks) { libraryTracks.associateBy { it.id } }

    val allFeedTracks = remember(state.homeShelves, state.newReleasesShelf, state.feedQuickPicks, state.feedTrending) {
        (state.homeShelves.flatMap { it.items } + state.newReleasesShelf + state.feedQuickPicks + state.feedTrending)
            .distinctBy { it.videoId }
    }

    // SpeedDial entries from Laya HomeDial
    val speedDialItems = remember(state.speedDialEntries, allFeedTracks) {
        if (state.speedDialEntries.isNotEmpty()) state.speedDialEntries.take(8)
        else allFeedTracks.take(6).map { DialEntry(it) }
    }

    // Artist Dial — combine artistDialNames with best matching thumbnail from feed/library
    val artistThumbs = remember(allFeedTracks, libraryTracks) {
        val map = LinkedHashMap<String, String>()
        (allFeedTracks + libraryTracks).forEach { t ->
            val key = t.artist.trim().removeSuffix(" - Topic").lowercase()
            if (key.isNotEmpty() && key !in map && t.thumbnailUrl.isNotBlank()) {
                map[key] = t.thumbnailUrl
            }
        }
        map
    }
    val artistEntries = remember(state.artistDialNames, allFeedTracks, artistThumbs) {
        val names = if (state.artistDialNames.isNotEmpty()) {
            state.artistDialNames.take(18)
        } else {
            allFeedTracks.map { it.artist.trim().removeSuffix(" - Topic") }
                .filter { it.isNotEmpty() && !it.equals("YouTube Music", true) }
                .distinctBy { it.lowercase() }
                .take(14)
        }
        names.map { name ->
            val lower = name.lowercase()
            val thumb = artistThumbs[lower]
                ?: artistThumbs.entries.firstOrNull { it.key.contains(lower) || lower.contains(it.key) }?.value
                ?: ""
            name to thumb
        }
    }

    val recentPlayedTracks = remember(state.recentPlayedTrackIds, tracksById) {
        state.recentPlayedTrackIds.mapNotNull { tracksById[it] }.take(5)
    }

    val headerTitle = remember(state.settings.userName) {
        val n = state.settings.userName.trim()
        if (n.isNotEmpty()) "Hi, $n" else null
    }

    val isEmptyState = speedDialItems.isEmpty() && state.homeShelves.isEmpty() && state.newReleasesShelf.isEmpty()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 190.dp),
    ) {
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                TopScreenHeader(
                    title = headerTitle ?: stringResource(R.string.title_home),
                    onSettingsClick = onOpenSettings,
                    avatarIndex = state.settings.avatarIndex,
                    customAvatarUri = state.settings.customAvatarUri,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Moods & Genres strip + Taste Preferences button
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                item {
                    Surface(
                        onClick = onOpenPreferences,
                        shape = RoundedCornerShape(20.dp),
                        color = SpotiflyFieldBg,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_taste_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Tune feed",
                                tint = SpotiflyInk,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "For you",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                            )
                        }
                    }
                }
                items(state.moodGenreChips.take(12), key = { "mood_${it.label}" }) { chip ->
                    val active = state.activeMoodFilter == chip.label
                    Surface(
                        onClick = { onSelectMoodChip(chip) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (active) SpotiflyInk else SpotiflyFieldBg,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_mood_${chip.label.lowercase().replace(" ", "_")}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = chip.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) SpotiflyOnInk else SpotiflyInk,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }

        if (isEmptyState && state.isLoadingFeed) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        color = SpotiflyInk,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.feed_loading),
                        fontSize = 15.sp,
                        color = SpotiflyGrey,
                    )
                }
            }
        } else if (isEmptyState && state.feedError != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = state.feedError,
                        fontSize = 15.sp,
                        color = SpotiflyGrey,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onRefreshFeed,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpotiflyInk,
                            contentColor = SpotiflyOnInk,
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_feed_retry_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.feed_retry),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else {
            // 1. Speed Dial (Laya HomeDial.buildPool)
            if (speedDialItems.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Speed dial",
                            style = MaterialTheme.typography.titleLarge,
                            color = SpotiflyInk,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = onToggleDialSource,
                                shape = RoundedCornerShape(16.dp),
                                color = SpotiflyFieldBg,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_dial_source_toggle"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (state.settings.homeDialSource == HomeDialSource.YOUTUBE) "Picked" else "History",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SpotiflyInk,
                                    )
                                }
                            }
                            IconButton(
                                onClick = onRefreshFeed,
                                modifier = Modifier.testTag("home_refresh_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh feed",
                                    tint = SpotiflyGrey,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                items(speedDialItems.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { entry ->
                            val track = entry.song
                            Surface(
                                onClick = { onPlayStreamTrack(track, allFeedTracks) },
                                shape = RoundedCornerShape(8.dp),
                                color = SpotiflySurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .testTag("home_quick_${track.videoId}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box {
                                        TrackArtwork(
                                            thumbnailUrl = track.thumbnailUrl,
                                            maxDecodePx = 200,
                                            modifier = Modifier.size(58.dp),
                                        )
                                        if (entry.isNewRelease) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(SpotiflyAccent),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                    ) {
                                        Text(
                                            text = track.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SpotiflyInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = track.artist,
                                            fontSize = 11.sp,
                                            color = SpotiflyGrey,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 2. Artist Dial (Laya HomeDial.buildArtistDial)
            if (artistEntries.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.section_artists_you_play),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(artistEntries, key = { "artist_${it.first.lowercase()}" }) { (name, thumb) ->
                            Column(
                                modifier = Modifier
                                    .width(84.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("home_artist_${name.lowercase().replace(" ", "_")}")
                                    .clickable { onOpenArtistByName(name) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (thumb.isNotBlank()) {
                                    TrackArtwork(
                                        thumbnailUrl = thumb,
                                        maxDecodePx = 220,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(CircleShape),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(CircleShape)
                                            .background(SpotiflyPalette.tintForKey(name)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = name.firstOrNull()?.uppercase() ?: "A",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SpotiflyPalette.spineInkForKey(name),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SpotiflyInk,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Recently Played / Listen Again
            if (recentPlayedTracks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.section_recently_played),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 8.dp),
                    )
                }
                items(recentPlayedTracks, key = { "recent_${it.videoId}" }) { track ->
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        TrackRow(
                            track = track,
                            isCurrent = currentVideoId == track.videoId,
                            isPlaying = state.isPlaying,
                            showEqualizer = true,
                            onPlayClick = { onPlayStreamTrack(track, allFeedTracks) },
                            onMoreClick = { onOpenLiveMenu(track) },
                        )
                    }
                }
            }

            // 4. New Releases Carousel (FEmusic_new_releases)
            if (state.newReleasesShelf.isNotEmpty()) {
                item(key = "shelf_new_releases") {
                    HomeShelfCarousel(
                        shelf = HomeShelf("New releases", state.newReleasesShelf),
                        onTrackClick = { t -> onPlayStreamTrack(t, state.newReleasesShelf) },
                        onTrackLongMenu = onOpenLiveMenu,
                    )
                }
            }

            // 5. Real YouTube Music & Personalized Named Shelves
            items(state.homeShelves, key = { "shelf_${it.title.lowercase()}" }) { shelf ->
                HomeShelfCarousel(
                    shelf = shelf,
                    onTrackClick = { t -> onPlayStreamTrack(t, shelf.items) },
                    onTrackLongMenu = onOpenLiveMenu,
                )
            }

            // 6. Load More (InnerTube browseContinuation)
            if (state.homeContinuationToken != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        OutlinedButton(
                            onClick = onLoadMore,
                            enabled = !state.isLoadingMoreHome,
                            shape = RoundedCornerShape(24.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SpotiflyDivider),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_load_more"),
                        ) {
                            if (state.isLoadingMoreHome) {
                                CircularProgressIndicator(
                                    color = SpotiflyInk,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading…", color = SpotiflyInk, fontSize = 14.sp)
                            } else {
                                Text(
                                    text = "Load more shelves",
                                    color = SpotiflyInk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShelfCarousel(
    shelf: HomeShelf,
    onTrackClick: (Track) -> Unit,
    onTrackLongMenu: (Track) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = shelf.title,
            style = MaterialTheme.typography.titleLarge,
            color = SpotiflyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shelf.items.take(16), key = { "${shelf.title}_${it.videoId}" }) { track ->
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("home_shelf_${track.videoId}")
                        .clickable { onTrackClick(track) },
                ) {
                    TrackArtwork(
                        thumbnailUrl = track.thumbnailUrl,
                        maxDecodePx = 320,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = track.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SpotiflyInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontSize = 12.sp,
                        color = SpotiflyGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
