package com.jyotirmoyb.loan.data.remote

import com.jyotirmoyb.loan.data.RemoteConfigCacheEntity
import com.jyotirmoyb.loan.data.RemoteConfigDao
import com.squareup.moshi.Moshi

class UpdateBundleManager(
    private val remoteConfigDao: RemoteConfigDao,
    private val moshi: Moshi = RemoteConfigMoshi.instance
) {
    private val docAdapter = moshi.adapter(RemoteConfigDocument::class.java).indent("  ")
    private val historyAdapter = moshi.adapter(ImportHistoryStore::class.java).indent("  ")
    private val partRegex = Regex("(?i)\\bPART\\s*(\\d+)\\s*(?:/|of)\\s*(\\d+)\\b")

    fun extractImportedDocuments(caches: List<RemoteConfigCacheEntity>): Map<String, RemoteConfigDocument> {
        val map = LinkedHashMap<String, RemoteConfigDocument>()
        for (cache in caches) {
            if (!cache.fileName.startsWith(IMPORTED_PREFIX)) continue
            val logicalFile = cache.fileName.removePrefix(IMPORTED_PREFIX)
            RemoteConfigValidator.parseAndValidate(cache.rawJson, moshi).getOrNull()?.let { doc ->
                map[logicalFile] = doc
            }
        }
        return map
    }

    fun extractOnlineDocuments(caches: List<RemoteConfigCacheEntity>): Map<String, RemoteConfigDocument> {
        val map = LinkedHashMap<String, RemoteConfigDocument>()
        for (cache in caches) {
            if (cache.fileName.startsWith(IMPORTED_PREFIX) || cache.fileName == IMPORT_HISTORY_CACHE_KEY) continue
            RemoteConfigValidator.parseAndValidate(cache.rawJson, moshi).getOrNull()?.let { doc ->
                map[cache.fileName] = doc
            }
        }
        return map
    }

    fun readHistoryCount(caches: List<RemoteConfigCacheEntity>): Int =
        readHistoryStore(caches).entries.size

    fun readLatestHistorySummary(caches: List<RemoteConfigCacheEntity>): String? =
        readHistoryStore(caches).entries.lastOrNull()?.summaryLabel

    private fun readHistoryStore(caches: List<RemoteConfigCacheEntity>): ImportHistoryStore {
        val raw = caches.firstOrNull { it.fileName == IMPORT_HISTORY_CACHE_KEY }?.rawJson ?: return ImportHistoryStore()
        return runCatching { historyAdapter.fromJson(raw) }.getOrNull() ?: ImportHistoryStore()
    }

    fun detectPartInfo(fileName: String?, bundle: LoanJbUpdateBundle): BundlePartInfo? {
        val candidates = buildList {
            if (!fileName.isNullOrBlank()) add(fileName)
            if (bundle.generatedBy.isNotBlank()) add(bundle.generatedBy)
            addAll(bundle.notes)
        }
        for (text in candidates) {
            val match = partRegex.find(text) ?: continue
            val part = match.groupValues[1].toIntOrNull() ?: continue
            val total = match.groupValues[2].toIntOrNull() ?: continue
            if (part in 1..total && total >= 1) {
                return BundlePartInfo(partNumber = part, totalParts = total)
            }
        }
        return null
    }

    fun buildPreview(
        rawJson: String,
        fileName: String? = null,
        seedDocuments: Map<String, RemoteConfigDocument>,
        currentResolved: Map<String, ResolvedConfigItem>
    ): Result<UpdateBundlePreview> = runCatching {
        val knownItemsByKey = LinkedHashMap<String, RemoteConfigItem>()
        for ((_, doc) in seedDocuments) {
            for (item in doc.items) {
                knownItemsByKey[item.key] = item
            }
        }

        val bundle = RemoteConfigValidator.parseAndValidateUpdateBundle(rawJson, knownItemsByKey, moshi).getOrThrow()
        val itemChanges = mutableListOf<BundleItemChange>()
        val tableChanges = mutableListOf<BundleTableChange>()

        fun collectSectionChanges(section: UpdateBundleSection?, targetFileName: String) {
            if (section == null) return
            for (incoming in section.items) {
                val resolved = currentResolved[incoming.key]
                val seedItem = knownItemsByKey[incoming.key]
                val label = incoming.label?.takeIf { it.isNotBlank() }
                    ?: resolved?.label
                    ?: seedItem?.label
                    ?: incoming.key
                val unit = incoming.unit.ifBlank { resolved?.unit ?: seedItem?.unit.orEmpty() }
                val oldValText = resolved?.valueText ?: seedItem?.value?.formattedNumber() ?: "-"
                val newValText = incoming.value.formattedNumber()
                val oldDisplay = if (unit.isBlank()) oldValText else "$oldValText $unit"
                val newDisplay = if (unit.isBlank()) newValText else "$newValText $unit"

                val category = resolved?.category ?: ConfigCategory.fromWireName(incoming.category ?: seedItem?.category, incoming.key)
                val oldNumeric = resolved?.numericValue ?: seedItem?.value?.numericValue
                val newNumeric = incoming.value.numericValue
                val plausibilityFlag = RemoteConfigValidator.checkPlausibilityChange(
                    key = incoming.key,
                    category = category,
                    unit = unit,
                    oldNumeric = oldNumeric,
                    newNumeric = newNumeric
                )

                val enrichedIncoming = incoming.copy(
                    label = label,
                    category = incoming.category ?: seedItem?.category ?: category.name,
                    unit = unit,
                    asOf = incoming.asOf?.takeIf { it.isNotBlank() } ?: incoming.lastVerified,
                    reviewBy = incoming.reviewBy?.takeIf { it.isNotBlank() }
                        ?: DataSourceResolver.computeDefaultReviewBy(category, incoming.key, incoming.lastVerified)
                )

                itemChanges.add(
                    BundleItemChange(
                        key = incoming.key,
                        label = label,
                        fileName = targetFileName,
                        oldValueDisplay = oldDisplay,
                        newValueDisplay = newDisplay,
                        unit = unit,
                        effectiveFrom = incoming.effectiveFrom,
                        sourceName = incoming.sourceName,
                        sourceUrl = incoming.sourceUrl,
                        lastVerified = incoming.lastVerified,
                        incomingItem = enrichedIncoming,
                        isLargeChange = plausibilityFlag != null,
                        plausibilityWarning = plausibilityFlag?.reason
                    )
                )
            }

            section.bankFdRates?.takeIf { it.isNotEmpty() }?.let { rows ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_BANK_FD_RATES,
                        fileName = targetFileName,
                        label = "Bank FD Rate Table",
                        summary = "${rows.size} banks updated",
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "Official Bank Rate Schedules"
                    )
                )
            }
            section.taxYears?.takeIf { it.isNotEmpty() }?.let { years ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_TAX_YEARS,
                        fileName = targetFileName,
                        label = "Income Tax Slabs & Deductions",
                        summary = "${years.size} financial year(s)",
                        effectiveFrom = years.first().effectiveFrom,
                        sourceName = years.first().lawReference
                    )
                )
            }
            section.gstSlabs?.takeIf { it.isNotEmpty() }?.let { slabs ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_GST_SLABS,
                        fileName = targetFileName,
                        label = "GST Slab Rates",
                        summary = slabs.joinToString(", ") { "${it.toInt()}%" },
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "CBIC GST Council"
                    )
                )
            }
            section.advanceTaxThreshold?.let { threshold ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_ADVANCE_TAX_THRESHOLD,
                        fileName = targetFileName,
                        label = "Advance Tax Threshold",
                        summary = "₹${threshold.toLong()}",
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "Income Tax Act"
                    )
                )
            }
            section.seniorPensionSchemes?.takeIf { it.isNotEmpty() }?.let { schemes ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_SENIOR_SCHEMES,
                        fileName = targetFileName,
                        label = "Senior Citizen Pension Schemes",
                        summary = "${schemes.size} scheme rule(s)",
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "Ministry of Finance"
                    )
                )
            }
            section.apyTable?.takeIf { it.isNotEmpty() }?.let { rows ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_APY_TABLE,
                        fileName = targetFileName,
                        label = "Atal Pension Yojana (APY) Chart",
                        summary = "${rows.size} entry-age rows",
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "PFRDA"
                    )
                )
            }
            section.pmsymTable?.takeIf { it.isNotEmpty() }?.let { rows ->
                tableChanges.add(
                    BundleTableChange(
                        id = TABLE_PMSYM_TABLE,
                        fileName = targetFileName,
                        label = "PM-SYM Contribution Chart",
                        summary = "${rows.size} entry-age rows",
                        effectiveFrom = bundle.generatedOn,
                        sourceName = "Ministry of Labour & Employment"
                    )
                )
            }
        }

        collectSectionChanges(bundle.rates, "rates.json")
        collectSectionChanges(bundle.taxslabs, "taxslabs.json")
        collectSectionChanges(bundle.schemes, "schemes.json")

        UpdateBundlePreview(
            bundle = bundle,
            dataVersion = bundle.dataVersion,
            generatedOn = bundle.generatedOn,
            generatedBy = bundle.generatedBy,
            partInfo = detectPartInfo(fileName, bundle),
            itemChanges = itemChanges,
            tableChanges = tableChanges,
            confirmedUnchangedCount = bundle.confirmedUnchanged.size,
            unresolved = bundle.unresolved,
            suggestedNewKeys = bundle.suggestedNewKeys,
            notes = bundle.notes
        )
    }

    suspend fun applyPreview(
        preview: UpdateBundlePreview,
        selectedItemKeys: Set<String>,
        selectedTableIds: Set<String>,
        applyConfirmedUnchanged: Boolean,
        seedDocuments: Map<String, RemoteConfigDocument>,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<Int> = runCatching {
        val allCaches = remoteConfigDao.getAllCachesOnce()
        val existingImportedRaw = allCaches
            .filter { it.fileName.startsWith(IMPORTED_PREFIX) }
            .associate { it.fileName to it.rawJson }
        val existingImportedDocs = extractImportedDocuments(allCaches)

        val confirmedKeysSet = if (applyConfirmedUnchanged) {
            preview.bundle.confirmedUnchanged.toSet()
        } else {
            emptySet()
        }

        var appliedCount = 0

        for (logicalFile in listOf("rates.json", "taxslabs.json", "schemes.json")) {
            val baseDoc = existingImportedDocs[logicalFile] ?: seedDocuments[logicalFile] ?: continue
            val section = when (logicalFile) {
                "rates.json" -> preview.bundle.rates
                "taxslabs.json" -> preview.bundle.taxslabs
                "schemes.json" -> preview.bundle.schemes
                else -> null
            }

            val selectedChangesForFile = preview.itemChanges
                .filter { it.fileName == logicalFile && selectedItemKeys.contains(it.key) }
                .associateBy { it.key }

            var fileTouched = false
            val mergedItems = baseDoc.items.map { existingItem ->
                val incomingChange = selectedChangesForFile[existingItem.key]
                when {
                    incomingChange != null -> {
                        fileTouched = true
                        appliedCount++
                        incomingChange.incomingItem.copy(
                            previousValue = existingItem.value.numericValue ?: existingItem.previousValue
                        )
                    }
                    confirmedKeysSet.contains(existingItem.key) -> {
                        fileTouched = true
                        appliedCount++
                        val cat = ConfigCategory.fromWireName(existingItem.category, existingItem.key)
                        existingItem.copy(
                            lastVerified = preview.generatedOn,
                            asOf = preview.generatedOn,
                            reviewBy = DataSourceResolver.computeDefaultReviewBy(cat, existingItem.key, preview.generatedOn)
                        )
                    }
                    else -> existingItem
                }
            }.toMutableList()

            // Append any selected items that weren't in baseDoc.items yet
            val existingKeysSet = baseDoc.items.map { it.key }.toSet()
            for ((key, change) in selectedChangesForFile) {
                if (!existingKeysSet.contains(key)) {
                    mergedItems.add(change.incomingItem)
                    fileTouched = true
                    appliedCount++
                }
            }

            var updatedBankFdRates = baseDoc.bankFdRates
            var updatedTaxYears = baseDoc.taxYears
            var updatedGstSlabs = baseDoc.gstSlabs
            var updatedAdvanceTaxThreshold = baseDoc.advanceTaxThreshold
            var updatedSeniorSchemes = baseDoc.seniorPensionSchemes
            var updatedApyTable = baseDoc.apyTable
            var updatedPmsymTable = baseDoc.pmsymTable

            if (section != null) {
                if (logicalFile == "rates.json" && selectedTableIds.contains(TABLE_BANK_FD_RATES) && !section.bankFdRates.isNullOrEmpty()) {
                    updatedBankFdRates = mergeBankFdRates(baseDoc.bankFdRates.orEmpty(), section.bankFdRates)
                    fileTouched = true
                    appliedCount++
                }
                if (logicalFile == "taxslabs.json") {
                    if (selectedTableIds.contains(TABLE_TAX_YEARS) && !section.taxYears.isNullOrEmpty()) {
                        updatedTaxYears = section.taxYears
                        fileTouched = true
                        appliedCount++
                    }
                    if (selectedTableIds.contains(TABLE_GST_SLABS) && !section.gstSlabs.isNullOrEmpty()) {
                        updatedGstSlabs = section.gstSlabs
                        fileTouched = true
                        appliedCount++
                    }
                    if (selectedTableIds.contains(TABLE_ADVANCE_TAX_THRESHOLD) && section.advanceTaxThreshold != null) {
                        updatedAdvanceTaxThreshold = section.advanceTaxThreshold
                        fileTouched = true
                        appliedCount++
                    }
                }
                if (logicalFile == "schemes.json") {
                    if (selectedTableIds.contains(TABLE_SENIOR_SCHEMES) && !section.seniorPensionSchemes.isNullOrEmpty()) {
                        updatedSeniorSchemes = section.seniorPensionSchemes
                        fileTouched = true
                        appliedCount++
                    }
                    if (selectedTableIds.contains(TABLE_APY_TABLE) && !section.apyTable.isNullOrEmpty()) {
                        updatedApyTable = section.apyTable
                        fileTouched = true
                        appliedCount++
                    }
                    if (selectedTableIds.contains(TABLE_PMSYM_TABLE) && !section.pmsymTable.isNullOrEmpty()) {
                        updatedPmsymTable = section.pmsymTable
                        fileTouched = true
                        appliedCount++
                    }
                }
            }

            if (fileTouched) {
                val mergedVersion = if (DataSourceResolver.compareDataVersions(preview.dataVersion, baseDoc.dataVersion) >= 0) {
                    preview.dataVersion
                } else {
                    baseDoc.dataVersion
                }
                val mergedPublishedOn = maxOf(preview.generatedOn, baseDoc.publishedOn)
                val updatedDoc = baseDoc.copy(
                    dataVersion = mergedVersion,
                    publishedOn = mergedPublishedOn,
                    items = mergedItems,
                    bankFdRates = updatedBankFdRates,
                    taxYears = updatedTaxYears,
                    gstSlabs = updatedGstSlabs,
                    advanceTaxThreshold = updatedAdvanceTaxThreshold,
                    seniorPensionSchemes = updatedSeniorSchemes,
                    apyTable = updatedApyTable,
                    pmsymTable = updatedPmsymTable
                )
                val serialized = docAdapter.toJson(updatedDoc)
                remoteConfigDao.upsertCache(
                    RemoteConfigCacheEntity(
                        fileName = "$IMPORTED_PREFIX$logicalFile",
                        rawJson = serialized,
                        etag = null,
                        dataVersion = updatedDoc.dataVersion,
                        publishedOn = updatedDoc.publishedOn,
                        fetchedAtMillis = nowMillis
                    )
                )
            }
        }

        if (appliedCount > 0) {
            val prevStore = readHistoryStore(allCaches)
            val partSuffix = preview.partInfo?.let { " (${it.label})" }.orEmpty()
            val entry = ImportHistoryEntry(
                importedAtMillis = nowMillis,
                dataVersion = preview.dataVersion,
                summaryLabel = "${preview.dataVersion}$partSuffix • ${DataSourceResolver.formatToCompactDate(preview.generatedOn)}",
                previousImportedCaches = existingImportedRaw
            )
            val updatedEntries = (prevStore.entries + entry).takeLast(MAX_IMPORT_HISTORY)
            remoteConfigDao.upsertCache(
                RemoteConfigCacheEntity(
                    fileName = IMPORT_HISTORY_CACHE_KEY,
                    rawJson = historyAdapter.toJson(ImportHistoryStore(updatedEntries)),
                    etag = null,
                    dataVersion = preview.dataVersion,
                    publishedOn = preview.generatedOn,
                    fetchedAtMillis = nowMillis
                )
            )
        }

        appliedCount
    }

    fun buildChangeReport(
        preview: UpdateBundlePreview,
        selectedItemKeys: Set<String>,
        selectedTableIds: Set<String>,
        applyConfirmedUnchanged: Boolean
    ): ImportChangeReport {
        val appliedItems = preview.itemChanges.filter { selectedItemKeys.contains(it.key) }
        val appliedTables = preview.tableChanges.filter { selectedTableIds.contains(it.id) }
        val changedCount = appliedItems.size + appliedTables.size
        val confirmedCount = if (applyConfirmedUnchanged) preview.confirmedUnchangedCount else 0
        val unresolvedCount = preview.unresolved.size

        val sb = StringBuilder()
        sb.appendLine("LoanJB Update Bundle Report (${preview.dataVersion} • ${preview.generatedOn})")
        sb.appendLine("$changedCount changed, $confirmedCount confirmed unchanged, $unresolvedCount unresolved")
        if (appliedItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Changed values (${appliedItems.size}):")
            appliedItems.forEach { change ->
                sb.appendLine("- ${change.label} (${change.key}): ${change.oldValueDisplay} -> ${change.newValueDisplay}")
            }
        }
        if (appliedTables.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Updated tables (${appliedTables.size}):")
            appliedTables.forEach { table ->
                sb.appendLine("- ${table.label}: ${table.summary}")
            }
        }
        if (preview.unresolved.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Unresolved (${preview.unresolved.size}):")
            preview.unresolved.forEach { note ->
                sb.appendLine("- ${note.key}: ${note.reason}")
            }
        }

        return ImportChangeReport(
            dataVersion = preview.dataVersion,
            generatedOn = preview.generatedOn,
            changedCount = changedCount,
            confirmedUnchangedCount = confirmedCount,
            unresolvedCount = unresolvedCount,
            detailsText = sb.toString().trim()
        )
    }

    suspend fun undoLastImport(nowMillis: Long = System.currentTimeMillis()): Result<String> = runCatching {
        val allCaches = remoteConfigDao.getAllCachesOnce()
        val store = readHistoryStore(allCaches)
        require(store.entries.isNotEmpty()) { "No import history available to undo." }

        val lastEntry = store.entries.last()
        val remainingEntries = store.entries.dropLast(1)

        // Remove any current imported:* cache that wasn't present in previousImportedCaches
        val currentImportedFiles = allCaches
            .map { it.fileName }
            .filter { it.startsWith(IMPORTED_PREFIX) }

        for (fileName in currentImportedFiles) {
            if (!lastEntry.previousImportedCaches.containsKey(fileName)) {
                remoteConfigDao.deleteCacheByFile(fileName)
            }
        }

        // Restore previous imported:* caches
        for ((fileName, rawJson) in lastEntry.previousImportedCaches) {
            val doc = RemoteConfigValidator.parseAndValidate(rawJson, moshi).getOrNull()
            remoteConfigDao.upsertCache(
                RemoteConfigCacheEntity(
                    fileName = fileName,
                    rawJson = rawJson,
                    etag = null,
                    dataVersion = doc?.dataVersion ?: lastEntry.dataVersion,
                    publishedOn = doc?.publishedOn ?: "2026-12-07",
                    fetchedAtMillis = nowMillis
                )
            )
        }

        if (remainingEntries.isEmpty()) {
            remoteConfigDao.deleteCacheByFile(IMPORT_HISTORY_CACHE_KEY)
        } else {
            remoteConfigDao.upsertCache(
                RemoteConfigCacheEntity(
                    fileName = IMPORT_HISTORY_CACHE_KEY,
                    rawJson = historyAdapter.toJson(ImportHistoryStore(remainingEntries)),
                    etag = null,
                    dataVersion = remainingEntries.last().dataVersion,
                    publishedOn = "2026-12-07",
                    fetchedAtMillis = nowMillis
                )
            )
        }

        lastEntry.summaryLabel
    }

    private fun mergeBankFdRates(
        existing: List<BankFdRateSeed>,
        incoming: List<BankFdRateSeed>
    ): List<BankFdRateSeed> {
        val byId = LinkedHashMap<String, BankFdRateSeed>()
        existing.forEach { byId[it.bankId] = it }
        incoming.forEach { byId[it.bankId] = it }
        return byId.values.toList()
    }

    companion object {
        const val IMPORTED_PREFIX = "imported:"
        const val IMPORT_HISTORY_CACHE_KEY = "__import_history__"
        const val MAX_IMPORT_HISTORY = 5

        const val TABLE_BANK_FD_RATES = "rates:bankFdRates"
        const val TABLE_TAX_YEARS = "taxslabs:taxYears"
        const val TABLE_GST_SLABS = "taxslabs:gstSlabs"
        const val TABLE_ADVANCE_TAX_THRESHOLD = "taxslabs:advanceTaxThreshold"
        const val TABLE_SENIOR_SCHEMES = "schemes:seniorPensionSchemes"
        const val TABLE_APY_TABLE = "schemes:apyTable"
        const val TABLE_PMSYM_TABLE = "schemes:pmsymTable"
    }
}
