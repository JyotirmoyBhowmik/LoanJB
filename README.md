# LoanJB — Offline-First Indian Personal Finance, Loan & Tax Planner

**LoanJB** (`com.jyotirmoyb.loan`) is a production-grade, 100% offline-first Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room (v5)**, **DataStore**, **Moshi**, **WorkManager**, and **Android Keystore AES-256-GCM**.

It provides deterministic `BigDecimal` financial calculations for Indian loans, bank & post-office deposits, mutual funds (with streaming AMFI NAV caching), income tax & GST, retirement schemes, and multi-goal planning—with **zero hardcoded rates or slabs** and **zero analytics or cloud user-data collection**.

---

## 1. System Architecture

```text
┌───────────────────────────────────────────────────────────────────────────────┐
│                         UI & Presentation Layer (Compose)                     │
│  ┌──────────────────┐  ┌──────────────────┐  ┌─────────────────────────────┐  │
│  │  LoanJBNavGraph  │  │ DesignSystem     │  │ Feature Screens & Previews  │  │
│  │  + Chrome/TopBar │  │ (Spacing, Cards, │  │ • features/emi              │  │
│  │  + BottomBar     │  │  Loading/Empty/  │  │ • features/deposits         │  │
│  │  + Drawer        │  │  Error, Banners) │  │ • features/mutualfund       │  │
│  └────────┬─────────┘  └────────┬─────────┘  │ • features/tax              │  │
│           │                     │            │ • features/retirement       │  │
│           ▼                     ▼            │ • features/planners         │  │
│  ┌────────────────────────────────────────┐  │ • features/market & articles│  │
│  │   Destination-Scoped ViewModels        │  │ • features/datarates & legal│  │
│  │   (StateFlow + UserProfile Defaults)   │  └─────────────────────────────┘  │
└──┴───────────────────┬────────────────────┴───────────────────────────────────┘
                       │
                       ▼
┌───────────────────────────────────────────────────────────────────────────────┐
│                     Pure Kotlin Domain & Math Engines                         │
│  • MoneyMath (BigDecimal HALF_UP, exact paise residual absorption -> ₹0.00)   │
│  • LoanCalculationEngine + LoanSpecialtyCalculators + FixedRateLoanCalculator │
│  • LoanInsightsCalculator (Sensitivity, Flat vs Reducing, BT, Top-Up, Tax)    │
│  •LoanTrackerEngine (Prepayment / Floating Rate-Reset schedule recomputation) │
│  • DepositCalculationEngine + SmallSavingsEngine                              │
│  • MutualFundCalculationEngine + AmfiNavStreamParser + CapitalGainsTaxEngine  │
│  • IncomeTaxCalculationEngine + HraGstTdsEngine                               │
│  • RetirementEngines (Retirement, NPS, EPF/EPS, APY, PM-SYM, PMVVY)           │
│  • GoalPlannerEngine + FinancialRulesEngine + WhereToInvestEngine             │
│  • BackupCryptoEngine (AES-256-GCM + PBKDF2-HMAC-SHA256)                      │
└──────────────────────┬────────────────────────────────────────────────────────┘
                       │
                       ▼
┌───────────────────────────────────────────────────────────────────────────────┐
│                    4-Tier Config Resolver & Local Data Layer                  │
│                                                                               │
│  ┌─────────────────────────────────────────────────────────────────────────┐  │
│  │ ConfigDataRepository (4-Tier Priority Resolution + Provenance Badges)   │  │
│  │   1. USER_OVERRIDE  (DataStore per-key user edits)                      │  │
│  │   2. REMOTE_CACHED  (Verified remote JSON cached on disk)               │  │
│  │   3. BUNDLED_DEFAULT(app/src/main/assets/{rates,schemes,taxslabs}.json) │  │
│  │   4. FALLBACK       (Safe schema floor if asset missing)                │  │
│  └─────────────────────────────────────────────────────────────────────────┘  │
│                                                                               │
│  ┌─────────────────────────┐  ┌────────────────────┐  ┌────────────────────┐  │
│  │ Room Database (v5)      │  │ Preferences &      │  │ Optional Anonymous │  │
│  │ • saved_calculations    │  │ Hardware Crypto    │  │ GET Workers        │  │
│  │ • comparison_scenarios  │  │ • UserPreferences  │  │ • AmfiNavSyncWorker│  │
│  │ • amfi_nav_schemes      │  │   (DataStore)      │  │   (Streaming)      │  │
│  │ • market_rate_history   │  │ • SecureKeyStore   │  │ • RemoteConfig     │  │
│  │ • article_bookmarks     │  │   (AES256-GCM)     │  │   Fetcher          │  │
│  │ (Schemas in app/schemas)│  └────────────────────┘  └────────────────────┘  │
│  └─────────────────────────┘                                                  │
└───────────────────────────────────────────────────────────────────────────────┘
```

---

## 2. How to Add a New Calculator

LoanJB follows a strict **Data-Driven Engine + ViewModel + Compose Screen** pattern so new calculators automatically inherit currency formatting, user profile defaults, provenance badges, and disclaimers.

### Step 1: Add Configurable Rates/Rules to Assets (Never Hardcode)
Add any default interest rates, caps, or thresholds to the appropriate asset file in `app/src/main/assets/`:
- **`rates.json`**: Benchmark rates, bank FD/RD bands, loan default rates, or commodity reference rates.
- **`schemes.json`**: Government / Post Office / pension scheme rules, limits, and open/closed status.
- **`taxslabs.json`**: Income-tax slabs, deductions, rebates, surcharge, cess, or GST slabs.

### Step 2: Create the Pure Kotlin Domain Engine
1. Create a pure Kotlin calculation function/object using `MoneyMath` (`BigDecimal` with `RoundingMode.HALF_UP` at 2 decimal places for paise accuracy).
2. Read all rate defaults and caps from the resolved config model (`ResolvedConfigItem` / `SchemeDefinition` / `TaxFinancialYearConfig`) passed into the engine.
3. Add comprehensive unit tests in `app/src/test/java/com/jyotirmoyb/loan/` covering normal inputs, boundary values, zero/invalid inputs, and rounding invariants.

### Step 3: Create the ViewModel & Wire Profile Defaults
1. Create a `ViewModel` observing `ConfigDataRepository` and `UserPreferencesRepository.preferencesFlow`.
2. Pre-populate user defaults (such as monthly income, age, tax regime, risk profile, and currency) while allowing per-screen adjustments and one-tap `"Reset to default"`.

### Step 4: Build the Compose Screen & Register the Route
1. Build the screen in `app/src/main/java/com/jyotirmoyb/loan/features/<module>/` (keeping each file under ~500 lines) using components from `ui/components/` and `ui/designsystem/LoanJBDesignSystem.kt`:
   - `ValueSourceBadgesRow` to display the provenance badge (`Bundled default`, `Updated <date>`, or `User edited`) and `"As of"` date.
   - `ResetToDefaultAction` whenever a rate/parameter is overridden.
   - `DisclaimerBanner` / `FinancialDisclaimerBanner` for the mandatory `"Not a financial advisor"` notice.
   - Unique `Modifier.testTag("snake_case_tag")` on all interactive controls and `minimumInteractiveComponentSize()` (≥48dp touch targets).
2. Add the route to `navigation/AppRoutes.kt`, wire the composable in the corresponding `navigation/*NavRoutes.kt` file, and add a tile in `CalculatorHubScreen.kt` (or section hub).

---

## 3. How to Update Remote-Config Files (`rates.json`, `schemes.json`, `taxslabs.json`, `articles.json`)

All financial rates and tax laws live in versioned JSON files under **`remote-config/`**. Gradle's `syncRemoteConfigAssets` task automatically copies them into `app/src/main/assets/remote-config/` during `preBuild`, and CI (`validate-config.yml`) verifies schema validity, rejects `"UNVERIFIED"` / missing `asOf`, and ensures both copies stay byte-identical.

| File | Purpose | Key Metadata Fields |
| :--- | :--- | :--- |
| `remote-config/rates.json` | RBI Repo/SDF/MSF/CRR, loan benchmark defaults, bank FD/RD rates, Gold/Silver, USD-INR, Sensex/Nifty, 10Y G-Sec, inflation & planner defaults | `schemaVersion`, `dataVersion`, `publishedOn`, `asOf`, `lastVerified`, `reviewBy`, `sourceUrl`, `evidenceNote`, `items` |
| `remote-config/schemes.json` | PPF, SSY, SCSS, NSC, KVP, POMIS, MSSC, EPF/EPS, NPS, APY, PM-SYM, senior schemes & `isOpenToNewEntries` flags | `schemaVersion`, `dataVersion`, `publishedOn`, `asOf`, `lastVerified`, `reviewBy`, `sourceUrl`, `evidenceNote`, `items`, `apyTable`, `seniorPensionSchemes` |
| `remote-config/taxslabs.json` | Versioned per-FY New vs Old regime slabs (incl. Income-tax Act, 2025 for FY 2026-27), standard deduction, rebate & marginal relief, surcharge, 4% cess, HRA, GST slabs, Capital Gains & TDS rules | `schemaVersion`, `dataVersion`, `publishedOn`, `asOf`, `lastVerified`, `reviewBy`, `sourceUrl`, `evidenceNote`, `taxYears` |
| `remote-config/articles.json` | Metadata catalog for the 32+ bundled offline Markdown guides (`assets/articles/*.md`) and remote article updates | `schemaVersion`, `dataVersion`, `publishedOn`, `evidenceNote`, `articles` |

### Updating a Rate or Rule
1. Open the canonical JSON file in `remote-config/`.
2. Bump `"dataVersion"` and `"publishedOn"` (ISO `YYYY-MM-DD`).
3. Update `"value"`, `"asOf"`, `"lastVerified"` (never `"UNVERIFIED"`), `"reviewBy"`, `"sourceName"`, specific official page `"sourceUrl"` (bare homepages `"/"` are rejected), and a one-line `"evidenceNote"` describing what was checked.
4. Run `./gradlew :app:syncRemoteConfigAssets` (or any normal build) to sync `app/src/main/assets/remote-config/` automatically.

---

## 4. Monthly Data-Refresh Routine (`Brief Generator → AI Tool → Import → Preview → Apply → Commit remote-config`)

You can keep LoanJB's RBI policy rates, bank FD bands, small-savings schemes, state stamp-duty rates, and income-tax slabs fresh every month using the built-in AI update brief workflow:

1. **Brief Generator (`Profile → Data & Rates → Create AI update brief`):**
   - Open **Profile → Data & Rates** and tap **Create AI update brief** to generate a Markdown brief from your **current** on-device keys, values, units, and `reviewBy` dates (or use [`docs/LoanJB_Data_Update_Brief.md`](docs/LoanJB_Data_Update_Brief.md)).
   - Tap **Copy short prompt** to copy the one-line verification instruction to your clipboard.
2. **AI Tool Verification:**
   - Share or upload the generated Markdown brief into any web-enabled AI assistant and paste the short prompt.
   - The AI verifies each key against official **RBI**, **DEA / India Post**, **CBDT**, **GST Council**, and **PFRDA** deep URLs (bare homepages with path `"/"` only are rejected) and produces a JSON update bundle with fresh `"reviewBy"` dates and one-line `"evidenceNote"` fields.
3. **Import (`Import update file`):**
   - Save the JSON bundle to your device and tap **Profile → Data & Rates → Import update file**.
4. **Preview & Plausibility Guard Confirmation:**
   - LoanJB checks hard bounds (rates `0–40%`, percentages `0–100%`, prices `> 0`) and flags any value that moved beyond its per-key tolerance (e.g., repo rate `> 1.0 pt`, gold `> 15%`, or any tax-slab limit change) with an amber **`Large change — please confirm`** chip.
   - Explicitly tick the confirmation checkbox for any large change you have verified, and untick any item you wish to skip.
5. **Apply & Share Change Report:**
   - Tap **Apply selected** (or **Apply all**). LoanJB immediately displays an **Import Change Report** (`X changed, Y confirmed unchanged, Z unresolved`) with a **Share report** button.
6. **Commit `remote-config/` for the Next Release:**
   - Copy the verified changes into canonical `remote-config/{rates,schemes,taxslabs}.json`, run `./gradlew :app:syncRemoteConfigAssets` so `app/src/main/assets/remote-config/` stays byte-identical, and commit both directories. Monthly scheduled CI (`validate-config.yml`) opens a `"Time to refresh data"` reminder issue on the 1st of each month, verifies HTTP 200 on every `sourceUrl`, and fails PRs with `UNVERIFIED`, missing `evidenceNote`, homepage `sourceUrl`, or overdue `reviewBy` items.

### Update-Bundle JSON Format
All top-level sections (`rates`, `taxslabs`, `schemes`, `confirmedUnchanged`, `unresolved`, `suggestedNewKeys`, `notes`) are optional; include only what changed or was verified:

```json
{
  "bundleVersion": 1,
  "generatedOn": "2026-12-07",
  "generatedBy": "Verified against RBI / DEA / CBDT",
  "dataVersion": "2026.12.1",
  "rates": {
    "items": [
      {
        "key": "market.rbi_repo_rate",
        "value": 6.0,
        "previousValue": 5.5,
        "unit": "% p.a.",
        "effectiveFrom": "2026-12-04",
        "asOf": "2026-12-04",
        "sourceName": "Reserve Bank of India (MPC Dec 2026)",
        "sourceUrl": "https://www.rbi.org.in/Scripts/BS_ViewMasRates.aspx",
        "evidenceNote": "Checked RBI Monetary Policy statement (Dec 2026 MPC) and RBI Key Rates table confirming Policy Repo Rate at 6.00% p.a.",
        "lastVerified": "2026-12-07",
        "reviewBy": "2026-12-14"
      }
    ],
    "bankFdRates": [
      {
        "bankId": "sbi",
        "bankName": "State Bank of India (SBI)",
        "generalRate": 6.8,
        "seniorRate": 7.3,
        "tenureLabel": "2–3 yrs"
      }
    ]
  },
  "taxslabs": {
    "items": [],
    "taxYears": [],
    "gstSlabs": [0, 5, 12, 18, 28],
    "advanceTaxThreshold": 10000
  },
  "schemes": {
    "items": [],
    "seniorPensionSchemes": [],
    "apyTable": [],
    "pmsymTable": []
  },
  "confirmedUnchanged": ["scheme.ppf.rate", "tax.new_regime.rebate_limit"],
  "unresolved": [
    { "key": "market.gold_24k_10g", "reason": "Intraday bullion quote varies by city" }
  ],
  "suggestedNewKeys": ["tax.fy2026_27.example_key"],
  "notes": ["PART 1/1: Verified RBI repo, SDF, MSF, CRR and SBI FD card rates."]
}
```

---

## 5. How to Verify and Publish New Rates

Before publishing an updated JSON bundle (either via an app update or your remote-config HTTPS endpoint):

1. **Validate Schema, Bounds & Update-Bundle Rules via Unit Tests:**
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.jyotirmoyb.loan.data.remote.*" --console=plain
   ```
2. **Validate Tax Slab Boundaries & Rebate Edge Cases:**
   ```bash
   ./gradlew :app:testDebugUnitTest --tests "com.jyotirmoyb.loan.domain.TaxSuiteEnginesTest" --console=plain
   ```
3. **In-App Inspection:**
   Open **Profile → Data & Rates** (or tap the Data & Rates icon in the top bar) to inspect every rate grouped by category, verify its compact source & verification line (tap any badge to view the official link, verification evidence note, and legend), and test **Import update file** or **Check for updated rates**.

---

## 6. How to Build, Test, and Release

### Prerequisites
- **JDK 17**
- **Android SDK 36** (`minSdk = 24`, `targetSdk = 36`, `versionCode = 4`, `versionName = "4.0"`)

### Run Static Analysis, Unit/UI Tests, Lint (Debug & Release) & Builds
```bash
./gradlew :app:ktlintCheck :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug --console=plain
```

### Generate JaCoCo Code Coverage Report & Enforce >= 80% Domain Coverage
```bash
./gradlew :app:jacocoTestReport :app:jacocoTestCoverageVerification --console=plain
```
Reports are generated at:
- HTML: `app/build/reports/jacoco/jacocoTestReport/html/index.html`
- XML: `app/build/reports/jacoco/jacocoTestReport/jacocoTestReport.xml`

### Verify R8 Minification & ProGuard Rules
```bash
./gradlew :app:minifyReleaseWithR8 --console=plain
```

### Build Signed Release AAB / APK
Version numbers (`versionCode = 4`, `versionName = "4.0"`) are synchronized across `gradle/libs.versions.toml`, `app/build.gradle.kts`, and the website's `src/data/policyConfig.ts` (enforced by unit tests and CI). Supply your signing credentials via environment variables (without modifying `signingConfigs` in `app/build.gradle.kts`):

```bash
export KEYSTORE_PATH="/secure/path/to/upload-keystore.jks"
export STORE_PASSWORD="your_keystore_password"
export KEY_PASSWORD="your_key_password"

./gradlew :app:bundleRelease --console=plain
```

See **[`RELEASE.md`](RELEASE.md)** for the complete pre-release verification checklist, and the canonical policies hosted at **<https://loan.jyotirmoyb.com/privacy>**, **<https://loan.jyotirmoyb.com/terms>**, and **<https://loan.jyotirmoyb.com/data-safety>** (referenced in [`docs/privacy-policy.md`](docs/privacy-policy.md), [`docs/terms.md`](docs/terms.md), and [`PLAY_DATA_SAFETY.md`](PLAY_DATA_SAFETY.md)).
