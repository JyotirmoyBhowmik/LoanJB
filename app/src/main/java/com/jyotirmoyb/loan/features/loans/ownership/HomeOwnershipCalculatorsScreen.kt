package com.jyotirmoyb.loan.features.loans.ownership

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.data.AppContainer
import com.jyotirmoyb.loan.data.remote.ResolvedConfigItem
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.CurrencyFormatter
import com.jyotirmoyb.loan.domain.HomeLoanTcoEngine
import com.jyotirmoyb.loan.domain.HomeLoanTcoInput
import com.jyotirmoyb.loan.domain.HomeLoanTcoResult
import com.jyotirmoyb.loan.domain.IndianStateStampPreset
import com.jyotirmoyb.loan.domain.PrepayVsSipEngine
import com.jyotirmoyb.loan.domain.PrepayVsSipInput
import com.jyotirmoyb.loan.domain.PrepayVsSipResult
import com.jyotirmoyb.loan.domain.RentVsBuyEngine
import com.jyotirmoyb.loan.domain.RentVsBuyInput
import com.jyotirmoyb.loan.domain.RentVsBuyResult
import com.jyotirmoyb.loan.features.emi.AmountField
import com.jyotirmoyb.loan.ui.components.FintechCard
import com.jyotirmoyb.loan.ui.components.NumericInputField
import com.jyotirmoyb.loan.ui.components.ValueSourceBadgesRow
import com.jyotirmoyb.loan.ui.designsystem.FinancialDisclaimerBanner
import com.jyotirmoyb.loan.ui.designsystem.LoanJBSpacing
import com.jyotirmoyb.loan.ui.theme.InterestAmber
import com.jyotirmoyb.loan.ui.theme.MonoMediumStyle
import com.jyotirmoyb.loan.ui.theme.PrincipalEmerald
import com.jyotirmoyb.loan.ui.theme.SavingsGreen
import com.jyotirmoyb.loan.util.ResultShareActionsRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeOwnershipUiState(
    val currency: CurrencyCode = CurrencyCode.INR,
    val prepayInput: PrepayVsSipInput = PrepayVsSipInput(),
    val prepayResult: PrepayVsSipResult = PrepayVsSipEngine.compute(PrepayVsSipInput()),
    val rentBuyInput: RentVsBuyInput = RentVsBuyInput(),
    val rentBuyResult: RentVsBuyResult = RentVsBuyEngine.compute(RentVsBuyInput()),
    val tcoInput: HomeLoanTcoInput = HomeLoanTcoInput(),
    val tcoResult: HomeLoanTcoResult = HomeLoanTcoEngine.compute(HomeLoanTcoInput()),
    val stampDutySourceItem: ResolvedConfigItem? = null,
    val registrationSourceItem: ResolvedConfigItem? = null
)

class HomeOwnershipViewModel(application: Application) : AndroidViewModel(application) {
    private val ratesRepo = AppContainer.provideRatesRepository(application)
    private val prefsRepo = AppContainer.providePreferencesRepository(application)

    private val prepayInputFlow = MutableStateFlow(PrepayVsSipInput())
    private val rentBuyInputFlow = MutableStateFlow(RentVsBuyInput())
    private val tcoInputFlow = MutableStateFlow(HomeLoanTcoInput())

    val uiState: StateFlow<HomeOwnershipUiState> = combine(
        prefsRepo.preferencesFlow,
        ratesRepo.resolvedMapFlow,
        prepayInputFlow,
        rentBuyInputFlow,
        tcoInputFlow
    ) { prefs, resolvedMap, prepayIn, rentBuyIn, tcoIn ->
        val preset = HomeLoanTcoEngine.statePresets.firstOrNull { it.stateCode == tcoIn.stateCode }
            ?: HomeLoanTcoEngine.statePresets.first()
        val stampItem = resolvedMap[preset.stampDutyKey]
        val regItem = resolvedMap[preset.registrationKey]
        HomeOwnershipUiState(
            currency = prefs.currency,
            prepayInput = prepayIn,
            prepayResult = PrepayVsSipEngine.compute(prepayIn),
            rentBuyInput = rentBuyIn,
            rentBuyResult = RentVsBuyEngine.compute(rentBuyIn),
            tcoInput = tcoIn,
            tcoResult = HomeLoanTcoEngine.compute(tcoIn),
            stampDutySourceItem = stampItem,
            registrationSourceItem = regItem
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeOwnershipUiState()
    )

    fun updatePrepayInput(transform: (PrepayVsSipInput) -> PrepayVsSipInput) {
        prepayInputFlow.value = transform(prepayInputFlow.value)
    }

    fun updateRentBuyInput(transform: (RentVsBuyInput) -> RentVsBuyInput) {
        rentBuyInputFlow.value = transform(rentBuyInputFlow.value)
    }

    fun updateTcoInput(transform: (HomeLoanTcoInput) -> HomeLoanTcoInput) {
        tcoInputFlow.value = transform(tcoInputFlow.value)
    }

    fun selectTcoState(preset: IndianStateStampPreset) {
        tcoInputFlow.value = tcoInputFlow.value.copy(
            stateCode = preset.stateCode,
            stampDutyPct = preset.defaultStampDutyPct,
            registrationPct = preset.defaultRegistrationPct
        )
        viewModelScope.launch {
            val resolvedMap = ratesRepo.resolvedMapFlow.firstOrNull().orEmpty()
            val stampRate = resolvedMap[preset.stampDutyKey]?.numericValue ?: preset.defaultStampDutyPct
            val regRate = resolvedMap[preset.registrationKey]?.numericValue ?: preset.defaultRegistrationPct
            tcoInputFlow.value = tcoInputFlow.value.copy(
                stateCode = preset.stateCode,
                stampDutyPct = stampRate,
                registrationPct = regRate
            )
        }
    }

    fun updateTcoStampDutyPct(newPct: Double) {
        val current = tcoInputFlow.value
        tcoInputFlow.value = current.copy(stampDutyPct = newPct)
        val preset = HomeLoanTcoEngine.statePresets.firstOrNull { it.stateCode == current.stateCode } ?: return
        viewModelScope.launch {
            ratesRepo.setManualOverrideByKey(preset.stampDutyKey, newPct)
        }
    }

    fun updateTcoRegistrationPct(newPct: Double) {
        val current = tcoInputFlow.value
        tcoInputFlow.value = current.copy(registrationPct = newPct)
        val preset = HomeLoanTcoEngine.statePresets.firstOrNull { it.stateCode == current.stateCode } ?: return
        viewModelScope.launch {
            ratesRepo.setManualOverrideByKey(preset.registrationKey, newPct)
        }
    }
}

@Composable
fun PrepayVsSipScreen(
    uiState: HomeOwnershipUiState,
    onUpdateInput: ((PrepayVsSipInput) -> PrepayVsSipInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val input = uiState.prepayInput
    val result = uiState.prepayResult
    val currency = uiState.currency
    var loanRateText by remember(input.annualLoanRate) { mutableStateOf(input.annualLoanRate.toString()) }
    var remainingMonthsText by remember(input.remainingMonths) { mutableStateOf(input.remainingMonths.toString()) }
    var sipReturnText by remember(input.expectedSipReturnPct) { mutableStateOf(input.expectedSipReturnPct.toString()) }
    var ltcgTaxText by remember(input.equityLtcgTaxPct) { mutableStateOf(input.equityLtcgTaxPct.toString()) }

    val titleText = stringResource(R.string.calc_prepay_vs_sip_title)
    val subText = stringResource(R.string.calc_prepay_vs_sip_sub)
    val winnerLabel = if (result.sipWins) {
        stringResource(R.string.prepay_sip_winner_sip)
    } else {
        stringResource(R.string.prepay_sip_winner_prepay)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("prepay_vs_sip_screen"),
        contentPadding = PaddingValues(
            horizontal = LoanJBSpacing.screenHorizontal,
            vertical = LoanJBSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(LoanJBSpacing.md)
    ) {
        item(key = "prepay_sip_inputs") {
            FintechCard {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.outstandingPrincipal,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(outstandingPrincipal = v) } },
                    label = stringResource(R.string.prepay_sip_loan_balance)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.monthlySurplus,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(monthlySurplus = v) } },
                    label = stringResource(R.string.prepay_sip_monthly_surplus)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.prepay_sip_loan_rate),
                        valueText = loanRateText,
                        onValueChange = { raw ->
                            loanRateText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(annualLoanRate = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.prepay_sip_remaining_months),
                        valueText = remainingMonthsText,
                        onValueChange = { raw ->
                            remainingMonthsText = raw
                            raw.toIntOrNull()?.let { v -> onUpdateInput { it.copy(remainingMonths = v) } }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.prepay_sip_expected_return),
                        valueText = sipReturnText,
                        onValueChange = { raw ->
                            sipReturnText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(expectedSipReturnPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.prepay_sip_ltcg_tax_rate),
                        valueText = ltcgTaxText,
                        onValueChange = { raw ->
                            ltcgTaxText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(equityLtcgTaxPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "prepay_sip_results") {
            val interestSavedStr = CurrencyFormatter.format(result.interestSavedByPrepay, currency)
            val postTaxGainStr = CurrencyFormatter.format(result.sipPostTaxGains, currency)
            val netAdvStr = CurrencyFormatter.format(result.netAdvantageAmount, currency)
            val tenureSavedStr = stringResource(R.string.ui_txt_months, result.monthsSavedByPrepay.toString())

            FintechCard(modifier = Modifier.testTag("prepay_vs_sip_result_card")) {
                Text(
                    text = stringResource(R.string.prepay_sip_net_advantage, winnerLabel, netAdvStr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SavingsGreen
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                HorizontalDivider()
                Spacer(Modifier.height(LoanJBSpacing.sm))

                ResultMetricRow(
                    label = stringResource(R.string.prepay_sip_interest_saved),
                    value = interestSavedStr,
                    valueColor = PrincipalEmerald
                )
                ResultMetricRow(
                    label = stringResource(R.string.prepay_sip_tenure_saved),
                    value = tenureSavedStr,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                ResultMetricRow(
                    label = stringResource(R.string.prepay_sip_post_tax_corpus),
                    value = postTaxGainStr,
                    valueColor = SavingsGreen
                )

                Spacer(Modifier.height(LoanJBSpacing.md))
                ResultShareActionsRow(
                    title = titleText,
                    subtitle = subText,
                    metrics = listOf(
                        stringResource(R.string.prepay_sip_interest_saved) to interestSavedStr,
                        stringResource(R.string.prepay_sip_tenure_saved) to tenureSavedStr,
                        stringResource(R.string.prepay_sip_post_tax_corpus) to postTaxGainStr,
                        winnerLabel to netAdvStr
                    )
                )
            }
        }

        item(key = "prepay_sip_disclaimer") {
            FinancialDisclaimerBanner()
        }
    }
}

@Composable
fun RentVsBuyScreen(
    uiState: HomeOwnershipUiState,
    onUpdateInput: ((RentVsBuyInput) -> RentVsBuyInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val input = uiState.rentBuyInput
    val result = uiState.rentBuyResult
    val currency = uiState.currency
    var downPctText by remember(input.downPaymentPct) { mutableStateOf(input.downPaymentPct.toString()) }
    var loanRateText by remember(input.annualLoanRate) { mutableStateOf(input.annualLoanRate.toString()) }
    var tenureYearsText by remember(input.tenureYears) { mutableStateOf(input.tenureYears.toString()) }
    var rentGrowthText by remember(input.annualRentGrowthPct) { mutableStateOf(input.annualRentGrowthPct.toString()) }
    var appreciationText by remember(input.annualAppreciationPct) { mutableStateOf(input.annualAppreciationPct.toString()) }
    var oppReturnText by remember(input.opportunityReturnPct) { mutableStateOf(input.opportunityReturnPct.toString()) }

    val titleText = stringResource(R.string.calc_rent_vs_buy_title)
    val subText = stringResource(R.string.calc_rent_vs_buy_sub)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("rent_vs_buy_screen"),
        contentPadding = PaddingValues(
            horizontal = LoanJBSpacing.screenHorizontal,
            vertical = LoanJBSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(LoanJBSpacing.md)
    ) {
        item(key = "rent_buy_inputs") {
            FintechCard {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.propertyPrice,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(propertyPrice = v) } },
                    label = stringResource(R.string.rent_buy_property_price)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.monthlyRent,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(monthlyRent = v) } },
                    label = stringResource(R.string.rent_buy_monthly_rent)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_down_payment_pct),
                        valueText = downPctText,
                        onValueChange = { raw ->
                            downPctText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(downPaymentPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_loan_rate),
                        valueText = loanRateText,
                        onValueChange = { raw ->
                            loanRateText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(annualLoanRate = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_tenure_years),
                        valueText = tenureYearsText,
                        onValueChange = { raw ->
                            tenureYearsText = raw
                            raw.toIntOrNull()?.let { v -> onUpdateInput { it.copy(tenureYears = v) } }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_rent_growth),
                        valueText = rentGrowthText,
                        onValueChange = { raw ->
                            rentGrowthText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(annualRentGrowthPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_appreciation),
                        valueText = appreciationText,
                        onValueChange = { raw ->
                            appreciationText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(annualAppreciationPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_opportunity_return),
                        valueText = oppReturnText,
                        onValueChange = { raw ->
                            oppReturnText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(opportunityReturnPct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "rent_buy_results") {
            val buyWealthStr = CurrencyFormatter.format(result.netWealthBuying, currency)
            val rentWealthStr = CurrencyFormatter.format(result.netWealthRenting, currency)
            val diffStr = CurrencyFormatter.format(result.netDifference, currency)
            val emiStr = CurrencyFormatter.format(result.monthlyEmi, currency)
            val headline = if (result.buyingLeads) {
                stringResource(R.string.rent_buy_recommendation_buy, diffStr)
            } else {
                stringResource(R.string.rent_buy_recommendation_rent, diffStr)
            }

            FintechCard(modifier = Modifier.testTag("rent_vs_buy_result_card")) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SavingsGreen
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                HorizontalDivider()
                Spacer(Modifier.height(LoanJBSpacing.sm))

                ResultMetricRow(
                    label = stringResource(R.string.rent_buy_net_worth_buying),
                    value = buyWealthStr,
                    valueColor = PrincipalEmerald
                )
                ResultMetricRow(
                    label = stringResource(R.string.rent_buy_net_worth_renting),
                    value = rentWealthStr,
                    valueColor = InterestAmber
                )
                ResultMetricRow(
                    label = stringResource(R.string.results_monthly_emi),
                    value = emiStr,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(LoanJBSpacing.md))
                ResultShareActionsRow(
                    title = titleText,
                    subtitle = subText,
                    metrics = listOf(
                        stringResource(R.string.rent_buy_net_worth_buying) to buyWealthStr,
                        stringResource(R.string.rent_buy_net_worth_renting) to rentWealthStr,
                        stringResource(R.string.results_monthly_emi) to emiStr
                    )
                )
            }
        }

        item(key = "rent_buy_disclaimer") {
            FinancialDisclaimerBanner()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeLoanTcoScreen(
    uiState: HomeOwnershipUiState,
    onSelectState: (IndianStateStampPreset) -> Unit,
    onUpdateStampDutyPct: (Double) -> Unit,
    onUpdateRegistrationPct: (Double) -> Unit,
    onUpdateInput: ((HomeLoanTcoInput) -> HomeLoanTcoInput) -> Unit,
    modifier: Modifier = Modifier
) {
    val input = uiState.tcoInput
    val result = uiState.tcoResult
    val currency = uiState.currency

    var ltvText by remember(input.ltvPercent) { mutableStateOf(input.ltvPercent.toString()) }
    var rateText by remember(input.annualLoanRate) { mutableStateOf(input.annualLoanRate.toString()) }
    var tenureText by remember(input.tenureYears) { mutableStateOf(input.tenureYears.toString()) }
    var stampText by remember(input.stampDutyPct) { mutableStateOf(input.stampDutyPct.toString()) }
    var regText by remember(input.registrationPct) { mutableStateOf(input.registrationPct.toString()) }
    var procFeeText by remember(input.processingFeePct) { mutableStateOf(input.processingFeePct.toString()) }

    val titleText = stringResource(R.string.calc_home_loan_tco_title)
    val subText = stringResource(R.string.calc_home_loan_tco_sub)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_loan_tco_screen"),
        contentPadding = PaddingValues(
            horizontal = LoanJBSpacing.screenHorizontal,
            vertical = LoanJBSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(LoanJBSpacing.md)
    ) {
        item(key = "tco_inputs") {
            FintechCard {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(LoanJBSpacing.xs))
                Text(
                    text = stringResource(R.string.tco_state_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HomeLoanTcoEngine.statePresets.forEach { preset ->
                        FilterChip(
                            selected = input.stateCode == preset.stateCode,
                            onClick = { onSelectState(preset) },
                            label = { Text(preset.displayName) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tco_state_chip_${preset.stateCode}")
                        )
                    }
                }
                uiState.stampDutySourceItem?.let { item ->
                    Spacer(Modifier.height(4.dp))
                    ValueSourceBadgesRow(item = item)
                }

                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.propertyValue,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(propertyValue = v) } },
                    label = stringResource(R.string.tco_property_value)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.tco_stamp_duty_pct),
                        valueText = stampText,
                        onValueChange = { raw ->
                            stampText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateStampDutyPct(v) }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.tco_registration_pct),
                        valueText = regText,
                        onValueChange = { raw ->
                            regText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateRegistrationPct(v) }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.tco_ltv_percent),
                        valueText = ltvText,
                        onValueChange = { raw ->
                            ltvText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(ltvPercent = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.tco_processing_fee_pct),
                        valueText = procFeeText,
                        onValueChange = { raw ->
                            procFeeText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(processingFeePct = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_loan_rate),
                        valueText = rateText,
                        onValueChange = { raw ->
                            rateText = raw
                            raw.toDoubleOrNull()?.let { v -> onUpdateInput { it.copy(annualLoanRate = v) } }
                        },
                        trailingBadge = "%",
                        modifier = Modifier.weight(1f)
                    )
                    NumericInputField(
                        label = stringResource(R.string.rent_buy_tenure_years),
                        valueText = tenureText,
                        onValueChange = { raw ->
                            tenureText = raw
                            raw.toIntOrNull()?.let { v -> onUpdateInput { it.copy(tenureYears = v) } }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.insuranceTotalInr,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(insuranceTotalInr = v) } },
                    label = stringResource(R.string.tco_insurance_total)
                )
                Spacer(Modifier.height(LoanJBSpacing.sm))
                AmountField(
                    amount = input.monthlyMaintenanceInr,
                    currency = currency,
                    onAmountChange = { v -> onUpdateInput { it.copy(monthlyMaintenanceInr = v) } },
                    label = stringResource(R.string.tco_monthly_maintenance)
                )
            }
        }

        item(key = "tco_results") {
            val totalTcoStr = CurrencyFormatter.format(result.totalLifecycleCost, currency)
            val upfrontStr = CurrencyFormatter.format(result.upfrontCashNeeded, currency)
            val stampRegStr = CurrencyFormatter.format(result.stampAndRegistrationTotal, currency)
            val procGstStr = CurrencyFormatter.format(result.processingFeeWithGst, currency)
            val emiStr = CurrencyFormatter.format(result.monthlyEmi, currency)

            FintechCard(modifier = Modifier.testTag("home_loan_tco_result_card")) {
                ResultMetricRow(
                    label = stringResource(R.string.tco_total_ownership_outflow),
                    value = totalTcoStr,
                    valueColor = PrincipalEmerald
                )
                Spacer(Modifier.height(LoanJBSpacing.xs))
                HorizontalDivider()
                Spacer(Modifier.height(LoanJBSpacing.xs))
                ResultMetricRow(
                    label = stringResource(R.string.tco_upfront_cash_needed),
                    value = upfrontStr,
                    valueColor = InterestAmber
                )
                ResultMetricRow(
                    label = stringResource(R.string.tco_stamp_and_reg_cost),
                    value = stampRegStr,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                ResultMetricRow(
                    label = stringResource(R.string.tco_processing_with_gst),
                    value = procGstStr,
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                ResultMetricRow(
                    label = stringResource(R.string.results_monthly_emi),
                    value = emiStr,
                    valueColor = SavingsGreen
                )

                Spacer(Modifier.height(LoanJBSpacing.md))
                ResultShareActionsRow(
                    title = titleText,
                    subtitle = subText,
                    metrics = listOf(
                        stringResource(R.string.tco_total_ownership_outflow) to totalTcoStr,
                        stringResource(R.string.tco_upfront_cash_needed) to upfrontStr,
                        stringResource(R.string.tco_stamp_and_reg_cost) to stampRegStr,
                        stringResource(R.string.tco_processing_with_gst) to procGstStr
                    )
                )
            }
        }

        item(key = "tco_disclaimer") {
            FinancialDisclaimerBanner()
        }
    }
}

@Composable
private fun ResultMetricRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MonoMediumStyle,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
