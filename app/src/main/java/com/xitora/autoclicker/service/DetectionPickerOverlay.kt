package com.xitora.autoclicker.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.xitora.autoclicker.model.ScenarioStep
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-screen interactive crop/region picker overlay for template image detection steps.
 */
object DetectionPickerOverlay {

    fun build(
        context: Context,
        step: ScenarioStep,
        isDark: Boolean,
        resumeAfterSave: Boolean,
        onSaveCropRect: (Rect, Boolean) -> Unit,
        onCancel: () -> Unit,
        isAmoledBlack: Boolean = false
    ): View {
        val p = OverlayPalette.of(isDark, isAmoledBlack)
        val root = FrameLayout(context)
        var selectedRect: Rect? = null
        var cropImageBtn: TextView? = null

        val canvasOverlay = object : View(context) {
            private val selectedFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(65, 16, 185, 129)
            }
            private val selectedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = context.dpToPx(2.8f)
                color = p.emerald
            }
            private val dimPaint = Paint().apply {
                style = Paint.Style.FILL
                color = Color.argb(72, 0, 0, 0)
            }

            private var downX = 0f
            private var downY = 0f
            private var curX = 0f
            private var curY = 0f
            private var isDraggingBox = false
            private val slop = ViewConfiguration.get(context).scaledTouchSlop
            private val winLoc = IntArray(2)

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
                getLocationOnScreen(winLoc)
                canvas.save()
                canvas.translate(-winLoc[0].toFloat(), -winLoc[1].toFloat())
                val rCorner = context.dpToPx(6f)
                selectedRect?.let { sel ->
                    val rf = RectF(sel)
                    canvas.drawRoundRect(rf, rCorner, rCorner, selectedFill)
                    canvas.drawRoundRect(rf, rCorner, rCorner, selectedStroke)
                }
                canvas.restore()
            }

            @SuppressLint("ClickableViewAccessibility")
            override fun onTouchEvent(event: MotionEvent): Boolean {
                val rx = event.rawX
                val ry = event.rawY
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = rx
                        downY = ry
                        curX = rx
                        curY = ry
                        isDraggingBox = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        curX = rx
                        curY = ry
                        if (!isDraggingBox && (abs(curX - downX) > slop || abs(curY - downY) > slop)) {
                            isDraggingBox = true
                        }
                        if (isDraggingBox) {
                            val left = min(downX, curX).roundToInt()
                            val top = min(downY, curY).roundToInt()
                            val right = max(downX, curX).roundToInt()
                            val bottom = max(downY, curY).roundToInt()
                            val dragRect = Rect(left, top, right, bottom)
                            selectedRect = dragRect
                            cropImageBtn?.isEnabled = dragRect.width() >= 24 && dragRect.height() >= 24
                            cropImageBtn?.alpha = if (dragRect.width() >= 24 && dragRect.height() >= 24) 1f else 0.45f
                            invalidate()
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        isDraggingBox = false
                        return true
                    }
                }
                return true
            }
        }

        root.addView(
            canvasOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val bottomCard = OverlayViewHelpers.makeModalCard(
            context = context,
            palette = p,
            paddingDp = 16f,
            strokeColor = p.emerald,
            strokeWidthDp = 1.2f
        ).apply {
            elevation = context.dpToPx(10f)
        }

        bottomCard.addView(TextView(context).apply {
            text = if (resumeAfterSave) {
                "감지할 이미지 영역 선택 (#${step.order} 단계)"
            } else {
                "화면에서 감지할 이미지 영역 선택"
            }
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        bottomCard.addView(TextView(context).apply {
            text = "감지할 버튼이나 배너 위를 드래그해 사각형으로 지정하세요."
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(2f), 0, context.dpToPxInt(8f))
        })

        var useRoi = true
        val roiRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dpToPxInt(10f) }
        }
        lateinit var roiOnlyChip: TextView
        lateinit var fullScreenChip: TextView
        roiOnlyChip = OverlayViewHelpers.createPillChip(
            context, "이 영역(ROI)만 고속 탐색", true, p.cardSurface, p.textPrimary, p.emerald
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginEnd = context.dpToPxInt(6f)
            }
            setOnClickListener {
                useRoi = true
                OverlayViewHelpers.stylePillChip(context, roiOnlyChip, true, p.cardSurface, p.textPrimary, p.emerald)
                OverlayViewHelpers.stylePillChip(context, fullScreenChip, false, p.cardSurface, p.textPrimary, p.emerald)
            }
        }
        fullScreenChip = OverlayViewHelpers.createPillChip(
            context, "전체 화면 탐색", false, p.cardSurface, p.textPrimary, p.emerald
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f)
            setOnClickListener {
                useRoi = false
                OverlayViewHelpers.stylePillChip(context, roiOnlyChip, false, p.cardSurface, p.textPrimary, p.emerald)
                OverlayViewHelpers.stylePillChip(context, fullScreenChip, true, p.cardSurface, p.textPrimary, p.emerald)
            }
        }
        roiRow.addView(roiOnlyChip)
        roiRow.addView(fullScreenChip)
        bottomCard.addView(roiRow)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val cancelBtn = OverlayViewHelpers.createActionButton(context, "취소", p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 0.8f).apply {
                marginEnd = context.dpToPxInt(6f)
            }
            setOnClickListener { onCancel() }
        }
        val saveImgBtn = OverlayViewHelpers.createActionButton(
            context = context,
            label = if (resumeAfterSave) "선택 영역 저장 후 실행" else "감지 이미지 저장",
            bgColor = p.primaryBlue,
            textColor = Color.WHITE
        ).apply {
            isEnabled = false
            alpha = 0.45f
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1.4f)
            setOnClickListener {
                val rect = selectedRect
                if (rect != null && rect.width() >= 16 && rect.height() >= 16) {
                    onSaveCropRect(rect, useRoi)
                }
            }
        }
        cropImageBtn = saveImgBtn
        btnRow.addView(cancelBtn)
        btnRow.addView(saveImgBtn)
        bottomCard.addView(btnRow)

        root.addView(
            bottomCard,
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
