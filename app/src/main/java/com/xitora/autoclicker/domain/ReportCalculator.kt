package com.xitora.autoclicker.domain

import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.ScenarioStepType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class MonthKey(val year: Int, val month: Int) : Comparable<MonthKey> {
    override fun compareTo(other: MonthKey): Int {
        val yc = year.compareTo(other.year)
        return if (yc != 0) yc else month.compareTo(other.month)
    }

    fun label(): String = "${year}년 ${month}월"
    fun shortLabel(): String = "${month}월"
    fun prefix(): String = String.format(Locale.US, "%04d-%02d", year, month)

    fun plusMonths(delta: Int): MonthKey {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, 1, 0, 0, 0)
        cal.add(Calendar.MONTH, delta)
        return MonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    companion object {
        fun current(nowMs: Long = System.currentTimeMillis()): MonthKey {
            val cal = Calendar.getInstance()
            cal.timeInMillis = nowMs
            return MonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
    }
}

data class MonthlyReportSummary(
    val month: MonthKey,
    val totalRuns: Int,
    val totalClicks: Long,
    val totalDurationMs: Long,
    val runsByDateKey: Map<String, List<ExecutionRunRecord>>,
    val modeBreakdown: List<Pair<ClickMode, Int>>,
    val topPresets: List<Pair<String, Int>>
)

data class MonthlyBarPoint(
    val month: MonthKey,
    val runCount: Int,
    val totalClicks: Long
)

object ReportCalculator {

    fun formatDateKey(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.KOREA)
        return fmt.format(Date(epochMs))
    }

    fun formatShortDateTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("MM.dd HH:mm", Locale.KOREA)
        return fmt.format(Date(epochMs))
    }

    fun formatDateHeader(dateKey: String): String {
        return runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val out = SimpleDateFormat("yyyy년 M월 d일 (E)", Locale.KOREA)
            out.format(date)
        }.getOrDefault(dateKey)
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            hours > 0 -> String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
            mins > 0 -> String.format(Locale.US, "%d:%02d", mins, secs)
            else -> "${secs}초"
        }
    }

    fun formatCompactNumber(value: Long): String {
        return when {
            value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 10_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> String.format(Locale.US, "%,d", value)
        }
    }

    fun generateShortCode(seed: String, mode: ClickMode): String {
        val prefix = when (mode) {
            ClickMode.SINGLE -> "SG"
            ClickMode.MULTI -> "MT"
            ClickMode.SCENARIO -> "SC"
        }
        val num = (abs(seed.hashCode()) % 9000) + 1000
        return "$prefix-$num"
    }

    fun resolvePresetIssue(
        preset: ClickPreset,
        isAccessibilityEnabled: Boolean,
        existingTemplatePaths: Set<String>? = null
    ): String? {
        if (!isAccessibilityEnabled) return "접근성 서비스 비활성"
        return when (preset.mode) {
            ClickMode.SINGLE -> if (preset.targets.isEmpty()) "타겟 좌표 미지정" else null
            ClickMode.MULTI -> if (preset.targets.isEmpty()) "타겟 0개" else null
            ClickMode.SCENARIO -> {
                if (preset.scenarioSteps.isEmpty()) return "시나리오 단계 없음"
                if (!ClickEngineCalculator.hasRunnableScenarioSteps(preset.scenarioSteps)) {
                    return "활성화된 시나리오 단계 없음"
                }
                val missingImg = preset.scenarioSteps.any { step ->
                    val path = step.targetImagePath
                    val exists = when {
                        path.isNullOrBlank() -> false
                        existingTemplatePaths != null -> path in existingTemplatePaths
                        else -> File(path).exists()
                    }
                    step.enabled &&
                        (step.type == ScenarioStepType.REPEAT_UNTIL_DETECT ||
                            step.type == ScenarioStepType.WAIT_FOR_IMAGE ||
                            step.type == ScenarioStepType.TAP_DETECTED_IMAGE) &&
                        !exists
                }
                if (missingImg) return "감지 이미지 미등록"
                val missingColor = preset.scenarioSteps.any { step ->
                    step.enabled &&
                        step.type == ScenarioStepType.COLOR_MATCH &&
                        step.targetColorHex == null
                }
                if (missingColor) "감지 색상 미지정" else null
            }
        }
    }

    fun computeMonthlyReport(
        runs: List<ExecutionRunRecord>,
        month: MonthKey
    ): MonthlyReportSummary {
        val prefix = month.prefix()
        val monthRuns = runs.filter { it.dateKey.startsWith(prefix) }
        val byDate = monthRuns.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
        val modeCounts = monthRuns
            .groupingBy { it.mode }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
        val topPresets = monthRuns
            .groupingBy { it.presetName }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return MonthlyReportSummary(
            month = month,
            totalRuns = monthRuns.size,
            totalClicks = monthRuns.sumOf { it.totalClicks },
            totalDurationMs = monthRuns.sumOf { it.durationMs },
            runsByDateKey = byDate,
            modeBreakdown = modeCounts,
            topPresets = topPresets
        )
    }

    fun computeSixMonthSeries(
        runs: List<ExecutionRunRecord>,
        anchorMonth: MonthKey
    ): List<MonthlyBarPoint> {
        return (-5..0).map { delta ->
            val mk = anchorMonth.plusMonths(delta)
            val prefix = mk.prefix()
            val bucket = runs.filter { it.dateKey.startsWith(prefix) }
            MonthlyBarPoint(
                month = mk,
                runCount = bucket.size,
                totalClicks = bucket.sumOf { it.totalClicks }
            )
        }
    }

    fun csvEscape(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuote) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun buildExecutionHistoryCsv(runs: List<ExecutionRunRecord>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for clean Excel Korean rendering
        sb.append('\uFEFF')
        sb.append("날짜,시작시각,종료시각,매크로명,모드,총클릭,완료사이클,실행시간(초),종료사유\r\n")
        runs.forEach { r ->
            val secStr = String.format(Locale.US, "%.1f", r.durationMs / 1000.0)
            val row = listOf(
                r.dateKey,
                formatTime(r.startedAtMs),
                formatTime(r.endedAtMs),
                r.presetName,
                r.mode.label,
                r.totalClicks.toString(),
                r.completedCycles.toString(),
                secStr,
                r.stopReason
            ).joinToString(",") { csvEscape(it) }
            sb.append(row).append("\r\n")
        }
        return sb.toString()
    }
}
