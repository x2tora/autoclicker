package com.xitora.autoclicker

import android.content.Context
import com.xitora.autoclicker.data.AutoBackupManager
import com.xitora.autoclicker.data.AutoClickerDatabase
import com.xitora.autoclicker.data.AutoClickerRepository
import com.xitora.autoclicker.domain.engine.BatteryProvider
import com.xitora.autoclicker.domain.engine.ClickExecutionEngine
import com.xitora.autoclicker.domain.engine.DetectionMatch
import com.xitora.autoclicker.domain.engine.EngineClock
import com.xitora.autoclicker.domain.engine.EngineHost
import com.xitora.autoclicker.domain.engine.GestureDispatcher
import com.xitora.autoclicker.domain.engine.OverlayVisibilityController
import com.xitora.autoclicker.domain.engine.PixelRect
import com.xitora.autoclicker.domain.engine.ScenarioRunner
import com.xitora.autoclicker.domain.engine.ScreenCaptureProvider
import com.xitora.autoclicker.model.AppSettings
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.NormalizedRect
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.model.TimeUnitOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Phase5DomainAndSqliteTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        resetDatabaseSingleton()
    }

    @After
    fun tearDown() {
        resetDatabaseSingleton()
    }

    private fun resetDatabaseSingleton() {
        val field = AutoClickerDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        val existing = field.get(null) as? AutoClickerDatabase
        existing?.close()
        field.set(null, null)
        context.deleteDatabase(AutoClickerDatabase.DB_NAME)
    }

    @Test
    fun sqliteWalPersistsOver500Runs() {
        val db1 = AutoClickerDatabase.getInstance(context)
        val db2 = AutoClickerDatabase.getInstance(context)
        assertSame(db1, db2)

        val journalMode = db1.readableDatabase.rawQuery("PRAGMA journal_mode", null).use { c ->
            assertTrue(c.moveToFirst())
            c.getString(0)
        }
        assertEquals("wal", journalMode.lowercase())

        val repo = AutoClickerRepository(context)
        val presets = listOf(
            ClickPreset(
                id = "p_single",
                name = "Single Preset",
                mode = ClickMode.SINGLE,
                timing = ClickTimingConfig(intervalValue = 80L, intervalUnit = TimeUnitOption.MS),
                targets = listOf(TargetPoint(id = "t1", order = 1, xPx = 120f, yPx = 340f)),
                shortCode = "SG-1001",
                isPinned = true,
                tags = listOf("daily"),
                createdAtMs = 1_736_900_000_000L,
            ),
            ClickPreset(
                id = "p_multi",
                name = "Multi Preset",
                mode = ClickMode.MULTI,
                timing = ClickTimingConfig(intervalValue = 150L, intervalUnit = TimeUnitOption.MS),
                targets = listOf(
                    TargetPoint(id = "m1", order = 1, xPx = 200f, yPx = 400f),
                    TargetPoint(id = "m2", order = 2, xPx = 600f, yPx = 900f),
                ),
                shortCode = "MT-1002",
                createdAtMs = 1_736_900_010_000L,
            ),
            ClickPreset(
                id = "p_scenario",
                name = "Scenario Preset",
                mode = ClickMode.SCENARIO,
                timing = ClickTimingConfig(repeatMode = RepeatMode.COUNT, repeatCount = 5),
                targets = emptyList(),
                scenarioSteps = listOf(
                    ScenarioStep(
                        id = "s1",
                        order = 1,
                        title = "Tap",
                        type = ScenarioStepType.SINGLE_TAP,
                        xPx = 400f,
                        yPx = 800f,
                    ),
                ),
                shortCode = "SC-1003",
                isArchived = true,
                createdAtMs = 1_736_900_020_000L,
            ),
        )
        val initialState = AutoClickerDataState(
            presets = presets,
            settings = AppSettings(themeOption = ThemeOption.DARK, amoledBlackEnabled = true),
        )
        repo.saveState(initialState)

        val loadedState = repo.loadState()
        assertEquals(presets, loadedState.presets)
        assertTrue(loadedState.settings.amoledBlackEnabled)

        val runs = (1..525).map { idx ->
            ExecutionRunRecord(
                id = "run_$idx",
                presetId = if (idx % 2 == 0) "p_single" else "p_multi",
                presetName = "Run $idx",
                mode = if (idx % 2 == 0) ClickMode.SINGLE else ClickMode.MULTI,
                startedAtMs = 1_736_900_000_000L + idx * 1_000L,
                endedAtMs = 1_736_900_000_500L + idx * 1_000L,
                durationMs = 500L,
                totalClicks = idx.toLong(),
                completedCycles = idx.toLong(),
                stopReason = "반복 규칙 완료",
                dateKey = "2025-01-15",
            )
        }
        repo.replaceExecutionRuns(runs)

        assertEquals(525, db1.countExecutionRuns())
        assertEquals(500, repo.loadExecutionRuns(limit = 500).size)
        val allLoadedRuns = repo.loadAllExecutionRuns()
        assertEquals(525, allLoadedRuns.size)
        assertEquals("run_525", allLoadedRuns.first().id)
        assertEquals("run_1", allLoadedRuns.last().id)

        val snapshotId = repo.createSnapshot(initialState, "phase5 snapshot")!!
        val meta = repo.listSnapshots().first()
        assertEquals(snapshotId, meta.id)
        assertEquals(3, meta.presetCount)
        assertEquals(525, meta.runCount)
        assertEquals("phase5 snapshot", meta.reason)

        repo.saveState(initialState.copy(presets = presets.take(1)))
        assertEquals(1, repo.loadState().presets.size)

        val restored = repo.restoreSnapshot(snapshotId).getOrThrow()
        assertEquals(3, restored.presets.size)
        assertEquals(presets.map { it.id }, repo.loadState().presets.map { it.id })
    }

    @Test
    fun singleMultiAndScenarioLoopsStopWithExpectedReason() = runBlocking {
        // SINGLE loop
        val singleState = AutoClickerDataState(
            singleConfig = ClickTimingConfig(
                intervalValue = 50L,
                intervalUnit = TimeUnitOption.MS,
                durationValue = 20L,
                durationUnit = TimeUnitOption.MS,
                repeatMode = RepeatMode.COUNT,
                repeatCount = 3,
            ),
            singleTarget = TargetPoint(id = "single", order = 1, xPx = 300f, yPx = 600f),
        )
        val singleHarness = createEngineHarness(singleState, ClickMode.SINGLE)
        singleHarness.engine.runClickLoop(startRealtimeMs = 0L)
        assertEquals(3, singleHarness.gestures.taps.size)
        assertEquals(3L, singleHarness.engine.completedCycles)
        assertEquals(listOf("반복 규칙 완료"), singleHarness.host.stopReasons)

        // MULTI loop
        val multiState = AutoClickerDataState(
            multiConfig = ClickTimingConfig(repeatMode = RepeatMode.COUNT, repeatCount = 2),
            multiTargets = listOf(
                TargetPoint(id = "m1", order = 1, xPx = 100f, yPx = 200f, intervalValue = 20L),
                TargetPoint(id = "m2", order = 2, xPx = 500f, yPx = 700f, intervalValue = 20L),
            ),
        )
        val multiHarness = createEngineHarness(multiState, ClickMode.MULTI)
        multiHarness.engine.runClickLoop(startRealtimeMs = 0L)
        assertEquals(4, multiHarness.gestures.taps.size)
        assertEquals(100f, multiHarness.gestures.taps[0].x, 0.01f)
        assertEquals(500f, multiHarness.gestures.taps[1].x, 0.01f)
        assertEquals(2L, multiHarness.engine.completedCycles)
        assertEquals(listOf("반복 규칙 완료"), multiHarness.host.stopReasons)

        // SCENARIO loop
        val scenarioState = AutoClickerDataState(
            scenarioConfig = ClickTimingConfig(repeatMode = RepeatMode.COUNT, repeatCount = 2),
            scenarioSteps = listOf(
                ScenarioStep(
                    id = "s1",
                    order = 1,
                    title = "Tap",
                    type = ScenarioStepType.SINGLE_TAP,
                    xPx = 250f,
                    yPx = 450f,
                    postDelayMs = 20L,
                ),
                ScenarioStep(
                    id = "s2",
                    order = 2,
                    title = "Scroll",
                    type = ScenarioStepType.SCROLL,
                    xPx = 540f,
                    yPx = 1200f,
                    scrollDirection = ScrollDirection.DOWN,
                    scrollDistanceDp = 120,
                    scrollDurationMs = 100L,
                    postDelayMs = 20L,
                ),
            ),
        )
        val scenarioHarness = createEngineHarness(scenarioState, ClickMode.SCENARIO)
        scenarioHarness.engine.runClickLoop(startRealtimeMs = 0L)
        assertEquals(2, scenarioHarness.gestures.taps.size)
        assertEquals(2, scenarioHarness.gestures.swipes.size)
        assertEquals(2L, scenarioHarness.engine.completedCycles)
        assertEquals(listOf("반복 규칙 완료"), scenarioHarness.host.stopReasons)
    }

    @Test
    fun tickerLoopStopsOnMaxRunMinutesAndBatteryProtection() = runBlocking {
        val maxTimeState = AutoClickerDataState(
            settings = AppSettings(maxRunMinutes = 1),
        )
        val maxTimeHarness = createEngineHarness(maxTimeState, ClickMode.SINGLE)
        maxTimeHarness.engine.runTickerLoop(startRealtimeMs = 0L)
        assertEquals(listOf("최대 실행 시간 도달"), maxTimeHarness.host.stopReasons)
        assertTrue(maxTimeHarness.clock.nowMs() >= 60_000L)

        val batteryState = AutoClickerDataState(
            settings = AppSettings(batteryStopPercent = 20),
        )
        val batteryHarness = createEngineHarness(batteryState, ClickMode.SINGLE, batteryPercent = 18)
        batteryHarness.engine.runTickerLoop(startRealtimeMs = 0L)
        assertEquals(listOf("배터리 보호 중지"), batteryHarness.host.stopReasons)
    }

    @Test
    fun scenarioAllDisabledGuardAndEmptyInputsStopSafely() = runBlocking {
        val allDisabledState = AutoClickerDataState(
            scenarioSteps = listOf(
                ScenarioStep(id = "d1", order = 1, enabled = false),
                ScenarioStep(id = "d2", order = 2, enabled = false),
            ),
        )
        val disabledHarness = createEngineHarness(allDisabledState, ClickMode.SCENARIO)
        val keepGoing = disabledHarness.runner.runCycle(
            startRealtimeMs = 0L,
            activeConfig = ClickTimingConfig(),
            completedCyclesProvider = { 0L },
        )
        assertFalse(keepGoing)
        assertEquals(listOf("활성화된 시나리오 단계가 없습니다."), disabledHarness.host.toasts)
        assertEquals(listOf("활성화된 시나리오 단계 없음"), disabledHarness.host.stopReasons)
        assertTrue(disabledHarness.gestures.taps.isEmpty())

        val emptyMultiHarness = createEngineHarness(
            AutoClickerDataState(multiTargets = emptyList()),
            ClickMode.MULTI,
        )
        emptyMultiHarness.engine.runClickLoop(startRealtimeMs = 0L)
        assertEquals(listOf("사용자 중지"), emptyMultiHarness.host.stopReasons)

        val missingColorHarness = createEngineHarness(
            AutoClickerDataState(
                scenarioSteps = listOf(
                    ScenarioStep(
                        id = "c_missing",
                        order = 1,
                        type = ScenarioStepType.COLOR_MATCH,
                        targetColorHex = null,
                    ),
                ),
            ),
            ClickMode.SCENARIO,
        )
        val missingRes = missingColorHarness.runner.runCycle(0L, ClickTimingConfig()) { 0L }
        assertFalse(missingRes)
        assertEquals(listOf("사용자 중지"), missingColorHarness.host.stopReasons)
        assertEquals(listOf("c_missing" to false), missingColorHarness.host.missingTargets)
    }

    @Test
    fun colorMatchInvertConditionDelayRandomBoundsAndBranchJumpBehaveCorrectly() = runBlocking {
        // Hit + branch jump skips step 2 and lands on step 3
        val hitJumpState = AutoClickerDataState(
            scenarioSteps = listOf(
                ScenarioStep(
                    id = "s1",
                    order = 1,
                    title = "Color Hit",
                    type = ScenarioStepType.COLOR_MATCH,
                    targetColorHex = 0xFF00FF00L,
                    colorTolerance = 10,
                    detectCheckIntervalMs = 250L,
                    detectTimeoutMs = 1_000L,
                    onMatchJumpOrder = 3,
                    onTimeoutJumpOrder = 2,
                    postDelayMs = 20L,
                ),
                ScenarioStep(
                    id = "s2",
                    order = 2,
                    title = "Skipped Tap",
                    type = ScenarioStepType.SINGLE_TAP,
                    xPx = 111f,
                    yPx = 111f,
                ),
                ScenarioStep(
                    id = "s3",
                    order = 3,
                    title = "Target Tap",
                    type = ScenarioStepType.SINGLE_TAP,
                    xPx = 777f,
                    yPx = 888f,
                    postDelayMs = 20L,
                ),
            ),
        )
        val hitHarness = createEngineHarness(hitJumpState, ClickMode.SCENARIO)
        hitHarness.screenCapture.pixelQueue.addLast(0xFF02FC04L)
        assertTrue(hitHarness.runner.runCycle(0L, ClickTimingConfig()) { 0L })
        assertEquals(listOf(1, 3), hitHarness.host.visitedStepOrders)
        assertEquals(1, hitHarness.gestures.taps.size)
        assertEquals(777f, hitHarness.gestures.taps.first().x, 0.01f)

        // Miss until timeout jumps to timeout target (step 2)
        val missHarness = createEngineHarness(hitJumpState, ClickMode.SCENARIO)
        missHarness.screenCapture.defaultPixel = 0xFFFF0000L
        assertTrue(missHarness.runner.runCycle(0L, ClickTimingConfig()) { 0L })
        assertEquals(listOf(1, 2, 3), missHarness.host.visitedStepOrders)
        assertEquals(2, missHarness.gestures.taps.size)

        // invertCondition = true waits while color matches, then triggers once color disappears
        val invertState = AutoClickerDataState(
            scenarioSteps = listOf(
                ScenarioStep(
                    id = "inv",
                    order = 1,
                    title = "Wait Gone",
                    type = ScenarioStepType.COLOR_MATCH,
                    targetColorHex = 0xFF00FF00L,
                    colorTolerance = 8,
                    invertCondition = true,
                    detectCheckIntervalMs = 250L,
                    detectTimeoutMs = 2_000L,
                    postDelayMs = 20L,
                ),
            ),
        )
        val invertHarness = createEngineHarness(invertState, ClickMode.SCENARIO)
        invertHarness.screenCapture.pixelQueue.addLast(0xFF00FF00L) // still present -> keep waiting
        invertHarness.screenCapture.pixelQueue.addLast(0xFFFF0000L) // gone -> inverted hit
        assertTrue(invertHarness.runner.runCycle(0L, ClickTimingConfig()) { 0L })
        assertEquals(2, invertHarness.screenCapture.sampleCalls)
        assertEquals(listOf(100, 0), invertHarness.host.detectScores)

        // DELAY_RANDOM stays strictly within [delayMinMs, delayMaxMs]
        val delayState = AutoClickerDataState(
            scenarioSteps = listOf(
                ScenarioStep(
                    id = "delay",
                    order = 1,
                    title = "Random Delay",
                    type = ScenarioStepType.DELAY_RANDOM,
                    delayMinMs = 300L,
                    delayMaxMs = 500L,
                ),
            ),
        )
        val delayHarness = createEngineHarness(delayState, ClickMode.SCENARIO, random = Random(1234))
        repeat(40) {
            assertTrue(delayHarness.runner.runCycle(0L, ClickTimingConfig()) { 0L })
        }
        assertEquals(40, delayHarness.clock.sleeps.size)
        assertTrue(delayHarness.clock.sleeps.all { it in 300L..500L })
    }

    @Test
    fun autoBackupManagerComputeDiffMergeStateAndMergeExecutionRuns() {
        val currentPresetUnchanged = ClickPreset(
            id = "p_same",
            name = "Same",
            mode = ClickMode.SINGLE,
            timing = ClickTimingConfig(),
            targets = listOf(TargetPoint(id = "t1", order = 1)),
            createdAtMs = 1_000L,
        )
        val currentPresetUpdated = ClickPreset(
            id = "p_upd",
            name = "Old Name",
            mode = ClickMode.MULTI,
            timing = ClickTimingConfig(intervalValue = 100L),
            targets = listOf(TargetPoint(id = "m1", order = 1)),
            createdAtMs = 2_000L,
            runCount = 15,
            totalClicks = 900L,
            lastRunAtMs = 50_000L,
        )
        val incomingPresetUpdated = currentPresetUpdated.copy(
            name = "New Name",
            runCount = 7,
            totalClicks = 400L,
            lastRunAtMs = 25_000L,
        )
        val incomingPresetAdded = ClickPreset(
            id = "p_new",
            name = "Added",
            mode = ClickMode.SCENARIO,
            timing = ClickTimingConfig(),
            targets = emptyList(),
            createdAtMs = 3_000L,
        )

        val currentStep1 = ScenarioStep(id = "st1", order = 1, title = "Step 1")
        val currentStep2 = ScenarioStep(id = "st2", order = 2, title = "Old Step 2")
        val incomingStep2 = currentStep2.copy(title = "New Step 2")
        val incomingStep3 = ScenarioStep(id = "st3", order = 3, title = "Added Step 3")

        val localSettings = AppSettings(
            themeOption = ThemeOption.DARK,
            appLanguage = "ko",
            wideDualLayoutEnabled = false,
            autoBackupTreeUri = "content://local/tree",
            lastAutoBackupMillis = 99_999L,
        )
        val currentState = AutoClickerDataState(
            scenarioSteps = listOf(currentStep1, currentStep2),
            presets = listOf(currentPresetUnchanged, currentPresetUpdated),
            settings = localSettings,
        )
        val incomingState = AutoClickerDataState(
            scenarioSteps = listOf(currentStep1, incomingStep2, incomingStep3),
            presets = listOf(currentPresetUnchanged, incomingPresetUpdated, incomingPresetAdded),
            settings = AppSettings(
                themeOption = ThemeOption.LIGHT,
                appLanguage = "en",
                wideDualLayoutEnabled = true,
                autoBackupTreeUri = "content://remote/tree",
                lastAutoBackupMillis = 123L,
            ),
        )

        val run1 = ExecutionRunRecord("r1", "p_same", "Same", ClickMode.SINGLE, 1_000L, 2_000L, 1_000L, 10L, 10L, "stop", "2025-01-15")
        val run2 = ExecutionRunRecord("r2", "p_upd", "Old", ClickMode.MULTI, 5_000L, 6_000L, 1_000L, 20L, 10L, "stop", "2025-01-15")
        val run3 = ExecutionRunRecord("r3", "p_new", "Added", ClickMode.SCENARIO, 9_000L, 10_000L, 1_000L, 30L, 5L, "stop", "2025-01-15")

        val diff = AutoBackupManager.computeDiff(
            currentState = currentState,
            currentRuns = listOf(run1, run2),
            incomingState = incomingState,
            incomingRuns = listOf(run1, run3),
        )
        assertEquals(1, diff.presetsAdded)
        assertEquals(1, diff.presetsUpdated)
        assertEquals(1, diff.presetsUnchanged)
        assertEquals(1, diff.stepsAdded)
        assertEquals(1, diff.stepsUpdated)
        assertEquals(1, diff.runsAdded)
        assertEquals(3, diff.added)
        assertEquals(2, diff.updated)
        assertEquals(3, diff.unchanged)
        assertTrue(diff.detailLabel.contains("+1/~1/=1"))

        val merged = AutoBackupManager.mergeState(currentState, incomingState)
        assertEquals(localSettings, merged.settings)
        assertEquals(3, merged.presets.size)
        val mergedUpdated = merged.presets.first { it.id == "p_upd" }
        assertEquals("New Name", mergedUpdated.name)
        assertEquals(15, mergedUpdated.runCount)
        assertEquals(900L, mergedUpdated.totalClicks)
        assertEquals(50_000L, mergedUpdated.lastRunAtMs)
        assertEquals(listOf(1, 2, 3), merged.scenarioSteps.map { it.order })
        assertEquals("New Step 2", merged.scenarioSteps.first { it.id == "st2" }.title)

        val mergedRuns = AutoBackupManager.mergeExecutionRuns(listOf(run1, run2), listOf(run1, run3))
        assertEquals(listOf("r3", "r2", "r1"), mergedRuns.map { it.id })
    }

    private data class TapEvent(val x: Float, val y: Float, val durationMs: Long)
    private data class SwipeEvent(val startX: Float, val startY: Float, val endX: Float, val endY: Float, val durationMs: Long)

    private class FakeGestureDispatcher : GestureDispatcher {
        val taps = mutableListOf<TapEvent>()
        val swipes = mutableListOf<SwipeEvent>()

        override suspend fun tap(x: Float, y: Float, durationMs: Long): Boolean {
            taps += TapEvent(x, y, durationMs)
            return true
        }

        override suspend fun swipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long): Boolean {
            swipes += SwipeEvent(startX, startY, endX, endY, durationMs)
            return true
        }
    }

    private class FakeScreenCaptureProvider : ScreenCaptureProvider {
        val pixelQueue = ArrayDeque<Long?>()
        var defaultPixel: Long? = null
        var sampleCalls = 0

        override suspend fun capture(cropRect: PixelRect): String? = null

        override suspend fun matchTemplate(
            primaryPath: String?,
            extraPaths: List<String>,
            matchLogic: MultiImageLogic,
            similarityPercent: Int,
            roiNorm: NormalizedRect?,
            requestedIntervalMs: Long,
        ): DetectionMatch? = null

        override suspend fun samplePixelColor(
            xPx: Float,
            yPx: Float,
            requestedIntervalMs: Long,
            enforceCooldown: Boolean,
        ): Long? {
            sampleCalls++
            return if (pixelQueue.isNotEmpty()) pixelQueue.removeFirst() else defaultPixel
        }
    }

    private class FakeEngineClock : EngineClock {
        private var timeMs = 0L
        val sleeps = mutableListOf<Long>()

        override fun nowMs(): Long = timeMs

        override suspend fun sleepMs(ms: Long) {
            sleeps += ms
            timeMs += ms
        }
    }

    private class FakeOverlayVisibilityController : OverlayVisibilityController {
        override suspend fun <T> withOverlaysHidden(settleDelayMs: Long, block: suspend () -> T): T = block()
    }

    private class FakeEngineHost(
        private val state: AutoClickerDataState,
        private val mode: ClickMode,
    ) : EngineHost {
        var clicking = true
        val stopReasons = mutableListOf<String>()
        val toasts = mutableListOf<String>()
        val visitedStepOrders = mutableListOf<Int>()
        val detectScores = mutableListOf<Int>()
        val missingTargets = mutableListOf<Pair<String, Boolean>>()

        override fun isClicking(): Boolean = clicking
        override fun currentState(): AutoClickerDataState = state
        override fun activeMode(): ClickMode = mode
        override fun screenBounds(): Pair<Int, Int> = 1080 to 2400
        override fun targetScreenCenter(target: TargetPoint): Pair<Float, Float> = target.xPx to target.yPx
        override fun stepScreenCenter(step: ScenarioStep): Pair<Float, Float> = step.xPx to step.yPx
        override fun dpToPx(dp: Float): Float = dp * 2f
        override fun computeScreenshotCooldownMs(requestedIntervalMs: Long, consecutiveMisses: Int): Long =
            requestedIntervalMs.coerceAtLeast(250L)

        override fun onElapsedUpdated(elapsedMs: Long) {}
        override fun onClickSucceeded(elapsedMs: Long) {}
        override fun onScenarioStepChanged(order: Int) {
            visitedStepOrders += order
        }
        override fun onDetectScoreUpdated(score: Int) {
            detectScores += score
        }
        override fun onStatusReadout(completedCycles: Long) {}
        override fun onStop(reason: String) {
            stopReasons += reason
            clicking = false
        }
        override fun onToast(message: String) {
            toasts += message
        }
        override fun onMissingDetectionTarget(step: ScenarioStep, promptPicker: Boolean) {
            missingTargets += step.id to promptPicker
        }
    }

    private data class EngineHarness(
        val host: FakeEngineHost,
        val gestures: FakeGestureDispatcher,
        val screenCapture: FakeScreenCaptureProvider,
        val clock: FakeEngineClock,
        val runner: ScenarioRunner,
        val engine: ClickExecutionEngine,
    )

    private fun createEngineHarness(
        state: AutoClickerDataState,
        mode: ClickMode,
        batteryPercent: Int = 85,
        random: Random = Random(7),
    ): EngineHarness {
        val host = FakeEngineHost(state, mode)
        val gestures = FakeGestureDispatcher()
        val capture = FakeScreenCaptureProvider()
        val clock = FakeEngineClock()
        val battery = object : BatteryProvider {
            override fun currentPercent(): Int = batteryPercent
        }
        val runner = ScenarioRunner(
            host = host,
            gestureDispatcher = gestures,
            screenCapture = capture,
            overlayVisibility = FakeOverlayVisibilityController(),
            clock = clock,
            detectDispatcher = Dispatchers.Unconfined,
            random = random,
        )
        val engine = ClickExecutionEngine(
            host = host,
            gestureDispatcher = gestures,
            batteryProvider = battery,
            clock = clock,
            scenarioRunner = runner,
            random = random,
        )
        return EngineHarness(host, gestures, capture, clock, runner, engine)
    }
}
