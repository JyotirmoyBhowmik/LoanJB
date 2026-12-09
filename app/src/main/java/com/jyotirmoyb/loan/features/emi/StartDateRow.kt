package com.jyotirmoyb.loan.features.emi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.domain.LoanCalculationEngine
import com.jyotirmoyb.loan.domain.MoneyMath
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme
import com.jyotirmoyb.loan.ui.theme.MonoMediumStyle
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartDateRow(
    year: Int,
    monthOneBased: Int,
    day: Int,
    onTodayClick: () -> Unit,
    onDateSelected: (Int, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    emiDayOfMonth: Int = 5,
    proRataFirstMonthEnabled: Boolean = false,
    onEmiDayOfMonthChange: ((Int) -> Unit)? = null,
    onProRataToggle: ((Boolean) -> Unit)? = null
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val validMonth = monthOneBased.coerceIn(1, 12)
    val clampedDay = day.coerceIn(1, LoanCalculationEngine.daysInMonth(year, validMonth))
    val formattedDate = MoneyMath.formatDateDdMmmYyyy(
        day = clampedDay,
        monthOneBased = validMonth,
        year = year
    )

    var dayText by remember { mutableStateOf(emiDayOfMonth.coerceIn(1, 31).toString()) }
    var isDayFieldFocused by remember { mutableStateOf(false) }

    LaunchedEffect(emiDayOfMonth) {
        val normalized = emiDayOfMonth.coerceIn(1, 31)
        if (!isDayFieldFocused || dayText.toIntOrNull() != normalized) {
            dayText = normalized.toString()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackDateActions = maxWidth < 310.dp
                if (stackDateActions) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StartDateSummaryBlock(formattedDate = formattedDate)
                        StartDateActionButtons(
                            onTodayClick = onTodayClick,
                            onChangeClick = { showDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StartDateSummaryBlock(
                            formattedDate = formattedDate,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        StartDateActionButtons(
                            onTodayClick = onTodayClick,
                            onChangeClick = { showDatePicker = true }
                        )
                    }
                }
            }

            if (onEmiDayOfMonthChange != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val clampedEmiDay = emiDayOfMonth.coerceIn(1, 31)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackStepper = maxWidth < 300.dp
                    if (stackStepper) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.emi_day_of_month_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            EmiDayStepper(
                                dayText = dayText,
                                emiDayOfMonth = clampedEmiDay,
                                onDayTextChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    when {
                                        digits.isEmpty() -> dayText = ""
                                        digits == "0" -> dayText = "0"
                                        digits.length <= 2 -> {
                                            val parsed = digits.toIntOrNull()
                                            if (parsed != null && parsed in 1..31) {
                                                dayText = digits
                                                onEmiDayOfMonthChange(parsed)
                                            }
                                        }
                                    }
                                },
                                onFocusChange = { focused ->
                                    isDayFieldFocused = focused
                                    if (!focused) {
                                        val parsed = dayText.toIntOrNull()
                                        dayText = if (parsed != null && parsed in 1..31) {
                                            parsed.toString()
                                        } else {
                                            clampedEmiDay.toString()
                                        }
                                    }
                                },
                                onStep = { nextDay ->
                                    val valid = nextDay.coerceIn(1, 31)
                                    dayText = valid.toString()
                                    onEmiDayOfMonthChange(valid)
                                }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.emi_day_of_month_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            EmiDayStepper(
                                dayText = dayText,
                                emiDayOfMonth = clampedEmiDay,
                                onDayTextChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    when {
                                        digits.isEmpty() -> dayText = ""
                                        digits == "0" -> dayText = "0"
                                        digits.length <= 2 -> {
                                            val parsed = digits.toIntOrNull()
                                            if (parsed != null && parsed in 1..31) {
                                                dayText = digits
                                                onEmiDayOfMonthChange(parsed)
                                            }
                                        }
                                    }
                                },
                                onFocusChange = { focused ->
                                    isDayFieldFocused = focused
                                    if (!focused) {
                                        val parsed = dayText.toIntOrNull()
                                        dayText = if (parsed != null && parsed in 1..31) {
                                            parsed.toString()
                                        } else {
                                            clampedEmiDay.toString()
                                        }
                                    }
                                },
                                onStep = { nextDay ->
                                    val valid = nextDay.coerceIn(1, 31)
                                    dayText = valid.toString()
                                    onEmiDayOfMonthChange(valid)
                                }
                            )
                        }
                    }
                }

                if (clampedEmiDay > 28) {
                    Text(
                        text = stringResource(R.string.emi_day_short_month_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("emi_day_short_month_hint")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 5, 10, 15, 20, 25).forEach { presetDay ->
                        FilterChip(
                            selected = clampedEmiDay == presetDay,
                            onClick = {
                                dayText = presetDay.toString()
                                onEmiDayOfMonthChange(presetDay)
                            },
                            label = {
                                Text(
                                    text = formatDayOrdinal(presetDay),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("emi_day_chip_$presetDay")
                        )
                    }
                }
            }

            if (onProRataToggle != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.emi_pro_rata_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.emi_pro_rata_sub),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = proRataFirstMonthEnabled,
                        onCheckedChange = onProRataToggle,
                        modifier = Modifier.testTag("emi_pro_rata_switch")
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(year, validMonth, clampedDay) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, (validMonth - 1).coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, clampedDay)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            onDateSelected(
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.DAY_OF_MONTH)
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.ui_txt_apply), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DatePicker(state = pickerState)
            }
        }
    }
}

@Composable
private fun StartDateSummaryBlock(formattedDate: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = stringResource(R.string.emi_start_date_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("emi_start_date_text")
            )
        }
    }
}

@Composable
private fun StartDateActionButtons(onTodayClick: () -> Unit, onChangeClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onTodayClick)
                .testTag("emi_date_today_btn"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.emi_today),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onChangeClick)
                .testTag("emi_date_change_btn"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.emi_change),
                    style = MaterialTheme.typography.labelMedium,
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
private fun EmiDayStepper(
    dayText: String,
    emiDayOfMonth: Int,
    onDayTextChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onStep: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = { onStep((emiDayOfMonth - 1).coerceAtLeast(1)) },
            enabled = emiDayOfMonth > 1,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("emi_day_dec_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.Remove,
                contentDescription = stringResource(R.string.emi_day_decrease_cd),
                modifier = Modifier.size(18.dp)
            )
        }
        OutlinedTextField(
            value = dayText,
            onValueChange = onDayTextChange,
            singleLine = true,
            textStyle = MonoMediumStyle.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .widthIn(min = 84.dp, max = 96.dp)
                .onFocusChanged { onFocusChange(it.isFocused) }
                .testTag("emi_day_of_month_input")
        )
        IconButton(
            onClick = { onStep((emiDayOfMonth + 1).coerceAtMost(31)) },
            enabled = emiDayOfMonth < 31,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("emi_day_inc_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.emi_day_increase_cd),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun formatDayOrdinal(day: Int): String {
    val mod100 = day % 100
    val resId = if (mod100 in 11..13) {
        R.string.emi_day_ordinal_th
    } else {
        when (day % 10) {
            1 -> R.string.emi_day_ordinal_st
            2 -> R.string.emi_day_ordinal_nd
            3 -> R.string.emi_day_ordinal_rd
            else -> R.string.emi_day_ordinal_th
        }
    }
    return stringResource(resId, day)
}

@Preview(showBackground = true)
@Composable
private fun StartDateRowPreview() {
    LoanJBTheme {
        StartDateRow(
            year = 2026,
            monthOneBased = 12,
            day = 8,
            emiDayOfMonth = 5,
            proRataFirstMonthEnabled = true,
            onTodayClick = {},
            onDateSelected = { _, _, _ -> },
            onEmiDayOfMonthChange = {},
            onProRataToggle = {}
        )
    }
}
