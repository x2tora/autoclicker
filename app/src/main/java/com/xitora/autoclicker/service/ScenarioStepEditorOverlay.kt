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
import android.widget.TextView
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import java.util.Locale

/**
 * Native modal card for editing a Scenario step inside WindowManager,
 * including DELAY_RANDOM and COLOR_MATCH eyedropper actions.
 */
object ScenarioStepEditorOverlay {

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
        onSave: (ScenarioStep) -> Unit
    ): View {
        val p = OverlayPalette.of(isDark)
        val backdrop = OverlayViewHelpers.makeModalBackdrop(context, onCancel)
        val outerCard = OverlayViewHelpers.makeModalCard(context, p)

        outerCard.addView(TextView(context).apply {
            text = "#${step.order} ${step.title}"
            setTextColor(p.textPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        outerCard.addView(TextView(context).apply {
            text = "${step.type.label} · 변경 후 아래 [저장] 버튼을 눌러주세요"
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

        var selectedScrollDir = step.scrollDirection
        val repeatIntervalInput = OverlayViewHelpers.createNumericEditText(context, step.repeatIntervalMs.toString(), p.cardSurface, p.textPrimary)
        val tapDurationInput = OverlayViewHelpers.createNumericEditText(context, step.tapDurationMs.toString(), p.cardSurface, p.textPrimary)
        val delayMinInput = OverlayViewHelpers.createNumericEditText(context, step.delayMinMs.toString(), p.cardSurface, p.textPrimary)
        val delayMaxInput = OverlayViewHelpers.createNumericEditText(context, step.delayMaxMs.toString(), p.cardSurface, p.textPrimary)
        val colorToleranceInput = OverlayViewHelpers.createNumericEditText(context, step.colorTolerance.toString(), p.cardSurface, p.textPrimary)
        val scrollDistInput = OverlayViewHelpers.createNumericEditText(context, step.scrollDistanceDp.toString(), p.cardSurface, p.textPrimary)
        val scrollDurInput = OverlayViewHelpers.createNumericEditText(context, step.scrollDurationMs.toString(), p.cardSurface, p.textPrimary)
        val postDelayInput = OverlayViewHelpers.createNumericEditText(context, step.postDelayMs.toString(), p.cardSurface, p.textPrimary)

        when (step.type) {
            ScenarioStepType.REPEAT_UNTIL_DETECT,
            ScenarioStepType.WAIT_FOR_IMAGE,
            ScenarioStepType.TAP_DETECTED_IMAGE -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "감지할 기준 이미지", p.textPrimary))
                body.addView(TextView(context).apply {
                    val roiNote = if (step.detectRoiRectNorm != null) " · 지정 영역(ROI) 고속 탐색" else " · 전체 화면 탐색"
                    text = if (!step.targetImagePath.isNullOrBlank()) {
                        "이미지 등록됨 (유사도 ${step.imageSimilarityPercent}%$roiNote)"
                    } else {
                        "아직 감지 이미지가 지정되지 않았습니다"
                    }
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(0, 0, 0, context.dpToPxInt(8f))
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
                    setOnClickListener {
                        val draft = step.copy(
                            repeatIntervalMs = (repeatIntervalInput.text.toString().toLongOrNull() ?: step.repeatIntervalMs).coerceAtLeast(20L),
                            postDelayMs = (postDelayInput.text.toString().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L)
                        )
                        onPickOnScreen(draft)
                    }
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
                        setOnClickListener {
                            val draft = step.copy(
                                repeatIntervalMs = (repeatIntervalInput.text.toString().toLongOrNull() ?: step.repeatIntervalMs).coerceAtLeast(20L),
                                postDelayMs = (postDelayInput.text.toString().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L)
                            )
                            onTestDetection(draft)
                        }
                    }
                    body.addView(testBtn)
                }

                body.addView(OverlayViewHelpers.makeSectionLabel(context, "반복 클릭 간격 (ms)", p.textPrimary))
                body.addView(repeatIntervalInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.SINGLE_TAP,
            ScenarioStepType.LONG_PRESS -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "클릭 지속시간 (ms)", p.textPrimary))
                body.addView(tapDurationInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.DELAY_RANDOM -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "최소 대기 시간 (ms)", p.textPrimary))
                body.addView(delayMinInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "최대 대기 시간 (ms)", p.textPrimary))
                body.addView(delayMaxInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.COLOR_MATCH -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "감지할 픽셀 색상", p.textPrimary))
                val colorRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                }
                val swatchView = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(context.dpToPxInt(28f), context.dpToPxInt(28f)).apply {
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
                        String.format(Locale.US, "#%06X (허용 오차 ±%d)", (hex and 0xFFFFFFL).toInt(), step.colorTolerance)
                    } ?: "아직 감지 색상이 지정되지 않았습니다"
                    setTextColor(p.textSecondary)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                })
                body.addView(colorRow)

                val sampleBtn = OverlayViewHelpers.createActionButton(
                    context = context,
                    label = "현재 좌표 색상 추출 (스포이드)",
                    bgColor = p.primaryBlue,
                    textColor = Color.WHITE
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(10f) }
                    setOnClickListener {
                        val draft = step.copy(
                            colorTolerance = (colorToleranceInput.text.toString().trim().toIntOrNull() ?: step.colorTolerance).coerceIn(2, 100),
                            postDelayMs = (postDelayInput.text.toString().trim().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L)
                        )
                        onSampleColor(draft)
                    }
                }
                body.addView(sampleBtn)

                body.addView(OverlayViewHelpers.makeSectionLabel(context, "색상 허용 오차 (2~100)", p.textPrimary))
                body.addView(colorToleranceInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
            ScenarioStepType.SCROLL -> {
                body.addView(OverlayViewHelpers.makeSectionLabel(context, "스크롤 방향", p.textPrimary))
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

                body.addView(OverlayViewHelpers.makeSectionLabel(context, "스크롤 이동 거리 (dp)", p.textPrimary))
                body.addView(scrollDistInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })

                body.addView(OverlayViewHelpers.makeSectionLabel(context, "스크롤 소요 시간 (ms)", p.textPrimary))
                body.addView(scrollDurInput.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        context.dpToPxInt(48f)
                    ).apply { bottomMargin = context.dpToPxInt(8f) }
                })
            }
        }

        if (step.type != ScenarioStepType.DELAY_RANDOM) {
            body.addView(OverlayViewHelpers.makeSectionLabel(context, "실행 후 다음 단계 대기 시간 (ms)", p.textPrimary))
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
        val cancelBtn = OverlayViewHelpers.createActionButton(context, "취소", p.cardSurface, p.textPrimary).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginEnd = context.dpToPxInt(6f)
            }
            setOnClickListener { onCancel() }
        }
        val saveBtn = OverlayViewHelpers.createActionButton(context, "저장", p.primaryBlue, Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, context.dpToPxInt(48f), 1f).apply {
                marginStart = context.dpToPxInt(6f)
            }
            setOnClickListener {
                val parsedMinDelay = (delayMinInput.text.toString().trim().toLongOrNull() ?: step.delayMinMs).coerceAtLeast(50L)
                val parsedMaxDelay = (delayMaxInput.text.toString().trim().toLongOrNull() ?: step.delayMaxMs).coerceAtLeast(parsedMinDelay)
                val updated = step.copy(
                    repeatIntervalMs = (repeatIntervalInput.text.toString().toLongOrNull() ?: step.repeatIntervalMs).coerceAtLeast(20L),
                    tapDurationMs = (tapDurationInput.text.toString().toLongOrNull() ?: step.tapDurationMs).coerceIn(10L, 60_000L),
                    delayMinMs = parsedMinDelay,
                    delayMaxMs = parsedMaxDelay,
                    colorTolerance = (colorToleranceInput.text.toString().trim().toIntOrNull() ?: step.colorTolerance).coerceIn(2, 100),
                    scrollDirection = selectedScrollDir,
                    scrollDistanceDp = (scrollDistInput.text.toString().toIntOrNull() ?: step.scrollDistanceDp).coerceIn(80, 1200),
                    scrollDurationMs = (scrollDurInput.text.toString().toLongOrNull() ?: step.scrollDurationMs).coerceIn(80L, 5_000L),
                    postDelayMs = (postDelayInput.text.toString().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L)
                )
                onSave(updated)
            }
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
