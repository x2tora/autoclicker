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
import androidx.compose.ui.text.font.FontVariation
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
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.wanted_sans_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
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
    amoledBlack: Boolean = false,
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
    val irisColors = remember(useDark, amoledBlack) {
        when {
            !useDark -> irisLightColors().copy(
                accent = Color(0xFF6038FF),
                accentText = Color(0xFF522CE8),
                background = Color(0xFFF2F1F8),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFEEECF7),
                surfaceVariant = Color(0xFFEAE7F5),
                field = Color(0xFFECEAF6),
                glass = Color(0xFFFFFFFF),
                sheet = Color(0xFFFFFFFF),
                dialog = Color(0xFFFFFFFF),
                destructive = Color(0xFFC8231C),
                destructiveContainer = Color(0xFFC8231C),
                divider = Color(0x0D000000),
                rimHighlight = Color(0xCCFFFFFF),
                rimShade = Color(0x0F000000),
                trackEmpty = Color(0x26000000),
            )
            amoledBlack -> irisDarkColors().copy(
                accent = Color(0xFF6F4EF5),
                accentText = Color(0xFFB39FFF),
                background = Color(0xFF000000),
                surface = Color(0xFF161424),
                surfaceElevated = Color(0xFF211D35),
                surfaceVariant = Color(0xFF26223D),
                field = Color(0xFF1A172A),
                glass = Color(0xFF161424),
                sheet = Color(0xFF221E36),
                dialog = Color(0xFF221E36),
                divider = Color(0x14FFFFFF),
                rimHighlight = Color(0x29FFFFFF),
                rimShade = Color(0x1AFFFFFF),
                trackEmpty = Color(0x29FFFFFF),
            )
            else -> irisDarkColors().copy(
                accent = Color(0xFF6B4AEF),
                accentText = Color(0xFFAE99FF),
                background = Color(0xFF0B0A14),
                surface = Color(0xFF161425),
                surfaceElevated = Color(0xFF201D34),
                surfaceVariant = Color(0xFF25213B),
                field = Color(0xFF191628),
                glass = Color(0xFF161425),
                sheet = Color(0xFF221E36),
                dialog = Color(0xFF221E36),
                divider = Color(0x12FFFFFF),
                rimHighlight = Color(0x24FFFFFF),
                rimShade = Color(0x14FFFFFF),
                trackEmpty = Color(0x29FFFFFF),
            )
        }
    }
    val irisTypography = remember { autoClickerIrisTypography() }
    val surfaces = remember(irisColors, amoledBlack) { irisSurfacePaletteFrom(irisColors, amoledBlack) }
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
