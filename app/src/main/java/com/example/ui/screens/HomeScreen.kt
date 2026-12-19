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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.ui.components.EmptyImportState
import com.example.ui.components.TopScreenHeader
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflySurface

@Composable
fun HomeScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onOpenImport: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val tracks = state.tracks
    val currentTrackId = tracks.getOrNull(state.currentTrackIndex)?.id
    val quickTracks = tracks.take(6)
    val recentTracks = tracks.asReversed().take(5)
    val distinctArtists = tracks.distinctBy { it.artist.lowercase() }
    val gridTracks = tracks.take(4)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 190.dp),
    ) {
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                TopScreenHeader(
                    title = stringResource(R.string.title_home),
                    onSettingsClick = onOpenSettings,
                    avatarIndex = state.settings.avatarIndex,
                    customAvatarUri = state.settings.customAvatarUri,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (tracks.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EmptyImportState(onImportClick = onOpenImport)
                }
            }
        } else {
            // Quick picks grid
            items(quickTracks.chunked(2)) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { track ->
                        Surface(
                            onClick = { onPlayTrack(track.id) },
                            shape = RoundedCornerShape(8.dp),
                            color = SpotiflySurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("home_quick_${track.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TrackArtwork(
                                    thumbnailUrl = track.thumbnailUrl,
                                    modifier = Modifier.size(56.dp),
                                )
                                Text(
                                    text = track.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SpotiflyInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Recently imported
            item {
                Text(
                    text = stringResource(R.string.section_recently_imported),
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 8.dp),
                )
            }
            items(recentTracks, key = { "recent_${it.id}" }) { track ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    TrackRow(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        isPlaying = state.isPlaying,
                        showEqualizer = true,
                        onPlayClick = { onPlayTrack(track.id) },
                        onMoreClick = { onOpenMenu(track.id) },
                    )
                }
            }

            // Artists you play (full-bleed edge-to-edge LazyRow so circles never clip abruptly)
            if (distinctArtists.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.section_artists_you_play),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(distinctArtists, key = { "artist_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(88.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("home_artist_${track.id}")
                                    .clickable { onOpenArtist(track.id) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                TrackArtwork(
                                    thumbnailUrl = track.thumbnailUrl,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = track.artist,
                                    fontSize = 13.sp,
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

            // Your songs grid
            item {
                Text(
                    text = stringResource(R.string.section_all_songs),
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
                )
            }
            items(gridTracks.chunked(2)) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    pair.forEach { track ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("home_grid_${track.id}")
                                .clickable { onPlayTrack(track.id) },
                        ) {
                            TrackArtwork(
                                thumbnailUrl = track.thumbnailUrl,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = track.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track.artist} · ${SpotiflyPalette.formatDuration(track.secs)}",
                                fontSize = 13.sp,
                                color = SpotiflyGrey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
