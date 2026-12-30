package com.xitora.autoclicker

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.model.RepeatMode
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.AppUpdatePhase
import com.xitora.autoclicker.ui.components.AppUpdateUiState
import com.xitora.autoclicker.ui.screens.DetailTarget
import com.xitora.autoclicker.ui.screens.HomeScreen
import com.xitora.autoclicker.ui.screens.MacroDetailScreen
import com.xitora.autoclicker.ui.theme.AutoClickerIrisTheme
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.update.ReleaseApkAsset
import com.xitora.autoclicker.update.RemoteReleaseInfo
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class RoborazziGoldenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun home_light() {
        captureHomeGolden(
            fileName = "home_light.png",
            themeOption = ThemeOption.LIGHT,
            amoledBlack = false,
        )
    }

    @Test
    fun home_dark() {
        captureHomeGolden(
            fileName = "home_dark.png",
            themeOption = ThemeOption.DARK,
            amoledBlack = false,
        )
    }

    @Test
    fun home_amoled() {
        captureHomeGolden(
            fileName = "home_amoled.png",
            themeOption = ThemeOption.DARK,
            amoledBlack = true,
        )
    }

    @Test
    fun detail_ticket() {
        val samplePreset = fixedScenarioPreset()
        val sampleState = fixedSampleState(listOf(fixedSinglePreset(), samplePreset))
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AutoClickerIrisTheme(themeOption = ThemeOption.DARK, amoledBlack = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IrisTheme.colors.background),
                ) {
                    MacroDetailScreen(
                        target = DetailTarget.Preset(samplePreset.id),
                        state = sampleState,
                        existingTemplatePaths = emptySet(),
                        runtime = fixedRuntime(),
                        executionRuns = fixedExecutionRuns(),
                        onBack = {},
                        onLaunchOverlay = { _, _ -> },
                        onApplyPreset = {},
                        onUpdateSingleConfig = {},
                        onUpdateMultiConfig = {},
                        onAddMultiTarget = {},
                        onRemoveMultiTarget = {},
                        onUpdateScenarioConfig = {},
                        onAddScenarioStep = {},
                        onRemoveScenarioStep = {},
                        onToggleScenarioStepEnabled = {},
                        onUpdatePreset = {},
                        onTogglePin = {},
                        onToggleArchive = {},
                        onDeletePreset = {},
                        onExportPresetJson = { _, _ -> null },
                        onOpenAccessibilitySettings = {},
                        onFeedback = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = "$SNAPSHOT_DIR/detail_ticket.png")
    }

    @Test
    fun update_dialog_markdown() {
        val markdownNotes = """
            # Release v5.6.0
            ## Highlights
            - Improved **scenario engine** stability
              - Safer `COLOR_MATCH` timeout routing
            - Reduced `SQLite` snapshot write overhead
            - Read full [release notes](https://github.com/x2tora/autoclicker/releases)
        """.trimIndent()
        val uiState = AppUpdateUiState(
            currentVersionName = "5.5.0",
            showDialog = true,
            phase = AppUpdatePhase.Available(
                release = RemoteReleaseInfo(
                    versionName = "5.6.0",
                    releaseTitle = "AutoClicker v5.6.0",
                    releaseNotes = markdownNotes,
                    htmlUrl = "https://github.com/x2tora/autoclicker/releases/tag/v5.6.0",
                    selectedAsset = ReleaseApkAsset(
                        name = "autoclicker-v5.6.0-arm64-v8a.apk",
                        downloadUrl = "https://example.com/autoclicker-v5.6.0-arm64-v8a.apk",
                        sizeBytes = 8_912_896L,
                    ),
                    matchedAbiLabel = "arm64-v8a",
                ),
            ),
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AutoClickerIrisTheme(themeOption = ThemeOption.DARK, amoledBlack = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IrisTheme.colors.background),
                ) {
                    AppUpdateDialog(
                        uiState = uiState,
                        onDismiss = {},
                        onDownload = {},
                        onRetryInstall = {},
                        onOpenInstallPermission = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = "$SNAPSHOT_DIR/update_dialog_markdown.png")
    }

    private fun captureHomeGolden(
        fileName: String,
        themeOption: ThemeOption,
        amoledBlack: Boolean,
    ) {
        val sampleState = fixedSampleState(listOf(fixedSinglePreset(), fixedScenarioPreset()))
        val sampleRuntime = fixedRuntime()
        val runtimeFlow = MutableStateFlow(sampleRuntime)
        val sampleRuns = fixedExecutionRuns()

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AutoClickerIrisTheme(themeOption = themeOption, amoledBlack = amoledBlack) {
                val listState = rememberLazyListState()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IrisTheme.colors.background),
                ) {
                    HomeScreen(
                        state = sampleState,
                        existingTemplatePaths = emptySet(),
                        runtime = sampleRuntime,
                        liveRuntimeFlow = runtimeFlow,
                        executionRuns = sampleRuns,
                        listState = listState,
                        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                        largeTitle = {
                            IrisText(
                                text = stringResource(R.string.nav_home),
                                style = IrisDesign.type.display,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        },
                        searchExpanded = false,
                        searchQuery = "",
                        onSearchQueryChange = {},
                        selectedIds = emptySet(),
                        isMultiSelectActive = false,
                        onToggleSelect = {},
                        onEnterMultiSelect = {},
                        onOpenDetailPreset = {},
                        onOpenDetailWorkspace = {},
                        onLaunchOverlay = { _, _ -> },
                        onToggleClicking = {},
                        onHideOverlay = {},
                        onOpenAccessibilitySettings = {},
                        onOpenQuickRegister = {},
                        onTogglePin = {},
                        onToggleArchive = {},
                        onDeletePreset = {},
                        onExportPresetJson = { _, _ -> null },
                        onFeedback = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = "$SNAPSHOT_DIR/$fileName")
    }

    private fun fixedRuntime(): OverlayRuntimeState = OverlayRuntimeState(
        isAccessibilityEnabled = true,
        isOverlayVisible = false,
        activeMode = ClickMode.SINGLE,
        activePresetId = null,
        isClicking = false,
        elapsedMs = 0L,
        clickCount = 0L,
    )

    private fun fixedSinglePreset(): ClickPreset = ClickPreset(
        id = "preset_golden_single",
        name = "빠른 연타 매크로",
        mode = ClickMode.SINGLE,
        timing = ClickTimingConfig(
            intervalValue = 100L,
            intervalUnit = TimeUnitOption.MS,
            durationValue = 40L,
            durationUnit = TimeUnitOption.MS,
            repeatMode = RepeatMode.INFINITE,
        ),
        targets = listOf(TargetPoint(id = "t_gold_1", order = 1, xPx = 540f, yPx = 1100f)),
        shortCode = "SG-1024",
        isPinned = true,
        tags = listOf("기본", "연타"),
        createdAtMs = 1_736_900_000_000L,
        lastRunAtMs = 1_736_903_600_000L,
        runCount = 24,
        totalClicks = 1_920L,
    )

    private fun fixedScenarioPreset(): ClickPreset = ClickPreset(
        id = "preset_golden_detail",
        name = "일일 출석 매크로",
        mode = ClickMode.SCENARIO,
        timing = ClickTimingConfig(
            intervalValue = 120L,
            intervalUnit = TimeUnitOption.MS,
            durationValue = 45L,
            durationUnit = TimeUnitOption.MS,
            repeatMode = RepeatMode.COUNT,
            repeatCount = 20,
        ),
        targets = emptyList(),
        scenarioSteps = listOf(
            ScenarioStep(
                id = "st_gold_1",
                order = 1,
                title = "메인 버튼 클릭",
                type = ScenarioStepType.SINGLE_TAP,
                xPx = 540f,
                yPx = 1280f,
                postDelayMs = 400L,
            ),
            ScenarioStep(
                id = "st_gold_2",
                order = 2,
                title = "보상 색상 대기",
                type = ScenarioStepType.COLOR_MATCH,
                xPx = 540f,
                yPx = 920f,
                targetColorHex = 0xFF6038FFL,
                colorTolerance = 20,
                detectTimeoutMs = 5_000L,
                onMatchJumpOrder = 3,
                postDelayMs = 300L,
            ),
            ScenarioStep(
                id = "st_gold_3",
                order = 3,
                title = "랜덤 딜레이",
                type = ScenarioStepType.DELAY_RANDOM,
                delayMinMs = 300L,
                delayMaxMs = 800L,
            ),
        ),
        shortCode = "SC-2048",
        isPinned = false,
        tags = listOf("게임", "출석"),
        createdAtMs = 1_736_890_000_000L,
        lastRunAtMs = 1_736_902_000_000L,
        runCount = 12,
        totalClicks = 480L,
    )

    private fun fixedSampleState(presets: List<ClickPreset>): AutoClickerDataState = AutoClickerDataState(
        singleConfig = ClickTimingConfig(intervalValue = 100L, intervalUnit = TimeUnitOption.MS),
        multiTargets = listOf(
            TargetPoint(id = "m_gold_1", order = 1, xPx = 360f, yPx = 980f),
            TargetPoint(id = "m_gold_2", order = 2, xPx = 700f, yPx = 1220f),
        ),
        scenarioSteps = fixedScenarioPreset().scenarioSteps,
        presets = presets,
    )

    private fun fixedExecutionRuns(): List<ExecutionRunRecord> = listOf(
        ExecutionRunRecord(
            id = "run_gold_1",
            presetId = "preset_golden_detail",
            presetName = "일일 출석 매크로",
            mode = ClickMode.SCENARIO,
            startedAtMs = 1_736_900_000_000L,
            endedAtMs = 1_736_900_045_000L,
            durationMs = 45_000L,
            totalClicks = 42L,
            completedCycles = 14L,
            stopReason = "반복 규칙 완료",
            dateKey = "2025-01-15",
        ),
        ExecutionRunRecord(
            id = "run_gold_2",
            presetId = "preset_golden_single",
            presetName = "빠른 연타 매크로",
            mode = ClickMode.SINGLE,
            startedAtMs = 1_736_896_000_000L,
            endedAtMs = 1_736_896_030_000L,
            durationMs = 30_000L,
            totalClicks = 300L,
            completedCycles = 300L,
            stopReason = "사용자 중지",
            dateKey = "2025-01-15",
        ),
    )

    companion object {
        private const val SNAPSHOT_DIR = "src/test/snapshots"
    }
}
