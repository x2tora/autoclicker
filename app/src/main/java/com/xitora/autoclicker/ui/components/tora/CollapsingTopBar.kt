package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraMotion
import com.xitora.autoclicker.ui.theme.ToraTheme

/**
 * ToraDS 2.0 CollapsingTopBar:
 * - Smoothly collapses from large expanded header to compact pinned bar as list scrolls.
 * - Solid neutral canvas surface with subtle 1dp hairline divider only once collapsed.
 */
@Composable
fun CollapsingTopBar(
    title: String,
    collapsedFraction: Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backgroundColor: Color = ToraTheme.colors.canvas,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = ToraTheme.colors
    val fraction = collapsedFraction.coerceIn(0f, 1f)
    val fontSize = (26f - 7f * fraction).sp
    val extraBottomPad by animateDpAsState(
        targetValue = (10f * (1f - fraction)).dp,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.80f, stiffness = 420f),
        label = "topBarPad"
    )
    val dividerAlpha by animateFloatAsState(
        targetValue = if (fraction > 0.65f) 1f else 0f,
        label = "topBarDivider"
    )
    val subtitleAlpha = (1f - fraction * 1.8f).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = if (onBackClick != null) 8.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) {
                ToraIconButton(
                    icon = ToraIcons.ArrowBack,
                    onClick = onBackClick,
                    contentDescription = "뒤로가기"
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = if (onBackClick != null) 4.dp else 0.dp)
            ) {
                BasicText(
                    text = title,
                    style = ToraTheme.typography.displayLarge.copy(
                        color = colors.textPrimary,
                        fontSize = fontSize,
                        lineHeight = (fontSize.value + 6f).sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        if (!subtitle.isNullOrBlank() && subtitleAlpha > 0.02f) {
            BasicText(
                text = subtitle,
                style = ToraTheme.typography.bodySmall.copy(
                    color = colors.textTertiary,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = if (onBackClick != null) 52.dp else 16.dp)
                    .alpha(subtitleAlpha)
            )
            Spacer(Modifier.height(extraBottomPad))
        } else {
            Spacer(Modifier.height((4f * (1f - fraction)).dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .alpha(dividerAlpha)
                .background(colors.divider)
        )
    }
}
