package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AuditChartsUiTest {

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
    fun interactiveChartsRenderAndFilterByCategoryAndInspectBucket() {
        val now = System.currentTimeMillis()
        runBlocking {
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 1L,
                    listTitle = "Weekly Market",
                    itemName = "Apples",
                    quantity = 2.0,
                    unit = "kg",
                    category = "PRODUCE",
                    shoppedAt = now - 10_000L
                )
            )
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 1L,
                    listTitle = "Weekly Market",
                    itemName = "Apples",
                    quantity = 1.0,
                    unit = "kg",
                    category = "PRODUCE",
                    shoppedAt = now - 5_000L
                )
            )
            db.shoppingDao().insertAuditRecord(
                AuditRecordEntity(
                    listId = 1L,
                    listTitle = "Weekly Market",
                    itemName = "Milk",
                    quantity = 2.0,
                    unit = "L",
                    category = "DAIRY",
                    shoppedAt = now - 2_000L
                )
            )
        }

        val viewModel = AuditViewModel(
            repository = repository,
            settingsFlow = flowOf(AppSettings(themeMode = ThemeMode.LIGHT))
        )

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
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
                    targetLists = targets
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.analytics.totalEntries == 3
        }
        composeTestRule.waitForIdle()

        // Summary card, top staple banner, interactive timeline, and aisle breakdown card are shown
        composeTestRule.onNodeWithTag("audit_overview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audit_top_staple_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Apples").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audit_timeline_canvas").performScrollTo().assertIsDisplayed()

        // Tap timeline bar center to show bucket callout pill, then close it
        composeTestRule.onNodeWithTag("audit_timeline_canvas").performTouchInput {
            click(Offset(width * 0.5f, height * 0.5f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_timeline_callout").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("audit_timeline_callout_close").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_timeline_callout").assertDoesNotExist()

        // Scroll to aisle breakdown card, confirm donut is absent, and tap Produce row to filter
        composeTestRule.onNodeWithTag("audit_lazy_column").performScrollToKey("category_breakdown")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_category_donut").assertDoesNotExist()
        composeTestRule.onNodeWithTag("audit_category_row_PRODUCE")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        run {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline &&
                (viewModel.uiState.value.controls.categoryCodeFilter != "PRODUCE" ||
                    viewModel.uiState.value.analytics.totalEntries != 2)
            ) {
                Thread.sleep(25)
                composeTestRule.waitForIdle()
            }
        }
        assertEquals(
            "Expected PRODUCE filter after row tap (total=${viewModel.uiState.value.analytics.totalEntries})",
            "PRODUCE",
            viewModel.uiState.value.controls.categoryCodeFilter
        )
        assertEquals(2, viewModel.uiState.value.analytics.totalEntries)

        // Inline active filter chip strip stays visible and clears filter on tap
        composeTestRule.onNodeWithTag("audit_lazy_column").performScrollToKey("controls_panel")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audit_active_filter_category")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        run {
            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline &&
                (viewModel.uiState.value.controls.categoryCodeFilter != null ||
                    viewModel.uiState.value.analytics.totalEntries != 3)
            ) {
                Thread.sleep(25)
                composeTestRule.waitForIdle()
            }
        }
        assertNull(viewModel.uiState.value.controls.categoryCodeFilter)
        assertEquals(3, viewModel.uiState.value.analytics.totalEntries)
    }
}
