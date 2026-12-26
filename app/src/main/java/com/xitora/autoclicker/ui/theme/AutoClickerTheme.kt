package com.xitora.autoclicker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisPhysicsTokens
import com.xitora.autoclicker.ui.theme.iris.IrisShapeTokens
import com.xitora.autoclicker.ui.theme.iris.IrisSpacingTokens
import com.xitora.autoclicker.ui.theme.iris.LocalIrisMotion
import com.xitora.autoclicker.ui.theme.iris.LocalIrisShapes
import com.xitora.autoclicker.ui.theme.iris.LocalIrisSpacing
import com.xitora.autoclicker.ui.theme.iris.LocalIrisSurfaces
import com.xitora.autoclicker.ui.theme.iris.LocalIrisType
import com.xitora.autoclicker.ui.theme.iris.irisSurfacePaletteFrom
import com.xitora.autoclicker.ui.theme.iris.irisTypeTokensFrom
import dev.irisui.core.IrisTypography
import dev.irisui.core.irisDarkColors
import dev.irisui.core.irisLightColors
import dev.irisui.ui.IrisApp

/**
 * Semantic status accents aligned with ColorOS 17 light/dark contrast rules.
 * Delegates directly to [IrisDesign.surfaces] so tokens have a single source of truth.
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
    val surfaces = IrisDesign.surfaces
    return AppSemanticColors(
        success = surfaces.success,
        successSoft = surfaces.successSoft,
        warning = surfaces.warning,
        warningSoft = surfaces.warningSoft,
        accentSoft = surfaces.accentSoft,
        destructiveSoft = surfaces.destructiveSoft,
    )
}

/**
 * Root theme wrapper delegating to Iris UI Kit's [IrisApp] and providing
 * the app-level [IrisDesign] token layer (surfaces, squircle shapes, 4dp spacing,
 * tabular typography, and spring physics).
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
    val shapes = remember { IrisShapeTokens() }
    val spacing = remember { IrisSpacingTokens() }
    val motion = remember { IrisPhysicsTokens() }
    val irisColors = remember(useDark) { if (useDark) irisDarkColors() else irisLightColors() }
    val irisTypography = remember { IrisTypography() }
    val surfaces = remember(irisColors) { irisSurfacePaletteFrom(irisColors) }
    val type = remember(irisTypography) { irisTypeTokensFrom(irisTypography) }

    // Provide IrisDesign locals ABOVE IrisApp so OverlayHostLayer (sheets, dialogs, menus)
    // receives the same light/dark tokens as screen content.
    CompositionLocalProvider(
        LocalIrisSurfaces provides surfaces,
        LocalIrisShapes provides shapes,
        LocalIrisSpacing provides spacing,
        LocalIrisType provides type,
        LocalIrisMotion provides motion,
    ) {
        IrisApp(
            darkTheme = useDark,
            colors = irisColors,
            content = content,
        )
    }
}
