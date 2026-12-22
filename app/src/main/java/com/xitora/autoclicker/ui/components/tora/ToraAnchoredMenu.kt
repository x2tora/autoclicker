package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.xitora.autoclicker.ui.icons.DuotoneIconSpec
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.theme.ToraMotion
import com.xitora.autoclicker.ui.theme.ToraTheme

@Immutable
data class ToraMenuItem(
    val label: String,
    val icon: DuotoneIconSpec? = null,
    val subtitle: String? = null,
    val isDestructive: Boolean = false,
    val isSelected: Boolean = false,
    val onClick: () -> Unit
)

/**
 * ToraDS 2.0 anchored menu host:
 * - Fullscreen dim scrim (0.28f light / 0.48f dark)
 * - Screen-bounds clamped positioning relative to anchor
 * - Spring scale + fade transition
 */
@Composable
fun ToraAnchoredMenuBox(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<ToraMenuItem>,
    modifier: Modifier = Modifier,
    anchor: @Composable () -> Unit
) {
    val colors = ToraTheme.colors
    val density = LocalDensity.current
    val marginPx = with(density) { 12.dp.roundToPx() }
    val gapPx = with(density) { 6.dp.roundToPx() }

    Box(modifier = modifier) {
        anchor()

        if (expanded) {
            Popup(
                popupPositionProvider = remember {
                    object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect,
                            windowSize: IntSize,
                            layoutDirection: LayoutDirection,
                            popupContentSize: IntSize
                        ): IntOffset = IntOffset.Zero
                    }
                },
                onDismissRequest = onDismissRequest,
                properties = PopupProperties(focusable = true, clippingEnabled = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.scrimMenu)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismissRequest
                        )
                )
            }

            val clampedProvider = remember(marginPx, gapPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize
                    ): IntOffset {
                        val preferredX = anchorBounds.right - popupContentSize.width
                        val x = preferredX.coerceIn(
                            marginPx,
                            (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                        )
                        val spaceBelow = windowSize.height - anchorBounds.bottom - marginPx
                        val preferredY = if (spaceBelow >= popupContentSize.height + gapPx) {
                            anchorBounds.bottom + gapPx
                        } else {
                            anchorBounds.top - popupContentSize.height - gapPx
                        }
                        val y = preferredY.coerceIn(
                            marginPx,
                            (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
                        )
                        return IntOffset(x, y)
                    }
                }
            }

            Popup(
                popupPositionProvider = clampedProvider,
                onDismissRequest = onDismissRequest,
                properties = PopupProperties(focusable = true)
            ) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(0.85f, 0f),
                        animationSpec = ToraMotion.MenuSpring
                    ) + fadeIn(tween(140)),
                    exit = scaleOut(
                        targetScale = 0.90f,
                        animationSpec = tween(110)
                    ) + fadeOut(tween(110))
                ) {
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .widthIn(min = 192.dp, max = 256.dp)
                            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.16f))
                            .clip(shape)
                            .background(colors.surfaceElevated, shape)
                            .border(1.dp, colors.border, shape)
                            .padding(vertical = 6.dp)
                    ) {
                        items.forEachIndexed { idx, item ->
                            val fg = when {
                                item.isDestructive -> colors.error
                                item.isSelected -> colors.brand
                                else -> colors.textPrimary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismissRequest()
                                        item.onClick()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (item.icon != null) {
                                    ToraDuotoneIcon(
                                        icon = item.icon,
                                        tint = fg,
                                        size = 18.dp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    BasicText(
                                        text = item.label,
                                        style = ToraTheme.typography.bodyLarge.copy(
                                            color = fg,
                                            fontWeight = if (item.isSelected || item.isDestructive) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Medium
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                    if (!item.subtitle.isNullOrBlank()) {
                                        Spacer(Modifier.height(1.dp))
                                        BasicText(
                                            text = item.subtitle,
                                            style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (idx < items.lastIndex && item.isDestructive != items[idx + 1].isDestructive) {
                                ToraDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
