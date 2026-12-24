package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import com.example.R
import com.example.model.PlayerStyle
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.ui.components.PROFILE_AVATAR_RES
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyBackground
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyDark
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySettingsDivider
import com.example.ui.theme.SpotiflySurfaceAlt
import com.example.ui.theme.SpotiflySwitchOff
import com.example.widgets.SpotiflyWidgetUpdater
import java.io.File

@Composable
fun SettingsScreen(
    state: SpotiflyUiState,
    onOpenPreferences: () -> Unit,
    onOpenYouTubeSignIn: () -> Unit,
    onClearLibrary: () -> Unit,
    onOpenStyle: () -> Unit,
    onCloseStyle: () -> Unit,
    onOpenWidgets: () -> Unit,
    onCloseWidgets: () -> Unit,
    onOpenProfile: () -> Unit,
    onCloseProfile: () -> Unit,
    onSaveProfile: (name: String, avatarIndex: Int, customAvatarUri: String) -> Unit,
    onClearProfile: () -> Unit,
    onSelectPlayerStyle: (PlayerStyle) -> Unit,
    onCycleQuality: () -> Unit,
    onCycleCrossfade: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onClearDownloads: () -> Unit = {},
    onToggleSetting: (String) -> Unit,
    scrollObserver: @Composable (LazyListState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    scrollObserver(listState)

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 190.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.title_settings),
                    style = MaterialTheme.typography.displaySmall,
                    color = SpotiflyInk,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotiflySurfaceAlt)
                        .testTag("settings_profile_card")
                        .clickable(onClick = onOpenProfile)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(modifier = Modifier.size(56.dp)) {
                        UserAvatarCircle(
                            avatarIndex = state.settings.avatarIndex,
                            customAvatarUri = state.settings.customAvatarUri,
                            size = 52.dp,
                            contentDescription = "Profile picture",
                            modifier = Modifier.align(Alignment.Center),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(SpotiflyInk)
                                .border(2.dp, SpotiflySurfaceAlt, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit name and photo",
                                tint = SpotiflyOnInk,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val hasName = state.settings.userName.isNotBlank()
                        Text(
                            text = if (hasName) state.settings.userName else "Set up profile",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasName) SpotiflyInk else SpotiflyGreyDark,
                        )
                        Text(
                            text = if (hasName) {
                                "${state.tracks.size} saved · Tap to edit profile"
                            } else {
                                "Tap to add your name & photo"
                            },
                            fontSize = 14.sp,
                            color = SpotiflyGreyDark,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Edit profile",
                        tint = SpotiflyGreyDark,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Feed & taste preferences section (YouTube browser removed)
            item {
                SectionLabel(stringResource(R.string.settings_account_section))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val prefCount = state.settings.preferredLanguages.size +
                        state.settings.preferredGenres.size +
                        state.settings.preferredArtists.size +
                        state.settings.preferredMoods.size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("setting_music_preferences")
                            .clickable(onClick = onOpenPreferences),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = SpotiflyInk,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Music taste & feed",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = SpotiflyInk,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (prefCount > 0) "$prefCount picked" else "Tune",
                                fontSize = 13.sp,
                                color = SpotiflyGreyDark,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SpotiflyGreyDark,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("setting_youtube_signin")
                            .clickable(onClick = onOpenYouTubeSignIn),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "YouTube playback account",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = SpotiflyInk,
                            )
                            Text(
                                text = if (com.example.ui.components.hasYouTubeSessionCookie()) "Connected" else "Sign in",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyGreyDark,
                            )
                        }
                    if (state.tracks.isNotEmpty()) {
                        HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .testTag("setting_clear_library")
                                .clickable(onClick = onClearLibrary),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_clear_library),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                            )
                            Text(
                                text = "${state.tracks.size}",
                                fontSize = 14.sp,
                                color = SpotiflyGreyDark,
                            )
                        }
                    }
                }
            }

            // Appearance
            item {
                SectionLabel(stringResource(R.string.settings_appearance))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(horizontal = 14.dp),
                ) {
                    SettingsToggleRow(
                        label = stringResource(R.string.settings_dark_mode),
                        checked = state.settings.darkMode,
                        onToggle = { onToggleSetting("darkMode") },
                        testTag = "setting_dark_mode",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("settings_player_style")
                            .clickable(onClick = onOpenStyle),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_player_style),
                            fontSize = 16.sp,
                            color = SpotiflyInk,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = SpotiflyGreyDark,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("settings_widgets")
                            .clickable(onClick = onOpenWidgets),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_widgets),
                            fontSize = 16.sp,
                            color = SpotiflyInk,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "7 styles",
                                fontSize = 14.sp,
                                color = SpotiflyGreyDark,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SpotiflyGreyDark,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Playback
            item {
                SectionLabel(stringResource(R.string.settings_playback))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(horizontal = 14.dp),
                ) {
                    SettingsValueRow(
                        label = "Audio quality",
                        value = SpotiflyPalette.QUALITY_OPTIONS[state.settings.qualityIndex],
                        onClick = onCycleQuality,
                        testTag = "setting_quality",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    SettingsValueRow(
                        label = "Crossfade",
                        value = SpotiflyPalette.FADE_OPTIONS[state.settings.fadeIndex],
                        onClick = onCycleCrossfade,
                        testTag = "setting_crossfade",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    SettingsToggleRow(
                        label = "Gapless playback",
                        checked = state.settings.gapless,
                        onToggle = { onToggleSetting("gapless") },
                        testTag = "setting_gapless",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    SettingsToggleRow(
                        label = "Same volume for all songs",
                        checked = state.settings.loud,
                        onToggle = { onToggleSetting("loud") },
                        testTag = "setting_loud",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    val sleepLabel = when {
                        state.sleepTimerRemainingSecs > 0 -> {
                            val m = state.sleepTimerRemainingSecs / 60
                            val s = state.sleepTimerRemainingSecs % 60
                            "$m:${s.toString().padStart(2, '0')}"
                        }
                        state.sleepTimerMinutes > 0 -> "${state.sleepTimerMinutes} min"
                        else -> "Off"
                    }
                    SettingsValueRow(
                        label = stringResource(R.string.settings_sleep_timer),
                        value = sleepLabel,
                        onClick = onCycleSleepTimer,
                        testTag = "setting_sleep_timer",
                    )
                }
            }

            // Data, offline downloads & background playback
            item {
                SectionLabel("Data & storage")
                val offlineBytes = remember(state.offlineTracks) { state.offlineTracks.sumOf { it.sizeBytes } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(horizontal = 14.dp),
                ) {
                    SettingsValueRow(
                        label = "Background playback",
                        value = "On · lock screen",
                        onClick = {},
                        testTag = "setting_background_playback",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    SettingsValueRow(
                        label = "Offline downloads",
                        value = if (state.offlineTracks.isEmpty()) "None" else "${state.offlineTracks.size} · ${com.example.playback.AudioCache.formatBytes(offlineBytes)}",
                        onClick = onOpenDownloads,
                        testTag = "setting_offline_downloads",
                    )
                    HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                    SettingsValueRow(
                        label = "Clear audio cache",
                        value = com.example.playback.AudioCache.formatBytes(state.audioCacheBytes),
                        onClick = onClearCache,
                        testTag = "setting_clear_cache",
                    )
                    if (state.offlineTracks.isNotEmpty()) {
                        HorizontalDivider(thickness = 1.dp, color = SpotiflySettingsDivider)
                        SettingsValueRow(
                            label = "Delete all offline songs",
                            value = "${state.offlineTracks.size}",
                            onClick = onClearDownloads,
                            testTag = "setting_clear_downloads",
                        )
                    }
                }
            }

            item {
                val context = LocalContext.current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Created by Md_Maruf99",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SpotiflyGreyDark,
                        textAlign = TextAlign.Center,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("settings_creator_link")
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://x.com/Md_Maruf99"))
                                runCatching { context.startActivity(intent) }
                                    .onFailure {
                                        Toast.makeText(
                                            context,
                                            "Could not open link on this device.",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.isStyleOpen,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(320),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SpotiflyBackground)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .testTag("style_back_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCloseStyle,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = SpotiflyAccent,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.title_settings),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SpotiflyAccent,
                    )
                }
                Text(
                    text = stringResource(R.string.settings_player_style),
                    style = MaterialTheme.typography.headlineLarge,
                    color = SpotiflyInk,
                    modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                )

                val styleRows = remember {
                    listOf(
                        listOf(
                            PlayerStyle.CLASSIC to R.drawable.player_style_classic_preview,
                            PlayerStyle.IMMERSIVE_DARK to R.drawable.player_style_immersive_preview,
                            PlayerStyle.DYNAMIC_COLOR to R.drawable.player_style_dynamic_preview,
                        ),
                        listOf(
                            PlayerStyle.ARC_LYRICS to R.drawable.player_style_1_preview,
                            PlayerStyle.RED_WAVE to R.drawable.player_style_2_preview,
                            PlayerStyle.NEON_CARD to R.drawable.player_style_3_preview,
                        ),
                        listOf(
                            PlayerStyle.BOTANICAL to R.drawable.player_style_4_preview,
                            PlayerStyle.LIGHT_ARC to R.drawable.player_style_5_preview,
                            PlayerStyle.LIME_BLUR to R.drawable.player_style_6_preview,
                        ),
                        listOf(
                            PlayerStyle.VINYL_MINIMAL to R.drawable.player_style_7_preview,
                            PlayerStyle.NEO_BRUTAL to R.drawable.player_style_8_preview,
                            PlayerStyle.CLEAN_LIGHT to R.drawable.player_style_9_preview,
                        ),
                        listOf(
                            PlayerStyle.PAPER_VINYL to R.drawable.player_style_n1_preview,
                            PlayerStyle.BENTO_CREAM to R.drawable.player_style_n2_preview,
                            PlayerStyle.SCALLOP_MONO to R.drawable.player_style_n3_preview,
                        ),
                        listOf(
                            PlayerStyle.BLUR_FADE to R.drawable.player_style_n4_preview,
                            PlayerStyle.FROSTED_CD to R.drawable.player_style_n5_preview,
                            PlayerStyle.TURNTABLE_3D to R.drawable.player_style_turntable_preview,
                        ),
                        listOf(
                            PlayerStyle.RETRO_RADIO to R.drawable.player_style_radio_preview,
                            PlayerStyle.IPOD_WHEEL to R.drawable.player_style_ipod_preview,
                            PlayerStyle.VINYL_PICKER to R.drawable.player_style_vinyl_picker_preview,
                        ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    styleRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { item ->
                                val (style, previewRes) = item
                                val isSelected = state.settings.playerStyle == style
                                val testTag = when (style) {
                                    PlayerStyle.IMMERSIVE_DARK -> "style_option_immersive"
                                    PlayerStyle.DYNAMIC_COLOR -> "style_option_dynamic"
                                    else -> "style_option_${style.name.lowercase()}"
                                }
                                val description = when (style) {
                                    PlayerStyle.CLASSIC -> "Classic player style option"
                                    PlayerStyle.IMMERSIVE_DARK -> "Immersive player style option"
                                    PlayerStyle.DYNAMIC_COLOR -> "Dynamic color player style option"
                                    PlayerStyle.ARC_LYRICS -> "Arc lyrics player style option"
                                    PlayerStyle.RED_WAVE -> "Red wave player style option"
                                    PlayerStyle.NEON_CARD -> "Neon card player style option"
                                    PlayerStyle.BOTANICAL -> "Botanical player style option"
                                    PlayerStyle.LIGHT_ARC -> "Light arc player style option"
                                    PlayerStyle.LIME_BLUR -> "Lime blur player style option"
                                    PlayerStyle.VINYL_MINIMAL -> "Vinyl minimal player style option"
                                    PlayerStyle.NEO_BRUTAL -> "Neo brutal player style option"
                                    PlayerStyle.CLEAN_LIGHT -> "Clean light player style option"
                                    PlayerStyle.PAPER_VINYL -> "Paper vinyl player style option"
                                    PlayerStyle.BENTO_CREAM -> "Bento cream player style option"
                                    PlayerStyle.SCALLOP_MONO -> "Scallop monochrome player style option"
                                    PlayerStyle.BLUR_FADE -> "Blur fade player style option"
                                    PlayerStyle.FROSTED_CD -> "Frosted CD player style option"
                                    PlayerStyle.TURNTABLE_3D -> "3D turntable vinyl player style option"
                                    PlayerStyle.RETRO_RADIO -> "Retro radio player style option"
                                    PlayerStyle.IPOD_WHEEL -> "iPod wheel player style option"
                                    PlayerStyle.VINYL_PICKER -> "Vinyl picker player style option"
                                }
                                StyleImagePreviewCard(
                                    imageRes = previewRes,
                                    selected = isSelected,
                                    contentDescription = description,
                                    testTag = testTag,
                                    onClick = { onSelectPlayerStyle(style) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.isWidgetsOpen,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(320),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280),
            ),
        ) {
            WidgetsGalleryOverlay(onBack = onCloseWidgets)
        }

        AnimatedVisibility(
            visible = state.isProfileOpen,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(320),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280),
            ),
        ) {
            ProfileSettingsOverlay(
                initialName = state.settings.userName,
                initialAvatarIndex = state.settings.avatarIndex,
                initialCustomAvatarUri = state.settings.customAvatarUri,
                onBack = onCloseProfile,
                onSave = onSaveProfile,
                onClear = onClearProfile,
            )
        }
    }
}

@Composable
private fun ProfileSettingsOverlay(
    initialName: String,
    initialAvatarIndex: Int,
    initialCustomAvatarUri: String,
    onBack: () -> Unit,
    onSave: (name: String, avatarIndex: Int, customAvatarUri: String) -> Unit,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    var draftName by remember(initialName) { mutableStateOf(initialName) }
    var draftAvatarIdx by remember(initialAvatarIndex) { mutableIntStateOf(initialAvatarIndex) }
    var draftCustomPath by remember(initialCustomAvatarUri) { mutableStateOf(initialCustomAvatarUri) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val dest = File(context.filesDir, "user_avatar_${System.currentTimeMillis()}.jpg")
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Could not read selected photo.")
                input.use { stream ->
                    dest.outputStream().use { out -> stream.copyTo(out) }
                }
                if (draftCustomPath.isNotBlank() && draftCustomPath != dest.absolutePath) {
                    runCatching {
                        val old = File(draftCustomPath)
                        if (old.exists() && old.parentFile == context.filesDir && old.name.startsWith("user_avatar_")) {
                            old.delete()
                        }
                    }
                }
                draftCustomPath = dest.absolutePath
                draftAvatarIdx = -1
            }.onFailure {
                Toast.makeText(context, "Could not load selected image. Try another photo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotiflyBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .testTag("profile_back_button")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onBack,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = SpotiflyAccent,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.title_settings),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SpotiflyAccent,
            )
        }
        Text(
            text = "Profile",
            style = MaterialTheme.typography.headlineLarge,
            color = SpotiflyInk,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "Add your own name, choose an avatar, or upload a photo.",
            fontSize = 14.sp,
            color = SpotiflyGreyDark,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
        )

        // Current selected avatar preview
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UserAvatarCircle(
                avatarIndex = draftAvatarIdx,
                customAvatarUri = draftCustomPath,
                size = 96.dp,
                contentDescription = "Selected profile picture",
            )
            OutlinedButton(
                onClick = {
                    runCatching {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }.onFailure {
                        Toast.makeText(context, "Photo picker is unavailable on this device.", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("profile_pick_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = SpotiflyInk,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Choose from gallery",
                    color = SpotiflyInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = draftName,
            onValueChange = { draftName = it.take(40) },
            label = { Text("Display name") },
            placeholder = { Text("Enter your name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_name_input"),
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Choose an avatar",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = SpotiflyGrey,
            modifier = Modifier.padding(bottom = 12.dp),
        )

        // 3 x 3 avatar grid (all 9 provided avatars)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PROFILE_AVATAR_RES.chunked(3).forEachIndexed { rowIdx, chunk ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    chunk.forEachIndexed { colIdx, resId ->
                        val avatarIdx = rowIdx * 3 + colIdx
                        val selected = draftCustomPath.isBlank() && draftAvatarIdx == avatarIdx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) SpotiflyInk else SpotiflySettingsDivider,
                                    shape = CircleShape,
                                )
                                .testTag("profile_avatar_option_$avatarIdx")
                                .clickable {
                                    draftAvatarIdx = avatarIdx
                                    draftCustomPath = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = "Avatar ${avatarIdx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(SpotiflyInk),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = SpotiflyOnInk,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = { onSave(draftName, draftAvatarIdx, draftCustomPath) },
            colors = ButtonDefaults.buttonColors(
                containerColor = SpotiflyInk,
                contentColor = SpotiflyOnInk,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("profile_save_button"),
        ) {
            Text(
                text = "Save profile",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        if (draftName.isNotBlank() || draftAvatarIdx >= 0 || draftCustomPath.isNotBlank() ||
            initialName.isNotBlank() || initialAvatarIndex >= 0 || initialCustomAvatarUri.isNotBlank()
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    draftName = ""
                    draftAvatarIdx = -1
                    draftCustomPath = ""
                    onClear()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_clear_button"),
            ) {
                Text(
                    text = "Remove profile",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SpotiflyGreyDark,
                )
            }
        }

        Spacer(modifier = Modifier.height(140.dp))
    }
}

private data class WidgetGalleryItem(
    val widgetId: Int,
    val title: String,
    val sizeLabel: String,
    @DrawableRes val previewRes: Int,
)

@Composable
private fun WidgetsGalleryOverlay(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val widgets = remember {
        listOf(
            WidgetGalleryItem(1, "Mini Pill", "4 × 1", R.drawable.widget_preview_1),
            WidgetGalleryItem(2, "Red Wave", "4 × 2", R.drawable.widget_preview_2),
            WidgetGalleryItem(3, "Circle Glow", "2 × 2", R.drawable.widget_preview_3),
            WidgetGalleryItem(4, "Green Square", "2 × 2", R.drawable.widget_preview_4),
            WidgetGalleryItem(5, "Photo Card", "3 × 3", R.drawable.widget_preview_5),
            WidgetGalleryItem(6, "Wide Blur", "4 × 2", R.drawable.widget_preview_6),
            WidgetGalleryItem(7, "Long Pill", "4 × 2", R.drawable.widget_preview_7),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotiflyBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .testTag("widgets_back_button")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onBack,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = SpotiflyAccent,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.title_settings),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SpotiflyAccent,
            )
        }
        Text(
            text = stringResource(R.string.settings_widgets),
            style = MaterialTheme.typography.headlineLarge,
            color = SpotiflyInk,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "Preview all 7 home screen widgets and tap Add to Home.",
            fontSize = 14.sp,
            color = SpotiflyGreyDark,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            widgets.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SpotiflySurfaceAlt)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 210.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFEDE8DE)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = item.previewRes),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = item.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpotiflyInk,
                            )
                            Text(
                                text = item.sizeLabel,
                                fontSize = 13.sp,
                                color = SpotiflyGreyDark,
                            )
                        }
                        Button(
                            onClick = {
                                val manager = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, SpotiflyWidgetUpdater.providerClassForWidget(item.widgetId))
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
                                    SpotiflyWidgetUpdater.updateAllWidgets(context)
                                    val ok = manager.requestPinAppWidget(provider, null, null)
                                    if (!ok) {
                                        Toast.makeText(
                                            context,
                                            "Long-press your home screen → Widgets → Spotifly to add.",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Long-press your home screen → Widgets → Spotifly to add.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotiflyInk,
                                contentColor = SpotiflyOnInk,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_widget_home_${item.widgetId}"),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_widgets_add_home),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = SpotiflyGrey,
        modifier = Modifier.padding(top = 26.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsValueRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            color = SpotiflyInk,
        )
        Text(
            text = value,
            fontSize = 15.sp,
            color = SpotiflyGreyDark,
        )
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) SpotiflyAccent else SpotiflySwitchOff,
        animationSpec = tween(200),
        label = "switchTrack",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(200),
        label = "switchKnob",
    )

    val stateDesc = if (checked) "$label, on" else "$label, off"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics { contentDescription = stateDesc }
            .testTag(testTag)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            color = SpotiflyInk,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobOffset, y = 2.dp)
                    .size(24.dp)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun ClassicStylePreviewCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) SpotiflyInk else SpotiflySettingsDivider,
                shape = RoundedCornerShape(16.dp),
            )
            .background(Color(0xFFF6E4E1))
            .testTag("style_option_classic")
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 20.dp, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.Black.copy(alpha = 0.22f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE7CFCB)),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(SpotiflyInk),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.5.dp))
                        .background(Color.Black.copy(alpha = 0.35f)),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.Black.copy(alpha = 0.18f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(SpotiflyInk),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(SpotiflyInk))
                Box(modifier = Modifier.size(15.dp).clip(CircleShape).background(SpotiflyInk))
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(SpotiflyInk))
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(SpotiflyInk),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = SpotiflyOnInk,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun StyleImagePreviewCard(
    @DrawableRes imageRes: Int,
    selected: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) SpotiflyInk else SpotiflySettingsDivider,
                shape = RoundedCornerShape(16.dp),
            )
            .testTag(testTag)
            .clickable(onClick = onClick),
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = SpotiflyInk,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
