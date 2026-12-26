package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.AuditRecordEntity
import com.example.data.LocalBackupManager
import com.example.data.SettingsRepository
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.ui.AuditViewModel
import com.example.ui.screens.AuditScreen
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditSearchStabilityTest {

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
    fun `typing butter character by character keeps order, position, and collapses filter panel`() {
        val now = System.currentTimeMillis()
        runBlocking {
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 1L,
                    listTitle = "Weekly Shop",
                    itemName = "Butter",
                    quantity = 2.0,
                    unit = "pack",
                    category = "DAIRY",
                    shoppedAt = now
                )
            )
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 1L,
                    listTitle = "Weekly Shop",
                    itemName = "Milk",
                    quantity = 1.0,
                    unit = "L",
                    category = "DAIRY",
                    shoppedAt = now
                )
            )
        }

        val settings = AppSettings(themeMode = ThemeMode.LIQUID_GLASS)
        val viewModel = AuditViewModel(repository, flowOf(settings))

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                    onClearAuditHistory = viewModel::clearAuditHistory
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.totalAllTimeCount == 2
        }
        composeTestRule.waitForIdle()

        val initialTop = composeTestRule.onNodeWithTag("audit_search_input")
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        composeTestRule.onNodeWithTag("audit_search_input").performClick()
        "butter".forEach { ch ->
            composeTestRule.onNodeWithTag("audit_search_input").performTextInput(ch.toString())
            composeTestRule.waitForIdle()
            val currentTop = composeTestRule.onNodeWithTag("audit_search_input")
                .fetchSemanticsNode()
                .boundsInRoot
                .top
            assertEquals("Search field shifted vertically while typing '$ch'", initialTop, currentTop, 1.0f)
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.controls.searchQuery == "butter" &&
                viewModel.uiState.value.analytics.filteredEntries.size == 1
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audit_search_input").assertTextContains("butter")
        assertFalse(viewModel.uiState.value.controls.hasActiveDropdownFilters)
        assertTrue(viewModel.uiState.value.controls.hasActiveFilters)
        composeTestRule.onNodeWithText("Filter by inputs").assertDoesNotExist()
        composeTestRule.onNodeWithText("Butter").assertIsDisplayed()
        composeTestRule.onNodeWithText("Milk").assertDoesNotExist()

        composeTestRule.onNodeWithTag("audit_clear_search_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.controls.searchQuery.isEmpty() &&
                viewModel.uiState.value.analytics.filteredEntries.size == 2
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_search_input").assertTextContains("")
    }

    @Test
    fun `tapping searched audit entry opens corresponding list and missing list shows notice`() {
        val now = System.currentTimeMillis()
        var weeklyListId = 0L
        var butterAuditId = 0L
        var milkAuditId = 0L
        runBlocking {
            weeklyListId = db.shoppingDao().insertList(
                com.example.data.ShoppingListEntity(
                    title = "Weekly Shop",
                    createdAt = now,
                    updatedAt = now
                )
            )
            butterAuditId = db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = weeklyListId,
                    listTitle = "Weekly Shop",
                    itemName = "Butter",
                    quantity = 2.0,
                    unit = "pack",
                    category = "DAIRY",
                    shoppedAt = now
                )
            )
            milkAuditId = db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 999L,
                    listTitle = "Deleted List",
                    itemName = "Milk",
                    quantity = 1.0,
                    unit = "L",
                    category = "DAIRY",
                    shoppedAt = now
                )
            )
        }

        val viewModel = AuditViewModel(repository, flowOf(AppSettings()))
        var openedListId: Long? = null

        composeTestRule.setContent {
            DayCartTheme(dynamicColor = false) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val targetLists by viewModel.targetLists.collectAsStateWithLifecycle()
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
                    targetLists = targetLists,
                    onOpenList = { openedListId = it }
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.totalAllTimeCount == 2 &&
                viewModel.targetLists.value.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        fun waitForState(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!condition() && System.currentTimeMillis() < deadline) {
                Thread.sleep(25)
                composeTestRule.waitForIdle()
            }
            assertTrue("Timed out waiting for expected audit UI state", condition())
        }

        composeTestRule.onNodeWithTag("audit_search_input").performClick()
        composeTestRule.onNodeWithTag("audit_search_input").performTextInput("butter")
        waitForState {
            viewModel.uiState.value.controls.searchQuery == "butter" &&
                viewModel.uiState.value.analytics.filteredEntries.size == 1
        }

        composeTestRule.onNodeWithTag("audit_entry_$butterAuditId").performClick()
        composeTestRule.waitForIdle()
        assertEquals(weeklyListId, openedListId)

        openedListId = null
        composeTestRule.onNodeWithTag("audit_clear_search_button").performClick()
        waitForState {
            viewModel.uiState.value.controls.searchQuery.isEmpty() &&
                viewModel.uiState.value.analytics.filteredEntries.size == 2
        }
        composeTestRule.onNodeWithTag("audit_search_input").performClick()
        composeTestRule.onNodeWithTag("audit_search_input").performTextInput("milk")
        waitForState {
            viewModel.uiState.value.controls.searchQuery == "milk" &&
                viewModel.uiState.value.analytics.filteredEntries.size == 1
        }

        composeTestRule.onNodeWithTag("audit_entry_$milkAuditId").performClick()
        composeTestRule.waitForIdle()
        assertEquals(null, openedListId)
        composeTestRule.onNodeWithText("\"Deleted List\" is no longer available").assertIsDisplayed()
    }
}
