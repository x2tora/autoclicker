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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xitora.autoclicker.ui.theme.ToraMotion
import com.xitora.autoclicker.ui.theme.ToraTheme

/**
 * ToraDS 2.0 modal dialog with unified 0.36f scrim dim & spring entrance.
 */
@Composable
fun ToraDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    val colors = ToraTheme.colors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrimModal)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                )
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(initialScale = 0.92f, animationSpec = ToraMotion.MenuSpring) + fadeIn(tween(160)),
                exit = scaleOut(targetScale = 0.94f, animationSpec = tween(120)) + fadeOut(tween(120))
            ) {
                val shape = RoundedCornerShape(22.dp)
                Column(
                    modifier = modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(colors.surfaceElevated, shape)
                        .border(1.dp, colors.border, shape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {} // swallow clicks inside dialog surface
                        )
                        .padding(20.dp)
                ) {
                    BasicText(
                        text = title,
                        style = ToraTheme.typography.titleLarge.copy(color = colors.textPrimary)
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        BasicText(
                            text = subtitle,
                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    content()
                    if (footer != null) {
                        Spacer(Modifier.height(18.dp))
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "취소",
    isDestructive: Boolean = false
) {
    ToraDialog(
        onDismissRequest = onDismiss,
        title = title,
        content = {
            BasicText(
                text = message,
                style = ToraTheme.typography.bodyLarge.copy(color = ToraTheme.colors.textSecondary)
            )
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToraButton(
                    text = dismissText,
                    onClick = onDismiss,
                    style = ToraButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = confirmText,
                    onClick = {
                        onConfirm()
                        onDismiss()
                    },
                    style = if (isDestructive) ToraButtonStyle.DESTRUCTIVE else ToraButtonStyle.PRIMARY,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    )
}
