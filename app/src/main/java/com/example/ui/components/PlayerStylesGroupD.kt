package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private fun grayscaleColorFilter(brightnessBoost: Float = 0f): ColorFilter {
    val cm = ColorMatrix().apply { setToSaturation(0f) }
    if (brightnessBoost != 0f) {
        val m = cm.values
        m[4] += brightnessBoost
        m[9] += brightnessBoost
        m[14] += brightnessBoost
    }
    return ColorFilter.colorMatrix(cm)
}

private fun scallopPoint(
    angleRad: Double,
    cx: Float,
    cy: Float,
    baseRadius: Float,
): Offset {
    val r = baseRadius * (1.0 + 0.045 * cos(7.0 * (angleRad + PI / 2.0))).toFloat()
    return Offset(cx + r * cos(angleRad).toFloat(), cy + r * sin(angleRad).toFloat())
}

// N1 (v1): Warm cream paper (#F1EDE4) tilted stacked cards + spinning vinyl + comic rays + bottom volume pill
@Composable
internal fun PaperVinylPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    val bg = Color(0xFFF1EDE4)
    val ink = Color(0xFF1B1B1B)
    val muted = Color(0xFF75736D)

    val activeSpin = if (state.isPlaying) {
        val spinTransition = rememberInfiniteTransition(label = "paperVinylSpin")
        val spinDeg by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "paperVinylAngle",
        )
        spinDeg
    } else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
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
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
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
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = ink,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("paper_vinyl_lyrics_button")
                        .clickable {
                            overlay = StyleModalOverlay.LYRICS
                            params.onLoadLyrics()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = ink,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Stacked tilted paper cards with spinning vinyl disc + 3 comic rays
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(304.dp)
                        .trackSwipeToSkip(
                            enabled = overlay == StyleModalOverlay.NONE,
                            trackCount = state.tracks.size,
                            onPrevious = params.onPrevious,
                            onNext = params.onNext,
                            maxVisualShift = 60.dp,
                            tiltDegrees = 5f,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // 3 bold tapered trapezoid burst rays fanning out from the top-right corner of the card
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-2).dp, y = (-4).dp)
                            .size(66.dp),
                    ) {
                        val sx = size.width / 66f
                        val sy = size.height / 66f
                        val pivot = Offset(4f * sx, 62f * sy)

                        fun drawBurstRay(angleDeg: Float, innerDist: Float, outerDist: Float, innerHalfW: Float, outerHalfW: Float) {
                            val rad = Math.toRadians(angleDeg.toDouble())
                            val dx = cos(rad).toFloat()
                            val dy = sin(rad).toFloat()
                            val nx = -dy
                            val ny = dx
                            val p1 = Offset(pivot.x + dx * innerDist * sx + nx * innerHalfW * sx, pivot.y + dy * innerDist * sy + ny * innerHalfW * sy)
                            val p2 = Offset(pivot.x + dx * innerDist * sx - nx * innerHalfW * sx, pivot.y + dy * innerDist * sy - ny * innerHalfW * sy)
                            val p3 = Offset(pivot.x + dx * outerDist * sx - nx * outerHalfW * sx, pivot.y + dy * outerDist * sy - ny * outerHalfW * sy)
                            val p4 = Offset(pivot.x + dx * outerDist * sx + nx * outerHalfW * sx, pivot.y + dy * outerDist * sy + ny * outerHalfW * sy)
                            val path = Path().apply {
                                moveTo(p1.x, p1.y)
                                lineTo(p2.x, p2.y)
                                lineTo(p3.x, p3.y)
                                lineTo(p4.x, p4.y)
                                close()
                            }
                            drawPath(path = path, color = ink)
                        }

                        // Exact 3 rays fanning steeply up, diagonally up-right, and nearly horizontal right
                        drawBurstRay(angleDeg = -76f, innerDist = 26f, outerDist = 54f, innerHalfW = 2.6f, outerHalfW = 5.4f)
                        drawBurstRay(angleDeg = -46f, innerDist = 28f, outerDist = 60f, innerHalfW = 2.8f, outerHalfW = 5.8f)
                        drawBurstRay(angleDeg = -17f, innerDist = 26f, outerDist = 54f, innerHalfW = 2.6f, outerHalfW = 5.4f)
                    }

                    // Back rotated grey card
                    Box(
                        modifier = Modifier
                            .size(240.dp)
                            .offset(x = 8.dp, y = 8.dp)
                            .rotate(9f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFAAA9A4)),
                    )

                    // Front rotated cream paper card with spinning vinyl disc & live song cover art
                    Box(
                        modifier = Modifier
                            .size(244.dp)
                            .rotate(-9f)
                            .shadow(10.dp, RoundedCornerShape(26.dp))
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xFFF4F1EA)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FullCoverVinylDisc(
                            thumbnailUrl = track.thumbnailUrl,
                            contentDescription = track.title,
                            vinylOverlayAlpha = 0.26f,
                            grooveAlpha = 0.10f,
                            showSheen = true,
                            showInnerRing = true,
                            innerRingTint = Color.Transparent,
                            innerRingStroke = Color(0xFFF4F1EA).copy(alpha = 0.55f),
                            spindleFraction = 0.068f,
                            spindleOuterRingColor = Color(0xFFF4F1EA),
                            spindleHoleColor = Color(0xFF1C1C1C),
                            rimBorderColor = Color.Black.copy(alpha = 0.18f),
                            fallbackBgColor = Color(0xFFF4F1EA),
                            modifier = Modifier
                                .fillMaxSize(0.76f)
                                .graphicsLayer { rotationZ = activeSpin },
                        )
                    }
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = ink,
                textColor = ink,
                buttonTextColor = bg,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Controls column
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = track.title,
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = track.artist,
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 20.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_like_button")
                            .clickable(onClick = params.onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isLiked) {
                                stringResource(R.string.player_remove_fav)
                            } else {
                                stringResource(R.string.player_add_fav)
                            },
                            tint = ink,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color(0xFFCFCBC1),
                    activeColor = ink,
                    thumbColor = ink,
                    trackHeight = 3.dp,
                    thumbDiameter = 16.dp,
                    onFractionChange = { frac -> params.onSeek((frac * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("paper_vinyl_seek_bar"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val timeStyle = TextStyle(
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 14.sp,
                        color = muted,
                        fontFeatureSettings = "tnum",
                    )
                    Text(SpotiflyPalette.formatDuration(state.positionSecs), style = timeStyle)
                    Text(SpotiflyPalette.formatDuration(totalSecs), style = timeStyle)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_shuffle_button")
                            .clickable(onClick = params.onToggleShuffle),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = ink.copy(alpha = if (state.shuffle) 1f else 0.62f),
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_prev_button")
                            .clickable(onClick = params.onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphBarSkip(isNext = false, color = ink, modifier = Modifier.size(32.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF252525))
                            .testTag("paper_vinyl_play_pause_button")
                            .clickable(onClick = params.onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphPlayPause(isPlaying = state.isPlaying, color = bg, modifier = Modifier.size(30.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_next_button")
                            .clickable(onClick = params.onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphBarSkip(isNext = true, color = ink, modifier = Modifier.size(32.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_repeat_button")
                            .clickable(onClick = params.onToggleRepeat),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = stringResource(R.string.player_repeat),
                            tint = ink.copy(alpha = if (state.repeat) 1f else 0.62f),
                            modifier = Modifier.size(25.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Bottom volume + queue pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(29.dp))
                        .background(Color(0xFFE8E3D8))
                        .padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(22.dp),
                    )
                    StyledProgressBar(
                        valueFraction = state.volume / 100f,
                        trackColor = Color(0xFFC8C4BA),
                        activeColor = ink,
                        thumbColor = ink,
                        trackHeight = 3.dp,
                        thumbDiameter = 17.dp,
                        onFractionChange = { frac -> params.onVolumeChange((frac * 100f).toInt()) },
                        modifier = Modifier.weight(1f).testTag("paper_vinyl_volume_slider"),
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("paper_vinyl_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = ink,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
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

// N2 (v2): Cream Bento card layout (#FAF9F6 / #F0EFEB) with grayscale artwork, side Like/Repeat tiles, and Up Next card
@Composable
internal fun BentoCreamPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    val nextTrack = remember(state.tracks, state.currentTrackIndex) {
        if (state.tracks.isEmpty()) track
        else state.tracks[(state.currentTrackIndex + 1).mod(state.tracks.size)]
    }
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val grayFilter = remember { grayscaleColorFilter(brightnessBoost = 12f) }

    val bg = Color(0xFFFAF9F6)
    val card = Color(0xFFF0EFEB)
    val ink = Color(0xFF1E1E1E)
    val muted = Color(0xFF7A7A75)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            // Top pill buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(card)
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(card)
                        .testTag("bento_lyrics_button")
                        .clickable {
                            overlay = StyleModalOverlay.LYRICS
                            params.onLoadLyrics()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Hero bento row: grayscale artwork + Like & Repeat side tiles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    colorFilter = grayFilter,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .trackSwipeToSkip(
                            enabled = overlay == StyleModalOverlay.NONE,
                            trackCount = state.tracks.size,
                            onPrevious = params.onPrevious,
                            onNext = params.onNext,
                            maxVisualShift = 44.dp,
                            tiltDegrees = 3f,
                        )
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0xFFD9D7D2)),
                )

                Column(
                    modifier = Modifier
                        .width(92.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.37f)
                            .clip(RoundedCornerShape(30.dp))
                            .background(if (isLiked) ink else card)
                            .testTag("bento_like_button")
                            .clickable(onClick = params.onToggleLike),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isLiked) {
                                stringResource(R.string.player_remove_fav)
                            } else {
                                stringResource(R.string.player_add_fav)
                            },
                            tint = if (isLiked) bg else ink,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isLiked) "Liked" else "Like",
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isLiked) bg.copy(alpha = 0.85f) else Color(0xFF6F6F6A),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(30.dp))
                            .background(if (state.repeat) ink else card)
                            .testTag("bento_repeat_button")
                            .clickable(onClick = params.onToggleRepeat),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = stringResource(R.string.player_repeat),
                            tint = if (state.repeat) bg else ink,
                            modifier = Modifier.size(25.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Repeat",
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (state.repeat) bg.copy(alpha = 0.85f) else Color(0xFF6F6F6A),
                        )
                    }
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = ink,
                textColor = ink,
                buttonTextColor = bg,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Title & artist bento card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(card)
                    .clickable {
                        overlay = StyleModalOverlay.LYRICS
                        params.onLoadLyrics()
                    }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 18.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = stringResource(R.string.player_lyrics),
                    tint = ink,
                    modifier = Modifier.size(28.dp),
                )
            }

            // Seek bar pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(card)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val timeStyle = TextStyle(
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 13.sp,
                    color = Color(0xFF6F6F6A),
                    fontFeatureSettings = "tnum",
                )
                Text(SpotiflyPalette.formatDuration(state.positionSecs), style = timeStyle)
                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color(0xFFDADAD5),
                    activeColor = ink,
                    thumbColor = ink,
                    trackHeight = 3.dp,
                    thumbDiameter = 15.dp,
                    onFractionChange = { frac -> params.onSeek((frac * totalSecs).toInt()) },
                    modifier = Modifier.weight(1f).testTag("bento_seek_bar"),
                )
                Text(SpotiflyPalette.formatDuration(totalSecs), style = timeStyle)
            }

            // Transport pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(card)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("bento_shuffle_button")
                        .clickable(onClick = params.onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = ink.copy(alpha = if (state.shuffle) 1f else 0.58f),
                        modifier = Modifier.size(25.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("bento_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(isNext = false, color = ink, modifier = Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF232323))
                        .testTag("bento_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(isPlaying = state.isPlaying, color = bg, modifier = Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("bento_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(isNext = true, color = ink, modifier = Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("bento_queue_button")
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = ink,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }

            // Up Next bento card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(card)
                    .testTag("bento_up_next_card")
                    .clickable(onClick = params.onNext)
                    .padding(start = 12.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TrackArtwork(
                    thumbnailUrl = nextTrack.thumbnailUrl,
                    contentDescription = nextTrack.title,
                    colorFilter = grayFilter,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFD9D7D2)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.player_up_next),
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                    Text(
                        text = nextTrack.title,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 14.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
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

// N3 (v3): Scalloped monochrome flower-blob cover (#E4E4DF) with interactive contour progress + bottom lyrics strip
@Composable
internal fun ScallopMonoPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val latestOnSeek by rememberUpdatedState(params.onSeek)

    LaunchedEffect(track.id) { params.onLoadLyrics() }

    val bg = Color(0xFFE4E4DF)
    val ink = Color(0xFF1E1E1E)
    val muted = Color(0xFF77776F)
    val outline = Color(0xFFBDBDB7)
    val grayFilter = remember { grayscaleColorFilter(brightnessBoost = 4f) }

    val progress = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)

    val scallopClipShape = remember {
        GenericShape { size, _ ->
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.43f
            val steps = 140
            val p0 = scallopPoint(-PI / 2.0, cx, cy, baseR)
            moveTo(p0.x, p0.y)
            for (i in 1..steps) {
                val th = -PI / 2.0 + (2.0 * PI * i) / steps
                val p = scallopPoint(th, cx, cy, baseR)
                lineTo(p.x, p.y)
            }
            close()
        }
    }

    val elapsedZ = remember(state.positionSecs) {
        val m = state.positionSecs / 60
        val s = state.positionSecs % 60
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }
    val totalZ = remember(totalSecs) {
        val m = totalSecs / 60
        val s = totalSecs % 60
        "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    }

    val lyricsLines = remember(state.currentLyrics) { extractLyricsLines(state.currentLyrics) }
    val activeIdx = remember(lyricsLines, state.positionSecs, totalSecs) {
        currentLyricIndex(lyricsLines, state.positionSecs, totalSecs)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 21.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, outline, CircleShape)
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "Current Track",
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 17.sp,
                    color = ink,
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, outline, CircleShape)
                        .testTag("scallop_like_button")
                        .clickable(onClick = params.onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isLiked) {
                            stringResource(R.string.player_remove_fav)
                        } else {
                            stringResource(R.string.player_add_fav)
                        },
                        tint = ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Elapsed | Total
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = ink)) { append(elapsedZ) }
                    withStyle(SpanStyle(color = Color(0xFF8E8E88))) { append(" | $totalZ") }
                },
                fontFamily = SchibstedGroteskFontFamily,
                fontSize = 18.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )

            // Scalloped grayscale artwork + interactive contour progress ring
            Box(
                modifier = Modifier
                    .size(306.dp)
                    .pointerInput(totalSecs) {
                        fun seekAt(pos: Offset) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val ang = atan2(pos.y - cy, pos.x - cx).toDouble()
                            // Progress runs counter-clockwise starting at top (-PI/2)
                            var norm = (-PI / 2.0 - ang) / (2.0 * PI)
                            while (norm < 0.0) norm += 1.0
                            while (norm > 1.0) norm -= 1.0
                            latestOnSeek((norm * totalSecs).toInt().coerceIn(0, totalSecs))
                        }
                        detectTapGestures { seekAt(it) }
                    }
                    .pointerInput(totalSecs) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val ang = atan2(change.position.y - cy, change.position.x - cx).toDouble()
                            var norm = (-PI / 2.0 - ang) / (2.0 * PI)
                            while (norm < 0.0) norm += 1.0
                            while (norm > 1.0) norm -= 1.0
                            latestOnSeek((norm * totalSecs).toInt().coerceIn(0, totalSecs))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension * 0.468f
                    val steps = 160

                    val fullPath = Path().apply {
                        val p0 = scallopPoint(-PI / 2.0, cx, cy, outerR)
                        moveTo(p0.x, p0.y)
                        for (i in 1..steps) {
                            val th = -PI / 2.0 - (2.0 * PI * i) / steps
                            val p = scallopPoint(th, cx, cy, outerR)
                            lineTo(p.x, p.y)
                        }
                        close()
                    }
                    drawPath(fullPath, color = Color(0xFFC5C5BF), style = Stroke(width = 1.4.dp.toPx()))

                    val activeSteps = (steps * progress).toInt().coerceAtLeast(1)
                    val activePath = Path().apply {
                        val p0 = scallopPoint(-PI / 2.0, cx, cy, outerR)
                        moveTo(p0.x, p0.y)
                        for (i in 1..activeSteps) {
                            val th = -PI / 2.0 - (2.0 * PI * i) / steps
                            val p = scallopPoint(th, cx, cy, outerR)
                            lineTo(p.x, p.y)
                        }
                    }
                    drawPath(activePath, color = Color(0xFF2A2A2A), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))

                    val tip = scallopPoint(-PI / 2.0 - progress * 2.0 * PI, cx, cy, outerR)
                    drawCircle(color = Color(0xFF111111), radius = 6.5.dp.toPx(), center = tip)
                }

                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    colorFilter = grayFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(scallopClipShape),
                )
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = ink,
                textColor = ink,
                buttonTextColor = Color.White,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Uppercase centered title & artist
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track.title.uppercase(),
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 26.sp,
                    letterSpacing = 0.4.sp,
                    color = ink,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = track.artist,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 17.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Transport row
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("scallop_repeat_button")
                        .clickable(onClick = params.onToggleRepeat),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = stringResource(R.string.player_repeat),
                        tint = ink.copy(alpha = if (state.repeat) 1f else 0.58f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("scallop_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.78f, size.height * 0.18f)
                            lineTo(size.width * 0.22f, size.height * 0.50f)
                            lineTo(size.width * 0.78f, size.height * 0.82f)
                            close()
                        }
                        drawPath(path, ink)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .testTag("scallop_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(isPlaying = state.isPlaying, color = Color.White, modifier = Modifier.size(32.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("scallop_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val path = Path().apply {
                            moveTo(size.width * 0.22f, size.height * 0.18f)
                            lineTo(size.width * 0.78f, size.height * 0.50f)
                            lineTo(size.width * 0.22f, size.height * 0.82f)
                            close()
                        }
                        drawPath(path, ink)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("scallop_shuffle_button")
                        .clickable(onClick = params.onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = ink.copy(alpha = if (state.shuffle) 1f else 0.58f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Bottom Lyrics preview strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("scallop_lyrics_button")
                    .clickable {
                        if (lyricsLines.isEmpty()) {
                            params.onLoadLyrics()
                        } else {
                            overlay = StyleModalOverlay.LYRICS
                            params.onLoadLyrics()
                        }
                    }
                    .padding(vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.player_lyrics),
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink,
                    )
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val snippetText = if (lyricsLines.isNotEmpty()) {
                    val prevLine = lyricsLines.getOrNull(activeIdx - 1)
                    val curLine = lyricsLines[activeIdx]
                    val nextLine = lyricsLines.getOrNull(activeIdx + 1)
                    buildAnnotatedString {
                        if (!prevLine.isNullOrBlank()) {
                            withStyle(SpanStyle(color = Color(0xFF9A9A94))) { append("$prevLine, ") }
                        }
                        withStyle(SpanStyle(color = Color(0xFF2A2A2A), fontWeight = FontWeight.Medium)) { append(curLine) }
                        if (!nextLine.isNullOrBlank()) {
                            withStyle(SpanStyle(color = Color(0xFF9A9A94))) { append(", $nextLine") }
                        }
                    }
                } else {
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF9A9A94))) {
                            append(if (state.isLoadingLyrics) "Loading lyrics..." else "Lyrics not available · Tap to retry")
                        }
                    }
                }
                Text(
                    text = snippetText,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
            onRetryLyrics = params.onLoadLyrics,
        )
    }
}
