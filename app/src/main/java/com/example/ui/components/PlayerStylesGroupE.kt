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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2

// N4 (v4): Atmospheric blurred full-bleed cover fading into tinted glass controls + thick rounded bars + star like + bottom lyrics/queue
@Composable
internal fun BlurFadePlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    val iceBlue = Color(0xFFC9DBF2)
    val iceSub = Color(0xFFB9D0F0)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF34485E))
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        // Full-screen blurred artwork backdrop
        TrackArtwork(
            thumbnailUrl = track.thumbnailUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .blur(46.dp),
        )

        // Atmospheric darkening gradient scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xFF283A50).copy(alpha = 0.08f),
                        0.45f to Color(0xFF283A50).copy(alpha = 0.45f),
                        0.72f to Color(0xFF465664).copy(alpha = 0.78f),
                        1.0f to Color(0xFF4E5C68).copy(alpha = 0.94f),
                    ),
                ),
        )

        // Crisp upper cover art fading smoothly into the blurred backdrop
        TrackArtwork(
            thumbnailUrl = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.60f)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black,
                            0.60f to Color.Black,
                            1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )

        // Main foreground layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 10.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag handle (tap to close)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("player_close_handle")
                    .clickable(onClick = params.onClose),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.55f)),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            PlaybackStatusBanner(
                state = state,
                accentColor = iceBlue,
                textColor = Color.White,
                buttonTextColor = Color(0xFF1F2D3C),
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Title + artist + star like button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = track.title,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 18.sp,
                        color = iceSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("blur_fade_like_button")
                        .clickable(onClick = params.onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = if (isLiked) {
                                stringResource(R.string.player_remove_fav)
                            } else {
                                stringResource(R.string.player_add_fav)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Thick rounded progress bar
            StyledProgressBar(
                valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                trackColor = Color.White.copy(alpha = 0.28f),
                activeColor = iceBlue,
                thumbColor = null,
                trackHeight = 8.dp,
                onFractionChange = { frac -> params.onSeek((frac * totalSecs).toInt()) },
                modifier = Modifier.fillMaxWidth().testTag("blur_fade_seek_bar"),
            )
            Row(
                modifier = Modifier.fillMaxWidth().offset(y = (-6).dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val timeStyle = TextStyle(
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    fontFeatureSettings = "tnum",
                )
                Text(SpotiflyPalette.formatDuration(state.positionSecs), style = timeStyle)
                Text(formatMinusRemaining(state.positionSecs, totalSecs), style = timeStyle)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Double-triangle transport row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .testTag("blur_fade_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(isNext = false, color = Color.White, modifier = Modifier.size(44.dp))
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .testTag("blur_fade_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(isPlaying = state.isPlaying, color = Color.White, modifier = Modifier.size(44.dp))
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .testTag("blur_fade_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(isNext = true, color = Color.White, modifier = Modifier.size(44.dp))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Volume slider row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(18.dp),
                )
                StyledProgressBar(
                    valueFraction = state.volume / 100f,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    activeColor = iceBlue,
                    thumbColor = null,
                    trackHeight = 6.dp,
                    onFractionChange = { frac -> params.onVolumeChange((frac * 100f).toInt()) },
                    modifier = Modifier.weight(1f).testTag("blur_fade_volume_slider"),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(21.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Lyrics + Queue (with floating Repeat toggle badge)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("blur_fade_lyrics_button")
                        .clickable {
                            overlay = StyleModalOverlay.LYRICS
                            params.onLoadLyrics()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(26.dp),
                    )
                }

                Box(modifier = Modifier.size(width = 64.dp, height = 54.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("blur_fade_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .offset(x = 8.dp, y = (-8).dp)
                            .testTag("blur_fade_repeat_button")
                            .clickable(onClick = params.onToggleRepeat),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.repeat) Color.White else Color.White.copy(alpha = 0.28f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = stringResource(R.string.player_repeat),
                                tint = if (state.repeat) Color(0xFF283A50) else Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFF283A50),
            contentColor = Color.White,
            accentColor = iceBlue,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

// N5 (v5): Light frosted CD disc (#F4F4F6) with glowing halo + interactive bottom semicircular thick black arc progress
@Composable
internal fun FrostedCdPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val latestOnSeek by rememberUpdatedState(params.onSeek)

    val ink = Color(0xFF1A1A1F)
    val muted = Color(0xFF7A7A84)
    val pill = Color(0xFFE7E7EA)

    val activeSpin = if (state.isPlaying) {
        val spinTransition = rememberInfiniteTransition(label = "cdSpin")
        val spinDeg by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "cdSpinAngle",
        )
        spinDeg
    } else 0f
    val progress = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFFF4F4F6),
                    0.45f to Color(0xFFFAFAFB),
                    1.0f to Color(0xFFF1F1F3),
                ),
            )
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Back circle + Like / Queue / Lyrics icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(pill)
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("frosted_cd_like_button")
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
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("frosted_cd_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = ink,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("frosted_cd_lyrics_button")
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
            }

            // Glowing frosted CD disc
            Box(
                modifier = Modifier
                    .size(310.dp)
                    .trackSwipeToSkip(
                        enabled = overlay == StyleModalOverlay.NONE,
                        trackCount = state.tracks.size,
                        onPrevious = params.onPrevious,
                        onNext = params.onNext,
                        maxVisualShift = 64.dp,
                        tiltDegrees = 5f,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // Soft iridescent pastel halo ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.0f to Color(0xFF82BEFF).copy(alpha = 0.34f),
                            0.35f to Color(0xFFFF96DC).copy(alpha = 0.22f),
                            0.7f to Color(0xFF82BEFF).copy(alpha = 0.28f),
                            1.0f to Color(0xFF82BEFF).copy(alpha = 0.34f),
                        ),
                        radius = r - 4.dp.toPx(),
                        style = Stroke(width = 10.dp.toPx()),
                    )
                    drawCircle(
                        color = Color(0xFFBEBEC8).copy(alpha = 0.55f),
                        radius = r - 1.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                // Rotating circular cover art
                Box(
                    modifier = Modifier
                        .size(282.dp)
                        .shadow(16.dp, CircleShape, ambientColor = Color(0xFF50506E), spotColor = Color(0xFF50506E))
                        .clip(CircleShape)
                        .graphicsLayer { rotationZ = activeSpin },
                    contentAlignment = Alignment.Center,
                ) {
                    TrackArtwork(
                        thumbnailUrl = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_turntable_vinyl),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alpha = 0.24f,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Inner CD glass ring & frosted center hole
                Box(
                    modifier = Modifier
                        .size(126.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF5E1E1).copy(alpha = 0.90f)),
                )
            }

            // Centered title & artist
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track.title,
                    fontFamily = OutfitFontFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    fontFamily = OutfitFontFamily,
                    fontSize = 17.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

            // Bottom semicircular arc control zone
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(258.dp),
            ) {
                // Flanking Shuffle & Repeat pill circles
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(pill)
                        .testTag("frosted_cd_shuffle_button")
                        .clickable(onClick = params.onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = ink.copy(alpha = if (state.shuffle) 1f else 0.58f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(pill)
                        .testTag("frosted_cd_repeat_button")
                        .clickable(onClick = params.onToggleRepeat),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = stringResource(R.string.player_repeat),
                        tint = ink.copy(alpha = if (state.repeat) 1f else 0.58f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                // Thick upper semicircular interactive progress arc
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .size(width = 304.dp, height = 180.dp)
                        .pointerInput(totalSecs) {
                            fun arcFraction(pos: Offset): Float {
                                val cx = size.width / 2f
                                val cy = size.height * 0.92f
                                return if (pos.y > cy) {
                                    if (pos.x < cx) 0f else 1f
                                } else {
                                    (atan2(cy - pos.y, cx - pos.x).toDouble() / PI).toFloat().coerceIn(0f, 1f)
                                }
                            }
                            detectTapGestures { latestOnSeek((arcFraction(it) * totalSecs).toInt()) }
                        }
                        .pointerInput(totalSecs) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height * 0.92f
                                val frac = if (change.position.y > cy) {
                                    if (change.position.x < cx) 0f else 1f
                                } else {
                                    (atan2(cy - change.position.y, cx - change.position.x).toDouble() / PI).toFloat().coerceIn(0f, 1f)
                                }
                                latestOnSeek((frac * totalSecs).toInt())
                            }
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 14.dp.toPx()
                        val r = (size.width / 2f - strokeW).coerceAtLeast(10f)
                        val cx = size.width / 2f
                        val cy = size.height * 0.92f
                        val topLeft = Offset(cx - r, cy - r)
                        val arcSize = Size(r * 2f, r * 2f)

                        drawArc(
                            color = Color(0xFFD8D8DB),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = Color(0xFF0E0E10),
                            startAngle = 180f,
                            sweepAngle = 180f * progress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                    }

                    // Bold center Play/Pause inside the arch
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .size(84.dp)
                            .clip(CircleShape)
                            .testTag("frosted_cd_play_pause_button")
                            .clickable(onClick = params.onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphPlayPause(isPlaying = state.isPlaying, color = Color(0xFF0E0E10), modifier = Modifier.size(56.dp))
                    }
                }

                // Bottom row: Elapsed | Prev | Next | -Remaining
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val timeStyle = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 15.sp,
                        color = muted,
                        fontFeatureSettings = "tnum",
                    )
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        style = timeStyle,
                        modifier = Modifier.width(52.dp),
                        textAlign = TextAlign.Center,
                    )
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE3E3E6))
                            .testTag("frosted_cd_prev_button")
                            .clickable(onClick = params.onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphBarSkip(isNext = false, color = ink, modifier = Modifier.size(24.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE3E3E6))
                            .testTag("frosted_cd_next_button")
                            .clickable(onClick = params.onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphBarSkip(isNext = true, color = ink, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = formatMinusRemaining(state.positionSecs, totalSecs),
                        style = timeStyle,
                        modifier = Modifier.width(56.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFFF4F4F6),
            contentColor = ink,
            accentColor = ink,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}
