package com.jyotirmoyb.loan.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin helper for loan analytical insights extracted from [LoanCalculationEngine]:
 * - Floating rate sensitivity (±1% / ±2% shifts)
 * - Flat vs reducing rate comparison & effective annual rate (EAR)
 * - Balance transfer savings & break-even calculation
 * - Top-up blended EMI calculation
 * - India Old Regime tax benefit estimate (Home Sec 24(b)+80C, Education Sec 80E)
 */
internal object LoanInsightsCalculator {

    private val SENSITIVITY_DELTAS = listOf(-2.0, -1.0, 0.0, 1.0, 2.0)

    fun buildSensitivityTable(principal: Double, baseRate: Double, tenureMonths: Int): List<RateSensitivityRow> {
        val months = max(1, tenureMonths)
        val baseEmi = LoanCalculationEngine.standardEmi(principal, max(0.0, baseRate), months)
        val baseInterest = MoneyMath.roundPaise(max(0.0, baseEmi * months - principal))

        return SENSITIVITY_DELTAS.map { delta ->
            val effectiveRate = MoneyMath.roundPaise(max(0.0, baseRate + delta))
            val emi = LoanCalculationEngine.standardEmi(principal, effectiveRate, months)
            val totalInterest = MoneyMath.roundPaise(max(0.0, emi * months - principal))
            val interestDiff = MoneyMath.roundPaise(totalInterest - baseInterest)
            RateSensitivityRow(
                deltaPercent = delta,
                effectiveRate = effectiveRate,
                monthlyEmi = emi,
                totalInterest = totalInterest,
                interestDiff = interestDiff
            )
        }
    }

    fun calculateFlatVsReducing(principal: Double, quotedAnnualRate: Double, tenureMonths: Int): FlatVsReducingComparison {
        val months = max(1, tenureMonths)
        val safePrincipal = max(0.0, principal)
        val safeRate = max(0.0, quotedAnnualRate)
        val years = months / 12.0

        val flatTotalInterest = MoneyMath.roundPaise(safePrincipal * (safeRate / 100.0) * years)
        val flatMonthlyEmi = MoneyMath.roundPaise((safePrincipal + flatTotalInterest) / months)

        val reducingMonthlyEmi = LoanCalculationEngine.standardEmi(safePrincipal, safeRate, months)
        val reducingTotalInterest = MoneyMath.roundPaise(max(0.0, reducingMonthlyEmi * months - safePrincipal))
        val extraInterestCost = MoneyMath.roundPaise(max(0.0, flatTotalInterest - reducingTotalInterest))
        val ear = solveReducingAnnualRate(safePrincipal, flatMonthlyEmi, months)

        return FlatVsReducingComparison(
            quotedRate = safeRate,
            flatMonthlyEmi = flatMonthlyEmi,
            reducingMonthlyEmi = reducingMonthlyEmi,
            flatTotalInterest = flatTotalInterest,
            reducingTotalInterest = reducingTotalInterest,
            extraInterestCost = extraInterestCost,
            effectiveAnnualRatePercent = ear
        )
    }

    private fun solveReducingAnnualRate(principal: Double, targetEmi: Double, tenureMonths: Int): Double {
        if (principal <= 0.0 || tenureMonths <= 0) return 0.0
        val zeroRateEmi = principal / tenureMonths
        if (targetEmi <= zeroRateEmi + 0.005) return 0.0

        var low = 0.0
        var high = 200.0
        repeat(60) {
            val mid = (low + high) / 2.0
            val emi = LoanCalculationEngine.standardEmi(principal, mid, tenureMonths)
            if (emi < targetEmi) {
                low = mid
            } else {
                high = mid
            }
        }
        return MoneyMath.roundPaise((low + high) / 2.0)
    }

    fun calculateBalanceTransfer(bt: BalanceTransferInput): BalanceTransferResult {
        val months = max(1, bt.remainingMonths)
        val principal = max(0.0, bt.currentOutstanding)
        val currentEmi = LoanCalculationEngine.standardEmi(principal, max(0.0, bt.currentAnnualRate), months)
        val newEmi = LoanCalculationEngine.standardEmi(principal, max(0.0, bt.newAnnualRate), months)
        val monthlySavings = MoneyMath.roundPaise(currentEmi - newEmi)

        val currentRemainingInterest = MoneyMath.roundPaise(max(0.0, currentEmi * months - principal))
        val newTotalInterest = MoneyMath.roundPaise(max(0.0, newEmi * months - principal))
        val fees = MoneyMath.roundPaise(max(0.0, bt.transferFees))
        val netSavings = MoneyMath.roundPaise((currentRemainingInterest - newTotalInterest) - fees)

        val breakEvenMonth = if (monthlySavings > 0.0 && netSavings > 0.0) {
            val computed = if (fees <= 0.0) 1 else ceil(fees / monthlySavings).toInt().coerceAtLeast(1)
            if (computed <= months) computed else null
        } else {
            null
        }

        return BalanceTransferResult(
            currentEmi = currentEmi,
            newEmi = newEmi,
            monthlySavings = monthlySavings,
            currentRemainingInterest = currentRemainingInterest,
            newTotalInterest = newTotalInterest,
            transferFees = fees,
            netSavings = netSavings,
            breakEvenMonth = breakEvenMonth
        )
    }

    fun calculateTopUp(tu: TopUpInput): TopUpResult {
        val existingMonths = max(1, tu.existingRemainingMonths)
        val topUpMonths = max(1, tu.topUpTenureMonths)
        val existingPrincipal = max(0.0, tu.existingOutstanding)
        val topUpPrincipal = max(0.0, tu.topUpAmount)

        val existingEmi = LoanCalculationEngine.standardEmi(existingPrincipal, max(0.0, tu.existingAnnualRate), existingMonths)
        val topUpEmi = LoanCalculationEngine.standardEmi(topUpPrincipal, max(0.0, tu.topUpAnnualRate), topUpMonths)
        val blendedEmi = MoneyMath.roundPaise(existingEmi + topUpEmi)

        val existingInterest = max(0.0, existingEmi * existingMonths - existingPrincipal)
        val topUpInterest = max(0.0, topUpEmi * topUpMonths - topUpPrincipal)

        return TopUpResult(
            existingEmi = existingEmi,
            topUpEmi = topUpEmi,
            blendedEmi = blendedEmi,
            combinedPrincipal = MoneyMath.roundPaise(existingPrincipal + topUpPrincipal),
            combinedTotalInterest = MoneyMath.roundPaise(existingInterest + topUpInterest)
        )
    }

    fun calculateTaxBenefit(input: CalculationInput, yearly: List<YearlySummary>): TaxBenefitSummary? {
        if (yearly.isEmpty()) return null
        val bracketRate = input.taxBracketPercent.coerceIn(0.0, 50.0) / 100.0
        if (bracketRate <= 0.0) return null

        return when (input.categoryId) {
            "home" -> {
                val cap24b = max(0.0, input.section24bCap)
                val cap80c = max(0.0, input.section80cCap)
                val firstYear = yearly.first()
                val firstYearInt = MoneyMath.roundPaise(min(firstYear.interestPaid, cap24b))
                val firstYearPrin = MoneyMath.roundPaise(min(firstYear.principalPaid, cap80c))
                val annualSaved = MoneyMath.roundPaise((firstYearInt + firstYearPrin) * bracketRate)
                val totalEligible = yearly.sumOf { y ->
                    min(y.interestPaid, cap24b) + min(y.principalPaid, cap80c)
                }
                val totalSaved = MoneyMath.roundPaise(totalEligible * bracketRate)
                TaxBenefitSummary(
                    sectionTitle = "Home Loan Tax Benefit (Sec 24(b) & 80C)",
                    firstYearInterestEligible = firstYearInt,
                    firstYearPrincipalEligible = firstYearPrin,
                    estimatedAnnualTaxSaved = annualSaved,
                    estimatedTotalTaxSaved = totalSaved,
                    notes = "Old Tax Regime estimate using Sec 24(b) interest cap and Sec 80C principal cap."
                )
            }

            "education" -> {
                val maxYears = max(1, input.section80eMaxYears)
                val eligibleYears = yearly.filter { it.interestPaid > 0.0 }.take(maxYears)
                val firstYearInt = MoneyMath.roundPaise(eligibleYears.firstOrNull()?.interestPaid ?: 0.0)
                val annualSaved = MoneyMath.roundPaise(firstYearInt * bracketRate)
                val totalSaved = MoneyMath.roundPaise(eligibleYears.sumOf { it.interestPaid } * bracketRate)
                TaxBenefitSummary(
                    sectionTitle = "Education Loan Tax Benefit (Sec 80E)",
                    firstYearInterestEligible = firstYearInt,
                    firstYearPrincipalEligible = 0.0,
                    estimatedAnnualTaxSaved = annualSaved,
                    estimatedTotalTaxSaved = totalSaved,
                    notes = "Old Tax Regime estimate: 100% interest deductible under Sec 80E for up to $maxYears years."
                )
            }

            else -> null
        }
    }
}
