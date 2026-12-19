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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DetailKind
import com.example.model.PlaylistData
import com.example.model.SearchFilter
import com.example.model.SpotiflyUiState
import com.example.model.Track
import com.example.ui.components.EmptyImportState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyDivider
import com.example.ui.theme.SpotiflyFieldBg
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyBody
import com.example.ui.theme.SpotiflyGreyDark
import com.example.ui.theme.SpotiflyGreySubtle
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflySurface

private sealed interface TopResultItem {
    val name: String
    val sub: String
    val thumbnailUrl: String
    val isCircle: Boolean
    val wash: Color
}

private data class TopArtistResult(
    val trackId: String,
    override val name: String,
    override val sub: String,
    override val thumbnailUrl: String,
    override val wash: Color,
) : TopResultItem {
    override val isCircle: Boolean = true
}

private data class TopAlbumResult(
    val trackId: String,
    override val name: String,
    override val sub: String,
    override val thumbnailUrl: String,
    override val wash: Color,
) : TopResultItem {
    override val isCircle: Boolean = false
}

private data class TopSongResult(
    val trackId: String,
    override val name: String,
    override val sub: String,
    override val thumbnailUrl: String,
    override val wash: Color,
) : TopResultItem {
    override val isCircle: Boolean = false
}

@Composable
fun SearchScreen(
    state: SpotiflyUiState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onUseRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onOpenDetail: (DetailKind, String, Boolean) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayTrack: (String, Boolean) -> Unit,
    onOpenMenu: (String) -> Unit,
    onOpenImport: () -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val tracks = state.tracks
    val currentTrackId = tracks.getOrNull(state.currentTrackIndex)?.id
    val q = state.searchQuery.trim().lowercase()
    val hasQuery = q.isNotEmpty()

    val matchingSongs = if (hasQuery) {
        tracks.filter { "${it.title} ${it.artist} ${it.album}".lowercase().contains(q) }
    } else emptyList()
    val matchingArtists = if (hasQuery) {
        tracks.filter { it.artist.lowercase().contains(q) }.distinctBy { it.artist.lowercase() }
    } else emptyList()
    val matchingAlbums = if (hasQuery) {
        tracks.filter { "${it.album} ${it.artist}".lowercase().contains(q) }.distinctBy { it.album.lowercase() }
    } else emptyList()
    val matchingLists: List<PlaylistData> = if (hasQuery) {
        val songIds = matchingSongs.map { it.id }.toSet()
        state.playlists.filter { pl ->
            pl.name.lowercase().contains(q) || pl.trackIds.any { it in songIds }
        }
    } else emptyList()

    val hasResults = hasQuery && (matchingSongs.isNotEmpty() || matchingLists.isNotEmpty())
    val filter = state.searchFilter

    val topResult: TopResultItem? = when {
        matchingArtists.isNotEmpty() -> {
            val t = matchingArtists.first()
            TopArtistResult(t.id, t.artist, "Artist", t.thumbnailUrl, t.tint)
        }
        matchingAlbums.isNotEmpty() -> {
            val t = matchingAlbums.first()
            TopAlbumResult(t.id, t.album, "Album by ${t.artist}", t.thumbnailUrl, t.tint)
        }
        matchingSongs.isNotEmpty() -> {
            val t = matchingSongs.first()
            TopSongResult(t.id, t.title, "Song by ${t.artist}", t.thumbnailUrl, t.tint)
        }
        else -> null
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.title_search),
                style = MaterialTheme.typography.displaySmall,
                color = SpotiflyInk,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SpotiflyFieldBg)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = SpotiflyGreyDark,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                fontSize = 16.sp,
                                color = SpotiflyGreySubtle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 16.sp,
                                color = SpotiflyInk,
                            ),
                            cursorBrush = SolidColor(SpotiflyInk),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input"),
                        )
                    }
                }
                if (hasQuery) {
                    TextButton(
                        onClick = onClearQuery,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("search_cancel_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.search_cancel),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SpotiflyAccent,
                        )
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item {
                EmptyImportState(onImportClick = onOpenImport)
            }
        } else if (!hasQuery) {
            if (state.recentSearches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.search_recent),
                            style = MaterialTheme.typography.titleLarge,
                            color = SpotiflyInk,
                        )
                        TextButton(
                            onClick = onClearRecent,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("search_clear_recent"),
                        ) {
                            Text(
                                text = stringResource(R.string.search_clear),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyAccent,
                            )
                        }
                    }
                }
                items(state.recentSearches) { recentText ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("recent_search_$recentText")
                                .clickable { onUseRecent(recentText) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = SpotiflyGreySubtle,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = recentText,
                                fontSize = 16.sp,
                                color = SpotiflyInk,
                            )
                        }
                        IconButton(
                            onClick = { onRemoveRecent(recentText) },
                            modifier = Modifier.testTag("remove_recent_$recentText"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_remove_recent, recentText),
                                tint = SpotiflyGreySubtle,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
                }
            }

            // Original 2-column colorful Browse grid (matches Last.dc design spec)
            item {
                val browseSpecs = listOf(
                    Triple("Bangla Indie", Color(0xFFB8321E), 0),
                    Triple("Folk", Color(0xFF24503B), 1),
                    Triple("Rock", Color(0xFF161616), 2),
                    Triple("Late night", Color(0xFF1F3A5F), 3),
                    Triple("Rainy days", Color(0xFF4E6472), 4),
                    Triple("Classics", Color(0xFF9A4E14), 5),
                )
                Text(
                    text = "Browse",
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    browseSpecs.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { (label, bgColor, idx) ->
                                val sampleTrack = tracks.getOrNull(idx % tracks.size)
                                BrowseGenreCard(
                                    label = label,
                                    bgColor = bgColor,
                                    thumbnailUrl = sampleTrack?.thumbnailUrl.orEmpty(),
                                    onClick = {
                                        if (sampleTrack != null) {
                                            onPlayTrack(sampleTrack.id, false)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("search_browse_${label.lowercase().replace(" ", "_")}"),
                                )
                            }
                        }
                    }
                }
            }

            // Compact quick picks from user's library so Search always feels alive
            val quickPicks = tracks.asReversed().take(5)
            if (quickPicks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.section_recently_imported),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 26.dp, bottom = 8.dp),
                    )
                }
                items(quickPicks, key = { "sq_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        isPlaying = state.isPlaying,
                        onPlayClick = { onPlayTrack(track.id, false) },
                        onMoreClick = { onOpenMenu(track.id) },
                    )
                }
            }
        } else if (hasResults) {
            item {
                LazyRow(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SearchFilter.entries) { f ->
                        val selected = filter == f
                        Surface(
                            onClick = { onSelectFilter(f) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) SpotiflyInk else SpotiflyFieldBg,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("search_filter_${f.name.lowercase()}"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = f.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else SpotiflyInk,
                                )
                            }
                        }
                    }
                }
            }

            if (filter == SearchFilter.ALL && topResult != null) {
                item {
                    Text(
                        text = stringResource(R.string.search_top_result),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                    Surface(
                        onClick = {
                            when (topResult) {
                                is TopArtistResult -> onOpenDetail(DetailKind.ARTIST, topResult.trackId, true)
                                is TopAlbumResult -> onOpenDetail(DetailKind.ALBUM, topResult.trackId, true)
                                is TopSongResult -> onPlayTrack(topResult.trackId, true)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = topResult.wash,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_top_result_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            TrackArtwork(
                                thumbnailUrl = topResult.thumbnailUrl,
                                modifier = Modifier
                                    .size(80.dp)
                                    .clip(if (topResult.isCircle) CircleShape else RoundedCornerShape(8.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topResult.name,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SpotiflyInk,
                                )
                                Text(
                                    text = topResult.sub,
                                    fontSize = 14.sp,
                                    color = SpotiflyGreyBody,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SpotiflyGreySubtle,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            val showSongs = (filter == SearchFilter.ALL || filter == SearchFilter.SONGS) && matchingSongs.isNotEmpty()
            if (showSongs) {
                item {
                    Text(
                        text = stringResource(R.string.title_songs),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
                items(matchingSongs, key = { "s_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        isPlaying = state.isPlaying,
                        onPlayClick = { onPlayTrack(track.id, true) },
                        onMoreClick = { onOpenMenu(track.id) },
                    )
                }
            }

            val showArtists = (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) && matchingArtists.isNotEmpty()
            if (showArtists) {
                item {
                    Text(
                        text = stringResource(R.string.title_artists),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
                items(matchingArtists, key = { "a_${it.id}" }) { track ->
                    SearchEntityRow(
                        title = track.artist,
                        subtitle = "Artist",
                        thumbnailUrl = track.thumbnailUrl,
                        isCircle = true,
                        onClick = { onOpenDetail(DetailKind.ARTIST, track.id, true) },
                        testTag = "search_artist_${track.id}",
                    )
                }
            }

            val showAlbums = (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) && matchingAlbums.isNotEmpty()
            if (showAlbums) {
                item {
                    Text(
                        text = stringResource(R.string.title_albums),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
                items(matchingAlbums, key = { "al_${it.id}" }) { track ->
                    SearchEntityRow(
                        title = track.album,
                        subtitle = "Album by ${track.artist}",
                        thumbnailUrl = track.thumbnailUrl,
                        isCircle = false,
                        onClick = { onOpenDetail(DetailKind.ALBUM, track.id, true) },
                        testTag = "search_album_${track.id}",
                    )
                }
            }

            val showPlaylists = (filter == SearchFilter.ALL || filter == SearchFilter.PLAYLISTS) && matchingLists.isNotEmpty()
            if (showPlaylists) {
                item {
                    Text(
                        text = stringResource(R.string.title_playlists),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
                items(matchingLists, key = { "pl_${it.id}" }) { pl ->
                    val firstThumb = pl.trackIds.firstOrNull()?.let { id ->
                        tracks.firstOrNull { it.id == id }?.thumbnailUrl
                    } ?: ""
                    SearchEntityRow(
                        title = pl.name,
                        subtitle = "Playlist, ${pl.trackIds.size} songs",
                        thumbnailUrl = firstThumb,
                        isCircle = false,
                        onClick = { onOpenPlaylist(pl.id) },
                        testTag = "search_playlist_${pl.id}",
                    )
                }
            }
        } else {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.search_no_results_title, state.searchQuery),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SpotiflyInk,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.search_no_results_sub),
                        fontSize = 15.sp,
                        color = SpotiflyGrey,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Surface(
                        onClick = onClearQuery,
                        shape = RoundedCornerShape(12.dp),
                        color = SpotiflySurface,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("search_clear_button"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.search_clear_button),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEntityRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String,
    isCircle: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TrackArtwork(
            thumbnailUrl = thumbnailUrl,
            modifier = Modifier
                .size(48.dp)
                .clip(if (isCircle) CircleShape else RoundedCornerShape(6.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = SpotiflyInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = SpotiflyGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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

@Composable
private fun BrowseGenreCard(
    label: String,
    bgColor: Color,
    thumbnailUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            fontFamily = SchibstedGroteskFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 10.dp, end = 64.dp),
        )
        TrackArtwork(
            thumbnailUrl = thumbnailUrl,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 14.dp)
                .size(72.dp)
                .rotate(18f)
                .clip(RoundedCornerShape(6.dp))
                .border(2.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(6.dp)),
        )
    }
}
