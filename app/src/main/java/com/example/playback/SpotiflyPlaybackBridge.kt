package com.example.playback

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import com.example.widgets.SpotiflyWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

data class PlaybackSnapshot(
    val hasTrack: Boolean = false,
    val title: String = "Spotifly",
    val artist: String = "Tap to play music",
    val sourceLabel: String = "Imported from YouTube",
    val videoId: String = "",
    val thumbnailUrl: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionSecs: Int = 0,
    val durationSecs: Int = 0,
    val isLiked: Boolean = false,
    val coverBitmap: Bitmap? = null,
)

interface PlaybackCommandHandler {
    fun onExternalPlayPause()
    fun onExternalNext()
    fun onExternalPrevious()
    fun onExternalToggleLike()
    fun onExternalSeekTo(secs: Int)
    fun onExternalPauseAndHide()
}

object SpotiflyPlaybackBridge {
    const val ACTION_PLAY_PAUSE = "com.example.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "com.example.ACTION_NEXT"
    const val ACTION_PREV = "com.example.ACTION_PREV"
    const val ACTION_LIKE = "com.example.ACTION_LIKE"
    const val ACTION_STOP = "com.example.ACTION_STOP"
    const val ACTION_SYNC = "com.example.ACTION_SYNC"

    private const val PREFS = "spotifly_widget_state"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var commandHandler: PlaybackCommandHandler? = null

    @Volatile
    private var lastFetchedUrl: String = ""

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var lastWidgetPushMs: Long = 0L

    @Volatile
    private var lastPushedSignature: String = ""

    @Volatile
    private var lastPersistedSignature: String = ""

    fun registerHandler(handler: PlaybackCommandHandler) {
        commandHandler = handler
    }

    fun unregisterHandler(handler: PlaybackCommandHandler) {
        if (commandHandler === handler) {
            commandHandler = null
        }
    }

    fun currentOrPersisted(context: Context): PlaybackSnapshot {
        val mem = _snapshot.value
        if (mem.hasTrack) return mem
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val has = sp.getBoolean("hasTrack", false)
        if (!has) return mem
        return PlaybackSnapshot(
            hasTrack = true,
            title = sp.getString("title", "Spotifly") ?: "Spotifly",
            artist = sp.getString("artist", "") ?: "",
            sourceLabel = sp.getString("sourceLabel", "Imported from YouTube") ?: "Imported from YouTube",
            videoId = sp.getString("videoId", "") ?: "",
            thumbnailUrl = sp.getString("thumbnailUrl", "") ?: "",
            isPlaying = false,
            isBuffering = false,
            positionSecs = sp.getInt("positionSecs", 0),
            durationSecs = sp.getInt("durationSecs", 0),
            isLiked = sp.getBoolean("isLiked", false),
            coverBitmap = cachedBitmap,
        )
    }

    fun updateFromApp(context: Context, raw: PlaybackSnapshot) {
        val appCtx = context.applicationContext
        val art = if (raw.thumbnailUrl.isNotBlank() && raw.thumbnailUrl == lastFetchedUrl) {
            cachedBitmap
        } else {
            null
        }
        val next = raw.copy(coverBitmap = art)
        _snapshot.value = next

        val persistSig = "${next.hasTrack}|${next.videoId}|${next.title}|${next.artist}|${next.isPlaying}|${next.isLiked}|${next.durationSecs}|${next.positionSecs / 5}"
        if (persistSig != lastPersistedSignature) {
            lastPersistedSignature = persistSig
            appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
                putBoolean("hasTrack", next.hasTrack)
                putString("title", next.title)
                putString("artist", next.artist)
                putString("sourceLabel", next.sourceLabel)
                putString("videoId", next.videoId)
                putString("thumbnailUrl", next.thumbnailUrl)
                putInt("positionSecs", next.positionSecs)
                putInt("durationSecs", next.durationSecs)
                putBoolean("isLiked", next.isLiked)
                apply()
            }
        }

        // Fetch cover art bitmap asynchronously when song changes
        if (next.thumbnailUrl.isNotBlank() && next.thumbnailUrl != lastFetchedUrl) {
            val targetUrl = next.thumbnailUrl
            lastFetchedUrl = targetUrl
            scope.launch {
                val bmp = downloadBitmap(targetUrl)
                if (bmp != null && lastFetchedUrl == targetUrl) {
                    cachedBitmap = bmp
                    val updated = _snapshot.value.copy(coverBitmap = bmp)
                    _snapshot.value = updated
                    syncServiceAndWidgets(appCtx, updated, forceWidget = true)
                }
            }
        }

        val sig = "${next.videoId}|${next.isPlaying}|${next.isBuffering}|${next.isLiked}|${next.title}"
        val now = System.currentTimeMillis()
        val force = sig != lastPushedSignature
        if (force || now - lastWidgetPushMs >= 4500L) {
            lastPushedSignature = sig
            lastWidgetPushMs = now
            syncServiceAndWidgets(appCtx, next, forceWidget = force)
        }
    }

    private fun syncServiceAndWidgets(context: Context, snap: PlaybackSnapshot, forceWidget: Boolean) {
        if (snap.hasTrack) {
            val intent = Intent(context, SpotiflyPlaybackService::class.java).apply {
                action = ACTION_SYNC
            }
            if ((snap.isPlaying || snap.isBuffering) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
                    .onFailure { runCatching { context.startService(intent) } }
            } else {
                runCatching { context.startService(intent) }
            }
        }
        if (forceWidget || snap.isPlaying) {
            SpotiflyWidgetUpdater.updateAllWidgets(context, snap)
        }
    }

    fun dispatchAction(context: Context, action: String) {
        val h = commandHandler
        when (action) {
            ACTION_PLAY_PAUSE -> {
                if (h != null) h.onExternalPlayPause() else launchMainActivity(context)
            }
            ACTION_NEXT -> {
                if (h != null) h.onExternalNext() else launchMainActivity(context)
            }
            ACTION_PREV -> {
                if (h != null) h.onExternalPrevious() else launchMainActivity(context)
            }
            ACTION_LIKE -> {
                if (h != null) h.onExternalToggleLike() else launchMainActivity(context)
            }
            ACTION_STOP -> {
                h?.onExternalPauseAndHide()
            }
        }
    }

    fun dispatchSeek(secs: Int) {
        commandHandler?.onExternalSeekTo(secs)
    }

    private fun launchMainActivity(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        context.startActivity(launch)
    }

    private fun downloadBitmap(urlStr: String): Bitmap? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                instanceFollowRedirects = true
            }
            conn.inputStream.use { input ->
                val raw = BitmapFactory.decodeStream(input) ?: return@runCatching null
                val maxSide = 720
                val scale = minOf(maxSide.toFloat() / raw.width, maxSide.toFloat() / raw.height, 1f)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).toInt().coerceAtLeast(1),
                        (raw.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                } else {
                    raw
                }
            }
        }.getOrNull()
    }
}
