package com.jyotirmoyb.loan.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.data.UserPreferences
import com.jyotirmoyb.loan.data.security.BackupCrypto
import com.jyotirmoyb.loan.domain.CurrencyCode
import com.jyotirmoyb.loan.domain.CurrencyFormatter
import com.jyotirmoyb.loan.domain.LoanCatalog
import com.jyotirmoyb.loan.domain.RegionCode
import com.jyotirmoyb.loan.ui.components.DisclaimerBanner
import com.jyotirmoyb.loan.ui.components.FintechCard
import com.jyotirmoyb.loan.ui.components.NumericInputField
import com.jyotirmoyb.loan.ui.components.SectionAccentHeader
import com.jyotirmoyb.loan.ui.theme.AppThemeMode
import com.jyotirmoyb.loan.ui.theme.DangerRed
import com.jyotirmoyb.loan.ui.theme.MonoMediumStyle
import com.jyotirmoyb.loan.ui.theme.TealPrimaryDark
import com.jyotirmoyb.loan.util.ScheduleExporter
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    catalog: LoanCatalog,
    serializeCatalog: (LoanCatalog) -> String,
    createEncryptedBackupJson: suspend (String) -> Result<String>,
    onSetLanguage: (String) -> Unit,
    onSetRegion: (RegionCode) -> Unit,
    onSetCurrency: (CurrencyCode) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetMonthlyIncome: (Double) -> Unit,
    onSetTaxRegime: (String) -> Unit,
    onSetUserAge: (Int) -> Unit,
    onSetRiskProfile: (String) -> Unit,
    onSaveCatalogObject: (LoanCatalog) -> Unit,
    onSaveCatalogRawJson: (String) -> Unit,
    onResetCatalogDefault: () -> Unit,
    onRestoreBackupJson: (String, String?) -> Unit,
    onResetAllData: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSetFontScale: (Float) -> Unit = {},
    onSetUiScale: (Float) -> Unit = {},
    onResetDisplayScale: () -> Unit = {},
    onSetUseDynamicColor: (Boolean) -> Unit = {},
    headerContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCatalogEditor by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showEncryptExportDialog by remember { mutableStateOf(false) }
    var pendingEncryptedRestoreJson by remember { mutableStateOf<String?>(null) }

    var incomeText by remember(preferences.monthlyIncome) {
        mutableStateOf(if (preferences.monthlyIncome == 0.0) "" else preferences.monthlyIncome.toLong().toString())
    }
    var ageText by remember(preferences.userAge) {
        mutableStateOf(preferences.userAge.toString())
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { json ->
                if (json.isNullOrBlank()) {
                    onShowMessage("Selected file was empty.")
                } else if (BackupCrypto.isEncryptedEnvelope(json)) {
                    pendingEncryptedRestoreJson = json
                } else {
                    onRestoreBackupJson(json, null)
                }
            }.onFailure {
                onShowMessage("Could not read backup file.")
            }
        }
    }

    if (showCatalogEditor) {
        CatalogEditorScreen(
            catalog = catalog,
            catalogJson = remember(catalog) { serializeCatalog(catalog) },
            onBack = { showCatalogEditor = false },
            onSaveCatalogObject = { updated ->
                onSaveCatalogObject(updated)
                showCatalogEditor = false
            },
            onSaveCatalogRawJson = { raw ->
                onSaveCatalogRawJson(raw)
                showCatalogEditor = false
            },
            onResetDefault = onResetCatalogDefault,
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (headerContent != null) {
            item(key = "settings_header") {
                headerContent()
            }
        }

        // Dynamic Font & Display Size Sliders
        item(key = "settings_display_size") {
            DisplaySizeSettingsCard(
                fontScale = preferences.fontScale,
                uiScale = preferences.uiScale,
                onSetFontScale = onSetFontScale,
                onSetUiScale = onSetUiScale,
                onResetDisplayScale = onResetDisplayScale
            )
        }

        // Language & Appearance
        item {
            FintechCard {
                SectionAccentHeader(
                    title = "Language & Theme",
                    badge = "${preferences.languageCode.uppercase()} • ${preferences.themeMode.name}"
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferences.languageCode == "en",
                        onClick = { onSetLanguage("en") },
                        label = { Text(stringResource(R.string.ui_txt_english)) },
                        modifier = Modifier.testTag("settings_lang_en")
                    )
                    FilterChip(
                        selected = preferences.languageCode == "hi",
                        onClick = { onSetLanguage("hi") },
                        label = { Text(stringResource(R.string.ui_txt_hindi)) },
                        modifier = Modifier.testTag("settings_lang_hi")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_dynamic_color_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.settings_dynamic_color_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.useDynamicColor,
                        onCheckedChange = onSetUseDynamicColor,
                        modifier = Modifier.testTag("settings_dynamic_color_switch")
                    )
                }
            }
        }

        // Region & Currency
        item {
            FintechCard {
                SectionAccentHeader("Region & Currency", badge = "${preferences.region.code} • ${preferences.currency.code}")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegionCode.entries.forEach { region ->
                        FilterChip(
                            selected = preferences.region == region,
                            onClick = { onSetRegion(region) },
                            label = { Text(region.label) },
                            modifier = Modifier.testTag("settings_region_${region.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CurrencyCode.entries.forEach { code ->
                        val chipLabel = when (code) {
                            CurrencyCode.INR -> "INR ₹ (12,34,567)"
                            CurrencyCode.NPR -> "NPR Rs. (12,34,567)"
                            CurrencyCode.USD -> "USD $ (1,234,567)"
                        }
                        FilterChip(
                            selected = preferences.currency == code,
                            onClick = { onSetCurrency(code) },
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("settings_currency_${code.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Financial Profile Defaults (feeds DTI, Eligibility, Income Tax, Retirement, Rules & Where to Invest)
        item {
            FintechCard {
                SectionAccentHeader("Financial Profile Defaults", badge = "PLANNER DEFAULTS")
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_txt_used_as_defaults_across_my_loans_d),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                NumericInputField(
                    label = "Monthly Take-Home Income (${preferences.currency.symbol})",
                    valueText = incomeText,
                    onValueChange = { txt ->
                        incomeText = txt
                        txt.toDoubleOrNull()?.let { onSetMonthlyIncome(it) }
                    },
                    prefix = "${preferences.currency.symbol} ",
                    trailingBadge = CurrencyFormatter.formatShortLabel(preferences.monthlyIncome, preferences.currency),
                    modifier = Modifier.testTag("settings_income_input")
                )
                Spacer(Modifier.height(10.dp))
                NumericInputField(
                    label = "Your Age (Years)",
                    valueText = ageText,
                    onValueChange = { txt ->
                        val filtered = txt.filter { it.isDigit() }.take(2)
                        ageText = filtered
                        filtered.toIntOrNull()?.takeIf { it in 18..85 }?.let { onSetUserAge(it) }
                    },
                    supportingText = "Feeds Retirement Planner, Eligibility & Asset Allocation age bracket",
                    modifier = Modifier.testTag("settings_age_input")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.ui_txt_preferred_tax_regime),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferences.preferredTaxRegime == "NEW",
                        onClick = { onSetTaxRegime("NEW") },
                        label = { Text(stringResource(R.string.ui_txt_new_regime_default)) },
                        modifier = Modifier.testTag("settings_regime_new")
                    )
                    FilterChip(
                        selected = preferences.preferredTaxRegime == "OLD",
                        onClick = { onSetTaxRegime("OLD") },
                        label = { Text(stringResource(R.string.ui_txt_old_regime)) },
                        modifier = Modifier.testTag("settings_regime_old")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.ui_txt_default_risk_profile),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "CONSERVATIVE" to "Conservative",
                        "MODERATE" to "Moderate",
                        "AGGRESSIVE" to "Aggressive"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = preferences.riskProfile == key,
                            onClick = { onSetRiskProfile(key) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("settings_risk_${key.lowercase()}")
                        )
                    }
                }
            }
        }

        // Editable Loan Catalog
        item {
            FintechCard {
                SectionAccentHeader("Loan Catalog Config", badge = "${catalog.categories.size} CATS")
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_txt_customize_indian_loan_categories_v),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showCatalogEditor = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_edit_catalog_btn")
                ) {
                    Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ui_txt_edit_loan_catalog))
                }
            }
        }

        // Encrypted Offline Backup & Restore (AES-256-GCM)
        item {
            FintechCard {
                SectionAccentHeader("Encrypted Backup & Restore", badge = "AES-256-GCM")
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_txt_sensitive_tables_and_security_keys),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEncryptExportDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_backup_json_btn")
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ui_txt_encrypted_export))
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_restore_json_btn")
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ui_txt_restore))
                    }
                }
            }
        }

        // Danger Zone: Reset All Data
        item {
            FintechCard(borderColor = DangerRed.copy(alpha = 0.35f)) {
                SectionAccentHeader("Reset Local Data", accentColor = DangerRed)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_txt_clears_saved_loans_comparison_scen),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_reset_all_btn")
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.ui_txt_reset_all_data))
                }
            }
        }

        item {
            DisclaimerBanner()
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showEncryptExportDialog) {
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEncryptExportDialog = false },
            title = { Text(stringResource(R.string.ui_txt_encrypt_backup_with_password), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.ui_txt_your_backup_will_be_encrypted_usin),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorText = null
                        },
                        label = { Text(stringResource(R.string.ui_txt_backup_password_min_6_chars)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorText = null
                        },
                        label = { Text(stringResource(R.string.ui_txt_confirm_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    errorText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = DangerRed) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (password.length < BackupCrypto.MIN_PASSWORD_LENGTH) {
                            errorText = "Password must be at least ${BackupCrypto.MIN_PASSWORD_LENGTH} characters."
                        } else if (password != confirmPassword) {
                            errorText = "Passwords do not match."
                        } else {
                            showEncryptExportDialog = false
                            scope.launch {
                                val encrypted = createEncryptedBackupJson(password)
                                encrypted.fold(
                                    onSuccess = { cipherJson ->
                                        val res = ScheduleExporter.exportBackupJsonAndShare(
                                            context = context,
                                            jsonContent = cipherJson,
                                            fileName = "loanjb_encrypted_backup.json"
                                        )
                                        if (res.isFailure) onShowMessage("Backup export failed")
                                    },
                                    onFailure = { onShowMessage(it.message ?: "Encryption failed") }
                                )
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.ui_txt_encrypt_share), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptExportDialog = false }) { Text(stringResource(R.string.ui_txt_cancel)) }
            }
        )
    }

    pendingEncryptedRestoreJson?.let { rawEncrypted ->
        var restorePwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingEncryptedRestoreJson = null },
            title = { Text(stringResource(R.string.ui_txt_decrypt_backup_file), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.ui_txt_enter_the_password_used_when_this),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = restorePwd,
                        onValueChange = { restorePwd = it },
                        label = { Text(stringResource(R.string.ui_txt_backup_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pwd = restorePwd
                        pendingEncryptedRestoreJson = null
                        onRestoreBackupJson(rawEncrypted, pwd)
                    },
                    enabled = restorePwd.isNotEmpty()
                ) {
                    Text(stringResource(R.string.ui_txt_decrypt_restore), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingEncryptedRestoreJson = null }) { Text(stringResource(R.string.ui_txt_cancel)) }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.ui_txt_reset_all_data_9ec1c2)) },
            text = { Text(stringResource(R.string.ui_txt_this_will_delete_all_saved_loans_c)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text(stringResource(R.string.ui_txt_reset_everything), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(stringResource(R.string.ui_txt_cancel)) } }
        )
    }
}

@Composable
private fun DisplaySizeSettingsCard(
    fontScale: Float,
    uiScale: Float,
    onSetFontScale: (Float) -> Unit,
    onSetUiScale: (Float) -> Unit,
    onResetDisplayScale: () -> Unit
) {
    val fontPct = (fontScale * 100f).roundToInt()
    val uiPct = (uiScale * 100f).roundToInt()
    val isDefault = kotlin.math.abs(fontScale - UserPreferences.DEFAULT_FONT_SCALE) < 0.01f &&
        kotlin.math.abs(uiScale - UserPreferences.DEFAULT_UI_SCALE) < 0.01f

    FintechCard(modifier = Modifier.testTag("settings_display_size_card")) {
        SectionAccentHeader(
            title = stringResource(R.string.settings_display_size_title),
            badge = stringResource(R.string.settings_display_size_badge, fontPct, uiPct),
            accentColor = TealPrimaryDark
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_display_size_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        // Live preview strip showing both icon and text scale in real time
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(TealPrimaryDark.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = TealPrimaryDark,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_preview_sample_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.settings_preview_sample_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(R.string.settings_preview_sample_amount),
                    style = MonoMediumStyle,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Font Size dynamic slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_font_size_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.ui_txt_fmt_361cec, fontPct.toString()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("settings_font_scale_value")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.TextFields,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Slider(
                value = fontScale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE),
                onValueChange = { raw ->
                    val stepped = (raw * 100f).roundToInt() / 100f
                    onSetFontScale(stepped)
                },
                valueRange = UserPreferences.MIN_FONT_SCALE..UserPreferences.MAX_FONT_SCALE,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_font_scale_slider")
            )
            Icon(
                imageVector = Icons.Outlined.TextFields,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        // Icon & UI Size dynamic slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_ui_size_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.ui_txt_fmt_361cec, uiPct.toString()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("settings_ui_scale_value")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Slider(
                value = uiScale.coerceIn(UserPreferences.MIN_UI_SCALE, UserPreferences.MAX_UI_SCALE),
                onValueChange = { raw ->
                    val stepped = (raw * 100f).roundToInt() / 100f
                    onSetUiScale(stepped)
                },
                valueRange = UserPreferences.MIN_UI_SCALE..UserPreferences.MAX_UI_SCALE,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_ui_scale_slider")
            )
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onResetDisplayScale,
                enabled = !isDefault,
                modifier = Modifier.testTag("settings_reset_display_size_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.settings_reset_display_size))
            }
        }
    }
}
