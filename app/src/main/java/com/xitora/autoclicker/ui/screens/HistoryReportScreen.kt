package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.xitora.autoclicker.ui.icons.AppIcons
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisDivider
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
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
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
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
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item(key = "history_filters") {
                Box(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                    IrisChipRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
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
                    IrisSectionHeader("보관된 매크로 (${archivedPresets.size})", topPadding = 16.dp)
                }
                items(archivedPresets, key = { "arch_${it.id}" }) { preset ->
                    val (icon, tileColor) = modeVisual(preset.mode)
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                        IrisCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IrisIconTile(icon = icon, color = tileColor, size = 38.dp, shape = IrisTheme.shapes.small)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IrisText(
                                        text = preset.name,
                                        style = IrisTheme.typography.headline,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IrisText(
                                        text = "${preset.shortCode} · ${preset.mode.shortLabel}",
                                        style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                                        color = colors.contentTertiary,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    IrisCompactButton(
                                        text = "복원",
                                        containerColor = semantic.accentSoft,
                                        contentColor = colors.accentText,
                                        onClick = { onRestoreArchived(preset.id) },
                                    )
                                    IrisIconButton(
                                        icon = IrisIcons.Trash,
                                        onClick = {
                                            deleteTarget = preset
                                            showDeleteDialog = true
                                        },
                                        contentDescription = "삭제",
                                        style = IconButtonStyle.Plain,
                                        size = 34.dp,
                                        tint = colors.destructive,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (subFilter != HistorySubFilter.ARCHIVED) {
                if (groupedRuns.isEmpty() && (subFilter == HistorySubFilter.RUNS || archivedPresets.isEmpty())) {
                    item(key = "history_empty") {
                        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                            IrisEmptyStateCard(
                                icon = AppIcons.History,
                                title = "실행 기록이 없습니다",
                                description = "오버레이에서 자동 클릭을 실행하고 중지하면 자동으로 기록이 쌓입니다.",
                            )
                        }
                    }
                } else {
                    groupedRuns.forEach { (dateKey, runs) ->
                        item(key = "date_hdr_$dateKey") {
                            IrisSectionHeader(
                                text = ReportCalculator.formatDateHeader(dateKey),
                                topPadding = 18.dp,
                                trailing = {
                                    IrisStatusPill(
                                        text = "${runs.size}건",
                                        containerColor = colors.surfaceVariant,
                                        contentColor = colors.contentSecondary,
                                    )
                                },
                            )
                        }
                        items(runs, key = { it.id }) { run ->
                            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                                ExecutionRunRowCard(run = run, onDelete = { onDeleteRun(run.id) })
                            }
                        }
                    }
                }
            }
        } else {
            // === 월별 리포트 모드 ===
            item(key = "month_nav") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    IrisCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IrisIconButton(
                                icon = AppIcons.ChevronLeft,
                                onClick = {
                                    onSelectMonth(selectedMonth.plusMonths(-1))
                                    selectedDateKey = null
                                },
                                contentDescription = "이전 달",
                                style = IconButtonStyle.Plain,
                            )
                            IrisText(
                                text = selectedMonth.label(),
                                style = IrisTheme.typography.title.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            IrisIconButton(
                                icon = IrisIcons.ChevronRight,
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
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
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
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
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
                Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                    IrisCard(modifier = Modifier.fillMaxWidth()) {
                        IrisText(text = "모드 · 매크로 인사이트", style = IrisTheme.typography.headline)
                        Spacer(Modifier.height(14.dp))
                        if (reportSummary.modeBreakdown.isEmpty()) {
                            IrisText(
                                text = "이달 실행 데이터가 아직 없습니다.",
                                style = IrisTheme.typography.bodySmall,
                                color = colors.contentSecondary,
                            )
                        } else {
                            val total = reportSummary.totalRuns.coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                reportSummary.modeBreakdown.forEach { (mode, count) ->
                                    val ratio = (count.toFloat() / total).coerceIn(0f, 1f)
                                    val (_, modeColor) = modeVisual(mode)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            IrisText(text = mode.label, style = IrisTheme.typography.body)
                                            IrisText(
                                                text = "${count}회 (${(ratio * 100).toInt()}%)",
                                                style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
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
                                    IrisDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    IrisText(
                                        text = "자주 실행한 매크로",
                                        style = IrisTheme.typography.sectionHeader,
                                        color = colors.contentSecondary,
                                    )
                                    reportSummary.topPresets.forEach { (name, count) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            IrisText(
                                                text = name,
                                                style = IrisTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IrisText(
                                                text = "${count}회",
                                                style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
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
    val (icon, tileColor) = modeVisual(run.mode)
    IrisCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IrisIconTile(icon = icon, color = tileColor, size = 38.dp, shape = IrisTheme.shapes.small)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IrisText(
                    text = run.presetName,
                    style = IrisTheme.typography.headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IrisText(
                    text = "${ReportCalculator.formatTime(run.startedAtMs)} · ${ReportCalculator.formatCompactNumber(run.totalClicks)}회 · ${ReportCalculator.formatDuration(run.durationMs)}",
                    style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.contentSecondary,
                    maxLines = 1,
                )
                IrisText(
                    text = run.stopReason,
                    style = IrisTheme.typography.caption,
                    color = colors.contentTertiary,
                    maxLines = 1,
                )
            }
            IrisIconButton(
                icon = IrisIcons.Trash,
                onClick = onDelete,
                contentDescription = "기록 삭제",
                style = IconButtonStyle.Plain,
                size = 34.dp,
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
    IrisCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        IrisText(
            text = label,
            style = IrisTheme.typography.caption,
            color = colors.contentSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        IrisOdometerText(
            text = value,
            style = IrisTheme.typography.headline.copy(fontWeight = FontWeight.Bold),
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

    IrisCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        contentPadding = PaddingValues(14.dp),
    ) {
        IrisText(text = "일자별 실행 캘린더", style = IrisTheme.typography.headline)
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    IrisText(
                        text = d,
                        style = IrisTheme.typography.caption,
                        color = if (d == "일") colors.destructive.copy(alpha = 0.85f) else colors.contentTertiary,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    .clip(IrisTheme.shapes.small)
                                    .background(
                                        when {
                                            isSelected -> colors.accent
                                            dayRuns.isNotEmpty() -> semantic.accentSoft
                                            else -> Color.Transparent
                                        },
                                    )
                                    .clickable { onSelectDate(dateKey) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IrisText(
                                        text = day.toString(),
                                        style = IrisTheme.typography.caption.copy(
                                            fontWeight = if (dayRuns.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontFeatureSettings = "tnum",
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
                                                .clip(CircleShape)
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

        AnimatedVisibility(visible = selectedDateKey != null) {
            val runs = selectedDateKey?.let { runsByDateKey[it] }.orEmpty()
            Column(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(IrisTheme.shapes.small)
                    .background(colors.surfaceVariant)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IrisText(
                    text = selectedDateKey?.let { ReportCalculator.formatDateHeader(it) }.orEmpty(),
                    style = IrisTheme.typography.body.copy(fontFeatureSettings = "tnum"),
                )
                if (runs.isEmpty()) {
                    IrisText(
                        text = "선택한 날짜의 실행 기록이 없습니다.",
                        style = IrisTheme.typography.caption,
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
                                style = IrisTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IrisText(
                                text = "${ReportCalculator.formatCompactNumber(r.totalClicks)}회 · ${ReportCalculator.formatDuration(r.durationMs)}",
                                style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                                color = colors.contentSecondary,
                            )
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
    val maxVal = (series.maxOfOrNull { it.runCount } ?: 1).coerceAtLeast(1)

    IrisCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IrisText(text = "최근 6개월 실행 추이", style = IrisTheme.typography.headline)
            IrisText(text = "막대를 눌러 월 전환", style = IrisTheme.typography.caption, color = colors.contentTertiary)
        }
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(series) {
                    detectTapGestures { offset ->
                        if (series.isEmpty()) return@detectTapGestures
                        val slotW = size.width.toFloat() / series.size
                        val idx = (offset.x / slotW).toInt().coerceIn(0, series.lastIndex)
                        onSelectMonth(series[idx].month)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = series.size
                if (count == 0) return@Canvas
                val slotW = size.width / count
                val barW = (slotW * 0.48f).coerceAtMost(44.dp.toPx())
                val chartH = size.height - 6.dp.toPx()

                drawLine(
                    color = colors.divider,
                    start = Offset(0f, chartH),
                    end = Offset(size.width, chartH),
                    strokeWidth = 1.dp.toPx(),
                )

                series.forEachIndexed { idx, pt ->
                    val ratio = if (pt.runCount <= 0) 0.04f else (pt.runCount.toFloat() / maxVal).coerceIn(0.1f, 1f)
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
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            series.forEach { pt ->
                val isSel = pt.month == selectedMonth
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectMonth(pt.month) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IrisText(
                        text = pt.runCount.toString(),
                        style = IrisTheme.typography.caption.copy(
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isSel) colors.accentText else colors.contentTertiary,
                    )
                    IrisText(
                        text = pt.month.shortLabel(),
                        style = IrisTheme.typography.caption.copy(
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isSel) colors.content else colors.contentTertiary,
                    )
                }
            }
        }
    }
}
