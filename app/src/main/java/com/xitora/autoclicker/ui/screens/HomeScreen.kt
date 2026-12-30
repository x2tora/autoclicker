package com.xitora.autoclicker.ui.screens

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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.R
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
import com.xitora.autoclicker.ui.components.rememberPresetActionController
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.localizedTitle
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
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
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PresetSortMode(val label: String, val labelRes: Int) {
    LATEST("최신순", R.string.home_sort_latest),
    MOST_RUN("자주 실행한 순", R.string.home_sort_most_run),
    NAME("이름순", R.string.home_sort_name),
}

private enum class HomeQuickFilter {
    ALL,
    ATTENTION,
    PINNED,
}

@Composable
fun HomeScreen(
    state: AutoClickerDataState,
    existingTemplatePaths: Set<String>,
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
    val actions = rememberPresetActionController(
        onExportPresetJson = onExportPresetJson,
        onDeletePreset = onDeletePreset,
        onFeedback = onFeedback,
        deleteDialogMessage = { context.getString(R.string.home_delete_dialog_message, it.name) },
    )

    var sortMenuOpen by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(PresetSortMode.LATEST) }
    var quickFilter by remember { mutableStateOf(HomeQuickFilter.ALL) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var groupByStatus by remember { mutableStateOf(false) }

    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val activePresets = remember(state.presets) { state.presets.filterNot { it.isArchived } }
    val todayKey = remember { ReportCalculator.formatDateKey(System.currentTimeMillis()) }
    val todayRunsCount = remember(executionRuns, todayKey) {
        executionRuns.count { it.dateKey == todayKey }
    }
    val attentionPresets = remember(activePresets, runtime.isAccessibilityEnabled, existingTemplatePaths) {
        activePresets.filter {
            ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled, existingTemplatePaths) != null
        }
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
        existingTemplatePaths,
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
                    HomeQuickFilter.ATTENTION ->
                        ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled, existingTemplatePaths) != null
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
    val readyStatusText = stringResource(R.string.home_status_ready)
    val collapsedText = stringResource(R.string.home_state_collapsed)
    val expandedText = stringResource(R.string.home_state_expanded)
    val pinnedToast = stringResource(R.string.toast_pinned)
    val unpinnedToast = stringResource(R.string.toast_unpinned)
    val movedArchiveToast = stringResource(R.string.toast_moved_archive)

    @Composable
    fun renderPresetCard(preset: ClickPreset, modifier: Modifier = Modifier) {
        Box(modifier = modifier) {
            MacroPresetSwipeCard(
                preset = preset,
                isRunning = runtime.isClicking && runtime.activePresetId == preset.id,
                issueText = ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled, existingTemplatePaths),
                readyText = readyStatusText,
                isSelected = preset.id in selectedIds,
                isMultiSelectActive = isMultiSelectActive,
                onCardClick = {
                    if (isMultiSelectActive) onToggleSelect(preset.id)
                    else onOpenDetailPreset(preset.id)
                },
                onLongClick = { onEnterMultiSelect(preset.id) },
                onCopyCode = { actions.copyCode(preset) },
                onCopyJson = { actions.copyPresetJson(preset.id, true) },
                onTogglePin = {
                    onTogglePin(preset.id)
                    onFeedback(if (preset.isPinned) unpinnedToast else pinnedToast)
                },
                onToggleArchive = {
                    onToggleArchive(preset.id)
                    onFeedback(movedArchiveToast)
                },
                onSharePngCard = { actions.sharePngCard(preset, colors.isDark) },
                onShareQr = { actions.requestQrShare(preset) },
                onDelete = { actions.requestDelete(preset) },
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isDualColumn = maxWidth >= 600.dp && state.settings.wideDualLayoutEnabled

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
                            placeholder = stringResource(R.string.home_search_placeholder),
                        )
                    }
                }
            }

            if (isDualColumn) {
                item(key = "dual_dashboard_top") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                KpiMetricTile(
                                    label = stringResource(R.string.home_kpi_active_presets),
                                    value = activePresets.size.toString(),
                                    accentColor = colors.accentText,
                                    modifier = Modifier.weight(1f),
                                    onClick = { quickFilter = HomeQuickFilter.ALL },
                                )
                                KpiMetricTile(
                                    label = stringResource(R.string.home_kpi_attention),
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
                                    label = stringResource(R.string.home_kpi_today_runs),
                                    value = todayRunsCount.toString(),
                                    accentColor = semantic.success,
                                    modifier = Modifier.weight(1f),
                                    onClick = null,
                                )
                            }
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
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IrisText(
                                text = stringResource(R.string.home_section_quick_start),
                                style = IrisDesign.type.sectionHeader,
                                color = colors.contentSecondary,
                                modifier = Modifier.padding(start = spacing.xxs, top = spacing.xxs),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                    subtitle = stringResource(R.string.home_workspace_multi_sub, state.multiTargets.size),
                                    onClick = { onOpenDetailWorkspace(ClickMode.MULTI) },
                                    modifier = Modifier.weight(1f),
                                )
                                WorkspaceQuickTile(
                                    mode = ClickMode.SCENARIO,
                                    subtitle = stringResource(R.string.home_workspace_scenario_sub, state.scenarioSteps.size),
                                    onClick = { onOpenDetailWorkspace(ClickMode.SCENARIO) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                // 1) 3-column KPI strip
                item(key = "kpi_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        KpiMetricTile(
                            label = stringResource(R.string.home_kpi_active_presets),
                            value = activePresets.size.toString(),
                            accentColor = colors.accentText,
                            modifier = Modifier.weight(1f),
                            onClick = { quickFilter = HomeQuickFilter.ALL },
                        )
                        KpiMetricTile(
                            label = stringResource(R.string.home_kpi_attention),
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
                            label = stringResource(R.string.home_kpi_today_runs),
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
                    IrisSectionHeader(stringResource(R.string.home_section_quick_start), topPadding = spacing.lg)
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
                            subtitle = stringResource(R.string.home_workspace_multi_sub, state.multiTargets.size),
                            onClick = { onOpenDetailWorkspace(ClickMode.MULTI) },
                            modifier = Modifier.weight(1f),
                        )
                        WorkspaceQuickTile(
                            mode = ClickMode.SCENARIO,
                            subtitle = stringResource(R.string.home_workspace_scenario_sub, state.scenarioSteps.size),
                            onClick = { onOpenDetailWorkspace(ClickMode.SCENARIO) },
                            modifier = Modifier.weight(1f),
                        )
                    }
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
                                            text = stringResource(mode.labelRes),
                                            checked = sortMode == mode,
                                            onClick = { sortMode = mode },
                                        )
                                    }
                                },
                            ) {
                                IrisChip(
                                    text = stringResource(sortMode.labelRes),
                                    selected = false,
                                    onClick = { sortMenuOpen = true },
                                )
                            }
                        }
                        item(key = "attention_chip") {
                            val cnt = attentionPresets.size
                            IrisChip(
                                text = if (cnt > 0) stringResource(R.string.home_chip_attention_count, cnt)
                                else stringResource(R.string.home_chip_attention),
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
                                text = if (cnt > 0) stringResource(R.string.home_chip_pinned_count, cnt)
                                else stringResource(R.string.home_chip_pinned),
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
                                text = stringResource(R.string.home_chip_group_status),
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
                            title = if (activePresets.isEmpty()) {
                                stringResource(R.string.home_empty_title)
                            } else {
                                stringResource(R.string.home_empty_filtered_title)
                            },
                            description = if (activePresets.isEmpty()) {
                                stringResource(R.string.home_empty_desc)
                            } else {
                                stringResource(R.string.home_empty_filtered_desc)
                            },
                            actionLabel = if (activePresets.isEmpty()) {
                                stringResource(R.string.home_empty_action_add)
                            } else {
                                stringResource(R.string.action_reset_filters)
                            },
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
                    "running" to (R.string.home_group_running to filteredPresets.filter { runtime.isClicking && runtime.activePresetId == it.id }),
                    "attention" to (R.string.home_group_attention to filteredPresets.filter {
                        !(runtime.isClicking && runtime.activePresetId == it.id) &&
                            ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled, existingTemplatePaths) != null
                    }),
                    "pinned" to (R.string.home_group_pinned to filteredPresets.filter {
                        !(runtime.isClicking && runtime.activePresetId == it.id) &&
                            ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled, existingTemplatePaths) == null &&
                            it.isPinned
                    }),
                    "idle" to (R.string.home_group_idle to filteredPresets.filter {
                        !(runtime.isClicking && runtime.activePresetId == it.id) &&
                            ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled, existingTemplatePaths) == null &&
                            !it.isPinned
                    }),
                ).filter { it.second.second.isNotEmpty() }

                groups.forEach { (groupKey, pair) ->
                    val (titleRes, itemsInGroup) = pair
                    val isCollapsed = collapsedGroups[groupKey] == true
                    item(key = "group_hdr_$groupKey") {
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (isCollapsed) 0f else 90f,
                            animationSpec = motion.snappyFloat,
                            label = "groupChevron_$groupKey",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.lg, vertical = spacing.xxs)
                                .semantics { stateDescription = if (isCollapsed) collapsedText else expandedText }
                                .irisPressable(
                                    onClick = { collapsedGroups[groupKey] = !isCollapsed },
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
                                IrisText(text = stringResource(titleRes), style = IrisDesign.type.headline)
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
                        if (isDualColumn) {
                            val rows = itemsInGroup.chunked(2)
                            itemsIndexed(rows, key = { _, row -> "grp_${groupKey}_${row.first().id}" }) { rIdx, row ->
                                Row(
                                    modifier = Modifier
                                        .animateItem(placementSpec = motion.smoothIntOffset)
                                        .fillMaxWidth()
                                        .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    Box(Modifier.weight(1f)) {
                                        IrisStaggeredItem(index = rIdx * 2) {
                                            renderPresetCard(row[0])
                                        }
                                    }
                                    if (row.size > 1) {
                                        Box(Modifier.weight(1f)) {
                                            IrisStaggeredItem(index = rIdx * 2 + 1) {
                                                renderPresetCard(row[1])
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(itemsInGroup, key = { _, it -> it.id }) { idx, preset ->
                                Box(
                                    Modifier
                                        .animateItem(placementSpec = motion.smoothIntOffset)
                                        .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                                ) {
                                    IrisStaggeredItem(index = idx) {
                                        renderPresetCard(preset)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isDualColumn) {
                val rows = filteredPresets.chunked(2)
                itemsIndexed(rows, key = { _, row -> "row_${row.first().id}" }) { rIdx, row ->
                    Row(
                        modifier = Modifier
                            .animateItem(placementSpec = motion.smoothIntOffset)
                            .fillMaxWidth()
                            .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Box(Modifier.weight(1f)) {
                            IrisStaggeredItem(index = rIdx * 2) {
                                renderPresetCard(row[0])
                            }
                        }
                        if (row.size > 1) {
                            Box(Modifier.weight(1f)) {
                                IrisStaggeredItem(index = rIdx * 2 + 1) {
                                    renderPresetCard(row[1])
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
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
                            renderPresetCard(preset)
                        }
                    }
                }
            }
        }
    }

    actions.Dialogs()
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
        modifier = modifier.semantics(mergeDescendants = true) {},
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
                                text = if (runtime.isClicking) {
                                    stringResource(R.string.home_briefing_overlay_running)
                                } else {
                                    stringResource(R.string.home_briefing_overlay_waiting)
                                },
                                containerColor = if (runtime.isClicking) surfaces.actionStart else colors.surfaceVariant,
                                contentColor = if (runtime.isClicking) colors.onAccent else colors.contentSecondary,
                                dotColor = if (runtime.isClicking) colors.onAccent else colors.contentTertiary,
                            )
                            val liveRuntime by liveRuntimeFlow.collectAsStateWithLifecycle()
                            IrisText(
                                text = stringResource(
                                    R.string.home_briefing_overlay_meta,
                                    runtime.activeMode.localizedTitle(),
                                    ReportCalculator.formatDuration(liveRuntime.elapsedMs),
                                    liveRuntime.clickCount,
                                ),
                                style = IrisDesign.type.numericBodySmall,
                                color = colors.content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            IrisCompactButton(
                                text = if (runtime.isClicking) {
                                    stringResource(R.string.action_pause)
                                } else {
                                    stringResource(R.string.action_start)
                                },
                                isPrimary = true,
                                containerColor = if (runtime.isClicking) surfaces.actionWarning else surfaces.actionStart,
                                onClick = onToggleClicking,
                            )
                            IrisCompactButton(
                                text = stringResource(R.string.action_close),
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
                                text = stringResource(R.string.home_briefing_perm_title),
                                style = IrisDesign.type.headline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = stringResource(R.string.home_briefing_perm_desc),
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = stringResource(R.string.action_permission_settings),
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
                                text = stringResource(R.string.home_briefing_attention_title, attentionCount),
                                style = IrisDesign.type.numericHeadline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = stringResource(R.string.home_briefing_attention_desc),
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = stringResource(R.string.action_check_now),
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
                                text = stringResource(R.string.home_briefing_ready_title),
                                style = IrisDesign.type.headline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IrisText(
                                text = stringResource(R.string.home_briefing_ready_desc, runtime.activeMode.localizedTitle()),
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = stringResource(R.string.action_run),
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
        IrisText(text = mode.localizedTitle(), style = IrisDesign.type.headline, maxLines = 1)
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
    readyText: String,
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
                        text = if (isRightSwipe) {
                            if (preset.isPinned) stringResource(R.string.action_unpin) else stringResource(R.string.action_pin)
                        } else {
                            stringResource(R.string.action_archive)
                        },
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
                            contentDescription = stringResource(R.string.home_group_pinned),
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
                                .size(48.dp)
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
                                contentDescription = stringResource(R.string.action_copy_code),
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
                            text = stringResource(R.string.home_preset_run_count, preset.runCount),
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
                            text = stringResource(R.string.home_briefing_overlay_running),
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
                            text = readyText,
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
                        IrisMenuItem(stringResource(R.string.action_copy_code), onClick = onCopyCode, icon = SolarIcons.Copy)
                        IrisMenuItem(stringResource(R.string.action_copy_json), onClick = onCopyJson, icon = SolarIcons.Paste)
                        IrisMenuItem(
                            if (preset.isPinned) stringResource(R.string.action_unpin) else stringResource(R.string.action_pin_top),
                            onClick = onTogglePin,
                            icon = SolarIcons.Pin,
                        )
                        IrisMenuItem(stringResource(R.string.action_move_archive_alt), onClick = onToggleArchive, icon = SolarIcons.Archive)
                        IrisMenuDivider()
                        IrisMenuItem(stringResource(R.string.action_share_png), onClick = onSharePngCard, icon = SolarIcons.ImageCard)
                        IrisMenuItem(stringResource(R.string.action_share_qr), onClick = onShareQr, icon = SolarIcons.QrCode)
                        IrisMenuDivider()
                        IrisMenuItem(stringResource(R.string.action_delete), onClick = onDelete, icon = SolarIcons.Trash, destructive = true)
                    },
                ) {
                    IrisIconButton(
                        icon = SolarIcons.More,
                        onClick = { menuOpen = true },
                        contentDescription = stringResource(R.string.action_more),
                        style = IconButtonStyle.Plain,
                        size = 48.dp,
                        tint = colors.contentSecondary,
                    )
                }
            }
        }
    }
}
