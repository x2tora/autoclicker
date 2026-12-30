package com.xitora.autoclicker

import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.RecordedTouchEvent
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.service.ScreenDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1RegressionTest {

    @Test
    fun `resolvePresetIssue flags enabled COLOR_MATCH missing targetColorHex and all-disabled steps`() {
        val missingColorPreset = ClickPreset(
            id = "p_color_missing",
            name = "색상 미지정",
            mode = ClickMode.SCENARIO,
            timing = ClickTimingConfig(),
            targets = emptyList(),
            scenarioSteps = listOf(
                ScenarioStep(
                    id = "s1",
                    order = 1,
                    type = ScenarioStepType.COLOR_MATCH,
                    targetColorHex = null,
                    enabled = true
                )
            )
        )
        assertEquals(
            "감지 색상 미지정",
            ReportCalculator.resolvePresetIssue(missingColorPreset, isAccessibilityEnabled = true)
        )

        val configuredColorPreset = missingColorPreset.copy(
            scenarioSteps = listOf(missingColorPreset.scenarioSteps.first().copy(targetColorHex = 0xFF33AA55L))
        )
        assertNull(ReportCalculator.resolvePresetIssue(configuredColorPreset, isAccessibilityEnabled = true))

        val disabledColorWithEnabledTap = missingColorPreset.copy(
            scenarioSteps = listOf(
                missingColorPreset.scenarioSteps.first().copy(enabled = false),
                ScenarioStep(id = "s2", order = 2, type = ScenarioStepType.SINGLE_TAP, enabled = true)
            )
        )
        assertNull(ReportCalculator.resolvePresetIssue(disabledColorWithEnabledTap, isAccessibilityEnabled = true))

        val allDisabledPreset = missingColorPreset.copy(
            scenarioSteps = listOf(
                ScenarioStep(id = "s1", order = 1, type = ScenarioStepType.SINGLE_TAP, enabled = false)
            )
        )
        assertEquals(
            "활성화된 시나리오 단계 없음",
            ReportCalculator.resolvePresetIssue(allDisabledPreset, isAccessibilityEnabled = true)
        )
    }

    @Test
    fun `mergeRecordedTapsToSteps respects display density and clamps invalid density`() {
        val swipe = listOf(
            RecordedTouchEvent(
                startX = 500f,
                startY = 1400f,
                endX = 500f,
                endY = 600f,
                durationMs = 300L,
                delayAfterMs = 400L
            )
        )

        val mdpiOrLow = ClickEngineCalculator.mergeRecordedTapsToSteps(swipe, density = 2.0f).single()
        val xxhdpi = ClickEngineCalculator.mergeRecordedTapsToSteps(swipe, density = 4.0f).single()
        val invalidDensity = ClickEngineCalculator.mergeRecordedTapsToSteps(swipe, density = 0f).single()

        assertEquals(400, mdpiOrLow.scrollDistanceDp)
        assertEquals(200, xxhdpi.scrollDistanceDp)
        assertEquals(1200, invalidDensity.scrollDistanceDp)
    }

    @Test
    fun `timing unit preservation helpers keep original value and unit on invalid input`() {
        assertEquals(
            5L to TimeUnitOption.MIN,
            ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = "",
                selectedUnit = TimeUnitOption.MS,
                originalValue = 5L,
                originalUnit = TimeUnitOption.MIN
            )
        )
        assertEquals(
            5L to TimeUnitOption.MIN,
            ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = "abc",
                selectedUnit = TimeUnitOption.SEC,
                originalValue = 5L,
                originalUnit = TimeUnitOption.MIN
            )
        )
        assertEquals(
            5L to TimeUnitOption.MIN,
            ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = "0",
                selectedUnit = TimeUnitOption.MS,
                originalValue = 5L,
                originalUnit = TimeUnitOption.MIN
            )
        )
        assertEquals(
            12L to TimeUnitOption.SEC,
            ClickEngineCalculator.parseTimingValuePreservingUnit(
                rawText = "12",
                selectedUnit = TimeUnitOption.SEC,
                originalValue = 5L,
                originalUnit = TimeUnitOption.MIN
            )
        )

        assertEquals("ms", ClickEngineCalculator.timeUnitDisplayLabel(TimeUnitOption.MS))
        assertEquals("초", ClickEngineCalculator.timeUnitDisplayLabel(TimeUnitOption.SEC))
        assertEquals("분", ClickEngineCalculator.timeUnitDisplayLabel(TimeUnitOption.MIN))
        assertEquals("시간", ClickEngineCalculator.timeUnitDisplayLabel(TimeUnitOption.HOUR))

        assertEquals(TimeUnitOption.SEC, ClickEngineCalculator.nextTimeUnit(TimeUnitOption.MS))
        assertEquals(TimeUnitOption.MIN, ClickEngineCalculator.nextTimeUnit(TimeUnitOption.SEC))
        assertEquals(TimeUnitOption.HOUR, ClickEngineCalculator.nextTimeUnit(TimeUnitOption.MIN))
        assertEquals(TimeUnitOption.MS, ClickEngineCalculator.nextTimeUnit(TimeUnitOption.HOUR))
    }

    @Test
    fun `disabled scenario steps guard detects empty and all-disabled lists`() {
        assertFalse(ClickEngineCalculator.hasRunnableScenarioSteps(emptyList()))
        assertFalse(
            ClickEngineCalculator.hasRunnableScenarioSteps(
                listOf(
                    ScenarioStep(id = "s1", order = 1, enabled = false),
                    ScenarioStep(id = "s2", order = 2, enabled = false)
                )
            )
        )
        assertTrue(
            ClickEngineCalculator.hasRunnableScenarioSteps(
                listOf(
                    ScenarioStep(id = "s1", order = 1, enabled = false),
                    ScenarioStep(id = "s2", order = 2, enabled = true)
                )
            )
        )
    }

    @Test
    fun `screenshot cooldown enforces api 30-33 floor and backoff while respecting api 34 interval`() {
        assertEquals(1050L, ScreenDetector.computeScreenshotCooldownMs(sdkInt = 30, requestedIntervalMs = 450L, consecutiveMissesOrErrors = 0))
        assertEquals(1050L, ScreenDetector.computeScreenshotCooldownMs(sdkInt = 33, requestedIntervalMs = 450L, consecutiveMissesOrErrors = 0))
        assertEquals(1550L, ScreenDetector.computeScreenshotCooldownMs(sdkInt = 32, requestedIntervalMs = 450L, consecutiveMissesOrErrors = 2))
        assertEquals(450L, ScreenDetector.computeScreenshotCooldownMs(sdkInt = 34, requestedIntervalMs = 450L, consecutiveMissesOrErrors = 0))
        assertEquals(950L, ScreenDetector.computeScreenshotCooldownMs(sdkInt = 34, requestedIntervalMs = 450L, consecutiveMissesOrErrors = 2))
    }

    @Test
    fun `extractInnerCorePatch stays conservative on small and thin templates`() {
        val small = IntArray(20 * 20) { 0xFF112233.toInt() }
        val smallPatch = ScreenDetector.extractInnerCorePatch(small, 20, 20)
        assertEquals(20, smallPatch.width)
        assertEquals(20, smallPatch.height)

        val thin = IntArray(80 * 20) { 0xFF112233.toInt() }
        val thinPatch = ScreenDetector.extractInnerCorePatch(thin, 80, 20)
        assertEquals(80, thinPatch.width)
        assertEquals(20, thinPatch.height)

        val medium = IntArray(24 * 24) { 0xFF112233.toInt() }
        val mediumPatch = ScreenDetector.extractInnerCorePatch(medium, 24, 24)
        assertTrue(mediumPatch.width >= 17) // trimmed <= 30%
        assertTrue(mediumPatch.height >= 17) // trimmed <= 30%
    }
}
