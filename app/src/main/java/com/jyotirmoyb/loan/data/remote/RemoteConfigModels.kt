package com.jyotirmoyb.loan.data.remote

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale

const val REMOTE_CONFIG_BASE_URL = "https://raw.githubusercontent.com/JyotirmoyB/LoanJB/main/"
const val REMOTE_CONFIG_SIGNATURE_HEADER = "X-LoanJB-Signature-Ed25519"
const val UNVERIFIED_MARKER = "UNVERIFIED"

val REMOTE_CONFIG_FILES: List<String> = listOf(
    "rates.json",
    "taxslabs.json",
    "schemes.json",
    "articles.json"
)

enum class ConfigValueSource {
    MANUAL,
    IMPORTED,
    ONLINE,
    BUILT_IN
}

enum class ConfigCategory(val displayTitle: String) {
    LOAN_RATES("Loan & RBI Benchmark Rates"),
    DEPOSIT_RATES("Fixed & Recurring Deposit Rates"),
    TAX_SLABS("Income Tax & GST Rules"),
    SCHEME_RATES("Govt. & Retirement Scheme Rates"),
    MARKET_DATA("Gold, Silver, FX & Market Benchmarks");

    companion object {
        fun fromWireName(wireName: String?, key: String = ""): ConfigCategory {
            val cleaned = wireName?.trim()?.uppercase(Locale.US)
            if (cleaned != null) {
                entries.firstOrNull { it.name == cleaned }?.let { return it }
            }
            return when {
                key.startsWith("market.") -> MARKET_DATA
                key.startsWith("tax.") -> TAX_SLABS
                key.startsWith("scheme.") || key.startsWith("planner.") -> SCHEME_RATES
                key.startsWith("deposit.") -> DEPOSIT_RATES
                else -> LOAN_RATES
            }
        }
    }
}

object ConfigKeys {
    const val RBI_REPO_RATE = "market.rbi_repo_rate"
    const val MARKET_RBI_SDF_RATE = "market.rbi_sdf_rate"
    const val MARKET_RBI_MSF_RATE = "market.rbi_msf_rate"
    const val MARKET_RBI_CRR = "market.rbi_crr"
    const val MARKET_GSEC_10Y_YIELD = "market.gsec_10y_yield"
    const val MARKET_CPI_INFLATION = "market.cpi_inflation"
    const val MARKET_GOLD_24K_10G = "market.gold_24k_10g"
    const val MARKET_GOLD_22K_10G = "market.gold_22k_10g"
    const val MARKET_SILVER_1KG = "market.silver_1kg"
    const val MARKET_USD_INR = "market.usd_inr"
    const val MARKET_SENSEX = "market.sensex"
    const val MARKET_NIFTY_50 = "market.nifty_50"

    const val HOME_EBLR_SPREAD = "loan.home.eblr_spread"
    const val HOME_RATE_MIN = "loan.home.rate_min"
    const val HOME_RATE_MAX = "loan.home.rate_max"
    const val HOME_FIXED_MIN = "loan.home.fixed_min"
    const val HOME_FIXED_MAX = "loan.home.fixed_max"
    const val HOME_LTV_CAP = "loan.home.ltv_cap"

    const val PERSONAL_RATE_MIN = "loan.personal.rate_min"
    const val PERSONAL_RATE_MAX = "loan.personal.rate_max"
    const val VEHICLE_CAR_MIN = "loan.vehicle.car_min"
    const val VEHICLE_CAR_MAX = "loan.vehicle.car_max"
    const val VEHICLE_EV_MIN = "loan.vehicle.ev_min"
    const val VEHICLE_TWOWHEELER_MAX = "loan.vehicle.twowheeler_max"
    const val VEHICLE_LTV_CAP = "loan.vehicle.ltv_cap"
    const val EDUCATION_INDIA_MIN = "loan.education.india_min"
    const val EDUCATION_ABROAD_MAX = "loan.education.abroad_max"
    const val GOLD_RATE_MIN = "loan.gold.rate_min"
    const val GOLD_RATE_MAX = "loan.gold.rate_max"
    const val GOLD_LTV_CAP = "loan.gold.ltv_cap"
    const val GOLD_AUCTION_RISK_LTV = "loan.gold.auction_risk_ltv"
    const val LAP_RATE_MIN = "loan.lap.rate_min"
    const val LAP_RATE_MAX = "loan.lap.rate_max"
    const val LAP_LTV_CAP = "loan.lap.ltv_cap"
    const val SECURITIES_RATE_MIN = "loan.securities.rate_min"
    const val SECURITIES_RATE_MAX = "loan.securities.rate_max"
    const val SECURITIES_LTV_CAP = "loan.securities.ltv_cap"
    const val BUSINESS_RATE_MIN = "loan.business.rate_min"
    const val BUSINESS_RATE_MAX = "loan.business.rate_max"
    const val CC_EMI_RATE_MIN = "loan.cc_emi.rate_min"
    const val CC_EMI_RATE_MAX = "loan.cc_emi.rate_max"

    const val BANK_STAFF_HOUSING = "loan.bank_staff.housing"
    const val BANK_STAFF_VEHICLE = "loan.bank_staff.vehicle"
    const val BANK_STAFF_PERSONAL = "loan.bank_staff.personal"
    const val BANK_STAFF_EDUCATION = "loan.bank_staff.education"
    const val BANK_STAFF_HOUSING_AMOUNT = "loan.bank_staff.housing_default_amount"
    const val BANK_STAFF_VEHICLE_AMOUNT = "loan.bank_staff.vehicle_default_amount"
    const val BANK_STAFF_PERSONAL_AMOUNT = "loan.bank_staff.personal_default_amount"
    const val BANK_STAFF_EDUCATION_AMOUNT = "loan.bank_staff.education_default_amount"
    const val BANK_STAFF_HOUSING_TENURE = "loan.bank_staff.housing_max_tenure"
    const val BANK_STAFF_VEHICLE_TENURE = "loan.bank_staff.vehicle_max_tenure"
    const val BANK_STAFF_PERSONAL_TENURE = "loan.bank_staff.personal_max_tenure"
    const val BANK_STAFF_EDUCATION_TENURE = "loan.bank_staff.education_max_tenure"

    const val FOIR_LOW_PERCENT = "loan.foir.low_income_percent"
    const val FOIR_MID_PERCENT = "loan.foir.mid_income_percent"
    const val FOIR_HIGH_PERCENT = "loan.foir.high_income_percent"
    const val FOIR_LOW_THRESHOLD = "loan.foir.low_income_threshold"
    const val FOIR_HIGH_THRESHOLD = "loan.foir.high_income_threshold"

    const val GST_BANKING_SERVICES = "tax.gst.banking_services"
    const val SEC_24B_CAP = "tax.sec24b.self_occupied_cap"
    const val SEC_24B_LETOUT_SETOFF_CAP = "tax.sec24b.let_out_loss_setoff_cap"
    const val SEC_80C_CAP = "tax.sec80c.cap"
    const val SEC_80E_MAX_YEARS = "tax.sec80e.max_years"
    const val TAX_NEW_STD_DEDUCTION = "tax.new_regime.std_deduction"
    const val TAX_OLD_STD_DEDUCTION = "tax.old_regime.std_deduction"
    const val TAX_NEW_REBATE_LIMIT = "tax.new_regime.rebate_limit"
    const val TAX_OLD_REBATE_LIMIT = "tax.old_regime.rebate_limit"
    const val TAX_CESS_PERCENT = "tax.cess_percent"
    const val TAX_OLD_SLAB1 = "tax.old_regime.slab1_limit"
    const val TAX_OLD_SLAB2 = "tax.old_regime.slab2_limit"
    const val TAX_OLD_SLAB3 = "tax.old_regime.slab3_limit"
    const val TAX_NEW_SLAB1 = "tax.new_regime.slab1_limit"
    const val TAX_NEW_SLAB2 = "tax.new_regime.slab2_limit"
    const val TAX_NEW_SLAB3 = "tax.new_regime.slab3_limit"
    const val TAX_NEW_SLAB4 = "tax.new_regime.slab4_limit"
    const val TAX_NEW_SLAB5 = "tax.new_regime.slab5_limit"
    const val TAX_NEW_SLAB6 = "tax.new_regime.slab6_limit"
    const val TAX_NEW_SEC24B_SO_ALLOWED = "tax.new_regime.sec24b_self_occupied_allowed"
    const val TAX_NEW_SEC80C_ALLOWED = "tax.new_regime.sec80c_allowed"
    const val TAX_NEW_SEC80E_ALLOWED = "tax.new_regime.sec80e_allowed"

    const val DEPOSIT_FD_GENERAL = "deposit.fd.general_1y_5y"
    const val DEPOSIT_FD_SENIOR_BONUS = "deposit.fd.senior_bonus"
    const val DEPOSIT_RD_GENERAL = "deposit.rd.general"
    const val DEPOSIT_DEBT_FUND_EXPECTED = "deposit.debt_fund.expected_return"

    const val TDS_FD_GENERAL_THRESHOLD = "tax.tds.fd_general_threshold"
    const val TDS_FD_SENIOR_THRESHOLD = "tax.tds.fd_senior_threshold"
    const val TDS_RATE_WITH_PAN = "tax.tds.rate_with_pan"
    const val TDS_RATE_WITHOUT_PAN = "tax.tds.rate_without_pan"

    const val SCHEME_QUARTER_LABEL = "scheme.small_savings.quarter"
    const val SCHEME_PPF_RATE = "scheme.ppf.rate"
    const val SCHEME_PPF_YEARLY_CAP = "scheme.ppf.yearly_cap"
    const val SCHEME_PPF_TENURE_YEARS = "scheme.ppf.tenure_years"
    const val SCHEME_PPF_EXTENSION_YEARS = "scheme.ppf.extension_block_years"
    const val SCHEME_SSY_RATE = "scheme.ssy.rate"
    const val SCHEME_SSY_YEARLY_CAP = "scheme.ssy.yearly_cap"
    const val SCHEME_SSY_DEPOSIT_YEARS = "scheme.ssy.deposit_years"
    const val SCHEME_SSY_MATURITY_YEARS = "scheme.ssy.maturity_years"
    const val SCHEME_NSC_RATE = "scheme.nsc.rate"
    const val SCHEME_NSC_TENURE_YEARS = "scheme.nsc.tenure_years"
    const val SCHEME_SCSS_RATE = "scheme.scss.rate"
    const val SCHEME_SCSS_MAX_CAP = "scheme.scss.max_cap"
    const val SCHEME_SCSS_TENURE_YEARS = "scheme.scss.tenure_years"
    const val SCHEME_POMIS_RATE = "scheme.pomis.rate"
    const val SCHEME_POMIS_SINGLE_CAP = "scheme.pomis.max_single_cap"
    const val SCHEME_POMIS_JOINT_CAP = "scheme.pomis.max_joint_cap"
    const val SCHEME_POMIS_TENURE_YEARS = "scheme.pomis.tenure_years"
    const val SCHEME_POTD_1Y_RATE = "scheme.potd.rate_1y"
    const val SCHEME_POTD_2Y_RATE = "scheme.potd.rate_2y"
    const val SCHEME_POTD_3Y_RATE = "scheme.potd.rate_3y"
    const val SCHEME_POTD_5Y_RATE = "scheme.potd.rate_5y"
    const val SCHEME_PORD_RATE = "scheme.pord.rate"
    const val SCHEME_PORD_TENURE_MONTHS = "scheme.pord.tenure_months"
    const val SCHEME_KVP_RATE = "scheme.kvp.rate"
    const val SCHEME_KVP_DOUBLING_MONTHS = "scheme.kvp.doubling_months"
    const val PMAY_MAX_SUBSIDY = "scheme.pmay.max_subsidy"
    const val MUDRA_SHISHU_CAP = "scheme.mudra.shishu_cap"
    const val MUDRA_KISHORE_CAP = "scheme.mudra.kishore_cap"
    const val MUDRA_TARUN_CAP = "scheme.mudra.tarun_cap"
    const val MUDRA_TARUN_PLUS_CAP = "scheme.mudra.tarun_plus_cap"

    const val MF_EQUITY_EXPECTED_RETURN = "mf.equity.expected_return"
    const val MF_DEFAULT_INFLATION = "mf.inflation.default_rate"
    const val TAX_MF_EQUITY_LTCG_MONTHS = "tax.mf.equity_ltcg_holding_months"
    const val TAX_MF_EQUITY_LTCG_EXEMPTION = "tax.mf.equity_ltcg_exemption"
    const val TAX_MF_EQUITY_LTCG_RATE = "tax.mf.equity_ltcg_rate"
    const val TAX_MF_EQUITY_STCG_RATE = "tax.mf.equity_stcg_rate"
    const val TAX_MF_HYBRID_LTCG_MONTHS = "tax.mf.hybrid_ltcg_holding_months"
    const val TAX_MF_HYBRID_LTCG_RATE = "tax.mf.hybrid_ltcg_rate"
    const val TAX_HRA_METRO_PERCENT = "tax.hra.metro_percent"
    const val TAX_HRA_NON_METRO_PERCENT = "tax.hra.non_metro_percent"
    const val TAX_SEC_80D_SELF_CAP = "tax.sec80d.self_cap"
    const val TAX_SEC_80D_SENIOR_CAP = "tax.sec80d.senior_cap"
    const val TAX_ADVANCE_TAX_THRESHOLD = "tax.advance_tax.threshold"

    const val SCHEME_EPF_RATE = "scheme.epf.rate"
    const val SCHEME_EPF_EMPLOYEE_PERCENT = "scheme.epf.employee_percent"
    const val SCHEME_EPF_EMPLOYER_EPF_PERCENT = "scheme.epf.employer_epf_percent"
    const val SCHEME_EPF_EMPLOYER_EPS_PERCENT = "scheme.epf.employer_eps_percent"
    const val SCHEME_EPF_WAGE_CEILING = "scheme.epf.wage_ceiling"
    const val SCHEME_EPF_EPS_MONTHLY_CAP = "scheme.epf.eps_monthly_cap"
    const val SCHEME_NPS_EXPECTED_RETURN = "scheme.nps.expected_return"
    const val SCHEME_NPS_MIN_ANNUITY_PERCENT = "scheme.nps.min_annuity_percent"
    const val SCHEME_NPS_MAX_LUMPSUM_PERCENT = "scheme.nps.max_lumpsum_percent"
    const val SCHEME_NPS_ANNUITY_RATE = "scheme.nps.annuity_rate"
    const val SCHEME_NPS_SMALL_CORPUS_LIMIT = "scheme.nps.small_corpus_full_exit_limit"
    const val SCHEME_PMSYM_ASSURED_PENSION = "scheme.pmsym.assured_pension"
    const val SCHEME_PMSYM_INCOME_CEILING = "scheme.pmsym.income_ceiling"
    const val SCHEME_RETIREMENT_INFLATION = "scheme.retirement.default_inflation"
    const val SCHEME_RETIREMENT_PRE_RETURN = "scheme.retirement.pre_return"
    const val SCHEME_RETIREMENT_POST_RETURN = "scheme.retirement.post_return"

    const val PLANNER_NEEDS_PERCENT = "planner.rules.needs_percent"
    const val PLANNER_WANTS_PERCENT = "planner.rules.wants_percent"
    const val PLANNER_SAVINGS_PERCENT = "planner.rules.savings_percent"
    const val PLANNER_EMERGENCY_MONTHS = "planner.rules.emergency_months_default"
    const val PLANNER_TERM_MULTIPLIER = "planner.rules.term_insurance_multiplier"
    const val PLANNER_HEALTH_METRO = "planner.rules.health_cover_metro"
    const val PLANNER_HEALTH_NON_METRO = "planner.rules.health_cover_non_metro"
}

data class ConfigScalar(val textValue: String, val numericValue: Double?) {
    val isNumeric: Boolean
        get() = numericValue != null

    fun formattedNumber(): String {
        val d = numericValue ?: return textValue
        return if (d % 1.0 == 0.0) {
            d.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", d).trimEnd('0').trimEnd('.')
        }
    }
}

class ConfigScalarJsonAdapter : JsonAdapter<ConfigScalar>() {
    override fun fromJson(reader: JsonReader): ConfigScalar? {
        return when (reader.peek()) {
            JsonReader.Token.NUMBER -> {
                val raw = reader.nextString()
                val num = raw.toDoubleOrNull() ?: throw JsonDataException("Invalid numeric scalar: $raw")
                ConfigScalar(raw, num)
            }
            JsonReader.Token.STRING -> {
                val str = reader.nextString()
                ConfigScalar(str, null)
            }
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                null
            }
            else -> throw JsonDataException("Expected NUMBER or STRING scalar at ${reader.path}")
        }
    }

    override fun toJson(writer: JsonWriter, value: ConfigScalar?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        val num = value.numericValue
        if (num != null) {
            writer.value(num)
        } else {
            writer.value(value.textValue)
        }
    }
}

@JsonClass(generateAdapter = true)
data class RemoteConfigItem(
    val key: String,
    val value: ConfigScalar,
    val unit: String = "",
    val effectiveFrom: String,
    val sourceName: String,
    val sourceUrl: String = "",
    val lastVerified: String = UNVERIFIED_MARKER,
    val asOf: String? = null,
    val label: String? = null,
    val category: String? = null,
    val previousValue: Double? = null,
    val reviewBy: String? = null,
    val evidenceNote: String = ""
)

@JsonClass(generateAdapter = true)
data class RemoteConfigDocument(
    val schemaVersion: Int,
    val dataVersion: String,
    val publishedOn: String,
    val items: List<RemoteConfigItem> = emptyList(),
    val taxYears: List<TaxYearRules>? = null,
    val gstSlabs: List<Double>? = null,
    val advanceTaxThreshold: Double? = null,
    val advanceTaxSchedule: List<AdvanceTaxInstallmentRule>? = null,
    val apyTable: List<ApyContributionRow>? = null,
    val pmsymTable: List<PmsymContributionRow>? = null,
    val seniorPensionSchemes: List<SeniorSchemeStatusRule>? = null,
    val assetAllocationMatrix: List<AssetAllocationRow>? = null,
    val bankFdRates: List<BankFdRateSeed>? = null,
    val articles: List<RemoteArticleRecord>? = null
)

data class ResolvedConfigItem(
    val key: String,
    val label: String,
    val category: ConfigCategory,
    val fileName: String,
    val valueText: String,
    val numericValue: Double?,
    val unit: String,
    val effectiveFrom: String,
    val asOfDate: String,
    val sourceName: String,
    val sourceUrl: String,
    val lastVerified: String,
    val source: ConfigValueSource,
    val defaultValueText: String,
    val defaultNumericValue: Double?,
    val reviewBy: String = "",
    val evidenceNote: String = ""
) {
    val isUnverified: Boolean
        get() = source != ConfigValueSource.MANUAL && lastVerified.equals(UNVERIFIED_MARKER, ignoreCase = true)

    val isOverridden: Boolean
        get() = source == ConfigValueSource.MANUAL

    val isEditableNumeric: Boolean
        get() = defaultNumericValue != null || numericValue != null

    val effectiveReviewBy: String
        get() = reviewBy.ifBlank {
            DataSourceResolver.computeDefaultReviewBy(category, key, lastVerified)
        }

    val sourceHost: String
        get() = RemoteConfigValidator.extractHttpsHost(sourceUrl) ?: ""

    fun isReviewDue(nowMillis: Long = System.currentTimeMillis()): Boolean =
        DataSourceResolver.isDatePastReviewBy(effectiveReviewBy, nowMillis)
}

data class SyncStatus(
    val lastSyncAttemptMillis: Long = 0L,
    val lastSyncSuccessMillis: Long = 0L,
    val lastResultMessage: String = "Using built-in seed data",
    val lastResultSuccess: Boolean = true,
    val isSyncing: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ManualOverrideRecord(val key: String, val value: String, val updatedOnDate: String = "")

@JsonClass(generateAdapter = true)
data class ManualOverridesExport(
    val schemaVersion: Int = 1,
    val exportedOn: String,
    val overrides: List<ManualOverrideRecord> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BankFdRateSeed(
    val bankId: String,
    val bankName: String,
    val generalRate: Double,
    val seniorRate: Double,
    val tenureLabel: String = "1Y - 3Y"
)

@JsonClass(generateAdapter = true)
data class RemoteArticleRecord(
    val id: String,
    val title: String,
    val summary: String,
    val category: String,
    val lastReviewed: String,
    val tags: List<String> = emptyList(),
    val assetPath: String? = null,
    val markdownBody: String? = null,
    val sourceName: String = "LoanJB Offline Library"
)

@JsonClass(generateAdapter = true)
data class AdvanceTaxInstallmentRule(
    val dueDateLabel: String,
    val calendarMonth: Int,
    val calendarDay: Int,
    val cumulativePercent: Double,
    val label: String
)

@JsonClass(generateAdapter = true)
data class TaxSlabBand(val upTo: Double? = null, val ratePercent: Double)

@JsonClass(generateAdapter = true)
data class SurchargeBand(val aboveIncome: Double, val ratePercent: Double)

@JsonClass(generateAdapter = true)
data class TaxRegimeRules(
    val regimeId: String,
    val displayName: String,
    val standardDeductionSalaried: Double = 75000.0,
    val rebateIncomeLimit: Double = 1200000.0,
    val maxRebateAmount: Double = 60000.0,
    val rebateMarginalRelief: Boolean = true,
    val slabsGeneral: List<TaxSlabBand> = emptyList(),
    val slabsSenior: List<TaxSlabBand>? = null,
    val slabsSuperSenior: List<TaxSlabBand>? = null,
    val surchargeBands: List<SurchargeBand> = emptyList(),
    val surchargeMarginalRelief: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TaxDeductionRule(
    val id: String,
    val label: String,
    val section: String,
    val capGeneral: Double? = null,
    val capSenior: Double? = null,
    val allowedInOld: Boolean = true,
    val allowedInNew: Boolean = false,
    val hint: String = ""
)

@JsonClass(generateAdapter = true)
data class TaxYearRules(
    val fyCode: String,
    val ayCode: String,
    val lawReference: String,
    val effectiveFrom: String,
    val cessPercent: Double = 4.0,
    val newRegime: TaxRegimeRules,
    val oldRegime: TaxRegimeRules,
    val deductions: List<TaxDeductionRule> = emptyList()
)

data class TaxRulesCatalog(
    val taxYears: List<TaxYearRules> = emptyList(),
    val gstSlabs: List<Double> = listOf(0.0, 3.0, 5.0, 12.0, 18.0, 28.0),
    val advanceTaxThreshold: Double = 10000.0,
    val advanceTaxSchedule: List<AdvanceTaxInstallmentRule> = emptyList(),
    val hraMetroPercent: Double = 50.0,
    val hraNonMetroPercent: Double = 40.0,
    val fdTdsGeneralThreshold: Double = 50000.0,
    val fdTdsSeniorThreshold: Double = 100000.0,
    val tdsRateWithPan: Double = 10.0,
    val tdsRateWithoutPan: Double = 20.0,
    val dataVersion: String = "2026.12.1",
    val publishedOn: String = "2026-12-07",
    val asOfDateFormatted: String = "07 Dec 2026",
    val sourceName: String = "Income Tax Act & Finance Act India",
    val sourceUrl: String = "https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1",
    val lastVerified: String = "2026-12-07",
    val source: ConfigValueSource = ConfigValueSource.BUILT_IN
)

@JsonClass(generateAdapter = true)
data class ApyContributionRow(
    val entryAge: Int,
    val pension1000: Double,
    val pension2000: Double,
    val pension3000: Double,
    val pension4000: Double,
    val pension5000: Double
) {
    fun contributionForSlab(slab: Int): Double = when (slab) {
        1000 -> pension1000
        2000 -> pension2000
        3000 -> pension3000
        4000 -> pension4000
        else -> pension5000
    }
}

@JsonClass(generateAdapter = true)
data class PmsymContributionRow(val entryAge: Int, val monthlyContribution: Double)

@JsonClass(generateAdapter = true)
data class SeniorSchemeStatusRule(
    val id: String,
    val name: String,
    val shortName: String,
    val status: String,
    val statusLabel: String,
    val statusNote: String,
    val closedOn: String? = null,
    val ratePercent: Double,
    val payoutFrequency: String = "QUARTERLY",
    val tenureYears: Int = 5,
    val maxInvestmentCap: Double? = null,
    val minAge: Int = 60,
    val sovereignIssuer: String = "",
    val existingHoldersNote: String = ""
) {
    val isClosed: Boolean
        get() = status.equals("CLOSED", ignoreCase = true)
}

@JsonClass(generateAdapter = true)
data class AssetAllocationRow(
    val ageMin: Int,
    val ageMax: Int,
    val ageBandLabel: String,
    val riskProfile: String,
    val equityPercent: Double,
    val debtPercent: Double,
    val goldPercent: Double,
    val cashLiquidPercent: Double,
    val horizonHint: String = "",
    val rebalanceNote: String = ""
)

data class RetirementSchemesCatalog(
    val apyTable: List<ApyContributionRow> = emptyList(),
    val apyCorpusMultipliers: Map<Int, Double> = emptyMap(),
    val pmsymTable: List<PmsymContributionRow> = emptyList(),
    val pmsymAssuredPension: Double = 3000.0,
    val pmsymIncomeCeiling: Double = 15000.0,
    val seniorPensionSchemes: List<SeniorSchemeStatusRule> = emptyList(),
    val assetAllocationMatrix: List<AssetAllocationRow> = emptyList(),
    val dataVersion: String = "2026.12.1",
    val publishedOn: String = "2026-12-07",
    val asOfDateFormatted: String = "07 Dec 2026",
    val sourceName: String = "PFRDA / EPFO / Ministry of Finance India",
    val lastVerified: String = "2026-12-07",
    val source: ConfigValueSource = ConfigValueSource.BUILT_IN
)

object RemoteConfigMoshi {
    val instance: Moshi by lazy {
        Moshi.Builder()
            .add(ConfigScalar::class.java, ConfigScalarJsonAdapter())
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
}
