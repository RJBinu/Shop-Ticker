package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LocalBackupManager
import com.example.data.NoteEntity
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.ui.components.TrashBinSheet
import com.example.ui.screens.NotesTabContent
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.first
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
class TrashAndNoteToListTest {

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
    fun `deleting a list moves it to trash, restoring brings it back, and emptying deletes permanently`() = runBlocking {
        val listId = repository.createListFromNote(
            title = "Weekend Market",
            body = "2 kg Tomatoes\n1 L Milk"
        )
        assertNotNull(listId)
        val id = listId!!

        assertEquals(1, repository.allLists.first().size)
        assertTrue(repository.trashedLists.first().isEmpty())

        // Soft delete moves to Trash
        repository.deleteList(id)
        assertTrue(repository.allLists.first().isEmpty())
        val trashedAfterDelete = repository.trashedLists.first()
        assertEquals(1, trashedAfterDelete.size)
        assertEquals("Weekend Market", trashedAfterDelete.first().list.title)
        assertEquals(2, trashedAfterDelete.first().items.size)

        // Restore brings it back intact
        repository.restoreListFromTrash(id)
        assertEquals(1, repository.allLists.first().size)
        assertTrue(repository.trashedLists.first().isEmpty())

        // Move back to trash and empty permanently
        repository.deleteList(id)
        assertEquals(1, repository.trashedLists.first().size)
        repository.emptyTrash()
        assertTrue(repository.trashedLists.first().isEmpty())
        assertTrue(repository.allLists.first().isEmpty())
    }

    @Test
    fun `trash bin sheet restores list and confirms empty trash`() {
        val sample = ShoppingListWithItems(
            list = ShoppingListEntity(
                id = 7L,
                title = "Friday Groceries",
                deletedAt = System.currentTimeMillis()
            ),
            items = listOf(
                ShoppingItemEntity(
                    id = 1L,
                    listId = 7L,
                    name = "Apples",
                    quantity = 4.0,
                    unit = "pcs",
                    category = "PRODUCE"
                )
            )
        )
        var restoredId: Long? = null
        var emptied = false

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                TrashBinSheet(
                    trashedLists = listOf(sample),
                    onRestoreList = { restoredId = it.list.id },
                    onPermanentlyDeleteList = {},
                    onEmptyTrash = { emptied = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Trash Bin").assertIsDisplayed()
        composeTestRule.onNodeWithText("Friday Groceries").assertIsDisplayed()

        composeTestRule.onNodeWithTag("restore_trash_list_7").performClick()
        assertEquals(7L, restoredId)

        composeTestRule.onNodeWithTag("empty_trash_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Empty Trash?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_empty_trash_button").performClick()
        assertTrue(emptied)
    }

    @Test
    fun `notes tab displays create list action for notes with body`() {
        val noteWithBody = NoteEntity(
            id = 11L,
            header = "Dinner Plan",
            body = "2 pcs Salmon\n1 bunch Asparagus"
        )
        val emptyNote = NoteEntity(
            id = 12L,
            header = "Empty Idea",
            body = ""
        )
        var convertedId: Long? = null

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                NotesTabContent(
                    notes = listOf(noteWithBody, emptyNote),
                    totalCount = 2,
                    searchQuery = "",
                    settings = AppSettings(themeMode = ThemeMode.LIQUID_GLASS),
                    isDark = false,
                    onSearchQueryChange = {},
                    onOpenNote = {},
                    onCreateListFromNote = { convertedId = it.id },
                    onDeleteNote = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("note_to_list_11").assertIsDisplayed().performClick()
        assertEquals(11L, convertedId)
        composeTestRule.onNodeWithTag("note_to_list_12").assertDoesNotExist()
    }
}
