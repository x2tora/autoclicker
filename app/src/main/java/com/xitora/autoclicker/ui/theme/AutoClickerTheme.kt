package com.xitora.autoclicker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.xitora.autoclicker.model.ThemeOption
import dev.irisui.core.IrisTheme
import dev.irisui.core.irisDarkColors
import dev.irisui.core.irisLightColors
import dev.irisui.ui.IrisApp

/**
 * Semantic status accents aligned with ColorOS 17 light/dark contrast rules.
 * Base surfaces, text, accent, and destructive colors come directly from [IrisTheme.colors].
 */
@Immutable
data class AppSemanticColors(
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val accentSoft: Color,
    val destructiveSoft: Color,
)

@Composable
@ReadOnlyComposable
fun rememberAppSemanticColors(): AppSemanticColors {
    val iris = IrisTheme.colors
    val isDark = iris.isDark
    val success = if (isDark) Color(0xFF32D74B) else Color(0xFF28A745)
    val warning = if (isDark) Color(0xFFFF9F0A) else Color(0xFFE68A00)
    val softAlpha = if (isDark) 0.18f else 0.12f
    return AppSemanticColors(
        success = success,
        successSoft = success.copy(alpha = softAlpha),
        warning = warning,
        warningSoft = warning.copy(alpha = softAlpha),
        accentSoft = iris.accent.copy(alpha = softAlpha),
        destructiveSoft = iris.destructiveContainer.copy(alpha = softAlpha),
    )
}

/**
 * Root theme wrapper delegating entirely to Iris UI Kit's [IrisApp]
 * (ColorOS 17 palette, typography, squircle shapes, motion, haptics, popup backdrop host, and overscroll).
 *
 * Dark mode uses ColorOS 17's native pure OLED black background (`#000000`).
 */
@Composable
fun AutoClickerIrisTheme(
    themeOption: ThemeOption = ThemeOption.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeOption) {
        ThemeOption.SYSTEM -> systemDark
        ThemeOption.LIGHT -> false
        ThemeOption.DARK -> true
    }
    IrisApp(
        darkTheme = useDark,
        colors = if (useDark) irisDarkColors() else irisLightColors(),
        content = content,
    )
}
