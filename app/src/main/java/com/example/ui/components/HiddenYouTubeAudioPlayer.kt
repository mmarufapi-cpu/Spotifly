package com.example.ui.components

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/**
 * Dual-mode audio playback engine:
 * 1) Plays direct ANDROID_VR audio stream in MediaPlayer when available (instant start, zero ads).
 * 2) Falls back to loading the real mobile YouTube watch page at a full 360x220dp viewport
 *    underneath the opaque app UI and album cover art, while detecting bot-check/login screens
 *    and stall timeouts so "Loading audio..." never hangs indefinitely.
 */
@Composable
fun HiddenYouTubeAudioPlayer(
    videoId: String?,
    directStreamUrl: String?,
    userAgent: String,
    useWatchWebView: Boolean,
    reloadNonce: Int,
    isPlaying: Boolean,
    volume: Int,
    fadeIndex: Int = 0,
    normalizeVolume: Boolean = false,
    seekSignal: Pair<Int, Int>?, // (nonce, targetSeconds)
    onProgress: (currentSecs: Int, durationSecs: Int) -> Unit,
    onPlaybackState: (playing: Boolean, buffering: Boolean) -> Unit,
    onEnded: () -> Unit,
    onDirectStreamFailed: (String) -> Unit,
    onAuthRequired: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (videoId.isNullOrBlank()) return

    // Direct audio streams are managed by DirectAudioEngine outside Compose so playback
    // stays uninterrupted in background and with screen off. Only mount WebView as fallback.
    if (directStreamUrl.isNullOrBlank() && useWatchWebView) {
        WatchPageWebViewPlayer(
            videoId = videoId,
            reloadNonce = reloadNonce,
            isPlaying = isPlaying,
            volume = volume,
            normalizeVolume = normalizeVolume,
            seekSignal = seekSignal,
            onProgress = onProgress,
            onPlaybackState = onPlaybackState,
            onEnded = onEnded,
            onAuthRequired = onAuthRequired,
            onError = onError,
            modifier = modifier,
        )
    }
}

private fun effectiveLinearVolume(volume: Int, normalizeVolume: Boolean): Float {
    val base = (volume.coerceIn(0, 100) / 100f)
    return if (normalizeVolume) {
        // Gentle perceptual leveling curve to keep loud and quiet tracks closer in level
        Math.pow(base.toDouble(), 0.82).toFloat() * 0.82f
    } else {
        base
    }.coerceIn(0f, 1f)
}

private fun fadeSecondsForIndex(fadeIndex: Int): Int = when (fadeIndex) {
    1 -> 4
    2 -> 8
    else -> 0
}

@Composable
private fun DirectStreamMediaPlayer(
    videoId: String,
    streamUrl: String,
    userAgent: String,
    isPlaying: Boolean,
    volume: Int,
    fadeIndex: Int,
    normalizeVolume: Boolean,
    seekSignal: Pair<Int, Int>?,
    onProgress: (currentSecs: Int, durationSecs: Int) -> Unit,
    onPlaybackState: (playing: Boolean, buffering: Boolean) -> Unit,
    onEnded: () -> Unit,
    onFailed: () -> Unit,
) {
    val context = LocalContext.current
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestVolume by rememberUpdatedState(volume)
    val latestFadeIndex by rememberUpdatedState(fadeIndex)
    val latestNormalize by rememberUpdatedState(normalizeVolume)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnPlaybackState by rememberUpdatedState(onPlaybackState)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnFailed by rememberUpdatedState(onFailed)

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var lastAppliedSeekNonce by remember { mutableIntStateOf(-1) }

    DisposableEffect(videoId, streamUrl) {
        isPrepared = false
        latestOnPlaybackState(latestIsPlaying, latestIsPlaying)
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { readyPlayer ->
                isPrepared = true
                val startVol = if (fadeSecondsForIndex(latestFadeIndex) > 0) 0.05f else effectiveLinearVolume(latestVolume, latestNormalize)
                readyPlayer.setVolume(startVol, startVol)
                val dur = (readyPlayer.duration / 1000).coerceAtLeast(0)
                if (dur > 0) latestOnProgress(0, dur)
                if (latestIsPlaying) {
                    readyPlayer.start()
                    latestOnPlaybackState(true, false)
                } else {
                    latestOnPlaybackState(false, false)
                }
            }
            setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> latestOnPlaybackState(latestIsPlaying, true)
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> latestOnPlaybackState(latestIsPlaying, false)
                }
                false
            }
            setOnCompletionListener {
                latestOnEnded()
            }
            setOnErrorListener { _, _, _ ->
                isPrepared = false
                latestOnFailed()
                true
            }
            runCatching {
                val headers = if (userAgent.isNotBlank()) mapOf("User-Agent" to userAgent) else emptyMap()
                setDataSource(context, Uri.parse(streamUrl), headers)
                prepareAsync()
            }.onFailure {
                latestOnFailed()
            }
        }
        player = mp

        onDispose {
            isPrepared = false
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
            if (player === mp) player = null
        }
    }

    LaunchedEffect(isPlaying, isPrepared, player) {
        val mp = player ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) {
                mp.start()
                latestOnPlaybackState(true, false)
            } else if (!isPlaying && mp.isPlaying) {
                mp.pause()
                latestOnPlaybackState(false, false)
            }
        }
    }

    LaunchedEffect(volume, normalizeVolume, isPrepared, player) {
        val mp = player ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        val vol = effectiveLinearVolume(volume, normalizeVolume)
        runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(seekSignal, isPrepared, player) {
        val mp = player ?: return@LaunchedEffect
        val signal = seekSignal ?: return@LaunchedEffect
        if (!isPrepared || signal.first == lastAppliedSeekNonce) return@LaunchedEffect
        lastAppliedSeekNonce = signal.first
        runCatching { mp.seekTo(signal.second * 1000) }
    }

    LaunchedEffect(isPlaying, isPrepared, player) {
        val mp = player ?: return@LaunchedEffect
        while (isPrepared && isPlaying) {
            runCatching {
                val curMs = mp.currentPosition.coerceAtLeast(0)
                val durMs = mp.duration.coerceAtLeast(0)
                val cur = curMs / 1000
                val dur = durMs / 1000
                if (dur > 0) latestOnProgress(cur, dur)
                val fadeMs = fadeSecondsForIndex(latestFadeIndex) * 1000f
                val targetVol = effectiveLinearVolume(latestVolume, latestNormalize)
                val appliedVol = if (fadeMs > 0f && durMs > fadeMs * 2f) {
                    val fadeIn = (curMs / fadeMs).coerceIn(0f, 1f)
                    val fadeOut = ((durMs - curMs) / fadeMs).coerceIn(0f, 1f)
                    targetVol * minOf(fadeIn, fadeOut)
                } else {
                    targetVol
                }
                mp.setVolume(appliedVol, appliedVol)
            }
            delay(250)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WatchPageWebViewPlayer(
    videoId: String,
    reloadNonce: Int,
    isPlaying: Boolean,
    volume: Int,
    normalizeVolume: Boolean,
    seekSignal: Pair<Int, Int>?,
    onProgress: (currentSecs: Int, durationSecs: Int) -> Unit,
    onPlaybackState: (playing: Boolean, buffering: Boolean) -> Unit,
    onEnded: () -> Unit,
    onAuthRequired: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val effectiveVolInt = (effectiveLinearVolume(volume, normalizeVolume) * 100f).toInt().coerceIn(0, 100)
    val latestVolume by rememberUpdatedState(effectiveVolInt)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnPlaybackState by rememberUpdatedState(onPlaybackState)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnAuthRequired by rememberUpdatedState(onAuthRequired)
    val latestOnError by rememberUpdatedState(onError)

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedKey by remember { mutableStateOf<String?>(null) }
    var lastAppliedSeekNonce by remember { mutableIntStateOf(-1) }
    var playerEpoch by remember { mutableIntStateOf(0) }
    var rendererCrashCount by remember(videoId, reloadNonce) { mutableIntStateOf(0) }

    val jsBridge = remember {
        object {
            @JavascriptInterface
            fun onState(stateCode: Int) {
                mainHandler.post {
                    when (stateCode) {
                        1 -> latestOnPlaybackState(true, false) // PLAYING
                        2 -> latestOnPlaybackState(false, false) // PAUSED
                        3 -> latestOnPlaybackState(true, true) // BUFFERING
                        0 -> latestOnEnded() // ENDED
                    }
                }
            }

            @JavascriptInterface
            fun onProgressUpdate(currentSec: Int, durationSec: Int) {
                mainHandler.post {
                    latestOnProgress(currentSec, durationSec)
                }
            }

            @JavascriptInterface
            fun onAuthNeeded(msg: String) {
                mainHandler.post {
                    latestOnAuthRequired(msg)
                }
            }

            @JavascriptInterface
            fun onPlayerError(msg: String) {
                mainHandler.post {
                    latestOnError(msg)
                }
            }
        }
    }

    fun buildControllerScript(wantPlay: Boolean, vol: Int): String = """
        (function() {
          window.__spotiflyWantPlay = ${if (wantPlay) "true" else "false"};
          window.__spotiflyVol = $vol;
          if (window.__spotiflyTimer) {
            if (window.__spotiflyWantPlay && window.__spotiflyErrorSent) {
              window.__spotiflyLoadStartedAt = Date.now();
              window.__spotiflyErrorSent = false;
            }
            if (window.__spotiflySync) window.__spotiflySync();
            return;
          }

          window.__spotiflyLastState = -99;
          window.__spotiflyErrorSent = false;
          window.__spotiflyLastCurTime = -1;
          window.__spotiflyLoadStartedAt = Date.now();

          try {
            Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
          } catch (e) {}

          function emitState(code) {
            if (window.__spotiflyLastState !== code) {
              window.__spotiflyLastState = code;
              if (window.SpotiflyBridge) SpotiflyBridge.onState(code);
            }
          }

          function checkBotOrPlayabilityError() {
            if (window.__spotiflyErrorSent) return true;
            try {
              var pr = window.ytInitialPlayerResponse;
              var ps = pr && pr.playabilityStatus;
              if (ps && ps.status && ps.status !== 'OK') {
                var reason = ps.reason || 'Sign in to YouTube to play this track.';
                if (ps.status === 'LOGIN_REQUIRED' || /bot|sign in/i.test(reason)) {
                  window.__spotiflyErrorSent = true;
                  if (window.SpotiflyBridge) SpotiflyBridge.onAuthNeeded('Sign in to YouTube to verify playback.');
                  return true;
                }
                if (ps.status === 'UNPLAYABLE' || ps.status === 'ERROR') {
                  window.__spotiflyErrorSent = true;
                  if (window.SpotiflyBridge) SpotiflyBridge.onPlayerError(reason);
                  return true;
                }
              }
            } catch (e) {}

            var errSelectors = [
              'ytm-player-interstitial-renderer',
              '.ytp-error-content-wrap-reason',
              'ytm-player-error-message-renderer',
              '.player-error-message'
            ];
            for (var i = 0; i < errSelectors.length; i++) {
              var el = document.querySelector(errSelectors[i]);
              if (el && el.innerText && el.innerText.trim().length > 0) {
                var txt = el.innerText.trim();
                window.__spotiflyErrorSent = true;
                if (/bot|sign in|log in/i.test(txt)) {
                  if (window.SpotiflyBridge) SpotiflyBridge.onAuthNeeded('Sign in to YouTube to verify playback.');
                } else {
                  if (window.SpotiflyBridge) SpotiflyBridge.onPlayerError(txt.slice(0, 100));
                }
                return true;
              }
            }
            return false;
          }

          function dismissPopups() {
            var selectors = [
              'button[aria-label*="Accept all"]',
              'button[aria-label*="Reject all"]',
              'ytm-consent-bump-v2-renderer button',
              'tp-yt-paper-dialog button[aria-label*="No thanks"]',
              'tp-yt-paper-dialog button[aria-label*="Dismiss"]',
              '.ytm-upsell-dialog-renderer button[aria-label*="Cancel"]',
              'button.ytp-ad-skip-button',
              'button.ytp-skip-ad-button',
              '.ytp-ad-skip-button-modern',
              'button[id^="skip-button"]'
            ];
            for (var i = 0; i < selectors.length; i++) {
              var btn = document.querySelector(selectors[i]);
              if (btn) { try { btn.click(); } catch (e) {} }
            }
            var unmute = document.querySelector('.ytp-unmute, button[aria-label*="Unmute"], .ytm-unmute-button');
            if (unmute) { try { unmute.click(); } catch (e) {} }
          }

          function tryPlayElement(v, mp) {
            if (mp && typeof mp.playVideo === 'function') {
              try {
                var st = typeof mp.getPlayerState === 'function' ? mp.getPlayerState() : -1;
                if (st !== 1 && st !== 3) mp.playVideo();
              } catch (e) {}
            }
            if (!v || !v.paused) return;
            try {
              var p = v.play();
              if (p && typeof p.catch === 'function') {
                p.catch(function() {
                  var playBtn = document.querySelector('button[aria-label="Play"], .player-control-play-pause-icon, .ytp-large-play-button');
                  if (playBtn) { try { playBtn.click(); } catch (e) {} }
                });
              }
            } catch (e) {}
          }

          function syncVideo() {
            dismissPopups();
            if (checkBotOrPlayabilityError()) return;

            var mp = document.getElementById('movie_player');
            var v = document.querySelector('video.html5-main-video') || document.querySelector('video');

            if (!v) {
              if (window.__spotiflyWantPlay && !window.__spotiflyErrorSent && (Date.now() - window.__spotiflyLoadStartedAt) > 14000) {
                window.__spotiflyErrorSent = true;
                if (window.SpotiflyBridge) SpotiflyBridge.onAuthNeeded('Audio blocked or timed out. Sign in to YouTube or tap Retry.');
              }
              return;
            }

            if (!v.__spotiflyHooked) {
              v.__spotiflyHooked = true;
              v.addEventListener('playing', function() {
                var adShowing = !!document.querySelector('.ad-showing, .ad-interrupting');
                if (!adShowing) emitState(1);
              });
              v.addEventListener('waiting', function() {
                if (window.__spotiflyWantPlay) emitState(3);
              });
              v.addEventListener('pause', function() {
                if (!window.__spotiflyWantPlay) emitState(2);
              });
              v.addEventListener('ended', function() {
                var adShowing = !!document.querySelector('.ad-showing, .ad-interrupting');
                if (!adShowing) {
                  window.__spotiflyLastState = 0;
                  if (window.SpotiflyBridge) SpotiflyBridge.onState(0);
                }
              });
            }

            var adShowing = !!document.querySelector('.ad-showing, .ad-interrupting');
            if (adShowing) {
              v.muted = true;
              try { v.playbackRate = 16.0; } catch (e) {}
              if (isFinite(v.duration) && v.duration > 1 && v.currentTime < v.duration - 0.3) {
                try { v.currentTime = v.duration - 0.2; } catch (e) {}
              }
              if (v.paused) tryPlayElement(v, mp);
              window.__spotiflyLoadStartedAt = Date.now();
              if (window.__spotiflyWantPlay) emitState(3);
              return;
            } else if (v.playbackRate !== 1.0) {
              try { v.playbackRate = 1.0; } catch (e) {}
            }

            var targetPct = Math.max(0, Math.min(100, window.__spotiflyVol || 80));
            var targetVol = targetPct / 100;
            if (v.muted && window.__spotiflyLastAppliedVol !== -1) v.muted = false;
            if (window.__spotiflyLastAppliedVol === undefined || Math.abs(window.__spotiflyLastAppliedVol - targetVol) > 0.02) {
              window.__spotiflyLastAppliedVol = targetVol;
              v.muted = false;
              v.volume = targetVol;
              if (mp) {
                try {
                  if (typeof mp.isMuted === 'function' && mp.isMuted() && typeof mp.unMute === 'function') {
                    mp.unMute();
                  }
                  if (typeof mp.setVolume === 'function') {
                    mp.setVolume(targetPct);
                  }
                } catch (e) {}
              }
            }

            if (window.__spotiflyWantPlay) {
              if (v.paused) {
                tryPlayElement(v, mp);
              }
              var advancing = v.currentTime > (window.__spotiflyLastCurTime + 0.05);
              window.__spotiflyLastCurTime = v.currentTime;
              if (!v.paused && (v.readyState >= 2 || advancing)) {
                window.__spotiflyLoadStartedAt = Date.now();
                emitState(1);
              } else {
                if (v.readyState >= 1) {
                  window.__spotiflyLoadStartedAt = Math.max(window.__spotiflyLoadStartedAt, Date.now() - 8000);
                }
                emitState(3);
                if (!window.__spotiflyErrorSent && (Date.now() - window.__spotiflyLoadStartedAt) > 26000) {
                  window.__spotiflyErrorSent = true;
                  if (window.SpotiflyBridge) SpotiflyBridge.onAuthNeeded('Audio did not start. Sign in to YouTube or tap Retry.');
                  return;
                }
              }
            } else {
              if (mp && typeof mp.pauseVideo === 'function') {
                try { mp.pauseVideo(); } catch (e) {}
              }
              if (!v.paused) v.pause();
              emitState(2);
            }

            var mpDur = (mp && typeof mp.getDuration === 'function') ? mp.getDuration() : 0;
            var mpCur = (mp && typeof mp.getCurrentTime === 'function') ? mp.getCurrentTime() : 0;
            var rawDur = (isFinite(mpDur) && mpDur > 0) ? mpDur : v.duration;
            var rawCur = (isFinite(mpCur) && mpCur >= 0 && mpDur > 0) ? mpCur : v.currentTime;
            var dur = isFinite(rawDur) && rawDur > 0 ? Math.floor(rawDur) : 0;
            var cur = isFinite(rawCur) && rawCur >= 0 ? Math.floor(rawCur) : 0;
            if (dur > 0 && window.SpotiflyBridge) {
              SpotiflyBridge.onProgressUpdate(cur, dur);
            }
          }

          window.__spotiflySync = syncVideo;
          window.__spotiflySeek = function(sec) {
            var mp = document.getElementById('movie_player');
            var v = document.querySelector('video.html5-main-video') || document.querySelector('video');
            if (mp && typeof mp.seekTo === 'function' && isFinite(sec)) {
              try { mp.seekTo(Math.max(0, sec), true); } catch (e) {}
            }
            if (v && isFinite(sec)) {
              v.currentTime = Math.max(0, sec);
            }
          };

          window.__spotiflyTimer = setInterval(syncVideo, 1200);
          syncVideo();
        })();
    """.trimIndent()

    val targetKey = "$videoId:$reloadNonce:$playerEpoch"

    // Load watch URL whenever videoId or reloadNonce changes
    LaunchedEffect(targetKey) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (loadedKey != targetKey) {
            loadedKey = targetKey
            latestOnPlaybackState(latestIsPlaying, latestIsPlaying)
            wv.loadUrl("https://m.youtube.com/watch?v=$videoId")
        }
    }

    // Sync play / pause and volume
    LaunchedEffect(targetKey, isPlaying, volume) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isPlaying) {
            runCatching { wv.onResume() }
        } else {
            runCatching { wv.onPause() }
        }
        wv.evaluateJavascript(buildControllerScript(isPlaying, volume), null)
    }

    // Sync explicit seek
    LaunchedEffect(seekSignal, playerEpoch) {
        val wv = webViewRef ?: return@LaunchedEffect
        val signal = seekSignal ?: return@LaunchedEffect
        if (signal.first == lastAppliedSeekNonce) return@LaunchedEffect
        lastAppliedSeekNonce = signal.first
        wv.evaluateJavascript("if(window.__spotiflySeek)window.__spotiflySeek(${signal.second});", null)
    }

    DisposableEffect(playerEpoch) {
        onDispose {
            webViewRef?.apply {
                runCatching { evaluateJavascript("if(window.__spotiflyTimer){clearInterval(window.__spotiflyTimer);window.__spotiflyTimer=null;}", null) }
                runCatching { stopLoading() }
                runCatching { clearHistory() }
                runCatching { removeAllViews() }
                runCatching { (parent as? ViewGroup)?.removeView(this) }
                runCatching { destroy() }
            }
            webViewRef = null
            loadedKey = null
        }
    }

    // Full 360x220dp WebView hidden beneath the opaque UI and album cover art
    Box(
        modifier = modifier.size(width = 360.dp, height = 220.dp),
    ) {
        key(playerEpoch) {
            AndroidView(
                factory = { ctx ->
                    object : WebView(ctx) {
                        override fun onTouchEvent(event: MotionEvent?): Boolean = false
                    }.apply {
                        isFocusable = false
                        isFocusableInTouchMode = false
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
                        cm.setCookie(
                            "https://www.youtube.com",
                            "CONSENT=YES+cb.20210328-17-p0.en+FX+634; Domain=.youtube.com; Path=/",
                        )
                        cm.setCookie(
                            "https://m.youtube.com",
                            "CONSENT=YES+cb.20210328-17-p0.en+FX+634; Domain=.youtube.com; Path=/",
                        )
                        cm.flush()

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadsImagesAutomatically = false
                        settings.blockNetworkImage = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            settings.safeBrowsingEnabled = true
                        }
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                        resumeTimers()

                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase() ?: return true
                                if (scheme != "https") return true
                                val host = uri.host?.lowercase() ?: return true
                                val allowed = host == "youtube.com" ||
                                    host.endsWith(".youtube.com") ||
                                    host == "youtu.be" ||
                                    host == "googlevideo.com" ||
                                    host.endsWith(".googlevideo.com") ||
                                    host == "ytimg.com" ||
                                    host.endsWith(".ytimg.com") ||
                                    host == "google.com" ||
                                    host.endsWith(".google.com") ||
                                    host == "gstatic.com" ||
                                    host.endsWith(".gstatic.com")
                                return !allowed
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                runCatching {
                                    view?.evaluateJavascript(
                                        buildControllerScript(latestIsPlaying, latestVolume),
                                        null,
                                    )
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                mainHandler.post {
                                    runCatching { (view?.parent as? ViewGroup)?.removeView(view) }
                                    if (webViewRef === view) {
                                        webViewRef = null
                                    }
                                    runCatching { view?.removeAllViews() }
                                    runCatching { view?.destroy() }
                                    loadedKey = null
                                    if (rendererCrashCount < 2 && latestIsPlaying) {
                                        rendererCrashCount += 1
                                        mainHandler.postDelayed({
                                            playerEpoch += 1
                                        }, 700L)
                                    } else {
                                        latestOnError("Audio player stopped. Tap Retry to play.")
                                    }
                                }
                                return true
                            }
                        }

                        addJavascriptInterface(jsBridge, "SpotiflyBridge")
                        loadedKey = targetKey
                        if (Regex("^[A-Za-z0-9_-]{11}$").matches(videoId)) {
                            loadUrl("https://m.youtube.com/watch?v=$videoId")
                        } else {
                            latestOnError("Invalid track link.")
                        }
                        webViewRef = this
                    }
                },
                modifier = Modifier.size(width = 360.dp, height = 220.dp),
            )
        }
    }
}
