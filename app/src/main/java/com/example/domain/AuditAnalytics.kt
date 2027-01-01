package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.AuditRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import kotlin.math.roundToInt

enum class AuditPeriod(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All")
}

enum class AuditSortField(val label: String) {
    SHOPPED_AT("Date"),
    ITEM_NAME("Name"),
    QUANTITY("Quantity"),
    UNIT("Unit"),
    CATEGORY("Category"),
    LIST_TITLE("List"),
    DAY_OF_WEEK("Day"),
    FREQUENCY("Bought Count")
}

enum class SortDirection(val label: String) {
    DESCENDING("Desc"),
    ASCENDING("Asc")
}

enum class AuditViewMode(val label: String) {
    ENTRIES("Items Log"),
    SUMMARY("Grouped")
}

@Immutable
data class PeriodWindow(
    val startMillis: Long,
    val endMillis: Long,
    val label: String,
    val relativeHint: String
)

@Immutable
data class AuditBucket(
    val label: String,
    val count: Int,
    val topCategory: CategoryInfo? = null,
    val topCategoryCount: Int = 0
)

@Immutable
data class CategoryAuditStat(
    val category: CategoryInfo,
    val count: Int,
    val share: Float
)

@Immutable
data class CategorySpendStat(
    val category: CategoryInfo,
    val totalSpend: Double,
    val share: Float,
    val pricedCount: Int
)

@Immutable
data class UnitTotalStat(
    val unit: String,
    val totalQuantity: Double
)

@Immutable
data class TopStapleStat(
    val itemName: String,
    val purchaseCount: Int,
    val totalQuantity: Double,
    val unit: String,
    val category: CategoryInfo
)

@Immutable
data class AuditPeriodComparison(
    val previousEntries: Int,
    val previousUniqueItems: Int,
    val entriesDelta: Int,
    val entriesDeltaPercent: Int?,
    val uniqueItemsDelta: Int,
    val previousLabel: String
)

@Immutable
data class AuditListRef(
    val listId: Long,
    val listTitle: String
)

@Immutable
data class ItemPriceTrendStat(
    val key: String,
    val itemName: String,
    val unit: String,
    val category: CategoryInfo,
    val latestPrice: Double,
    val previousPrice: Double,
    val avgPrice: Double,
    val delta: Double,
    val deltaPercent: Int,
    val sampleCount: Int
)

@Immutable
data class GroupedAuditItem(
    val key: String,
    val itemName: String,
    val totalQuantity: Double,
    val unit: String,
    val category: CategoryInfo,
    val purchaseCount: Int,
    val latestShoppedAt: Long,
    val listTitles: List<String>,
    val listRefs: List<AuditListRef> = emptyList(),
    val totalSpend: Double = 0.0,
    val pricedCount: Int = 0,
    val lastUnitPrice: Double? = null,
    val avgUnitPrice: Double? = null,
    val priceDelta: Double? = null
)

@Immutable
data class AuditComputationResult(
    val periodWindow: PeriodWindow,
    val filteredEntries: List<AuditRecordEntity>,
    val groupedItems: List<GroupedAuditItem>,
    val totalEntries: Int,
    val uniqueItemCount: Int,
    val unitTotals: List<UnitTotalStat>,
    val categoryBreakdown: List<CategoryAuditStat>,
    val timelineBuckets: List<AuditBucket>,
    val availableUnits: List<String>,
    val availableLists: List<String>,
    val availableCategories: List<CategoryInfo>,
    val topStaple: TopStapleStat? = null,
    val periodComparison: AuditPeriodComparison? = null,
    val totalSpend: Double = 0.0,
    val pricedItemCount: Int = 0,
    val categorySpendBreakdown: List<CategorySpendStat> = emptyList(),
    val priceChanges: List<ItemPriceTrendStat> = emptyList()
)

object AuditAnalytics {

    private val calendarCache = ThreadLocal.withInitial { Calendar.getInstance() }

    fun computePeriodWindow(
        period: AuditPeriod,
        offset: Int,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): PeriodWindow {
        if (period == AuditPeriod.ALL) {
            return PeriodWindow(
                startMillis = Long.MIN_VALUE,
                endMillis = Long.MAX_VALUE,
                label = "All Time",
                relativeHint = "Complete shopping history"
            )
        }

        val startCal = Calendar.getInstance(locale).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val endCal = Calendar.getInstance(locale)

        return when (period) {
            AuditPeriod.WEEK -> {
                val firstDay = startCal.firstDayOfWeek
                val currentDay = startCal.get(Calendar.DAY_OF_WEEK)
                val diff = (currentDay - firstDay + 7) % 7
                startCal.add(Calendar.DAY_OF_MONTH, -diff)
                startCal.add(Calendar.WEEK_OF_YEAR, offset)

                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.DAY_OF_MONTH, 7)

                val displayEndCal = Calendar.getInstance(locale).apply {
                    timeInMillis = endCal.timeInMillis - 1L
                }
                val startFmt = SimpleDateFormat("MMM d", locale)
                val endFmt = SimpleDateFormat("MMM d, yyyy", locale)
                val label = "${startFmt.format(Date(startCal.timeInMillis))} – ${
                    endFmt.format(Date(displayEndCal.timeInMillis))
                }"
                val hint = when (offset) {
                    0 -> "This week"
                    -1 -> "Last week"
                    else -> "${-offset} weeks ago"
                }
                PeriodWindow(startCal.timeInMillis, endCal.timeInMillis, label, hint)
            }

            AuditPeriod.MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.add(Calendar.MONTH, offset)

                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.MONTH, 1)

                val fmt = SimpleDateFormat("MMMM yyyy", locale)
                val label = fmt.format(Date(startCal.timeInMillis))
                val hint = when (offset) {
                    0 -> "This month"
                    -1 -> "Last month"
                    else -> "${-offset} months ago"
                }
                PeriodWindow(startCal.timeInMillis, endCal.timeInMillis, label, hint)
            }

            AuditPeriod.YEAR -> {
                startCal.set(Calendar.MONTH, Calendar.JANUARY)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.add(Calendar.YEAR, offset)

                endCal.timeInMillis = startCal.timeInMillis
                endCal.add(Calendar.YEAR, 1)

                val fmt = SimpleDateFormat("yyyy", locale)
                val label = fmt.format(Date(startCal.timeInMillis))
                val hint = when (offset) {
                    0 -> "This year"
                    -1 -> "Last year"
                    else -> "${-offset} years ago"
                }
                PeriodWindow(startCal.timeInMillis, endCal.timeInMillis, label, hint)
            }

            AuditPeriod.ALL -> error("Handled above")
        }
    }

    fun analyze(
        allRecords: List<AuditRecordEntity>,
        period: AuditPeriod,
        periodOffset: Int,
        sortField: AuditSortField,
        sortDirection: SortDirection,
        searchQuery: String = "",
        categoryFilter: ShoppingCategory? = null,
        categoryCodeFilter: String? = categoryFilter?.code,
        customCategories: List<CustomCategory> = emptyList(),
        categoryOrder: List<String> = emptyList(),
        unitFilter: String? = null,
        listTitleFilter: String? = null,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): AuditComputationResult {
        val window = computePeriodWindow(period, periodOffset, nowMillis, locale)
        val inPeriod = if (period == AuditPeriod.ALL) {
            allRecords
        } else {
            allRecords.filter { it.shoppedAt >= window.startMillis && it.shoppedAt < window.endMillis }
        }

        val availableUnits = inPeriod
            .map { it.unit.trim().ifEmpty { "pcs" } }
            .distinctBy { it.lowercase(locale) }
            .sortedBy { it.lowercase(locale) }

        val availableLists = inPeriod
            .map { it.listTitle.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { it.lowercase(locale) }

        val availableCategories = inPeriod
            .map { ShoppingCategory.resolve(it.category, customCategories) }
            .distinctBy { it.code }
            .sortedBy { ShoppingCategory.sortOrderIndex(it.code, customCategories, categoryOrder) }

        val query = searchQuery.trim().lowercase(locale)
        val filtered = inPeriod.filter { record ->
            val category = ShoppingCategory.resolve(record.category, customCategories)
            val matchesCategory = categoryCodeFilter == null ||
                category.code.equals(categoryCodeFilter, ignoreCase = true)
            val matchesUnit = unitFilter == null || record.unit.equals(unitFilter, ignoreCase = true)
            val matchesList = listTitleFilter == null ||
                record.listTitle.equals(listTitleFilter, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                record.itemName.lowercase(locale).contains(query) ||
                record.listTitle.lowercase(locale).contains(query) ||
                record.unit.lowercase(locale).contains(query) ||
                category.label.lowercase(locale).contains(query)
            matchesCategory && matchesUnit && matchesList && matchesQuery
        }

        // Frequency map per normalized (name, unit) for frequency sorting on individual entries
        val freqMap = mutableMapOf<String, Int>()
        filtered.forEach { record ->
            val k = "${record.itemName.trim().lowercase(locale)}|${record.unit.trim().lowercase(locale)}"
            freqMap[k] = (freqMap[k] ?: 0) + 1
        }

        val sortedEntries = sortEntries(
            entries = filtered,
            sortField = sortField,
            sortDirection = sortDirection,
            frequencyLookup = freqMap,
            customCategories = customCategories,
            locale = locale
        )

        val groupedRaw = buildGroupedItems(filtered, customCategories, locale)
        val sortedGrouped = sortGroupedItems(
            items = groupedRaw,
            sortField = sortField,
            sortDirection = sortDirection,
            locale = locale
        )

        val unitTotals = filtered
            .groupBy { it.unit.trim().lowercase(locale).ifEmpty { "pcs" } }
            .map { (_, items) ->
                val displayUnit = items.first().unit.trim().ifEmpty { "pcs" }
                UnitTotalStat(
                    unit = displayUnit,
                    totalQuantity = items.sumOf { it.quantity }
                )
            }
            .sortedByDescending { it.totalQuantity }

        val totalCount = filtered.size
        val categoryBreakdown = if (totalCount == 0) {
            emptyList()
        } else {
            filtered
                .groupBy { ShoppingCategory.resolve(it.category, customCategories) }
                .map { (cat, items) ->
                    CategoryAuditStat(
                        category = cat,
                        count = items.size,
                        share = items.size.toFloat() / totalCount.toFloat()
                    )
                }
                .sortedByDescending { it.count }
        }

        val pricedRecords = filtered.filter { it.totalSpend != null }
        val totalSpend = pricedRecords.sumOf { it.totalSpend ?: 0.0 }
        val categorySpendBreakdown = if (totalSpend <= 0.0) {
            emptyList()
        } else {
            pricedRecords
                .groupBy { ShoppingCategory.resolve(it.category, customCategories) }
                .map { (cat, items) ->
                    val spend = items.sumOf { it.totalSpend ?: 0.0 }
                    CategorySpendStat(
                        category = cat,
                        totalSpend = spend,
                        share = (spend / totalSpend).toFloat().coerceIn(0f, 1f),
                        pricedCount = items.size
                    )
                }
                .filter { it.totalSpend > 0.0 }
                .sortedByDescending { it.totalSpend }
        }

        val priceChanges = buildPriceChanges(filtered, customCategories, locale)

        val uniqueItems = filtered
            .map { it.itemName.trim().lowercase(locale) }
            .distinct()
            .size

        val timelineBuckets = buildTimelineBuckets(
            records = filtered,
            period = period,
            window = window,
            customCategories = customCategories,
            locale = locale
        )

        val topStaple = groupedRaw
            .maxWithOrNull(
                compareBy<GroupedAuditItem> { it.purchaseCount }
                    .thenBy { it.latestShoppedAt }
                    .thenBy { it.totalQuantity }
            )
            ?.let { top ->
                TopStapleStat(
                    itemName = top.itemName,
                    purchaseCount = top.purchaseCount,
                    totalQuantity = top.totalQuantity,
                    unit = top.unit,
                    category = top.category
                )
            }

        val periodComparison = if (period != AuditPeriod.ALL) {
            val prevWindow = computePeriodWindow(period, periodOffset - 1, nowMillis, locale)
            val prevFiltered = allRecords.filter { record ->
                if (record.shoppedAt < prevWindow.startMillis || record.shoppedAt >= prevWindow.endMillis) {
                    return@filter false
                }
                val category = ShoppingCategory.resolve(record.category, customCategories)
                val matchesCategory = categoryCodeFilter == null ||
                    category.code.equals(categoryCodeFilter, ignoreCase = true)
                val matchesUnit = unitFilter == null || record.unit.equals(unitFilter, ignoreCase = true)
                val matchesList = listTitleFilter == null ||
                    record.listTitle.equals(listTitleFilter, ignoreCase = true)
                val matchesQuery = query.isEmpty() ||
                    record.itemName.lowercase(locale).contains(query) ||
                    record.listTitle.lowercase(locale).contains(query) ||
                    record.unit.lowercase(locale).contains(query) ||
                    category.label.lowercase(locale).contains(query)
                matchesCategory && matchesUnit && matchesList && matchesQuery
            }
            val prevEntries = prevFiltered.size
            if (totalCount == 0 && prevEntries == 0) {
                null
            } else {
                val prevUnique = prevFiltered
                    .map { it.itemName.trim().lowercase(locale) }
                    .distinct()
                    .size
                val delta = totalCount - prevEntries
                val deltaPct = if (prevEntries > 0) {
                    ((delta.toDouble() / prevEntries.toDouble()) * 100.0).roundToInt()
                } else {
                    null
                }
                AuditPeriodComparison(
                    previousEntries = prevEntries,
                    previousUniqueItems = prevUnique,
                    entriesDelta = delta,
                    entriesDeltaPercent = deltaPct,
                    uniqueItemsDelta = uniqueItems - prevUnique,
                    previousLabel = prevWindow.relativeHint
                )
            }
        } else {
            null
        }

        return AuditComputationResult(
            periodWindow = window,
            filteredEntries = sortedEntries,
            groupedItems = sortedGrouped,
            totalEntries = totalCount,
            uniqueItemCount = uniqueItems,
            unitTotals = unitTotals,
            categoryBreakdown = categoryBreakdown,
            timelineBuckets = timelineBuckets,
            availableUnits = availableUnits,
            availableLists = availableLists,
            availableCategories = availableCategories,
            topStaple = topStaple,
            periodComparison = periodComparison,
            totalSpend = totalSpend,
            pricedItemCount = pricedRecords.size,
            categorySpendBreakdown = categorySpendBreakdown,
            priceChanges = priceChanges
        )
    }

    private fun sortEntries(
        entries: List<AuditRecordEntity>,
        sortField: AuditSortField,
        sortDirection: SortDirection,
        frequencyLookup: Map<String, Int>,
        customCategories: List<CustomCategory>,
        locale: Locale
    ): List<AuditRecordEntity> {
        val comparator = when (sortField) {
            AuditSortField.SHOPPED_AT -> compareBy<AuditRecordEntity> { it.shoppedAt }
                .thenBy { it.id }

            AuditSortField.ITEM_NAME -> compareBy<AuditRecordEntity> {
                it.itemName.trim().lowercase(locale)
            }.thenByDescending { it.shoppedAt }

            AuditSortField.QUANTITY -> compareBy<AuditRecordEntity> { it.quantity }
                .thenBy { it.itemName.trim().lowercase(locale) }

            AuditSortField.UNIT -> compareBy<AuditRecordEntity> {
                it.unit.trim().lowercase(locale)
            }.thenByDescending { it.quantity }

            AuditSortField.CATEGORY -> compareBy<AuditRecordEntity> {
                ShoppingCategory.resolve(it.category, customCategories).label.lowercase(locale)
            }.thenBy { it.itemName.trim().lowercase(locale) }

            AuditSortField.LIST_TITLE -> compareBy<AuditRecordEntity> {
                it.listTitle.trim().lowercase(locale)
            }.thenByDescending { it.shoppedAt }

            AuditSortField.DAY_OF_WEEK -> compareBy<AuditRecordEntity> {
                dayOfWeekIndex(it.shoppedAt, locale)
            }.thenBy { it.shoppedAt }

            AuditSortField.FREQUENCY -> compareBy<AuditRecordEntity> {
                val k = "${it.itemName.trim().lowercase(locale)}|${it.unit.trim().lowercase(locale)}"
                frequencyLookup[k] ?: 1
            }.thenBy { it.itemName.trim().lowercase(locale) }
        }
        return if (sortDirection == SortDirection.ASCENDING) {
            entries.sortedWith(comparator)
        } else {
            entries.sortedWith(comparator.reversed())
        }
    }

    private fun buildGroupedItems(
        records: List<AuditRecordEntity>,
        customCategories: List<CustomCategory>,
        locale: Locale
    ): List<GroupedAuditItem> {
        return records
            .groupBy {
                "${it.itemName.trim().lowercase(locale)}|${it.unit.trim().lowercase(locale)}"
            }
            .map { (key, group) ->
                val representative = group.maxByOrNull { it.shoppedAt } ?: group.first()
                val topCategory = group
                    .groupBy { ShoppingCategory.resolve(it.category, customCategories) }
                    .maxByOrNull { it.value.size }
                    ?.key ?: ShoppingCategory.OTHER.toInfo()

                val listRefs = group
                    .sortedByDescending { it.shoppedAt }
                    .map { AuditListRef(listId = it.listId, listTitle = it.listTitle) }
                    .distinctBy { it.listId to it.listTitle.trim().lowercase(locale) }

                val pricedInGroup = group.mapNotNull { it.totalSpend }
                val unitPriceChrono = group
                    .filter { it.unitPrice != null && it.unitPrice.isFinite() && it.unitPrice >= 0.0 }
                    .sortedWith(compareBy<AuditRecordEntity> { it.shoppedAt }.thenBy { it.id })
                val lastUnitPrice = unitPriceChrono.lastOrNull()?.unitPrice
                val avgUnitPrice = if (unitPriceChrono.isNotEmpty()) {
                    unitPriceChrono.sumOf { it.unitPrice ?: 0.0 } / unitPriceChrono.size.toDouble()
                } else {
                    null
                }
                val priceDelta = if (unitPriceChrono.size >= 2) {
                    val prev = unitPriceChrono[unitPriceChrono.size - 2].unitPrice ?: 0.0
                    val latest = unitPriceChrono.last().unitPrice ?: 0.0
                    latest - prev
                } else {
                    null
                }
                GroupedAuditItem(
                    key = key,
                    itemName = representative.itemName.trim(),
                    totalQuantity = group.sumOf { it.quantity },
                    unit = representative.unit.trim().ifEmpty { "pcs" },
                    category = topCategory,
                    purchaseCount = group.size,
                    latestShoppedAt = group.maxOf { it.shoppedAt },
                    listTitles = group.map { it.listTitle }.distinct(),
                    listRefs = listRefs,
                    totalSpend = pricedInGroup.sum(),
                    pricedCount = pricedInGroup.size,
                    lastUnitPrice = lastUnitPrice,
                    avgUnitPrice = avgUnitPrice,
                    priceDelta = priceDelta
                )
            }
    }

    private fun buildPriceChanges(
        records: List<AuditRecordEntity>,
        customCategories: List<CustomCategory>,
        locale: Locale
    ): List<ItemPriceTrendStat> {
        return records
            .filter { it.unitPrice != null && it.unitPrice.isFinite() && it.unitPrice > 0.0 }
            .groupBy {
                "${it.itemName.trim().lowercase(locale)}|${it.unit.trim().lowercase(locale)}"
            }
            .mapNotNull { (key, group) ->
                if (group.size < 2) return@mapNotNull null
                val chrono = group.sortedWith(compareBy<AuditRecordEntity> { it.shoppedAt }.thenBy { it.id })
                val prevPrice = chrono[chrono.size - 2].unitPrice ?: return@mapNotNull null
                val latestPrice = chrono.last().unitPrice ?: return@mapNotNull null
                val delta = latestPrice - prevPrice
                if (kotlin.math.abs(delta) < 0.0001 || prevPrice <= 0.0) return@mapNotNull null
                val deltaPct = ((delta / prevPrice) * 100.0).roundToInt()
                val avgPrice = chrono.sumOf { it.unitPrice ?: 0.0 } / chrono.size.toDouble()
                val representative = chrono.last()
                ItemPriceTrendStat(
                    key = key,
                    itemName = representative.itemName.trim(),
                    unit = representative.unit.trim().ifEmpty { "pcs" },
                    category = ShoppingCategory.resolve(representative.category, customCategories),
                    latestPrice = latestPrice,
                    previousPrice = prevPrice,
                    avgPrice = avgPrice,
                    delta = delta,
                    deltaPercent = deltaPct,
                    sampleCount = chrono.size
                )
            }
            .sortedWith(
                compareByDescending<ItemPriceTrendStat> { kotlin.math.abs(it.deltaPercent) }
                    .thenByDescending { kotlin.math.abs(it.delta) }
            )
    }

    private fun sortGroupedItems(
        items: List<GroupedAuditItem>,
        sortField: AuditSortField,
        sortDirection: SortDirection,
        locale: Locale
    ): List<GroupedAuditItem> {
        val comparator = when (sortField) {
            AuditSortField.SHOPPED_AT -> compareBy<GroupedAuditItem> { it.latestShoppedAt }
                .thenBy { it.itemName.lowercase(locale) }

            AuditSortField.ITEM_NAME -> compareBy<GroupedAuditItem> {
                it.itemName.lowercase(locale)
            }

            AuditSortField.QUANTITY -> compareBy<GroupedAuditItem> { it.totalQuantity }
                .thenBy { it.itemName.lowercase(locale) }

            AuditSortField.UNIT -> compareBy<GroupedAuditItem> { it.unit.lowercase(locale) }
                .thenByDescending { it.totalQuantity }

            AuditSortField.CATEGORY -> compareBy<GroupedAuditItem> {
                it.category.label.lowercase(locale)
            }.thenBy { it.itemName.lowercase(locale) }

            AuditSortField.LIST_TITLE -> compareBy<GroupedAuditItem> {
                it.listTitles.firstOrNull()?.lowercase(locale).orEmpty()
            }.thenBy { it.itemName.lowercase(locale) }

            AuditSortField.DAY_OF_WEEK -> compareBy<GroupedAuditItem> {
                dayOfWeekIndex(it.latestShoppedAt, locale)
            }.thenBy { it.latestShoppedAt }

            AuditSortField.FREQUENCY -> compareBy<GroupedAuditItem> { it.purchaseCount }
                .thenBy { it.totalQuantity }
        }
        return if (sortDirection == SortDirection.ASCENDING) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }
    }

    private fun dayOfWeekIndex(timestampMillis: Long, locale: Locale): Int {
        val cal = if (locale == Locale.getDefault()) {
            calendarCache.get()!!
        } else {
            Calendar.getInstance(locale)
        }
        cal.timeInMillis = timestampMillis
        val firstDay = cal.firstDayOfWeek
        return (cal.get(Calendar.DAY_OF_WEEK) - firstDay + 7) % 7
    }

    private fun topCategoryForBucket(
        records: List<AuditRecordEntity>,
        customCategories: List<CustomCategory>
    ): Pair<CategoryInfo?, Int> {
        if (records.isEmpty()) return null to 0
        val top = records
            .groupBy { ShoppingCategory.resolve(it.category, customCategories) }
            .maxByOrNull { it.value.size }
            ?: return null to 0
        return top.key to top.value.size
    }

    private fun buildTimelineBuckets(
        records: List<AuditRecordEntity>,
        period: AuditPeriod,
        window: PeriodWindow,
        customCategories: List<CustomCategory>,
        locale: Locale
    ): List<AuditBucket> {
        val cal = if (locale == Locale.getDefault()) {
            calendarCache.get()!!
        } else {
            Calendar.getInstance(locale)
        }
        return when (period) {
            AuditPeriod.WEEK -> {
                val grouped = Array(7) { mutableListOf<AuditRecordEntity>() }
                val firstDay = cal.firstDayOfWeek
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val idx = (cal.get(Calendar.DAY_OF_WEEK) - firstDay + 7) % 7
                    if (idx in 0..6) grouped[idx].add(rec)
                }
                val fmt = SimpleDateFormat("EEE", locale)
                (0..6).map { offset ->
                    cal.timeInMillis = window.startMillis
                    cal.add(Calendar.DAY_OF_MONTH, offset)
                    val bucketRecords = grouped[offset]
                    val (topCat, topCatCount) = topCategoryForBucket(bucketRecords, customCategories)
                    AuditBucket(
                        label = fmt.format(Date(cal.timeInMillis)),
                        count = bucketRecords.size,
                        topCategory = topCat,
                        topCategoryCount = topCatCount
                    )
                }
            }

            AuditPeriod.MONTH -> {
                cal.timeInMillis = window.startMillis
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val bucketCount = ((maxDay - 1) / 7) + 1
                val grouped = Array(bucketCount) { mutableListOf<AuditRecordEntity>() }
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
                    val weekIndex = ((dayOfMonth - 1) / 7).coerceIn(0, bucketCount - 1)
                    grouped[weekIndex].add(rec)
                }
                (0 until bucketCount).map { idx ->
                    val bucketRecords = grouped[idx]
                    val (topCat, topCatCount) = topCategoryForBucket(bucketRecords, customCategories)
                    AuditBucket(
                        label = "W${idx + 1}",
                        count = bucketRecords.size,
                        topCategory = topCat,
                        topCategoryCount = topCatCount
                    )
                }
            }

            AuditPeriod.YEAR -> {
                val grouped = Array(12) { mutableListOf<AuditRecordEntity>() }
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val month = cal.get(Calendar.MONTH).coerceIn(0, 11)
                    grouped[month].add(rec)
                }
                val fmt = SimpleDateFormat("MMM", locale)
                (0..11).map { monthIdx ->
                    cal.timeInMillis = window.startMillis
                    cal.set(Calendar.MONTH, monthIdx)
                    val bucketRecords = grouped[monthIdx]
                    val (topCat, topCatCount) = topCategoryForBucket(bucketRecords, customCategories)
                    AuditBucket(
                        label = fmt.format(Date(cal.timeInMillis)).take(1),
                        count = bucketRecords.size,
                        topCategory = topCat,
                        topCategoryCount = topCatCount
                    )
                }
            }

            AuditPeriod.ALL -> {
                if (records.isEmpty()) {
                    emptyList()
                } else {
                    val fmt = SimpleDateFormat("MMM yy", locale)
                    records
                        .groupBy { rec ->
                            cal.timeInMillis = rec.shoppedAt
                            cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
                        }
                        .toSortedMap()
                        .entries
                        .toList()
                        .takeLast(8)
                        .map { (_, group) ->
                            val (topCat, topCatCount) = topCategoryForBucket(group, customCategories)
                            AuditBucket(
                                label = fmt.format(Date(group.first().shoppedAt)),
                                count = group.size,
                                topCategory = topCat,
                                topCategoryCount = topCatCount
                            )
                        }
                }
            }
        }
    }
}
