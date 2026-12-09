package com.jyotirmoyb.loan.features.emi.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.domain.CalculationInput
import com.jyotirmoyb.loan.domain.CalculationResult
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.CurrencyFormatter
import com.jyotirmoyb.loan.domain.LoanCalculationEngine
import com.jyotirmoyb.loan.domain.LoanCategory
import com.jyotirmoyb.loan.domain.LoanDecisionAnalyticsEngine
import com.jyotirmoyb.loan.domain.PrepayVsSipWinner
import com.jyotirmoyb.loan.domain.PrepaymentMode
import com.jyotirmoyb.loan.domain.PrepaymentRule
import com.jyotirmoyb.loan.ui.theme.InterestAmber
import com.jyotirmoyb.loan.ui.theme.MonoSmallStyle
import com.jyotirmoyb.loan.ui.theme.PrincipalEmerald
import com.jyotirmoyb.loan.ui.theme.SavingsGreen
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun WhatIfPrepaymentCard(
    input: CalculationInput,
    baseResult: CalculationResult,
    category: LoanCategory?,
    currency: CurrencyCode,
    onApplyPrepaymentRule: (PrepaymentRule) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!baseResult.isValid || baseResult.monthlyEmi <= 0.0) return

    var showDialog by remember { mutableStateOf(false) }
    var extraMonthlyFloat by remember(input.principal, input.annualRate, input.tenureMonths) {
        mutableFloatStateOf(0f)
    }
    var oneExtraEmiPerYear by remember(input.principal, input.annualRate, input.tenureMonths) {
        mutableStateOf(false)
    }
    var expectedSipReturn by remember { mutableFloatStateOf(12f) }

    val stepSize = if (currency == CurrencyCode.USD) 50f else 1000f
    val maxExtra = max(
        stepSize * 5f,
        ((baseResult.monthlyEmi.toFloat() / stepSize).roundToInt() * stepSize).coerceAtMost(
            if (currency == CurrencyCode.USD) 5000f else 100_000f
        )
    )

    val activeRule: PrepaymentRule? = remember(extraMonthlyFloat, oneExtraEmiPerYear, baseResult.monthlyEmi) {
        when {
            extraMonthlyFloat >= stepSize -> PrepaymentRule(
                amount = extraMonthlyFloat.toDouble(),
                startMonth = 1,
                isRecurring = true,
                intervalMonths = 1,
                mode = PrepaymentMode.REDUCE_TENURE.name
            )
            oneExtraEmiPerYear -> PrepaymentRule(
                amount = LoanCalculationEngine.roundPaisa(baseResult.monthlyEmi),
                startMonth = 12.coerceAtMost(input.tenureMonths),
                isRecurring = true,
                intervalMonths = 12,
                mode = PrepaymentMode.REDUCE_TENURE.name
            )
            else -> null
        }
    }

    val simulatedResult: CalculationResult? = remember(input, activeRule, category) {
        if (activeRule == null) {
            null
        } else {
            val simInput = input.copy(
                prepaymentEnabled = true,
                prepayments = input.prepayments + activeRule
            )
            LoanCalculationEngine.calculate(simInput, category)
        }
    }

    val interestSaved = simulatedResult?.let {
        LoanCalculationEngine.roundPaisa((baseResult.totalInterest - it.totalInterest).coerceAtLeast(0.0))
    } ?: 0.0
    val monthsSaved = simulatedResult?.let {
        (baseResult.actualTenureMonths - it.actualTenureMonths).coerceAtLeast(0)
    } ?: 0

    // Sleek single-line trigger pill that preserves full vertical height for the amortization schedule
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { showDialog = true }
            .testTag("results_whatif_header"),
        shape = RoundedCornerShape(10.dp),
        color = SavingsGreen.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, SavingsGreen.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = SavingsGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.emi_whatif_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SavingsGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.emi_whatif_one_extra_emi),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Bolt,
                        contentDescription = null,
                        tint = SavingsGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.emi_whatif_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .testTag("results_whatif_card"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.emi_whatif_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.emi_whatif_extra_monthly,
                                CurrencyFormatter.format(extraMonthlyFloat.toDouble(), currency, false)
                            ),
                            style = MonoSmallStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (activeRule != null) {
                            TextButton(
                                onClick = {
                                    extraMonthlyFloat = 0f
                                    oneExtraEmiPerYear = false
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("results_whatif_clear_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.emi_whatif_clear),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Slider(
                        value = extraMonthlyFloat,
                        onValueChange = { raw ->
                            val snapped = ((raw / stepSize).roundToInt() * stepSize).coerceIn(0f, maxExtra)
                            extraMonthlyFloat = snapped
                            if (snapped >= stepSize) {
                                oneExtraEmiPerYear = false
                            }
                        },
                        valueRange = 0f..maxExtra,
                        colors = SliderDefaults.colors(
                            thumbColor = SavingsGreen,
                            activeTrackColor = SavingsGreen
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("results_whatif_slider")
                    )

                    val quickMonthlyPresets: List<Pair<String, Float>> = when (currency) {
                        CurrencyCode.USD -> listOf("+$100/mo" to 100f, "+$250/mo" to 250f)
                        CurrencyCode.INR, CurrencyCode.NPR -> listOf(
                            "+${currency.symbol}5K/mo" to 5_000f,
                            "+${currency.symbol}10K/mo" to 10_000f
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickMonthlyPresets.forEach { (chipLabel, chipVal) ->
                            val clampedVal = chipVal.coerceAtMost(maxExtra)
                            FilterChip(
                                selected = !oneExtraEmiPerYear && kotlin.math.abs(extraMonthlyFloat - clampedVal) < 1f,
                                onClick = {
                                    oneExtraEmiPerYear = false
                                    extraMonthlyFloat = clampedVal
                                },
                                label = {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("results_whatif_preset_${chipVal.toInt()}")
                            )
                        }
                        FilterChip(
                            selected = oneExtraEmiPerYear,
                            onClick = {
                                val next = !oneExtraEmiPerYear
                                oneExtraEmiPerYear = next
                                if (next) extraMonthlyFloat = 0f
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.emi_whatif_one_extra_emi),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("results_whatif_extra_emi_chip")
                        )
                    }

                    if (simulatedResult != null && (interestSaved > 0.0 || monthsSaved > 0)) {
                        Surface(
                            color = SavingsGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SavingsGreen.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("results_whatif_savings_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Savings,
                                    contentDescription = null,
                                    tint = SavingsGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.emi_whatif_savings_summary,
                                        CurrencyFormatter.format(interestSaved, currency, false),
                                        monthsSaved,
                                        simulatedResult.loanFreeDateLabel
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SavingsGreen
                                )
                            }
                        }

                        // Prepay Loan vs. Invest in SIP Arbitrage Card
                        val equivalentMonthlyExtra = if (oneExtraEmiPerYear) {
                            baseResult.monthlyEmi / 12.0
                        } else {
                            extraMonthlyFloat.toDouble()
                        }
                        val sipComparison = remember(
                            equivalentMonthlyExtra,
                            interestSaved,
                            monthsSaved,
                            baseResult.actualTenureMonths,
                            expectedSipReturn
                        ) {
                            LoanDecisionAnalyticsEngine.comparePrepayVsSip(
                                monthlyExtraAmount = equivalentMonthlyExtra,
                                prepayInterestSaved = interestSaved,
                                prepayMonthsSaved = monthsSaved,
                                comparisonMonths = baseResult.actualTenureMonths,
                                expectedSipReturnPercent = expectedSipReturn.toDouble()
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("results_prepay_vs_sip_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.TrendingUp,
                                        contentDescription = null,
                                        tint = PrincipalEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.emi_prepay_vs_sip_title),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.emi_prepay_vs_sip_return_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    listOf(10f, 12f, 14f).forEach { ratePct ->
                                        val selected = kotlin.math.abs(expectedSipReturn - ratePct) < 0.1f
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { expectedSipReturn = ratePct }
                                                .testTag("results_sip_rate_${ratePct.toInt()}")
                                        ) {
                                            Text(
                                                text = "${ratePct.toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.emi_prepay_vs_sip_prepay_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = CurrencyFormatter.format(sipComparison.prepayInterestSaved, currency, false),
                                            style = MonoSmallStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = SavingsGreen
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = stringResource(R.string.emi_prepay_vs_sip_sip_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = CurrencyFormatter.format(sipComparison.sipNetGain, currency, false),
                                            style = MonoSmallStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = PrincipalEmerald
                                        )
                                    }
                                }
                                val verdictText = when (sipComparison.winner) {
                                    PrepayVsSipWinner.SIP -> stringResource(
                                        R.string.emi_prepay_vs_sip_verdict_sip,
                                        CurrencyFormatter.format(sipComparison.netAdvantageAmount, currency, false)
                                    )
                                    PrepayVsSipWinner.PREPAY -> stringResource(
                                        R.string.emi_prepay_vs_sip_verdict_prepay,
                                        CurrencyFormatter.format(sipComparison.netAdvantageAmount, currency, false)
                                    )
                                    PrepayVsSipWinner.TIE -> stringResource(R.string.emi_prepay_vs_sip_verdict_tie)
                                }
                                Text(
                                    text = verdictText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sipComparison.winner == PrepayVsSipWinner.PREPAY) SavingsGreen else InterestAmber,
                                    modifier = Modifier.testTag("results_prepay_vs_sip_verdict")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (activeRule != null && (interestSaved > 0.0 || monthsSaved > 0)) {
                    Button(
                        onClick = {
                            onApplyPrepaymentRule(activeRule)
                            extraMonthlyFloat = 0f
                            oneExtraEmiPerYear = false
                            showDialog = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("results_whatif_apply_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.emi_whatif_apply_btn),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
