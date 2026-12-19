package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.model.Track
import com.example.ui.theme.SchibstedGroteskFontFamily

private val ImmersiveOrange = Color(0xFFFF5500)
private val ImmersiveDeckBlack = Color(0xFF000000)
private val ImmersiveButtonDark = Color(0xFF141414)
private val ImmersiveBarTrack = Color(0xFF181818)
private val ImmersiveBarFill = Color(0xFF3C3C3C)
private val ImmersiveRightCircleBg = Color(0x6B000000)
private val ImmersiveTopPillBg = Color(0x48000000)

private enum class ImmersivePanel {
    NONE,
    CONTROLS,
    LYRICS,
    QUEUE,
}

@Composable
fun ImmersivePlayerView(
    state: SpotiflyUiState,
    currentTrack: Track,
    totalSecs: Int,
    onClose: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onToggleLike: () -> Unit,
    onSeek: (Int) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onToggleRepeat: () -> Unit,
    onLoadLyrics: () -> Unit,
    onOpenYouTubeSignIn: () -> Unit,
    onRetryPlayback: () -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isLiked = currentTrack.id in state.likedTrackIds
    var activePanel by remember(currentTrack.id) { mutableStateOf(ImmersivePanel.NONE) }

    LaunchedEffect(activePanel, currentTrack.id) {
        if (activePanel == ImmersivePanel.LYRICS) {
            onLoadLyrics()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ImmersiveDeckBlack),
    ) {
        // Upper full-bleed song cover art section (~75% height)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ImmersiveDeckBlack)
                .then(if (activePanel == ImmersivePanel.NONE) dragModifier else Modifier),
        ) {
            TrackArtwork(
                thumbnailUrl = currentTrack.thumbnailUrl,
                contentDescription = currentTrack.title,
                modifier = Modifier
                    .fillMaxSize()
                    .trackSwipeToSkip(
                        enabled = activePanel == ImmersivePanel.NONE,
                        trackCount = state.tracks.size,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        maxVisualShift = 18.dp,
                        tiltDegrees = 0f,
                    ),
            )

            // Crisp bottom gradient fade into pure black deck, keeping cover vibrant
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x38000000),
                            0.18f to Color.Transparent,
                            0.70f to Color.Transparent,
                            0.90f to Color(0xCC000000),
                            1.0f to ImmersiveDeckBlack,
                        )
                    ),
            )

            // Interactive right-button panel overlays (Controls / Lyrics / Queue)
            androidx.compose.animation.AnimatedVisibility(
                visible = activePanel != ImmersivePanel.NONE,
                enter = androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xDC080808))
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 86.dp, top = 72.dp, bottom = 22.dp),
                ) {
                    when (activePanel) {
                        ImmersivePanel.CONTROLS -> {
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Text(
                                    text = "Audio & playback",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isLiked) ImmersiveOrange else ImmersiveButtonDark)
                                            .testTag("immersive_like_button")
                                            .clickable(onClick = onToggleLike)
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = null,
                                                tint = if (isLiked) ImmersiveDeckBlack else ImmersiveOrange,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = if (isLiked) "Liked" else "Like",
                                                color = if (isLiked) ImmersiveDeckBlack else Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (state.repeat) ImmersiveOrange else ImmersiveButtonDark)
                                            .testTag("immersive_repeat_button")
                                            .clickable(onClick = onToggleRepeat)
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Repeat,
                                                contentDescription = null,
                                                tint = if (state.repeat) ImmersiveDeckBlack else ImmersiveOrange,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = if (state.repeat) "Repeat on" else "Repeat",
                                                color = if (state.repeat) ImmersiveDeckBlack else Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Slider(
                                        value = state.volume.toFloat(),
                                        onValueChange = { onVolumeChange(it.toInt()) },
                                        valueRange = 0f..100f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = ImmersiveOrange,
                                            activeTrackColor = ImmersiveOrange,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("immersive_volume_slider"),
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        ImmersivePanel.LYRICS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = stringResource(R.string.player_lyrics),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = "${currentTrack.title} · ${currentTrack.artist}",
                                    fontSize = 13.sp,
                                    color = ImmersiveOrange,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                                )
                                when {
                                    state.isLoadingLyrics -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                color = ImmersiveOrange,
                                                modifier = Modifier.size(28.dp),
                                            )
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
                                                lineHeight = 28.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White.copy(alpha = 0.92f),
                                            )
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Text(
                                                    text = "Lyrics not available for this track.",
                                                    fontSize = 15.sp,
                                                    color = Color.White.copy(alpha = 0.65f),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color.White.copy(alpha = 0.14f))
                                                        .testTag("immersive_lyrics_retry_button")
                                                        .clickable(onClick = onLoadLyrics)
                                                        .padding(horizontal = 18.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Retry",
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ImmersivePanel.QUEUE -> {
                            val n = state.tracks.size
                            val upNext = if (n <= 1) {
                                emptyList()
                            } else {
                                (1 until n).map { d -> state.tracks[(state.currentTrackIndex + d) % n] }
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = stringResource(R.string.player_up_next),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(bottom = 10.dp),
                                )
                                if (upNext.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = "No more songs in queue",
                                            fontSize = 15.sp,
                                            color = Color.White.copy(alpha = 0.65f),
                                        )
                                    }
                                } else {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        items(upNext, key = { it.id }) { track ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .testTag("immersive_queue_track_${track.id}")
                                                    .clickable {
                                                        onPlayTrack(track.id)
                                                        activePanel = ImmersivePanel.NONE
                                                    }
                                                    .padding(vertical = 7.dp, horizontal = 4.dp),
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
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = track.artist,
                                                        fontSize = 13.sp,
                                                        color = Color.White.copy(alpha = 0.65f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ImmersivePanel.NONE -> Unit
                    }
                }
            }

            // Top-left Back & Top-right Share squircles matching screenshot proportions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ImmersiveTopPillBg)
                        .testTag("player_close_handle")
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ImmersiveTopPillBg)
                        .testTag("player_share_button")
                        .clickable {
                            val shareText = buildString {
                                append("${currentTrack.title} - ${currentTrack.artist}")
                                if (currentTrack.sourceUrl.isNotBlank()) {
                                    append("\n${currentTrack.sourceUrl}")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(intent, "Share song"))
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ShareGlyph(
                        color = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            // Bottom-left Title, Artist, and optional Sign-In/Buffering status
            if (activePanel == ImmersivePanel.NONE) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, end = 88.dp, bottom = 20.dp),
                ) {
                    if (!state.playerError.isNullOrBlank()) {
                        Text(
                            text = state.playerError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 10.dp),
                        ) {
                            if (state.requiresYouTubeSignIn) {
                                Button(
                                    onClick = onOpenYouTubeSignIn,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ImmersiveOrange,
                                        contentColor = ImmersiveDeckBlack,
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
                                Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    } else if (state.isPlaying && state.isBuffering) {
                        Text(
                            text = "Loading audio...",
                            fontSize = 12.sp,
                            color = ImmersiveOrange,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    Text(
                        text = currentTrack.title,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-0.5).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = currentTrack.artist,
                        fontSize = 15.sp,
                        color = Color(0xFFB0B0B0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Bottom-right vertical stack of 3 circular buttons matching screenshot
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val controlsActive = activePanel == ImmersivePanel.CONTROLS
                RightActionCircle(
                    highlightedOrange = controlsActive,
                    contentDescription = "Audio and playback controls",
                    testTag = "immersive_controls_button",
                    onClick = {
                        activePanel = if (controlsActive) ImmersivePanel.NONE else ImmersivePanel.CONTROLS
                    },
                ) { iconTint ->
                    SlidersGlyph(
                        color = iconTint,
                        cutoutColor = if (controlsActive) ImmersiveOrange else Color(0xFF1A0904),
                        modifier = Modifier.size(21.dp),
                    )
                }

                val lyricsActive = activePanel == ImmersivePanel.LYRICS
                RightActionCircle(
                    highlightedOrange = lyricsActive,
                    contentDescription = stringResource(R.string.player_lyrics),
                    testTag = "immersive_lyrics_button",
                    onClick = {
                        activePanel = if (lyricsActive) ImmersivePanel.NONE else ImmersivePanel.LYRICS
                    },
                ) { iconTint ->
                    LyricsSparkleGlyph(
                        color = iconTint,
                        cutoutColor = if (lyricsActive) ImmersiveOrange else Color(0xFF1A0904),
                        modifier = Modifier.size(21.dp),
                    )
                }

                val queueActive = activePanel == ImmersivePanel.QUEUE
                RightActionCircle(
                    highlightedOrange = queueActive,
                    contentDescription = stringResource(R.string.player_up_next),
                    testTag = "immersive_queue_button",
                    onClick = {
                        activePanel = if (queueActive) ImmersivePanel.NONE else ImmersivePanel.QUEUE
                    },
                ) { iconTint ->
                    CubeQueueGlyph(
                        color = iconTint,
                        cutoutColor = if (queueActive) ImmersiveOrange else Color(0xFF1A0904),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Bottom solid black deck: segmented bar scrubber + 3 giant circular transport buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImmersiveDeckBlack)
                .navigationBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 0.dp, bottom = 8.dp),
        ) {
            ImmersiveProgressBar(
                positionSecs = state.positionSecs,
                totalSecs = totalSecs,
                onSeek = onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            ) {
                val gap = 6.dp
                val circleSize = ((maxWidth - gap * 2) / 3f).coerceIn(88.dp, 144.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(circleSize)
                            .clip(CircleShape)
                            .background(ImmersiveButtonDark)
                            .testTag("player_prev_button")
                            .clickable(onClick = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkipTransportGlyph(
                            isNext = false,
                            color = ImmersiveOrange,
                            modifier = Modifier.size(26.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(circleSize)
                            .clip(CircleShape)
                            .background(ImmersiveButtonDark)
                            .testTag("player_play_pause_button")
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayPauseTransportGlyph(
                            isPlaying = state.isPlaying,
                            color = ImmersiveOrange,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(circleSize)
                            .clip(CircleShape)
                            .background(ImmersiveButtonDark)
                            .testTag("player_next_button")
                            .clickable(onClick = onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkipTransportGlyph(
                            isNext = true,
                            color = ImmersiveOrange,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RightActionCircle(
    highlightedOrange: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    iconContent: @Composable (Color) -> Unit,
) {
    val bgColor = if (highlightedOrange) ImmersiveOrange else ImmersiveRightCircleBg
    val iconColor = if (highlightedOrange) ImmersiveDeckBlack else ImmersiveOrange
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(bgColor)
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        iconContent(iconColor)
    }
}

@Composable
private fun ImmersiveProgressBar(
    positionSecs: Int,
    totalSecs: Int,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalSecs.coerceAtLeast(1)
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val liveFraction = (positionSecs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val fraction = draggingFraction ?: liveFraction
    val shownSecs = (fraction * safeTotal).toInt().coerceIn(0, safeTotal)

    val timeStyle = TextStyle(
        fontFamily = SchibstedGroteskFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        color = Color(0xFFA6A6A6),
        fontFeatureSettings = "tnum",
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeTotal) {
                detectTapGestures { offset ->
                    val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    onSeek((frac * safeTotal).toInt())
                }
            }
            .pointerInput(safeTotal) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        draggingFraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        draggingFraction = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        draggingFraction?.let { onSeek((it * safeTotal).toInt()) }
                        draggingFraction = null
                    },
                    onDragCancel = {
                        draggingFraction = null
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
        ) {
            val barH = 31.dp.toPx()
            val barTop = (size.height - barH) / 2f
            val corner = 6.5.dp.toPx()

            val barClip = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = barTop,
                        right = size.width,
                        bottom = barTop + barH,
                        cornerRadius = CornerRadius(corner, corner),
                    ),
                )
            }

            val thumbCenterX = (fraction * size.width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())

            // Outer rounded track + flat-edged filled elapsed portion inside clip
            clipPath(barClip) {
                drawRect(
                    color = ImmersiveBarTrack,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width, barH),
                )
                if (thumbCenterX > 0.5f) {
                    drawRect(
                        color = ImmersiveBarFill,
                        topLeft = Offset(0f, barTop),
                        size = Size(thumbCenterX, barH),
                    )
                }
            }

            // Crisp vertical orange marker line barely extending (~2.25dp) above and below the bar
            val lineW = 2.5.dp.toPx()
            val lineH = 35.5.dp.toPx()
            drawRoundRect(
                color = ImmersiveOrange,
                topLeft = Offset(thumbCenterX - lineW / 2f, (size.height - lineH) / 2f),
                size = Size(lineW, lineH),
                cornerRadius = CornerRadius(lineW / 2f, lineW / 2f),
            )

            // Plump vertical orange pill centered on the line
            val pillW = 8.dp.toPx()
            val pillH = 12.dp.toPx()
            drawRoundRect(
                color = ImmersiveOrange,
                topLeft = Offset(thumbCenterX - pillW / 2f, (size.height - pillH) / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW / 2f, pillW / 2f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = SpotiflyPalette.formatDuration(shownSecs),
                style = timeStyle,
            )
            Text(
                text = SpotiflyPalette.formatDuration(totalSecs),
                style = timeStyle,
            )
        }
    }
}

@Composable
private fun ShareGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f, h * 0.60f), strokeWidth = w * 0.095f, cap = StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.30f, h * 0.29f)
            lineTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.70f, h * 0.29f)
        }
        drawPath(arrow, color, style = stroke)
        val tray = Path().apply {
            moveTo(w * 0.28f, h * 0.42f)
            lineTo(w * 0.16f, h * 0.42f)
            lineTo(w * 0.16f, h * 0.86f)
            lineTo(w * 0.84f, h * 0.86f)
            lineTo(w * 0.84f, h * 0.42f)
            lineTo(w * 0.72f, h * 0.42f)
        }
        drawPath(tray, color, style = stroke)
    }
}

@Composable
private fun SlidersGlyph(
    color: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineW = w * 0.105f
        val r = w * 0.14f
        // Horizontal slider lines with ringed knobs (idle/unselected look, crisp visibility)
        drawLine(color, Offset(w * 0.10f, h * 0.33f), Offset(w * 0.90f, h * 0.33f), strokeWidth = lineW, cap = StrokeCap.Round)
        drawCircle(cutoutColor, radius = r, center = Offset(w * 0.36f, h * 0.33f))
        drawCircle(color, radius = r, center = Offset(w * 0.36f, h * 0.33f), style = Stroke(width = lineW))

        drawLine(color, Offset(w * 0.10f, h * 0.67f), Offset(w * 0.90f, h * 0.67f), strokeWidth = lineW, cap = StrokeCap.Round)
        drawCircle(cutoutColor, radius = r, center = Offset(w * 0.64f, h * 0.67f))
        drawCircle(color, radius = r, center = Offset(w * 0.64f, h * 0.67f), style = Stroke(width = lineW))
    }
}

@Composable
private fun LyricsSparkleGlyph(
    color: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.24f),
            size = Size(w * 0.68f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.15f, w * 0.15f),
        )
        drawLine(cutoutColor, Offset(w * 0.28f, h * 0.46f), Offset(w * 0.64f, h * 0.46f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        drawLine(cutoutColor, Offset(w * 0.28f, h * 0.62f), Offset(w * 0.50f, h * 0.62f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        val sx = w * 0.84f
        val sy = h * 0.18f
        val sr = w * 0.14f
        val sparkle = Path().apply {
            moveTo(sx, sy - sr)
            lineTo(sx + sr * 0.32f, sy - sr * 0.32f)
            lineTo(sx + sr, sy)
            lineTo(sx + sr * 0.32f, sy + sr * 0.32f)
            lineTo(sx, sy + sr)
            lineTo(sx - sr * 0.32f, sy + sr * 0.32f)
            lineTo(sx - sr, sy)
            lineTo(sx - sr * 0.32f, sy - sr * 0.32f)
            close()
        }
        drawPath(sparkle, color)
    }
}

@Composable
private fun CubeQueueGlyph(
    color: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = w * 0.42f
        val hex = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = cx + (r * kotlin.math.cos(angle)).toFloat()
                val y = cy + (r * kotlin.math.sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(hex, color)

        // Inner lower-right isometric face cutout matching the screenshot cube emblem
        val cornerCutout = Path().apply {
            moveTo(cx, cy)
            lineTo(cx + r * 0.72f, cy - r * 0.42f)
            lineTo(cx + r * 0.72f, cy + r * 0.42f)
            lineTo(cx, cy + r * 0.84f)
            close()
        }
        drawPath(cornerCutout, cutoutColor)

        // Small crisp center isometric mini-cube inside the cutout
        val mr = r * 0.38f
        val mx = cx + mr * 0.36f
        val my = cy + mr * 0.24f
        val miniCube = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = mx + (mr * kotlin.math.cos(angle)).toFloat()
                val y = my + (mr * kotlin.math.sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(miniCube, color)
    }
}

@Composable
private fun SkipTransportGlyph(isNext: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val barW = w * 0.145f
        val barH = h * 0.54f
        val barTop = (h - barH) / 2f
        val roundStroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (isNext) {
            val tri = Path().apply {
                moveTo(w * 0.22f, h * 0.27f)
                lineTo(w * 0.62f, h * 0.50f)
                lineTo(w * 0.22f, h * 0.73f)
                close()
            }
            drawPath(tri, color)
            drawPath(tri, color, style = roundStroke)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.69f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW * 0.45f, barW * 0.45f),
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.165f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW * 0.45f, barW * 0.45f),
            )
            val tri = Path().apply {
                moveTo(w * 0.78f, h * 0.27f)
                lineTo(w * 0.38f, h * 0.50f)
                lineTo(w * 0.78f, h * 0.73f)
                close()
            }
            drawPath(tri, color)
            drawPath(tri, color, style = roundStroke)
        }
    }
}

@Composable
private fun PlayPauseTransportGlyph(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (isPlaying) {
            val barW = w * 0.24f
            val barH = h * 0.64f
            val barTop = (h - barH) / 2f
            val corner = barW * 0.35f
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.21f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.55f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(corner, corner),
            )
        } else {
            val tri = Path().apply {
                moveTo(w * 0.28f, h * 0.22f)
                lineTo(w * 0.78f, h * 0.50f)
                lineTo(w * 0.28f, h * 0.78f)
                close()
            }
            drawPath(tri, color)
            drawPath(
                tri,
                color,
                style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
