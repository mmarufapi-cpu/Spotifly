package com.example.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import kotlin.math.abs
import kotlin.math.pow

/**
 * Lifecycle-independent background audio engine backed by Android MediaPlayer.
 * Lives outside Jetpack Compose so playback, seeking, fade ramps, progress updates,
 * and playlist track auto-advance stay uninterrupted when the screen turns off or the
 * user switches apps.
 */
object DirectAudioEngine {

    interface Listener {
        fun onProgress(currentSecs: Int, durationSecs: Int)
        fun onPlaybackState(playing: Boolean, buffering: Boolean)
        fun onEnded()
        fun onStreamDropped(videoId: String, lastPositionSecs: Int)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null

    private var currentVideoId: String = ""
    private var currentStreamUrl: String = ""
    private var isPrepared: Boolean = false
    private var wantPlay: Boolean = false
    private var pendingSeekMs: Int = 0
    private var lastKnownPosSecs: Int = 0
    private var lastDurationSecs: Int = 0
    private var lastAppliedVol: Float = -1f
    private var isDucked: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var bufferingStartedAtMs: Long = 0L

    private var userVolume: Int = 80
    private var fadeIndex: Int = 0
    private var normalizeVolume: Boolean = false
    private var sleepFadeMultiplier: Float = 1f

    @Volatile
    private var listener: Listener? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    isDucked = false
                    lastAppliedVol = -1f
                    applyCurrentVolumeIfNeeded(force = true)
                    if (resumeOnFocusGain && isPrepared) {
                        resumeOnFocusGain = false
                        wantPlay = true
                        startInternal()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    isDucked = true
                    applyCurrentVolumeIfNeeded(force = true)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (wantPlay) {
                        resumeOnFocusGain = true
                        pauseInternal(notify = true)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    resumeOnFocusGain = false
                    wantPlay = false
                    pauseInternal(notify = true)
                }
            }
        }
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer ?: return
            if (!isPrepared || !wantPlay) return
            runCatching {
                val curMs = mp.currentPosition.coerceAtLeast(0)
                val durMs = mp.duration.coerceAtLeast(0)
                val cur = curMs / 1000
                val dur = durMs / 1000
                if (dur > 0) {
                    lastDurationSecs = dur
                    lastKnownPosSecs = cur
                    listener?.onProgress(cur, dur)
                }
                // Only adjust volume during fade windows or when target actually changed
                applyCurrentVolumeIfNeeded(curMs = curMs, durMs = durMs, force = false)

                // Guard against silent mid-song stall (e.g. expired YouTube URL / dropped socket)
                if (bufferingStartedAtMs > 0L && (System.currentTimeMillis() - bufferingStartedAtMs) > 20_000L) {
                    val droppedVid = currentVideoId
                    val resumeAt = lastKnownPosSecs
                    bufferingStartedAtMs = 0L
                    stopAndRelease(clearMetadata = false)
                    listener?.onStreamDropped(droppedVid, resumeAt)
                    return
                }
            }
            mainHandler.postDelayed(this, 1000L)
        }
    }

    fun setListener(newListener: Listener?) {
        listener = newListener
    }

    fun load(
        context: Context,
        videoId: String,
        streamUrl: String,
        userAgent: String,
        startPositionSecs: Int,
        shouldPlay: Boolean,
        volume: Int,
        fadeIdx: Int,
        normalize: Boolean,
    ) {
        appContext = context.applicationContext
        userVolume = volume.coerceIn(0, 100)
        fadeIndex = fadeIdx
        normalizeVolume = normalize
        wantPlay = shouldPlay

        mainHandler.post {
            // Reuse existing prepared player when resuming the exact same track & URL
            if (currentVideoId == videoId && currentStreamUrl == streamUrl && mediaPlayer != null) {
                if (startPositionSecs > 0 && isPrepared && abs(startPositionSecs - lastKnownPosSecs) > 2) {
                    runCatching { mediaPlayer?.seekTo(startPositionSecs * 1000) }
                }
                if (isPrepared) {
                    if (shouldPlay) startInternal() else pauseInternal(notify = true)
                }
                return@post
            }

            stopAndRelease(clearMetadata = false)
            currentVideoId = videoId
            currentStreamUrl = streamUrl
            pendingSeekMs = (startPositionSecs.coerceAtLeast(0)) * 1000
            lastKnownPosSecs = startPositionSecs.coerceAtLeast(0)
            lastDurationSecs = 0
            lastAppliedVol = -1f
            bufferingStartedAtMs = System.currentTimeMillis()

            val ctx = appContext ?: return@post
            val isLocalFile = streamUrl.startsWith("file://")
            if (shouldPlay) acquireAudioFocus(ctx)
            updateWifiLock(ctx, shouldPlay && !isLocalFile)
            listener?.onPlaybackState(shouldPlay, shouldPlay)

            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)

                setOnPreparedListener { ready ->
                    isPrepared = true
                    bufferingStartedAtMs = 0L
                    val dur = (ready.duration / 1000).coerceAtLeast(0)
                    if (dur > 0) {
                        lastDurationSecs = dur
                        listener?.onProgress(lastKnownPosSecs.coerceAtMost(dur), dur)
                    }
                    if (pendingSeekMs > 1000) {
                        runCatching { ready.seekTo(pendingSeekMs) }
                        pendingSeekMs = 0
                    }
                    applyCurrentVolumeIfNeeded(curMs = ready.currentPosition.coerceAtLeast(0), durMs = ready.duration.coerceAtLeast(0), force = true)
                    if (wantPlay) {
                        startInternal()
                    } else {
                        listener?.onPlaybackState(false, false)
                    }
                }

                setOnInfoListener { _, what, _ ->
                    when (what) {
                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                            bufferingStartedAtMs = System.currentTimeMillis()
                            if (wantPlay) listener?.onPlaybackState(true, true)
                        }
                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                            bufferingStartedAtMs = 0L
                            if (wantPlay) listener?.onPlaybackState(true, false)
                        }
                    }
                    false
                }

                setOnCompletionListener {
                    mainHandler.removeCallbacks(progressRunnable)
                    bufferingStartedAtMs = 0L
                    isPrepared = false
                    currentVideoId = ""
                    currentStreamUrl = ""
                    listener?.onEnded()
                }

                setOnErrorListener { _, _, _ ->
                    val failedVid = currentVideoId
                    val resumeAt = lastKnownPosSecs
                    stopAndRelease(clearMetadata = false)
                    if (failedVid.isNotBlank()) {
                        listener?.onStreamDropped(failedVid, resumeAt)
                    }
                    true
                }
            }

            mediaPlayer = mp
            runCatching {
                if (isLocalFile) {
                    mp.setDataSource(streamUrl.removePrefix("file://"))
                } else {
                    val headers = if (userAgent.isNotBlank()) mapOf("User-Agent" to userAgent) else emptyMap()
                    mp.setDataSource(ctx, Uri.parse(streamUrl), headers)
                }
                mp.prepareAsync()
            }.onFailure {
                val failedVid = currentVideoId
                val resumeAt = lastKnownPosSecs
                stopAndRelease(clearMetadata = false)
                if (failedVid.isNotBlank()) {
                    listener?.onStreamDropped(failedVid, resumeAt)
                }
            }
        }
    }

    fun setPlaying(context: Context, play: Boolean) {
        appContext = context.applicationContext
        wantPlay = play
        mainHandler.post {
            val mp = mediaPlayer ?: return@post
            if (!isPrepared) {
                if (play) {
                    acquireAudioFocus(context.applicationContext)
                    updateWifiLock(context.applicationContext, true)
                }
                listener?.onPlaybackState(play, play)
                return@post
            }
            if (play && !mp.isPlaying) {
                acquireAudioFocus(context.applicationContext)
                startInternal()
            } else if (!play && mp.isPlaying) {
                resumeOnFocusGain = false
                pauseInternal(notify = true)
            }
        }
    }

    fun seekTo(seconds: Int) {
        mainHandler.post {
            val targetSec = seconds.coerceAtLeast(0)
            lastKnownPosSecs = targetSec
            val mp = mediaPlayer
            if (mp != null && isPrepared) {
                runCatching { mp.seekTo(targetSec * 1000) }
                if (lastDurationSecs > 0) {
                    listener?.onProgress(targetSec.coerceAtMost(lastDurationSecs), lastDurationSecs)
                }
            } else {
                pendingSeekMs = targetSec * 1000
            }
        }
    }

    fun updateAudioSettings(volume: Int, fadeIdx: Int, normalize: Boolean) {
        userVolume = volume.coerceIn(0, 100)
        fadeIndex = fadeIdx
        normalizeVolume = normalize
        mainHandler.post {
            applyCurrentVolumeIfNeeded(force = true)
        }
    }

    fun setSleepFadeMultiplier(multiplier: Float) {
        sleepFadeMultiplier = multiplier.coerceIn(0f, 1f)
        mainHandler.post {
            applyCurrentVolumeIfNeeded(force = true)
        }
    }

    fun isActiveFor(videoId: String): Boolean {
        return videoId.isNotBlank() && currentVideoId == videoId && mediaPlayer != null
    }

    fun currentVideoId(): String = currentVideoId

    fun isPlayingNow(): Boolean = wantPlay && mediaPlayer != null

    fun isBufferingNow(): Boolean = wantPlay && mediaPlayer != null && (!isPrepared || bufferingStartedAtMs > 0L)

    fun currentPositionSecs(): Int {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            runCatching { return (mp.currentPosition / 1000).coerceAtLeast(0) }
        }
        return lastKnownPosSecs.coerceAtLeast(0)
    }

    fun currentDurationSecs(): Int {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            runCatching {
                val dur = (mp.duration / 1000).coerceAtLeast(0)
                if (dur > 0) return dur
            }
        }
        return lastDurationSecs.coerceAtLeast(0)
    }

    fun stopAndRelease(clearMetadata: Boolean = true) {
        mainHandler.post {
            stopAndReleaseInternal(clearMetadata)
        }
    }

    private fun stopAndReleaseInternal(clearMetadata: Boolean) {
        mainHandler.removeCallbacks(progressRunnable)
        isPrepared = false
        bufferingStartedAtMs = 0L
        lastAppliedVol = -1f
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching {
                mp.setOnPreparedListener(null)
                mp.setOnInfoListener(null)
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        if (clearMetadata) {
            currentVideoId = ""
            currentStreamUrl = ""
            wantPlay = false
            pendingSeekMs = 0
            lastKnownPosSecs = 0
            abandonAudioFocus()
            appContext?.let { updateWifiLock(it, false) }
        }
    }

    private fun startInternal() {
        val mp = mediaPlayer ?: return
        val ctx = appContext
        if (ctx != null) updateWifiLock(ctx, true)
        runCatching {
            if (!mp.isPlaying) mp.start()
            applyCurrentVolumeIfNeeded(
                curMs = mp.currentPosition.coerceAtLeast(0),
                durMs = mp.duration.coerceAtLeast(0),
                force = true,
            )
            listener?.onPlaybackState(true, false)
            mainHandler.removeCallbacks(progressRunnable)
            mainHandler.postDelayed(progressRunnable, 1000L)
        }.onFailure {
            val failedVid = currentVideoId
            val resumeAt = lastKnownPosSecs
            stopAndReleaseInternal(clearMetadata = false)
            if (failedVid.isNotBlank()) listener?.onStreamDropped(failedVid, resumeAt)
        }
    }

    private fun pauseInternal(notify: Boolean) {
        mainHandler.removeCallbacks(progressRunnable)
        bufferingStartedAtMs = 0L
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            runCatching {
                if (mp.isPlaying) mp.pause()
            }
        }
        appContext?.let { updateWifiLock(it, false) }
        if (notify) listener?.onPlaybackState(false, false)
    }

    private fun applyCurrentVolumeIfNeeded(curMs: Int = -1, durMs: Int = -1, force: Boolean) {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        val base = (userVolume.coerceIn(0, 100) / 100f)
        var target = if (normalizeVolume) {
            base.toDouble().pow(0.82).toFloat() * 0.82f
        } else {
            base
        }.coerceIn(0f, 1f)

        val fadeMs = when (fadeIndex) {
            1 -> 4000f
            2 -> 8000f
            else -> 0f
        }
        if (fadeMs > 0f && curMs >= 0 && durMs > fadeMs * 2f) {
            val fadeIn = (curMs / fadeMs).coerceIn(0f, 1f)
            val fadeOut = ((durMs - curMs) / fadeMs).coerceIn(0f, 1f)
            target *= minOf(fadeIn, fadeOut)
        }
        if (isDucked) target *= 0.28f
        target *= sleepFadeMultiplier

        if (force || lastAppliedVol < 0f || abs(target - lastAppliedVol) > 0.015f) {
            lastAppliedVol = target
            runCatching { mp.setVolume(target, target) }
        }
    }

    private fun acquireAudioFocus(ctx: Context) {
        val am = audioManager ?: (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).also {
            audioManager = it
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
                .build()
                .also { focusRequest = it }
            runCatching { am.requestAudioFocus(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(focusChangeListener) }
        }
    }

    private fun updateWifiLock(ctx: Context, hold: Boolean) {
        if (hold) {
            if (wifiLock == null) {
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "Spotifly::AudioWifiLock")?.apply {
                    setReferenceCounted(false)
                }
            }
            runCatching {
                if (wifiLock?.isHeld == false) wifiLock?.acquire()
            }
        } else {
            runCatching {
                if (wifiLock?.isHeld == true) wifiLock?.release()
            }
        }
    }
}
