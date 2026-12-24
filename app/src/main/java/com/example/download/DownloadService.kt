package com.example.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.data.MusicImportRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Foreground Offline Download Service (Laya code pack Step 15).
 * Resolves direct audio stream URL via MusicImportRepository and downloads chunks
 * via Downloader into app-private storage with live progress notification.
 */
class DownloadService : Service() {

    companion object {
        const val CHANNEL_ID = "music_downloads"
        const val NOTIFICATION_ID = 4201
        const val EXTRA_VIDEO_ID = "extra_video_id"
        const val EXTRA_TRACK_ID = "extra_track_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ARTIST = "extra_artist"
        const val EXTRA_ALBUM = "extra_album"
        const val EXTRA_SECS = "extra_secs"
        const val EXTRA_THUMB = "extra_thumb"
        const val EXTRA_QUALITY = "extra_quality"

        fun enqueue(
            context: Context,
            videoId: String,
            trackId: String,
            title: String,
            artist: String,
            album: String,
            secs: Int,
            thumbnailUrl: String,
            qualityIndex: Int = 0,
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_VIDEO_ID, videoId)
                putExtra(EXTRA_TRACK_ID, trackId)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_ALBUM, album)
                putExtra(EXTRA_SECS, secs)
                putExtra(EXTRA_THUMB, thumbnailUrl)
                putExtra(EXTRA_QUALITY, qualityIndex)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeCount = AtomicInteger(0)

    override fun onCreate() {
        super.onCreate()
        OfflineDownloadsStore.init(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val videoId = intent?.getStringExtra(EXTRA_VIDEO_ID)?.takeIf { it.isNotBlank() }
            ?: return START_NOT_STICKY
        val trackId = intent.getStringExtra(EXTRA_TRACK_ID).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "Downloading song"
        val artist = intent.getStringExtra(EXTRA_ARTIST).orEmpty()
        val album = intent.getStringExtra(EXTRA_ALBUM).orEmpty()
        val secs = intent.getIntExtra(EXTRA_SECS, 0)
        val thumb = intent.getStringExtra(EXTRA_THUMB).orEmpty()
        val quality = intent.getIntExtra(EXTRA_QUALITY, 0)

        val notification = buildNotification(title, 0, 100, indeterminate = true)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }

        OfflineDownloadsStore.setProgress(videoId, 1)
        activeCount.incrementAndGet()

        scope.launch {
            runCatching {
                val repo = MusicImportRepository(applicationContext)
                val resolved = repo.resolveDirectAudio(videoId, quality)
                val url = resolved.streamUrl ?: error("Audio stream unavailable for offline download.")
                val targetFile = File(OfflineDownloadsStore.downloadsDir(applicationContext), "$videoId.m4a")
                var lastPct = -1
                Downloader.downloadWithRanges(
                    url = url,
                    targetFile = targetFile,
                    userAgent = resolved.userAgent,
                ) { done, total ->
                    val pct = ((done * 100L) / total.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                    if (pct != lastPct && (pct % 3 == 0 || pct == 100)) {
                        lastPct = pct
                        OfflineDownloadsStore.setProgress(videoId, pct)
                        postNotification(title, pct, 100, indeterminate = false)
                    }
                }
                OfflineDownloadsStore.recordCompleted(
                    applicationContext,
                    OfflineTrack(
                        videoId = videoId,
                        trackId = trackId.ifBlank { "live_$videoId" },
                        title = title,
                        artist = artist,
                        album = album.ifBlank { "Offline" },
                        secs = resolved.durationSecs ?: secs,
                        thumbnailUrl = thumb,
                        filePath = targetFile.absolutePath,
                        sizeBytes = targetFile.length(),
                        downloadedAtMs = System.currentTimeMillis(),
                    ),
                )
                postNotification("Saved offline: $title", 100, 100, indeterminate = false)
            }.onFailure {
                OfflineDownloadsStore.clearProgress(videoId)
                postNotification("Download failed: $title", 0, 0, indeterminate = false)
            }
            if (activeCount.decrementAndGet() <= 0) {
                stopForegroundCompat(removeNotification = false)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun postNotification(title: String, progress: Int, max: Int, indeterminate: Boolean) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        runCatching { nm.notify(NOTIFICATION_ID, buildNotification(title, progress, max, indeterminate)) }
    }

    private fun buildNotification(title: String, progress: Int, max: Int, indeterminate: Boolean) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (max > 0 && !indeterminate) "$progress%" else if (indeterminate) "Preparing…" else null)
            .setProgress(max, progress, indeterminate)
            .setOnlyAlertOnce(true)
            .build()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Offline Downloads", NotificationManager.IMPORTANCE_LOW)
                )
            }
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

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
