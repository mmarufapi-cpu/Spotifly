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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySurface

private sealed interface TopResultItem {
    val name: String
    val sub: String
    val thumbnailUrl: String
    val isCircle: Boolean
}

private data class TopArtistResult(
    val track: Track,
    override val name: String,
    override val sub: String,
    override val thumbnailUrl: String,
) : TopResultItem {
    override val isCircle: Boolean = true
}

private data class TopSongResult(
    val track: Track,
    override val name: String,
    override val sub: String,
    override val thumbnailUrl: String,
) : TopResultItem {
    override val isCircle: Boolean = false
}

/**
 * Clean, accurate, human-made Search screen backed by YtMusicRepository (BD region + fallback):
 *  - Shows instant vertical autocomplete suggestions while typing (tap to search, arrow to fill)
 *  - Displays live YT Music song results cleanly without polluting them with unrelated local songs
 *  - Browse grid driven by real Moods & Genres from FEmusic_moods_and_genres
 */
@Composable
fun SearchScreen(
    state: SpotiflyUiState,
    onQueryChange: (String) -> Unit,
    onRunLiveSearch: (String) -> Unit,
    onClearQuery: () -> Unit,
    onUseRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onOpenLiveDetail: (DetailKind, Track, Boolean) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onPlayStreamTrack: (Track, List<Track>, Boolean) -> Unit,
    onOpenLiveMenu: (Track) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    val libraryTracks = state.tracks
    val feedTracks = remember(state.homeShelves, state.feedQuickPicks, state.feedTrending) {
        (state.homeShelves.flatMap { it.items } + state.feedQuickPicks + state.feedTrending)
            .distinctBy { it.videoId }
    }
    val currentVideoId = libraryTracks.getOrNull(state.currentTrackIndex)?.videoId
    val q = state.searchQuery.trim().lowercase()
    val hasQuery = q.isNotEmpty()

    // Live YouTube Music results lead cleanly so search results are accurate and match the query
    val matchingSongs = remember(hasQuery, state.liveSearchTracks, libraryTracks, q) {
        if (!hasQuery) emptyList()
        else if (state.liveSearchTracks.isNotEmpty()) state.liveSearchTracks
        else libraryTracks.filter { "${it.title} ${it.artist}".lowercase().contains(q) }
    }

    val matchingArtists = remember(hasQuery, matchingSongs, q) {
        if (!hasQuery) emptyList()
        else matchingSongs
            .filter { it.artist.isNotBlank() && it.artist.lowercase().contains(q) }
            .distinctBy { it.artist.lowercase() }
            .take(5)
    }

    val matchingAlbums = remember(hasQuery, matchingSongs, q) {
        if (!hasQuery) emptyList()
        else matchingSongs
            .filter {
                val a = it.album.lowercase()
                a.isNotBlank() && a != "youtube" && a != "youtube music" && a.contains(q)
            }
            .distinctBy { it.album.lowercase() }
    }

    val matchingLists: List<PlaylistData> = if (hasQuery) {
        state.playlists.filter { it.name.lowercase().contains(q) }
    } else emptyList()

    val hasResults = hasQuery && (matchingSongs.isNotEmpty() || matchingLists.isNotEmpty())
    val filter = state.searchFilter

    val topResult: TopResultItem? = when {
        matchingArtists.isNotEmpty() && matchingArtists.first().artist.lowercase() == q -> {
            val t = matchingArtists.first()
            TopArtistResult(t, t.artist, "Artist", t.thumbnailUrl)
        }
        matchingSongs.isNotEmpty() -> {
            val t = matchingSongs.first()
            TopSongResult(t, t.title, "Song · ${t.artist}", t.thumbnailUrl)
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
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SpotiflyFieldBg)
                        .padding(start = 14.dp, end = 4.dp),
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { onRunLiveSearch(state.searchQuery) },
                            ),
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
                    if (state.isSearchingLive && hasQuery) {
                        CircularProgressIndicator(
                            color = SpotiflyInk,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(16.dp),
                        )
                    } else if (hasQuery) {
                        IconButton(
                            onClick = onClearQuery,
                            modifier = Modifier.testTag("search_clear_inline"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = SpotiflyGreyDark,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        if (!hasQuery) {
            if (state.recentSearches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp),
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
                items(state.recentSearches, key = { "recent_$it" }) { recentText ->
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
                                fontSize = 15.sp,
                                color = SpotiflyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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

            // Minimal, calm editorial Browse moods & genres grid
            item {
                val calmColors = listOf(
                    Color(0xFF7D3328),
                    Color(0xFF28483A),
                    Color(0xFF252529),
                    Color(0xFF273E56),
                    Color(0xFF475762),
                    Color(0xFF6B4628),
                )
                val browseLabels = remember(state.moodGenreChips) {
                    if (state.moodGenreChips.size >= 6) {
                        state.moodGenreChips.take(8).map { it.label }
                    } else {
                        listOf("Bangla Indie", "Folk", "Rock", "Late night", "Rainy days", "Classics")
                    }
                }
                Text(
                    text = "Browse moods & genres",
                    style = MaterialTheme.typography.titleLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    browseLabels.chunked(2).forEachIndexed { rowIdx, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEachIndexed { colIdx, label ->
                                val idx = rowIdx * 2 + colIdx
                                Surface(
                                    onClick = { onRunLiveSearch("$label songs") },
                                    shape = RoundedCornerShape(10.dp),
                                    color = calmColors[idx % calmColors.size],
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .testTag("search_browse_${label.lowercase().replace(" ", "_")}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.BottomStart,
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = SchibstedGroteskFontFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Live trending list below browse
            val quickPicks = if (feedTracks.isNotEmpty()) feedTracks.take(6) else libraryTracks.asReversed().take(5)
            if (quickPicks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.section_trending),
                        style = MaterialTheme.typography.titleLarge,
                        color = SpotiflyInk,
                        modifier = Modifier.padding(top = 26.dp, bottom = 8.dp),
                    )
                }
                items(quickPicks, key = { "sq_${it.videoId}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentVideoId == track.videoId,
                        isPlaying = state.isPlaying,
                        onPlayClick = { onPlayStreamTrack(track, quickPicks, false) },
                        onMoreClick = { onOpenLiveMenu(track) },
                    )
                }
            }
        } else {
            // Instant vertical autocomplete suggestions list (just like YouTube Music / Laya)
            if (state.searchSuggestions.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                items(state.searchSuggestions.take(6), key = { "sug_$it" }) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .testTag("search_suggestion_$suggestion")
                            .clickable { onRunLiveSearch(suggestion) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = SpotiflyGrey,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = suggestion,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = SpotiflyInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        )
                        IconButton(
                            onClick = { onQueryChange(suggestion) },
                            modifier = Modifier.testTag("search_fill_$suggestion"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NorthWest,
                                contentDescription = "Fill query",
                                tint = SpotiflyGreySubtle,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = SpotiflyDivider)
                }
            }

            if (hasResults) {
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
                                        color = if (selected) SpotiflyOnInk else SpotiflyInk,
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
                            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                        )
                        Surface(
                            onClick = {
                                when (topResult) {
                                    is TopArtistResult -> onOpenLiveDetail(DetailKind.ARTIST, topResult.track, true)
                                    is TopSongResult -> onPlayStreamTrack(topResult.track, matchingSongs, true)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = SpotiflySurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_top_result_card"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                TrackArtwork(
                                    thumbnailUrl = topResult.thumbnailUrl,
                                    maxDecodePx = 220,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(if (topResult.isCircle) CircleShape else RoundedCornerShape(8.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topResult.name,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SpotiflyInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = topResult.sub,
                                        fontSize = 13.sp,
                                        color = SpotiflyGreyBody,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                        )
                    }
                    items(matchingSongs, key = { "s_${it.videoId}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = currentVideoId == track.videoId,
                            isPlaying = state.isPlaying,
                            onPlayClick = { onPlayStreamTrack(track, matchingSongs, true) },
                            onMoreClick = { onOpenLiveMenu(track) },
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
                            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                        )
                    }
                    items(matchingArtists, key = { "a_${it.videoId}" }) { track ->
                        SearchEntityRow(
                            title = track.artist,
                            subtitle = "Artist",
                            thumbnailUrl = track.thumbnailUrl,
                            isCircle = true,
                            onClick = { onOpenLiveDetail(DetailKind.ARTIST, track, true) },
                            testTag = "search_artist_${track.videoId}",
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
                            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                        )
                    }
                    items(matchingAlbums, key = { "al_${it.videoId}" }) { track ->
                        SearchEntityRow(
                            title = track.album,
                            subtitle = "Album · ${track.artist}",
                            thumbnailUrl = track.thumbnailUrl,
                            isCircle = false,
                            onClick = { onOpenLiveDetail(DetailKind.ALBUM, track, true) },
                            testTag = "search_album_${track.videoId}",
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
                            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                        )
                    }
                    items(matchingLists, key = { "pl_${it.id}" }) { pl ->
                        val firstThumb = pl.trackIds.firstOrNull()?.let { id ->
                            libraryTracks.firstOrNull { it.id == id }?.thumbnailUrl
                        } ?: ""
                        SearchEntityRow(
                            title = pl.name,
                            subtitle = "Playlist · ${pl.trackIds.size} songs",
                            thumbnailUrl = firstThumb,
                            isCircle = false,
                            onClick = { onOpenPlaylist(pl.id) },
                            testTag = "search_playlist_${pl.id}",
                        )
                    }
                }
            } else if (state.isSearchingLive) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = SpotiflyInk,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            text = "Searching…",
                            fontSize = 14.sp,
                            color = SpotiflyGrey,
                        )
                    }
                }
            } else if (state.searchQuery.trim().length >= 2 && state.searchSuggestions.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.search_no_results_title, state.searchQuery),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = SpotiflyInk,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.liveSearchError ?: stringResource(R.string.search_no_results_sub),
                            fontSize = 14.sp,
                            color = SpotiflyGrey,
                            textAlign = TextAlign.Center,
                        )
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
            maxDecodePx = 180,
            modifier = Modifier
                .size(48.dp)
                .clip(if (isCircle) CircleShape else RoundedCornerShape(6.dp)),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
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
