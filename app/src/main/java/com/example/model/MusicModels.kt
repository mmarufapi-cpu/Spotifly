package com.example.model

import androidx.compose.ui.graphics.Color

enum class ImportSource(val label: String) {
    YOUTUBE("YouTube"),
    YOUTUBE_MUSIC("YT Music"),
    SPOTIFY("Spotify"),
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val secs: Int,
    val thumbnailUrl: String,
    val videoId: String,
    val source: ImportSource,
    val sourceUrl: String,
    val tint: Color,
)

data class ImportCandidate(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val secs: Int,
    val thumbnailUrl: String,
    val source: ImportSource,
    val sourceUrl: String,
    val isPlaylist: Boolean = false,
    val playlistId: String? = null,
    val songCount: Int = 0,
)

data class PlaylistData(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val wash: Color,
)

data class HomeShelf(
    val title: String,
    val items: List<Track>,
)

data class HomeFeed(
    val shelves: List<HomeShelf>,
    val continuationToken: String? = null,
)

data class SearchSuggestion(
    val text: String,
    val isQuery: Boolean = true,
)

data class SearchResultPage(
    val songs: List<Track>,
    val continuationToken: String? = null,
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class MoodGenreChip(
    val label: String,
    val browseId: String,
    val params: String = "",
    val accentArgb: Long = 0L,
)

enum class HomeDialSource {
    YOUTUBE,
    HISTORY,
}

data class DialEntry(
    val song: Track,
    val pinned: Boolean = false,
    val isNewRelease: Boolean = false,
)

enum class AppScreen {
    HOME,
    SEARCH,
    PLAYLISTS,
    PLAYLIST_DETAIL,
    ARTISTS,
    ALBUMS,
    SONGS,
    DOWNLOADS,
    SETTINGS,
    DETAIL,
}

enum class MainTab {
    HOME,
    SEARCH,
    LIBRARY,
    SETTINGS,
}

enum class DetailKind {
    ARTIST,
    ALBUM,
}

enum class PlayerSubView {
    ART,
    QUEUE,
    LYRICS,
}

enum class PlayerStyle {
    CLASSIC,
    IMMERSIVE_DARK,
    DYNAMIC_COLOR,
    ARC_LYRICS,
    RED_WAVE,
    NEON_CARD,
    BOTANICAL,
    LIGHT_ARC,
    LIME_BLUR,
    VINYL_MINIMAL,
    NEO_BRUTAL,
    CLEAN_LIGHT,
    PAPER_VINYL,
    BENTO_CREAM,
    SCALLOP_MONO,
    BLUR_FADE,
    FROSTED_CD,
    TURNTABLE_3D,
    RETRO_RADIO,
    IPOD_WHEEL,
    VINYL_PICKER,
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
}

enum class SongSort(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    LENGTH("Length"),
}

data class SettingsState(
    val defaultImportSource: ImportSource = ImportSource.YOUTUBE,
    val playerStyle: PlayerStyle = PlayerStyle.CLASSIC,
    val qualityIndex: Int = 0,
    val fadeIndex: Int = 1,
    val gapless: Boolean = true,
    val loud: Boolean = false,
    val explicit: Boolean = true,
    val offline: Boolean = false,
    val cellular: Boolean = true,
    val notify: Boolean = true,
    val darkMode: Boolean = false,
    val userName: String = "",
    val avatarIndex: Int = -1,
    val customAvatarUri: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val preferredLanguages: List<String> = emptyList(),
    val preferredGenres: List<String> = emptyList(),
    val dislikedGenres: List<String> = emptyList(),
    val preferredArtists: List<String> = emptyList(),
    val preferredMoods: List<String> = emptyList(),
    val homeDialSource: HomeDialSource = HomeDialSource.YOUTUBE,
)

data class SpotiflyUiState(
    val tracks: List<Track> = emptyList(),
    val playlists: List<PlaylistData> = emptyList(),
    val screen: AppScreen = AppScreen.HOME,
    val detailKind: DetailKind = DetailKind.ARTIST,
    val detailTrackId: String = "",
    val detailFrom: AppScreen = AppScreen.SEARCH,
    val selectedListId: String = "",
    val currentTrackIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playerError: String? = null,
    val requiresYouTubeSignIn: Boolean = false,
    val showYouTubeSignInSheet: Boolean = false,
    val showYouTubeBrowser: Boolean = false,
    val isBrowserImporting: Boolean = false,
    val browserImportStatus: String? = null,
    val browserImportError: String? = null,
    val playerReloadNonce: Int = 0,
    val positionSecs: Int = 0,
    val actualDurationSecs: Int = 0,
    val currentLyrics: String? = null,
    val isLoadingLyrics: Boolean = false,
    val lyricsTrackId: String? = null,
    val volume: Int = 80,
    val shuffle: Boolean = false,
    val repeat: Boolean = false,
    val isPlayerOpen: Boolean = false,
    val playerSubView: PlayerSubView = PlayerSubView.ART,
    val isNavCollapsed: Boolean = false,
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val recentSearches: List<String> = emptyList(),
    val isStyleOpen: Boolean = false,
    val isWidgetsOpen: Boolean = false,
    val isProfileOpen: Boolean = false,
    val settings: SettingsState = SettingsState(),
    val isAddingSongs: Boolean = false,
    val playlistsSortedAz: Boolean = false,
    val pulledAlbumTrackId: String = "",
    val songQuery: String = "",
    val songSort: SongSort = SongSort.TITLE,
    val menuTrackId: String? = null,
    val likedTrackIds: Set<String> = emptySet(),
    val scrollTargetArtistLetter: String? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val isImportSheetOpen: Boolean = false,
    val importInput: String = "",
    val importSource: ImportSource = ImportSource.YOUTUBE,
    val isImporting: Boolean = false,
    val importError: String? = null,
    val importStatus: String? = null,
    val importCandidates: List<ImportCandidate> = emptyList(),
    val quickPickTrackIds: List<String> = emptyList(),
    val recentPlayedTrackIds: List<String> = emptyList(),
    val rankedArtistKeys: List<String> = emptyList(),
    val searchSuggestions: List<String> = emptyList(),
    val sleepTimerMinutes: Int = 0,
    val sleepTimerRemainingSecs: Int = 0,
    val feedQuickPicks: List<Track> = emptyList(),
    val feedTrending: List<Track> = emptyList(),
    val feedDiscover: List<Track> = emptyList(),
    val isLoadingFeed: Boolean = false,
    val feedError: String? = null,
    val liveSearchTracks: List<Track> = emptyList(),
    val isSearchingLive: Boolean = false,
    val liveSearchError: String? = null,
    val isOnboardingOpen: Boolean = false,
    val homeShelves: List<HomeShelf> = emptyList(),
    val newReleasesShelf: List<Track> = emptyList(),
    val moodGenreChips: List<MoodGenreChip> = emptyList(),
    val homeContinuationToken: String? = null,
    val isLoadingMoreHome: Boolean = false,
    val speedDialEntries: List<DialEntry> = emptyList(),
    val artistDialNames: List<String> = emptyList(),
    val activeMoodFilter: String? = null,
    val offlineTracks: List<com.example.download.OfflineTrack> = emptyList(),
    val downloadingProgress: Map<String, Int> = emptyMap(),
    val audioCacheBytes: Long = 0L,
)

object SpotiflyPalette {
    val PASTEL_TINTS: List<Color> = listOf(
        Color(0xFFF6E4E1),
        Color(0xFFE3E9F2),
        Color(0xFFEEEEEE),
        Color(0xFFF7E6DA),
        Color(0xFFE4EDF3),
        Color(0xFFE4EAE6),
        Color(0xFFF1F1F1),
        Color(0xFFE5EAED),
    )

    val SPINE_INKS: List<Color> = listOf(
        Color(0xFF161616),
        Color(0xFF1F3A5F),
        Color(0xFF24503B),
        Color(0xFF4E6472),
        Color(0xFF3D505C),
        Color(0xFF5A3E2B),
        Color(0xFF2E2E2E),
        Color(0xFF354652),
    )

    val QUALITY_OPTIONS = listOf("High", "Lossless", "Data saver")
    val FADE_OPTIONS = listOf("Off", "4 sec", "8 sec")
    val SLEEP_TIMER_OPTIONS = listOf(0, 15, 30, 45, 60)
    val STYLE_ROWS = listOf("Cover shape", "Background", "Progress bar", "Buttons")

    fun tintForKey(key: String): Color {
        val idx = (key.hashCode() and Int.MAX_VALUE) % PASTEL_TINTS.size
        return PASTEL_TINTS[idx]
    }

    fun spineInkForKey(key: String): Color {
        val idx = (key.hashCode() and Int.MAX_VALUE) % SPINE_INKS.size
        return SPINE_INKS[idx]
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "$mins:${secs.toString().padStart(2, '0')}"
    }
}
