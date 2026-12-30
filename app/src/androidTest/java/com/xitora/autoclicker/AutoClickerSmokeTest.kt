package com.xitora.autoclicker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutoClickerSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun startupShowsOnboardingOrHome() {
        val skipText = composeRule.activity.getString(R.string.onboarding_skip)
        val settingsCd = composeRule.activity.getString(R.string.action_settings)

        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodesWithText(skipText).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithContentDescription(settingsCd).fetchSemanticsNodes().isNotEmpty()
        }

        val onboardingVisible = composeRule.onAllNodesWithText(skipText).fetchSemanticsNodes().isNotEmpty()
        val homeVisible = composeRule.onAllNodesWithContentDescription(settingsCd).fetchSemanticsNodes().isNotEmpty()
        assertTrue("Expected Onboarding or Home to be visible after startup", onboardingVisible || homeVisible)
    }

    @Test
    fun navigateTabsAcrossMainScaffold() {
        ensureOnHome()

        val presetsTab = composeRule.activity.getString(R.string.nav_presets)
        val historyTab = composeRule.activity.getString(R.string.nav_history)
        val toolsTab = composeRule.activity.getString(R.string.nav_tools)
        val homeTab = composeRule.activity.getString(R.string.nav_home)
        val historyHero = composeRule.activity.getString(R.string.history_hero_total_clicks)
        val toolsSubtitle = composeRule.activity.getString(R.string.main_subtitle_tools)
        val homeKpi = composeRule.activity.getString(R.string.home_kpi_active_presets)

        composeRule.onAllNodesWithText(presetsTab).onFirst().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(presetsTab).fetchSemanticsNodes().size >= 2
        }

        composeRule.onAllNodesWithText(historyTab).onFirst().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(historyHero).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(historyHero).assertIsDisplayed()

        composeRule.onAllNodesWithText(toolsTab).onFirst().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(toolsSubtitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(toolsSubtitle).assertIsDisplayed()

        composeRule.onAllNodesWithText(homeTab).onFirst().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(homeKpi).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(homeKpi).assertIsDisplayed()
    }

    @Test
    fun openSettingsScreenAndReturnCleanly() {
        ensureOnHome()

        val settingsCd = composeRule.activity.getString(R.string.action_settings)
        val themeSection = composeRule.activity.getString(R.string.settings_section_theme)
        val themeMode = composeRule.activity.getString(R.string.settings_theme_mode)

        composeRule.onNodeWithContentDescription(settingsCd).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(themeSection).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(themeMode).assertIsDisplayed()

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithContentDescription(settingsCd).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription(settingsCd).assertIsDisplayed()
    }

    private fun ensureOnHome() {
        val skipText = composeRule.activity.getString(R.string.onboarding_skip)
        val settingsCd = composeRule.activity.getString(R.string.action_settings)

        composeRule.waitUntil(timeoutMillis = 8_000L) {
            composeRule.onAllNodesWithText(skipText).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithContentDescription(settingsCd).fetchSemanticsNodes().isNotEmpty()
        }

        if (composeRule.onAllNodesWithText(skipText).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(skipText).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithContentDescription(settingsCd).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
