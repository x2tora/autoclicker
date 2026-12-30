package com.xitora.autoclicker.ui.theme.iris

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.TouchDragAxes
import dev.irisui.effects.TouchMotionDefaults
import dev.irisui.effects.persistentGlow
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.delay

/**
 * Unified pressable modifier providing Iris micro-scale feedback, press highlight, and haptics.
 * Apply BEFORE `.clip(shape).background(...)` so the shrink and highlight wrap the full surface.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.irisPressable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = IrisDesign.shapes.sm,
    pressedScale: Float = 0.97f,
    highlightAlpha: Float = IrisTheme.colors.pressOverlay.alpha,
    haptic: IrisHaptic? = IrisHaptic.Tap,
    longClickHaptic: IrisHaptic? = IrisHaptic.LongPress,
    lightweight: Boolean = false,
): Modifier {
    val haptics = LocalColorOSHaptics.current
    val overlay = IrisTheme.colors.pressOverlay
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (haptic != null) haptics.perform(haptic)
                onClick()
            },
            onLongClick = {
                if (longClickHaptic != null) haptics.perform(longClickHaptic)
                onLongClick()
            },
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (haptic != null) haptics.perform(haptic)
                onClick()
            },
        )
    }
    if (lightweight) {
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed && enabled) pressedScale else 1f,
            animationSpec = IrisDesign.motion.snappyFloat,
            label = "pressScale",
        )
        return this
            .graphicsLayer {
                if (scale != 1f) {
                    scaleX = scale
                    scaleY = scale
                }
            }
            .then(clickMod)
    }
    return this
        .touchMotion(
            enabled = enabled,
            shape = shape,
            dragAxes = TouchDragAxes.None,
            claimAxes = TouchDragAxes.None,
            pressedScale = pressedScale,
            highlight = overlay.copy(alpha = 1f),
            highlightAlpha = highlightAlpha,
            highlightIn = TouchMotionDefaults.RowHighlightIn,
            highlightOut = TouchMotionDefaults.RowHighlightOut,
        )
        .then(clickMod)
}

/**
 * Tier 1 — Primary / Hero surface.
 * Uses `xl` (24dp) squircle, top-lit gradient hairline rim, and optional ambient glow
 * (zero real-time blur so it stays locked at 60/120fps inside scrolling feeds).
 */
@Composable
fun IrisHeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = IrisDesign.shapes.xl,
    containerColor: Color = IrisDesign.surfaces.surfaceBase,
    glowColor: Color? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(IrisDesign.spacing.md),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaces = IrisDesign.surfaces
    val isDark = surfaces.isDark
    val useHeroGradient = containerColor == surfaces.surfaceBase
    val shadowColor = glowColor?.copy(alpha = if (isDark) 0.16f else 0.10f) ?: surfaces.shadowAmbient
    val topBorder = borderColor?.copy(alpha = if (isDark) 0.44f else 0.28f)
        ?: glowColor?.copy(alpha = if (isDark) 0.44f else 0.26f)
        ?: surfaces.heroRimTop
    val midBorder = surfaces.hairline
    val bottomBorder = borderColor?.copy(alpha = if (isDark) 0.18f else 0.12f)
        ?: glowColor?.copy(alpha = if (isDark) 0.14f else 0.08f)
        ?: surfaces.heroRimBottom

    val surfaceDrawMod = Modifier
        .softShadow(shape = shape, blur = 20.dp, offsetY = 8.dp, color = shadowColor, cutOut = false)
        .clip(shape)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val baseBrush = if (useHeroGradient) {
                Brush.verticalGradient(listOf(surfaces.heroGradientTop, surfaces.heroGradientBottom))
            } else null
            val accentWash = glowColor?.let {
                Brush.verticalGradient(
                    0f to it.copy(alpha = if (isDark) 0.14f else 0.08f),
                    0.55f to it.copy(alpha = if (isDark) 0.04f else 0.02f),
                    1f to Color.Transparent,
                )
            }
            val rimBrush = Brush.verticalGradient(
                0f to topBorder,
                0.45f to midBorder,
                1f to bottomBorder,
            )
            val borderStroke = Stroke(width = 0.75.dp.toPx() * 2f)
            onDrawWithContent {
                if (baseBrush != null) {
                    drawOutline(outline, brush = baseBrush)
                } else {
                    drawOutline(outline, color = containerColor)
                }
                if (accentWash != null) {
                    drawOutline(outline, brush = accentWash)
                }
                drawContent()
                drawOutline(outline, brush = rimBrush, style = borderStroke)
            }
        }
    val pressMod = if (onClick != null) {
        Modifier.irisPressable(
            onClick = onClick,
            shape = shape,
            pressedScale = 0.985f,
            haptic = IrisHaptic.Tap,
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(pressMod)
            .then(surfaceDrawMod)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Tier 2 — Secondary / Container surface.
 * Uses `lg` (20dp) squircle, crisp 0.75dp hairline border, and restrained flat surface contrast.
 */
@Composable
fun IrisContainerCard(
    modifier: Modifier = Modifier,
    shape: Shape = IrisDesign.shapes.lg,
    containerColor: Color = IrisDesign.surfaces.surfaceBase,
    borderColor: Color = IrisDesign.surfaces.hairline,
    borderWidth: Dp = 0.75.dp,
    contentPadding: PaddingValues = PaddingValues(IrisDesign.spacing.md),
    onClick: (() -> Unit)? = null,
    haptic: IrisHaptic? = IrisHaptic.Tick,
    content: @Composable ColumnScope.() -> Unit,
) {
    val pressMod = if (onClick != null) {
        Modifier.irisPressable(
            onClick = onClick,
            shape = shape,
            pressedScale = 0.975f,
            haptic = haptic,
        )
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .then(pressMod)
            .clip(shape)
            .background(containerColor)
            .border(borderWidth, borderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

/** Whisper-soft 0.5dp hairline inset divider. */
@Composable
fun IrisHairlineDivider(
    modifier: Modifier = Modifier,
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    color: Color = IrisDesign.surfaces.dividerSoft,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = start, end = end)
            .height(0.5.dp)
            .background(color),
    )
}

@Stable
class IrisHairlineGroupScope internal constructor() {
    internal val items = mutableListOf<@Composable () -> Unit>()

    fun item(content: @Composable () -> Unit) {
        items += content
    }
}

/**
 * Grouped settings/list card with a crisp 0.5dp outer hairline border and
 * ultra-subtle inset dividers (or divider-free when [showDividers] is false).
 */
@Composable
fun IrisHairlineGroup(
    modifier: Modifier = Modifier,
    dividerStart: Dp = 16.dp,
    showDividers: Boolean = true,
    shape: Shape = IrisDesign.shapes.lg,
    containerColor: Color = IrisDesign.surfaces.surfaceBase,
    borderColor: Color = IrisDesign.surfaces.hairline,
    content: IrisHairlineGroupScope.() -> Unit,
) {
    val scope = IrisHairlineGroupScope().apply(content)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(0.75.dp, borderColor, shape),
    ) {
        scope.items.forEachIndexed { index, item ->
            if (showDividers && index > 0) {
                IrisHairlineDivider(start = dividerStart, end = 16.dp)
            }
            item()
        }
    }
}

/** Squircle shimmer skeleton for checking/loading states. */
@Composable
fun IrisShimmerSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = IrisDesign.shapes.sm,
) {
    val surfaces = IrisDesign.surfaces
    val transition = rememberInfiniteTransition(label = "irisShimmer")
    val shift by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "irisShimmerShift",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val width = size.width.coerceAtLeast(1f)
                val band = width * 0.55f
                val startX = shift * width - band
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            surfaces.shimmerBase,
                            surfaces.shimmerHighlight,
                            surfaces.shimmerBase,
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, size.height),
                    ),
                )
            },
    )
}

/**
 * One-shot staggered entrance animation for the first [maxAnimatedIndex] items in a list.
 * Items beyond the cap render immediately so fast scrolling never stalls.
 */
@Composable
fun IrisStaggeredItem(
    index: Int,
    maxAnimatedIndex: Int = 6,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (index !in 0 until maxAnimatedIndex) {
        content()
        return
    }
    val progress = remember { Animatable(0f) }
    val motion = IrisDesign.motion
    val slidePx = with(LocalDensity.current) { 12.dp.toPx() }

    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index * 28L)
            progress.animateTo(1f, animationSpec = motion.smoothFloat)
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * slidePx
        },
    ) {
        content()
    }
}
