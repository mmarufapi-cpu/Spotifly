package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.key
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyBackground
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyDark
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySettingsDivider
import com.example.ui.theme.SpotiflySurfaceAlt
import kotlinx.coroutines.delay
import org.json.JSONObject
import org.json.JSONTokener
import java.util.regex.Pattern

private const val YOUTUBE_MOBILE_HOME = "https://m.youtube.com/"
private const val YOUTUBE_MUSIC_HOME = "https://music.youtube.com/"
private const val SPOTIFY_WEB_HOME = "https://open.spotify.com/"
private const val SPOTIFY_GREEN = 0xFF1DB954L
private const val BROWSER_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private enum class BrowserMode(val label: String, val hostLabel: String, val homeUrl: String) {
    YOUTUBE("YouTube", "m.youtube.com", YOUTUBE_MOBILE_HOME),
    YOUTUBE_MUSIC("YT Music", "music.youtube.com", YOUTUBE_MUSIC_HOME),
    SPOTIFY("Spotify", "open.spotify.com", SPOTIFY_WEB_HOME),
}

private data class BrowserSpotifyMedia(
    val type: String, // "track", "playlist", "album"
    val id: String,
) {
    val isCollection: Boolean get() = type == "playlist" || type == "album"
    val canonicalUrl: String get() = "https://open.spotify.com/$type/$id"
}

private val SPOTIFY_MEDIA_REGEX = Pattern.compile(
    "open\\.spotify\\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?(track|playlist|album)/([A-Za-z0-9]{15,30})",
    Pattern.CASE_INSENSITIVE,
)

private fun extractBrowserSpotifyMedia(url: String): BrowserSpotifyMedia? {
    val normalized = url.replace("play.spotify.com/", "open.spotify.com/", ignoreCase = true)
    val m = SPOTIFY_MEDIA_REGEX.matcher(normalized)
    return if (m.find()) {
        BrowserSpotifyMedia(
            type = m.group(1).orEmpty().lowercase(),
            id = m.group(2).orEmpty(),
        )
    } else null
}

private fun detectBrowserMode(url: String): BrowserMode {
    val lower = url.lowercase()
    return when {
        lower.contains("open.spotify.com") || lower.contains("spotify.com") -> BrowserMode.SPOTIFY
        lower.contains("music.youtube.com") -> BrowserMode.YOUTUBE_MUSIC
        else -> BrowserMode.YOUTUBE
    }
}

private data class StagedBrowserItem(
    val key: String,
    val url: String,
    val title: String,
    val isPlaylist: Boolean,
)

private fun extractBrowserVideoId(url: String): String? {
    val clean = url
        .replace("\\u0026", "&")
        .replace("\\u003d", "=")
        .replace("\\u003f", "?")
        .replace("\\/", "/")
    val parsed = runCatching { Uri.parse(clean) }.getOrNull()
    val vParam = parsed?.getQueryParameter("v")
    if (!vParam.isNullOrBlank() && vParam.length == 11) return vParam

    val patterns = listOf(
        "[?&]v=([a-zA-Z0-9_-]{11})",
        "youtu\\.be/([a-zA-Z0-9_-]{11})",
        "youtube\\.com/shorts/([a-zA-Z0-9_-]{11})",
        "youtube\\.com/embed/([a-zA-Z0-9_-]{11})",
        "youtube\\.com/live/([a-zA-Z0-9_-]{11})",
    )
    for (p in patterns) {
        val m = Pattern.compile(p).matcher(clean)
        if (m.find()) return m.group(1)
    }
    return null
}

private fun extractBrowserPlaylistId(url: String): String? {
    val clean = url
        .replace("\\u0026", "&")
        .replace("\\u003d", "=")
        .replace("\\u003f", "?")
        .replace("\\/", "/")
    val parsed = runCatching { Uri.parse(clean) }.getOrNull()
    val qParam = parsed?.getQueryParameter("list")?.takeIf { it.isNotBlank() }
    if (qParam != null) return qParam
    val m = Pattern.compile("[?&]list=([a-zA-Z0-9_-]+)").matcher(clean)
    return if (m.find()) m.group(1) else null
}

private fun cleanJsStringResult(raw: String?): String? {
    if (raw.isNullOrBlank() || raw == "null") return null
    return runCatching {
        when (val decoded = JSONTokener(raw).nextValue()) {
            is String -> decoded
            else -> raw.trim().removePrefix("\"").removeSuffix("\"")
        }
    }.getOrElse {
        raw.trim()
            .removePrefix("\"")
            .removeSuffix("\"")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u003f", "?")
            .replace("\\/", "/")
    }
}

private const val JS_READ_ACTIVE_MEDIA = """
(function() {
  try {
    var href = window.location.href || '';
    var title = (document.title || '')
      .replace(/\s*-\s*YouTube(\s+Music)?\s*$/i, '')
      .replace(/\s*\|\s*Spotify\s*$/i, '')
      .replace(/\s*-\s*song and lyrics by\s.*$/i, '')
      .replace(/\s*-\s*playlist by\s.*$/i, '')
      .replace(/\s*-\s*Album by\s.*$/i, '')
      .trim();
    var vid = '';
    var mp = document.getElementById('movie_player');
    if (mp && typeof mp.getVideoData === 'function') {
      var vd = mp.getVideoData();
      if (vd && vd.video_id) vid = vd.video_id;
      if (vd && vd.title && !title) title = vd.title;
      else if (vd && vd.title && href.indexOf('watch') >= 0) title = vd.title;
    }
    return JSON.stringify({ href: href, vid: vid, title: title });
  } catch (e) {
    return JSON.stringify({ href: window.location.href || '', vid: '', title: document.title || '' });
  }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeBrowserSheet(
    addedVideoIds: Set<String>,
    isImporting: Boolean,
    importStatus: String?,
    importError: String?,
    onImportUrl: (url: String, preferPlaylist: Boolean) -> Unit,
    onImportQueue: (items: List<Pair<String, Boolean>>, onComplete: () -> Unit) -> Unit,
    onClearFeedback: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(YOUTUBE_MOBILE_HOME) }
    var pageTitle by remember { mutableStateOf("YouTube") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var browserMode by remember { mutableStateOf(BrowserMode.YOUTUBE) }
    var browserEpoch by remember { mutableIntStateOf(0) }
    var rendererRecoveries by remember { mutableIntStateOf(0) }

    val stagedItems = remember { mutableStateListOf<StagedBrowserItem>() }
    var showStagedDrawer by remember { mutableStateOf(false) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    val spotifyMedia = remember(currentUrl) { extractBrowserSpotifyMedia(currentUrl) }
    val videoId = remember(currentUrl, spotifyMedia) {
        if (spotifyMedia != null) null else extractBrowserVideoId(currentUrl)
    }
    val playlistId = remember(currentUrl, spotifyMedia) {
        if (spotifyMedia != null) null else extractBrowserPlaylistId(currentUrl)
    }
    val isVideoAlreadyAdded = videoId != null && videoId in addedVideoIds
    val isVideoStaged = videoId != null && stagedItems.any { it.key == "v:$videoId" }
    val isPlaylistStaged = playlistId != null && stagedItems.any { it.key == "p:$playlistId" }
    val isSpotifyStaged = spotifyMedia != null && stagedItems.any { it.key == "sp:${spotifyMedia.type}:${spotifyMedia.id}" }

    // Auto-clear transient status/error toast after 3.2 seconds
    LaunchedEffect(importStatus, importError, localFeedback) {
        if (importStatus != null || importError != null || localFeedback != null) {
            delay(3200)
            localFeedback = null
            onClearFeedback()
        }
    }

    // Back button closes queue drawer first, then navigates browser history, then closes browser
    BackHandler {
        val wv = webViewRef
        when {
            showStagedDrawer -> showStagedDrawer = false
            wv != null && wv.canGoBack() -> wv.goBack()
            else -> onDismiss()
        }
    }

    // Stop audio and clean up WebView safely when closing the in-app browser
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching { wv.stopLoading() }
                runCatching { wv.loadUrl("about:blank") }
                runCatching { wv.onPause() }
                runCatching { wv.removeAllViews() }
                runCatching { (wv.parent as? ViewGroup)?.removeView(wv) }
                runCatching { wv.destroy() }
            }
            webViewRef = null
        }
    }

    fun queryLiveMedia(onResult: (liveUrl: String, liveVid: String?, livePid: String?, liveTitle: String) -> Unit) {
        val wv = webViewRef
        if (wv == null) {
            onResult(currentUrl, extractBrowserVideoId(currentUrl), extractBrowserPlaylistId(currentUrl), pageTitle)
            return
        }
        wv.evaluateJavascript(JS_READ_ACTIVE_MEDIA) { raw ->
            val decoded = cleanJsStringResult(raw)
            val json = decoded?.let { runCatching { JSONObject(it) }.getOrNull() }
            val href = json?.optString("href").orEmpty().ifBlank { currentUrl }
            val playerVid = json?.optString("vid").orEmpty().takeIf { it.length == 11 }
            val title = json?.optString("title").orEmpty().ifBlank { pageTitle }
            val urlVid = extractBrowserVideoId(href)
            val finalVid = urlVid ?: playerVid
            val finalPid = extractBrowserPlaylistId(href)
            currentUrl = href
            if (title.isNotBlank() && title != "about:blank") {
                pageTitle = title
            }
            onResult(href, finalVid, finalPid, title.ifBlank { "Selected track" })
        }
    }

    fun triggerImmediateImport(wantPlaylistOnly: Boolean) {
        queryLiveMedia { liveUrl, vid, pid, _ ->
            val sp = extractBrowserSpotifyMedia(liveUrl)
            when {
                sp != null -> onImportUrl(sp.canonicalUrl, sp.isCollection)
                wantPlaylistOnly && pid != null -> {
                    val baseHost = if (liveUrl.contains("music.youtube.com", ignoreCase = true)) {
                        "https://music.youtube.com"
                    } else {
                        "https://www.youtube.com"
                    }
                    // Include seed videoId for Mix/Radio (RD...) playlists so YouTube returns the full queue
                    val playlistUrl = if (vid != null) {
                        "$baseHost/watch?v=$vid&list=$pid"
                    } else {
                        "$baseHost/playlist?list=$pid"
                    }
                    onImportUrl(playlistUrl, true)
                }
                vid != null -> onImportUrl("https://www.youtube.com/watch?v=$vid", false)
                pid != null -> onImportUrl(liveUrl, true)
            }
        }
    }

    fun stageCurrentToQueue(preferPlaylist: Boolean) {
        queryLiveMedia { liveUrl, vid, pid, liveTitle ->
            val sp = extractBrowserSpotifyMedia(liveUrl)
            val baseHost = if (liveUrl.contains("music.youtube.com", ignoreCase = true)) {
                "https://music.youtube.com"
            } else {
                "https://www.youtube.com"
            }
            val item = when {
                sp != null -> StagedBrowserItem(
                    key = "sp:${sp.type}:${sp.id}",
                    url = sp.canonicalUrl,
                    title = liveTitle.ifBlank {
                        if (sp.type == "album") "Spotify Album" else if (sp.isCollection) "Spotify Playlist" else "Spotify Song"
                    } + if (sp.isCollection) " (Spotify)" else "",
                    isPlaylist = sp.isCollection,
                )
                preferPlaylist && pid != null -> StagedBrowserItem(
                    key = "p:$pid",
                    url = if (vid != null) "$baseHost/watch?v=$vid&list=$pid" else "$baseHost/playlist?list=$pid",
                    title = liveTitle.ifBlank { "Playlist" } + " (Playlist)",
                    isPlaylist = true,
                )
                vid != null -> StagedBrowserItem(
                    key = "v:$vid",
                    url = "https://www.youtube.com/watch?v=$vid",
                    title = liveTitle.ifBlank { "Song ($vid)" },
                    isPlaylist = false,
                )
                pid != null -> StagedBrowserItem(
                    key = "p:$pid",
                    url = "$baseHost/playlist?list=$pid",
                    title = liveTitle.ifBlank { "Playlist" } + " (Playlist)",
                    isPlaylist = true,
                )
                else -> null
            }
            if (item == null) {
                localFeedback = "Open a song, album, or playlist first"
                return@queryLiveMedia
            }
            val existingIdx = stagedItems.indexOfFirst { it.key == item.key }
            if (existingIdx >= 0) {
                stagedItems.removeAt(existingIdx)
                localFeedback = "Removed from list"
            } else {
                stagedItems.add(item)
                localFeedback = "Saved to list (${stagedItems.size})"
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SpotiflyBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top browser bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("yt_browser_close"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close browser",
                        tint = SpotiflyInk,
                    )
                }

                // Compact address / page title pill
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = when (browserMode) {
                            BrowserMode.YOUTUBE -> Icons.Filled.SmartDisplay
                            BrowserMode.YOUTUBE_MUSIC -> Icons.Filled.MusicNote
                            BrowserMode.SPOTIFY -> Icons.Filled.MusicNote
                        },
                        contentDescription = null,
                        tint = when (browserMode) {
                            BrowserMode.YOUTUBE -> Color(0xFFFF0033)
                            BrowserMode.YOUTUBE_MUSIC -> SpotiflyInk
                            BrowserMode.SPOTIFY -> Color(SPOTIFY_GREEN)
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pageTitle.ifBlank { browserMode.label },
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SpotiflyInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp,
                        )
                        Text(
                            text = browserMode.hostLabel,
                            fontSize = 10.sp,
                            color = SpotiflyGreyDark,
                            maxLines = 1,
                            lineHeight = 11.sp,
                        )
                    }
                }

                // Queue badge icon to inspect staged songs anytime
                IconButton(
                    onClick = { showStagedDrawer = !showStagedDrawer },
                    modifier = Modifier.testTag("yt_browser_queue_toggle"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Saved list",
                            tint = if (stagedItems.isNotEmpty()) SpotiflyInk else SpotiflyGreyDark,
                            modifier = Modifier.size(22.dp),
                        )
                        if (stagedItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(SpotiflyInk),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stagedItems.size.coerceAtMost(99).toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SpotiflyOnInk,
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.testTag("yt_browser_reload"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reload page",
                        tint = SpotiflyInk,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Clean 3-platform switcher strip: YouTube · YT Music · Spotify
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrowserMode.entries.forEach { mode ->
                    val selected = browserMode == mode
                    val chipBg = when {
                        selected && mode == BrowserMode.SPOTIFY -> Color(SPOTIFY_GREEN)
                        selected -> SpotiflyInk
                        else -> SpotiflySurfaceAlt
                    }
                    val chipFg = when {
                        selected && mode == BrowserMode.SPOTIFY -> Color.White
                        selected -> SpotiflyOnInk
                        else -> SpotiflyInk
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag("browser_mode_${mode.name.lowercase()}")
                            .clickable {
                                if (browserMode != mode || currentUrl != mode.homeUrl) {
                                    browserMode = mode
                                    currentUrl = mode.homeUrl
                                    pageTitle = mode.label
                                    webViewRef?.loadUrl(mode.homeUrl)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(chipBg)
                                .border(
                                    width = if (selected) 0.dp else 1.dp,
                                    color = if (selected) Color.Transparent else SpotiflySettingsDivider,
                                    shape = RoundedCornerShape(18.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = chipFg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Slim loading indicator
            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = SpotiflyInk,
                    trackColor = SpotiflySettingsDivider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            } else {
                HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
            }

            // WebView stage + floating feedback pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                key(browserEpoch) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                                }
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.userAgentString = BROWSER_USER_AGENT
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    settings.safeBrowsingEnabled = true
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }

                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        val cleaned = title
                                            ?.removeSuffix(" - YouTube")
                                            ?.removeSuffix(" - YouTube Music")
                                            ?.removeSuffix(" | Spotify")
                                            ?.trim()
                                        if (!cleaned.isNullOrBlank() && cleaned != "about:blank") {
                                            pageTitle = cleaned
                                        }
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val scheme = request?.url?.scheme?.lowercase() ?: return true
                                        return scheme != "https"
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?,
                                    ): Boolean {
                                        runCatching { (view?.parent as? ViewGroup)?.removeView(view) }
                                        if (webViewRef === view) webViewRef = null
                                        runCatching { view?.removeAllViews() }
                                        runCatching { view?.destroy() }
                                        if (rendererRecoveries < 2) {
                                            rendererRecoveries += 1
                                            localFeedback = "Browser recovered automatically"
                                            browserEpoch += 1
                                        } else {
                                            localFeedback = "Tap reload to refresh page"
                                        }
                                        return true
                                    }

                                    override fun doUpdateVisitedHistory(
                                        view: WebView?,
                                        url: String?,
                                        isReload: Boolean,
                                    ) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                            browserMode = detectBrowserMode(url)
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        runCatching { cm.flush() }
                                        if (!url.isNullOrBlank() && url != "about:blank") {
                                            currentUrl = url
                                            browserMode = detectBrowserMode(url)
                                        }
                                        canGoBack = view?.canGoBack() == true
                                        canGoForward = view?.canGoForward() == true
                                    }
                                }

                                webViewRef = this
                                val startUrl = currentUrl.takeIf { it.startsWith("https://") } ?: browserMode.homeUrl
                                loadUrl(startUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Floating feedback toast pill right above bottom bar
                val feedbackText = importError ?: importStatus ?: localFeedback
                val isError = importError != null
                androidx.compose.animation.AnimatedVisibility(
                    visible = feedbackText != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .shadow(6.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isError) Color(0xFFB3261E) else SpotiflyInk)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!isError) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = SpotiflyOnInk,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = feedbackText.orEmpty(),
                            color = if (isError) Color.White else SpotiflyOnInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)

            // Bottom browser navigation & List (stage) / Add controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SpotiflyBackground)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier.testTag("yt_browser_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) SpotiflyInk else SpotiflyGrey.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier.testTag("yt_browser_forward"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (canGoForward) SpotiflyInk else SpotiflyGrey.copy(alpha = 0.45f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            val home = browserMode.homeUrl
                            currentUrl = home
                            webViewRef?.loadUrl(home)
                        },
                        modifier = Modifier.testTag("yt_browser_home"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Browser Home",
                            tint = SpotiflyInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(end = 6.dp),
                ) {
                    // Stage current song/album/playlist into the pending list so it can be added later
                    if (videoId != null || playlistId != null || spotifyMedia != null) {
                        val isStaged = when {
                            spotifyMedia != null -> isSpotifyStaged
                            playlistId != null -> isPlaylistStaged
                            else -> isVideoStaged
                        }
                        val isCollection = spotifyMedia?.isCollection == true || playlistId != null
                        Button(
                            onClick = {
                                stageCurrentToQueue(preferPlaylist = isCollection)
                            },
                            enabled = !isImporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isStaged) Color(0xFF1F6E43) else SpotiflySurfaceAlt,
                                contentColor = if (isStaged) Color.White else SpotiflyInk,
                            ),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("yt_browser_stage_list"),
                        ) {
                            Icon(
                                imageVector = if (isStaged) Icons.Filled.Check else Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = "Save to list",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isStaged -> "Listed"
                                    isCollection -> "List all"
                                    else -> "List"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Primary context-aware Add button (supports YouTube, YT Music, and Spotify)
                    when {
                        isImporting -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = SpotiflyInk,
                                    disabledContentColor = SpotiflyOnInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = SpotiflyOnInk,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Adding...",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        spotifyMedia != null -> {
                            Button(
                                onClick = { triggerImmediateImport(wantPlaylistOnly = spotifyMedia.isCollection) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(SPOTIFY_GREEN),
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("spotify_browser_add"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (spotifyMedia.isCollection) "Add all" else "Add",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        videoId != null && playlistId != null -> {
                            // Both song & playlist present (e.g. watching inside a YouTube playlist/mix)
                            Button(
                                onClick = { triggerImmediateImport(wantPlaylistOnly = false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isVideoAlreadyAdded) SpotiflySurfaceAlt else SpotiflySurfaceAlt,
                                    contentColor = SpotiflyInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("yt_browser_add_song"),
                            ) {
                                Text(
                                    text = if (isVideoAlreadyAdded) "Added" else "1 Song",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Button(
                                onClick = { triggerImmediateImport(wantPlaylistOnly = true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SpotiflyInk,
                                    contentColor = SpotiflyOnInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("yt_browser_add_playlist"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Playlist",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        videoId != null -> {
                            Button(
                                onClick = { triggerImmediateImport(wantPlaylistOnly = false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isVideoAlreadyAdded) SpotiflySurfaceAlt else SpotiflyInk,
                                    contentColor = if (isVideoAlreadyAdded) SpotiflyInk else SpotiflyOnInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("yt_browser_add_song"),
                            ) {
                                Icon(
                                    imageVector = if (isVideoAlreadyAdded) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isVideoAlreadyAdded) "Added" else "Add",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        playlistId != null -> {
                            Button(
                                onClick = { triggerImmediateImport(wantPlaylistOnly = true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SpotiflyInk,
                                    contentColor = SpotiflyOnInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("yt_browser_add_playlist"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add all",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        stagedItems.isNotEmpty() -> {
                            Button(
                                onClick = { showStagedDrawer = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SpotiflyInk,
                                    contentColor = SpotiflyOnInk,
                                ),
                                shape = RoundedCornerShape(24.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("yt_browser_open_list"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "List (${stagedItems.size})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(SpotiflySurfaceAlt)
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(SpotiflyGrey),
                                    )
                                    Text(
                                        text = "Open a song",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SpotiflyGreyDark,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slide-up pending queue drawer overlay
        androidx.compose.animation.AnimatedVisibility(
            visible = showStagedDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showStagedDrawer = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(SpotiflyElevated)
                        .clickable(enabled = false) {}
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Saved List (${stagedItems.size})",
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyInk,
                            )
                            Text(
                                text = "Review songs before adding to Spotifly",
                                fontSize = 12.sp,
                                color = SpotiflyGrey,
                            )
                        }
                        if (stagedItems.isNotEmpty()) {
                            TextButton(onClick = { stagedItems.clear() }) {
                                Text("Clear", color = SpotiflyGreyDark, fontSize = 13.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (stagedItems.isEmpty()) {
                        Text(
                            text = "No songs saved yet. Open a song and tap \"List\" to collect them here.",
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(stagedItems, key = { it.key }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SpotiflySurfaceAlt)
                                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (item.isPlaylist) Icons.AutoMirrored.Filled.PlaylistAdd else Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = SpotiflyInk,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = item.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SpotiflyInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { stagedItems.remove(item) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove from list",
                                            tint = SpotiflyGreyDark,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val batch = stagedItems.map { it.url to it.isPlaylist }
                                showStagedDrawer = false
                                onImportQueue(batch) {
                                    stagedItems.clear()
                                }
                            },
                            enabled = !isImporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotiflyInk,
                                contentColor = SpotiflyOnInk,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("yt_browser_import_staged_all"),
                        ) {
                            Text(
                                text = "Add ${stagedItems.size} to Spotifly",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
