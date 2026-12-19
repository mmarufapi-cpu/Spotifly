package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import kotlin.math.cos
import kotlin.math.sin

// PS1 (v2): Warm dark lyrics pill + terracotta play circle + bottom circular cover with progress ring
@Composable
internal fun ArcLyricsPlayerView(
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
    val progress = (state.positionSecs.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(progress, tween(450), label = "arcRing")

    val bgColor = Color(0xFF130C0A)
    val terracotta = Color(0xFFA5331B)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = track.artist.uppercase(),
                        fontFamily = OutfitFontFamily,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        color = Color.White.copy(alpha = 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.title,
                        fontFamily = OutfitFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("arc_queue_button")
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Rounded pill lyrics preview window
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(52.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(52.dp))
                    .background(Color(0xFF1A110E).copy(alpha = 0.4f))
                    .testTag("arc_lyrics_window")
                    .clickable {
                        if (lines.isEmpty()) {
                            params.onLoadLyrics()
                        } else {
                            overlay = StyleModalOverlay.LYRICS
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (lines.isEmpty()) {
                        if (state.isLoadingLyrics) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = terracotta,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = "Loading lyrics...",
                                fontFamily = OutfitFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.62f),
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Text(
                                text = "Lyrics not available",
                                fontFamily = OutfitFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.62f),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Tap to retry",
                                fontFamily = OutfitFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = terracotta,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        for (offsetIdx in -2..2) {
                            val idx = activeIdx + offsetIdx
                            val text = lines.getOrNull(idx).orEmpty()
                            val alpha = when (offsetIdx) {
                                0 -> 1.0f
                                -1, 1 -> 0.58f
                                else -> 0.22f
                            }
                            Text(
                                text = text,
                                fontFamily = OutfitFontFamily,
                                fontSize = if (offsetIdx == 0) 20.sp else 18.sp,
                                fontWeight = if (offsetIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                color = Color.White.copy(alpha = alpha),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = terracotta,
                textColor = Color.White,
                buttonTextColor = Color.White,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Center curved transport buttons
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = 14.dp)
                        .size(66.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .testTag("player_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(false, Color.White.copy(alpha = 0.78f), Modifier.size(24.dp))
                }
                Spacer(modifier = Modifier.size(12.dp))
                Box(
                    modifier = Modifier
                        .size(102.dp)
                        .clip(CircleShape)
                        .background(terracotta)
                        .testTag("player_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(34.dp))
                }
                Spacer(modifier = Modifier.size(12.dp))
                Box(
                    modifier = Modifier
                        .offset(y = 14.dp)
                        .size(66.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .testTag("player_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphDoubleSkip(true, Color.White.copy(alpha = 0.78f), Modifier.size(24.dp))
                }
            }

            // Bottom circular artwork + radial seek ring + skip/like icons
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .padding(bottom = 0.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                val ringSize = (maxWidth * 0.86f).coerceIn(240.dp, 324.dp)
                val coverSize = ringSize - 38.dp

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 20.dp, top = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .testTag("arc_skip_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = "Skip song",
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 20.dp, top = 16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .testTag("player_like_button")
                        .clickable(onClick = params.onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isLiked) Color(0xFFFFD2C4) else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(21.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(ringSize)
                        .offset(y = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TrackArtwork(
                        thumbnailUrl = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier
                            .size(coverSize)
                            .clip(CircleShape)
                            .background(terracotta),
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("player_seek_slider")
                            .pointerInput(totalSecs) {
                                detectTapGestures { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val deg = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble()))
                                    val normalized = ((deg + 90.0 + 360.0) % 360.0) / 360.0
                                    params.onSeek((normalized * totalSecs).toInt())
                                }
                            },
                    ) {
                        val r = size.minDimension / 2f - 10.dp.toPx()
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(
                            color = Color.White.copy(alpha = 0.34f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                        drawArc(
                            color = Color(0xFFFFD2C4),
                            startAngle = -90f,
                            sweepAngle = animProgress * 360f,
                            useCenter = false,
                            topLeft = Offset(cx - r, cy - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                        )
                        val rad = (animProgress * 2.0 * PI) - PI / 2.0
                        val kx = cx + (r * cos(rad)).toFloat()
                        val ky = cy + (r * sin(rad)).toFloat()
                        drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(kx, ky))
                    }
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bgColor,
            contentColor = Color.White,
            accentColor = Color(0xFFFFD2C4),
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
            onRetryLyrics = params.onLoadLyrics,
        )
    }
}

// PS2 (v3): Red full-bleed cover top + dark rounded sheet + yellow waveform scrubber & play circle
@Composable
internal fun RedWavePlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val bars = remember(track.id) { generateWaveformBars(46, (track.id.hashCode() % 5 + 1).toFloat()) }
    val yellow = Color(0xFFFFD83A)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0E))
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top artwork with dramatic red atmospheric glow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFE5121E), Color(0xFF9F0A13)),
                        ),
                    ),
            ) {
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x66000000),
                                0.35f to Color(0x28C8101A),
                                1.0f to Color(0xAA0E0E0E),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.32f))
                            .testTag("player_close_handle")
                            .clickable(onClick = params.onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.action_close_player),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = "Now Playing",
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.32f))
                            .testTag("red_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Rounded-top dark sheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF2A2220),
                            0.35f to Color(0xFF141414),
                            1.0f to Color(0xFF0E0E0E),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                PlaybackStatusBanner(
                    state = state,
                    accentColor = yellow,
                    textColor = Color.White,
                    buttonTextColor = Color(0xFF161616),
                    onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                    onRetryPlayback = params.onRetryPlayback,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = track.artist.uppercase(),
                            fontSize = 12.sp,
                            letterSpacing = 0.8.sp,
                            color = Color.White.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                            tint = if (isLiked) yellow else Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                WaveformSeekBar(
                    bars = bars,
                    positionSecs = state.positionSecs,
                    totalSecs = totalSecs,
                    activeColor = yellow,
                    inactiveColor = Color(0xFFC9C9C9),
                    barWidth = 3.dp,
                    onSeek = params.onSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("player_seek_slider"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                    Text(
                        text = SpotiflyPalette.formatDuration(totalSecs),
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            tint = yellow.copy(alpha = if (state.shuffle) 1f else 0.58f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("player_prev_button")
                            .clickable(onClick = params.onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphDoubleSkip(false, yellow, Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(yellow)
                            .testTag("player_play_pause_button")
                            .clickable(onClick = params.onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphPlayPause(state.isPlaying, Color(0xFF161616), Modifier.size(30.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("player_next_button")
                            .clickable(onClick = params.onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphDoubleSkip(true, yellow, Modifier.size(28.dp))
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
                            tint = yellow.copy(alpha = if (state.repeat) 1f else 0.58f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFF111111),
            contentColor = Color.White,
            accentColor = yellow,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

// PS3 (v4): Black ground + rounded-bottom cover + rounded #121212 deck + orange gradient slider + Lyrics card peek
@Composable
internal fun NeonCardPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val orange = Color(0xFFFF7A1A)
    val cardBg = Color(0xFF121212)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Rounded-bottom full-bleed cover
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(Color(0xFF8E1C10)),
            ) {
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .trackSwipeToSkip(
                            enabled = overlay == StyleModalOverlay.NONE,
                            trackCount = state.tracks.size,
                            onPrevious = params.onPrevious,
                            onNext = params.onNext,
                            maxVisualShift = 22.dp,
                            tiltDegrees = 0f,
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .testTag("player_close_handle")
                            .clickable(onClick = params.onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.action_close_player),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .testTag("neon_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Rounded controls card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(cardBg)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlaybackStatusBanner(
                    state = state,
                    accentColor = orange,
                    textColor = Color.White,
                    buttonTextColor = Color.Black,
                    onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                    onRetryPlayback = params.onRetryPlayback,
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = track.title,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${track.album} · ${track.artist}",
                            fontSize = 15.sp,
                            color = Color.White.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("player_like_button")
                            .clickable(onClick = params.onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.PlaylistAdd,
                            contentDescription = "Like",
                            tint = if (isLiked) orange else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                    Text(
                        text = SpotiflyPalette.formatDuration(totalSecs),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }

                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color(0xFF262626),
                    activeColor = orange,
                    activeGradient = Brush.horizontalGradient(listOf(Color(0xFF5A2A10), orange)),
                    thumbColor = orange,
                    trackHeight = 6.dp,
                    thumbDiameter = 22.dp,
                    onFractionChange = { params.onSeek((it * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            tint = if (state.shuffle) orange else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF262626))
                            .testTag("player_prev_button")
                            .clickable(onClick = params.onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphBarSkip(false, Color.White, Modifier.size(24.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 104.dp, height = 60.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .background(Color(0xFF262626))
                            .testTag("player_play_pause_button")
                            .clickable(onClick = params.onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF262626))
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
                            .testTag("player_repeat_button")
                            .clickable(onClick = params.onToggleRepeat),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            tint = if (state.repeat) orange else Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Bottom Lyrics card peek
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(cardBg)
                    .testTag("neon_lyrics_card")
                    .clickable {
                        params.onLoadLyrics()
                        overlay = StyleModalOverlay.LYRICS
                    }
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.player_lyrics),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF262626)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = "Expand lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFF101010),
            contentColor = Color.White,
            accentColor = orange,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}
