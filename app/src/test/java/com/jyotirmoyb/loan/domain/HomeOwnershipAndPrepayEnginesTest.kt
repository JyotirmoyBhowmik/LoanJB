package com.jyotirmoyb.loan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOwnershipAndPrepayEnginesTest {

    @Test
    fun `PrepayVsSipEngine compares interest saved against post-tax SIP gains`() {
        val resultHighSip = PrepayVsSipEngine.compute(
            PrepayVsSipInput(
                outstandingPrincipal = 40_00_000.0,
                annualLoanRate = 8.50,
                remainingMonths = 180,
                monthlySurplus = 15_000.0,
                expectedSipReturnPct = 13.0,
                equityLtcgTaxPct = 12.5,
                ltcgExemptionInr = 1_25_000.0
            )
        )
        assertTrue(resultHighSip.interestSavedByPrepay > 0.0)
        assertTrue(resultHighSip.monthsSavedByPrepay > 0)
        assertTrue(resultHighSip.sipPostTaxGains > resultHighSip.interestSavedByPrepay)
        assertTrue(resultHighSip.sipWins)

        val resultLowSip = PrepayVsSipEngine.compute(
            PrepayVsSipInput(
                outstandingPrincipal = 40_00_000.0,
                annualLoanRate = 11.50,
                remainingMonths = 180,
                monthlySurplus = 15_000.0,
                expectedSipReturnPct = 5.0,
                equityLtcgTaxPct = 12.5
            )
        )
        assertFalse(resultLowSip.sipWins)
        assertTrue(resultLowSip.netAdvantageAmount > 0.0)
    }

    @Test
    fun `RentVsBuyEngine models property appreciation, rent escalation, and opportunity cost`() {
        val buyFavorable = RentVsBuyEngine.compute(
            RentVsBuyInput(
                propertyPrice = 60_00_000.0,
                downPaymentPct = 20.0,
                annualLoanRate = 8.25,
                tenureYears = 20,
                monthlyRent = 32_000.0,
                annualRentGrowthPct = 7.0,
                annualAppreciationPct = 8.5,
                opportunityReturnPct = 8.0
            )
        )
        assertTrue(buyFavorable.buyingLeads)
        assertTrue(buyFavorable.futurePropertyValue > 60_00_000.0)

        val rentFavorable = RentVsBuyEngine.compute(
            RentVsBuyInput(
                propertyPrice = 1_20_00_000.0,
                downPaymentPct = 25.0,
                annualLoanRate = 9.25,
                tenureYears = 20,
                monthlyRent = 18_000.0,
                annualRentGrowthPct = 3.0,
                annualAppreciationPct = 3.0,
                opportunityReturnPct = 13.0
            )
        )
        assertFalse(rentFavorable.buyingLeads)
        assertTrue(rentFavorable.netWealthRenting > rentFavorable.netWealthBuying)
    }

    @Test
    fun `HomeLoanTcoEngine calculates stamp duty, registration, processing fee plus 18 pct GST, and lifecycle TCO`() {
        val result = HomeLoanTcoEngine.compute(
            HomeLoanTcoInput(
                stateCode = "maharashtra",
                propertyValue = 1_00_00_000.0,
                ltvPercent = 80.0,
                annualLoanRate = 8.50,
                tenureYears = 20,
                stampDutyPct = 6.0,
                registrationPct = 1.0,
                processingFeePct = 0.50,
                gstOnFeePct = 18.0,
                insuranceTotalInr = 50_000.0,
                monthlyMaintenanceInr = 5_000.0
            )
        )
        assertEquals(80_00_000.0, result.loanPrincipal, 0.01)
        assertEquals(20_00_000.0, result.downPayment, 0.01)
        assertEquals(6_00_000.0, result.stampDutyAmount, 0.01)
        assertEquals(1_00_000.0, result.registrationAmount, 0.01)
        assertEquals(7_00_000.0, result.stampAndRegistrationTotal, 0.01)
        assertEquals(40_000.0, result.processingFeeBase, 0.01)
        assertEquals(7_200.0, result.processingFeeGst, 0.01)
        assertEquals(47_200.0, result.processingFeeWithGst, 0.01)
        assertEquals(12_00_000.0, result.totalMaintenanceOverTenure, 0.01)
        assertTrue(result.totalLifecycleCost > result.totalLoanRepayment + result.upfrontCashNeeded)
    }
}
