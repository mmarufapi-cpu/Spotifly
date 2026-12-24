package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.AppScreen
import com.example.model.Track
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyDivider
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySurface
import java.io.File

val PROFILE_AVATAR_RES = listOf(
    R.drawable.avatar_1,
    R.drawable.avatar_2,
    R.drawable.avatar_3,
    R.drawable.avatar_4,
    R.drawable.avatar_5,
    R.drawable.avatar_6,
    R.drawable.avatar_7,
    R.drawable.avatar_8,
    R.drawable.avatar_9,
)

@Composable
fun UserAvatarCircle(
    avatarIndex: Int,
    customAvatarUri: String,
    size: Dp,
    contentDescription: String? = "Profile",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customFile = remember(customAvatarUri) {
        if (customAvatarUri.isNotBlank()) File(customAvatarUri).takeIf { it.exists() && it.length() > 0L } else null
    }
    val presetRes = PROFILE_AVATAR_RES.getOrNull(avatarIndex)

    when {
        customFile != null -> {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(customFile)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(SpotiflySurface),
            )
        }
        presetRes != null -> {
            Image(
                painter = painterResource(id = presetRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(SpotiflySurface),
            )
        }
        else -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(SpotiflySurface)
                    .border(1.dp, SpotiflyDivider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = contentDescription,
                    tint = SpotiflyGrey,
                    modifier = Modifier.size(size * 0.54f),
                )
            }
        }
    }
}

@Composable
fun TopScreenHeader(
    title: String,
    onSettingsClick: () -> Unit,
    avatarIndex: Int = -1,
    customAvatarUri: String = "",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = SpotiflyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_avatar_button")
                .clip(CircleShape)
                .clickable(onClick = onSettingsClick),
            contentAlignment = Alignment.CenterEnd,
        ) {
            UserAvatarCircle(
                avatarIndex = avatarIndex,
                customAvatarUri = customAvatarUri,
                size = 42.dp,
                contentDescription = stringResource(R.string.title_settings),
            )
        }
    }
}

@Composable
fun EmptyImportState(
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(SpotiflySurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = SpotiflyInk,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.import_empty_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = SpotiflyInk,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.import_empty_subtitle),
            fontSize = 14.sp,
            color = SpotiflyGrey,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onImportClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = SpotiflyInk,
                contentColor = SpotiflyOnInk,
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("empty_import_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.explore_music_button),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun LibraryTabStrip(
    currentScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(
        AppScreen.PLAYLISTS to stringResource(R.string.title_playlists),
        AppScreen.ARTISTS to stringResource(R.string.title_artists),
        AppScreen.ALBUMS to stringResource(R.string.title_albums),
        AppScreen.SONGS to stringResource(R.string.title_songs),
        AppScreen.DOWNLOADS to stringResource(R.string.title_offline),
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            tabs.forEach { (screen, label) ->
                val selected = currentScreen == screen
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("library_tab_${screen.name.lowercase()}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectScreen(screen) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.height(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) SpotiflyInk else SpotiflyGrey,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(3.dp)
                            .background(if (selected) SpotiflyAccent else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
    }
}

@Composable
fun EqualizerOverlay(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val scales = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eq")
        val b1 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(480, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq1",
        )
        val b2 by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(380, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq2",
        )
        val b3 by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(580, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq3",
        )
        listOf(b1, b2, b3)
    } else {
        listOf(0.45f, 0.7f, 0.55f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            scales.forEach { scale ->
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(20.dp)
                        .graphicsLayer {
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showEqualizer: Boolean = false,
    showBottomDivider: Boolean = false,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .testTag("track_row_${track.id}")
                .clickable(onClick = onPlayClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                TrackArtwork(
                    thumbnailUrl = track.thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showEqualizer && isCurrent) {
                    EqualizerOverlay(isPlaying = isPlaying)
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    Column {
                        Text(
                            text = track.title,
                            fontSize = 16.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = SpotiflyInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${track.artist} · ${track.source.label}",
                            fontSize = 13.sp,
                            color = SpotiflyGrey,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (showBottomDivider) {
                    HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
                }
            }
        }
        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.testTag("track_more_${track.id}"),
        ) {
            Icon(
                imageVector = Icons.Filled.MoreHoriz,
                contentDescription = stringResource(R.string.action_more_options_for, track.title),
                tint = SpotiflyGrey,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun PlayShuffleRow(
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    buttonColor: Color = SpotiflySurface,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            onClick = onPlayClick,
            shape = RoundedCornerShape(12.dp),
            color = buttonColor,
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("play_all_button"),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = SpotiflyAccent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_play),
                    color = SpotiflyAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Surface(
            onClick = onShuffleClick,
            shape = RoundedCornerShape(12.dp),
            color = buttonColor,
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .testTag("shuffle_all_button"),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = null,
                    tint = SpotiflyAccent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_shuffle),
                    color = SpotiflyAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMoreMenuSheet(
    track: Track,
    isLiked: Boolean,
    isDownloaded: Boolean = false,
    downloadProgress: Int? = null,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDownload: () -> Unit = {},
    onAddToFavoritesPlaylist: () -> Unit,
    onGoToAlbums: () -> Unit,
    onRemoveTrack: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotiflyElevated,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
            Column(modifier = Modifier.padding(bottom = 12.dp)) {
                Text(
                    text = track.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = SpotiflyInk,
                )
                Text(
                    text = "${track.artist} · ${track.source.label}",
                    fontSize = 13.sp,
                    color = SpotiflyGrey,
                )
            }
            HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
            val downloadLabel = when {
                downloadProgress != null -> "Downloading… $downloadProgress%"
                isDownloaded -> "Remove offline download"
                else -> "Download for offline"
            }
            val actions = listOf(
                stringResource(R.string.menu_play_now) to onPlayNow,
                downloadLabel to onToggleDownload,
                (if (isLiked) stringResource(R.string.menu_remove_liked) else stringResource(R.string.menu_add_liked)) to onToggleLike,
                stringResource(R.string.menu_add_playlist) to onAddToFavoritesPlaylist,
                stringResource(R.string.menu_go_albums) to onGoToAlbums,
                stringResource(R.string.menu_remove_track) to onRemoveTrack,
            )
            actions.forEachIndexed { idx, (label, action) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("menu_action_$idx")
                        .clickable(onClick = action),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        color = SpotiflyInk,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = SpotiflyDivider)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
