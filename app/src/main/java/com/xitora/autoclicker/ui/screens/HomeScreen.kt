package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.icons.AppIcons
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisGroupedList
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import dev.irisui.popups.IrisDialog

@Composable
fun HomeScreen(
    state: AutoClickerDataState,
    runtime: OverlayRuntimeState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    onLaunchMode: (ClickMode) -> Unit,
    onToggleClicking: () -> Unit,
    onCloseOverlay: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onUpdateSingleConfig: (ClickTimingConfig) -> Unit,
    onUpdateMultiConfig: (ClickTimingConfig) -> Unit,
    onAddTarget: () -> Unit,
    onDeleteTarget: (String) -> Unit,
    onUpdateScenarioConfig: (ClickTimingConfig) -> Unit,
    onAddScenarioStep: (ScenarioStepType) -> Unit,
    onDeleteScenarioStep: (String) -> Unit,
    onMoveScenarioStep: (String, Boolean) -> Unit,
    onDuplicateScenarioStep: (String) -> Unit,
    onToggleScenarioStepEnabled: (String) -> Unit,
    onResetScenarioSteps: () -> Unit,
    onSavePresetClick: (ClickMode) -> Unit,
    onLaunchPreset: (ClickPreset) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onNotify: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    var showSingleSheet by remember { mutableStateOf(false) }
    var showMultiSheet by remember { mutableStateOf(false) }
    var showScenarioSheet by remember { mutableStateOf(false) }
    var showAddStepSheet by remember { mutableStateOf(false) }
    var showResetStepsConfirm by remember { mutableStateOf(false) }

    val isSingleActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.SINGLE
    val isMultiActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.MULTI
    val isScenarioActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.SCENARIO

    val singleIntervalMs = ClickEngineCalculator.toMillis(state.singleConfig.intervalValue, state.singleConfig.intervalUnit)
    val singleDurationMs = ClickEngineCalculator.toMillis(state.singleConfig.durationValue, state.singleConfig.durationUnit)
    val multiIntervalMs = ClickEngineCalculator.toMillis(state.multiConfig.intervalValue, state.multiConfig.intervalUnit)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        // 1) Status & Live Control Hero Card
        item(key = "hero_status") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                FixedHomeStatusCard(
                    runtime = runtime,
                    onToggleClicking = onToggleClicking,
                    onCloseOverlay = onCloseOverlay,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppInfoSettings = onOpenAppInfoSettings,
                    onSavePresetClick = { onSavePresetClick(runtime.activeMode) },
                    onOpenTouchTest = { onNavigateTab(2) },
                )
            }
        }

        // 2) 2-Column Click Mode Launch Cards
        item(key = "section_modes") {
            IrisSectionHeader("클릭 모드 바로 실행", topPadding = 22.dp)
        }
        item(key = "mode_launch_cards") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModeTileCard(
                    title = "단일 타겟",
                    summaryLine1 = "${singleIntervalMs}ms · 지속 ${singleDurationMs}ms",
                    summaryLine2 = ClickEngineCalculator.formatRepeatSummary(state.singleConfig),
                    icon = AppIcons.SingleTarget,
                    tileColor = colors.accent,
                    isActive = isSingleActive,
                    isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                    onLaunchClick = { onLaunchMode(ClickMode.SINGLE) },
                    onSettingsClick = { showSingleSheet = true },
                    modifier = Modifier.weight(1f),
                )
                ModeTileCard(
                    title = "다중 타겟",
                    summaryLine1 = "${state.multiTargets.size}개 지점 · ${multiIntervalMs}ms",
                    summaryLine2 = ClickEngineCalculator.formatRepeatSummary(state.multiConfig),
                    icon = AppIcons.MultiTarget,
                    tileColor = semantic.success,
                    isActive = isMultiActive,
                    isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                    onLaunchClick = { onLaunchMode(ClickMode.MULTI) },
                    onSettingsClick = { showMultiSheet = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3) Scenario Macro Card
        item(key = "scenario_card") {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                ScenarioModeLaunchCard(
                    steps = state.scenarioSteps,
                    config = state.scenarioConfig,
                    isActive = isScenarioActive,
                    isClicking = runtime.isClicking && isScenarioActive,
                    currentStepOrder = runtime.currentScenarioStepOrder,
                    isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                    onLaunchClick = { onLaunchMode(ClickMode.SCENARIO) },
                    onSettingsClick = { showScenarioSheet = true },
                )
            }
        }

        // 4) Recent Presets Quick Launch
        item(key = "section_recent_presets") {
            IrisSectionHeader(
                text = "최근 프리셋 바로 실행",
                topPadding = 22.dp,
                trailing = {
                    IrisTextButton(
                        text = "전체 보기",
                        onClick = { onNavigateTab(1) },
                        color = colors.accentText,
                    )
                },
            )
        }
        item(key = "recent_presets") {
            RecentPresetsHomeSection(
                presets = state.presets,
                onLaunchPreset = onLaunchPreset,
                onSaveCurrent = { onSavePresetClick(runtime.activeMode) },
            )
        }
    }

    TimingConfigBottomSheet(
        visible = showSingleSheet,
        title = "단일 타겟 설정",
        initialConfig = state.singleConfig,
        onDismiss = { showSingleSheet = false },
        onSave = {
            onUpdateSingleConfig(it)
            showSingleSheet = false
            onNotify("단일 타겟 설정을 저장했습니다.")
        },
    )

    MultiModeBottomSheet(
        visible = showMultiSheet,
        config = state.multiConfig,
        targets = state.multiTargets,
        onUpdateConfig = onUpdateMultiConfig,
        onAddTarget = onAddTarget,
        onDeleteTarget = onDeleteTarget,
        onDismiss = { showMultiSheet = false },
        onNotify = onNotify,
    )

    ScenarioModeBottomSheet(
        visible = showScenarioSheet,
        config = state.scenarioConfig,
        steps = state.scenarioSteps,
        onUpdateConfig = onUpdateScenarioConfig,
        onAddStepClick = { showAddStepSheet = true },
        onMoveStep = onMoveScenarioStep,
        onDuplicateStep = onDuplicateScenarioStep,
        onToggleEnabled = onToggleScenarioStepEnabled,
        onDeleteStep = onDeleteScenarioStep,
        onResetAllClick = { showResetStepsConfirm = true },
        onDismiss = { showScenarioSheet = false },
        onNotify = onNotify,
    )

    IrisBottomSheet(
        visible = showAddStepSheet,
        onDismissRequest = { showAddStepSheet = false },
        showHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IrisText(
                text = "시나리오 단계 추가",
                style = IrisTheme.typography.title,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IrisGroupedList(color = colors.surfaceElevated) {
                ScenarioStepType.entries.forEach { stepType ->
                    item {
                        IrisListItem(
                            headline = stepType.label,
                            showChevron = true,
                            onClick = {
                                onAddScenarioStep(stepType)
                                showAddStepSheet = false
                                onNotify("'${stepType.label}' 단계를 추가했습니다.")
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    IrisDialog(
        visible = showResetStepsConfirm,
        onDismissRequest = { showResetStepsConfirm = false },
        title = "시나리오 초기화",
        message = "등록된 모든 시나리오 단계를 삭제합니다.",
        confirmText = "초기화",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            showResetStepsConfirm = false
            onResetScenarioSteps()
            onNotify("시나리오 단계를 초기화했습니다.")
        },
    )
}

@Composable
private fun FixedHomeStatusCard(
    runtime: OverlayRuntimeState,
    onToggleClicking: () -> Unit,
    onCloseOverlay: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onSavePresetClick: () -> Unit,
    onOpenTouchTest: () -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    when {
        runtime.isOverlayVisible -> {
            IrisCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .then(
                        if (runtime.isClicking) {
                            Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.45f), IrisTheme.shapes.card)
                        } else Modifier,
                    ),
                color = if (runtime.isClicking) semantic.accentSoft else colors.surface,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IrisStatusPill(
                            text = if (runtime.isClicking) "실행 중" else "오버레이 대기",
                            containerColor = if (runtime.isClicking) colors.accent else colors.surfaceVariant,
                            contentColor = if (runtime.isClicking) colors.onAccent else colors.contentSecondary,
                            dotColor = if (runtime.isClicking) Color.White else colors.contentTertiary,
                        )
                        IrisText(
                            text = runtime.activeMode.label,
                            style = IrisTheme.typography.caption,
                            color = colors.contentSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(IrisTheme.shapes.field)
                                .background(colors.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            IrisText(
                                text = "누적 클릭",
                                style = IrisTheme.typography.caption,
                                color = colors.contentSecondary,
                            )
                            IrisOdometerText(
                                text = "${runtime.clickCount}회",
                                style = IrisTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentText,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(IrisTheme.shapes.field)
                                .background(colors.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            IrisText(
                                text = "경과 시간",
                                style = IrisTheme.typography.caption,
                                color = colors.contentSecondary,
                            )
                            IrisText(
                                text = ReportCalculator.formatDuration(runtime.elapsedMs),
                                style = IrisTheme.typography.title.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colors.content,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IrisCompactButton(
                            text = if (runtime.isClicking) "일시정지" else "시작",
                            leadingIcon = if (runtime.isClicking) AppIcons.Pause else AppIcons.Play,
                            isPrimary = true,
                            onClick = onToggleClicking,
                            modifier = Modifier.weight(1.3f),
                        )
                        IrisCompactButton(
                            text = "닫기",
                            onClick = onCloseOverlay,
                            modifier = Modifier.weight(0.8f),
                        )
                        IrisCompactButton(
                            text = "저장",
                            containerColor = semantic.accentSoft,
                            contentColor = colors.accentText,
                            onClick = onSavePresetClick,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                }
            }
        }
        !runtime.isAccessibilityEnabled -> {
            IrisCard(
                modifier = Modifier.fillMaxWidth(),
                color = semantic.warningSoft,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IrisIconTile(
                            icon = AppIcons.Warning,
                            color = semantic.warning,
                            size = 40.dp,
                            shape = IrisTheme.shapes.field,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            IrisText(
                                text = "접근성 권한이 꺼져 있습니다",
                                style = IrisTheme.typography.headline,
                                color = colors.content,
                            )
                            IrisText(
                                text = "자동 클릭 오버레이를 사용하려면 접근성 서비스를 켜주세요.",
                                style = IrisTheme.typography.bodySmall,
                                color = colors.contentSecondary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IrisCompactButton(
                            text = "접근성 설정 열기",
                            isPrimary = true,
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1.25f),
                        )
                        IrisCompactButton(
                            text = "제한 해제",
                            onClick = onOpenAppInfoSettings,
                            modifier = Modifier.weight(0.85f),
                        )
                    }
                }
            }
        }
        else -> {
            IrisCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IrisStatusPill(
                            text = "실행 준비됨",
                            containerColor = semantic.successSoft,
                            contentColor = semantic.success,
                            dotColor = semantic.success,
                        )
                        IrisText(
                            text = "아래에서 클릭 모드를 선택해 시작하세요.",
                            style = IrisTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IrisCompactButton(text = "테스트", onClick = onOpenTouchTest)
                        IrisCompactButton(
                            text = "저장",
                            containerColor = semantic.accentSoft,
                            contentColor = colors.accentText,
                            onClick = onSavePresetClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTileCard(
    title: String,
    summaryLine1: String,
    summaryLine2: String,
    icon: ImageVector,
    tileColor: Color,
    isActive: Boolean,
    isAccessibilityEnabled: Boolean,
    onLaunchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    IrisCard(
        modifier = modifier.then(
            if (isActive) Modifier.border(1.5.dp, colors.accent, IrisTheme.shapes.card) else Modifier,
        ),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IrisIconTile(icon = icon, color = tileColor, size = 38.dp, shape = IrisTheme.shapes.small)
            IrisIconButton(
                icon = AppIcons.Settings,
                onClick = onSettingsClick,
                contentDescription = "$title 설정",
                style = IconButtonStyle.Plain,
                size = 36.dp,
                tint = colors.contentSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        IrisText(
            text = title,
            style = IrisTheme.typography.headline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        IrisText(
            text = summaryLine1,
            style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IrisText(
            text = summaryLine2,
            style = IrisTheme.typography.caption,
            color = colors.contentTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        IrisCompactButton(
            text = if (isActive) "종료" else if (isAccessibilityEnabled) "실행" else "권한 필요",
            leadingIcon = if (isActive) AppIcons.Stop else AppIcons.Play,
            isPrimary = !isActive,
            containerColor = if (isActive) semantic.destructiveSoft else colors.accent,
            contentColor = if (isActive) colors.destructive else colors.onAccent,
            onClick = onLaunchClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ScenarioModeLaunchCard(
    steps: List<ScenarioStep>,
    config: ClickTimingConfig,
    isActive: Boolean,
    isClicking: Boolean,
    currentStepOrder: Int,
    isAccessibilityEnabled: Boolean,
    onLaunchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    IrisCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isActive) Modifier.border(1.5.dp, colors.accent, IrisTheme.shapes.card) else Modifier,
            ),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                IrisIconTile(
                    icon = AppIcons.Scenario,
                    color = semantic.warning,
                    size = 40.dp,
                    shape = IrisTheme.shapes.small,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IrisText(
                            text = "시나리오 매크로",
                            style = IrisTheme.typography.headline,
                            maxLines = 1,
                        )
                        if (isClicking) {
                            IrisStatusPill(
                                text = "${currentStepOrder}단계",
                                containerColor = semantic.accentSoft,
                                contentColor = colors.accentText,
                            )
                        }
                    }
                    IrisText(
                        text = "${steps.size}단계 구성 · ${ClickEngineCalculator.formatRepeatSummary(config)}",
                        style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IrisIconButton(
                    icon = AppIcons.Settings,
                    onClick = onSettingsClick,
                    contentDescription = "시나리오 설정",
                    style = IconButtonStyle.Plain,
                    size = 36.dp,
                    tint = colors.contentSecondary,
                )
                IrisCompactButton(
                    text = if (isActive) "종료" else if (isAccessibilityEnabled) "실행" else "권한",
                    leadingIcon = if (isActive) AppIcons.Stop else AppIcons.Play,
                    isPrimary = !isActive,
                    containerColor = if (isActive) semantic.destructiveSoft else colors.accent,
                    contentColor = if (isActive) colors.destructive else colors.onAccent,
                    onClick = onLaunchClick,
                )
            }
        }
    }
}

@Composable
private fun RecentPresetsHomeSection(
    presets: List<ClickPreset>,
    onLaunchPreset: (ClickPreset) -> Unit,
    onSaveCurrent: () -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    if (presets.isEmpty()) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            IrisCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        IrisText(text = "저장된 프리셋이 없습니다", style = IrisTheme.typography.headline)
                        IrisText(
                            text = "현재 설정을 저장해 한 번의 탭으로 실행하세요.",
                            style = IrisTheme.typography.bodySmall,
                            color = colors.contentSecondary,
                        )
                    }
                    IrisCompactButton(
                        text = "저장",
                        containerColor = semantic.accentSoft,
                        contentColor = colors.accentText,
                        onClick = onSaveCurrent,
                    )
                }
            }
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(presets.take(5), key = { it.id }) { preset ->
                val (icon, tileColor) = modeVisual(preset.mode)
                val intervalMs = ClickEngineCalculator.toMillis(preset.timing.intervalValue, preset.timing.intervalUnit)
                IrisCard(
                    onClick = { onLaunchPreset(preset) },
                    modifier = Modifier.width(160.dp),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    IrisIconTile(icon = icon, color = tileColor, size = 34.dp, shape = IrisTheme.shapes.small)
                    Spacer(Modifier.height(10.dp))
                    IrisText(
                        text = preset.name,
                        style = IrisTheme.typography.headline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    IrisText(
                        text = "${preset.mode.shortLabel} · ${intervalMs}ms",
                        style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun modeVisual(mode: ClickMode): Pair<ImageVector, Color> {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()
    return when (mode) {
        ClickMode.SINGLE -> AppIcons.SingleTarget to colors.accent
        ClickMode.MULTI -> AppIcons.MultiTarget to semantic.success
        ClickMode.SCENARIO -> AppIcons.Scenario to semantic.warning
    }
}

@Composable
private fun TimingConfigBottomSheet(
    visible: Boolean,
    title: String,
    initialConfig: ClickTimingConfig,
    onDismiss: () -> Unit,
    onSave: (ClickTimingConfig) -> Unit,
) {
    val colors = IrisTheme.colors
    var intervalStr by remember { mutableStateOf(initialConfig.intervalValue.toString()) }
    var durationStr by remember { mutableStateOf(initialConfig.durationValue.toString()) }
    var repeatIdx by remember { mutableIntStateOf(initialConfig.repeatMode.ordinal) }
    var repeatCountStr by remember { mutableStateOf(initialConfig.repeatCount.toString()) }
    var antiBot by remember { mutableStateOf(initialConfig.antiBotRandomEnabled) }

    LaunchedEffect(visible, initialConfig) {
        if (visible) {
            intervalStr = initialConfig.intervalValue.toString()
            durationStr = initialConfig.durationValue.toString()
            repeatIdx = initialConfig.repeatMode.ordinal
            repeatCountStr = initialConfig.repeatCount.toString()
            antiBot = initialConfig.antiBotRandomEnabled
        }
    }

    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IrisText(text = title, style = IrisTheme.typography.title)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IrisTextField(
                    value = intervalStr,
                    onValueChange = { intervalStr = it.filter(Char::isDigit) },
                    label = "클릭 간격 (${initialConfig.intervalUnit.symbol})",
                    placeholder = "100",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                IrisTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter(Char::isDigit) },
                    label = "누름 시간 (${initialConfig.durationUnit.symbol})",
                    placeholder = "40",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                IrisText(
                    text = "반복 규칙",
                    style = IrisTheme.typography.sectionHeader,
                    color = colors.contentSecondary,
                    modifier = Modifier.padding(start = 4.dp),
                )
                IrisSegmentedTabs(
                    options = RepeatMode.entries.map { it.shortLabel },
                    selectedIndex = repeatIdx,
                    onSelectedChange = { repeatIdx = it },
                )
            }

            if (RepeatMode.entries[repeatIdx] == RepeatMode.COUNT) {
                IrisTextField(
                    value = repeatCountStr,
                    onValueChange = { repeatCountStr = it.filter(Char::isDigit) },
                    label = "반복 횟수",
                    placeholder = "예: 100",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }

            IrisGroupedList(color = colors.surfaceElevated) {
                item {
                    IrisListItem(
                        headline = "안티봇 랜덤 좌표",
                        supporting = "반경 ${initialConfig.randomRadiusDp}dp 내 무작위 오프셋",
                        trailing = { IrisSwitch(checked = antiBot, onCheckedChange = { antiBot = it }) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IrisSecondaryButton(
                    text = "취소",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                IrisPrimaryButton(
                    text = "저장",
                    onClick = {
                        onSave(
                            initialConfig.copy(
                                intervalValue = intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialConfig.intervalValue,
                                durationValue = durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialConfig.durationValue,
                                repeatMode = RepeatMode.entries[repeatIdx],
                                repeatCount = repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: initialConfig.repeatCount,
                                antiBotRandomEnabled = antiBot,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun MultiModeBottomSheet(
    visible: Boolean,
    config: ClickTimingConfig,
    targets: List<TargetPoint>,
    onUpdateConfig: (ClickTimingConfig) -> Unit,
    onAddTarget: () -> Unit,
    onDeleteTarget: (String) -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    var intervalStr by remember { mutableStateOf(config.intervalValue.toString()) }
    var antiBot by remember { mutableStateOf(config.antiBotRandomEnabled) }

    LaunchedEffect(visible, config) {
        if (visible) {
            intervalStr = config.intervalValue.toString()
            antiBot = config.antiBotRandomEnabled
        }
    }

    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IrisText(text = "다중 타겟 설정 (${targets.size}개)", style = IrisTheme.typography.title)

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IrisTextField(
                    value = intervalStr,
                    onValueChange = { intervalStr = it.filter(Char::isDigit) },
                    label = "공통 클릭 간격 (ms)",
                    placeholder = "100",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                IrisCompactButton(
                    text = "저장",
                    isPrimary = true,
                    onClick = {
                        onUpdateConfig(
                            config.copy(
                                intervalValue = intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: config.intervalValue,
                                antiBotRandomEnabled = antiBot,
                            ),
                        )
                        onNotify("다중 타겟 공통 설정을 저장했습니다.")
                    },
                    modifier = Modifier.height(52.dp),
                )
            }

            IrisGroupedList(color = colors.surfaceElevated) {
                item {
                    IrisListItem(
                        headline = "안티봇 랜덤 좌표",
                        supporting = "반경 ${config.randomRadiusDp}dp 내 무작위 오프셋",
                        trailing = { IrisSwitch(checked = antiBot, onCheckedChange = { antiBot = it }) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IrisText(
                    text = "타겟 목록",
                    style = IrisTheme.typography.headline,
                    modifier = Modifier.padding(start = 4.dp),
                )
                IrisCompactButton(
                    text = "타겟 추가",
                    leadingIcon = IrisIcons.Plus,
                    onClick = onAddTarget,
                )
            }

            IrisGroupedList(color = colors.surfaceElevated) {
                targets.forEach { pt ->
                    item {
                        IrisListItem(
                            headline = "#${pt.order}  (${pt.xPx.toInt()}, ${pt.yPx.toInt()})",
                            supporting = "${ClickEngineCalculator.toMillis(pt.intervalValue, pt.intervalUnit)}ms 간격",
                            trailing = if (targets.size > 1) {
                                {
                                    IrisIconButton(
                                        icon = IrisIcons.Trash,
                                        onClick = { onDeleteTarget(pt.id) },
                                        contentDescription = "삭제",
                                        style = IconButtonStyle.Plain,
                                        size = 34.dp,
                                        tint = colors.destructive,
                                    )
                                }
                            } else null,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ScenarioModeBottomSheet(
    visible: Boolean,
    config: ClickTimingConfig,
    steps: List<ScenarioStep>,
    onUpdateConfig: (ClickTimingConfig) -> Unit,
    onAddStepClick: () -> Unit,
    onMoveStep: (String, Boolean) -> Unit,
    onDuplicateStep: (String) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onDeleteStep: (String) -> Unit,
    onResetAllClick: () -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()
    var repeatIdx by remember { mutableIntStateOf(config.repeatMode.ordinal) }
    var repeatCountStr by remember { mutableStateOf(config.repeatCount.toString()) }

    LaunchedEffect(visible, config) {
        if (visible) {
            repeatIdx = config.repeatMode.ordinal
            repeatCountStr = config.repeatCount.toString()
        }
    }

    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IrisText(text = "시나리오 매크로 설정 (${steps.size}단계)", style = IrisTheme.typography.title)

            IrisSegmentedTabs(
                options = RepeatMode.entries.map { it.shortLabel },
                selectedIndex = repeatIdx,
                onSelectedChange = {
                    repeatIdx = it
                    onUpdateConfig(config.copy(repeatMode = RepeatMode.entries[it]))
                },
            )

            if (RepeatMode.entries[repeatIdx] == RepeatMode.COUNT) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IrisTextField(
                        value = repeatCountStr,
                        onValueChange = { repeatCountStr = it.filter(Char::isDigit) },
                        label = "반복 횟수",
                        placeholder = "10",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    IrisCompactButton(
                        text = "적용",
                        containerColor = semantic.accentSoft,
                        contentColor = colors.accentText,
                        onClick = {
                            onUpdateConfig(
                                config.copy(repeatCount = repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: config.repeatCount),
                            )
                            onNotify("시나리오 반복 횟수를 적용했습니다.")
                        },
                        modifier = Modifier.height(52.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IrisCompactButton(
                    text = "단계 추가",
                    leadingIcon = IrisIcons.Plus,
                    isPrimary = true,
                    onClick = onAddStepClick,
                    modifier = Modifier.weight(1f),
                )
                if (steps.isNotEmpty()) {
                    IrisCompactButton(
                        text = "전체 초기화",
                        containerColor = semantic.destructiveSoft,
                        contentColor = colors.destructive,
                        onClick = onResetAllClick,
                    )
                }
            }

            if (steps.isEmpty()) {
                IrisText(
                    text = "등록된 단계가 없습니다. '단계 추가'로 구성하세요.",
                    style = IrisTheme.typography.bodySmall,
                    color = colors.contentSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                )
            } else {
                IrisGroupedList(color = colors.surfaceElevated) {
                    steps.forEachIndexed { idx, step ->
                        item {
                            IrisListItem(
                                headline = "${step.badgeText()}  ${step.title}",
                                supporting = "${step.type.label} · (${step.xPx.toInt()}, ${step.yPx.toInt()})",
                                enabled = step.enabled,
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (idx > 0) {
                                            IrisIconButton(
                                                icon = AppIcons.ArrowUp,
                                                onClick = { onMoveStep(step.id, true) },
                                                contentDescription = "위로 이동",
                                                style = IconButtonStyle.Plain,
                                                size = 30.dp,
                                                tint = colors.contentSecondary,
                                            )
                                        }
                                        if (idx < steps.lastIndex) {
                                            IrisIconButton(
                                                icon = AppIcons.ArrowDown,
                                                onClick = { onMoveStep(step.id, false) },
                                                contentDescription = "아래로 이동",
                                                style = IconButtonStyle.Plain,
                                                size = 30.dp,
                                                tint = colors.contentSecondary,
                                            )
                                        }
                                        IrisIconButton(
                                            icon = if (step.enabled) AppIcons.CheckCircle else AppIcons.Stop,
                                            onClick = { onToggleEnabled(step.id) },
                                            contentDescription = if (step.enabled) "비활성화" else "활성화",
                                            style = IconButtonStyle.Plain,
                                            size = 30.dp,
                                            tint = if (step.enabled) semantic.success else colors.contentTertiary,
                                        )
                                        IrisIconButton(
                                            icon = AppIcons.Copy,
                                            onClick = { onDuplicateStep(step.id) },
                                            contentDescription = "복제",
                                            style = IconButtonStyle.Plain,
                                            size = 30.dp,
                                            tint = colors.contentSecondary,
                                        )
                                        if (steps.size > 1) {
                                            IrisIconButton(
                                                icon = IrisIcons.Trash,
                                                onClick = { onDeleteStep(step.id) },
                                                contentDescription = "삭제",
                                                style = IconButtonStyle.Plain,
                                                size = 30.dp,
                                                tint = colors.destructive,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
