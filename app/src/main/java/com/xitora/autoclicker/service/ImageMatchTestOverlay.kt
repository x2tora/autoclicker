package com.xitora.autoclicker.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.xitora.autoclicker.model.ScenarioStep

/**
 * Full-screen overlay highlighting the detected template match box with a cancellable auto-dismiss runnable.
 */
object ImageMatchTestOverlay {

    fun build(
        context: Context,
        step: ScenarioStep,
        result: ScreenDetector.ImageMatchResult?,
        isDark: Boolean,
        onDismiss: () -> Unit,
        isAmoledBlack: Boolean = false
    ): View {
        val p = OverlayPalette.of(isDark, isAmoledBlack)
        val matched = result?.matched == true
        val accent = if (matched) p.emerald else p.warning

        val root = FrameLayout(context)
        var dismissed = false
        lateinit var dismissRunnable: Runnable
        val dismissOnce = {
            if (!dismissed) {
                dismissed = true
                root.removeCallbacks(dismissRunnable)
                onDismiss()
            }
        }
        dismissRunnable = Runnable { dismissOnce() }
        root.setOnClickListener { dismissOnce() }

        val boxView = object : View(context) {
            private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(56, Color.red(accent), Color.green(accent), Color.blue(accent))
            }
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = context.dpToPx(3f)
                color = accent
            }
            private val winLoc = IntArray(2)

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val rect = result?.matchedRect ?: return
                getLocationOnScreen(winLoc)
                canvas.save()
                canvas.translate(-winLoc[0].toFloat(), -winLoc[1].toFloat())
                val rCorner = context.dpToPx(8f)
                val rf = RectF(rect)
                canvas.drawRoundRect(rf, rCorner, rCorner, fillPaint)
                canvas.drawRoundRect(rf, rCorner, rCorner, strokePaint)
                canvas.restore()
            }
        }
        root.addView(
            boxView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val card = OverlayViewHelpers.makeModalCard(
            context = context,
            palette = p,
            paddingDp = 16f,
            strokeColor = accent,
            strokeWidthDp = 1.5f
        ).apply {
            elevation = context.dpToPx(10f)
            setOnClickListener { dismissOnce() }
        }
        card.addView(TextView(context).apply {
            text = when {
                result == null -> "화면 캡처 실패 (잠시 후 다시 시도하세요)"
                matched -> "이미지 감지 성공 (${result.bestScore}% ≥ 기준 ${step.imageSimilarityPercent}%)"
                else -> "기준 미달 (${result.bestScore}% < 기준 ${step.imageSimilarityPercent}%)"
            }
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        card.addView(TextView(context).apply {
            text = "화면을 탭하면 닫힙니다"
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(4f), 0, 0)
        })
        root.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                val m = context.dpToPxInt(16f)
                setMargins(m, m, m, context.dpToPxInt(36f))
            }
        )
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) {
                dismissed = true
                root.removeCallbacks(dismissRunnable)
            }
        })
        root.postDelayed(dismissRunnable, 2800L)
        return root
    }
}
