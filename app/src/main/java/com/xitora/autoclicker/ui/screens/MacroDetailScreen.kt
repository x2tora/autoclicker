package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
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
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.ToraAnchoredMenuBox
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraBottomSheet
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraDivider
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraMenuItem
import com.xitora.autoclicker.ui.components.tora.ToraSegmentedTabs
import com.xitora.autoclicker.ui.components.tora.ToraSwitch
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll
import com.xitora.autoclicker.util.ShareCardGenerator

private data class ReadinessStage(
    val label: String,
    val detail: String,
    val ok: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroDetailScreen(
    target: DetailTarget,
    state: AutoClickerDataState,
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
    onUpdateScenarioStep: (ScenarioStep) -> Unit,
    onRemoveScenarioStep: (String) -> Unit,
    onToggleScenarioStepEnabled: (String) -> Unit,
    onUpdatePreset: (ClickPreset) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetJson: (String, Boolean) -> String?,
    onOpenAccessibilitySettings: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors
    val listState = rememberLazyListState()

    val isPreset = target is DetailTarget.Preset
    val preset = if (target is DetailTarget.Preset) {
        state.presets.firstOrNull { it.id == target.presetId }
    } else null

    val effectiveMode = when {
        preset != null -> preset.mode
        target is DetailTarget.Workspace -> target.mode
        else -> ClickMode.SINGLE
    }

    val effectiveName = preset?.name ?: "${effectiveMode.label} 워크스페이스"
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
        shortCode = effectiveCode
    )

    val issueText = ReportCalculator.resolvePresetIssue(syntheticPreset, runtime.isAccessibilityEnabled)
    val intervalMs = ClickEngineCalculator.resolveIntervalMs(effectiveTiming.intervalValue, effectiveTiming.intervalUnit)
    val durationMs = ClickEngineCalculator.resolveDurationMs(effectiveTiming.durationValue, effectiveTiming.durationUnit)

    val relatedRuns = remember(executionRuns, preset, effectiveMode) {
        if (preset != null) {
            executionRuns.filter { it.presetId == preset.id }.take(12)
        } else {
            executionRuns.filter { it.mode == effectiveMode && it.presetId == null }.take(12)
        }
    }

    val collapsedFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
        }
    }

    var menuOpen by remember { mutableStateOf(false) }
    var showEditTimingSheet by remember { mutableStateOf(false) }
    var showAddStepSheet by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedStageIdx by remember { mutableStateOf<Int?>(null) }

    val stages = remember(runtime.isAccessibilityEnabled, effectiveMode, effectiveTargets.size, effectiveSteps, effectiveTiming, runtime.isOverlayVisible) {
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
                runtime.isAccessibilityEnabled
            ),
            ReadinessStage(
                "구성",
                when (effectiveMode) {
                    ClickMode.SINGLE -> "단일 타겟 좌표 1개 구성됨"
                    ClickMode.MULTI -> "다중 타겟 ${effectiveTargets.size}개 순환 구성됨"
                    ClickMode.SCENARIO -> if (effectiveSteps.isEmpty()) "시나리오 단계를 추가해 주세요." else "시나리오 ${effectiveSteps.size}단계 구성됨"
                },
                targetReady
            ),
            ReadinessStage(
                "오버레이",
                if (runtime.isOverlayVisible && runtime.activeMode == effectiveMode) "현재 화면에 오버레이가 표시되어 있습니다."
                else "실행 버튼을 누르면 플로팅 오버레이가 표시됩니다.",
                runtime.isOverlayVisible && runtime.activeMode == effectiveMode
            ),
            ReadinessStage("종료규칙", ruleText, true)
        )
    }

    val (modeIcon, modeTint, modeSoftBg) = modeVisual(effectiveMode)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = effectiveName,
            subtitle = "$effectiveCode · ${effectiveMode.label}",
            collapsedFraction = collapsedFraction,
            onBackClick = onBack,
            actions = {
                if (preset != null) {
                    ToraAnchoredMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        items = listOf(
                            ToraMenuItem(
                                label = if (preset.isPinned) "고정 해제" else "상단 고정",
                                icon = ToraIcons.Pin,
                                onClick = { onTogglePin(preset.id) }
                            ),
                            ToraMenuItem(
                                label = if (preset.isArchived) "보관 해제" else "보관함 이동",
                                icon = ToraIcons.Archive,
                                onClick = { onToggleArchive(preset.id) }
                            ),
                            ToraMenuItem(
                                label = "삭제",
                                icon = ToraIcons.Trash,
                                isDestructive = true,
                                onClick = { showDeleteConfirm = true }
                            )
                        )
                    ) {
                        ToraIconButton(
                            icon = ToraIcons.More,
                            onClick = { menuOpen = true },
                            contentDescription = "더보기"
                        )
                    }
                }
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1) Boarding-Pass Hero Card
            item(key = "hero_card") {
                val cardShape = RoundedCornerShape(20.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surface, cardShape)
                        .border(1.dp, colors.border, cardShape)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(modeSoftBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ToraDuotoneIcon(icon = modeIcon, tint = modeTint, size = 24.dp)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    BasicText(
                                        text = effectiveName,
                                        style = ToraTheme.typography.titleLarge.copy(color = colors.textPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        BasicText(
                                            text = effectiveCode,
                                            style = ToraTheme.typography.code.copy(color = colors.textTertiary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("macro_code", effectiveCode))
                                                    onFeedback("코드 $effectiveCode 복사됨")
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ToraDuotoneIcon(
                                                icon = ToraIcons.Copy,
                                                tint = colors.textTertiary,
                                                size = 14.dp
                                            )
                                        }
                                    }
                                }
                            }
                            ToraBadge(
                                text = when {
                                    runtime.isClicking && runtime.activePresetId == preset?.id -> "실행 중"
                                    issueText != null -> "주의"
                                    else -> "준비됨"
                                },
                                backgroundColor = when {
                                    runtime.isClicking && runtime.activePresetId == preset?.id -> colors.brandSoft
                                    issueText != null -> colors.warningSoft
                                    else -> colors.successSoft
                                },
                                contentColor = when {
                                    runtime.isClicking && runtime.activePresetId == preset?.id -> colors.onBrandSoft
                                    issueText != null -> colors.onWarningSoft
                                    else -> colors.onSuccessSoft
                                }
                            )
                        }

                        if (preset != null && preset.tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                preset.tags.forEach { tag ->
                                    ToraBadge(
                                        text = "#$tag",
                                        backgroundColor = colors.neutralSoft,
                                        contentColor = colors.onNeutralSoft
                                    )
                                }
                            }
                        }
                    }

                    // Boarding-pass perforated dashed line
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                    ) {
                        val y = size.height / 2f
                        drawLine(
                            color = colors.border,
                            start = Offset(20.dp.toPx(), y),
                            end = Offset(size.width - 20.dp.toPx(), y),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                        )
                        drawCircle(color = colors.canvas, radius = 7.dp.toPx(), center = Offset(0f, y))
                        drawCircle(color = colors.canvas, radius = 7.dp.toPx(), center = Offset(size.width, y))
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpecCell("클릭 간격", "${intervalMs}ms", Modifier.weight(1f))
                            SpecCell("누름 시간", "${durationMs}ms", Modifier.weight(1f))
                            SpecCell(
                                label = when (effectiveMode) {
                                    ClickMode.SINGLE -> "반복 규칙"
                                    ClickMode.MULTI -> "타겟 수"
                                    ClickMode.SCENARIO -> "단계 수"
                                },
                                value = when (effectiveMode) {
                                    ClickMode.SINGLE -> effectiveTiming.repeatMode.shortLabel
                                    ClickMode.MULTI -> "${effectiveTargets.size}개"
                                    ClickMode.SCENARIO -> "${effectiveSteps.size}단계"
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ToraButton(
                                text = "오버레이 실행",
                                icon = ToraIcons.Play,
                                style = ToraButtonStyle.PRIMARY,
                                onClick = {
                                    if (preset != null) onApplyPreset(preset)
                                    onLaunchOverlay(effectiveMode, preset?.id)
                                },
                                modifier = Modifier.weight(1.3f)
                            )
                            ToraButton(
                                text = "설정 편집",
                                icon = ToraIcons.Edit,
                                style = ToraButtonStyle.SECONDARY,
                                onClick = { showEditTimingSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2) Attention / Issue One-Touch Resolution Banner
            if (issueText != null) {
                item(key = "issue_banner") {
                    ToraCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = colors.warningSoft,
                        borderColor = colors.warning.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ToraDuotoneIcon(
                                icon = ToraIcons.Warning,
                                tint = colors.onWarningSoft,
                                size = 22.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(
                                    text = issueText,
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.onWarningSoft)
                                )
                                BasicText(
                                    text = if (!runtime.isAccessibilityEnabled) "접근성 설정에서 권한을 활성화하세요."
                                    else "편집 또는 오버레이 실행으로 항목을 채워주세요.",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.onWarningSoft.copy(alpha = 0.85f))
                                )
                            }
                            ToraButton(
                                text = if (!runtime.isAccessibilityEnabled) "권한 열기" else "해결",
                                style = ToraButtonStyle.PRIMARY,
                                height = 34.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                onClick = {
                                    if (!runtime.isAccessibilityEnabled) onOpenAccessibilitySettings()
                                    else if (effectiveMode == ClickMode.SCENARIO) showAddStepSheet = true
                                    else showEditTimingSheet = true
                                }
                            )
                        }
                    }
                }
            }

            // 3) Interactive Progress / Readiness Stage Track + Tooltip
            item(key = "stage_track") {
                ToraCard(
                    modifier = Modifier.fillMaxWidth().animateContentSize()
                ) {
                    BasicText(
                        text = "준비 단계 트랙",
                        style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        stages.forEachIndexed { idx, st ->
                            val isSelected = selectedStageIdx == idx
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedStageIdx = if (isSelected) null else idx
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> colors.brand
                                                st.ok -> colors.successSoft
                                                else -> colors.warningSoft
                                            }
                                        )
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = when {
                                                isSelected -> colors.brand
                                                st.ok -> colors.success.copy(alpha = 0.5f)
                                                else -> colors.warning.copy(alpha = 0.5f)
                                            },
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ToraDuotoneIcon(
                                        icon = if (st.ok) ToraIcons.Check else ToraIcons.Warning,
                                        tint = when {
                                            isSelected -> colors.onBrand
                                            st.ok -> colors.onSuccessSoft
                                            else -> colors.onWarningSoft
                                        },
                                        size = 14.dp
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                BasicText(
                                    text = st.label,
                                    style = ToraTheme.typography.labelSmall.copy(
                                        color = if (isSelected) colors.brand else colors.textSecondary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                            if (idx < stages.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(2.dp)
                                        .background(if (st.ok) colors.success.copy(alpha = 0.4f) else colors.divider)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = selectedStageIdx != null) {
                        val stage = selectedStageIdx?.let { stages.getOrNull(it) }
                        if (stage != null) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceSecondary)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                BasicText(
                                    text = "${stage.label}: ${stage.detail}",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                )
                            }
                        }
                    }
                }
            }

            // 4) Share Action Row (PNG Card, QR Code, JSON Copy)
            item(key = "share_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToraButton(
                        text = "PNG 카드",
                        icon = ToraIcons.ImageCard,
                        style = ToraButtonStyle.SECONDARY,
                        height = 42.dp,
                        onClick = {
                            val file = ShareCardGenerator.renderPresetSummaryPng(context, syntheticPreset, colors.isDark)
                            ShareCardGenerator.shareFile(context, file, "image/png", "요약 카드 공유")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "QR 공유",
                        icon = ToraIcons.QrCode,
                        style = ToraButtonStyle.SECONDARY,
                        height = 42.dp,
                        onClick = { showQrDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "JSON",
                        icon = ToraIcons.Copy,
                        style = ToraButtonStyle.SECONDARY,
                        height = 42.dp,
                        onClick = {
                            val raw = if (preset != null) {
                                onExportPresetJson(preset.id, true)
                            } else {
                                com.xitora.autoclicker.data.AutoClickerRepository.encodeSinglePresetJson(syntheticPreset)
                            }
                            if (raw != null) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("preset_json", raw))
                                onFeedback("JSON을 클립보드에 복사했습니다.")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 5) Mode-specific Targets / Scenario 2-Column Timeline
            if (effectiveMode == ClickMode.MULTI && !isPreset) {
                item(key = "multi_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            text = "다중 타겟 목록 (${effectiveTargets.size}개)",
                            style = ToraTheme.typography.titleMedium.copy(
                                color = colors.textPrimary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        ToraButton(
                            text = "타겟 추가",
                            icon = ToraIcons.PlusBare,
                            style = ToraButtonStyle.TONAL,
                            height = 34.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = onAddMultiTarget
                        )
                    }
                }
                itemsIndexed(effectiveTargets, key = { _, pt -> pt.id }) { idx, pt ->
                    TimelineRowCard(
                        leftLabel = "#${pt.order}",
                        leftSub = "${pt.xPx.toInt()},${pt.yPx.toInt()}",
                        title = "타겟 ${pt.order}",
                        subtitle = "${ClickEngineCalculator.resolveIntervalMs(pt.intervalValue, pt.intervalUnit)}ms · 누름 ${ClickEngineCalculator.resolveDurationMs(pt.durationValue, pt.durationUnit)}ms",
                        isLast = idx == effectiveTargets.lastIndex,
                        accentColor = colors.warning,
                        trailing = if (effectiveTargets.size > 1) {
                            {
                                ToraIconButton(
                                    icon = ToraIcons.Trash,
                                    tint = colors.textTertiary,
                                    size = 32.dp,
                                    iconSize = 16.dp,
                                    onClick = { onRemoveMultiTarget(pt.id) }
                                )
                            }
                        } else null
                    )
                }
            }

            if (effectiveMode == ClickMode.SCENARIO) {
                item(key = "scenario_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            text = "시나리오 타임라인 (${effectiveSteps.size}단계)",
                            style = ToraTheme.typography.titleMedium.copy(
                                color = colors.textPrimary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        if (!isPreset) {
                            ToraButton(
                                text = "단계 추가",
                                icon = ToraIcons.PlusBare,
                                style = ToraButtonStyle.TONAL,
                                height = 34.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                onClick = { showAddStepSheet = true }
                            )
                        }
                    }
                }
                if (effectiveSteps.isEmpty()) {
                    item(key = "scenario_empty") {
                        ToraCard(modifier = Modifier.fillMaxWidth()) {
                            BasicText(
                                text = "등록된 시나리오 단계가 없습니다. 오버레이 또는 '단계 추가'로 구성하세요.",
                                style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                            )
                        }
                    }
                } else {
                    itemsIndexed(effectiveSteps, key = { _, st -> st.id }) { idx, step ->
                        TimelineRowCard(
                            leftLabel = step.badgeText(),
                            leftSub = "${step.postDelayMs}ms",
                            title = step.title,
                            subtitle = "${step.type.label} · (${step.xPx.toInt()}, ${step.yPx.toInt()})",
                            isLast = idx == effectiveSteps.lastIndex,
                            accentColor = if (step.enabled) colors.success else colors.textTertiary,
                            trailing = if (!isPreset) {
                                {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        ToraIconButton(
                                            icon = if (step.enabled) ToraIcons.CheckCircle else ToraIcons.Stop,
                                            tint = if (step.enabled) colors.success else colors.textTertiary,
                                            size = 32.dp,
                                            iconSize = 18.dp,
                                            onClick = { onToggleScenarioStepEnabled(step.id) }
                                        )
                                        if (effectiveSteps.size > 1) {
                                            ToraIconButton(
                                                icon = ToraIcons.Trash,
                                                tint = colors.textTertiary,
                                                size = 32.dp,
                                                iconSize = 16.dp,
                                                onClick = { onRemoveScenarioStep(step.id) }
                                            )
                                        }
                                    }
                                }
                            } else null
                        )
                    }
                }
            }

            // 6) 2-Column Recent Execution History Timeline
            item(key = "run_history_hdr") {
                Spacer(Modifier.height(4.dp))
                BasicText(
                    text = "최근 실행 이력 (${relatedRuns.size}건)",
                    style = ToraTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
            if (relatedRuns.isEmpty()) {
                item(key = "run_history_empty") {
                    ToraCard(modifier = Modifier.fillMaxWidth()) {
                        BasicText(
                            text = "아직 실행 기록이 없습니다. 오버레이에서 자동 클릭을 실행하면 자동으로 기록됩니다.",
                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                }
            } else {
                itemsIndexed(relatedRuns, key = { _, run -> run.id }) { idx, run ->
                    TimelineRowCard(
                        leftLabel = ReportCalculator.formatTime(run.startedAtMs).take(5),
                        leftSub = run.dateKey.takeLast(5),
                        title = "${ReportCalculator.formatCompactNumber(run.totalClicks)}회 클릭 · ${ReportCalculator.formatDuration(run.durationMs)}",
                        subtitle = "${run.stopReason} · 사이클 ${run.completedCycles}회",
                        isLast = idx == relatedRuns.lastIndex,
                        accentColor = colors.brand
                    )
                }
            }
        }
    }

    if (showEditTimingSheet) {
        EditTimingBottomSheet(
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
                            timing = newTiming
                        )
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
            }
        )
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
                            onFeedback("'${stepType.label}' 단계를 추가했습니다.")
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

    if (showQrDialog) {
        val fullJson = if (preset != null) {
            onExportPresetJson(preset.id, true).orEmpty()
        } else {
            com.xitora.autoclicker.data.AutoClickerRepository.encodeSinglePresetJson(syntheticPreset)
        }
        val compactJson = if (preset != null) {
            onExportPresetJson(preset.id, false).orEmpty()
        } else fullJson
        QrShareDialog(
            preset = syntheticPreset,
            fullJson = fullJson,
            compactJson = compactJson,
            onDismiss = { showQrDialog = false },
            onFeedback = onFeedback
        )
    }

    if (showDeleteConfirm && preset != null) {
        ConfirmActionDialog(
            title = "프리셋 삭제",
            message = "'${preset.name}'을(를) 삭제하시겠습니까?",
            confirmText = "삭제",
            isDestructive = true,
            onConfirm = { onDeletePreset(preset.id) },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun SpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceSecondary)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BasicText(
            text = label,
            style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary),
            maxLines = 1
        )
        BasicText(
            text = value,
            style = ToraTheme.typography.metricMedium.copy(color = colors.textPrimary),
            maxLines = 1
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
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        // Left column: timestamp/index + vertical path dot/line
        Column(
            modifier = Modifier.width(64.dp),
            horizontalAlignment = Alignment.End
        ) {
            BasicText(
                text = leftLabel,
                style = ToraTheme.typography.labelMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
            BasicText(
                text = leftSub,
                style = ToraTheme.typography.labelSmall.copy(
                    color = colors.textTertiary,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
        Column(
            modifier = Modifier
                .width(28.dp)
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(48.dp)
                        .background(colors.divider)
                )
            }
        }
        // Right column: event/step card
        ToraCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = title,
                        style = ToraTheme.typography.titleSmall.copy(
                            color = colors.textPrimary,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    BasicText(
                        text = subtitle,
                        style = ToraTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) trailing()
            }
        }
    }
}

@Composable
private fun EditTimingBottomSheet(
    initialName: String?,
    initialTags: List<String>,
    initialTiming: ClickTimingConfig,
    onDismiss: () -> Unit,
    onSave: (name: String?, tags: List<String>, timing: ClickTimingConfig) -> Unit
) {
    val colors = ToraTheme.colors
    var name by remember { mutableStateOf(initialName ?: "") }
    var tagsRaw by remember { mutableStateOf(initialTags.joinToString(", ")) }
    var intervalStr by remember { mutableStateOf(initialTiming.intervalValue.toString()) }
    var durationStr by remember { mutableStateOf(initialTiming.durationValue.toString()) }
    var repeatIdx by remember { mutableIntStateOf(initialTiming.repeatMode.ordinal) }
    var repeatCountStr by remember { mutableStateOf(initialTiming.repeatCount.toString()) }
    var antiBot by remember { mutableStateOf(initialTiming.antiBotRandomEnabled) }

    ToraBottomSheet(
        onDismissRequest = onDismiss,
        title = "매크로 설정 편집"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (initialName != null) {
                ToraTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "프리셋 이름"
                )
                ToraTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    placeholder = "태그 (쉼표 구분)",
                    leadingIcon = ToraIcons.Tag
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(
                        text = "간격 (${initialTiming.intervalUnit.symbol})",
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
                        text = "누름 (${initialTiming.durationUnit.symbol})",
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
                        text = "반경 ${initialTiming.randomRadiusDp}dp 내 무작위 오프셋",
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
                        val updated = initialTiming.copy(
                            intervalValue = intervalStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialTiming.intervalValue,
                            durationValue = durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: initialTiming.durationValue,
                            repeatMode = RepeatMode.entries[repeatIdx],
                            repeatCount = repeatCountStr.toIntOrNull()?.coerceAtLeast(1) ?: initialTiming.repeatCount,
                            antiBotRandomEnabled = antiBot
                        )
                        val parsedTags = tagsRaw.split(',', ' ')
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        onSave(if (initialName != null) name else null, parsedTags, updated)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
