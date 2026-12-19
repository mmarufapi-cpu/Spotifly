package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppScreen
import com.example.model.SongSort
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.ui.components.EmptyImportState
import com.example.ui.components.LibraryTabStrip
import com.example.ui.components.PlayShuffleRow
import com.example.ui.components.TopScreenHeader
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyAccentDark
import com.example.ui.theme.SpotiflyDivider
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyFieldBg
import com.example.ui.theme.SpotiflyThemeState
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyBody
import com.example.ui.theme.SpotiflyGreyDark
import com.example.ui.theme.SpotiflyGreySubtle
import com.example.ui.theme.SpotiflyInk
import com.example.viewmodel.ArtistGroup
import kotlin.math.roundToInt

@Composable
fun PlaylistsScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onSelectSection: (AppScreen) -> Unit,
    onFlipSort: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    onDismissCreateDialog: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenImport: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val sortedPlaylists = if (state.playlistsSortedAz) {
        state.playlists.sortedBy { it.name }
    } else state.playlists

    if (state.showCreatePlaylistDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissCreateDialog,
            containerColor = SpotiflyElevated,
            title = {
                Text(
                    text = stringResource(R.string.playlist_new),
                    fontWeight = FontWeight.Bold,
                    color = SpotiflyInk,
                )
            },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onCreatePlaylist(newName) },
                    modifier = Modifier.testTag("create_playlist_confirm"),
                ) {
                    Text("Create", color = SpotiflyAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCreateDialog) {
                    Text("Cancel", color = SpotiflyGrey)
                }
            },
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
    ) {
        item {
            TopScreenHeader(
                title = stringResource(R.string.title_playlists),
                onSettingsClick = onOpenSettings,
                avatarIndex = state.settings.avatarIndex,
                customAvatarUri = state.settings.customAvatarUri,
            )
            LibraryTabStrip(
                currentScreen = AppScreen.PLAYLISTS,
                onSelectScreen = onSelectSection,
            )
        }

        if (state.tracks.isEmpty() && state.playlists.isEmpty()) {
            item {
                EmptyImportState(onImportClick = onOpenImport)
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("playlists_sort_button")
                        .clickable(onClick = onFlipSort),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (state.playlistsSortedAz) {
                            stringResource(R.string.playlist_sort_az)
                        } else {
                            stringResource(R.string.playlist_sort_recent)
                        },
                        fontSize = 14.sp,
                        color = SpotiflyGrey,
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = SpotiflyGrey,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("new_playlist_button")
                        .clickable(onClick = onOpenCreateDialog),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier.width(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = SpotiflyAccent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.playlist_new),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SpotiflyAccent,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
            }

            if (sortedPlaylists.isEmpty()) {
                item {
                    EmptyImportState(onImportClick = onOpenImport)
                }
            } else {
                items(sortedPlaylists, key = { it.id }) { pl ->
                    val plTracks = pl.trackIds.mapNotNull { id -> state.tracks.firstOrNull { it.id == id } }
                    val firstThumb = plTracks.firstOrNull()?.thumbnailUrl ?: ""
                    val peek = plTracks.joinToString(", ") { it.title }.ifBlank { "Empty playlist" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("playlist_row_${pl.id}")
                            .clickable { onOpenPlaylist(pl.id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TrackArtwork(
                            thumbnailUrl = firstThumb,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.name,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = peek,
                                fontSize = 13.sp,
                                color = SpotiflyGrey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = plTracks.size.toString(),
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    state: SpotiflyUiState,
    onBack: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onToggleAdding: () -> Unit,
    onAddSong: (String) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val pl = state.playlists.firstOrNull { it.id == state.selectedListId }
    if (pl == null) {
        Box(modifier = modifier.fillMaxSize())
        return
    }
    val currentTrackId = state.tracks.getOrNull(state.currentTrackIndex)?.id
    val plTracks = pl.trackIds.mapNotNull { id -> state.tracks.firstOrNull { it.id == id } }
    val totalSecs = plTracks.sumOf { it.secs }
    val totalMins = (totalSecs / 60.0).roundToInt()
    val firstThumb = plTracks.firstOrNull()?.thumbnailUrl ?: ""
    val availableToAdd = state.tracks.filter { it.id !in pl.trackIds }.take(6)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 190.dp),
    ) {
        item {
            val headerBg = if (SpotiflyThemeState.isDark) {
                lerp(pl.wash, Color(0xFF141418), 0.78f)
            } else {
                pl.wash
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
                        .testTag("playlist_back_button"),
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
                            contentDescription = stringResource(R.string.action_back_to_playlists),
                            tint = SpotiflyInk,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TrackArtwork(
                    thumbnailUrl = firstThumb,
                    modifier = Modifier
                        .size(236.dp)
                        .align(Alignment.CenterHorizontally)
                        .shadow(18.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = pl.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = SpotiflyInk,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.playlist_owner),
                        fontSize = 18.sp,
                        color = SpotiflyAccentDark,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${plTracks.size} songs, $totalMins minutes",
                        fontSize = 13.sp,
                        color = SpotiflyGreyBody,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                PlayShuffleRow(
                    onPlayClick = { plTracks.firstOrNull()?.let { onPlayTrack(it.id) } },
                    onShuffleClick = { if (plTracks.isNotEmpty()) onPlayTrack(plTracks.random().id) },
                    buttonColor = SpotiflyElevated,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(plTracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isCurrent = currentTrackId == track.id,
                isPlaying = state.isPlaying,
                showEqualizer = true,
                showBottomDivider = true,
                onPlayClick = { onPlayTrack(track.id) },
                onMoreClick = { onOpenMenu(track.id) },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .testTag("playlist_toggle_add_button")
                    .clickable(onClick = onToggleAdding),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = if (state.isAddingSongs) {
                        stringResource(R.string.playlist_done_adding)
                    } else {
                        stringResource(R.string.playlist_add_songs)
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SpotiflyAccent,
                )
            }
        }

        if (state.isAddingSongs) {
            items(availableToAdd, key = { "add_${it.id}" }) { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TrackArtwork(
                        thumbnailUrl = track.thumbnailUrl,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = SpotiflyInk,
                        )
                        Text(
                            text = track.artist,
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                        )
                    }
                    IconButton(
                        onClick = { onAddSong(track.id) },
                        modifier = Modifier.testTag("add_song_to_playlist_${track.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.action_add_song_name, track.title),
                            tint = SpotiflyAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    artistGroups: List<ArtistGroup>,
    tracksEmpty: Boolean,
    currentTrackId: String?,
    scrollTargetLetter: String?,
    onClearScrollTarget: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectSection: (AppScreen) -> Unit,
    onOpenArtist: (String) -> Unit,
    onJumpToLetter: (String) -> Unit,
    onOpenImport: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    avatarIndex: Int = -1,
    customAvatarUri: String = "",
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val letterIndexMap = remember(artistGroups) {
        val map = mutableMapOf<String, Int>()
        var itemIdx = 1
        artistGroups.forEach { group ->
            map[group.letter] = itemIdx
            itemIdx += 1
        }
        map
    }

    LaunchedEffect(scrollTargetLetter) {
        if (scrollTargetLetter != null) {
            val targetIdx = letterIndexMap[scrollTargetLetter]
            if (targetIdx != null) {
                listState.animateScrollToItem(targetIdx)
            }
            onClearScrollTarget()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = if (tracksEmpty) 20.dp else 40.dp,
                top = 16.dp,
                bottom = 190.dp,
            ),
        ) {
            item {
                TopScreenHeader(
                    title = stringResource(R.string.title_artists),
                    onSettingsClick = onOpenSettings,
                    avatarIndex = avatarIndex,
                    customAvatarUri = customAvatarUri,
                )
                LibraryTabStrip(
                    currentScreen = AppScreen.ARTISTS,
                    onSelectScreen = onSelectSection,
                )
            }

            if (tracksEmpty) {
                item {
                    EmptyImportState(onImportClick = onOpenImport)
                }
            } else {
                items(artistGroups, key = { it.letter }) { group ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Text(
                                text = group.letter,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyAccent,
                            )
                        }
                        group.tracks.forEach { track ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("artist_row_${track.id}")
                                    .clickable { onOpenArtist(track.id) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                TrackArtwork(
                                    thumbnailUrl = track.thumbnailUrl,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.artist,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (currentTrackId == track.id) SpotiflyAccent else SpotiflyInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.source.label,
                                        fontSize = 13.sp,
                                        color = SpotiflyGrey,
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
                        }
                    }
                }
            }
        }

        if (!tracksEmpty) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 160.dp, end = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                artistGroups.forEach { group ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .testTag("artist_rail_${group.letter}")
                            .clickable { onJumpToLetter(group.letter) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = group.letter,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SpotiflyAccent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumsScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onSelectSection: (AppScreen) -> Unit,
    onPullAlbum: (String) -> Unit,
    onPlayTrack: (String) -> Unit,
    onOpenImport: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val tracks = state.tracks
    val thicknesses = listOf(52, 46, 56, 48, 54, 46, 58, 50)
    val leftOffsets = listOf(0, 10, 4, 16, 2, 12, 6, 0)
    val rightOffsets = listOf(8, 0, 12, 2, 14, 4, 0, 10)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
    ) {
        item {
            TopScreenHeader(
                title = stringResource(R.string.title_albums),
                onSettingsClick = onOpenSettings,
                avatarIndex = state.settings.avatarIndex,
                customAvatarUri = state.settings.customAvatarUri,
            )
            LibraryTabStrip(
                currentScreen = AppScreen.ALBUMS,
                onSelectScreen = onSelectSection,
            )
        }

        if (tracks.isEmpty()) {
            item {
                EmptyImportState(onImportClick = onOpenImport)
            }
        } else {
            item {
                Text(
                    text = stringResource(R.string.albums_hint),
                    fontSize = 13.sp,
                    color = SpotiflyGrey,
                    modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
                )
            }

            items(tracks.indices.toList(), key = { tracks[it].id }) { idx ->
                val track = tracks[idx]
                val ink = SpotiflyPalette.spineInkForKey(track.id)
                val thick = thicknesses[idx % thicknesses.size].dp
                val leftPad = leftOffsets[idx % leftOffsets.size].dp
                val rightPad = rightOffsets[idx % rightOffsets.size].dp
                val isOut = state.pulledAlbumTrackId == track.id

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = leftPad, end = rightPad, bottom = 3.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(thick)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ink)
                            .testTag("album_spine_${track.id}")
                            .clickable { onPullAlbum(track.id) }
                            .padding(end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TrackArtwork(
                            thumbnailUrl = track.thumbnailUrl,
                            modifier = Modifier.size(thick),
                        )
                        Text(
                            text = track.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = track.artist,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }

                    AnimatedVisibility(
                        visible = isOut,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp)
                                .height(190.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 112.dp, y = 8.dp)
                                    .size(174.dp)
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_turntable_vinyl),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                TrackArtwork(
                                    thumbnailUrl = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(CircleShape),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(SpotiflyInk),
                                    )
                                }
                            }

                            TrackArtwork(
                                thumbnailUrl = track.thumbnailUrl,
                                modifier = Modifier
                                    .size(190.dp)
                                    .shadow(12.dp, RoundedCornerShape(3.dp))
                                    .clip(RoundedCornerShape(3.dp)),
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(SpotiflyAccent)
                                    .testTag("album_play_${track.id}")
                                    .clickable { onPlayTrack(track.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play ${track.title}",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(3.dp))
                HorizontalDivider(thickness = 6.dp, color = SpotiflyInk)
            }
        }
    }
}

@Composable
fun SongsScreen(
    state: SpotiflyUiState,
    onOpenSettings: () -> Unit,
    onSelectSection: (AppScreen) -> Unit,
    onSongQueryChange: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onCycleSort: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onOpenMenu: (String) -> Unit,
    onOpenImport: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val tracks = state.tracks
    val currentTrackId = tracks.getOrNull(state.currentTrackIndex)?.id
    val q = state.songQuery.trim().lowercase()
    val filtered = tracks
        .filter { "${it.title} ${it.artist}".lowercase().contains(q) }
        .let { list ->
            when (state.songSort) {
                SongSort.TITLE -> list.sortedBy { it.title }
                SongSort.ARTIST -> list.sortedBy { it.artist }
                SongSort.LENGTH -> list.sortedByDescending { it.secs }
            }
        }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
    ) {
        item {
            TopScreenHeader(
                title = stringResource(R.string.title_songs),
                onSettingsClick = onOpenSettings,
                avatarIndex = state.settings.avatarIndex,
                customAvatarUri = state.settings.customAvatarUri,
            )
            LibraryTabStrip(
                currentScreen = AppScreen.SONGS,
                onSelectScreen = onSelectSection,
            )
        }

        if (tracks.isEmpty()) {
            item {
                EmptyImportState(onImportClick = onOpenImport)
            }
        } else {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SpotiflyFieldBg)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = SpotiflyGreyDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.songQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.songs_find_placeholder),
                                fontSize = 16.sp,
                                color = SpotiflyGreySubtle,
                            )
                        }
                        BasicTextField(
                            value = state.songQuery,
                            onValueChange = onSongQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 16.sp,
                                color = SpotiflyInk,
                            ),
                            cursorBrush = SolidColor(SpotiflyInk),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("songs_search_input"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                PlayShuffleRow(
                    onPlayClick = onPlayAll,
                    onShuffleClick = onShuffleAll,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val countText = if (filtered.size == 1) "1 song" else "${filtered.size} songs"
                    Text(
                        text = countText,
                        fontSize = 13.sp,
                        color = SpotiflyGrey,
                    )
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("songs_sort_button")
                            .clickable(onClick = onCycleSort),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.songs_sort_prefix, state.songSort.label),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SpotiflyInk,
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = SpotiflyInk,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    isPlaying = state.isPlaying,
                    showEqualizer = true,
                    showBottomDivider = true,
                    onPlayClick = { onPlayTrack(track.id) },
                    onMoreClick = { onOpenMenu(track.id) },
                )
            }
        }
    }
}
