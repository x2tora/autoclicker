package com.xitora.autoclicker.domain.engine

import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.NormalizedRect
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.TargetPoint

/**
 * Pure-Kotlin screen rectangle so engine and scenario logic stay JVM-testable without Android Rect.
 */
data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    fun exactCenterX(): Float = (left + right) / 2f
    fun exactCenterY(): Float = (top + bottom) / 2f
}

/**
 * Pure-Kotlin image or color detection outcome returned to [ScenarioRunner].
 */
data class DetectionMatch(
    val matched: Boolean,
    val bestScore: Int,
    val matchedRect: PixelRect? = null
)

interface GestureDispatcher {
    suspend fun tap(x: Float, y: Float, durationMs: Long): Boolean
    suspend fun swipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long): Boolean
}

interface ScreenCaptureProvider {
    suspend fun capture(cropRect: PixelRect): String?

    suspend fun matchTemplate(
        primaryPath: String?,
        extraPaths: List<String>,
        matchLogic: MultiImageLogic,
        similarityPercent: Int,
        roiNorm: NormalizedRect?,
        requestedIntervalMs: Long
    ): DetectionMatch?

    suspend fun samplePixelColor(
        xPx: Float,
        yPx: Float,
        requestedIntervalMs: Long = 0L,
        enforceCooldown: Boolean = false
    ): Long?
}

interface BatteryProvider {
    fun currentPercent(): Int
}

interface OverlayVisibilityController {
    suspend fun <T> withOverlaysHidden(settleDelayMs: Long = 45L, block: suspend () -> T): T
}

interface EngineClock {
    fun nowMs(): Long
    suspend fun sleepMs(ms: Long)
}

/**
 * Pure-Kotlin bridge exposing live engine state and UI/runtime callbacks to
 * [ClickExecutionEngine] and [ScenarioRunner].
 */
interface EngineHost {
    fun isClicking(): Boolean
    fun currentState(): AutoClickerDataState
    fun activeMode(): ClickMode
    fun screenBounds(): Pair<Int, Int>
    fun targetScreenCenter(target: TargetPoint): Pair<Float, Float>
    fun stepScreenCenter(step: ScenarioStep): Pair<Float, Float>
    fun dpToPx(dp: Float): Float
    fun computeScreenshotCooldownMs(requestedIntervalMs: Long, consecutiveMisses: Int): Long

    fun onElapsedUpdated(elapsedMs: Long)
    fun onClickSucceeded(elapsedMs: Long)
    fun onScenarioStepChanged(order: Int)
    fun onDetectScoreUpdated(score: Int)
    fun onStatusReadout(completedCycles: Long)
    fun onStop(reason: String)
    fun onToast(message: String)
    fun onMissingDetectionTarget(step: ScenarioStep, promptPicker: Boolean)
}
