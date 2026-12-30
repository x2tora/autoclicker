package com.xitora.autoclicker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisStaggeredItem
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.content.IrisTicketDivider
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.IrisTicketShape
import dev.irisui.effects.rememberIrisFlingBehavior

@Composable
fun RunHistoryScreen(
    executionRuns: List<ExecutionRunRecord>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteRun: (String) -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion

    val todayKey = remember { ReportCalculator.formatDateKey(System.currentTimeMillis()) }
    val todayCount = remember(executionRuns, todayKey) { executionRuns.count { it.dateKey == todayKey } }
    val totalClicks = remember(executionRuns) { executionRuns.sumOf { it.totalClicks } }

    var showAllRuns by remember { mutableStateOf(false) }
    val visibleRuns = remember(executionRuns, showAllRuns) {
        if (showAllRuns) executionRuns else executionRuns.take(20)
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

        // Hero summary ticket card mirroring AlbaTora's boarding-pass style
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
                                text = "누적 실행 클릭 수",
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            IrisOdometerText(
                                text = "${ReportCalculator.formatCompactNumber(totalClicks)}회",
                                style = IrisDesign.type.display,
                                color = colors.content,
                            )
                        }
                        IrisCompactButton(
                            text = "CSV 내보내기",
                            leadingIcon = SolarIcons.Export,
                            containerColor = if (executionRuns.isNotEmpty()) surfaces.accentSoft else colors.surfaceVariant,
                            contentColor = if (executionRuns.isNotEmpty()) colors.accentText else colors.contentSecondary,
                            onClick = onExportCsv,
                        )
                    }
                    IrisTicketDivider(color = surfaces.hairlineStrong)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        SummaryMetricChip(
                            label = "총 실행",
                            value = "${executionRuns.size}건",
                            modifier = Modifier.weight(1f),
                        )
                        SummaryMetricChip(
                            label = "오늘 실행",
                            value = "${todayCount}건",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "recent_runs_hdr") {
            IrisSectionHeader(
                text = "실행 기록 (${executionRuns.size}건)",
                topPadding = spacing.lg,
            )
        }

        if (executionRuns.isEmpty()) {
            item(key = "recent_runs_empty") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                    IrisEmptyStateCard(
                        icon = SolarIcons.HistoryFilled,
                        title = "아직 실행 기록이 없습니다",
                        description = "오버레이에서 자동 클릭을 실행하고 중지하면 여기에 기록됩니다.",
                    )
                }
            }
        } else {
            itemsIndexed(visibleRuns, key = { _, run -> "run_${run.id}" }) { idx, run ->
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
            if (executionRuns.size > 20) {
                item(key = "recent_runs_toggle") {
                    Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                        IrisCompactButton(
                            text = if (showAllRuns) "접기" else "더 보기 (${executionRuns.size - 20}건)",
                            onClick = { showAllRuns = !showAllRuns },
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        )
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
        borderWidth = 0.5.dp,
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
            IrisIconTile(
                icon = modeIcon,
                color = modeColor,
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
                    text = "${run.mode.uiTitle()} · ${ReportCalculator.formatShortDateTime(run.startedAtMs)}",
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentTertiary,
                    maxLines = 1,
                )
                IrisText(
                    text = "${ReportCalculator.formatCompactNumber(run.totalClicks)}회 · ${ReportCalculator.formatDuration(run.durationMs)} · ${run.stopReason}",
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IrisIconButton(
                icon = SolarIcons.Trash,
                onClick = onDelete,
                contentDescription = "기록 삭제",
                style = IconButtonStyle.Plain,
                size = 48.dp,
                tint = colors.contentTertiary,
            )
        }
    }
}
