package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SpotiflyPalette
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * Minimal flat soft-white pocket radio player matching the user's exact reference design.
 * Clean molded speaker grille, recessed FM tuner scale (88.0 - 108.0 MHz), interactive red needle,
 * and flat minimalist rotary tuning dial to scrub playback position.
 */
@Composable
internal fun RetroRadioPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val bg = Color(0xFFF6F6F6)
    val ink = Color(0xFF141414)
    val muted = Color(0xFF868686)
    val accentRed = Color(0xFFCF3B36)
    val haptics = LocalHapticFeedback.current
    var overlay by remember { mutableStateOf(StyleModalOverlay.NONE) }

    val progressFraction = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
    var userDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progressFraction) }
    LaunchedEffect(progressFraction, userDragging) {
        if (!userDragging) dragFraction = progressFraction
    }
    val activeFraction = if (userDragging) dragFraction else progressFraction
    val freqMhz = 88f + activeFraction * 20f
    val freqDisplay = remember(freqMhz) { String.format("%.1f", (freqMhz * 10f).roundToInt() / 10f) }

    val targetKnobAngle = ((freqMhz - 96f) / 20f) * 260f
    val smoothKnobAngle by animateFloatAsState(
        targetValue = targetKnobAngle,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "radioKnobAngle",
    )

    val latestTotal by rememberUpdatedState(totalSecs)
    val latestOnSeek by rememberUpdatedState(params.onSeek)
    val latestDragFrac by rememberUpdatedState(dragFraction)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle top swipe-down handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .then(params.dragModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = params.onClose,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFD6D6D6)),
                )
            }

            Spacer(modifier = Modifier.weight(0.6f))

            // Minimalist flat soft-white molded speaker & recessed FM tuner unit
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .aspectRatio(1.42f)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = Color(0x18000000),
                        spotColor = Color(0x18000000),
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFECECEC), Color(0xFFE4E4E4)),
                        ),
                    )
                    .border(1.2.dp, Color(0xFFD4D4D4), RoundedCornerShape(24.dp))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { userDragging = true },
                            onDragEnd = {
                                userDragging = false
                                latestOnSeek((latestDragFrac * latestTotal).roundToInt().coerceIn(0, latestTotal))
                            },
                            onDragCancel = { userDragging = false },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val delta = dragAmount / (size.width * 0.78f)
                                dragFraction = (dragFraction + delta).coerceIn(0f, 1f)
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val yFrac = offset.y / size.height
                            if (yFrac in 0.62f..0.95f) {
                                val xStart = size.width * 0.08f
                                val xEnd = size.width * 0.92f
                                val targetFrac = ((offset.x - xStart) / (xEnd - xStart)).coerceIn(0f, 1f)
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dragFraction = targetFrac
                                latestOnSeek((targetFrac * latestTotal).roundToInt().coerceIn(0, latestTotal))
                            }
                        }
                    },
            ) {
                val tunerHeight = maxHeight * 0.27f
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Uniform clean recessed dot-matrix speaker grille
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    ) {
                        val cols = 26
                        val rows = 9
                        val stepX = size.width / cols
                        val stepY = size.height / rows
                        val holeRadius = (minOf(stepX, stepY) * 0.28f).coerceAtLeast(1.8f)

                        for (r in 0 until rows) {
                            val cy = stepY * (r + 0.5f)
                            for (c in 0 until cols) {
                                val cx = stepX * (c + 0.5f)
                                // Faint bottom light bevel
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.45f),
                                    radius = holeRadius,
                                    center = Offset(cx, cy + 0.6.dp.toPx()),
                                )
                                // Clean flat recessed dot
                                drawCircle(
                                    color = Color(0xFFB4B4B4),
                                    radius = holeRadius,
                                    center = Offset(cx, cy),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Recessed FM tuner window with numbers, tick marks, and crisp red needle
                    val dialLabels = listOf(88, 92, 96, 100, 104, 108)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(tunerHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFDADADA), Color(0xFFE7E7E7), Color(0xFFEBEBEB)),
                                ),
                            )
                            .border(1.dp, Color(0xFFCCCCCC), RoundedCornerShape(10.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(start = 18.dp, end = 18.dp, top = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            dialLabels.forEach { mhz ->
                                Text(
                                    text = mhz.toString(),
                                    fontFamily = SchibstedGroteskFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF707070),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                        ) {
                            val tickCount = 21
                            val span = size.width.coerceAtLeast(1f)
                            val bottomY = size.height - 6.dp.toPx()

                            for (i in 0 until tickCount) {
                                val tx = (i.toFloat() / (tickCount - 1)) * span
                                val th = if (i % 4 == 0) size.height * 0.30f else size.height * 0.18f
                                drawLine(
                                    color = Color(0xFF969696),
                                    start = Offset(tx, bottomY - th),
                                    end = Offset(tx, bottomY),
                                    strokeWidth = 1.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }

                            val needleX = activeFraction * span
                            val needleAlpha = if (state.isPlaying || userDragging) 1f else 0.65f
                            drawLine(
                                color = accentRed.copy(alpha = needleAlpha),
                                start = Offset(needleX, 1.dp.toPx()),
                                end = Offset(needleX, size.height - 1.dp.toPx()),
                                strokeWidth = 1.8.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = accentRed.copy(alpha = needleAlpha),
                                radius = 3.5.dp.toPx(),
                                center = Offset(needleX, size.height * 0.56f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Bold FM Frequency readout
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = freqDisplay,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    letterSpacing = (-1).sp,
                    lineHeight = 44.sp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MHz",
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    color = muted,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Live track title subtitle
            Text(
                text = track.title,
                fontFamily = SchibstedGroteskFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clickable { overlay = StyleModalOverlay.QUEUE },
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Minimalist flat white rotary dial knob flanked by << and >> skip buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .testTag("radio_prev_button")
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            params.onPrevious()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "Previous track",
                        tint = Color(0xFF7B7B7B),
                        modifier = Modifier.size(32.dp),
                    )
                }

                // Clean minimal soft-white dial housing + rotating flat-minimalist knob
                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEEEEEE))
                        .border(1.2.dp, Color(0xFFDADADA), CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { userDragging = true },
                                onDragEnd = {
                                    userDragging = false
                                    latestOnSeek((latestDragFrac * latestTotal).roundToInt().coerceIn(0, latestTotal))
                                },
                                onDragCancel = { userDragging = false },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = (dragAmount.x - dragAmount.y * 0.4f) / 360f
                                    dragFraction = (dragFraction + delta).coerceIn(0f, 1f)
                                },
                            )
                        }
                        .testTag("radio_tuning_knob"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = Color(0x20000000),
                                spotColor = Color(0x20000000),
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFF9F9F9), Color(0xFFE7E7E7)),
                                ),
                            )
                            .border(1.dp, Color(0xFFD4D4D4), CircleShape)
                            .graphicsLayer { rotationZ = smoothKnobAngle },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val notchW = 4.5.dp.toPx()
                            val notchH = 22.dp.toPx()
                            drawRoundRect(
                                color = Color(0xFFB5B5B5),
                                topLeft = Offset((size.width - notchW) / 2f, 14.dp.toPx()),
                                size = Size(notchW, notchH),
                                cornerRadius = CornerRadius(notchW / 2f, notchW / 2f),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .testTag("radio_next_button")
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            params.onNext()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Next track",
                        tint = Color(0xFF7B7B7B),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Clean outlined flat circular Play / Pause button
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF0F0F0))
                    .border(1.2.dp, Color(0xFFCFCFCF), CircleShape)
                    .testTag("radio_play_pause_button")
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        params.onTogglePlayPause()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color(0xFF767676),
                    modifier = Modifier.size(30.dp),
                )
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = accentRed,
                textColor = ink,
                buttonTextColor = Color.White,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            Spacer(modifier = Modifier.weight(0.6f))

            // Bottom minimalist volume slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
                    .padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeMute,
                    contentDescription = "Low volume",
                    tint = Color(0xFF8C8C8C),
                    modifier = Modifier.size(20.dp),
                )
                Slider(
                    value = state.volume.toFloat(),
                    onValueChange = { params.onVolumeChange(it.roundToInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color(0xFFD2D2D2),
                        inactiveTrackColor = Color(0xFFE3E3E3),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("radio_volume_slider"),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "High volume",
                    tint = Color(0xFF8C8C8C),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bg,
            contentColor = ink,
            accentColor = accentRed,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

/**
 * Clean minimal flat white iPod click wheel player matching the user's exact reference design.
 * Features a crisp rounded album cover, slim flat seek bar, and clean vector flat click wheel
 * supporting circular drag-to-scrub plus MENU / Prev / Next / Play-Pause.
 */
@Composable
internal fun IpodWheelPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val bg = Color(0xFFFAFAFA)
    val ink = Color(0xFF141414)
    val muted = Color(0xFF8E8E8E)
    val haptics = LocalHapticFeedback.current
    var overlay by remember { mutableStateOf(StyleModalOverlay.NONE) }

    val latestPos by rememberUpdatedState(state.positionSecs)
    val latestTotal by rememberUpdatedState(totalSecs)
    val latestOnSeek by rememberUpdatedState(params.onSeek)
    var lastWheelAngle by remember { mutableFloatStateOf(Float.NaN) }
    var scrubAccumulator by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle top swipe-down handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .then(params.dragModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = params.onClose,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFDFDFDF)),
                )
            }

            Spacer(modifier = Modifier.weight(0.35f))

            // Clean rounded-square album artwork (shows user's cover cleanly without heavy bezel)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 336.dp)
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color(0x16000000),
                        spotColor = Color(0x16000000),
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFDCDCDC)),
            ) {
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Title + artist + circular soft-grey more (...) button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 336.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ipod_more_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { overlay = StyleModalOverlay.QUEUE },
                        ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFECECEC)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Queue and lyrics",
                            tint = Color(0xFF828282),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Slim flat seek bar + elapsed / remaining labels
            val progress = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 336.dp),
            ) {
                StyledProgressBar(
                    valueFraction = progress,
                    trackColor = Color(0xFFE5E5E5),
                    activeColor = Color(0xFF9C9C9C),
                    thumbColor = Color.White,
                    trackHeight = 4.dp,
                    thumbDiameter = 14.dp,
                    onFractionChange = { params.onSeek((it * totalSecs).roundToInt()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ipod_seek_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 13.sp,
                        color = muted,
                    )
                    Text(
                        text = "\u2212${SpotiflyPalette.formatDuration((totalSecs - state.positionSecs).coerceAtLeast(0))}",
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 13.sp,
                        color = muted,
                    )
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = ink,
                textColor = ink,
                buttonTextColor = Color.White,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            Spacer(modifier = Modifier.weight(0.55f))

            // Clean flat minimalist vector Click Wheel (matches reference image exactly)
            Box(
                modifier = Modifier
                    .size(246.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEBEBEB))
                    .border(1.dp, Color(0xFFD2D2D2), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                lastWheelAngle = atan2(start.y - cy, start.x - cx)
                                scrubAccumulator = 0f
                            },
                            onDragEnd = { lastWheelAngle = Float.NaN },
                            onDragCancel = { lastWheelAngle = Float.NaN },
                            onDrag = { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val a = atan2(change.position.y - cy, change.position.x - cx)
                                if (!lastWheelAngle.isNaN()) {
                                    var d = a - lastWheelAngle
                                    if (d > PI) d -= (2.0 * PI).toFloat()
                                    if (d < -PI) d += (2.0 * PI).toFloat()
                                    scrubAccumulator += d * 18f
                                    if (kotlin.math.abs(scrubAccumulator) >= 1f) {
                                        val step = scrubAccumulator.toInt()
                                        scrubAccumulator -= step
                                        val nextPos = (latestPos + step).coerceIn(0, latestTotal)
                                        latestOnSeek(nextPos)
                                    }
                                }
                                lastWheelAngle = a
                            },
                        )
                    }
                    .testTag("ipod_click_wheel"),
                contentAlignment = Alignment.Center,
            ) {
                // Top: MENU
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                        .size(width = 84.dp, height = 48.dp)
                        .testTag("ipod_menu_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                overlay = StyleModalOverlay.QUEUE
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "MENU",
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = muted,
                        letterSpacing = 0.6.sp,
                    )
                }

                // Left: Previous
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .size(56.dp)
                        .testTag("ipod_prev_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                params.onPrevious()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = muted,
                        modifier = Modifier.size(28.dp),
                    )
                }

                // Right: Next
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .size(56.dp)
                        .testTag("ipod_next_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                params.onNext()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = muted,
                        modifier = Modifier.size(28.dp),
                    )
                }

                // Bottom: Play / Pause glyph matching flat classic iPod
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .size(width = 72.dp, height = 48.dp)
                        .testTag("ipod_play_pause_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                params.onTogglePlayPause()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(width = 32.dp, height = 16.dp)) {
                        val tri = Path().apply {
                            moveTo(0f, 1.dp.toPx())
                            lineTo(0f, size.height - 1.dp.toPx())
                            lineTo(size.width * 0.42f, size.height / 2f)
                            close()
                        }
                        drawPath(tri, color = muted)
                        val barW = 3.5.dp.toPx()
                        val barH = size.height - 2.dp.toPx()
                        drawRoundRect(
                            color = muted,
                            topLeft = Offset(size.width * 0.56f, 1.dp.toPx()),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(1.2.dp.toPx()),
                        )
                        drawRoundRect(
                            color = muted,
                            topLeft = Offset(size.width * 0.78f, 1.dp.toPx()),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(1.2.dp.toPx()),
                        )
                    }
                }

                // Center flat select button (thin subtle ring matching reference image)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF3F3F3))
                        .border(1.dp, Color(0xFFC8C8C8), CircleShape)
                        .testTag("ipod_select_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                params.onTogglePlayPause()
                            },
                        ),
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bg,
            contentColor = ink,
            accentColor = ink,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}
