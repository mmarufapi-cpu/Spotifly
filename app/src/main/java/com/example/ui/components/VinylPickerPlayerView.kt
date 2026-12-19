package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.SpotiflyPalette
import com.example.ui.theme.SchibstedGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

private val CLIP_LENGTHS = listOf(15, 30, 60)

// Exact cubic-bezier curves from Pvin.dc.html
private val StageEnterEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val VinylMotionEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * Signed shortest circular delta from [selectedIdx] to [trackIdx] in a list of [count] items.
 */
private fun circularDelta(trackIdx: Int, selectedIdx: Int, count: Int): Int {
    if (count <= 1) return 0
    var d = trackIdx - selectedIdx
    val half = count / 2f
    if (d > half) d -= count
    if (d < -half) d += count
    return d
}

/**
 * Vinyl Picker player style faithfully recreating Pvin.dc.html:
 * - Full-cover picture-disc vinyls (both hero spinning disc and bottom curved carousel)
 *   with translucent pressed-vinyl grooves (`img_turntable_vinyl`), radial sheen, and spindle hole
 * - Stage entrance rise+fade animation
 * - Hero layered disc slide/rotate/scale/fade transitions on track change
 * - Continuous frame-synced spin that pauses & resumes smoothly without jumping
 * - Curved bottom carousel keyed by track identity so discs smoothly glide along the arc
 * - Top clip/seek ruler with animated 3-bar scrubber and tracking lime-green (#A8E32E) delta pill
 * - Tactile press-scale feedback on interactive pills
 */
@Composable
internal fun VinylPickerPlayerView(
    params: StyledPlayerParams,
    modifier: Modifier = Modifier,
) {
    val state = params.state
    val tracks = state.tracks.ifEmpty { listOf(params.currentTrack) }
    val count = tracks.size
    val currentIndex = state.currentTrackIndex.coerceIn(0, (count - 1).coerceAtLeast(0))

    var selectedIdx by remember(count) { mutableIntStateOf(currentIndex) }
    LaunchedEffect(currentIndex) {
        selectedIdx = currentIndex
    }
    val safeSelectedIdx = selectedIdx.coerceIn(0, (count - 1).coerceAtLeast(0))
    val selectedTrack = tracks.getOrNull(safeSelectedIdx) ?: params.currentTrack
    val activeSecs = if (safeSelectedIdx == currentIndex) {
        params.totalSecs.coerceAtLeast(1)
    } else {
        selectedTrack.secs.coerceAtLeast(1)
    }

    var clipLenIdx by remember { mutableIntStateOf(1) } // 30 sec default
    val clipLen = CLIP_LENGTHS[clipLenIdx]
    var isRulerDragging by remember { mutableStateOf(false) }
    var dragStartSecs by remember { mutableIntStateOf(state.positionSecs.coerceIn(0, activeSecs)) }
    var dragFromSecs by remember { mutableIntStateOf(state.positionSecs.coerceIn(0, activeSecs)) }

    var toastMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(1700)
            toastMsg = null
        }
    }

    // Stage entrance animation (enter 0.45s cubic-bezier(0.22, 1, 0.36, 1))
    var stageVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stageVisible = true }
    val stageAlpha by animateFloatAsState(
        targetValue = if (stageVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 450, easing = StageEnterEasing),
        label = "vinylStageAlpha",
    )
    val stageOffsetY by animateDpAsState(
        targetValue = if (stageVisible) 0.dp else 16.dp,
        animationSpec = tween(durationMillis = 450, easing = StageEnterEasing),
        label = "vinylStageY",
    )

    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Swipe offset for the active hero spinning vinyl disc
    val heroDragX = remember { Animatable(0f) }

    // Continuous smooth 9s/rev spin that pauses & resumes cleanly from the exact same angle
    var spinAngle by remember { mutableFloatStateOf(0f) }
    val shouldSpin = state.isPlaying && safeSelectedIdx == currentIndex
    LaunchedEffect(shouldSpin) {
        if (!shouldSpin) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    spinAngle = (spinAngle + dtSec * 40f) % 360f
                }
                lastNanos = now
            }
        }
    }

    val bg = Color(0xFF111111)
    val lime = Color(0xFFA8E32E)
    val dimFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(0.30f)
                val scale = 0.78f
                val m = FloatArray(20)
                values.copyInto(m)
                for (row in 0..2) {
                    for (col in 0..2) {
                        m[row * 5 + col] *= scale
                    }
                }
                set(ColorMatrix(m))
            }
        )
    }

    val displayPos = if (isRulerDragging) {
        dragStartSecs
    } else if (safeSelectedIdx == currentIndex) {
        state.positionSecs.coerceIn(0, activeSecs)
    } else {
        0
    }
    val displayEnd = (displayPos + clipLen).coerceAtMost(activeSecs)
    val rawProgressFrac = (displayPos.toFloat() / activeSecs.toFloat()).coerceIn(0f, 1f)
    val smoothProgressFrac by animateFloatAsState(
        targetValue = rawProgressFrac,
        animationSpec = if (isRulerDragging) tween(0) else tween(250, easing = VinylMotionEasing),
        label = "rulerMarkFrac",
    )

    val latestTotal by rememberUpdatedState(activeSecs)
    val latestOnSeek by rememberUpdatedState(params.onSeek)

    val clipLenInteraction = remember { MutableInteractionSource() }
    val clipLenPressed by clipLenInteraction.collectIsPressedAsState()
    val clipLenScale by animateFloatAsState(
        targetValue = if (clipLenPressed) 0.96f else 1f,
        animationSpec = tween(160),
        label = "clipLenScale",
    )

    val chooseInteraction = remember { MutableInteractionSource() }
    val choosePressed by chooseInteraction.collectIsPressedAsState()
    val chooseScale by animateFloatAsState(
        targetValue = if (choosePressed) 0.96f else 1f,
        animationSpec = tween(160),
        label = "chooseScale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .graphicsLayer {
                alpha = stageAlpha
                translationY = with(density) { stageOffsetY.toPx() }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle top swipe-down dismiss handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .then(params.dragModifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = params.onClose,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                )
            }

            // Top Clip/Seek Ruler Pill with tracking lime delta badge
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 26.dp),
            ) {
                val pillWidth = maxWidth
                val sideBoxWidth = 68.dp
                val pillHPad = 7.dp
                val rulerHPad = 10.dp
                val rulerStart = pillHPad + sideBoxWidth + rulerHPad
                val rulerSpan = (pillWidth - rulerStart * 2).coerceAtLeast(1.dp)

                // Pill frame
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.03f))
                        .padding(horizontal = pillHPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left time readout
                    Row(
                        modifier = Modifier
                            .width(sideBoxWidth)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.07f)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = SpotiflyPalette.formatDuration(displayPos),
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }

                    // Center interactive tick ruler
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .padding(horizontal = rulerHPad)
                            .pointerInput(safeSelectedIdx, currentIndex, activeSecs) {
                                detectTapGestures { offset ->
                                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val targetSec = (f * latestTotal).roundToInt().coerceIn(0, latestTotal)
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (safeSelectedIdx == currentIndex) {
                                        latestOnSeek(targetSec)
                                    } else {
                                        dragStartSecs = targetSec
                                    }
                                }
                            }
                            .pointerInput(safeSelectedIdx, currentIndex, activeSecs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { start ->
                                        isRulerDragging = true
                                        dragFromSecs = if (safeSelectedIdx == currentIndex) state.positionSecs else dragStartSecs
                                        val f = (start.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        dragStartSecs = (f * latestTotal).roundToInt().coerceIn(0, latestTotal)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        dragStartSecs = (f * latestTotal).roundToInt().coerceIn(0, latestTotal)
                                    },
                                    onDragEnd = {
                                        isRulerDragging = false
                                        if (safeSelectedIdx == currentIndex) {
                                            latestOnSeek(dragStartSecs.coerceIn(0, latestTotal))
                                        }
                                    },
                                    onDragCancel = { isRulerDragging = false },
                                )
                            }
                            .testTag("vinyl_picker_ruler"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val ticks = 19
                            val cy = size.height / 2f
                            for (i in 0 until ticks) {
                                val x = (i.toFloat() / (ticks - 1)) * size.width
                                val edgeFade = (1f - abs((i.toFloat() / (ticks - 1)) - 0.5f) * 1.65f).coerceIn(0.18f, 1f)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.34f * edgeFade),
                                    start = Offset(x, cy - 12.dp.toPx()),
                                    end = Offset(x, cy + 12.dp.toPx()),
                                    strokeWidth = 1.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                            // 3-bar crisp white scrubber indicator
                            val mx = smoothProgressFrac * size.width
                            drawLine(
                                color = Color.White.copy(alpha = 0.6f),
                                start = Offset(mx - 8.dp.toPx(), cy - 11.dp.toPx()),
                                end = Offset(mx - 8.dp.toPx(), cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(mx, cy - 17.dp.toPx()),
                                end = Offset(mx, cy + 17.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.6f),
                                start = Offset(mx + 8.dp.toPx(), cy - 11.dp.toPx()),
                                end = Offset(mx + 8.dp.toPx(), cy + 11.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Right clip-end readout (tap cycles 15 / 30 / 60 sec)
                    Row(
                        modifier = Modifier
                            .width(sideBoxWidth)
                            .height(48.dp)
                            .graphicsLayer {
                                scaleX = clipLenScale
                                scaleY = clipLenScale
                            }
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .testTag("vinyl_picker_clip_len")
                            .clickable(
                                interactionSource = clipLenInteraction,
                                indication = null,
                                onClick = {
                                    clipLenIdx = (clipLenIdx + 1) % CLIP_LENGTHS.size
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    toastMsg = "Clip: ${CLIP_LENGTHS[clipLenIdx]} sec"
                                },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = SpotiflyPalette.formatDuration(displayEnd),
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.68f),
                        )
                    }
                }

                // Floating lime-green pill badge tracking markX with fade + rise + scale animation
                val deltaSecs = dragStartSecs - dragFromSecs
                val deltaLabel = when {
                    isRulerDragging -> {
                        val signStr = if (deltaSecs < 0) "-" else "+"
                        val absD = abs(deltaSecs)
                        if (absD < 60) "$signStr$absD sec" else "$signStr${SpotiflyPalette.formatDuration(absD)}"
                    }
                    else -> "$clipLen sec"
                }
                val showPill = isRulerDragging || toastMsg?.startsWith("Clip:") == true
                val pillAlpha by animateFloatAsState(
                    targetValue = if (showPill) 1f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "pillAlpha",
                )
                val pillY by animateDpAsState(
                    targetValue = if (showPill) (-26).dp else (-18).dp,
                    animationSpec = tween(durationMillis = 220, easing = VinylMotionEasing),
                    label = "pillY",
                )
                val pillScale by animateFloatAsState(
                    targetValue = if (showPill) 1f else 0.9f,
                    animationSpec = tween(durationMillis = 220, easing = VinylMotionEasing),
                    label = "pillScale",
                )
                val pillCenterOffset = (rulerStart + rulerSpan * smoothProgressFrac - 34.dp)
                    .coerceIn(0.dp, (pillWidth - 68.dp).coerceAtLeast(0.dp))

                Box(
                    modifier = Modifier
                        .offset(x = pillCenterOffset, y = pillY)
                        .graphicsLayer {
                            alpha = pillAlpha
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .widthIn(min = 68.dp)
                        .height(31.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(lime)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = deltaLabel,
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF121212),
                        maxLines = 1,
                    )
                }
            }

            // Toast confirmation pill
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = toastMsg != null && !toastMsg!!.startsWith("Clip:"),
                    enter = fadeIn(tween(180)) + slideInVertically { -it / 3 },
                    exit = fadeOut(tween(180)) + slideOutVertically { -it / 3 },
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = toastMsg.orEmpty(),
                            fontFamily = SchibstedGroteskFontFamily,
                            fontSize = 12.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.35f))

            // Layered Hero spinning full-cover vinyl discs (exact Pvin.dc.html bigs transitions)
            val heroThresholdPx = with(density) { 64.dp.toPx() }
            val heroSize = 290.dp
            Box(
                modifier = Modifier
                    .size(heroSize)
                    .pointerInput(count, safeSelectedIdx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    when {
                                        count > 1 && heroDragX.value <= -heroThresholdPx -> {
                                            selectedIdx = (safeSelectedIdx + 1) % count
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            heroDragX.snapTo(0f)
                                        }
                                        count > 1 && heroDragX.value >= heroThresholdPx -> {
                                            selectedIdx = (safeSelectedIdx - 1 + count) % count
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            heroDragX.snapTo(0f)
                                        }
                                        else -> {
                                            heroDragX.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.78f, stiffness = 400f),
                                            )
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { heroDragX.animateTo(0f, spring()) }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    heroDragX.snapTo((heroDragX.value + dragAmount).coerceIn(-180f, 180f))
                                }
                            },
                        )
                    }
                    .testTag("vinyl_picker_hero_disc"),
                contentAlignment = Alignment.Center,
            ) {
                // Render the active track and its immediate neighbors keyed by track id so
                // outgoing and incoming discs animate simultaneously (slide ±90dp, tilt ±28°, scale 0.86, fade).
                tracks.forEachIndexed { idx, track ->
                    val d = circularDelta(idx, safeSelectedIdx, count)
                    if (abs(d) > 2 && count > 5) return@forEachIndexed
                    key(track.id) {
                        val isActive = d == 0
                        val clampedD = d.coerceIn(-1, 1)
                        val targetX by animateDpAsState(
                            targetValue = if (isActive) 0.dp else (clampedD * 96).dp,
                            animationSpec = tween(durationMillis = 550, easing = VinylMotionEasing),
                            label = "bigX_${track.id}",
                        )
                        val targetRot by animateFloatAsState(
                            targetValue = if (isActive) 0f else clampedD * 28f,
                            animationSpec = tween(durationMillis = 550, easing = VinylMotionEasing),
                            label = "bigRot_${track.id}",
                        )
                        val targetScale by animateFloatAsState(
                            targetValue = if (isActive) 1f else 0.86f,
                            animationSpec = tween(durationMillis = 550, easing = VinylMotionEasing),
                            label = "bigScale_${track.id}",
                        )
                        val targetAlpha by animateFloatAsState(
                            targetValue = if (isActive) 1f else 0f,
                            animationSpec = tween(durationMillis = 450, easing = VinylMotionEasing),
                            label = "bigAlpha_${track.id}",
                        )
                        val dragShift = if (isActive) heroDragX.value else 0f
                        val dragRot = (dragShift / 14f).coerceIn(-18f, 18f)
                        val dragScaleDrop = (abs(dragShift) / 1400f).coerceIn(0f, 0.1f)

                        if (targetAlpha > 0.01f || isActive) {
                            Box(
                                modifier = Modifier
                                    .size(heroSize)
                                    .zIndex(if (isActive) 2f else 1f)
                                    .graphicsLayer {
                                        alpha = targetAlpha
                                        translationX = targetX.toPx() + dragShift
                                        rotationZ = targetRot + dragRot
                                        scaleX = targetScale - dragScaleDrop
                                        scaleY = targetScale - dragScaleDrop
                                    }
                                    .shadow(
                                        elevation = if (isActive) 24.dp else 8.dp,
                                        shape = CircleShape,
                                        ambientColor = Color.Black,
                                        spotColor = Color.Black,
                                    )
                                    .clip(CircleShape)
                                    .clickable(
                                        enabled = isActive,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            if (safeSelectedIdx == currentIndex) {
                                                params.onTogglePlayPause()
                                            } else {
                                                params.onPlayTrack(track.id)
                                                toastMsg = "Now spinning: ${track.title}"
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Spinning full-cover vinyl record
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            rotationZ = if (isActive) spinAngle else 0f
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FullCoverVinylDisc(
                                        thumbnailUrl = track.thumbnailUrl,
                                        contentDescription = track.title,
                                        vinylOverlayAlpha = 0.24f,
                                        grooveAlpha = 0.09f,
                                        showSheen = true,
                                        showInnerRing = true,
                                        innerRingTint = Color.Black.copy(alpha = 0.16f),
                                        innerRingStroke = Color.White.copy(alpha = 0.12f),
                                        spindleFraction = 0.048f,
                                        spindleHoleColor = Color(0xFF0C0C0C),
                                        rimBorderColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                // Vertical side micro-label matching Pvin.dc.html
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = 202.dp, y = (-32).dp)
                                        .graphicsLayer {
                                            rotationZ = 90f
                                            transformOrigin = TransformOrigin(0f, 0f)
                                        }
                                        .widthIn(max = 104.dp),
                                ) {
                                    Text(
                                        text = track.title,
                                        fontFamily = SchibstedGroteskFontFamily,
                                        fontSize = 7.sp,
                                        lineHeight = 9.sp,
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        fontFamily = SchibstedGroteskFontFamily,
                                        fontSize = 7.sp,
                                        lineHeight = 9.sp,
                                        color = Color.White.copy(alpha = 0.56f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track title & artist line
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 28.dp),
            ) {
                Text(
                    text = selectedTrack.title,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 220.dp),
                )
                Text(
                    text = "·",
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 15.sp,
                )
                Text(
                    text = selectedTrack.artist,
                    fontFamily = SchibstedGroteskFontFamily,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.weight(0.45f))

            // Curved dark bottom sheet with smooth-gliding mini vinyl carousel + "This one!" button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(topStart = 84.dp, topEnd = 84.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF191919), Color(0xFF121212)),
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(topStart = 84.dp, topEnd = 84.dp),
                    )
                    .navigationBarsPadding(),
            ) {
                // Sheet handle
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .width(36.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                )

                // Curved 5-record mini vinyl carousel keyed by track.id so records glide along the arc
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .padding(top = 34.dp)
                        .pointerInput(count, safeSelectedIdx) {
                            var acc = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { acc = 0f },
                                onDragEnd = {
                                    if (count > 1 && abs(acc) > 48f) {
                                        selectedIdx = if (acc < 0) {
                                            (safeSelectedIdx + 1) % count
                                        } else {
                                            (safeSelectedIdx - 1 + count) % count
                                        }
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    acc = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    acc += dragAmount
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    tracks.forEachIndexed { idx, track ->
                        val d = circularDelta(idx, safeSelectedIdx, count)
                        val absD = abs(d)
                        // Keep up to |d| <= 3 composed so discs smoothly enter/exit the arc edges
                        if (absD > 3 && count > 7) return@forEachIndexed
                        key(track.id) {
                            val clampedAbs = absD.coerceAtMost(3)
                            val sgn = d.toFloat().sign
                            val targetX = when (clampedAbs) {
                                0 -> 0.dp
                                1 -> (104f * sgn).dp
                                2 -> (174f * sgn).dp
                                else -> (235f * sgn).dp
                            }
                            val targetY = when (clampedAbs) {
                                0 -> (-6).dp
                                1 -> 18.dp
                                2 -> 54.dp
                                else -> 82.dp
                            }
                            val targetScaleVal = when (absD) {
                                0 -> 0.96f
                                1 -> 0.74f
                                2 -> 0.70f
                                else -> 0.62f
                            }
                            val targetAlphaVal = when (absD) {
                                0 -> 1f
                                1 -> 0.85f
                                2 -> 0.60f
                                else -> 0f
                            }

                            val ox by animateDpAsState(
                                targetValue = targetX,
                                animationSpec = tween(durationMillis = 500, easing = VinylMotionEasing),
                                label = "recX_${track.id}",
                            )
                            val oy by animateDpAsState(
                                targetValue = targetY,
                                animationSpec = tween(durationMillis = 500, easing = VinylMotionEasing),
                                label = "recY_${track.id}",
                            )
                            val scale by animateFloatAsState(
                                targetValue = targetScaleVal,
                                animationSpec = tween(durationMillis = 500, easing = VinylMotionEasing),
                                label = "recScale_${track.id}",
                            )
                            val alpha by animateFloatAsState(
                                targetValue = targetAlphaVal,
                                animationSpec = tween(durationMillis = 400, easing = VinylMotionEasing),
                                label = "recAlpha_${track.id}",
                            )
                            val ringAlpha by animateFloatAsState(
                                targetValue = if (absD == 0) 0.30f else 0f,
                                animationSpec = tween(durationMillis = 320),
                                label = "recRing_${track.id}",
                            )

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(ox.roundToPx(), oy.roundToPx()) }
                                    .zIndex(if (absD == 0) 3f else if (absD == 1) 2f else 1f)
                                    .size(128.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    }
                                    .clickable(
                                        enabled = absD <= 2,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            selectedIdx = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Selection outer halo ring
                                if (ringAlpha > 0.01f) {
                                    Box(
                                        modifier = Modifier
                                            .size(126.dp)
                                            .border(1.dp, Color.White.copy(alpha = ringAlpha), CircleShape),
                                    )
                                }
                                FullCoverVinylDisc(
                                    thumbnailUrl = track.thumbnailUrl,
                                    contentDescription = track.title,
                                    colorFilter = if (absD == 0) null else dimFilter,
                                    vinylOverlayAlpha = 0.22f,
                                    grooveAlpha = 0.14f,
                                    showSheen = true,
                                    spindleFraction = 0.062f,
                                    spindleHoleColor = Color(0xFF0C0C0C),
                                    rimBorderColor = Color.White.copy(alpha = 0.30f),
                                    rimBorderWidth = 1.5.dp,
                                    modifier = Modifier.size(104.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom "This one!" pill button with tactile press scale
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                        .graphicsLayer {
                            scaleX = chooseScale
                            scaleY = chooseScale
                        }
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(25.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .testTag("vinyl_picker_choose_button")
                        .clickable(
                            interactionSource = chooseInteraction,
                            indication = null,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (safeSelectedIdx == currentIndex) {
                                    if (!state.isPlaying) params.onTogglePlayPause()
                                } else {
                                    params.onPlayTrack(selectedTrack.id)
                                }
                                toastMsg = "Now spinning: ${selectedTrack.title}"
                            },
                        )
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "This one!",
                        fontFamily = SchibstedGroteskFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
