package com.jyotirmoyb.loan.features.emi.results

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.jyotirmoyb.loan.domain.LoanDecisionAnalyticsEngine
import com.jyotirmoyb.loan.ui.components.FintechCard
import com.jyotirmoyb.loan.ui.components.SectionAccentHeader
import com.jyotirmoyb.loan.ui.theme.DangerRed
import com.jyotirmoyb.loan.ui.theme.InterestAmber
import com.jyotirmoyb.loan.ui.theme.MonoMediumStyle
import com.jyotirmoyb.loan.ui.theme.MonoSmallStyle
import com.jyotirmoyb.loan.ui.theme.PrincipalEmerald
import com.jyotirmoyb.loan.ui.theme.SavingsGreen
import java.util.Locale

@Composable
fun CrossoverAndMilestonesCard(
    result: CalculationResult,
    modifier: Modifier = Modifier
) {
    val summary = remember(result) { LoanDecisionAnalyticsEngine.computeMilestones(result) }
    if (summary.crossoverMonthNumber == null && summary.milestones.isEmpty()) return

    FintechCard(modifier = modifier.testTag("results_milestones_card")) {
        SectionAccentHeader(
            title = stringResource(R.string.emi_milestones_title),
            badge = result.loanFreeDateLabel,
            accentColor = PrincipalEmerald
        )
        Spacer(Modifier.height(10.dp))

        if (summary.crossoverMonthNumber != null && summary.crossoverMonthLabel != null) {
            Surface(
                color = SavingsGreen.copy(alpha = 0.09f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SavingsGreen.copy(alpha = 0.30f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("results_crossover_callout")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapVert,
                        contentDescription = null,
                        tint = SavingsGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.emi_milestones_crossover_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.emi_milestones_crossover_value,
                                summary.crossoverMonthNumber,
                                summary.crossoverMonthLabel
                            ),
                            style = MonoMediumStyle,
                            fontWeight = FontWeight.Bold,
                            color = SavingsGreen
                        )
                    }
                }
            }
        }

        if (summary.milestones.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                summary.milestones.forEach { milestone ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("results_milestone_${milestone.percentPaid}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Flag,
                                    contentDescription = null,
                                    tint = PrincipalEmerald,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.emi_milestones_paid_pct,
                                        milestone.percentPaid
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrincipalEmerald,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = milestone.monthLabel,
                                style = MonoSmallStyle,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EffectiveAprBreakdownCard(
    input: CalculationInput,
    result: CalculationResult,
    currency: CurrencyCode,
    modifier: Modifier = Modifier
) {
    val apr = remember(input, result) { LoanDecisionAnalyticsEngine.computeEffectiveApr(input, result) }
    val accent = if (apr.aprSpreadPercent > 0.05) InterestAmber else PrincipalEmerald

    FintechCard(
        containerColor = accent.copy(alpha = 0.06f),
        borderColor = accent.copy(alpha = 0.30f),
        modifier = modifier.testTag("results_apr_breakdown_card")
    ) {
        SectionAccentHeader(
            title = stringResource(R.string.emi_eff_apr_card_title),
            badge = stringResource(
                R.string.emi_eff_apr_value,
                String.format(Locale.US, "%.2f", apr.effectiveAprPercent)
            ),
            accentColor = accent
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InsightMetricTile(
                label = stringResource(R.string.emi_eff_apr_nominal),
                value = stringResource(
                    R.string.emi_eff_apr_value,
                    String.format(Locale.US, "%.2f", apr.nominalRatePercent)
                ),
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            InsightMetricTile(
                label = stringResource(R.string.emi_eff_apr_label),
                value = stringResource(
                    R.string.emi_eff_apr_value,
                    String.format(Locale.US, "%.2f", apr.effectiveAprPercent)
                ),
                valueColor = accent,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InsightMetricTile(
                label = stringResource(R.string.emi_eff_apr_upfront),
                value = CurrencyFormatter.format(apr.upfrontChargesTotal, currency),
                valueColor = if (apr.upfrontChargesTotal > 0.0) InterestAmber else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            InsightMetricTile(
                label = stringResource(R.string.emi_eff_apr_net_disbursed),
                value = CurrencyFormatter.format(apr.netDisbursedAmount, currency),
                valueColor = PrincipalEmerald,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun RbiRateHikeStressTestCard(
    input: CalculationInput,
    result: CalculationResult,
    currency: CurrencyCode,
    modifier: Modifier = Modifier
) {
    if (!result.isValid || result.schedule.size <= 1) return

    var selectedDelta by remember { mutableDoubleStateOf(0.5) }
    val stress = remember(input, result, selectedDelta) {
        LoanDecisionAnalyticsEngine.simulateRbiRateHike(input, result, selectedDelta)
    }

    FintechCard(
        containerColor = DangerRed.copy(alpha = 0.05f),
        borderColor = DangerRed.copy(alpha = 0.30f),
        modifier = modifier.testTag("results_rbi_stress_card")
    ) {
        SectionAccentHeader(
            title = stringResource(R.string.emi_rbi_stress_title),
            badge = String.format(Locale.US, "+%.2f%%", selectedDelta),
            accentColor = DangerRed
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                R.string.emi_rbi_stress_subtitle,
                stress.startAfterMonth,
                String.format(Locale.US, "%.2f", stress.baseAnnualRate),
                String.format(Locale.US, "%.2f", stress.shockedAnnualRate)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val deltas = listOf(
                0.5 to "results_rbi_delta_50",
                1.0 to "results_rbi_delta_100",
                1.5 to "results_rbi_delta_150"
            )
            deltas.forEach { (delta, tag) ->
                val isSelected = selectedDelta == delta
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedDelta = delta },
                    label = {
                        Text(
                            text = String.format(Locale.US, "+%.2f%%", delta),
                            style = MonoSmallStyle,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DangerRed.copy(alpha = 0.16f),
                        selectedLabelColor = DangerRed
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(tag)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .testTag("results_rbi_option_a")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = stringResource(R.string.emi_rbi_opt_higher_emi),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = InterestAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.emi_rbi_emi_increase,
                            CurrencyFormatter.format(stress.emiIncreaseAmount, currency)
                        ),
                        style = MonoMediumStyle,
                        fontWeight = FontWeight.Bold,
                        color = DangerRed
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.emi_rbi_extra_interest,
                            CurrencyFormatter.formatCompact(stress.extraInterestHigherEmiOption, currency)
                        ),
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .testTag("results_rbi_option_b")
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = stringResource(R.string.emi_rbi_opt_longer_tenure),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DangerRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    if (stress.isNegativeAmortization) {
                        Text(
                            text = stringResource(R.string.emi_rbi_neg_amort),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = DangerRed
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.emi_rbi_extra_months,
                                stress.extraMonthsLongerTenureOption
                            ),
                            style = MonoMediumStyle,
                            fontWeight = FontWeight.Bold,
                            color = DangerRed
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.emi_rbi_extra_interest,
                                CurrencyFormatter.formatCompact(stress.extraInterestLongerTenureOption, currency)
                            ),
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MonoMediumStyle,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
