package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.domain.AuditViewMode
import com.example.ui.AuditViewModel
import com.example.ui.ListDetailUiState
import com.example.ui.screens.AuditScreen
import com.example.ui.screens.ListDetailScreen
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BulkActionsAndAuditReAddTest {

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
    fun `bulkDeleteItems removes only selected items`() = runBlocking {
        val now = System.currentTimeMillis()
        val listId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Weekly", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", sortOrder = 0, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Bread", quantity = 1.0, unit = "loaf", category = "BAKERY", sortOrder = 1, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Eggs", quantity = 12.0, unit = "pcs", category = "DAIRY", sortOrder = 2, createdAt = now)
            )
        )
        val items = db.shoppingDao().getItemsForList(listId).sortedBy { it.sortOrder }
        repository.bulkDeleteItems(listOf(items[0].id, items[2].id), listId)

        val remaining = db.shoppingDao().getItemsForList(listId)
        assertEquals(listOf("Bread"), remaining.map { it.name })
    }

    @Test
    fun `bulkRecategorizeItems updates items and syncs checked audit records`() = runBlocking {
        val now = System.currentTimeMillis()
        val listId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Groceries", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Apples", quantity = 1.0, unit = "kg", category = "OTHER", isChecked = true, checkedAt = now, sortOrder = 0, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Pears", quantity = 1.0, unit = "kg", category = "OTHER", isChecked = false, sortOrder = 1, createdAt = now)
            )
        )
        val items = db.shoppingDao().getItemsForList(listId).sortedBy { it.sortOrder }
        db.shoppingDao().insertAuditRecord(
            AuditRecordEntity(
                listId = listId,
                listTitle = "Groceries",
                sourceItemId = items[0].id,
                itemName = "Apples",
                quantity = 1.0,
                unit = "kg",
                category = "OTHER",
                shoppedAt = now
            )
        )

        repository.bulkRecategorizeItems(items.map { it.id }, listId, "PRODUCE")

        val updatedItems = db.shoppingDao().getItemsForList(listId)
        assertTrue(updatedItems.all { it.category == "PRODUCE" })
        val auditRecords = db.shoppingDao().getAllAuditRecordsOnce()
        assertEquals("PRODUCE", auditRecords.single().category)
    }

    @Test
    fun `bulkMoveItemsToList merges matching unchecked quantities and removes from source`() = runBlocking {
        val now = System.currentTimeMillis()
        val sourceId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Source", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Milk", quantity = 2.0, unit = "L", category = "DAIRY", sortOrder = 0, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Oats", quantity = 1.0, unit = "kg", category = "PANTRY", sortOrder = 1, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Tea", quantity = 1.0, unit = "box", category = "DRINKS", sortOrder = 2, createdAt = now)
            )
        )
        val targetId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Target", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", sortOrder = 0, createdAt = now)
            )
        )
        val sourceItems = db.shoppingDao().getItemsForList(sourceId).sortedBy { it.sortOrder }
        val movedCount = repository.bulkMoveItemsToList(
            sourceListId = sourceId,
            targetListId = targetId,
            itemIds = listOf(sourceItems[0].id, sourceItems[1].id)
        )

        assertEquals(2, movedCount)
        assertEquals(listOf("Tea"), db.shoppingDao().getItemsForList(sourceId).map { it.name })
        val targetItems = db.shoppingDao().getItemsForList(targetId).associateBy { it.name }
        assertEquals(3.0, targetItems.getValue("Milk").quantity, 0.001)
        assertEquals(1.0, targetItems.getValue("Oats").quantity, 0.001)
    }

    @Test
    fun `bulkMoveItemsToNewList creates new list and removes moved items from source`() = runBlocking {
        val now = System.currentTimeMillis()
        val sourceId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Weekend", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Coffee", quantity = 1.0, unit = "pack", category = "DRINKS", sortOrder = 0, createdAt = now),
                ShoppingItemEntity(listId = 0L, name = "Sugar", quantity = 1.0, unit = "kg", category = "PANTRY", sortOrder = 1, createdAt = now)
            )
        )
        val sourceItems = db.shoppingDao().getItemsForList(sourceId).sortedBy { it.sortOrder }

        val newListId = repository.bulkMoveItemsToNewList(
            sourceListId = sourceId,
            itemIds = listOf(sourceItems[0].id)
        )

        assertNotNull(newListId)
        assertEquals(listOf("Sugar"), db.shoppingDao().getItemsForList(sourceId).map { it.name })
        val newList = db.shoppingDao().getListWithItemsOnce(newListId!!)
        assertNotNull(newList)
        assertEquals("Weekend (Moved)", newList!!.list.title)
        assertEquals(listOf("Coffee"), newList.items.map { it.name })
    }

    @Test
    fun `addAuditItemToList increments existing unchecked item or creates new list`() = runBlocking {
        val now = System.currentTimeMillis()
        val targetId = db.shoppingDao().insertListWithItems(
            ShoppingListEntity(title = "Active", createdAt = now, updatedAt = now),
            listOf(
                ShoppingItemEntity(listId = 0L, name = "Butter", quantity = 1.0, unit = "pack", category = "DAIRY", sortOrder = 0, createdAt = now)
            )
        )

        // Increment matching unchecked item
        repository.addAuditItemToList(
            targetListId = targetId,
            name = "Butter",
            quantity = 2.0,
            unit = "pack",
            category = "DAIRY"
        )
        val afterIncrement = db.shoppingDao().getItemsForList(targetId)
        assertEquals(1, afterIncrement.size)
        assertEquals(3.0, afterIncrement.single().quantity, 0.001)

        // Create a brand new list
        val createdListId = repository.addAuditItemToList(
            targetListId = null,
            name = "Honey",
            quantity = 1.0,
            unit = "jar",
            category = "PANTRY"
        )
        val createdList = db.shoppingDao().getListWithItemsOnce(createdListId)
        assertNotNull(createdList)
        assertEquals(listOf("Honey"), createdList!!.items.map { it.name })
    }

    @Test
    fun `ListDetailScreen bulk selection mode toggles items and opens category and move dialogs`() {
        val now = System.currentTimeMillis()
        val item1 = ShoppingItemEntity(id = 10L, listId = 1L, name = "Milk", quantity = 1.0, unit = "L", category = "DAIRY", sortOrder = 0, createdAt = now)
        val item2 = ShoppingItemEntity(id = 11L, listId = 1L, name = "Bread", quantity = 1.0, unit = "loaf", category = "BAKERY", sortOrder = 1, createdAt = now)
        val uiState = ListDetailUiState(
            isLoading = false,
            listTitle = "Weekly Shop",
            createdAt = now,
            allUncheckedCount = 2,
            allCheckedCount = 0,
            uncheckedItems = listOf(item1, item2),
            checkedItems = emptyList(),
            settings = AppSettings(themeMode = ThemeMode.SYSTEM)
        )
        var capturedCategory: Pair<Set<Long>, String>? = null

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
                var currentState by remember { mutableStateOf(uiState) }
                ListDetailScreen(
                    uiState = currentState,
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
                    onBulkRecategorizeItems = { ids, code -> capturedCategory = ids to code },
                    onBuildCopyText = { "" },
                    onOpenSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("detail_more_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_select_items").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bulk_action_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bulk_action_category").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("selection_count_title").assertIsDisplayed()

        composeTestRule.onNodeWithTag("select_item_10").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bulk_action_category").assertIsEnabled()

        composeTestRule.onNodeWithTag("bulk_action_category").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bulk_category_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bulk_category_PRODUCE").performClick()
        composeTestRule.waitForIdle()

        assertEquals(setOf(10L) to "PRODUCE", capturedCategory)
    }

    @Test
    fun `AuditScreen grouped row one-tap add opens TargetListPickerDialog and adds item`() {
        val now = System.currentTimeMillis()
        var targetListId = 0L
        runBlocking {
            targetListId = db.shoppingDao().insertListWithItems(
                ShoppingListEntity(title = "Weekend Run", createdAt = now, updatedAt = now),
                emptyList()
            )
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 99L,
                    listTitle = "Past Shop",
                    itemName = "Butter",
                    quantity = 2.0,
                    unit = "pack",
                    category = "DAIRY",
                    shoppedAt = now
                )
            )
        }

        val viewModel = AuditViewModel(
            repository = repository,
            settingsFlow = flowOf(AppSettings(themeMode = ThemeMode.SYSTEM))
        )
        viewModel.setViewMode(AuditViewMode.SUMMARY)
        viewModel.setSearchQuery("Butter")

        var capturedArgs: Pair<Long?, String>? = null
        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.SYSTEM, dynamicColor = false) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val targets by viewModel.targetLists.collectAsStateWithLifecycle()
                AuditScreen(
                    uiState = state,
                    onBack = {},
                    onSelectPeriod = viewModel::setPeriod,
                    onStepPeriod = viewModel::stepPeriod,
                    onSelectViewMode = viewModel::setViewMode,
                    onSelectSortField = viewModel::selectSortField,
                    onToggleSortDirection = viewModel::toggleSortDirection,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onSelectCategoryFilter = viewModel::setCategoryFilter,
                    onSelectUnitFilter = viewModel::setUnitFilter,
                    onSelectListFilter = viewModel::setListTitleFilter,
                    onClearAllFilters = viewModel::clearAllFilters,
                    onDeleteAuditRecord = viewModel::deleteAuditRecord,
                    onClearAuditHistory = viewModel::clearAuditHistory,
                    targetLists = targets,
                    onAddAuditItemToList = { id, name, qty, unit, cat ->
                        capturedArgs = id to name
                        viewModel.addAuditItemToList(id, name, qty, unit, cat)
                    }
                )
            }
        }

        fun waitForState(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!condition() && System.currentTimeMillis() < deadline) {
                Thread.sleep(25)
                composeTestRule.waitForIdle()
            }
            assertTrue("Timed out waiting for expected audit state", condition())
        }

        waitForState {
            viewModel.uiState.value.analytics.groupedItems.isNotEmpty() &&
                viewModel.targetLists.value.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        val groupKey = viewModel.uiState.value.analytics.groupedItems.first().key
        composeTestRule.onNodeWithTag("audit_add_grouped_$groupKey").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Add \"Butter\" to list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("target_list_option_$targetListId").performClick()
        composeTestRule.waitForIdle()

        assertEquals(targetListId to "Butter", capturedArgs)
        waitForState {
            runBlocking { db.shoppingDao().getItemsForList(targetListId).isNotEmpty() }
        }
        val added = runBlocking { db.shoppingDao().getItemsForList(targetListId) }
        assertEquals(listOf("Butter"), added.map { it.name })
    }
}
