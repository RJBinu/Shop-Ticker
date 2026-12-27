package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditRecordEntity
import com.example.data.LocalBackupManager
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.StapleTemplateEntity
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.domain.ItemSuggestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SuggestionAndTemplateTest {

    @Test
    fun `buildSuggestions aggregates frequency and latest attributes`() {
        val listItems = listOf(
            ShoppingItemEntity(
                id = 1L,
                listId = 1L,
                name = "Milk",
                note = "Low fat",
                quantity = 1.0,
                unit = "L",
                category = "DAIRY",
                createdAt = 1_000L
            ),
            ShoppingItemEntity(
                id = 2L,
                listId = 2L,
                name = "Almond Milk",
                quantity = 1.0,
                unit = "pack",
                category = "DAIRY",
                createdAt = 2_000L
            )
        )
        val audits = listOf(
            AuditRecordEntity(
                id = 10L,
                listId = 1L,
                listTitle = "Monday",
                itemName = "milk",
                quantity = 2.0,
                unit = "L",
                category = "DAIRY",
                shoppedAt = 5_000L
            )
        )
        val staples = listOf(
            StapleTemplateItemEntity(
                id = 20L,
                templateId = 1L,
                name = "Eggs",
                quantity = 12.0,
                unit = "pcs",
                category = "DAIRY"
            )
        )

        val suggestions = ItemSuggestionEngine.buildSuggestions(listItems, audits, staples)
        assertEquals(3, suggestions.size)

        val milk = suggestions.first()
        assertEquals("milk", milk.name)
        assertEquals(2.0, milk.quantity, 0.001)
        assertEquals("L", milk.unit)
        assertEquals("Low fat", milk.note)
        assertEquals(3, milk.frequency)
    }

    @Test
    fun `filterSuggestions prioritizes prefix matches and skips unchecked items`() {
        val all = ItemSuggestionEngine.buildSuggestions(
            listItems = listOf(
                ShoppingItemEntity(id = 1L, listId = 1L, name = "Milk", quantity = 2.0, unit = "L", createdAt = 3_000L),
                ShoppingItemEntity(id = 2L, listId = 1L, name = "Mint Leaves", quantity = 1.0, unit = "bunch", createdAt = 2_000L),
                ShoppingItemEntity(id = 3L, listId = 1L, name = "Almond Milk", quantity = 1.0, unit = "pack", createdAt = 4_000L)
            ),
            auditRecords = emptyList()
        )

        val filtered = ItemSuggestionEngine.filterSuggestions(
            allSuggestions = all,
            rawQuery = "mi",
            existingUncheckedNames = setOf("mint leaves"),
            limit = 8
        )

        assertEquals(listOf("Milk", "Almond Milk"), filtered.map { it.name })
    }

    @Test
    fun `backup serialization round-trips staple templates and supports older json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupManager = LocalBackupManager.getInstance(context)

        val list = ShoppingListWithItems(
            list = ShoppingListEntity(id = 1L, title = "Monday", isPinned = true, createdAt = 100L, updatedAt = 200L),
            items = listOf(
                ShoppingItemEntity(
                    id = 1L,
                    listId = 1L,
                    name = "Tomatoes",
                    note = "Roma",
                    quantity = 2.0,
                    unit = "kg",
                    category = "PRODUCE",
                    sortOrder = 0
                )
            )
        )
        val template = StapleTemplateWithItems(
            template = StapleTemplateEntity(id = 7L, title = "Weekly Basics", createdAt = 300L, updatedAt = 400L),
            items = listOf(
                StapleTemplateItemEntity(
                    id = 9L,
                    templateId = 7L,
                    name = "Milk",
                    note = "Full cream",
                    quantity = 2.0,
                    unit = "L",
                    category = "DAIRY",
                    sortOrder = 0
                )
            )
        )

        val json = backupManager.serializeToJson(
            lists = listOf(list),
            templates = listOf(template)
        )
        val bundle = backupManager.deserializeBundleFromJson(json)

        assertEquals(1, bundle.lists.size)
        val templates = bundle.templates
        assertNotNull(templates)
        assertEquals(1, templates!!.size)
        assertEquals("Weekly Basics", templates.first().first.title)
        assertEquals("Milk", templates.first().second.first().name)
        assertEquals("Full cream", templates.first().second.first().note)

        val legacyJson = """{"version":4,"lists":[{"title":"Tuesday","items":[{"name":"Bread","quantity":1,"unit":"pcs"}]}]}"""
        val legacyBundle = backupManager.deserializeBundleFromJson(legacyJson)
        assertEquals(1, legacyBundle.lists.size)
        assertNull(legacyBundle.templates)
        assertTrue(legacyBundle.lists.first().second.first().name == "Bread")
    }

    @Test
    fun `smartRebuyPicks excludes items already unchecked on list and caps results`() {
        val listItems = listOf(
            ShoppingItemEntity(id = 1L, listId = 1L, name = "Milk", quantity = 2.0, unit = "L", createdAt = 3_000L),
            ShoppingItemEntity(id = 2L, listId = 1L, name = "Eggs", quantity = 12.0, unit = "pcs", createdAt = 4_000L)
        )
        val audits = listOf(
            AuditRecordEntity(id = 10L, listId = 1L, listTitle = "Mon", itemName = "Milk", quantity = 2.0, unit = "L", category = "DAIRY", shoppedAt = 5_000L),
            AuditRecordEntity(id = 11L, listId = 1L, listTitle = "Tue", itemName = "Bananas", quantity = 6.0, unit = "pcs", category = "PRODUCE", shoppedAt = 6_000L)
        )
        val staples = listOf(
            StapleTemplateItemEntity(id = 20L, templateId = 1L, name = "OneOffUnused", quantity = 1.0, unit = "pcs")
        )

        val suggestions = ItemSuggestionEngine.buildSuggestions(listItems, audits, staples)
        val picks = ItemSuggestionEngine.smartRebuyPicks(
            allSuggestions = suggestions,
            existingUncheckedNames = setOf("milk"),
            limit = 5
        )

        assertEquals(listOf("Bananas", "OneOffUnused", "Eggs"), picks.map { it.name })
    }
}
