package com.xitora.autoclicker.domain

import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.NormalizedRect
import com.xitora.autoclicker.model.RecordedTouchEvent
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.TimeUnitOption
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object ClickEngineCalculator {
    const val MIN_INTERVAL_MS = 10L
    const val MIN_DURATION_MS = 10L
    const val MAX_DURATION_MS = 60_000L
    const val MAX_TIME_VALUE = 86_400_000L

    /**
     * Converts a numeric value + [TimeUnitOption] into milliseconds safely without overflow.
     */
    fun toMillis(value: Long, unit: TimeUnitOption): Long {
        val safeVal = value.coerceAtLeast(1L)
        val mul = unit.toMsMultiplier
        return if (safeVal > Long.MAX_VALUE / mul) {
            Long.MAX_VALUE / 2L
        } else {
            safeVal * mul
        }
    }

    fun resolveIntervalMs(value: Long, unit: TimeUnitOption): Long {
        return toMillis(value, unit).coerceAtLeast(MIN_INTERVAL_MS)
    }

    fun resolveDurationMs(value: Long, unit: TimeUnitOption): Long {
        return toMillis(value, unit).coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
    }

    fun resolveRepeatDurationMs(config: ClickTimingConfig): Long {
        return toMillis(config.repeatDurationValue, config.repeatDurationUnit).coerceAtLeast(100L)
    }

    /**
     * Parses a numeric timing field while preserving [originalValue] and [originalUnit]
     * whenever the text input is blank or invalid (never silently converting e.g. 5 min to 5 ms).
     */
    fun parseTimingValuePreservingUnit(
        rawText: String,
        selectedUnit: TimeUnitOption,
        originalValue: Long,
        originalUnit: TimeUnitOption
    ): Pair<Long, TimeUnitOption> {
        val parsed = rawText.trim().toLongOrNull()
        return if (parsed != null && parsed >= 1L) {
            parsed.coerceAtMost(MAX_TIME_VALUE) to selectedUnit
        } else {
            originalValue.coerceAtLeast(1L) to originalUnit
        }
    }

    fun timeUnitDisplayLabel(unit: TimeUnitOption): String = when (unit) {
        TimeUnitOption.MS -> "ms"
        TimeUnitOption.SEC -> "초"
        TimeUnitOption.MIN -> "분"
        TimeUnitOption.HOUR -> "시간"
    }

    fun nextTimeUnit(unit: TimeUnitOption): TimeUnitOption {
        val all = TimeUnitOption.entries
        return all[(unit.ordinal + 1) % all.size]
    }

    fun hasRunnableScenarioSteps(steps: List<ScenarioStep>): Boolean = steps.any { it.enabled }

    /**
     * Computes the actual screen coordinate to tap.
     * When [antiBotEnabled] is true, samples uniformly inside a disk of radius [radiusPx]
     * around ([xPx], [yPx]) using polar sqrt(u) sampling, then clamps inside the screen bounds.
     */
    fun computeClickCoordinate(
        xPx: Float,
        yPx: Float,
        antiBotEnabled: Boolean,
        radiusPx: Float,
        screenWidth: Int,
        screenHeight: Int,
        random: Random = Random.Default
    ): Pair<Float, Float> {
        val maxW = (screenWidth - 2).coerceAtLeast(1).toFloat()
        val maxH = (screenHeight - 2).coerceAtLeast(1).toFloat()

        if (!antiBotEnabled || radiusPx <= 0.5f) {
            return xPx.coerceIn(1f, maxW) to yPx.coerceIn(1f, maxH)
        }

        val angle = random.nextDouble(0.0, 2.0 * PI)
        val r = radiusPx * sqrt(random.nextDouble(0.0, 1.0)).toFloat()
        val targetX = (xPx + r * cos(angle).toFloat()).coerceIn(1f, maxW)
        val targetY = (yPx + r * sin(angle).toFloat()).coerceIn(1f, maxH)
        return targetX to targetY
    }

    /**
     * Applies symmetric percentage jitter around [baseMs], e.g. 20% turns 100ms into [80ms..120ms].
     */
    fun applyJitterMs(
        baseMs: Long,
        jitterPercent: Int,
        minMs: Long = MIN_INTERVAL_MS,
        random: Random = Random.Default
    ): Long {
        val safeBase = baseMs.coerceAtLeast(minMs)
        val pct = jitterPercent.coerceIn(0, 50)
        if (pct == 0) return safeBase
        val delta = (safeBase * pct) / 100L
        if (delta <= 0L) return safeBase
        val low = (safeBase - delta).coerceAtLeast(minMs)
        val high = (safeBase + delta).coerceAtLeast(low)
        return if (low == high) low else random.nextLong(low, high + 1L)
    }

    /**
     * Applies symmetric millisecond jitter around [baseMs] for touch hold duration.
     */
    fun applyDurationJitterMs(
        baseMs: Long,
        jitterMs: Int,
        random: Random = Random.Default
    ): Long {
        val safeBase = baseMs.coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        val j = jitterMs.coerceIn(0, 500).toLong()
        if (j == 0L) return safeBase
        val low = (safeBase - j).coerceAtLeast(MIN_DURATION_MS)
        val high = (safeBase + j).coerceAtMost(MAX_DURATION_MS)
        return if (low >= high) low else random.nextLong(low, high + 1L)
    }

    /**
     * Converts a [NormalizedRect] (0..1) into pixel [left, top, right, bottom] bounds with [marginRatio] padding.
     */
    fun computeRoiPixelRect(
        roi: NormalizedRect,
        width: Int,
        height: Int,
        marginRatio: Float = 0.12f
    ): IntArray {
        val safeW = width.coerceAtLeast(16)
        val safeH = height.coerceAtLeast(16)
        val lNorm = minOf(roi.left, roi.right).coerceIn(0f, 1f)
        val tNorm = minOf(roi.top, roi.bottom).coerceIn(0f, 1f)
        val rNorm = maxOf(roi.left, roi.right).coerceIn(0f, 1f)
        val bNorm = maxOf(roi.top, roi.bottom).coerceIn(0f, 1f)
        val padX = ((rNorm - lNorm) * marginRatio).coerceAtLeast(0.03f)
        val padY = ((bNorm - tNorm) * marginRatio).coerceAtLeast(0.03f)
        val left = ((lNorm - padX).coerceIn(0f, 1f) * safeW).toInt().coerceIn(0, safeW - 16)
        val top = ((tNorm - padY).coerceIn(0f, 1f) * safeH).toInt().coerceIn(0, safeH - 16)
        val right = ((rNorm + padX).coerceIn(0f, 1f) * safeW).toInt().coerceIn(left + 16, safeW)
        val bottom = ((bNorm + padY).coerceIn(0f, 1f) * safeH).toInt().coerceIn(top + 16, safeH)
        return intArrayOf(left, top, right, bottom)
    }

    /**
     * Returns maximum RGB channel difference (0..255) between two ARGB ints.
     */
    fun colorChannelMaxDiff(c1: Int, c2: Int): Int {
        val dr = abs(((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
        val dg = abs(((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
        val db = abs((c1 and 0xFF) - (c2 and 0xFF))
        return max(dr, max(dg, db))
    }

    /**
     * Resolves the next 0-based step index given a 1-based [jumpOrder], or [currentIndex] + 1 if null.
     */
    fun resolveNextStepIndex(currentIndex: Int, totalSteps: Int, jumpOrder: Int?): Int {
        if (totalSteps <= 0) return 0
        if (jumpOrder != null) {
            val targetIdx = jumpOrder - 1
            return if (targetIdx in 0 until totalSteps) targetIdx else totalSteps
        }
        return currentIndex + 1
    }

    /**
     * Converts recorded touch gestures into a clean list of [ScenarioStep] items.
     */
    fun mergeRecordedTapsToSteps(
        events: List<RecordedTouchEvent>,
        startOrder: Int = 1,
        swipeThresholdPx: Float = 36f,
        density: Float = 2.5f
    ): List<ScenarioStep> {
        val safeDensity = density.coerceAtLeast(0.5f)
        return events.mapIndexed { idx, ev ->
            val order = startOrder + idx
            val dx = ev.endX - ev.startX
            val dy = ev.endY - ev.startY
            val dist = hypot(dx, dy)
            val postDelay = ev.delayAfterMs.coerceIn(50L, 60_000L)
            when {
                dist >= swipeThresholdPx -> {
                    val dir = if (abs(dx) > abs(dy)) {
                        if (dx < 0f) ScrollDirection.LEFT else ScrollDirection.RIGHT
                    } else {
                        if (dy < 0f) ScrollDirection.DOWN else ScrollDirection.UP
                    }
                    ScenarioStep(
                        order = order,
                        title = "녹화 스크롤 #$order",
                        type = ScenarioStepType.SCROLL,
                        xPx = (ev.startX + ev.endX) / 2f,
                        yPx = (ev.startY + ev.endY) / 2f,
                        scrollDirection = dir,
                        scrollDistanceDp = (dist / safeDensity).toInt().coerceIn(80, 1200),
                        scrollDurationMs = ev.durationMs.coerceIn(80L, 5000L),
                        postDelayMs = postDelay
                    )
                }
                ev.durationMs >= 420L -> {
                    ScenarioStep(
                        order = order,
                        title = "녹화 롱프레스 #$order",
                        type = ScenarioStepType.LONG_PRESS,
                        xPx = ev.startX,
                        yPx = ev.startY,
                        tapDurationMs = ev.durationMs.coerceIn(300L, 60_000L),
                        postDelayMs = postDelay
                    )
                }
                else -> {
                    ScenarioStep(
                        order = order,
                        title = "녹화 클릭 #$order",
                        type = ScenarioStepType.SINGLE_TAP,
                        xPx = ev.startX,
                        yPx = ev.startY,
                        tapDurationMs = ev.durationMs.coerceIn(20L, 1000L),
                        postDelayMs = postDelay
                    )
                }
            }
        }
    }

    /**
     * Returns true when a running click loop should terminate based on [config].
     * Note: in Multi-Target mode, [executedCycles] counts completed target dispatches or cycles;
     * for [RepeatMode.COUNT], we check against completed cycles (or individual clicks in single mode).
     */
    fun shouldStopByRepeatRule(
        config: ClickTimingConfig,
        completedCycles: Long,
        elapsedMs: Long
    ): Boolean {
        return when (config.repeatMode) {
            RepeatMode.INFINITE -> false
            RepeatMode.COUNT -> completedCycles >= config.repeatCount.coerceAtLeast(1).toLong()
            RepeatMode.DURATION -> elapsedMs >= resolveRepeatDurationMs(config)
        }
    }

    fun formatElapsedMmSs(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatRepeatStatusBadge(config: ClickTimingConfig, elapsedMs: Long, completedCycles: Long): String {
        return when (config.repeatMode) {
            RepeatMode.INFINITE -> "Unlimited"
            RepeatMode.COUNT -> {
                val target = config.repeatCount.coerceAtLeast(1).toLong()
                val remaining = (target - completedCycles).coerceAtLeast(0L)
                "${remaining}회 남음"
            }
            RepeatMode.DURATION -> {
                val limit = resolveRepeatDurationMs(config)
                val remaining = (limit - elapsedMs).coerceAtLeast(0L)
                formatElapsedMmSs(remaining)
            }
        }
    }

    fun reindexTargets(targets: List<TargetPoint>): List<TargetPoint> {
        return targets.mapIndexed { idx, point -> point.copy(order = idx + 1) }
    }

    fun reindexScenarioSteps(steps: List<ScenarioStep>): List<ScenarioStep> {
        return steps.mapIndexed { idx, step -> step.copy(order = idx + 1) }
    }

    /**
     * Computes swipe start and end coordinates centered on ([centerX], [centerY]).
     * Note: scrolling down to reveal content below requires swiping the finger upward.
     */
    fun computeSwipePoints(
        centerX: Float,
        centerY: Float,
        direction: ScrollDirection,
        distancePx: Float,
        screenWidth: Int,
        screenHeight: Int
    ): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val safeMinX = 8f
        val safeMaxX = (screenWidth - 8).coerceAtLeast(16).toFloat()
        val safeMinY = 24f
        val safeMaxY = (screenHeight - 24).coerceAtLeast(48).toFloat()
        val half = distancePx.coerceAtLeast(40f) / 2f

        val cx = centerX.coerceIn(safeMinX, safeMaxX)
        val cy = centerY.coerceIn(safeMinY, safeMaxY)

        val (startPair, endPair) = when (direction) {
            ScrollDirection.DOWN -> (cx to (cy + half)) to (cx to (cy - half))
            ScrollDirection.UP -> (cx to (cy - half)) to (cx to (cy + half))
            ScrollDirection.LEFT -> ((cx + half) to cy) to ((cx - half) to cy)
            ScrollDirection.RIGHT -> ((cx - half) to cy) to ((cx + half) to cy)
        }
        return (startPair.first.coerceIn(safeMinX, safeMaxX) to startPair.second.coerceIn(safeMinY, safeMaxY)) to
            (endPair.first.coerceIn(safeMinX, safeMaxX) to endPair.second.coerceIn(safeMinY, safeMaxY))
    }
}

/**
 * Edge-triggered detection guard for [com.xitora.autoclicker.model.ScenarioStepType.REPEAT_UNTIL_DETECT].
 * Requires at least one tap and at least one absent observation before firing so stale text/images
 * lingering from the end of the previous cycle never skip the infinite-tap step.
 */
class ScenarioDetectGuard {
    var seenAbsent: Boolean = false
        private set

    fun onConditionEvaluated(isPresent: Boolean, tapsInStep: Int): Boolean {
        if (!isPresent) {
            seenAbsent = true
            return false
        }
        return (seenAbsent && tapsInStep >= 1) || tapsInStep >= 3
    }
}
