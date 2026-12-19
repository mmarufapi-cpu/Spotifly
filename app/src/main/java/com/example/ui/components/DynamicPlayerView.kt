package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Size as CoilSize
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.model.Track
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class DynamicPanel {
    NONE,
    LYRICS,
    QUEUE,
}

internal data class SongDynamicColors(
    val baseDark: Color,
    val glassCard: Color,
    val thumbAccent: Color,
    val glowAccent: Color,
)

@Composable
fun DynamicPlayerView(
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
    var activePanel by remember(currentTrack.id) { mutableStateOf(DynamicPanel.NONE) }

    val extracted = rememberSongDynamicColors(
        context = context,
        thumbnailUrl = currentTrack.thumbnailUrl,
        fallbackTint = currentTrack.tint,
    )

    val baseDark by animateColorAsState(
        targetValue = extracted.baseDark,
        animationSpec = tween(550),
        label = "dynamicBaseDark",
    )
    val glassCard by animateColorAsState(
        targetValue = extracted.glassCard,
        animationSpec = tween(550),
        label = "dynamicGlassCard",
    )
    val thumbAccent by animateColorAsState(
        targetValue = extracted.thumbAccent,
        animationSpec = tween(550),
        label = "dynamicThumbAccent",
    )

    LaunchedEffect(activePanel, currentTrack.id) {
        if (activePanel == DynamicPanel.LYRICS) {
            onLoadLyrics()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseDark)
            .then(if (activePanel == DynamicPanel.NONE) dragModifier else Modifier),
    ) {
        // Full-bleed song artwork background (swipe left/right above controls to skip)
        TrackArtwork(
            thumbnailUrl = currentTrack.thumbnailUrl,
            contentDescription = currentTrack.title,
            modifier = Modifier
                .fillMaxSize()
                .trackSwipeToSkip(
                    enabled = activePanel == DynamicPanel.NONE,
                    trackCount = state.tracks.size,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    maxVisualShift = 18.dp,
                    tiltDegrees = 0f,
                ),
        )

        // Smooth song-colored atmospheric gradient top + bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to baseDark.copy(alpha = 0.28f),
                        0.16f to Color.Transparent,
                        0.40f to Color.Transparent,
                        0.60f to baseDark.copy(alpha = 0.70f),
                        0.76f to baseDark.copy(alpha = 0.93f),
                        1.00f to baseDark,
                    ),
                ),
        )

        // Interactive Lyrics / Queue + Audio Controls overlay
        AnimatedVisibility(
            visible = activePanel != DynamicPanel.NONE,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(baseDark.copy(alpha = 0.88f))
                    .statusBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 74.dp, bottom = 290.dp),
            ) {
                when (activePanel) {
                    DynamicPanel.LYRICS -> {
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
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
                            )
                            when {
                                state.isLoadingLyrics -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color.White,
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
                                            lineHeight = 29.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.94f),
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
                                                color = Color.White.copy(alpha = 0.68f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color.White.copy(alpha = 0.14f))
                                                    .testTag("dynamic_lyrics_retry_button")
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

                    DynamicPanel.QUEUE -> {
                        val n = state.tracks.size
                        val upNext = if (n <= 1) {
                            emptyList()
                        } else {
                            (1 until n).map { d -> state.tracks[(state.currentTrackIndex + d) % n] }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.player_up_next),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (state.repeat) Color.White else glassCard.copy(alpha = 0.85f))
                                        .testTag("dynamic_repeat_button")
                                        .clickable(onClick = onToggleRepeat)
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Repeat,
                                            contentDescription = null,
                                            tint = if (state.repeat) baseDark else Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (state.repeat) "Repeat on" else "Repeat",
                                            color = if (state.repeat) baseDark else Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Slider(
                                    value = state.volume.toFloat(),
                                    onValueChange = { onVolumeChange(it.toInt()) },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dynamic_volume_slider"),
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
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
                                                .testTag("dynamic_queue_track_${track.id}")
                                                .clickable {
                                                    onPlayTrack(track.id)
                                                    activePanel = DynamicPanel.NONE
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

                    DynamicPanel.NONE -> Unit
                }
            }
        }

        // Main foreground layout: Top bar + bottom song-colored deck
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: "Music" + Down Chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Music",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = Color.White,
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("player_close_handle")
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // Bottom song-colored deck matching screenshot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (activePanel == DynamicPanel.NONE) {
                    if (!state.playerError.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(baseDark.copy(alpha = 0.78f))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = state.playerError,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.requiresYouTubeSignIn) {
                                    Button(
                                        onClick = onOpenYouTubeSignIn,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = baseDark,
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
                        }
                    } else if (state.isPlaying && state.isBuffering) {
                        Text(
                            text = "Loading audio...",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }

                // Centered Title + Artist flanked by Lyrics bubble (left) and Heart (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val lyricsOpen = activePanel == DynamicPanel.LYRICS
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (lyricsOpen) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                            .testTag("dynamic_lyrics_button")
                            .clickable {
                                activePanel = if (lyricsOpen) DynamicPanel.NONE else DynamicPanel.LYRICS
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        LyricsBubbleGlyph(
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = currentTrack.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentTrack.artist,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("player_like_button")
                            .clickable(onClick = onToggleLike),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isLiked) {
                                stringResource(R.string.player_remove_fav)
                            } else {
                                stringResource(R.string.player_add_fav)
                            },
                            tint = if (isLiked) thumbAccent else Color.White,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                var scrubPreviewSecs by remember(currentTrack.id) { mutableStateOf<Int?>(null) }

                // Center-pinned tape scrubber: orange needle stays fixed in the center while the line scrolls behind it
                DynamicLineScrubber(
                    positionSecs = state.positionSecs,
                    totalSecs = totalSecs,
                    thumbColor = thumbAccent,
                    onScrubPreview = { scrubPreviewSecs = it },
                    onSeek = onSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_seek_slider"),
                )

                // Elapsed time (left), Audio/Queue button (center), Total duration (right)
                val timeStyle = TextStyle(
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    fontFeatureSettings = "tnum",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatElapsedPadded(scrubPreviewSecs ?: state.positionSecs),
                        style = timeStyle,
                    )

                    val queueOpen = activePanel == DynamicPanel.QUEUE
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (queueOpen) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                            .testTag("dynamic_queue_button")
                            .clickable {
                                activePanel = if (queueOpen) DynamicPanel.NONE else DynamicPanel.QUEUE
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (queueOpen) Icons.AutoMirrored.Filled.QueueMusic else Icons.Filled.Headphones,
                            contentDescription = stringResource(R.string.player_up_next),
                            tint = Color.White.copy(alpha = if (queueOpen) 0.92f else 0.50f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (queueOpen) "Close queue" else "Up next",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = if (queueOpen) 0.92f else 0.50f),
                        )
                    }

                    Text(
                        text = SpotiflyPalette.formatDuration(totalSecs),
                        style = timeStyle,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3 Large Rounded-Square Song-Tinted Glass Cards (Rewind / Pause-Play / Forward)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DynamicTransportCard(
                        containerColor = glassCard,
                        contentDescription = stringResource(R.string.action_previous_song),
                        testTag = "player_prev_button",
                        onClick = onPrevious,
                        modifier = Modifier.weight(1f),
                    ) {
                        DoubleChevronTransportGlyph(
                            isNext = false,
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    DynamicTransportCard(
                        containerColor = glassCard,
                        contentDescription = if (state.isPlaying) {
                            stringResource(R.string.action_pause_song)
                        } else {
                            stringResource(R.string.action_play_song)
                        },
                        testTag = "player_play_pause_button",
                        onClick = onTogglePlayPause,
                        modifier = Modifier.weight(1f),
                    ) {
                        DynamicPlayPauseGlyph(
                            isPlaying = state.isPlaying,
                            color = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    DynamicTransportCard(
                        containerColor = glassCard,
                        contentDescription = stringResource(R.string.action_next_song),
                        testTag = "player_next_button",
                        onClick = onNext,
                        modifier = Modifier.weight(1f),
                    ) {
                        DoubleChevronTransportGlyph(
                            isNext = true,
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicTransportCard(
    containerColor: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(98.dp)
            .clip(shape)
            .background(containerColor.copy(alpha = 0.72f))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), shape)
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DynamicLineScrubber(
    positionSecs: Int,
    totalSecs: Int,
    thumbColor: Color,
    onScrubPreview: (Int?) -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalSecs.coerceAtLeast(1)
    val trackScale = 1.9f
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var draggingFraction by remember { mutableStateOf<Float?>(null) }

    val liveFraction = (positionSecs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val animatedLiveFraction by animateFloatAsState(
        targetValue = liveFraction,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "dynamicScrubberLiveFraction",
    )
    val activeFraction = draggingFraction ?: animatedLiveFraction
    val latestFraction by rememberUpdatedState(activeFraction)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnPreview by rememberUpdatedState(onScrubPreview)

    Box(
        modifier = modifier
            .height(48.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeTotal) {
                detectTapGestures { offset ->
                    val totalTrackPx = (barWidthPx * trackScale).coerceAtLeast(1f)
                    val deltaFraction = (offset.x - barWidthPx / 2f) / totalTrackPx
                    val target = (latestFraction + deltaFraction).coerceIn(0f, 1f)
                    latestOnSeek((target * safeTotal).toInt())
                }
            }
            .pointerInput(safeTotal) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        draggingFraction = latestFraction
                        latestOnPreview((latestFraction * safeTotal).toInt())
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val totalTrackPx = (barWidthPx * trackScale).coerceAtLeast(1f)
                        val base = draggingFraction ?: latestFraction
                        val next = (base - dragAmount / totalTrackPx).coerceIn(0f, 1f)
                        draggingFraction = next
                        latestOnPreview((next * safeTotal).toInt())
                    },
                    onDragEnd = {
                        draggingFraction?.let { latestOnSeek((it * safeTotal).toInt()) }
                        draggingFraction = null
                        latestOnPreview(null)
                    },
                    onDragCancel = {
                        draggingFraction = null
                        latestOnPreview(null)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
        ) {
            val centerX = size.width / 2f
            val totalTrackWidth = size.width * trackScale
            val trackStartX = centerX - activeFraction * totalTrackWidth
            val trackEndX = trackStartX + totalTrackWidth
            val trackH = 3.4.dp.toPx()
            val trackTop = (size.height - trackH) / 2f

            clipRect {
                val trackClip = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = trackStartX,
                            top = trackTop,
                            right = trackEndX,
                            bottom = trackTop + trackH,
                            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                        ),
                    )
                }

                // Draw moving horizontal track behind the fixed center orange pill
                clipPath(trackClip) {
                    val leftEnd = centerX.coerceAtMost(trackEndX)
                    val leftW = (leftEnd - trackStartX).coerceAtLeast(0f)
                    if (leftW > 0.5f) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.25f),
                            topLeft = Offset(trackStartX, trackTop),
                            size = Size(leftW, trackH),
                        )
                    }

                    val rightStart = centerX.coerceAtLeast(trackStartX)
                    val rightW = (trackEndX - rightStart).coerceAtLeast(0f)
                    if (rightW > 0.5f) {
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(rightStart, trackTop),
                            size = Size(rightW, trackH),
                        )
                    }
                }

                // Vertical orange/accent marker pill ALWAYS fixed at exact horizontal center
                val pillW = 3.8.dp.toPx()
                val pillH = 14.dp.toPx()
                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(centerX - pillW / 2f, (size.height - pillH) / 2f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillW / 2f, pillW / 2f),
                )
            }
        }
    }
}

@Composable
private fun LyricsBubbleGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bubble = Path().apply {
            moveTo(w * 0.20f, h * 0.14f)
            lineTo(w * 0.80f, h * 0.14f)
            quadraticTo(w * 0.90f, h * 0.14f, w * 0.90f, h * 0.25f)
            lineTo(w * 0.90f, h * 0.65f)
            quadraticTo(w * 0.90f, h * 0.76f, w * 0.80f, h * 0.76f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.22f, h * 0.90f)
            lineTo(w * 0.24f, h * 0.76f)
            lineTo(w * 0.20f, h * 0.76f)
            quadraticTo(w * 0.10f, h * 0.76f, w * 0.10f, h * 0.65f)
            lineTo(w * 0.10f, h * 0.25f)
            quadraticTo(w * 0.10f, h * 0.14f, w * 0.20f, h * 0.14f)
            close()
        }
        drawPath(bubble, color, style = stroke)
        drawLine(color, Offset(w * 0.28f, h * 0.34f), Offset(w * 0.72f, h * 0.34f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.28f, h * 0.48f), Offset(w * 0.72f, h * 0.48f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.28f, h * 0.62f), Offset(w * 0.54f, h * 0.62f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}

@Composable
private fun DoubleChevronTransportGlyph(isNext: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val roundStroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (isNext) {
            val leftTri = Path().apply {
                moveTo(w * 0.12f, h * 0.26f)
                lineTo(w * 0.50f, h * 0.50f)
                lineTo(w * 0.12f, h * 0.74f)
                close()
            }
            val rightTri = Path().apply {
                moveTo(w * 0.52f, h * 0.26f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(w * 0.52f, h * 0.74f)
                close()
            }
            drawPath(leftTri, color)
            drawPath(leftTri, color, style = roundStroke)
            drawPath(rightTri, color)
            drawPath(rightTri, color, style = roundStroke)
        } else {
            val leftTri = Path().apply {
                moveTo(w * 0.48f, h * 0.26f)
                lineTo(w * 0.10f, h * 0.50f)
                lineTo(w * 0.48f, h * 0.74f)
                close()
            }
            val rightTri = Path().apply {
                moveTo(w * 0.88f, h * 0.26f)
                lineTo(w * 0.50f, h * 0.50f)
                lineTo(w * 0.88f, h * 0.74f)
                close()
            }
            drawPath(leftTri, color)
            drawPath(leftTri, color, style = roundStroke)
            drawPath(rightTri, color)
            drawPath(rightTri, color, style = roundStroke)
        }
    }
}

@Composable
private fun DynamicPlayPauseGlyph(isPlaying: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (isPlaying) {
            val barW = w * 0.22f
            val barH = h * 0.62f
            val barTop = (h - barH) / 2f
            val corner = barW * 0.38f
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.22f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.56f, barTop),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(corner, corner),
            )
        } else {
            val tri = Path().apply {
                moveTo(w * 0.28f, h * 0.20f)
                lineTo(w * 0.80f, h * 0.50f)
                lineTo(w * 0.28f, h * 0.80f)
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

private fun formatElapsedPadded(totalSecs: Int): String {
    val safe = totalSecs.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

@Composable
internal fun rememberSongDynamicColors(
    context: Context,
    thumbnailUrl: String,
    fallbackTint: Color,
): SongDynamicColors {
    val defaultColors = remember(fallbackTint) { colorsFromSeed(fallbackTint) }
    var colors by remember(thumbnailUrl, fallbackTint) { mutableStateOf(defaultColors) }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl.isBlank()) {
            colors = defaultColors
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.IO) {
            val candidates = buildThumbnailCandidates(thumbnailUrl)
            var bitmap: Bitmap? = null
            for (url in candidates) {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(CoilSize(48, 48))
                    .allowHardware(false)
                    .build()
                val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                if (result is SuccessResult) {
                    bitmap = runCatching {
                        result.drawable.toBitmap(width = 48, height = 48, config = Bitmap.Config.ARGB_8888)
                    }.getOrNull()
                    if (bitmap != null) break
                }
            }
            if (bitmap != null) {
                extractDominantSongColors(bitmap, defaultColors)
            } else {
                defaultColors
            }
        }
        colors = sampled
    }

    return colors
}

private fun colorsFromSeed(seed: Color): SongDynamicColors {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seed.toArgb(), hsv)
    val hue = if (hsv[1] < 0.08f) 214f else hsv[0]
    val sat = if (hsv[1] < 0.08f) 0.48f else (hsv[1] * 1.4f).coerceIn(0.32f, 0.72f)
    val isGray = hsv[1] < 0.08f
    return SongDynamicColors(
        baseDark = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.30f, 0.75f), 0.14f))),
        glassCard = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (sat * 0.80f).coerceIn(0.24f, 0.56f), 0.24f))),
        thumbAccent = if (hue in 0f..38f || hue >= 338f) Color(0xFFFFD166) else Color(0xFFFF6E2E),
        glowAccent = if (isGray) {
            Color(0xFFD8D8DE)
        } else {
            Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.55f, 0.88f), 0.92f)))
        },
    )
}

private fun extractDominantSongColors(bitmap: Bitmap, fallback: SongDynamicColors): SongDynamicColors {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return fallback

    val bucketWeights = FloatArray(24)
    val bucketR = FloatArray(24)
    val bucketG = FloatArray(24)
    val bucketB = FloatArray(24)

    var avgR = 0f
    var avgG = 0f
    var avgB = 0f
    var totalWeight = 0f

    val hsv = FloatArray(3)
    for (y in 0 until h) {
        // Weight the lower/middle parts slightly more so the gradient blends naturally
        val yWeight = if (y >= h / 2) 1.35f else 0.90f
        for (x in 0 until w) {
            val pixel = bitmap.getPixel(x, y)
            val a = (pixel ushr 24) and 0xFF
            if (a < 180) continue

            val r = ((pixel ushr 16) and 0xFF).toFloat()
            val g = ((pixel ushr 8) and 0xFF).toFloat()
            val b = (pixel and 0xFF).toFloat()
            android.graphics.Color.colorToHSV(pixel, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]

            avgR += r * yWeight
            avgG += g * yWeight
            avgB += b * yWeight
            totalWeight += yWeight

            if (sat >= 0.14f && value in 0.10f..0.96f) {
                val bucket = ((hue / 15f).toInt()).coerceIn(0, 23)
                val chromaWeight = (0.35f + sat * 1.5f) * (0.4f + value * 0.7f) * yWeight
                bucketWeights[bucket] += chromaWeight
                bucketR[bucket] += r * chromaWeight
                bucketG[bucket] += g * chromaWeight
                bucketB[bucket] += b * chromaWeight
            }
        }
    }

    var bestBucket = -1
    var bestWeight = 0f
    for (i in 0 until 24) {
        if (bucketWeights[i] > bestWeight) {
            bestWeight = bucketWeights[i]
            bestBucket = i
        }
    }

    val dominantArgb = if (bestBucket >= 0 && bestWeight > 0f) {
        val rr = (bucketR[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val gg = (bucketG[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val bb = (bucketB[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        android.graphics.Color.rgb(rr, gg, bb)
    } else if (totalWeight > 0f) {
        val rr = (avgR / totalWeight).toInt().coerceIn(0, 255)
        val gg = (avgG / totalWeight).toInt().coerceIn(0, 255)
        val bb = (avgB / totalWeight).toInt().coerceIn(0, 255)
        android.graphics.Color.rgb(rr, gg, bb)
    } else {
        return fallback
    }

    android.graphics.Color.colorToHSV(dominantArgb, hsv)
    val hue = hsv[0]
    val sat = hsv[1]
    val valOrig = hsv[2]

    val isGrayscale = sat < 0.10f
    val baseSat = if (isGrayscale) 0.06f else (sat * 0.92f).coerceIn(0.30f, 0.76f)
    val baseVal = (valOrig * 0.34f).coerceIn(0.08f, 0.18f)
    val cardSat = if (isGrayscale) 0.08f else (sat * 0.76f).coerceIn(0.24f, 0.58f)
    val cardVal = (valOrig * 0.52f).coerceIn(0.18f, 0.30f)

    val baseDark = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, baseSat, baseVal)))
    val glassCard = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, cardSat, cardVal)))
    val thumbAccent = if (!isGrayscale && (hue in 0f..36f || hue >= 338f)) {
        Color(0xFFFFD166)
    } else {
        Color(0xFFFF6E2E)
    }

    val glowAccent = if (isGrayscale) {
        Color(0xFFD8D8DE)
    } else {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (sat * 1.15f).coerceIn(0.52f, 0.90f), 0.94f)))
    }

    return SongDynamicColors(
        baseDark = baseDark,
        glassCard = glassCard,
        thumbAccent = thumbAccent,
        glowAccent = glowAccent,
    )
}
