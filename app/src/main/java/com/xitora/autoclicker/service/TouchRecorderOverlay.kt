package com.xitora.autoclicker.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.xitora.autoclicker.model.RecordedTouchEvent
import kotlin.math.hypot
import kotlin.math.max

/**
 * Full-screen overlay for recording user taps, long-presses, and swipes into scenario steps.
 * Renders live drag/swipe trail paths and classifies tap vs swipe using real display DPI.
 */
object TouchRecorderOverlay {

    fun computeSwipeThresholdPx(context: Context): Float {
        val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        return max(slop, context.dpToPx(16f))
    }

    fun build(
        context: Context,
        isDark: Boolean,
        onFinish: (List<RecordedTouchEvent>) -> Unit,
        onCancel: () -> Unit,
        isAmoledBlack: Boolean = false
    ): View {
        val p = OverlayPalette.of(isDark, isAmoledBlack)
        val swipeThresholdPx = computeSwipeThresholdPx(context)
        val recorded = mutableListOf<RecordedTouchEvent>()
        val recordedPaths = mutableListOf<Path?>()
        var activePath: Path? = null
        var lastEventEndMs = System.currentTimeMillis()
        lateinit var countLabelView: TextView

        val root = FrameLayout(context)
        val recordCanvas = object : View(context) {
            private val dimPaint = Paint().apply {
                style = Paint.Style.FILL
                color = Color.argb(64, 0, 0, 0)
            }
            private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(200, 224, 82, 99)
            }
            private val endDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = p.primaryBlue
            }
            private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = context.dpToPx(3.5f)
                color = Color.argb(220, 96, 56, 255)
            }
            private val liveTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = context.dpToPx(4.5f)
                color = p.emerald
            }
            private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = context.dpToPx(12f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            private val winLoc = IntArray(2)
            private var downX = 0f
            private var downY = 0f
            private var downMs = 0L

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                getLocationOnScreen(winLoc)
                canvas.save()
                canvas.translate(-winLoc[0].toFloat(), -winLoc[1].toFloat())
                val r = context.dpToPx(14f)
                val endR = context.dpToPx(6f)
                recorded.forEachIndexed { idx, ev ->
                    val dist = hypot((ev.endX - ev.startX).toDouble(), (ev.endY - ev.startY).toDouble())
                    if (dist >= swipeThresholdPx) {
                        val savedPath = recordedPaths.getOrNull(idx)
                        if (savedPath != null) {
                            canvas.drawPath(savedPath, trailPaint)
                        } else {
                            canvas.drawLine(ev.startX, ev.startY, ev.endX, ev.endY, trailPaint)
                        }
                        canvas.drawCircle(ev.endX, ev.endY, endR, endDotPaint)
                    }
                    canvas.drawCircle(ev.startX, ev.startY, r, dotPaint)
                    val fm = textPaint.fontMetrics
                    canvas.drawText(
                        (idx + 1).toString(),
                        ev.startX,
                        ev.startY - (fm.ascent + fm.descent) / 2f,
                        textPaint
                    )
                }
                activePath?.let { path ->
                    canvas.drawPath(path, liveTrailPaint)
                    canvas.drawCircle(downX, downY, r * 0.72f, dotPaint)
                }
                canvas.restore()
            }

            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        downMs = System.currentTimeMillis()
                        activePath = Path().apply { moveTo(downX, downY) }
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        activePath?.lineTo(event.rawX, event.rawY)
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        activePath = null
                        invalidate()
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        val upMs = System.currentTimeMillis()
                        val endX = event.rawX
                        val endY = event.rawY
                        val dist = hypot((endX - downX).toDouble(), (endY - downY).toDouble())
                        val finishedPath = if (dist >= swipeThresholdPx) {
                            activePath?.apply { lineTo(endX, endY) }
                        } else {
                            null
                        }
                        activePath = null
                        val duration = (upMs - downMs).coerceAtLeast(30L)
                        val delaySinceLast = if (recorded.isEmpty()) 450L else (downMs - lastEventEndMs).coerceIn(100L, 10_000L)
                        if (recorded.isNotEmpty()) {
                            val prev = recorded.last()
                            recorded[recorded.lastIndex] = prev.copy(delayAfterMs = delaySinceLast)
                        }
                        recorded.add(
                            RecordedTouchEvent(
                                startX = downX,
                                startY = downY,
                                endX = endX,
                                endY = endY,
                                durationMs = duration,
                                delayAfterMs = 450L
                            )
                        )
                        recordedPaths.add(finishedPath)
                        lastEventEndMs = upMs
                        countLabelView.text = "기록된 제스처: ${recorded.size}개 (터치 또는 드래그)"
                        invalidate()
                        return true
                    }
                }
                return true
            }
        }
        root.addView(
            recordCanvas,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val bar = OverlayViewHelpers.makeModalCard(
            context = context,
            palette = p,
            paddingDp = 14f,
            strokeColor = p.dangerRed,
            strokeWidthDp = 1.2f
        ).apply {
            elevation = context.dpToPx(10f)
        }
        countLabelView = TextView(context).apply {
            text = "기록된 제스처: 0개 (터치 또는 드래그)"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        bar.addView(countLabelView)
        bar.addView(TextView(context).apply {
            text = "순서대로 탭·롱프레스·스크롤을 입력한 뒤 [추가]를 누르세요."
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(2f), 0, context.dpToPxInt(10f))
        })

        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(OverlayViewHelpers.createActionButton(context, "취소", p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 0.8f).apply { marginEnd = context.dpToPxInt(6f) }
            setOnClickListener { onCancel() }
        })
        row.addView(OverlayViewHelpers.createActionButton(context, "되돌리기", p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 0.9f).apply { marginEnd = context.dpToPxInt(6f) }
            setOnClickListener {
                if (recorded.isNotEmpty()) {
                    recorded.removeAt(recorded.lastIndex)
                    if (recordedPaths.isNotEmpty()) {
                        recordedPaths.removeAt(recordedPaths.lastIndex)
                    }
                    countLabelView.text = "기록된 제스처: ${recorded.size}개 (터치 또는 드래그)"
                    recordCanvas.invalidate()
                }
            }
        })
        row.addView(OverlayViewHelpers.createActionButton(context, "시나리오 추가", p.primaryBlue, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1.3f)
            setOnClickListener { onFinish(recorded.toList()) }
        })
        bar.addView(row)
        root.addView(
            bar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                val m = context.dpToPxInt(14f)
                setMargins(m, m, m, context.dpToPxInt(28f))
            }
        )
        return root
    }
}
