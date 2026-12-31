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
        val ACCENT_ADD = Color.parseColor("#6B4AEF")
        val ACCENT_REMOVE = Color.parseColor("#C8231C")
        val ACCENT_LOCK_ACTIVE = Color.parseColor("#B04E00")
        val ACCENT_RECORD = Color.parseColor("#CC2B22")
        val ACCENT_PLAY = Color.parseColor("#127A3B")
        val ACCENT_PAUSE = Color.parseColor("#B04E00")
        val MODAL_BACKDROP = Color.argb(145, 0, 0, 0)
        val DANGER_SOFT_BG = Color.argb(36, 200, 35, 28)

        fun of(isDark: Boolean, isAmoledBlack: Boolean = false): OverlayPalette {
            return if (isDark) {
                OverlayPalette(
                    bgColor = Color.parseColor(if (isAmoledBlack) "#FF000000" else "#FF161425"),
                    cardSurface = Color.parseColor(if (isAmoledBlack) "#FF161424" else "#FF221E36"),
                    textPrimary = Color.parseColor("#EBFFFFFF"),
                    textSecondary = Color.parseColor("#94FFFFFF"),
                    primaryBlue = Color.parseColor(if (isAmoledBlack) "#6F4EF5" else "#6B4AEF"),
                    dangerRed = Color.parseColor("#FF6C61"),
                    emerald = Color.parseColor("#4ADE80"),
                    warning = Color.parseColor("#FFB74D"),
                    modalStroke = Color.parseColor(if (isAmoledBlack) "#29FFFFFF" else "#33FFFFFF"),
                    swatchStroke = Color.parseColor("#44FFFFFF"),
                    panelBg = Color.parseColor(if (isAmoledBlack) "#F5000000" else "#F0161425"),
                    panelStroke = Color.parseColor(if (isAmoledBlack) "#29FFFFFF" else "#33FFFFFF"),
                    panelLabel = Color.parseColor("#EBFFFFFF"),
                    panelIconTint = Color.parseColor("#94FFFFFF")
                )
            } else {
                OverlayPalette(
                    bgColor = Color.parseColor("#FFFFFFFF"),
                    cardSurface = Color.parseColor("#FFEEECF7"),
                    textPrimary = Color.parseColor("#E6000000"),
                    textSecondary = Color.parseColor("#9E000000"),
                    primaryBlue = BRAND_PURPLE,
                    dangerRed = Color.parseColor("#C8231C"),
                    emerald = Color.parseColor("#127337"),
                    warning = Color.parseColor("#9A4400"),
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
