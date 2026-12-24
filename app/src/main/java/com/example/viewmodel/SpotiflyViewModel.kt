package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HomeDial
import com.example.data.ImportOutcome
import com.example.data.ListeningHistoryStore
import com.example.data.LiveMusicCatalog
import com.example.data.MusicImportRepository
import com.example.data.PersistedLibrary
import com.example.data.innertube.PlaybackTracker
import com.example.data.lyrics.LrcLibClient
import com.example.data.repository.YtMusicRepository
import com.example.download.DownloadService
import com.example.download.OfflineDownloadsStore
import com.example.download.OfflineTrack
import com.example.model.HomeDialSource
import com.example.model.MoodGenreChip
import com.example.playback.AudioCache
import com.example.ui.screens.OnboardingPreferences
import com.example.model.AppScreen
import com.example.model.DetailKind
import com.example.model.ImportCandidate
import com.example.model.ImportSource
import com.example.model.MainTab
import com.example.model.PlayerStyle
import com.example.model.PlayerSubView
import com.example.model.PlaylistData
import com.example.model.SearchFilter
import com.example.model.SongSort
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.model.Track
import com.example.playback.DirectAudioEngine
import com.example.playback.PlaybackCommandHandler
import com.example.playback.PlaybackSnapshot
import com.example.playback.SleepTimer
import com.example.playback.SpotiflyPlaybackBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class ArtistGroup(
    val letter: String,
    val tracks: List<Track>,
)

@Immutable
data class ResolvedPlayback(
    val videoId: String = "",
    val directStreamUrl: String? = null,
    val userAgent: String = "",
    val useWatchWebView: Boolean = false,
)

class SpotiflyViewModel(application: Application) : AndroidViewModel(application), PlaybackCommandHandler {
    private val appContext = application.applicationContext
    private val repository = MusicImportRepository(appContext)
    private val historyStore = ListeningHistoryStore(appContext)
    private val playbackTracker = PlaybackTracker(historyStore)
    private val liveCatalog = LiveMusicCatalog()

    private val _uiState = MutableStateFlow(SpotiflyUiState())
    val uiState: StateFlow<SpotiflyUiState> = _uiState.asStateFlow()

    private val _seekSignal = MutableStateFlow<Pair<Int, Int>?>(null)
    val seekSignal: StateFlow<Pair<Int, Int>?> = _seekSignal.asStateFlow()
    private var seekNonce = 0

    private val _resolvedPlayback = MutableStateFlow(ResolvedPlayback())
    val resolvedPlayback: StateFlow<ResolvedPlayback> = _resolvedPlayback.asStateFlow()
    private var resolveJob: kotlinx.coroutines.Job? = null
    private var lyricsJob: kotlinx.coroutines.Job? = null
    private var suggestionJob: kotlinx.coroutines.Job? = null
    private var liveSearchJob: kotlinx.coroutines.Job? = null
    private var feedJob: kotlinx.coroutines.Job? = null
    private val persistDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var autoQueue: List<Track> = emptyList()
    private var streamRetryCounts = mutableMapOf<String, Int>()
    private var pendingResumeSecsByVideo = mutableMapOf<String, Int>()
    private var lastSavedProgressMs: Long = 0L
    private var lastListenTickSecs: Int = -1
    private var lastListenTickVideoId: String = ""
    private var lastHistoryFlushMs: Long = 0L

    private val sleepTimer = SleepTimer(
        scope = viewModelScope,
        onFadeMultiplier = { DirectAudioEngine.setSleepFadeMultiplier(it) },
        onTimerFinished = {
            DirectAudioEngine.setPlaying(appContext, false)
            _uiState.update { state ->
                val next = state.copy(isPlaying = false, isBuffering = false)
                persist(next)
                next
            }
        },
    )

    private val directAudioListener = object : DirectAudioEngine.Listener {
        override fun onProgress(currentSecs: Int, durationSecs: Int) {
            onPlayerProgress(currentSecs, durationSecs)
        }

        override fun onPlaybackState(playing: Boolean, buffering: Boolean) {
            onPlayerStateChanged(playing, buffering)
        }

        override fun onEnded() {
            onTrackEnded()
        }

        override fun onStreamDropped(videoId: String, lastPositionSecs: Int) {
            handleDirectStreamDropped(videoId, lastPositionSecs)
        }
    }

    init {
        val saved = repository.loadLibrary()
        val liveVideoId = DirectAudioEngine.currentVideoId()
        val widgetSnap = SpotiflyPlaybackBridge.currentOrPersisted(appContext)

        val liveIdx = if (liveVideoId.isNotBlank()) {
            saved.tracks.indexOfFirst { it.videoId == liveVideoId }
        } else -1

        val restoredIdx = when {
            liveIdx >= 0 -> liveIdx
            saved.tracks.isEmpty() -> -1
            saved.lastTrackId.isNotBlank() && saved.tracks.any { it.id == saved.lastTrackId } ->
                saved.tracks.indexOfFirst { it.id == saved.lastTrackId }
            saved.lastVideoId.isNotBlank() && saved.tracks.any { it.videoId == saved.lastVideoId } ->
                saved.tracks.indexOfFirst { it.videoId == saved.lastVideoId }
            widgetSnap.hasTrack && widgetSnap.videoId.isNotBlank() && saved.tracks.any { it.videoId == widgetSnap.videoId } ->
                saved.tracks.indexOfFirst { it.videoId == widgetSnap.videoId }
            else -> 0
        }

        val restoredTrack = saved.tracks.getOrNull(restoredIdx)
        val liveDuration = if (liveIdx >= 0) DirectAudioEngine.currentDurationSecs() else 0
        val trackDur = when {
            liveDuration > 0 -> liveDuration
            restoredTrack != null && restoredTrack.secs > 0 -> restoredTrack.secs
            widgetSnap.hasTrack && widgetSnap.videoId == restoredTrack?.videoId && widgetSnap.durationSecs > 0 -> widgetSnap.durationSecs
            else -> 0
        }

        val rawSavedPos = when {
            liveIdx >= 0 -> DirectAudioEngine.currentPositionSecs()
            saved.lastPositionSecs > 0 && (restoredTrack?.id == saved.lastTrackId || restoredTrack?.videoId == saved.lastVideoId) ->
                saved.lastPositionSecs
            widgetSnap.hasTrack && widgetSnap.videoId == restoredTrack?.videoId && widgetSnap.positionSecs > 0 ->
                widgetSnap.positionSecs
            else -> 0
        }
        val restoredPos = if (trackDur > 0) rawSavedPos.coerceIn(0, trackDur) else rawSavedPos.coerceAtLeast(0)

        val initialDial = HomeDial.build(saved.tracks, historyStore.history.value)
        _uiState.update {
            it.copy(
                tracks = saved.tracks,
                playlists = saved.playlists,
                likedTrackIds = saved.likedTrackIds,
                recentSearches = saved.recentSearches,
                settings = saved.settings,
                importSource = saved.settings.defaultImportSource,
                currentTrackIndex = restoredIdx,
                positionSecs = restoredPos,
                actualDurationSecs = trackDur,
                isPlaying = liveIdx >= 0 && DirectAudioEngine.isPlayingNow(),
                isBuffering = liveIdx >= 0 && DirectAudioEngine.isBufferingNow(),
                quickPickTrackIds = initialDial.quickPickTrackIds,
                recentPlayedTrackIds = initialDial.recentPlayedTrackIds,
                rankedArtistKeys = initialDial.rankedArtistKeys,
                isOnboardingOpen = !saved.settings.hasCompletedOnboarding,
            )
        }
        OfflineDownloadsStore.init(appContext)
        DirectAudioEngine.setListener(directAudioListener)
        SpotiflyPlaybackBridge.registerHandler(this)
        recomputeDials()
        if (saved.settings.hasCompletedOnboarding) {
            loadHomeFeed()
        }
        viewModelScope.launch {
            OfflineDownloadsStore.downloads.collect { list ->
                _uiState.update { it.copy(offlineTracks = list) }
            }
        }
        viewModelScope.launch {
            OfflineDownloadsStore.progress.collect { prog ->
                _uiState.update { it.copy(downloadingProgress = prog) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = AudioCache.sizeBytes(appContext)
            _uiState.update { it.copy(audioCacheBytes = bytes) }
        }
        viewModelScope.launch {
            playbackTracker.registeredPlays.collect { plays ->
                if (plays > 0) recomputeDials()
            }
        }
        viewModelScope.launch {
            sleepTimer.selectedMinutes.collect { mins ->
                _uiState.update { it.copy(sleepTimerMinutes = mins) }
            }
        }
        viewModelScope.launch {
            sleepTimer.remainingSeconds.collect { secs ->
                _uiState.update { it.copy(sleepTimerRemainingSecs = secs) }
            }
        }
        viewModelScope.launch {
            _uiState
                .map { state ->
                    val track = currentTrack(state)
                    val dur = if (state.actualDurationSecs > 0) state.actualDurationSecs else (track?.secs ?: 0)
                    PlaybackSnapshot(
                        hasTrack = track != null,
                        title = track?.title ?: "Spotifly",
                        artist = track?.artist ?: "Tap play to listen",
                        sourceLabel = if (track != null) track.source.label else "Spotifly",
                        videoId = track?.videoId.orEmpty(),
                        thumbnailUrl = track?.thumbnailUrl.orEmpty(),
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        positionSecs = if (state.isPlaying) (state.positionSecs / 5) * 5 else state.positionSecs,
                        durationSecs = dur,
                        isLiked = track != null && track.id in state.likedTrackIds,
                    )
                }
                .distinctUntilChanged()
                .collect { snap ->
                    SpotiflyPlaybackBridge.updateFromApp(appContext, snap)
                }
        }
    }

    override fun onCleared() {
        historyStore.flush()
        DirectAudioEngine.setSleepFadeMultiplier(1f)
        persist(_uiState.value)
        DirectAudioEngine.setListener(null)
        SpotiflyPlaybackBridge.unregisterHandler(this)
        super.onCleared()
    }

    private fun recomputeDials(state: SpotiflyUiState = _uiState.value) {
        val dial = HomeDial.build(state.tracks, historyStore.history.value)
        val recents = historyStore.recents(36)
        val mostPlayed = historyStore.mostPlayed(36)
        val topArtists = historyStore.topArtists(20)
        val arrangedShelves = HomeDial.arrangedForHome(state.homeShelves)
        val speedDial = HomeDial.buildPool(
            source = state.settings.homeDialSource,
            shelves = arrangedShelves,
            recents = recents,
            mostPlayed = mostPlayed,
        )
        val artistDial = HomeDial.buildArtistDial(
            mostPlayedArtists = topArtists,
            preferredArtists = state.settings.preferredArtists,
            shelves = arrangedShelves,
        )
        _uiState.update {
            it.copy(
                quickPickTrackIds = dial.quickPickTrackIds,
                recentPlayedTrackIds = dial.recentPlayedTrackIds,
                rankedArtistKeys = dial.rankedArtistKeys,
                speedDialEntries = speedDial,
                artistDialNames = artistDial,
            )
        }
    }

    private fun refreshHomeDial(state: SpotiflyUiState = _uiState.value) = recomputeDials(state)

    private fun recordTrackStart(track: Track) {
        lastListenTickSecs = 0
        lastListenTickVideoId = track.videoId
        playbackTracker.onTrackStarted(track)
    }

    fun openOnboardingPreferences() {
        _uiState.update { it.copy(isOnboardingOpen = true) }
    }

    fun skipOnboarding() {
        val wasFirstRun = !_uiState.value.settings.hasCompletedOnboarding
        _uiState.update { state ->
            val next = state.copy(
                isOnboardingOpen = false,
                settings = state.settings.copy(hasCompletedOnboarding = true),
            )
            persist(next)
            next
        }
        if (wasFirstRun || _uiState.value.homeShelves.isEmpty()) {
            loadHomeFeed(force = true)
        }
    }

    fun completeOnboarding(prefs: OnboardingPreferences) {
        _uiState.update { state ->
            val updatedSettings = state.settings.copy(
                userName = prefs.userName.ifBlank { state.settings.userName },
                hasCompletedOnboarding = true,
                preferredLanguages = prefs.preferredLanguages,
                preferredGenres = prefs.preferredGenres,
                dislikedGenres = prefs.dislikedGenres,
                preferredArtists = prefs.preferredArtists,
                preferredMoods = prefs.preferredMoods,
            )
            val next = state.copy(
                settings = updatedSettings,
                isOnboardingOpen = false,
                activeMoodFilter = null,
            )
            persist(next)
            next
        }
        recomputeDials()
        loadHomeFeed(force = true)
    }

    fun toggleHomeDialSource() {
        _uiState.update { state ->
            val nextSrc = if (state.settings.homeDialSource == HomeDialSource.YOUTUBE) {
                HomeDialSource.HISTORY
            } else HomeDialSource.YOUTUBE
            val next = state.copy(settings = state.settings.copy(homeDialSource = nextSrc))
            persist(next)
            next
        }
        recomputeDials()
    }

    fun loadHomeFeed(force: Boolean = false) {
        val current = _uiState.value
        if (!force && (current.isLoadingFeed || current.homeShelves.isNotEmpty())) return
        feedJob?.cancel()
        _uiState.update { it.copy(isLoadingFeed = true, feedError = null) }
        feedJob = viewModelScope.launch {
            val feed = runCatching { liveCatalog.fetchHomeFeed(_uiState.value.settings) }.getOrNull()
            if (feed != null && feed.allTracks.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        homeShelves = feed.shelves,
                        newReleasesShelf = feed.newReleases,
                        moodGenreChips = feed.moodGenres,
                        homeContinuationToken = feed.continuationToken,
                        feedQuickPicks = feed.quickPicks,
                        feedTrending = feed.trending,
                        feedDiscover = feed.discoverMore,
                        isLoadingFeed = false,
                        feedError = null,
                        activeMoodFilter = null,
                    )
                }
                recomputeDials()
            } else {
                _uiState.update {
                    it.copy(
                        isLoadingFeed = false,
                        feedError = "Could not load music feed. Check your connection.",
                    )
                }
            }
        }
    }

    fun loadMoreHome() {
        val current = _uiState.value
        val token = current.homeContinuationToken ?: return
        if (current.isLoadingMoreHome) return
        _uiState.update { it.copy(isLoadingMoreHome = true) }
        viewModelScope.launch {
            val (moreShelves, nextToken) = liveCatalog.fetchMoreHome(token)
            _uiState.update { state ->
                val existingTitles = state.homeShelves.map { it.title.lowercase() }.toSet()
                val fresh = moreShelves.filter { it.title.lowercase() !in existingTitles }
                state.copy(
                    homeShelves = state.homeShelves + fresh,
                    homeContinuationToken = nextToken,
                    isLoadingMoreHome = false,
                )
            }
            recomputeDials()
        }
    }

    fun selectMoodChip(chip: MoodGenreChip) {
        val current = _uiState.value
        if (current.activeMoodFilter == chip.label) {
            loadHomeFeed(force = true)
            return
        }
        _uiState.update { it.copy(activeMoodFilter = chip.label, isLoadingFeed = true) }
        viewModelScope.launch {
            val tracks = liveCatalog.fetchMoodTracks(chip)
            if (tracks.isNotEmpty()) {
                _uiState.update { state ->
                    val moodShelf = com.example.model.HomeShelf(chip.label, tracks)
                    val others = state.homeShelves.filterNot { it.title.equals(chip.label, true) }
                    state.copy(
                        homeShelves = listOf(moodShelf) + others,
                        isLoadingFeed = false,
                        feedError = null,
                    )
                }
                recomputeDials()
            } else {
                _uiState.update { it.copy(isLoadingFeed = false) }
            }
        }
    }

    fun openArtistByName(artistName: String) {
        val clean = artistName.trim()
        if (clean.isEmpty()) return
        goScreen(AppScreen.SEARCH)
        runLiveSearchNow(clean)
    }

    private fun ensureTrackInList(track: Track): Int {
        var resolvedIndex = -1
        _uiState.update { state ->
            val existingIdx = state.tracks.indexOfFirst { it.id == track.id || (track.videoId.isNotBlank() && it.videoId == track.videoId) }
            if (existingIdx >= 0) {
                resolvedIndex = existingIdx
                state
            } else {
                val updated = state.tracks + track
                resolvedIndex = updated.lastIndex
                val next = state.copy(tracks = updated)
                persist(next)
                next
            }
        }
        return resolvedIndex
    }

    fun playStreamTrack(track: Track, contextTracks: List<Track> = emptyList()) {
        if (contextTracks.isNotEmpty()) {
            autoQueue = contextTracks.distinctBy { it.videoId }
        }
        val idx = ensureTrackInList(track)
        if (idx >= 0) {
            playTrackByIndex(idx)
        }
    }

    fun openLiveDetail(kind: DetailKind, track: Track) {
        val idx = ensureTrackInList(track)
        val id = _uiState.value.tracks.getOrNull(idx)?.id ?: track.id
        openDetail(kind, id)
    }

    fun openLiveArtist(track: Track) {
        openLiveDetail(DetailKind.ARTIST, track)
    }

    fun openLiveTrackMenu(track: Track) {
        val idx = ensureTrackInList(track)
        val id = _uiState.value.tracks.getOrNull(idx)?.id ?: track.id
        openTrackMenu(id)
    }

    fun toggleSaveLiveTrack(track: Track) {
        val idx = ensureTrackInList(track)
        val id = _uiState.value.tracks.getOrNull(idx)?.id ?: return
        _uiState.update { state ->
            val nextLiked = if (id in state.likedTrackIds) state.likedTrackIds - id else state.likedTrackIds + id
            val next = state.copy(likedTrackIds = nextLiked)
            persist(next)
            next
        }
    }

    override fun onExternalPlayPause() = togglePlayPause()
    override fun onExternalNext() = nextTrack()
    override fun onExternalPrevious() = previousTrack()
    override fun onExternalToggleLike() = toggleLikeCurrent()
    override fun onExternalSeekTo(secs: Int) = seekTo(secs)
    override fun onExternalPauseAndHide() {
        DirectAudioEngine.setPlaying(appContext, false)
        _uiState.update { state ->
            val next = state.copy(isPlaying = false, isBuffering = false)
            persist(next)
            next
        }
    }

    private fun persist(state: SpotiflyUiState = _uiState.value) {
        val current = state.tracks.getOrNull(state.currentTrackIndex)
        val snapshot = PersistedLibrary(
            tracks = state.tracks,
            playlists = state.playlists,
            likedTrackIds = state.likedTrackIds,
            recentSearches = state.recentSearches,
            settings = state.settings,
            lastTrackId = current?.id.orEmpty(),
            lastVideoId = current?.videoId.orEmpty(),
            lastPositionSecs = state.positionSecs.coerceAtLeast(0),
        )
        viewModelScope.launch(persistDispatcher) {
            repository.saveLibrary(snapshot)
        }
    }

    fun activeTab(state: SpotiflyUiState = _uiState.value): MainTab {
        val base = if (state.screen == AppScreen.DETAIL) state.detailFrom else state.screen
        return when (base) {
            AppScreen.HOME -> MainTab.HOME
            AppScreen.SEARCH -> MainTab.SEARCH
            AppScreen.SETTINGS -> MainTab.SETTINGS
            else -> MainTab.LIBRARY
        }
    }

    fun currentTrack(state: SpotiflyUiState = _uiState.value): Track? {
        return state.tracks.getOrNull(state.currentTrackIndex)
    }

    fun goScreen(screen: AppScreen) {
        _uiState.update {
            it.copy(
                screen = screen,
                isNavCollapsed = false,
                isStyleOpen = false,
                isWidgetsOpen = false,
                isProfileOpen = false,
                isAddingSongs = false,
                menuTrackId = null,
            )
        }
    }

    fun selectTab(tab: MainTab) {
        val target = when (tab) {
            MainTab.HOME -> AppScreen.HOME
            MainTab.SEARCH -> AppScreen.SEARCH
            MainTab.LIBRARY -> AppScreen.PLAYLISTS
            MainTab.SETTINGS -> AppScreen.SETTINGS
        }
        goScreen(target)
    }

    fun openDetail(kind: DetailKind, trackId: String) {
        _uiState.update { state ->
            val from = if (state.screen == AppScreen.DETAIL) state.detailFrom else state.screen
            state.copy(
                screen = AppScreen.DETAIL,
                detailKind = kind,
                detailTrackId = trackId,
                detailFrom = from,
                isNavCollapsed = false,
                isStyleOpen = false,
                menuTrackId = null,
            )
        }
    }

    fun navigateBackFromDetail() {
        _uiState.update { state ->
            state.copy(
                screen = state.detailFrom,
                isNavCollapsed = false,
            )
        }
    }

    fun openPlaylist(playlistId: String) {
        _uiState.update {
            it.copy(
                screen = AppScreen.PLAYLIST_DETAIL,
                selectedListId = playlistId,
                isAddingSongs = false,
                isNavCollapsed = false,
                menuTrackId = null,
            )
        }
    }

    private fun resolvePlaybackForVideoId(
        videoId: String,
        forceRefresh: Boolean = false,
        resumePositionSecs: Int? = null,
    ) {
        if (videoId.isBlank()) return
        val existing = _resolvedPlayback.value
        val snap = _uiState.value
        if (!forceRefresh && existing.videoId == videoId && (existing.directStreamUrl != null || existing.useWatchWebView)) {
            if (!existing.directStreamUrl.isNullOrBlank()) {
                DirectAudioEngine.load(
                    context = appContext,
                    videoId = videoId,
                    streamUrl = existing.directStreamUrl,
                    userAgent = existing.userAgent,
                    startPositionSecs = resumePositionSecs ?: snap.positionSecs,
                    shouldPlay = snap.isPlaying,
                    volume = snap.volume,
                    fadeIdx = snap.settings.fadeIndex,
                    normalize = snap.settings.loud,
                )
            }
            return
        }
        resolveJob?.cancel()
        if (!forceRefresh) {
            streamRetryCounts.remove(videoId)
        }
        if (resumePositionSecs != null) {
            pendingResumeSecsByVideo[videoId] = resumePositionSecs
        }
        _resolvedPlayback.value = ResolvedPlayback(videoId = videoId)
        resolveJob = viewModelScope.launch {
            // 1. Offline downloaded file ALWAYS takes priority (zero internet, zero Wi-Fi lock)
            if (!forceRefresh) {
                val offlineFile = OfflineDownloadsStore.localFileFor(appContext, videoId)
                val cachedFile = offlineFile ?: AudioCache.cachedFileFor(appContext, videoId)
                if (cachedFile != null) {
                    val latest = _uiState.value
                    if (currentTrack(latest)?.videoId != videoId) return@launch
                    val startAt = pendingResumeSecsByVideo.remove(videoId) ?: latest.positionSecs
                    val localUri = "file://${cachedFile.absolutePath}"
                    _resolvedPlayback.value = ResolvedPlayback(
                        videoId = videoId,
                        directStreamUrl = localUri,
                        userAgent = "",
                        useWatchWebView = false,
                    )
                    DirectAudioEngine.load(
                        context = appContext,
                        videoId = videoId,
                        streamUrl = localUri,
                        userAgent = "",
                        startPositionSecs = startAt,
                        shouldPlay = latest.isPlaying,
                        volume = latest.volume,
                        fadeIdx = latest.settings.fadeIndex,
                        normalize = latest.settings.loud,
                    )
                    return@launch
                }
            }

            val res = repository.resolveDirectAudio(videoId, _uiState.value.settings.qualityIndex)
            val currentVid = currentTrack(_uiState.value)?.videoId
            if (res.durationSecs != null && res.durationSecs > 0) {
                _uiState.update { state ->
                    val updatedTracks = state.tracks.map { t ->
                        if (t.videoId == videoId && t.secs != res.durationSecs) t.copy(secs = res.durationSecs) else t
                    }
                    val next = state.copy(
                        tracks = updatedTracks,
                        actualDurationSecs = if (currentVid == videoId) res.durationSecs else state.actualDurationSecs,
                    )
                    if (updatedTracks != state.tracks) persist(next)
                    next
                }
            }
            val latestState = _uiState.value
            if (currentTrack(latestState)?.videoId != videoId) return@launch
            if (!res.streamUrl.isNullOrBlank()) {
                val startAt = pendingResumeSecsByVideo.remove(videoId) ?: latestState.positionSecs
                _resolvedPlayback.value = ResolvedPlayback(
                    videoId = videoId,
                    directStreamUrl = res.streamUrl,
                    userAgent = res.userAgent,
                    useWatchWebView = false,
                )
                DirectAudioEngine.load(
                    context = appContext,
                    videoId = videoId,
                    streamUrl = res.streamUrl,
                    userAgent = res.userAgent,
                    startPositionSecs = startAt,
                    shouldPlay = latestState.isPlaying,
                    volume = latestState.volume,
                    fadeIdx = latestState.settings.fadeIndex,
                    normalize = latestState.settings.loud,
                )
            } else {
                DirectAudioEngine.stopAndRelease(clearMetadata = true)
                _resolvedPlayback.value = ResolvedPlayback(
                    videoId = videoId,
                    directStreamUrl = null,
                    userAgent = res.userAgent,
                    useWatchWebView = true,
                )
            }
        }
    }

    private fun handleDirectStreamDropped(videoId: String, lastPositionSecs: Int) {
        val currentVid = currentTrack(_uiState.value)?.videoId
        if (currentVid != videoId || !_uiState.value.isPlaying) return
        val retries = streamRetryCounts[videoId] ?: 0
        if (retries < 2) {
            streamRetryCounts[videoId] = retries + 1
            pendingResumeSecsByVideo[videoId] = lastPositionSecs.coerceAtLeast(0)
            _uiState.update { it.copy(isBuffering = true, playerError = null) }
            resolvePlaybackForVideoId(videoId, forceRefresh = true, resumePositionSecs = lastPositionSecs)
        } else {
            onDirectStreamFailed(videoId)
        }
    }

    fun onDirectStreamFailed(videoId: String) {
        val current = _resolvedPlayback.value
        if (current.videoId == videoId) {
            DirectAudioEngine.stopAndRelease(clearMetadata = true)
            _resolvedPlayback.value = current.copy(
                directStreamUrl = null,
                useWatchWebView = true,
            )
        }
    }

    fun playTrackByIndex(trackIndex: Int) {
        var targetTrack: Track? = null
        _uiState.update { state ->
            if (trackIndex !in state.tracks.indices) return@update state
            val track = state.tracks[trackIndex]
            targetTrack = track
            val sameLyrics = state.lyricsTrackId == track.id
            val next = state.copy(
                currentTrackIndex = trackIndex,
                isPlaying = true,
                isBuffering = true,
                playerError = null,
                requiresYouTubeSignIn = false,
                positionSecs = 0,
                actualDurationSecs = track.secs,
                lyricsTrackId = if (sameLyrics) state.lyricsTrackId else null,
                currentLyrics = if (sameLyrics) state.currentLyrics else null,
                isLoadingLyrics = if (sameLyrics) state.isLoadingLyrics else false,
            )
            persist(next)
            next
        }
        targetTrack?.let {
            recordTrackStart(it)
            resolvePlaybackForVideoId(it.videoId, forceRefresh = false, resumePositionSecs = 0)
        }
    }

    fun playTrackById(trackId: String) {
        val idx = _uiState.value.tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0) playTrackByIndex(idx)
    }

    fun togglePlayPause() {
        var targetVideoId: String? = null
        var pausedDirect = false
        var startFeedTrack: Track? = null
        _uiState.update { state ->
            if (state.currentTrackIndex !in state.tracks.indices) {
                if (state.tracks.isNotEmpty()) {
                    targetVideoId = state.tracks[0].videoId
                    state.copy(
                        currentTrackIndex = 0,
                        isPlaying = true,
                        isBuffering = true,
                        playerError = null,
                        requiresYouTubeSignIn = false,
                    )
                } else {
                    val fallback = (state.feedQuickPicks + state.feedTrending).firstOrNull()
                    if (fallback != null) {
                        startFeedTrack = fallback
                        state
                    } else {
                        state.copy(screen = AppScreen.SEARCH)
                    }
                }
            } else {
                val nowPlaying = !state.isPlaying
                if (nowPlaying) {
                    targetVideoId = state.tracks[state.currentTrackIndex].videoId
                } else {
                    pausedDirect = true
                }
                state.copy(
                    isPlaying = nowPlaying,
                    isBuffering = if (nowPlaying) state.isBuffering else false,
                    playerError = if (nowPlaying) null else state.playerError,
                    requiresYouTubeSignIn = if (nowPlaying) false else state.requiresYouTubeSignIn,
                )
            }
        }
        startFeedTrack?.let { first ->
            val st = _uiState.value
            playStreamTrack(first, (st.feedQuickPicks + st.feedTrending + st.feedDiscover).distinctBy { it.videoId })
            return
        }
        if (pausedDirect) {
            DirectAudioEngine.setPlaying(appContext, false)
            persist(_uiState.value)
        } else {
            targetVideoId?.let { vid ->
                if (DirectAudioEngine.isActiveFor(vid)) {
                    DirectAudioEngine.setPlaying(appContext, true)
                } else {
                    resolvePlaybackForVideoId(vid, resumePositionSecs = _uiState.value.positionSecs)
                }
            }
        }
    }

    fun nextTrack() {
        val currentState = _uiState.value
        val activeTrack = currentTrack(currentState)
        if (autoQueue.size > 1 && activeTrack != null && !currentState.shuffle) {
            val qIdx = autoQueue.indexOfFirst { it.videoId == activeTrack.videoId }
            if (qIdx in 0 until autoQueue.lastIndex) {
                playStreamTrack(autoQueue[qIdx + 1], autoQueue)
                return
            }
        }
        var nextTrackObj: Track? = null
        _uiState.update { state ->
            if (state.tracks.isEmpty()) return@update state
            val nextIdx = if (state.shuffle && state.tracks.size > 1) {
                val choices = state.tracks.indices.filter { it != state.currentTrackIndex }
                choices.random()
            } else {
                (state.currentTrackIndex + 1) % state.tracks.size
            }
            val targetTrack = state.tracks[nextIdx]
            nextTrackObj = targetTrack
            val sameLyrics = state.lyricsTrackId == targetTrack.id
            val next = state.copy(
                currentTrackIndex = nextIdx,
                isPlaying = true,
                isBuffering = true,
                playerError = null,
                requiresYouTubeSignIn = false,
                positionSecs = 0,
                actualDurationSecs = targetTrack.secs,
                lyricsTrackId = if (sameLyrics) state.lyricsTrackId else null,
                currentLyrics = if (sameLyrics) state.currentLyrics else null,
                isLoadingLyrics = if (sameLyrics) state.isLoadingLyrics else false,
            )
            persist(next)
            next
        }
        nextTrackObj?.let {
            recordTrackStart(it)
            resolvePlaybackForVideoId(it.videoId, forceRefresh = false, resumePositionSecs = 0)
        }
    }

    fun previousTrack() {
        val currentState = _uiState.value
        val activeTrack = currentTrack(currentState)
        if (currentState.positionSecs <= 3 && autoQueue.size > 1 && activeTrack != null) {
            val qIdx = autoQueue.indexOfFirst { it.videoId == activeTrack.videoId }
            if (qIdx > 0) {
                playStreamTrack(autoQueue[qIdx - 1], autoQueue)
                return
            }
        }
        var prevTrackObj: Track? = null
        _uiState.update { state ->
            if (state.tracks.isEmpty()) return@update state
            if (state.positionSecs > 3) {
                seekTo(0)
                state.copy(positionSecs = 0)
            } else {
                val n = state.tracks.size
                val prevIdx = (state.currentTrackIndex + n - 1) % n
                val targetTrack = state.tracks[prevIdx]
                prevTrackObj = targetTrack
                val sameLyrics = state.lyricsTrackId == targetTrack.id
                val next = state.copy(
                    currentTrackIndex = prevIdx,
                    isPlaying = true,
                    isBuffering = true,
                    playerError = null,
                    requiresYouTubeSignIn = false,
                    positionSecs = 0,
                    actualDurationSecs = targetTrack.secs,
                    lyricsTrackId = if (sameLyrics) state.lyricsTrackId else null,
                    currentLyrics = if (sameLyrics) state.currentLyrics else null,
                    isLoadingLyrics = if (sameLyrics) state.isLoadingLyrics else false,
                )
                persist(next)
                next
            }
        }
        prevTrackObj?.let {
            recordTrackStart(it)
            resolvePlaybackForVideoId(it.videoId, forceRefresh = false, resumePositionSecs = 0)
        }
    }

    fun seekTo(seconds: Int) {
        val state = _uiState.value
        val track = currentTrack(state) ?: return
        val max = (if (state.actualDurationSecs > 0) state.actualDurationSecs else track.secs).coerceAtLeast(1)
        val clamped = seconds.coerceIn(0, max)
        _uiState.update { state ->
            val next = state.copy(positionSecs = clamped)
            persist(next)
            next
        }
        if (DirectAudioEngine.isActiveFor(track.videoId)) {
            DirectAudioEngine.seekTo(clamped)
        }
        seekNonce += 1
        _seekSignal.value = seekNonce to clamped
    }

    fun onPlayerProgress(currentSecs: Int, durationSecs: Int) {
        val nowMs = System.currentTimeMillis()
        val shouldThrottleSave = (nowMs - lastSavedProgressMs) >= 5000L
        _uiState.update { state ->
            val current = state.tracks.getOrNull(state.currentTrackIndex)
            val durationUpdated = current != null && durationSecs > 0 && current.secs != durationSecs
            val updatedTracks = if (durationUpdated) {
                state.tracks.mapIndexed { i, t ->
                    if (i == state.currentTrackIndex) t.copy(secs = durationSecs) else t
                }
            } else state.tracks

            val next = state.copy(
                tracks = updatedTracks,
                positionSecs = currentSecs.coerceAtLeast(0),
                actualDurationSecs = if (durationSecs > 0) durationSecs else state.actualDurationSecs,
            )
            if (durationUpdated || shouldThrottleSave) {
                lastSavedProgressMs = nowMs
                persist(next)
            }
            next
        }
        val activeTrack = currentTrack(_uiState.value)
        if (activeTrack != null && _uiState.value.isPlaying) {
            if (lastListenTickVideoId == activeTrack.videoId && lastListenTickSecs >= 0) {
                val deltaSecs = currentSecs - lastListenTickSecs
                if (deltaSecs in 1..5) {
                    val flushNow = (nowMs - lastHistoryFlushMs) >= 15_000L
                    historyStore.addListenDuration(activeTrack.videoId, deltaSecs * 1000L, persistNow = flushNow)
                    if (flushNow) lastHistoryFlushMs = nowMs
                }
            }
            lastListenTickVideoId = activeTrack.videoId
            lastListenTickSecs = currentSecs
        }
    }

    fun onPlayerStateChanged(playing: Boolean, buffering: Boolean) {
        _uiState.update { state ->
            state.copy(
                isPlaying = playing,
                isBuffering = buffering,
                playerError = if (playing) null else state.playerError,
            )
        }
    }

    fun onTrackEnded() {
        val state = _uiState.value
        if (state.tracks.isEmpty()) return
        if (state.repeat) {
            seekTo(0)
            _uiState.update { it.copy(positionSecs = 0, isPlaying = true) }
        } else if (state.settings.gapless) {
            nextTrack()
        } else {
            _uiState.update { it.copy(isPlaying = false, isBuffering = false) }
            viewModelScope.launch {
                kotlinx.coroutines.delay(450)
                if (!_uiState.value.isPlaying) {
                    nextTrack()
                }
            }
        }
    }

    fun onPlayerError(message: String) {
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                playerError = message,
            )
        }
    }

    fun onYouTubeAuthRequired(message: String) {
        _uiState.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                requiresYouTubeSignIn = true,
                playerError = message,
            )
        }
    }

    fun openYouTubeSignIn() {
        _uiState.update { it.copy(showYouTubeSignInSheet = true) }
    }

    fun closeYouTubeSignIn() {
        _uiState.update { it.copy(showYouTubeSignInSheet = false) }
    }

    fun openYouTubeBrowser() {
        DirectAudioEngine.setPlaying(appContext, false)
        _uiState.update {
            it.copy(
                showYouTubeBrowser = true,
                isPlaying = false,
                isBuffering = false,
                browserImportStatus = null,
                browserImportError = null,
                isBrowserImporting = false,
            )
        }
    }

    fun closeYouTubeBrowser() {
        _uiState.update {
            it.copy(
                showYouTubeBrowser = false,
                browserImportStatus = null,
                browserImportError = null,
                isBrowserImporting = false,
            )
        }
    }

    fun clearBrowserFeedback() {
        _uiState.update {
            it.copy(browserImportStatus = null, browserImportError = null)
        }
    }

    fun importFromBrowserUrl(url: String, preferPlaylist: Boolean = false) {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || _uiState.value.isBrowserImporting) return
        _uiState.update {
            it.copy(
                isBrowserImporting = true,
                browserImportStatus = null,
                browserImportError = null,
            )
        }
        viewModelScope.launch {
            when (val outcome = repository.importFromInput(trimmed, preferPlaylist = preferPlaylist)) {
                is ImportOutcome.TracksImported -> {
                    val resultMsg = addImportedTracks(
                        newTracks = outcome.tracks,
                        playlistName = outcome.playlistName,
                        keepCandidates = false,
                        autoPlayIfEmpty = false,
                        fromBrowser = true,
                    )
                    _uiState.update {
                        it.copy(
                            isBrowserImporting = false,
                            browserImportStatus = resultMsg,
                            browserImportError = null,
                        )
                    }
                }
                is ImportOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isBrowserImporting = false,
                            browserImportError = outcome.message,
                        )
                    }
                }
                is ImportOutcome.SearchResults -> {
                    _uiState.update {
                        it.copy(
                            isBrowserImporting = false,
                            browserImportError = "Open a song or playlist page to add it.",
                        )
                    }
                }
            }
        }
    }

    fun importBrowserQueue(items: List<Pair<String, Boolean>>, onComplete: () -> Unit = {}) {
        if (items.isEmpty() || _uiState.value.isBrowserImporting) return
        _uiState.update {
            it.copy(
                isBrowserImporting = true,
                browserImportStatus = null,
                browserImportError = null,
            )
        }
        viewModelScope.launch {
            var addedCount = 0
            var failedCount = 0
            for ((url, isPlaylist) in items) {
                when (val outcome = repository.importFromInput(url.trim(), preferPlaylist = isPlaylist)) {
                    is ImportOutcome.TracksImported -> {
                        val before = _uiState.value.tracks.size
                        addImportedTracks(
                            newTracks = outcome.tracks,
                            playlistName = outcome.playlistName,
                            keepCandidates = false,
                            autoPlayIfEmpty = false,
                            fromBrowser = true,
                        )
                        val delta = (_uiState.value.tracks.size - before).coerceAtLeast(0)
                        addedCount += delta
                    }
                    else -> failedCount += 1
                }
            }
            val msg = when {
                addedCount > 0 && failedCount == 0 -> "Added $addedCount song${if (addedCount == 1) "" else "s"} from list"
                addedCount > 0 -> "Added $addedCount songs ($failedCount failed)"
                failedCount > 0 -> null
                else -> "All songs from list are already in your library."
            }
            val err = if (addedCount == 0 && failedCount > 0) "Could not import selected songs." else null
            _uiState.update {
                it.copy(
                    isBrowserImporting = false,
                    browserImportStatus = msg,
                    browserImportError = err,
                )
            }
            onComplete()
        }
    }

    fun onYouTubeSignedIn() {
        val currentVid = currentTrack()?.videoId
        _uiState.update {
            it.copy(
                showYouTubeSignInSheet = false,
                requiresYouTubeSignIn = false,
                playerError = null,
                isPlaying = currentVid != null,
                isBuffering = currentVid != null,
                playerReloadNonce = it.playerReloadNonce + 1,
            )
        }
        if (currentVid != null) {
            _resolvedPlayback.value = ResolvedPlayback(
                videoId = currentVid,
                directStreamUrl = null,
                useWatchWebView = true,
            )
        }
    }

    fun retryPlayback() {
        val currentVid = currentTrack()?.videoId ?: return
        _uiState.update {
            it.copy(
                requiresYouTubeSignIn = false,
                playerError = null,
                isPlaying = true,
                isBuffering = true,
                playerReloadNonce = it.playerReloadNonce + 1,
            )
        }
        resolvePlaybackForVideoId(currentVid, forceRefresh = true)
    }

    fun setVolume(volume: Int) {
        val clamped = volume.coerceIn(0, 100)
        _uiState.update { it.copy(volume = clamped) }
        val s = _uiState.value.settings
        DirectAudioEngine.updateAudioSettings(clamped, s.fadeIndex, s.loud)
    }

    fun openPlayer() {
        val state = _uiState.value
        if (state.currentTrackIndex in state.tracks.indices) {
            _uiState.update { it.copy(isPlayerOpen = true) }
        } else {
            val fallback = state.tracks.firstOrNull() ?: (state.feedQuickPicks + state.feedTrending).firstOrNull()
            if (fallback != null) {
                playStreamTrack(fallback, (state.feedQuickPicks + state.feedTrending + state.feedDiscover).distinctBy { it.videoId })
                _uiState.update { it.copy(isPlayerOpen = true) }
            } else {
                goScreen(AppScreen.SEARCH)
            }
        }
    }

    fun closePlayer() {
        _uiState.update { it.copy(isPlayerOpen = false) }
    }

    fun loadLyricsForCurrentTrack() {
        val track = currentTrack() ?: return
        val snapshot = _uiState.value
        if (snapshot.lyricsTrackId == track.id && (snapshot.currentLyrics != null || snapshot.isLoadingLyrics)) {
            return
        }
        lyricsJob?.cancel()
        _uiState.update {
            it.copy(
                lyricsTrackId = track.id,
                currentLyrics = null,
                isLoadingLyrics = true,
            )
        }
        lyricsJob = viewModelScope.launch {
            val existing = repository.fetchLyrics(track.title, track.artist, track.videoId)
            val lyrics = existing ?: runCatching {
                val synced = LrcLibClient.fetchSyncedLyrics(track.title, track.artist)
                if (synced.isNotEmpty()) synced.joinToString("\n") { it.text } else null
            }.getOrNull()
            if (currentTrack()?.id != track.id) return@launch
            _uiState.update {
                it.copy(
                    lyricsTrackId = track.id,
                    currentLyrics = lyrics,
                    isLoadingLyrics = false,
                )
            }
        }
    }

    fun togglePlayerSubView(subView: PlayerSubView) {
        _uiState.update { state ->
            val next = if (state.playerSubView == subView) PlayerSubView.ART else subView
            state.copy(playerSubView = next)
        }
        if (_uiState.value.playerSubView == PlayerSubView.LYRICS) {
            loadLyricsForCurrentTrack()
        }
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffle = !it.shuffle) }
    }

    fun toggleRepeat() {
        _uiState.update { it.copy(repeat = !it.repeat) }
    }

    fun toggleLikeCurrent() {
        val track = currentTrack() ?: return
        _uiState.update { state ->
            val nextLiked = if (track.id in state.likedTrackIds) {
                state.likedTrackIds - track.id
            } else {
                state.likedTrackIds + track.id
            }
            val next = state.copy(likedTrackIds = nextLiked)
            persist(next)
            next
        }
    }

    fun setNavCollapsed(collapsed: Boolean) {
        _uiState.update { state ->
            if (state.isNavCollapsed == collapsed) state else state.copy(isNavCollapsed = collapsed)
        }
    }

    // --- Import Flow ---

    fun openImportSheet(source: ImportSource? = null) {
        _uiState.update { state ->
            state.copy(
                isImportSheetOpen = true,
                importSource = source ?: state.settings.defaultImportSource,
                importError = null,
                importStatus = null,
            )
        }
    }

    fun closeImportSheet() {
        _uiState.update {
            it.copy(
                isImportSheetOpen = false,
                importError = null,
                importStatus = null,
            )
        }
    }

    fun setImportSource(source: ImportSource) {
        _uiState.update { it.copy(importSource = source, importError = null) }
    }

    fun onImportInputChange(input: String) {
        _uiState.update { it.copy(importInput = input, importError = null) }
    }

    fun submitImport() {
        val snapshot = _uiState.value
        if (snapshot.isImporting) return
        val input = snapshot.importInput.trim()
        if (input.isEmpty()) {
            _uiState.update {
                it.copy(importError = "Paste a song or playlist link, or enter a name to search.")
            }
            return
        }

        _uiState.update {
            it.copy(
                isImporting = true,
                importError = null,
                importStatus = null,
                importCandidates = emptyList(),
            )
        }

        viewModelScope.launch {
            when (val outcome = repository.importFromInput(input)) {
                is ImportOutcome.TracksImported -> {
                    addImportedTracks(outcome.tracks, outcome.playlistName)
                }
                is ImportOutcome.SearchResults -> {
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            importCandidates = outcome.candidates,
                            importStatus = "Found ${outcome.candidates.size} results. Tap + to import.",
                        )
                    }
                }
                is ImportOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            importError = outcome.message,
                        )
                    }
                }
            }
        }
    }

    fun importCandidate(candidate: ImportCandidate) {
        if (candidate.isPlaylist && !candidate.playlistId.isNullOrBlank()) {
            if (_uiState.value.isImporting) return
            _uiState.update { it.copy(isImporting = true, importError = null) }
            viewModelScope.launch {
                when (val outcome = repository.importPlaylistCandidate(candidate)) {
                    is ImportOutcome.TracksImported -> {
                        addImportedTracks(outcome.tracks, outcome.playlistName ?: candidate.title, keepCandidates = true)
                    }
                    is ImportOutcome.Error -> {
                        _uiState.update { it.copy(isImporting = false, importError = outcome.message) }
                    }
                    is ImportOutcome.SearchResults -> {
                        _uiState.update { it.copy(isImporting = false) }
                    }
                }
            }
            return
        }

        val id = UUID.randomUUID().toString()
        val track = Track(
            id = id,
            title = candidate.title,
            artist = candidate.artist,
            album = candidate.album,
            secs = candidate.secs,
            thumbnailUrl = candidate.thumbnailUrl,
            videoId = candidate.videoId,
            source = candidate.source,
            sourceUrl = candidate.sourceUrl,
            tint = SpotiflyPalette.tintForKey(id),
        )
        addImportedTracks(listOf(track), playlistName = null, keepCandidates = true)
    }

    private fun addImportedTracks(
        newTracks: List<Track>,
        playlistName: String?,
        keepCandidates: Boolean = false,
        autoPlayIfEmpty: Boolean = true,
        fromBrowser: Boolean = false,
    ): String {
        var startedTrackVideoId: String? = null
        var resultMessage = ""
        _uiState.update { state ->
            val deduped = newTracks.filter { incoming ->
                state.tracks.none { it.videoId == incoming.videoId }
            }.distinctBy { it.videoId }
            val updatedTracks = state.tracks + deduped
            val playlistTrackIds = newTracks.mapNotNull { incoming ->
                updatedTracks.firstOrNull { it.videoId == incoming.videoId }?.id
            }.distinct()
            val newPlaylists = if (!playlistName.isNullOrBlank() && playlistTrackIds.isNotEmpty()) {
                val existingIdx = state.playlists.indexOfFirst { it.name.equals(playlistName, ignoreCase = true) }
                if (existingIdx >= 0) {
                    state.playlists.mapIndexed { idx, pl ->
                        if (idx == existingIdx) {
                            pl.copy(trackIds = (pl.trackIds + playlistTrackIds).distinct())
                        } else pl
                    }
                } else {
                    val pid = UUID.randomUUID().toString()
                    state.playlists + PlaylistData(
                        id = pid,
                        name = playlistName,
                        trackIds = playlistTrackIds,
                        wash = SpotiflyPalette.tintForKey(pid),
                    )
                }
            } else {
                state.playlists
            }

            val hasEmptyQueue = state.currentTrackIndex < 0 && updatedTracks.isNotEmpty()
            val shouldStartPlaying = autoPlayIfEmpty && hasEmptyQueue
            val nextIdx = if (hasEmptyQueue) 0 else state.currentTrackIndex
            if (shouldStartPlaying) {
                startedTrackVideoId = updatedTracks.first().videoId
            }
            val statusMsg = when {
                !playlistName.isNullOrBlank() -> "Added playlist \"$playlistName\" (${playlistTrackIds.size} songs)"
                deduped.isEmpty() -> "Already in your library."
                deduped.size == 1 -> "Added \"${deduped.first().title}\""
                else -> "Added ${deduped.size} songs"
            }
            resultMessage = statusMsg

            val next = state.copy(
                tracks = updatedTracks,
                playlists = newPlaylists,
                currentTrackIndex = nextIdx,
                isPlaying = if (shouldStartPlaying) true else state.isPlaying,
                isBuffering = if (shouldStartPlaying) true else state.isBuffering,
                actualDurationSecs = if (hasEmptyQueue) updatedTracks.first().secs else state.actualDurationSecs,
                isImporting = if (fromBrowser) state.isImporting else false,
                importError = if (fromBrowser) state.importError else null,
                importStatus = if (fromBrowser) state.importStatus else statusMsg,
                importInput = if (fromBrowser || keepCandidates) state.importInput else "",
                importCandidates = if (fromBrowser || keepCandidates) state.importCandidates else emptyList(),
                isImportSheetOpen = if (fromBrowser) state.isImportSheetOpen else keepCandidates,
            )
            persist(next)
            next
        }
        startedTrackVideoId?.let { resolvePlaybackForVideoId(it) }
        return resultMessage
    }

    fun clearLibrary() {
        resolveJob?.cancel()
        DirectAudioEngine.stopAndRelease(clearMetadata = true)
        _resolvedPlayback.value = ResolvedPlayback()
        _uiState.update { state ->
            val next = state.copy(
                tracks = emptyList(),
                playlists = emptyList(),
                likedTrackIds = emptySet(),
                recentSearches = emptyList(),
                currentTrackIndex = -1,
                isPlaying = false,
                isBuffering = false,
                positionSecs = 0,
                actualDurationSecs = 0,
                isPlayerOpen = false,
                menuTrackId = null,
                pulledAlbumTrackId = "",
            )
            persist(next)
            next
        }
        historyStore.clear()
        refreshHomeDial()
    }

    // --- Search ---

    fun onSearchQueryChange(query: String) {
        val trimmed = query.trim()
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchFilter = SearchFilter.ALL,
                searchSuggestions = if (trimmed.isEmpty()) emptyList() else it.searchSuggestions,
                liveSearchTracks = if (trimmed.isEmpty()) emptyList() else it.liveSearchTracks,
                liveSearchError = null,
                isSearchingLive = trimmed.length >= 2,
            )
        }
        suggestionJob?.cancel()
        liveSearchJob?.cancel()
        if (trimmed.isEmpty()) return
        suggestionJob = viewModelScope.launch {
            delay(160L)
            val items = YtMusicRepository.searchSuggestions(trimmed)
                .getOrDefault(emptyList())
                .map { it.text }
            if (_uiState.value.searchQuery.trim() == trimmed) {
                _uiState.update { it.copy(searchSuggestions = items) }
            }
        }
        if (trimmed.length >= 2) {
            liveSearchJob = viewModelScope.launch {
                delay(480L)
                val res = liveCatalog.searchTracks(trimmed, limit = 24)
                if (_uiState.value.searchQuery.trim() == trimmed) {
                    _uiState.update {
                        it.copy(
                            liveSearchTracks = res.tracks,
                            isSearchingLive = false,
                            liveSearchError = res.error,
                        )
                    }
                }
            }
        }
    }

    fun runLiveSearchNow(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        suggestionJob?.cancel()
        liveSearchJob?.cancel()
        _uiState.update { state ->
            val updated = (listOf(trimmed) + state.recentSearches.filter { !it.equals(trimmed, ignoreCase = true) }).take(3)
            val next = state.copy(
                searchQuery = trimmed,
                searchFilter = SearchFilter.ALL,
                recentSearches = updated,
                isSearchingLive = true,
                liveSearchError = null,
            )
            persist(next)
            next
        }
        liveSearchJob = viewModelScope.launch {
            val res = liveCatalog.searchTracks(trimmed, limit = 20)
            if (_uiState.value.searchQuery.trim() == trimmed) {
                _uiState.update {
                    it.copy(
                        liveSearchTracks = res.tracks,
                        isSearchingLive = false,
                        liveSearchError = res.error,
                    )
                }
            }
        }
    }

    fun clearSearchQuery() {
        suggestionJob?.cancel()
        liveSearchJob?.cancel()
        rememberCurrentSearch()
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchFilter = SearchFilter.ALL,
                searchSuggestions = emptyList(),
                liveSearchTracks = emptyList(),
                isSearchingLive = false,
                liveSearchError = null,
            )
        }
    }

    fun rememberCurrentSearch() {
        _uiState.update { state ->
            val q = state.searchQuery.trim()
            if (q.isEmpty()) {
                state
            } else {
                val updated = (listOf(q) + state.recentSearches.filter { !it.equals(q, ignoreCase = true) }).take(3)
                val next = state.copy(recentSearches = updated)
                persist(next)
                next
            }
        }
    }

    fun useRecentSearch(text: String) {
        runLiveSearchNow(text)
    }

    fun searchAndImportSuggestion(query: String) {
        runLiveSearchNow(query)
    }

    fun removeRecentSearch(text: String) {
        _uiState.update { state ->
            val next = state.copy(recentSearches = state.recentSearches.filterNot { it == text })
            persist(next)
            next
        }
    }

    fun clearRecentSearches() {
        _uiState.update { state ->
            val next = state.copy(recentSearches = emptyList())
            persist(next)
            next
        }
    }

    fun selectSearchFilter(filter: SearchFilter) {
        _uiState.update { it.copy(searchFilter = filter) }
    }

    // --- Track Menu ---

    fun openTrackMenu(trackId: String) {
        _uiState.update { it.copy(menuTrackId = trackId) }
    }

    fun closeTrackMenu() {
        _uiState.update { it.copy(menuTrackId = null) }
    }

    fun menuPlayNow() {
        val id = _uiState.value.menuTrackId ?: return
        _uiState.update { it.copy(menuTrackId = null) }
        playTrackById(id)
    }

    fun menuToggleLike() {
        _uiState.update { state ->
            val id = state.menuTrackId ?: return@update state
            val nextLiked = if (id in state.likedTrackIds) state.likedTrackIds - id else state.likedTrackIds + id
            val next = state.copy(likedTrackIds = nextLiked, menuTrackId = null)
            persist(next)
            next
        }
    }

    fun menuAddToFavoritesPlaylist() {
        _uiState.update { state ->
            val id = state.menuTrackId ?: return@update state
            val existingFav = state.playlists.firstOrNull { it.name == "Favorites mix" }
            val updatedPlaylists = if (existingFav != null) {
                state.playlists.map { pl ->
                    if (pl.id == existingFav.id && id !in pl.trackIds) {
                        pl.copy(trackIds = pl.trackIds + id)
                    } else pl
                }
            } else {
                val pid = UUID.randomUUID().toString()
                state.playlists + PlaylistData(
                    id = pid,
                    name = "Favorites mix",
                    trackIds = listOf(id),
                    wash = SpotiflyPalette.tintForKey(pid),
                )
            }
            val next = state.copy(playlists = updatedPlaylists, menuTrackId = null)
            persist(next)
            next
        }
    }

    fun menuGoToAlbums() {
        _uiState.update { state ->
            val id = state.menuTrackId ?: return@update state
            state.copy(
                screen = AppScreen.ALBUMS,
                pulledAlbumTrackId = id,
                menuTrackId = null,
                isNavCollapsed = false,
            )
        }
    }

    fun menuRemoveTrack() {
        _uiState.update { state ->
            val id = state.menuTrackId ?: return@update state
            val removedIdx = state.tracks.indexOfFirst { it.id == id }
            if (removedIdx < 0) return@update state.copy(menuTrackId = null)

            val updatedTracks = state.tracks.filterNot { it.id == id }
            val updatedPlaylists = state.playlists.map { pl ->
                pl.copy(trackIds = pl.trackIds.filterNot { it == id })
            }
            val updatedLiked = state.likedTrackIds - id

            val newCurrentIdx = when {
                updatedTracks.isEmpty() -> -1
                state.currentTrackIndex == removedIdx -> removedIdx.coerceAtMost(updatedTracks.lastIndex)
                state.currentTrackIndex > removedIdx -> state.currentTrackIndex - 1
                else -> state.currentTrackIndex
            }
            val wasPlayingRemoved = state.currentTrackIndex == removedIdx

            val next = state.copy(
                tracks = updatedTracks,
                playlists = updatedPlaylists,
                likedTrackIds = updatedLiked,
                currentTrackIndex = newCurrentIdx,
                isPlaying = if (updatedTracks.isEmpty() || wasPlayingRemoved) false else state.isPlaying,
                isPlayerOpen = if (updatedTracks.isEmpty()) false else state.isPlayerOpen,
                menuTrackId = null,
            )
            persist(next)
            next
        }
    }

    // --- Offline Downloads & Audio Cache ---

    fun downloadTrack(track: Track) {
        if (track.videoId.isBlank()) return
        ensureTrackInList(track)
        DownloadService.enqueue(
            context = appContext,
            videoId = track.videoId,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            secs = track.secs,
            thumbnailUrl = track.thumbnailUrl,
            qualityIndex = _uiState.value.settings.qualityIndex,
        )
    }

    fun toggleDownloadTrack(track: Track) {
        if (OfflineDownloadsStore.isDownloaded(appContext, track.videoId)) {
            OfflineDownloadsStore.remove(appContext, track.videoId)
        } else if (track.videoId !in _uiState.value.downloadingProgress) {
            downloadTrack(track)
        }
    }

    fun menuToggleDownload() {
        val id = _uiState.value.menuTrackId ?: return
        val track = _uiState.value.tracks.firstOrNull { it.id == id } ?: return
        _uiState.update { it.copy(menuTrackId = null) }
        toggleDownloadTrack(track)
    }

    fun removeOfflineDownload(videoId: String) {
        OfflineDownloadsStore.remove(appContext, videoId)
    }

    fun clearAllDownloads() {
        OfflineDownloadsStore.clearAll(appContext)
    }

    fun clearAudioCache() {
        viewModelScope.launch(Dispatchers.IO) {
            AudioCache.clear(appContext)
            _uiState.update { it.copy(audioCacheBytes = AudioCache.sizeBytes(appContext)) }
        }
    }

    fun playOfflineTrack(entry: OfflineTrack, allEntries: List<OfflineTrack>) {
        val mapped = allEntries.map { it.toTrack() }
        playStreamTrack(entry.toTrack(), mapped)
    }

    // --- Library & Playlists ---

    fun flipPlaylistSort() {
        _uiState.update { it.copy(playlistsSortedAz = !it.playlistsSortedAz) }
    }

    fun toggleAddingSongs() {
        _uiState.update { it.copy(isAddingSongs = !it.isAddingSongs) }
    }

    fun addSongToSelectedPlaylist(trackId: String) {
        _uiState.update { state ->
            val updatedPlaylists = state.playlists.map { pl ->
                if (pl.id == state.selectedListId && trackId !in pl.trackIds) {
                    pl.copy(trackIds = pl.trackIds + trackId)
                } else pl
            }
            val next = state.copy(playlists = updatedPlaylists)
            persist(next)
            next
        }
    }

    fun openCreatePlaylistDialog() {
        _uiState.update { it.copy(showCreatePlaylistDialog = true) }
    }

    fun closeCreatePlaylistDialog() {
        _uiState.update { it.copy(showCreatePlaylistDialog = false) }
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            closeCreatePlaylistDialog()
            return
        }
        _uiState.update { state ->
            val pid = UUID.randomUUID().toString()
            val seedTrackId = state.tracks.getOrNull(state.currentTrackIndex)?.id
            val created = PlaylistData(
                id = pid,
                name = trimmed,
                trackIds = listOfNotNull(seedTrackId),
                wash = SpotiflyPalette.tintForKey(pid),
            )
            val next = state.copy(
                playlists = state.playlists + created,
                showCreatePlaylistDialog = false,
            )
            persist(next)
            next
        }
    }

    fun toggleAlbumPull(trackId: String) {
        _uiState.update { state ->
            state.copy(pulledAlbumTrackId = if (state.pulledAlbumTrackId == trackId) "" else trackId)
        }
    }

    fun onSongQueryChange(query: String) {
        _uiState.update { it.copy(songQuery = query) }
    }

    fun cycleSongSort() {
        _uiState.update { state ->
            val all = SongSort.entries
            val next = all[(all.indexOf(state.songSort) + 1) % all.size]
            state.copy(songSort = next)
        }
    }

    fun jumpToArtistLetter(letter: String) {
        _uiState.update { it.copy(scrollTargetArtistLetter = letter) }
    }

    fun clearArtistScrollTarget() {
        _uiState.update { it.copy(scrollTargetArtistLetter = null) }
    }

    // --- Settings ---

    fun openStyleSettings() {
        _uiState.update { it.copy(isStyleOpen = true, isWidgetsOpen = false, isProfileOpen = false) }
    }

    fun closeStyleSettings() {
        _uiState.update { it.copy(isStyleOpen = false) }
    }

    fun openWidgetsSettings() {
        _uiState.update { it.copy(isWidgetsOpen = true, isStyleOpen = false, isProfileOpen = false) }
    }

    fun closeWidgetsSettings() {
        _uiState.update { it.copy(isWidgetsOpen = false) }
    }

    fun openProfileSettings() {
        _uiState.update { it.copy(isProfileOpen = true, isStyleOpen = false, isWidgetsOpen = false) }
    }

    fun closeProfileSettings() {
        _uiState.update { it.copy(isProfileOpen = false) }
    }

    fun updateProfile(name: String, avatarIndex: Int, customAvatarUri: String) {
        _uiState.update { state ->
            val sanitizedName = name.trim().take(40)
            val sanitizedIndex = if (avatarIndex in 0..8) avatarIndex else -1
            val next = state.copy(
                settings = state.settings.copy(
                    userName = sanitizedName,
                    avatarIndex = sanitizedIndex,
                    customAvatarUri = customAvatarUri.trim(),
                ),
                isProfileOpen = false,
            )
            persist(next)
            next
        }
    }

    fun clearProfile() {
        runCatching {
            val prevPath = _uiState.value.settings.customAvatarUri
            if (prevPath.isNotBlank()) {
                val f = java.io.File(prevPath)
                if (f.exists()) f.delete()
            }
        }
        _uiState.update { state ->
            val next = state.copy(
                settings = state.settings.copy(
                    userName = "",
                    avatarIndex = -1,
                    customAvatarUri = "",
                ),
                isProfileOpen = false,
            )
            persist(next)
            next
        }
    }

    fun selectPlayerStyle(style: PlayerStyle) {
        _uiState.update { state ->
            if (state.isPlayerOpen || !state.isStyleOpen) return@update state
            if (state.settings.playerStyle == style) return@update state
            val next = state.copy(
                settings = state.settings.copy(playerStyle = style),
            )
            persist(next)
            next
        }
    }

    fun cycleDefaultImportSource() {
        _uiState.update { state ->
            val all = ImportSource.entries
            val nextSrc = all[(all.indexOf(state.settings.defaultImportSource) + 1) % all.size]
            val next = state.copy(
                settings = state.settings.copy(defaultImportSource = nextSrc),
                importSource = nextSrc,
            )
            persist(next)
            next
        }
    }

    fun cycleAudioQuality() {
        _uiState.update { state ->
            val next = state.copy(
                settings = state.settings.copy(qualityIndex = (state.settings.qualityIndex + 1) % 3)
            )
            persist(next)
            next
        }
        val activeVid = currentTrack()?.videoId
        if (!activeVid.isNullOrBlank()) {
            resolvePlaybackForVideoId(activeVid, forceRefresh = true)
        }
    }

    fun cycleCrossfade() {
        _uiState.update { state ->
            val next = state.copy(
                settings = state.settings.copy(fadeIndex = (state.settings.fadeIndex + 1) % 3)
            )
            persist(next)
            next
        }
        val st = _uiState.value
        DirectAudioEngine.updateAudioSettings(st.volume, st.settings.fadeIndex, st.settings.loud)
    }

    fun cycleSleepTimer() {
        val options = SpotiflyPalette.SLEEP_TIMER_OPTIONS
        val currentIdx = options.indexOf(_uiState.value.sleepTimerMinutes).coerceAtLeast(0)
        val nextMinutes = options[(currentIdx + 1) % options.size]
        sleepTimer.setMinutes(nextMinutes)
    }

    fun toggleSetting(key: String) {
        _uiState.update { state ->
            val s = state.settings
            val updated = when (key) {
                "gapless" -> s.copy(gapless = !s.gapless)
                "loud" -> s.copy(loud = !s.loud)
                "darkMode" -> s.copy(darkMode = !s.darkMode)
                else -> s
            }
            val next = state.copy(settings = updated)
            persist(next)
            next
        }
        if (key == "gapless" || key == "loud") {
            val st = _uiState.value
            DirectAudioEngine.updateAudioSettings(st.volume, st.settings.fadeIndex, st.settings.loud)
        }
    }

    fun handleSystemBack(): Boolean {
        val state = _uiState.value
        return when {
            state.isOnboardingOpen && state.settings.hasCompletedOnboarding -> {
                _uiState.update { it.copy(isOnboardingOpen = false) }
                true
            }
            state.showYouTubeBrowser -> {
                closeYouTubeBrowser()
                true
            }
            state.showYouTubeSignInSheet -> {
                closeYouTubeSignIn()
                true
            }
            state.isImportSheetOpen -> {
                closeImportSheet()
                true
            }
            state.menuTrackId != null -> {
                closeTrackMenu()
                true
            }
            state.isPlayerOpen -> {
                closePlayer()
                true
            }
            state.isStyleOpen -> {
                closeStyleSettings()
                true
            }
            state.isWidgetsOpen -> {
                closeWidgetsSettings()
                true
            }
            state.isProfileOpen -> {
                closeProfileSettings()
                true
            }
            state.screen == AppScreen.DETAIL -> {
                navigateBackFromDetail()
                true
            }
            state.screen == AppScreen.PLAYLIST_DETAIL -> {
                goScreen(AppScreen.PLAYLISTS)
                true
            }
            state.screen != AppScreen.HOME -> {
                goScreen(AppScreen.HOME)
                true
            }
            else -> false
        }
    }

    fun artistGroups(tracks: List<Track>): List<ArtistGroup> {
        return tracks
            .distinctBy { it.artist.lowercase() }
            .sortedBy { it.artist.removePrefix("The ") }
            .groupBy {
                val c = it.artist.removePrefix("The ").firstOrNull()?.uppercaseChar() ?: '#'
                c.toString()
            }
            .map { (letter, list) -> ArtistGroup(letter, list) }
    }
}
