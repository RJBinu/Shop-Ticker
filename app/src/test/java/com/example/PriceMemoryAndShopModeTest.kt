package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.AuditRecordEntity
import com.example.data.LocalBackupManager
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.domain.AuditAnalytics
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.ItemSuggestionEngine
import com.example.domain.SortDirection
import com.example.ui.AuditUiState
import com.example.ui.ListDetailUiState
import com.example.ui.screens.AuditScreen
import com.example.ui.screens.ListDetailScreen
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class PriceMemoryAndShopModeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private lateinit var repository: ShoppingRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ShoppingRepository(
            dao = db.shoppingDao(),
            backupManager = LocalBackupManager.getInstance(context),
            settingsRepository = SettingsRepository(context)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun suggestionEngineTracksLatestNonNullPrice() {
        val suggestions = ItemSuggestionEngine.buildSuggestions(
            listItems = listOf(
                ShoppingItemEntity(id = 1L, listId = 1L, name = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", unitPrice = 1.250, createdAt = 1000L),
                ShoppingItemEntity(id = 2L, listId = 1L, name = "Bread", quantity = 1.0, unit = "pcs", category = "BAKERY", unitPrice = null, createdAt = 2000L)
            ),
            auditRecords = listOf(
                AuditRecordEntity(id = 1L, listId = 1L, listTitle = "Old", itemName = "milk", quantity = 1.0, unit = "L", category = "DAIRY", unitPrice = 1.100, shoppedAt = 500L),
                AuditRecordEntity(id = 2L, listId = 1L, listTitle = "New", itemName = "Milk", quantity = 2.0, unit = "L", category = "DAIRY", unitPrice = 1.400, shoppedAt = 3000L)
            )
        )
        assertEquals(1.4, ItemSuggestionEngine.findLastPrice(suggestions, "MILK")!!, 0.001)
        assertNull(ItemSuggestionEngine.findLastPrice(suggestions, "Bread"))
    }

    @Test
    fun repositoryAutoFillsRememberedUnitPriceAndRespectsExplicitOverride() = runBlocking {
        val listId = db.shoppingDao().insertList(ShoppingListEntity(title = "Weekly"))
        db.shoppingDao().insertAuditRecord(
            AuditRecordEntity(
                listId = listId,
                listTitle = "Weekly",
                itemName = "Apples",
                quantity = 2.0,
                unit = "kg",
                category = "PRODUCE",
                unitPrice = 3.5,
                shoppedAt = 5_000L
            )
        )

        repository.addSingleItem(listId = listId, rawNameInput = "2 kg Apples")
        repository.addSingleItem(listId = listId, rawNameInput = "1 kg Apples $4.20")
        repository.addAuditItemToList(
            targetListId = listId,
            name = "Bananas",
            quantity = 1.0,
            unit = "kg",
            category = "PRODUCE"
        )

        val items = db.shoppingDao().getItemsForList(listId)
        val rememberedApples = items.first { it.quantity == 2.0 && it.name == "Apples" }
        val explicitApples = items.first { it.quantity == 1.0 && it.name == "Apples" }
        val bananas = items.first { it.name == "Bananas" }

        assertEquals(3.5, rememberedApples.unitPrice!!, 0.001)
        assertEquals(4.2, explicitApples.unitPrice!!, 0.001)
        assertNull(bananas.unitPrice)
    }

    @Test
    fun auditAnalyticsComputesPriceDeltasAndPriceChangesSortedByMagnitude() {
        val now = System.currentTimeMillis()
        val records = listOf(
            AuditRecordEntity(id = 1L, listId = 1L, listTitle = "T1", itemName = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", unitPrice = 2.0, shoppedAt = now - 10_000L),
            AuditRecordEntity(id = 2L, listId = 1L, listTitle = "T2", itemName = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", unitPrice = 2.5, shoppedAt = now - 5_000L),
            AuditRecordEntity(id = 3L, listId = 1L, listTitle = "T1", itemName = "Coffee", quantity = 1.0, unit = "pack", category = "PANTRY", unitPrice = 10.0, shoppedAt = now - 9_000L),
            AuditRecordEntity(id = 4L, listId = 1L, listTitle = "T2", itemName = "Coffee", quantity = 1.0, unit = "pack", category = "PANTRY", unitPrice = 9.0, shoppedAt = now - 4_000L)
        )

        val result = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING
        )

        assertEquals(2, result.priceChanges.size)
        // Milk changed +25%, Coffee changed -10%
        assertEquals("Milk", result.priceChanges.first().itemName)
        assertEquals(25, result.priceChanges.first().deltaPercent)
        assertEquals("Coffee", result.priceChanges.last().itemName)
        assertEquals(-10, result.priceChanges.last().deltaPercent)

        val groupedMilk = result.groupedItems.first { it.itemName == "Milk" }
        assertEquals(2.5, groupedMilk.lastUnitPrice!!, 0.001)
        assertEquals(2.25, groupedMilk.avgUnitPrice!!, 0.001)
        assertEquals(0.5, groupedMilk.priceDelta!!, 0.001)
    }

    @Test
    fun shopModeToggleDisplaysCartBarAndExitsCleanly() {
        val checkedItem = ShoppingItemEntity(id = 1L, listId = 1L, name = "Milk", quantity = 2.0, unit = "L", category = "DAIRY", unitPrice = 1.5, isChecked = true)
        val uncheckedItem = ShoppingItemEntity(id = 2L, listId = 1L, name = "Bread", quantity = 1.0, unit = "pcs", category = "BAKERY", unitPrice = 2.0, isChecked = false)
        val uiState = ListDetailUiState(
            isLoading = false,
            listTitle = "Evening Run",
            allUncheckedCount = 1,
            allCheckedCount = 1,
            uncheckedItems = listOf(uncheckedItem),
            checkedItems = listOf(checkedItem),
            settings = AppSettings(themeMode = ThemeMode.LIGHT, currencySymbol = "$"),
            budget = 10.0,
            totalEstimatedCost = 5.0,
            checkedCost = 3.0,
            pricedItemCount = 2,
            unpricedItemCount = 0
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
        composeTestRule.onNodeWithTag("shop_mode_bar").assertDoesNotExist()

        composeTestRule.onNodeWithTag("keep_awake_toggle_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shop_mode_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Shop Mode · 1/2 in cart").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cart $3.00 · $5.00 left").assertIsDisplayed()

        composeTestRule.onNodeWithTag("shop_mode_exit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("shop_mode_bar").assertDoesNotExist()
    }

    @Test
    fun auditScreenDisplaysPriceChangesCardForRepeatPricedItems() {
        val now = System.currentTimeMillis()
        val records = listOf(
            AuditRecordEntity(id = 1L, listId = 1L, listTitle = "Run 1", itemName = "Apples", quantity = 1.0, unit = "kg", category = "PRODUCE", unitPrice = 4.0, shoppedAt = now - 8_000L),
            AuditRecordEntity(id = 2L, listId = 1L, listTitle = "Run 2", itemName = "Apples", quantity = 1.0, unit = "kg", category = "PRODUCE", unitPrice = 5.0, shoppedAt = now - 2_000L)
        )
        val analytics = AuditAnalytics.analyze(
            allRecords = records,
            period = AuditPeriod.ALL,
            periodOffset = 0,
            sortField = AuditSortField.SHOPPED_AT,
            sortDirection = SortDirection.DESCENDING
        )
        val uiState = AuditUiState(
            totalAllTimeCount = records.size,
            analytics = analytics,
            settings = AppSettings(themeMode = ThemeMode.LIGHT, currencySymbol = "$")
        )

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                AuditScreen(
                    uiState = uiState,
                    onBack = {},
                    onSelectPeriod = {},
                    onStepPeriod = {},
                    onSelectViewMode = {},
                    onSelectSortField = {},
                    onToggleSortDirection = {},
                    onSearchQueryChange = {},
                    onSelectCategoryFilter = {},
                    onSelectUnitFilter = {},
                    onSelectListFilter = {},
                    onClearAllFilters = {},
                    onDeleteAuditRecord = {},
                    onClearAuditHistory = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_lazy_column").performScrollToKey("price_changes")
        composeTestRule.onNodeWithTag("audit_price_changes_card").assertIsDisplayed()
        assertNotNull(analytics.priceChanges.firstOrNull())
        assertTrue(analytics.priceChanges.first().deltaPercent == 25)
    }
}
