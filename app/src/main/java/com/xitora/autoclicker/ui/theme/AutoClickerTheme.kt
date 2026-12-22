package com.xitora.autoclicker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.model.ThemeOption

/**
 * ToraDS 2.0 — High-contrast neutral 3-mode palette (Light / Dark / AMOLED Pure Black)
 * Zero blur, zero glow, zero gradient slop. WCAG AA/AAA verified soft badge pairs.
 */
@Immutable
data class ToraColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val surfaceElevated: Color,
    val border: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val brand: Color,
    val brandSoft: Color,
    val onBrandSoft: Color,
    val onBrand: Color,
    val active: Color,
    val activeSoft: Color,
    val onActiveSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val onWarningSoft: Color,
    val success: Color,
    val successSoft: Color,
    val onSuccessSoft: Color,
    val error: Color,
    val errorSoft: Color,
    val onErrorSoft: Color,
    val neutralSoft: Color,
    val onNeutralSoft: Color,
    val scrimMenu: Color,
    val scrimModal: Color,
    val skeletonBase: Color,
    val skeletonHighlight: Color
)

val LightToraColors = ToraColors(
    isDark = false,
    isAmoled = false,
    canvas = Color(0xFFF2F4F6),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFF0F2F5),
    surfaceElevated = Color(0xFFFFFFFF),
    border = Color(0x140F172A),
    divider = Color(0x0F0F172A),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textTertiary = Color(0xFF6B7280),
    brand = Color(0xFF2563EB),
    brandSoft = Color(0xFFEFF6FF),
    onBrandSoft = Color(0xFF1D4ED8),
    onBrand = Color(0xFFFFFFFF),
    active = Color(0xFF2563EB),
    activeSoft = Color(0xFFEFF6FF),
    onActiveSoft = Color(0xFF1D4ED8),
    warning = Color(0xFFD97706),
    warningSoft = Color(0xFFFEF3C7),
    onWarningSoft = Color(0xFF92400E),
    success = Color(0xFF16A34A),
    successSoft = Color(0xFFDCFCE7),
    onSuccessSoft = Color(0xFF166534),
    error = Color(0xFFDC2626),
    errorSoft = Color(0xFFFEE2E2),
    onErrorSoft = Color(0xFFB91C1C),
    neutralSoft = Color(0xFFE5E7EB),
    onNeutralSoft = Color(0xFF374151),
    scrimMenu = Color(0xFF0F172A).copy(alpha = 0.28f),
    scrimModal = Color(0xFF0F172A).copy(alpha = 0.36f),
    skeletonBase = Color(0xFFE5E7EB),
    skeletonHighlight = Color(0xFFF3F4F6)
)

val DarkToraColors = ToraColors(
    isDark = true,
    isAmoled = false,
    canvas = Color(0xFF0B0D11),
    surface = Color(0xFF161922),
    surfaceSecondary = Color(0xFF202430),
    surfaceElevated = Color(0xFF1E222E),
    border = Color(0x1CFFFFFF),
    divider = Color(0x14FFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFB4BCCB),
    textTertiary = Color(0xFF8A94A6),
    brand = Color(0xFF3B82F6),
    brandSoft = Color(0xFF172554),
    onBrandSoft = Color(0xFF93C5FD),
    onBrand = Color(0xFFFFFFFF),
    active = Color(0xFF3B82F6),
    activeSoft = Color(0xFF172554),
    onActiveSoft = Color(0xFF93C5FD),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0xFF451A03),
    onWarningSoft = Color(0xFFFCD34D),
    success = Color(0xFF22C55E),
    successSoft = Color(0xFF052E16),
    onSuccessSoft = Color(0xFF86EFAC),
    error = Color(0xFFEF4444),
    errorSoft = Color(0xFF450A0A),
    onErrorSoft = Color(0xFFFCA5A5),
    neutralSoft = Color(0xFF262B38),
    onNeutralSoft = Color(0xFFCBD5E1),
    scrimMenu = Color(0xFF000000).copy(alpha = 0.48f),
    scrimModal = Color(0xFF000000).copy(alpha = 0.56f),
    skeletonBase = Color(0xFF202430),
    skeletonHighlight = Color(0xFF2C3242)
)

val AmoledToraColors = DarkToraColors.copy(
    isAmoled = true,
    canvas = Color(0xFF000000),
    surface = Color(0xFF11131A),
    surfaceSecondary = Color(0xFF1A1D27),
    surfaceElevated = Color(0xFF181B24),
    border = Color(0x22FFFFFF),
    divider = Color(0x18FFFFFF),
    skeletonBase = Color(0xFF171A23),
    skeletonHighlight = Color(0xFF242936)
)

val WantedSansFamily = FontFamily(
    Font(R.font.wanted_sans_regular, FontWeight.Normal),
    Font(R.font.wanted_sans_medium, FontWeight.Medium),
    Font(R.font.wanted_sans_semibold, FontWeight.SemiBold),
    Font(R.font.wanted_sans_bold, FontWeight.Bold)
)

@Immutable
data class ToraTypography(
    val displayLarge: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    val titleLarge: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    val titleMedium: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    val titleSmall: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    val bodyLarge: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    val bodyMedium: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    val bodySmall: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    val labelLarge: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    val labelMedium: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    val labelSmall: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    val metricLarge: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    val metricMedium: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    val code: TextStyle = TextStyle(
        fontFamily = WantedSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    )
)

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

val LocalToraColors = staticCompositionLocalOf { LightToraColors }
val LocalToraTypography = staticCompositionLocalOf { ToraTypography() }

object ToraTheme {
    val colors: ToraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalToraColors.current

    val typography: ToraTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalToraTypography.current
}

@Composable
fun AutoClickerTheme(
    themeOption: ThemeOption = ThemeOption.SYSTEM,
    amoledBlackEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeOption) {
        ThemeOption.SYSTEM -> systemDark
        ThemeOption.LIGHT -> false
        ThemeOption.DARK -> true
    }
    val colors = when {
        !useDark -> LightToraColors
        amoledBlackEnabled -> AmoledToraColors
        else -> DarkToraColors
    }
    val typography = ToraTypography()

    // Minimal MaterialTheme wrapper solely for internal ModalBottomSheet & SnackbarHost primitives
    val internalScheme = if (useDark) {
        darkColorScheme(
            primary = colors.brand,
            onPrimary = colors.onBrand,
            background = colors.canvas,
            surface = colors.surface,
            surfaceVariant = colors.surfaceSecondary,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            scrim = colors.scrimModal
        )
    } else {
        lightColorScheme(
            primary = colors.brand,
            onPrimary = colors.onBrand,
            background = colors.canvas,
            surface = colors.surface,
            surfaceVariant = colors.surfaceSecondary,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            scrim = colors.scrimModal
        )
    }

    CompositionLocalProvider(
        LocalToraColors provides colors,
        LocalToraTypography provides typography
    ) {
        MaterialTheme(
            colorScheme = internalScheme,
            content = content
        )
    }
}
