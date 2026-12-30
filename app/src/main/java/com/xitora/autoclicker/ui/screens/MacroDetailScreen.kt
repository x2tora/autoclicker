package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.data.AutoClickerRepository
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.components.ScenarioStepEditorSheet
import com.xitora.autoclicker.ui.components.rememberPresetActionController
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.R
import androidx.compose.ui.res.stringResource
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.content.IrisTicketDivider
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.IrisTicketShape
import dev.irisui.effects.IrisHaptic
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisBottomSheet
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox

private data class ReadinessStage(
    val label: String,
    val detail: String,
    val ok: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroDetailScreen(
    target: DetailTarget,
    state: AutoClickerDataState,
    existingTemplatePaths: Set<String>,
    runtime: OverlayRuntimeState,
    executionRuns: List<ExecutionRunRecord>,
    onBack: () -> Unit,
    onLaunchOverlay: (ClickMode, String?) -> Unit,
    onApplyPreset: (ClickPreset) -> Unit,
    onUpdateSingleConfig: (ClickTimingConfig) -> Unit,
    onUpdateMultiConfig: (ClickTimingConfig) -> Unit,
    onAddMultiTarget: () -> Unit,
    onRemoveMultiTarget: (String) -> Unit,
    onUpdateScenarioConfig: (ClickTimingConfig) -> Unit,
    onAddScenarioStep: (ScenarioStepType) -> Unit,
    onRemoveScenarioStep: (String) -> Unit,
    onToggleScenarioStepEnabled: (String) -> Unit,
    onUpdatePreset: (ClickPreset) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetJson: (String, Boolean) -> String?,
    onOpenAccessibilitySettings: () -> Unit,
    onFeedback: (String) -> Unit,
    embedded: Boolean = false,
    embeddedContentPadding: PaddingValues = PaddingValues(0.dp),
    onUpdateScenarioStep: (ScenarioStep) -> Unit = {},
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val semantic = rememberAppSemanticColors()
    val listState = rememberLazyListState()
    val actions = rememberPresetActionController(
        onExportPresetJson = onExportPresetJson,
        onDeletePreset = onDeletePreset,
        onFeedback = onFeedback,
        deleteDialogMessage = { "'${it.name}'을(를) 삭제합니다. 삭제 전 자동 백업이 저장됩니다." },
        deleteFeedbackMessage = "",
    )

    val isPreset = target is DetailTarget.Preset
    val livePreset = if (target is DetailTarget.Preset) {
        state.presets.firstOrNull { it.id == target.presetId }
    } else null
    var cachedPreset by remember(target) { mutableStateOf(livePreset) }
    if (livePreset != null) cachedPreset = livePreset
    val preset = if (isPreset) (livePreset ?: cachedPreset) else null

    val effectiveMode = when {
        preset != null -> preset.mode
        target is DetailTarget.Workspace -> target.mode
        else -> ClickMode.SINGLE
    }

    val effectiveName = preset?.name ?: "${effectiveMode.uiTitle()} 기본 설정"
    val effectiveCode = preset?.shortCode?.ifBlank {
        ReportCalculator.generateShortCode(preset.id, preset.mode)
    } ?: when (effectiveMode) {
        ClickMode.SINGLE -> "WS-SING"
        ClickMode.MULTI -> "WS-MULT"
        ClickMode.SCENARIO -> "WS-SCEN"
    }
    val effectiveTiming = preset?.timing ?: when (effectiveMode) {
        ClickMode.SINGLE -> state.singleConfig
        ClickMode.MULTI -> state.multiConfig
        ClickMode.SCENARIO -> state.scenarioConfig
    }
    val effectiveTargets = preset?.targets ?: when (effectiveMode) {
        ClickMode.SINGLE -> listOf(state.singleTarget)
        ClickMode.MULTI -> state.multiTargets
        ClickMode.SCENARIO -> emptyList()
    }
    val effectiveSteps = preset?.scenarioSteps ?: if (effectiveMode == ClickMode.SCENARIO) state.scenarioSteps else emptyList()

    val syntheticPreset = preset ?: ClickPreset(
        id = "ws_${effectiveMode.name.lowercase()}",
        name = effectiveName,
        mode = effectiveMode,
        timing = effectiveTiming,
        targets = effectiveTargets,
        scenarioSteps = effectiveSteps,
        shortCode = effectiveCode,
    )

    val issueText = ReportCalculator.resolvePresetIssue(syntheticPreset, runtime.isAccessibilityEnabled, existingTemplatePaths)
    val intervalMs = ClickEngineCalculator.resolveIntervalMs(effectiveTiming.intervalValue, effectiveTiming.intervalUnit)
    val durationMs = ClickEngineCalculator.resolveDurationMs(effectiveTiming.durationValue, effectiveTiming.durationUnit)

    val relatedRuns = remember(executionRuns, preset, effectiveMode) {
        if (preset != null) {
            executionRuns.filter { it.presetId == preset.id }.take(12)
        } else {
            executionRuns.filter { it.mode == effectiveMode && it.presetId == null }.take(12)
        }
    }

    var menuOpen by remember { mutableStateOf(false) }
    var showEditTimingSheet by remember { mutableStateOf(false) }
    var showAddStepSheet by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<ScenarioStep?>(null) }
    var selectedStageIdx by remember { mutableStateOf<Int?>(null) }

    val stages = remember(
        runtime.isAccessibilityEnabled,
        effectiveMode,
        effectiveTargets.size,
        effectiveSteps,
        effectiveTiming,
        runtime.isOverlayVisible,
    ) {
        val targetReady = when (effectiveMode) {
            ClickMode.SINGLE -> effectiveTargets.isNotEmpty()
            ClickMode.MULTI -> effectiveTargets.isNotEmpty()
            ClickMode.SCENARIO -> effectiveSteps.isNotEmpty()
        }
        val ruleText = when (effectiveTiming.repeatMode) {
            RepeatMode.INFINITE -> "중지할 때까지 무한 반복"
            RepeatMode.COUNT -> "${effectiveTiming.repeatCount}회 완료 시 자동 정지"
            RepeatMode.DURATION -> "${effectiveTiming.repeatDurationValue}${effectiveTiming.repeatDurationUnit.symbol} 경과 시 자동 정지"
        }
        listOf(
            ReadinessStage(
                "권한",
                if (runtime.isAccessibilityEnabled) "접근성 서비스가 활성화되어 터치 제스처를 실행할 수 있습니다."
                else "접근성 권한이 비활성 상태입니다. 설정에서 활성화해 주세요.",
                runtime.isAccessibilityEnabled,
            ),
            ReadinessStage(
                "구성",
                when (effectiveMode) {
                    ClickMode.SINGLE -> "단일 타겟 좌표 1개 구성됨"
                    ClickMode.MULTI -> "다중 타겟 ${effectiveTargets.size}개 순환 구성됨"
                    ClickMode.SCENARIO -> if (effectiveSteps.isEmpty()) "시나리오 단계를 추가해 주세요." else "시나리오 ${effectiveSteps.size}단계 구성됨"
                },
                targetReady,
            ),
            ReadinessStage(
                "오버레이",
                if (runtime.isOverlayVisible && runtime.activeMode == effectiveMode) "현재 화면에 오버레이가 표시되어 있습니다."
                else "실행 버튼을 누르면 플로팅 오버레이가 표시됩니다.",
                runtime.isOverlayVisible && runtime.activeMode == effectiveMode,
            ),
            ReadinessStage("종료", ruleText, true),
        )
    }

    val (modeIcon, modeColor) = modeVisual(effectiveMode)

    val detailContent: @Composable (PaddingValues, (@Composable () -> Unit)?) -> Unit = { padding, headerItem ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
        ) {
            if (headerItem != null) {
                item(key = "large_title") {
                    headerItem()
                }
            } else if (preset != null) {
                item(key = "embedded_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = spacing.md, end = spacing.xs, bottom = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IrisText(
                            text = "$effectiveCode · ${effectiveMode.uiTitle()}",
                            style = IrisDesign.type.caption,
                            color = colors.contentSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IrisPopupMenuBox(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            menu = {
                                IrisMenuItem(
                                    text = if (preset.isPinned) "고정 해제" else "상단 고정",
                                    icon = SolarIcons.Pin,
                                    onClick = { onTogglePin(preset.id) },
                                )
                                IrisMenuItem(
                                    text = if (preset.isArchived) "보관 해제" else "보관함 이동",
                                    icon = SolarIcons.Archive,
                                    onClick = { onToggleArchive(preset.id) },
                                )
                                IrisMenuDivider()
                                IrisMenuItem(
                                    text = "삭제",
                                    icon = SolarIcons.Trash,
                                    destructive = true,
                                    onClick = { actions.requestDelete(preset) },
                                )
                            },
                        ) {
                            IrisIconButton(
                                icon = SolarIcons.More,
                                onClick = { menuOpen = true },
                                contentDescription = "더보기",
                                style = IconButtonStyle.Plain,
                                size = 48.dp,
                            )
                        }
                    }
                }
            }

            // 1) Boarding-Pass Hero Ticket Card
            item(key = "hero_card") {
                val isHeroRunning = runtime.isClicking && runtime.activePresetId == preset?.id
                val density = LocalDensity.current
                var topSectionHeightPx by remember { mutableIntStateOf(0) }
                val notchY = if (topSectionHeightPx > 0) {
                    topSectionHeightPx + with(density) { 10.dp.toPx() }
                } else {
                    -1f
                }
                val ticketShape = remember(notchY) {
                    IrisTicketShape(
                        cornerRadius = 24.dp,
                        notchRadius = 10.dp,
                        notchCenterYPx = notchY,
                    )
                }
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ticketShape,
                        contentPadding = PaddingValues(0.dp),
                        glowColor = if (isHeroRunning) surfaces.actionStart else null,
                        borderColor = if (isHeroRunning) surfaces.actionStart.copy(alpha = 0.45f) else null,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { topSectionHeightPx = it.height }
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    IrisIconTile(
                                        icon = modeIcon,
                                        color = modeColor,
                                        size = 44.dp,
                                        shape = IrisDesign.shapes.xs,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                        IrisText(
                                            text = effectiveName,
                                            style = IrisDesign.type.headline,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                        ) {
                                            IrisText(
                                                text = effectiveCode,
                                                style = IrisDesign.type.numericCaption,
                                                color = colors.contentTertiary,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .irisPressable(
                                                        onClick = { actions.copyCodeText(effectiveCode) },
                                                        shape = IrisDesign.shapes.xs,
                                                        pressedScale = 0.92f,
                                                        haptic = IrisHaptic.Tap,
                                                        lightweight = true,
                                                    )
                                                    .clip(IrisDesign.shapes.xs),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                IrisIcon(
                                                    imageVector = SolarIcons.Copy,
                                                    contentDescription = "코드 복사",
                                                    tint = colors.contentTertiary,
                                                    size = 14.dp,
                                                )
                                            }
                                        }
                                    }
                                }
                                IrisStatusPill(
                                    text = when {
                                        isHeroRunning -> "실행 중"
                                        issueText != null -> "점검"
                                        else -> "준비됨"
                                    },
                                    containerColor = when {
                                        isHeroRunning -> surfaces.actionStartSoft
                                        issueText != null -> surfaces.actionWarningSoft
                                        else -> semantic.successSoft
                                    },
                                    contentColor = when {
                                        isHeroRunning -> surfaces.actionStart
                                        issueText != null -> surfaces.actionWarning
                                        else -> semantic.success
                                    },
                                )
                            }

                            if (preset != null && preset.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    preset.tags.forEach { tag ->
                                        IrisStatusPill(
                                            text = "#$tag",
                                            containerColor = colors.surfaceVariant,
                                            contentColor = colors.contentSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        // Perforated boarding-pass dashed line aligned with semicircular edge cutouts
                        IrisTicketDivider(color = surfaces.hairlineStrong)

                        Column(
                            modifier = Modifier.padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                SpecCell("클릭 간격", "${intervalMs}ms", Modifier.weight(1f))
                                SpecCell("유지 시간", "${durationMs}ms", Modifier.weight(1f))
                                SpecCell(
                                    label = when (effectiveMode) {
                                        ClickMode.SINGLE -> "반복 설정"
                                        ClickMode.MULTI -> "위치 수"
                                        ClickMode.SCENARIO -> "단계 수"
                                    },
                                    value = when (effectiveMode) {
                                        ClickMode.SINGLE -> effectiveTiming.repeatMode.shortLabel
                                        ClickMode.MULTI -> "${effectiveTargets.size}개"
                                        ClickMode.SCENARIO -> "${effectiveSteps.size}단계"
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                IrisCompactButton(
                                    text = "오버레이 실행",
                                    leadingIcon = SolarIcons.Play,
                                    isPrimary = true,
                                    containerColor = surfaces.actionStart,
                                    onClick = {
                                        if (preset != null) onApplyPreset(preset)
                                        onLaunchOverlay(effectiveMode, preset?.id)
                                    },
                                    modifier = Modifier.weight(1.25f).height(48.dp),
                                )
                                IrisCompactButton(
                                    text = "설정 편집",
                                    leadingIcon = SolarIcons.Edit,
                                    onClick = { showEditTimingSheet = true },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2) Attention / Issue Banner
            if (issueText != null) {
                item(key = "issue_banner") {
                    Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                        IrisContainerCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = semantic.warningSoft,
                            borderColor = semantic.warning.copy(alpha = 0.35f),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                IrisIconTile(
                                    icon = SolarIcons.Warning,
                                    color = semantic.warning,
                                    size = 40.dp,
                                    shape = IrisDesign.shapes.xs,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    IrisText(text = issueText, style = IrisDesign.type.headline)
                                    IrisText(
                                        text = if (!runtime.isAccessibilityEnabled) "접근성 설정에서 권한을 활성화하세요."
                                        else "편집 또는 오버레이 실행으로 항목을 채워주세요.",
                                        style = IrisDesign.type.bodySmall,
                                        color = colors.contentSecondary,
                                    )
                                }
                                IrisCompactButton(
                                    text = if (!runtime.isAccessibilityEnabled) "권한 설정" else "해결하기",
                                    isPrimary = true,
                                    containerColor = surfaces.actionWarning,
                                    onClick = {
                                        if (!runtime.isAccessibilityEnabled) onOpenAccessibilitySettings()
                                        else if (effectiveMode == ClickMode.SCENARIO) showAddStepSheet = true
                                        else showEditTimingSheet = true
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 3) Readiness Stage Track
            item(key = "stage_track") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                    IrisContainerCard(modifier = Modifier.fillMaxWidth().animateContentSize(motion.smoothIntSize)) {
                        IrisText(text = "실행 전 점검", style = IrisDesign.type.headline)
                        Spacer(Modifier.height(spacing.md))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            stages.forEachIndexed { idx, st ->
                                val isSelected = selectedStageIdx == idx
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .irisPressable(
                                            onClick = {
                                                selectedStageIdx = if (isSelected) null else idx
                                            },
                                            shape = IrisDesign.shapes.xs,
                                            pressedScale = 0.94f,
                                            haptic = IrisHaptic.Selection,
                                            lightweight = true,
                                        )
                                        .clip(IrisDesign.shapes.xs)
                                        .padding(vertical = spacing.xxs),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(IrisDesign.shapes.pill)
                                            .background(
                                                when {
                                                    isSelected -> colors.accent
                                                    st.ok -> semantic.successSoft
                                                    else -> semantic.warningSoft
                                                },
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = when {
                                                    isSelected -> colors.accent
                                                    st.ok -> semantic.success.copy(alpha = 0.5f)
                                                    else -> semantic.warning.copy(alpha = 0.5f)
                                                },
                                                shape = IrisDesign.shapes.pill,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        IrisIcon(
                                            imageVector = if (st.ok) SolarIcons.Check else SolarIcons.Warning,
                                            contentDescription = if (st.ok) "완료" else "점검 필요",
                                            tint = when {
                                                isSelected -> colors.onAccent
                                                st.ok -> semantic.success
                                                else -> semantic.warning
                                            },
                                            size = 14.dp,
                                        )
                                    }
                                    Spacer(Modifier.height(spacing.xs))
                                    IrisText(
                                        text = st.label,
                                        style = IrisDesign.type.caption.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (isSelected) colors.accentText else colors.contentSecondary,
                                        maxLines = 1,
                                    )
                                }
                                if (idx < stages.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .width(12.dp)
                                            .height(2.dp)
                                            .background(if (st.ok) semantic.success.copy(alpha = 0.4f) else surfaces.dividerSoft),
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = selectedStageIdx,
                            transitionSpec = { motion.stateTransition() },
                            label = "stageDetail",
                        ) { activeIdx ->
                            val stage = activeIdx?.let { stages.getOrNull(it) }
                            if (stage != null) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = spacing.sm)
                                        .fillMaxWidth()
                                        .clip(IrisDesign.shapes.xs)
                                        .background(colors.surfaceVariant)
                                        .padding(horizontal = spacing.sm, vertical = spacing.sm),
                                ) {
                                    IrisText(
                                        text = "${stage.label}: ${stage.detail}",
                                        style = IrisDesign.type.bodySmall,
                                        color = colors.contentSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4) Share Action Row
            item(key = "share_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.md, end = spacing.md, top = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    IrisCompactButton(
                        text = "PNG 카드",
                        leadingIcon = SolarIcons.ImageCard,
                        onClick = { actions.sharePngCard(syntheticPreset, colors.isDark) },
                        modifier = Modifier.weight(1f),
                    )
                    IrisCompactButton(
                        text = "QR 공유",
                        leadingIcon = SolarIcons.QrCode,
                        onClick = {
                            if (preset != null) {
                                actions.requestQrShare(preset)
                            } else {
                                actions.requestQrShare(syntheticPreset) {
                                    val encoded = AutoClickerRepository.encodeSinglePresetJson(syntheticPreset)
                                    encoded to encoded
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    IrisCompactButton(
                        text = "JSON",
                        leadingIcon = SolarIcons.Copy,
                        onClick = {
                            if (preset != null) {
                                actions.copyPresetJson(preset.id, true)
                            } else {
                                val raw = AutoClickerRepository.encodeSinglePresetJson(syntheticPreset)
                                actions.copyJsonText(raw)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 5) Mode-Specific 2-Column Timeline
            if (effectiveMode == ClickMode.MULTI && !isPreset) {
                item(key = "multi_hdr") {
                    IrisSectionHeader(
                        text = "클릭 위치 목록 (${effectiveTargets.size}개)",
                        topPadding = 22.dp,
                        trailing = {
                            IrisCompactButton(
                                text = "타겟 추가",
                                leadingIcon = SolarIcons.Plus,
                                containerColor = surfaces.modeMultiSoft,
                                contentColor = surfaces.modeMulti,
                                onClick = onAddMultiTarget,
                            )
                        },
                    )
                }
                itemsIndexed(effectiveTargets, key = { _, pt -> pt.id }) { idx, pt ->
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                        TimelineRowCard(
                            leftLabel = "#${pt.order}",
                            leftSub = "${pt.xPx.toInt()},${pt.yPx.toInt()}",
                            title = "위치 ${pt.order}",
                            subtitle = "간격 ${ClickEngineCalculator.resolveIntervalMs(pt.intervalValue, pt.intervalUnit)}ms · 유지 ${ClickEngineCalculator.resolveDurationMs(pt.durationValue, pt.durationUnit)}ms",
                            isLast = idx == effectiveTargets.lastIndex,
                            accentColor = surfaces.modeMulti,
                            trailing = if (effectiveTargets.size > 1) {
                                {
                                    IrisIconButton(
                                        icon = SolarIcons.Trash,
                                        onClick = { onRemoveMultiTarget(pt.id) },
                                        contentDescription = "삭제",
                                        style = IconButtonStyle.Plain,
                                        size = 48.dp,
                                        tint = colors.contentTertiary,
                                    )
                                }
                            } else null,
                        )
                    }
                }
            }

            if (effectiveMode == ClickMode.SCENARIO) {
                item(key = "scenario_hdr") {
                    IrisSectionHeader(
                        text = "시나리오 단계 (${effectiveSteps.size}단계)",
                        topPadding = 22.dp,
                        trailing = {
                            IrisCompactButton(
                                text = "단계 추가",
                                leadingIcon = SolarIcons.Plus,
                                containerColor = surfaces.modeScenarioSoft,
                                contentColor = surfaces.modeScenario,
                                onClick = { showAddStepSheet = true },
                            )
                        },
                    )
                }
                if (effectiveSteps.isEmpty()) {
                    item(key = "scenario_empty") {
                        Box(Modifier.padding(horizontal = spacing.md)) {
                            IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
                                IrisText(
                                    text = "등록된 시나리오 단계가 없습니다. 오버레이 또는 '단계 추가'로 구성하세요.",
                                    style = IrisDesign.type.bodySmall,
                                    color = colors.contentSecondary,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(effectiveSteps, key = { _, st -> st.id }) { idx, step ->
                        val stepTags = buildList {
                            if (step.invertCondition) add("반전")
                            if (step.extraImagePaths.isNotEmpty()) {
                                add("${step.extraImagePaths.size + 1}장 ${step.matchLogic.name}")
                            }
                            if (step.type == ScenarioStepType.COLOR_MATCH && step.targetColorHex != null) {
                                add(String.format(java.util.Locale.US, "#%06X", (step.targetColorHex and 0xFFFFFFL).toInt()))
                            }
                            if (step.type == ScenarioStepType.DELAY_RANDOM) {
                                add("${step.delayMinMs}~${step.delayMaxMs}ms")
                            }
                            if (step.onMatchJumpOrder != null) add("성공→#${step.onMatchJumpOrder}")
                            if (step.onTimeoutJumpOrder != null) add("초과→#${step.onTimeoutJumpOrder}")
                        }
                        val metaLine = buildString {
                            append("${step.type.label} · (${step.xPx.toInt()}, ${step.yPx.toInt()})")
                            if (stepTags.isNotEmpty()) {
                                append(" · ")
                                append(stepTags.joinToString(" · "))
                            } else {
                                append(" · ")
                                append(stringResource(R.string.scenario_step_edit_hint))
                            }
                        }
                        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                            TimelineRowCard(
                                leftLabel = step.badgeText(),
                                leftSub = if (step.type == ScenarioStepType.DELAY_RANDOM) "${step.delayMinMs}ms" else "${step.postDelayMs}ms",
                                title = step.title,
                                subtitle = metaLine,
                                isLast = idx == effectiveSteps.lastIndex,
                                accentColor = if (step.enabled) surfaces.modeScenario else colors.contentTertiary,
                                onClick = { editingStep = step },
                                trailing = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IrisIconButton(
                                            icon = if (step.enabled) SolarIcons.CheckCircle else SolarIcons.Stop,
                                            onClick = {
                                                if (preset != null) {
                                                    onUpdatePreset(
                                                        preset.copy(
                                                            scenarioSteps = preset.scenarioSteps.map {
                                                                if (it.id == step.id) it.copy(enabled = !it.enabled) else it
                                                            },
                                                        ),
                                                    )
                                                } else {
                                                    onToggleScenarioStepEnabled(step.id)
                                                }
                                            },
                                            contentDescription = if (step.enabled) "비활성화" else "활성화",
                                            style = IconButtonStyle.Plain,
                                            size = 48.dp,
                                            tint = if (step.enabled) semantic.success else colors.contentTertiary,
                                        )
                                        if (effectiveSteps.size > 1) {
                                            IrisIconButton(
                                                icon = SolarIcons.Trash,
                                                onClick = {
                                                    if (preset != null) {
                                                        val filtered = preset.scenarioSteps.filterNot { it.id == step.id }
                                                        onUpdatePreset(
                                                            preset.copy(
                                                                scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(filtered),
                                                            ),
                                                        )
                                                    } else {
                                                        onRemoveScenarioStep(step.id)
                                                    }
                                                },
                                                contentDescription = "삭제",
                                                style = IconButtonStyle.Plain,
                                                size = 48.dp,
                                                tint = colors.contentTertiary,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 6) Recent Execution History 2-Column Timeline
            item(key = "run_history_hdr") {
                IrisSectionHeader("최근 실행 기록 (${relatedRuns.size}건)", topPadding = 22.dp)
            }
            if (relatedRuns.isEmpty()) {
                item(key = "run_history_empty") {
                    Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                        IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
                            IrisText(
                                text = "아직 실행 기록이 없습니다. 오버레이에서 자동 클릭을 실행하면 자동으로 기록됩니다.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(relatedRuns, key = { _, run -> run.id }) { idx, run ->
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                        TimelineRowCard(
                            leftLabel = ReportCalculator.formatTime(run.startedAtMs).take(5),
                            leftSub = run.dateKey.takeLast(5),
                            title = "${ReportCalculator.formatCompactNumber(run.totalClicks)}회 클릭 · ${ReportCalculator.formatDuration(run.durationMs)}",
                            subtitle = "${run.stopReason} · 사이클 ${run.completedCycles}회",
                            isLast = idx == relatedRuns.lastIndex,
                            accentColor = modeColor,
                        )
                    }
                }
            }
        }
    }

    if (embedded) {
        detailContent(embeddedContentPadding, null)
    } else {
        IrisLargeTitleScaffold(
            title = effectiveName,
            subtitle = "$effectiveCode · ${effectiveMode.uiTitle()}",
            scrollOffset = listState.titleScrollOffset(),
            navigationIcon = { IrisBackButton(onBack) },
            actions = {
                if (preset != null) {
                    IrisPopupMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        menu = {
                            IrisMenuItem(
                                text = if (preset.isPinned) "고정 해제" else "상단 고정",
                                icon = SolarIcons.Pin,
                                onClick = { onTogglePin(preset.id) },
                            )
                            IrisMenuItem(
                                text = if (preset.isArchived) "보관 해제" else "보관함 이동",
                                icon = SolarIcons.Archive,
                                onClick = { onToggleArchive(preset.id) },
                            )
                            IrisMenuDivider()
                            IrisMenuItem(
                                text = "삭제",
                                icon = SolarIcons.Trash,
                                destructive = true,
                                onClick = { actions.requestDelete(preset) },
                            )
                        },
                    ) {
                        IrisIconButton(
                            icon = SolarIcons.More,
                            onClick = { menuOpen = true },
                            contentDescription = "더보기",
                        )
                    }
                }
            },
        ) { padding ->
            detailContent(padding) { LargeTitle() }
        }
    }

    EditTimingBottomSheet(
        visible = showEditTimingSheet,
        initialName = preset?.name,
        initialTags = preset?.tags ?: emptyList(),
        initialTiming = effectiveTiming,
        onDismiss = { showEditTimingSheet = false },
        onSave = { newName, newTags, newTiming ->
            if (preset != null) {
                onUpdatePreset(
                    preset.copy(
                        name = newName?.trim().takeUnless { it.isNullOrBlank() } ?: preset.name,
                        tags = newTags,
                        timing = newTiming,
                    ),
                )
            } else {
                when (effectiveMode) {
                    ClickMode.SINGLE -> onUpdateSingleConfig(newTiming)
                    ClickMode.MULTI -> onUpdateMultiConfig(newTiming)
                    ClickMode.SCENARIO -> onUpdateScenarioConfig(newTiming)
                }
            }
            showEditTimingSheet = false
            onFeedback("설정을 저장했습니다.")
        },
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
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisText(
                text = "시나리오 단계 추가",
                style = IrisDesign.type.titleLarge,
                modifier = Modifier.padding(horizontal = spacing.xxs),
            )
            IrisHairlineGroup(containerColor = surfaces.surfaceElevated) {
                ScenarioStepType.entries.forEach { stepType ->
                    item {
                        IrisListItem(
                            headline = stepType.label,
                            showChevron = true,
                            onClick = {
                                if (preset != null) {
                                    val nextOrder = preset.scenarioSteps.size + 1
                                    val newStep = ScenarioStep(
                                        order = nextOrder,
                                        title = stepType.label,
                                        type = stepType,
                                        tapDurationMs = if (stepType == ScenarioStepType.LONG_PRESS) 650L else 40L,
                                        postDelayMs = if (stepType == ScenarioStepType.SCROLL) 600L else 450L,
                                    )
                                    onUpdatePreset(
                                        preset.copy(
                                            scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(preset.scenarioSteps + newStep),
                                        ),
                                    )
                                } else {
                                    onAddScenarioStep(stepType)
                                }
                                showAddStepSheet = false
                                onFeedback("'${stepType.label}' 단계를 추가했습니다.")
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(spacing.xs))
        }
    }

    val stepSavedMsg = stringResource(R.string.scenario_step_saved)
    ScenarioStepEditorSheet(
        visible = editingStep != null,
        step = editingStep,
        allSteps = effectiveSteps,
        onDismiss = { editingStep = null },
        onSave = { updatedStep ->
            if (preset != null) {
                onUpdatePreset(
                    preset.copy(
                        scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(
                            preset.scenarioSteps.map { if (it.id == updatedStep.id) updatedStep else it },
                        ),
                    ),
                )
            } else {
                onUpdateScenarioStep(updatedStep)
            }
            editingStep = null
            onFeedback(stepSavedMsg)
        },
        onFeedback = onFeedback,
    )

    actions.Dialogs()
}

@Composable
private fun SpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .clip(IrisDesign.shapes.xs)
            .background(colors.surfaceVariant)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        IrisText(text = label, style = IrisDesign.type.caption, color = colors.contentSecondary, maxLines = 1)
        IrisText(
            text = value,
            style = IrisDesign.type.numericHeadline,
            color = colors.content,
            maxLines = 1,
        )
    }
}

@Composable
private fun TimelineRowCard(
    leftLabel: String,
    leftSub: String,
    title: String,
    subtitle: String,
    isLast: Boolean,
    accentColor: Color,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.width(60.dp),
            horizontalAlignment = Alignment.End,
        ) {
            IrisText(
                text = leftLabel,
                style = IrisDesign.type.numericCaption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.content,
                maxLines = 1,
            )
            IrisText(
                text = leftSub,
                style = IrisDesign.type.numericCaption,
                color = colors.contentTertiary,
                maxLines = 1,
            )
        }
        Column(
            modifier = Modifier
                .width(24.dp)
                .padding(top = spacing.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(IrisDesign.shapes.pill)
                    .background(accentColor),
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(48.dp)
                        .background(surfaces.dividerSoft),
                )
            }
        }
        IrisContainerCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = spacing.sm, vertical = spacing.sm),
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                    IrisText(
                        text = title,
                        style = IrisDesign.type.numericBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IrisText(
                        text = subtitle,
                        style = IrisDesign.type.numericCaption,
                        color = colors.contentSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailing != null) trailing()
            }
        }
    }
}

@Stable
private class EditTimingFormState(
    initialName: String?,
    initialTags: List<String>,
    initialTiming: ClickTimingConfig,
) {
    var name by mutableStateOf(initialName ?: "")
    var tagsRaw by mutableStateOf(initialTags.joinToString(", "))
    var intervalStr by mutableStateOf(initialTiming.intervalValue.toString())
    var durationStr by mutableStateOf(initialTiming.durationValue.toString())
    var repeatIdx by mutableIntStateOf(initialTiming.repeatMode.ordinal)
    var repeatCountStr by mutableStateOf(initialTiming.repeatCount.toString())
    var repeatDurationStr by mutableStateOf(initialTiming.repeatDurationValue.toString())
    var antiBot by mutableStateOf(initialTiming.antiBotRandomEnabled)

    fun reset(
        initialName: String?,
        initialTags: List<String>,
        initialTiming: ClickTimingConfig,
    ) {
        name = initialName ?: ""
        tagsRaw = initialTags.joinToString(", ")
        intervalStr = initialTiming.intervalValue.toString()
        durationStr = initialTiming.durationValue.toString()
        repeatIdx = initialTiming.repeatMode.ordinal
        repeatCountStr = initialTiming.repeatCount.toString()
        repeatDurationStr = initialTiming.repeatDurationValue.toString()
        antiBot = initialTiming.antiBotRandomEnabled
    }
}

@Composable
private fun EditTimingBottomSheet(
    visible: Boolean,
    initialName: String?,
    initialTags: List<String>,
    initialTiming: ClickTimingConfig,
    onDismiss: () -> Unit,
    onSave: (name: String?, tags: List<String>, timing: ClickTimingConfig) -> Unit,
) {
    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        EditTimingSheetBody(
            visible = visible,
            initialName = initialName,
            initialTags = initialTags,
            initialTiming = initialTiming,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

@Composable
private fun EditTimingSheetBody(
    visible: Boolean,
    initialName: String?,
    initialTags: List<String>,
    initialTiming: ClickTimingConfig,
    onDismiss: () -> Unit,
    onSave: (name: String?, tags: List<String>, timing: ClickTimingConfig) -> Unit,
) {
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val form = remember { EditTimingFormState(initialName, initialTags, initialTiming) }

    LaunchedEffect(visible, initialName, initialTags, initialTiming) {
        if (visible) form.reset(initialName, initialTags, initialTiming)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        IrisText(
            text = if (initialName != null) "프리셋 설정" else "기본 설정 편집",
            style = IrisDesign.type.titleLarge,
        )

        if (initialName != null) {
            TimingNameField(form)
            TimingTagsField(form)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            TimingIntervalField(
                form = form,
                unitSymbol = initialTiming.intervalUnit.symbol,
                modifier = Modifier.weight(1f),
            )
            TimingDurationField(
                form = form,
                unitSymbol = initialTiming.durationUnit.symbol,
                modifier = Modifier.weight(1f),
            )
        }

        TimingRepeatSection(
            form = form,
            repeatDurationUnitSymbol = initialTiming.repeatDurationUnit.symbol,
        )

        IrisHairlineGroup(containerColor = surfaces.surfaceElevated) {
            item {
                TimingAntiBotRow(form = form, randomRadiusDp = initialTiming.randomRadiusDp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = spacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisSecondaryButton(
                text = "취소",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            IrisPrimaryButton(
                text = "저장",
                onClick = {
                    val updated = initialTiming.copy(
                        intervalValue = form.intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialTiming.intervalValue,
                        durationValue = form.durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialTiming.durationValue,
                        repeatMode = RepeatMode.entries[form.repeatIdx],
                        repeatCount = form.repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: initialTiming.repeatCount,
                        repeatDurationValue = form.repeatDurationStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialTiming.repeatDurationValue,
                        antiBotRandomEnabled = form.antiBot,
                    )
                    val parsedTags = form.tagsRaw.split(',', ' ')
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    onSave(if (initialName != null) form.name else null, parsedTags, updated)
                },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(spacing.xs))
    }
}

@Composable
private fun TimingNameField(form: EditTimingFormState) {
    IrisTextField(
        value = form.name,
        onValueChange = { form.name = it },
        label = "프리셋 이름",
        placeholder = "프리셋 이름",
    )
}

@Composable
private fun TimingTagsField(form: EditTimingFormState) {
    IrisTextField(
        value = form.tagsRaw,
        onValueChange = { form.tagsRaw = it },
        label = "태그 (쉼표 구분)",
        placeholder = "예: 게임, 일일퀘스트",
        leadingIcon = SolarIcons.Tag,
    )
}

@Composable
private fun TimingIntervalField(
    form: EditTimingFormState,
    unitSymbol: String,
    modifier: Modifier = Modifier,
) {
    IrisTextField(
        value = form.intervalStr,
        onValueChange = { form.intervalStr = it.filter(Char::isDigit) },
        label = "클릭 간격 ($unitSymbol)",
        placeholder = "100",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun TimingDurationField(
    form: EditTimingFormState,
    unitSymbol: String,
    modifier: Modifier = Modifier,
) {
    IrisTextField(
        value = form.durationStr,
        onValueChange = { form.durationStr = it.filter(Char::isDigit) },
        label = "유지 시간 ($unitSymbol)",
        placeholder = "40",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun TimingRepeatSection(
    form: EditTimingFormState,
    repeatDurationUnitSymbol: String,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        IrisText(
            text = "반복 설정",
            style = IrisDesign.type.sectionHeader,
            color = colors.contentSecondary,
            modifier = Modifier.padding(start = spacing.xxs),
        )
        IrisSegmentedTabs(
            options = RepeatMode.entries.map { it.shortLabel },
            selectedIndex = form.repeatIdx,
            onSelectedChange = { form.repeatIdx = it },
        )
    }

    AnimatedContent(
        targetState = RepeatMode.entries[form.repeatIdx],
        transitionSpec = { motion.stateTransition() },
        label = "repeatModeField",
    ) { mode ->
        when (mode) {
            RepeatMode.COUNT -> IrisTextField(
                value = form.repeatCountStr,
                onValueChange = { form.repeatCountStr = it.filter(Char::isDigit) },
                label = "반복 횟수",
                placeholder = "예: 100",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            RepeatMode.DURATION -> IrisTextField(
                value = form.repeatDurationStr,
                onValueChange = { form.repeatDurationStr = it.filter(Char::isDigit) },
                label = "실행 시간 ($repeatDurationUnitSymbol)",
                placeholder = "예: 5",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            RepeatMode.INFINITE -> Spacer(Modifier.height(0.dp))
        }
    }
}

@Composable
private fun TimingAntiBotRow(
    form: EditTimingFormState,
    randomRadiusDp: Int,
) {
    IrisListItem(
        headline = "랜덤 위치 터치 (안티봇)",
        supporting = "반경 ${randomRadiusDp}dp 내 무작위 오프셋",
        trailing = { IrisSwitch(checked = form.antiBot, onCheckedChange = { form.antiBot = it }) },
    )
}
