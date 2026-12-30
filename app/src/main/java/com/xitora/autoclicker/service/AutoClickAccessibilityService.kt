package com.xitora.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.Rect
import android.os.BatteryManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.xitora.autoclicker.data.AutoClickerStateHolder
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
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.NormalizedRect
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

class AutoClickAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var stateHolder: AutoClickerStateHolder
    private lateinit var overlayController: OverlayController
    private lateinit var executionEngine: ClickExecutionEngine

    private var clickJob: Job? = null
    private var tickerJob: Job? = null
    private var runStartedEpochMs = 0L
    private var runStartedRealtimeMs = 0L
    private var lastVolDownPressMs = 0L
    private var lastVolUpPressMs = 0L
    private var consumeNextVolDownUp = false
    private var consumeNextVolUpUp = false
    private var lastAutoSwitchedPkg: String? = null
    @Volatile
    private var cachedBatteryPercent = 100
    private var batteryReceiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                cachedBatteryPercent = ((level * 100) / scale).coerceIn(0, 100)
            }
        }
    }

    private val gestureDispatcher = object : GestureDispatcher {
        override suspend fun tap(x: Float, y: Float, durationMs: Long): Boolean {
            val safeDuration = durationMs.coerceIn(10L, 60_000L)
            val path = Path().apply { moveTo(x, y) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            return dispatchAwaitGesture(gesture, safeDuration + 1200L)
        }

        override suspend fun swipe(
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            durationMs: Long
        ): Boolean {
            val safeDuration = durationMs.coerceIn(80L, 5_000L)
            val path = Path().apply {
                moveTo(startX, startY)
                lineTo(endX, endY)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, safeDuration)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            return dispatchAwaitGesture(gesture, safeDuration + 1500L)
        }
    }

    private val screenCaptureProvider = object : ScreenCaptureProvider {
        override suspend fun capture(cropRect: PixelRect): String? {
            return ScreenDetector.captureAndCropTemplateImage(
                service = this@AutoClickAccessibilityService,
                cropRect = Rect(cropRect.left, cropRect.top, cropRect.right, cropRect.bottom)
            )
        }

        override suspend fun matchTemplate(
            primaryPath: String?,
            extraPaths: List<String>,
            matchLogic: MultiImageLogic,
            similarityPercent: Int,
            roiNorm: NormalizedRect?,
            requestedIntervalMs: Long
        ): DetectionMatch? {
            val res = ScreenDetector.detectMultiImageInService(
                service = this@AutoClickAccessibilityService,
                primaryPath = primaryPath,
                extraPaths = extraPaths,
                matchLogic = matchLogic,
                similarityPercent = similarityPercent,
                roiNorm = roiNorm,
                requestedIntervalMs = requestedIntervalMs
            ) ?: return null
            return DetectionMatch(
                matched = res.matched,
                bestScore = res.bestScore,
                matchedRect = res.matchedRect?.let {
                    PixelRect(it.left, it.top, it.right, it.bottom)
                }
            )
        }

        override suspend fun samplePixelColor(
            xPx: Float,
            yPx: Float,
            requestedIntervalMs: Long,
            enforceCooldown: Boolean
        ): Long? {
            return ScreenDetector.samplePixelColorInService(
                service = this@AutoClickAccessibilityService,
                xPx = xPx,
                yPx = yPx,
                requestedIntervalMs = requestedIntervalMs,
                enforceCooldown = enforceCooldown
            )
        }
    }

    private val batteryProvider = object : BatteryProvider {
        override fun currentPercent(): Int = cachedBatteryPercent
    }

    private val overlayVisibilityController = object : OverlayVisibilityController {
        override suspend fun <T> withOverlaysHidden(settleDelayMs: Long, block: suspend () -> T): T {
            withContext(Dispatchers.Main.immediate) {
                overlayController.setAllOverlaysTemporarilyHidden(true)
            }
            try {
                delay(settleDelayMs)
                return block()
            } finally {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    overlayController.setAllOverlaysTemporarilyHidden(false)
                }
            }
        }
    }

    private val engineClock = object : EngineClock {
        override fun nowMs(): Long = SystemClock.elapsedRealtime()
        override suspend fun sleepMs(ms: Long) = delay(ms)
    }

    private val engineHost = object : EngineHost {
        override fun isClicking(): Boolean = stateHolder.runtime.value.isClicking
        override fun currentState(): AutoClickerDataState = stateHolder.state.value
        override fun activeMode(): ClickMode = stateHolder.runtime.value.activeMode
        override fun screenBounds(): Pair<Int, Int> = overlayController.screenBounds()
        override fun targetScreenCenter(target: TargetPoint): Pair<Float, Float> =
            overlayController.getTargetScreenCenter(target)
        override fun stepScreenCenter(step: ScenarioStep): Pair<Float, Float> =
            overlayController.getScenarioStepScreenCenter(step)
        override fun dpToPx(dp: Float): Float = this@AutoClickAccessibilityService.dpToPx(dp)
        override fun computeScreenshotCooldownMs(requestedIntervalMs: Long, consecutiveMisses: Int): Long =
            ScreenDetector.computeScreenshotCooldownMs(
                sdkInt = Build.VERSION.SDK_INT,
                requestedIntervalMs = requestedIntervalMs,
                consecutiveMissesOrErrors = consecutiveMisses
            )

        override fun onElapsedUpdated(elapsedMs: Long) {
            stateHolder.updateRuntime { it.copy(elapsedMs = elapsedMs) }
        }

        override fun onClickSucceeded(elapsedMs: Long) {
            stateHolder.updateRuntime { it.copy(clickCount = it.clickCount + 1L, elapsedMs = elapsedMs) }
        }

        override fun onScenarioStepChanged(order: Int) {
            stateHolder.updateRuntime { it.copy(currentScenarioStepOrder = order) }
        }

        override fun onDetectScoreUpdated(score: Int) {
            stateHolder.updateRuntime { it.copy(lastDetectScore = score) }
        }

        override fun onStatusReadout(completedCycles: Long) {
            overlayController.updateStatusReadout(completedCycles)
        }

        override fun onStop(reason: String) {
            stopClicking(reason)
        }

        override fun onToast(message: String) {
            showToast(message)
        }

        override fun onMissingDetectionTarget(step: ScenarioStep, promptPicker: Boolean) {
            if (promptPicker) {
                promptDetectionTargetPicker(step = step, resumeAfterSave = true)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        stateHolder = AutoClickerStateHolder.getInstance(applicationContext)
        stateHolder.loadSync()
        overlayController = OverlayController(
            serviceContext = this,
            stateHolder = stateHolder,
            onToggleRun = { toggleClicking() },
            onPauseBeforeEdit = { stopClicking() },
            onCloseOverlay = { hideOverlay() }
        )
        val scenarioRunner = ScenarioRunner(
            host = engineHost,
            gestureDispatcher = gestureDispatcher,
            screenCapture = screenCaptureProvider,
            overlayVisibility = overlayVisibilityController,
            clock = engineClock,
            detectDispatcher = Dispatchers.Default
        )
        executionEngine = ClickExecutionEngine(
            host = engineHost,
            gestureDispatcher = gestureDispatcher,
            batteryProvider = batteryProvider,
            clock = engineClock,
            scenarioRunner = scenarioRunner
        )
        registerBatteryReceiver()
        stateHolder.updateRuntime { it.copy(isAccessibilityEnabled = true) }
        syncKeyEventFilterFlag()
        runCatching { WidgetUpdater.refreshAll(this) }
    }

    private fun registerBatteryReceiver() {
        if (batteryReceiverRegistered) return
        runCatching {
            val sticky = ContextCompat.registerReceiver(
                this,
                batteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            if (sticky != null) {
                batteryReceiver.onReceive(this, sticky)
            }
            batteryReceiverRegistered = true
        }
    }

    private fun unregisterBatteryReceiver() {
        if (!batteryReceiverRegistered) return
        runCatching { unregisterReceiver(batteryReceiver) }
        batteryReceiverRegistered = false
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::stateHolder.isInitialized || !::overlayController.isInitialized) return
        if (!stateHolder.runtime.value.isOverlayVisible) return
        val cycles = if (::executionEngine.isInitialized) executionEngine.completedCycles else 0L
        overlayController.onConfigurationChanged(cycles)
    }

    private fun syncKeyEventFilterFlag() {
        if (!::stateHolder.isInitialized) return
        val info = serviceInfo ?: return
        val wantFilter = stateHolder.state.value.settings.volumeKeyControlEnabled
        val hasFlag = (info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0
        if (wantFilter != hasFlag) {
            info.flags = if (wantFilter) {
                info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            } else {
                info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
            }
            serviceInfo = info
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null || !::stateHolder.isInitialized) return false
        val settings = stateHolder.state.value.settings
        val rt = stateHolder.runtime.value

        if (event.action == KeyEvent.ACTION_UP) {
            return when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (consumeNextVolDownUp) {
                        consumeNextVolDownUp = false
                        true
                    } else false
                }
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (consumeNextVolUpUp) {
                        consumeNextVolUpUp = false
                        true
                    } else false
                }
                else -> false
            }
        }

        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return false
        if (!settings.volumeKeyControlEnabled || !rt.isOverlayVisible) return false

        val now = SystemClock.elapsedRealtime()
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (now - lastVolDownPressMs <= 450L) {
                    lastVolDownPressMs = 0L
                    consumeNextVolDownUp = true
                    toggleClicking()
                    true
                } else {
                    lastVolDownPressMs = now
                    false
                }
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (rt.isClicking) return false
                if (now - lastVolUpPressMs <= 450L) {
                    lastVolUpPressMs = 0L
                    consumeNextVolUpUp = true
                    stateHolder.updateSettings { it.copy(isOverlayLocked = !it.isOverlayLocked) }
                    true
                } else {
                    lastVolUpPressMs = now
                    false
                }
            }
            else -> false
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!::stateHolder.isInitialized) return
        val data = stateHolder.state.value
        if (!data.settings.autoSwitchPresetByApp) return

        val pkg = event.packageName?.toString()?.trim() ?: return
        if (pkg.isEmpty() || pkg == packageName || pkg == "com.android.systemui") return

        val matchedPreset = data.presets.firstOrNull { it.boundPackageName == pkg }
        if (matchedPreset != null) {
            if (lastAutoSwitchedPkg != pkg) {
                lastAutoSwitchedPkg = pkg
                stateHolder.applyPreset(matchedPreset)
                showOverlay(matchedPreset.mode)
            }
        } else if (lastAutoSwitchedPkg != null) {
            lastAutoSwitchedPkg = null
            if (stateHolder.runtime.value.isClicking) {
                stopClicking()
            }
        }
    }

    override fun onInterrupt() {
        stopClicking()
    }

    override fun onDestroy() {
        stopClicking()
        unregisterBatteryReceiver()
        if (::overlayController.isInitialized) {
            overlayController.hideAllOverlays()
        }
        if (::stateHolder.isInitialized) {
            stateHolder.updateRuntime {
                it.copy(
                    isAccessibilityEnabled = false,
                    isOverlayVisible = false,
                    isClicking = false
                )
            }
        }
        serviceScope.cancel()
        instance = null
        runCatching { WidgetUpdater.refreshAll(this) }
        super.onDestroy()
    }

    fun showOverlay(mode: ClickMode) {
        stopClicking()
        if (::executionEngine.isInitialized) executionEngine.resetCycles()
        stateHolder.updateRuntime {
            it.copy(
                isOverlayVisible = true,
                activeMode = mode,
                isClicking = false,
                elapsedMs = 0L,
                clickCount = 0L,
                currentScenarioStepOrder = 1
            )
        }
        overlayController.showOverlays(mode)
        runCatching { WidgetUpdater.refreshAll(this) }
    }

    fun hideOverlay() {
        stopClicking()
        overlayController.hideAllOverlays()
        stateHolder.updateRuntime {
            it.copy(
                isOverlayVisible = false,
                isClicking = false,
                elapsedMs = 0L,
                clickCount = 0L
            )
        }
        runCatching { WidgetUpdater.refreshAll(this) }
    }

    fun syncFromState() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            serviceScope.launch { syncFromState() }
            return
        }
        syncKeyEventFilterFlag()
        val rt = stateHolder.runtime.value
        if (!rt.isOverlayVisible) return
        if (!rt.isClicking) {
            overlayController.rebuildTargets(rt.activeMode)
        }
        val cycles = if (::executionEngine.isInitialized) executionEngine.completedCycles else 0L
        overlayController.updateStatusReadout(cycles)
    }

    fun toggleClicking() {
        if (stateHolder.runtime.value.isClicking) {
            stopClicking()
        } else {
            startClicking()
        }
    }

    fun startClicking() {
        val rt = stateHolder.runtime.value
        if (!rt.isOverlayVisible || rt.isClicking || !::executionEngine.isInitialized) return

        overlayController.dismissModal()
        executionEngine.resetCycles()
        val startRealtime = SystemClock.elapsedRealtime()
        runStartedRealtimeMs = startRealtime
        runStartedEpochMs = System.currentTimeMillis()

        stateHolder.updateRuntime {
            it.copy(
                isClicking = true,
                elapsedMs = 0L,
                clickCount = 0L,
                currentScenarioStepOrder = 1
            )
        }
        overlayController.setTargetsTouchThrough(true)
        overlayController.updateStatusReadout(0L)

        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            executionEngine.runTickerLoop(startRealtime)
        }

        clickJob?.cancel()
        clickJob = serviceScope.launch {
            executionEngine.runClickLoop(startRealtime)
        }
        runCatching { WidgetUpdater.refreshAll(this) }
    }

    fun stopClicking(reason: String = "사용자 중지") {
        val wasClicking = ::stateHolder.isInitialized && stateHolder.runtime.value.isClicking
        val snapshotRuntime = if (::stateHolder.isInitialized) stateHolder.runtime.value else null
        val cycles = if (::executionEngine.isInitialized) executionEngine.completedCycles else 0L
        clickJob?.cancel()
        clickJob = null
        tickerJob?.cancel()
        tickerJob = null
        if (wasClicking && snapshotRuntime != null) {
            val endEpoch = System.currentTimeMillis()
            val durationMs = if (runStartedRealtimeMs > 0L) {
                (SystemClock.elapsedRealtime() - runStartedRealtimeMs).coerceAtLeast(0L)
            } else snapshotRuntime.elapsedMs
            if (durationMs >= 300L || snapshotRuntime.clickCount > 0L) {
                stateHolder.recordExecutionRun(
                    mode = snapshotRuntime.activeMode,
                    presetId = snapshotRuntime.activePresetId,
                    startedAtMs = if (runStartedEpochMs > 0L) runStartedEpochMs else (endEpoch - durationMs),
                    endedAtMs = endEpoch,
                    durationMs = durationMs,
                    totalClicks = snapshotRuntime.clickCount,
                    completedCycles = cycles,
                    stopReason = reason
                )
            }
            runStartedEpochMs = 0L
            runStartedRealtimeMs = 0L
        }
        if (::stateHolder.isInitialized) {
            stateHolder.updateRuntime { it.copy(isClicking = false) }
        }
        if (::overlayController.isInitialized) {
            overlayController.setTargetsTouchThrough(stateHolder.state.value.settings.isOverlayLocked)
            overlayController.updateStatusReadout(cycles)
        }
        runCatching { WidgetUpdater.refreshAll(this) }
    }

    fun promptDetectionTargetPicker(step: ScenarioStep, resumeAfterSave: Boolean) {
        if (!::overlayController.isInitialized) return
        overlayController.openDetectionTargetPicker(
            step = step,
            resumeAfterSave = resumeAfterSave,
            onSaveCropRect = { cropRect, useRoi ->
                serviceScope.launch {
                    val savedPath = overlayVisibilityController.withOverlaysHidden(settleDelayMs = 180L) {
                        screenCaptureProvider.capture(
                            PixelRect(cropRect.left, cropRect.top, cropRect.right, cropRect.bottom)
                        )
                    }
                    if (savedPath != null) {
                        val roiNorm = if (useRoi) {
                            val (sw, sh) = overlayController.screenBounds()
                            val w = sw.coerceAtLeast(1).toFloat()
                            val h = sh.coerceAtLeast(1).toFloat()
                            NormalizedRect(
                                left = (cropRect.left / w).coerceIn(0f, 1f),
                                top = (cropRect.top / h).coerceIn(0f, 1f),
                                right = (cropRect.right / w).coerceIn(0f, 1f),
                                bottom = (cropRect.bottom / h).coerceIn(0f, 1f)
                            )
                        } else {
                            null
                        }
                        stateHolder.updateScenarioStep(
                            step.copy(targetImagePath = savedPath, detectRoiRectNorm = roiNorm)
                        )
                        if (resumeAfterSave) {
                            startClicking()
                        }
                    }
                }
            }
        )
    }

    fun testScenarioStepDetection(step: ScenarioStep) {
        if (!::overlayController.isInitialized) return
        serviceScope.launch {
            val result = overlayVisibilityController.withOverlaysHidden(settleDelayMs = 180L) {
                ScreenDetector.detectImageWithScoreInService(
                    service = this@AutoClickAccessibilityService,
                    imagePath = step.targetImagePath,
                    similarityPercent = step.imageSimilarityPercent,
                    roiNorm = step.detectRoiRectNorm
                )
            }
            overlayController.showImageMatchTestOverlay(step, result)
        }
    }

    fun sampleColorForScenarioStep(step: ScenarioStep) {
        if (!::overlayController.isInitialized) return
        serviceScope.launch {
            val (cx, cy) = overlayController.getScenarioStepScreenCenter(step)
            val sampledHex = overlayVisibilityController.withOverlaysHidden(settleDelayMs = 120L) {
                screenCaptureProvider.samplePixelColor(xPx = cx, yPx = cy, enforceCooldown = false)
            }
            if (sampledHex != null) {
                stateHolder.updateScenarioStep(step.copy(targetColorHex = sampledHex))
                val rgb = String.format(Locale.US, "#%06X", (sampledHex and 0xFFFFFFL).toInt())
                showToast("색상 추출 완료: $rgb")
            } else {
                showToast("색상 추출 실패 (잠시 후 다시 시도하세요)")
            }
        }
    }

    suspend fun sampleLiveColorAt(xPx: Float, yPx: Float): Long? {
        if (!::overlayController.isInitialized) return null
        return overlayVisibilityController.withOverlaysHidden(settleDelayMs = 120L) {
            screenCaptureProvider.samplePixelColor(xPx = xPx, yPx = yPx, enforceCooldown = false)
        }
    }

    private fun showToast(message: String) {
        runCatching {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun dispatchAwaitGesture(gesture: GestureDescription, timeoutMs: Long): Boolean {
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val dispatched = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
                if (!dispatched && cont.isActive) {
                    cont.resume(false)
                }
            }
        } ?: false
    }

    companion object {
        @Volatile
        var instance: AutoClickAccessibilityService? = null
            private set
    }
}
