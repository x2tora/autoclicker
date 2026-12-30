package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.components.rememberPresetActionController
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.localizedDescription
import com.xitora.autoclicker.ui.theme.iris.localizedTitle
import com.xitora.autoclicker.ui.theme.iris.titleRes
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox

private enum class PresetsChipFilter {
    ALL,
    PINNED,
    ATTENTION,
    ARCHIVED,
}

@Composable
fun PresetsScreen(
    state: AutoClickerDataState,
    existingTemplatePaths: Set<String>,
    runtime: OverlayRuntimeState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    searchExpanded: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenDetailPreset: (String) -> Unit,
    onLaunchOverlay: (ClickMode, String?) -> Unit,
    onCreatePresetForMode: (ClickMode) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleArchive: (String) -> Unit,
    onRestoreArchived: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onExportPresetJson: (String, Boolean) -> String?,
    onFeedback: (String) -> Unit,
    detailPane: (@Composable (presetId: String, contentPadding: PaddingValues, onDeleted: () -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val actions = rememberPresetActionController(
        onExportPresetJson = onExportPresetJson,
        onDeletePreset = onDeletePreset,
        onFeedback = onFeedback,
        deleteDialogMessage = { context.getString(R.string.presets_delete_dialog_message, it.name) },
    )

    var selectedModeFilter by remember { mutableStateOf<ClickMode?>(null) }
    var chipFilter by remember { mutableStateOf(PresetsChipFilter.ALL) }
    var selectedPresetId by rememberSaveable { mutableStateOf<String?>(null) }

    val pinnedToast = stringResource(R.string.toast_pinned)
    val unpinnedToast = stringResource(R.string.toast_unpinned)
    val movedArchiveToast = stringResource(R.string.toast_moved_archive)

    val activePresets = remember(state.presets) { state.presets.filterNot { it.isArchived } }
    val archivedPresets = remember(state.presets) { state.presets.filter { it.isArchived } }
    val pinnedCount = remember(activePresets) { activePresets.count { it.isPinned } }
    val attentionCount = remember(activePresets, runtime.isAccessibilityEnabled, existingTemplatePaths) {
        activePresets.count {
            ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled, existingTemplatePaths) != null
        }
    }

    val modeCounts = remember(activePresets) {
        ClickMode.entries.associateWith { mode -> activePresets.count { it.mode == mode } }
    }

    val query = searchQuery.trim().lowercase()
    fun matchesQuery(preset: ClickPreset): Boolean =
        query.isEmpty() ||
            preset.name.lowercase().contains(query) ||
            preset.shortCode.lowercase().contains(query) ||
            preset.tags.any { it.lowercase().contains(query) } ||
            preset.mode.uiTitle().lowercase().contains(query) ||
            context.getString(preset.mode.titleRes()).lowercase().contains(query)

    val filteredArchived = remember(archivedPresets, selectedModeFilter, query) {
        archivedPresets.filter { preset ->
            (selectedModeFilter == null || preset.mode == selectedModeFilter) && matchesQuery(preset)
        }.sortedByDescending { it.createdAtMs }
    }

    val filteredActiveByMode = remember(
        activePresets,
        selectedModeFilter,
        chipFilter,
        query,
        runtime.isAccessibilityEnabled,
        existingTemplatePaths,
    ) {
        val visibleModes = if (selectedModeFilter != null) listOf(selectedModeFilter!!) else ClickMode.entries
        visibleModes.associateWith { mode ->
            activePresets.filter { preset ->
                preset.mode == mode &&
                    matchesQuery(preset) &&
                    when (chipFilter) {
                        PresetsChipFilter.ALL -> true
                        PresetsChipFilter.PINNED -> preset.isPinned
                        PresetsChipFilter.ATTENTION ->
                            ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled, existingTemplatePaths) != null
                        PresetsChipFilter.ARCHIVED -> false
                    }
            }.sortedWith(compareByDescending<ClickPreset> { it.isPinned }.thenByDescending { it.createdAtMs })
        }
    }

    val totalFilteredActive = filteredActiveByMode.values.sumOf { it.size }
    val hasActiveNarrowFilter = query.isNotEmpty() || chipFilter == PresetsChipFilter.PINNED || chipFilter == PresetsChipFilter.ATTENTION

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isMasterDetail = maxWidth >= 600.dp && state.settings.wideDualLayoutEnabled && detailPane != null
        val fallbackSelectedId = remember(chipFilter, filteredArchived, filteredActiveByMode) {
            if (chipFilter == PresetsChipFilter.ARCHIVED) {
                filteredArchived.firstOrNull()?.id
            } else {
                filteredActiveByMode.values.firstOrNull { it.isNotEmpty() }?.firstOrNull()?.id
            }
        }
        val effectiveSelectedId = remember(selectedPresetId, state.presets, fallbackSelectedId) {
            val current = selectedPresetId
            if (current != null && state.presets.any { it.id == current }) current else fallbackSelectedId
        }

        val listPaneContent: @Composable (Modifier) -> Unit = { listModifier ->
            LazyColumn(
                state = listState,
                modifier = listModifier,
                contentPadding = contentPadding,
            ) {
                item(key = "large_title") {
                    largeTitle()
                }

                item(key = "presets_search_bar") {
                    AnimatedVisibility(
                        visible = searchExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.sm)) {
                            IrisSearchBar(
                                query = searchQuery,
                                onQueryChange = onSearchQueryChange,
                                placeholder = stringResource(R.string.presets_search_placeholder),
                            )
                        }
                    }
                }

                // 3-Mode Summary & Filter Strip
                item(key = "mode_filter_strip") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        ClickMode.entries.forEach { mode ->
                            val (icon, modeColor) = modeVisual(mode)
                            val modeSoft = modeSoftColor(mode)
                            val isSelected = selectedModeFilter == mode
                            val count = modeCounts[mode] ?: 0
                            IrisContainerCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics(mergeDescendants = true) {},
                                containerColor = if (isSelected) modeSoft else surfaces.surfaceBase,
                                borderColor = if (isSelected) modeColor else surfaces.hairline,
                                borderWidth = if (isSelected) 1.5.dp else 0.5.dp,
                                contentPadding = PaddingValues(spacing.sm),
                                onClick = {
                                    selectedModeFilter = if (isSelected) null else mode
                                    if (chipFilter == PresetsChipFilter.ARCHIVED) {
                                        chipFilter = PresetsChipFilter.ALL
                                    }
                                },
                                haptic = IrisHaptic.Selection,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IrisIconTile(
                                        icon = icon,
                                        color = modeColor,
                                        size = 30.dp,
                                        shape = IrisDesign.shapes.xs,
                                    )
                                    IrisOdometerText(
                                        text = count.toString(),
                                        style = IrisDesign.type.numericTitle.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) modeColor else colors.content,
                                    )
                                }
                                Spacer(Modifier.height(spacing.xs))
                                IrisText(
                                    text = mode.localizedTitle(),
                                    style = IrisDesign.type.bodySmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) modeColor else colors.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Chip Filter Row
                item(key = "presets_filter_chips") {
                    Box(Modifier.padding(top = spacing.sm, bottom = spacing.xs)) {
                        IrisChipRow(contentPadding = PaddingValues(horizontal = spacing.md)) {
                            item(key = "chip_all") {
                                IrisChip(
                                    text = stringResource(R.string.presets_chip_all_count, activePresets.size),
                                    selected = chipFilter == PresetsChipFilter.ALL,
                                    onClick = { chipFilter = PresetsChipFilter.ALL },
                                )
                            }
                            item(key = "chip_pinned") {
                                IrisChip(
                                    text = stringResource(R.string.presets_chip_pinned_count, pinnedCount),
                                    selected = chipFilter == PresetsChipFilter.PINNED,
                                    onClick = {
                                        chipFilter = if (chipFilter == PresetsChipFilter.PINNED) {
                                            PresetsChipFilter.ALL
                                        } else {
                                            PresetsChipFilter.PINNED
                                        }
                                    },
                                )
                            }
                            item(key = "chip_attention") {
                                IrisChip(
                                    text = stringResource(R.string.presets_chip_attention_count, attentionCount),
                                    selected = chipFilter == PresetsChipFilter.ATTENTION,
                                    onClick = {
                                        chipFilter = if (chipFilter == PresetsChipFilter.ATTENTION) {
                                            PresetsChipFilter.ALL
                                        } else {
                                            PresetsChipFilter.ATTENTION
                                        }
                                    },
                                )
                            }
                            item(key = "chip_archived") {
                                IrisChip(
                                    text = stringResource(R.string.presets_chip_archived_count, archivedPresets.size),
                                    selected = chipFilter == PresetsChipFilter.ARCHIVED,
                                    onClick = {
                                        chipFilter = if (chipFilter == PresetsChipFilter.ARCHIVED) {
                                            PresetsChipFilter.ALL
                                        } else {
                                            PresetsChipFilter.ARCHIVED
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (chipFilter == PresetsChipFilter.ARCHIVED) {
                    if (filteredArchived.isEmpty()) {
                        item(key = "archived_empty") {
                            Box(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                                IrisEmptyStateCard(
                                    icon = SolarIcons.Archive,
                                    title = stringResource(R.string.presets_archived_empty_title),
                                    description = stringResource(R.string.presets_archived_empty_desc),
                                )
                            }
                        }
                    } else {
                        item(key = "archived_header") {
                            IrisSectionHeader(
                                stringResource(R.string.presets_archived_header, filteredArchived.size),
                                topPadding = spacing.md,
                            )
                        }
                        itemsIndexed(filteredArchived, key = { _, it -> "arch_${it.id}" }) { idx, preset ->
                            val (icon, modeColor) = modeVisual(preset.mode)
                            val isPaneSelected = isMasterDetail && effectiveSelectedId == preset.id
                            Box(
                                Modifier
                                    .animateItem(placementSpec = motion.smoothIntOffset)
                                    .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                            ) {
                                IrisStaggeredItem(index = idx) {
                                    IrisContainerCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        containerColor = if (isPaneSelected) surfaces.accentSoft else surfaces.surfaceBase,
                                        borderColor = if (isPaneSelected) colors.accent else surfaces.hairline,
                                        borderWidth = if (isPaneSelected) 1.5.dp else 0.5.dp,
                                        contentPadding = PaddingValues(0.dp),
                                        onClick = if (isMasterDetail) {
                                            { selectedPresetId = preset.id }
                                        } else null,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Min),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .fillMaxHeight()
                                                    .background(modeColor),
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(spacing.md),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                            ) {
                                                IrisIconTile(
                                                    icon = icon,
                                                    color = modeColor,
                                                    size = 40.dp,
                                                    shape = IrisDesign.shapes.xs,
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                                ) {
                                                    IrisText(
                                                        text = preset.name,
                                                        style = IrisDesign.type.headline,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    IrisText(
                                                        text = "${preset.mode.localizedTitle()} · ${preset.shortCode}",
                                                        style = IrisDesign.type.numericCaption,
                                                        color = colors.contentTertiary,
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                                ) {
                                                    IrisCompactButton(
                                                        text = stringResource(R.string.action_restore),
                                                        containerColor = surfaces.accentSoft,
                                                        contentColor = colors.accentText,
                                                        onClick = { onRestoreArchived(preset.id) },
                                                    )
                                                    IrisIconButton(
                                                        icon = SolarIcons.Trash,
                                                        onClick = { actions.requestDelete(preset) },
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        style = IconButtonStyle.Plain,
                                                        size = 48.dp,
                                                        tint = colors.destructive,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (hasActiveNarrowFilter && totalFilteredActive == 0) {
                    item(key = "presets_filtered_empty") {
                        Box(Modifier.padding(horizontal = spacing.md, vertical = spacing.sm)) {
                            IrisEmptyStateCard(
                                icon = SolarIcons.Presets,
                                title = stringResource(R.string.presets_filtered_empty_title),
                                description = stringResource(R.string.presets_filtered_empty_desc),
                                actionLabel = stringResource(R.string.action_reset_filters),
                                onAction = {
                                    onSearchQueryChange("")
                                    selectedModeFilter = null
                                    chipFilter = PresetsChipFilter.ALL
                                },
                            )
                        }
                    }
                } else {
                    var runningIndex = 0
                    filteredActiveByMode.forEach { (mode, presets) ->
                        if (hasActiveNarrowFilter && presets.isEmpty()) return@forEach

                        item(key = "mode_hdr_${mode.name}") {
                            val (modeIcon, modeColor) = modeVisual(mode)
                            val modeSoft = modeSoftColor(mode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = spacing.md,
                                        end = spacing.md,
                                        top = spacing.lg,
                                        bottom = spacing.xs,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                IrisIconTile(
                                    icon = modeIcon,
                                    color = modeColor,
                                    size = 34.dp,
                                    shape = IrisDesign.shapes.xs,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        IrisText(
                                            text = mode.localizedTitle(),
                                            style = IrisDesign.type.headline,
                                            color = modeColor,
                                        )
                                        IrisStatusPill(
                                            text = stringResource(R.string.presets_count_badge, presets.size),
                                            containerColor = modeSoft,
                                            contentColor = modeColor,
                                        )
                                    }
                                    IrisText(
                                        text = mode.localizedDescription(),
                                        style = IrisDesign.type.caption,
                                        color = colors.contentSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IrisCompactButton(
                                    text = stringResource(R.string.action_add),
                                    leadingIcon = SolarIcons.Plus,
                                    containerColor = modeSoft,
                                    contentColor = modeColor,
                                    onClick = { onCreatePresetForMode(mode) },
                                )
                            }
                        }

                        if (presets.isEmpty()) {
                            item(key = "mode_empty_${mode.name}") {
                                val (_, modeColor) = modeVisual(mode)
                                val modeSoft = modeSoftColor(mode)
                                Box(Modifier.padding(horizontal = spacing.md, vertical = spacing.xxs)) {
                                    IrisContainerCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        borderColor = modeColor.copy(alpha = 0.25f),
                                        contentPadding = PaddingValues(spacing.md),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            IrisText(
                                                text = mode.localizedDescription(),
                                                style = IrisDesign.type.bodySmall,
                                                color = colors.contentSecondary,
                                                modifier = Modifier.weight(1f).padding(end = spacing.sm),
                                            )
                                            IrisCompactButton(
                                                text = stringResource(R.string.presets_mode_add, mode.localizedTitle()),
                                                leadingIcon = SolarIcons.Plus,
                                                containerColor = modeSoft,
                                                contentColor = modeColor,
                                                onClick = { onCreatePresetForMode(mode) },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val groupOffset = runningIndex
                            runningIndex += presets.size
                            itemsIndexed(presets, key = { _, it -> "preset_${it.id}" }) { idx, preset ->
                                Box(
                                    Modifier
                                        .animateItem(placementSpec = motion.smoothIntOffset)
                                        .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                                ) {
                                    IrisStaggeredItem(index = groupOffset + idx) {
                                        PresetModeCard(
                                            preset = preset,
                                            isRunning = runtime.isClicking && runtime.activePresetId == preset.id,
                                            isPaneSelected = isMasterDetail && effectiveSelectedId == preset.id,
                                            issueText = ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled, existingTemplatePaths),
                                            onCardClick = {
                                                if (isMasterDetail) selectedPresetId = preset.id
                                                else onOpenDetailPreset(preset.id)
                                            },
                                            onLaunch = { onLaunchOverlay(preset.mode, preset.id) },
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
                            }
                        }
                    }
                }
            }
        }

        if (isMasterDetail && detailPane != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                listPaneContent(Modifier.weight(0.42f).fillMaxHeight())
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(surfaces.hairlineStrong),
                )
                Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                    val activeId = effectiveSelectedId
                    if (activeId != null) {
                        detailPane(
                            activeId,
                            PaddingValues(
                                top = contentPadding.calculateTopPadding(),
                                bottom = contentPadding.calculateBottomPadding(),
                            ),
                        ) {
                            selectedPresetId = null
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(contentPadding)
                                .padding(spacing.lg),
                            contentAlignment = Alignment.Center,
                        ) {
                            IrisEmptyStateCard(
                                icon = SolarIcons.Presets,
                                title = stringResource(R.string.presets_detail_placeholder_title),
                                description = stringResource(R.string.presets_detail_placeholder_desc),
                            )
                        }
                    }
                }
            }
        } else {
            listPaneContent(Modifier.fillMaxSize())
        }
    }

    actions.Dialogs()
}

@Composable
private fun PresetModeCard(
    preset: ClickPreset,
    isRunning: Boolean,
    isPaneSelected: Boolean = false,
    issueText: String?,
    onCardClick: () -> Unit,
    onLaunch: () -> Unit,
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
    val spacing = IrisDesign.spacing
    var menuOpen by remember { mutableStateOf(false) }

    val (modeIcon, modeColor) = modeVisual(preset.mode)
    val intervalMs = ClickEngineCalculator.resolveIntervalMs(preset.timing.intervalValue, preset.timing.intervalUnit)
    val durationMs = ClickEngineCalculator.resolveDurationMs(preset.timing.durationValue, preset.timing.durationUnit)
    val shortCode = preset.shortCode.ifBlank { ReportCalculator.generateShortCode(preset.id, preset.mode) }
    val specSummary = when (preset.mode) {
        ClickMode.SINGLE -> stringResource(R.string.presets_spec_single, intervalMs, durationMs)
        ClickMode.MULTI -> stringResource(R.string.presets_spec_multi, preset.targets.size, intervalMs)
        ClickMode.SCENARIO -> stringResource(R.string.presets_spec_scenario, preset.scenarioSteps.size, intervalMs)
    }

    val borderColor = when {
        isPaneSelected -> colors.accent
        isRunning -> surfaces.actionStart.copy(alpha = 0.55f)
        issueText != null -> surfaces.actionWarning.copy(alpha = 0.42f)
        else -> surfaces.hairline
    }

    IrisContainerCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (isPaneSelected) surfaces.accentSoft else surfaces.surfaceBase,
        borderColor = borderColor,
        borderWidth = when {
            isPaneSelected -> 1.5.dp
            isRunning || issueText != null -> 1.dp
            else -> 0.5.dp
        },
        contentPadding = PaddingValues(0.dp),
        onClick = onCardClick,
        haptic = IrisHaptic.Tick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left vertical accent bar in mode color for instant visual separation
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(modeColor),
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = spacing.sm, end = spacing.xs, top = spacing.sm, bottom = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                IrisIconTile(
                    icon = modeIcon,
                    color = modeColor,
                    size = 42.dp,
                    shape = IrisDesign.shapes.xs,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        if (preset.isPinned) {
                            IrisIcon(
                                imageVector = SolarIcons.Pin,
                                contentDescription = stringResource(R.string.home_group_pinned),
                                tint = modeColor,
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
                            text = shortCode,
                            style = IrisDesign.type.numericCaption,
                            color = colors.contentTertiary,
                            maxLines = 1,
                        )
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
                                size = 13.dp,
                            )
                        }
                    }

                    IrisText(
                        text = specSummary,
                        style = IrisDesign.type.numericCaption,
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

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
                                text = stringResource(R.string.home_status_ready),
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

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    IrisCompactButton(
                        text = stringResource(R.string.action_run),
                        leadingIcon = SolarIcons.Play,
                        containerColor = surfaces.actionStartSoft,
                        contentColor = surfaces.actionStart,
                        onClick = onLaunch,
                    )
                    IrisPopupMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        menu = {
                            IrisMenuItem(
                                if (preset.isPinned) stringResource(R.string.action_unpin) else stringResource(R.string.action_pin_top),
                                onClick = onTogglePin,
                                icon = SolarIcons.Pin,
                            )
                            IrisMenuItem(stringResource(R.string.action_move_archive), onClick = onToggleArchive, icon = SolarIcons.Archive)
                            IrisMenuDivider()
                            IrisMenuItem(stringResource(R.string.action_copy_code), onClick = onCopyCode, icon = SolarIcons.Copy)
                            IrisMenuItem(stringResource(R.string.action_copy_json), onClick = onCopyJson, icon = SolarIcons.Paste)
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
}
