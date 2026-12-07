package com.jyotirmoyb.loan.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.jyotirmoyb.loan.MainActivity
import com.jyotirmoyb.loan.data.UserPreferences
import com.jyotirmoyb.loan.domain.LoanCatalog
import com.jyotirmoyb.loan.ui.screens.SettingsScreen
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DisplayScaleAndStartupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mainActivity_launchesWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
        controller.pause().stop().destroy()
    }

    @Test
    fun loanJBTheme_scalesDensityAndFontScaleIndependently() {
        var baseDensityValue = 0f
        var baseFontScaleValue = 0f
        var scaledDensityValue = 0f
        var scaledFontScaleValue = 0f

        composeRule.setContent {
            val base = LocalDensity.current
            baseDensityValue = base.density
            baseFontScaleValue = base.fontScale
            LoanJBTheme(fontScale = 1.10f, uiScale = 0.80f) {
                val inner = LocalDensity.current
                scaledDensityValue = inner.density
                scaledFontScaleValue = inner.fontScale
            }
        }

        assertEquals(baseDensityValue * 0.80f, scaledDensityValue, 0.001f)
        // Effective sp-to-px factor = density * fontScale = baseDensity * baseFontScale * 1.10f
        assertEquals(
            baseDensityValue * baseFontScaleValue * 1.10f,
            scaledDensityValue * scaledFontScaleValue,
            0.001f
        )
    }

    @Test
    fun settingsScreen_rendersDisplaySizeSlidersAndResetsScale() {
        var resetCalled = false

        composeRule.setContent {
            var fontScale by remember { mutableFloatStateOf(1.15f) }
            var uiScale by remember { mutableFloatStateOf(1.05f) }

            LoanJBTheme(fontScale = fontScale, uiScale = uiScale) {
                SettingsScreen(
                    preferences = UserPreferences(fontScale = fontScale, uiScale = uiScale),
                    catalog = LoanCatalog(),
                    serializeCatalog = { "{}" },
                    createEncryptedBackupJson = { Result.success("{}") },
                    onSetLanguage = {},
                    onSetRegion = {},
                    onSetCurrency = {},
                    onSetThemeMode = {},
                    onSetMonthlyIncome = {},
                    onSetTaxRegime = {},
                    onSetUserAge = {},
                    onSetRiskProfile = {},
                    onSaveCatalogObject = {},
                    onSaveCatalogRawJson = {},
                    onResetCatalogDefault = {},
                    onRestoreBackupJson = { _, _ -> },
                    onResetAllData = {},
                    onShowMessage = {},
                    onSetFontScale = { fontScale = it },
                    onSetUiScale = { uiScale = it },
                    onResetDisplayScale = {
                        resetCalled = true
                        fontScale = UserPreferences.DEFAULT_FONT_SCALE
                        uiScale = UserPreferences.DEFAULT_UI_SCALE
                    }
                )
            }
        }

        composeRule.onNodeWithTag("settings_display_size_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_font_scale_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_ui_scale_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_reset_display_size_btn").performClick()

        assertEquals(true, resetCalled)
    }
}
