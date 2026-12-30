package dev.irisui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.irisui.buttons.IrisRoundPlusButton
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.Backdrop
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalBackdrop
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.glass
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchGlow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.sqrt

/** One tab of [IrisBottomNavPill]. */
@Immutable
class NavItem(
    val label: String,
    val icon: ImageVector,
    /** Icon shown while selected (Bold Duotone icon for the active tab). */
    val selectedIcon: ImageVector = icon,
    val badgeCount: Int = 0,
)

/** Optional floating circular primary action centered in the curved cradle of [IrisBottomNavPill]. */
@Immutable
class NavCenterAction(
    val onClick: () -> Unit,
    val icon: ImageVector = IrisIcons.Plus,
    val contentDescription: String = "추가",
    val color: Color = Color.Unspecified,
    val size: Dp = 58.dp,
)

private fun buildDockedCradleTopPath(
    widthPx: Float,
    density: Density,
    fabRadius: Dp,
    fabCenterY: Dp,
    notchGap: Dp,
    shoulderRadius: Dp,
): Path {
    val cx = widthPx / 2f
    val rPx = with(density) { (fabRadius + notchGap).toPx() }
    val fabCyPx = with(density) { fabCenterY.toPx() }
    val maxShoulder = (widthPx * 0.14f).coerceAtLeast(1f)
    val fPx = with(density) { shoulderRadius.toPx() }.coerceAtMost(maxShoulder)
    val dy = (fPx - fabCyPx).coerceAtLeast(0f)
    val sum = rPx + fPx
    val dx = sqrt((sum * sum - dy * dy).coerceAtLeast(0f))
    val alphaDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

    return Path().apply {
        moveTo(0f, 0f)
        lineTo((cx - dx).coerceAtLeast(0f), 0f)
        // Left convex shoulder fillet
        arcTo(
            rect = Rect(cx - dx - fPx, 0f, cx - dx + fPx, 2f * fPx),
            startAngleDegrees = -90f,
            sweepAngleDegrees = 90f - alphaDeg,
            forceMoveTo = false,
        )
        // Center concave cradle hugging the floating '+' circle
        arcTo(
            rect = Rect(cx - rPx, fabCyPx - rPx, cx + rPx, fabCyPx + rPx),
            startAngleDegrees = 180f - alphaDeg,
            sweepAngleDegrees = -(180f - 2f * alphaDeg),
            forceMoveTo = false,
        )
        // Right convex shoulder fillet
        arcTo(
            rect = Rect(cx + dx - fPx, 0f, cx + dx + fPx, 2f * fPx),
            startAngleDegrees = 180f + alphaDeg,
            sweepAngleDegrees = 90f - alphaDeg,
            forceMoveTo = false,
        )
        lineTo(widthPx, 0f)
    }
}

private class CachedCradleOutline(
    val width: Float,
    val height: Float,
    val density: Float,
    val outline: Outline,
)

@Immutable
private class DockedCradleNavShape(
    private val fabRadius: Dp,
    private val fabCenterY: Dp,
    private val notchGap: Dp,
    private val shoulderRadius: Dp,
) : Shape {
    @Volatile
    private var cachedOutline: CachedCradleOutline? = null

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val d = density.density
        val cached = cachedOutline
        if (cached != null && cached.width == size.width && cached.height == size.height && cached.density == d) {
            return cached.outline
        }
        val path = buildDockedCradleTopPath(
            widthPx = size.width,
            density = density,
            fabRadius = fabRadius,
            fabCenterY = fabCenterY,
            notchGap = notchGap,
            shoulderRadius = shoulderRadius,
        )
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()
        val outline = Outline.Generic(path)
        cachedOutline = CachedCradleOutline(size.width, size.height, d, outline)
        return outline
    }

    override fun equals(other: Any?): Boolean =
        other is DockedCradleNavShape &&
            fabRadius == other.fabRadius &&
            fabCenterY == other.fabCenterY &&
            notchGap == other.notchGap &&
            shoulderRadius == other.shoulderRadius

    override fun hashCode(): Int {
        var result = fabRadius.hashCode()
        result = 31 * result + fabCenterY.hashCode()
        result = 31 * result + notchGap.hashCode()
        result = 31 * result + shoulderRadius.hashCode()
        return result
    }
}

/**
 * Bottom navigation bar. When [centerAction] is supplied, renders the full-width docked
 * Aquamorphic glass bar with a smooth C1-continuous concave cradle hugging a floating circular
 * [IrisRoundPlusButton]; selected tabs highlight in the accent color with a Bold Duotone icon and
 * a glowing indicator dot below the label. Without [centerAction], renders the classic floating pill.
 */
@Composable
fun IrisBottomNavPill(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    onReselected: ((Int) -> Unit)? = null,
    centerAction: NavCenterAction? = null,
) {
    if (centerAction != null) {
        DockedCradleNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelectedChange = onSelectedChange,
            onReselected = onReselected,
            centerAction = centerAction,
            backdrop = backdrop,
            modifier = modifier,
        )
        return
    }

    FloatingPillNavBar(
        items = items,
        selectedIndex = selectedIndex,
        onSelectedChange = onSelectedChange,
        onReselected = onReselected,
        backdrop = backdrop,
        modifier = modifier,
    )
}

@Composable
private fun DockedCradleNavBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    onReselected: ((Int) -> Unit)?,
    centerAction: NavCenterAction,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val haptics = LocalColorOSHaptics.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val barBodyHeight = 68.dp
    val fabSize = centerAction.size
    val fabRadius = fabSize / 2f
    val fabCenterY = (-4).dp
    val fabProtrusion = fabRadius + (-fabCenterY) // 33.dp when fabSize = 58.dp
    val notchGap = 8.dp
    val shoulderRadius = 22.dp
    val totalHeight = barBodyHeight + fabProtrusion + navBottom
    val splitIndex = items.size / 2
    val cradleClearance = 102.dp

    val barShape = remember(fabRadius, fabCenterY, notchGap, shoulderRadius) {
        DockedCradleNavShape(
            fabRadius = fabRadius,
            fabCenterY = fabCenterY,
            notchGap = notchGap,
            shoulderRadius = shoulderRadius,
        )
    }
    val dockedGlassStyle = GlassDefaults.bottomBar().copy(
        rimWidth = 0.dp,
        outerGlow = Color.Transparent,
        bottomGlow = Color.Transparent,
    )
    val shadowColor = Color.Black.copy(alpha = if (colors.isDark) 0.34f else 0.08f)
    val contourHighlight = Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.85f)
    val contourEdge = Color.Black.copy(alpha = if (colors.isDark) 0f else 0.06f)
    val fabColor = if (centerAction.color != Color.Unspecified) centerAction.color else colors.accent
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnChange by rememberUpdatedState(onSelectedChange)
    val currentOnReselected by rememberUpdatedState(onReselected)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight),
    ) {
        // Layer 1: Docked full-width curved-cradle liquid glass bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(barBodyHeight + navBottom)
                .softShadow(
                    shape = barShape,
                    blur = 18.dp,
                    color = shadowColor,
                    offsetY = (-4).dp,
                )
                .glass(barShape, dockedGlassStyle, backdrop)
                .drawWithCache {
                    val topPath = buildDockedCradleTopPath(
                        widthPx = size.width,
                        density = this,
                        fabRadius = fabRadius,
                        fabCenterY = fabCenterY,
                        notchGap = notchGap,
                        shoulderRadius = shoulderRadius,
                    )
                    val strokeMain = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round)
                    val strokeSub = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                    onDrawBehind {
                        if (contourEdge.alpha > 0f) {
                            drawPath(topPath, color = contourEdge, style = strokeSub)
                        }
                        drawPath(topPath, color = contourHighlight, style = strokeMain)
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(barBodyHeight)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    if (index == splitIndex) {
                        Spacer(Modifier.width(cradleClearance))
                    }
                    val selected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    DockedNavTabItem(
                        item = item,
                        selected = selected,
                        accentColor = colors.accent,
                        unselectedColor = colors.contentSecondary,
                        badgeColor = colors.destructiveContainer,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (index != currentSelected) {
                                        haptics.perform(IrisHaptic.Selection)
                                        currentOnChange(index)
                                    } else {
                                        haptics.perform(IrisHaptic.Tick)
                                        currentOnReselected?.invoke(index)
                                    }
                                },
                            ),
                    )
                }
            }
        }

        // Layer 2: Floating circular '+' button nestled cleanly inside the concave cradle
        IrisRoundPlusButton(
            onClick = centerAction.onClick,
            icon = centerAction.icon,
            contentDescription = centerAction.contentDescription,
            color = fabColor,
            size = fabSize,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun DockedNavTabItem(
    item: NavItem,
    selected: Boolean,
    accentColor: Color,
    unselectedColor: Color,
    badgeColor: Color,
    modifier: Modifier = Modifier,
) {
    val tint by animateColorAsState(
        targetValue = if (selected) accentColor else unselectedColor,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "dockedNavTint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "dockedNavIconScale",
    )
    val dotProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "dockedNavDot",
    )

    Column(
        modifier = modifier.padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            IrisIcon(
                imageVector = if (selected) item.selectedIcon else item.icon,
                contentDescription = item.label,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
                tint = tint,
                size = 24.dp,
            )
            if (item.badgeCount > 0) {
                val badgeLabel = if (item.badgeCount > 99) "99+" else item.badgeCount.toString()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 9.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                        .background(badgeColor, CircleShape)
                        .padding(horizontal = if (badgeLabel.length > 1) 4.dp else 0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    IrisText(
                        badgeLabel,
                        style = IrisTheme.typography.caption.copy(
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        IrisText(
            text = item.label,
            style = IrisTheme.typography.tabLabel.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 7.dp)
                .graphicsLayer {
                    alpha = dotProgress.coerceIn(0f, 1f)
                    val s = (0.4f + 0.6f * dotProgress).coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                }
                .drawBehind {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val glowRadius = 6.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.34f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = glowRadius,
                        ),
                        radius = glowRadius,
                        center = center,
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 2.25.dp.toPx(),
                        center = center,
                    )
                },
        )
    }
}

@Composable
private fun FloatingPillNavBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    onReselected: ((Int) -> Unit)?,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val haptics = LocalColorOSHaptics.current
    val shape = IrisTheme.shapes.pill
    val density = LocalDensity.current
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnChange by rememberUpdatedState(onSelectedChange)
    val currentOnReselected by rememberUpdatedState(onReselected)

    val pillHeight = 56.dp
    val padXDp = 6.dp
    val clampedIndex = if (items.isEmpty()) 0 else selectedIndex.coerceIn(0, items.lastIndex)

    val leadingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 420f) }
    val trailingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 320f) }
    val left = remember { Animatable(clampedIndex.toFloat()) }
    val right = remember { Animatable(clampedIndex + 1f) }
    val capsuleFill = if (colors.isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.065f)
    val capsuleBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)

    LaunchedEffect(clampedIndex) {
        val targetLeft = clampedIndex.toFloat()
        val targetRight = targetLeft + 1f
        val towardsEnd = targetRight > right.targetValue
        launch { left.animateTo(targetLeft, if (towardsEnd) trailingSpring else leadingSpring) }
        launch { right.animateTo(targetRight, if (towardsEnd) leadingSpring else trailingSpring) }
    }

    Box(
        modifier
            .navigationBarsPadding()
            .fillMaxWidth()
            .height(pillHeight)
            .touchMotion(shape = shape, yieldToConsumers = false, highlightAlpha = 0f)
            .glass(shape, GlassDefaults.bottomBar(), backdrop)
            .clip(shape)
            .drawBehind {
                if (items.isEmpty()) return@drawBehind
                val insetH = with(density) { padXDp.toPx() }
                val insetV = with(density) { 5.dp.toPx() }
                val segment = ((size.width - 2f * insetH) / items.size).coerceAtLeast(1f)
                val x0 = insetH + left.value * segment
                val x1 = insetH + right.value * segment
                val capsuleH = (size.height - 2f * insetV).coerceAtLeast(0f)
                val radius = CornerRadius(capsuleH / 2f)
                drawRoundRect(
                    color = capsuleFill,
                    topLeft = Offset(x0, insetV),
                    size = Size((x1 - x0).coerceAtLeast(0f), capsuleH),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = capsuleBorder,
                    topLeft = Offset(x0, insetV),
                    size = Size((x1 - x0).coerceAtLeast(0f), capsuleH),
                    cornerRadius = radius,
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
            .touchGlow(strength = 0.135f, radius = 140.dp)
            .pointerInput(items.size) {
                if (items.isEmpty()) return@pointerInput
                awaitEachGesture {
                    val inset = padXDp.toPx()
                    val segment = ((size.width - 2f * inset) / items.size).coerceAtLeast(1f)
                    fun indexAt(x: Float): Int =
                        ((x - inset) / segment).toInt().coerceIn(0, items.lastIndex)

                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downIndex = indexAt(down.position.x)
                    var switched = false
                    if (downIndex != currentSelected) {
                        switched = true
                        haptics.perform(IrisHaptic.Selection)
                        currentOnChange(downIndex)
                    }
                    drag(down.id) { change ->
                        val nextIndex = indexAt(change.position.x)
                        if (nextIndex != currentSelected) {
                            switched = true
                            haptics.perform(IrisHaptic.Selection)
                            currentOnChange(nextIndex)
                        }
                        change.consume()
                    }
                    if (!switched && downIndex == currentSelected) {
                        haptics.perform(IrisHaptic.Tick)
                        currentOnReselected?.invoke(downIndex)
                    }
                }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = padXDp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val tint by animateColorAsState(
                    if (selected) colors.content else colors.contentVariant,
                    label = "navTint",
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IrisIcon(if (selected) item.selectedIcon else item.icon, item.label, tint = tint, size = 24.dp)
                    IrisText(item.label, style = IrisTheme.typography.tabLabel, color = tint, maxLines = 1)
                }
            }
        }
    }
}
