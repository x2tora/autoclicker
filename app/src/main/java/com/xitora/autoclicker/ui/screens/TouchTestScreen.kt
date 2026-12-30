package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.persistentGlow
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchGlow
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

private data class NormalizedTapPoint(val nx: Float, val ny: Float)

@Composable
fun TouchTestScreen(
    onBack: () -> Unit,
    onTestOverlay: (() -> Unit)? = null,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val haptics = LocalColorOSHaptics.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val hostView = LocalView.current

    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lastIntervalMs by remember { mutableLongStateOf(0L) }
    var liveCps by remember { mutableDoubleStateOf(0.0) }
    var jitterMs by remember { mutableDoubleStateOf(0.0) }
    var lastLocalCoord by remember { mutableStateOf("-") }
    var lastAbsCoord by remember { mutableStateOf("-") }
    var lastTapOffset by remember { mutableStateOf(Offset.Unspecified) }
    var padOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var padSize by remember { mutableStateOf(IntSize.Zero) }

    val recentTimestamps = remember { mutableStateListOf<Long>() }
    val recentIntervals = remember { mutableStateListOf<Long>() }
    val scatterPoints = remember { mutableStateListOf<NormalizedTapPoint>() }

    val iconPulse = remember { Animatable(1f) }
    val rippleProgress = remember { Animatable(1f) }

    val padShape = IrisDesign.shapes.xl

    IrisLargeTitleScaffold(
        title = stringResource(R.string.touch_test_title),
        subtitle = stringResource(R.string.touch_test_subtitle),
        scrollOffset = { scrollState.value.toFloat() },
        navigationIcon = { IrisBackButton(onBack) },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val padHeight = (maxHeight - 430.dp).coerceAtLeast(220.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = spacing.lg),
            ) {
                LargeTitle()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = stringResource(R.string.touch_test_count),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xs))
                            IrisOdometerText(
                                text = tapCount.toString(),
                                style = IrisDesign.type.numericDisplay.copy(fontWeight = FontWeight.Bold),
                                color = surfaces.actionStart,
                            )
                        }
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = stringResource(R.string.touch_test_interval),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xs))
                            IrisOdometerText(
                                text = if (lastIntervalMs > 0L) "${lastIntervalMs}ms" else "-",
                                style = IrisDesign.type.numericDisplay.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentText,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = stringResource(R.string.touch_test_cps),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xxs))
                            IrisText(
                                text = if (tapCount >= 2) String.format(Locale.US, "%.1f/s", liveCps) else "-",
                                style = IrisDesign.type.numericHeadline,
                                color = colors.content,
                            )
                        }
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = stringResource(R.string.touch_test_jitter),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xxs))
                            IrisText(
                                text = if (recentIntervals.size >= 2) String.format(Locale.US, "±%.1fms", jitterMs) else "-",
                                style = IrisDesign.type.numericHeadline,
                                color = colors.content,
                            )
                        }
                    }

                    IrisHairlineGroup {
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.touch_test_abs_coord),
                                trailing = {
                                    IrisText(
                                        text = lastAbsCoord,
                                        style = IrisDesign.type.numericBodySmall,
                                        color = colors.accentText,
                                    )
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.touch_test_local_coord),
                                trailing = {
                                    IrisText(
                                        text = lastLocalCoord,
                                        style = IrisDesign.type.numericBodySmall,
                                        color = colors.contentSecondary,
                                    )
                                },
                            )
                        }
                    }

                    val padAmbient = when {
                        tapCount > 0 -> Modifier.persistentGlow(
                            color = surfaces.actionStart,
                            spread = 14.dp,
                            offsetY = 4.dp,
                            alpha = if (surfaces.isDark) 0.22f else 0.14f,
                        )
                        !surfaces.isDark -> Modifier.softShadow(
                            shape = padShape,
                            blur = 14.dp,
                            color = surfaces.shadowAmbient,
                            offsetY = 4.dp,
                            cutOut = false,
                        )
                        else -> Modifier
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(padHeight)
                            .then(padAmbient)
                            .clip(padShape)
                            .background(surfaces.surfaceBase)
                            .border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(listOf(surfaces.heroRimTop, surfaces.heroRimBottom)),
                                shape = padShape,
                            )
                            .touchGlow(strength = 0.22f, radius = 140.dp)
                            .onGloballyPositioned { coords ->
                                padOriginInWindow = coords.positionInWindow()
                                padSize = coords.size
                            }
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val now = System.currentTimeMillis()
                                    if (lastTapMs > 0L) {
                                        val delta = (now - lastTapMs).coerceAtLeast(1L)
                                        lastIntervalMs = delta
                                        recentIntervals.add(delta)
                                        if (recentIntervals.size > 16) recentIntervals.removeAt(0)
                                        if (recentIntervals.size >= 2) {
                                            val mean = recentIntervals.average()
                                            val variance = recentIntervals.map { (it - mean) * (it - mean) }.average()
                                            jitterMs = sqrt(variance)
                                        }
                                    }
                                    lastTapMs = now
                                    recentTimestamps.add(now)
                                    val cutoff = now - 2_000L
                                    while (recentTimestamps.isNotEmpty() && recentTimestamps.first() < cutoff) {
                                        recentTimestamps.removeAt(0)
                                    }
                                    liveCps = if (recentTimestamps.size >= 2) {
                                        val spanSec = ((now - recentTimestamps.first()).coerceAtLeast(100L)) / 1000.0
                                        (recentTimestamps.size - 1) / spanSec
                                    } else {
                                        0.0
                                    }

                                    tapCount++
                                    lastLocalCoord = "${offset.x.roundToInt()}, ${offset.y.roundToInt()}"
                                    val winLoc = IntArray(2)
                                    hostView.getLocationOnScreen(winLoc)
                                    val absX = (winLoc[0] + padOriginInWindow.x + offset.x).roundToInt()
                                    val absY = (winLoc[1] + padOriginInWindow.y + offset.y).roundToInt()
                                    lastAbsCoord = "$absX, $absY"
                                    lastTapOffset = offset

                                    if (padSize.width > 0 && padSize.height > 0) {
                                        scatterPoints.add(
                                            NormalizedTapPoint(
                                                nx = (offset.x / padSize.width).coerceIn(0f, 1f),
                                                ny = (offset.y / padSize.height).coerceIn(0f, 1f),
                                            ),
                                        )
                                        if (scatterPoints.size > 120) scatterPoints.removeAt(0)
                                    }

                                    haptics.perform(IrisHaptic.Tap)
                                    scope.launch {
                                        iconPulse.snapTo(0.88f)
                                        iconPulse.animateTo(1f, animationSpec = motion.bouncyFloat)
                                    }
                                    scope.launch {
                                        rippleProgress.snapTo(0f)
                                        rippleProgress.animateTo(1f, animationSpec = motion.smoothFloat)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle scatter heatmap layers
                            val heatRadius = 22.dp.toPx()
                            val dotRadius = 3.2.dp.toPx()
                            scatterPoints.forEachIndexed { idx, pt ->
                                val center = Offset(pt.nx * size.width, pt.ny * size.height)
                                val isLatest = idx == scatterPoints.lastIndex
                                drawCircle(
                                    color = colors.accent.copy(alpha = if (isLatest) 0.24f else 0.10f),
                                    radius = if (isLatest) heatRadius * 1.15f else heatRadius,
                                    center = center,
                                )
                                drawCircle(
                                    color = if (isLatest) surfaces.actionStart else colors.accent.copy(alpha = 0.72f),
                                    radius = if (isLatest) dotRadius * 1.4f else dotRadius,
                                    center = center,
                                )
                            }

                            val p = rippleProgress.value
                            if (lastTapOffset != Offset.Unspecified && p < 1f) {
                                val radius = 16.dp.toPx() + p * 96.dp.toPx()
                                drawCircle(
                                    color = surfaces.actionStart.copy(alpha = (1f - p) * 0.14f),
                                    radius = radius,
                                    center = lastTapOffset,
                                )
                                drawCircle(
                                    color = surfaces.actionStart.copy(alpha = (1f - p) * 0.38f),
                                    radius = radius,
                                    center = lastTapOffset,
                                    style = Stroke(width = (1f - p) * 3.dp.toPx() + 0.5.dp.toPx()),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(spacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            if (tapCount == 0) {
                                IrisIconTile(
                                    icon = SolarIcons.Touch,
                                    color = surfaces.actionStart,
                                    size = 56.dp,
                                    shape = IrisDesign.shapes.pill,
                                    modifier = Modifier.graphicsLayer {
                                        val s = iconPulse.value
                                        scaleX = s
                                        scaleY = s
                                    },
                                )
                                IrisText(
                                    text = stringResource(R.string.touch_test_pad_hint),
                                    style = IrisDesign.type.bodySmall,
                                    color = colors.contentSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        if (scatterPoints.isNotEmpty()) {
                            IrisText(
                                text = stringResource(R.string.touch_test_samples, scatterPoints.size),
                                style = IrisDesign.type.numericCaption,
                                color = colors.contentTertiary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(spacing.sm),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisSecondaryButton(
                            text = stringResource(R.string.touch_test_reset),
                            leadingIcon = SolarIcons.Refresh,
                            onClick = {
                                tapCount = 0
                                lastTapMs = 0L
                                lastIntervalMs = 0L
                                liveCps = 0.0
                                jitterMs = 0.0
                                lastLocalCoord = "-"
                                lastAbsCoord = "-"
                                lastTapOffset = Offset.Unspecified
                                recentTimestamps.clear()
                                recentIntervals.clear()
                                scatterPoints.clear()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (onTestOverlay != null) {
                            IrisPrimaryButton(
                                text = stringResource(R.string.touch_test_overlay_cta),
                                leadingIcon = SolarIcons.Play,
                                color = surfaces.actionStart,
                                onClick = onTestOverlay,
                                modifier = Modifier.weight(1.2f),
                            )
                        }
                    }
                }
            }
        }
    }
}
