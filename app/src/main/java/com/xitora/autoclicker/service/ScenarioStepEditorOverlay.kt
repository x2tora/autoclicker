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
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.util.AppLocaleHelper
import java.io.File
import java.util.Locale

/**
 * Native modal card for editing a Scenario step inside WindowManager,
 * covering title, COLOR_MATCH eyedropper + tolerance slider, DELAY_RANDOM min/max units,
 * multi-image OR/AND templates, similarity slider, condition inversion, timeout, and branch jumps.
 */
object ScenarioStepEditorOverlay {

    private fun decomposeMs(ms: Long): Pair<Long, TimeUnitOption> {
        val safe = ms.coerceAtLeast(0L)
        return when {
            safe == 0L -> 0L to TimeUnitOption.MS
            safe % 3_600_000L == 0L -> (safe / 3_600_000L) to TimeUnitOption.HOUR
            safe % 60_000L == 0L -> (safe / 60_000L) to TimeUnitOption.MIN
            safe % 1_000L == 0L -> (safe / 1_000L) to TimeUnitOption.SEC
            else -> safe to TimeUnitOption.MS
        }
    }

    private fun createTextEditText(
        context: Context,
        initialText: String,
        hintText: String,
        bgCol: Int,
        textColor: Int,
        hintColor: Int
    ): EditText {
        return EditText(context).apply {
            setText(initialText)
            hint = hintText
            setHintTextColor(hintColor)
            inputType = InputType.TYPE_CLASS_TEXT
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

    fun build(
        context: Context,
        step: ScenarioStep,
        isDark: Boolean,
        canDelete: Boolean,
        onPickOnScreen: (ScenarioStep) -> Unit,
        onTestDetection: (ScenarioStep) -> Unit = {},
        onSampleColor: (ScenarioStep) -> Unit = {},
        onDelete: () -> Unit,
        onCancel: () -> Unit,
        onSave: (ScenarioStep) -> Unit,
        allStepOrders: List<Pair<Int, String>> = emptyList(),
        isAmoledBlack: Boolean = false
    ): View {
        val loc = AppLocaleHelper.wrapContext(context)
        val p = OverlayPalette.of(isDark, isAmoledBlack)
        val backdrop = OverlayViewHelpers.makeModalBackdrop(context, onCancel)
        val outerCard = OverlayViewHelpers.makeModalCard(context, p)

        outerCard.addView(TextView(context).apply {
            text = "#${step.order} ${step.title}"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        outerCard.addView(TextView(context).apply {
            text = step.type.label
            setTextColor(p.textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, context.dpToPxInt(2f), 0, context.dpToPxInt(10f))
        })

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val titleInput = createTextEditText(
            context = context,
            initialText = step.title,
            hintText = loc.getString(R.string.scenario_step_title_placeholder),
            bgCol = p.cardSurface,
            textColor = p.textPrimary,
            hintColor = p.textSecondary
        )
        body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_step_title_label), p.textPrimary))
        body.addView(titleInput.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dpToPxInt(48f)
            ).apply { bottomMargin = context.dpToPxInt(8f) }
        })

        var selectedScrollDir = step.scrollDirection
        var selectedMatchLogic = step.matchLogic
        var selectedInvert = step.invertCondition
        var selectedSimilarity = step.imageSimilarityPercent.coerceIn(50, 99)
        var selectedColorTolerance = step.colorTolerance.coerceIn(2, 100)
        var extraPaths = step.extraImagePaths.toMutableList()
        var selectedMatchJump: Int? = step.onMatchJumpOrder
        var selectedTimeoutJump: Int? = step.onTimeoutJumpOrder

        val (initMinVal, initMinUnit) = decomposeMs(step.delayMinMs)
        var selectedDelayMinUnit = initMinUnit
        val delayMinInput = OverlayViewHelpers.createNumericEditText(context, initMinVal.coerceAtLeast(1L).toString(), p.cardSurface, p.textPrimary)

        val (initMaxVal, initMaxUnit) = decomposeMs(step.delayMaxMs)
        var selectedDelayMaxUnit = initMaxUnit
        val delayMaxInput = OverlayViewHelpers.createNumericEditText(context, initMaxVal.coerceAtLeast(1L).toString(), p.cardSurface, p.textPrimary)

        val (initTimeoutVal, initTimeoutUnit) = decomposeMs(step.detectTimeoutMs)
        var selectedTimeoutUnit = initTimeoutUnit
        val timeoutInput = OverlayViewHelpers.createNumericEditText(context, initTimeoutVal.toString(), p.cardSurface, p.textPrimary)

        val repeatIntervalInput = OverlayViewHelpers.createNumericEditText(context, step.repeatIntervalMs.toString(), p.cardSurface, p.textPrimary)
        val tapDurationInput = OverlayViewHelpers.createNumericEditText(context, step.tapDurationMs.toString(), p.cardSurface, p.textPrimary)
        val scrollDistInput = OverlayViewHelpers.createNumericEditText(context, step.scrollDistanceDp.toString(), p.cardSurface, p.textPrimary)
        val scrollDurInput = OverlayViewHelpers.createNumericEditText(context, step.scrollDurationMs.toString(), p.cardSurface, p.textPrimary)
        val postDelayInput = OverlayViewHelpers.createNumericEditText(context, step.postDelayMs.toString(), p.cardSurface, p.textPrimary)

        val isImageStep = step.type == ScenarioStepType.REPEAT_UNTIL_DETECT ||
            step.type == ScenarioStepType.WAIT_FOR_IMAGE ||
            step.type == ScenarioStepType.TAP_DETECTED_IMAGE
        val isDetectStep = isImageStep || step.type == ScenarioStepType.COLOR_MATCH

        fun buildDraft(): ScenarioStep {
            val (parsedMinVal, parsedMinUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = delayMinInput.text.toString(),
                selectedUnit = selectedDelayMinUnit,
                originalValue = initMinVal.coerceAtLeast(1L),
                originalUnit = initMinUnit
            )
            val (parsedMaxVal, parsedMaxUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = delayMaxInput.text.toString(),
                selectedUnit = selectedDelayMaxUnit,
                originalValue = initMaxVal.coerceAtLeast(1L),
                originalUnit = initMaxUnit
            )
            val delayMinMs = ClickEngineCalculator.toMillis(parsedMinVal, parsedMinUnit).coerceAtLeast(50L)
            val delayMaxMs = ClickEngineCalculator.toMillis(parsedMaxVal, parsedMaxUnit).coerceAtLeast(delayMinMs)
            val rawTimeout = timeoutInput.text.toString().trim().toLongOrNull()
            val timeoutMs = when {
                rawTimeout == null -> step.detectTimeoutMs
                rawTimeout <= 0L -> 0L
                else -> ClickEngineCalculator.toMillis(rawTimeout, selectedTimeoutUnit)
            }
            return step.copy(
                title = titleInput.text.toString().trim().ifBlank { step.title },
                repeatIntervalMs = (repeatIntervalInput.text.toString().trim().toLongOrNull() ?: step.repeatIntervalMs).coerceAtLeast(20L),
                tapDurationMs = (tapDurationInput.text.toString().trim().toLongOrNull() ?: step.tapDurationMs).coerceIn(10L, 60_000L),
                delayMinMs = delayMinMs,
                delayMaxMs = delayMaxMs,
                colorTolerance = selectedColorTolerance.coerceIn(2, 100),
                imageSimilarityPercent = selectedSimilarity.coerceIn(50, 99),
                matchLogic = selectedMatchLogic,
                invertCondition = selectedInvert,
                extraImagePaths = extraPaths.toList(),
                detectTimeoutMs = timeoutMs,
                onMatchJumpOrder = selectedMatchJump,
                onTimeoutJumpOrder = selectedTimeoutJump,
                scrollDirection = selectedScrollDir,
                scrollDistanceDp = (scrollDistInput.text.toString().trim().toIntOrNull() ?: step.scrollDistanceDp).coerceIn(80, 1200),
                scrollDurationMs = (scrollDurInput.text.toString().trim().toLongOrNull() ?: step.scrollDurationMs).coerceIn(80L, 5_000L),
                postDelayMs = (postDelayInput.text.toString().trim().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L)
            )
        }

        when (step.type) {
            ScenarioStepType.REPEAT_UNTIL_DETECT,
            ScenarioStepType.WAIT_FOR_IMAGE,
            ScenarioStepType.TAP_DETECTED_IMAGE -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_images_section), p.textPrimary))
                body.addView(TextView(context).apply {
                    val roiNote = if (step.detectRoiRectNorm != null) " · ROI" else ""
                    text = if (!step.targetImagePath.isNullOrBlank()) {
                        "${File(step.targetImagePath).name} (${selectedSimilarity}%$roiNote)"
                    } else {
                        loc.getString(R.string.scenario_images_empty)
                    }
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(0, 0, 0, context.dpToPxInt(8f))
                })

                if (extraPaths.isNotEmpty()) {
                    val extraContainer = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = context.dpToPxInt(6f) }
                    }
                    fun renderExtraList() {
                        extraContainer.removeAllViews()
                        extraPaths.forEachIndexed { idx, path ->
                            val row = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = context.dpToPxInt(4f) }
                            }
                            row.addView(TextView(context).apply {
                                text = "${loc.getString(R.string.scenario_images_extra, idx + 1)} · ${File(path).name}"
                                setTextColor(p.textSecondary)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            })
                            row.addView(OverlayViewHelpers.createPillChip(
                                context, loc.getString(R.string.action_delete), false, p.cardSurface, p.dangerRed, p.dangerRed
                            ).apply {
                                layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(56f), context.dpToPxInt(36f))
                                setOnClickListener {
                                    extraPaths.removeAt(idx)
                                    renderExtraList()
                                }
                            })
                            extraContainer.addView(row)
                        }
                    }
                    renderExtraList()
                    body.addView(extraContainer)
                }

                // Multi-image OR / AND selector
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_images_match_logic), p.textPrimary))
                val logicRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                }
                lateinit var orChip: TextView
                lateinit var andChip: TextView
                orChip = OverlayViewHelpers.createPillChip(
                    context, loc.getString(R.string.scenario_images_logic_or),
                    selectedMatchLogic == MultiImageLogic.ANY, p.cardSurface, p.textPrimary, p.primaryBlue
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(44f), 1f).apply { marginEnd = context.dpToPxInt(6f) }
                    setOnClickListener {
                        selectedMatchLogic = MultiImageLogic.ANY
                        OverlayViewHelpers.stylePillChip(context, orChip, true, p.cardSurface, p.textPrimary, p.primaryBlue)
                        OverlayViewHelpers.stylePillChip(context, andChip, false, p.cardSurface, p.textPrimary, p.primaryBlue)
                    }
                }
                andChip = OverlayViewHelpers.createPillChip(
                    context, loc.getString(R.string.scenario_images_logic_and),
                    selectedMatchLogic == MultiImageLogic.ALL, p.cardSurface, p.textPrimary, p.primaryBlue
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(44f), 1f)
                    setOnClickListener {
                        selectedMatchLogic = MultiImageLogic.ALL
                        OverlayViewHelpers.stylePillChip(context, orChip, false, p.cardSurface, p.textPrimary, p.primaryBlue)
                        OverlayViewHelpers.stylePillChip(context, andChip, true, p.cardSurface, p.textPrimary, p.primaryBlue)
                    }
                }
                logicRow.addView(orChip)
                logicRow.addView(andChip)
                body.addView(logicRow)

                // Image similarity slider (50..99)
                val simLabel = OverlayViewHelpers.makeSectionLabel(
                    context,
                    loc.getString(R.string.scenario_similarity_label, selectedSimilarity),
                    p.textPrimary
                )
                body.addView(simLabel)
                body.addView(SeekBar(context).apply {
                    max = 49 // 50..99
                    progress = (selectedSimilarity - 50).coerceIn(0, 49)
                    contentDescription = loc.getString(R.string.scenario_similarity_label, selectedSimilarity)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(seekBar: SeekBar?, prog: Int, fromUser: Boolean) {
                            selectedSimilarity = (50 + prog).coerceIn(50, 99)
                            simLabel.text = loc.getString(R.string.scenario_similarity_label, selectedSimilarity)
                        }
                        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                    })
                })

                val pickScreenBtn = OverlayViewHelpers.createActionButton(
                    context = context,
                    label = "화면에서 감지할 이미지 영역 선택",
                    bgColor = p.primaryBlue,
                    textColor = Color.WHITE
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                    setOnClickListener { onPickOnScreen(buildDraft()) }
                }
                body.addView(pickScreenBtn)

                if (!step.targetImagePath.isNullOrBlank()) {
                    val testBtn = OverlayViewHelpers.createActionButton(
                        context = context,
                        label = "현재 화면에서 인식 테스트",
                        bgColor = p.cardSurface,
                        textColor = p.textPrimary
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            context.dpToPxInt(48f)
                        ).apply { bottomMargin = context.dpToPxInt(10f) }
                        setOnClickListener { onTestDetection(buildDraft()) }
                    }
                    body.addView(testBtn)
                }

                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_repeat_interval), p.textPrimary))
                body.addView(repeatIntervalInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.SINGLE_TAP,
            ScenarioStepType.LONG_PRESS -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_tap_duration), p.textPrimary))
                body.addView(tapDurationInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.DELAY_RANDOM -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_delay_min), p.textPrimary))
                body.addView(
                    OverlayViewHelpers.buildValueWithUnitSelector(
                        context, delayMinInput, selectedDelayMinUnit, p.cardSurface, p.textPrimary, p.primaryBlue
                    ) { selectedDelayMinUnit = it }
                )
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_delay_max), p.textPrimary))
                body.addView(
                    OverlayViewHelpers.buildValueWithUnitSelector(
                        context, delayMaxInput, selectedDelayMaxUnit, p.cardSurface, p.textPrimary, p.primaryBlue
                    ) { selectedDelayMaxUnit = it }
                )
            }
            ScenarioStepType.COLOR_MATCH -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_color_section), p.textPrimary))
                val colorRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                }
                val swatchView = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(32f), context.dpToPxInt(32f)).apply {
                        marginEnd = context.dpToPxInt(10f)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = context.dpToPx(8f)
                        val hex = step.targetColorHex
                        setColor(if (hex != null) (hex and 0xFFFFFFFFL).toInt() else p.cardSurface)
                        setStroke(context.dpToPxInt(1f), p.swatchStroke)
                    }
                }
                colorRow.addView(swatchView)
                colorRow.addView(TextView(context).apply {
                    text = step.targetColorHex?.let { hex ->
                        String.format(Locale.US, "#%06X (±%d)", (hex and 0xFFFFFFL).toInt(), selectedColorTolerance)
                    } ?: loc.getString(R.string.scenario_color_unset)
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                })
                body.addView(colorRow)

                val sampleBtn = OverlayViewHelpers.createActionButton(
                    context = context,
                    label = loc.getString(R.string.scenario_color_eyedropper),
                    bgColor = p.primaryBlue,
                    textColor = Color.WHITE
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(10f) }
                    setOnClickListener { onSampleColor(buildDraft()) }
                }
                body.addView(sampleBtn)

                val tolLabel = OverlayViewHelpers.makeSectionLabel(
                    context,
                    loc.getString(R.string.scenario_color_tolerance, selectedColorTolerance),
                    p.textPrimary
                )
                body.addView(tolLabel)
                body.addView(SeekBar(context).apply {
                    max = 98 // 2..100
                    progress = (selectedColorTolerance - 2).coerceIn(0, 98)
                    contentDescription = loc.getString(R.string.scenario_color_tolerance, selectedColorTolerance)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(seekBar: SeekBar?, prog: Int, fromUser: Boolean) {
                            selectedColorTolerance = (2 + prog).coerceIn(2, 100)
                            tolLabel.text = loc.getString(R.string.scenario_color_tolerance, selectedColorTolerance)
                        }
                        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                    })
                })
            }
            ScenarioStepType.SCROLL -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_scroll_section), p.textPrimary))
                val dirRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(10f) }
                }
                val dirChips = mutableMapOf<ScrollDirection, TextView>()
                val dirItems = listOf(
                    ScrollDirection.DOWN to "↓ 아래로",
                    ScrollDirection.UP to "↑ 위로",
                    ScrollDirection.LEFT to "← 왼쪽",
                    ScrollDirection.RIGHT to "→ 오른쪽"
                )
                dirItems.forEachIndexed { idx, (dir, label) ->
                    val chip = OverlayViewHelpers.createPillChip(
                        context = context,
                        label = label,
                        selected = dir == selectedScrollDir,
                        inactiveBg = p.cardSurface,
                        inactiveText = p.textPrimary,
                        activeBg = p.primaryBlue
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                            if (idx > 0) marginStart = context.dpToPxInt(5f)
                        }
                        setOnClickListener {
                            selectedScrollDir = dir
                            dirChips.forEach { (d, v) ->
                                OverlayViewHelpers.stylePillChip(
                                    context, v, d == selectedScrollDir, p.cardSurface, p.textPrimary, p.primaryBlue
                                )
                            }
                        }
                    }
                    dirChips[dir] = chip
                    dirRow.addView(chip)
                }
                body.addView(dirRow)

                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_scroll_distance), p.textPrimary))
                body.addView(scrollDistInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })

                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_scroll_duration), p.textPrimary))
                body.addView(scrollDurInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
        }

        if (isDetectStep) {
            // Invert condition toggle
            val invertRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = context.dpToPxInt(4f); bottomMargin = context.dpToPxInt(8f) }
            }
            invertRow.addView(TextView(context).apply {
                text = loc.getString(R.string.scenario_invert_condition)
                setTextColor(p.textPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val invertChip = OverlayViewHelpers.createPillChip(
                context,
                if (selectedInvert) "ON" else "OFF",
                selectedInvert,
                p.cardSurface,
                p.textPrimary,
                p.primaryBlue
            ).apply {
                layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(64f), context.dpToPxInt(40f))
                setOnClickListener {
                    selectedInvert = !selectedInvert
                    text = if (selectedInvert) "ON" else "OFF"
                    OverlayViewHelpers.stylePillChip(context, this, selectedInvert, p.cardSurface, p.textPrimary, p.primaryBlue)
                }
            }
            invertRow.addView(invertChip)
            body.addView(invertRow)

            // Detect timeout input with unit selector
            body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_timeout_label), p.textPrimary))
            body.addView(
                OverlayViewHelpers.buildValueWithUnitSelector(
                    context, timeoutInput, selectedTimeoutUnit, p.cardSurface, p.textPrimary, p.primaryBlue
                ) { selectedTimeoutUnit = it }
            )

            // Branch jump selectors (onMatchJumpOrder / onTimeoutJumpOrder)
            val jumpOptions: List<Int?> = listOf(null) + allStepOrders.map { it.first }
            if (jumpOptions.size > 1) {
                fun formatJump(order: Int?): String =
                    if (order == null) loc.getString(R.string.scenario_branch_next)
                    else loc.getString(R.string.scenario_branch_step, order)

                body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_branch_section), p.textPrimary))
                val matchJumpBtn = OverlayViewHelpers.createActionButton(
                    context,
                    "${loc.getString(R.string.scenario_branch_match)}: ${formatJump(selectedMatchJump)}",
                    p.cardSurface,
                    p.textPrimary
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(44f)
                    ).apply { bottomMargin = context.dpToPxInt(6f) }
                    setOnClickListener {
                        val nextIdx = (jumpOptions.indexOf(selectedMatchJump) + 1) % jumpOptions.size
                        selectedMatchJump = jumpOptions[nextIdx]
                        text = "${loc.getString(R.string.scenario_branch_match)}: ${formatJump(selectedMatchJump)}"
                    }
                }
                val timeoutJumpBtn = OverlayViewHelpers.createActionButton(
                    context,
                    "${loc.getString(R.string.scenario_branch_timeout)}: ${formatJump(selectedTimeoutJump)}",
                    p.cardSurface,
                    p.textPrimary
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(44f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                    setOnClickListener {
                        val nextIdx = (jumpOptions.indexOf(selectedTimeoutJump) + 1) % jumpOptions.size
                        selectedTimeoutJump = jumpOptions[nextIdx]
                        text = "${loc.getString(R.string.scenario_branch_timeout)}: ${formatJump(selectedTimeoutJump)}"
                    }
                }
                body.addView(matchJumpBtn)
                body.addView(timeoutJumpBtn)
            }
        }

        if (step.type != ScenarioStepType.DELAY_RANDOM) {
            body.addView(OverlayViewHelpers.makeSectionLabel(context, loc.getString(R.string.scenario_post_delay), p.textPrimary))
            body.addView(postDelayInput.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.dpToPxInt(48f)
                ).apply { bottomMargin = context.dpToPxInt(10f) }
            })
        }

        if (canDelete) {
            val delBtn = OverlayViewHelpers.createActionButton(
                context, "이 단계 삭제", OverlayPalette.DANGER_SOFT_BG, p.dangerRed
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.dpToPxInt(48f)
                ).apply { topMargin = context.dpToPxInt(4f) }
                setOnClickListener { onDelete() }
            }
            body.addView(delBtn)
        }

        scroll.addView(body)
        outerCard.addView(scroll)

        val actionRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dpToPxInt(12f) }
        }
        val cancelBtn = OverlayViewHelpers.createActionButton(context, loc.getString(R.string.action_cancel), p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginEnd = context.dpToPxInt(6f)
            }
            setOnClickListener { onCancel() }
        }
        val saveBtn = OverlayViewHelpers.createActionButton(context, "저장", p.primaryBlue, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginStart = context.dpToPxInt(6f)
            }
            setOnClickListener { onSave(buildDraft()) }
        }
        actionRow.addView(cancelBtn)
        actionRow.addView(saveBtn)
        outerCard.addView(actionRow)

        backdrop.addView(
            outerCard,
            FrameLayout.LayoutParams(
                context.dpToPxInt(336f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        return backdrop
    }
}
