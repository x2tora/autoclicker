package dev.irisui.content

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme

/**
 * Perforated dashed divider aligned with [dev.irisui.core.IrisTicketShape]'s semicircular edge notches.
 * Uses `drawWithCache` so [PathEffect] and stroke metrics allocate zero objects per frame.
 */
@Composable
fun IrisTicketDivider(
    modifier: Modifier = Modifier,
    color: Color = IrisTheme.colors.divider,
    horizontalInset: Dp = 14.dp,
    height: Dp = 20.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = horizontalInset)
            .drawWithCache {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                val y = size.height / 2f
                val strokeWidth = 1.dp.toPx()
                onDrawBehind {
                    drawLine(
                        color = color,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = dashEffect,
                    )
                }
            },
    )
}
