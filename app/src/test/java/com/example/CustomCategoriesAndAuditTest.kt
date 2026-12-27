package com.example

import com.example.data.AuditRecordEntity
import com.example.domain.AuditAnalytics
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.CustomCategory
import com.example.domain.ShoppingCategory
import com.example.domain.SortDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CustomCategoriesAndAuditTest {

    private val petCare = CustomCategory(
        code = "CUSTOM_PET_CARE",
        label = "Pet Care",
        colorIndex = 2
    )
    private val pharmacy = CustomCategory(
        code = "CUSTOM_PHARMACY",
        label = "Pharmacy",
        colorIndex = 4
    )

    @Test
    fun `resolves built-in and custom categories cleanly`() {
        val customs = listOf(petCare, pharmacy)

        val resolvedCustom = ShoppingCategory.resolve("CUSTOM_PHARMACY", customs)
        assertTrue(resolvedCustom.isCustom)
        assertEquals("Pharmacy", resolvedCustom.label)
        assertEquals("CUSTOM_PHARMACY", resolvedCustom.code)

        val resolvedBuiltIn = ShoppingCategory.resolve("PRODUCE", customs)
        assertEquals("Produce", resolvedBuiltIn.label)
        assertEquals(false, resolvedBuiltIn.isCustom)

        val fallback = ShoppingCategory.resolve("UNKNOWN_OLD_CAT", customs)
        assertEquals(ShoppingCategory.OTHER.code, fallback.code)
    }

    @Test
    fun `allCategories places custom categories before OTHER`() {
        val all = ShoppingCategory.allCategories(listOf(petCare, pharmacy))
        assertEquals(ShoppingCategory.OTHER.code, all.last().code)
        assertTrue(all.any { it.code == petCare.code && it.label == "Pet Care" })
        assertTrue(all.any { it.code == pharmacy.code && it.label == "Pharmacy" })
    }

    @Test
    fun `sanitizeCode preserves valid custom codes and falls back safely`() {
        val customs = listOf(petCare)
        assertEquals(petCare.code, ShoppingCategory.sanitizeCode("custom_pet_care", customs))
        assertEquals(ShoppingCategory.DAIRY.code, ShoppingCategory.sanitizeCode("DAIRY", customs))
        assertEquals(ShoppingCategory.OTHER.code, ShoppingCategory.sanitizeCode("REMOVED", customs))
    }

    @Test
    fun `audit analytics filters and breaks down custom categories`() {
        val now = 1_766_000_000_000L
        val customs = listOf(petCare)
        val records = listOf(
            AuditRecordEntity(
                id = 1L,
                listId = 1L,
                listTitle = "Weekend",
                itemName = "Cat Litter",
                quantity = 2.0,
                unit = "pcs",
                category = petCare.code,
                shoppedAt = now - 10_000L
            ),
            AuditRecordEntity(
                id = 2L,
                listId = 1L,
                listTitle = "Weekend",
                itemName = "Milk",
                quantity = 1.0,
                unit = "L",
                category = ShoppingCategory.DAIRY.code,
                shoppedAt = now - 5_000L
            )
        )

        val result = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING,
            categoryCodeFilter = petCare.code,
            customCategories = customs,
            nowMillis = now,
            locale = Locale.US
        )

        assertEquals(1, result.totalEntries)
        assertEquals("Cat Litter", result.filteredEntries.first().itemName)
        assertEquals("Pet Care", result.categoryBreakdown.first().category.label)
    }

    @Test
    fun `allCategories and sortOrderIndex honor custom aisle order`() {
        val customs = listOf(petCare, pharmacy)
        val customOrder = listOf(
            ShoppingCategory.DAIRY.code,
            pharmacy.code,
            ShoppingCategory.PRODUCE.code,
            ShoppingCategory.OTHER.code
        )

        val ordered = ShoppingCategory.allCategories(customs, customOrder)
        assertEquals(ShoppingCategory.DAIRY.code, ordered[0].code)
        assertEquals(pharmacy.code, ordered[1].code)
        assertEquals(ShoppingCategory.PRODUCE.code, ordered[2].code)
        assertEquals(ShoppingCategory.OTHER.code, ordered[3].code)
        // Unpositioned built-ins and newly added custom categories follow in default relative order
        assertTrue(
            ordered.indexOfFirst { it.code == ShoppingCategory.BAKERY.code } <
                ordered.indexOfFirst { it.code == petCare.code }
        )
    }
}
