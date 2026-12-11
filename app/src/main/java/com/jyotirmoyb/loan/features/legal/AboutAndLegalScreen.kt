package com.jyotirmoyb.loan.features.legal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jyotirmoyb.loan.BuildConfig
import com.jyotirmoyb.loan.R
import com.jyotirmoyb.loan.ui.components.FintechCard
import com.jyotirmoyb.loan.ui.designsystem.FinancialDisclaimerBanner
import com.jyotirmoyb.loan.ui.designsystem.LoanJBSpacing
import com.jyotirmoyb.loan.ui.theme.AppThemeMode
import com.jyotirmoyb.loan.ui.theme.LoanJBTheme

data class DataSourceCredit(
    val id: String,
    val title: String,
    val authority: String,
    val asOfDate: String,
    val configArtifact: String,
    val scopeDescription: String,
    val officialUrl: String
)

val OFFICIAL_DATA_SOURCE_CREDITS = listOf(
    DataSourceCredit(
        id = "rbi_monetary",
        title = "RBI Monetary Policy & Retail Lending Directions",
        authority = "Reserve Bank of India (RBI)",
        asOfDate = "As of Dec 2026 MPC (Verified 2026-12-07)",
        configArtifact = "rates.json (schema v1)",
        scopeDescription = "Policy Repo Rate (6.00%), SDF (5.75%), MSF (6.25%), CRR (3.00%), EBLR benchmark defaults, RBI KFS reducing-balance norms, and secured loan LTV caps.",
        officialUrl = AppLinks.GOV_SOURCE_RBI
    ),
    DataSourceCredit(
        id = "dea_small_savings",
        title = "Government Small Savings & Post Office Schemes",
        authority = "Dept. of Economic Affairs (MoF) & India Post",
        asOfDate = "As of Q3 FY 2026-27 (Oct–Dec 2026, Verified 2026-12-07)",
        configArtifact = "schemes.json (schema v1)",
        scopeDescription = "PPF (7.1%), Sukanya Samriddhi (8.2%), SCSS (8.2%), NSC (7.7%), KVP (7.5%, 115m), Post Office MIS, TD, and RD rates.",
        officialUrl = AppLinks.GOV_SOURCE_INDIA_POST
    ),
    DataSourceCredit(
        id = "cbdt_income_tax",
        title = "Income-tax Act, 2025 & Legacy 1961 Act Slabs, Rebates & TDS Rules",
        authority = "Central Board of Direct Taxes (CBDT) / Income Tax Dept.",
        asOfDate = "As of FY 2026-27 (Income-tax Act, 2025) & prior FYs (Verified 2026-12-07)",
        configArtifact = "taxslabs.json (schema v1)",
        scopeDescription = "New Regime default (Sec 202 / prev. 115BAC), Sec 156 (prev. 87A) rebate & marginal relief, standard deduction (₹75,000 New / ₹50,000 Old), Sec 22/123/126/124 caps, HRA, LTCG/STCG, and Sec 393 (prev. 194A) FD TDS thresholds.",
        officialUrl = AppLinks.GOV_SOURCE_INCOME_TAX
    ),
    DataSourceCredit(
        id = "gst_council",
        title = "Goods and Services Tax (GST) Rates on Financial Services",
        authority = "Central Board of Indirect Taxes & Customs (CBIC) / GST Council",
        asOfDate = "As of FY 2026-27 (Verified 2026-12-07)",
        configArtifact = "taxslabs.json & rates.json",
        scopeDescription = "18% standard GST on loan processing fees, foreclosure charges, and credit card EMI interest; CGST/SGST/IGST slab calculator.",
        officialUrl = AppLinks.GOV_SOURCE_GST
    ),
    DataSourceCredit(
        id = "epfo_provident_fund",
        title = "Employees' Provident Fund (EPF) & EPS-95 Norms",
        authority = "Employees' Provident Fund Organisation (EPFO)",
        asOfDate = "As of FY 2026-27 (Verified 2026-12-07)",
        configArtifact = "schemes.json (schema v1)",
        scopeDescription = "EPF declared interest rate (8.25%), 12% employee share, 3.67% EPF / 8.33% EPS-95 employer split, and ₹15,000 statutory wage ceiling.",
        officialUrl = AppLinks.GOV_SOURCE_EPFO
    ),
    DataSourceCredit(
        id = "pfrda_nps_apy",
        title = "National Pension System (NPS) & Atal Pension Yojana (APY)",
        authority = "Pension Fund Regulatory and Development Authority (PFRDA)",
        asOfDate = "As of FY 2026-27 (Verified 2026-12-07)",
        configArtifact = "schemes.json (schema v1)",
        scopeDescription = "NPS retirement corpus/annuity rules and Atal Pension Yojana (APY) age-based monthly contribution slabs for ₹1,000–₹5,000 guaranteed pension.",
        officialUrl = AppLinks.GOV_SOURCE_PFRDA
    ),
    DataSourceCredit(
        id = "labour_pmsym",
        title = "PM Shram Yogi Maan-Dhan (PM-SYM)",
        authority = "Ministry of Labour & Employment, Govt. of India",
        asOfDate = "As of FY 2026-27 (Verified 2026-12-07)",
        configArtifact = "schemes.json (schema v1)",
        scopeDescription = "Age-based monthly subscriber contribution chart, equal Government matching contribution, and ₹3,000/month assured pension eligibility.",
        officialUrl = AppLinks.GOV_SOURCE_PMSYM
    ),
    DataSourceCredit(
        id = "mohua_pmay",
        title = "PMAY-U Interest Subsidy Guidelines",
        authority = "Ministry of Housing & Urban Affairs (MoHUA)",
        asOfDate = "As of FY 2026-27 (Verified 2026-12-07)",
        configArtifact = "schemes.json (schema v1)",
        scopeDescription = "Reference subsidy cap parameter used when PMAY-style interest subsidy illustration is optionally enabled in the EMI calculator.",
        officialUrl = AppLinks.GOV_SOURCE_PMAY
    ),
    DataSourceCredit(
        id = "amfi_nav",
        title = "Mutual Fund Regulatory Info & Daily NAV Feed",
        authority = "SEBI & Association of Mutual Funds in India (AMFI)",
        asOfDate = "Live On-Demand / Last Cached NAV Date",
        configArtifact = "AMFI NAVAll.txt (Streamed to local Room DB)",
        scopeDescription = "SEBI mutual fund investor guidelines and public daily Net Asset Value feed parsed via streaming reader " +
            "for offline scheme search, favourites, and historical CAGR simulations.",
        officialUrl = AppLinks.GOV_SOURCE_AMFI
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutAndLegalScreen(
    lastCrashDiagnostic: String? = null,
    onClearCrashDiagnostic: (() -> Unit)? = null,
    onOpenDataAndRates: () -> Unit = {},
    onOpenPrivacySecurity: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    val openWebPage: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
    val tabs = listOf(
        "About & Credits",
        "Privacy Policy",
        "Terms & Disclaimers",
        "Play Data Safety"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_legal_screen"),
        contentPadding = PaddingValues(
            horizontal = LoanJBSpacing.screenHorizontal,
            vertical = LoanJBSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(LoanJBSpacing.md)
    ) {
        item(key = "header_card") {
            FintechCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.md)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ui_txt_loanjb_indian_loan_wealth_planner),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = stringResource(
                                R.string.ui_txt_version_build_100_offline_first,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(Modifier.height(LoanJBSpacing.sm))
                FinancialDisclaimerBanner()
            }
        }

        item(key = "section_chips") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(LoanJBSpacing.xs)
            ) {
                tabs.forEachIndexed { index, label ->
                    FilterChip(
                        selected = selectedSection == index,
                        onClick = { selectedSection = index },
                        label = { Text(label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("legal_tab_$index")
                    )
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item(key = "non_gov_disclaimer_card") {
                    FintechCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.40f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        modifier = Modifier.testTag("about_non_gov_disclaimer_card")
                    ) {
                        Text(
                            text = stringResource(R.string.about_non_gov_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.about_non_gov_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "about_overview") {
                    FintechCard {
                        Text(
                            text = stringResource(R.string.ui_txt_data_sources_credits_as_of_dates),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.ui_txt_every_benchmark_rate_tax_slab_and),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(LoanJBSpacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(LoanJBSpacing.sm)) {
                            OutlinedButton(
                                onClick = onOpenDataAndRates,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("about_open_data_rates_btn")
                            ) {
                                Text(stringResource(R.string.ui_txt_inspect_data_rates), fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onOpenPrivacySecurity,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("about_open_security_btn")
                            ) {
                                Text(stringResource(R.string.ui_txt_security_controls), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                items(
                    items = OFFICIAL_DATA_SOURCE_CREDITS,
                    key = { it.id }
                ) { credit ->
                    FintechCard(modifier = Modifier.testTag("credit_card_${credit.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = credit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = credit.authority,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = stringResource(R.string.ui_txt_source, credit.asOfDate, credit.configArtifact),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = credit.scopeDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = credit.officialUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { openWebPage(credit.officialUrl) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("credit_open_url_${credit.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.about_open_official_source),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (!lastCrashDiagnostic.isNullOrBlank()) {
                    item(key = "crash_diagnostic_card") {
                        FintechCard {
                            Text(
                                text = stringResource(R.string.ui_txt_local_reliability_log_device_only),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = lastCrashDiagnostic,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onClearCrashDiagnostic != null) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onClearCrashDiagnostic,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(stringResource(R.string.ui_txt_clear_diagnostic_log))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item(key = "privacy_policy_text") {
                    FintechCard(modifier = Modifier.testTag("legal_privacy_policy_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.ui_txt_in_app_privacy_policy_effective_no),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Spacer(Modifier.height(LoanJBSpacing.sm))
                        LegalSectionBlock(
                            heading = "1. Zero Personal Data Collection",
                            body = "LoanJB does not collect, transmit, rent, or sell any personal data, income figures, " +
                                "loan account numbers, tax inputs, or device identifiers. No user account or sign-in is required."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "2. Local-Only Storage & Android Keystore AES-GCM Wrapper",
                            body = "All saved loans, EMI payment logs, prepayments, and preferences reside strictly " +
                                "in your device's private sandboxed Room database and DataStore. Optional market API keys " +
                                "and App Lock PIN hashes are encrypted using a dedicated Android Keystore AES-256-GCM wrapper " +
                                "(KeystoreEncryptedPrefs with AAD key-binding) and no EncryptedSharedPreferences."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "3. Encrypted Backups & Auto-Backup Exclusions",
                            body = "When you export a backup, LoanJB encrypts the JSON archive with your password using " +
                                "PBKDF2-HMAC-SHA256 (120,000 iterations) and AES-256-GCM before sharing. Android Auto Backup " +
                                "rules explicitly exclude the Room database and encrypted preferences from cloud syncing."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "4. Every Network Request & What Is Sent (GET-Only)",
                            body = "Network access is optional and restricted to three HTTPS GET flows: " +
                                "(a) rates.json, taxslabs.json, schemes.json, and articles.json from raw.githubusercontent.com " +
                                "(sends only standard HTTP GET + optional If-None-Match ETag header; zero user data); " +
                                "(b) AMFI NAVAll.txt from portal.amfiindia.com on manual sync (sends only unauthenticated GET; " +
                                "zero parameters or user data); " +
                                "(c) optional user-keyed market APIs (ExchangeRate-API, MetalpriceAPI, Twelve Data — called only " +
                                "when you configure your own API key; sends only your API key and public ticker symbol)."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "5. No Analytics, Ads, or Trackers",
                            body = "LoanJB contains zero third-party analytics SDKs, zero crash-reporting telemetry, " +
                                "and zero advertising trackers."
                        )
                        Spacer(Modifier.height(LoanJBSpacing.md))
                        Text(
                            text = stringResource(R.string.legal_support_contact_label, AppLinks.SUPPORT_EMAIL),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("legal_support_email_text")
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.about_web_links_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { openWebPage(AppLinks.PRIVACY_POLICY_URL) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("legal_open_privacy_web_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_open_privacy_web), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            2 -> {
                item(key = "terms_and_disclaimer_text") {
                    FintechCard(modifier = Modifier.testTag("legal_terms_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Gavel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.ui_txt_terms_of_use_financial_advisory_di),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Spacer(Modifier.height(LoanJBSpacing.sm))
                        LegalSectionBlock(
                            heading = "1. Not Affiliated With Any Government Entity or Lender",
                            body = "LoanJB does not represent a government entity. It is an independent personal " +
                                "calculator tool and is NOT affiliated with the Government of India, RBI, Income Tax " +
                                "Department (CBDT), CBIC/GST Council, India Post, EPFO, PFRDA, or any bank or NBFC. " +
                                "LoanJB does not offer, arrange, or facilitate loans, banking, or investment products."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "2. Not a Financial, Investment, or Tax Advisor",
                            body = "LoanJB is an educational and mathematical calculation tool. The app creator is NOT a " +
                                "SEBI-registered Investment Adviser (RIA), RBI-regulated lender, or Chartered Accountant. " +
                                "Nothing in this app constitutes financial, investment, legal, or tax advice."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "3. Accuracy of Bank & Government Rates",
                            body = "Actual bank EMI schedules may vary slightly due to day-count conventions " +
                                "(Actual/365 vs 30/360), broken-period interest, bank-specific rounding rules, or quarterly " +
                                "government rate revisions. Always verify final sanction terms and Key Fact Statements (KFS) " +
                                "with your bank or qualified advisor."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "4. Mutual Fund & Market Risk Warning",
                            body = "Mutual fund investments are subject to market risks. Past CAGR or NAV performance " +
                                "does not guarantee future returns. Asset allocation guides in the app are strictly " +
                                "educational illustrations."
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        LegalSectionBlock(
                            heading = "5. User Responsibility for Encrypted Backups",
                            body = "Because LoanJB operates with zero servers, password-encrypted backups can only be " +
                                "decrypted with the password you set. Keep your backup password safe."
                        )
                        Spacer(Modifier.height(LoanJBSpacing.md))
                        Text(
                            text = stringResource(R.string.about_web_links_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { openWebPage(AppLinks.TERMS_OF_USE_URL) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("legal_open_terms_web_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_open_terms_web), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            3 -> {
                item(key = "play_data_safety_card") {
                    FintechCard(modifier = Modifier.testTag("legal_data_safety_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.ui_txt_google_play_data_safety_declaratio),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        Spacer(Modifier.height(LoanJBSpacing.sm))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_txt_does_this_app_collect_or_share_any),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.ui_txt_data_shared_with_third_parties_non),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = stringResource(R.string.ui_txt_data_collected_by_the_app_none_0_d),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = stringResource(R.string.ui_txt_local_encryption_aes_256_gcm_backu),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = stringResource(R.string.ui_txt_data_deletion_instant_in_app_reset),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(Modifier.height(LoanJBSpacing.md))
                        OutlinedButton(
                            onClick = { openWebPage(AppLinks.DATA_SAFETY_URL) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("legal_open_data_safety_web_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_open_data_safety_web), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalSectionBlock(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(name = "About & Legal Screen", showBackground = true)
@Composable
private fun AboutAndLegalScreenPreview() {
    LoanJBTheme(themeMode = AppThemeMode.LIGHT) {
        AboutAndLegalScreen()
    }
}
