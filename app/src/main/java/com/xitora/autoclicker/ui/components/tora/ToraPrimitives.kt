package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.icons.DuotoneIconSpec
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.toraPressScale

@Composable
fun ToraCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    backgroundColor: Color = ToraTheme.colors.surface,
    borderColor: Color = ToraTheme.colors.border,
    borderWidth: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .toraPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(clickMod)
            .clip(shape)
            .background(backgroundColor, shape)
            .then(
                if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                    Modifier.border(BorderStroke(borderWidth, borderColor), shape)
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

enum class ToraButtonStyle {
    PRIMARY,
    SECONDARY,
    TONAL,
    DESTRUCTIVE,
    GHOST
}

@Composable
fun ToraButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ToraButtonStyle = ToraButtonStyle.PRIMARY,
    enabled: Boolean = true,
    icon: DuotoneIconSpec? = null,
    height: Dp = 46.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    haptic: Boolean = false
) {
    val colors = ToraTheme.colors
    val hapticFeedback = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)

    val (bg, fg, border) = when (style) {
        ToraButtonStyle.PRIMARY -> Triple(
            if (enabled) colors.brand else colors.neutralSoft,
            if (enabled) colors.onBrand else colors.textTertiary,
            Color.Transparent
        )
        ToraButtonStyle.SECONDARY -> Triple(
            colors.surface,
            if (enabled) colors.textPrimary else colors.textTertiary,
            colors.border
        )
        ToraButtonStyle.TONAL -> Triple(
            if (enabled) colors.brandSoft else colors.neutralSoft,
            if (enabled) colors.onBrandSoft else colors.textTertiary,
            Color.Transparent
        )
        ToraButtonStyle.DESTRUCTIVE -> Triple(
            if (enabled) colors.errorSoft else colors.neutralSoft,
            if (enabled) colors.onErrorSoft else colors.textTertiary,
            Color.Transparent
        )
        ToraButtonStyle.GHOST -> Triple(
            Color.Transparent,
            if (enabled) colors.textSecondary else colors.textTertiary,
            Color.Transparent
        )
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = height)
            .toraPressScale(interactionSource, enabled = enabled)
            .clip(shape)
            .background(bg, shape)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) {
                if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            ToraDuotoneIcon(
                icon = icon,
                tint = fg,
                size = 18.dp
            )
            Spacer(Modifier.width(7.dp))
        }
        BasicText(
            text = text,
            style = ToraTheme.typography.labelLarge.copy(color = fg),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ToraIconButton(
    icon: DuotoneIconSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ToraTheme.colors.textPrimary,
    backgroundColor: Color = Color.Transparent,
    borderColor: Color = Color.Transparent,
    size: Dp = 40.dp,
    iconSize: Dp = 21.dp,
    enabled: Boolean = true,
    contentDescription: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .toraPressScale(interactionSource, enabled = enabled, targetScale = 0.92f)
            .clip(CircleShape)
            .background(backgroundColor, CircleShape)
            .then(
                if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, CircleShape)
                else Modifier
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        ToraDuotoneIcon(
            icon = icon,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            size = iconSize,
            contentDescription = contentDescription
        )
    }
}

@Composable
fun ToraBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        BasicText(
            text = text,
            style = ToraTheme.typography.labelSmall.copy(
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
    }
}

@Composable
fun ToraChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: DuotoneIconSpec? = null,
    count: Int? = null
) {
    val colors = ToraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(999.dp)
    val bg = if (selected) colors.brandSoft else colors.surface
    val fg = if (selected) colors.onBrandSoft else colors.textSecondary
    val border = if (selected) colors.brand.copy(alpha = 0.35f) else colors.border

    Row(
        modifier = modifier
            .height(34.dp)
            .toraPressScale(interactionSource, targetScale = 0.96f)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingIcon != null) {
            ToraDuotoneIcon(
                icon = leadingIcon,
                tint = fg,
                size = 15.dp
            )
        }
        BasicText(
            text = label,
            style = ToraTheme.typography.labelMedium.copy(
                color = fg,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
        if (count != null && count > 0) {
            BasicText(
                text = count.toString(),
                style = ToraTheme.typography.labelSmall.copy(
                    color = if (selected) colors.onBrandSoft else colors.textTertiary,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun ToraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: DuotoneIconSpec? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    textStyle: TextStyle = ToraTheme.typography.bodyLarge
) {
    val colors = ToraTheme.colors
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .clip(shape)
            .background(colors.surfaceSecondary, shape)
            .border(1.dp, colors.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (leadingIcon != null) {
            ToraDuotoneIcon(
                icon = leadingIcon,
                tint = colors.textTertiary,
                size = 18.dp
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                BasicText(
                    text = placeholder,
                    style = textStyle.copy(color = colors.textTertiary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                textStyle = textStyle.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun ToraDivider(
    modifier: Modifier = Modifier,
    color: Color = ToraTheme.colors.divider
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

@Composable
fun ToraEmptyState(
    icon: DuotoneIconSpec,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = ToraTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceSecondary),
            contentAlignment = Alignment.Center
        ) {
            ToraDuotoneIcon(
                icon = icon,
                tint = colors.textTertiary,
                size = 28.dp
            )
        }
        Spacer(Modifier.height(14.dp))
        BasicText(
            text = title,
            style = ToraTheme.typography.titleMedium.copy(color = colors.textPrimary)
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = description,
            style = ToraTheme.typography.bodyMedium.copy(
                color = colors.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            ToraButton(
                text = actionLabel,
                onClick = onAction,
                style = ToraButtonStyle.TONAL,
                height = 40.dp
            )
        }
    }
}

@Composable
fun ToraSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val colors = ToraTheme.colors
    val transition = rememberInfiniteTransition(label = "toraSkeleton")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val brush = Brush.linearGradient(
        colors = listOf(colors.skeletonBase, colors.skeletonHighlight, colors.skeletonBase),
        start = Offset(shift, 0f),
        end = Offset(shift + 300f, 180f)
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}
