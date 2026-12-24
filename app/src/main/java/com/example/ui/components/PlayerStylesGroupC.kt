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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.ui.theme.ArchivoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SchibstedGroteskFontFamily

// PS7 (v8): #0D0E10 ultra-minimal spinning circular vinyl cover + sparse waveform + thin white bar + clean prev/pause/next
@Composable
internal fun VinylMinimalPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }
    val sparseBars = remember { generateSparseBars(32) }

    val rotationDeg = if (state.isPlaying) {
        val spinTransition = rememberInfiniteTransition(label = "vinylSpin")
        val spinAngle by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "vinylSpinAngle",
        )
        spinAngle
    } else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D0E10))
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Subtle minimal close + queue bar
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
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(26.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("vinyl_queue_button")
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Giant spinning 3D vinyl record asset with live song cover inside the center label
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .aspectRatio(1f)
                    .trackSwipeToSkip(
                        enabled = overlay == StyleModalOverlay.NONE,
                        trackCount = state.tracks.size,
                        onPrevious = params.onPrevious,
                        onNext = params.onNext,
                        maxVisualShift = 64.dp,
                        tiltDegrees = 6f,
                    )
                    .graphicsLayer { rotationZ = rotationDeg },
                contentAlignment = Alignment.Center,
            ) {
                FullCoverVinylDisc(
                    thumbnailUrl = track.thumbnailUrl,
                    contentDescription = track.title,
                    vinylOverlayAlpha = 0.22f,
                    grooveAlpha = 0.08f,
                    showSheen = true,
                    showInnerRing = false,
                    spindleFraction = 0.056f,
                    spindleOuterRingColor = Color.White.copy(alpha = 0.85f),
                    spindleHoleColor = Color(0xFF111111),
                    rimBorderColor = Color.White.copy(alpha = 0.14f),
                    fallbackBgColor = Color(0xFF166A34),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Centered title & artist
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = track.title,
                    fontFamily = OutfitFontFamily,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track.artist,
                    fontFamily = OutfitFontFamily,
                    fontSize = 17.sp,
                    color = Color.White.copy(alpha = 0.50f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = Color.White,
                textColor = Color.White,
                buttonTextColor = Color.Black,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Sparse rhythmic vertical bar waveform
            WaveformSeekBar(
                bars = sparseBars,
                positionSecs = state.positionSecs,
                totalSecs = totalSecs,
                activeColor = Color.White,
                inactiveColor = Color.White.copy(alpha = 0.42f),
                barWidth = 2.5.dp,
                onSeek = params.onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(54.dp)
                    .testTag("vinyl_waveform_slider"),
            )

            // Minimal slim white progress line + centered white transport glyphs
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color.White.copy(alpha = 0.36f),
                    activeColor = Color.White,
                    thumbColor = null,
                    trackHeight = 3.dp,
                    onFractionChange = { params.onSeek((it * totalSecs).toInt()) },
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .testTag("player_seek_slider"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .testTag("player_prev_button")
                            .clickable(onClick = params.onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphDoubleSkip(false, Color.White, Modifier.size(32.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .testTag("player_play_pause_button")
                            .clickable(onClick = params.onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(36.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .testTag("player_next_button")
                            .clickable(onClick = params.onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlyphDoubleSkip(true, Color.White, Modifier.size(32.dp))
                    }
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = Color(0xFF0D0E10),
            contentColor = Color.White,
            accentColor = Color.White,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

// PS8 (v9): Cream #F3EBDD neo-brutalist player with Archivo bold, yellow stripe, blue circle, orange block & hard shadows
@Composable
internal fun NeoBrutalPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    val cream = Color(0xFFF3EBDD)
    val ink = Color(0xFF111111)
    val yellow = Color(0xFFFFD500)
    val blue = Color(0xFF1F4FE0)
    val orange = Color(0xFFFF4A1C)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cream)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        // Signature neo-brutalist geometric shapes
        Box(modifier = Modifier.align(Alignment.TopStart).size(width = 34.dp, height = 280.dp).background(yellow))
        Canvas(modifier = Modifier.align(Alignment.TopStart).offset(y = 280.dp).size(width = 34.dp, height = 18.dp)) {
            val tri = Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(0f, size.height); close() }
            drawPath(tri, ink)
        }
        Box(modifier = Modifier.align(Alignment.BottomStart).offset(x = (-62).dp, y = 70.dp).size(186.dp).clip(CircleShape).background(blue))
        Box(modifier = Modifier.align(Alignment.BottomEnd).size(width = 86.dp, height = 66.dp).background(orange))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Now Playing + hard-shadow Queue button
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Now Playing",
                    fontFamily = ArchivoFontFamily,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = ink,
                    modifier = Modifier
                        .testTag("player_close_handle")
                        .clickable(onClick = params.onClose)
                        .padding(vertical = 10.dp),
                )
                Box(modifier = Modifier.size(50.dp)) {
                    Box(modifier = Modifier.offset(x = 4.dp, y = 4.dp).size(46.dp).background(ink))
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(cream)
                            .border(2.dp, ink, RectangleShape)
                            .testTag("brutal_queue_button")
                            .clickable { overlay = StyleModalOverlay.QUEUE },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Hard-shadow square bordered album art
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .aspectRatio(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(x = 12.dp, y = 12.dp)
                            .background(ink),
                    )
                    TrackArtwork(
                        thumbnailUrl = track.thumbnailUrl,
                        contentDescription = track.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .border(3.dp, ink, RectangleShape)
                            .background(blue),
                    )
                }
            }

            // Title + artist + orange hard-shadow like square
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track.title,
                        fontFamily = ArchivoFontFamily,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontFamily = ArchivoFontFamily,
                        fontSize = 17.sp,
                        color = Color(0xFF333333),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.size(50.dp)) {
                    Box(modifier = Modifier.offset(x = 4.dp, y = 4.dp).size(46.dp).background(ink))
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(orange)
                            .border(2.dp, ink, RectangleShape)
                            .testTag("player_like_button")
                            .clickable(onClick = params.onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Like",
                            tint = ink,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            PlaybackStatusBanner(
                state = state,
                accentColor = yellow,
                textColor = ink,
                buttonTextColor = ink,
                onOpenYouTubeSignIn = params.onOpenYouTubeSignIn,
                onRetryPlayback = params.onRetryPlayback,
            )

            // Blue square-edged progress bar + black knob + timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color(0xFF9A9A9A),
                    activeColor = blue,
                    thumbColor = ink,
                    trackHeight = 4.dp,
                    activeTrackHeight = 6.dp,
                    thumbDiameter = 20.dp,
                    squareCorners = true,
                    onFractionChange = { params.onSeek((it * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SpotiflyPalette.formatDuration(state.positionSecs),
                        fontFamily = ArchivoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                    Text(
                        text = SpotiflyPalette.formatDuration(totalSecs),
                        fontFamily = ArchivoFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                }
            }

            // Sharp bordered neo-brutalist transport row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrutalSquareButton(
                    bg = cream,
                    shadowColor = ink,
                    sizeW = 48.dp,
                    sizeH = 50.dp,
                    onClick = params.onToggleShuffle,
                    testTag = "player_shuffle_button",
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = ink.copy(alpha = if (state.shuffle) 1f else 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
                }
                BrutalSquareButton(
                    bg = ink,
                    shadowColor = Color(0xFF555555),
                    sizeW = 62.dp,
                    sizeH = 58.dp,
                    onClick = params.onPrevious,
                    testTag = "player_prev_button",
                ) {
                    GlyphBarSkip(false, cream, Modifier.size(26.dp))
                }
                BrutalSquareButton(
                    bg = yellow,
                    shadowColor = ink,
                    sizeW = 78.dp,
                    sizeH = 78.dp,
                    shadowOffset = 6.dp,
                    onClick = params.onTogglePlayPause,
                    testTag = "player_play_pause_button",
                ) {
                    GlyphPlayPause(state.isPlaying, ink, Modifier.size(32.dp))
                }
                BrutalSquareButton(
                    bg = ink,
                    shadowColor = Color(0xFF555555),
                    sizeW = 62.dp,
                    sizeH = 58.dp,
                    onClick = params.onNext,
                    testTag = "player_next_button",
                ) {
                    GlyphBarSkip(true, cream, Modifier.size(26.dp))
                }
                BrutalSquareButton(
                    bg = cream,
                    shadowColor = ink,
                    sizeW = 48.dp,
                    sizeH = 50.dp,
                    onClick = params.onToggleRepeat,
                    testTag = "player_repeat_button",
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = "Repeat",
                        tint = ink.copy(alpha = if (state.repeat) 1f else 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Bottom yellow volume slider + divider + lyrics icon
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
                StyledProgressBar(
                    valueFraction = state.volume / 100f,
                    trackColor = Color(0xFF9A9A9A),
                    activeColor = yellow,
                    thumbColor = yellow,
                    thumbBorderColor = ink,
                    trackHeight = 3.dp,
                    activeTrackHeight = 5.dp,
                    thumbDiameter = 18.dp,
                    squareCorners = true,
                    onFractionChange = { params.onVolumeChange((it * 100).toInt()) },
                    modifier = Modifier.weight(1f).testTag("player_volume_slider"),
                )
                Box(modifier = Modifier.size(width = 2.dp, height = 26.dp).background(ink))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("brutal_lyrics_button")
                        .clickable {
                            params.onLoadLyrics()
                            overlay = StyleModalOverlay.LYRICS
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = stringResource(R.string.player_lyrics),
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
            backgroundColor = cream,
            contentColor = ink,
            accentColor = blue,
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}

@Composable
private fun BrutalSquareButton(
    bg: Color,
    shadowColor: Color,
    sizeW: androidx.compose.ui.unit.Dp,
    sizeH: androidx.compose.ui.unit.Dp,
    shadowOffset: androidx.compose.ui.unit.Dp = 4.dp,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.size(width = sizeW + shadowOffset, height = sizeH + shadowOffset)) {
        Box(
            modifier = Modifier
                .offset(x = shadowOffset, y = shadowOffset)
                .size(width = sizeW, height = sizeH)
                .background(shadowColor),
        )
        Box(
            modifier = Modifier
                .size(width = sizeW, height = sizeH)
                .background(bg)
                .border(2.dp, Color(0xFF111111), RectangleShape)
                .testTag(testTag)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

// PS9 (v10): Minimal clean white #FAFAFC theme with rounded shadowed cover, sleek black bar & bottom pill volume bar
@Composable
internal fun CleanLightPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val track = params.currentTrack
    val totalSecs = params.totalSecs.coerceAtLeast(1)
    val isLiked = track.id in state.likedTrackIds
    var overlay by remember(track.id) { mutableStateOf(StyleModalOverlay.NONE) }

    val bgWhite = Color(0xFFFAFAFC)
    val ink = Color(0xFF1E1E26)
    val muted = Color(0xFF7C7C88)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgWhite)
            .then(if (overlay == StyleModalOverlay.NONE) params.dragModifier else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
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
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = ink,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("clean_queue_button")
                        .clickable { overlay = StyleModalOverlay.QUEUE },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                        contentDescription = stringResource(R.string.player_up_next),
                        tint = ink,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Large rounded shadowed cover art
            TrackArtwork(
                thumbnailUrl = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(18.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x1E1E2850), spotColor = Color(0x1E1E2850))
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFFA9BEE6)),
            )

            // Title + artist + heart
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = track.title,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        fontSize = 17.sp,
                        color = muted,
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
                        tint = ink,
                        modifier = Modifier.size(26.dp),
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

            // Thin black progress slider + timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                StyledProgressBar(
                    valueFraction = state.positionSecs.toFloat() / totalSecs.toFloat(),
                    trackColor = Color(0xFFE2E2E8),
                    activeColor = ink,
                    thumbColor = ink,
                    trackHeight = 3.dp,
                    thumbDiameter = 14.dp,
                    onFractionChange = { params.onSeek((it * totalSecs).toInt()) },
                    modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = SpotiflyPalette.formatDuration(state.positionSecs), fontSize = 14.sp, color = muted)
                    Text(text = SpotiflyPalette.formatDuration(totalSecs), fontSize = 14.sp, color = muted)
                }
            }

            // Transport row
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
                        tint = ink.copy(alpha = if (state.shuffle) 1f else 0.50f),
                        modifier = Modifier.size(25.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .testTag("player_prev_button")
                        .clickable(onClick = params.onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(false, ink, Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2A32))
                        .testTag("player_play_pause_button")
                        .clickable(onClick = params.onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphPlayPause(state.isPlaying, Color.White, Modifier.size(32.dp))
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .testTag("player_next_button")
                        .clickable(onClick = params.onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphBarSkip(true, ink, Modifier.size(28.dp))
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
                        tint = ink.copy(alpha = if (state.repeat) 1f else 0.50f),
                        modifier = Modifier.size(25.dp),
                    )
                }
            }

            // Bottom rounded pill volume + device/lyrics bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFFEFEFF4))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("clean_lyrics_button")
                        .clickable {
                            params.onLoadLyrics()
                            overlay = StyleModalOverlay.LYRICS
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = stringResource(R.string.player_lyrics),
                        tint = Color(0xFF55555F),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Row(
                    modifier = Modifier.width(176.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color(0xFF55555F),
                        modifier = Modifier.size(20.dp),
                    )
                    StyledProgressBar(
                        valueFraction = state.volume / 100f,
                        trackColor = Color(0xFFD6D6DE),
                        activeColor = ink,
                        thumbColor = ink,
                        trackHeight = 3.dp,
                        thumbDiameter = 14.dp,
                        onFractionChange = { params.onVolumeChange((it * 100).toInt()) },
                        modifier = Modifier.weight(1f).testTag("player_volume_slider"),
                    )
                }
            }
        }

        StyleModalSheetOverlay(
            overlay = overlay,
            state = state,
            currentTrack = track,
            backgroundColor = bgWhite,
            contentColor = ink,
            accentColor = Color(0xFF2A2A32),
            onDismiss = { overlay = StyleModalOverlay.NONE },
            onPlayTrack = params.onPlayTrack,
        )
    }
}
