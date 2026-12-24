package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PlayerStyle
import com.example.model.PlayerSubView
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyPlayerSub
import kotlinx.coroutines.launch

@Composable
fun NowPlayingSheet(
    state: SpotiflyUiState,
    onClose: () -> Unit,
    onPlayTrack: (String) -> Unit,
    onToggleLike: () -> Unit,
    onSeek: (Int) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onToggleSubView: (PlayerSubView) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onLoadLyrics: () -> Unit,
    onToggleDownload: () -> Unit = {},
    onOpenYouTubeSignIn: () -> Unit,
    onRetryPlayback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentTrack = state.tracks.getOrNull(state.currentTrackIndex) ?: return
    val isLiked = currentTrack.id in state.likedTrackIds
    val totalSecs = (if (state.actualDurationSecs > 0) state.actualDurationSecs else currentTrack.secs).coerceAtLeast(1)
    val sheetBg by animateColorAsState(
        targetValue = currentTrack.tint,
        animationSpec = tween(400),
        label = "playerBg",
    )

    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }

    LaunchedEffect(Unit) {
        offsetY.snapTo(0f)
    }

    val sheetDragState = rememberDraggableState { delta ->
        scope.launch {
            val next = (offsetY.value + delta).coerceAtLeast(0f)
            offsetY.snapTo(next)
        }
    }

    val onDragStopped: suspend kotlinx.coroutines.CoroutineScope.(Float) -> Unit = { velocity ->
        if (offsetY.value > dismissThresholdPx || velocity > 900f) {
            onClose()
        } else {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val sheetDragModifier = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = sheetDragState,
        onDragStopped = onDragStopped,
    )

    // Absorb background taps so touches inside any player style can never leak to screens beneath (e.g. Settings style picker).
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { translationY = offsetY.value }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
    if (state.settings.playerStyle == PlayerStyle.IMMERSIVE_DARK) {
        ImmersivePlayerView(
            state = state,
            currentTrack = currentTrack,
            totalSecs = totalSecs,
            onClose = onClose,
            onPlayTrack = onPlayTrack,
            onToggleLike = onToggleLike,
            onSeek = onSeek,
            onPrevious = onPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onVolumeChange = onVolumeChange,
            onToggleRepeat = onToggleRepeat,
            onLoadLyrics = onLoadLyrics,
            onOpenYouTubeSignIn = onOpenYouTubeSignIn,
            onRetryPlayback = onRetryPlayback,
            dragModifier = sheetDragModifier,
            modifier = Modifier.fillMaxSize(),
        )
        return@Box
    }

    if (state.settings.playerStyle == PlayerStyle.DYNAMIC_COLOR) {
        DynamicPlayerView(
            state = state,
            currentTrack = currentTrack,
            totalSecs = totalSecs,
            onClose = onClose,
            onPlayTrack = onPlayTrack,
            onToggleLike = onToggleLike,
            onSeek = onSeek,
            onPrevious = onPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onVolumeChange = onVolumeChange,
            onToggleRepeat = onToggleRepeat,
            onLoadLyrics = onLoadLyrics,
            onOpenYouTubeSignIn = onOpenYouTubeSignIn,
            onRetryPlayback = onRetryPlayback,
            dragModifier = sheetDragModifier,
            modifier = Modifier.fillMaxSize(),
        )
        return@Box
    }

    if (state.settings.playerStyle != PlayerStyle.CLASSIC) {
        val styledParams = StyledPlayerParams(
            state = state,
            currentTrack = currentTrack,
            totalSecs = totalSecs,
            onClose = onClose,
            onPlayTrack = onPlayTrack,
            onToggleLike = onToggleLike,
            onSeek = onSeek,
            onPrevious = onPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNext = onNext,
            onVolumeChange = onVolumeChange,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onLoadLyrics = onLoadLyrics,
            onOpenYouTubeSignIn = onOpenYouTubeSignIn,
            onRetryPlayback = onRetryPlayback,
            dragModifier = sheetDragModifier,
        )
        val styleModifier = Modifier.fillMaxSize()
        when (state.settings.playerStyle) {
            PlayerStyle.ARC_LYRICS -> ArcLyricsPlayerView(styledParams, styleModifier)
            PlayerStyle.RED_WAVE -> RedWavePlayerView(styledParams, styleModifier)
            PlayerStyle.NEON_CARD -> NeonCardPlayerView(styledParams, styleModifier)
            PlayerStyle.BOTANICAL -> BotanicalPlayerView(styledParams, styleModifier)
            PlayerStyle.LIGHT_ARC -> LightArcPlayerView(styledParams, styleModifier)
            PlayerStyle.LIME_BLUR -> LimeBlurPlayerView(styledParams, styleModifier)
            PlayerStyle.VINYL_MINIMAL -> VinylMinimalPlayerView(styledParams, styleModifier)
            PlayerStyle.NEO_BRUTAL -> NeoBrutalPlayerView(styledParams, styleModifier)
            PlayerStyle.CLEAN_LIGHT -> CleanLightPlayerView(styledParams, styleModifier)
            PlayerStyle.PAPER_VINYL -> PaperVinylPlayerView(styledParams, styleModifier)
            PlayerStyle.BENTO_CREAM -> BentoCreamPlayerView(styledParams, styleModifier)
            PlayerStyle.SCALLOP_MONO -> ScallopMonoPlayerView(styledParams, styleModifier)
            PlayerStyle.BLUR_FADE -> BlurFadePlayerView(styledParams, styleModifier)
            PlayerStyle.FROSTED_CD -> FrostedCdPlayerView(styledParams, styleModifier)
            PlayerStyle.TURNTABLE_3D -> TurntablePlayerView(styledParams, styleModifier)
            PlayerStyle.RETRO_RADIO -> RetroRadioPlayerView(styledParams, styleModifier)
            PlayerStyle.IPOD_WHEEL -> IpodWheelPlayerView(styledParams, styleModifier)
            PlayerStyle.VINYL_PICKER -> VinylPickerPlayerView(styledParams, styleModifier)
            else -> Unit
        }
        return@Box
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(sheetBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 28.dp, end = 28.dp, bottom = 24.dp),
    ) {
        // Drag handle + minimalist offline download button
        val isDownloaded = state.offlineTracks.any { it.videoId == currentTrack.videoId }
        val dlPct = state.downloadingProgress[currentTrack.videoId]
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("player_close_handle")
                .then(sheetDragModifier)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 40.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.Black.copy(alpha = 0.22f)),
            )
            IconButton(
                onClick = onToggleDownload,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .testTag("player_download_button"),
            ) {
                when {
                    dlPct != null -> CircularProgressIndicator(
                        progress = { (dlPct / 100f).coerceIn(0.05f, 1f) },
                        color = SpotiflyInk,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    isDownloaded -> Icon(
                        imageVector = Icons.Filled.DownloadDone,
                        contentDescription = "Remove offline download",
                        tint = SpotiflyInk,
                        modifier = Modifier.size(22.dp),
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Download for offline",
                        tint = SpotiflyInk,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        // Main center viewport (Art / Queue / Track Info)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(
                    if (state.playerSubView != PlayerSubView.QUEUE) {
                        sheetDragModifier
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = state.playerSubView,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "playerSubView",
            ) { subView ->
                when (subView) {
                    PlayerSubView.ART -> {
                        val artScale by animateFloatAsState(
                            targetValue = if (state.isPlaying) 1f else 0.8f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                            label = "artScale",
                        )
                        val artElevation by animateDpAsState(
                            targetValue = if (state.isPlaying) 18.dp else 6.dp,
                            animationSpec = tween(350),
                            label = "artShadow",
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .trackSwipeToSkip(
                                    enabled = true,
                                    trackCount = state.tracks.size,
                                    onPrevious = onPrevious,
                                    onNext = onNext,
                                    maxVisualShift = 56.dp,
                                    tiltDegrees = 3.5f,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            TrackArtwork(
                                thumbnailUrl = currentTrack.thumbnailUrl,
                                contentDescription = currentTrack.title,
                                modifier = Modifier
                                    .sizeIn(maxWidth = 334.dp, maxHeight = 334.dp)
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .shadow(artElevation, RoundedCornerShape(12.dp))
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }

                    PlayerSubView.QUEUE -> {
                        val n = state.tracks.size
                        val upNext = if (n <= 1) {
                            emptyList()
                        } else {
                            (1 until n).map { d ->
                                state.tracks[(state.currentTrackIndex + d) % n]
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = stringResource(R.string.player_up_next),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyInk,
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                            )
                            if (upNext.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "No more songs in queue",
                                        fontSize = 15.sp,
                                        color = SpotiflyPlayerSub,
                                    )
                                }
                            } else {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(upNext, key = { it.id }) { track ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .testTag("queue_track_${track.id}")
                                                .clickable { onPlayTrack(track.id) }
                                                .padding(vertical = 7.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            TrackArtwork(
                                                thumbnailUrl = track.thumbnailUrl,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = track.title,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = SpotiflyInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = track.artist,
                                                    fontSize = 14.sp,
                                                    color = SpotiflyPlayerSub,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = SpotiflyPalette.formatDuration(track.secs),
                                                fontSize = 14.sp,
                                                color = SpotiflyPlayerSub,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerSubView.LYRICS -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = if (state.currentLyrics.isNullOrBlank()) Arrangement.Center else Arrangement.Top,
                        ) {
                            Text(
                                text = currentTrack.title,
                                fontSize = 24.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = currentTrack.artist,
                                fontSize = 15.sp,
                                color = SpotiflyPlayerSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            when {
                                state.isLoadingLyrics -> {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = SpotiflyInk,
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
                                            color = SpotiflyInk.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                else -> {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.Start,
                                    ) {
                                        Text(
                                            text = "Lyrics not available for this track.",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.Black.copy(alpha = 0.55f),
                                        )
                                        OutlinedButton(
                                            onClick = onLoadLyrics,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("classic_lyrics_retry_button"),
                                        ) {
                                            Text(
                                                text = "Retry",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SpotiflyInk,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Controls block
        Column(modifier = Modifier.fillMaxWidth().then(sheetDragModifier)) {
            if (!state.playerError.isNullOrBlank()) {
                Text(
                    text = state.playerError,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    if (state.requiresYouTubeSignIn) {
                        Button(
                            onClick = onOpenYouTubeSignIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotiflyInk,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("player_youtube_signin_button"),
                        ) {
                            Text("Sign in to YouTube", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onRetryPlayback,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("player_retry_button"),
                    ) {
                        Text("Retry", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SpotiflyInk)
                    }
                }
            } else if (state.isPlaying && state.isBuffering) {
                Text(
                    text = "Loading audio...",
                    fontSize = 12.sp,
                    color = SpotiflyPlayerSub,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentTrack.title,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = SpotiflyInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = currentTrack.artist,
                        fontSize = 17.sp,
                        color = SpotiflyPlayerSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("player_like_button"),
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isLiked) {
                            stringResource(R.string.player_remove_fav)
                        } else {
                            stringResource(R.string.player_add_fav)
                        },
                        tint = if (isLiked) SpotiflyAccent else SpotiflyInk,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Slider(
                value = state.positionSecs.toFloat().coerceIn(0f, totalSecs.toFloat()),
                onValueChange = { onSeek(it.toInt()) },
                valueRange = 0f..totalSecs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = SpotiflyInk,
                    activeTrackColor = SpotiflyInk,
                    inactiveTrackColor = Color.Black.copy(alpha = 0.16f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("player_seek_slider"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val timeStyle = TextStyle(
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 13.sp,
                    color = SpotiflyPlayerSub,
                    fontFeatureSettings = "tnum",
                )
                Text(
                    text = SpotiflyPalette.formatDuration(state.positionSecs),
                    style = timeStyle,
                )
                Text(
                    text = "-" + SpotiflyPalette.formatDuration((totalSecs - state.positionSecs).coerceAtLeast(0)),
                    style = timeStyle,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("player_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.FastRewind,
                        contentDescription = stringResource(R.string.action_previous_song),
                        tint = SpotiflyInk,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Spacer(modifier = Modifier.size(32.dp))
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("player_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) {
                            stringResource(R.string.action_pause_song)
                        } else {
                            stringResource(R.string.action_play_song)
                        },
                        tint = SpotiflyInk,
                        modifier = Modifier.size(56.dp),
                    )
                }
                Spacer(modifier = Modifier.size(32.dp))
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("player_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = stringResource(R.string.action_next_song),
                        tint = SpotiflyInk,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                    contentDescription = null,
                    tint = SpotiflyPlayerSub,
                    modifier = Modifier.size(18.dp),
                )
                Slider(
                    value = state.volume.toFloat(),
                    onValueChange = { onVolumeChange(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = SpotiflyInk,
                        activeTrackColor = SpotiflyInk,
                        inactiveTrackColor = Color.Black.copy(alpha = 0.16f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_volume_slider"),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = SpotiflyPlayerSub,
                    modifier = Modifier.size(20.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerModeButton(
                    active = state.playerSubView == PlayerSubView.LYRICS,
                    icon = Icons.Filled.ChatBubbleOutline,
                    contentDescription = stringResource(R.string.player_lyrics),
                    onClick = { onToggleSubView(PlayerSubView.LYRICS) },
                    testTag = "player_lyrics_button",
                )
                PlayerModeButton(
                    active = state.repeat,
                    icon = Icons.Filled.Repeat,
                    contentDescription = stringResource(R.string.player_repeat),
                    onClick = onToggleRepeat,
                    testTag = "player_repeat_button",
                )
                PlayerModeButton(
                    active = state.playerSubView == PlayerSubView.QUEUE,
                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = stringResource(R.string.player_up_next),
                    onClick = { onToggleSubView(PlayerSubView.QUEUE) },
                    testTag = "player_queue_button",
                )
            }
        }
    }
    }
}

@Composable
private fun PlayerModeButton(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) Color.Black.copy(alpha = 0.09f) else Color.Transparent)
            .testTag(testTag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = SpotiflyInk,
            modifier = Modifier.size(24.dp),
        )
    }
}
