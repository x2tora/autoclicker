package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.MonthKey
import com.xitora.autoclicker.domain.MonthlyBarPoint
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineDivider
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.irisPressable
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisDialog
import java.util.Calendar
import java.util.Locale

private enum class HistorySubFilter(val label: String) {
    ALL("전체"),
    RUNS("실행 기록"),
    ARCHIVED("보관된 매크로"),
}

@Composable
fun HistoryReportScreen(
    state: AutoClickerDataState,
    executionRuns: List<ExecutionRunRecord>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    modeTab: Int,
    onModeTabChange: (Int) -> Unit,
    selectedMonth: MonthKey,
    onSelectMonth: (MonthKey) -> Unit,
    onRestoreArchived: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDeleteRun: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val semantic = rememberAppSemanticColors()

    var searchQuery by remember { mutableStateOf("") }
    var subFilter by remember { mutableStateOf(HistorySubFilter.ALL) }
    var selectedDateKey by remember { mutableStateOf<String?>(null) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ClickPreset?>(null) }

    val archivedPresets = remember(state.presets, searchQuery) {
        val q = searchQuery.trim().lowercase()
        state.presets.filter { p ->
            p.isArchived && (q.isEmpty() || p.name.lowercase().contains(q) || p.shortCode.lowercase().contains(q))
        }
    }

    val filteredRuns = remember(executionRuns, searchQuery) {
        val q = searchQuery.trim().lowercase()
        executionRuns.filter { r ->
            q.isEmpty() ||
                r.presetName.lowercase().contains(q) ||
                r.mode.label.lowercase().contains(q) ||
                r.stopReason.lowercase().contains(q) ||
                r.dateKey.contains(q)
        }
    }

    val groupedRuns = remember(filteredRuns) {
        filteredRuns.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
    }

    val reportSummary = remember(executionRuns, selectedMonth) {
        ReportCalculator.computeMonthlyReport(executionRuns, selectedMonth)
    }

    val sixMonthSeries = remember(executionRuns, selectedMonth) {
        ReportCalculator.computeSixMonthSeries(executionRuns, selectedMonth)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        item(key = "mode_tabs") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                IrisSegmentedTabs(
                    options = listOf("기록", "월별 리포트"),
                    selectedIndex = modeTab,
                    onSelectedChange = onModeTabChange,
                )
            }
        }

        if (modeTab == 0) {
            item(key = "history_search") {
                IrisSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "매크로명, 모드, 날짜, 종료사유 검색",
                    modifier = Modifier.padding(horizontal = spacing.md),
                )
            }
            item(key = "history_filters") {
                Box(Modifier.padding(top = spacing.sm, bottom = spacing.xs)) {
                    IrisChipRow(contentPadding = PaddingValues(horizontal = spacing.md)) {
                        HistorySubFilter.entries.forEach { f ->
                            item(key = f.name) {
                                val cnt = when (f) {
                                    HistorySubFilter.ALL -> filteredRuns.size + archivedPresets.size
                                    HistorySubFilter.RUNS -> filteredRuns.size
                                    HistorySubFilter.ARCHIVED -> archivedPresets.size
                                }
                                IrisChip(
                                    text = if (cnt > 0) "${f.label} $cnt" else f.label,
                                    selected = subFilter == f,
                                    onClick = { subFilter = f },
                                )
                            }
                        }
                    }
                }
            }

            if (subFilter != HistorySubFilter.RUNS && archivedPresets.isNotEmpty()) {
                item(key = "archived_hdr") {
                    IrisSectionHeader("보관된 매크로 (${archivedPresets.size})", topPadding = spacing.md)
                }
                itemsIndexed(archivedPresets, key = { _, it -> "arch_${it.id}" }) { idx, preset ->
                    val (icon, tileColor) = modeVisual(preset.mode)
                    Box(
                        Modifier
                            .animateItem(placementSpec = motion.smoothIntOffset)
                            .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                    ) {
                        IrisStaggeredItem(index = idx) {
                            IrisContainerCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(spacing.md),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    IrisIconTile(icon = icon, color = tileColor, size = 40.dp, shape = IrisDesign.shapes.xs)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                        IrisText(
                                            text = preset.name,
                                            style = IrisDesign.type.headline,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        IrisText(
                                            text = "${preset.shortCode} · ${preset.mode.shortLabel}",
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
                                            containerColor = semantic.accentSoft,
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

            if (subFilter != HistorySubFilter.ARCHIVED) {
                if (groupedRuns.isEmpty() && (subFilter == HistorySubFilter.RUNS || archivedPresets.isEmpty())) {
                    item(key = "history_empty") {
                        Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                            IrisEmptyStateCard(
                                icon = SolarIcons.HistoryFilled,
                                title = "실행 기록이 없습니다",
                                description = "오버레이에서 자동 클릭을 실행하고 중지하면 자동으로 기록이 쌓입니다.",
                            )
                        }
                    }
                } else {
                    var runningIndex = 0
                    groupedRuns.forEach { (dateKey, runs) ->
                        item(key = "date_hdr_$dateKey") {
                            IrisSectionHeader(
                                text = ReportCalculator.formatDateHeader(dateKey),
                                topPadding = spacing.lg,
                                trailing = {
                                    IrisStatusPill(
                                        text = "${runs.size}건",
                                        containerColor = colors.surfaceVariant,
                                        contentColor = colors.contentSecondary,
                                    )
                                },
                            )
                        }
                        val groupOffset = runningIndex
                        runningIndex += runs.size
                        itemsIndexed(runs, key = { _, it -> it.id }) { idx, run ->
                            Box(
                                Modifier
                                    .animateItem(placementSpec = motion.smoothIntOffset)
                                    .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                            ) {
                                IrisStaggeredItem(index = groupOffset + idx) {
                                    ExecutionRunRowCard(run = run, onDelete = { onDeleteRun(run.id) })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // === 월별 리포트 모드 ===
            item(key = "month_nav") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IrisIconButton(
                                icon = SolarIcons.ChevronLeft,
                                onClick = {
                                    onSelectMonth(selectedMonth.plusMonths(-1))
                                    selectedDateKey = null
                                },
                                contentDescription = "이전 달",
                                style = IconButtonStyle.Plain,
                            )
                            IrisText(
                                text = selectedMonth.label(),
                                style = IrisDesign.type.numericTitle.copy(fontWeight = FontWeight.SemiBold),
                            )
                            IrisIconButton(
                                icon = SolarIcons.ChevronRight,
                                onClick = {
                                    onSelectMonth(selectedMonth.plusMonths(1))
                                    selectedDateKey = null
                                },
                                contentDescription = "다음 달",
                                style = IconButtonStyle.Plain,
                            )
                        }
                    }
                }
            }

            item(key = "month_kpis") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.md, end = spacing.md, top = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    ReportKpiTile("총 실행", "${reportSummary.totalRuns}회", colors.accentText, Modifier.weight(1f))
                    ReportKpiTile(
                        "총 클릭",
                        ReportCalculator.formatCompactNumber(reportSummary.totalClicks),
                        semantic.success,
                        Modifier.weight(1f),
                    )
                    ReportKpiTile(
                        "누적 시간",
                        ReportCalculator.formatDuration(reportSummary.totalDurationMs),
                        semantic.warning,
                        Modifier.weight(1f),
                    )
                }
            }

            item(key = "calendar_card") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                    MonthlyCalendarDrilldownCard(
                        month = selectedMonth,
                        runsByDateKey = reportSummary.runsByDateKey,
                        selectedDateKey = selectedDateKey,
                        onSelectDate = { key ->
                            selectedDateKey = if (selectedDateKey == key) null else key
                        },
                    )
                }
            }

            item(key = "six_month_chart") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                    SixMonthBarChartCard(
                        series = sixMonthSeries,
                        selectedMonth = selectedMonth,
                        onSelectMonth = { mk ->
                            onSelectMonth(mk)
                            selectedDateKey = null
                        },
                    )
                }
            }

            item(key = "insights_card") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
                        IrisText(text = "모드 · 매크로 인사이트", style = IrisDesign.type.headline)
                        Spacer(Modifier.height(spacing.md))
                        AnimatedContent(
                            targetState = selectedMonth,
                            transitionSpec = { motion.stateTransition() },
                            label = "monthInsights",
                        ) { _ ->
                            if (reportSummary.modeBreakdown.isEmpty()) {
                                IrisText(
                                    text = "이달 실행 데이터가 아직 없습니다.",
                                    style = IrisDesign.type.bodySmall,
                                    color = colors.contentSecondary,
                                )
                            } else {
                                val total = reportSummary.totalRuns.coerceAtLeast(1)
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                    reportSummary.modeBreakdown.forEach { (mode, count) ->
                                        val ratio = (count.toFloat() / total).coerceIn(0f, 1f)
                                        val (_, modeColor) = modeVisual(mode)
                                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                IrisText(text = mode.label, style = IrisDesign.type.body)
                                                IrisText(
                                                    text = "${count}회 (${(ratio * 100).toInt()}%)",
                                                    style = IrisDesign.type.numericCaption,
                                                    color = colors.contentSecondary,
                                                )
                                            }
                                            IrisProgressBar(
                                                progress = ratio.coerceIn(0.02f, 1f),
                                                modifier = Modifier.fillMaxWidth(),
                                                color = modeColor,
                                            )
                                        }
                                    }
                                    if (reportSummary.topPresets.isNotEmpty()) {
                                        IrisHairlineDivider(modifier = Modifier.padding(vertical = spacing.xxs))
                                        IrisText(
                                            text = "자주 실행한 매크로",
                                            style = IrisDesign.type.sectionHeader,
                                            color = colors.contentSecondary,
                                        )
                                        reportSummary.topPresets.forEach { (name, count) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                IrisText(
                                                    text = name,
                                                    style = IrisDesign.type.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IrisText(
                                                    text = "${count}회",
                                                    style = IrisDesign.type.numericCaption,
                                                    color = colors.contentSecondary,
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
        }
    }

    IrisDialog(
        visible = showDeleteDialog,
        onDismissRequest = { showDeleteDialog = false },
        title = "보관 프리셋 삭제",
        message = deleteTarget?.let { "'${it.name}'을(를) 영구 삭제합니다." },
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            deleteTarget?.let { onDeletePreset(it.id) }
            showDeleteDialog = false
        },
    )
}

@Composable
private fun ExecutionRunRowCard(
    run: ExecutionRunRecord,
    onDelete: () -> Unit,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val (icon, tileColor) = modeVisual(run.mode)
    IrisContainerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisIconTile(icon = icon, color = tileColor, size = 40.dp, shape = IrisDesign.shapes.xs)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                IrisText(
                    text = run.presetName,
                    style = IrisDesign.type.headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IrisText(
                    text = "${ReportCalculator.formatTime(run.startedAtMs)} · ${ReportCalculator.formatCompactNumber(run.totalClicks)}회 · ${ReportCalculator.formatDuration(run.durationMs)}",
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentSecondary,
                    maxLines = 1,
                )
                IrisText(
                    text = run.stopReason,
                    style = IrisDesign.type.caption,
                    color = colors.contentTertiary,
                    maxLines = 1,
                )
            }
            IrisIconButton(
                icon = SolarIcons.Trash,
                onClick = onDelete,
                contentDescription = "기록 삭제",
                style = IconButtonStyle.Plain,
                size = 36.dp,
                tint = colors.contentTertiary,
            )
        }
    }
}

@Composable
private fun ReportKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    IrisContainerCard(
        modifier = modifier,
        contentPadding = PaddingValues(spacing.sm),
    ) {
        IrisText(
            text = label,
            style = IrisDesign.type.caption,
            color = colors.contentSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(spacing.xs))
        IrisOdometerText(
            text = value,
            style = IrisDesign.type.numericHeadline.copy(fontWeight = FontWeight.Bold),
            color = accent,
        )
    }
}

@Composable
private fun MonthlyCalendarDrilldownCard(
    month: MonthKey,
    runsByDateKey: Map<String, List<ExecutionRunRecord>>,
    selectedDateKey: String?,
    onSelectDate: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val semantic = rememberAppSemanticColors()
    val weeks = remember(month) {
        val cal = Calendar.getInstance()
        cal.set(month.year, month.month - 1, 1, 0, 0, 0)
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = MutableList<Int?>(firstDayOffset) { null } + (1..daysInMonth).toList()
        cells.chunked(7).map { row ->
            if (row.size < 7) row + List(7 - row.size) { null } else row
        }
    }
    val dayHeaders = listOf("일", "월", "화", "수", "목", "금", "토")

    IrisContainerCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(motion.smoothIntSize),
        contentPadding = PaddingValues(spacing.md),
    ) {
        IrisText(text = "일자별 실행 캘린더", style = IrisDesign.type.headline)
        Spacer(Modifier.height(spacing.sm))

        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    IrisText(
                        text = d,
                        style = IrisDesign.type.caption,
                        color = if (d == "일") colors.destructive.copy(alpha = 0.85f) else colors.contentTertiary,
                    )
                }
            }
        }
        Spacer(Modifier.height(spacing.xs))

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val dateKey = String.format(Locale.US, "%04d-%02d-%02d", month.year, month.month, day)
                            val dayRuns = runsByDateKey[dateKey].orEmpty()
                            val isSelected = selectedDateKey == dateKey
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .irisPressable(
                                        onClick = { onSelectDate(dateKey) },
                                        shape = IrisDesign.shapes.xs,
                                        pressedScale = 0.92f,
                                        haptic = IrisHaptic.Selection,
                                        lightweight = true,
                                    )
                                    .clip(IrisDesign.shapes.xs)
                                    .background(
                                        when {
                                            isSelected -> colors.accent
                                            dayRuns.isNotEmpty() -> semantic.accentSoft
                                            else -> Color.Transparent
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IrisText(
                                        text = day.toString(),
                                        style = IrisDesign.type.numericCaption.copy(
                                            fontWeight = if (dayRuns.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = when {
                                            isSelected -> colors.onAccent
                                            dayRuns.isNotEmpty() -> colors.accentText
                                            else -> colors.content
                                        },
                                    )
                                    if (dayRuns.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(4.dp)
                                                .clip(IrisDesign.shapes.pill)
                                                .background(if (isSelected) colors.onAccent else colors.accent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = selectedDateKey,
            transitionSpec = { motion.stateTransition() },
            label = "calendarDrawer",
        ) { activeDateKey ->
            if (activeDateKey != null) {
                val runs = runsByDateKey[activeDateKey].orEmpty()
                Column(
                    modifier = Modifier
                        .padding(top = spacing.sm)
                        .fillMaxWidth()
                        .clip(IrisDesign.shapes.xs)
                        .background(colors.surfaceVariant)
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    IrisText(
                        text = ReportCalculator.formatDateHeader(activeDateKey),
                        style = IrisDesign.type.numericBody,
                    )
                    if (runs.isEmpty()) {
                        IrisText(
                            text = "선택한 날짜의 실행 기록이 없습니다.",
                            style = IrisDesign.type.caption,
                            color = colors.contentSecondary,
                        )
                    } else {
                        runs.forEach { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IrisText(
                                    text = "${ReportCalculator.formatTime(r.startedAtMs).take(5)}  ${r.presetName}",
                                    style = IrisDesign.type.numericBodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IrisText(
                                    text = "${ReportCalculator.formatCompactNumber(r.totalClicks)}회 · ${ReportCalculator.formatDuration(r.durationMs)}",
                                    style = IrisDesign.type.numericCaption,
                                    color = colors.contentSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SixMonthBarChartCard(
    series: List<MonthlyBarPoint>,
    selectedMonth: MonthKey,
    onSelectMonth: (MonthKey) -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val haptics = LocalColorOSHaptics.current
    val maxVal = (series.maxOfOrNull { it.runCount } ?: 1).coerceAtLeast(1)

    val animatedRatios = series.mapIndexed { idx, pt ->
        val target = if (pt.runCount <= 0) 0.04f else (pt.runCount.toFloat() / maxVal).coerceIn(0.1f, 1f)
        key(idx) {
            animateFloatAsState(
                targetValue = target,
                animationSpec = motion.smoothFloat,
                label = "bar_$idx",
            ).value
        }
    }

    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IrisText(text = "최근 6개월 실행 추이", style = IrisDesign.type.headline)
            IrisText(text = "막대를 눌러 월 전환", style = IrisDesign.type.caption, color = colors.contentTertiary)
        }
        Spacer(Modifier.height(spacing.md))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(series) {
                    detectTapGestures { offset ->
                        if (series.isEmpty()) return@detectTapGestures
                        val slotW = size.width.toFloat() / series.size
                        val idx = (offset.x / slotW).toInt().coerceIn(0, series.lastIndex)
                        haptics.perform(IrisHaptic.Selection)
                        onSelectMonth(series[idx].month)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = series.size
                if (count == 0) return@Canvas
                val slotW = size.width / count
                val barW = (slotW * 0.48f).coerceAtMost(44.dp.toPx())
                val chartH = size.height - 8.dp.toPx()

                drawLine(
                    color = surfaces.dividerSoft,
                    start = Offset(0f, chartH),
                    end = Offset(size.width, chartH),
                    strokeWidth = 0.5.dp.toPx(),
                )

                series.forEachIndexed { idx, pt ->
                    val ratio = animatedRatios.getOrElse(idx) { 0.04f }
                    val barH = chartH * ratio
                    val x = idx * slotW + (slotW - barW) / 2f
                    val y = chartH - barH
                    val isSel = pt.month == selectedMonth
                    drawRoundRect(
                        color = when {
                            isSel -> colors.accent
                            pt.runCount > 0 -> colors.accent.copy(alpha = 0.28f)
                            else -> colors.surfaceVariant
                        },
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(spacing.xs))
        Row(modifier = Modifier.fillMaxWidth()) {
            series.forEach { pt ->
                val isSel = pt.month == selectedMonth
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .irisPressable(
                            onClick = { onSelectMonth(pt.month) },
                            shape = IrisDesign.shapes.xs,
                            pressedScale = 0.94f,
                            haptic = IrisHaptic.Selection,
                            lightweight = true,
                        )
                        .clip(IrisDesign.shapes.xs)
                        .padding(vertical = spacing.xxs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IrisText(
                        text = pt.runCount.toString(),
                        style = IrisDesign.type.numericCaption.copy(
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (isSel) colors.accentText else colors.contentTertiary,
                    )
                    IrisText(
                        text = pt.month.shortLabel(),
                        style = IrisDesign.type.numericCaption.copy(
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (isSel) colors.content else colors.contentTertiary,
                    )
                }
            }
        }
    }
}
