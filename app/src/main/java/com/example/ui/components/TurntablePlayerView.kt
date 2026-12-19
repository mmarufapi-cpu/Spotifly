package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlin.math.roundToInt

// Photorealistic 3D Vinyl Turntable Player using custom rendered 3D vinyl disc + transparent 3D chrome S-tonearm + cast shadow
@Composable
internal fun TurntablePlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    val bg = Color(0xFFFAF8F4)
    val ink = Color(0xFF1A1A1A)
    val muted = Color(0xFF6B6A66)

    // Smooth 60fps continuous rotation frozen cleanly at its exact angle when paused
    val discAngle = remember { Animatable(0f) }
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (state.isPlaying) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            discAngle.snapTo((discAngle.value + dtSec * 30f) % 360f)
        }
    }

    // Tonearm sits on the 5:30 vinyl groove when playing, tracks inward with progress, and parks neatly outside the rim when paused
    val progress = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
    val targetArmAngle = if (state.isPlaying) {
        -11f + progress * 10f
    } else {
        -19f
    }
    val armAngle by animateFloatAsState(
        targetValue = targetArmAngle,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "tonearm3DAngle",
    )
    val armLift by animateFloatAsState(
        targetValue = if (state.isPlaying) 0f else 1f,
        animationSpec = tween(durationMillis = 360, easing = LinearEasing),
        label = "tonearm3DLift",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFFFCFAF6),
                    0.5f to bg,
                    1.0f to Color(0xFFF5F2EC),
                ),
            )
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Clean minimal header matching reference
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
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
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = ink.copy(alpha = 0.55f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = "Now Playing",
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            overlay = StyleModalOverlay.LYRICS
                            params.onLoadLyrics()
                        },
                )
            }

            // Photorealistic 3D Turntable Stage
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = params.onTogglePlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val stageW = maxWidth
                val stageH = maxHeight
                val discSize = minOf(stageW * 0.86f, stageH * 0.76f)
                val discOffsetX = 0.dp
                val discOffsetY = discSize * 0.06f

                // Pixel-verified v2 arm sizing & pivot matched 1:1 against the reference (620x980 ratio)
                val armHeight = discSize * 1.07f
                val armWidth = armHeight * (620f / 980f)
                val armPivotX = 524.5f / 620f
                val armPivotY = 124.0f / 980f

                // Shadow image includes 36px border on every side (692x1052)
                val shadowHeight = armHeight * (1052f / 980f)
                val shadowWidth = shadowHeight * (692f / 1052f)
                val shadowPivotX = (524.5f + 36f) / 692f
                val shadowPivotY = (124.0f + 36f) / 1052f

                // Exact gimbal pivot locked relative to vinyl disc center (+0.431D, -0.484D)
                val targetPivotX = discOffsetX + discSize * 0.431f
                val targetPivotY = discOffsetY - discSize * 0.484f
                // Offset relative to BoxWithConstraints Alignment.Center
                val armOffsetX = targetPivotX - armWidth * (armPivotX - 0.5f)
                val armOffsetY = targetPivotY - armHeight * (armPivotY - 0.5f)
                val shadowOffsetX = targetPivotX - shadowWidth * (shadowPivotX - 0.5f)
                val shadowOffsetY = targetPivotY - shadowHeight * (shadowPivotY - 0.5f)

                // Soft studio ambient shadow beneath the spinning vinyl platter
                Canvas(
                    modifier = Modifier
                        .size(discSize * 1.12f)
                        .offset(x = discOffsetX + 4.dp, y = discOffsetY + 12.dp),
                ) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color.Black.copy(alpha = 0.24f),
                            0.74f to Color.Black.copy(alpha = 0.14f),
                            0.90f to Color.Black.copy(alpha = 0.05f),
                            1.0f to Color.Transparent,
                        ),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                }

                // Rotating photorealistic 3D vinyl record + live song cover center label
                Box(
                    modifier = Modifier
                        .size(discSize)
                        .offset(x = discOffsetX, y = discOffsetY)
                        .graphicsLayer { rotationZ = discAngle.value },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_turntable_vinyl),
                        contentDescription = track.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Real playing song cover art mounted inside the vinyl center label
                    Box(
                        modifier = Modifier
                            .fillMaxSize(0.358f)
                            .clip(CircleShape)
                            .background(Color(0xFF141414)),
                        contentAlignment = Alignment.Center,
                    ) {
                        TrackArtwork(
                            thumbnailUrl = track.thumbnailUrl,
                            contentDescription = track.title,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Subtle inner label rim shadow blending cover seamlessly into the pressed black vinyl
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.35f),
                                radius = size.minDimension / 2f - 1f,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    // Crisp white spindle ring & center pin hole
                    Canvas(modifier = Modifier.fillMaxSize(0.068f)) {
                        val r = size.minDimension / 2f
                        drawCircle(color = Color(0xFFF3F1EC), radius = r)
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.22f),
                            radius = r,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                        drawCircle(color = Color(0xFF161617), radius = r * 0.56f)
                    }
                }

                // Soft cast shadow beneath the 3D chrome tonearm
                Image(
                    painter = painterResource(id = R.drawable.img_turntable_tonearm_shadow),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(width = shadowWidth, height = shadowHeight)
                        .offset {
                            val sx = (shadowOffsetX + 3.dp + 2.dp * armLift).roundToPx()
                            val sy = (shadowOffsetY + 7.dp + 4.dp * armLift).roundToPx()
                            IntOffset(sx, sy)
                        }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(shadowPivotX, shadowPivotY)
                            rotationZ = armAngle
                            alpha = 0.75f - armLift * 0.18f
                        },
                )

                // Photorealistic 3D chrome S-curved tonearm + white ceramic headshell + white gimbal base
                Image(
                    painter = painterResource(id = R.drawable.img_turntable_tonearm),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(width = armWidth, height = armHeight)
                        .offset {
                            IntOffset(armOffsetX.roundToPx(), armOffsetY.roundToPx())
                        }
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(armPivotX, armPivotY)
                            rotationZ = armAngle
                        },
                )

                // Anchor status banner at bottom of stage so loading text does not jerk title/artist spacing
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp),
                ) {
                    PlaybackStatusBanner(
                        state = state,
                        accentColor = ink,
                        textColor = ink,
                        buttonTextColor = Color.White,
                        onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                        onRetryPlayback = params.onRetryPlayback,
                    )
                }
            }

            // Artist above Title (matching reference layout)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track.artist,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 15.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.title,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = ink,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Clean thin progress bar & timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                StyledProgressBar(
                    valueFraction = progress,
                    trackColor = Color(0xFFDAD7D0),
                    activeColor = Color(0xFF75736D),
                    thumbColor = Color(0xFF6B6A66),
                    trackHeight = 4.dp,
                    thumbDiameter = 12.dp,
                    onFractionChange = { frac -> params.onSeek((frac * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("turntable_seek_bar"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().offset(y = (-8).dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val timeStyle = TextStyle(
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 13.sp,
                        color = muted,
                        fontFeatureSettings = "tnum",
                    )
                    Text(SpotiflyPalette.formatDuration(state.positionSecs), style = timeStyle)
                    Text(formatMinusRemaining(state.positionSecs, totalSecs), style = timeStyle)
                }
            }

            // Transport row: Double-skip Prev | Soft grey circle Play/Pause | Double-skip Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .testTag("turntable_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(isNext = false, color = ink, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                        .clip(CircleShape)
                        .background(Color(0xFFECEAE4))
                        .testTag("turntable_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(isPlaying = state.isPlaying, color = ink, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .testTag("turntable_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(isNext = true, color = ink, modifier = Modifier.size(34.dp))
                }
            }

            // Bottom volume slider row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                    contentDescription = null,
                    tint = Color(0xFF7D7B75),
                    modifier = Modifier.size(18.dp),
                )
                StyledProgressBar(
                    valueFraction = state.volume / 100f,
                    trackColor = Color(0xFFDAD7D0),
                    activeColor = Color(0xFF75736D),
                    thumbColor = Color(0xFF6B6A66),
                    trackHeight = 4.dp,
                    thumbDiameter = 12.dp,
                    onFractionChange = { frac -> params.onVolumeChange((frac * 100f).toInt()) },
                    modifier = Modifier.weight(1f).testTag("turntable_volume_slider"),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = Color(0xFF7D7B75),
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
            accentColor = ink,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}
