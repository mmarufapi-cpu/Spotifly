package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflySurface
import java.util.concurrent.ConcurrentHashMap

private val resolvedThumbUrls = ConcurrentHashMap<String, String>()
private val failedThumbUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

@Composable
fun TrackArtwork(
    thumbnailUrl: String,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    maxDecodePx: Int = 512,
) {
    val context = LocalContext.current
    val candidates = remember(thumbnailUrl, maxDecodePx) {
        val all = buildThumbnailCandidates(thumbnailUrl, preferHighRes = maxDecodePx >= 720)
        val cached = resolvedThumbUrls[thumbnailUrl]
        if (cached != null && cached in all) {
            listOf(cached) + all.filterNot { it == cached || it in failedThumbUrls }
        } else {
            val filtered = all.filterNot { it in failedThumbUrls }
            filtered.ifEmpty { all }
        }
    }
    var candidateIdx by remember(thumbnailUrl) { mutableIntStateOf(0) }
    val activeUrl = candidates.getOrNull(candidateIdx)

    if (!activeUrl.isNullOrBlank()) {
        val request = remember(activeUrl, context, maxDecodePx) {
            ImageRequest.Builder(context)
                .data(activeUrl)
                .size(maxDecodePx)
                .precision(Precision.INEXACT)
                .memoryCacheKey("${activeUrl}_$maxDecodePx")
                .diskCacheKey(activeUrl)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            filterQuality = FilterQuality.Low,
            colorFilter = colorFilter,
            onSuccess = {
                resolvedThumbUrls[thumbnailUrl] = activeUrl
            },
            onError = {
                failedThumbUrls.add(activeUrl)
                if (candidateIdx < candidates.lastIndex) {
                    candidateIdx += 1
                }
            },
            modifier = modifier.background(SpotiflySurface),
        )
    } else {
        Box(
            modifier = modifier.background(SpotiflySurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = contentDescription,
                tint = SpotiflyGrey,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

internal fun buildThumbnailCandidates(rawUrl: String, preferHighRes: Boolean = false): List<String> {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return emptyList()

    val ytRegex = Regex("^https?://i\\.ytimg\\.com/vi(?:_webp)?/([^/]+)/[^/?]+")
    val match = ytRegex.find(trimmed)
    if (match != null) {
        val vid = match.groupValues[1]
        return if (preferHighRes) {
            listOf(
                "https://i.ytimg.com/vi/$vid/maxresdefault.jpg",
                "https://i.ytimg.com/vi/$vid/sddefault.jpg",
                trimmed,
            ).distinct()
        } else {
            listOf(
                "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                trimmed,
            ).distinct()
        }
    }
    return listOf(trimmed)
}
