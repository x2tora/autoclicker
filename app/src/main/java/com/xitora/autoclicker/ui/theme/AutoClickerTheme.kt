package com.xitora.autoclicker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xitora.autoclicker.R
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
val WantedSansFamily = FontFamily(
    Font(R.font.wanted_sans_regular, FontWeight.Normal),
    Font(R.font.wanted_sans_medium, FontWeight.Medium),
    Font(R.font.wanted_sans_semibold, FontWeight.SemiBold),
    Font(R.font.wanted_sans_bold, FontWeight.Bold),
)

private fun autoClickerIrisTypography(): IrisTypography {
    val base = IrisTypography()
    return IrisTypography(
        largeTitle = base.largeTitle.copy(fontFamily = WantedSansFamily),
        largeTitleXL = base.largeTitleXL.copy(fontFamily = WantedSansFamily),
        numeric = base.numeric.copy(fontFamily = WantedSansFamily),
        subtitleSmall = base.subtitleSmall.copy(fontFamily = WantedSansFamily),
        title = base.title.copy(fontFamily = WantedSansFamily),
        dialogTitle = base.dialogTitle.copy(fontFamily = WantedSansFamily),
        topBarTitle = base.topBarTitle.copy(fontFamily = WantedSansFamily),
        headline = base.headline.copy(fontFamily = WantedSansFamily),
        body = base.body.copy(fontFamily = WantedSansFamily),
        bodySmall = base.bodySmall.copy(fontFamily = WantedSansFamily),
        subtitle = base.subtitle.copy(fontFamily = WantedSansFamily),
        label = base.label.copy(fontFamily = WantedSansFamily),
        button = base.button.copy(fontFamily = WantedSansFamily),
        tabLabel = base.tabLabel.copy(fontFamily = WantedSansFamily),
        chip = base.chip.copy(fontFamily = WantedSansFamily),
        menuItem = base.menuItem.copy(fontFamily = WantedSansFamily),
        sectionHeader = base.sectionHeader.copy(fontFamily = WantedSansFamily),
        caption = base.caption.copy(fontFamily = WantedSansFamily),
    )
}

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
    val irisColors = remember(useDark) {
        if (useDark) {
            irisDarkColors().copy(
                background = Color(0xFF0A0D13),
                surface = Color(0xFF131822),
                surfaceElevated = Color(0xFF1B2230),
                surfaceVariant = Color(0xFF232C3D),
                field = Color(0xFF181F2C),
                glass = Color(0xFF161C28),
                sheet = Color(0xFF212939),
                dialog = Color(0xFF212939),
                divider = Color(0x12FFFFFF),
                rimHighlight = Color(0x24FFFFFF),
                rimShade = Color(0x14FFFFFF),
                trackEmpty = Color(0x14FFFFFF),
            )
        } else {
            irisLightColors().copy(
                background = Color(0xFFF1F4F8),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFF4F7FB),
                surfaceVariant = Color(0xFFE8EDF4),
                field = Color(0xFFEAEFF5),
                glass = Color(0xFFFFFFFF),
                sheet = Color(0xFFFFFFFF),
                dialog = Color(0xFFFFFFFF),
                divider = Color(0x0D000000),
                rimHighlight = Color(0xCCFFFFFF),
                rimShade = Color(0x0F000000),
                trackEmpty = Color(0x0F000000),
            )
        }
    }
    val irisTypography = remember { autoClickerIrisTypography() }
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
            typography = irisTypography,
            content = content,
        )
    }
}
