package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.OdometerText
import com.xitora.autoclicker.ui.components.tora.ToraAnchoredMenuBox
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraEmptyState
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraMenuItem
import com.xitora.autoclicker.ui.components.tora.ToraPullToRefresh
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.DuotoneIconSpec
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraMotion
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll
import com.xitora.autoclicker.ui.theme.toraPressScale
import com.xitora.autoclicker.util.ShareCardGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PresetSortMode(val label: String) {
    LATEST("최신 등록순"),
    MOST_RUN("실행 많은 순"),
    NAME("이름순")
}

private enum class HomeQuickFilter {
    ALL,
    ATTENTION,
    PINNED
}

@Composable
fun HomeScreen(
    state: AutoClickerDataState,
    runtime: OverlayRuntimeState,
    executionRuns: List<ExecutionRunRecord>,
    scrollToTopTrigger: Int,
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
    onOpenSettings: () -> Unit,
    onOpenTouchTest: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenQuickRegister: () -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetJson: (String, Boolean) -> String?,
    onRefresh: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var isRefreshing by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var toolsMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(PresetSortMode.LATEST) }
    var quickFilter by remember { mutableStateOf(HomeQuickFilter.ALL) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var groupByStatus by remember { mutableStateOf(false) }

    var pendingDeletePreset by remember { mutableStateOf<ClickPreset?>(null) }
    var qrPreset by remember { mutableStateOf<ClickPreset?>(null) }

    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    // Scroll to top & expand CollapsingTopBar when active tab is re-tapped
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val collapsedFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 160f).coerceIn(0f, 1f)
        }
    }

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

    val filteredPresets = remember(activePresets, searchQuery, sortMode, quickFilter, selectedTag, runtime.isAccessibilityEnabled) {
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
                        PresetSortMode.MOST_RUN -> compareByDescending<ClickPreset> { it.runCount }.thenByDescending { it.lastRunAtMs ?: 0L }
                        PresetSortMode.NAME -> compareBy { it.name.lowercase() }
                    }
                )
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "매크로",
            subtitle = if (runtime.isAccessibilityEnabled) "접근성 준비됨" else "접근성 권한 필요",
            collapsedFraction = collapsedFraction,
            actions = {
                ToraIconButton(
                    icon = ToraIcons.Search,
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) {
                            searchQuery = ""
                            focusManager.clearFocus()
                        }
                    },
                    tint = if (searchExpanded) colors.brand else colors.textPrimary,
                    contentDescription = "검색"
                )
                ToraAnchoredMenuBox(
                    expanded = toolsMenuOpen,
                    onDismissRequest = { toolsMenuOpen = false },
                    items = listOf(
                        ToraMenuItem(
                            label = "터치 테스트",
                            subtitle = "반응 속도·좌표 확인",
                            icon = ToraIcons.Touch,
                            onClick = onOpenTouchTest
                        ),
                        ToraMenuItem(
                            label = "권한 가이드",
                            subtitle = "접근성·배터리 최적화 설정",
                            icon = ToraIcons.Shield,
                            onClick = onOpenGuide
                        )
                    )
                ) {
                    ToraIconButton(
                        icon = ToraIcons.Tools,
                        onClick = { toolsMenuOpen = true },
                        contentDescription = "빠른 도구"
                    )
                }
                ToraIconButton(
                    icon = ToraIcons.Settings,
                    onClick = onOpenSettings,
                    contentDescription = "설정"
                )
            }
        )

        // Expandable search bar
        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.canvas)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                ToraTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "이름, 코드(AC-1234), #태그 검색",
                    leadingIcon = ToraIcons.Search,
                    trailingContent = if (searchQuery.isNotEmpty()) {
                        {
                            ToraIconButton(
                                icon = ToraIcons.Close,
                                size = 28.dp,
                                iconSize = 16.dp,
                                onClick = { searchQuery = "" }
                            )
                        }
                    } else null
                )
            }
        }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1) 3-column KPI strip
                item(key = "kpi_strip") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricTile(
                            label = "활성 매크로",
                            value = activePresets.size.toString(),
                            accentColor = colors.brand,
                            modifier = Modifier.weight(1f),
                            onClick = { quickFilter = HomeQuickFilter.ALL }
                        )
                        KpiMetricTile(
                            label = "주의 필요",
                            value = attentionPresets.size.toString(),
                            accentColor = if (attentionPresets.isNotEmpty()) colors.warning else colors.textTertiary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                quickFilter = if (quickFilter == HomeQuickFilter.ATTENTION) {
                                    HomeQuickFilter.ALL
                                } else {
                                    HomeQuickFilter.ATTENTION
                                }
                            }
                        )
                        KpiMetricTile(
                            label = "오늘 실행",
                            value = todayRunsCount.toString(),
                            accentColor = colors.success,
                            modifier = Modifier.weight(1f),
                            onClick = null
                        )
                    }
                }

                // 2) Today / Urgent Briefing Card
                item(key = "briefing_card") {
                    UrgentBriefingCard(
                        runtime = runtime,
                        attentionCount = attentionPresets.size,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onLaunchActiveOverlay = { onLaunchOverlay(runtime.activeMode, runtime.activePresetId) },
                        onToggleClicking = onToggleClicking,
                        onHideOverlay = onHideOverlay,
                        onFilterAttention = { quickFilter = HomeQuickFilter.ATTENTION }
                    )
                }

                // 3) Quick Default Workspace Strip (always available even when preset list is empty)
                item(key = "workspace_strip") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BasicText(
                            text = "기본 워크스페이스",
                            style = ToraTheme.typography.labelMedium.copy(color = colors.textTertiary)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WorkspaceQuickTile(
                                mode = ClickMode.SINGLE,
                                subtitle = "${ClickEngineCalculator.resolveIntervalMs(state.singleConfig.intervalValue, state.singleConfig.intervalUnit)}ms",
                                onClick = { onOpenDetailWorkspace(ClickMode.SINGLE) },
                                modifier = Modifier.weight(1f)
                            )
                            WorkspaceQuickTile(
                                mode = ClickMode.MULTI,
                                subtitle = "${state.multiTargets.size}타겟",
                                onClick = { onOpenDetailWorkspace(ClickMode.MULTI) },
                                modifier = Modifier.weight(1f)
                            )
                            WorkspaceQuickTile(
                                mode = ClickMode.SCENARIO,
                                subtitle = "${state.scenarioSteps.size}단계",
                                onClick = { onOpenDetailWorkspace(ClickMode.SCENARIO) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 4) Filter Chip Row
                item(key = "filter_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToraAnchoredMenuBox(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            items = PresetSortMode.entries.map { mode ->
                                ToraMenuItem(
                                    label = mode.label,
                                    isSelected = sortMode == mode,
                                    icon = if (sortMode == mode) ToraIcons.Check else null,
                                    onClick = { sortMode = mode }
                                )
                            }
                        ) {
                            ToraChip(
                                label = sortMode.label,
                                selected = false,
                                leadingIcon = ToraIcons.Sort,
                                onClick = { sortMenuOpen = true }
                            )
                        }
                        ToraChip(
                            label = "주의",
                            selected = quickFilter == HomeQuickFilter.ATTENTION,
                            count = attentionPresets.size,
                            onClick = {
                                quickFilter = if (quickFilter == HomeQuickFilter.ATTENTION) HomeQuickFilter.ALL else HomeQuickFilter.ATTENTION
                            }
                        )
                        ToraChip(
                            label = "고정",
                            selected = quickFilter == HomeQuickFilter.PINNED,
                            count = activePresets.count { it.isPinned },
                            onClick = {
                                quickFilter = if (quickFilter == HomeQuickFilter.PINNED) HomeQuickFilter.ALL else HomeQuickFilter.PINNED
                            }
                        )
                        ToraChip(
                            label = "상태별 묶기",
                            selected = groupByStatus,
                            leadingIcon = ToraIcons.Layers,
                            onClick = { groupByStatus = !groupByStatus }
                        )
                        allTags.forEach { tag ->
                            ToraChip(
                                label = "#$tag",
                                selected = selectedTag == tag,
                                onClick = { selectedTag = if (selectedTag == tag) null else tag }
                            )
                        }
                    }
                }

                // 5) Preset Inbox List
                if (filteredPresets.isEmpty()) {
                    item(key = "empty_presets") {
                        ToraCard(modifier = Modifier.fillMaxWidth()) {
                            ToraEmptyState(
                                icon = ToraIcons.FolderOpen,
                                title = if (activePresets.isEmpty()) "저장된 프리셋이 없습니다" else "조건에 맞는 프리셋이 없습니다",
                                description = if (activePresets.isEmpty()) {
                                    "하단 + 버튼으로 새 매크로를 빠르게 등록하거나 위 기본 워크스페이스를 바로 실행하세요."
                                } else {
                                    "필터나 검색어를 초기화하면 전체 목록이 표시됩니다."
                                },
                                actionLabel = if (activePresets.isEmpty()) "빠른 등록 열기" else "필터 초기화",
                                onAction = {
                                    if (activePresets.isEmpty()) {
                                        onOpenQuickRegister()
                                    } else {
                                        searchQuery = ""
                                        quickFilter = HomeQuickFilter.ALL
                                        selectedTag = null
                                    }
                                }
                            )
                        }
                    }
                } else if (groupByStatus) {
                    val groups = listOf(
                        "실행 중" to filteredPresets.filter { runtime.isClicking && runtime.activePresetId == it.id },
                        "주의 필요" to filteredPresets.filter {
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
                        }
                    ).filter { it.second.isNotEmpty() }

                    groups.forEach { (groupTitle, itemsInGroup) ->
                        val isCollapsed = collapsedGroups[groupTitle] == true
                        item(key = "group_hdr_$groupTitle") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { collapsedGroups[groupTitle] = !isCollapsed }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BasicText(
                                        text = groupTitle,
                                        style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                    )
                                    ToraBadge(
                                        text = itemsInGroup.size.toString(),
                                        backgroundColor = colors.neutralSoft,
                                        contentColor = colors.onNeutralSoft
                                    )
                                }
                                ToraDuotoneIcon(
                                    icon = ToraIcons.ChevronRight,
                                    tint = colors.textTertiary,
                                    size = 18.dp,
                                    modifier = Modifier.graphicsLayer { rotationZ = if (isCollapsed) 0f else 90f }
                                )
                            }
                        }
                        if (!isCollapsed) {
                            items(itemsInGroup, key = { it.id }) { preset ->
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
                                    onShareQr = { qrPreset = preset },
                                    onDelete = { pendingDeletePreset = preset }
                                )
                            }
                        }
                    }
                } else {
                    items(filteredPresets, key = { it.id }) { preset ->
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
                            onShareQr = { qrPreset = preset },
                            onDelete = { pendingDeletePreset = preset }
                        )
                    }
                }
            }
        }
    }

    pendingDeletePreset?.let { preset ->
        ConfirmActionDialog(
            title = "프리셋 삭제",
            message = "'${preset.name}'을(를) 삭제합니다. 삭제 전 자동 스냅샷에서 복원할 수 있습니다.",
            confirmText = "삭제",
            isDestructive = true,
            onConfirm = {
                onDeletePreset(preset.id)
                onFeedback("프리셋을 삭제했습니다.")
            },
            onDismiss = { pendingDeletePreset = null }
        )
    }

    qrPreset?.let { preset ->
        val fullJson = onExportPresetJson(preset.id, true).orEmpty()
        val compactJson = onExportPresetJson(preset.id, false).orEmpty()
        QrShareDialog(
            preset = preset,
            fullJson = fullJson,
            compactJson = compactJson,
            onDismiss = { qrPreset = null },
            onFeedback = onFeedback
        )
    }
}

@Composable
private fun KpiMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?
) {
    val colors = ToraTheme.colors
    ToraCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        BasicText(
            text = label,
            style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary),
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        OdometerText(
            text = value,
            style = ToraTheme.typography.metricLarge,
            color = accentColor
        )
    }
}

@Composable
private fun UrgentBriefingCard(
    runtime: OverlayRuntimeState,
    attentionCount: Int,
    onOpenAccessibilitySettings: () -> Unit,
    onLaunchActiveOverlay: () -> Unit,
    onToggleClicking: () -> Unit,
    onHideOverlay: () -> Unit,
    onFilterAttention: () -> Unit
) {
    val colors = ToraTheme.colors
    when {
        runtime.isOverlayVisible -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                backgroundColor = if (runtime.isClicking) colors.activeSoft else colors.surface,
                borderColor = if (runtime.isClicking) colors.brand.copy(alpha = 0.35f) else colors.border
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        ToraBadge(
                            text = if (runtime.isClicking) "실행 중" else "오버레이 대기",
                            backgroundColor = if (runtime.isClicking) colors.brand else colors.neutralSoft,
                            contentColor = if (runtime.isClicking) colors.onBrand else colors.onNeutralSoft
                        )
                        Spacer(Modifier.height(6.dp))
                        BasicText(
                            text = "${runtime.activeMode.label}  ·  ${ReportCalculator.formatDuration(runtime.elapsedMs)}  ·  ${runtime.clickCount}회",
                            style = ToraTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToraButton(
                            text = if (runtime.isClicking) "일시정지" else "시작",
                            style = ToraButtonStyle.PRIMARY,
                            height = 36.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = onToggleClicking
                        )
                        ToraButton(
                            text = "닫기",
                            style = ToraButtonStyle.SECONDARY,
                            height = 36.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            onClick = onHideOverlay
                        )
                    }
                }
            }
        }
        !runtime.isAccessibilityEnabled -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.warningSoft,
                borderColor = colors.warning.copy(alpha = 0.30f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.warning.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ToraDuotoneIcon(
                            icon = ToraIcons.Warning,
                            tint = colors.onWarningSoft,
                            size = 20.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = "접근성 권한이 꺼져 있습니다",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.onWarningSoft)
                        )
                        BasicText(
                            text = "자동 클릭 오버레이를 사용하려면 설정에서 권한을 켜주세요.",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.onWarningSoft.copy(alpha = 0.85f))
                        )
                    }
                    ToraButton(
                        text = "열기",
                        style = ToraButtonStyle.PRIMARY,
                        height = 36.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        onClick = onOpenAccessibilitySettings
                    )
                }
            }
        }
        attentionCount > 0 -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.surface,
                borderColor = colors.warning.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = "점검이 필요한 매크로 ${attentionCount}개",
                            style = ToraTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        BasicText(
                            text = "감지 이미지 또는 시나리오 단계를 확인해 주세요.",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                    ToraButton(
                        text = "보기",
                        style = ToraButtonStyle.TONAL,
                        height = 36.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        onClick = onFilterAttention
                    )
                }
            }
        }
        else -> {
            ToraCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.surface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = "오버레이 실행 준비 완료",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        BasicText(
                            text = "최근 모드: ${runtime.activeMode.label}",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                    ToraButton(
                        text = "실행",
                        icon = ToraIcons.Play,
                        style = ToraButtonStyle.PRIMARY,
                        height = 38.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        onClick = onLaunchActiveOverlay
                    )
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
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    val (icon, tint, softBg) = modeVisual(mode)
    ToraCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        onClick = onClick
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
        Spacer(Modifier.height(8.dp))
        BasicText(
            text = mode.shortLabel,
            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary),
            maxLines = 1
        )
        BasicText(
            text = subtitle,
            style = ToraTheme.typography.labelSmall.copy(
                color = colors.textTertiary,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
    }
}

@Composable
fun modeVisual(mode: ClickMode): Triple<DuotoneIconSpec, Color, Color> {
    val colors = ToraTheme.colors
    return when (mode) {
        ClickMode.SINGLE -> Triple(ToraIcons.SingleTarget, colors.onBrandSoft, colors.brandSoft)
        ClickMode.MULTI -> Triple(ToraIcons.MultiTarget, colors.onWarningSoft, colors.warningSoft)
        ClickMode.SCENARIO -> Triple(ToraIcons.Scenario, colors.onSuccessSoft, colors.successSoft)
    }
}

@OptIn(ExperimentalFoundationApi::class)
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
    onDelete: () -> Unit
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val swipeOffset = remember { Animatable(0f) }
    val thresholdPx = with(density) { 84.dp.toPx() }
    val maxSwipePx = with(density) { 116.dp.toPx() }
    var thresholdFired by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val (modeIcon, modeTint, modeSoftBg) = modeVisual(preset.mode)
    val intervalMs = ClickEngineCalculator.resolveIntervalMs(preset.timing.intervalValue, preset.timing.intervalUnit)

    val swipeRatio = (abs(swipeOffset.value) / thresholdPx).coerceIn(0f, 1.2f)
    val iconScale by animateFloatAsState(
        targetValue = if (swipeRatio >= 1f) 1.18f else 0.84f + 0.16f * swipeRatio,
        animationSpec = ToraMotion.PressSpring,
        label = "swipeIconScale"
    )

    val cardShape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
    ) {
        // Swipe background reveals
        if (abs(swipeOffset.value) > 4f) {
            val isRightSwipe = swipeOffset.value > 0f
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(if (isRightSwipe) colors.brandSoft else colors.warningSoft)
                    .padding(horizontal = 22.dp),
                contentAlignment = if (isRightSwipe) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                ) {
                    ToraDuotoneIcon(
                        icon = if (isRightSwipe) ToraIcons.Pin else ToraIcons.Archive,
                        tint = if (isRightSwipe) colors.onBrandSoft else colors.onWarningSoft,
                        size = 20.dp
                    )
                    BasicText(
                        text = if (isRightSwipe) (if (preset.isPinned) "고정 해제" else "고정") else "보관",
                        style = ToraTheme.typography.labelLarge.copy(
                            color = if (isRightSwipe) colors.onBrandSoft else colors.onWarningSoft
                        )
                    )
                }
            }
        }

        val borderCol = when {
            isSelected -> colors.brand
            isRunning -> colors.brand.copy(alpha = 0.5f)
            issueText != null -> colors.warning.copy(alpha = 0.35f)
            else -> colors.border
        }

        val interactionSource = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
                .toraPressScale(interactionSource, targetScale = 0.98f)
                .clip(cardShape)
                .background(if (isSelected) colors.brandSoft else colors.surface, cardShape)
                .border(if (isSelected) 1.5.dp else 1.dp, borderCol, cardShape)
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
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (!crossed) {
                                        thresholdFired = false
                                    }
                                },
                                onDragEnd = {
                                    val finalOffset = swipeOffset.value
                                    scope.launch {
                                        swipeOffset.animateTo(0f, animationSpec = ToraMotion.SnappySpring)
                                    }
                                    if (finalOffset >= thresholdPx) onTogglePin()
                                    else if (finalOffset <= -thresholdPx) onToggleArchive()
                                },
                                onDragCancel = {
                                    scope.launch {
                                        swipeOffset.animateTo(0f, animationSpec = ToraMotion.SnappySpring)
                                    }
                                }
                            )
                        }
                    } else Modifier
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onCardClick,
                    onLongClick = onLongClick
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Avatar / Multi-Select Checkmark
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) colors.brand else modeSoftBg),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    ToraDuotoneIcon(
                        icon = ToraIcons.Check,
                        tint = colors.onBrand,
                        size = 20.dp
                    )
                } else {
                    ToraDuotoneIcon(
                        icon = modeIcon,
                        tint = modeTint,
                        size = 22.dp
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (preset.isPinned) {
                        ToraDuotoneIcon(
                            icon = ToraIcons.Pin,
                            tint = colors.brand,
                            size = 13.dp
                        )
                    }
                    BasicText(
                        text = preset.name,
                        style = ToraTheme.typography.titleMedium.copy(color = colors.textPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                // Formatted code + strictly icon-scoped one-tap Copy hitbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BasicText(
                        text = preset.shortCode.ifBlank { ReportCalculator.generateShortCode(preset.id, preset.mode) },
                        style = ToraTheme.typography.code.copy(color = colors.textTertiary),
                        maxLines = 1
                    )
                    if (!isMultiSelectActive) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCopyCode
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            ToraDuotoneIcon(
                                icon = ToraIcons.Copy,
                                tint = colors.textTertiary,
                                size = 14.dp,
                                contentDescription = "코드 복사"
                            )
                        }
                    }
                    BasicText(
                        text = "· ${intervalMs}ms",
                        style = ToraTheme.typography.code.copy(color = colors.textSecondary),
                        maxLines = 1
                    )
                    if (preset.runCount > 0) {
                        BasicText(
                            text = "· ${preset.runCount}회",
                            style = ToraTheme.typography.code.copy(color = colors.textTertiary),
                            maxLines = 1
                        )
                    }
                }

                // Status badge & tags row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 1.dp)
                ) {
                    when {
                        isRunning -> ToraBadge(
                            text = "실행 중",
                            backgroundColor = colors.brandSoft,
                            contentColor = colors.onBrandSoft,
                            dotColor = colors.brand
                        )
                        issueText != null -> ToraBadge(
                            text = issueText,
                            backgroundColor = colors.warningSoft,
                            contentColor = colors.onWarningSoft,
                            dotColor = colors.warning
                        )
                        else -> ToraBadge(
                            text = "준비됨",
                            backgroundColor = colors.successSoft,
                            contentColor = colors.onSuccessSoft
                        )
                    }
                    preset.tags.take(2).forEach { tag ->
                        ToraBadge(
                            text = "#$tag",
                            backgroundColor = colors.neutralSoft,
                            contentColor = colors.onNeutralSoft
                        )
                    }
                }
            }

            if (!isMultiSelectActive) {
                ToraAnchoredMenuBox(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    items = listOf(
                        ToraMenuItem("코드 복사", ToraIcons.Copy, onClick = onCopyCode),
                        ToraMenuItem("JSON 복사", ToraIcons.Paste, onClick = onCopyJson),
                        ToraMenuItem(
                            if (preset.isPinned) "고정 해제" else "상단 고정",
                            ToraIcons.Pin,
                            onClick = onTogglePin
                        ),
                        ToraMenuItem("보관함으로 이동", ToraIcons.Archive, onClick = onToggleArchive),
                        ToraMenuItem("PNG 요약 카드 공유", ToraIcons.ImageCard, onClick = onSharePngCard),
                        ToraMenuItem("QR 코드 공유", ToraIcons.QrCode, onClick = onShareQr),
                        ToraMenuItem("삭제", ToraIcons.Trash, isDestructive = true, onClick = onDelete)
                    )
                ) {
                    ToraIconButton(
                        icon = ToraIcons.More,
                        onClick = { menuOpen = true },
                        size = 36.dp,
                        iconSize = 20.dp,
                        contentDescription = "더보기"
                    )
                }
            }
        }
    }
}
