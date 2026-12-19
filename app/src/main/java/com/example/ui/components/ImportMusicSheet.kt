package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ImportCandidate
import com.example.model.SpotiflyPalette
import com.example.model.SpotiflyUiState
import com.example.ui.theme.SchibstedGroteskFontFamily
import com.example.ui.theme.SpotiflyElevated
import com.example.ui.theme.SpotiflyFieldBg
import com.example.ui.theme.SpotiflyGrey
import com.example.ui.theme.SpotiflyGreyDark
import com.example.ui.theme.SpotiflyGreySubtle
import com.example.ui.theme.SpotiflyInk
import com.example.ui.theme.SpotiflyOnInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportMusicSheet(
    state: SpotiflyUiState,
    onDismiss: () -> Unit,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onImportCandidate: (ImportCandidate) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotiflyElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.tracks.isEmpty()) {
                SpotiflyHeroIllustration(
                    modifier = Modifier
                        .height(140.dp)
                        .fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = stringResource(R.string.import_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = SpotiflyInk,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.import_subtitle),
                fontSize = 13.sp,
                color = SpotiflyGrey,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Single universal link or search query input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SpotiflyFieldBg)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = null,
                    tint = SpotiflyGreyDark,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.importInput.isEmpty()) {
                        Text(
                            text = stringResource(R.string.import_input_hint),
                            fontSize = 15.sp,
                            color = SpotiflyGreySubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.importInput,
                        onValueChange = onInputChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                        textStyle = TextStyle(
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 15.sp,
                            color = SpotiflyInk,
                        ),
                        cursorBrush = SolidColor(SpotiflyInk),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_url_input"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onSubmit,
                enabled = !state.isImporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SpotiflyInk,
                    contentColor = SpotiflyOnInk,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("import_submit_button"),
            ) {
                if (state.isImporting) {
                    CircularProgressIndicator(
                        color = SpotiflyOnInk,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.import_fetch_button),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!state.importError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.importError,
                    fontSize = 13.sp,
                    color = SpotiflyInk,
                    textAlign = TextAlign.Center,
                )
            }

            if (!state.importStatus.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.importStatus,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SpotiflyGreyDark,
                    textAlign = TextAlign.Center,
                )
            }

            if (state.importCandidates.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                ) {
                    items(state.importCandidates, key = { it.videoId }) { candidate ->
                        val alreadyImported = if (candidate.isPlaylist) {
                            state.playlists.any { it.name.equals(candidate.title, ignoreCase = true) }
                        } else {
                            state.tracks.any { it.videoId == candidate.videoId }
                        }
                        val subLine = if (candidate.isPlaylist) {
                            val countText = if (candidate.songCount > 0) "${candidate.songCount} songs" else "Playlist"
                            "Playlist · ${candidate.artist} · $countText"
                        } else {
                            "${candidate.artist} · ${SpotiflyPalette.formatDuration(candidate.secs)}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { if (!alreadyImported) onImportCandidate(candidate) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TrackArtwork(
                                thumbnailUrl = candidate.thumbnailUrl,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SpotiflyInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subLine,
                                    fontSize = 13.sp,
                                    color = SpotiflyGrey,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (alreadyImported) {
                                Text(
                                    text = "Added",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SpotiflyGrey,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            } else {
                                IconButton(
                                    onClick = { onImportCandidate(candidate) },
                                    modifier = Modifier.testTag("import_candidate_${candidate.videoId}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.action_add_song_name, candidate.title),
                                        tint = SpotiflyInk,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
