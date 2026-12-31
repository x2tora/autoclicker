package com.xitora.autoclicker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.tabular
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.IrisCardElevation
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.glass
import dev.irisui.effects.irisCardShadow
import dev.irisui.effects.irisClickable
import dev.irisui.effects.touchGlow
import dev.irisui.effects.touchMotion
import kotlinx.coroutines.delay

/**
 * Compact status pill using Iris pill shape and caption scale.
 */
@Composable
fun IrisStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
) {
    val spacing = IrisDesign.spacing
    val pillShape = IrisDesign.shapes.pill
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(containerColor)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(pillShape)
                    .background(dotColor),
            )
        }
        IrisText(
            text = text,
            style = IrisDesign.type.numericCaption.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Compact clickable short-code pill (`SG-1024 [copy]`) keeping card metadata rows tight.
 */
@Composable
fun IrisCodeCopyPill(
    code: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val shape = IrisDesign.shapes.pill
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 26.dp)
            .irisPressable(
                onClick = onClick,
                shape = shape,
                pressedScale = 0.94f,
                haptic = IrisHaptic.Tap,
                lightweight = true,
            )
            .clip(shape)
            .background(IrisDesign.surfaces.surfaceElevated)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IrisText(
            text = code,
            style = IrisDesign.type.numericCaption,
            color = colors.contentSecondary,
            maxLines = 1,
        )
        IrisIcon(
            imageVector = SolarIcons.Copy,
            contentDescription = stringResource(R.string.action_copy_code),
            tint = colors.contentTertiary,
            size = 12.dp,
        )
    }
}

/**
 * Compact 38 dp pill button styled with Iris motion and touch glow.
 * Reserved for tight 2-column mode tiles, 3-up action rows, and trailing list row actions
 * where standard 50 dp `IrisPrimaryButton` / `IrisSecondaryButton` padding would wrap text.
 */
@Composable
fun IrisCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isPrimary: Boolean = false,
    containerColor: Color = if (isPrimary) IrisTheme.colors.accent else IrisTheme.colors.surfaceVariant,
    contentColor: Color = if (isPrimary) IrisTheme.colors.onAccent else IrisTheme.colors.content,
    enabled: Boolean = true,
) {
    val shape = IrisDesign.shapes.pill
    val spacing = IrisDesign.spacing
    val onAccent = IrisTheme.colors.onAccent
    val glowStrength = if (isPrimary) 0.26f else 0.14f

    val bgModifier = if (isPrimary) {
        Modifier.background(
            Brush.verticalGradient(
                listOf(lerp(containerColor, Color.White, 0.03f), lerp(containerColor, Color.Black, 0.06f)),
            ),
        )
    } else {
        Modifier.background(containerColor)
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .touchMotion(enabled = enabled, shape = shape, highlightAlpha = 0f)
            .clip(shape)
            .then(bgModifier)
            .touchGlow(strength = glowStrength, enabled = enabled)
            .irisClickable(onClick, enabled = enabled, haptic = IrisHaptic.Tap)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            if (leadingIcon != null) {
                IrisIcon(leadingIcon, null, tint = contentColor, size = 16.dp)
            }
            IrisText(
                text = text,
                style = IrisTheme.typography.chip.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Rolling odometer numeric readout using tabular numerals (`tnum`) to prevent layout jitter.
 */
@Composable
fun IrisOdometerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = IrisTheme.typography.numeric,
    color: Color = IrisTheme.colors.content,
) {
    val resolvedStyle = style.tabular()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text.forEachIndexed { index, ch ->
            val reverseKey = text.length - index
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically { if (up) it else -it } + fadeIn())
                            .togetherWith(slideOutVertically { if (up) -it else it } + fadeOut())
                    },
                    label = "irisOdometer_$reverseKey",
                ) { digit ->
                    IrisText(text = digit.toString(), style = resolvedStyle, color = color, maxLines = 1)
                }
            } else {
                IrisText(text = ch.toString(), style = resolvedStyle, color = color, maxLines = 1)
            }
        }
    }
}

@Stable
class IrisToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var actionLabel by mutableStateOf<String?>(null)
        private set
    var onAction by mutableStateOf<(() -> Unit)?>(null)
        private set
    var seq by mutableLongStateOf(0L)
        private set

    fun show(
        text: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
    ) {
        message = text
        this.actionLabel = actionLabel
        this.onAction = onAction
        seq++
    }

    fun dismiss() {
        message = null
        actionLabel = null
        onAction = null
    }
}

@Composable
fun rememberIrisToastState(): IrisToastState = remember { IrisToastState() }

/**
 * Floating glass toast pill replacing Material 3 `SnackbarHost`.
 * Must be placed inside `IrisApp` / `IrisPopupHost` so `Modifier.glass` blurs the backdrop.
 */
@Composable
fun IrisToastBanner(
    state: IrisToastState,
    modifier: Modifier = Modifier,
    durationMs: Long = 2400L,
) {
    val activeMessage = state.message
    val activeActionLabel = state.actionLabel
    val activeAction = state.onAction
    LaunchedEffect(state.seq) {
        if (state.message != null) {
            delay(if (state.actionLabel != null) maxOf(durationMs, 4800L) else durationMs)
            state.dismiss()
        }
    }

    var lastRendered by remember { mutableStateOf("") }
    var lastActionLabel by remember { mutableStateOf<String?>(null) }
    if (activeMessage != null) {
        lastRendered = activeMessage
        lastActionLabel = activeActionLabel
    }

    val shape = IrisDesign.shapes.pill
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion

    AnimatedVisibility(
        visible = activeMessage != null,
        enter = slideInVertically(animationSpec = motion.smoothIntOffset) { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = spacing.xl)
                .widthIn(max = 380.dp)
                .irisCardShadow(shape = shape, elevation = IrisCardElevation.Overlay)
                .glass(shape, GlassDefaults.popup())
                .clip(shape)
                .irisClickable(onClick = { state.dismiss() }, haptic = null)
                .padding(
                    start = spacing.lg,
                    end = if (lastActionLabel != null) spacing.xs else spacing.lg,
                    top = spacing.xs,
                    bottom = spacing.xs,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisText(
                text = lastRendered,
                style = IrisDesign.type.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.content,
                textAlign = if (lastActionLabel != null) TextAlign.Start else TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = spacing.xxs),
            )
            if (lastActionLabel != null && activeAction != null) {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                        .irisClickable(
                            onClick = {
                                val cb = activeAction
                                state.dismiss()
                                cb()
                            },
                            haptic = IrisHaptic.Tap,
                        )
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    IrisText(
                        text = lastActionLabel.orEmpty(),
                        style = IrisDesign.type.caption.copy(fontWeight = FontWeight.Bold),
                        color = colors.accentText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Empty state card using Iris card geometry, icon tile, and optional secondary action.
 */
@Composable
fun IrisEmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    IrisContainerCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.sm, vertical = spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IrisIconTile(
                icon = icon,
                color = IrisDesign.surfaces.surfaceElevated,
                iconTint = colors.contentSecondary,
                size = 52.dp,
                shape = IrisDesign.shapes.sm,
            )
            Spacer(Modifier.height(spacing.md))
            IrisText(
                text = title,
                style = IrisDesign.type.headline,
                color = colors.content,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(spacing.xs))
            IrisText(
                text = description,
                style = IrisDesign.type.bodySmall,
                color = colors.contentSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(spacing.md))
                IrisSecondaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}
