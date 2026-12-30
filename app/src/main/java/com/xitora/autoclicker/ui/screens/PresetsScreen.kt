package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.iris.uiDescription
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
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisDialog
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
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion

    var selectedModeFilter by remember { mutableStateOf<ClickMode?>(null) }
    var chipFilter by remember { mutableStateOf(PresetsChipFilter.ALL) }
    var deleteTarget by remember { mutableStateOf<ClickPreset?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var qrTarget by remember { mutableStateOf<ClickPreset?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }

    val activePresets = remember(state.presets) { state.presets.filterNot { it.isArchived } }
    val archivedPresets = remember(state.presets) { state.presets.filter { it.isArchived } }
    val pinnedCount = remember(activePresets) { activePresets.count { it.isPinned } }
    val attentionCount = remember(activePresets, runtime.isAccessibilityEnabled) {
        activePresets.count { ReportCalculator.resolvePresetIssue(it, runtime.isAccessibilityEnabled) != null }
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
            preset.mode.uiTitle().lowercase().contains(query)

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
                            ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled) != null
                        PresetsChipFilter.ARCHIVED -> false
                    }
            }.sortedWith(compareByDescending<ClickPreset> { it.isPinned }.thenByDescending { it.createdAtMs })
        }
    }

    val totalFilteredActive = filteredActiveByMode.values.sumOf { it.size }
    val hasActiveNarrowFilter = query.isNotEmpty() || chipFilter == PresetsChipFilter.PINNED || chipFilter == PresetsChipFilter.ATTENTION

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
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
                        placeholder = "프리셋 이름, 코드, #태그, 방식 검색",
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
                        modifier = Modifier.weight(1f),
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
                            text = mode.uiTitle(),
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
                            text = "전체 ${activePresets.size}",
                            selected = chipFilter == PresetsChipFilter.ALL,
                            onClick = { chipFilter = PresetsChipFilter.ALL },
                        )
                    }
                    item(key = "chip_pinned") {
                        IrisChip(
                            text = "고정 $pinnedCount",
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
                            text = "점검 필요 $attentionCount",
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
                            text = "보관함 ${archivedPresets.size}",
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
                            title = "보관함이 비어 있습니다",
                            description = "더 이상 자주 쓰지 않는 프리셋을 보관함으로 옮겨 깔끔하게 관리하세요.",
                        )
                    }
                }
            } else {
                item(key = "archived_header") {
                    IrisSectionHeader("보관함 (${filteredArchived.size})", topPadding = spacing.md)
                }
                itemsIndexed(filteredArchived, key = { _, it -> "arch_${it.id}" }) { idx, preset ->
                    val (icon, modeColor) = modeVisual(preset.mode)
                    Box(
                        Modifier
                            .animateItem(placementSpec = motion.smoothIntOffset)
                            .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                    ) {
                        IrisStaggeredItem(index = idx) {
                            IrisContainerCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(0.dp),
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
                                                text = "${preset.mode.uiTitle()} · ${preset.shortCode}",
                                                style = IrisDesign.type.numericCaption,
                                                color = colors.contentTertiary,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                        ) {
                                            IrisCompactButton(
                                                text = "복원",
                                                containerColor = surfaces.accentSoft,
                                                contentColor = colors.accentText,
                                                onClick = { onRestoreArchived(preset.id) },
                                            )
                                            IrisIconButton(
                                                icon = SolarIcons.Trash,
                                                onClick = {
                                                    deleteTarget = preset
                                                    showDeleteDialog = true
                                                },
                                                contentDescription = "삭제",
                                                style = IconButtonStyle.Plain,
                                                size = 36.dp,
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
                        title = "조건에 맞는 프리셋이 없습니다",
                        description = "검색어나 필터 조건을 해제하면 방식별 프리셋을 모두 볼 수 있습니다.",
                        actionLabel = "필터 초기화",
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
                                    text = mode.uiTitle(),
                                    style = IrisDesign.type.headline,
                                    color = modeColor,
                                )
                                IrisStatusPill(
                                    text = "${presets.size}개",
                                    containerColor = modeSoft,
                                    contentColor = modeColor,
                                )
                            }
                            IrisText(
                                text = mode.uiDescription(),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IrisCompactButton(
                            text = "추가",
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
                                        text = mode.uiDescription(),
                                        style = IrisDesign.type.bodySmall,
                                        color = colors.contentSecondary,
                                        modifier = Modifier.weight(1f).padding(end = spacing.sm),
                                    )
                                    IrisCompactButton(
                                        text = "${mode.uiTitle()} 추가",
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
                                    issueText = ReportCalculator.resolvePresetIssue(preset, runtime.isAccessibilityEnabled),
                                    onCardClick = { onOpenDetailPreset(preset.id) },
                                    onLaunch = { onLaunchOverlay(preset.mode, preset.id) },
                                    onCopyCode = {
                                        val code = preset.shortCode.ifBlank {
                                            ReportCalculator.generateShortCode(preset.id, preset.mode)
                                        }
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("macro_code", code))
                                        onFeedback("코드 $code 복사됨")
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
        }
    }

    IrisDialog(
        visible = showDeleteDialog,
        onDismissRequest = { showDeleteDialog = false },
        title = "프리셋 삭제",
        message = deleteTarget?.let { "'${it.name}'을(를) 삭제합니다. 삭제 전 자동 백업이 저장됩니다." },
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
private fun PresetModeCard(
    preset: ClickPreset,
    isRunning: Boolean,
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
        ClickMode.SINGLE -> "간격 ${intervalMs}ms · 유지 ${durationMs}ms"
        ClickMode.MULTI -> "위치 ${preset.targets.size}개 · 간격 ${intervalMs}ms"
        ClickMode.SCENARIO -> "${preset.scenarioSteps.size}단계 · 간격 ${intervalMs}ms"
    }

    val borderColor = when {
        isRunning -> surfaces.actionStart.copy(alpha = 0.55f)
        issueText != null -> surfaces.actionWarning.copy(alpha = 0.42f)
        else -> surfaces.hairline
    }

    IrisContainerCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = borderColor,
        borderWidth = if (isRunning || issueText != null) 1.dp else 0.5.dp,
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
                                contentDescription = "고정됨",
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
                                .size(22.dp)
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

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    IrisCompactButton(
                        text = "실행",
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
                                if (preset.isPinned) "고정 해제" else "상단 고정",
                                onClick = onTogglePin,
                                icon = SolarIcons.Pin,
                            )
                            IrisMenuItem("보관함 이동", onClick = onToggleArchive, icon = SolarIcons.Archive)
                            IrisMenuDivider()
                            IrisMenuItem("코드 복사", onClick = onCopyCode, icon = SolarIcons.Copy)
                            IrisMenuItem("JSON 복사", onClick = onCopyJson, icon = SolarIcons.Paste)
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
                            size = 32.dp,
                            tint = colors.contentSecondary,
                        )
                    }
                }
            }
        }
    }
}
