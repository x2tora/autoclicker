package dev.irisui.popups

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme
import dev.irisui.core.OverlayPortal
import dev.irisui.core.SmoothRoundedCornerShape
import dev.irisui.core.rubberBand
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.GlassStyle
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.glass
import dev.irisui.effects.softShadow
import kotlinx.coroutines.launch

/**
 * Bottom sheet. Slides up from the bottom, supports drag-to-dismiss (with rubber band resistance
 * upwards and springy return), and dims the page behind it. When [floatingCard] is true, renders
 * as a detached all-around-rounded glass card rising from the bottom with elevation shadow and
 * specular rim border.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IrisBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    fullHeight: Boolean = false,
    showHandle: Boolean = false,
    floatingCard: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = IrisTheme.colors
    val transition = rememberPopupTransition(
        visible,
        enterSpec = if (floatingCard) {
            spring(dampingRatio = 0.86f, stiffness = 310f)
        } else {
            spring(dampingRatio = 1f, stiffness = 196f)
        },
        exitSpec = if (floatingCard) {
            spring(dampingRatio = 1f, stiffness = 340f)
        } else {
            spring(dampingRatio = 1f, stiffness = 272f)
        },
    )
    if (!transition.shown) return

    val haptics = LocalColorOSHaptics.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragOffset = remember { Animatable(0f) }
    val sheetHeight = remember { FloatRef(0f) }
    var rawDrag by remember { mutableFloatStateOf(0f) }
    val overscrollLimit = with(density) { (if (floatingCard) 44.dp else 72.dp).toPx() }
    val overscrollOverhang = if (floatingCard) 0.dp else 88.dp
    val extraTravelPx = with(density) { 48.dp.toPx() }

    LaunchedEffect(visible) {
        if (visible) {
            dragOffset.snapTo(0f)
            rawDrag = 0f
        }
    }

    val cardShape: Shape = if (floatingCard) {
        remember { SmoothRoundedCornerShape(28.dp, smoothing = 0.55f) }
    } else {
        IrisTheme.shapes.sheet
    }
    val glassStyle: GlassStyle = if (floatingCard) GlassDefaults.dialog() else GlassDefaults.bottomSheet()

    OverlayPortal {
        BackHandler(enabled = visible) { onDismissRequest() }
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val h = sheetHeight.value
                        val dragFraction = if (h > 0f) (dragOffset.value / h).coerceIn(0f, 1f) else 0f
                        alpha = (transition.progress.value * (1f - dragFraction)).coerceIn(0f, 1f)
                    }
                    .background(colors.scrim)
                    .pointerInput(Unit) { detectTapGestures { onDismissRequest() } },
            )
            if (floatingCard) {
                val topRim = Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.82f)
                val bottomRim = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
                val cardShadowColor = Color.Black.copy(alpha = if (colors.isDark) 0.48f else 0.18f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom),
                        )
                        .statusBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier
                            .fillMaxWidth()
                            .then(if (fullHeight) Modifier.fillMaxHeight() else Modifier)
                            .onSizeChanged { sheetHeight.value = it.height.toFloat() }
                            .graphicsLayer {
                                val p = transition.progress.value
                                val h = if (sheetHeight.value > 0f) sheetHeight.value + extraTravelPx else 1800f
                                translationY = (1f - p) * h + dragOffset.value
                                val s = 0.94f + 0.06f * p
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                alpha = (p * 1.35f).coerceIn(0f, 1f)
                            }
                            .softShadow(
                                shape = cardShape,
                                blur = 26.dp,
                                color = cardShadowColor,
                                offsetY = 10.dp,
                            )
                            .pointerInput(floatingCard) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val tracker = VelocityTracker()
                                    tracker.addPosition(down.uptimeMillis, down.position)
                                    val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                                    if (slop != null) {
                                        rawDrag = dragOffset.value
                                        verticalDrag(slop.id) { change ->
                                            val dy = change.position.y - change.previousPosition.y
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            rawDrag += dy
                                            val shown = if (rawDrag >= 0f) rawDrag else -rubberBand(-rawDrag, overscrollLimit)
                                            scope.launch { dragOffset.snapTo(shown) }
                                        }
                                        val velocity = tracker.calculateVelocity().y
                                        val shouldDismiss = dragOffset.value > sheetHeight.value * 0.38f || velocity > 1200f
                                        scope.launch {
                                            if (shouldDismiss) {
                                                haptics.perform(IrisHaptic.Tick)
                                                onDismissRequest()
                                            } else {
                                                haptics.perform(IrisHaptic.Edge)
                                                dragOffset.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.92f, stiffness = 240f),
                                                    initialVelocity = velocity,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        SheetGlassBackground(cardShape, glassStyle, Modifier.matchParentSize())
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .then(if (fullHeight) Modifier.fillMaxHeight() else Modifier)
                                .graphicsLayer {}
                                .clip(cardShape)
                                .drawWithCache {
                                    val outline = cardShape.createOutline(size, layoutDirection, this)
                                    val rimBrush = Brush.verticalGradient(listOf(topRim, bottomRim))
                                    val stroke = Stroke(width = 0.75.dp.toPx())
                                    onDrawWithContent {
                                        drawContent()
                                        drawOutline(outline, brush = rimBrush, style = stroke)
                                    }
                                },
                        ) {
                            if (showHandle) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(top = 10.dp, bottom = 6.dp)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(IrisTheme.shapes.pill)
                                        .background(colors.content.copy(alpha = 0.22f)),
                                )
                            }
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (fullHeight) Modifier.weight(1f) else Modifier),
                                content = content,
                            )
                        }
                    }
                }
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier
                            .fillMaxWidth()
                            .then(if (fullHeight) Modifier.fillMaxHeight().statusBarsPadding() else Modifier.statusBarsPadding().padding(top = 24.dp))
                            // Extend the rendered glass sheet below the bottom edge so upward rubber-band drag never reveals a clipped edge.
                            .layout { measurable, constraints ->
                                val extraPx = overscrollOverhang.roundToPx()
                                val expandedMax = if (constraints.hasBoundedHeight) {
                                    (constraints.maxHeight + extraPx).coerceAtLeast(0)
                                } else {
                                    constraints.maxHeight
                                }
                                val expandedMin = if (constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight) {
                                    expandedMax
                                } else {
                                    constraints.minHeight
                                }
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = expandedMin, maxHeight = expandedMax),
                                )
                                val visibleHeight = (placeable.height - extraPx).coerceAtLeast(0)
                                sheetHeight.value = visibleHeight.toFloat()
                                layout(placeable.width, visibleHeight) {
                                    placeable.place(0, 0)
                                }
                            }
                            .graphicsLayer {
                                val h = if (sheetHeight.value > 0f) sheetHeight.value else 2400f
                                translationY = (1f - transition.progress.value) * h + dragOffset.value
                            }
                            .pointerInput(floatingCard) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val tracker = VelocityTracker()
                                    tracker.addPosition(down.uptimeMillis, down.position)
                                    val slop = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                                    if (slop != null) {
                                        rawDrag = dragOffset.value
                                        verticalDrag(slop.id) { change ->
                                            val dy = change.position.y - change.previousPosition.y
                                            change.consume()
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            rawDrag += dy
                                            val shown = if (rawDrag >= 0f) rawDrag else -rubberBand(-rawDrag, overscrollLimit)
                                            scope.launch { dragOffset.snapTo(shown) }
                                        }
                                        val velocity = tracker.calculateVelocity().y
                                        val shouldDismiss = dragOffset.value > sheetHeight.value * 0.5f
                                        scope.launch {
                                            if (shouldDismiss) {
                                                haptics.perform(IrisHaptic.Tick)
                                                onDismissRequest()
                                            } else {
                                                haptics.perform(IrisHaptic.Edge)
                                                dragOffset.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 1.2f, stiffness = 169f),
                                                    initialVelocity = velocity,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        SheetGlassBackground(cardShape, glassStyle, Modifier.matchParentSize())
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .then(if (fullHeight) Modifier.fillMaxHeight() else Modifier)
                                .graphicsLayer {}
                                .clip(cardShape),
                        ) {
                            if (showHandle) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(top = 10.dp, bottom = 6.dp)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(IrisTheme.shapes.pill)
                                        .background(colors.content.copy(alpha = 0.22f)),
                                )
                            }
                            Column(
                                Modifier
                                    .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime).only(WindowInsetsSides.Bottom))
                                    .padding(bottom = overscrollOverhang),
                                content = content,
                            )
                        }
                    }
                }
            }
        }
    }
}

private class FloatRef(var value: Float = 0f)

@Composable
private fun SheetGlassBackground(shape: Shape, style: GlassStyle, modifier: Modifier = Modifier) {
    // Kept as a separate sibling layer so text input and cursor blinks never invalidate the sheet blur.
    Box(modifier.graphicsLayer {}.glass(shape, style))
}
