package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.model.Track
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal enum class StyleModalOverlay {
    NONE,
    LYRICS,
    QUEUE,
}

internal data class StyledPlayerParams(
    val state: SpotiflyUiState,
    val currentTrack: Track,
    val totalSecs: Int,
    val onClose: () -> Unit,
    val onPlayTrack: (String) -> Unit,
    val onToggleLike: () -> Unit,
    val onSeek: (Int) -> Unit,
    val onPrevious: () -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onVolumeChange: (Int) -> Unit,
    val onToggleShuffle: () -> Unit,
    val onToggleRepeat: () -> Unit,
    val onLoadLyrics: () -> Unit,
    val onOpenYouTubeSignIn: () -> Unit,
    val onRetryPlayback: () -> Unit,
    val dragModifier: Modifier,
)

internal fun Modifier.trackSwipeToSkip(
    enabled: Boolean,
    trackCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    maxVisualShift: Dp = 56.dp,
    threshold: Dp = 64.dp,
    tiltDegrees: Float = 4f,
): Modifier = composed {
    if (!enabled || trackCount <= 1) return@composed this
    val dragX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val latestPrev by rememberUpdatedState(onPrevious)
    val latestNext by rememberUpdatedState(onNext)
    val thresholdPx = with(density) { threshold.toPx() }
    val maxShiftPx = with(density) { maxVisualShift.toPx() }

    this
        .graphicsLayer {
            val visual = dragX.value.coerceIn(-maxShiftPx, maxShiftPx)
            translationX = visual
            if (tiltDegrees != 0f && maxShiftPx > 0f) {
                rotationZ = (visual / maxShiftPx) * tiltDegrees
            }
        }
        .pointerInput(enabled, trackCount) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        dragX.snapTo((dragX.value + dragAmount).coerceIn(-maxShiftPx * 1.6f, maxShiftPx * 1.6f))
                    }
                },
                onDragEnd = {
                    val finalX = dragX.value
                    when {
                        finalX <= -thresholdPx -> {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestNext()
                            scope.launch {
                                dragX.snapTo(maxShiftPx * 0.45f)
                                dragX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                        finalX >= thresholdPx -> {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestPrev()
                            scope.launch {
                                dragX.snapTo(-maxShiftPx * 0.45f)
                                dragX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                        else -> {
                            scope.launch {
                                dragX.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                                )
                            }
                        }
                    }
                },
                onDragCancel = {
                    scope.launch {
                        dragX.animateTo(
                            0f,
                            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                        )
                    }
                },
            )
        }
}

internal fun generateWaveformBars(count: Int, seed: Float): FloatArray {
    return FloatArray(count) { k ->
        val raw = 0.25 + 0.75 * abs(sin(k * 0.55 + seed) * cos(k * 0.21 + seed * 2.0)) + ((k * 7 + seed.toInt() * 3) % 5) * 0.03
        raw.toFloat().coerceIn(0.18f, 1.0f)
    }
}

internal fun generateSparseBars(count: Int): FloatArray {
    return FloatArray(count) { k ->
        when {
            k % 5 == 3 -> 1.0f
            k % 3 == 0 -> 0.34f
            else -> 0.14f
        }
    }
}

internal fun extractLyricsLines(rawLyrics: String?): List<String> {
    if (rawLyrics.isNullOrBlank()) return emptyList()
    return rawLyrics.lines().map { it.trim() }.filter { it.isNotEmpty() }
}

internal fun currentLyricIndex(lines: List<String>, positionSecs: Int, totalSecs: Int): Int {
    if (lines.isEmpty()) return 0
    val frac = (positionSecs.toFloat() / totalSecs.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.999f)
    return (frac * lines.size).toInt().coerceIn(0, lines.lastIndex)
}

internal fun formatMinusRemaining(positionSecs: Int, totalSecs: Int): String {
    val rem = (totalSecs - positionSecs).coerceAtLeast(0)
    return "-" + SpotiflyPalette.formatDuration(rem)
}

@Composable
internal fun WaveformSeekBar(
    bars: FloatArray,
    positionSecs: Int,
    totalSecs: Int,
    activeColor: Color,
    inactiveColor: Color,
    barWidth: Dp = 3.dp,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalSecs.coerceAtLeast(1)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val liveFrac = (positionSecs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val activeFrac = dragFrac ?: liveFrac
    val latestOnSeek by rememberUpdatedState(onSeek)

    Box(
        modifier = modifier
            .height(56.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeTotal) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                    latestOnSeek((frac * safeTotal).toInt())
                }
            }
            .pointerInput(safeTotal) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFrac = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFrac = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFrac?.let { latestOnSeek((it * safeTotal).toInt()) }
                        dragFrac = null
                    },
                    onDragCancel = { dragFrac = null },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val count = bars.size
            if (count <= 0) return@Canvas
            val bw = barWidth.toPx()
            val gap = if (count > 1) (size.width - bw * count) / (count - 1) else 0f
            val centerY = size.height / 2f
            val maxH = size.height * 0.90f
            val corner = bw / 2f

            for (i in 0 until count) {
                val h = (bars[i] * maxH).coerceAtLeast(bw)
                val x = i * (bw + gap)
                val color = if (i.toFloat() / count.toFloat() <= activeFrac) activeColor else inactiveColor
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, centerY - h / 2f),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(corner, corner),
                )
            }
        }
    }
}

@Composable
internal fun StyledProgressBar(
    valueFraction: Float,
    trackColor: Color,
    activeColor: Color,
    activeGradient: Brush? = null,
    thumbColor: Color? = null,
    thumbBorderColor: Color? = null,
    trackHeight: Dp = 4.dp,
    activeTrackHeight: Dp = trackHeight,
    thumbDiameter: Dp = 16.dp,
    squareCorners: Boolean = false,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val activeFrac = (dragFrac ?: valueFraction).coerceIn(0f, 1f)
    val latestOnChange by rememberUpdatedState(onFractionChange)

    Box(
        modifier = modifier
            .height(48.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    latestOnChange((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFrac = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFrac = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFrac?.let { latestOnChange(it) }
                        dragFrac = null
                    },
                    onDragCancel = { dragFrac = null },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbDiameter.coerceAtLeast(18.dp)),
        ) {
            val th = trackHeight.toPx()
            val ath = activeTrackHeight.toPx()
            val cy = size.height / 2f
            val rTrack = if (squareCorners) CornerRadius.Zero else CornerRadius(th / 2f, th / 2f)
            val rActive = if (squareCorners) CornerRadius.Zero else CornerRadius(ath / 2f, ath / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - th / 2f),
                size = Size(size.width, th),
                cornerRadius = rTrack,
            )

            val fillW = (activeFrac * size.width).coerceIn(0f, size.width)
            if (fillW > 0.5f) {
                if (activeGradient != null) {
                    drawRoundRect(
                        brush = activeGradient,
                        topLeft = Offset(0f, cy - ath / 2f),
                        size = Size(fillW, ath),
                        cornerRadius = rActive,
                    )
                } else {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(0f, cy - ath / 2f),
                        size = Size(fillW, ath),
                        cornerRadius = rActive,
                    )
                }
            }

            if (thumbColor != null) {
                val radius = thumbDiameter.toPx() / 2f
                val tx = (activeFrac * size.width).coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
                drawCircle(color = thumbColor, radius = radius, center = Offset(tx, cy))
                if (thumbBorderColor != null) {
                    drawCircle(
                        color = thumbBorderColor,
                        radius = radius,
                        center = Offset(tx, cy),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaybackStatusBanner(
    state: SpotiflyUiState,
    accentColor: Color,
    textColor: Color,
    buttonTextColor: Color,
    onOpenYouTubeSignIn: () -> Unit,
    onRetryPlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.playerError.isNullOrBlank()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = state.playerError,
                fontSize = 12.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.requiresYouTubeSignIn) {
                    Button(
                        onClick = onOpenYouTubeSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = buttonTextColor,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("player_youtube_signin_button"),
                    ) {
                        Text("Sign in to YouTube", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onRetryPlayback,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("player_retry_button"),
                ) {
                    Text("Retry", fontSize = 12.sp, color = Color.White)
                }
            }
        }
    } else if (state.isPlaying && state.isBuffering) {
        Text(
            text = "Loading audio...",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor.copy(alpha = 0.78f),
            modifier = modifier.padding(vertical = 4.dp),
        )
    }
}

@Composable
internal fun StyleModalSheetOverlay(
    overlay: StyleModalOverlay,
    state: SpotiflyUiState,
    currentTrack: Track,
    backgroundColor: Color,
    contentColor: Color,
    accentColor: Color,
    onDismiss: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onRetryLyrics: (() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = overlay != StyleModalOverlay.NONE,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor.copy(alpha = 0.96f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (overlay == StyleModalOverlay.LYRICS) {
                        stringResource(R.string.player_lyrics)
                    } else {
                        stringResource(R.string.player_up_next)
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = 0.12f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (overlay) {
                StyleModalOverlay.LYRICS -> {
                    Text(
                        text = "${currentTrack.title} · ${currentTrack.artist}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                    when {
                        state.isLoadingLyrics -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                            }
                        }
                        !state.currentLyrics.isNullOrBlank() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = state.currentLyrics,
                                    fontSize = 18.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = contentColor.copy(alpha = 0.92f),
                                )
                            }
                        }
                        else -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Lyrics not available for this track.",
                                        fontSize = 15.sp,
                                        color = contentColor.copy(alpha = 0.65f),
                                    )
                                    if (onRetryLyrics != null) {
                                        Box(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(contentColor.copy(alpha = 0.14f))
                                                .testTag("style_lyrics_retry_button")
                                                .clickable(onClick = onRetryLyrics)
                                                .padding(horizontal = 18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Retry",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = contentColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StyleModalOverlay.QUEUE -> {
                    val n = state.tracks.size
                    val upNext = if (n <= 1) emptyList() else (1 until n).map { d ->
                        state.tracks[(state.currentTrackIndex + d) % n]
                    }
                    if (upNext.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No more songs in queue",
                                fontSize = 15.sp,
                                color = contentColor.copy(alpha = 0.65f),
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(upNext, key = { it.id }) { track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onPlayTrack(track.id)
                                            onDismiss()
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TrackArtwork(
                                        thumbnailUrl = track.thumbnailUrl,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = track.artist,
                                            fontSize = 13.sp,
                                            color = contentColor.copy(alpha = 0.62f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = SpotiflyPalette.formatDuration(track.secs),
                                        fontSize = 13.sp,
                                        color = contentColor.copy(alpha = 0.62f),
                                    )
                                }
                            }
                        }
                    }
                }

                StyleModalOverlay.NONE -> Unit
            }
        }
    }
}

@Composable
internal fun GlyphDoubleSkip(isNext: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val first = Path().apply {
            if (isNext) {
                moveTo(w * 0.12f, h * 0.27f); lineTo(w * 0.48f, h * 0.50f); lineTo(w * 0.12f, h * 0.73f); close()
            } else {
                moveTo(w * 0.46f, h * 0.27f); lineTo(w * 0.10f, h * 0.50f); lineTo(w * 0.46f, h * 0.73f); close()
            }
        }
        val second = Path().apply {
            if (isNext) {
                moveTo(w * 0.54f, h * 0.27f); lineTo(w * 0.90f, h * 0.50f); lineTo(w * 0.54f, h * 0.73f); close()
            } else {
                moveTo(w * 0.88f, h * 0.27f); lineTo(w * 0.52f, h * 0.50f); lineTo(w * 0.88f, h * 0.73f); close()
            }
        }
        drawPath(first, color); drawPath(first, color, style = stroke)
        drawPath(second, color); drawPath(second, color, style = stroke)
    }
}

@Composable
internal fun GlyphBarSkip(isNext: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barW = w * 0.12f
        val barH = h * 0.62f
        val top = (h - barH) / 2f
        if (isNext) {
            val tri = Path().apply {
                moveTo(w * 0.17f, h * 0.21f); lineTo(w * 0.67f, h * 0.50f); lineTo(w * 0.17f, h * 0.79f); close()
            }
            drawPath(tri, color)
            drawRoundRect(color, Offset(w * 0.69f, top), Size(barW, barH), CornerRadius(barW / 3f, barW / 3f))
        } else {
            drawRoundRect(color, Offset(w * 0.19f, top), Size(barW, barH), CornerRadius(barW / 3f, barW / 3f))
            val tri = Path().apply {
                moveTo(w * 0.83f, h * 0.21f); lineTo(w * 0.33f, h * 0.50f); lineTo(w * 0.83f, h * 0.79f); close()
            }
            drawPath(tri, color)
        }
    }
}

@Composable
internal fun GlyphPlayPause(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (isPlaying) {
            val barW = w * 0.21f
            val barH = h * 0.64f
            val top = (h - barH) / 2f
            val r = CornerRadius(barW * 0.28f, barW * 0.28f)
            drawRoundRect(color, Offset(w * 0.23f, top), Size(barW, barH), r)
            drawRoundRect(color, Offset(w * 0.56f, top), Size(barW, barH), r)
        } else {
            val tri = Path().apply {
                moveTo(w * 0.27f, h * 0.18f); lineTo(w * 0.83f, h * 0.50f); lineTo(w * 0.27f, h * 0.82f); close()
            }
            drawPath(tri, color)
            drawPath(tri, color, style = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/**
 * Full-cover picture-disc vinyl/CD rendering:
 * fills 100% of the circular disc with the real song cover artwork, overlaid with a
 * subtle translucent pressed-vinyl texture (`img_turntable_vinyl`), fine concentric grooves,
 * optional specular sheen, subtle inner label ring, and crisp center spindle hole.
 */
@Composable
internal fun FullCoverVinylDisc(
    thumbnailUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    vinylOverlayAlpha: Float = 0.24f,
    grooveAlpha: Float = 0.08f,
    showSheen: Boolean = true,
    showInnerRing: Boolean = false,
    innerRingTint: Color = Color.Transparent,
    innerRingStroke: Color = Color.White.copy(alpha = 0.14f),
    spindleFraction: Float = 0.052f,
    spindleOuterRingColor: Color? = null,
    spindleHoleColor: Color = Color(0xFF0C0C0C),
    rimBorderColor: Color = Color.White.copy(alpha = 0.16f),
    rimBorderWidth: Dp = 1.dp,
    fallbackBgColor: Color = Color(0xFF1F1F1F),
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(fallbackBgColor),
        contentAlignment = Alignment.Center,
    ) {
        TrackArtwork(
            thumbnailUrl = thumbnailUrl.orEmpty(),
            contentDescription = contentDescription,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize(),
        )
        if (vinylOverlayAlpha > 0f) {
            Image(
                painter = painterResource(id = R.drawable.img_turntable_vinyl),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = vinylOverlayAlpha,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            if (grooveAlpha > 0f) {
                val step = (r / 22f).coerceAtLeast(3.dp.toPx())
                var gr = r * 0.22f
                var alt = false
                while (gr < r - 1.dp.toPx()) {
                    drawCircle(
                        color = if (alt) Color.Black.copy(alpha = grooveAlpha) else Color.White.copy(alpha = grooveAlpha * 0.42f),
                        radius = gr,
                        center = center,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                    gr += step
                    alt = !alt
                }
            }

            if (showSheen) {
                drawCircle(
                    brush = Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = 0.24f),
                        0.38f to Color.Transparent,
                        0.68f to Color.Black.copy(alpha = 0.08f),
                        1.0f to Color.White.copy(alpha = 0.12f),
                    ),
                    radius = r,
                    center = center,
                )
            }

            if (showInnerRing) {
                val innerR = r * 0.38f
                if (innerRingTint.alpha > 0f) {
                    drawCircle(color = innerRingTint, radius = innerR, center = center)
                }
                drawCircle(
                    color = innerRingStroke,
                    radius = innerR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            if (rimBorderWidth > 0.dp) {
                drawCircle(
                    color = rimBorderColor,
                    radius = r - rimBorderWidth.toPx() / 2f,
                    center = center,
                    style = Stroke(width = rimBorderWidth.toPx()),
                )
            }

            val holeR = (r * spindleFraction).coerceAtLeast(2.5.dp.toPx())
            if (spindleOuterRingColor != null) {
                drawCircle(color = spindleOuterRingColor, radius = holeR * 1.65f, center = center)
            }
            drawCircle(color = spindleHoleColor, radius = holeR, center = center)
        }
    }
}

