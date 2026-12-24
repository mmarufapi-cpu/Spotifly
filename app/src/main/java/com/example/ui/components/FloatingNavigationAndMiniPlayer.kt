package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MainTab
import com.example.model.Track
import com.example.ui.theme.SpotiflyAccent
import com.example.ui.theme.SpotiflyCardBorder
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflyPillBg

@Composable
fun FloatingNavigationAndMiniPlayer(
    currentTrack: Track?,
    isPlaying: Boolean,
    activeTab: MainTab,
    isCollapsed: Boolean,
    onOpenPlayerOrImport: () -> Unit,
    onTogglePlayPauseOrImport: () -> Unit,
    onNextTrack: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onExpandNav: () -> Unit,
    onQuickSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val miniHorizontalPadding by animateDpAsState(
        targetValue = if (isCollapsed) 84.dp else 16.dp,
        animationSpec = tween(380),
        label = "miniHorizontalPadding",
    )
    val miniBottomPadding by animateDpAsState(
        targetValue = if (isCollapsed) 20.dp else 94.dp,
        animationSpec = tween(380),
        label = "miniBottomPadding",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .height(174.dp),
        ) {
            AnimatedVisibility(
                visible = !isCollapsed,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(220)),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            ) {
                CapsuleTabBar(
                    activeTab = activeTab,
                    onSelectTab = onSelectTab,
                )
            }

            AnimatedVisibility(
                visible = isCollapsed,
                enter = scaleIn(initialScale = 0.82f) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.82f) + fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .shadow(10.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(SpotiflyElevated)
                        .border(1.dp, SpotiflyCardBorder, CircleShape)
                        .testTag("collapsed_expand_nav_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExpandNav,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tabIcon(activeTab),
                        contentDescription = stringResource(R.string.action_show_tab_bar),
                        tint = SpotiflyAccent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = isCollapsed,
                enter = scaleIn(initialScale = 0.82f) + fadeIn(tween(220)),
                exit = scaleOut(targetScale = 0.82f) + fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .shadow(10.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(SpotiflyElevated)
                        .border(1.dp, SpotiflyCardBorder, CircleShape)
                        .testTag("collapsed_search_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onQuickSearch,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.tab_search),
                        tint = SpotiflyInk,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Floating Mini-Player capsule
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = miniHorizontalPadding,
                        end = miniHorizontalPadding,
                        bottom = miniBottomPadding,
                    )
                    .fillMaxWidth()
                    .height(60.dp)
                    .shadow(10.dp, RoundedCornerShape(30.dp), clip = false)
                    .clip(RoundedCornerShape(30.dp))
                    .background(SpotiflyElevated)
                    .border(1.dp, SpotiflyCardBorder, RoundedCornerShape(30.dp))
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (currentTrack != null) {
                    TrackArtwork(
                        thumbnailUrl = currentTrack.thumbnailUrl,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenPlayerOrImport,
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SpotiflyInk)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenPlayerOrImport,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = stringResource(R.string.action_open_player),
                            tint = SpotiflyOnInk,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .testTag("mini_player_open")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onOpenPlayerOrImport,
                        ),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = currentTrack?.title ?: stringResource(R.string.mini_player_empty_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SpotiflyInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = currentTrack?.artist ?: stringResource(R.string.mini_player_empty_sub),
                        fontSize = 13.sp,
                        color = SpotiflyGrey,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (currentTrack != null) {
                    IconButton(
                        onClick = onTogglePlayPauseOrImport,
                        modifier = Modifier.testTag("mini_player_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) {
                                stringResource(R.string.action_pause_song)
                            } else {
                                stringResource(R.string.action_play_song)
                            },
                            tint = SpotiflyInk,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    if (!isCollapsed) {
                        IconButton(
                            onClick = onNextTrack,
                            modifier = Modifier.testTag("mini_player_next"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = stringResource(R.string.action_next_song),
                                tint = SpotiflyInk,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onTogglePlayPauseOrImport,
                        modifier = Modifier.testTag("mini_player_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.action_play_song),
                            tint = SpotiflyInk,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleTabBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    val tabs = listOf(
        MainTab.HOME to stringResource(R.string.tab_home),
        MainTab.SEARCH to stringResource(R.string.tab_search),
        MainTab.LIBRARY to stringResource(R.string.tab_library),
        MainTab.SETTINGS to stringResource(R.string.tab_settings),
    )
    val activeIdx = MainTab.entries.indexOf(activeTab).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .shadow(10.dp, RoundedCornerShape(33.dp), clip = false)
            .clip(RoundedCornerShape(33.dp))
            .background(SpotiflyElevated)
            .border(1.dp, SpotiflyCardBorder, RoundedCornerShape(33.dp))
            .padding(4.dp),
    ) {
        val tabWidth = maxWidth / 4f
        val pillOffset by animateDpAsState(
            targetValue = tabWidth * activeIdx,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "tabPillOffset",
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(SpotiflyPillBg),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { (tab, label) ->
                val selected = tab == activeTab
                val fgColor by animateColorAsState(
                    targetValue = if (selected) SpotiflyAccent else SpotiflyGrey,
                    animationSpec = tween(220),
                    label = "tabFg",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(28.dp))
                        .testTag("nav_tab_${tab.name.lowercase()}")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = label,
                        tint = fgColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fgColor,
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: MainTab): ImageVector = when (tab) {
    MainTab.HOME -> Icons.Filled.Home
    MainTab.SEARCH -> Icons.Filled.Search
    MainTab.LIBRARY -> Icons.Filled.LibraryMusic
    MainTab.SETTINGS -> Icons.Filled.Tune
}
