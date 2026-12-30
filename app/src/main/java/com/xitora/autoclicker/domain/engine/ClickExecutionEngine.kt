package com.xitora.autoclicker.domain.engine

import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickTimingConfig
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.yield
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Pure-Kotlin click execution engine handling ticker safety rules,
 * SINGLE and MULTI click loops, and delegating SCENARIO mode to [ScenarioRunner].
 */
class ClickExecutionEngine(
    private val host: EngineHost,
    private val gestureDispatcher: GestureDispatcher,
    private val batteryProvider: BatteryProvider,
    private val clock: EngineClock,
    private val scenarioRunner: ScenarioRunner,
    private val random: Random = Random.Default
) {
    private val completedCyclesRef = AtomicLong(0L)

    val completedCycles: Long
        get() = completedCyclesRef.get()

    fun resetCycles() {
        completedCyclesRef.set(0L)
    }

    private fun activeConfig(mode: ClickMode): ClickTimingConfig {
        val data = host.currentState()
        return when (mode) {
            ClickMode.SINGLE -> data.singleConfig
            ClickMode.MULTI -> data.multiConfig
            ClickMode.SCENARIO -> data.scenarioConfig
        }
    }

    suspend fun runTickerLoop(startRealtimeMs: Long) {
        while (currentCoroutineContext().isActive && host.isClicking()) {
            val elapsed = clock.nowMs() - startRealtimeMs
            host.onElapsedUpdated(elapsed)
            host.onStatusReadout(completedCycles)

            val data = host.currentState()
            val cfg = activeConfig(host.activeMode())
            if (ClickEngineCalculator.shouldStopByRepeatRule(cfg, completedCycles, elapsed)) {
                host.onStop("반복 규칙 완료")
                break
            }
            if (data.settings.maxRunMinutes > 0 && elapsed >= data.settings.maxRunMinutes * 60_000L) {
                host.onStop("최대 실행 시간 도달")
                break
            }
            if (data.settings.batteryStopPercent > 0) {
                val pct = batteryProvider.currentPercent()
                if (pct in 1..data.settings.batteryStopPercent) {
                    host.onStop("배터리 보호 중지")
                    break
                }
            }
            clock.sleepMs(200L)
        }
    }

    suspend fun runClickLoop(startRealtimeMs: Long) {
        // Brief yield so WindowManager applies FLAG_NOT_TOUCHABLE before the very first tap
        clock.sleepMs(50L)
        var lastBreakRealtime = clock.nowMs()

        while (currentCoroutineContext().isActive && host.isClicking()) {
            yield()
            val data = host.currentState()
            val mode = host.activeMode()
            val config = activeConfig(mode)
            val elapsed = clock.nowMs() - startRealtimeMs

            if (ClickEngineCalculator.shouldStopByRepeatRule(config, completedCycles, elapsed)) {
                host.onStop("반복 규칙 완료")
                break
            }

            when (mode) {
                ClickMode.SINGLE -> {
                    val result = runSingleIteration(startRealtimeMs, config, lastBreakRealtime)
                    lastBreakRealtime = result
                }
                ClickMode.MULTI -> {
                    if (!runMultiCycle(startRealtimeMs, config)) break
                }
                ClickMode.SCENARIO -> {
                    val keepGoing = scenarioRunner.runCycle(
                        startRealtimeMs = startRealtimeMs,
                        activeConfig = config,
                        completedCyclesProvider = { completedCycles }
                    )
                    if (!keepGoing) break
                    if (!currentCoroutineContext().isActive || !host.isClicking()) break
                    val cycles = completedCyclesRef.incrementAndGet()
                    val cycleElapsed = clock.nowMs() - startRealtimeMs
                    if (ClickEngineCalculator.shouldStopByRepeatRule(config, cycles, cycleElapsed)) {
                        host.onStop("반복 규칙 완료")
                        break
                    }
                }
            }
        }
    }

    private suspend fun runSingleIteration(
        startRealtimeMs: Long,
        activeConfig: ClickTimingConfig,
        lastBreakRealtime: Long
    ): Long {
        val target = host.currentState().singleTarget
        val (cx, cy) = host.targetScreenCenter(target)
        val (sw, sh) = host.screenBounds()
        val radiusPx = host.dpToPx(activeConfig.randomRadiusDp.toFloat())
        val (tapX, tapY) = ClickEngineCalculator.computeClickCoordinate(
            xPx = cx,
            yPx = cy,
            antiBotEnabled = activeConfig.antiBotRandomEnabled,
            radiusPx = radiusPx,
            screenWidth = sw,
            screenHeight = sh,
            random = random
        )
        val baseDurationMs = ClickEngineCalculator.resolveDurationMs(
            activeConfig.durationValue,
            activeConfig.durationUnit
        )
        val durationMs = ClickEngineCalculator.applyDurationJitterMs(
            baseDurationMs,
            activeConfig.durationJitterMs,
            random = random
        )
        val baseIntervalMs = ClickEngineCalculator.resolveIntervalMs(
            activeConfig.intervalValue,
            activeConfig.intervalUnit
        )
        val intervalMs = ClickEngineCalculator.applyJitterMs(
            baseIntervalMs,
            activeConfig.intervalJitterPercent,
            random = random
        )

        val tapped = gestureDispatcher.tap(tapX, tapY, durationMs)
        if (!host.isClicking()) return lastBreakRealtime

        val cycles = completedCyclesRef.incrementAndGet()
        val nowElapsed = clock.nowMs() - startRealtimeMs
        if (tapped) {
            host.onClickSucceeded(nowElapsed)
        } else {
            host.onElapsedUpdated(nowElapsed)
        }
        host.onStatusReadout(cycles)

        if (ClickEngineCalculator.shouldStopByRepeatRule(activeConfig, cycles, nowElapsed)) {
            host.onStop("반복 규칙 완료")
            return lastBreakRealtime
        }
        return if (activeConfig.breakEveryMinutes > 0 &&
            clock.nowMs() - lastBreakRealtime >= activeConfig.breakEveryMinutes * 60_000L
        ) {
            val nextBreakMark = clock.nowMs()
            clock.sleepMs(activeConfig.breakDurationSec.coerceIn(2, 120) * 1000L)
            nextBreakMark
        } else {
            clock.sleepMs(intervalMs)
            lastBreakRealtime
        }
    }

    private suspend fun runMultiCycle(
        startRealtimeMs: Long,
        activeConfig: ClickTimingConfig
    ): Boolean {
        val targets = host.currentState().multiTargets
        if (targets.isEmpty()) {
            host.onStop("사용자 중지")
            return false
        }
        for (pt in targets) {
            if (!currentCoroutineContext().isActive || !host.isClicking()) return false
            val (cx, cy) = host.targetScreenCenter(pt)
            val (sw, sh) = host.screenBounds()
            val radiusPx = host.dpToPx(pt.randomRadiusDp.toFloat())
            val (tapX, tapY) = ClickEngineCalculator.computeClickCoordinate(
                xPx = cx,
                yPx = cy,
                antiBotEnabled = pt.antiBotRandomEnabled,
                radiusPx = radiusPx,
                screenWidth = sw,
                screenHeight = sh,
                random = random
            )
            val baseDurationMs = ClickEngineCalculator.resolveDurationMs(
                pt.durationValue,
                pt.durationUnit
            )
            val durationMs = ClickEngineCalculator.applyDurationJitterMs(
                baseDurationMs,
                activeConfig.durationJitterMs,
                random = random
            )
            val baseIntervalMs = ClickEngineCalculator.resolveIntervalMs(
                pt.intervalValue,
                pt.intervalUnit
            )
            val intervalMs = ClickEngineCalculator.applyJitterMs(
                baseIntervalMs,
                activeConfig.intervalJitterPercent,
                random = random
            )

            val tapped = gestureDispatcher.tap(tapX, tapY, durationMs)
            if (!host.isClicking()) return false

            if (tapped) {
                val stepElapsed = clock.nowMs() - startRealtimeMs
                host.onClickSucceeded(stepElapsed)
                host.onStatusReadout(completedCycles)
            }

            if (ClickEngineCalculator.shouldStopByRepeatRule(
                    activeConfig,
                    completedCycles,
                    clock.nowMs() - startRealtimeMs
                )
            ) {
                break
            }
            clock.sleepMs(intervalMs)
        }
        if (!currentCoroutineContext().isActive || !host.isClicking()) return false
        val cycles = completedCyclesRef.incrementAndGet()
        val cycleElapsed = clock.nowMs() - startRealtimeMs
        if (ClickEngineCalculator.shouldStopByRepeatRule(activeConfig, cycles, cycleElapsed)) {
            host.onStop("반복 규칙 완료")
            return false
        }
        return true
    }
}
