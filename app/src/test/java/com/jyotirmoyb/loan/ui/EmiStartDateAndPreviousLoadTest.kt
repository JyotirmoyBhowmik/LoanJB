package com.jyotirmoyb.loan.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.jyotirmoyb.loan.data.SavedLoanEntity
import com.jyotirmoyb.loan.domain.CalculationInput
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.LoanCalculationEngine
import com.jyotirmoyb.loan.domain.PrepaymentRule
import com.jyotirmoyb.loan.features.emi.EmiInputScreen
import com.jyotirmoyb.loan.features.emi.EmiUiState
import com.jyotirmoyb.loan.features.emi.StartDateRow
import com.jyotirmoyb.loan.features.emi.results.EmiResultsScreen
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmiStartDateAndPreviousLoadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startDateRow_formatsDateDdMmmYyyyProperly_andEditsEmiDayWithoutStickingTo31() {
        var latestDay = 5

        composeRule.setContent {
            LoanJBTheme {
                var day by remember { mutableIntStateOf(5) }
                StartDateRow(
                    year = 2026,
                    monthOneBased = 12,
                    day = 8,
                    emiDayOfMonth = day,
                    onTodayClick = {},
                    onDateSelected = { _, _, _ -> },
                    onEmiDayOfMonthChange = {
                        day = it
                        latestDay = it
                    }
                )
            }
        }

        // Start Date displays "08 Dec 2026", NOT swapped "31 Dec 8"
        composeRule.onNodeWithTag("emi_start_date_text").assertTextContains("08 Dec 2026")

        // Preset chip 1 displays "1st", not "1th"
        composeRule.onNodeWithTag("emi_day_chip_1").assertTextContains("1st")

        // Clearing "5" and typing "15" sets 15 without snapping to 31
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextClearance()
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextInput("15")
        composeRule.waitForIdle()
        assertEquals(15, latestDay)
        composeRule.onNodeWithTag("emi_day_of_month_input").assertTextContains("15")

        // Typing an out-of-range value like "99" is ignored instead of mutating to 31
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextClearance()
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextInput("99")
        composeRule.waitForIdle()
        assertEquals(15, latestDay)

        // Increment stepper increases day cleanly and shows shorter-month note above 28
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextClearance()
        composeRule.onNodeWithTag("emi_day_of_month_input").performTextInput("28")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emi_day_inc_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(29, latestDay)
        composeRule.onNodeWithTag("emi_day_short_month_hint").assertIsDisplayed()
    }

    @Test
    fun reverseEmiFormula_roundTripsWithStandardEmi() {
        val emi = LoanCalculationEngine.standardEmi(2_500_000.0, 8.5, 240)
        val principalBack = LoanCalculationEngine.principalForTargetEmi(emi, 8.5, 240)
        assertTrue(
            "Expected principal near 25,00,000, got $principalBack",
            abs(principalBack - 2_500_000.0) < 200.0
        )
        assertEquals(120_000.0, LoanCalculationEngine.principalForTargetEmi(10_000.0, 0.0, 12), 0.01)
        assertEquals(0.0, LoanCalculationEngine.principalForTargetEmi(0.0, 8.5, 120), 0.01)
    }

    @Test
    fun emiInputScreen_presetsReverseModeResetSavedLoansAndStickyBarWork() {
        var loadedLoan: SavedLoanEntity? = null
        var resetClicked = false
        var scheduleClicked = false
        val saved = SavedLoanEntity(
            id = 42L,
            nickname = "HDFC Home 2026",
            lender = "HDFC Bank",
            categoryId = "home",
            categoryName = "Home Loan",
            variantSummary = "Floating",
            inputJson = "{}",
            emiDayOfMonth = 10
        )

        composeRule.setContent {
            LoanJBTheme {
                var input by remember {
                    mutableStateOf(
                        CalculationInput(principal = 2_500_000.0, annualRate = 8.4, tenureMonths = 120)
                    )
                }
                var reverseMode by remember { mutableStateOf(false) }
                var budget by remember { mutableStateOf(40_000.0) }
                val res = remember(input) { LoanCalculationEngine.calculate(input) }

                EmiInputScreen(
                    uiState = EmiUiState(
                        input = input,
                        result = res,
                        currency = CurrencyCode.INR,
                        savedLoans = listOf(saved),
                        reverseEmiMode = reverseMode,
                        targetMonthlyEmiBudget = budget
                    ),
                    onSelectCategory = {},
                    onSelectVariant = { _, _, _ -> },
                    onUpdateInput = { transform -> input = transform(input) },
                    onSetTenureUnit = {},
                    onStartDateToday = {},
                    onStartDateSelected = { _, _, _ -> },
                    onEmiDayOfMonthChange = {},
                    onProRataToggle = {},
                    onResetRateDefault = {},
                    onApplyRepoScenario = {},
                    onSelectEmiMode = {},
                    onToggleMoratorium = {},
                    onCalculateClick = { scheduleClicked = true },
                    onLoadSavedLoan = { loadedLoan = it },
                    onSetReverseEmiMode = { reverseMode = it },
                    onTargetMonthlyEmiChange = {
                        budget = it
                        val p = LoanCalculationEngine.principalForTargetEmi(it, input.annualRate, input.tenureMonths)
                        input = input.copy(principal = p)
                    },
                    onResetCalculator = { resetClicked = true }
                )
            }
        }

        // Saved loan chip loads cleanly
        composeRule.onNodeWithTag("emi_saved_loans_row").assertIsDisplayed()
        composeRule.onNodeWithText("HDFC Home 2026").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_load_saved_loan_42").performClick()
        composeRule.waitForIdle()
        assertEquals(42L, loadedLoan?.id)

        // Amount quick preset chip works
        composeRule.onNodeWithTag("emi_amount_preset_5000000").performClick()
        composeRule.waitForIdle()

        // Reverse EMI Budget mode toggle & Reset button work cleanly
        composeRule.onNodeWithTag("emi_mode_by_budget_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emi_reverse_max_principal").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_reset_all_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(resetClicked)

        // Switch back to Loan Amount mode, scroll to Tenure presets, verify sticky live bar appears & launches schedule
        composeRule.onNodeWithTag("emi_mode_by_amount_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emi_input_list")
            .performScrollToNode(hasTestTag("emi_tenure_preset_180"))
        composeRule.onNodeWithTag("emi_tenure_preset_180").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emi_sticky_summary_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("emi_sticky_schedule_btn").performClick()
        composeRule.waitForIdle()
        assertTrue(scheduleClicked)
    }

    @Test
    fun emiResultsScreen_whatIfPrepaymentSimulatorComputesAndAppliesRule() {
        var appliedRule: PrepaymentRule? = null
        val input = CalculationInput(
            categoryId = "home",
            principal = 2_800_000.0,
            annualRate = 8.5,
            tenureMonths = 120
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
                    onShowMessage = {},
                    onApplyWhatIfPrepayment = { appliedRule = it }
                )
            }
        }

        composeRule.onNodeWithTag("results_whatif_header").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_whatif_preset_5000").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_whatif_savings_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("results_whatif_extra_emi_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_whatif_savings_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("results_whatif_apply_btn").performClick()
        composeRule.waitForIdle()

        assertNotNull(appliedRule)
        assertEquals(12, appliedRule?.intervalMonths)
    }
}
