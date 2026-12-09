package com.jyotirmoyb.loan.domain

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class PrepayVsSipWinner {
    PREPAY,
    SIP,
    TIE
}

data class PrepayVsSipComparison(
    val monthlyExtraAmount: Double,
    val expectedSipReturnPercent: Double,
    val ltcgTaxRatePercent: Double,
    val comparisonMonths: Int,
    val totalExtraInvested: Double,
    val prepayInterestSaved: Double,
    val prepayMonthsSaved: Int,
    val sipGrossCorpus: Double,
    val sipGrossGain: Double,
    val sipEstimatedTax: Double,
    val sipNetGain: Double,
    val netAdvantageAmount: Double,
    val winner: PrepayVsSipWinner
)

data class EffectiveAprSummary(
    val nominalRatePercent: Double,
    val effectiveAprPercent: Double,
    val aprSpreadPercent: Double,
    val upfrontChargesTotal: Double,
    val netDisbursedAmount: Double
)

enum class AffordabilityStatus {
    NO_INCOME,
    SAFE,
    STRETCHED,
    RISKY
}

data class AffordabilityFoirSummary(
    val monthlyIncome: Double,
    val existingMonthlyEmi: Double,
    val proposedMonthlyEmi: Double,
    val combinedMonthlyEmi: Double,
    val proposedPercent: Double,
    val combinedFoirPercent: Double,
    val status: AffordabilityStatus
)

data class DebtMilestone(
    val percentPaid: Int,
    val monthNumber: Int,
    val monthLabel: String
)

data class LoanMilestonesSummary(
    val crossoverMonthNumber: Int?,
    val crossoverMonthLabel: String?,
    val milestones: List<DebtMilestone>
)

data class RbiRateHikeStressResult(
    val deltaPercent: Double,
    val startAfterMonth: Int,
    val baseAnnualRate: Double,
    val shockedAnnualRate: Double,
    val baseMonthlyEmi: Double,
    val shockedMonthlyEmi: Double,
    val emiIncreaseAmount: Double,
    val extraInterestHigherEmiOption: Double,
    val extraMonthsLongerTenureOption: Int,
    val extraInterestLongerTenureOption: Double,
    val isNegativeAmortization: Boolean
)

data class FyTaxCertificateSummary(
    val fyLabel: String,
    val fyStartYear: Int,
    val fyPrincipalPaid: Double,
    val fyInterestPaid: Double,
    val fyTotalPaid: Double,
    val fyInstallmentsCount: Int,
    val scheduledElapsedEmis: Int,
    val totalScheduledEmis: Int,
    val estimatedRemainingPrincipalToday: Double
)

/**
 * Pure domain analytics engine powering:
 * 1. Prepay Loan vs. Invest in SIP arbitrage (with India LTCG tax adjustment)
 * 2. True Effective APR (IRR accounting for processing fee, GST, insurance & pro-rata interest)
 * 3. Live Affordability / FOIR gauge against user's monthly income & existing loans
 * 4. Principal-overtakes-Interest crossover month & 25% / 50% / 75% debt-free milestones
 * 5. RBI floating-rate hike stress test (Higher EMI vs. Longer Tenure per RBI reset guidelines)
 * 6. Saved-loan auto-progress by date & Current Indian FY (Apr–Mar) tax certificate estimate
 */
object LoanDecisionAnalyticsEngine {

    private const val INDIA_LTCG_EXEMPTION_INR = 125_000.0
    private const val DEFAULT_LTCG_TAX_PERCENT = 12.5

    fun comparePrepayVsSip(
        monthlyExtraAmount: Double,
        prepayInterestSaved: Double,
        prepayMonthsSaved: Int,
        comparisonMonths: Int,
        expectedSipReturnPercent: Double = 12.0,
        ltcgTaxRatePercent: Double = DEFAULT_LTCG_TAX_PERCENT,
        ltcgExemptionAmount: Double = INDIA_LTCG_EXEMPTION_INR
    ): PrepayVsSipComparison {
        val safeExtra = max(0.0, monthlyExtraAmount)
        val months = max(1, comparisonMonths)
        val totalInvested = MoneyMath.roundPaise(safeExtra * months)
        val monthlyRate = max(0.0, expectedSipReturnPercent) / 1200.0

        // Standard beginning-of-month SIP future value over the exact same loan tenure
        val grossCorpus = if (safeExtra <= 0.0) {
            0.0
        } else if (monthlyRate <= 0.0) {
            totalInvested
        } else {
            val factor = ((1.0 + monthlyRate).pow(months) - 1.0) / monthlyRate
            MoneyMath.roundPaise(safeExtra * factor * (1.0 + monthlyRate))
        }

        val grossGain = MoneyMath.roundPaise(max(0.0, grossCorpus - totalInvested))
        val taxableGain = max(0.0, grossGain - max(0.0, ltcgExemptionAmount))
        val estimatedTax = MoneyMath.roundPaise(taxableGain * (ltcgTaxRatePercent.coerceIn(0.0, 50.0) / 100.0))
        val netSipGain = MoneyMath.roundPaise(max(0.0, grossGain - estimatedTax))
        val cleanInterestSaved = MoneyMath.roundPaise(max(0.0, prepayInterestSaved))

        val diff = MoneyMath.roundPaise(abs(netSipGain - cleanInterestSaved))
        val winner = when {
            diff < 500.0 -> PrepayVsSipWinner.TIE
            netSipGain > cleanInterestSaved -> PrepayVsSipWinner.SIP
            else -> PrepayVsSipWinner.PREPAY
        }

        return PrepayVsSipComparison(
            monthlyExtraAmount = MoneyMath.roundPaise(safeExtra),
            expectedSipReturnPercent = MoneyMath.roundPaise(expectedSipReturnPercent),
            ltcgTaxRatePercent = MoneyMath.roundPaise(ltcgTaxRatePercent),
            comparisonMonths = months,
            totalExtraInvested = totalInvested,
            prepayInterestSaved = cleanInterestSaved,
            prepayMonthsSaved = max(0, prepayMonthsSaved),
            sipGrossCorpus = grossCorpus,
            sipGrossGain = grossGain,
            sipEstimatedTax = estimatedTax,
            sipNetGain = netSipGain,
            netAdvantageAmount = diff,
            winner = winner
        )
    }

    fun computeEffectiveApr(input: CalculationInput, result: CalculationResult): EffectiveAprSummary {
        val nominal = MoneyMath.roundPaise(max(0.0, input.annualRate))
        if (!result.isValid || result.totalPrincipal <= 0.0 || result.schedule.isEmpty()) {
            return EffectiveAprSummary(
                nominalRatePercent = nominal,
                effectiveAprPercent = nominal,
                aprSpreadPercent = 0.0,
                upfrontChargesTotal = 0.0,
                netDisbursedAmount = max(0.0, result.totalPrincipal)
            )
        }

        val upfrontCharges = MoneyMath.roundPaise(
            max(0.0, result.processingFeeAmount) +
                max(0.0, result.gstOnFeeAmount) +
                max(0.0, result.insuranceAmount)
        )
        val netDisbursed = max(1.0, result.totalPrincipal - upfrontCharges)

        // Build actual monthly cashflows including GST on interest & broken-period interest
        val cashFlows = DoubleArray(result.schedule.size) { idx ->
            val row = result.schedule[idx]
            val broken = if (idx == 0) max(0.0, result.brokenPeriodInterest) else 0.0
            max(0.0, row.emiPaid + row.extraPrepayment + row.gstOnInterest + broken)
        }

        val totalCashOut = cashFlows.sum()
        if (totalCashOut <= netDisbursed + 0.01) {
            return EffectiveAprSummary(
                nominalRatePercent = nominal,
                effectiveAprPercent = 0.0,
                aprSpreadPercent = MoneyMath.roundPaise(-nominal),
                upfrontChargesTotal = upfrontCharges,
                netDisbursedAmount = MoneyMath.roundPaise(netDisbursed)
            )
        }

        // Solve monthly IRR r where sum(cf_t / (1 + r)^t) == netDisbursed via monotonic bisection
        var low = 0.0
        var high = 0.25 // up to 300% annualized nominal APR
        repeat(64) {
            val mid = (low + high) / 2.0
            var npv = 0.0
            var discount = 1.0
            val step = 1.0 + mid
            for (cf in cashFlows) {
                discount *= step
                if (discount.isInfinite() || discount <= 0.0) break
                npv += cf / discount
            }
            if (npv > netDisbursed) {
                low = mid
            } else {
                high = mid
            }
        }

        val monthlyIrr = (low + high) / 2.0
        val effectiveApr = MoneyMath.roundPaise(monthlyIrr * 12.0 * 100.0)
        val spread = MoneyMath.roundPaise(effectiveApr - nominal)

        return EffectiveAprSummary(
            nominalRatePercent = nominal,
            effectiveAprPercent = effectiveApr,
            aprSpreadPercent = spread,
            upfrontChargesTotal = upfrontCharges,
            netDisbursedAmount = MoneyMath.roundPaise(netDisbursed)
        )
    }

    fun evaluateAffordability(
        monthlyIncome: Double,
        proposedMonthlyEmi: Double,
        existingMonthlyEmi: Double = 0.0
    ): AffordabilityFoirSummary {
        val safeIncome = max(0.0, monthlyIncome)
        val safeProposed = max(0.0, proposedMonthlyEmi)
        val safeExisting = max(0.0, existingMonthlyEmi)
        val combined = MoneyMath.roundPaise(safeProposed + safeExisting)

        if (safeIncome <= 0.0) {
            return AffordabilityFoirSummary(
                monthlyIncome = 0.0,
                existingMonthlyEmi = MoneyMath.roundPaise(safeExisting),
                proposedMonthlyEmi = MoneyMath.roundPaise(safeProposed),
                combinedMonthlyEmi = combined,
                proposedPercent = 0.0,
                combinedFoirPercent = 0.0,
                status = AffordabilityStatus.NO_INCOME
            )
        }

        val proposedPct = MoneyMath.roundPaise((safeProposed / safeIncome) * 100.0)
        val combinedPct = MoneyMath.roundPaise((combined / safeIncome) * 100.0)
        val status = when {
            combinedPct <= 35.0 -> AffordabilityStatus.SAFE
            combinedPct <= 50.0 -> AffordabilityStatus.STRETCHED
            else -> AffordabilityStatus.RISKY
        }

        return AffordabilityFoirSummary(
            monthlyIncome = MoneyMath.roundPaise(safeIncome),
            existingMonthlyEmi = MoneyMath.roundPaise(safeExisting),
            proposedMonthlyEmi = MoneyMath.roundPaise(safeProposed),
            combinedMonthlyEmi = combined,
            proposedPercent = proposedPct,
            combinedFoirPercent = combinedPct,
            status = status
        )
    }

    fun computeMilestones(result: CalculationResult): LoanMilestonesSummary {
        if (!result.isValid || result.schedule.isEmpty() || result.totalPrincipal <= 0.0) {
            return LoanMilestonesSummary(
                crossoverMonthNumber = null,
                crossoverMonthLabel = null,
                milestones = emptyList()
            )
        }

        val crossoverRow = result.schedule.firstOrNull { row ->
            row.principalPaid >= row.interestPaid && row.emiPaid > 0.0
        }

        val targets = listOf(25, 50, 75)
        val foundMilestones = mutableListOf<DebtMilestone>()
        var cumulativePrincipal = 0.0
        var targetIdx = 0

        for (row in result.schedule) {
            cumulativePrincipal += row.principalPaid + row.extraPrepayment
            val pct = (cumulativePrincipal / result.totalPrincipal) * 100.0
            while (targetIdx < targets.size && pct + 0.05 >= targets[targetIdx]) {
                foundMilestones.add(
                    DebtMilestone(
                        percentPaid = targets[targetIdx],
                        monthNumber = row.monthNumber,
                        monthLabel = row.monthLabel
                    )
                )
                targetIdx++
            }
            if (targetIdx >= targets.size) break
        }

        return LoanMilestonesSummary(
            crossoverMonthNumber = crossoverRow?.monthNumber,
            crossoverMonthLabel = crossoverRow?.monthLabel,
            milestones = foundMilestones
        )
    }

    fun simulateRbiRateHike(
        input: CalculationInput,
        baseResult: CalculationResult,
        deltaPercent: Double,
        startAfterMonth: Int = 12
    ): RbiRateHikeStressResult {
        val baseRate = MoneyMath.roundPaise(max(0.0, input.annualRate))
        val shockedRate = MoneyMath.roundPaise((baseRate + deltaPercent).coerceIn(0.0, 40.0))
        val baseEmi = baseResult.monthlyEmi

        if (!baseResult.isValid || baseResult.schedule.size <= 1 || deltaPercent <= 0.0) {
            return RbiRateHikeStressResult(
                deltaPercent = deltaPercent,
                startAfterMonth = 0,
                baseAnnualRate = baseRate,
                shockedAnnualRate = shockedRate,
                baseMonthlyEmi = baseEmi,
                shockedMonthlyEmi = baseEmi,
                emiIncreaseAmount = 0.0,
                extraInterestHigherEmiOption = 0.0,
                extraMonthsLongerTenureOption = 0,
                extraInterestLongerTenureOption = 0.0,
                isNegativeAmortization = false
            )
        }

        val totalMonths = baseResult.schedule.size
        val effectiveResetAfter = min(max(1, startAfterMonth), max(1, totalMonths - 1))
        val preResetRows = baseResult.schedule.take(effectiveResetAfter)
        val remainingPrincipal = preResetRows.lastOrNull()?.closingBalance ?: baseResult.totalPrincipal
        val remainingMonths = max(1, totalMonths - effectiveResetAfter)
        val baselineRemainingInterest = baseResult.schedule.drop(effectiveResetAfter).sumOf { it.interestPaid }

        // Option A: Higher EMI, keep remaining tenure identical
        val shockedEmi = LoanCalculationEngine.standardEmi(remainingPrincipal, shockedRate, remainingMonths)
        val emiIncrease = MoneyMath.roundPaise(max(0.0, shockedEmi - baseEmi))
        val higherEmiRemainingInterest = MoneyMath.roundPaise(
            max(0.0, shockedEmi * remainingMonths - remainingPrincipal)
        )
        val extraInterestHigherEmi = MoneyMath.roundPaise(
            max(0.0, higherEmiRemainingInterest - baselineRemainingInterest)
        )

        // Option B: Keep EMI constant, extend tenure
        val monthlyRate = shockedRate / 1200.0
        var balance = remainingPrincipal
        var monthsNeeded = 0
        var tenureOptionInterest = 0.0
        val firstMonthInterest = balance * monthlyRate
        val negativeAmort = monthlyRate > 0.0 && baseEmi <= firstMonthInterest + 1.0

        if (!negativeAmort && balance > 0.01) {
            val maxCapMonths = remainingMonths + 480 // cap at +40 years to stay bounded
            while (balance > 0.01 && monthsNeeded < maxCapMonths) {
                val interest = balance * monthlyRate
                val principalPart = min(balance, max(0.0, baseEmi - interest))
                if (principalPart <= 0.0) break
                balance -= principalPart
                tenureOptionInterest += interest
                monthsNeeded++
            }
        }

        val extraMonths = if (negativeAmort) 0 else max(0, monthsNeeded - remainingMonths)
        val extraInterestTenure = if (negativeAmort) {
            0.0
        } else {
            MoneyMath.roundPaise(max(0.0, tenureOptionInterest - baselineRemainingInterest))
        }

        return RbiRateHikeStressResult(
            deltaPercent = MoneyMath.roundPaise(deltaPercent),
            startAfterMonth = effectiveResetAfter,
            baseAnnualRate = baseRate,
            shockedAnnualRate = shockedRate,
            baseMonthlyEmi = MoneyMath.roundPaise(baseEmi),
            shockedMonthlyEmi = MoneyMath.roundPaise(shockedEmi),
            emiIncreaseAmount = emiIncrease,
            extraInterestHigherEmiOption = extraInterestHigherEmi,
            extraMonthsLongerTenureOption = extraMonths,
            extraInterestLongerTenureOption = extraInterestTenure,
            isNegativeAmortization = negativeAmort
        )
    }

    fun computeLiveProgressAndFyTax(
        input: CalculationInput,
        result: CalculationResult,
        todayYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        todayMonthOneBased: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
        todayDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    ): FyTaxCertificateSummary {
        // Indian Financial Year runs April (month 4) to March (month 3)
        val fyStartYear = if (todayMonthOneBased >= 4) todayYear else todayYear - 1
        val fyEndShort = (fyStartYear + 1) % 100
        val fyLabel = "FY $fyStartYear–${fyEndShort.toString().padStart(2, '0')}"

        if (!result.isValid || result.schedule.isEmpty()) {
            return FyTaxCertificateSummary(
                fyLabel = fyLabel,
                fyStartYear = fyStartYear,
                fyPrincipalPaid = 0.0,
                fyInterestPaid = 0.0,
                fyTotalPaid = 0.0,
                fyInstallmentsCount = 0,
                scheduledElapsedEmis = 0,
                totalScheduledEmis = 0,
                estimatedRemainingPrincipalToday = max(0.0, result.totalPrincipal)
            )
        }

        val emiDay = input.emiDayOfMonth.coerceIn(1, 31)
        var elapsedCount = 0
        var lastElapsedClosingBalance = result.totalPrincipal
        var fyPrincipal = 0.0
        var fyInterest = 0.0
        var fyTotal = 0.0
        var fyCount = 0

        for (row in result.schedule) {
            val offset = row.monthNumber - 1
            val totalZeroMonth = (input.startMonth - 1) + offset
            val rowYear = input.startYear + (totalZeroMonth / 12)
            val rowMonth = ((totalZeroMonth % 12) + 12) % 12 + 1
            val rowDay = emiDay.coerceAtMost(LoanCalculationEngine.daysInMonth(rowYear, rowMonth))

            val isDueOnOrBeforeToday = (rowYear < todayYear) ||
                (rowYear == todayYear && rowMonth < todayMonthOneBased) ||
                (rowYear == todayYear && rowMonth == todayMonthOneBased && rowDay <= todayDay)

            if (isDueOnOrBeforeToday) {
                elapsedCount++
                lastElapsedClosingBalance = row.closingBalance
            }

            val inCurrentFy = (rowYear == fyStartYear && rowMonth >= 4) ||
                (rowYear == fyStartYear + 1 && rowMonth <= 3)
            if (inCurrentFy) {
                fyPrincipal += row.principalPaid + row.extraPrepayment
                fyInterest += row.interestPaid
                fyTotal += row.emiPaid + row.extraPrepayment
                fyCount++
            }
        }

        return FyTaxCertificateSummary(
            fyLabel = fyLabel,
            fyStartYear = fyStartYear,
            fyPrincipalPaid = MoneyMath.roundPaise(fyPrincipal),
            fyInterestPaid = MoneyMath.roundPaise(fyInterest),
            fyTotalPaid = MoneyMath.roundPaise(fyTotal),
            fyInstallmentsCount = fyCount,
            scheduledElapsedEmis = elapsedCount,
            totalScheduledEmis = result.schedule.size,
            estimatedRemainingPrincipalToday = MoneyMath.roundPaise(max(0.0, lastElapsedClosingBalance))
        )
    }
}
