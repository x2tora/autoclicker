package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import com.xitora.autoclicker.util.ShareCardGenerator
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PresetSortMode(val label: String) {
    LATEST("최신순"),
    MOST_RUN("자주 실행한 순"),
    NAME("이름순"),
}

private enum class HomeQuickFilter {
    ALL,
    ATTENTION,
    PINNED,
}

@Composable
fun HomeScreen(
    state: AutoClickerDataState,
    runtime: OverlayRuntimeState,
    liveRuntimeFlow: StateFlow<OverlayRuntimeState>,
    executionRuns: List<ExecutionRunRecord>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    searchExpanded: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedIds: Set<String>,
    isMultiSelectActive: Boolean,
    onToggleSelect: (String) -> Unit,
    onEnterMultiSelect: (String) -> Unit,
    onOpenDetailPreset: (String) -> Unit,
    onOpenDetailWorkspace: (ClickMode) -> Unit,
    onLaunchOverlay: (ClickMode, String?) -> Unit,
    onToggleClicking: () -> Unit,
    onHideOverlay: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenQuickRegister: () -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetJson: (String, Boolean) -> String?,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors

    var sortMenuOpen by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(PresetSortMode.LATEST) }
    var quickFilter by remember { mutableStateOf(HomeQuickFilter.ALL) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var groupByStatus by remember { mutableStateOf(false) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ClickPreset?>(null) }

    var showQrDialog by remember { mutableStateOf(false) }
    var qrTarget by remember { mutableStateOf<ClickPreset?>(null) }

    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val activePresets = remember(state.presets) { state.presets.filterNot { it.isArchived } }
    val todayKey = remember { ReportCalculator.formatDateKey(System.currentTimeMillis()) }
    val todayRunsCount = remember(executionRuns, todayKey) {
        executionRuns.count { it.dateKey == todayKey }
    }
    val attentionPresets = remember(activePresets, runtime.isAccessibilityEnabled) {
        activePresets.filter { ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled) != null }
    }
    val allTags = remember(activePresets) {
        activePresets.flatMap { it.tags }.distinct().sorted()
    }

    val filteredPresets = remember(
        activePresets,
        searchQuery,
        sortMode,
        quickFilter,
        selectedTag,
        runtime.isAccessibilityEnabled,
    ) {
        val q = searchQuery.trim().lowercase()
        activePresets
            .filter { preset ->
                val matchesSearch = q.isEmpty() ||
                    preset.name.lowercase().contains(q) ||
                    preset.shortCode.lowercase().contains(q) ||
                    preset.tags.any { it.lowercase().contains(q) }
                val matchesQuick = when (quickFilter) {
                    HomeQuickFilter.ALL -> true
                    HomeQuickFilter.ATTENTION -> ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled) != null
                    HomeQuickFilter.PINNED -> preset.isPinned
                }
                val matchesTag = selectedTag == null || selectedTag in preset.tags
                matchesSearch && matchesQuick && matchesTag
            }
            .sortedWith(
                compareByDescending<ClickPreset> { it.isPinned }.then(
                    when (sortMode) {
                        PresetSortMode.LATEST -> compareByDescending { it.createdAtMs }
                        PresetSortMode.MOST_RUN -> compareByDescending<ClickPreset> { it.runCount }
                            .thenByDescending { it.lastRunAtMs ?: 0L }
                        PresetSortMode.NAME -> compareBy { it.name.lowercase() }
                    },
                ),
            )
    }

    val semantic = rememberAppSemanticColors()
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        // Expandable Search Bar
        item(key = "search_bar") {
            AnimatedVisibility(
                visible = searchExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.sm)) {
                    IrisSearchBar(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "이름, 코드(SG-1234), #태그 검색",
                    )
                }
            }
        }

        // 1) 3-column KPI strip
        item(key = "kpi_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                KpiMetricTile(
                    label = "활성 프리셋",
                    value = activePresets.size.toString(),
                    accentColor = colors.accentText,
                    modifier = Modifier.weight(1f),
                    onClick = { quickFilter = HomeQuickFilter.ALL },
                )
                KpiMetricTile(
                    label = "점검 필요",
                    value = attentionPresets.size.toString(),
                    accentColor = if (attentionPresets.isNotEmpty()) semantic.warning else colors.contentTertiary,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        quickFilter = if (quickFilter == HomeQuickFilter.ATTENTION) {
                            HomeQuickFilter.ALL
                        } else {
                            HomeQuickFilter.ATTENTION
                        }
                    },
                )
                KpiMetricTile(
                    label = "오늘 실행",
                    value = todayRunsCount.toString(),
                    accentColor = semantic.success,
                    modifier = Modifier.weight(1f),
                    onClick = null,
                )
            }
        }

        // 2) Urgent Briefing Card
        item(key = "briefing_card") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                UrgentBriefingCard(
                    runtime = runtime,
                    liveRuntimeFlow = liveRuntimeFlow,
                    attentionCount = attentionPresets.size,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onLaunchActiveOverlay = { onLaunchOverlay(runtime.activeMode, runtime.activePresetId) },
                    onToggleClicking = onToggleClicking,
                    onHideOverlay = onHideOverlay,
                    onFilterAttention = { quickFilter = HomeQuickFilter.ATTENTION },
                )
            }
        }

        // 3) Quick Start Strip
        item(key = "section_workspaces") {
            IrisSectionHeader("빠른 시작", topPadding = spacing.lg)
        }
        item(key = "workspace_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                WorkspaceQuickTile(
                    mode = ClickMode.SINGLE,
                    subtitle = "${ClickEngineCalculator.resolveIntervalMs(state.singleConfig.intervalValue, state.singleConfig.intervalUnit)}ms",
                    onClick = { onOpenDetailWorkspace(ClickMode.SINGLE) },
                    modifier = Modifier.weight(1f),
                )
                WorkspaceQuickTile(
                    mode = ClickMode.MULTI,
                    subtitle = "${state.multiTargets.size}개 위치",
                    onClick = { onOpenDetailWorkspace(ClickMode.MULTI) },
                    modifier = Modifier.weight(1f),
                )
                WorkspaceQuickTile(
                    mode = ClickMode.SCENARIO,
                    subtitle = "${state.scenarioSteps.size}단계",
                    onClick = { onOpenDetailWorkspace(ClickMode.SCENARIO) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 4) Filter Chip Row
        item(key = "filter_chips") {
            Box(Modifier.padding(top = spacing.md, bottom = spacing.sm)) {
                IrisChipRow(contentPadding = PaddingValues(horizontal = spacing.md)) {
                    item(key = "sort_chip") {
                        IrisPopupMenuBox(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            menu = {
                                PresetSortMode.entries.forEach { mode ->
                                    IrisMenuItem(
                                        text = mode.label,
                                        checked = sortMode == mode,
                                        onClick = { sortMode = mode },
                                    )
                                }
                            },
                        ) {
                            IrisChip(
                                text = sortMode.label,
                                selected = false,
                                onClick = { sortMenuOpen = true },
                            )
                        }
                    }
                    item(key = "attention_chip") {
                        val cnt = attentionPresets.size
                        IrisChip(
                            text = if (cnt > 0) "점검 $cnt" else "점검",
                            selected = quickFilter == HomeQuickFilter.ATTENTION,
                            onClick = {
                                quickFilter = if (quickFilter == HomeQuickFilter.ATTENTION) {
                                    HomeQuickFilter.ALL
                                } else {
                                    HomeQuickFilter.ATTENTION
                                }
                            },
                        )
                    }
                    item(key = "pinned_chip") {
                        val cnt = activePresets.count { it.isPinned }
                        IrisChip(
                            text = if (cnt > 0) "고정 $cnt" else "고정",
                            selected = quickFilter == HomeQuickFilter.PINNED,
                            onClick = {
                                quickFilter = if (quickFilter == HomeQuickFilter.PINNED) {
                                    HomeQuickFilter.ALL
                                } else {
                                    HomeQuickFilter.PINNED
                                }
                            },
                        )
                    }
                    item(key = "group_chip") {
                        IrisChip(
                            text = "상태별 보기",
                            selected = groupByStatus,
                            onClick = { groupByStatus = !groupByStatus },
                        )
                    }
                    allTags.forEach { tag ->
                        item(key = "tag_$tag") {
                            IrisChip(
                                text = "#$tag",
                                selected = selectedTag == tag,
                                onClick = { selectedTag = if (selectedTag == tag) null else tag },
                            )
                        }
                    }
                }
            }
        }

        // 5) Preset Inbox List
        if (filteredPresets.isEmpty()) {
            item(key = "empty_presets") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    IrisEmptyStateCard(
                        icon = SolarIcons.Presets,
                        title = if (activePresets.isEmpty()) "저장된 프리셋이 없습니다" else "조건에 맞는 프리셋이 없습니다",
                        description = if (activePresets.isEmpty()) {
                            "하단 중앙 + 버튼으로 새 프리셋을 추가하거나 위 빠른 시작으로 바로 실행하세요."
                        } else {
                            "필터나 검색어를 초기화하면 전체 목록이 표시됩니다."
                        },
                        actionLabel = if (activePresets.isEmpty()) "새 프리셋 추가" else "필터 초기화",
                        onAction = {
                            if (activePresets.isEmpty()) {
                                onOpenQuickRegister()
                            } else {
                                onSearchQueryChange("")
                                quickFilter = HomeQuickFilter.ALL
                                selectedTag = null
                            }
                        },
                    )
                }
            }
        } else if (groupByStatus) {
            val groups = listOf(
                "실행 중" to filteredPresets.filter { runtime.isClicking && runtime.activePresetId == it.id },
                "점검 필요" to filteredPresets.filter {
                    !(runtime.isClicking && runtime.activePresetId == it.id) &&
                        ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled) != null
                },
                "고정됨" to filteredPresets.filter {
                    !(runtime.isClicking && runtime.activePresetId == it.id) &&
                        ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled) == null &&
                        it.isPinned
                },
                "대기 중" to filteredPresets.filter {
                    !(runtime.isClicking && runtime.activePresetId == it.id) &&
                        ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled) == null &&
                        !it.isPinned
                },
            ).filter { it.second.isNotEmpty() }

            groups.forEach { (groupTitle, itemsInGroup) ->
                val isCollapsed = collapsedGroups[groupTitle] == true
                item(key = "group_hdr_$groupTitle") {
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (isCollapsed) 0f else 90f,
                        animationSpec = motion.snappyFloat,
                        label = "groupChevron_$groupTitle",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.lg, vertical = spacing.xxs)
                            .irisPressable(
                                onClick = { collapsedGroups[groupTitle] = !isCollapsed },
                                shape = IrisDesign.shapes.sm,
                                pressedScale = 0.98f,
                                haptic = IrisHaptic.Tick,
                            )
                            .clip(IrisDesign.shapes.sm)
                            .padding(horizontal = spacing.xxs, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IrisText(text = groupTitle, style = IrisDesign.type.headline)
                            IrisStatusPill(
                                text = itemsInGroup.size.toString(),
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.contentSecondary,
                            )
                        }
                        IrisIcon(
                            imageVector = SolarIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.contentTertiary,
                            size = 18.dp,
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                }
                if (!isCollapsed) {
                    itemsIndexed(itemsInGroup, key = { _, it -> it.id }) { idx, preset ->
                        Box(
                            Modifier
                                .animateItem(placementSpec = motion.smoothIntOffset)
                                .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                        ) {
                            IrisStaggeredItem(index = idx) {
                                MacroPresetSwipeCard(
                                    preset = preset,
                                    isRunning = runtime.isClicking && runtime.activePresetId == preset.id,
                                    issueText = ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled),
                                    isSelected = preset.id in selectedIds,
                                    isMultiSelectActive = isMultiSelectActive,
                                    onCardClick = {
                                        if (isMultiSelectActive) onToggleSelect(preset.id)
                                        else onOpenDetailPreset(preset.id)
                                    },
                                    onLongClick = { onEnterMultiSelect(preset.id) },
                                    onCopyCode = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("macro_code", preset.shortCode))
                                        onFeedback("코드 ${preset.shortCode} 복사됨")
                                    },
                                    onCopyJson = {
                                        val exported = onExportPresetJson(preset.id, true)
                                        if (exported != null) {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("preset_json", exported))
                                            onFeedback("프리셋 JSON을 복사했습니다.")
                                        }
                                    },
                                    onTogglePin = {
                                        onTogglePin(preset.id)
                                        onFeedback(if (preset.isPinned) "고정을 해제했습니다." else "상단에 고정했습니다.")
                                    },
                                    onToggleArchive = {
                                        onToggleArchive(preset.id)
                                        onFeedback("보관함으로 이동했습니다.")
                                    },
                                    onSharePngCard = {
                                        val file = ShareCardGenerator.renderPresetSummaryPng(context, preset, colors.isDark)
                                        ShareCardGenerator.shareFile(context, file, "image/png", "요약 카드 공유")
                                    },
                                    onShareQr = {
                                        qrTarget = preset
                                        showQrDialog = true
                                    },
                                    onDelete = {
                                        deleteTarget = preset
                                        showDeleteDialog = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(filteredPresets, key = { _, it -> it.id }) { idx, preset ->
                Box(
                    Modifier
                        .animateItem(placementSpec = motion.smoothIntOffset)
                        .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                ) {
                    IrisStaggeredItem(index = idx) {
                        MacroPresetSwipeCard(
                            preset = preset,
                            isRunning = runtime.isClicking && runtime.activePresetId == preset.id,
                            issueText = ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled),
                            isSelected = preset.id in selectedIds,
                            isMultiSelectActive = isMultiSelectActive,
                            onCardClick = {
                                if (isMultiSelectActive) onToggleSelect(preset.id)
                                else onOpenDetailPreset(preset.id)
                            },
                            onLongClick = { onEnterMultiSelect(preset.id) },
                            onCopyCode = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("macro_code", preset.shortCode))
                                onFeedback("코드 ${preset.shortCode} 복사됨")
                            },
                            onCopyJson = {
                                val exported = onExportPresetJson(preset.id, true)
                                if (exported != null) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("preset_json", exported))
                                    onFeedback("프리셋 JSON을 복사했습니다.")
                                }
                            },
                            onTogglePin = {
                                onTogglePin(preset.id)
                                onFeedback(if (preset.isPinned) "고정을 해제했습니다." else "상단에 고정했습니다.")
                            },
                            onToggleArchive = {
                                onToggleArchive(preset.id)
                                onFeedback("보관함으로 이동했습니다.")
                            },
                            onSharePngCard = {
                                val file = ShareCardGenerator.renderPresetSummaryPng(context, preset, colors.isDark)
                                ShareCardGenerator.shareFile(context, file, "image/png", "요약 카드 공유")
                            },
                            onShareQr = {
                                qrTarget = preset
                                showQrDialog = true
                            },
                            onDelete = {
                                deleteTarget = preset
                                showDeleteDialog = true
                            },
                        )
                    }
                }
            }
        }
    }

    IrisDialog(
        visible = showDeleteDialog,
        onDismissRequest = { showDeleteDialog = false },
        title = "프리셋 삭제",
        message = deleteTarget?.let { "'${it.name}'을(를) 삭제합니다. 삭제 전 자동 백업에서 복원할 수 있습니다." },
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            deleteTarget?.let {
                onDeletePreset(it.id)
                onFeedback("프리셋을 삭제했습니다.")
            }
            showDeleteDialog = false
        },
    )

    QrShareDialog(
        visible = showQrDialog,
        preset = qrTarget,
        fullJson = qrTarget?.let { onExportPresetJson(it.id, true).orEmpty() }.orEmpty(),
        compactJson = qrTarget?.let { onExportPresetJson(it.id, false).orEmpty() }.orEmpty(),
        onDismiss = { showQrDialog = false },
        onFeedback = onFeedback,
    )
}

@Composable
private fun KpiMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    IrisContainerCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(spacing.sm),
    ) {
        IrisText(
            text = label,
            style = IrisDesign.type.caption,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(spacing.xs))
        IrisOdometerText(
            text = value,
            style = IrisDesign.type.numericDisplay,
            color = accentColor,
        )
    }
}

@Composable
private fun UrgentBriefingCard(
    runtime: OverlayRuntimeState,
    liveRuntimeFlow: StateFlow<OverlayRuntimeState>,
    attentionCount: Int,
    onOpenAccessibilitySettings: () -> Unit,
    onLaunchActiveOverlay: () -> Unit,
    onToggleClicking: () -> Unit,
    onHideOverlay: () -> Unit,
    onFilterAttention: () -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val briefingKey = when {
        runtime.isOverlayVisible -> "overlay"
        !runtime.isAccessibilityEnabled -> "permission"
        attentionCount > 0 -> "attention"
        else -> "ready"
    }

    AnimatedContent(
        targetState = briefingKey,
        transitionSpec = { motion.stateTransition() },
        label = "briefingState",
    ) { stateKey ->
        when (stateKey) {
            "overlay" -> {
                IrisHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(motion.smoothIntSize),
                    containerColor = if (runtime.isClicking) surfaces.actionStartSoft else surfaces.surfaceBase,
                    glowColor = if (runtime.isClicking) surfaces.actionStart else null,
                    borderColor = if (runtime.isClicking) surfaces.actionStart.copy(alpha = 0.45f) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            IrisStatusPill(
                                text = if (runtime.isClicking) "실행 중" else "오버레이 대기",
                                containerColor = if (runtime.isClicking) surfaces.actionStart else colors.surfaceVariant,
                                contentColor = if (runtime.isClicking) colors.onAccent else colors.contentSecondary,
                                dotColor = if (runtime.isClicking) colors.onAccent else colors.contentTertiary,
                            )
                            val liveRuntime by liveRuntimeFlow.collectAsStateWithLifecycle()
                            IrisText(
                                text = "${runtime.activeMode.uiTitle()} · ${ReportCalculator.formatDuration(liveRuntime.elapsedMs)} · ${liveRuntime.clickCount}회",
                                style = IrisDesign.type.numericBodySmall,
                                color = colors.content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            IrisCompactButton(
                                text = if (runtime.isClicking) "일시정지" else "시작",
                                isPrimary = true,
                                containerColor = if (runtime.isClicking) surfaces.actionWarning else surfaces.actionStart,
                                onClick = onToggleClicking,
                            )
                            IrisCompactButton(
                                text = "닫기",
                                onClick = onHideOverlay,
                            )
                        }
                    }
                }
            }
            "permission" -> {
                IrisHeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = surfaces.actionWarningSoft,
                    glowColor = surfaces.actionWarning,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisIconTile(
                            icon = SolarIcons.Warning,
                            color = surfaces.actionWarning,
                            size = 40.dp,
                            shape = IrisDesign.shapes.xs,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            IrisText(
                                text = "접근성 권한이 꺼져 있습니다",
                                style = IrisDesign.type.headline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = "설정에서 권한을 켜주세요.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = "권한 설정",
                            isPrimary = true,
                            containerColor = surfaces.actionWarning,
                            onClick = onOpenAccessibilitySettings,
                        )
                    }
                }
            }
            "attention" -> {
                IrisHeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = surfaces.actionWarning.copy(alpha = 0.4f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            IrisText(
                                text = "점검이 필요한 프리셋 ${attentionCount}개",
                                style = IrisDesign.type.numericHeadline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = "감지 이미지나 시나리오 단계를 확인해 주세요.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = "확인하기",
                            containerColor = surfaces.actionWarningSoft,
                            contentColor = surfaces.actionWarning,
                            onClick = onFilterAttention,
                        )
                    }
                }
            }
            else -> {
                IrisHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            IrisText(
                                text = "오버레이 실행 준비 완료",
                                style = IrisDesign.type.headline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = "최근 방식: ${runtime.activeMode.uiTitle()}",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = "실행",
                            leadingIcon = SolarIcons.Play,
                            isPrimary = true,
                            containerColor = surfaces.actionStart,
                            onClick = onLaunchActiveOverlay,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceQuickTile(
    mode: ClickMode,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val (icon, tileColor) = modeVisual(mode)
    IrisContainerCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(spacing.sm),
    ) {
        IrisIconTile(icon = icon, color = tileColor, size = 32.dp, shape = IrisDesign.shapes.xs)
        Spacer(Modifier.height(spacing.xs))
        IrisText(text = mode.uiTitle(), style = IrisDesign.type.headline, maxLines = 1)
        IrisText(
            text = subtitle,
            style = IrisDesign.type.numericCaption,
            color = colors.contentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun modeVisual(mode: ClickMode): Pair<ImageVector, Color> {
    val surfaces = IrisDesign.surfaces
    return when (mode) {
        ClickMode.SINGLE -> SolarIcons.SingleTarget to surfaces.modeSingle
        ClickMode.MULTI -> SolarIcons.MultiTarget to surfaces.modeMulti
        ClickMode.SCENARIO -> SolarIcons.Scenario to surfaces.modeScenario
    }
}

@Composable
fun modeSoftColor(mode: ClickMode): Color {
    val surfaces = IrisDesign.surfaces
    return when (mode) {
        ClickMode.SINGLE -> surfaces.modeSingleSoft
        ClickMode.MULTI -> surfaces.modeMultiSoft
        ClickMode.SCENARIO -> surfaces.modeScenarioSoft
    }
}

@Composable
private fun MacroPresetSwipeCard(
    preset: ClickPreset,
    isRunning: Boolean,
    issueText: String?,
    isSelected: Boolean,
    isMultiSelectActive: Boolean,
    onCardClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopyCode: () -> Unit,
    onCopyJson: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onSharePngCard: () -> Unit,
    onShareQr: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val semantic = rememberAppSemanticColors()
    val motion = IrisTheme.motion
    val spacing = IrisDesign.spacing
    val haptics = LocalColorOSHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val swipeOffset = remember { Animatable(0f) }
    val thresholdPx = with(density) { 84.dp.toPx() }
    val maxSwipePx = with(density) { 116.dp.toPx() }
    var thresholdFired by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val (modeIcon, modeColor) = modeVisual(preset.mode)
    val intervalMs = ClickEngineCalculator.resolveIntervalMs(preset.timing.intervalValue, preset.timing.intervalUnit)

    val swipeRatio = (abs(swipeOffset.value) / thresholdPx).coerceIn(0f, 1.2f)
    val iconScale by animateFloatAsState(
        targetValue = if (swipeRatio >= 1f) 1.18f else 0.84f + 0.16f * swipeRatio,
        animationSpec = motion.press,
        label = "swipeIconScale",
    )

    val cardShape = IrisDesign.shapes.lg

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape),
    ) {
        if (abs(swipeOffset.value) > 4f) {
            val isRightSwipe = swipeOffset.value > 0f
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (isRightSwipe) semantic.accentSoft else semantic.warningSoft)
                    .padding(horizontal = spacing.lg),
                contentAlignment = if (isRightSwipe) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                ) {
                    IrisIcon(
                        imageVector = if (isRightSwipe) SolarIcons.Pin else SolarIcons.Archive,
                        contentDescription = null,
                        tint = if (isRightSwipe) colors.accentText else semantic.warning,
                        size = 20.dp,
                    )
                    IrisText(
                        text = if (isRightSwipe) (if (preset.isPinned) "고정 해제" else "고정") else "보관",
                        style = IrisTheme.typography.chip,
                        color = if (isRightSwipe) colors.accentText else semantic.warning,
                    )
                }
            }
        }

        val borderMod = when {
            isSelected -> Modifier.border(1.5.dp, colors.accent, cardShape)
            isRunning -> Modifier.border(1.2.dp, surfaces.actionStart.copy(alpha = 0.55f), cardShape)
            issueText != null -> Modifier.border(1.dp, surfaces.actionWarning.copy(alpha = 0.4f), cardShape)
            else -> Modifier.border(0.5.dp, surfaces.hairline, cardShape)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                .irisPressable(
                    onClick = onCardClick,
                    onLongClick = onLongClick,
                    shape = cardShape,
                    pressedScale = 0.985f,
                    haptic = IrisHaptic.Tick,
                    longClickHaptic = IrisHaptic.LongPress,
                )
                .clip(cardShape)
                .background(if (isSelected) semantic.accentSoft else surfaces.surfaceBase, cardShape)
                .then(borderMod)
                .then(
                    if (!isMultiSelectActive) {
                        Modifier.pointerInput(preset.id, preset.isPinned) {
                            detectHorizontalDragGestures(
                                onDragStart = { thresholdFired = false },
                                onHorizontalDrag = { _, dragAmount ->
                                    val next = (swipeOffset.value + dragAmount).coerceIn(-maxSwipePx, maxSwipePx)
                                    scope.launch { swipeOffset.snapTo(next) }
                                    val crossed = abs(next) >= thresholdPx
                                    if (crossed && !thresholdFired) {
                                        thresholdFired = true
                                        haptics.perform(IrisHaptic.Selection)
                                    } else if (!crossed) {
                                        thresholdFired = false
                                    }
                                },
                                onDragEnd = {
                                    val finalOffset = swipeOffset.value
                                    scope.launch {
                                        swipeOffset.animateTo(0f, animationSpec = motion.indicator)
                                    }
                                    if (finalOffset >= thresholdPx) onTogglePin()
                                    else if (finalOffset <= -thresholdPx) onToggleArchive()
                                },
                                onDragCancel = {
                                    scope.launch {
                                        swipeOffset.animateTo(0f, animationSpec = motion.indicator)
                                    }
                                },
                            )
                        }
                    } else Modifier,
                )
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisIconTile(
                icon = if (isSelected) SolarIcons.Check else modeIcon,
                color = if (isSelected) colors.accent else modeColor,
                size = 44.dp,
                shape = IrisDesign.shapes.xs,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    if (preset.isPinned) {
                        IrisIcon(
                            imageVector = SolarIcons.Pin,
                            contentDescription = "고정됨",
                            tint = colors.accentText,
                            size = 13.dp,
                        )
                    }
                    IrisText(
                        text = preset.name,
                        style = IrisDesign.type.headline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    IrisText(
                        text = preset.shortCode.ifBlank { ReportCalculator.generateShortCode(preset.id, preset.mode) },
                        style = IrisDesign.type.numericCaption,
                        color = colors.contentTertiary,
                        maxLines = 1,
                    )
                    if (!isMultiSelectActive) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .irisPressable(
                                    onClick = onCopyCode,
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
                    IrisText(
                        text = "· ${intervalMs}ms",
                        style = IrisDesign.type.numericCaption,
                        color = colors.contentSecondary,
                        maxLines = 1,
                    )
                    if (preset.runCount > 0) {
                        IrisText(
                            text = "· ${preset.runCount}회",
                            style = IrisDesign.type.numericCaption,
                            color = colors.contentTertiary,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    when {
                        isRunning -> IrisStatusPill(
                            text = "실행 중",
                            containerColor = surfaces.actionStartSoft,
                            contentColor = surfaces.actionStart,
                            dotColor = surfaces.actionStart,
                        )
                        issueText != null -> IrisStatusPill(
                            text = issueText,
                            containerColor = semantic.warningSoft,
                            contentColor = semantic.warning,
                            dotColor = semantic.warning,
                        )
                        else -> IrisStatusPill(
                            text = "준비됨",
                            containerColor = semantic.successSoft,
                            contentColor = semantic.success,
                        )
                    }
                    preset.tags.take(2).forEach { tag ->
                        IrisStatusPill(
                            text = "#$tag",
                            containerColor = colors.surfaceVariant,
                            contentColor = colors.contentSecondary,
                        )
                    }
                }
            }

            if (!isMultiSelectActive) {
                IrisPopupMenuBox(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    menu = {
                        IrisMenuItem("코드 복사", onClick = onCopyCode, icon = SolarIcons.Copy)
                        IrisMenuItem("JSON 복사", onClick = onCopyJson, icon = SolarIcons.Paste)
                        IrisMenuItem(
                            if (preset.isPinned) "고정 해제" else "상단 고정",
                            onClick = onTogglePin,
                            icon = SolarIcons.Pin,
                        )
                        IrisMenuItem("보관함으로 이동", onClick = onToggleArchive, icon = SolarIcons.Archive)
                        IrisMenuDivider()
                        IrisMenuItem("PNG 요약 카드 공유", onClick = onSharePngCard, icon = SolarIcons.ImageCard)
                        IrisMenuItem("QR 코드 공유", onClick = onShareQr, icon = SolarIcons.QrCode)
                        IrisMenuDivider()
                        IrisMenuItem("삭제", onClick = onDelete, icon = SolarIcons.Trash, destructive = true)
                    },
                ) {
                    IrisIconButton(
                        icon = SolarIcons.More,
                        onClick = { menuOpen = true },
                        contentDescription = "더보기",
                        style = IconButtonStyle.Plain,
                        size = 36.dp,
                        tint = colors.contentSecondary,
                    )
                }
            }
        }
    }
}
