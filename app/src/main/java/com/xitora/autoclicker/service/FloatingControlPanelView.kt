package com.xitora.autoclicker.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.LinearLayout
import android.widget.TextView
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.util.AppLocaleHelper
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Floating vertical capsule control panel shown over apps while AutoClicker is active.
 */
@SuppressLint("ViewConstructor")
class FloatingControlPanelView(
    context: Context,
    private val onCloseClick: () -> Unit,
    private val onSettingsClick: () -> Unit,
    private val onToggleLockClick: () -> Unit,
    private val onRecordClick: () -> Unit,
    private val onAddTargetClick: () -> Unit,
    private val onRemoveTargetClick: () -> Unit,
    private val onToggleRunClick: () -> Unit,
    private val onPanelDrag: (Float, Float) -> Unit,
    private val onPresetSwitchClick: (() -> Unit)? = null,
    private val onPanelDragEnd: (() -> Unit)? = null
) : LinearLayout(context) {

    private val closeBtn: IconCanvasButton
    private val collapseBtn: IconCanvasButton
    private val presetBtn: IconCanvasButton
    private val settingsBtn: IconCanvasButton
    private val lockBtn: IconCanvasButton
    private val recordBtn: IconCanvasButton
    private val addBtn: IconCanvasButton
    private val removeBtn: IconCanvasButton
    private val playPauseBtn: PlayPauseCanvasButton
    private val elapsedLabel: TextView
    private val repeatLabel: TextView
    private val countLabel: TextView
    private var isCollapsed: Boolean = false
    private var lastMode: ClickMode = ClickMode.SINGLE

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var dragging = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val padH = context.dpToPxInt(4f)
        val padV = context.dpToPxInt(8f)
        setPadding(padH, padV, padH, padV)

        val lightPalette = OverlayPalette.of(isDark = false)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpToPx(28f)
            setColor(lightPalette.panelBg)
            setStroke(context.dpToPxInt(1f), lightPalette.panelStroke)
        }
        elevation = context.dpToPx(8f)

        val btnSize = context.dpToPxInt(48f)

        closeBtn = IconCanvasButton(context, IconKind.CLOSE).apply {
            contentDescription = "오버레이 닫기"
            layoutParams = LayoutParams(btnSize, btnSize)
            setOnClickListener { onCloseClick() }
        }
        collapseBtn = IconCanvasButton(context, IconKind.COLLAPSE).apply {
            contentDescription = "패널 접기"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener {
                isCollapsed = !isCollapsed
                isActive = isCollapsed
                contentDescription = if (isCollapsed) "패널 펼치기" else "패널 접기"
                applyCollapseVisibility()
            }
        }
        presetBtn = IconCanvasButton(context, IconKind.PRESETS).apply {
            contentDescription = AppLocaleHelper.wrapContext(context).getString(R.string.overlay_panel_preset_menu)
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            visibility = if (onPresetSwitchClick != null) VISIBLE else GONE
            setOnClickListener { onPresetSwitchClick?.invoke() }
        }
        settingsBtn = IconCanvasButton(context, IconKind.SETTINGS).apply {
            contentDescription = "설정"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener { onSettingsClick() }
        }
        lockBtn = IconCanvasButton(context, IconKind.LOCK).apply {
            contentDescription = "타겟 잠금 토글"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener { onToggleLockClick() }
        }
        recordBtn = IconCanvasButton(context, IconKind.RECORD).apply {
            contentDescription = "터치 제스처 녹화"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener { onRecordClick() }
        }
        addBtn = IconCanvasButton(context, IconKind.ADD).apply {
            contentDescription = "타겟 추가"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener { onAddTargetClick() }
        }
        removeBtn = IconCanvasButton(context, IconKind.REMOVE).apply {
            contentDescription = "타겟 삭제"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(2f)
            }
            setOnClickListener { onRemoveTargetClick() }
        }
        playPauseBtn = PlayPauseCanvasButton(context).apply {
            contentDescription = "실행"
            layoutParams = LayoutParams(btnSize, btnSize).apply {
                topMargin = context.dpToPxInt(4f)
            }
            setOnClickListener { onToggleRunClick() }
        }

        val textColor = lightPalette.panelLabel
        elapsedLabel = TextView(context).apply {
            text = "00:00"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dpToPxInt(4f)
            }
        }
        repeatLabel = TextView(context).apply {
            text = AppLocaleHelper.wrapContext(context).getString(R.string.overlay_repeat_infinite)
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dpToPxInt(1f)
            }
        }
        countLabel = TextView(context).apply {
            text = "0"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dpToPxInt(1f)
            }
        }

        addView(closeBtn)
        addView(collapseBtn)
        addView(presetBtn)
        addView(settingsBtn)
        addView(lockBtn)
        addView(recordBtn)
        addView(addBtn)
        addView(removeBtn)
        addView(playPauseBtn)
        addView(elapsedLabel)
        addView(repeatLabel)
        addView(countLabel)
    }

    private fun applyCollapseVisibility() {
        val showExtra = !isCollapsed
        val showMulti = showExtra && (lastMode == ClickMode.MULTI || lastMode == ClickMode.SCENARIO)
        closeBtn.visibility = if (showExtra) VISIBLE else GONE
        presetBtn.visibility = if (showExtra && onPresetSwitchClick != null) VISIBLE else GONE
        settingsBtn.visibility = if (showExtra) VISIBLE else GONE
        lockBtn.visibility = if (showExtra) VISIBLE else GONE
        recordBtn.visibility = if (showExtra && lastMode == ClickMode.SCENARIO) VISIBLE else GONE
        addBtn.visibility = if (showMulti) VISIBLE else GONE
        removeBtn.visibility = if (showMulti) VISIBLE else GONE
        elapsedLabel.visibility = if (showExtra) VISIBLE else GONE
        repeatLabel.visibility = if (showExtra) VISIBLE else GONE
        countLabel.visibility = if (showExtra) VISIBLE else GONE
    }

    fun updateState(
        mode: ClickMode,
        isRunning: Boolean,
        elapsedMs: Long,
        clickCount: Long,
        completedCycles: Long,
        activeConfig: ClickTimingConfig,
        isDarkSurface: Boolean,
        isLocked: Boolean = false,
        currentScenarioStepOrder: Int = 1,
        totalScenarioSteps: Int = 0,
        lastDetectScore: Int? = null,
        isAmoledBlack: Boolean = false
    ) {
        lastMode = mode
        val editBlocked = isRunning || isLocked
        applyCollapseVisibility()
        recordBtn.isEnabled = !editBlocked
        recordBtn.alpha = if (editBlocked) 0.42f else 1f
        addBtn.isEnabled = !editBlocked
        removeBtn.isEnabled = !editBlocked
        addBtn.alpha = if (editBlocked) 0.42f else 1f
        removeBtn.alpha = if (editBlocked) 0.42f else 1f
        presetBtn.isEnabled = !editBlocked
        presetBtn.alpha = if (editBlocked) 0.42f else 1f
        settingsBtn.isEnabled = !editBlocked
        settingsBtn.alpha = if (editBlocked) 0.42f else 1f
        lockBtn.isEnabled = !isRunning
        lockBtn.alpha = if (isRunning) 0.42f else 1f
        lockBtn.isActive = isLocked
        lockBtn.contentDescription = if (isLocked) "타겟 잠금 해제" else "타겟 잠금"

        playPauseBtn.isRunning = isRunning
        playPauseBtn.contentDescription = if (isRunning) "일시정지" else "실행"
        elapsedLabel.text = ClickEngineCalculator.formatElapsedMmSs(elapsedMs)
        repeatLabel.text = when {
            mode == ClickMode.SCENARIO && isRunning && totalScenarioSteps > 0 -> {
                if (lastDetectScore != null) {
                    "#${currentScenarioStepOrder}/$totalScenarioSteps · ${lastDetectScore}%"
                } else {
                    "#${currentScenarioStepOrder}/$totalScenarioSteps"
                }
            }
            activeConfig.repeatMode == RepeatMode.INFINITE -> {
                AppLocaleHelper.wrapContext(context).getString(R.string.overlay_repeat_infinite)
            }
            else -> ClickEngineCalculator.formatRepeatStatusBadge(
                config = activeConfig,
                elapsedMs = elapsedMs,
                completedCycles = completedCycles
            )
        }
        countLabel.text = clickCount.toString()

        val palette = OverlayPalette.of(isDarkSurface, isAmoledBlack)
        val bg = background as? GradientDrawable
        bg?.setColor(palette.panelBg)
        bg?.setStroke(context.dpToPxInt(1f), palette.panelStroke)
        elapsedLabel.setTextColor(palette.panelLabel)
        repeatLabel.setTextColor(palette.panelLabel)
        countLabel.setTextColor(palette.panelLabel)
        closeBtn.customTint = palette.panelIconTint
        collapseBtn.customTint = palette.panelIconTint
        presetBtn.customTint = palette.panelIconTint
        settingsBtn.customTint = palette.panelIconTint
        lockBtn.customTint = palette.panelIconTint
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX
                downRawY = ev.rawY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                    dragging = true
                    return true
                }
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                }
                if (dragging) {
                    onPanelDrag(dx, dy)
                    downRawX = event.rawX
                    downRawY = event.rawY
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDragging = dragging
                dragging = false
                if (wasDragging) {
                    onPanelDragEnd?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private enum class IconKind { CLOSE, COLLAPSE, PRESETS, SETTINGS, LOCK, RECORD, ADD, REMOVE }

    @SuppressLint("ViewConstructor")
    private class IconCanvasButton(
        context: Context,
        private val kind: IconKind
    ) : View(context) {
        var customTint: Int? = null
            set(value) {
                field = value
                invalidate()
            }
        var isActive: Boolean = false
            set(value) {
                if (field != value) {
                    field = value
                    invalidate()
                }
            }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = min(width, height) * 0.22f

            when (kind) {
                IconKind.CLOSE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(3.0f)
                    paint.color = customTint ?: OverlayPalette.BRAND_PURPLE
                    canvas.drawLine(cx - r, cy - r, cx + r, cy + r, paint)
                    canvas.drawLine(cx + r, cy - r, cx - r, cy + r, paint)
                }
                IconKind.SETTINGS -> {
                    paint.color = customTint ?: OverlayPalette.BRAND_PURPLE
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(2.3f)
                    val gearR = r * 0.78f
                    canvas.drawCircle(cx, cy, gearR * 0.48f, paint)
                    canvas.drawCircle(cx, cy, gearR, paint)
                    val toothInner = gearR * 0.85f
                    val toothOuter = gearR * 1.28f
                    for (i in 0 until 8) {
                        val angle = Math.toRadians(i * 45.0)
                        val sx = cx + toothInner * cos(angle).toFloat()
                        val sy = cy + toothInner * sin(angle).toFloat()
                        val ex = cx + toothOuter * cos(angle).toFloat()
                        val ey = cy + toothOuter * sin(angle).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, paint)
                    }
                }
                IconKind.ADD -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(3.3f)
                    paint.color = OverlayPalette.ACCENT_ADD
                    canvas.drawLine(cx - r, cy, cx + r, cy, paint)
                    canvas.drawLine(cx, cy - r, cx, cy + r, paint)
                }
                IconKind.REMOVE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(3.3f)
                    paint.color = OverlayPalette.ACCENT_REMOVE
                    canvas.drawLine(cx - r, cy, cx + r, cy, paint)
                }
                IconKind.LOCK -> {
                    val col = if (isActive) {
                        OverlayPalette.ACCENT_LOCK_ACTIVE
                    } else {
                        customTint ?: OverlayPalette.BRAND_PURPLE
                    }
                    paint.color = col
                    val bodyW = r * 1.55f
                    val bodyH = r * 1.15f
                    val bodyTop = cy - bodyH * 0.12f
                    val bodyRect = RectF(cx - bodyW / 2f, bodyTop, cx + bodyW / 2f, bodyTop + bodyH)
                    val corner = context.dpToPx(2.8f)

                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(2.3f)
                    val shackleW = bodyW * 0.56f
                    val shackleTop = bodyTop - r * 0.72f
                    val shackleRect = RectF(
                        cx - shackleW / 2f,
                        shackleTop,
                        cx + shackleW / 2f,
                        bodyTop + r * 0.45f
                    )
                    if (isActive) {
                        canvas.drawArc(shackleRect, 180f, 180f, false, paint)
                        canvas.drawLine(shackleRect.left, bodyTop, shackleRect.left, shackleRect.centerY(), paint)
                        canvas.drawLine(shackleRect.right, bodyTop, shackleRect.right, shackleRect.centerY(), paint)
                        paint.style = Paint.Style.FILL
                        canvas.drawRoundRect(bodyRect, corner, corner, paint)
                    } else {
                        canvas.drawArc(shackleRect, 180f, 145f, false, paint)
                        canvas.drawLine(shackleRect.left, bodyTop, shackleRect.left, shackleRect.centerY(), paint)
                        canvas.drawRoundRect(bodyRect, corner, corner, paint)
                    }
                }
                IconKind.RECORD -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(2.0f)
                    paint.color = OverlayPalette.ACCENT_RECORD
                    canvas.drawCircle(cx, cy, r * 0.95f, paint)
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, r * 0.52f, paint)
                }
                IconKind.COLLAPSE -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = context.dpToPx(2.3f)
                    paint.color = customTint ?: OverlayPalette.BRAND_PURPLE
                    val dx = r * 0.72f
                    val dy = r * 0.40f
                    if (isActive) {
                        canvas.drawLine(cx - dx, cy - dy * 0.4f, cx, cy + dy * 0.8f, paint)
                        canvas.drawLine(cx, cy + dy * 0.8f, cx + dx, cy - dy * 0.4f, paint)
                    } else {
                        canvas.drawLine(cx - dx, cy + dy * 0.5f, cx, cy - dy * 0.7f, paint)
                        canvas.drawLine(cx, cy - dy * 0.7f, cx + dx, cy + dy * 0.5f, paint)
                    }
                }
                IconKind.PRESETS -> {
                    paint.style = Paint.Style.FILL
                    paint.color = customTint ?: OverlayPalette.BRAND_PURPLE
                    val lineH = context.dpToPx(2.1f)
                    val halfW = r * 0.86f
                    val gapY = r * 0.68f
                    val dotR = context.dpToPx(1.3f)
                    listOf(cy - gapY, cy, cy + gapY).forEach { y ->
                        canvas.drawCircle(cx - halfW, y, dotR, paint)
                        canvas.drawRoundRect(
                            cx - halfW + context.dpToPx(4.2f),
                            y - lineH / 2f,
                            cx + halfW,
                            y + lineH / 2f,
                            lineH,
                            lineH,
                            paint
                        )
                    }
                }
            }
        }
    }

    private class PlayPauseCanvasButton(context: Context) : View(context) {
        var isRunning: Boolean = false
            set(value) {
                field = value
                invalidate()
            }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            strokeCap = Paint.Cap.ROUND
        }
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = min(width, height) * 0.27f

            if (isRunning) {
                paint.color = OverlayPalette.ACCENT_PAUSE
                val barW = r * 0.44f
                val barH = r * 1.65f
                val gap = r * 0.32f
                val corner = context.dpToPx(2.5f)
                canvas.drawRoundRect(
                    cx - gap / 2f - barW,
                    cy - barH / 2f,
                    cx - gap / 2f,
                    cy + barH / 2f,
                    corner,
                    corner,
                    paint
                )
                canvas.drawRoundRect(
                    cx + gap / 2f,
                    cy - barH / 2f,
                    cx + gap / 2f + barW,
                    cy + barH / 2f,
                    corner,
                    corner,
                    paint
                )
            } else {
                paint.color = OverlayPalette.ACCENT_PLAY
                path.reset()
                path.moveTo(cx - r * 0.65f, cy - r * 0.92f)
                path.lineTo(cx + r * 0.98f, cy)
                path.lineTo(cx - r * 0.65f, cy + r * 0.92f)
                path.close()
                paint.pathEffect = CornerPathEffect(context.dpToPx(3f))
                canvas.drawPath(path, paint)
            }
        }
    }
}
