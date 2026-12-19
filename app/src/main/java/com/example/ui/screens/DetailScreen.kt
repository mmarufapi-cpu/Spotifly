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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DetailKind
import com.example.model.SpotiflyPalette
import com.example.model.Track
import com.example.ui.components.PlayShuffleRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyBody
import com.example.ui.theme.SpotiflyGreySubtle
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyThemeState

@Composable
fun DetailScreen(
    kind: DetailKind,
    trackId: String,
    allTracks: List<Track>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onOpenDetail: (DetailKind, String) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val anchor = allTracks.firstOrNull { it.id == trackId } ?: allTracks.firstOrNull()
    if (anchor == null) {
        Box(modifier = modifier.fillMaxSize())
        return
    }

    val matchingTracks = when (kind) {
        DetailKind.ARTIST -> allTracks.filter { it.artist.equals(anchor.artist, ignoreCase = true) }
        DetailKind.ALBUM -> allTracks.filter { it.album.equals(anchor.album, ignoreCase = true) }
    }.ifEmpty { listOf(anchor) }

    val totalSecs = matchingTracks.sumOf { it.secs }
    val title = if (kind == DetailKind.ARTIST) anchor.artist else anchor.album
    val subtitle = when (kind) {
        DetailKind.ARTIST -> "${matchingTracks.size} ${if (matchingTracks.size == 1) "song" else "songs"}"
        DetailKind.ALBUM -> "${anchor.artist}, ${matchingTracks.size} ${if (matchingTracks.size == 1) "song" else "songs"}, ${SpotiflyPalette.formatDuration(totalSecs)}"
    }
    val artSize = if (kind == DetailKind.ARTIST) 220.dp else 236.dp
    val isCircleArt = kind == DetailKind.ARTIST
    val songsSectionTitle = if (kind == DetailKind.ARTIST) "Top songs" else "Songs"
    val moreSectionTitle = if (kind == DetailKind.ARTIST) "Other artists" else "You might also like"
    val otherArtists = allTracks
        .filter { !it.artist.equals(anchor.artist, ignoreCase = true) }
        .distinctBy { it.artist.lowercase() }
        .take(5)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 190.dp),
    ) {
        item {
            val headerBg = if (SpotiflyThemeState.isDark) {
                lerp(anchor.tint, Color(0xFF141418), 0.78f)
            } else {
                anchor.tint
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_back_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SpotiflyElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_back),
                            tint = SpotiflyInk,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val artShape = if (isCircleArt) CircleShape else RoundedCornerShape(10.dp)
                TrackArtwork(
                    thumbnailUrl = anchor.thumbnailUrl,
                    modifier = Modifier
                        .size(artSize)
                        .align(Alignment.CenterHorizontally)
                        .shadow(18.dp, artShape)
                        .clip(artShape),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = SpotiflyInk,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 14.sp,
                        color = SpotiflyGreyBody,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                PlayShuffleRow(
                    onPlayClick = { onPlayTrack(matchingTracks.first().id) },
                    onShuffleClick = { onPlayTrack(matchingTracks.random().id) },
                    buttonColor = SpotiflyElevated,
                )
            }
        }

        item {
            Text(
                text = songsSectionTitle,
                style = MaterialTheme.typography.titleLarge,
                color = SpotiflyInk,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
            )
        }
        items(matchingTracks, key = { it.id }) { t ->
            TrackRow(
                track = t,
                isCurrent = currentTrackId == t.id,
                isPlaying = isPlaying,
                onPlayClick = { onPlayTrack(t.id) },
                onMoreClick = { onOpenMenu(t.id) },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (kind == DetailKind.ARTIST) {
            item {
                Text(
                    text = stringResource(R.string.title_albums),
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("detail_artist_album_${anchor.id}")
                        .clickable { onOpenDetail(DetailKind.ALBUM, anchor.id) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TrackArtwork(
                        thumbnailUrl = anchor.thumbnailUrl,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = anchor.album,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = SpotiflyInk,
                        )
                        Text(
                            text = "${matchingTracks.size} ${if (matchingTracks.size == 1) "song" else "songs"}",
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SpotiflyGreySubtle,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (otherArtists.isNotEmpty()) {
            item {
                Text(
                    text = moreSectionTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(otherArtists, key = { it.id }) { other ->
                        Column(
                            modifier = Modifier
                                .width(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("detail_more_artist_${other.id}")
                                .clickable { onOpenDetail(DetailKind.ARTIST, other.id) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TrackArtwork(
                                thumbnailUrl = other.thumbnailUrl,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = other.artist,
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
    }
}
