package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.download.OfflineTrack
import com.example.model.AppScreen
import com.example.model.SpotiflyUiState
import com.example.playback.AudioCache
import com.example.ui.components.EqualizerOverlay
import com.example.ui.components.LibraryTabStrip
import com.example.ui.components.PlayShuffleRow
import com.example.ui.components.TopScreenHeader
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySurface

@Composable
fun DownloadsScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onSelectSection: (AppScreen) -> Unit,
    onPlayOffline: (OfflineTrack, List<OfflineTrack>) -> Unit,
    onShuffleOffline: () -> Unit,
    onRemoveOffline: (String) -> Unit,
    onExploreMusic: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val currentVideoId = state.tracks.getOrNull(state.currentTrackIndex)?.videoId
    val totalBytes = remember(state.offlineTracks) { state.offlineTracks.sumOf { it.sizeBytes } }
    val activeDownloads = state.downloadingProgress.entries.toList()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
    ) {
        item {
            TopScreenHeader(
                title = stringResource(R.string.title_offline),
                onSettingsClick = onOpenSettings,
                avatarIndex = state.settings.avatarIndex,
                customAvatarUri = state.settings.customAvatarUri,
            )
            LibraryTabStrip(
                currentScreen = AppScreen.DOWNLOADS,
                onSelectScreen = onSelectSection,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (activeDownloads.isNotEmpty()) {
            item {
                Text(
                    text = "Downloading (${activeDownloads.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            items(activeDownloads, key = { "dl_active_${it.key}" }) { (vid, pct) ->
                val title = state.tracks.firstOrNull { it.videoId == vid }?.title ?: vid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = SpotiflyInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$pct%",
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                        color = SpotiflyInk,
                        trackColor = SpotiflySurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        if (state.offlineTracks.isEmpty() && activeDownloads.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(SpotiflySurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OfflinePin,
                            contentDescription = null,
                            tint = SpotiflyInk,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No offline songs yet",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = SpotiflyInk,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the download icon in the player or ⋯ menu on any song to listen without internet.",
                        fontSize = 14.sp,
                        color = SpotiflyGrey,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onExploreMusic,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpotiflyInk,
                            contentColor = SpotiflyOnInk,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("offline_explore_button"),
                    ) {
                        Text("Explore music", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else if (state.offlineTracks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.offlineTracks.size} songs · ${AudioCache.formatBytes(totalBytes)}",
                        fontSize = 13.sp,
                        color = SpotiflyGrey,
                    )
                    Text(
                        text = "Ready offline",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SpotiflyInk,
                    )
                }
                PlayShuffleRow(
                    onPlayClick = { onPlayOffline(state.offlineTracks.first(), state.offlineTracks) },
                    onShuffleClick = onShuffleOffline,
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            items(state.offlineTracks, key = { "off_${it.videoId}" }) { item ->
                val isCurrent = currentVideoId == item.videoId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("offline_row_${item.videoId}")
                            .clickable { onPlayOffline(item, state.offlineTracks) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        ) {
                            TrackArtwork(
                                thumbnailUrl = item.thumbnailUrl,
                                maxDecodePx = 180,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isCurrent) {
                                EqualizerOverlay(isPlaying = state.isPlaying)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 15.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = SpotiflyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DownloadDone,
                                    contentDescription = "Offline",
                                    tint = SpotiflyInk,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${item.artist} · ${AudioCache.formatBytes(item.sizeBytes)}",
                                    fontSize = 12.sp,
                                    color = SpotiflyGrey,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { onRemoveOffline(item.videoId) },
                        modifier = Modifier.testTag("offline_remove_${item.videoId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove offline download",
                            tint = SpotiflyGrey,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
