package com.jyotirmoyb.loan.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.jyotirmoyb.loan.data.SavedLoanEntity
import com.jyotirmoyb.loan.domain.CalculationInput
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.LoanCalculationEngine
import com.jyotirmoyb.loan.features.emi.EmiInputScreen
import com.jyotirmoyb.loan.features.emi.EmiUiState
import com.jyotirmoyb.loan.features.emi.results.EmiResultsScreen
import com.jyotirmoyb.loan.features.emi.results.GraphTab
import com.jyotirmoyb.loan.ui.screens.TrackedLoanDetailScreen
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme
import com.jyotirmoyb.loan.viewmodel.TrackedLoanSummary
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoanDecisionAnalyticsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emiInputScreen_displaysLiveAffordabilityFoirMeterWhenIncomeSet() {
        val input = CalculationInput(
            categoryId = "home",
            principal = 3_000_000.0,
            annualRate = 8.5,
            tenureMonths = 240
        )
        val result = LoanCalculationEngine.calculate(input)

        composeRule.setContent {
            LoanJBTheme {
                EmiInputScreen(
                    uiState = EmiUiState(
                        input = input,
                        result = result,
                        currency = CurrencyCode.INR,
                        monthlyIncome = 100_000.0,
                        existingActiveMonthlyEmi = 12_000.0
                    ),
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
        }

        composeRule.onNodeWithTag("emi_input_list")
            .performScrollToNode(hasTestTag("emi_affordability_foir_card"))
        composeRule.onNodeWithTag("emi_affordability_foir_card").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_foir_status_label").assertIsDisplayed()
    }

    @Test
    fun emiResultsScreen_showsEffectiveAprBadgeAndPrepayVsSipComparison() {
        val input = CalculationInput(
            categoryId = "home",
            principal = 2_800_000.0,
            annualRate = 8.5,
            tenureMonths = 180,
            processingFeePercent = 1.0,
            gstOnFeesEnabled = true
        )
        val result = LoanCalculationEngine.calculate(input)

        composeRule.setContent {
            LoanJBTheme {
                EmiResultsScreen(
                    uiState = EmiUiState(
                        input = input,
                        result = result,
                        currency = CurrencyCode.INR
                    ),
                    shareSummaryText = { "Summary" },
                    onBack = {},
                    onSaveLoan = { _, _, _, _, _, _ -> },
                    onAddToCompare = {},
                    onShowMessage = {}
                )
            }
        }

        // True Effective APR badge visible in Summary Header Card
        composeRule.onNodeWithTag("results_eff_apr_badge").assertIsDisplayed()

        // Expand What-If Prepayment and select ₹5,000/mo -> Prepay vs SIP card appears
        composeRule.onNodeWithTag("results_whatif_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_whatif_preset_5000").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_prepay_vs_sip_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("results_prepay_vs_sip_verdict").performScrollTo().assertIsDisplayed()

        // Switching SIP expected return chip updates cleanly
        composeRule.onNodeWithTag("results_sip_rate_14").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_prepay_vs_sip_verdict").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun graphTab_displaysMilestonesAprBreakdownAndInteractiveRbiStressTest() {
        val input = CalculationInput(
            categoryId = "home",
            principal = 3_000_000.0,
            annualRate = 8.5,
            tenureMonths = 240,
            processingFeePercent = 0.5,
            gstOnFeesEnabled = true
        )
        val result = LoanCalculationEngine.calculate(input)

        composeRule.setContent {
            LoanJBTheme {
                GraphTab(
                    input = input,
                    result = result,
                    currency = CurrencyCode.INR
                )
            }
        }

        composeRule.onNodeWithTag("results_graph_list")
            .performScrollToNode(hasTestTag("results_milestones_card"))
        composeRule.onNodeWithTag("results_milestones_card").assertIsDisplayed()
        composeRule.onNodeWithTag("results_crossover_callout").assertIsDisplayed()

        composeRule.onNodeWithTag("results_graph_list")
            .performScrollToNode(hasTestTag("results_apr_breakdown_card"))
        composeRule.onNodeWithTag("results_apr_breakdown_card").assertIsDisplayed()

        composeRule.onNodeWithTag("results_graph_list")
            .performScrollToNode(hasTestTag("results_rbi_stress_card"))
        composeRule.onNodeWithTag("results_rbi_stress_card").assertIsDisplayed()
        composeRule.onNodeWithTag("results_rbi_delta_100").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_rbi_option_a").assertIsDisplayed()
        composeRule.onNodeWithTag("results_rbi_option_b").assertIsDisplayed()
        composeRule.onNodeWithTag("results_rbi_delta_150").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_rbi_option_a").assertIsDisplayed()
    }

    @Test
    fun trackedLoanDetailScreen_displaysLiveProgressAndCurrentFyTaxSummaryCard() {
        val input = CalculationInput(
            categoryId = "home",
            principal = 2_500_000.0,
            annualRate = 8.4,
            tenureMonths = 180,
            startYear = 2025,
            startMonth = 4,
            startDay = 1,
            emiDayOfMonth = 5
        )
        val result = LoanCalculationEngine.calculate(input)
        val entity = SavedLoanEntity(
            id = 7L,
            nickname = "SBI MaxGain Home",
            lender = "SBI",
            categoryId = "home",
            categoryName = "Home Loan",
            variantSummary = "Floating",
            inputJson = "{}",
            emiDayOfMonth = 5
        )
        val summary = TrackedLoanSummary(
            entity = entity,
            input = input,
            result = result,
            paidMonthNumbers = setOf(1, 2, 3),
            completedChecklist = emptySet(),
            nextDueMonthNumber = 4,
            nextDueDateLabel = "05 Jul 2025",
            nextDueYear = 2025,
            nextDueMonth = 7,
            emiDayOfMonth = 5,
            autoDebitNach = true,
            outstandingPrincipal = result.schedule[2].closingBalance,
            totalPaidSoFar = result.monthlyEmi * 3.0,
            progressFraction = 3f / 180f,
            checklistItems = listOf("Collect NOC")
        )

        composeRule.setContent {
            LoanJBTheme {
                TrackedLoanDetailScreen(
                    loan = summary,
                    currency = CurrencyCode.INR,
                    onBack = {},
                    onToggleEmiPaid = {},
                    onLogPrepayment = { _, _, _ -> },
                    onLogRateChange = { _, _ -> },
                    onToggleAutoDebitNach = {},
                    onUpdateEmiDay = {},
                    onToggleReminder = { _, _ -> },
                    onToggleChecklist = {},
                    onAddToCompare = {},
                    onDelete = {},
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithTag("loan_detail_fy_tax_card").assertIsDisplayed()
        composeRule.onNodeWithText("SEC 80C / 24(b)", substring = true).assertIsDisplayed()
    }
}
