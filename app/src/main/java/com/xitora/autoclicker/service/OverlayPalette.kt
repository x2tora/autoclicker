package com.xitora.autoclicker.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.TimeUnitOption
import kotlin.math.roundToInt

internal fun Context.dpToPx(dp: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)

internal fun Context.dpToPxInt(dp: Float): Int = dpToPx(dp).roundToInt()

/**
 * Shared dark/light/AMOLED color palette and reusable View styling helpers
 * for WindowManager overlays.
 */
data class OverlayPalette(
    val bgColor: Int,
    val cardSurface: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val primaryBlue: Int,
    val dangerRed: Int,
    val emerald: Int,
    val warning: Int,
    val modalStroke: Int,
    val swatchStroke: Int,
    val panelBg: Int,
    val panelStroke: Int,
    val panelLabel: Int,
    val panelIconTint: Int?
) {
    companion object {
        val BRAND_PURPLE = Color.parseColor("#6038FF")
        val RETICLE_RING = Color.parseColor("#2B2D30")
        val RETICLE_TEXT = Color.parseColor("#D94B64")
        val SCROLL_ARROW = Color.parseColor("#0284C7")
        val ACCENT_ADD = Color.parseColor("#7A5AF8")
        val ACCENT_REMOVE = Color.parseColor("#D94B64")
        val ACCENT_LOCK_ACTIVE = Color.parseColor("#F59E0B")
        val ACCENT_RECORD = Color.parseColor("#E05263")
        val ACCENT_PLAY = Color.parseColor("#3DA34D")
        val ACCENT_PAUSE = Color.parseColor("#E67E22")
        val MODAL_BACKDROP = Color.argb(145, 0, 0, 0)
        val DANGER_SOFT_BG = Color.argb(36, 224, 82, 99)

        fun of(isDark: Boolean, isAmoledBlack: Boolean = false): OverlayPalette {
            return if (isDark) {
                OverlayPalette(
                    bgColor = Color.parseColor(if (isAmoledBlack) "#FF000000" else "#FF232323"),
                    cardSurface = Color.parseColor(if (isAmoledBlack) "#FF141418" else "#FF303030"),
                    textPrimary = Color.parseColor("#E6FFFFFF"),
                    textSecondary = Color.parseColor("#8AFFFFFF"),
                    primaryBlue = Color.parseColor(if (isAmoledBlack) "#7F61FF" else "#7A5AF8"),
                    dangerRed = Color.parseColor("#FF6C61"),
                    emerald = Color.parseColor("#32D74B"),
                    warning = Color.parseColor("#FF9F0A"),
                    modalStroke = Color.parseColor(if (isAmoledBlack) "#29FFFFFF" else "#33FFFFFF"),
                    swatchStroke = Color.parseColor("#44FFFFFF"),
                    panelBg = Color.parseColor(if (isAmoledBlack) "#F5000000" else "#F01B1B1B"),
                    panelStroke = Color.parseColor(if (isAmoledBlack) "#29FFFFFF" else "#33FFFFFF"),
                    panelLabel = Color.parseColor("#E6FFFFFF"),
                    panelIconTint = Color.parseColor("#8AFFFFFF")
                )
            } else {
                OverlayPalette(
                    bgColor = Color.parseColor("#FFFFFFFF"),
                    cardSurface = Color.parseColor("#FFE8E8EC"),
                    textPrimary = Color.parseColor("#E6000000"),
                    textSecondary = Color.parseColor("#8A000000"),
                    primaryBlue = BRAND_PURPLE,
                    dangerRed = Color.parseColor("#DB382C"),
                    emerald = Color.parseColor("#28A745"),
                    warning = Color.parseColor("#E68A00"),
                    modalStroke = Color.parseColor("#1F000000"),
                    swatchStroke = Color.parseColor("#28000000"),
                    panelBg = Color.parseColor("#F4FFFFFF"),
                    panelStroke = Color.parseColor("#1F000000"),
                    panelLabel = BRAND_PURPLE,
                    panelIconTint = null
                )
            }
        }
    }
}

internal object OverlayViewHelpers {

    fun makeModalBackdrop(context: Context, onCancel: () -> Unit): FrameLayout {
        return FrameLayout(context).apply {
            setBackgroundColor(OverlayPalette.MODAL_BACKDROP)
            setOnClickListener { onCancel() }
        }
    }

    fun makeModalCard(
        context: Context,
        palette: OverlayPalette,
        paddingDp: Float = 18f,
        strokeColor: Int = palette.modalStroke,
        strokeWidthDp: Float = 1f
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val p = context.dpToPxInt(paddingDp)
            setPadding(p, p, p, p)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpToPx(28f)
                setColor(palette.bgColor)
                setStroke(context.dpToPxInt(strokeWidthDp), strokeColor)
            }
            setOnClickListener { /* consume */ }
        }
    }

    fun makeSectionLabel(context: Context, label: String, textColor: Int): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(0, context.dpToPxInt(6f), 0, context.dpToPxInt(5f))
        }
    }

    fun createNumericEditText(
        context: Context,
        initialText: String,
        bgCol: Int,
        textColor: Int
    ): EditText {
        return EditText(context).apply {
            setText(initialText)
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER_VERTICAL
            setSingleLine(true)
            val padH = context.dpToPxInt(12f)
            val padV = context.dpToPxInt(8f)
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpToPx(12f)
                setColor(bgCol)
            }
        }
    }

    fun buildValueWithUnitSelector(
        context: Context,
        editText: EditText,
        initialUnit: TimeUnitOption,
        chipBg: Int,
        textColor: Int,
        activeColor: Int,
        onUnitSelected: (TimeUnitOption) -> Unit
    ): LinearLayout {
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dpToPxInt(8f) }
        }
        wrapper.addView(editText.apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f)
        })

        var currentUnit = initialUnit
        val unitChip = createPillChip(
            context,
            "${ClickEngineCalculator.timeUnitDisplayLabel(currentUnit)} ▾",
            true,
            chipBg,
            textColor,
            activeColor
        ).apply {
            contentDescription = "시간 단위 변경: ${ClickEngineCalculator.timeUnitDisplayLabel(currentUnit)}"
            layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(64f), context.dpToPxInt(48f)).apply {
                marginStart = context.dpToPxInt(8f)
            }
            setOnClickListener {
                currentUnit = ClickEngineCalculator.nextTimeUnit(currentUnit)
                val label = ClickEngineCalculator.timeUnitDisplayLabel(currentUnit)
                text = "$label ▾"
                contentDescription = "시간 단위 변경: $label"
                onUnitSelected(currentUnit)
            }
        }
        wrapper.addView(unitChip)
        return wrapper
    }

    fun createPillChip(
        context: Context,
        label: String,
        selected: Boolean,
        inactiveBg: Int,
        inactiveText: Int,
        activeBg: Int
    ): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            stylePillChip(context, this, selected, inactiveBg, inactiveText, activeBg)
        }
    }

    fun stylePillChip(
        context: Context,
        view: TextView,
        selected: Boolean,
        inactiveBg: Int,
        inactiveText: Int,
        activeBg: Int
    ) {
        view.setTextColor(if (selected) Color.WHITE else inactiveText)
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpToPx(10f)
            setColor(if (selected) activeBg else inactiveBg)
        }
    }

    fun createActionButton(context: Context, label: String, bgColor: Int, textColor: Int): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            minHeight = context.dpToPxInt(48f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpToPx(14f)
                setColor(bgColor)
            }
        }
    }
}
