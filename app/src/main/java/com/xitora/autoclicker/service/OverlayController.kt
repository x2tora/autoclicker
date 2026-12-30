package com.xitora.autoclicker.service

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.xitora.autoclicker.R
import com.xitora.autoclicker.data.AutoClickerStateHolder
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.util.AppLocaleHelper
import kotlin.math.roundToInt

/**
 * Manages the two screen overlays:
 * 1) Floating Control Panel ([FloatingControlPanelView])
 * 2) Generated Touch Targets ([TargetReticleView] list)
 * plus the optional modal editor displayed over apps.
 */
class OverlayController(
    private val serviceContext: Context,
    private val stateHolder: AutoClickerStateHolder,
    private val onToggleRun: () -> Unit,
    private val onPauseBeforeEdit: () -> Unit,
    private val onCloseOverlay: () -> Unit
) {
    private val windowManager = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var controlPanelView: FloatingControlPanelView? = null
    private var controlPanelParams: WindowManager.LayoutParams? = null

    private val targetHolders = mutableListOf<TargetWindowHolder>()
    private var activeModalView: View? = null
    private var panelXF = 24f
    private var panelYF = 240f
    private var overlayHideDepth = 0
    private var panelSnapAnimator: ValueAnimator? = null

    private data class TargetWindowHolder(
        val targetId: String,
        val view: TargetReticleView,
        val params: WindowManager.LayoutParams,
        var centerXF: Float,
        var centerYF: Float
    )

    private fun overlayWindowType(): Int {
        return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    }

    private fun isEffectiveDark(): Boolean {
        return when (stateHolder.state.value.settings.themeOption) {
            ThemeOption.DARK -> true
            ThemeOption.LIGHT -> false
            ThemeOption.SYSTEM -> {
                val nightFlags = serviceContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun isEffectiveAmoled(): Boolean =
        isEffectiveDark() && stateHolder.state.value.settings.amoledBlackEnabled

    private fun screenDimensions(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = serviceContext.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    fun showOverlays(mode: ClickMode) {
        overlayHideDepth = 0
        ensureControlPanelShown()
        rebuildTargets(mode)
        updateStatusReadout(completedCycles = 0L)
    }

    fun hideAllOverlays() {
        overlayHideDepth = 0
        panelSnapAnimator?.cancel()
        panelSnapAnimator = null
        dismissModal()
        targetHolders.forEach { holder ->
            runCatching { windowManager.removeView(holder.view) }
        }
        targetHolders.clear()
        controlPanelView?.let { panel ->
            runCatching { windowManager.removeView(panel) }
        }
        controlPanelView = null
        controlPanelParams = null
    }

    private fun ensureControlPanelShown() {
        if (controlPanelView != null) return
        val rt = stateHolder.runtime.value
        val (screenW, screenH) = screenDimensions()

        panelXF = rt.controlPanelX.coerceIn(0, (screenW - 140).coerceAtLeast(0)).toFloat()
        panelYF = rt.controlPanelY.coerceIn(40, (screenH - 380).coerceAtLeast(40)).toFloat()

        val panel = FloatingControlPanelView(
            context = serviceContext,
            onCloseClick = onCloseOverlay,
            onSettingsClick = { openModeSettingsModal() },
            onToggleLockClick = {
                val cur = stateHolder.state.value.settings.isOverlayLocked
                stateHolder.updateSettings { it.copy(isOverlayLocked = !cur) }
            },
            onRecordClick = {
                openTouchRecorder()
            },
            onAddTargetClick = {
                val (sw, sh) = screenDimensions()
                val mode = stateHolder.runtime.value.activeMode
                if (mode == ClickMode.SCENARIO) {
                    val existingCount = stateHolder.state.value.scenarioSteps.size
                    val spawnX = (sw * 0.5f + ((existingCount % 3) - 1) * 90f).coerceIn(100f, (sw - 100).toFloat())
                    val spawnY = (sh * 0.52f + ((existingCount / 3) % 3) * 90f).coerceIn(180f, (sh - 180).toFloat())
                    stateHolder.addScenarioStep(ScenarioStepType.SINGLE_TAP, spawnX, spawnY)
                } else {
                    val existingCount = stateHolder.state.value.multiTargets.size
                    val spawnX = (sw * 0.5f + ((existingCount % 3) - 1) * 90f).coerceIn(100f, (sw - 100).toFloat())
                    val spawnY = (sh * 0.52f + ((existingCount / 3) % 3) * 90f).coerceIn(180f, (sh - 180).toFloat())
                    stateHolder.addMultiTarget(spawnX, spawnY)
                }
            },
            onRemoveTargetClick = {
                if (stateHolder.runtime.value.activeMode == ClickMode.SCENARIO) {
                    stateHolder.removeLastScenarioStep()
                } else {
                    stateHolder.removeLastMultiTarget()
                }
            },
            onToggleRunClick = onToggleRun,
            onPanelDrag = { dx, dy ->
                panelSnapAnimator?.cancel()
                panelSnapAnimator = null
                val lp = controlPanelParams ?: return@FloatingControlPanelView
                val (sw, sh) = screenDimensions()
                val panelW = controlPanelView?.width?.takeIf { it > 0 } ?: 140
                val panelH = controlPanelView?.height?.takeIf { it > 0 } ?: 420
                panelXF = (panelXF + dx).coerceIn(0f, (sw - panelW).coerceAtLeast(0).toFloat())
                panelYF = (panelYF + dy).coerceIn(0f, (sh - panelH).coerceAtLeast(0).toFloat())
                lp.x = panelXF.roundToInt()
                lp.y = panelYF.roundToInt()
                runCatching { windowManager.updateViewLayout(controlPanelView, lp) }
                stateHolder.updateRuntime { it.copy(controlPanelX = lp.x, controlPanelY = lp.y) }
            },
            onPresetSwitchClick = { openQuickPresetMenu() },
            onPanelDragEnd = { snapPanelToNearestEdge() }
        )

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = rt.controlPanelX.coerceIn(0, (screenW - 140).coerceAtLeast(0))
            y = rt.controlPanelY.coerceIn(40, (screenH - 380).coerceAtLeast(40))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(panel, lp)
            controlPanelView = panel
            controlPanelParams = lp
        }
    }

    private data class RenderedReticleSpec(
        val carrier: TargetPoint,
        val badgeText: String? = null,
        val scrollDirection: ScrollDirection? = null
    )

    private fun ScenarioStep.asTargetPointCarrier(): TargetPoint {
        return TargetPoint(
            id = id,
            order = order,
            xPx = xPx,
            yPx = yPx,
            intervalValue = postDelayMs,
            intervalUnit = TimeUnitOption.MS,
            durationValue = tapDurationMs,
            durationUnit = TimeUnitOption.MS,
            antiBotRandomEnabled = antiBotRandomEnabled,
            randomRadiusDp = randomRadiusDp
        )
    }

    fun rebuildTargets(mode: ClickMode) {
        val data = stateHolder.state.value
        val specs = when (mode) {
            ClickMode.SINGLE -> listOf(RenderedReticleSpec(data.singleTarget))
            ClickMode.MULTI -> data.multiTargets.map { RenderedReticleSpec(it) }
            ClickMode.SCENARIO -> data.scenarioSteps.map { step ->
                RenderedReticleSpec(
                    carrier = step.asTargetPointCarrier(),
                    badgeText = step.badgeText(),
                    scrollDirection = step.scrollDirection.takeIf { step.type == ScenarioStepType.SCROLL }
                )
            }
        }
        val isRunning = stateHolder.runtime.value.isClicking
        val isLocked = isRunning || data.settings.isOverlayLocked

        // Remove existing targets cleanly
        targetHolders.forEach { holder ->
            runCatching { windowManager.removeView(holder.view) }
        }
        targetHolders.clear()

        val (screenW, screenH) = screenDimensions()
        val sizeDp = data.settings.targetSizeDp
        val opacity = data.settings.targetOpacityPercent
        val showZoneGuide = data.settings.showAntiBotZoneGuide

        specs.forEach { spec ->
            val target = spec.carrier
            val reticleView = TargetReticleView(
                context = serviceContext,
                target = target,
                reticleSizeDp = sizeDp,
                opacityPercent = opacity,
                showAntiBotZoneGuide = showZoneGuide,
                customBadgeText = spec.badgeText,
                scrollDirection = spec.scrollDirection,
                onMoved = { pt, dx, dy ->
                    val holder = targetHolders.firstOrNull { it.targetId == pt.id } ?: return@TargetReticleView
                    val (sw, sh) = screenDimensions()
                    val winSize = holder.view.requiredWindowSizePx()
                    val half = winSize / 2f
                    holder.centerXF = (holder.centerXF + dx).coerceIn(24f, (sw - 24).coerceAtLeast(24).toFloat())
                    holder.centerYF = (holder.centerYF + dy).coerceIn(24f, (sh - 24).coerceAtLeast(24).toFloat())
                    holder.params.x = (holder.centerXF - half).roundToInt()
                    holder.params.y = (holder.centerYF - half).roundToInt()
                    holder.view.target = holder.view.target.copy(xPx = holder.centerXF, yPx = holder.centerYF)
                    runCatching { windowManager.updateViewLayout(holder.view, holder.params) }
                },
                onMoveFinished = { pt ->
                    val holder = targetHolders.firstOrNull { it.targetId == pt.id } ?: return@TargetReticleView
                    when (stateHolder.runtime.value.activeMode) {
                        ClickMode.SINGLE -> stateHolder.updateSingleTargetPosition(holder.centerXF, holder.centerYF)
                        ClickMode.MULTI -> stateHolder.updateMultiTargetPosition(pt.id, holder.centerXF, holder.centerYF)
                        ClickMode.SCENARIO -> stateHolder.updateScenarioStepPosition(pt.id, holder.centerXF, holder.centerYF)
                    }
                },
                onTap = { pt ->
                    openSingleTargetModal(pt)
                }
            ).apply {
                isLockedForClicking = isLocked
            }

            val winSize = reticleView.requiredWindowSizePx()
            val half = winSize / 2f
            val clampedX = target.xPx.coerceIn(36f, (screenW - 36).toFloat())
            val clampedY = target.yPx.coerceIn(60f, (screenH - 60).toFloat())

            val flags = baseTargetFlags(isLocked)
            val lp = WindowManager.LayoutParams(
                winSize,
                winSize,
                overlayWindowType(),
                flags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = (clampedX - half).roundToInt()
                y = (clampedY - half).roundToInt()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            runCatching {
                windowManager.addView(reticleView, lp)
                targetHolders.add(TargetWindowHolder(target.id, reticleView, lp, clampedX, clampedY))
            }
        }
    }

    private fun baseTargetFlags(isRunning: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (isRunning) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    fun setTargetsTouchThrough(touchThrough: Boolean) {
        targetHolders.forEach { holder ->
            holder.view.isLockedForClicking = touchThrough
            holder.view.alpha = 1f
            holder.params.flags = baseTargetFlags(touchThrough)
            runCatching { windowManager.updateViewLayout(holder.view, holder.params) }
        }
    }

    fun setAllOverlaysTemporarilyHidden(hidden: Boolean) {
        if (hidden) {
            overlayHideDepth++
        } else {
            overlayHideDepth = (overlayHideDepth - 1).coerceAtLeast(0)
        }
        val alphaVal = if (overlayHideDepth > 0) 0f else 1f
        controlPanelView?.alpha = alphaVal
        targetHolders.forEach { holder ->
            holder.view.alpha = alphaVal
        }
    }

    fun onConfigurationChanged(completedCycles: Long) {
        val (sw, sh) = screenDimensions()
        controlPanelView?.let { panel ->
            val lp = controlPanelParams ?: return@let
            val panelW = panel.width.takeIf { it > 0 } ?: 140
            val panelH = panel.height.takeIf { it > 0 } ?: 420
            panelXF = panelXF.coerceIn(0f, (sw - panelW).coerceAtLeast(0).toFloat())
            panelYF = panelYF.coerceIn(0f, (sh - panelH).coerceAtLeast(0).toFloat())
            lp.x = panelXF.roundToInt()
            lp.y = panelYF.roundToInt()
            runCatching { windowManager.updateViewLayout(panel, lp) }
            stateHolder.updateRuntime { it.copy(controlPanelX = lp.x, controlPanelY = lp.y) }
        }
        targetHolders.forEach { holder ->
            val winSize = holder.view.requiredWindowSizePx()
            val half = winSize / 2f
            holder.centerXF = holder.centerXF.coerceIn(24f, (sw - 24).coerceAtLeast(24).toFloat())
            holder.centerYF = holder.centerYF.coerceIn(24f, (sh - 24).coerceAtLeast(24).toFloat())
            holder.params.x = (holder.centerXF - half).roundToInt()
            holder.params.y = (holder.centerYF - half).roundToInt()
            holder.view.target = holder.view.target.copy(xPx = holder.centerXF, yPx = holder.centerYF)
            runCatching { windowManager.updateViewLayout(holder.view, holder.params) }
        }
        updateStatusReadout(completedCycles)
    }

    /**
     * Reads exact physical screen coordinates of the target reticle center so [dispatchGesture]
     * lands dead-center inside the crosshair regardless of display cutouts or status bars.
     */
    fun getTargetScreenCenter(target: TargetPoint): Pair<Float, Float> {
        val holder = targetHolders.firstOrNull { it.targetId == target.id }
        if (holder != null && holder.view.isAttachedToWindow && holder.view.width > 0) {
            val loc = IntArray(2)
            holder.view.getLocationOnScreen(loc)
            return (loc[0] + holder.view.width / 2f) to (loc[1] + holder.view.height / 2f)
        }
        return target.xPx to target.yPx
    }

    fun getScenarioStepScreenCenter(step: ScenarioStep): Pair<Float, Float> {
        return getTargetScreenCenter(step.asTargetPointCarrier())
    }

    fun screenBounds(): Pair<Int, Int> = screenDimensions()

    fun updateStatusReadout(completedCycles: Long) {
        val rt = stateHolder.runtime.value
        val data = stateHolder.state.value
        val activeConfig = when (rt.activeMode) {
            ClickMode.SINGLE -> data.singleConfig
            ClickMode.MULTI -> data.multiConfig
            ClickMode.SCENARIO -> data.scenarioConfig
        }
        controlPanelView?.keepScreenOn = rt.isClicking && data.settings.keepScreenOnWhileRunning
        controlPanelView?.updateState(
            mode = rt.activeMode,
            isRunning = rt.isClicking,
            elapsedMs = rt.elapsedMs,
            clickCount = rt.clickCount,
            completedCycles = completedCycles,
            activeConfig = activeConfig,
            isDarkSurface = isEffectiveDark(),
            isLocked = data.settings.isOverlayLocked,
            currentScenarioStepOrder = rt.currentScenarioStepOrder,
            totalScenarioSteps = data.scenarioSteps.size,
            lastDetectScore = rt.lastDetectScore,
            isAmoledBlack = data.settings.amoledBlackEnabled
        )
    }

    private fun snapPanelToNearestEdge() {
        val panel = controlPanelView ?: return
        val lp = controlPanelParams ?: return
        val (sw, _) = screenDimensions()
        val panelW = panel.width.takeIf { it > 0 } ?: 140
        val margin = serviceContext.dpToPx(8f)
        val maxX = (sw - panelW - margin).coerceAtLeast(margin)
        val targetX = if (panelXF + panelW / 2f < sw / 2f) margin else maxX
        panelSnapAnimator?.cancel()
        val startX = panelXF
        panelSnapAnimator = ValueAnimator.ofFloat(startX, targetX).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                panelXF = v
                lp.x = v.roundToInt()
                runCatching { windowManager.updateViewLayout(panel, lp) }
                stateHolder.updateRuntime { it.copy(controlPanelX = lp.x, controlPanelY = lp.y) }
            }
            start()
        }
    }

    private fun openQuickPresetMenu() {
        onPauseBeforeEdit()
        dismissModal()
        val loc = AppLocaleHelper.wrapContext(serviceContext)
        val p = OverlayPalette.of(isEffectiveDark(), isEffectiveAmoled())
        val backdrop = OverlayViewHelpers.makeModalBackdrop(serviceContext) { dismissModal() }
        val card = OverlayViewHelpers.makeModalCard(serviceContext, p)

        card.addView(TextView(serviceContext).apply {
            text = loc.getString(R.string.overlay_quick_presets)
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        card.addView(TextView(serviceContext).apply {
            text = loc.getString(R.string.overlay_quick_presets_desc)
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, serviceContext.dpToPxInt(2f), 0, serviceContext.dpToPxInt(10f))
        })

        val modeRow = LinearLayout(serviceContext).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = serviceContext.dpToPxInt(10f) }
        }
        val activeMode = stateHolder.runtime.value.activeMode
        val modeEntries = listOf(
            ClickMode.SINGLE to loc.getString(R.string.mode_single_title),
            ClickMode.MULTI to loc.getString(R.string.mode_multi_title),
            ClickMode.SCENARIO to loc.getString(R.string.mode_scenario_title)
        )
        modeEntries.forEachIndexed { idx, (mode, label) ->
            modeRow.addView(
                OverlayViewHelpers.createPillChip(
                    serviceContext, label, mode == activeMode, p.cardSurface, p.textPrimary, p.primaryBlue
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, serviceContext.dpToPxInt(42f), 1f).apply {
                        if (idx > 0) marginStart = serviceContext.dpToPxInt(6f)
                    }
                    setOnClickListener {
                        stateHolder.updateRuntime { it.copy(activePresetId = null, activeMode = mode) }
                        dismissModal()
                        showOverlays(mode)
                    }
                }
            )
        }
        card.addView(modeRow)

        val presets = stateHolder.state.value.presets
            .filterNot { it.isArchived }
            .sortedByDescending { it.isPinned }
        val activePresetId = stateHolder.runtime.value.activePresetId

        val scroll = ScrollView(serviceContext).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { height = if (presets.size > 4) serviceContext.dpToPxInt(240f) else LinearLayout.LayoutParams.WRAP_CONTENT }
        }
        val list = LinearLayout(serviceContext).apply { orientation = LinearLayout.VERTICAL }
        if (presets.isEmpty()) {
            list.addView(TextView(serviceContext).apply {
                text = loc.getString(R.string.overlay_no_presets)
                setTextColor(p.textSecondary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                setPadding(0, serviceContext.dpToPxInt(14f), 0, serviceContext.dpToPxInt(14f))
            })
        } else {
            presets.forEach { preset ->
                val isSelected = preset.id == activePresetId
                val intervalMs = ClickEngineCalculator.resolveIntervalMs(preset.timing.intervalValue, preset.timing.intervalUnit)
                val modeName = loc.getString(
                    when (preset.mode) {
                        ClickMode.SINGLE -> R.string.mode_single_title
                        ClickMode.MULTI -> R.string.mode_multi_title
                        ClickMode.SCENARIO -> R.string.mode_scenario_title
                    }
                )
                val pinMark = if (preset.isPinned) "★ " else ""
                list.addView(
                    OverlayViewHelpers.createActionButton(
                        serviceContext,
                        "$pinMark${preset.name} ($modeName · ${intervalMs}ms)",
                        if (isSelected) p.primaryBlue else p.cardSurface,
                        if (isSelected) Color.WHITE else p.textPrimary
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            serviceContext.dpToPxInt(48f)
                        ).apply { bottomMargin = serviceContext.dpToPxInt(6f) }
                        setOnClickListener {
                            stateHolder.applyPreset(preset)
                            dismissModal()
                            showOverlays(preset.mode)
                            runCatching {
                                Toast.makeText(
                                    serviceContext,
                                    loc.getString(R.string.overlay_preset_switched, preset.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )
            }
        }
        scroll.addView(list)
        card.addView(scroll)

        card.addView(
            OverlayViewHelpers.createActionButton(
                serviceContext,
                loc.getString(R.string.action_close),
                p.cardSurface,
                p.textPrimary
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    serviceContext.dpToPxInt(46f)
                ).apply { topMargin = serviceContext.dpToPxInt(8f) }
                setOnClickListener { dismissModal() }
            }
        )

        backdrop.addView(
            card,
            FrameLayout.LayoutParams(
                serviceContext.dpToPxInt(320f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        showModalView(backdrop)
    }

    private fun openModeSettingsModal() {
        onPauseBeforeEdit()
        dismissModal()
        val rt = stateHolder.runtime.value
        val data = stateHolder.state.value
        val activeConfig = when (rt.activeMode) {
            ClickMode.SINGLE -> data.singleConfig
            ClickMode.MULTI -> data.multiConfig
            ClickMode.SCENARIO -> data.scenarioConfig
        }
        val title = when (rt.activeMode) {
            ClickMode.SINGLE -> "단일 타겟 클릭 설정"
            ClickMode.MULTI -> "다중 타겟 공통 설정"
            ClickMode.SCENARIO -> "시나리오 전체 반복 설정"
        }
        val subtitle = if (rt.activeMode == ClickMode.SCENARIO) {
            "단계별 상세 편집·이미지 업로드는 앱 내 시나리오 편집기에서 설정하세요."
        } else {
            "설정한 간격·지속시간·반복·봇 방지 옵션이 바로 적용됩니다."
        }
        val modal = TimingEditorOverlay.build(
            context = serviceContext,
            title = title,
            subtitle = subtitle,
            initialConfig = activeConfig,
            showRepeatOptions = true,
            isDark = isEffectiveDark(),
            isAmoledBlack = isEffectiveAmoled(),
            onCancel = { dismissModal() },
            onSave = { updated ->
                when (rt.activeMode) {
                    ClickMode.SINGLE -> stateHolder.updateSingleConfig(updated)
                    ClickMode.MULTI -> stateHolder.updateMultiConfig(updated, syncToTargets = true)
                    ClickMode.SCENARIO -> stateHolder.updateScenarioConfig(updated)
                }
                dismissModal()
            }
        )
        showModalView(modal)
    }

    private fun openSingleTargetModal(target: TargetPoint) {
        onPauseBeforeEdit()
        dismissModal()
        val rt = stateHolder.runtime.value
        if (rt.activeMode == ClickMode.SCENARIO) {
            val step = stateHolder.state.value.scenarioSteps.firstOrNull { it.id == target.id } ?: return
            val allStepOrders = stateHolder.state.value.scenarioSteps.map { it.order to it.title }
            val canDelete = stateHolder.state.value.scenarioSteps.size > 1
            val modal = ScenarioStepEditorOverlay.build(
                context = serviceContext,
                step = step,
                isDark = isEffectiveDark(),
                canDelete = canDelete,
                onPickOnScreen = { draftStep ->
                    stateHolder.updateScenarioStep(draftStep)
                    dismissModal()
                    AutoClickAccessibilityService.instance?.promptDetectionTargetPicker(
                        step = draftStep,
                        resumeAfterSave = false
                    )
                },
                onTestDetection = { draftStep ->
                    stateHolder.updateScenarioStep(draftStep)
                    dismissModal()
                    AutoClickAccessibilityService.instance?.testScenarioStepDetection(draftStep)
                },
                onSampleColor = { draftStep ->
                    stateHolder.updateScenarioStep(draftStep)
                    dismissModal()
                    AutoClickAccessibilityService.instance?.sampleColorForScenarioStep(draftStep)
                },
                onDelete = {
                    stateHolder.removeScenarioStepById(step.id)
                    dismissModal()
                },
                onCancel = { dismissModal() },
                onSave = { updatedStep ->
                    stateHolder.updateScenarioStep(updatedStep)
                    dismissModal()
                },
                allStepOrders = allStepOrders,
                isAmoledBlack = isEffectiveAmoled()
            )
            showModalView(modal)
            return
        }
        val isSingleMode = rt.activeMode == ClickMode.SINGLE
        val initial = if (isSingleMode) {
            stateHolder.state.value.singleConfig
        } else {
            ClickTimingConfig(
                intervalValue = target.intervalValue,
                intervalUnit = target.intervalUnit,
                durationValue = target.durationValue,
                durationUnit = target.durationUnit,
                antiBotRandomEnabled = target.antiBotRandomEnabled,
                randomRadiusDp = target.randomRadiusDp
            )
        }
        val canDelete = !isSingleMode && stateHolder.state.value.multiTargets.size > 1
        val modal = TimingEditorOverlay.build(
            context = serviceContext,
            title = if (isSingleMode) "타겟 지점 설정" else "타겟 #${target.order} 개별 설정",
            subtitle = "이 지점의 클릭 간격, 지속시간 및 봇 방지 랜덤 반경을 설정합니다.",
            initialConfig = initial,
            showRepeatOptions = isSingleMode,
            isDark = isEffectiveDark(),
            isAmoledBlack = isEffectiveAmoled(),
            showDeleteButton = canDelete,
            onDelete = {
                stateHolder.removeMultiTargetById(target.id)
                dismissModal()
            },
            onCancel = { dismissModal() },
            onSave = { updated ->
                if (isSingleMode) {
                    stateHolder.updateSingleConfig(updated)
                } else {
                    stateHolder.updateMultiTarget(
                        target.copy(
                            intervalValue = updated.intervalValue,
                            intervalUnit = updated.intervalUnit,
                            durationValue = updated.durationValue,
                            durationUnit = updated.durationUnit,
                            antiBotRandomEnabled = updated.antiBotRandomEnabled,
                            randomRadiusDp = updated.randomRadiusDp
                        )
                    )
                }
                dismissModal()
            }
        )
        showModalView(modal)
    }

    fun openDetectionTargetPicker(
        step: ScenarioStep,
        resumeAfterSave: Boolean,
        onSaveCropRect: (Rect, Boolean) -> Unit
    ) {
        dismissModal()
        val pickerView = DetectionPickerOverlay.build(
            context = serviceContext,
            step = step,
            isDark = isEffectiveDark(),
            resumeAfterSave = resumeAfterSave,
            onSaveCropRect = { rect, useRoi ->
                dismissModal()
                onSaveCropRect(rect, useRoi)
            },
            onCancel = { dismissModal() },
            isAmoledBlack = isEffectiveAmoled()
        )
        showModalView(pickerView)
    }

    fun showImageMatchTestOverlay(
        step: ScenarioStep,
        result: ScreenDetector.ImageMatchResult?
    ) {
        dismissModal()
        val overlay = ImageMatchTestOverlay.build(
            context = serviceContext,
            step = step,
            result = result,
            isDark = isEffectiveDark(),
            onDismiss = { dismissModal() },
            isAmoledBlack = isEffectiveAmoled()
        )
        showModalView(overlay)
    }

    fun openTouchRecorder() {
        onPauseBeforeEdit()
        dismissModal()
        val swipeThresholdPx = TouchRecorderOverlay.computeSwipeThresholdPx(serviceContext)
        val recorder = TouchRecorderOverlay.build(
            context = serviceContext,
            isDark = isEffectiveDark(),
            onFinish = { recorded ->
                dismissModal()
                val startOrder = stateHolder.state.value.scenarioSteps.size + 1
                val steps = ClickEngineCalculator.mergeRecordedTapsToSteps(
                    events = recorded,
                    startOrder = startOrder,
                    swipeThresholdPx = swipeThresholdPx,
                    density = serviceContext.resources.displayMetrics.density
                )
                stateHolder.appendRecordedScenarioSteps(steps)
            },
            onCancel = { dismissModal() },
            isAmoledBlack = isEffectiveAmoled()
        )
        showModalView(recorder)
    }

    private fun showModalView(view: View) {
        val wrapped = BackDismissFrameLayout(serviceContext) { dismissModal() }.apply {
            addView(
                view,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            windowManager.addView(wrapped, lp)
            activeModalView = wrapped
        }
    }

    /**
     * Wraps modal/editor overlay windows (which intentionally omit FLAG_NOT_FOCUSABLE)
     * so hardware/gesture Back cleanly dismisses them across API 26-36.
     */
    private class BackDismissFrameLayout(
        context: Context,
        private val onBack: () -> Unit
    ) : FrameLayout(context) {
        private var backCallback: OnBackInvokedCallback? = null

        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            requestFocus()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = OnBackInvokedCallback { onBack() }
                findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    cb
                )
                backCallback = cb
            }
        }

        override fun onDetachedFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                backCallback?.let { cb ->
                    findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb)
                }
                backCallback = null
            }
            super.onDetachedFromWindow()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    event.startTracking()
                    return true
                }
                if (event.action == KeyEvent.ACTION_UP && event.isTracking && !event.isCanceled) {
                    onBack()
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }
    }

    fun dismissModal() {
        activeModalView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        activeModalView = null
    }
}
