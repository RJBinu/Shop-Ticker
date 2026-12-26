package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.AuditRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    val count: Int
)

@Immutable
data class CategoryAuditStat(
    val category: CategoryInfo,
    val count: Int,
    val share: Float
)

@Immutable
data class UnitTotalStat(
    val unit: String,
    val totalQuantity: Double
)

@Immutable
data class AuditListRef(
    val listId: Long,
    val listTitle: String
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
    val listRefs: List<AuditListRef> = emptyList()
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
    val availableCategories: List<CategoryInfo>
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
            .sortedBy { ShoppingCategory.sortOrderIndex(it.code, customCategories) }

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

        val uniqueItems = filtered
            .map { it.itemName.trim().lowercase(locale) }
            .distinct()
            .size

        val timelineBuckets = buildTimelineBuckets(
            records = filtered,
            period = period,
            window = window,
            locale = locale
        )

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
            availableCategories = availableCategories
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

                GroupedAuditItem(
                    key = key,
                    itemName = representative.itemName.trim(),
                    totalQuantity = group.sumOf { it.quantity },
                    unit = representative.unit.trim().ifEmpty { "pcs" },
                    category = topCategory,
                    purchaseCount = group.size,
                    latestShoppedAt = group.maxOf { it.shoppedAt },
                    listTitles = group.map { it.listTitle }.distinct(),
                    listRefs = listRefs
                )
            }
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

    private fun buildTimelineBuckets(
        records: List<AuditRecordEntity>,
        period: AuditPeriod,
        window: PeriodWindow,
        locale: Locale
    ): List<AuditBucket> {
        val cal = if (locale == Locale.getDefault()) {
            calendarCache.get()!!
        } else {
            Calendar.getInstance(locale)
        }
        return when (period) {
            AuditPeriod.WEEK -> {
                val counts = IntArray(7)
                val firstDay = cal.firstDayOfWeek
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val idx = (cal.get(Calendar.DAY_OF_WEEK) - firstDay + 7) % 7
                    if (idx in 0..6) counts[idx]++
                }
                val fmt = SimpleDateFormat("EEE", locale)
                (0..6).map { offset ->
                    cal.timeInMillis = window.startMillis
                    cal.add(Calendar.DAY_OF_MONTH, offset)
                    AuditBucket(
                        label = fmt.format(Date(cal.timeInMillis)),
                        count = counts[offset]
                    )
                }
            }

            AuditPeriod.MONTH -> {
                cal.timeInMillis = window.startMillis
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val bucketCount = ((maxDay - 1) / 7) + 1
                val counts = IntArray(bucketCount)
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
                    val weekIndex = ((dayOfMonth - 1) / 7).coerceIn(0, bucketCount - 1)
                    counts[weekIndex]++
                }
                (0 until bucketCount).map { idx ->
                    AuditBucket(label = "W${idx + 1}", count = counts[idx])
                }
            }

            AuditPeriod.YEAR -> {
                val counts = IntArray(12)
                records.forEach { rec ->
                    cal.timeInMillis = rec.shoppedAt
                    val month = cal.get(Calendar.MONTH).coerceIn(0, 11)
                    counts[month]++
                }
                val fmt = SimpleDateFormat("MMM", locale)
                (0..11).map { monthIdx ->
                    cal.timeInMillis = window.startMillis
                    cal.set(Calendar.MONTH, monthIdx)
                    AuditBucket(
                        label = fmt.format(Date(cal.timeInMillis)).take(1),
                        count = counts[monthIdx]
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
                            AuditBucket(
                                label = fmt.format(Date(group.first().shoppedAt)),
                                count = group.size
                            )
                        }
                }
            }
        }
    }
}
