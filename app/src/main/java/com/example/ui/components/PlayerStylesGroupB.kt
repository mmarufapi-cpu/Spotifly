package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.ui.theme.CormorantGaramondFontFamily
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// PS4 (v5): Dark botanical leaf canvas + serif uppercase title + glowing black play circle + Vibration & Volume sliders
@Composable
internal fun BotanicalPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val swipeOffsetX = remember { Animatable(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }
    val latestOnNext by rememberUpdatedState(params.onNext)
    val latestOnPrevious by rememberUpdatedState(params.onPrevious)
    val context = LocalContext.current
    val songColors = rememberSongDynamicColors(
        context = context,
        thumbnailUrl = track.thumbnailUrl,
        fallbackTint = track.tint,
    )
    val glowColor by animateColorAsState(
        targetValue = songColors.glowAccent,
        animationSpec = tween(durationMillis = 500),
        label = "botanical_glow_color",
    )
    val glowOuterColor by animateColorAsState(
        targetValue = songColors.glassCard,
        animationSpec = tween(durationMillis = 500),
        label = "botanical_glow_outer",
    )
    val scrimBaseColor by animateColorAsState(
        targetValue = songColors.baseDark,
        animationSpec = tween(durationMillis = 500),
        label = "botanical_scrim_color",
    )
    val accentContentColor = if (glowColor.luminance() > 0.45f) Color.Black else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scrimBaseColor)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        // Live song cover photo filling the background behind the song-colored glow player
        TrackArtwork(
            thumbnailUrl = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle dark atmospheric & radial vignette scrim tinted by the current song cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
                        0.38f to scrimBaseColor.copy(alpha = 0.36f),
                        0.72f to scrimBaseColor.copy(alpha = 0.48f),
                        1.0f to Color.Black.copy(alpha = 0.78f),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Black.copy(alpha = 0.14f),
                        1.0f to Color.Black.copy(alpha = 0.55f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .then(
                    if (overlay == StyleModalOverlay.NONE) {
                        Modifier.pointerInput(track.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val dx = swipeOffsetX.value
                                    if (dx <= -swipeThresholdPx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnNext()
                                    } else if (dx >= swipeThresholdPx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnPrevious()
                                    }
                                    scope.launch {
                                        swipeOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.8f))
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        val next = (swipeOffsetX.value + dragAmount).coerceIn(-220f, 220f)
                                        swipeOffsetX.snapTo(next)
                                    }
                                },
                            )
                        }
                    } else Modifier
                ),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Close & Heart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("player_like_button")
                        .clickable(onClick = params.onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) glowColor else Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Serif uppercase title & remaining timer (slides gently with horizontal swipe)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    translationX = swipeOffsetX.value * 0.25f
                },
            ) {
                Text(
                    text = track.title.uppercase(),
                    fontFamily = CormorantGaramondFontFamily,
                    fontSize = 46.sp,
                    lineHeight = 50.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formatMinusRemaining(state.positionSecs, totalSecs),
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = glowColor,
                textColor = Color.White,
                buttonTextColor = accentContentColor,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Center giant glowing dark circle Play/Pause button (slides gently with swipe)
            Box(
                modifier = Modifier
                    .size(248.dp)
                    .graphicsLayer {
                        translationX = swipeOffsetX.value * 0.35f
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.45f to glowColor.copy(alpha = 0.88f),
                            0.72f to glowOuterColor.copy(alpha = 0.42f),
                            1.0f to Color.Transparent,
                        ),
                        radius = size.minDimension / 2f,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF101010))
                        .testTag("player_play_pause_button")
                        .clickable {
                            params.onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(54.dp))
                }
            }

            // Bottom dual sliders: DURATION & VOLUME
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "DURATION",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.9.sp,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Text(
                            text = SpotiflyPalette.formatDuration(state.positionSecs),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.68f),
                        )
                    }
                    StyledProgressBar(
                        valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                        trackColor = Color.White.copy(alpha = 0.32f),
                        activeColor = Color.White,
                        thumbColor = null,
                        trackHeight = 5.dp,
                        onFractionChange = { frac ->
                            params.onSeek((frac * totalSecs).toInt())
                        },
                        modifier = Modifier.fillMaxWidth().testTag("botanical_duration_slider"),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "VOLUME",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    StyledProgressBar(
                        valueFraction = state.volume / 100f,
                        trackColor = Color.White.copy(alpha = 0.32f),
                        activeColor = Color.White,
                        thumbColor = null,
                        trackHeight = 5.dp,
                        onFractionChange = { params.onVolumeChange((it * 100).toInt()) },
                        modifier = Modifier.fillMaxWidth().testTag("player_volume_slider"),
                    )
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFF0E2415),
            contentColor = Color.White,
            accentColor = Color(0xFF78EB5F),
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

// PS5 (v6): Clean #F7F8FA light player with upper semicircular volume arc, vertical waveform, Prev/Next pills & Swipe up for lyric
@Composable
internal fun LightArcPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val bars = remember(track.id) { generateWaveformBars(34, 4f) }

    val bgLight = Color(0xFFF7F8FA)
    val inkDark = Color(0xFF0F1220)
    val muted = Color(0xFF9A9DAA)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgLight)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Box(modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = inkDark,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "Now playing",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = inkDark,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // Song title & subtitle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${track.artist} - ${track.title}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkDark,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.album,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Upper semicircular interactive volume arc + circular shadowed cover
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { params.onSeek(0) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Restart song",
                            tint = inkDark,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("player_repeat_button")
                            .clickable(onClick = params.onToggleRepeat),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            tint = inkDark.copy(alpha = if (state.repeat) 1f else 0.45f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Circular artwork centered below arc apex
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .padding(top = 26.dp)
                        .size(214.dp)
                        .shadow(24.dp, CircleShape, ambientColor = Color(0x28141E3C), spotColor = Color(0x28141E3C))
                        .clip(CircleShape),
                )

                // Interactive semicircular volume arc
                Canvas(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .size(286.dp)
                        .testTag("player_volume_slider")
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val ang = atan2((cy - offset.y).toDouble(), (offset.x - cx).toDouble())
                                val frac = (1.0 - ang / PI).coerceIn(0.0, 1.0)
                                params.onVolumeChange((frac * 100.0).toInt())
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val ang = atan2((cy - change.position.y).toDouble(), (change.position.x - cx).toDouble())
                                val frac = (1.0 - ang / PI).coerceIn(0.0, 1.0)
                                params.onVolumeChange((frac * 100.0).toInt())
                            }
                        },
                ) {
                    val r = size.minDimension / 2f - 14.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f + 16.dp.toPx()
                    val volFrac = (state.volume / 100f).coerceIn(0f, 1f)

                    drawArc(
                        color = Color(0xFFD6D8E0),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Butt),
                    )
                    drawArc(
                        color = inkDark,
                        startAngle = 180f,
                        sweepAngle = 180f * volFrac,
                        useCenter = false,
                        topLeft = Offset(cx - r, cy - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Butt),
                    )

                    val theta = PI - PI * volFrac
                    val kx = cx + (r * cos(theta)).toFloat()
                    val ky = cy - (r * sin(theta)).toFloat()
                    drawCircle(Color.White, radius = 11.dp.toPx(), center = Offset(kx, ky))
                    drawCircle(inkDark, radius = 11.dp.toPx(), center = Offset(kx, ky), style = Stroke(2.dp.toPx()))
                    drawCircle(inkDark, radius = 4.dp.toPx(), center = Offset(kx, ky))
                }

                // Mute & max volume icons under arc ends
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        tint = Color(0xFF8A8D9A),
                        modifier = Modifier.size(18.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color(0xFF8A8D9A),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = inkDark,
                textColor = inkDark,
                buttonTextColor = Color.White,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Waveform row with timestamps flanking
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = SpotiflyPalette.formatDuration(state.positionSecs),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkDark,
                )
                WaveformSeekBar(
                    bars = bars,
                    positionSecs = state.positionSecs,
                    totalSecs = totalSecs,
                    activeColor = inkDark,
                    inactiveColor = muted,
                    barWidth = 3.dp,
                    onSeek = params.onSeek,
                    modifier = Modifier.weight(1f).height(52.dp).testTag("player_seek_slider"),
                )
                Text(
                    text = SpotiflyPalette.formatDuration(totalSecs),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkDark,
                )
            }

            // Prev pill / Gradient Circle Play / Next pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(Color.White)
                        .border(1.5.dp, Color(0xFFD9DBE3), RoundedCornerShape(27.dp))
                        .testTag("player_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Prev", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = inkDark)
                }
                Spacer(modifier = Modifier.size(16.dp))
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .shadow(10.dp, CircleShape, ambientColor = Color(0x30141932), spotColor = Color(0x30141932))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF3A3F54), Color(0xFF1B1E2C))))
                        .testTag("player_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(30.dp))
                }
                Spacer(modifier = Modifier.size(16.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(Color(0xFFDFE1EC))
                        .testTag("player_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Next", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = inkDark)
                }
            }

            // Bottom "Swipe up for lyric" button
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("light_arc_lyrics_button")
                    .clickable {
                        params.onLoadLyrics()
                        overlay = StyleModalOverlay.LYRICS
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    tint = Color(0xFF8A8D9A),
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Swipe up for lyric",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF8A8D9A),
                )
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bgLight,
            contentColor = inkDark,
            accentColor = Color(0xFF3A3F54),
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

// PS6 (v7): Dark blurred atmospheric backdrop + circular cover + 3-line lyric preview + lime #C8E64A controls
@Composable
internal fun LimeBlurPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    LaunchedEffect(track.id) { params.onLoadLyrics() }

    val lines = remember(state.currentLyrics) { extractLyricsLines(state.currentLyrics) }
    val activeIdx = currentLyricIndex(lines, state.positionSecs, totalSecs)
    val bgDark = Color(0xFF0C0C12)
    val lime = Color(0xFFC8E64A)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgDark)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        // Blurred top artwork backdrop
        TrackArtwork(
            thumbnailUrl = track.thumbnailUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(42.dp) else Modifier),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to bgDark.copy(alpha = 0.25f),
                        0.36f to bgDark.copy(alpha = 0.62f),
                        0.56f to bgDark,
                        1.0f to bgDark,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "Now Playing",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.20f))
                        .testTag("player_like_button")
                        .clickable(onClick = params.onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) lime else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Centered circular album art
            TrackArtwork(
                thumbnailUrl = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .size(258.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF282022)),
            )

            // Title & artist
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = track.title,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    fontSize = 16.sp,
                    color = Color.White.copy(alpha = 0.50f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 3-line centered lyric preview (tap for full lyrics)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("lime_lyrics_preview")
                    .clickable {
                        if (lines.isEmpty()) {
                            params.onLoadLyrics()
                        } else {
                            overlay = StyleModalOverlay.LYRICS
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (lines.isEmpty()) {
                    if (state.isLoadingLyrics) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = lime,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Loading lyrics...",
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.58f),
                        )
                    } else {
                        Text(
                            text = "Lyrics not available · Tap to retry",
                            fontSize = 15.sp,
                            color = Color.White.copy(alpha = 0.58f),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    for (d in -1..1) {
                        val txt = lines.getOrNull(activeIdx + d).orEmpty()
                        Text(
                            text = txt,
                            fontSize = 18.sp,
                            fontWeight = if (d == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = Color.White.copy(alpha = if (d == 0) 1f else 0.34f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = lime,
                textColor = Color.White,
                buttonTextColor = Color(0xFF12140A),
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Scrubber + timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color.White.copy(alpha = 0.16f),
                    activeColor = lime,
                    thumbColor = lime,
                    trackHeight = 4.dp,
                    thumbDiameter = 22.dp,
                    onFractionChange = { params.onSeek((it * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                    Text(
                        text = formatMinusRemaining(state.positionSecs, totalSecs),
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
            }

            // Bottom transport controls
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("player_shuffle_button")
                        .clickable(onClick = params.onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffle) lime else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(25.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1B1B26))
                        .testTag("player_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(false, Color.White, Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(lime)
                        .testTag("player_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(state.isPlaying, Color(0xFF12140A), Modifier.size(32.dp))
                }
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1B1B26))
                        .testTag("player_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(true, Color.White, Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("lime_queue_button")
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = Color.White,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bgDark,
            contentColor = Color.White,
            accentColor = lime,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
            onRetryLyrics = params.onLoadLyrics,
        )
    }
}
