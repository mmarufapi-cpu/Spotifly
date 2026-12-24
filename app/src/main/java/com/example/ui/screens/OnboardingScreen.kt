package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.SettingsState
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyBackground
import com.example.ui.theme.SpotiflyDivider
import com.example.ui.theme.SpotiflyFieldBg
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyBody
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk
import com.example.ui.theme.SpotiflySurface

data class OnboardingPreferences(
    val userName: String,
    val preferredLanguages: List<String>,
    val preferredGenres: List<String>,
    val dislikedGenres: List<String>,
    val preferredArtists: List<String>,
    val preferredMoods: List<String>,
)

private val LANGUAGE_OPTIONS = listOf(
    "Bangla", "English", "Hindi", "Urdu", "Punjabi", "Instrumental", "Lo-fi", "Global"
)

private val GENRE_OPTIONS = listOf(
    "Indie", "Folk", "Rock", "Pop", "Acoustic", "Classical",
    "Hip-Hop", "Ghazal", "Electronic", "R&B", "Sufi", "Jazz",
    "Rabindra Sangeet", "Adhunik", "Metal", "Ambient",
)

private val ARTIST_OPTIONS = listOf(
    "Arijit Singh", "Artcell", "Tahsan", "Shironamhin", "Warfaze",
    "Arnob", "James", "Anupam Roy", "Coke Studio Bangla", "Pritam",
    "Atif Aslam", "Habib Wahid", "Minar", "Pritom Hasan",
    "The Weeknd", "Coldplay", "Radiohead", "Billie Eilish",
    "Arctic Monkeys", "Taylor Swift", "Ed Sheeran", "Nusrat Fateh Ali Khan",
)

private val MOOD_OPTIONS = listOf(
    "Late night", "Rainy days", "Focus", "Morning coffee",
    "Road trip", "Workout", "Heartbreak", "Calm & quiet",
)

/**
 * Minimalist, human-made 4-step Onboarding capturing user likes, dislikes, languages,
 * favorite artists, and moods before building their personalized Home feed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialSettings: SettingsState,
    isEditingFromSettings: Boolean,
    onComplete: (OnboardingPreferences) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by remember { mutableIntStateOf(if (isEditingFromSettings) 1 else 0) }
    var userName by remember { mutableStateOf(initialSettings.userName) }
    var languages by remember { mutableStateOf(initialSettings.preferredLanguages.toSet()) }
    var genres by remember { mutableStateOf(initialSettings.preferredGenres.toSet()) }
    var dislikes by remember { mutableStateOf(initialSettings.dislikedGenres.toSet()) }
    var artists by remember { mutableStateOf(initialSettings.preferredArtists.toSet()) }
    var moods by remember { mutableStateOf(initialSettings.preferredMoods.toSet()) }
    var customArtist by remember { mutableStateOf("") }

    val totalSteps = 4

    fun finish() {
        onComplete(
            OnboardingPreferences(
                userName = userName.trim().take(40),
                preferredLanguages = languages.toList(),
                preferredGenres = genres.toList(),
                dislikedGenres = dislikes.toList(),
                preferredArtists = artists.toList(),
                preferredMoods = moods.toList(),
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SpotiflyBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
        ) {
            // Quiet minimal top bar: back + progress bar + skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    if (step > 0) {
                        IconButton(
                            onClick = { step -= 1 },
                            modifier = Modifier.testTag("onboarding_back"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = SpotiflyInk,
                            )
                        }
                    } else if (isEditingFromSettings) {
                        IconButton(
                            onClick = onSkip,
                            modifier = Modifier.testTag("onboarding_close"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = SpotiflyInk,
                            )
                        }
                    }
                }

                // 4 minimalist hairline progress segments
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(totalSteps) { index ->
                        val filled = index <= step
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (filled) SpotiflyInk else SpotiflyDivider),
                        )
                    }
                }

                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("onboarding_skip"),
                ) {
                    Text(
                        text = if (isEditingFromSettings) "Cancel" else "Skip",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SpotiflyGrey,
                    )
                }
            }

            // Step content
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 6 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 6 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 6 } + fadeOut())
                    }
                },
                modifier = Modifier.weight(1f),
                label = "onboardingStep",
            ) { activeStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    when (activeStep) {
                        0 -> {
                            EditorialArtCard(
                                resId = R.drawable.img_onboard_welcome,
                                contentDescription = "Minimal vinyl record illustration",
                            )
                            Spacer(modifier = Modifier.height(28.dp))
                            Text(
                                text = "Music, shaped by you.",
                                style = MaterialTheme.typography.displaySmall,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "A quick taste check before we load your home feed. Pick what you love and skip what you don't.",
                                fontSize = 16.sp,
                                lineHeight = 23.sp,
                                color = SpotiflyGreyBody,
                            )
                            Spacer(modifier = Modifier.height(28.dp))
                            Text(
                                text = "What should we call you? (optional)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = SpotiflyGrey,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = userName,
                                onValueChange = { userName = it.take(40) },
                                placeholder = { Text("Your name", color = SpotiflyGrey) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SpotiflyInk,
                                    unfocusedBorderColor = SpotiflyDivider,
                                    focusedContainerColor = SpotiflySurface,
                                    unfocusedContainerColor = SpotiflySurface,
                                    focusedTextColor = SpotiflyInk,
                                    unfocusedTextColor = SpotiflyInk,
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { step = 1 }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input"),
                            )
                        }

                        1 -> {
                            EditorialArtCard(
                                resId = R.drawable.img_onboard_taste,
                                contentDescription = "Minimal headphones illustration",
                                aspect = 16f / 9f,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            Text(
                                text = "Languages you listen to",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Select one or more to tune your home shelves.",
                                fontSize = 15.sp,
                                color = SpotiflyGreyBody,
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LANGUAGE_OPTIONS.forEach { lang ->
                                    SelectableMinimalChip(
                                        label = lang,
                                        selected = lang in languages,
                                        isDislike = false,
                                        onClick = {
                                            languages = if (lang in languages) languages - lang else languages + lang
                                        },
                                        testTag = "onboard_lang_${lang.lowercase()}",
                                    )
                                }
                            }
                        }

                        2 -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Likes & dislikes",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tell us what to bring forward — and what to keep out of your feed.",
                                fontSize = 15.sp,
                                color = SpotiflyGreyBody,
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Love hearing",
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GENRE_OPTIONS.forEach { g ->
                                    SelectableMinimalChip(
                                        label = g,
                                        selected = g in genres,
                                        isDislike = false,
                                        onClick = {
                                            if (g in genres) {
                                                genres = genres - g
                                            } else {
                                                genres = genres + g
                                                dislikes = dislikes - g
                                            }
                                        },
                                        testTag = "onboard_like_${g.lowercase().replace(" ", "_")}",
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))
                            Text(
                                text = "Skip / show less of",
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyGreyBody,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GENRE_OPTIONS.forEach { g ->
                                    SelectableMinimalChip(
                                        label = g,
                                        selected = g in dislikes,
                                        isDislike = true,
                                        onClick = {
                                            if (g in dislikes) {
                                                dislikes = dislikes - g
                                            } else {
                                                dislikes = dislikes + g
                                                genres = genres - g
                                            }
                                        },
                                        testTag = "onboard_dislike_${g.lowercase().replace(" ", "_")}",
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        3 -> {
                            EditorialArtCard(
                                resId = R.drawable.img_onboard_mood,
                                contentDescription = "Quiet evening music illustration",
                                aspect = 16f / 9f,
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(
                                text = "Artists & moods",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Pick favorites to seed your Artist Dial and daily shelves.",
                                fontSize = 15.sp,
                                color = SpotiflyGreyBody,
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            // Quick add custom artist
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = customArtist,
                                    onValueChange = { customArtist = it.take(40) },
                                    placeholder = { Text("Add any artist…", color = SpotiflyGrey) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SpotiflyInk,
                                        unfocusedBorderColor = SpotiflyDivider,
                                        focusedContainerColor = SpotiflySurface,
                                        unfocusedContainerColor = SpotiflySurface,
                                        focusedTextColor = SpotiflyInk,
                                        unfocusedTextColor = SpotiflyInk,
                                    ),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            val name = customArtist.trim()
                                            if (name.isNotEmpty()) {
                                                artists = artists + name
                                                customArtist = ""
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_custom_artist_input"),
                                )
                                Surface(
                                    onClick = {
                                        val name = customArtist.trim()
                                        if (name.isNotEmpty()) {
                                            artists = artists + name
                                            customArtist = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = SpotiflyInk,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("onboarding_add_artist_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = "Add artist",
                                            tint = SpotiflyOnInk,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            val displayedArtists = remember(artists) {
                                (artists.filter { it !in ARTIST_OPTIONS } + ARTIST_OPTIONS).distinct()
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                displayedArtists.forEach { a ->
                                    SelectableMinimalChip(
                                        label = a,
                                        selected = a in artists,
                                        isDislike = false,
                                        onClick = {
                                            artists = if (a in artists) artists - a else artists + a
                                        },
                                        testTag = "onboard_artist_${a.lowercase().replace(" ", "_")}",
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                text = "Usual mood",
                                fontFamily = SchibstedGroteskFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SpotiflyInk,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MOOD_OPTIONS.forEach { m ->
                                    SelectableMinimalChip(
                                        label = m,
                                        selected = m in moods,
                                        isDislike = false,
                                        onClick = {
                                            moods = if (m in moods) moods - m else moods + m
                                        },
                                        testTag = "onboard_mood_${m.lowercase().replace(" ", "_")}",
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }

            // Quiet grounded bottom action area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SpotiflyBackground)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Button(
                    onClick = {
                        if (step < totalSteps - 1) step += 1 else finish()
                    },
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotiflyInk,
                        contentColor = SpotiflyOnInk,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_continue"),
                ) {
                    Text(
                        text = when {
                            step == 0 -> "Get started"
                            step < totalSteps - 1 -> "Continue"
                            isEditingFromSettings -> "Save & refresh feed"
                            else -> "Build my feed"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialArtCard(
    resId: Int,
    contentDescription: String,
    aspect: Float = 4f / 3f,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(16.dp)),
    )
}

@Composable
private fun SelectableMinimalChip(
    label: String,
    selected: Boolean,
    isDislike: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bgColor = when {
        selected && isDislike -> Color(0xFFB33A2E).copy(alpha = 0.14f)
        selected -> SpotiflyInk
        else -> SpotiflyFieldBg
    }
    val borderStroke = when {
        selected && isDislike -> BorderStroke(1.dp, Color(0xFFB33A2E).copy(alpha = 0.5f))
        selected -> null
        else -> BorderStroke(1.dp, SpotiflyDivider)
    }
    val textColor = when {
        selected && isDislike -> Color(0xFF962D22)
        selected -> SpotiflyOnInk
        else -> SpotiflyInk
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        border = borderStroke,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = if (isDislike) Icons.Filled.Close else Icons.Filled.Check,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
