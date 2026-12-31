package com.xitora.autoclicker.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.xitora.autoclicker.R
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.adaptiveIconTint
import com.xitora.autoclicker.ui.theme.iris.localizedDescription
import com.xitora.autoclicker.ui.theme.iris.localizedTitle
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import kotlinx.coroutines.launch

/**
 * 3-step Iris Onboarding flow:
 * 1) Core Concept & Automation Modes
 * 2) Live Accessibility & Battery Exemption Checklist
 * 3) Quick First Preset Creation CTA
 */
@Composable
fun OnboardingScreen(
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onCreateQuickPreset: (mode: ClickMode, name: String) -> Unit,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })

    var isIgnoringBattery by remember { mutableStateOf(checkBatteryExempt(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isIgnoringBattery = checkBatteryExempt(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.canvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IrisText(
                text = stringResource(R.string.onboarding_step_indicator, pagerState.currentPage + 1),
                style = IrisDesign.type.numericCaption,
                color = colors.contentSecondary,
            )
            IrisTextButton(
                text = stringResource(R.string.onboarding_skip),
                color = colors.contentSecondary,
                onClick = onComplete,
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            when (page) {
                0 -> OnboardingStepModes()
                1 -> OnboardingStepPermissions(
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isIgnoringBattery = isIgnoringBattery,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onRequestBatteryExemption = { openBatteryExemptionSettings(context) },
                )
                else -> OnboardingStepQuickPreset(
                    onCreateQuickPreset = { mode, name ->
                        onCreateQuickPreset(mode, name)
                        onComplete()
                    },
                )
            }
        }

        // Animated step indicator dots + navigation controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(if (active) 24.dp else 8.dp, label = "dotW_$idx")
                    val dotColor by animateColorAsState(
                        if (active) colors.accent else colors.switchTrackOff,
                        label = "dotC_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(dotWidth)
                            .height(8.dp)
                            .clip(IrisDesign.shapes.pill)
                            .background(dotColor),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (pagerState.currentPage > 0) {
                    IrisSecondaryButton(
                        text = stringResource(R.string.onboarding_prev),
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                IrisPrimaryButton(
                    text = stringResource(
                        if (pagerState.currentPage < 2) R.string.onboarding_next else R.string.onboarding_start,
                    ),
                    onClick = {
                        if (pagerState.currentPage < 2) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onComplete()
                        }
                    },
                    modifier = Modifier.weight(if (pagerState.currentPage > 0) 1.3f else 1f),
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepModes() {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            IrisIconTile(
                icon = SolarIcons.SingleTarget,
                color = colors.accent,
                size = 64.dp,
                shape = IrisDesign.shapes.lg,
            )
            Spacer(Modifier.height(spacing.xs))
            IrisText(
                text = stringResource(R.string.onboarding_step1_title),
                style = IrisDesign.type.titleLarge,
                textAlign = TextAlign.Center,
            )
            IrisText(
                text = stringResource(R.string.onboarding_step1_desc),
                style = IrisDesign.type.bodySmall,
                color = colors.contentSecondary,
                textAlign = TextAlign.Center,
            )
        }

        ClickMode.entries.forEach { mode ->
            val (icon, tint) = modeVisual(mode)
            IrisHeroCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = tint,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    val tileColor = modeTileColor(mode)
                    IrisIconTile(
                        icon = icon,
                        color = tileColor,
                        iconTint = adaptiveIconTint(tileColor),
                        size = 46.dp,
                        shape = IrisDesign.shapes.sm,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IrisText(text = mode.localizedTitle(), style = IrisDesign.type.headline)
                        IrisText(
                            text = mode.localizedDescription(),
                            style = IrisDesign.type.bodySmall,
                            color = colors.contentSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepPermissions(
    isAccessibilityEnabled: Boolean,
    isIgnoringBattery: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val semantic = rememberAppSemanticColors()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            IrisIconTile(
                icon = SolarIcons.Guide,
                color = if (isAccessibilityEnabled) semantic.success else surfaces.actionWarning,
                size = 64.dp,
                shape = IrisDesign.shapes.lg,
            )
            Spacer(Modifier.height(spacing.xs))
            IrisText(
                text = stringResource(R.string.onboarding_step2_title),
                style = IrisDesign.type.titleLarge,
                textAlign = TextAlign.Center,
            )
            IrisText(
                text = stringResource(R.string.onboarding_step2_desc),
                style = IrisDesign.type.bodySmall,
                color = colors.contentSecondary,
                textAlign = TextAlign.Center,
            )
        }

        IrisHeroCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = if (isAccessibilityEnabled) semantic.success else semantic.warning,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                val accTileColor = if (isAccessibilityEnabled) surfaces.actionStart else surfaces.actionWarning
                IrisIconTile(
                    icon = if (isAccessibilityEnabled) SolarIcons.CheckCircle else SolarIcons.Warning,
                    color = accTileColor,
                    iconTint = adaptiveIconTint(accTileColor),
                    size = 42.dp,
                    shape = IrisDesign.shapes.xs,
                )
                Column(modifier = Modifier.weight(1f)) {
                    IrisText(text = stringResource(R.string.onboarding_step2_acc_title), style = IrisDesign.type.headline)
                    IrisText(
                        text = stringResource(R.string.onboarding_step2_acc_desc),
                        style = IrisDesign.type.bodySmall,
                        color = colors.contentSecondary,
                    )
                }
                IrisStatusPill(
                    text = stringResource(
                        if (isAccessibilityEnabled) R.string.onboarding_step2_status_done
                        else R.string.onboarding_step2_status_needed,
                    ),
                    containerColor = if (isAccessibilityEnabled) semantic.successSoft else semantic.warningSoft,
                    contentColor = if (isAccessibilityEnabled) semantic.success else semantic.warning,
                )
            }
            if (!isAccessibilityEnabled) {
                Spacer(Modifier.height(spacing.sm))
                IrisPrimaryButton(
                    text = stringResource(R.string.action_open_settings),
                    color = surfaces.actionWarning,
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                val batTileColor = if (isIgnoringBattery) surfaces.actionStart else colors.accent
                IrisIconTile(
                    icon = if (isIgnoringBattery) SolarIcons.CheckCircle else SolarIcons.Settings,
                    color = batTileColor,
                    iconTint = adaptiveIconTint(batTileColor),
                    size = 42.dp,
                    shape = IrisDesign.shapes.xs,
                )
                Column(modifier = Modifier.weight(1f)) {
                    IrisText(text = stringResource(R.string.onboarding_step2_battery_title), style = IrisDesign.type.headline)
                    IrisText(
                        text = stringResource(R.string.onboarding_step2_battery_desc),
                        style = IrisDesign.type.bodySmall,
                        color = colors.contentSecondary,
                    )
                }
                IrisStatusPill(
                    text = stringResource(
                        if (isIgnoringBattery) R.string.guide_battery_status_on
                        else R.string.guide_battery_status_off,
                    ),
                    containerColor = if (isIgnoringBattery) semantic.successSoft else surfaces.accentSoft,
                    contentColor = if (isIgnoringBattery) semantic.success else colors.accentText,
                )
            }
            Spacer(Modifier.height(spacing.sm))
            IrisSecondaryButton(
                text = stringResource(
                    if (isIgnoringBattery) R.string.guide_battery_btn_open
                    else R.string.guide_battery_btn_request,
                ),
                onClick = onRequestBatteryExemption,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun OnboardingStepQuickPreset(
    onCreateQuickPreset: (ClickMode, String) -> Unit,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val singleName = stringResource(R.string.onboarding_quick_single_name)
    val multiName = stringResource(R.string.onboarding_quick_multi_name)
    val scenarioName = stringResource(R.string.onboarding_quick_scenario_name)

    val items = listOf(
        Triple(ClickMode.SINGLE, singleName, "100ms"),
        Triple(ClickMode.MULTI, multiName, stringResource(R.string.onboarding_quick_multi_note)),
        Triple(ClickMode.SCENARIO, scenarioName, stringResource(R.string.onboarding_quick_scenario_note)),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            IrisIconTile(
                icon = SolarIcons.Play,
                color = colors.accent,
                size = 64.dp,
                shape = IrisDesign.shapes.lg,
            )
            Spacer(Modifier.height(spacing.xs))
            IrisText(
                text = stringResource(R.string.onboarding_step3_title),
                style = IrisDesign.type.titleLarge,
                textAlign = TextAlign.Center,
            )
            IrisText(
                text = stringResource(R.string.onboarding_step3_desc),
                style = IrisDesign.type.bodySmall,
                color = colors.contentSecondary,
                textAlign = TextAlign.Center,
            )
        }

        items.forEach { (mode, presetName, note) ->
            val (icon, tint) = modeVisual(mode)
            IrisHeroCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = tint,
                contentPadding = PaddingValues(spacing.md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    val tileColor = modeTileColor(mode)
                    IrisIconTile(icon = icon, color = tileColor, iconTint = adaptiveIconTint(tileColor), size = 44.dp, shape = IrisDesign.shapes.sm)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        IrisText(text = presetName, style = IrisDesign.type.headline)
                        IrisText(
                            text = "${mode.localizedTitle()} · $note",
                            style = IrisDesign.type.caption,
                            color = colors.contentSecondary,
                        )
                    }
                    IrisCompactButton(
                        text = stringResource(R.string.onboarding_quick_cta),
                        isPrimary = true,
                        containerColor = colors.accent,
                        onClick = { onCreateQuickPreset(mode, presetName) },
                    )
                }
            }
        }
    }
}

internal fun checkBatteryExempt(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
}

internal fun openBatteryExemptionSettings(context: Context) {
    val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { context.startActivity(directIntent) }.isSuccess
    if (!launched) {
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}
