package com.xitora.autoclicker.ui.theme.iris

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.xitora.autoclicker.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import dev.irisui.core.IrisColors
import dev.irisui.core.IrisTypography
import dev.irisui.core.SmoothPillShape
import dev.irisui.core.SmoothRoundedCornerShape
import dev.irisui.core.irisDarkColors

/**
 * 5-tier surface palette + Aquamorphic hairline rims + semantic & shimmer tokens.
 * Dark-mode first: calibrated for deep OLED black contrast with crisp translucent edges.
 */
@Immutable
data class IrisSurfacePalette(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceBase: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val surfaceGlassTint: Color,
    val surfaceOverlay: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val dividerSoft: Color,
    val heroRimTop: Color,
    val heroRimBottom: Color,
    val heroGradientTop: Color,
    val heroGradientBottom: Color,
    val shadowAmbient: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val accentSoft: Color,
    val destructiveSoft: Color,
    val actionStart: Color,
    val actionStartSoft: Color,
    val actionWarning: Color,
    val actionWarningSoft: Color,
    val modeSingle: Color,
    val modeSingleSoft: Color,
    val modeMulti: Color,
    val modeMultiSoft: Color,
    val modeScenario: Color,
    val modeScenarioSoft: Color,
    val modeSingleTile: Color = modeSingle,
    val modeMultiTile: Color = modeMulti,
    val modeScenarioTile: Color = modeScenario,
    val qrPaper: Color = Color(0xFFFFFFFF),
    val qrInk: Color = Color(0xFF000000),
)

/** Picks dark ink or white glyph so any icon tile background stays crisp across themes. */
fun adaptiveIconTint(background: Color): Color =
    if (background.luminance() > 0.36f) Color(0xFF141222) else Color.White

internal fun irisSurfacePaletteFrom(iris: IrisColors, amoledBlack: Boolean = false): IrisSurfacePalette {
    val isDark = iris.isDark
    val success = if (isDark) Color(0xFF4ADE80) else Color(0xFF127337)
    val warning = if (isDark) Color(0xFFFFB74D) else Color(0xFF9A4400)
    val actionStart = Color(0xFF127A3B)
    val actionWarning = Color(0xFFB04E00)
    val modeSingle = iris.accentText
    val modeMulti = if (isDark) Color(0xFFFFB74D) else Color(0xFF9A4400)
    val modeScenario = if (isDark) Color(0xFF56DFEE) else Color(0xFF0B6982)
    val modeSingleTile = iris.accent
    val modeMultiTile = if (isDark) Color(0xFFF59E0B) else Color(0xFFC25800)
    val modeScenarioTile = if (isDark) Color(0xFF22D3EE) else Color(0xFF0E7490)
    val softAlpha = if (isDark) 0.18f else 0.12f
    return IrisSurfacePalette(
        isDark = isDark,
        canvas = iris.background,
        surfaceBase = iris.surface,
        surfaceElevated = iris.surfaceElevated,
        surfaceVariant = iris.surfaceVariant,
        surfaceGlassTint = iris.glass,
        surfaceOverlay = iris.scrim,
        hairline = when {
            !isDark -> Color(0x0F000000)
            amoledBlack -> Color(0x1AFFFFFF)
            else -> Color(0x14FFFFFF)
        },
        hairlineStrong = when {
            !isDark -> Color(0x1A000000)
            amoledBlack -> Color(0x29FFFFFF)
            else -> Color(0x24FFFFFF)
        },
        dividerSoft = when {
            !isDark -> Color(0x0D000000)
            amoledBlack -> Color(0x14FFFFFF)
            else -> Color(0x12FFFFFF)
        },
        heroRimTop = when {
            !isDark -> Color(0xCCFFFFFF)
            amoledBlack -> Color(0x29FFFFFF)
            else -> Color(0x24FFFFFF)
        },
        heroRimBottom = when {
            !isDark -> Color(0x0F000000)
            amoledBlack -> Color(0x1AFFFFFF)
            else -> Color(0x14FFFFFF)
        },
        heroGradientTop = when {
            !isDark -> Color(0xFFFFFFFF)
            amoledBlack -> Color(0xFF211D35)
            else -> Color(0xFF221E38)
        },
        heroGradientBottom = when {
            !isDark -> Color(0xFFFAF9FE)
            amoledBlack -> Color(0xFF161424)
            else -> Color(0xFF161425)
        },
        shadowAmbient = if (!isDark) Color(0x14000000) else Color(0x45000000),
        shimmerBase = when {
            !isDark -> Color(0xFFEAE7F5)
            amoledBlack -> Color(0xFF161324)
            else -> Color(0xFF1B182C)
        },
        shimmerHighlight = when {
            !isDark -> Color(0xFFF7F5FE)
            amoledBlack -> Color(0xFF24203B)
            else -> Color(0xFF2A2542)
        },
        success = success,
        successSoft = success.copy(alpha = softAlpha),
        warning = warning,
        warningSoft = warning.copy(alpha = softAlpha),
        accentSoft = iris.accent.copy(alpha = softAlpha),
        destructiveSoft = iris.destructiveContainer.copy(alpha = softAlpha),
        actionStart = actionStart,
        actionStartSoft = actionStart.copy(alpha = softAlpha),
        actionWarning = actionWarning,
        actionWarningSoft = actionWarning.copy(alpha = softAlpha),
        modeSingle = modeSingle,
        modeSingleSoft = iris.accent.copy(alpha = softAlpha),
        modeMulti = modeMulti,
        modeMultiSoft = modeMultiTile.copy(alpha = softAlpha),
        modeScenario = modeScenario,
        modeScenarioSoft = modeScenarioTile.copy(alpha = softAlpha),
        modeSingleTile = modeSingleTile,
        modeMultiTile = modeMultiTile,
        modeScenarioTile = modeScenarioTile,
    )
}

/** Localized string resource ID for [ClickMode] title. */
fun ClickMode.titleRes(): Int = when (this) {
    ClickMode.SINGLE -> R.string.mode_single_title
    ClickMode.MULTI -> R.string.mode_multi_title
    ClickMode.SCENARIO -> R.string.mode_scenario_title
}

/** Localized string resource ID for [ClickMode] description. */
fun ClickMode.descriptionRes(): Int = when (this) {
    ClickMode.SINGLE -> R.string.mode_single_desc
    ClickMode.MULTI -> R.string.mode_multi_desc
    ClickMode.SCENARIO -> R.string.mode_scenario_desc
}

@Composable
@ReadOnlyComposable
fun ClickMode.localizedTitle(): String = stringResource(titleRes())

@Composable
@ReadOnlyComposable
fun ClickMode.localizedDescription(): String = stringResource(descriptionRes())

/** Localized label for [ScenarioStepType] so UI never mixes Korean/English strings. */
fun ScenarioStepType.titleRes(): Int = when (this) {
    ScenarioStepType.REPEAT_UNTIL_DETECT -> R.string.scenario_type_repeat_until_detect
    ScenarioStepType.SINGLE_TAP -> R.string.scenario_type_single_tap
    ScenarioStepType.SCROLL -> R.string.scenario_type_scroll
    ScenarioStepType.WAIT_FOR_IMAGE -> R.string.scenario_type_wait_for_image
    ScenarioStepType.TAP_DETECTED_IMAGE -> R.string.scenario_type_tap_detected_image
    ScenarioStepType.LONG_PRESS -> R.string.scenario_type_long_press
    ScenarioStepType.DELAY_RANDOM -> R.string.scenario_type_delay_random
    ScenarioStepType.COLOR_MATCH -> R.string.scenario_type_color_match
}

@Composable
@ReadOnlyComposable
fun ScenarioStepType.localizedLabel(): String = stringResource(titleRes())

/** Localized short label for [ScrollDirection] chips. */
fun ScrollDirection.labelRes(): Int = when (this) {
    ScrollDirection.DOWN -> R.string.scenario_scroll_dir_down
    ScrollDirection.UP -> R.string.scenario_scroll_dir_up
    ScrollDirection.LEFT -> R.string.scenario_scroll_dir_left
    ScrollDirection.RIGHT -> R.string.scenario_scroll_dir_right
}

@Composable
@ReadOnlyComposable
fun ScrollDirection.localizedLabel(): String = stringResource(labelRes())

/** Korean display titles kept in UI layer so serializable domain models remain untouched. */
fun ClickMode.uiTitle(): String = when (this) {
    ClickMode.SINGLE -> "단일 클릭"
    ClickMode.MULTI -> "다중 클릭"
    ClickMode.SCENARIO -> "시나리오"
}

/** Short helper description for mode sections in Presets and forms. */
fun ClickMode.uiDescription(): String = when (this) {
    ClickMode.SINGLE -> "한 지점을 일정 간격으로 반복 터치"
    ClickMode.MULTI -> "여러 위치를 순서대로 번갈아 터치"
    ClickMode.SCENARIO -> "이미지 감지·스크롤 등 복합 자동화"
}

/**
 * Continuous-curvature (Squircle) shape tokens obeying nested curvature:
 * Inner Radius = Outer Radius - Padding (e.g., 24dp hero - 16dp padding = 8dp xs;
 * 30dp dialog - 20dp padding ≈ 12dp sm).
 */
@Immutable
class IrisShapeTokens(
    val xs: Shape = SmoothRoundedCornerShape(8.dp),
    val sm: Shape = SmoothRoundedCornerShape(12.dp),
    val md: Shape = SmoothRoundedCornerShape(16.dp),
    val lg: Shape = SmoothRoundedCornerShape(20.dp, smoothing = 0.55f),
    val xl: Shape = SmoothRoundedCornerShape(24.dp, smoothing = 0.55f),
    val sheet: Shape = SmoothRoundedCornerShape(32.dp, 32.dp, 0.dp, 0.dp),
    val pill: Shape = SmoothPillShape(),
)

/** Strict 4dp-grid spacing tokens. */
@Immutable
class IrisSpacingTokens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
)

/** Adds OpenType tabular numerals (`tnum`) so changing digits never jitter layout. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Typography hierarchy wrapping Iris UI Kit's ColorOS 17 scale with explicit `tnum` variants. */
@Immutable
data class IrisTypeTokens(
    val display: TextStyle,
    val titleLarge: TextStyle,
    val titleMedium: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val sectionHeader: TextStyle,
    val numericDisplay: TextStyle,
    val numericTitle: TextStyle,
    val numericHeadline: TextStyle,
    val numericBody: TextStyle,
    val numericBodySmall: TextStyle,
    val numericCaption: TextStyle,
)

internal fun irisTypeTokensFrom(t: IrisTypography): IrisTypeTokens = IrisTypeTokens(
    display = t.largeTitle,
    titleLarge = t.title,
    titleMedium = t.dialogTitle,
    headline = t.headline,
    body = t.body,
    bodySmall = t.bodySmall,
    label = t.label,
    caption = t.caption,
    sectionHeader = t.sectionHeader,
    numericDisplay = t.numeric.tabular(),
    numericTitle = t.title.tabular(),
    numericHeadline = t.headline.tabular(),
    numericBody = t.body.tabular(),
    numericBodySmall = t.bodySmall.tabular(),
    numericCaption = t.caption.tabular(),
)

/** Physics-based spring tokens grouped by interaction intent. */
@Immutable
class IrisPhysicsTokens(
    val snappyFloat: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 620f),
    val snappyIntOffset: FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.74f, stiffness = 620f),
    val smoothFloat: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.86f, stiffness = 360f),
    val smoothIntSize: FiniteAnimationSpec<IntSize> = spring(dampingRatio = 0.86f, stiffness = 360f),
    val smoothIntOffset: FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.86f, stiffness = 360f),
    val bouncyFloat: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.56f, stiffness = 320f),
) {
    /** Crisp Aquamorphic state swap with fade + micro-scale settle. */
    fun stateTransition(): ContentTransform =
        (fadeIn(animationSpec = spring(stiffness = 380f)) +
            scaleIn(initialScale = 0.985f, animationSpec = smoothFloat)) togetherWith
            (fadeOut(animationSpec = spring(stiffness = 520f)) +
                scaleOut(targetScale = 0.985f, animationSpec = smoothFloat))
}

internal val LocalIrisSurfaces = staticCompositionLocalOf {
    irisSurfacePaletteFrom(irisDarkColors())
}
internal val LocalIrisShapes = staticCompositionLocalOf { IrisShapeTokens() }
internal val LocalIrisSpacing = staticCompositionLocalOf { IrisSpacingTokens() }
internal val LocalIrisType = staticCompositionLocalOf {
    irisTypeTokensFrom(IrisTypography())
}
internal val LocalIrisMotion = staticCompositionLocalOf { IrisPhysicsTokens() }

/** Unified token accessor for the AutoClicker Iris design system. */
object IrisDesign {
    val surfaces: IrisSurfacePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalIrisSurfaces.current

    val shapes: IrisShapeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalIrisShapes.current

    val spacing: IrisSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalIrisSpacing.current

    val type: IrisTypeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalIrisType.current

    val motion: IrisPhysicsTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalIrisMotion.current
}
