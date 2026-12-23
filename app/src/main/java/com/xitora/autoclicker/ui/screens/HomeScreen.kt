package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.OdometerText
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraBottomSheet
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraDivider
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraPullToRefresh
import com.xitora.autoclicker.ui.components.tora.ToraSegmentedTabs
import com.xitora.autoclicker.ui.components.tora.ToraSwitch
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.DuotoneIconSpec
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll
import com.xitora.autoclicker.ui.theme.toraPressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: AutoClickerDataState,
    runtime: OverlayRuntimeState,
    scrollToTopTrigger: Int,
    onLaunchMode: (ClickMode) -> Unit,
    onToggleClicking: () -> Unit,
    onCloseOverlay: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateSingleConfig: (ClickTimingConfig) -> Unit,
    onUpdateMultiConfig: (ClickTimingConfig) -> Unit,
    onAddTarget: () -> Unit,
    onUpdateTarget: (TargetPoint) -> Unit,
    onDeleteTarget: (String) -> Unit,
    onUpdateScenarioConfig: (ClickTimingConfig) -> Unit,
    onAddScenarioStep: (ScenarioStepType) -> Unit,
    onUpdateScenarioStep: (ScenarioStep) -> Unit,
    onDeleteScenarioStep: (String) -> Unit,
    onMoveScenarioStep: (String, Boolean) -> Unit,
    onDuplicateScenarioStep: (String) -> Unit,
    onToggleScenarioStepEnabled: (String) -> Unit,
    onResetScenarioSteps: () -> Unit,
    onSavePresetClick: (ClickMode) -> Unit,
    onLaunchPreset: (ClickPreset) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var isRefreshing by remember { mutableStateOf(false) }
    var settingsSheetMode by remember { mutableStateOf<ClickMode?>(null) }
    var showAddStepSheet by remember { mutableStateOf(false) }
    var showResetStepsConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val collapsedFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 150f).coerceIn(0f, 1f)
        }
    }

    val isSingleActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.SINGLE
    val isMultiActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.MULTI
    val isScenarioActive = runtime.isOverlayVisible && runtime.activeMode == ClickMode.SCENARIO

    val singleIntervalMs = ClickEngineCalculator.toMillis(state.singleConfig.intervalValue, state.singleConfig.intervalUnit)
    val singleDurationMs = ClickEngineCalculator.toMillis(state.singleConfig.durationValue, state.singleConfig.durationUnit)
    val multiIntervalMs = ClickEngineCalculator.toMillis(state.multiConfig.intervalValue, state.multiConfig.intervalUnit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "AutoClicker",
            subtitle = if (runtime.isAccessibilityEnabled) "접근성 준비됨" else "접근성 권한 필요",
            collapsedFraction = collapsedFraction,
            actions = {
                ToraIconButton(
                    icon = ToraIcons.Settings,
                    onClick = onOpenSettings,
                    contentDescription = "설정"
                )
            }
        )

        ToraPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                onRefresh()
                scope.launch {
                    delay(350L)
                    isRefreshing = false
                }
            }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .elasticOverscroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1) Fixed Status & Live Control Hero Card (v3.0.1 structure)
                item(key = "hero_status") {
                    FixedHomeStatusCard(
                        runtime = runtime,
                        onToggleClicking = onToggleClicking,
                        onCloseOverlay = onCloseOverlay,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenAppInfoSettings = onOpenAppInfoSettings,
                        onSavePresetClick = { onSavePresetClick(runtime.activeMode) },
                        onOpenTouchTest = { onNavigateTab(2) }
                    )
                }

                // 2) 좌우 2열 클릭 모드 바로 실행 (단일 타겟 · 다중 타겟)
                item(key = "mode_launch_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("클릭 모드 바로 실행")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ModeTileCard(
                                title = "단일 타겟",
                                summaryLine1 = "간격 ${singleIntervalMs}ms · 지속 ${singleDurationMs}ms",
                                summaryLine2 = ClickEngineCalculator.formatRepeatSummary(state.singleConfig),
                                icon = ToraIcons.SingleTarget,
                                accentTint = colors.onBrandSoft,
                                softBg = colors.brandSoft,
                                isActive = isSingleActive,
                                isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                                onLaunchClick = { onLaunchMode(ClickMode.SINGLE) },
                                onSettingsClick = { settingsSheetMode = ClickMode.SINGLE },
                                modifier = Modifier.weight(1f)
                            )
                            ModeTileCard(
                                title = "다중 타겟",
                                summaryLine1 = "${state.multiTargets.size}개 지점 · 간격 ${multiIntervalMs}ms",
                                summaryLine2 = ClickEngineCalculator.formatRepeatSummary(state.multiConfig),
                                icon = ToraIcons.MultiTarget,
                                accentTint = colors.onSuccessSoft,
                                softBg = colors.successSoft,
                                isActive = isMultiActive,
                                isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                                onLaunchClick = { onLaunchMode(ClickMode.MULTI) },
                                onSettingsClick = { settingsSheetMode = ClickMode.MULTI },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3) 시나리오 매크로 카드
                item(key = "scenario_card") {
                    ScenarioModeLaunchCard(
                        steps = state.scenarioSteps,
                        config = state.scenarioConfig,
                        isActive = isScenarioActive,
                        isClicking = runtime.isClicking && isScenarioActive,
                        currentStepOrder = runtime.currentScenarioStepOrder,
                        isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                        onLaunchClick = { onLaunchMode(ClickMode.SCENARIO) },
                        onSettingsClick = { settingsSheetMode = ClickMode.SCENARIO }
                    )
                }

                // 4) 최근 프리셋 바로 실행
                item(key = "recent_presets") {
                    RecentPresetsHomeSection(
                        presets = state.presets,
                        onLaunchPreset = onLaunchPreset,
                        onSaveCurrent = { onSavePresetClick(runtime.activeMode) },
                        onOpenAllPresets = { onNavigateTab(1) }
                    )
                }
            }
        }
    }

    settingsSheetMode?.let { mode ->
        when (mode) {
            ClickMode.SINGLE -> {
                TimingConfigBottomSheet(
                    title = "단일 타겟 설정",
                    initialConfig = state.singleConfig,
                    onDismiss = { settingsSheetMode = null },
                    onSave = {
                        onUpdateSingleConfig(it)
                        settingsSheetMode = null
                        onNotify("단일 타겟 설정을 저장했습니다.")
                    }
                )
            }
            ClickMode.MULTI -> {
                MultiModeBottomSheet(
                    config = state.multiConfig,
                    targets = state.multiTargets,
                    onUpdateConfig = onUpdateMultiConfig,
                    onAddTarget = onAddTarget,
                    onDeleteTarget = onDeleteTarget,
                    onDismiss = { settingsSheetMode = null },
                    onNotify = onNotify
                )
            }
            ClickMode.SCENARIO -> {
                ScenarioModeBottomSheet(
                    config = state.scenarioConfig,
                    steps = state.scenarioSteps,
                    onUpdateConfig = onUpdateScenarioConfig,
                    onAddStepClick = { showAddStepSheet = true },
                    onMoveStep = onMoveScenarioStep,
                    onDuplicateStep = onDuplicateScenarioStep,
                    onToggleEnabled = onToggleScenarioStepEnabled,
                    onDeleteStep = onDeleteScenarioStep,
                    onResetAllClick = { showResetStepsConfirm = true },
                    onDismiss = { settingsSheetMode = null },
                    onNotify = onNotify
                )
            }
        }
    }

    if (showAddStepSheet) {
        ToraBottomSheet(
            onDismissRequest = { showAddStepSheet = false },
            title = "시나리오 단계 추가"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScenarioStepType.entries.forEach { stepType ->
                    ToraCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = {
                            onAddScenarioStep(stepType)
                            showAddStepSheet = false
                            onNotify("'${stepType.label}' 단계를 추가했습니다.")
                        }
                    ) {
                        BasicText(
                            text = stepType.label,
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                    }
                }
            }
        }
    }

    if (showResetStepsConfirm) {
        ConfirmActionDialog(
            title = "시나리오 초기화",
            message = "등록된 모든 시나리오 단계를 삭제합니다.",
            confirmText = "초기화",
            isDestructive = true,
            onConfirm = {
                onResetScenarioSteps()
                onNotify("시나리오 단계를 초기화했습니다.")
            },
            onDismiss = { showResetStepsConfirm = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    BasicText(
        text = text,
        style = ToraTheme.typography.labelLarge.copy(
            color = ToraTheme.colors.textTertiary,
            fontWeight = FontWeight.SemiBold
        ),
        modifier = Modifier.padding(horizontal = 2.dp)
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
    onOpenTouchTest: () -> Unit
) {
    val colors = ToraTheme.colors

    when {
        runtime.isOverlayVisible -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                backgroundColor = if (runtime.isClicking) colors.brandSoft else colors.surface,
                borderColor = if (runtime.isClicking) colors.brand.copy(alpha = 0.35f) else colors.border
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ToraBadge(
                            text = if (runtime.isClicking) "실행 중" else "오버레이 대기",
                            backgroundColor = if (runtime.isClicking) colors.brand else colors.neutralSoft,
                            contentColor = if (runtime.isClicking) colors.onBrand else colors.onNeutralSoft,
                            dotColor = if (runtime.isClicking) Color.White else colors.textTertiary
                        )
                        BasicText(
                            text = runtime.activeMode.label,
                            style = ToraTheme.typography.labelMedium.copy(color = colors.textSecondary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceSecondary)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            BasicText(
                                text = "누적 클릭",
                                style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                            )
                            OdometerText(
                                text = "${runtime.clickCount}회",
                                style = ToraTheme.typography.metricMedium,
                                color = colors.brand
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceSecondary)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            BasicText(
                                text = "경과 시간",
                                style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                            )
                            BasicText(
                                text = ReportCalculator.formatDuration(runtime.elapsedMs),
                                style = ToraTheme.typography.metricMedium.copy(color = colors.textPrimary)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToraButton(
                            text = if (runtime.isClicking) "일시정지" else "시작",
                            icon = if (runtime.isClicking) ToraIcons.Stop else ToraIcons.Play,
                            style = ToraButtonStyle.PRIMARY,
                            height = 40.dp,
                            onClick = onToggleClicking,
                            modifier = Modifier.weight(1.3f)
                        )
                        ToraButton(
                            text = "닫기",
                            style = ToraButtonStyle.SECONDARY,
                            height = 40.dp,
                            onClick = onCloseOverlay,
                            modifier = Modifier.weight(0.8f)
                        )
                        ToraButton(
                            text = "저장",
                            style = ToraButtonStyle.TONAL,
                            height = 40.dp,
                            onClick = onSavePresetClick,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }
        }
        !runtime.isAccessibilityEnabled -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.warningSoft,
                borderColor = colors.warning.copy(alpha = 0.35f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.warning.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ToraDuotoneIcon(
                                icon = ToraIcons.Warning,
                                tint = colors.onWarningSoft,
                                size = 22.dp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = "접근성 권한이 꺼져 있습니다",
                                style = ToraTheme.typography.titleSmall.copy(color = colors.onWarningSoft)
                            )
                            BasicText(
                                text = "자동 클릭 오버레이를 사용하려면 접근성 서비스를 켜주세요.",
                                style = ToraTheme.typography.bodySmall.copy(color = colors.onWarningSoft.copy(alpha = 0.85f))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToraButton(
                            text = "접근성 설정 열기",
                            style = ToraButtonStyle.PRIMARY,
                            height = 40.dp,
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1.2f)
                        )
                        ToraButton(
                            text = "제한 해제",
                            style = ToraButtonStyle.SECONDARY,
                            height = 40.dp,
                            onClick = onOpenAppInfoSettings,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }
        else -> {
            ToraCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        ToraBadge(
                            text = "실행 준비됨",
                            backgroundColor = colors.successSoft,
                            contentColor = colors.onSuccessSoft,
                            dotColor = colors.success
                        )
                        BasicText(
                            text = "아래에서 원하는 클릭 모드를 선택해 시작하세요.",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToraButton(
                            text = "테스트",
                            style = ToraButtonStyle.SECONDARY,
                            height = 36.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = onOpenTouchTest
                        )
                        ToraButton(
                            text = "저장",
                            style = ToraButtonStyle.TONAL,
                            height = 36.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = onSavePresetClick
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
    icon: DuotoneIconSpec,
    accentTint: Color,
    softBg: Color,
    isActive: Boolean,
    isAccessibilityEnabled: Boolean,
    onLaunchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    ToraCard(
        modifier = modifier,
        borderColor = if (isActive) colors.brand else colors.border,
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(softBg),
                contentAlignment = Alignment.Center
            ) {
                ToraDuotoneIcon(icon = icon, tint = accentTint, size = 22.dp)
            }
            ToraIconButton(
                icon = ToraIcons.Settings,
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 18.dp,
                onClick = onSettingsClick,
                contentDescription = "$title 설정"
            )
        }
        Spacer(Modifier.height(12.dp))
        BasicText(
            text = title,
            style = ToraTheme.typography.titleMedium.copy(color = colors.textPrimary),
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = summaryLine1,
            style = ToraTheme.typography.code.copy(color = colors.textSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        BasicText(
            text = summaryLine2,
            style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(12.dp))
        ToraButton(
            text = if (isActive) "종료" else if (isAccessibilityEnabled) "실행" else "권한 필요",
            icon = if (isActive) ToraIcons.Stop else ToraIcons.Play,
            style = if (isActive) ToraButtonStyle.DESTRUCTIVE else ToraButtonStyle.PRIMARY,
            height = 38.dp,
            onClick = onLaunchClick,
            modifier = Modifier.fillMaxWidth()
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
    onSettingsClick: () -> Unit
) {
    val colors = ToraTheme.colors
    ToraCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isActive) colors.brand else colors.border,
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.warningSoft),
                    contentAlignment = Alignment.Center
                ) {
                    ToraDuotoneIcon(
                        icon = ToraIcons.Scenario,
                        tint = colors.onWarningSoft,
                        size = 22.dp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BasicText(
                            text = "시나리오 매크로",
                            style = ToraTheme.typography.titleMedium.copy(color = colors.textPrimary)
                        )
                        if (isClicking) {
                            ToraBadge(
                                text = "${currentStepOrder}단계",
                                backgroundColor = colors.brandSoft,
                                contentColor = colors.onBrandSoft
                            )
                        }
                    }
                    BasicText(
                        text = "${steps.size}단계 구성 · ${ClickEngineCalculator.formatRepeatSummary(config)}",
                        style = ToraTheme.typography.code.copy(color = colors.textSecondary),
                        maxLines = 1
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToraIconButton(
                    icon = ToraIcons.Settings,
                    tint = colors.textSecondary,
                    size = 36.dp,
                    iconSize = 18.dp,
                    onClick = onSettingsClick,
                    contentDescription = "시나리오 설정"
                )
                ToraButton(
                    text = if (isActive) "종료" else if (isAccessibilityEnabled) "실행" else "권한",
                    icon = if (isActive) ToraIcons.Stop else ToraIcons.Play,
                    style = if (isActive) ToraButtonStyle.DESTRUCTIVE else ToraButtonStyle.PRIMARY,
                    height = 36.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    onClick = onLaunchClick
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
    onOpenAllPresets: () -> Unit
) {
    val colors = ToraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("최근 프리셋 바로 실행")
            BasicText(
                text = "전체 보기",
                style = ToraTheme.typography.labelMedium.copy(color = colors.brand),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenAllPresets)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        if (presets.isEmpty()) {
            ToraCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = "저장된 프리셋이 없습니다",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        BasicText(
                            text = "현재 설정을 저장해 한 번의 탭으로 실행하세요.",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                        )
                    }
                    ToraButton(
                        text = "저장",
                        style = ToraButtonStyle.TONAL,
                        height = 36.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        onClick = onSaveCurrent
                    )
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(presets.take(5), key = { it.id }) { preset ->
                    val (icon, tint, softBg) = modeVisual(preset.mode)
                    val intervalMs = ClickEngineCalculator.toMillis(preset.timing.intervalValue, preset.timing.intervalUnit)
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .toraPressScale(interaction)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onLaunchPreset(preset) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(softBg),
                            contentAlignment = Alignment.Center
                        ) {
                            ToraDuotoneIcon(icon = icon, tint = tint, size = 18.dp)
                        }
                        BasicText(
                            text = preset.name,
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        BasicText(
                            text = "${preset.mode.shortLabel} · ${intervalMs}ms",
                            style = ToraTheme.typography.code.copy(color = colors.textTertiary),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun modeVisual(mode: ClickMode): Triple<DuotoneIconSpec, Color, Color> {
    val colors = ToraTheme.colors
    return when (mode) {
        ClickMode.SINGLE -> Triple(ToraIcons.SingleTarget, colors.onBrandSoft, colors.brandSoft)
        ClickMode.MULTI -> Triple(ToraIcons.MultiTarget, colors.onSuccessSoft, colors.successSoft)
        ClickMode.SCENARIO -> Triple(ToraIcons.Scenario, colors.onWarningSoft, colors.warningSoft)
    }
}

@Composable
private fun TimingConfigBottomSheet(
    title: String,
    initialConfig: ClickTimingConfig,
    onDismiss: () -> Unit,
    onSave: (ClickTimingConfig) -> Unit
) {
    val colors = ToraTheme.colors
    var intervalStr by remember { mutableStateOf(initialConfig.intervalValue.toString()) }
    var durationStr by remember { mutableStateOf(initialConfig.durationValue.toString()) }
    var repeatIdx by remember { mutableIntStateOf(initialConfig.repeatMode.ordinal) }
    var repeatCountStr by remember { mutableStateOf(initialConfig.repeatCount.toString()) }
    var antiBot by remember { mutableStateOf(initialConfig.antiBotRandomEnabled) }

    ToraBottomSheet(
        onDismissRequest = onDismiss,
        title = title
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(
                        text = "클릭 간격 (${initialConfig.intervalUnit.symbol})",
                        style = ToraTheme.typography.labelSmall.copy(color = colors.textSecondary)
                    )
                    ToraTextField(
                        value = intervalStr,
                        onValueChange = { intervalStr = it.filter(Char::isDigit) },
                        placeholder = "100",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = ToraTheme.typography.metricMedium
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(
                        text = "누름 시간 (${initialConfig.durationUnit.symbol})",
                        style = ToraTheme.typography.labelSmall.copy(color = colors.textSecondary)
                    )
                    ToraTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter(Char::isDigit) },
                        placeholder = "40",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = ToraTheme.typography.metricMedium
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = "반복 규칙",
                    style = ToraTheme.typography.labelSmall.copy(color = colors.textSecondary)
                )
                ToraSegmentedTabs(
                    tabs = RepeatMode.entries.map { it.shortLabel },
                    selectedIndex = repeatIdx,
                    onSelect = { repeatIdx = it }
                )
            }
            if (RepeatMode.entries[repeatIdx] == RepeatMode.COUNT) {
                ToraTextField(
                    value = repeatCountStr,
                    onValueChange = { repeatCountStr = it.filter(Char::isDigit) },
                    placeholder = "반복 횟수 (예: 100)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = ToraTheme.typography.metricMedium
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    BasicText(
                        text = "안티봇 랜덤 좌표",
                        style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                    )
                    BasicText(
                        text = "반경 ${initialConfig.randomRadiusDp}dp 내 무작위 오프셋",
                        style = ToraTheme.typography.bodySmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
                ToraSwitch(checked = antiBot, onCheckedChange = { antiBot = it })
            }
            ToraDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToraButton(
                    text = "취소",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "저장",
                    style = ToraButtonStyle.PRIMARY,
                    onClick = {
                        onSave(
                            initialConfig.copy(
                                intervalValue = intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialConfig.intervalValue,
                                durationValue = durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialConfig.durationValue,
                                repeatMode = RepeatMode.entries[repeatIdx],
                                repeatCount = repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: initialConfig.repeatCount,
                                antiBotRandomEnabled = antiBot
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MultiModeBottomSheet(
    config: ClickTimingConfig,
    targets: List<TargetPoint>,
    onUpdateConfig: (ClickTimingConfig) -> Unit,
    onAddTarget: () -> Unit,
    onDeleteTarget: (String) -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    var intervalStr by remember { mutableStateOf(config.intervalValue.toString()) }
    var antiBot by remember { mutableStateOf(config.antiBotRandomEnabled) }

    ToraBottomSheet(
        onDismissRequest = onDismiss,
        title = "다중 타겟 설정 (${targets.size}개)"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToraTextField(
                    value = intervalStr,
                    onValueChange = { intervalStr = it.filter(Char::isDigit) },
                    placeholder = "간격 (ms)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = ToraTheme.typography.metricMedium,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "저장",
                    style = ToraButtonStyle.PRIMARY,
                    height = 46.dp,
                    onClick = {
                        onUpdateConfig(
                            config.copy(
                                intervalValue = intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: config.intervalValue,
                                antiBotRandomEnabled = antiBot
                            )
                        )
                        onNotify("다중 타겟 공통 설정을 저장했습니다.")
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "안티봇 랜덤 좌표",
                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                )
                ToraSwitch(checked = antiBot, onCheckedChange = { antiBot = it })
            }
            ToraDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "타겟 목록",
                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                )
                ToraButton(
                    text = "타겟 추가",
                    icon = ToraIcons.PlusBare,
                    style = ToraButtonStyle.TONAL,
                    height = 34.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    onClick = onAddTarget
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { pt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceSecondary)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        BasicText(
                            text = "#${pt.order}  (${pt.xPx.toInt()}, ${pt.yPx.toInt()}) · ${ClickEngineCalculator.toMillis(pt.intervalValue, pt.intervalUnit)}ms",
                            style = ToraTheme.typography.code.copy(color = colors.textPrimary)
                        )
                        if (targets.size > 1) {
                            ToraIconButton(
                                icon = ToraIcons.Trash,
                                tint = colors.error,
                                size = 30.dp,
                                iconSize = 16.dp,
                                onClick = { onDeleteTarget(pt.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioModeBottomSheet(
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
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    var repeatIdx by remember { mutableIntStateOf(config.repeatMode.ordinal) }
    var repeatCountStr by remember { mutableStateOf(config.repeatCount.toString()) }

    ToraBottomSheet(
        onDismissRequest = onDismiss,
        title = "시나리오 매크로 설정 (${steps.size}단계)"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToraSegmentedTabs(
                tabs = RepeatMode.entries.map { it.shortLabel },
                selectedIndex = repeatIdx,
                onSelect = {
                    repeatIdx = it
                    onUpdateConfig(config.copy(repeatMode = RepeatMode.entries[it]))
                }
            )
            if (RepeatMode.entries[repeatIdx] == RepeatMode.COUNT) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraTextField(
                        value = repeatCountStr,
                        onValueChange = { repeatCountStr = it.filter(Char::isDigit) },
                        placeholder = "반복 횟수",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = ToraTheme.typography.metricMedium,
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "적용",
                        style = ToraButtonStyle.TONAL,
                        height = 46.dp,
                        onClick = {
                            onUpdateConfig(config.copy(repeatCount = repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: config.repeatCount))
                            onNotify("시나리오 반복 횟수를 적용했습니다.")
                        }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToraButton(
                    text = "단계 추가",
                    icon = ToraIcons.PlusBare,
                    style = ToraButtonStyle.PRIMARY,
                    height = 38.dp,
                    onClick = onAddStepClick,
                    modifier = Modifier.weight(1f)
                )
                if (steps.isNotEmpty()) {
                    ToraButton(
                        text = "전체 초기화",
                        style = ToraButtonStyle.DESTRUCTIVE,
                        height = 38.dp,
                        onClick = onResetAllClick
                    )
                }
            }
            if (steps.isEmpty()) {
                BasicText(
                    text = "등록된 단계가 없습니다. '단계 추가'로 구성하세요.",
                    style = ToraTheme.typography.bodyMedium.copy(color = colors.textTertiary)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { idx, step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceSecondary)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = "${step.badgeText()}  ${step.title}",
                                    style = ToraTheme.typography.titleSmall.copy(
                                        color = if (step.enabled) colors.textPrimary else colors.textTertiary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                BasicText(
                                    text = "${step.type.label} · (${step.xPx.toInt()}, ${step.yPx.toInt()})",
                                    style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                ToraIconButton(
                                    icon = if (step.enabled) ToraIcons.CheckCircle else ToraIcons.Stop,
                                    tint = if (step.enabled) colors.success else colors.textTertiary,
                                    size = 30.dp,
                                    iconSize = 16.dp,
                                    onClick = { onToggleEnabled(step.id) }
                                )
                                ToraIconButton(
                                    icon = ToraIcons.Copy,
                                    tint = colors.textSecondary,
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                    onClick = { onDuplicateStep(step.id) }
                                )
                                if (steps.size > 1) {
                                    ToraIconButton(
                                        icon = ToraIcons.Trash,
                                        tint = colors.error,
                                        size = 30.dp,
                                        iconSize = 15.dp,
                                        onClick = { onDeleteStep(step.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
