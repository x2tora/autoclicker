package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.MonthKey
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.OdometerText
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraDivider
import com.xitora.autoclicker.ui.components.tora.ToraEmptyState
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraSegmentedTabs
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll
import com.xitora.autoclicker.util.ShareCardGenerator
import java.util.Calendar
import java.util.Locale

private enum class HistorySubFilter(val label: String) {
    ALL("전체"),
    RUNS("실행 기록"),
    ARCHIVED("보관된 매크로")
}

@Composable
fun HistoryReportScreen(
    state: AutoClickerDataState,
    executionRuns: List<ExecutionRunRecord>,
    scrollToTopTrigger: Int,
    onOpenSettings: () -> Unit,
    onRestoreArchived: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDeleteRun: (String) -> Unit,
    onBuildCsv: () -> String,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors
    val listState = rememberLazyListState()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = 기록, 1 = 월별 리포트
    var searchQuery by remember { mutableStateOf("") }
    var subFilter by remember { mutableStateOf(HistorySubFilter.ALL) }
    var selectedMonth by remember { mutableStateOf(MonthKey.current()) }
    var selectedDateKey by remember { mutableStateOf<String?>(null) }
    var pendingDeletePreset by remember { mutableStateOf<ClickPreset?>(null) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "기록 · 리포트",
            subtitle = if (modeTab == 0) "실행 기록 ${executionRuns.size}건 · 보관 ${state.presets.count { it.isArchived }}개" else selectedMonth.label(),
            collapsedFraction = collapsedFraction,
            actions = {
                if (modeTab == 0) {
                    ToraIconButton(
                        icon = ToraIcons.Export,
                        onClick = {
                            if (executionRuns.isEmpty()) {
                                onFeedback("내보낼 실행 기록이 없습니다.")
                                return@ToraIconButton
                            }
                            val csv = onBuildCsv()
                            val fname = "autoclicker_history_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.csv"
                            val file = ShareCardGenerator.writeCsvFile(context, csv, fname)
                            ShareCardGenerator.shareFile(context, file, "text/csv", "CSV 내보내기")
                        },
                        contentDescription = "CSV 내보내기"
                    )
                }
                ToraIconButton(
                    icon = ToraIcons.Settings,
                    onClick = onOpenSettings,
                    contentDescription = "설정"
                )
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            ToraSegmentedTabs(
                tabs = listOf("기록", "월별 리포트"),
                selectedIndex = modeTab,
                onSelect = { modeTab = it }
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (modeTab == 0) {
                item(key = "history_search") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToraTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "매크로명, 모드, 날짜, 종료사유 검색",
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HistorySubFilter.entries.forEach { f ->
                                ToraChip(
                                    label = f.label,
                                    selected = subFilter == f,
                                    count = when (f) {
                                        HistorySubFilter.ALL -> filteredRuns.size + archivedPresets.size
                                        HistorySubFilter.RUNS -> filteredRuns.size
                                        HistorySubFilter.ARCHIVED -> archivedPresets.size
                                    },
                                    onClick = { subFilter = f }
                                )
                            }
                        }
                    }
                }

                // Archived presets section
                if (subFilter != HistorySubFilter.RUNS && archivedPresets.isNotEmpty()) {
                    item(key = "archived_hdr") {
                        BasicText(
                            text = "보관된 매크로 (${archivedPresets.size})",
                            style = ToraTheme.typography.titleSmall.copy(
                                color = colors.textSecondary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                    items(archivedPresets, key = { "arch_${it.id}" }) { preset ->
                        val (icon, tint, softBg) = modeVisual(preset.mode)
                        ToraCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp)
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
                                        .background(softBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ToraDuotoneIcon(icon = icon, tint = tint, size = 20.dp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    BasicText(
                                        text = preset.name,
                                        style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    BasicText(
                                        text = "${preset.shortCode} · ${preset.mode.shortLabel}",
                                        style = ToraTheme.typography.code.copy(color = colors.textTertiary)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ToraButton(
                                        text = "복원",
                                        style = ToraButtonStyle.TONAL,
                                        height = 32.dp,
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        onClick = { onRestoreArchived(preset.id) }
                                    )
                                    ToraIconButton(
                                        icon = ToraIcons.Trash,
                                        tint = colors.error,
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        onClick = { pendingDeletePreset = preset }
                                    )
                                }
                            }
                        }
                    }
                }

                // Date-grouped execution runs
                if (subFilter != HistorySubFilter.ARCHIVED) {
                    if (groupedRuns.isEmpty() && (subFilter == HistorySubFilter.RUNS || archivedPresets.isEmpty())) {
                        item(key = "history_empty") {
                            ToraCard(modifier = Modifier.fillMaxWidth()) {
                                ToraEmptyState(
                                    icon = ToraIcons.History,
                                    title = "실행 기록이 없습니다",
                                    description = "오버레이에서 자동 클릭을 실행하고 중지하면 자동으로 기록이 쌓입니다."
                                )
                            }
                        }
                    } else {
                        groupedRuns.forEach { (dateKey, runs) ->
                            item(key = "date_hdr_$dateKey") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicText(
                                        text = ReportCalculator.formatDateHeader(dateKey),
                                        style = ToraTheme.typography.titleSmall.copy(
                                            color = colors.textSecondary,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                    ToraBadge(
                                        text = "${runs.size}건",
                                        backgroundColor = colors.neutralSoft,
                                        contentColor = colors.onNeutralSoft
                                    )
                                }
                            }
                            items(runs, key = { it.id }) { run ->
                                ExecutionRunRowCard(
                                    run = run,
                                    onDelete = { onDeleteRun(run.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                // === 월별 리포트 모드 ===
                item(key = "month_nav") {
                    ToraCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ToraIconButton(
                                icon = ToraIcons.ChevronLeft,
                                onClick = {
                                    selectedMonth = selectedMonth.plusMonths(-1)
                                    selectedDateKey = null
                                },
                                contentDescription = "이전 달"
                            )
                            BasicText(
                                text = selectedMonth.label(),
                                style = ToraTheme.typography.titleLarge.copy(
                                    color = colors.textPrimary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            ToraIconButton(
                                icon = ToraIcons.ChevronRight,
                                onClick = {
                                    selectedMonth = selectedMonth.plusMonths(1)
                                    selectedDateKey = null
                                },
                                contentDescription = "다음 달"
                            )
                        }
                    }
                }

                // Monthly KPI Strip
                item(key = "month_kpis") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportKpiTile("총 실행", "${reportSummary.totalRuns}회", colors.brand, Modifier.weight(1f))
                        ReportKpiTile("총 클릭", ReportCalculator.formatCompactNumber(reportSummary.totalClicks), colors.success, Modifier.weight(1f))
                        ReportKpiTile("누적 시간", ReportCalculator.formatDuration(reportSummary.totalDurationMs), colors.warning, Modifier.weight(1f))
                    }
                }

                // Interactive Date-Tap Inline Drilldown Calendar
                item(key = "calendar_card") {
                    MonthlyCalendarDrilldownCard(
                        month = selectedMonth,
                        runsByDateKey = reportSummary.runsByDateKey,
                        selectedDateKey = selectedDateKey,
                        onSelectDate = { key ->
                            selectedDateKey = if (selectedDateKey == key) null else key
                        }
                    )
                }

                // 6-Month Bar Chart (tap bar to switch active month)
                item(key = "six_month_chart") {
                    SixMonthBarChartCard(
                        series = sixMonthSeries,
                        selectedMonth = selectedMonth,
                        onSelectMonth = { mk ->
                            selectedMonth = mk
                            selectedDateKey = null
                        }
                    )
                }

                // Top Modes & Presets Insights
                item(key = "insights_card") {
                    ToraCard(modifier = Modifier.fillMaxWidth()) {
                        BasicText(
                            text = "모드 · 매크로 인사이트",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        Spacer(Modifier.height(12.dp))
                        if (reportSummary.modeBreakdown.isEmpty()) {
                            BasicText(
                                text = "이달 실행 데이터가 아직 없습니다.",
                                style = ToraTheme.typography.bodyMedium.copy(color = colors.textTertiary)
                            )
                        } else {
                            val total = reportSummary.totalRuns.coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                reportSummary.modeBreakdown.forEach { (mode, count) ->
                                    val ratio = (count.toFloat() / total).coerceIn(0f, 1f)
                                    val (_, tint, _) = modeVisual(mode)
                                    InsightProgressRow(
                                        label = mode.label,
                                        valueText = "${count}회 (${(ratio * 100).toInt()}%)",
                                        ratio = ratio,
                                        barColor = tint
                                    )
                                }
                                if (reportSummary.topPresets.isNotEmpty()) {
                                    ToraDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    BasicText(
                                        text = "자주 실행한 매크로",
                                        style = ToraTheme.typography.labelMedium.copy(color = colors.textTertiary)
                                    )
                                    reportSummary.topPresets.forEach { (name, count) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            BasicText(
                                                text = name,
                                                style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            BasicText(
                                                text = "${count}회",
                                                style = ToraTheme.typography.code.copy(color = colors.textSecondary)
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

    pendingDeletePreset?.let { preset ->
        ConfirmActionDialog(
            title = "보관 프리셋 삭제",
            message = "'${preset.name}'을(를) 영구 삭제합니다.",
            confirmText = "삭제",
            isDestructive = true,
            onConfirm = { onDeletePreset(preset.id) },
            onDismiss = { pendingDeletePreset = null }
        )
    }
}

@Composable
private fun ExecutionRunRowCard(
    run: ExecutionRunRecord,
    onDelete: () -> Unit
) {
    val colors = ToraTheme.colors
    val (icon, tint, softBg) = modeVisual(run.mode)
    ToraCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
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
                    .background(softBg),
                contentAlignment = Alignment.Center
            ) {
                ToraDuotoneIcon(icon = icon, tint = tint, size = 20.dp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = run.presetName,
                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                BasicText(
                    text = "${ReportCalculator.formatTime(run.startedAtMs)} · ${ReportCalculator.formatCompactNumber(run.totalClicks)}회 · ${ReportCalculator.formatDuration(run.durationMs)}",
                    style = ToraTheme.typography.code.copy(color = colors.textSecondary),
                    maxLines = 1
                )
                BasicText(
                    text = run.stopReason,
                    style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                )
            }
            ToraIconButton(
                icon = ToraIcons.Trash,
                tint = colors.textTertiary,
                size = 32.dp,
                iconSize = 16.dp,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun ReportKpiTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    ToraCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        BasicText(
            text = label,
            style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary),
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        OdometerText(
            text = value,
            style = ToraTheme.typography.metricMedium,
            color = accent
        )
    }
}

@Composable
private fun MonthlyCalendarDrilldownCard(
    month: MonthKey,
    runsByDateKey: Map<String, List<ExecutionRunRecord>>,
    selectedDateKey: String?,
    onSelectDate: (String) -> Unit
) {
    val colors = ToraTheme.colors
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

    ToraCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        contentPadding = PaddingValues(14.dp)
    ) {
        BasicText(
            text = "일자별 실행 캘린더",
            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
        )
        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    BasicText(
                        text = d,
                        style = ToraTheme.typography.labelSmall.copy(
                            color = if (d == "일") colors.error.copy(alpha = 0.8f) else colors.textTertiary
                        )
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
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> colors.brand
                                            dayRuns.isNotEmpty() -> colors.brandSoft
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDate(dateKey) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    BasicText(
                                        text = day.toString(),
                                        style = ToraTheme.typography.labelMedium.copy(
                                            color = when {
                                                isSelected -> colors.onBrand
                                                dayRuns.isNotEmpty() -> colors.onBrandSoft
                                                else -> colors.textPrimary
                                            },
                                            fontWeight = if (dayRuns.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                    if (dayRuns.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) colors.onBrand else colors.brand)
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
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceSecondary)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicText(
                    text = selectedDateKey?.let { ReportCalculator.formatDateHeader(it) }.orEmpty(),
                    style = ToraTheme.typography.labelLarge.copy(
                        color = colors.textPrimary,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (runs.isEmpty()) {
                    BasicText(
                        text = "선택한 날짜의 실행 기록이 없습니다.",
                        style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                    )
                } else {
                    runs.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "${ReportCalculator.formatTime(r.startedAtMs).take(5)}  ${r.presetName}",
                                style = ToraTheme.typography.bodySmall.copy(
                                    color = colors.textPrimary,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            BasicText(
                                text = "${ReportCalculator.formatCompactNumber(r.totalClicks)}회 · ${ReportCalculator.formatDuration(r.durationMs)}",
                                style = ToraTheme.typography.code.copy(color = colors.textSecondary)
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
    series: List<com.xitora.autoclicker.domain.MonthlyBarPoint>,
    selectedMonth: MonthKey,
    onSelectMonth: (MonthKey) -> Unit
) {
    val colors = ToraTheme.colors
    val maxVal = (series.maxOfOrNull { it.runCount } ?: 1).coerceAtLeast(1)

    ToraCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "최근 6개월 실행 추이",
                style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
            )
            BasicText(
                text = "막대를 눌러 월 전환",
                style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
            )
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
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = series.size
                if (count == 0) return@Canvas
                val slotW = size.width / count
                val barW = (slotW * 0.48f).coerceAtMost(44.dp.toPx())
                val chartH = size.height - 6.dp.toPx()

                // Baseline
                drawLine(
                    color = colors.divider,
                    start = Offset(0f, chartH),
                    end = Offset(size.width, chartH),
                    strokeWidth = 1.dp.toPx()
                )

                series.forEachIndexed { idx, pt ->
                    val ratio = if (pt.runCount <= 0) 0.04f else (pt.runCount.toFloat() / maxVal).coerceIn(0.1f, 1f)
                    val barH = chartH * ratio
                    val x = idx * slotW + (slotW - barW) / 2f
                    val y = chartH - barH
                    val isSel = pt.month == selectedMonth
                    drawRoundRect(
                        color = when {
                            isSel -> colors.brand
                            pt.runCount > 0 -> colors.brand.copy(alpha = 0.28f)
                            else -> colors.surfaceSecondary
                        },
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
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
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BasicText(
                        text = pt.runCount.toString(),
                        style = ToraTheme.typography.labelSmall.copy(
                            color = if (isSel) colors.brand else colors.textTertiary,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    BasicText(
                        text = pt.month.shortLabel(),
                        style = ToraTheme.typography.labelSmall.copy(
                            color = if (isSel) colors.textPrimary else colors.textTertiary,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightProgressRow(
    label: String,
    valueText: String,
    ratio: Float,
    barColor: androidx.compose.ui.graphics.Color
) {
    val colors = ToraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BasicText(
                text = label,
                style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary)
            )
            BasicText(
                text = valueText,
                style = ToraTheme.typography.code.copy(color = colors.textSecondary)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceSecondary)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio.coerceIn(0.02f, 1f))
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }
    }
}
