package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.AuditRecordEntity
import com.example.data.LocalBackupManager
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ThemeMode
import com.example.domain.AuditAnalytics
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.CurrencyFormatter
import com.example.domain.ShoppingTextParser
import com.example.domain.SortDirection
import com.example.ui.ListDetailUiState
import com.example.ui.screens.ListDetailScreen
import com.example.ui.theme.DayCartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class BudgetAndVoiceQuickAddTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun currencyFormatterFormatsAndParsesExpectedValues() {
        assertEquals("$12.50", CurrencyFormatter.format(12.5, "$"))
        assertEquals("€1,234.50", CurrencyFormatter.format(1234.5, "€"))
        assertEquals("¥1,235", CurrencyFormatter.format(1234.6, "¥"))
        assertEquals("CHF 8.00", CurrencyFormatter.format(8.0, "CHF"))
        assertEquals("KWD 1.250", CurrencyFormatter.format(1.25, "KWD"))
        assertEquals("1.250", CurrencyFormatter.formatRawAmount(1.25, "KWD"))
        assertEquals("-$4.25", CurrencyFormatter.format(-4.25, "$"))

        assertEquals(4.5, CurrencyFormatter.parsePrice("$4.50")!!, 0.001)
        assertEquals(2.8, CurrencyFormatter.parsePrice("€2,80")!!, 0.001)
        assertEquals(6.25, CurrencyFormatter.parsePrice("CHF 6.25")!!, 0.001)
        assertEquals(1.25, CurrencyFormatter.parsePrice("KWD 1.250")!!, 0.001)
        assertEquals(0.75, CurrencyFormatter.parsePrice("0.750 KD")!!, 0.001)
        assertTrue(CurrencyFormatter.supportedSymbols.contains("KWD"))
        assertNull(CurrencyFormatter.parsePrice(""))
        assertNull(CurrencyFormatter.parsePrice("abc"))
        assertNull(CurrencyFormatter.parsePrice("-3.00"))
    }

    @Test
    fun parserExtractsExplicitTrailingPricesWithoutBreakingQuantities() {
        val apples = ShoppingTextParser.parseSingleLine("2 kg Apples $4.50")
        assertNotNull(apples)
        assertEquals("Apples", apples!!.name)
        assertEquals(2.0, apples.quantity, 0.001)
        assertEquals("kg", apples.unit)
        assertEquals(4.5, apples.unitPrice!!, 0.001)

        val milk = ShoppingTextParser.parseSingleLine("Milk @ 3.25")
        assertNotNull(milk)
        assertEquals("Milk", milk!!.name)
        assertEquals(1.0, milk.quantity, 0.001)
        assertEquals(3.25, milk.unitPrice!!, 0.001)

        val bread = ShoppingTextParser.parseSingleLine("Bread = €2.80")
        assertNotNull(bread)
        assertEquals("Bread", bread!!.name)
        assertEquals(2.8, bread.unitPrice!!, 0.001)

        val eggs = ShoppingTextParser.parseSingleLine("Eggs 12 CHF 6.50")
        assertNotNull(eggs)
        assertEquals("Eggs", eggs!!.name)
        assertEquals(12.0, eggs.quantity, 0.001)
        assertEquals(6.5, eggs.unitPrice!!, 0.001)

        val kwdBefore = ShoppingTextParser.parseSingleLine("2 L Milk KWD 1.250")
        assertNotNull(kwdBefore)
        assertEquals("Milk", kwdBefore!!.name)
        assertEquals(2.0, kwdBefore.quantity, 0.001)
        assertEquals("L", kwdBefore.unit)
        assertEquals(1.25, kwdBefore.unitPrice!!, 0.001)

        val kdAfter = ShoppingTextParser.parseSingleLine("Rice 2.500 KD")
        assertNotNull(kdAfter)
        assertEquals("Rice", kdAfter!!.name)
        assertEquals(1.0, kdAfter.quantity, 0.001)
        assertEquals(2.5, kdAfter.unitPrice!!, 0.001)

        val tomatoes = ShoppingTextParser.parseSingleLine("Tomatoes 2")
        assertNotNull(tomatoes)
        assertEquals("Tomatoes", tomatoes!!.name)
        assertEquals(2.0, tomatoes.quantity, 0.001)
        assertNull(tomatoes.unitPrice)
    }

    @Test
    fun auditAnalyticsComputesSpendTotalsAndCategoryBreakdown() {
        val now = System.currentTimeMillis()
        val records = listOf(
            AuditRecordEntity(
                id = 1L,
                listId = 1L,
                listTitle = "Market",
                itemName = "Apples",
                quantity = 2.0,
                unit = "kg",
                category = "PRODUCE",
                unitPrice = 4.0,
                shoppedAt = now - 5_000L
            ),
            AuditRecordEntity(
                id = 2L,
                listId = 1L,
                listTitle = "Market",
                itemName = "Apples",
                quantity = 1.0,
                unit = "kg",
                category = "PRODUCE",
                unitPrice = 5.0,
                shoppedAt = now - 3_000L
            ),
            AuditRecordEntity(
                id = 3L,
                listId = 1L,
                listTitle = "Market",
                itemName = "Milk",
                quantity = 2.0,
                unit = "L",
                category = "DAIRY",
                unitPrice = 3.5,
                shoppedAt = now - 2_000L
            ),
            AuditRecordEntity(
                id = 4L,
                listId = 1L,
                listTitle = "Market",
                itemName = "Napkins",
                quantity = 1.0,
                unit = "pack",
                category = "HOUSEHOLD",
                unitPrice = null,
                shoppedAt = now - 1_000L
            )
        )

        val result = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING
        )

        assertEquals(20.0, result.totalSpend, 0.001)
        assertEquals(3, result.pricedItemCount)
        assertEquals(2, result.categorySpendBreakdown.size)
        assertEquals("PRODUCE", result.categorySpendBreakdown.first().category.code)
        assertEquals(13.0, result.categorySpendBreakdown.first().totalSpend, 0.001)
        assertEquals(0.65f, result.categorySpendBreakdown.first().share, 0.01f)

        val groupedApples = result.groupedItems.first { it.itemName == "Apples" }
        assertEquals(13.0, groupedApples.totalSpend, 0.001)
        assertEquals(2, groupedApples.pricedCount)
    }

    @Test
    fun backupRoundTripPreservesBudgetAndUnitPricesAndReadsLegacyJson() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = LocalBackupManager(context)

        val list = ShoppingListEntity(id = 1L, title = "Weekly Run", budget = 50.0)
        val items = listOf(
            ShoppingItemEntity(id = 1L, listId = 1L, name = "Apples", quantity = 2.0, unit = "kg", category = "PRODUCE", unitPrice = 4.5),
            ShoppingItemEntity(id = 2L, listId = 1L, name = "Bread", quantity = 1.0, unit = "pcs", category = "BAKERY", unitPrice = null)
        )
        val audit = listOf(
            AuditRecordEntity(id = 1L, listId = 1L, listTitle = "Weekly Run", itemName = "Apples", quantity = 2.0, unit = "kg", category = "PRODUCE", unitPrice = 4.5, shoppedAt = 1700000000000L)
        )

        val json = manager.serializeToJson(
            lists = listOf(ShoppingListWithItems(list = list, items = items)),
            auditRecords = audit
        )
        val bundle = manager.deserializeBundleFromJson(json)
        assertEquals(50.0, bundle.lists.first().first.budget!!, 0.001)
        assertEquals(4.5, bundle.lists.first().second.first { it.name == "Apples" }.unitPrice!!, 0.001)
        assertNull(bundle.lists.first().second.first { it.name == "Bread" }.unitPrice)
        assertEquals(4.5, bundle.auditRecords!!.first().unitPrice!!, 0.001)

        // Legacy JSON without budget/unitPrice fields remains compatible
        val legacyJson = """
            {
              "version": 6,
              "exportedAt": 1700000000000,
              "lists": [
                {
                  "title": "Old List",
                  "createdAt": 1700000000000,
                  "updatedAt": 1700000000000,
                  "items": [
                    {
                      "name": "Milk",
                      "quantity": 1.0,
                      "unit": "L",
                      "category": "DAIRY",
                      "isChecked": false,
                      "sortOrder": 0,
                      "createdAt": 1700000000000
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val legacyBundle = manager.deserializeBundleFromJson(legacyJson)
        assertNull(legacyBundle.lists.first().first.budget)
        assertNull(legacyBundle.lists.first().second.first().unitPrice)
    }

    @Test
    fun listDetailShowsMinimalPriceHintsVoiceQuickAddAndOverBudgetTab() {
        val pricedItem = ShoppingItemEntity(
            id = 10L,
            listId = 1L,
            name = "Steak",
            quantity = 2.0,
            unit = "pcs",
            category = "MEAT",
            unitPrice = 18.0
        )
        val unpricedItem = ShoppingItemEntity(
            id = 11L,
            listId = 1L,
            name = "Napkins",
            quantity = 1.0,
            unit = "pack",
            category = "HOUSEHOLD",
            unitPrice = null
        )
        val uiState = ListDetailUiState(
            isLoading = false,
            listTitle = "Dinner Prep",
            allUncheckedCount = 2,
            allCheckedCount = 0,
            uncheckedItems = listOf(pricedItem, unpricedItem),
            checkedItems = emptyList(),
            settings = AppSettings(themeMode = ThemeMode.LIGHT, currencySymbol = "$"),
            budget = 25.0,
            totalEstimatedCost = 36.0,
            checkedCost = 0.0,
            pricedItemCount = 1,
            unpricedItemCount = 1
        )

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                ListDetailScreen(
                    uiState = uiState,
                    onBack = {},
                    onToggleItem = {},
                    onAddQuickItem = { _, _, _, _, _ -> },
                    onAppendVerticalText = {},
                    onUpdateItemDetails = { _, _, _, _, _, _ -> },
                    onStepItemQuantity = { _, _ -> },
                    onReorderUncheckedItems = {},
                    onAddCustomCategory = { _, _, _ -> },
                    onDeleteItem = {},
                    onRestoreItem = {},
                    onRenameList = {},
                    onUncheckAll = {},
                    onDeleteAllChecked = {},
                    onSelectCategoryFilter = {},
                    onToggleGroupByCategory = {},
                    onBuildCopyText = { "" },
                    onOpenSettings = {}
                )
            }
        }

        composeTestRule.waitForIdle()

        // Minimal checklist rows: price hint appears ONLY when unitPrice is set
        composeTestRule.onNodeWithTag("item_price_hint_10", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithTag("item_price_hint_11", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isEmpty()
        )

        // Quick-add exposes voice button
        composeTestRule.onNodeWithTag("fab_show_quick_add").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_add_voice_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_add_close_button").performClick()
        composeTestRule.waitForIdle()

        // Switch to dedicated Budget tab and verify over-budget state
        composeTestRule.onNodeWithTag("detail_tab_budget").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budget_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_estimated_value").assertIsDisplayed()
        composeTestRule.onNodeWithTag("budget_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Over budget by $11.00").assertIsDisplayed()
    }
}
