package dev.irisui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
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
import dev.irisui.effects.touchGlow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.launch

/** One tab of [IrisBottomNavPill]. */
@Immutable
class NavItem(
    val label: String,
    val icon: ImageVector,
    /** Icon shown while selected (ColorOS fills the icon of the active tab). */
    val selectedIcon: ImageVector = icon,
    val badgeCount: Int = 0,
)

/** Optional raised primary circular action centered inside [IrisBottomNavPill]. */
@Immutable
class NavCenterAction(
    val onClick: () -> Unit,
    val icon: ImageVector = IrisIcons.Plus,
    val contentDescription: String = "추가",
    val color: Color = Color.Unspecified,
    val size: Dp = 62.dp,
)

/**
 * The floating glass pill at the bottom of ColorOS apps. Tap or slide a finger across it to
 * switch tabs: the pill shrinks while touched (and follows the finger with rubber-band
 * resistance) and a soft light follows the finger. When [centerAction] is provided, the tabs
 * split symmetrically around a raised circular [IrisRoundPlusButton] in the center slot.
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
    val colors = IrisTheme.colors
    val haptics = LocalColorOSHaptics.current
    val shape = IrisTheme.shapes.pill
    val density = LocalDensity.current
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnChange by rememberUpdatedState(onSelectedChange)
    val currentOnReselected by rememberUpdatedState(onReselected)

    val pillHeight = 56.dp
    val centerBottomPad = 4.dp
    val totalHeight = if (centerAction != null) maxOf(pillHeight, centerAction.size + centerBottomPad) else pillHeight
    val padXDp = 6.dp
    val centerGapDp = if (centerAction != null) centerAction.size + 4.dp else 0.dp
    val splitIndex = if (centerAction != null) items.size / 2 else items.size
    val clampedIndex = if (items.isEmpty()) 0 else selectedIndex.coerceIn(0, items.lastIndex)

    val leadingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 420f) }
    val trailingSpring = remember { spring<Float>(dampingRatio = 0.84f, stiffness = 320f) }
    val left = remember { Animatable(clampedIndex.toFloat()) }
    val right = remember { Animatable(clampedIndex + 1f) }
    val capsuleFill = if (colors.isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.065f)
    val capsuleBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)
    val iconSize = if (centerAction != null && items.size >= 4) 22.dp else 24.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val usableWidthDp = (maxWidth - padXDp * 2 - centerGapDp).coerceAtLeast(1.dp)
        val slotWidthDp = usableWidthDp / items.size.coerceAtLeast(1)
        val gapUnits = if (centerAction != null && slotWidthDp > 0.dp) centerGapDp / slotWidthDp else 0f

        val targetLeft = clampedIndex.toFloat() + if (centerAction != null && clampedIndex >= splitIndex) gapUnits else 0f
        val targetRight = targetLeft + 1f

        val prevGap = remember { floatArrayOf(-1f) }
        LaunchedEffect(targetLeft, targetRight, gapUnits) {
            if (prevGap[0] < 0f || kotlin.math.abs(prevGap[0] - gapUnits) > 0.05f) {
                prevGap[0] = gapUnits
                left.snapTo(targetLeft)
                right.snapTo(targetRight)
            } else {
                prevGap[0] = gapUnits
                val towardsEnd = targetRight > right.targetValue
                launch { left.animateTo(targetLeft, if (towardsEnd) trailingSpring else leadingSpring) }
                launch { right.animateTo(targetRight, if (towardsEnd) leadingSpring else trailingSpring) }
            }
        }

        // Layer 1: Floating 56dp glass pill containing tabs split around optional center spacer
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(pillHeight)
                .touchMotion(shape = shape, yieldToConsumers = false, highlightAlpha = 0f)
                .glass(shape, GlassDefaults.bottomBar(), backdrop)
                .clip(shape)
                .drawBehind {
                    if (items.isEmpty()) return@drawBehind
                    val insetH = with(density) { padXDp.toPx() }
                    val insetV = with(density) { 5.dp.toPx() }
                    val centerGapPx = with(density) { centerGapDp.toPx() }
                    val segment = ((size.width - 2f * insetH - centerGapPx) / items.size).coerceAtLeast(1f)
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
                .pointerInput(items.size, centerAction != null, centerGapDp) {
                    if (items.isEmpty()) return@pointerInput
                    awaitEachGesture {
                        val inset = padXDp.toPx()
                        val centerGapPx = centerGapDp.toPx()
                        val segment = ((size.width - 2f * inset - centerGapPx) / items.size).coerceAtLeast(1f)
                        val leftSpan = splitIndex * segment
                        fun indexAt(x: Float): Int? {
                            val localX = x - inset
                            if (localX < 0f) return 0
                            if (centerAction != null) {
                                if (localX in leftSpan..(leftSpan + centerGapPx)) return null
                                if (localX > leftSpan + centerGapPx) {
                                    return ((localX - centerGapPx) / segment).toInt().coerceIn(splitIndex, items.lastIndex)
                                }
                                return (localX / segment).toInt().coerceIn(0, (splitIndex - 1).coerceAtLeast(0))
                            }
                            return (localX / segment).toInt().coerceIn(0, items.lastIndex)
                        }

                        fun commit(index: Int) {
                            if (index != currentSelected) {
                                haptics.perform(IrisHaptic.Selection)
                                currentOnChange(index)
                            }
                        }

                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downIndex = indexAt(down.position.x) ?: return@awaitEachGesture
                        var switched = false
                        if (downIndex != currentSelected) {
                            switched = true
                            commit(downIndex)
                        }
                        drag(down.id) { change ->
                            val nextIndex = indexAt(change.position.x)
                            if (nextIndex != null && nextIndex != currentSelected) {
                                switched = true
                                commit(nextIndex)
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
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = padXDp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    if (centerAction != null && index == splitIndex) {
                        Spacer(Modifier.width(centerGapDp))
                    }
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(
                        if (selected) colors.content else colors.contentVariant,
                        label = "navTint",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = 600f),
                        label = "navIconScale",
                    )
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IrisIcon(
                                if (selected) item.selectedIcon else item.icon,
                                item.label,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                                tint = tint,
                                size = iconSize,
                            )
                            if (item.badgeCount > 0) {
                                val badgeLabel = if (item.badgeCount > 99) "99+" else item.badgeCount.toString()
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 9.dp, y = (-4).dp)
                                        .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                        .background(colors.destructiveContainer, shape)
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
                        IrisText(item.label, style = IrisTheme.typography.tabLabel, color = tint, maxLines = 1)
                    }
                }
            }
        }

        // Layer 2: Protruding circular '+' button centered in front of the pill
        if (centerAction != null) {
            IrisRoundPlusButton(
                onClick = centerAction.onClick,
                icon = centerAction.icon,
                contentDescription = centerAction.contentDescription,
                color = if (centerAction.color != Color.Unspecified) centerAction.color else colors.accent,
                size = centerAction.size,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = centerBottomPad),
            )
        }
    }
}
