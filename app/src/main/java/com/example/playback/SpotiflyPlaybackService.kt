package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.example.MainActivity
import com.example.R

class SpotiflyPlaybackService : Service() {

    private lateinit var mediaSession: MediaSession
    private var wakeLock: PowerManager.WakeLock? = null
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val snap = SpotiflyPlaybackBridge.currentOrPersisted(this@SpotiflyPlaybackService)
                if (snap.isPlaying) {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE)
                }
            }
        }
    }
    private var noisyRegistered = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            registerReceiver(noisyReceiver, filter)
            noisyRegistered = true
        }
        mediaSession = MediaSession(this, "SpotiflyMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE)
                }

                override fun onPause() {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE)
                }

                override fun onSkipToNext() {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_NEXT)
                }

                override fun onSkipToPrevious() {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_PREV)
                }

                override fun onSeekTo(pos: Long) {
                    SpotiflyPlaybackBridge.dispatchSeek((pos / 1000L).toInt().coerceAtLeast(0))
                }

                override fun onStop() {
                    SpotiflyPlaybackBridge.dispatchAction(this@SpotiflyPlaybackService, SpotiflyPlaybackBridge.ACTION_STOP)
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE,
            SpotiflyPlaybackBridge.ACTION_NEXT,
            SpotiflyPlaybackBridge.ACTION_PREV,
            SpotiflyPlaybackBridge.ACTION_LIKE,
            SpotiflyPlaybackBridge.ACTION_STOP,
            -> {
                SpotiflyPlaybackBridge.dispatchAction(this, action)
                if (action == SpotiflyPlaybackBridge.ACTION_STOP) {
                    releaseWakeLock()
                    stopForegroundCompat(removeNotification = true)
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }

        val snap = SpotiflyPlaybackBridge.currentOrPersisted(this)
        if (!snap.hasTrack) {
            releaseWakeLock()
            stopForegroundCompat(removeNotification = true)
            stopSelf()
            return START_NOT_STICKY
        }

        val keepForeground = snap.isPlaying || snap.isBuffering
        updateWakeLock(keepForeground)
        updateMediaSession(snap)
        val notification = buildNotification(snap)

        if (keepForeground) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }.onFailure {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching { nm.notify(NOTIFICATION_ID, notification) }
            }
        } else {
            // Keep notification visible with controls while allowing swipe dismissal when paused
            stopForegroundCompat(removeNotification = false)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { nm.notify(NOTIFICATION_ID, notification) }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (noisyRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        releaseWakeLock()
        if (::mediaSession.isInitialized) {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Now Playing",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Music playback controls"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun updateMediaSession(snap: PlaybackSnapshot) {
        val fallbackArt = runCatching {
            BitmapFactory.decodeResource(resources, R.drawable.img_splash_logo)
        }.getOrNull()
        val art = snap.coverBitmap ?: fallbackArt

        val meta = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, snap.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, snap.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, snap.sourceLabel)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, snap.durationSecs.coerceAtLeast(0) * 1000L)
            .apply {
                if (art != null) {
                    putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
                    putBitmap(MediaMetadata.METADATA_KEY_ART, art)
                }
            }
            .build()
        mediaSession.setMetadata(meta)

        val stateCode = when {
            snap.isBuffering -> PlaybackState.STATE_BUFFERING
            snap.isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val state = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_STOP,
            )
            .setState(stateCode, snap.positionSecs.coerceAtLeast(0) * 1000L, if (snap.isPlaying) 1f else 0f)
            .build()
        mediaSession.setPlaybackState(state)
    }

    private fun buildNotification(snap: PlaybackSnapshot): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevPending = servicePendingIntent(101, SpotiflyPlaybackBridge.ACTION_PREV)
        val playPausePending = servicePendingIntent(102, SpotiflyPlaybackBridge.ACTION_PLAY_PAUSE)
        val nextPending = servicePendingIntent(103, SpotiflyPlaybackBridge.ACTION_NEXT)
        val stopPending = servicePendingIntent(104, SpotiflyPlaybackBridge.ACTION_STOP)

        val playPauseIcon = if (snap.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        val playPauseTitle = if (snap.isPlaying) "Pause" else "Play"

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        return builder
            .setSmallIcon(R.drawable.ic_notification_spotifly)
            .setContentTitle(snap.title)
            .setContentText(snap.artist)
            .setSubText(snap.sourceLabel)
            .setContentIntent(openPending)
            .setDeleteIntent(stopPending)
            .setLargeIcon(snap.coverBitmap)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(snap.isPlaying)
            .setShowWhen(false)
            .addAction(Notification.Action.Builder(R.drawable.ic_widget_prev, "Previous", prevPending).build())
            .addAction(Notification.Action.Builder(playPauseIcon, playPauseTitle, playPausePending).build())
            .addAction(Notification.Action.Builder(R.drawable.ic_widget_next, "Next", nextPending).build())
            .setStyle(mediaStyle)
            .build()
    }

    private fun servicePendingIntent(reqCode: Int, action: String): PendingIntent {
        val intent = Intent(this, SpotiflyPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun updateWakeLock(playing: Boolean) {
        if (playing) {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Spotifly::PlaybackWakeLock")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(6 * 60 * 60 * 1000L)
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "spotifly_playback"
        private const val NOTIFICATION_ID = 7071
    }
}
