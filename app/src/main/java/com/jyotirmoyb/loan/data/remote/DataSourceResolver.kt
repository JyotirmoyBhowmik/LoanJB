package com.jyotirmoyb.loan.data.remote

import com.jyotirmoyb.loan.data.ManualOverrideEntity
import com.jyotirmoyb.loan.domain.LoanCatalog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure domain resolver implementing the 4-tier value resolution rule:
 * 1. Manual Override ([ConfigValueSource.MANUAL])
 * 2. Imported Bundle / Online Remote Config ([ConfigValueSource.IMPORTED] / [ConfigValueSource.ONLINE]),
 *    selecting the newest `dataVersion` when both exist (and when `useOnlineData` is true for Online)
 * 3. Bundled Seed ([ConfigValueSource.BUILT_IN])
 *
 * Also computes per-item `reviewBy` deadlines (explicit or category-default) and staleness.
 */
object DataSourceResolver {

    private const val MILLIS_PER_DAY = 86_400_000L
    const val MARKET_DATA_REVIEW_DAYS = 7
    const val BANK_RATES_REVIEW_DAYS = 45
    const val SMALL_SAVINGS_REVIEW_DAYS = 100
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun resolveAll(
        seedDocuments: Map<String, RemoteConfigDocument>,
        onlineDocuments: Map<String, RemoteConfigDocument>,
        manualOverrides: Map<String, ManualOverrideEntity>,
        useOnlineData: Boolean,
        importedDocuments: Map<String, RemoteConfigDocument> = emptyMap()
    ): List<ResolvedConfigItem> {
        val resolvedMap = LinkedHashMap<String, ResolvedConfigItem>()
        val fileNames = LinkedHashSet<String>().apply {
            addAll(REMOTE_CONFIG_FILES)
            addAll(seedDocuments.keys)
            addAll(onlineDocuments.keys)
            addAll(importedDocuments.keys)
        }

        for (fileName in fileNames) {
            val seedDoc = seedDocuments[fileName]
            val onlineDoc = if (useOnlineData) onlineDocuments[fileName] else null
            val importedDoc = importedDocuments[fileName]

            val seedByKey = seedDoc?.items.orEmpty().associateBy { it.key }
            val onlineByKey = onlineDoc?.items.orEmpty().associateBy { it.key }
            val importedByKey = importedDoc?.items.orEmpty().associateBy { it.key }

            val allKeys = LinkedHashSet<String>().apply {
                addAll(seedByKey.keys)
                addAll(onlineByKey.keys)
                addAll(importedByKey.keys)
            }

            val onlineVsImportedCmp = if (onlineDoc != null && importedDoc != null) {
                compareDataVersions(importedDoc.dataVersion, onlineDoc.dataVersion)
            } else {
                0
            }

            for (key in allKeys) {
                val seedItem = seedByKey[key]
                val onlineItem = onlineByKey[key]
                val importedItem = importedByKey[key]

                // Choose between imported and online based on document dataVersion (imported wins ties)
                val (remoteWinItem, remoteWinDoc, remoteWinSource) = when {
                    importedItem != null && onlineItem != null -> {
                        if (onlineVsImportedCmp >= 0) {
                            Triple(importedItem, importedDoc, ConfigValueSource.IMPORTED)
                        } else {
                            Triple(onlineItem, onlineDoc, ConfigValueSource.ONLINE)
                        }
                    }
                    importedItem != null -> Triple(importedItem, importedDoc, ConfigValueSource.IMPORTED)
                    onlineItem != null -> Triple(onlineItem, onlineDoc, ConfigValueSource.ONLINE)
                    else -> Triple(null, null, ConfigValueSource.BUILT_IN)
                }

                val baseItem = remoteWinItem ?: seedItem ?: continue
                val baseDoc = if (remoteWinItem != null) remoteWinDoc else seedDoc
                val defaultScalar = (seedItem ?: baseItem).value

                val category = ConfigCategory.fromWireName(
                    wireName = baseItem.category ?: seedItem?.category,
                    key = key
                )
                val label = baseItem.label?.takeIf { it.isNotBlank() }
                    ?: seedItem?.label?.takeIf { it.isNotBlank() }
                    ?: key
                val unit = baseItem.unit.ifBlank { seedItem?.unit.orEmpty() }

                val manualOverride = manualOverrides[key]
                val source: ConfigValueSource
                val valueText: String
                val numericValue: Double?
                val asOfIso: String
                val lastVerified: String

                if (manualOverride != null) {
                    source = ConfigValueSource.MANUAL
                    val parsedNum = manualOverride.valueText.toDoubleOrNull()
                    if (defaultScalar.isNumeric && parsedNum != null) {
                        numericValue = parsedNum
                        valueText = ConfigScalar(manualOverride.valueText, parsedNum).formattedNumber()
                    } else {
                        numericValue = parsedNum
                        valueText = manualOverride.valueText
                    }
                    asOfIso = manualOverride.updatedOnDate.ifBlank {
                        baseItem.asOf ?: baseDoc?.publishedOn ?: baseItem.effectiveFrom
                    }
                    lastVerified = asOfIso
                } else if (remoteWinItem != null) {
                    source = remoteWinSource
                    valueText = remoteWinItem.value.formattedNumber()
                    numericValue = remoteWinItem.value.numericValue
                    asOfIso = remoteWinItem.asOf?.takeIf { it.isNotBlank() }
                        ?: remoteWinDoc?.publishedOn?.takeIf { it.isNotBlank() }
                        ?: remoteWinItem.lastVerified.takeIf { !it.equals(UNVERIFIED_MARKER, ignoreCase = true) }
                        ?: remoteWinItem.effectiveFrom
                    lastVerified = remoteWinItem.lastVerified
                } else {
                    source = ConfigValueSource.BUILT_IN
                    valueText = baseItem.value.formattedNumber()
                    numericValue = baseItem.value.numericValue
                    asOfIso = baseItem.asOf?.takeIf { it.isNotBlank() }
                        ?: seedDoc?.publishedOn?.takeIf { it.isNotBlank() }
                        ?: baseItem.effectiveFrom
                    lastVerified = baseItem.lastVerified
                }

                val rawReviewBy = baseItem.reviewBy?.takeIf { isoRegex.matches(it) }
                    ?: seedItem?.reviewBy?.takeIf { isoRegex.matches(it) }
                    ?: computeDefaultReviewBy(
                        category = category,
                        key = key,
                        referenceDateIso = lastVerified.takeIf { isoRegex.matches(it) } ?: asOfIso
                    )

                resolvedMap[key] = ResolvedConfigItem(
                    key = key,
                    label = label,
                    category = category,
                    fileName = fileName,
                    valueText = valueText,
                    numericValue = numericValue,
                    unit = unit,
                    effectiveFrom = baseItem.effectiveFrom,
                    asOfDate = formatIsoToIndiaDate(asOfIso),
                    sourceName = baseItem.sourceName.ifBlank { seedItem?.sourceName.orEmpty() },
                    sourceUrl = baseItem.sourceUrl.ifBlank { seedItem?.sourceUrl.orEmpty() },
                    lastVerified = lastVerified,
                    source = source,
                    defaultValueText = defaultScalar.formattedNumber(),
                    defaultNumericValue = defaultScalar.numericValue,
                    reviewBy = rawReviewBy,
                    evidenceNote = baseItem.evidenceNote.ifBlank { seedItem?.evidenceNote.orEmpty() }
                )
            }
        }
        return resolvedMap.values.toList()
    }

    fun selectWinningDocument(
        seedDoc: RemoteConfigDocument?,
        onlineDoc: RemoteConfigDocument?,
        importedDoc: RemoteConfigDocument?,
        useOnlineData: Boolean
    ): Pair<RemoteConfigDocument?, ConfigValueSource> {
        val effectiveOnline = if (useOnlineData) onlineDoc else null
        return when {
            importedDoc != null && effectiveOnline != null -> {
                if (compareDataVersions(importedDoc.dataVersion, effectiveOnline.dataVersion) >= 0) {
                    importedDoc to ConfigValueSource.IMPORTED
                } else {
                    effectiveOnline to ConfigValueSource.ONLINE
                }
            }
            importedDoc != null -> importedDoc to ConfigValueSource.IMPORTED
            effectiveOnline != null -> effectiveOnline to ConfigValueSource.ONLINE
            else -> seedDoc to ConfigValueSource.BUILT_IN
        }
    }

    fun compareDataVersions(a: String, b: String): Int {
        if (a == b) return 0
        val partsA = a.split('.', '-', '_')
        val partsB = b.split('.', '-', '_')
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val tokenA = partsA.getOrNull(i) ?: return -1
            val tokenB = partsB.getOrNull(i) ?: return 1
            val numA = tokenA.toIntOrNull()
            val numB = tokenB.toIntOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                tokenA.compareTo(tokenB)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun resolveDouble(resolvedMap: Map<String, ResolvedConfigItem>, key: String, fallback: Double): Double =
        resolvedMap[key]?.numericValue ?: fallback

    fun resolveInt(resolvedMap: Map<String, ResolvedConfigItem>, key: String, fallback: Int): Int =
        resolvedMap[key]?.numericValue?.toInt() ?: fallback

    fun resolveText(resolvedMap: Map<String, ResolvedConfigItem>, key: String, fallback: String): String =
        resolvedMap[key]?.valueText?.takeIf { it.isNotBlank() } ?: fallback

    fun resolveCatalog(baseCatalog: LoanCatalog, resolvedMap: Map<String, ResolvedConfigItem>): LoanCatalog {
        if (resolvedMap.isEmpty()) return baseCatalog
        val updatedCategories = baseCatalog.categories.map { category ->
            val minRate = category.rateMinKey?.let { resolveDouble(resolvedMap, it, category.rateRangeMin) }
                ?: category.rateRangeMin
            val maxRate = category.rateMaxKey?.let { resolveDouble(resolvedMap, it, category.rateRangeMax) }
                ?: category.rateRangeMax
            val ltvMax = category.ltvCapKey?.let { resolveDouble(resolvedMap, it, category.ltvMaxPercent) }
                ?: category.ltvMaxPercent

            val updatedGroups = category.variantGroups.map { group ->
                val updatedVariants = group.variants.map { variant ->
                    val vMin = variant.rateMinKey?.let { resolveDouble(resolvedMap, it, variant.rateRangeMin) }
                        ?: variant.rateRangeMin
                    val vMax = variant.rateMaxKey?.let { resolveDouble(resolvedMap, it, variant.rateRangeMax) }
                        ?: variant.rateRangeMax
                    variant.copy(rateRangeMin = vMin, rateRangeMax = vMax)
                }
                group.copy(variants = updatedVariants)
            }

            category.copy(
                rateRangeMin = minRate,
                rateRangeMax = maxRate,
                ltvMaxPercent = ltvMax,
                variantGroups = updatedGroups
            )
        }
        return baseCatalog.copy(categories = updatedCategories)
    }

    fun formatIsoToIndiaDate(iso: String): String {
        val trimmed = iso.trim()
        if (!isoRegex.matches(trimmed)) return trimmed
        return runCatching {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = inFmt.parse(trimmed) ?: return@runCatching trimmed
            outFmt.format(parsed)
        }.getOrDefault(trimmed)
    }

    fun formatToCompactDate(dateStr: String): String {
        val trimmed = dateStr.trim()
        if (trimmed.isEmpty()) return trimmed
        return runCatching {
            val utc = TimeZone.getTimeZone("UTC")
            val outFmt = SimpleDateFormat("d MMM yy", Locale.US).apply { timeZone = utc }
            if (isoRegex.matches(trimmed)) {
                val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = utc
                    isLenient = false
                }
                val parsed = inFmt.parse(trimmed) ?: return@runCatching trimmed
                return@runCatching outFmt.format(parsed)
            }
            val indiaFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
                timeZone = utc
                isLenient = false
            }
            val parsed = indiaFmt.parse(trimmed) ?: return@runCatching trimmed
            outFmt.format(parsed)
        }.getOrDefault(trimmed)
    }

    fun formatMillisToCompactDate(millis: Long): String {
        if (millis <= 0L) return ""
        return runCatching {
            val outFmt = SimpleDateFormat("d MMM yy", Locale.US)
            outFmt.format(Date(millis))
        }.getOrDefault("")
    }

    fun computeNewestTaxAndLoanVerifiedIso(items: List<ResolvedConfigItem>): String? {
        return items
            .asSequence()
            .filter { it.category == ConfigCategory.LOAN_RATES || it.category == ConfigCategory.TAX_SLABS }
            .map { it.lastVerified }
            .filter { isoRegex.matches(it) }
            .maxOrNull()
    }

    fun isTaxOrLoanDataStale(
        items: List<ResolvedConfigItem>,
        thresholdDays: Int = 90,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val newestIso = computeNewestTaxAndLoanVerifiedIso(items) ?: return true
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
            val parsed = sdf.parse(newestIso) ?: return@runCatching true
            val ageDays = (nowMillis - parsed.time) / MILLIS_PER_DAY
            ageDays > thresholdDays
        }.getOrDefault(true)
    }

    /**
     * Category default reviewBy calculation relative to [referenceDateIso] (YYYY-MM-DD):
     * - Market data: +7 days
     * - Quarterly small-savings / scheme rates: +100 days
     * - Bank loan & deposit rates: +45 days
     * - Tax / GST rules: until the next 1 April (YYYY-04-01)
     */
    fun computeDefaultReviewBy(
        category: ConfigCategory,
        key: String,
        referenceDateIso: String
    ): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val parsed = runCatching { sdf.parse(referenceDateIso) }.getOrNull() ?: return "2027-04-01"
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            time = parsed
        }
        val lowerKey = key.lowercase(Locale.US)
        when {
            category == ConfigCategory.MARKET_DATA || lowerKey.startsWith("market.") -> {
                cal.add(Calendar.DAY_OF_YEAR, MARKET_DATA_REVIEW_DAYS)
            }
            category == ConfigCategory.TAX_SLABS || lowerKey.startsWith("tax.") -> {
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)
                val day = cal.get(Calendar.DAY_OF_MONTH)
                val targetYear = if (month < Calendar.APRIL || (month == Calendar.APRIL && day < 1)) {
                    year
                } else {
                    year + 1
                }
                return String.format(Locale.US, "%04d-04-01", targetYear)
            }
            category == ConfigCategory.SCHEME_RATES || lowerKey.startsWith("scheme.") || lowerKey.startsWith("planner.") -> {
                cal.add(Calendar.DAY_OF_YEAR, SMALL_SAVINGS_REVIEW_DAYS)
            }
            else -> {
                cal.add(Calendar.DAY_OF_YEAR, BANK_RATES_REVIEW_DAYS)
            }
        }
        return sdf.format(cal.time)
    }

    /**
     * Returns true if [reviewByIso] (YYYY-MM-DD) is strictly before today's UTC date at [nowMillis].
     */
    fun isDatePastReviewBy(reviewByIso: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isoRegex.matches(reviewByIso)) return false
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val todayIso = sdf.format(Date(nowMillis))
        return todayIso > reviewByIso
    }

    fun countReviewDueItems(items: Collection<ResolvedConfigItem>, nowMillis: Long = System.currentTimeMillis()): Int =
        items.count { it.isReviewDue(nowMillis) }
}
