package dev.irisui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.Backdrop
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.LocalBackdrop
import dev.irisui.effects.glass
import dev.irisui.effects.touchGlow
import dev.irisui.effects.touchMotion

/** One tab of [IrisBottomNavPill]. */
@Immutable
class NavItem(
    val label: String,
    val icon: ImageVector,
    /** Icon shown while selected (ColorOS fills the icon of the active tab). */
    val selectedIcon: ImageVector = icon,
)

/**
 * The floating glass pill at the bottom of ColorOS apps. Tap or slide a finger across it to
 * switch tabs: the pill shrinks while touched (and follows the finger with rubber-band
 * resistance) and a soft light follows the finger. There is no capsule behind the selected tab: it just
 * switches to its filled icon and full-strength tint, like the Clock and Files pills.
 */
@Composable
fun IrisBottomNavPill(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    onReselect: ((Int) -> Unit)? = null,
) {
    val colors = IrisTheme.colors
    val shape = IrisTheme.shapes.pill
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnChange by rememberUpdatedState(onSelectedChange)
    val currentOnReselect by rememberUpdatedState(onReselect)
    val idealWidth = 96.dp * items.size.coerceAtLeast(1) + 16.dp

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val pillWidth = idealWidth.coerceAtMost(maxWidth)
        Box(
            Modifier
                .width(pillWidth)
                .height(56.dp)
                // The whole pill shrinks while held and follows the finger; sliding across it still switches tabs.
                // Its light is the wide touch glow below, not a uniform brightening.
                .touchMotion(shape = shape, yieldToConsumers = false, highlightAlpha = 0f)
                .glass(shape, GlassDefaults.bottomBar(), backdrop)
                .clip(shape)
                .touchGlow(strength = 0.135f, radius = 140.dp)
                .pointerInput(items.size) {
                    awaitEachGesture {
                        val inset = 8.dp.toPx()
                        fun indexAt(x: Float) =
                            ((x - inset) / ((size.width - 2f * inset) / items.size)).toInt().coerceIn(0, items.lastIndex)

                        fun commit(index: Int): Boolean {
                            return if (index != currentSelected) {
                                currentOnChange(index)
                                true
                            } else {
                                false
                            }
                        }

                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startIndex = indexAt(down.position.x)
                        var switched = commit(startIndex)
                        val completed = drag(down.id) { change ->
                            if (commit(indexAt(change.position.x))) switched = true
                            change.consume()
                        }
                        if (completed && !switched) {
                            currentOnReselect?.invoke(startIndex)
                        }
                    }
                },
        ) {
            Row(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 8.dp)) {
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
}
