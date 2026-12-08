package com.jyotirmoyb.loan.data.remote

import com.squareup.moshi.Moshi
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class PlausibilityFlag(
    val key: String,
    val reason: String
)

object RemoteConfigValidator {

    private const val MAX_PAYLOAD_BYTES = 2 * 1024 * 1024
    const val MAX_UPDATE_BUNDLE_BYTES = 1024 * 1024

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val KEY_REGEX = Regex("^[a-z0-9_.]+$")

    fun isValidIsoCalendarDate(dateStr: String): Boolean {
        if (!ISO_DATE_REGEX.matches(dateStr)) return false
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val parsed = sdf.parse(dateStr) ?: return@runCatching false
            sdf.format(parsed) == dateStr
        }.getOrDefault(false)
    }

    /**
     * Validates an HTTPS source URL.
     * When [requireNonRootPath] is true (default for verified items), rejects bare homepages
     * where the path is empty or "/" only.
     */
    fun isValidHttpsUrl(url: String, requireNonRootPath: Boolean = true): Boolean = runCatching {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return@runCatching false
        val uri = URI(trimmed)
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            return@runCatching false
        }
        if (requireNonRootPath) {
            val path = uri.path?.trim().orEmpty()
            if (path.isEmpty() || path == "/") {
                return@runCatching false
            }
        }
        true
    }.getOrDefault(false)

    fun extractHttpsHost(url: String): String? = runCatching {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val uri = URI(trimmed)
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase(Locale.US) ?: return null
        host.removePrefix("www.")
    }.getOrNull()

    fun parseAndValidate(
        rawJson: String,
        moshi: Moshi = RemoteConfigMoshi.instance
    ): Result<RemoteConfigDocument> = runCatching {
        require(rawJson.isNotBlank()) { "Remote config JSON cannot be empty." }
        require(rawJson.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
            "Remote config JSON exceeds maximum size limit."
        }
        val adapter = moshi.adapter(RemoteConfigDocument::class.java)
        val doc = adapter.fromJson(rawJson)
            ?: throw IllegalArgumentException("Failed to deserialize RemoteConfigDocument.")
        validateDocument(doc).getOrThrow()
        doc
    }

    fun validateDocument(doc: RemoteConfigDocument): Result<Unit> = runCatching {
        require(doc.schemaVersion == 1) {
            "Unsupported schemaVersion=${doc.schemaVersion} (expected 1)."
        }
        require(doc.dataVersion.isNotBlank()) { "dataVersion cannot be blank." }
        require(isValidIsoCalendarDate(doc.publishedOn)) {
            "Invalid publishedOn date '${doc.publishedOn}' (expected YYYY-MM-DD)."
        }
        val hasContent = doc.items.isNotEmpty() || !doc.articles.isNullOrEmpty()
        require(hasContent) { "RemoteConfigDocument must contain at least one item or article." }

        val seenKeys = HashSet<String>(doc.items.size)
        for (item in doc.items) {
            require(KEY_REGEX.matches(item.key)) { "Invalid item key '${item.key}'." }
            require(seenKeys.add(item.key)) { "Duplicate item key '${item.key}'." }
            require(isValidIsoCalendarDate(item.effectiveFrom)) {
                "Invalid effectiveFrom '${item.effectiveFrom}' for key '${item.key}'."
            }
            val isUnverified = item.lastVerified.equals(UNVERIFIED_MARKER, ignoreCase = true)
            require(isUnverified || isValidIsoCalendarDate(item.lastVerified)) {
                "Invalid lastVerified '${item.lastVerified}' for key '${item.key}'."
            }
            item.asOf?.takeIf { it.isNotBlank() }?.let { asOfDate ->
                require(isValidIsoCalendarDate(asOfDate)) {
                    "Invalid asOf '$asOfDate' for key '${item.key}'."
                }
            }
            item.reviewBy?.takeIf { it.isNotBlank() }?.let { reviewByDate ->
                require(isValidIsoCalendarDate(reviewByDate)) {
                    "Invalid reviewBy '$reviewByDate' for key '${item.key}'."
                }
            }
            require(item.sourceName.isNotBlank()) {
                "sourceName cannot be blank for key '${item.key}'."
            }
            if (item.sourceUrl.isNotBlank()) {
                // Reject bare homepage "/" for verified items
                val requireDeepPath = !isUnverified
                require(isValidHttpsUrl(item.sourceUrl, requireNonRootPath = requireDeepPath)) {
                    "Invalid sourceUrl '${item.sourceUrl}' for key '${item.key}': verified items require an https:// URL with a non-root path (bare homepage '/' is rejected)."
                }
            }
            if (item.evidenceNote.isNotBlank()) {
                require(!item.evidenceNote.contains('\n') && !item.evidenceNote.contains('\r')) {
                    "evidenceNote for key '${item.key}' must be a single line."
                }
            }
            validateHardBounds(item.key, item.value.numericValue, item.unit)?.let { boundErr ->
                throw IllegalArgumentException(boundErr)
            }
        }

        doc.gstSlabs?.let { validateGstSlabs(it).getOrThrow() }
        doc.bankFdRates?.let { validateBankFdRates(it).getOrThrow() }
        doc.apyTable?.let { validateApyTable(it).getOrThrow() }
        doc.pmsymTable?.let { validatePmsymTable(it).getOrThrow() }
        doc.seniorPensionSchemes?.let { validateSeniorPensionSchemes(it).getOrThrow() }
        doc.taxYears?.let { validateTaxYears(it).getOrThrow() }
    }

    /**
     * Enforces strict release evidence rules on every item in a remote-config document:
     * - `sourceUrl` must be a non-blank specific official HTTPS page (not a homepage '/')
     * - `evidenceNote` must be a non-blank single-line note (>= 5 chars) describing what was checked
     */
    fun validateStrictEvidence(doc: RemoteConfigDocument): Result<Unit> = runCatching {
        validateDocument(doc).getOrThrow()
        for (item in doc.items) {
            require(item.sourceUrl.isNotBlank() && isValidHttpsUrl(item.sourceUrl, requireNonRootPath = true)) {
                "Item '${item.key}' requires a specific official HTTPS sourceUrl (bare homepage '/' is rejected), got '${item.sourceUrl}'."
            }
            val note = item.evidenceNote.trim()
            require(note.length >= 5 && !note.contains('\n') && !note.contains('\r')) {
                "Item '${item.key}' requires a non-blank one-line evidenceNote (>= 5 chars), got '${item.evidenceNote}'."
            }
        }
    }

    fun parseAndValidateUpdateBundle(
        rawJson: String,
        knownItemsByKey: Map<String, RemoteConfigItem>,
        moshi: Moshi = RemoteConfigMoshi.instance
    ): Result<LoanJbUpdateBundle> = runCatching {
        require(rawJson.isNotBlank()) { "Update bundle JSON cannot be empty." }
        val byteLen = rawJson.toByteArray(Charsets.UTF_8).size
        require(byteLen <= MAX_UPDATE_BUNDLE_BYTES) {
            "Update bundle exceeds the 1 MB size limit ($byteLen bytes)."
        }
        val adapter = moshi.adapter(LoanJbUpdateBundle::class.java)
        val bundle = adapter.fromJson(rawJson)
            ?: throw IllegalArgumentException("Failed to parse LoanJbUpdateBundle JSON.")
        validateUpdateBundle(bundle, knownItemsByKey).getOrThrow()
        bundle
    }

    fun validateUpdateBundle(
        bundle: LoanJbUpdateBundle,
        knownItemsByKey: Map<String, RemoteConfigItem>
    ): Result<Unit> = runCatching {
        require(bundle.bundleVersion == 1) {
            "Unsupported bundleVersion=${bundle.bundleVersion} (expected 1)."
        }
        require(isValidIsoCalendarDate(bundle.generatedOn)) {
            "Invalid generatedOn date '${bundle.generatedOn}'."
        }
        require(bundle.dataVersion.isNotBlank()) {
            "Bundle dataVersion cannot be blank."
        }

        fun validateSectionItems(section: UpdateBundleSection?, sectionLabel: String) {
            if (section == null) return
            val seen = HashSet<String>()
            for (item in section.items) {
                require(seen.add(item.key)) {
                    "Duplicate key '${item.key}' in $sectionLabel."
                }
                val known = knownItemsByKey[item.key]
                    ?: throw IllegalArgumentException("Unknown key '${item.key}' in $sectionLabel.")
                if (known.value.isNumeric) {
                    require(item.value.isNumeric) {
                        "Key '${item.key}' expects a numeric value."
                    }
                }
                if (known.unit.isNotBlank() && item.unit.isNotBlank()) {
                    require(known.unit == item.unit) {
                        "Unit mismatch for key '${item.key}': expected '${known.unit}', got '${item.unit}'."
                    }
                }
                require(isValidIsoCalendarDate(item.effectiveFrom)) {
                    "Invalid effectiveFrom '${item.effectiveFrom}' on '${item.key}'."
                }
                require(!item.lastVerified.equals(UNVERIFIED_MARKER, ignoreCase = true) && isValidIsoCalendarDate(item.lastVerified)) {
                    "Update bundle item '${item.key}' must have a valid ISO lastVerified date (cannot be UNVERIFIED)."
                }
                item.asOf?.takeIf { it.isNotBlank() }?.let { asOfDate ->
                    require(isValidIsoCalendarDate(asOfDate)) {
                        "Invalid asOf '$asOfDate' on '${item.key}'."
                    }
                }
                item.reviewBy?.takeIf { it.isNotBlank() }?.let { reviewByDate ->
                    require(isValidIsoCalendarDate(reviewByDate)) {
                        "Invalid reviewBy '$reviewByDate' on '${item.key}'."
                    }
                }
                require(item.sourceName.isNotBlank()) {
                    "sourceName cannot be blank on '${item.key}'."
                }
                require(item.sourceUrl.isNotBlank() && isValidHttpsUrl(item.sourceUrl, requireNonRootPath = true)) {
                    "Invalid sourceUrl '${item.sourceUrl}' on '${item.key}': must be https:// with a non-root path (bare homepage '/' is not allowed)."
                }
                val effectiveUnit = item.unit.ifBlank { known.unit }
                validateHardBounds(item.key, item.value.numericValue, effectiveUnit)?.let { boundErr ->
                    throw IllegalArgumentException(boundErr)
                }
            }

            section.gstSlabs?.let { validateGstSlabs(it).getOrThrow() }
            section.bankFdRates?.let { validateBankFdRates(it).getOrThrow() }
            section.apyTable?.let { validateApyTable(it).getOrThrow() }
            section.pmsymTable?.let { validatePmsymTable(it).getOrThrow() }
            section.seniorPensionSchemes?.let { validateSeniorPensionSchemes(it).getOrThrow() }
            section.taxYears?.let { validateTaxYears(it).getOrThrow() }
        }

        validateSectionItems(bundle.rates, "rates")
        validateSectionItems(bundle.taxslabs, "taxslabs")
        validateSectionItems(bundle.schemes, "schemes")

        for (unchangedKey in bundle.confirmedUnchanged) {
            require(knownItemsByKey.containsKey(unchangedKey)) {
                "Unknown key '$unchangedKey' in confirmedUnchanged."
            }
        }
    }

    /**
     * Enforces hard bounds on numeric values:
     * - Interest rates (`% p.a.` or `.rate` / `repo_rate` / `rate_min` / `rate_max`): `0.0..40.0`
     * - Percentages (`%`, `% of Basic`, etc.): `0.0..100.0`
     * - Market prices / quotes (`INR/10g`, `INR/kg`, `INR/USD`, `pts`, `market.*` prices): `> 0.0`
     */
    fun validateHardBounds(key: String, numericValue: Double?, unit: String): String? {
        val num = numericValue ?: return null
        if (!num.isFinite()) {
            return "Value for '$key' must be a finite number."
        }

        val normalizedUnit = unit.trim()
        val lowerKey = key.lowercase(Locale.US)

        val isInterestRate = normalizedUnit.contains("% p.a.", ignoreCase = true) ||
            (normalizedUnit.contains("%") && (
                lowerKey.endsWith(".rate") ||
                    lowerKey.contains(".rate_") ||
                    lowerKey.endsWith("_min") ||
                    lowerKey.endsWith("_max") ||
                    lowerKey.contains("repo_rate") ||
                    lowerKey.contains("sdf_rate") ||
                    lowerKey.contains("msf_rate") ||
                    lowerKey.contains("bank_staff.") ||
                    lowerKey.contains("gsec_10y_yield") ||
                    lowerKey.contains("cpi_inflation") ||
                    lowerKey.contains("expected_return") ||
                    lowerKey.contains("default_rate") ||
                    lowerKey.contains("annuity_rate") ||
                    lowerKey.contains("pre_return") ||
                    lowerKey.contains("post_return") ||
                    lowerKey.contains("default_inflation")
                ))

        if (isInterestRate) {
            if (num < 0.0 || num > 40.0) {
                return "Interest rate '$key' ($num $unit) is outside hard bounds (0% to 40%)."
            }
            return null
        }

        val isPercentage = normalizedUnit == "%" ||
            normalizedUnit.startsWith("% ") ||
            normalizedUnit.endsWith("%") ||
            lowerKey.endsWith("_percent") ||
            lowerKey.endsWith("_ltv") ||
            lowerKey.endsWith("_ltv_cap") ||
            lowerKey.startsWith("tco.stamp_duty.") ||
            lowerKey.startsWith("tco.registration.")

        if (isPercentage) {
            if (num < 0.0 || num > 100.0) {
                return "Percentage '$key' ($num $unit) is outside hard bounds (0% to 100%)."
            }
            return null
        }

        val isPriceOrQuote = normalizedUnit.equals("INR/10g", ignoreCase = true) ||
            normalizedUnit.equals("INR/kg", ignoreCase = true) ||
            normalizedUnit.equals("INR/USD", ignoreCase = true) ||
            normalizedUnit.equals("pts", ignoreCase = true) ||
            lowerKey.startsWith("market.gold") ||
            lowerKey.startsWith("market.silver") ||
            lowerKey == "market.usd_inr" ||
            lowerKey == "market.sensex" ||
            lowerKey == "market.nifty_50"

        if (isPriceOrQuote) {
            if (num <= 0.0) {
                return "Market price/quote '$key' ($num $unit) must be greater than 0."
            }
        }

        return null
    }

    /**
     * Checks whether a proposed change from [oldNumeric] to [newNumeric] exceeds the per-key
     * plausibility tolerance and must be flagged as "Large change — please confirm":
     * - Tax slab limits / deductions / tax rules (`tax.*` or `TAX_SLABS`): any change
     * - Repo / loan / deposit / scheme interest rates: move > 1.0 percentage point
     * - Gold, silver, FX, indices & numeric caps/prices: relative move > 15%
     */
    fun checkPlausibilityChange(
        key: String,
        category: ConfigCategory,
        unit: String,
        oldNumeric: Double?,
        newNumeric: Double?
    ): PlausibilityFlag? {
        val oldNum = oldNumeric ?: return null
        val newNum = newNumeric ?: return null
        val diff = abs(newNum - oldNum)
        if (diff <= 1e-6) return null

        val lowerKey = key.lowercase(Locale.US)
        val normalizedUnit = unit.trim()

        if (category == ConfigCategory.TAX_SLABS || lowerKey.startsWith("tax.")) {
            return PlausibilityFlag(
                key = key,
                reason = "Large change — please confirm (tax rule/slab changed)"
            )
        }

        val isRate = normalizedUnit.contains("% p.a.", ignoreCase = true) ||
            lowerKey.contains("repo_rate") ||
            lowerKey.contains("sdf_rate") ||
            lowerKey.contains("msf_rate") ||
            lowerKey.contains("rbi_crr") ||
            lowerKey.endsWith(".rate") ||
            lowerKey.contains(".rate_") ||
            (category in setOf(ConfigCategory.LOAN_RATES, ConfigCategory.DEPOSIT_RATES, ConfigCategory.SCHEME_RATES) &&
                normalizedUnit.contains("%"))

        if (isRate) {
            if (diff > 1.0) {
                return PlausibilityFlag(
                    key = key,
                    reason = "Large change — please confirm (moved by ${String.format(Locale.US, "%.2f", diff)} pts > 1.0 pt)"
                )
            }
            return null
        }

        if (oldNum != 0.0) {
            val pctMove = diff / abs(oldNum)
            if (pctMove > 0.15) {
                return PlausibilityFlag(
                    key = key,
                    reason = "Large change — please confirm (moved by ${String.format(Locale.US, "%.1f%%", pctMove * 100.0)} > 15%)"
                )
            }
        }

        return null
    }

    private fun validateGstSlabs(slabs: List<Double>): Result<Unit> = runCatching {
        require(slabs.isNotEmpty()) { "gstSlabs cannot be empty." }
        for (rate in slabs) {
            require(rate in 0.0..100.0) { "GST slab rate $rate out of bounds (0..100)." }
        }
    }

    private fun validateBankFdRates(rates: List<BankFdRateSeed>): Result<Unit> = runCatching {
        for (row in rates) {
            require(row.bankId.isNotBlank() && row.bankName.isNotBlank()) {
                "BankFdRateSeed must have non-blank bankId and bankName."
            }
            require(row.generalRate in 0.0..40.0 && row.seniorRate in 0.0..40.0) {
                "Bank FD rate out of bounds (0..40%) for ${row.bankId}."
            }
        }
    }

    private fun validateApyTable(rows: List<ApyContributionRow>): Result<Unit> = runCatching {
        for (row in rows) {
            require(row.entryAge in 18..40) { "APY entryAge ${row.entryAge} must be between 18 and 40." }
            require(row.pension1000 > 0 && row.pension5000 >= row.pension1000) {
                "Invalid APY contribution values for age ${row.entryAge}."
            }
        }
    }

    private fun validatePmsymTable(rows: List<PmsymContributionRow>): Result<Unit> = runCatching {
        for (row in rows) {
            require(row.entryAge in 18..40) { "PM-SYM entryAge ${row.entryAge} must be between 18 and 40." }
            require(row.monthlyContribution > 0) { "PM-SYM contribution must be > 0." }
        }
    }

    private fun validateSeniorPensionSchemes(schemes: List<SeniorSchemeStatusRule>): Result<Unit> = runCatching {
        for (scheme in schemes) {
            require(scheme.id.isNotBlank() && scheme.name.isNotBlank()) {
                "Senior pension scheme id/name cannot be blank."
            }
            require(scheme.ratePercent in 0.0..40.0) {
                "Senior pension scheme '${scheme.id}' rate ${scheme.ratePercent} out of bounds (0..40%)."
            }
        }
    }

    private fun validateTaxYears(taxYears: List<TaxYearRules>): Result<Unit> = runCatching {
        require(taxYears.isNotEmpty()) { "taxYears cannot be empty." }
        for (fy in taxYears) {
            require(fy.fyCode.isNotBlank()) { "fyCode cannot be blank." }
            require(isValidIsoCalendarDate(fy.effectiveFrom)) {
                "Invalid effectiveFrom '${fy.effectiveFrom}' on ${fy.fyCode}."
            }
            require(fy.cessPercent in 0.0..100.0) {
                "cessPercent ${fy.cessPercent} out of bounds on ${fy.fyCode}."
            }
            validateSlabList(fy.newRegime.slabsGeneral, "${fy.fyCode} newRegime.slabsGeneral").getOrThrow()
            validateSlabList(fy.oldRegime.slabsGeneral, "${fy.fyCode} oldRegime.slabsGeneral").getOrThrow()
            fy.oldRegime.slabsSenior?.let {
                validateSlabList(it, "${fy.fyCode} oldRegime.slabsSenior").getOrThrow()
            }
            fy.oldRegime.slabsSuperSenior?.let {
                validateSlabList(it, "${fy.fyCode} oldRegime.slabsSuperSenior").getOrThrow()
            }
        }
    }

    private fun validateSlabList(slabs: List<TaxSlabBand>, contextLabel: String): Result<Unit> = runCatching {
        require(slabs.isNotEmpty()) { "$contextLabel cannot be empty." }
        var prevUpTo = -1.0
        for ((idx, band) in slabs.withIndex()) {
            require(band.ratePercent in 0.0..100.0) {
                "Invalid tax slab rate ${band.ratePercent}% in $contextLabel."
            }
            val upTo = band.upTo
            if (upTo != null) {
                require(upTo > prevUpTo) {
                    "Tax slabs in $contextLabel must be in strictly ascending order of upTo ($upTo <= $prevUpTo)."
                }
                prevUpTo = upTo
            } else {
                require(idx == slabs.lastIndex) {
                    "Null upTo (top slab) is only allowed on the final slab in $contextLabel."
                }
            }
        }
    }

    fun validateManualOverride(item: ResolvedConfigItem, rawValue: String): Result<String> = runCatching {
        val trimmed = rawValue.trim()
        require(trimmed.isNotEmpty()) { "Value cannot be empty." }
        if (item.isEditableNumeric) {
            val parsed = trimmed.toDoubleOrNull()
                ?: throw IllegalArgumentException("Please enter a valid number.")
            require(parsed.isFinite() && parsed >= 0.0) { "Value must be a non-negative number." }
            validateHardBounds(item.key, parsed, item.unit)?.let { boundErr ->
                throw IllegalArgumentException(boundErr)
            }
            ConfigScalar(trimmed, parsed).formattedNumber()
        } else {
            trimmed
        }
    }
}
