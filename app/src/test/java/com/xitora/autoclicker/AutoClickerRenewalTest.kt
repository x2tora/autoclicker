package com.xitora.autoclicker

import com.xitora.autoclicker.domain.MonthKey
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ExecutionRunRecord
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoClickerRenewalTest {

    private val codec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Test
    fun legacyV3JsonWithUnknownFieldsDeserializesLosslessly() {
        val legacyJson = """
            {
              "settings": {
                "themeOption": "DARK",
                "themeColorStyle": "DEFAULT",
                "customKeyColorHex": 4281631487,
                "navBarStyle": "LIQUID_GLASS",
                "targetSizeDp": 52,
                "isOverlayLocked": true
              },
              "presets": [
                {
                  "id": "p1",
                  "name": "기존 프리셋",
                  "mode": "SINGLE",
                  "timing": { "intervalValue": 80, "intervalUnit": "MS" },
                  "targets": []
                }
              ]
            }
        """.trimIndent()

        val decoded = codec.decodeFromString(AutoClickerDataState.serializer(), legacyJson)
        assertEquals(52, decoded.settings.targetSizeDp)
        assertTrue(decoded.settings.isOverlayLocked)
        assertEquals(1, decoded.presets.size)
        assertEquals("기존 프리셋", decoded.presets.first().name)
        assertEquals("", decoded.presets.first().shortCode)
        assertEquals(false, decoded.presets.first().isArchived)
    }

    @Test
    fun shortCodeFollowsModePrefixAndHyphenFormat() {
        val sCode = ReportCalculator.generateShortCode("abc-1", ClickMode.SINGLE)
        val mCode = ReportCalculator.generateShortCode("abc-1", ClickMode.MULTI)
        val scCode = ReportCalculator.generateShortCode("abc-1", ClickMode.SCENARIO)
        assertTrue(sCode.matches(Regex("SG-\\d{4}")))
        assertTrue(mCode.matches(Regex("MT-\\d{4}")))
        assertTrue(scCode.matches(Regex("SC-\\d{4}")))
    }

    @Test
    fun csvExportIncludesUtf8BomAndEscapesQuotesAndCommas() {
        val run = ExecutionRunRecord(
            id = "r1",
            presetId = "p1",
            presetName = "게임, \"일일\" 퀘스트",
            mode = ClickMode.MULTI,
            startedAtMs = 1_766_370_000_000L,
            endedAtMs = 1_766_370_012_500L,
            durationMs = 12_500L,
            totalClicks = 120L,
            completedCycles = 30L,
            stopReason = "사용자 중지",
            dateKey = "2026-12-22"
        )
        val csv = ReportCalculator.buildExecutionHistoryCsv(listOf(run))
        assertTrue("Expected UTF-8 BOM prefix", csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"게임, \"\"일일\"\" 퀘스트\""))
        assertTrue(csv.contains("12.5"))
    }

    @Test
    fun monthlyReportAndSixMonthSeriesAggregateCorrectly() {
        val runs = listOf(
            ExecutionRunRecord("1", "p1", "A", ClickMode.SINGLE, 0, 1000, 1000, 10, 10, "중지", "2026-12-01"),
            ExecutionRunRecord("2", "p1", "A", ClickMode.SINGLE, 0, 2000, 2000, 20, 20, "중지", "2026-12-01"),
            ExecutionRunRecord("3", "p2", "B", ClickMode.SCENARIO, 0, 5000, 5000, 50, 5, "완료", "2026-11-15")
        )
        val dec = MonthKey(2026, 12)
        val summary = ReportCalculator.computeMonthlyReport(runs, dec)
        assertEquals(2, summary.totalRuns)
        assertEquals(30L, summary.totalClicks)
        assertEquals(3000L, summary.totalDurationMs)
        assertEquals(2, summary.runsByDateKey["2026-12-01"]?.size)

        val series = ReportCalculator.computeSixMonthSeries(runs, dec)
        assertEquals(6, series.size)
        assertEquals(MonthKey(2026, 7), series.first().month)
        assertEquals(MonthKey(2026, 12), series.last().month)
        assertEquals(1, series[4].runCount) // 2026-11
        assertEquals(2, series[5].runCount) // 2026-12
    }
}
