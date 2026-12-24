package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import java.io.File
import kotlinx.coroutines.delay
import com.example.model.AppScreen
import com.example.model.DetailKind
import com.example.ui.components.FloatingNavigationAndMiniPlayer
import com.example.ui.components.HiddenYouTubeAudioPlayer
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.TrackMoreMenuSheet
import com.example.ui.components.YouTubeSignInSheet
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.theme.SpotiflyBackground
import com.example.ui.theme.SpotiflyTheme
import com.example.viewmodel.SpotiflyViewModel
import kotlinx.coroutines.flow.distinctUntilChanged

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching {
            Coil.setImageLoader(
                ImageLoader.Builder(applicationContext)
                    .memoryCache {
                        MemoryCache.Builder(applicationContext)
                            .maxSizePercent(0.15)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(applicationContext.filesDir, "spotifly_image_cache"))
                            .maxSizeBytes(64L * 1024L * 1024L)
                            .build()
                    }
                    .respectCacheHeaders(false)
                    .allowHardware(true)
                    .crossfade(false)
                    .build(),
            )
        }
        setContent {
            val vm: SpotiflyViewModel = viewModel()
            val rootState by vm.uiState.collectAsStateWithLifecycle()
            SpotiflyTheme(darkTheme = rootState.settings.darkMode) {
                SpotiflyApp(viewModel = vm)
            }
        }
    }
}

@Composable
fun SpotiflyApp(
    viewModel: SpotiflyViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val seekSignal by viewModel.seekSignal.collectAsStateWithLifecycle()
    val resolvedPlayback by viewModel.resolvedPlayback.collectAsStateWithLifecycle()
    val currentTrack = viewModel.currentTrack(state)
    val activeTab = viewModel.activeTab(state)
    val context = LocalContext.current

    // Gracefully ask for notification permission on Android 13+ when audio starts so media controls appear
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BackHandler(
        enabled = (state.isOnboardingOpen && state.settings.hasCompletedOnboarding) ||
            state.showYouTubeSignInSheet ||
            state.menuTrackId != null ||
            state.isPlayerOpen ||
            state.isStyleOpen ||
            state.isWidgetsOpen ||
            state.isProfileOpen ||
            state.screen != AppScreen.HOME,
    ) {
        viewModel.handleSystemBack()
    }

    val scrollObserver: @Composable (LazyListState) -> Unit = { listState ->
        var prevIndex by remember(listState) { mutableIntStateOf(0) }
        var prevOffset by remember(listState) { mutableIntStateOf(0) }
        LaunchedEffect(listState) {
            snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
                .distinctUntilChanged()
                .collect { (idx, offset) ->
                    val scrollingDown = idx > prevIndex || (idx == prevIndex && offset - prevOffset > 12)
                    val scrollingUp = idx < prevIndex || (idx == prevIndex && prevOffset - offset > 12)
                    val pastHeader = idx > 0 || offset > 90
                    if (scrollingDown && pastHeader) {
                        viewModel.setNavCollapsed(true)
                    } else if (scrollingUp) {
                        viewModel.setNavCollapsed(false)
                    }
                    prevIndex = idx
                    prevOffset = offset
                }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Bottom layer: direct stream or real YouTube Watch WebView (360x220dp) covered by SpotiflyBackground & cover art
        val activeVideoId = currentTrack?.videoId?.takeIf { it.isNotBlank() }
        val activeResolved = resolvedPlayback.takeIf { activeVideoId != null && it.videoId == activeVideoId }
        if (activeVideoId != null && activeResolved != null) {
            HiddenYouTubeAudioPlayer(
                videoId = activeVideoId,
                directStreamUrl = activeResolved.directStreamUrl,
                userAgent = activeResolved.userAgent,
                useWatchWebView = activeResolved.useWatchWebView,
                reloadNonce = state.playerReloadNonce,
                isPlaying = state.isPlaying,
                volume = state.volume,
                fadeIndex = state.settings.fadeIndex,
                normalizeVolume = state.settings.loud,
                seekSignal = seekSignal,
                onProgress = viewModel::onPlayerProgress,
                onPlaybackState = viewModel::onPlayerStateChanged,
                onEnded = viewModel::onTrackEnded,
                onDirectStreamFailed = viewModel::onDirectStreamFailed,
                onAuthRequired = viewModel::onYouTubeAuthRequired,
                onError = viewModel::onPlayerError,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }

        val needsStatusPadding = state.screen != AppScreen.DETAIL &&
            state.screen != AppScreen.PLAYLIST_DETAIL
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SpotiflyBackground)
                .then(if (needsStatusPadding) Modifier.statusBarsPadding() else Modifier),
        ) {
            Crossfade(
                targetState = state.screen,
                animationSpec = tween(220),
                label = "screenCrossfade",
            ) { screen ->
                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        state = state,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onOpenPreferences = viewModel::openOnboardingPreferences,
                        onRefreshFeed = { viewModel.loadHomeFeed(force = true) },
                        onLoadMore = viewModel::loadMoreHome,
                        onToggleDialSource = viewModel::toggleHomeDialSource,
                        onSelectMoodChip = viewModel::selectMoodChip,
                        onPlayStreamTrack = viewModel::playStreamTrack,
                        onOpenLiveMenu = viewModel::openLiveTrackMenu,
                        onOpenArtistByName = viewModel::openArtistByName,
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.SEARCH -> SearchScreen(
                        state = state,
                        onQueryChange = viewModel::onSearchQueryChange,
                        onRunLiveSearch = viewModel::runLiveSearchNow,
                        onClearQuery = viewModel::clearSearchQuery,
                        onUseRecent = viewModel::useRecentSearch,
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecent = viewModel::clearRecentSearches,
                        onSelectFilter = viewModel::selectSearchFilter,
                        onOpenLiveDetail = { kind, track, shouldRemember ->
                            if (shouldRemember) viewModel.rememberCurrentSearch()
                            viewModel.openLiveDetail(kind, track)
                        },
                        onOpenPlaylist = { pid ->
                            viewModel.rememberCurrentSearch()
                            viewModel.openPlaylist(pid)
                        },
                        onPlayStreamTrack = { track, ctx, shouldRemember ->
                            if (shouldRemember) viewModel.rememberCurrentSearch()
                            viewModel.playStreamTrack(track, ctx)
                        },
                        onOpenLiveMenu = viewModel::openLiveTrackMenu,
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.DETAIL -> DetailScreen(
                        kind = state.detailKind,
                        trackId = state.detailTrackId,
                        allTracks = state.tracks,
                        currentTrackId = currentTrack?.id,
                        isPlaying = state.isPlaying,
                        onBack = viewModel::navigateBackFromDetail,
                        onPlayTrack = viewModel::playTrackById,
                        onOpenMenu = viewModel::openTrackMenu,
                        onOpenDetail = viewModel::openDetail,
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.PLAYLISTS -> PlaylistsScreen(
                        state = state,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onSelectSection = viewModel::goScreen,
                        onFlipSort = viewModel::flipPlaylistSort,
                        onOpenCreateDialog = viewModel::openCreatePlaylistDialog,
                        onDismissCreateDialog = viewModel::closeCreatePlaylistDialog,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onOpenPlaylist = viewModel::openPlaylist,
                        onOpenImport = { viewModel.goScreen(AppScreen.SEARCH) },
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.PLAYLIST_DETAIL -> PlaylistDetailScreen(
                        state = state,
                        onBack = { viewModel.goScreen(AppScreen.PLAYLISTS) },
                        onPlayTrack = viewModel::playTrackById,
                        onOpenMenu = viewModel::openTrackMenu,
                        onToggleAdding = viewModel::toggleAddingSongs,
                        onAddSong = viewModel::addSongToSelectedPlaylist,
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.ARTISTS -> ArtistsScreen(
                        artistGroups = remember(state.tracks) { viewModel.artistGroups(state.tracks) },
                        tracksEmpty = state.tracks.isEmpty(),
                        currentTrackId = currentTrack?.id,
                        scrollTargetLetter = state.scrollTargetArtistLetter,
                        onClearScrollTarget = viewModel::clearArtistScrollTarget,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onSelectSection = viewModel::goScreen,
                        onOpenArtist = { id ->
                            viewModel.openDetail(DetailKind.ARTIST, id)
                        },
                        onJumpToLetter = viewModel::jumpToArtistLetter,
                        onOpenImport = { viewModel.goScreen(AppScreen.SEARCH) },
                        scrollObserver = scrollObserver,
                        avatarIndex = state.settings.avatarIndex,
                        customAvatarUri = state.settings.customAvatarUri,
                    )

                    AppScreen.ALBUMS -> AlbumsScreen(
                        state = state,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onSelectSection = viewModel::goScreen,
                        onPullAlbum = viewModel::toggleAlbumPull,
                        onPlayTrack = viewModel::playTrackById,
                        onOpenImport = { viewModel.goScreen(AppScreen.SEARCH) },
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.SONGS -> SongsScreen(
                        state = state,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onSelectSection = viewModel::goScreen,
                        onSongQueryChange = viewModel::onSongQueryChange,
                        onPlayAll = {
                            state.tracks.firstOrNull()?.let { viewModel.playTrackById(it.id) }
                        },
                        onShuffleAll = {
                            if (state.tracks.isNotEmpty()) {
                                viewModel.playTrackByIndex(state.tracks.indices.random())
                            }
                        },
                        onCycleSort = viewModel::cycleSongSort,
                        onPlayTrack = viewModel::playTrackById,
                        onOpenMenu = viewModel::openTrackMenu,
                        onOpenImport = { viewModel.goScreen(AppScreen.SEARCH) },
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.DOWNLOADS -> DownloadsScreen(
                        state = state,
                        onOpenSettings = { viewModel.goScreen(AppScreen.SETTINGS) },
                        onSelectSection = viewModel::goScreen,
                        onPlayOffline = viewModel::playOfflineTrack,
                        onShuffleOffline = {
                            if (state.offlineTracks.isNotEmpty()) {
                                val pick = state.offlineTracks.random()
                                viewModel.playOfflineTrack(pick, state.offlineTracks)
                            }
                        },
                        onRemoveOffline = viewModel::removeOfflineDownload,
                        onExploreMusic = { viewModel.goScreen(AppScreen.SEARCH) },
                        scrollObserver = scrollObserver,
                    )

                    AppScreen.SETTINGS -> SettingsScreen(
                        state = state,
                        onOpenPreferences = viewModel::openOnboardingPreferences,
                        onOpenYouTubeSignIn = viewModel::openYouTubeSignIn,
                        onClearLibrary = viewModel::clearLibrary,
                        onOpenStyle = viewModel::openStyleSettings,
                        onCloseStyle = viewModel::closeStyleSettings,
                        onOpenWidgets = viewModel::openWidgetsSettings,
                        onCloseWidgets = viewModel::closeWidgetsSettings,
                        onOpenProfile = viewModel::openProfileSettings,
                        onCloseProfile = viewModel::closeProfileSettings,
                        onSaveProfile = viewModel::updateProfile,
                        onClearProfile = viewModel::clearProfile,
                        onSelectPlayerStyle = { style ->
                            if (!state.isPlayerOpen && state.isStyleOpen) {
                                viewModel.selectPlayerStyle(style)
                            }
                        },
                        onCycleQuality = viewModel::cycleAudioQuality,
                        onCycleCrossfade = viewModel::cycleCrossfade,
                        onCycleSleepTimer = viewModel::cycleSleepTimer,
                        onOpenDownloads = { viewModel.goScreen(AppScreen.DOWNLOADS) },
                        onClearCache = viewModel::clearAudioCache,
                        onClearDownloads = viewModel::clearAllDownloads,
                        onToggleSetting = viewModel::toggleSetting,
                        scrollObserver = scrollObserver,
                    )
                }
            }
        }

        FloatingNavigationAndMiniPlayer(
            currentTrack = currentTrack,
            isPlaying = state.isPlaying,
            activeTab = activeTab,
            isCollapsed = state.isNavCollapsed,
            onOpenPlayerOrImport = viewModel::openPlayer,
            onTogglePlayPauseOrImport = viewModel::togglePlayPause,
            onNextTrack = viewModel::nextTrack,
            onSelectTab = viewModel::selectTab,
            onExpandNav = { viewModel.setNavCollapsed(false) },
            onQuickSearch = { viewModel.goScreen(AppScreen.SEARCH) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        val menuTrackId = state.menuTrackId
        val menuTrack = menuTrackId?.let { id -> state.tracks.firstOrNull { it.id == id } }
        if (menuTrack != null) {
            TrackMoreMenuSheet(
                track = menuTrack,
                isLiked = menuTrack.id in state.likedTrackIds,
                isDownloaded = state.offlineTracks.any { it.videoId == menuTrack.videoId },
                downloadProgress = state.downloadingProgress[menuTrack.videoId],
                onDismiss = viewModel::closeTrackMenu,
                onPlayNow = viewModel::menuPlayNow,
                onToggleLike = viewModel::menuToggleLike,
                onToggleDownload = viewModel::menuToggleDownload,
                onAddToFavoritesPlaylist = viewModel::menuAddToFavoritesPlaylist,
                onGoToAlbums = viewModel::menuGoToAlbums,
                onRemoveTrack = viewModel::menuRemoveTrack,
            )
        }

        AnimatedVisibility(
            visible = state.isPlayerOpen && currentTrack != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(360),
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(320),
            ),
        ) {
            NowPlayingSheet(
                state = state,
                onClose = viewModel::closePlayer,
                onPlayTrack = viewModel::playTrackById,
                onToggleLike = viewModel::toggleLikeCurrent,
                onSeek = viewModel::seekTo,
                onPrevious = viewModel::previousTrack,
                onTogglePlayPause = viewModel::togglePlayPause,
                onNext = viewModel::nextTrack,
                onVolumeChange = viewModel::setVolume,
                onToggleSubView = viewModel::togglePlayerSubView,
                onToggleShuffle = viewModel::toggleShuffle,
                onToggleRepeat = viewModel::toggleRepeat,
                onLoadLyrics = viewModel::loadLyricsForCurrentTrack,
                onToggleDownload = {
                    currentTrack?.let { viewModel.toggleDownloadTrack(it) }
                },
                onOpenYouTubeSignIn = viewModel::openYouTubeSignIn,
                onRetryPlayback = viewModel::retryPlayback,
            )
        }

        if (state.showYouTubeSignInSheet) {
            YouTubeSignInSheet(
                onDismiss = viewModel::closeYouTubeSignIn,
                onSignedIn = viewModel::onYouTubeSignedIn,
            )
        }

        if (state.isOnboardingOpen) {
            OnboardingScreen(
                initialSettings = state.settings,
                isEditingFromSettings = state.settings.hasCompletedOnboarding,
                onComplete = viewModel::completeOnboarding,
                onSkip = viewModel::skipOnboarding,
            )
        }

        // Pure black launch splash displaying the custom white wave logo
        var showSplash by remember { mutableStateOf(true) }
        val splashScale = remember { Animatable(0.88f) }
        LaunchedEffect(Unit) {
            splashScale.animateTo(1f, animationSpec = tween(durationMillis = 360))
            delay(450)
            showSplash = false
        }
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 400)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_splash_logo),
                    contentDescription = "Spotifly",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(164.dp)
                        .graphicsLayer {
                            scaleX = splashScale.value
                            scaleY = splashScale.value
                        },
                )
            }
        }
    }
}
