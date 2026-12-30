package com.xitora.autoclicker.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TargetPoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Custom View matching the target crosshair reticle:
 * - Dark charcoal circular ring with 4 inward/outward crosshair ticks at 12, 3, 6, 9 o'clock
 * - Semi-transparent light fill so underlying UI elements stay clearly readable
 * - Coral-red centered target index number ('1', '2', ...)
 * - Optional dashed anti-bot random radius boundary around the center
 */
@SuppressLint("ViewConstructor")
class TargetReticleView(
    context: Context,
    var target: TargetPoint,
    var reticleSizeDp: Int,
    var opacityPercent: Int,
    var showAntiBotZoneGuide: Boolean,
    var customBadgeText: String? = null,
    var scrollDirection: ScrollDirection? = null,
    private val onMoved: (TargetPoint, Float, Float) -> Unit,
    private val onMoveFinished: (TargetPoint) -> Unit = {},
    private val onTap: (TargetPoint) -> Unit
) : View(context) {

    var isLockedForClicking: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = OverlayPalette.RETICLE_RING
    }

    private val innerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(66, 255, 255, 255)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = OverlayPalette.RETICLE_TEXT
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val antiBotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(28, 58, 155, 220)
    }

    private val antiBotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dpToPx(1.8f)
        color = Color.argb(185, 58, 155, 220)
        pathEffect = DashPathEffect(floatArrayOf(context.dpToPx(5f), context.dpToPx(4f)), 0f)
    }

    private val scrollArrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = context.dpToPx(2.8f)
        color = OverlayPalette.SCROLL_ARROW
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var isDragging = false

    init {
        contentDescription = "타겟 ${customBadgeText ?: target.order}"
    }

    fun requiredWindowSizePx(): Int {
        val reticlePx = context.dpToPx(reticleSizeDp.toFloat())
        val tickOverflow = context.dpToPx(if (scrollDirection != null) 22f else 12f)
        val baseSize = reticlePx + tickOverflow
        val antiBotSize = if (target.antiBotRandomEnabled && showAntiBotZoneGuide) {
            context.dpToPx(target.randomRadiusDp.toFloat()) * 2f + context.dpToPx(10f)
        } else {
            0f
        }
        return max(baseSize, antiBotSize).roundToInt().coerceAtLeast(context.dpToPxInt(56f))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val sz = requiredWindowSizePx()
        setMeasuredDimension(sz, sz)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val alphaFactor = (opacityPercent.coerceIn(25, 100) / 100f)

        if (target.antiBotRandomEnabled && showAntiBotZoneGuide) {
            val zoneRadius = context.dpToPx(target.randomRadiusDp.toFloat()).coerceAtLeast(context.dpToPx(8f))
            antiBotFillPaint.alpha = (30 * alphaFactor).roundToInt()
            antiBotStrokePaint.alpha = (190 * alphaFactor).roundToInt()
            canvas.drawCircle(cx, cy, zoneRadius, antiBotFillPaint)
            canvas.drawCircle(cx, cy, zoneRadius, antiBotStrokePaint)
        }

        val ringRadius = context.dpToPx(reticleSizeDp.toFloat()) * 0.40f
        val strokeW = context.dpToPx(3.0f)
        ringPaint.strokeWidth = strokeW
        ringPaint.alpha = (242 * alphaFactor).roundToInt()
        innerFillPaint.alpha = (78 * alphaFactor).roundToInt()
        textPaint.alpha = (255 * alphaFactor).roundToInt()

        canvas.drawCircle(cx, cy, ringRadius - strokeW * 0.3f, innerFillPaint)
        canvas.drawCircle(cx, cy, ringRadius, ringPaint)

        val outerTick = context.dpToPx(4.8f)
        val innerTick = context.dpToPx(4.2f)
        canvas.drawLine(cx, cy - ringRadius - outerTick, cx, cy - ringRadius + innerTick, ringPaint)
        canvas.drawLine(cx, cy + ringRadius - innerTick, cx, cy + ringRadius + outerTick, ringPaint)
        canvas.drawLine(cx - ringRadius - outerTick, cy, cx - ringRadius + innerTick, cy, ringPaint)
        canvas.drawLine(cx + ringRadius - innerTick, cy, cx + ringRadius + outerTick, cy, ringPaint)

        val badgeLabel = customBadgeText ?: target.order.toString()
        val fontFactor = when {
            badgeLabel.length >= 3 -> 0.25f
            badgeLabel.length == 2 -> 0.30f
            else -> 0.38f
        }
        textPaint.textSize = context.dpToPx(reticleSizeDp * fontFactor)
        val fm = textPaint.fontMetrics
        val textY = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(badgeLabel, cx, textY, textPaint)

        scrollDirection?.let { dir ->
            scrollArrowPaint.alpha = (230 * alphaFactor).roundToInt()
            val head = context.dpToPx(5f)
            val edge = ringRadius + context.dpToPx(4f)
            val tip = ringRadius + context.dpToPx(12f)
            when (dir) {
                ScrollDirection.DOWN -> {
                    canvas.drawLine(cx, cy + edge, cx, cy + tip, scrollArrowPaint)
                    canvas.drawLine(cx - head, cy + tip - head, cx, cy + tip, scrollArrowPaint)
                    canvas.drawLine(cx + head, cy + tip - head, cx, cy + tip, scrollArrowPaint)
                }
                ScrollDirection.UP -> {
                    canvas.drawLine(cx, cy - edge, cx, cy - tip, scrollArrowPaint)
                    canvas.drawLine(cx - head, cy - tip + head, cx, cy - tip, scrollArrowPaint)
                    canvas.drawLine(cx + head, cy - tip + head, cx, cy - tip, scrollArrowPaint)
                }
                ScrollDirection.LEFT -> {
                    canvas.drawLine(cx - edge, cy, cx - tip, cy, scrollArrowPaint)
                    canvas.drawLine(cx - tip + head, cy - head, cx - tip, cy, scrollArrowPaint)
                    canvas.drawLine(cx - tip + head, cy + head, cx - tip, cy, scrollArrowPaint)
                }
                ScrollDirection.RIGHT -> {
                    canvas.drawLine(cx + edge, cy, cx + tip, cy, scrollArrowPaint)
                    canvas.drawLine(cx + tip - head, cy - head, cx + tip, cy, scrollArrowPaint)
                    canvas.drawLine(cx + tip - head, cy + head, cx + tip, cy, scrollArrowPaint)
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isLockedForClicking) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    isDragging = true
                }
                if (isDragging) {
                    onMoved(target, dx, dy)
                    downRawX = event.rawX
                    downRawY = event.rawY
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    onTap(target)
                } else {
                    onMoveFinished(target)
                }
                isDragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    onMoveFinished(target)
                }
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
