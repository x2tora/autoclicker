package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.MonthKey
import com.xitora.autoclicker.domain.MonthlyBarPoint
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.adaptiveIconTint
import com.xitora.autoclicker.ui.theme.iris.localizedTitle
import com.xitora.autoclicker.ui.theme.iris.titleRes
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.content.IrisTicketDivider
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.IrisTicketShape
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisDialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RunHistoryScreen(
    executionRuns: List<ExecutionRunRecord>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteRun: (String) -> Unit,
    onClearAllRuns: () -> Unit = {},
    onRestoreRuns: (List<ExecutionRunRecord>) -> Unit = {},
    onUndoableMessage: (message: String, actionLabel: String, onAction: () -> Unit) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion

    val currentMonth = remember { MonthKey.current() }
    var calendarMonth by remember { mutableStateOf(currentMonth) }
    var selectedDateKey by remember { mutableStateOf<String?>(null) }
    var selectedMonthFilter by remember { mutableStateOf<MonthKey?>(null) }
    var selectedModeFilter by remember { mutableStateOf<ClickMode?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    val todayKey = remember { ReportCalculator.formatDateKey(System.currentTimeMillis()) }
    val todayCount = remember(executionRuns, todayKey) { executionRuns.count { it.dateKey == todayKey } }
    val totalClicks = remember(executionRuns) { executionRuns.sumOf { it.totalClicks } }

    val runCountsByDate = remember(executionRuns) {
        executionRuns.groupingBy { it.dateKey }.eachCount()
    }
    val sixMonthSeries = remember(executionRuns, currentMonth) {
        ReportCalculator.computeSixMonthSeries(executionRuns, currentMonth)
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    val filteredRuns = remember(
        executionRuns,
        selectedDateKey,
        selectedMonthFilter,
        selectedModeFilter,
        normalizedQuery,
    ) {
        executionRuns.filter { run ->
            val matchesDate = selectedDateKey == null || run.dateKey == selectedDateKey
            val matchesMonth = selectedMonthFilter == null || run.dateKey.startsWith(selectedMonthFilter!!.prefix())
            val matchesMode = selectedModeFilter == null || run.mode == selectedModeFilter
            val matchesQuery = normalizedQuery.isEmpty() ||
                run.presetName.lowercase().contains(normalizedQuery) ||
                run.stopReason.lowercase().contains(normalizedQuery) ||
                run.dateKey.contains(normalizedQuery) ||
                context.getString(run.mode.titleRes()).lowercase().contains(normalizedQuery)
            matchesDate && matchesMonth && matchesMode && matchesQuery
        }
    }

    val groupedByDate = remember(filteredRuns) {
        filteredRuns.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
    }

    val hasActiveFilter = selectedDateKey != null ||
        selectedMonthFilter != null ||
        selectedModeFilter != null ||
        normalizedQuery.isNotEmpty()

    val activeLocale = remember {
        context.resources.configuration.locales.get(0) ?: Locale.getDefault()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        flingBehavior = rememberIrisFlingBehavior(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        // Hero summary ticket card
        item(key = "history_summary_hero") {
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
                    glowColor = colors.accent,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { topSectionHeightPx = it.height }
                            .padding(spacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.semantics(mergeDescendants = true) {},
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IrisText(
                                text = stringResource(R.string.history_hero_total_clicks),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            IrisOdometerText(
                                text = ReportCalculator.formatCompactNumber(totalClicks),
                                style = IrisDesign.type.display,
                                color = colors.content,
                            )
                        }
                        IrisCompactButton(
                            text = stringResource(R.string.history_hero_export_csv),
                            leadingIcon = SolarIcons.Export,
                            containerColor = if (executionRuns.isNotEmpty()) surfaces.accentSoft else colors.surfaceVariant,
                            contentColor = if (executionRuns.isNotEmpty()) colors.accentText else colors.contentSecondary,
                            onClick = onExportCsv,
                        )
                    }
                    IrisTicketDivider(color = colors.content.copy(alpha = if (colors.isDark) 0.18f else 0.14f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        SummaryMetricChip(
                            label = stringResource(R.string.history_metric_total_runs),
                            value = stringResource(R.string.history_count_suffix, executionRuns.size),
                            modifier = Modifier.weight(1f),
                        )
                        SummaryMetricChip(
                            label = stringResource(R.string.history_metric_today_runs),
                            value = stringResource(R.string.history_count_suffix, todayCount),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 6-Month Bar Chart with tap-to-filter
        item(key = "six_month_chart") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                SixMonthBarChartCard(
                    points = sixMonthSeries,
                    selectedMonth = selectedMonthFilter,
                    onSelectMonth = { month ->
                        if (selectedMonthFilter == month) {
                            selectedMonthFilter = null
                        } else {
                            selectedMonthFilter = month
                            selectedDateKey = null
                            calendarMonth = month
                        }
                    },
                )
            }
        }

        // Monthly Calendar Grid with tap-to-filter
        item(key = "monthly_calendar") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                MonthlyCalendarCard(
                    month = calendarMonth,
                    todayKey = todayKey,
                    selectedDateKey = selectedDateKey,
                    runCountsByDate = runCountsByDate,
                    locale = activeLocale,
                    onPrevMonth = { calendarMonth = calendarMonth.plusMonths(-1) },
                    onNextMonth = { calendarMonth = calendarMonth.plusMonths(1) },
                    onSelectDate = { dateKey ->
                        if (selectedDateKey == dateKey) {
                            selectedDateKey = null
                        } else {
                            selectedDateKey = dateKey
                            selectedMonthFilter = null
                        }
                    },
                )
            }
        }

        // Search input + Click mode filter chips
        item(key = "history_search") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.md)) {
                IrisSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.history_search_placeholder),
                    cancelText = stringResource(R.string.action_cancel),
                    clearContentDescription = stringResource(R.string.action_clear),
                )
            }
        }

        item(key = "history_mode_chips") {
            IrisChipRow(
                modifier = Modifier.padding(top = spacing.sm),
                contentPadding = PaddingValues(horizontal = spacing.md),
            ) {
                item {
                    IrisChip(
                        text = stringResource(R.string.history_filter_all),
                        selected = selectedModeFilter == null,
                        onClick = { selectedModeFilter = null },
                    )
                }
                ClickMode.entries.forEach { mode ->
                    item {
                        IrisChip(
                            text = mode.localizedTitle(),
                            selected = selectedModeFilter == mode,
                            onClick = {
                                selectedModeFilter = if (selectedModeFilter == mode) null else mode
                            },
                        )
                    }
                }
                if (selectedDateKey != null || selectedMonthFilter != null) {
                    item {
                        val label = selectedDateKey
                            ?: selectedMonthFilter?.let { stringResource(R.string.history_month_label, it.year, it.month) }
                            ?: ""
                        IrisChip(
                            text = label,
                            selected = true,
                            trailingIcon = SolarIcons.Close,
                            onClick = {
                                selectedDateKey = null
                                selectedMonthFilter = null
                            },
                        )
                    }
                }
            }
        }

        item(key = "recent_runs_hdr") {
            IrisSectionHeader(
                text = stringResource(R.string.history_section_records, filteredRuns.size),
                topPadding = spacing.md,
                trailing = if (executionRuns.isNotEmpty()) {
                    {
                        IrisTextButton(
                            text = stringResource(R.string.history_delete_all),
                            color = colors.destructive,
                            onClick = { showDeleteAllConfirm = true },
                        )
                    }
                } else null,
            )
        }

        if (filteredRuns.isEmpty()) {
            item(key = "recent_runs_empty") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                    IrisEmptyStateCard(
                        icon = SolarIcons.HistoryFilled,
                        title = stringResource(
                            if (hasActiveFilter) R.string.history_empty_filtered_title else R.string.history_empty_title,
                        ),
                        description = stringResource(
                            if (hasActiveFilter) R.string.history_empty_filtered_desc else R.string.history_empty_desc,
                        ),
                        actionLabel = if (hasActiveFilter) stringResource(R.string.action_reset_filters) else null,
                        onAction = if (hasActiveFilter) {
                            {
                                selectedDateKey = null
                                selectedMonthFilter = null
                                selectedModeFilter = null
                                searchQuery = ""
                            }
                        } else null,
                    )
                }
            }
        } else {
            groupedByDate.forEach { (dateKey, dayRuns) ->
                stickyHeader(key = "hdr_$dateKey") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surfaces.canvas.copy(alpha = 0.94f))
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IrisText(
                                text = formatLocalizedDateHeader(dateKey, activeLocale),
                                style = IrisDesign.type.sectionHeader.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.contentSecondary,
                            )
                            IrisText(
                                text = stringResource(R.string.history_count_suffix, dayRuns.size),
                                style = IrisDesign.type.numericCaption,
                                color = colors.contentTertiary,
                            )
                        }
                    }
                }
                itemsIndexed(dayRuns, key = { _, run -> "run_${run.id}" }) { idx, run ->
                    Box(
                        Modifier
                            .animateItem(placementSpec = motion.smoothIntOffset)
                            .padding(start = spacing.md, end = spacing.md, bottom = spacing.sm),
                    ) {
                        IrisStaggeredItem(index = idx) {
                            HistoryRunCard(
                                run = run,
                                onDelete = { onDeleteRun(run.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    IrisDialog(
        visible = showDeleteAllConfirm,
        onDismissRequest = { showDeleteAllConfirm = false },
        title = stringResource(R.string.history_delete_all_title),
        message = stringResource(R.string.history_delete_all_message, executionRuns.size),
        confirmText = stringResource(R.string.history_delete_all),
        dismissText = stringResource(R.string.action_cancel),
        destructive = true,
        onConfirm = {
            showDeleteAllConfirm = false
            val snapshot = executionRuns.toList()
            onClearAllRuns()
            selectedDateKey = null
            selectedMonthFilter = null
            onUndoableMessage(
                context.getString(R.string.history_deleted_all_toast, snapshot.size),
                context.getString(R.string.history_undo),
            ) {
                onRestoreRuns(snapshot)
            }
        },
    )
}

private fun formatLocalizedDateHeader(dateKey: String, locale: Locale): String {
    return if (locale.language == Locale.KOREAN.language) {
        ReportCalculator.formatDateHeader(dateKey)
    } else {
        runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            SimpleDateFormat("MMM d, yyyy (EEE)", locale).format(date)
        }.getOrDefault(dateKey)
    }
}

@Composable
private fun SixMonthBarChartCard(
    points: List<MonthlyBarPoint>,
    selectedMonth: MonthKey?,
    onSelectMonth: (MonthKey) -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val maxRuns = remember(points) { points.maxOfOrNull { it.runCount }?.coerceAtLeast(1) ?: 1 }
    val selectedStateLabel = stringResource(R.string.history_calendar_state_selected)
    val unselectedStateLabel = stringResource(R.string.history_calendar_state_unselected)

    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IrisText(
                text = stringResource(R.string.history_chart_title),
                style = IrisDesign.type.headline,
            )
            if (selectedMonth != null) {
                IrisTextButton(
                    text = stringResource(R.string.history_chart_clear_hint),
                    color = colors.accentText,
                    onClick = { onSelectMonth(selectedMonth) },
                )
            }
        }
        Spacer(Modifier.height(spacing.md))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.Bottom,
        ) {
            points.forEach { point ->
                val isSelected = selectedMonth == point.month
                val targetRatio = if (point.runCount == 0) 0.05f else (point.runCount.toFloat() / maxRuns.toFloat()).coerceIn(0.14f, 1f)
                val barRatio by animateFloatAsState(targetValue = targetRatio, label = "bar_${point.month.prefix()}")
                val monthLabel = stringResource(R.string.history_month_label, point.month.year, point.month.month)
                val barCd = stringResource(
                    R.string.history_chart_bar_cd,
                    monthLabel,
                    point.runCount,
                    ReportCalculator.formatCompactNumber(point.totalClicks),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(IrisDesign.shapes.xs)
                        .clickable { onSelectMonth(point.month) }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            selected = isSelected
                            contentDescription = barCd
                            stateDescription = if (isSelected) selectedStateLabel else unselectedStateLabel
                        }
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    IrisText(
                        text = if (point.runCount > 0) point.runCount.toString() else "",
                        style = IrisDesign.type.numericCaption,
                        color = if (isSelected) colors.accentText else colors.contentTertiary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .fillMaxHeight(barRatio)
                                .clip(IrisDesign.shapes.xs)
                                .background(
                                    when {
                                        isSelected -> colors.accent
                                        point.runCount > 0 -> colors.accent.copy(alpha = if (IrisDesign.surfaces.isDark) 0.56f else 0.48f)
                                        else -> surfaces.dividerSoft
                                    },
                                ),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    IrisText(
                        text = stringResource(R.string.history_month_short, point.month.month),
                        style = IrisDesign.type.numericCaption.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) colors.accentText else colors.contentSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyCalendarCard(
    month: MonthKey,
    todayKey: String,
    selectedDateKey: String?,
    runCountsByDate: Map<String, Int>,
    locale: Locale,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val selectedStateLabel = stringResource(R.string.history_calendar_state_selected)
    val unselectedStateLabel = stringResource(R.string.history_calendar_state_unselected)

    val dayNames = remember(locale) {
        if (locale.language == Locale.KOREAN.language) {
            listOf("일", "월", "화", "수", "목", "금", "토")
        } else {
            listOf("S", "M", "T", "W", "T", "F", "S")
        }
    }

    val (leadingBlanks, daysInMonth) = remember(month) {
        val cal = Calendar.getInstance()
        cal.set(month.year, month.month - 1, 1, 0, 0, 0)
        val firstDow = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        firstDow to maxDay
    }

    val cells = remember(leadingBlanks, daysInMonth) {
        val list = mutableListOf<Int?>()
        repeat(leadingBlanks) { list.add(null) }
        for (d in 1..daysInMonth) list.add(d)
        while (list.size % 7 != 0) list.add(null)
        list.chunked(7)
    }

    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                IrisText(
                    text = stringResource(R.string.history_calendar_title),
                    style = IrisDesign.type.caption,
                    color = colors.contentSecondary,
                )
                IrisText(
                    text = stringResource(R.string.history_month_label, month.year, month.month),
                    style = IrisDesign.type.headline,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IrisIconButton(
                    icon = SolarIcons.ChevronLeft,
                    onClick = onPrevMonth,
                    contentDescription = stringResource(R.string.history_calendar_prev),
                    style = IconButtonStyle.Plain,
                    size = 44.dp,
                )
                IrisIconButton(
                    icon = SolarIcons.ChevronRight,
                    onClick = onNextMonth,
                    contentDescription = stringResource(R.string.history_calendar_next),
                    style = IconButtonStyle.Plain,
                    size = 44.dp,
                )
            }
        }

        Spacer(Modifier.height(spacing.xs))
        Row(modifier = Modifier.fillMaxWidth()) {
            dayNames.forEach { dayName ->
                IrisText(
                    text = dayName,
                    style = IrisDesign.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.contentTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(spacing.xs))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cells.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    week.forEach { dayNum ->
                        if (dayNum == null) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val dateKey = String.format(Locale.US, "%s-%02d", month.prefix(), dayNum)
                            val count = runCountsByDate[dateKey] ?: 0
                            val isSelected = selectedDateKey == dateKey
                            val isToday = dateKey == todayKey
                            val dayCd = stringResource(R.string.history_calendar_day_cd, dateKey, count)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(IrisDesign.shapes.xs)
                                    .background(
                                        when {
                                            isSelected -> colors.accent
                                            count > 0 -> surfaces.accentSoft
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        },
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.dp, colors.accent.copy(alpha = 0.65f), IrisDesign.shapes.xs)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { onSelectDate(dateKey) }
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Button
                                        selected = isSelected
                                        contentDescription = dayCd
                                        stateDescription = if (isSelected) selectedStateLabel else unselectedStateLabel
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IrisText(
                                        text = dayNum.toString(),
                                        style = IrisDesign.type.numericCaption.copy(
                                            fontWeight = if (isSelected || isToday || count > 0) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                        color = when {
                                            isSelected -> colors.onAccent
                                            count > 0 -> colors.accentText
                                            else -> colors.content
                                        },
                                        maxLines = 1,
                                    )
                                    if (count > 0) {
                                        Box(
                                            modifier = Modifier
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
    }
}

@Composable
private fun SummaryMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    IrisContainerCard(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = IrisDesign.shapes.sm,
        containerColor = surfaces.surfaceElevated,
        showShadow = false,
        contentPadding = PaddingValues(horizontal = IrisDesign.spacing.sm, vertical = IrisDesign.spacing.xs),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            IrisText(text = label, style = IrisDesign.type.caption, color = colors.contentTertiary)
            IrisText(text = value, style = IrisDesign.type.numericHeadline, color = colors.content)
        }
    }
}

@Composable
private fun HistoryRunCard(
    run: ExecutionRunRecord,
    onDelete: () -> Unit,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val (modeIcon, modeColor) = modeVisual(run.mode)

    IrisContainerCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            val tileColor = modeTileColor(run.mode)
            IrisIconTile(
                icon = modeIcon,
                color = tileColor,
                iconTint = adaptiveIconTint(tileColor),
                size = 38.dp,
                shape = IrisDesign.shapes.xs,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IrisText(
                    text = run.presetName,
                    style = IrisDesign.type.body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IrisText(
                    text = "${run.mode.localizedTitle()} · ${ReportCalculator.formatShortDateTime(run.startedAtMs)}",
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentTertiary,
                    maxLines = 1,
                )
                IrisText(
                    text = "${ReportCalculator.formatCompactNumber(run.totalClicks)} · ${ReportCalculator.formatDuration(run.durationMs)} · ${run.stopReason}",
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IrisIconButton(
                icon = SolarIcons.Trash,
                onClick = onDelete,
                contentDescription = stringResource(R.string.history_delete_record_cd),
                style = IconButtonStyle.Plain,
                size = 48.dp,
                tint = colors.contentTertiary,
            )
        }
    }
}
