package com.xitora.autoclicker.domain.engine

import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ScenarioDetectGuard
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure-Kotlin runner for SCENARIO click workflows including image/color matching,
 * repeat-until-detect with edge-triggered guard, jump routing, random delay, and scroll steps.
 */
class ScenarioRunner(
    private val host: EngineHost,
    private val gestureDispatcher: GestureDispatcher,
    private val screenCapture: ScreenCaptureProvider,
    private val overlayVisibility: OverlayVisibilityController,
    private val clock: EngineClock,
    private val detectDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val random: Random = Random.Default
) {
    /**
     * Executes one full scenario cycle. Returns false when execution should stop immediately.
     */
    suspend fun runCycle(
        startRealtimeMs: Long,
        activeConfig: ClickTimingConfig,
        completedCyclesProvider: () -> Long
    ): Boolean {
        val steps = host.currentState().scenarioSteps
        if (steps.isEmpty()) {
            host.onStop("사용자 중지")
            return false
        }
        if (!ClickEngineCalculator.hasRunnableScenarioSteps(steps)) {
            host.onToast("활성화된 시나리오 단계가 없습니다.")
            host.onStop("활성화된 시나리오 단계 없음")
            return false
        }

        var stepIdx = 0
        var cycleDispatches = 0
        var executedAnyStepInCycle = false
        val maxDispatchesPerCycle = (steps.size * 6).coerceAtLeast(12)

        while (stepIdx in steps.indices &&
            currentCoroutineContext().isActive &&
            host.isClicking() &&
            cycleDispatches < maxDispatchesPerCycle
        ) {
            yield()
            cycleDispatches++
            val step = steps[stepIdx]
            val liveStep = host.currentState().scenarioSteps.firstOrNull { it.id == step.id } ?: step
            if (!liveStep.enabled) {
                stepIdx++
                continue
            }
            executedAnyStepInCycle = true
            host.onScenarioStepChanged(liveStep.order)
            host.onStatusReadout(completedCyclesProvider())

            val (cx, cy) = host.stepScreenCenter(liveStep)
            val (sw, sh) = host.screenBounds()
            val radiusPx = host.dpToPx(liveStep.randomRadiusDp.toFloat())
            var jumpOrder: Int? = null

            when (liveStep.type) {
                ScenarioStepType.REPEAT_UNTIL_DETECT -> {
                    if (!hasValidDetectionTarget(liveStep)) {
                        host.onStop("사용자 중지")
                        host.onMissingDetectionTarget(liveStep, promptPicker = true)
                        return false
                    }
                    jumpOrder = runRepeatUntilDetectStep(
                        liveStep = liveStep,
                        startRealtimeMs = startRealtimeMs,
                        activeConfig = activeConfig,
                        cx = cx,
                        cy = cy,
                        sw = sw,
                        sh = sh,
                        radiusPx = radiusPx,
                        completedCyclesProvider = completedCyclesProvider
                    )
                }
                ScenarioStepType.WAIT_FOR_IMAGE,
                ScenarioStepType.TAP_DETECTED_IMAGE,
                ScenarioStepType.COLOR_MATCH -> {
                    if (!hasValidDetectionTarget(liveStep)) {
                        host.onStop("사용자 중지")
                        host.onMissingDetectionTarget(
                            liveStep,
                            promptPicker = liveStep.type != ScenarioStepType.COLOR_MATCH
                        )
                        return false
                    }
                    jumpOrder = runConditionalDetectStep(
                        liveStep = liveStep,
                        startRealtimeMs = startRealtimeMs,
                        activeConfig = activeConfig,
                        cx = cx,
                        cy = cy,
                        sw = sw,
                        sh = sh,
                        radiusPx = radiusPx,
                        completedCyclesProvider = completedCyclesProvider
                    )
                }
                ScenarioStepType.SINGLE_TAP,
                ScenarioStepType.LONG_PRESS -> {
                    val (tapX, tapY) = ClickEngineCalculator.computeClickCoordinate(
                        xPx = cx,
                        yPx = cy,
                        antiBotEnabled = liveStep.antiBotRandomEnabled,
                        radiusPx = radiusPx,
                        screenWidth = sw,
                        screenHeight = sh,
                        random = random
                    )
                    val baseTapDur = if (liveStep.type == ScenarioStepType.LONG_PRESS) {
                        liveStep.tapDurationMs.coerceAtLeast(300L)
                    } else {
                        liveStep.tapDurationMs.coerceIn(10L, 60_000L)
                    }
                    val tapped = gestureDispatcher.tap(
                        tapX,
                        tapY,
                        ClickEngineCalculator.applyDurationJitterMs(
                            baseTapDur,
                            activeConfig.durationJitterMs,
                            random = random
                        )
                    )
                    if (!host.isClicking()) return false
                    if (tapped) {
                        host.onClickSucceeded(clock.nowMs() - startRealtimeMs)
                        host.onStatusReadout(completedCyclesProvider())
                    }
                    clock.sleepMs(liveStep.postDelayMs.coerceAtLeast(20L))
                }
                ScenarioStepType.DELAY_RANDOM -> {
                    val low = liveStep.delayMinMs.coerceAtLeast(50L)
                    val high = liveStep.delayMaxMs.coerceAtLeast(low)
                    val waitMs = if (low == high) low else random.nextLong(low, high + 1L)
                    clock.sleepMs(waitMs)
                }
                ScenarioStepType.SCROLL -> {
                    val distancePx = host.dpToPx(liveStep.scrollDistanceDp.toFloat())
                    val (startPt, endPt) = ClickEngineCalculator.computeSwipePoints(
                        centerX = cx,
                        centerY = cy,
                        direction = liveStep.scrollDirection,
                        distancePx = distancePx,
                        screenWidth = sw,
                        screenHeight = sh
                    )
                    val swiped = gestureDispatcher.swipe(
                        startX = startPt.first,
                        startY = startPt.second,
                        endX = endPt.first,
                        endY = endPt.second,
                        durationMs = liveStep.scrollDurationMs
                    )
                    if (!host.isClicking()) return false
                    if (swiped) {
                        host.onClickSucceeded(clock.nowMs() - startRealtimeMs)
                        host.onStatusReadout(completedCyclesProvider())
                    }
                    clock.sleepMs(liveStep.postDelayMs.coerceAtLeast(20L))
                }
            }
            stepIdx = ClickEngineCalculator.resolveNextStepIndex(stepIdx, steps.size, jumpOrder)
        }

        if (!currentCoroutineContext().isActive || !host.isClicking()) return false
        if (!executedAnyStepInCycle) {
            host.onToast("활성화된 시나리오 단계가 없습니다.")
            host.onStop("활성화된 시나리오 단계 없음")
            return false
        }
        return true
    }

    private suspend fun runRepeatUntilDetectStep(
        liveStep: ScenarioStep,
        startRealtimeMs: Long,
        activeConfig: ClickTimingConfig,
        cx: Float,
        cy: Float,
        sw: Int,
        sh: Int,
        radiusPx: Float,
        completedCyclesProvider: () -> Long
    ): Int? = coroutineScope {
        val tapsInStep = AtomicInteger(0)
        val detectGuard = ScenarioDetectGuard()
        val detectPollMs = liveStep.detectCheckIntervalMs.coerceAtLeast(200L)
        val repeatDelayMs = liveStep.repeatIntervalMs.coerceAtLeast(20L)
        val tapMs = liveStep.tapDurationMs.coerceIn(10L, 60_000L)
        val stepStartMs = clock.nowMs()
        val conditionMatched = AtomicBoolean(false)
        val timedOut = AtomicBoolean(false)

        val detectJob = launch(detectDispatcher) {
            var lastScreenshotCheckMs = 0L
            var consecutiveMisses = 0
            while (isActive && host.isClicking() && !conditionMatched.get() && !timedOut.get()) {
                val currentTaps = tapsInStep.get()
                val nowMs = clock.nowMs()
                if (liveStep.detectTimeoutMs > 0L && nowMs - stepStartMs >= liveStep.detectTimeoutMs) {
                    timedOut.set(true)
                    break
                }
                var detected = false
                var evaluated = false
                val effectiveCooldownMs = host.computeScreenshotCooldownMs(
                    requestedIntervalMs = liveStep.detectCheckIntervalMs,
                    consecutiveMisses = consecutiveMisses
                )
                if (nowMs - lastScreenshotCheckMs >= effectiveCooldownMs) {
                    val matchResult = overlayVisibility.withOverlaysHidden(settleDelayMs = 45L) {
                        screenCapture.matchTemplate(
                            primaryPath = liveStep.targetImagePath,
                            extraPaths = liveStep.extraImagePaths,
                            matchLogic = liveStep.matchLogic,
                            similarityPercent = liveStep.imageSimilarityPercent,
                            roiNorm = liveStep.detectRoiRectNorm,
                            requestedIntervalMs = effectiveCooldownMs
                        )
                    }
                    lastScreenshotCheckMs = clock.nowMs()
                    if (matchResult != null) {
                        host.onDetectScoreUpdated(matchResult.bestScore)
                        evaluated = true
                        detected = if (liveStep.invertCondition) !matchResult.matched else matchResult.matched
                        consecutiveMisses = if (detected) 0 else (consecutiveMisses + 1).coerceAtMost(4)
                    } else {
                        consecutiveMisses = (consecutiveMisses + 1).coerceAtMost(4)
                    }
                }
                if (evaluated && detectGuard.onConditionEvaluated(detected, currentTaps)) {
                    conditionMatched.set(true)
                    break
                }
                clock.sleepMs(detectPollMs)
            }
        }

        try {
            while (isActive && host.isClicking() && !conditionMatched.get() && !timedOut.get()) {
                if (liveStep.detectTimeoutMs > 0L && clock.nowMs() - stepStartMs >= liveStep.detectTimeoutMs) {
                    timedOut.set(true)
                    break
                }
                val (tapX, tapY) = ClickEngineCalculator.computeClickCoordinate(
                    xPx = cx,
                    yPx = cy,
                    antiBotEnabled = liveStep.antiBotRandomEnabled,
                    radiusPx = radiusPx,
                    screenWidth = sw,
                    screenHeight = sh,
                    random = random
                )
                val tapped = gestureDispatcher.tap(
                    tapX,
                    tapY,
                    ClickEngineCalculator.applyDurationJitterMs(
                        tapMs,
                        activeConfig.durationJitterMs,
                        random = random
                    )
                )
                if (!host.isClicking() || conditionMatched.get() || timedOut.get()) break

                if (tapped) {
                    tapsInStep.incrementAndGet()
                    host.onClickSucceeded(clock.nowMs() - startRealtimeMs)
                    host.onStatusReadout(completedCyclesProvider())
                }
                val jitterPct = maxOf(liveStep.intervalJitterPercent, activeConfig.intervalJitterPercent)
                clock.sleepMs(
                    ClickEngineCalculator.applyJitterMs(repeatDelayMs, jitterPct, minMs = 20L, random = random)
                )
            }
        } finally {
            detectJob.cancel()
        }

        if (isActive && host.isClicking()) {
            val jump = if (timedOut.get()) liveStep.onTimeoutJumpOrder else liveStep.onMatchJumpOrder
            if (conditionMatched.get()) {
                clock.sleepMs(liveStep.postDelayMs.coerceAtLeast(20L))
            }
            jump
        } else {
            null
        }
    }

    private suspend fun runConditionalDetectStep(
        liveStep: ScenarioStep,
        startRealtimeMs: Long,
        activeConfig: ClickTimingConfig,
        cx: Float,
        cy: Float,
        sw: Int,
        sh: Int,
        radiusPx: Float,
        completedCyclesProvider: () -> Long
    ): Int? {
        val pollMs = liveStep.detectCheckIntervalMs.coerceAtLeast(250L)
        val stepStartMs = clock.nowMs()
        var matched = false
        var timedOut = false
        var consecutiveMisses = 0
        val matchedRectRef = AtomicReference<PixelRect?>(null)

        while (currentCoroutineContext().isActive && host.isClicking()) {
            val nowMs = clock.nowMs()
            if (liveStep.detectTimeoutMs > 0L && nowMs - stepStartMs >= liveStep.detectTimeoutMs) {
                timedOut = true
                break
            }
            val effectiveCooldownMs = host.computeScreenshotCooldownMs(
                requestedIntervalMs = pollMs,
                consecutiveMisses = consecutiveMisses
            )
            val res = overlayVisibility.withOverlaysHidden(settleDelayMs = 45L) {
                if (liveStep.type == ScenarioStepType.COLOR_MATCH) {
                    val pixelHex = screenCapture.samplePixelColor(
                        xPx = cx,
                        yPx = cy,
                        requestedIntervalMs = effectiveCooldownMs,
                        enforceCooldown = true
                    )
                    evaluateColorMatch(
                        pixelHex = pixelHex,
                        targetColorHex = liveStep.targetColorHex,
                        tolerance = liveStep.colorTolerance,
                        cx = cx,
                        cy = cy,
                        screenWidth = sw,
                        screenHeight = sh
                    )
                } else {
                    screenCapture.matchTemplate(
                        primaryPath = liveStep.targetImagePath,
                        extraPaths = liveStep.extraImagePaths,
                        matchLogic = liveStep.matchLogic,
                        similarityPercent = liveStep.imageSimilarityPercent,
                        roiNorm = liveStep.detectRoiRectNorm,
                        requestedIntervalMs = effectiveCooldownMs
                    )
                }
            }
            if (res != null) {
                host.onDetectScoreUpdated(res.bestScore)
                val effectiveMatch = if (liveStep.invertCondition) !res.matched else res.matched
                if (effectiveMatch) {
                    matched = true
                    matchedRectRef.set(res.matchedRect)
                    break
                }
                consecutiveMisses = (consecutiveMisses + 1).coerceAtMost(4)
            } else {
                consecutiveMisses = (consecutiveMisses + 1).coerceAtMost(4)
            }
            clock.sleepMs(effectiveCooldownMs)
        }

        if (!currentCoroutineContext().isActive || !host.isClicking()) return null
        if (matched && liveStep.type == ScenarioStepType.TAP_DETECTED_IMAGE) {
            val rect = matchedRectRef.get()
            val tx = rect?.exactCenterX() ?: cx
            val ty = rect?.exactCenterY() ?: cy
            val (tapX, tapY) = ClickEngineCalculator.computeClickCoordinate(
                xPx = tx,
                yPx = ty,
                antiBotEnabled = liveStep.antiBotRandomEnabled,
                radiusPx = radiusPx,
                screenWidth = sw,
                screenHeight = sh,
                random = random
            )
            val tapped = gestureDispatcher.tap(
                tapX,
                tapY,
                ClickEngineCalculator.applyDurationJitterMs(
                    liveStep.tapDurationMs,
                    activeConfig.durationJitterMs,
                    random = random
                )
            )
            if (tapped) {
                host.onClickSucceeded(clock.nowMs() - startRealtimeMs)
                host.onStatusReadout(completedCyclesProvider())
            }
        }
        val jump = if (timedOut) liveStep.onTimeoutJumpOrder else liveStep.onMatchJumpOrder
        if (matched) {
            clock.sleepMs(liveStep.postDelayMs.coerceAtLeast(20L))
        }
        return jump
    }

    companion object {
        fun hasValidDetectionTarget(step: ScenarioStep): Boolean {
            return when (step.type) {
                ScenarioStepType.COLOR_MATCH -> step.targetColorHex != null
                else -> !step.targetImagePath.isNullOrBlank() || step.extraImagePaths.any { it.isNotBlank() }
            }
        }

        fun evaluateColorMatch(
            pixelHex: Long?,
            targetColorHex: Long?,
            tolerance: Int,
            cx: Float,
            cy: Float,
            screenWidth: Int,
            screenHeight: Int
        ): DetectionMatch? {
            if (pixelHex == null) return null
            if (targetColorHex == null) return DetectionMatch(matched = false, bestScore = 0)
            val maxDiff = ClickEngineCalculator.colorChannelMaxDiff(pixelHex.toInt(), targetColorHex.toInt())
            val score = (100 - (maxDiff * 100) / 255).coerceIn(0, 100)
            val tol = tolerance.coerceIn(2, 100)
            val sx = cx.roundToInt().coerceIn(0, (screenWidth - 1).coerceAtLeast(0))
            val sy = cy.roundToInt().coerceIn(0, (screenHeight - 1).coerceAtLeast(0))
            return DetectionMatch(
                matched = maxDiff <= tol,
                bestScore = score,
                matchedRect = PixelRect(sx - 18, sy - 18, sx + 18, sy + 18)
            )
        }
    }
}
