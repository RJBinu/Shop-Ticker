package com.example

import com.example.data.AuditRecordEntity
import com.example.domain.AuditAnalytics
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.ShoppingCategory
import com.example.domain.SortDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class AuditAnalyticsTest {

    private fun timestamp(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance(Locale.US).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleRecords(): List<AuditRecordEntity> {
        return listOf(
            AuditRecordEntity(
                id = 1L,
                listId = 1L,
                listTitle = "Monday Market",
                itemName = "Tomatoes",
                quantity = 2.0,
                unit = "kg",
                category = ShoppingCategory.PRODUCE.code,
                shoppedAt = timestamp(2026, Calendar.DECEMBER, 14, 10)
            ),
            AuditRecordEntity(
                id = 2L,
                listId = 2L,
                listTitle = "Bakery Run",
                itemName = "Sourdough Bread",
                quantity = 1.0,
                unit = "pcs",
                category = ShoppingCategory.BAKERY.code,
                shoppedAt = timestamp(2026, Calendar.DECEMBER, 16, 14)
            ),
            AuditRecordEntity(
                id = 3L,
                listId = 2L,
                listTitle = "Bakery Run",
                itemName = "Tomatoes",
                quantity = 1.5,
                unit = "kg",
                category = ShoppingCategory.PRODUCE.code,
                shoppedAt = timestamp(2026, Calendar.DECEMBER, 16, 16)
            ),
            AuditRecordEntity(
                id = 4L,
                listId = 3L,
                listTitle = "Monthly Pantry",
                itemName = "Milk",
                quantity = 4.0,
                unit = "L",
                category = ShoppingCategory.DAIRY.code,
                shoppedAt = timestamp(2026, Calendar.NOVEMBER, 20, 9)
            ),
            AuditRecordEntity(
                id = 5L,
                listId = 4L,
                listTitle = "Annual Party",
                itemName = "Olive Oil",
                quantity = 3.0,
                unit = "bottle",
                category = ShoppingCategory.PANTRY.code,
                shoppedAt = timestamp(2025, Calendar.DECEMBER, 15, 11)
            )
        )
    }

    @Test
    fun filtersWeekMonthYearAndAllCorrectly() {
        val now = timestamp(2026, Calendar.DECEMBER, 16, 18)
        val records = sampleRecords()

        val week = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.WEEK,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(3, week.totalEntries)
        assertEquals(2, week.uniqueItemCount)
        assertEquals(7, week.timelineBuckets.size)

        val month = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.MONTH,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(3, month.totalEntries)

        val lastMonth = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.MONTH,
            periodOffset = -1,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(1, lastMonth.totalEntries)
        assertEquals("Milk", lastMonth.filteredEntries.first().itemName)

        val year2026 = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.YEAR,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(4, year2026.totalEntries)
        assertEquals(12, year2026.timelineBuckets.size)

        val all = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(5, all.totalEntries)
    }

    @Test
    fun sortsByEveryItemAttribute() {
        val now = timestamp(2026, Calendar.DECEMBER, 16, 18)
        val records = sampleRecords()

        val byQtyDesc = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.QUANTITY,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals("Milk", byQtyDesc.filteredEntries.first().itemName)
        assertEquals("Sourdough Bread", byQtyDesc.filteredEntries.last().itemName)

        val byNameAsc = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.ITEM_NAME,
            sortDirection = SortDirection.ASCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals("Milk", byNameAsc.filteredEntries.first().itemName)
        assertEquals("Tomatoes", byNameAsc.filteredEntries.last().itemName)

        val byUnitAsc = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.UNIT,
            sortDirection = SortDirection.ASCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals("bottle", byUnitAsc.filteredEntries.first().unit)

        val byFrequencyDesc = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.FREQUENCY,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals("Tomatoes", byFrequencyDesc.groupedItems.first().itemName)
        assertEquals(2, byFrequencyDesc.groupedItems.first().purchaseCount)
        assertEquals(3.5, byFrequencyDesc.groupedItems.first().totalQuantity, 0.001)
        assertEquals(
            listOf(2L, 1L),
            byFrequencyDesc.groupedItems.first().listRefs.map { it.listId }
        )
    }

    @Test
    fun filtersByCategoryUnitListAndQuery() {
        val now = timestamp(2026, Calendar.DECEMBER, 16, 18)
        val records = sampleRecords()

        val byCategoryAndUnit = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            categoryFilter = ShoppingCategory.PRODUCE,
            unitFilter = "kg",
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(2, byCategoryAndUnit.totalEntries)
        assertTrue(byCategoryAndUnit.filteredEntries.all { it.itemName == "Tomatoes" })

        val byList = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            listTitleFilter = "Bakery Run",
            nowMillis = now,
            locale = Locale.US
        )
        assertEquals(2, byList.totalEntries)
    }

    @Test
    fun computesPeriodComparisonTopStapleAndBucketTopCategory() {
        val now = timestamp(2026, Calendar.DECEMBER, 16, 18)
        val records = sampleRecords()

        val month = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.MONTH,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            nowMillis = now,
            locale = Locale.US
        )

        // Dec 2026 has 3 entries (2 Tomatoes, 1 Sourdough Bread); Nov 2026 has 1 entry (Milk)
        val comparison = month.periodComparison!!
        assertEquals(1, comparison.previousEntries)
        assertEquals(2, comparison.entriesDelta)
        assertEquals(200, comparison.entriesDeltaPercent)
        assertEquals(1, comparison.uniqueItemsDelta)

        val topStaple = month.topStaple!!
        assertEquals("Tomatoes", topStaple.itemName)
        assertEquals(2, topStaple.purchaseCount)
        assertEquals(3.5, topStaple.totalQuantity, 0.001)

        val week2Bucket = month.timelineBuckets.first { it.label == "W2" }
        assertEquals(1, week2Bucket.count)
        assertEquals(ShoppingCategory.PRODUCE.code, week2Bucket.topCategory?.code)
        assertEquals(1, week2Bucket.topCategoryCount)

        val week3Bucket = month.timelineBuckets.first { it.label == "W3" }
        assertEquals(2, week3Bucket.count)
    }
}
