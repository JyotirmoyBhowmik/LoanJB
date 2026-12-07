package com.jyotirmoyb.loan.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.jyotirmoyb.loan.domain.CalculationInput
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.LoanCalculationEngine
import com.jyotirmoyb.loan.features.CalculatorRegistry
import com.jyotirmoyb.loan.features.datarates.DataRatesScreen
import com.jyotirmoyb.loan.features.datarates.DataRatesUiState
import com.jyotirmoyb.loan.features.emi.EmiInputScreen
import com.jyotirmoyb.loan.features.emi.EmiUiState
import com.jyotirmoyb.loan.features.emi.results.EmiResultsScreen
import com.jyotirmoyb.loan.features.hub.HubScreen
import com.jyotirmoyb.loan.features.hub.HubUiState
import com.jyotirmoyb.loan.navigation.AppRoute
import com.jyotirmoyb.loan.navigation.DeepLinkResolver
import com.jyotirmoyb.loan.ui.components.BalanceOverTimeLineChart
import com.jyotirmoyb.loan.ui.components.PrincipalInterestDonutChart
import com.jyotirmoyb.loan.ui.theme.AppThemeMode
import com.jyotirmoyb.loan.ui.theme.DarkColors
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme
import com.jyotirmoyb.loan.util.PlayStoreIntegrationManager
import com.jyotirmoyb.loan.util.ResultCardExporter
import java.io.File
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityAndFontScale200Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `Hub, EMI, Results, and Data & Rates screens render cleanly at 200 percent font scale`() {
        val sampleInput = CalculationInput(
            categoryId = "home",
            principal = 28_00_000.0,
            annualRate = 8.50,
            tenureMonths = 120
        )
        val sampleResult = LoanCalculationEngine.calculate(sampleInput)

        var activeScreen by androidx.compose.runtime.mutableIntStateOf(0)

        composeTestRule.setContent {
            when (activeScreen) {
                0 -> LoanJBTheme(themeMode = AppThemeMode.LIGHT, fontScale = 2.0f) {
                    HubScreen(
                        uiState = HubUiState(
                            reviewDueCount = 2
                        ),
                        onSearchQueryChange = {},
                        onClearSearch = {},
                        onModuleClick = {},
                        onOpenSavedLoans = {},
                        onOpenLoanGuide = {},
                        onOpenDataAndRates = {}
                    )
                }
                1 -> LoanJBTheme(themeMode = AppThemeMode.LIGHT, fontScale = 2.0f) {
                    EmiInputScreen(
                        uiState = EmiUiState(input = sampleInput, result = sampleResult),
                        onSelectCategory = {},
                        onSelectVariant = { _, _, _ -> },
                        onUpdateInput = {},
                        onSetTenureUnit = {},
                        onStartDateToday = {},
                        onStartDateSelected = { _, _, _ -> },
                        onEmiDayOfMonthChange = {},
                        onProRataToggle = {},
                        onResetRateDefault = {},
                        onApplyRepoScenario = {},
                        onSelectEmiMode = {},
                        onToggleMoratorium = {},
                        onCalculateClick = {}
                    )
                }
                2 -> LoanJBTheme(themeMode = AppThemeMode.DARK, fontScale = 2.0f) {
                    EmiResultsScreen(
                        uiState = EmiUiState(input = sampleInput, result = sampleResult),
                        shareSummaryText = { "Summary" },
                        onBack = {},
                        onSaveLoan = { _, _, _, _, _, _ -> },
                        onAddToCompare = {},
                        onShowMessage = {}
                    )
                }
                else -> LoanJBTheme(themeMode = AppThemeMode.LIGHT, fontScale = 2.0f) {
                    DataRatesScreen(
                        uiState = DataRatesUiState(reviewDueCount = 1),
                        onSelectCategory = {},
                        onToggleOnlineData = {},
                        onRefreshNow = {},
                        onSaveOverride = { _, _, _, _ -> },
                        onResetItem = {},
                        onResetAllOverrides = {},
                        exportOverridesJson = { "{}" },
                        onImportOverridesJson = {},
                        onShowMessage = {}
                    )
                }
            }
        }

        // 1. Hub Screen at 200% font scale
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hub_review_due_banner").assertIsDisplayed()

        // 2. EMI Input Screen at 200% font scale (verifying amount-in-words label is displayed)
        composeTestRule.runOnIdle { activeScreen = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("emi_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("amount_in_words_label").assertIsDisplayed()

        // 3. EMI Results Screen at 200% font scale
        composeTestRule.runOnIdle { activeScreen = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("results_summary_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("results_share_image_btn").assertIsDisplayed()

        // 4. Data & Rates Screen at 200% font scale
        composeTestRule.runOnIdle { activeScreen = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("data_rates_screen").assertIsDisplayed()
    }

    @Test
    fun `TalkBack chart summaries expose spoken contentDescription semantics`() {
        val sampleInput = CalculationInput(
            categoryId = "home",
            principal = 30_00_000.0,
            annualRate = 8.5,
            tenureMonths = 60
        )
        val result = LoanCalculationEngine.calculate(sampleInput)

        composeTestRule.setContent {
            LoanJBTheme {
                PrincipalInterestDonutChart(
                    principal = result.totalPrincipal,
                    interest = result.totalInterest,
                    fees = 0.0,
                    currency = CurrencyCode.INR
                )
                BalanceOverTimeLineChart(
                    yearlySummaries = result.yearlySummaries,
                    startingBalance = result.totalPrincipal,
                    currency = CurrencyCode.INR
                )
            }
        }

        composeTestRule.onNodeWithTag("chart_donut_principal_interest")
            .assertContentDescriptionContains("Principal versus interest breakdown chart", substring = true)
        composeTestRule.onNodeWithTag("chart_line_balance_trajectory")
            .assertContentDescriptionContains("Balance trajectory chart", substring = true)
    }

    @Test
    fun `Dark mode palette meets WCAG AA 4_5 to 1 contrast ratio`() {
        fun contrastRatio(fg: Color, bg: Color): Double {
            val l1 = fg.luminance().toDouble()
            val l2 = bg.luminance().toDouble()
            val brightest = max(l1, l2)
            val darkest = min(l1, l2)
            return (brightest + 0.05) / (darkest + 0.05)
        }

        assertTrue(
            "Dark background vs onBackground contrast must be >= 4.5",
            contrastRatio(DarkColors.onBackground, DarkColors.background) >= 4.5
        )
        assertTrue(
            "Dark surface vs onSurface contrast must be >= 4.5",
            contrastRatio(DarkColors.onSurface, DarkColors.surface) >= 4.5
        )
        assertTrue(
            "Dark primary vs onPrimary contrast must be >= 4.5",
            contrastRatio(DarkColors.primary, DarkColors.onPrimary) >= 4.5
        )
    }

    @Test
    fun `DeepLinkResolver maps loanjb calculator URIs and PlayStoreIntegrationManager enforces 3rd calc and 90-day rules`() {
        assertEquals(AppRoute.EmiCalculator.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/loan_emi"))
        assertEquals(AppRoute.MfSip.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/sip"))
        assertEquals(AppRoute.IncomeTax.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/income_tax"))
        assertEquals(AppRoute.LoanComparison.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/loan_comparison"))
        assertEquals(AppRoute.PrepayVsSip.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/prepay_vs_sip"))
        assertEquals(AppRoute.RentVsBuy.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/rent_vs_buy"))
        assertEquals(AppRoute.HomeLoanTco.route, DeepLinkResolver.resolveUriToRoute("loanjb://calculator/home_loan_tco"))

        val now = 1_800_000_000_000L
        assertFalse(PlayStoreIntegrationManager.shouldPromptInAppReview(3, 0L, now, isDebugBuild = true))
        assertFalse(PlayStoreIntegrationManager.shouldPromptInAppReview(2, 0L, now, isDebugBuild = false))
        assertTrue(PlayStoreIntegrationManager.shouldPromptInAppReview(3, 0L, now, isDebugBuild = false))
        assertFalse(
            PlayStoreIntegrationManager.shouldPromptInAppReview(
                savedCalcCount = 4,
                lastPromptMillis = now - (30L * 24L * 3600L * 1000L),
                nowMillis = now,
                isDebugBuild = false
            )
        )
        assertTrue(
            PlayStoreIntegrationManager.shouldPromptInAppReview(
                savedCalcCount = 4,
                lastPromptMillis = now - (91L * 24L * 3600L * 1000L),
                nowMillis = now,
                isDebugBuild = false
            )
        )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pngFile = File(context.cacheDir, "test_result_card.png")
        val pdfFile = File(context.cacheDir, "test_result_card.pdf")
        ResultCardExporter.writeResultCardPng(
            context = context,
            file = pngFile,
            title = "Prepay vs SIP",
            subtitle = "Interest saved vs post-tax SIP",
            metrics = listOf("Interest Saved" to "₹12,40,000", "Post-Tax SIP" to "₹18,90,000")
        )
        ResultCardExporter.writeResultCardPdf(
            context = context,
            file = pdfFile,
            title = "Prepay vs SIP",
            subtitle = "Interest saved vs post-tax SIP",
            metrics = listOf("Interest Saved" to "₹12,40,000", "Post-Tax SIP" to "₹18,90,000")
        )
        assertTrue(pngFile.exists() && pngFile.length() > 100L)
        assertTrue(pdfFile.exists() && pdfFile.length() > 100L)
    }
}
