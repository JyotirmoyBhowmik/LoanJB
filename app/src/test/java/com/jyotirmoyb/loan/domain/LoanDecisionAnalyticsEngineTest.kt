package com.jyotirmoyb.loan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanDecisionAnalyticsEngineTest {

    private fun sampleHomeLoanInput(
        principal: Double = 3_000_000.0,
        rate: Double = 8.5,
        tenureMonths: Int = 240,
        processingFeePercent: Double = 0.0,
        gstOnFeesEnabled: Boolean = false,
        insurancePremium: Double = 0.0,
        startYear: Int = 2025,
        startMonth: Int = 4,
        emiDay: Int = 5
    ): CalculationInput = CalculationInput(
        categoryId = "home",
        principal = principal,
        annualRate = rate,
        tenureMonths = tenureMonths,
        processingFeePercent = processingFeePercent,
        gstOnFeesEnabled = gstOnFeesEnabled,
        insurancePremium = insurancePremium,
        startYear = startYear,
        startMonth = startMonth,
        startDay = 1,
        emiDayOfMonth = emiDay
    )

    @Test
    fun comparePrepayVsSip_highSipReturnBeatsLowerLoanRateAfterLtcgTax() {
        val cmp = LoanDecisionAnalyticsEngine.comparePrepayVsSip(
            monthlyExtraAmount = 10_000.0,
            prepayInterestSaved = 450_000.0,
            prepayMonthsSaved = 32,
            comparisonMonths = 120,
            expectedSipReturnPercent = 14.0
        )

        assertEquals(1_200_000.0, cmp.totalExtraInvested, 0.01)
        assertTrue("SIP gross gain should exceed LTCG exemption", cmp.sipGrossGain > 125_000.0)
        assertTrue("Estimated LTCG tax should be positive", cmp.sipEstimatedTax > 0.0)
        assertEquals(cmp.sipGrossGain - cmp.sipEstimatedTax, cmp.sipNetGain, 0.02)
        assertEquals(PrepayVsSipWinner.SIP, cmp.winner)
        assertTrue(cmp.netAdvantageAmount > 0.0)
    }

    @Test
    fun comparePrepayVsSip_highLoanSavingsBeatsLowSipReturnAndRespectsExemption() {
        val cmp = LoanDecisionAnalyticsEngine.comparePrepayVsSip(
            monthlyExtraAmount = 5_000.0,
            prepayInterestSaved = 320_000.0,
            prepayMonthsSaved = 24,
            comparisonMonths = 36,
            expectedSipReturnPercent = 10.0
        )

        // Gain on 5k/mo for 36m @ 10% is well under ₹1.25L exemption -> zero LTCG tax
        assertEquals(0.0, cmp.sipEstimatedTax, 0.01)
        assertEquals(PrepayVsSipWinner.PREPAY, cmp.winner)
        assertTrue(cmp.netAdvantageAmount > 0.0)
    }

    @Test
    fun comparePrepayVsSip_handlesZeroAmountZeroRateAndTie() {
        val zeroExtra = LoanDecisionAnalyticsEngine.comparePrepayVsSip(
            monthlyExtraAmount = 0.0,
            prepayInterestSaved = 0.0,
            prepayMonthsSaved = 0,
            comparisonMonths = 12,
            expectedSipReturnPercent = 12.0
        )
        assertEquals(0.0, zeroExtra.sipGrossCorpus, 0.01)
        assertEquals(PrepayVsSipWinner.TIE, zeroExtra.winner)

        val zeroRate = LoanDecisionAnalyticsEngine.comparePrepayVsSip(
            monthlyExtraAmount = 5_000.0,
            prepayInterestSaved = 200.0,
            prepayMonthsSaved = 1,
            comparisonMonths = 10,
            expectedSipReturnPercent = 0.0
        )
        assertEquals(50_000.0, zeroRate.sipGrossCorpus, 0.01)
        assertEquals(0.0, zeroRate.sipGrossGain, 0.01)
        assertEquals(PrepayVsSipWinner.TIE, zeroRate.winner)
    }

    @Test
    fun computeEffectiveApr_matchesNominalWhenNoFeesAndRisesWithUpfrontFeesAndGst() {
        val cleanInput = sampleHomeLoanInput(principal = 1_000_000.0, rate = 10.0, tenureMonths = 60)
        val cleanResult = LoanCalculationEngine.calculate(cleanInput)
        val cleanApr = LoanDecisionAnalyticsEngine.computeEffectiveApr(cleanInput, cleanResult)

        assertEquals(10.0, cleanApr.nominalRatePercent, 0.01)
        assertEquals(10.0, cleanApr.effectiveAprPercent, 0.05)
        assertEquals(0.0, cleanApr.upfrontChargesTotal, 0.01)
        assertEquals(1_000_000.0, cleanApr.netDisbursedAmount, 0.01)

        val feeInput = sampleHomeLoanInput(
            principal = 1_000_000.0,
            rate = 10.0,
            tenureMonths = 60,
            processingFeePercent = 2.0,
            gstOnFeesEnabled = true,
            insurancePremium = 15_000.0
        )
        val feeResult = LoanCalculationEngine.calculate(feeInput)
        val feeApr = LoanDecisionAnalyticsEngine.computeEffectiveApr(feeInput, feeResult)

        assertTrue("Upfront fees should include 2% + 18% GST + insurance", feeApr.upfrontChargesTotal > 38_000.0)
        assertTrue("Effective APR must exceed nominal 10%", feeApr.effectiveAprPercent > 11.2)
        assertTrue("APR spread must be positive", feeApr.aprSpreadPercent > 1.2)
        assertEquals(1_000_000.0 - feeApr.upfrontChargesTotal, feeApr.netDisbursedAmount, 0.05)
    }

    @Test
    fun computeEffectiveApr_handlesInvalidAndZeroInterestLoans() {
        val invalidInput = sampleHomeLoanInput(principal = 0.0, rate = 9.0, tenureMonths = 12)
        val invalidResult = LoanCalculationEngine.calculate(invalidInput)
        val invalidApr = LoanDecisionAnalyticsEngine.computeEffectiveApr(invalidInput, invalidResult)
        assertEquals(9.0, invalidApr.effectiveAprPercent, 0.01)

        val zeroRateInput = sampleHomeLoanInput(principal = 120_000.0, rate = 0.0, tenureMonths = 12)
        val zeroRateResult = LoanCalculationEngine.calculate(zeroRateInput)
        val zeroApr = LoanDecisionAnalyticsEngine.computeEffectiveApr(zeroRateInput, zeroRateResult)
        assertEquals(0.0, zeroApr.effectiveAprPercent, 0.01)
    }

    @Test
    fun evaluateAffordability_classifiesNoIncomeSafeStretchedAndRiskyBands() {
        val noIncome = LoanDecisionAnalyticsEngine.evaluateAffordability(
            monthlyIncome = 0.0,
            proposedMonthlyEmi = 25_000.0
        )
        assertEquals(AffordabilityStatus.NO_INCOME, noIncome.status)

        val safe = LoanDecisionAnalyticsEngine.evaluateAffordability(
            monthlyIncome = 100_000.0,
            proposedMonthlyEmi = 25_000.0,
            existingMonthlyEmi = 5_000.0
        )
        assertEquals(30.0, safe.combinedFoirPercent, 0.01)
        assertEquals(AffordabilityStatus.SAFE, safe.status)

        val stretched = LoanDecisionAnalyticsEngine.evaluateAffordability(
            monthlyIncome = 100_000.0,
            proposedMonthlyEmi = 30_000.0,
            existingMonthlyEmi = 15_000.0
        )
        assertEquals(45.0, stretched.combinedFoirPercent, 0.01)
        assertEquals(AffordabilityStatus.STRETCHED, stretched.status)

        val risky = LoanDecisionAnalyticsEngine.evaluateAffordability(
            monthlyIncome = 100_000.0,
            proposedMonthlyEmi = 40_000.0,
            existingMonthlyEmi = 18_000.0
        )
        assertEquals(58.0, risky.combinedFoirPercent, 0.01)
        assertEquals(AffordabilityStatus.RISKY, risky.status)
    }

    @Test
    fun computeMilestones_identifiesCrossoverAnd25_50_75PaidMonths() {
        val input = sampleHomeLoanInput(principal = 3_000_000.0, rate = 8.5, tenureMonths = 240)
        val result = LoanCalculationEngine.calculate(input)
        val summary = LoanDecisionAnalyticsEngine.computeMilestones(result)

        assertNotNull("20Y 8.5% loan should have a crossover month", summary.crossoverMonthNumber)
        assertTrue(
            "Crossover should happen in the second half of a 20Y 8.5% loan",
            (summary.crossoverMonthNumber ?: 0) in 120..170
        )
        assertEquals(listOf(25, 50, 75), summary.milestones.map { it.percentPaid })
        assertTrue(summary.milestones[0].monthNumber < summary.milestones[1].monthNumber)
        assertTrue(summary.milestones[1].monthNumber < summary.milestones[2].monthNumber)

        // Invalid result produces empty milestones
        val emptySummary = LoanDecisionAnalyticsEngine.computeMilestones(
            LoanCalculationEngine.calculate(sampleHomeLoanInput(principal = 0.0))
        )
        assertNull(emptySummary.crossoverMonthNumber)
        assertTrue(emptySummary.milestones.isEmpty())
    }

    @Test
    fun simulateRbiRateHike_comparesHigherEmiVsLongerTenureAndDetectsNegativeAmortization() {
        val input = sampleHomeLoanInput(principal = 3_000_000.0, rate = 8.5, tenureMonths = 240)
        val baseResult = LoanCalculationEngine.calculate(input)
        val stress = LoanDecisionAnalyticsEngine.simulateRbiRateHike(
            input = input,
            baseResult = baseResult,
            deltaPercent = 1.0,
            startAfterMonth = 12
        )

        assertEquals(8.5, stress.baseAnnualRate, 0.01)
        assertEquals(9.5, stress.shockedAnnualRate, 0.01)
        assertTrue("Higher EMI option must increase EMI", stress.emiIncreaseAmount > 1_000.0)
        assertFalse("1% hike on 20Y 8.5% loan should not trigger negative amortization", stress.isNegativeAmortization)
        assertTrue("Longer tenure option must add months", stress.extraMonthsLongerTenureOption > 20)
        assertTrue(
            "Extending tenure costs significantly more total interest than raising EMI",
            stress.extraInterestLongerTenureOption > stress.extraInterestHigherEmiOption
        )

        // Extreme hike on a 30Y loan triggers negative amortization (EMI <= monthly interest)
        val longInput = sampleHomeLoanInput(principal = 5_000_000.0, rate = 8.5, tenureMonths = 360)
        val longResult = LoanCalculationEngine.calculate(longInput)
        val negAmortStress = LoanDecisionAnalyticsEngine.simulateRbiRateHike(
            input = longInput,
            baseResult = longResult,
            deltaPercent = 3.0,
            startAfterMonth = 12
        )
        assertTrue("Large +3% shock on 30Y loan should flag negative amortization", negAmortStress.isNegativeAmortization)

        // Zero delta returns neutral stress object
        val neutral = LoanDecisionAnalyticsEngine.simulateRbiRateHike(input, baseResult, deltaPercent = 0.0)
        assertEquals(0.0, neutral.emiIncreaseAmount, 0.01)
        assertEquals(0, neutral.extraMonthsLongerTenureOption)
    }

    @Test
    fun computeLiveProgressAndFyTax_calculatesIndianAprToMarFyAndElapsedEmis() {
        val input = sampleHomeLoanInput(
            principal = 2_400_000.0,
            rate = 8.4,
            tenureMonths = 120,
            startYear = 2025,
            startMonth = 4,
            emiDay = 5
        )
        val result = LoanCalculationEngine.calculate(input)

        // Today = 10 Oct 2025 -> FY 2025–26 (Apr 2025..Mar 2026)
        // Elapsed EMIs: Apr 5, May 5, Jun 5, Jul 5, Aug 5, Sep 5, Oct 5 => 7 installments
        val octSummary = LoanDecisionAnalyticsEngine.computeLiveProgressAndFyTax(
            input = input,
            result = result,
            todayYear = 2025,
            todayMonthOneBased = 10,
            todayDay = 10
        )
        assertEquals("FY 2025–26", octSummary.fyLabel)
        assertEquals(2025, octSummary.fyStartYear)
        assertEquals(7, octSummary.scheduledElapsedEmis)
        assertEquals(120, octSummary.totalScheduledEmis)
        assertEquals(12, octSummary.fyInstallmentsCount)
        assertEquals(result.schedule[6].closingBalance, octSummary.estimatedRemainingPrincipalToday, 0.05)
        assertTrue(octSummary.fyPrincipalPaid > 0.0)
        assertTrue(octSummary.fyInterestPaid > 0.0)
        assertEquals(octSummary.fyPrincipalPaid + octSummary.fyInterestPaid, octSummary.fyTotalPaid, 1.0)

        // Today = 15 Feb 2026 -> still FY 2025–26 (months Jan–Mar belong to previous start year)
        val febSummary = LoanDecisionAnalyticsEngine.computeLiveProgressAndFyTax(
            input = input,
            result = result,
            todayYear = 2026,
            todayMonthOneBased = 2,
            todayDay = 15
        )
        assertEquals("FY 2025–26", febSummary.fyLabel)
        assertEquals(11, febSummary.scheduledElapsedEmis)

        // Invalid schedule returns safe zeros
        val invalid = LoanDecisionAnalyticsEngine.computeLiveProgressAndFyTax(
            input = sampleHomeLoanInput(principal = 0.0),
            result = LoanCalculationEngine.calculate(sampleHomeLoanInput(principal = 0.0)),
            todayYear = 2026,
            todayMonthOneBased = 5,
            todayDay = 1
        )
        assertEquals("FY 2026–27", invalid.fyLabel)
        assertEquals(0, invalid.scheduledElapsedEmis)
    }
}
