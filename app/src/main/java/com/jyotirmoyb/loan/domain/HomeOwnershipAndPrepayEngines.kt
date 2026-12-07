package com.jyotirmoyb.loan.domain

import com.jyotirmoyb.loan.features.CalculatorEngineContract
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class PrepayVsSipInput(
    val outstandingPrincipal: Double = 40_00_000.0,
    val annualLoanRate: Double = 8.50,
    val remainingMonths: Int = 180,
    val monthlySurplus: Double = 15_000.0,
    val expectedSipReturnPct: Double = 12.0,
    val equityLtcgTaxPct: Double = 12.5,
    val ltcgExemptionInr: Double = 1_25_000.0
)

data class PrepayVsSipResult(
    val baselineInterest: Double,
    val prepayInterest: Double,
    val interestSavedByPrepay: Double,
    val monthsSavedByPrepay: Int,
    val newTenureMonths: Int,
    val totalSurplusDeployed: Double,
    val sipGrossCorpus: Double,
    val sipGrossGains: Double,
    val sipLtcgTax: Double,
    val sipPostTaxGains: Double,
    val sipPostTaxCorpus: Double,
    val netAdvantageAmount: Double,
    val sipWins: Boolean
)

/**
 * Calculator C.11(a): Prepay Loan vs Invest in SIP.
 * Compares total interest saved by applying a recurring monthly prepayment against the
 * projected post-tax SIP wealth gain over the same original loan horizon.
 */
object PrepayVsSipEngine : CalculatorEngineContract<PrepayVsSipInput, PrepayVsSipResult> {
    override val id: String = "prepay_vs_sip"

    override fun compute(input: PrepayVsSipInput): PrepayVsSipResult {
        val principal = input.outstandingPrincipal.coerceAtLeast(0.0)
        val rate = input.annualLoanRate.coerceIn(0.0, 40.0)
        val months = input.remainingMonths.coerceIn(1, 480)
        val surplus = input.monthlySurplus.coerceAtLeast(0.0)
        val sipRate = input.expectedSipReturnPct.coerceIn(0.0, 40.0)
        val ltcgTaxPct = input.equityLtcgTaxPct.coerceIn(0.0, 50.0)

        val baseCalc = LoanCalculationEngine.calculate(
            CalculationInput(
                categoryId = "home",
                principal = principal,
                annualRate = rate,
                tenureMonths = months
            )
        )
        val prepayCalc = LoanCalculationEngine.calculate(
            CalculationInput(
                categoryId = "home",
                principal = principal,
                annualRate = rate,
                tenureMonths = months,
                prepaymentEnabled = surplus > 0.0,
                prepayments = if (surplus > 0.0) {
                    listOf(
                        PrepaymentRule(
                            amount = surplus,
                            startMonth = 1,
                            isRecurring = true,
                            intervalMonths = 1,
                            mode = PrepaymentMode.REDUCE_TENURE.name
                        )
                    )
                } else {
                    emptyList()
                }
            )
        )

        val baselineInterest = baseCalc.totalInterest
        val prepayInterest = prepayCalc.totalInterest
        val interestSaved = (baselineInterest - prepayInterest).coerceAtLeast(0.0)
        val monthsSaved = (months - prepayCalc.actualTenureMonths).coerceAtLeast(0)

        // Compute SIP corpus if surplus is invested every month for the active comparison horizon
        val monthlySipRate = (sipRate / 100.0) / 12.0
        var sipCorpus = 0.0
        for (m in 1..months) {
            sipCorpus = (sipCorpus + surplus) * (1.0 + monthlySipRate)
        }
        val totalInvested = surplus * months
        val grossGains = (sipCorpus - totalInvested).coerceAtLeast(0.0)
        val taxableGains = (grossGains - input.ltcgExemptionInr).coerceAtLeast(0.0)
        val ltcgTax = taxableGains * (ltcgTaxPct / 100.0)
        val postTaxGains = (grossGains - ltcgTax).coerceAtLeast(0.0)
        val postTaxCorpus = totalInvested + postTaxGains

        val sipWins = postTaxGains >= interestSaved
        val netAdvantage = kotlin.math.abs(postTaxGains - interestSaved)

        return PrepayVsSipResult(
            baselineInterest = baselineInterest,
            prepayInterest = prepayInterest,
            interestSavedByPrepay = interestSaved,
            monthsSavedByPrepay = monthsSaved,
            newTenureMonths = prepayCalc.actualTenureMonths,
            totalSurplusDeployed = totalInvested,
            sipGrossCorpus = sipCorpus,
            sipGrossGains = grossGains,
            sipLtcgTax = ltcgTax,
            sipPostTaxGains = postTaxGains,
            sipPostTaxCorpus = postTaxCorpus,
            netAdvantageAmount = netAdvantage,
            sipWins = sipWins
        )
    }
}

data class RentVsBuyInput(
    val propertyPrice: Double = 80_00_000.0,
    val downPaymentPct: Double = 20.0,
    val annualLoanRate: Double = 8.50,
    val tenureYears: Int = 20,
    val monthlyRent: Double = 24_000.0,
    val annualRentGrowthPct: Double = 5.0,
    val annualAppreciationPct: Double = 6.0,
    val annualMaintenancePct: Double = 0.75,
    val opportunityReturnPct: Double = 11.0,
    val stampDutyAndRegPct: Double = 7.0
)

data class RentVsBuyResult(
    val downPaymentAmount: Double,
    val upfrontStampAndReg: Double,
    val loanPrincipal: Double,
    val monthlyEmi: Double,
    val totalEmiOutflow: Double,
    val totalMaintenanceOutflow: Double,
    val futurePropertyValue: Double,
    val totalRentPaid: Double,
    val renterInvestmentCorpus: Double,
    val netWealthBuying: Double,
    val netWealthRenting: Double,
    val buyingLeads: Boolean,
    val netDifference: Double
)

/**
 * Calculator C.11(b): Rent vs Buy Home.
 * Models property appreciation, rent escalation, EMI, upfront stamp duty + down payment,
 * maintenance, and opportunity cost of investing the down payment + monthly savings.
 */
object RentVsBuyEngine : CalculatorEngineContract<RentVsBuyInput, RentVsBuyResult> {
    override val id: String = "rent_vs_buy"

    override fun compute(input: RentVsBuyInput): RentVsBuyResult {
        val price = input.propertyPrice.coerceAtLeast(0.0)
        val downPct = input.downPaymentPct.coerceIn(0.0, 95.0)
        val years = input.tenureYears.coerceIn(1, 40)
        val totalMonths = years * 12

        val downPayment = price * (downPct / 100.0)
        val upfrontTaxes = price * (input.stampDutyAndRegPct.coerceIn(0.0, 20.0) / 100.0)
        val loanPrincipal = (price - downPayment).coerceAtLeast(0.0)

        val loanCalc = LoanCalculationEngine.calculate(
            CalculationInput(
                categoryId = "home",
                principal = loanPrincipal,
                annualRate = input.annualLoanRate.coerceIn(0.0, 40.0),
                tenureMonths = totalMonths
            )
        )
        val emi = loanCalc.monthlyEmi
        val totalEmiOutflow = loanCalc.totalPayment

        val futurePropertyValue = price * (1.0 + input.annualAppreciationPct / 100.0).pow(years.toDouble())
        val monthlyOppRate = (input.opportunityReturnPct.coerceIn(0.0, 40.0) / 100.0) / 12.0

        // Renter invests initial upfront cash (down payment + stamp duty/registration)
        var renterCorpus = downPayment + upfrontTaxes
        var buyerSurplusCorpus = 0.0
        var totalRent = 0.0
        var totalMaintenance = 0.0

        for (year in 0 until years) {
            val currentRent = input.monthlyRent * (1.0 + input.annualRentGrowthPct / 100.0).pow(year.toDouble())
            val currentPropertyVal = price * (1.0 + input.annualAppreciationPct / 100.0).pow(year.toDouble())
            val monthlyMaint = (currentPropertyVal * (input.annualMaintenancePct / 100.0)) / 12.0
            val monthlyBuyOutflow = emi + monthlyMaint

            for (m in 1..12) {
                totalRent += currentRent
                totalMaintenance += monthlyMaint
                val diff = monthlyBuyOutflow - currentRent
                if (diff >= 0) {
                    renterCorpus = (renterCorpus + diff) * (1.0 + monthlyOppRate)
                    buyerSurplusCorpus *= (1.0 + monthlyOppRate)
                } else {
                    renterCorpus *= (1.0 + monthlyOppRate)
                    buyerSurplusCorpus = (buyerSurplusCorpus + (-diff)) * (1.0 + monthlyOppRate)
                }
            }
        }

        val netWealthBuying = futurePropertyValue + buyerSurplusCorpus
        val netWealthRenting = renterCorpus
        val buyingLeads = netWealthBuying >= netWealthRenting
        val netDiff = kotlin.math.abs(netWealthBuying - netWealthRenting)

        return RentVsBuyResult(
            downPaymentAmount = downPayment,
            upfrontStampAndReg = upfrontTaxes,
            loanPrincipal = loanPrincipal,
            monthlyEmi = emi,
            totalEmiOutflow = totalEmiOutflow,
            totalMaintenanceOutflow = totalMaintenance,
            futurePropertyValue = futurePropertyValue,
            totalRentPaid = totalRent,
            renterInvestmentCorpus = renterCorpus,
            netWealthBuying = netWealthBuying,
            netWealthRenting = netWealthRenting,
            buyingLeads = buyingLeads,
            netDifference = netDiff
        )
    }
}

data class IndianStateStampPreset(
    val stateCode: String,
    val displayName: String,
    val stampDutyKey: String,
    val registrationKey: String,
    val defaultStampDutyPct: Double,
    val defaultRegistrationPct: Double
)

data class HomeLoanTcoInput(
    val stateCode: String = "maharashtra",
    val propertyValue: Double = 75_00_000.0,
    val ltvPercent: Double = 80.0,
    val annualLoanRate: Double = 8.50,
    val tenureYears: Int = 20,
    val stampDutyPct: Double = 6.0,
    val registrationPct: Double = 1.0,
    val processingFeePct: Double = 0.50,
    val gstOnFeePct: Double = 18.0,
    val insuranceTotalInr: Double = 65_000.0,
    val monthlyMaintenanceInr: Double = 4_500.0
)

data class HomeLoanTcoResult(
    val propertyValue: Double,
    val loanPrincipal: Double,
    val downPayment: Double,
    val stampDutyAmount: Double,
    val registrationAmount: Double,
    val stampAndRegistrationTotal: Double,
    val processingFeeBase: Double,
    val processingFeeGst: Double,
    val processingFeeWithGst: Double,
    val insuranceTotal: Double,
    val upfrontCashNeeded: Double,
    val monthlyEmi: Double,
    val totalLoanInterest: Double,
    val totalLoanRepayment: Double,
    val totalMaintenanceOverTenure: Double,
    val totalLifecycleCost: Double
)

/**
 * Calculator C.11(c): Home Loan Total Cost of Ownership (TCO).
 * Computes state-wise stamp duty & registration (backed by editable rates.json keys),
 * processing fee + 18% GST, insurance, monthly maintenance, upfront cash required, and full lifecycle TCO.
 */
object HomeLoanTcoEngine : CalculatorEngineContract<HomeLoanTcoInput, HomeLoanTcoResult> {
    override val id: String = "home_loan_tco"

    val statePresets: List<IndianStateStampPreset> = listOf(
        IndianStateStampPreset("maharashtra", "Maharashtra", "tco.stamp_duty.maharashtra", "tco.registration.maharashtra", 6.0, 1.0),
        IndianStateStampPreset("karnataka", "Karnataka", "tco.stamp_duty.karnataka", "tco.registration.karnataka", 5.0, 1.0),
        IndianStateStampPreset("delhi", "Delhi NCR", "tco.stamp_duty.delhi", "tco.registration.delhi", 6.0, 1.0),
        IndianStateStampPreset("tamil_nadu", "Tamil Nadu", "tco.stamp_duty.tamil_nadu", "tco.registration.tamil_nadu", 7.0, 4.0),
        IndianStateStampPreset("uttar_pradesh", "Uttar Pradesh", "tco.stamp_duty.uttar_pradesh", "tco.registration.uttar_pradesh", 7.0, 1.0),
        IndianStateStampPreset("telangana", "Telangana", "tco.stamp_duty.telangana", "tco.registration.telangana", 5.5, 0.5),
        IndianStateStampPreset("west_bengal", "West Bengal", "tco.stamp_duty.west_bengal", "tco.registration.west_bengal", 6.0, 1.0),
        IndianStateStampPreset("gujarat", "Gujarat", "tco.stamp_duty.gujarat", "tco.registration.gujarat", 4.9, 1.0)
    )

    override fun compute(input: HomeLoanTcoInput): HomeLoanTcoResult {
        val propVal = input.propertyValue.coerceAtLeast(0.0)
        val ltv = input.ltvPercent.coerceIn(10.0, 90.0)
        val loanPrincipal = propVal * (ltv / 100.0)
        val downPayment = max(0.0, propVal - loanPrincipal)
        val months = (input.tenureYears.coerceIn(1, 40) * 12)

        val stampDuty = propVal * (input.stampDutyPct.coerceIn(0.0, 20.0) / 100.0)
        val registration = propVal * (input.registrationPct.coerceIn(0.0, 10.0) / 100.0)
        val stampAndRegTotal = stampDuty + registration

        val procBase = loanPrincipal * (input.processingFeePct.coerceIn(0.0, 5.0) / 100.0)
        val procGst = procBase * (input.gstOnFeePct.coerceIn(0.0, 30.0) / 100.0)
        val procWithGst = procBase + procGst

        val insurance = input.insuranceTotalInr.coerceAtLeast(0.0)
        val upfrontCashNeeded = downPayment + stampAndRegTotal + procWithGst + insurance

        val loanCalc = LoanCalculationEngine.calculate(
            CalculationInput(
                categoryId = "home",
                principal = loanPrincipal,
                annualRate = input.annualLoanRate.coerceIn(0.0, 40.0),
                tenureMonths = months
            )
        )

        val totalMaintenance = input.monthlyMaintenanceInr.coerceAtLeast(0.0) * months
        val totalLifecycleCost = downPayment +
            loanCalc.totalPayment +
            stampAndRegTotal +
            procWithGst +
            insurance +
            totalMaintenance

        return HomeLoanTcoResult(
            propertyValue = propVal,
            loanPrincipal = loanPrincipal,
            downPayment = downPayment,
            stampDutyAmount = stampDuty,
            registrationAmount = registration,
            stampAndRegistrationTotal = stampAndRegTotal,
            processingFeeBase = procBase,
            processingFeeGst = procGst,
            processingFeeWithGst = procWithGst,
            insuranceTotal = insurance,
            upfrontCashNeeded = upfrontCashNeeded,
            monthlyEmi = loanCalc.monthlyEmi,
            totalLoanInterest = loanCalc.totalInterest,
            totalLoanRepayment = loanCalc.totalPayment,
            totalMaintenanceOverTenure = totalMaintenance,
            totalLifecycleCost = totalLifecycleCost
        )
    }
}
