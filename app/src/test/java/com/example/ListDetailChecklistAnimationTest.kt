package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.AppSettings
import com.example.data.ShoppingItemEntity
import com.example.data.ThemeMode
import com.example.ui.ListDetailUiState
import com.example.ui.screens.ListDetailScreen
import com.example.ui.theme.DayCartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ListDetailChecklistAnimationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `checking and unchecking item animates before committing toggle and moves across sections`() {
        val now = System.currentTimeMillis()
        val milk = ShoppingItemEntity(
            id = 1L,
            listId = 1L,
            name = "Milk",
            quantity = 1.0,
            unit = "L",
            category = "DAIRY",
            isChecked = false,
            sortOrder = 0,
            createdAt = now
        )
        var toggledCalls = 0
        var state by mutableStateOf(
            ListDetailUiState(
                isLoading = false,
                listTitle = "Groceries",
                createdAt = now,
                allUncheckedCount = 1,
                allCheckedCount = 0,
                uncheckedItems = listOf(milk),
                checkedItems = emptyList(),
                settings = AppSettings(themeMode = ThemeMode.LIGHT, showTickedSection = true)
            )
        )

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                ListDetailScreen(
                    uiState = state,
                    onBack = {},
                    onToggleItem = { item ->
                        toggledCalls++
                        val updated = item.copy(isChecked = !item.isChecked)
                        state = if (updated.isChecked) {
                            state.copy(
                                allUncheckedCount = 0,
                                allCheckedCount = 1,
                                uncheckedItems = emptyList(),
                                checkedItems = listOf(updated)
                            )
                        } else {
                            state.copy(
                                allUncheckedCount = 1,
                                allCheckedCount = 0,
                                uncheckedItems = listOf(updated),
                                checkedItems = emptyList()
                            )
                        }
                    },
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

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("tick_item_1").performClick()
        composeTestRule.mainClock.advanceTimeBy(60L)
        assertEquals("Toggle should wait for exit animation", 0, toggledCalls)

        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertEquals(1, toggledCalls)
        composeTestRule.onNodeWithText("Ticked (1)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_ticked_item_1").assertIsDisplayed()

        // Untick back into active list
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("tick_item_1").performClick()
        composeTestRule.mainClock.advanceTimeBy(60L)
        assertEquals("Untick should wait for exit animation", 1, toggledCalls)

        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertEquals(2, toggledCalls)
        composeTestRule.onNodeWithText("Milk").assertIsDisplayed()
        assertTrue(state.uncheckedItems.size == 1 && state.checkedItems.isEmpty())
    }

    @Test
    fun `deleting ticked item animates out and undo restores item`() {
        val now = System.currentTimeMillis()
        val bread = ShoppingItemEntity(
            id = 2L,
            listId = 1L,
            name = "Bread",
            quantity = 1.0,
            unit = "loaf",
            category = "BAKERY",
            isChecked = true,
            sortOrder = 0,
            createdAt = now
        )
        var deletedCalls = 0
        var restoredCalls = 0
        var state by mutableStateOf(
            ListDetailUiState(
                isLoading = false,
                listTitle = "Groceries",
                createdAt = now,
                allUncheckedCount = 0,
                allCheckedCount = 1,
                uncheckedItems = emptyList(),
                checkedItems = listOf(bread),
                settings = AppSettings(themeMode = ThemeMode.LIGHT, showTickedSection = true)
            )
        )

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                ListDetailScreen(
                    uiState = state,
                    onBack = {},
                    onToggleItem = {},
                    onAddQuickItem = { _, _, _, _, _ -> },
                    onAppendVerticalText = {},
                    onUpdateItemDetails = { _, _, _, _, _, _ -> },
                    onStepItemQuantity = { _, _ -> },
                    onReorderUncheckedItems = {},
                    onAddCustomCategory = { _, _, _ -> },
                    onDeleteItem = {
                        deletedCalls++
                        state = state.copy(
                            allCheckedCount = 0,
                            checkedItems = emptyList()
                        )
                    },
                    onRestoreItem = { item ->
                        restoredCalls++
                        state = state.copy(
                            allCheckedCount = 1,
                            checkedItems = listOf(item)
                        )
                    },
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

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("delete_ticked_item_2").performClick()
        composeTestRule.mainClock.advanceTimeBy(60L)
        assertEquals("Delete should wait for exit animation", 0, deletedCalls)

        composeTestRule.mainClock.advanceTimeBy(450L)
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        assertEquals(1, deletedCalls)
        composeTestRule.onNodeWithText("Undo").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, restoredCalls)
        composeTestRule.onNodeWithText("Bread").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_ticked_item_2").assertIsDisplayed()
    }
}
