# LoanJB Data Update Brief

Use this brief with any web-enabled verification tool or during quarterly maintenance to verify and refresh LoanJB's bundled financial rates, small-savings schemes, and Indian income-tax rules.

## Verification Rules (Mandatory)
1. **Never ship `"UNVERIFIED"`** in `lastVerified`. Every item must carry an ISO `YYYY-MM-DD` date in both `asOf` and `lastVerified`.
2. **Every item must cite an official HTTPS `sourceUrl`** (RBI, Ministry of Finance / DEA, CBDT / Income Tax Department, EPFO, PFRDA, India Post, NSE/BSE, IBJA, or respective bank card-rate pages).
3. **Edit only the canonical files in `remote-config/`** (`rates.json`, `taxslabs.json`, `schemes.json`, `articles.json`). Gradle's `syncRemoteConfigAssets` task automatically copies them into `app/src/main/assets/remote-config/` during `preBuild`, and `.github/workflows/validate-config.yml` rejects any drift, missing `asOf`, or `"UNVERIFIED"` entry.

---

## 1. `remote-config/rates.json` — Official Sources & Tracked Keys

| Category | Keys | Primary Official Source |
| :--- | :--- | :--- |
| **RBI Monetary Policy** | `market.rbi_repo_rate`, `market.rbi_sdf_rate`, `market.rbi_msf_rate`, `market.rbi_crr`, `market.india_10y_gsec`, `market.cpi_inflation` | RBI Monetary Policy Statement & Current Rates (`https://www.rbi.org.in/`) |
| **Market & Bullion Reference** | `market.gold.24k_10g`, `market.gold.22k_10g`, `market.silver.1kg`, `market.usd_inr`, `market.sensex`, `market.nifty50` | IBJA (`https://ibjarates.com/`), RBI FBIL Reference Rate, BSE (`https://www.bseindia.com/`), NSE (`https://www.nseindia.com/`) |
| **Retail Loan Bands & Caps** | `loan.home.rate_min/max`, `loan.home.eblr_spread`, `loan.home.ltv_cap`, `loan.home.pmay_max_subsidy`, `loan.car.*`, `loan.personal.*`, `loan.education.*`, `loan.gold.*`, `loan.lap.*`, `loan.business.*`, `loan.cc_emi.*`, `loan.bank_staff.*` | SBI / HDFC / ICICI retail lending rate cards & RBI Master Directions |
| **Bank FD / RD & Benchmarks** | `deposit.fd.default_rate`, `deposit.fd.senior_bonus`, `deposit.rd.default_rate`, `bankFdRates[]` (SBI, HDFC, ICICI, Axis, Kotak, BoB, PNB, Canara, Post Office TD, Unity SFB) | Respective bank retail term-deposit rate cards |
| **Planner & MF Benchmarks** | `mf.equity.default_cagr`, `mf.hybrid.default_cagr`, `mf.debt.default_cagr`, `mf.expense.direct/regular`, `planner.inflation.general/education/medical`, `tax.gst.banking_services` | AMFI India (`https://www.amfiindia.com/`), CBIC GST Council |

---

## 2. `remote-config/schemes.json` — Small Savings & Retirement

| Scheme Group | Keys / Tables | Official Source |
| :--- | :--- | :--- |
| **MoF / DEA Quarterly Small Savings** | `scheme.ppf.rate`, `scheme.ssy.rate`, `scheme.scss.rate`, `scheme.nsc.rate`, `scheme.kvp.rate`, `scheme.kvp.doubling_months`, `scheme.pomis.rate`, `scheme.potd.1y/2y/3y/5y`, `scheme.pord.rate`, `scheme.mssc.rate` | Dept. of Economic Affairs (DEA) quarterly circular (`https://dea.gov.in/`) & India Post (`https://www.indiapost.gov.in/`) |
| **Retirement & Pension** | `scheme.epf.rate`, `scheme.eps.wage_ceiling`, `scheme.nps.default_return`, `scheme.apy.*`, `scheme.pmsym.*`, `apyTable[]`, `pmsymTable[]`, `seniorPensionSchemes[]` | EPFO (`https://www.epfindia.gov.in/`), PFRDA (`https://www.pfrda.org.in/`), MoLE (`https://maandhan.in/`) |

---

## 3. `remote-config/taxslabs.json` — CBDT Income Tax & TDS

- Verify active Financial Years (`FY 2026-27`, `FY 2025-26`, `FY 2024-25`) against the **Income-tax Act, 2025** (effective 1 April 2026 — e.g. Sec 202 New Regime, Sec 156 Rebate, Sec 123 / 126 / 22 / 105 / 102 / 136 / 137 deductions, Sec 393 TDS) and annual Finance Act amendments.
- Verify capital gains keys (`tax.cg.equity_stcg_rate`, `tax.cg.equity_ltcg_rate`, `tax.cg.equity_ltcg_exemption`, `tax.cg.other_ltcg_rate`, `tax.cg.gold_ltcg_months`, `tax.cg.debt_mf_slab_rule_date`).
- Verify `gstSlabs`, `advanceTaxThreshold`, and `advanceTaxSchedule`.

---

## 4. On-Device Import Bundle Format

See `docs/loanjb-update-bundle.json` for a complete sample bundle compatible with **Profile → Data & Rates → Import update file** (max 1 MB).
