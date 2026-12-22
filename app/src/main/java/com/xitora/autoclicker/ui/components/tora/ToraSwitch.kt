package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.theme.ToraTheme

/**
 * Pure Compose Foundation switch supporting:
 * - Tap toggle
 * - Left/right drag toggle
 * - Elastic thumb stretch (24dp -> 28dp) while pressed/dragging
 */
@Composable
fun ToraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val trackWidth = 50.dp
    val trackHeight = 30.dp
    val thumbPadding = 3.dp
    val restThumbWidth = 24.dp
    val stretchedThumbWidth = 28.dp
    val maxTravelPx = with(density) { (trackWidth - thumbPadding * 2 - restThumbWidth).toPx() }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }

    val targetFraction = if (isDragging) dragFraction else if (checked) 1f else 0f

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) stretchedThumbWidth else restThumbWidth,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "thumbStretch"
    )
    val thumbOffset by animateDpAsState(
        targetValue = thumbPadding + (trackWidth - thumbPadding * 2 - thumbWidth) * targetFraction,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "thumbOffset"
    )
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.neutralSoft.copy(alpha = 0.6f)
            (if (isDragging) dragFraction > 0.5f else checked) -> colors.brand
            else -> if (colors.isDark) Color(0xFF323846) else Color(0xFFD1D5DB)
        },
        label = "trackColor"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .pointerInput(enabled, checked) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragFraction = if (checked) 1f else 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        if (maxTravelPx > 0f) {
                            dragFraction = (dragFraction + dragAmount / maxTravelPx).coerceIn(0f, 1f)
                        }
                    },
                    onDragEnd = {
                        val next = dragFraction >= 0.5f
                        isDragging = false
                        if (next != checked) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckedChange(next)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(thumbWidth)
                .height(restThumbWidth)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
