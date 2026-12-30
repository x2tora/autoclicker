package com.xitora.autoclicker.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.RepeatMode

/**
 * Native modal card for editing click timing, repeat rules, interactive time units,
 * and anti-bot random touch radius inside WindowManager.
 */
object TimingEditorOverlay {

    fun build(
        context: Context,
        title: String,
        subtitle: String,
        initialConfig: ClickTimingConfig,
        showRepeatOptions: Boolean,
        isDark: Boolean,
        showDeleteButton: Boolean = false,
        onDelete: (() -> Unit)? = null,
        onCancel: () -> Unit,
        onSave: (ClickTimingConfig) -> Unit,
        isAmoledBlack: Boolean = false
    ): View {
        val p = OverlayPalette.of(isDark, isAmoledBlack)
        val backdrop = OverlayViewHelpers.makeModalBackdrop(context, onCancel)

        val scroll = ScrollView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                context.dpToPxInt(332f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            setOnClickListener { /* consume */ }
        }

        val card = OverlayViewHelpers.makeModalCard(context, p)

        card.addView(TextView(context).apply {
            text = title
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        card.addView(TextView(context).apply {
            text = subtitle
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(2f), 0, context.dpToPxInt(12f))
        })

        var selectedIntervalUnit = initialConfig.intervalUnit
        val intervalInput = OverlayViewHelpers.createNumericEditText(
            context,
            initialConfig.intervalValue.coerceAtLeast(1L).toString(),
            p.cardSurface,
            p.textPrimary
        )
        card.addView(OverlayViewHelpers.makeSectionLabel(context, "클릭 간격", p.textPrimary))
        card.addView(
            OverlayViewHelpers.buildValueWithUnitSelector(
                context, intervalInput, selectedIntervalUnit, p.cardSurface, p.textPrimary, p.primaryBlue
            ) { selectedIntervalUnit = it }
        )

        var selectedDurationUnit = initialConfig.durationUnit
        val durationInput = OverlayViewHelpers.createNumericEditText(
            context,
            initialConfig.durationValue.coerceAtLeast(1L).toString(),
            p.cardSurface,
            p.textPrimary
        )
        card.addView(OverlayViewHelpers.makeSectionLabel(context, "클릭 지속시간", p.textPrimary))
        card.addView(
            OverlayViewHelpers.buildValueWithUnitSelector(
                context, durationInput, selectedDurationUnit, p.cardSurface, p.textPrimary, p.primaryBlue
            ) { selectedDurationUnit = it }
        )

        var selectedRepeatMode = initialConfig.repeatMode
        var selectedRepeatDurationUnit = initialConfig.repeatDurationUnit
        val repeatCountInput = OverlayViewHelpers.createNumericEditText(
            context,
            initialConfig.repeatCount.toString(),
            p.cardSurface,
            p.textPrimary
        )
        val repeatDurationInput = OverlayViewHelpers.createNumericEditText(
            context,
            initialConfig.repeatDurationValue.coerceAtLeast(1L).toString(),
            p.cardSurface,
            p.textPrimary
        )

        if (showRepeatOptions) {
            card.addView(OverlayViewHelpers.makeSectionLabel(context, "반복 조건", p.textPrimary))
            val repeatModeContainer = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dpToPxInt(8f) }
            }
            val repeatValueHolder = FrameLayout(context)

            fun refreshRepeatDetail() {
                repeatValueHolder.removeAllViews()
                when (selectedRepeatMode) {
                    RepeatMode.INFINITE -> {
                        repeatValueHolder.addView(TextView(context).apply {
                            text = "정지 버튼을 누를 때까지 계속 클릭합니다."
                            setTextColor(p.textSecondary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            setPadding(context.dpToPxInt(4f), 0, 0, context.dpToPxInt(8f))
                        })
                    }
                    RepeatMode.COUNT -> {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            addView(repeatCountInput.apply {
                                layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f)
                            })
                            addView(TextView(context).apply {
                                text = "회 반복 후 자동 정지"
                                setTextColor(p.textSecondary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                                setPadding(context.dpToPxInt(8f), 0, 0, 0)
                            })
                        }
                        repeatValueHolder.addView(row)
                    }
                    RepeatMode.DURATION -> {
                        repeatValueHolder.addView(
                            OverlayViewHelpers.buildValueWithUnitSelector(
                                context,
                                repeatDurationInput,
                                selectedRepeatDurationUnit,
                                p.cardSurface,
                                p.textPrimary,
                                p.primaryBlue
                            ) { selectedRepeatDurationUnit = it }
                        )
                    }
                }
            }

            val repeatChoices = listOf(
                RepeatMode.INFINITE to "무한",
                RepeatMode.DURATION to "시간",
                RepeatMode.COUNT to "횟수"
            )
            val chipViews = mutableListOf<Pair<RepeatMode, TextView>>()
            repeatChoices.forEachIndexed { idx, (mode, label) ->
                val tv = OverlayViewHelpers.createPillChip(
                    context, label, mode == selectedRepeatMode, p.cardSurface, p.textPrimary, p.primaryBlue
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                        if (idx > 0) marginStart = context.dpToPxInt(6f)
                    }
                    setOnClickListener {
                        selectedRepeatMode = mode
                        chipViews.forEach { (m, view) ->
                            OverlayViewHelpers.stylePillChip(
                                context, view, m == selectedRepeatMode, p.cardSurface, p.textPrimary, p.primaryBlue
                            )
                        }
                        refreshRepeatDetail()
                    }
                }
                chipViews.add(mode to tv)
                repeatModeContainer.addView(tv)
            }
            card.addView(repeatModeContainer)
            card.addView(repeatValueHolder)
            refreshRepeatDetail()
        }

        var antiBotEnabled = initialConfig.antiBotRandomEnabled
        var randomRadius = initialConfig.randomRadiusDp.coerceIn(8, 80)

        card.addView(OverlayViewHelpers.makeSectionLabel(context, "봇 방지 랜덤 터치", p.textPrimary))
        val antiBotCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = context.dpToPxInt(12f)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpToPx(14f)
                setColor(p.cardSurface)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dpToPxInt(14f) }
        }

        val switchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val switchLabel = TextView(context).apply {
            text = "선택 영역 내 랜덤 좌표 클릭"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val radiusLabel = TextView(context).apply {
            text = "랜덤 영역 반경: ${randomRadius}dp"
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(8f), 0, context.dpToPxInt(4f))
            visibility = if (antiBotEnabled) View.VISIBLE else View.GONE
        }
        val radiusSeek = SeekBar(context).apply {
            max = 72 // 8..80
            progress = (randomRadius - 8).coerceIn(0, 72)
            visibility = if (antiBotEnabled) View.VISIBLE else View.GONE
            contentDescription = "랜덤 영역 반경"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, prog: Int, fromUser: Boolean) {
                    randomRadius = prog + 8
                    radiusLabel.text = "랜덤 영역 반경: ${randomRadius}dp"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }

        val toggleBtn = OverlayViewHelpers.createPillChip(
            context,
            if (antiBotEnabled) "켜짐" else "꺼짐",
            antiBotEnabled,
            p.bgColor,
            p.textPrimary,
            p.primaryBlue
        ).apply {
            layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(64f), context.dpToPxInt(48f))
            setOnClickListener {
                antiBotEnabled = !antiBotEnabled
                text = if (antiBotEnabled) "켜짐" else "꺼짐"
                OverlayViewHelpers.stylePillChip(context, this, antiBotEnabled, p.bgColor, p.textPrimary, p.primaryBlue)
                radiusLabel.visibility = if (antiBotEnabled) View.VISIBLE else View.GONE
                radiusSeek.visibility = if (antiBotEnabled) View.VISIBLE else View.GONE
            }
        }
        switchRow.addView(switchLabel)
        switchRow.addView(toggleBtn)
        antiBotCard.addView(switchRow)
        antiBotCard.addView(radiusLabel)
        antiBotCard.addView(radiusSeek)
        card.addView(antiBotCard)

        if (showDeleteButton && onDelete != null) {
            card.addView(OverlayViewHelpers.createActionButton(context, "이 타겟 지점 삭제", p.dangerRed, Color.WHITE).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.dpToPxInt(48f)
                ).apply { bottomMargin = context.dpToPxInt(8f) }
                setOnClickListener { onDelete() }
            })
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        btnRow.addView(OverlayViewHelpers.createActionButton(context, "취소", p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f)
            setOnClickListener { onCancel() }
        })
        btnRow.addView(OverlayViewHelpers.createActionButton(context, "저장", p.primaryBlue, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginStart = context.dpToPxInt(10f)
            }
            setOnClickListener {
                val (intervalVal, intervalUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                    rawText = intervalInput.text.toString(),
                    selectedUnit = selectedIntervalUnit,
                    originalValue = initialConfig.intervalValue,
                    originalUnit = initialConfig.intervalUnit
                )
                val (durationVal, durationUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                    rawText = durationInput.text.toString(),
                    selectedUnit = selectedDurationUnit,
                    originalValue = initialConfig.durationValue,
                    originalUnit = initialConfig.durationUnit
                )
                val countVal = repeatCountInput.text.toString().trim().toIntOrNull()?.coerceAtLeast(1)
                    ?: initialConfig.repeatCount
                val (repDurVal, repDurUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                    rawText = repeatDurationInput.text.toString(),
                    selectedUnit = selectedRepeatDurationUnit,
                    originalValue = initialConfig.repeatDurationValue,
                    originalUnit = initialConfig.repeatDurationUnit
                )
                onSave(
                    initialConfig.copy(
                        intervalValue = intervalVal,
                        intervalUnit = intervalUnit,
                        durationValue = durationVal,
                        durationUnit = durationUnit,
                        repeatMode = selectedRepeatMode,
                        repeatCount = countVal,
                        repeatDurationValue = repDurVal,
                        repeatDurationUnit = repDurUnit,
                        antiBotRandomEnabled = antiBotEnabled,
                        randomRadiusDp = randomRadius
                    )
                )
            }
        })
        card.addView(btnRow)

        scroll.addView(card)
        backdrop.addView(scroll)
        return backdrop
    }
}
