package com.jyotirmoyb.loan.features.emi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.domain.AffordabilityStatus
import com.jyotirmoyb.loan.domain.CalculationResult
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.CurrencyFormatter
import com.jyotirmoyb.loan.domain.LoanDecisionAnalyticsEngine
import com.jyotirmoyb.loan.ui.theme.DangerRed
import com.jyotirmoyb.loan.ui.theme.InterestAmber
import com.jyotirmoyb.loan.ui.theme.MonoMediumStyle
import com.jyotirmoyb.loan.ui.theme.MonoSmallStyle
import com.jyotirmoyb.loan.ui.theme.PrincipalEmerald
import com.jyotirmoyb.loan.ui.theme.SavingsGreen
import com.jyotirmoyb.loan.ui.theme.SlateNavy
import com.jyotirmoyb.loan.ui.theme.TealPrimary
import java.util.Locale
import kotlin.math.abs

@Composable
private fun CompactPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
            }
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun EmiModeAndResetRow(
    reverseEmiMode: Boolean,
    onSetReverseEmiMode: (Boolean) -> Unit,
    onResetCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
        ) {
            CompactPillChip(
                label = stringResource(R.string.emi_mode_by_amount),
                selected = !reverseEmiMode,
                onClick = { onSetReverseEmiMode(false) },
                modifier = Modifier.testTag("emi_mode_by_amount_chip")
            )
            CompactPillChip(
                label = stringResource(R.string.emi_mode_by_budget),
                selected = reverseEmiMode,
                onClick = { onSetReverseEmiMode(true) },
                modifier = Modifier.testTag("emi_mode_by_budget_chip")
            )
        }

        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onResetCalculator)
                .testTag("emi_reset_all_btn"),
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.emi_reset_calculator),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun QuickAmountPresetRow(
    currentAmount: Double,
    currency: CurrencyCode,
    onSelectAmount: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets: List<Pair<String, Double>> = when (currency) {
        CurrencyCode.USD -> listOf(
            "$10K" to 10_000.0,
            "$25K" to 25_000.0,
            "$50K" to 50_000.0,
            "$100K" to 100_000.0,
            "$250K" to 250_000.0
        )
        CurrencyCode.INR, CurrencyCode.NPR -> listOf(
            "${currency.symbol}5L" to 500_000.0,
            "${currency.symbol}10L" to 1_000_000.0,
            "${currency.symbol}25L" to 2_500_000.0,
            "${currency.symbol}50L" to 5_000_000.0,
            "${currency.symbol}1Cr" to 10_000_000.0
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { (label, value) ->
            CompactPillChip(
                label = label,
                selected = abs(currentAmount - value) < 1.0,
                onClick = { onSelectAmount(value) },
                modifier = Modifier.testTag("emi_amount_preset_${value.toLong()}")
            )
        }
    }
}

@Composable
internal fun ReverseEmiBudgetCard(
    targetMonthlyEmi: Double,
    computedPrincipal: Double,
    currency: CurrencyCode,
    onTargetEmiChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val budgetPresets: List<Pair<String, Double>> = when (currency) {
        CurrencyCode.USD -> listOf(
            "$500" to 500.0,
            "$1K" to 1_000.0,
            "$2K" to 2_000.0,
            "$3K" to 3_000.0,
            "$5K" to 5_000.0
        )
        CurrencyCode.INR, CurrencyCode.NPR -> listOf(
            "${currency.symbol}15K" to 15_000.0,
            "${currency.symbol}25K" to 25_000.0,
            "${currency.symbol}40K" to 40_000.0,
            "${currency.symbol}60K" to 60_000.0,
            "${currency.symbol}1L" to 100_000.0
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AmountField(
            amount = targetMonthlyEmi,
            currency = currency,
            onAmountChange = onTargetEmiChange,
            label = "${stringResource(R.string.emi_target_budget_label)} (${currency.symbol})"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            budgetPresets.forEach { (label, value) ->
                CompactPillChip(
                    label = label,
                    selected = abs(targetMonthlyEmi - value) < 1.0,
                    onClick = { onTargetEmiChange(value) },
                    modifier = Modifier.testTag("emi_budget_preset_${value.toLong()}")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("emi_reverse_max_principal")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.emi_max_eligible_principal_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Text(
                    text = CurrencyFormatter.format(computedPrincipal, currency, false),
                    style = MonoMediumStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun QuickTenurePresetRow(
    tenureMonths: Int,
    inYears: Boolean,
    onSelectMonths: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets: List<Pair<String, Int>> = if (inYears) {
        listOf(
            "3Y" to 36,
            "5Y" to 60,
            "10Y" to 120,
            "15Y" to 180,
            "20Y" to 240,
            "30Y" to 360
        )
    } else {
        listOf(
            "12M" to 12,
            "24M" to 24,
            "36M" to 36,
            "60M" to 60,
            "120M" to 120,
            "240M" to 240
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { (label, months) ->
            CompactPillChip(
                label = label,
                selected = tenureMonths == months,
                onClick = { onSelectMonths(months) },
                modifier = Modifier.testTag("emi_tenure_preset_$months")
            )
        }
    }
}

@Composable
internal fun StickyLiveEmiSummaryBar(
    result: CalculationResult,
    currency: CurrencyCode,
    onCalculateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateNavy,
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("emi_sticky_summary_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = CurrencyFormatter.format(result.monthlyEmi, currency, false),
                        style = MonoMediumStyle,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = result.loanFreeDateLabel,
                        style = MonoSmallStyle,
                        color = PrincipalEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    text = stringResource(
                        R.string.ui_txt_interest,
                        CurrencyFormatter.formatShortLabel(result.totalInterest, currency),
                        String.format(Locale.US, "%.1f", result.interestToPrincipalPercent)
                    ),
                    style = MonoSmallStyle,
                    color = InterestAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onCalculateClick,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("emi_sticky_schedule_btn")
            ) {
                Text(
                    text = stringResource(R.string.emi_sticky_schedule_cta),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
internal fun AffordabilityFoirMeterCard(
    monthlyIncome: Double,
    proposedMonthlyEmi: Double,
    existingMonthlyEmi: Double,
    currency: CurrencyCode,
    modifier: Modifier = Modifier
) {
    if (monthlyIncome <= 0.0 || proposedMonthlyEmi <= 0.0) return

    val summary = remember(monthlyIncome, proposedMonthlyEmi, existingMonthlyEmi) {
        LoanDecisionAnalyticsEngine.evaluateAffordability(
            monthlyIncome = monthlyIncome,
            proposedMonthlyEmi = proposedMonthlyEmi,
            existingMonthlyEmi = existingMonthlyEmi
        )
    }

    val accentColor = when (summary.status) {
        AffordabilityStatus.SAFE -> SavingsGreen
        AffordabilityStatus.STRETCHED -> InterestAmber
        AffordabilityStatus.RISKY -> DangerRed
        AffordabilityStatus.NO_INCOME -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (summary.status) {
        AffordabilityStatus.SAFE -> stringResource(R.string.emi_foir_safe)
        AffordabilityStatus.STRETCHED -> stringResource(R.string.emi_foir_stretched)
        AffordabilityStatus.RISKY -> stringResource(R.string.emi_foir_risky)
        AffordabilityStatus.NO_INCOME -> ""
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("emi_affordability_foir_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.emi_foir_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.testTag("emi_foir_status_label")
                )
            }
            LinearProgressIndicator(
                progress = { (summary.combinedFoirPercent.toFloat() / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.18f)
            )
            Text(
                text = stringResource(
                    R.string.emi_foir_detail,
                    String.format(Locale.US, "%.1f", summary.proposedPercent),
                    CurrencyFormatter.formatShortLabel(summary.monthlyIncome, currency)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.existingMonthlyEmi > 0.0) {
                Text(
                    text = stringResource(
                        R.string.emi_foir_with_existing,
                        String.format(Locale.US, "%.1f", summary.combinedFoirPercent),
                        CurrencyFormatter.format(summary.existingMonthlyEmi, currency, false)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
        }
    }
}

