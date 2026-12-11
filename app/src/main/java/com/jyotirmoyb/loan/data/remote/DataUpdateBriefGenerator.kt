package com.jyotirmoyb.loan.data.remote

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generates an up-to-date Markdown brief matching `docs/LoanJB_Data_Update_Brief.md` from the
 * CURRENT resolved data (keys, values, units, reviewBy, sourceUrl) plus today's ISO date,
 * so the user can share or save it and paste it into any AI research tool.
 */
object DataUpdateBriefGenerator {

    const val SHORT_AI_UPDATE_PROMPT =
        "Verify every key in the attached LoanJB_Data_Update_Brief.md against official Indian government/bank primary sources as of today, reject bare homepage URLs, and output a valid loanjb-update-bundle.json."

    fun generateMarkdownBrief(
        items: List<ResolvedConfigItem>,
        dataVersion: String,
        todayIso: String = currentUtcDateIso()
    ): String {
        val todayMillis = parseIsoMillis(todayIso)
        val reviewDueCount = items.count { it.isReviewDue(todayMillis) }
        val byCategory = items.groupBy { it.category }

        val sb = StringBuilder()
        sb.appendLine("# LoanJB Data Update Brief — Official Indian Financial & Regulatory Verification")
        sb.appendLine()
        sb.appendLine("- **Generated On:** `$todayIso`")
        sb.appendLine("- **Current App Data Version:** `$dataVersion`")
        sb.appendLine("- **Total Tracked Keys:** `${items.size}` (`$reviewDueCount` due for review as of `$todayIso`)")
        sb.appendLine()
        sb.appendLine("## 1. Role & Instructions for the Research Agent")
        sb.appendLine("You are verifying official Indian financial rates, statutory limits, and market benchmarks for the **LoanJB** Android app.")
        sb.appendLine()
        sb.appendLine("### Strict Verification Rules")
        sb.appendLine("1. **Primary Official Sources Only:** Verify every item against RBI, Ministry of Finance (DEA), India Post, EPFO, PFRDA, CBDT / Income Tax India, CBIC GST Council, IBJA, NSE/BSE, and official bank interest-rate pages (SBI, HDFC, ICICI, Axis, Kotak, BoB, PNB, LIC HFL, Bajaj).")
        sb.appendLine("2. **Deep `sourceUrl` Required (No Bare Homepages):** Every verified item's `sourceUrl` MUST be an `https://` URL with a non-root path (e.g. `https://www.rbi.org.in/commonman/English/Scripts/Home.aspx`). Bare homepages like `https://www.rbi.org.in/` are rejected by the validator and CI.")
        sb.appendLine("3. **No Invented Numbers:** If an official primary source cannot be confirmed, omit the item from `rates`/`taxslabs`/`schemes` and list it under `unresolved` with a clear `reason`.")
        sb.appendLine("4. **Freshness (`reviewBy`):** Set `lastVerified` and `asOf` to `$todayIso`, and set `reviewBy` using category defaults: Market data +7 days, Bank loan/deposit rates +45 days, Small-savings/scheme rates +100 days, Tax/GST rules next `YYYY-04-01`.")
        sb.appendLine("5. **Hard Bounds:** Interest rates must be `0–40%`, percentages `0–100%`, and market prices `> 0`.")
        sb.appendLine()
        sb.appendLine("## 2. Current Key Inventory (Grouped by Category)")

        ConfigCategory.entries.forEach { category ->
            val catItems = byCategory[category].orEmpty().sortedBy { it.key }
            if (catItems.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("### ${category.displayTitle} (`${category.name}` — ${catItems.size} items)")
                sb.appendLine("| Key | Label | Current Value | Unit | Last Verified | Review By | Status | Source URL |")
                sb.appendLine("|---|---|---|---|---|---|---|---|")
                catItems.forEach { item ->
                    val status = if (todayIso > item.effectiveReviewBy) "REVIEW DUE" else "OK"
                    sb.appendLine(
                        "| `${item.key}` | ${item.label.replace("|", "/")} | `${item.valueText}` | `${item.unit}` | `${item.lastVerified}` | `${item.effectiveReviewBy}` | **$status** | ${item.sourceUrl} |"
                    )
                }
            }
        }

        sb.appendLine()
        sb.appendLine("## 3. Required Output Format (`loanjb-update-bundle.json`)")
        sb.appendLine("Return **only** a single valid JSON object matching the schema below:")
        sb.appendLine("```json")
        sb.appendLine("{")
        sb.appendLine("  \"bundleVersion\": 1,")
        sb.appendLine("  \"generatedOn\": \"$todayIso\",")
        sb.appendLine("  \"generatedBy\": \"AI Research Verification ($todayIso)\",")
        sb.appendLine("  \"dataVersion\": \"${todayIso.replace('-', '.')}\",")
        sb.appendLine("  \"rates\": {")
        sb.appendLine("    \"items\": [")
        sb.appendLine("      {")
        sb.appendLine("        \"key\": \"market.rbi_repo_rate\",")
        sb.appendLine("        \"label\": \"RBI Policy Repo Rate\",")
        sb.appendLine("        \"category\": \"MARKET_DATA\",")
        sb.appendLine("        \"value\": 6.25,")
        sb.appendLine("        \"unit\": \"% p.a.\",")
        sb.appendLine("        \"effectiveFrom\": \"$todayIso\",")
        sb.appendLine("        \"sourceName\": \"Reserve Bank of India MPC\",")
        sb.appendLine("        \"sourceUrl\": \"https://www.rbi.org.in/commonman/English/Scripts/Home.aspx\",")
        sb.appendLine("        \"asOf\": \"$todayIso\",")
        sb.appendLine("        \"lastVerified\": \"$todayIso\",")
        sb.appendLine("        \"reviewBy\": \"${DataSourceResolver.computeDefaultReviewBy(ConfigCategory.MARKET_DATA, "market.rbi_repo_rate", todayIso)}\"")
        sb.appendLine("      }")
        sb.appendLine("    ]")
        sb.appendLine("  },")
        sb.appendLine("  \"taxslabs\": { \"items\": [] },")
        sb.appendLine("  \"schemes\": { \"items\": [] },")
        sb.appendLine("  \"confirmedUnchanged\": [],")
        sb.appendLine("  \"unresolved\": [],")
        sb.appendLine("  \"suggestedNewKeys\": [],")
        sb.appendLine("  \"notes\": []")
        sb.appendLine("}")
        sb.appendLine("```")
        return sb.toString()
    }

    fun currentUtcDateIso(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(nowMillis))
    }

    private fun parseIsoMillis(iso: String): Long = runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(iso)?.time ?: System.currentTimeMillis()
    }.getOrDefault(System.currentTimeMillis())
}
