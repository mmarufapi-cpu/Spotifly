package com.example.data.innertube

import com.example.data.ListeningHistoryStore
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.security.SecureRandom

/**
 * Local play registration + optional 3-step YouTube playback/watchtime reporting
 * (Laya code pack Step 10). Safe no-op for remote pings when not signed in.
 */
class PlaybackTracker(
    private val historyStore: ListeningHistoryStore,
    private val cookieProvider: () -> String? = { null },
) {
    companion object {
        const val REPORT_INTERVAL_SECONDS = 30L
        private const val CPN_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
        private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    }

    data class TrackingUrls(
        val playbackUrl: String?,
        val atrUrl: String?,
        val watchtimeUrl: String?,
        val atrAfterSeconds: Long = 10L,
    )

    private val _registeredPlays = MutableStateFlow(0)
    val registeredPlays: StateFlow<Int> = _registeredPlays.asStateFlow()

    private var currentCpn: String? = null
    private var currentUrls: TrackingUrls? = null
    private var atrSent = false
    private var lastReportedSec = 0L

    fun onTrackStarted(track: Track, trackingUrls: TrackingUrls? = null) {
        historyStore.recordPlay(
            videoId = track.videoId,
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            thumbnailUrl = track.thumbnailUrl,
        )
        _registeredPlays.value += 1
        if (!VIDEO_ID_REGEX.matches(track.videoId) || cookieProvider().isNullOrBlank()) {
            currentUrls = null
            return
        }
        currentCpn = generateCpn()
        currentUrls = trackingUrls
        atrSent = false
        lastReportedSec = 0L
    }

    suspend fun onProgress(positionSeconds: Long) {
        val urls = currentUrls ?: return
        val cpn = currentCpn ?: return
        if (!atrSent && positionSeconds >= urls.atrAfterSeconds) {
            atrSent = true
            urls.atrUrl?.let { sendPing(it, cpn, emptyMap()) }
        }
        if (positionSeconds - lastReportedSec >= REPORT_INTERVAL_SECONDS) {
            lastReportedSec = positionSeconds
            urls.watchtimeUrl?.let { sendPing(it, cpn, mapOf("et" to positionSeconds.toString(), "st" to "0")) }
        }
    }

    private suspend fun sendPing(baseUrl: String, cpn: String, extraParams: Map<String, String>) =
        withContext(Dispatchers.IO) {
            val cookie = cookieProvider() ?: return@withContext
            val httpUrl = baseUrl.toHttpUrlOrNull()?.newBuilder()?.apply {
                addQueryParameter("cpn", cpn)
                extraParams.forEach { (k, v) -> addQueryParameter(k, v) }
            }?.build() ?: return@withContext
            runCatching {
                InnertubeApi.okHttpClient.newCall(
                    Request.Builder()
                        .url(httpUrl)
                        .header("Cookie", cookie)
                        .header("Origin", "https://music.youtube.com")
                        .get()
                        .build()
                ).execute().close()
            }
        }

    private fun generateCpn(length: Int = 16): String {
        val rng = SecureRandom()
        return buildString(length) {
            repeat(length) { append(CPN_CHARS[rng.nextInt(CPN_CHARS.length)]) }
        }
    }
}
