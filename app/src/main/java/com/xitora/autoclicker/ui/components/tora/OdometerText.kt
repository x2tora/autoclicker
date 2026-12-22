package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.xitora.autoclicker.ui.theme.ToraTheme

/**
 * Rolling odometer counter enforcing tabular numerals (`tnum`) so layout width never jitters.
 */
@Composable
fun OdometerText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = ToraTheme.typography.metricLarge,
    color: Color = ToraTheme.colors.textPrimary
) {
    val resolvedStyle = style.copy(color = color, fontFeatureSettings = "tnum")
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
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
                    label = "odometer_$reverseKey"
                ) { digit ->
                    BasicText(text = digit.toString(), style = resolvedStyle, maxLines = 1)
                }
            } else {
                BasicText(text = ch.toString(), style = resolvedStyle, maxLines = 1)
            }
        }
    }
}
