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
import com.example.data.LocalBackupManager
import com.example.data.NoteEntity
import com.example.data.SettingsRepository
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.data.planListMerge
import com.example.ui.components.MergeListsDialog
import com.example.ui.components.TrashBinSheet
import com.example.ui.components.TrashTab
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ListReuseAndNoteTrashTest {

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
    fun `note soft delete moves to trash, restore brings back, and empty deletes permanently`() = runBlocking {
        val noteId = repository.saveNote(
            noteId = 0L,
            header = "Pantry Ideas",
            body = "2 kg Rice\n1 L Olive Oil",
            createdAt = System.currentTimeMillis()
        )
        assertEquals(1, repository.allNotes.first().size)
        assertTrue(repository.trashedNotes.first().isEmpty())

        repository.deleteNote(noteId)
        assertTrue(repository.allNotes.first().isEmpty())
        val trashed = repository.trashedNotes.first()
        assertEquals(1, trashed.size)
        assertEquals("Pantry Ideas", trashed.first().header)

        repository.restoreNoteFromTrash(noteId)
        assertEquals(1, repository.allNotes.first().size)
        assertTrue(repository.trashedNotes.first().isEmpty())

        repository.deleteNote(noteId)
        repository.emptyNotesTrash()
        assertTrue(repository.trashedNotes.first().isEmpty())
        assertTrue(repository.allNotes.first().isEmpty())
    }

    @Test
    fun `duplicateList creates uniquely named copy with all items unchecked`() = runBlocking {
        val sourceId = repository.createListFromNote(
            title = "Weekly Shop",
            body = "2 kg Tomatoes\n1 L Milk"
        )!!
        val firstItem = repository.observeList(sourceId).first()!!.items.first()
        repository.toggleItemChecked(firstItem)

        val copyId1 = repository.duplicateList(sourceId)
        assertNotNull(copyId1)
        val copy1 = repository.observeList(copyId1!!).first()!!
        assertEquals("Weekly Shop (Copy)", copy1.list.title)
        assertEquals(2, copy1.items.size)
        assertTrue(copy1.items.none { it.isChecked })

        val copyId2 = repository.duplicateList(sourceId)
        assertNotNull(copyId2)
        val copy2 = repository.observeList(copyId2!!).first()!!
        assertEquals("Weekly Shop (Copy) 2", copy2.list.title)
    }

    @Test
    fun `moveUncheckedItemsToNewList moves only remaining items and preserves checked in source`() = runBlocking {
        val sourceId = repository.createListFromNote(
            title = "Monday Market",
            body = "2 kg Potatoes\n1 L Milk\n6 pcs Eggs"
        )!!
        val initialItems = repository.observeList(sourceId).first()!!.items
        val checkedTarget = initialItems.first { it.name.equals("Milk", ignoreCase = true) }
        repository.toggleItemChecked(checkedTarget)

        val remainingListId = repository.moveUncheckedItemsToNewList(sourceId)
        assertNotNull(remainingListId)

        val updatedSource = repository.observeList(sourceId).first()!!
        assertEquals(1, updatedSource.items.size)
        assertEquals("Milk", updatedSource.items.first().name)
        assertTrue(updatedSource.items.first().isChecked)

        val remainingList = repository.observeList(remainingListId!!).first()!!
        assertEquals("Monday Market (Remaining)", remainingList.list.title)
        assertEquals(2, remainingList.items.size)
        assertTrue(remainingList.items.none { it.isChecked })
    }

    @Test
    fun `planListMerge sums matching unchecked items and appends checked or unique items`() {
        val target = listOf(
            ShoppingItemEntity(id = 1L, listId = 10L, name = "Tomatoes", unit = "kg", quantity = 1.5, note = "ripe", isChecked = false),
            ShoppingItemEntity(id = 2L, listId = 10L, name = "Milk", unit = "L", quantity = 1.0, isChecked = true)
        )
        val source = listOf(
            ShoppingItemEntity(id = 3L, listId = 20L, name = "tomatoes", unit = "KG", quantity = 2.0, note = "organic", isChecked = false),
            ShoppingItemEntity(id = 4L, listId = 20L, name = "Milk", unit = "L", quantity = 2.0, isChecked = false),
            ShoppingItemEntity(id = 5L, listId = 20L, name = "Bread", unit = "pcs", quantity = 1.0, isChecked = false)
        )

        val plan = planListMerge(
            targetItems = target,
            sourceItems = source,
            targetListId = 10L,
            startSortOrder = 2,
            nowMillis = 1234L
        )

        assertEquals(1, plan.itemsToUpdate.size)
        val mergedTomato = plan.itemsToUpdate.first()
        assertEquals(3.5, mergedTomato.quantity, 0.001)
        assertEquals("ripe; organic", mergedTomato.note)

        assertEquals(2, plan.itemsToInsert.size)
        assertEquals("Milk", plan.itemsToInsert[0].name)
        assertEquals("Bread", plan.itemsToInsert[1].name)
        assertEquals(3, plan.mergedItemCount)
    }

    @Test
    fun `mergeLists merges quantities into target and optionally moves source to trash`() = runBlocking {
        val targetId = repository.createListFromNote(title = "Main", body = "2 kg Apples")!!
        val sourceId = repository.createListFromNote(title = "Extra", body = "1 kg Apples\n1 pcs Bread")!!

        val mergedCount = repository.mergeLists(
            sourceListId = sourceId,
            targetListId = targetId,
            deleteSourceAfterMerge = true
        )
        assertEquals(2, mergedCount)

        val targetAfter = repository.observeList(targetId).first()!!
        assertEquals(2, targetAfter.items.size)
        val apples = targetAfter.items.first { it.name.equals("Apples", ignoreCase = true) }
        assertEquals(3.0, apples.quantity, 0.001)

        assertEquals(1, repository.allLists.first().size)
        assertEquals(1, repository.trashedLists.first().size)
        assertEquals("Extra", repository.trashedLists.first().first().list.title)
    }

    @Test
    fun `trash bin sheet switches to notes tab, restores note, and empties notes trash`() {
        val trashedNote = NoteEntity(
            id = 42L,
            header = "Deleted Recipe",
            body = "2 pcs Lemons",
            deletedAt = System.currentTimeMillis()
        )
        var restoredNoteId: Long? = null
        var emptiedNotes = false
        var emptiedLists = false

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                TrashBinSheet(
                    trashedLists = emptyList(),
                    trashedNotes = listOf(trashedNote),
                    initialTab = TrashTab.LISTS,
                    onRestoreList = {},
                    onPermanentlyDeleteList = {},
                    onEmptyTrash = { emptiedLists = true },
                    onRestoreNote = { restoredNoteId = it.id },
                    onPermanentlyDeleteNote = {},
                    onEmptyNotesTrash = { emptiedNotes = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("trash_tab_notes").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Deleted Recipe").assertIsDisplayed()

        composeTestRule.onNodeWithTag("restore_trash_note_42").performClick()
        assertEquals(42L, restoredNoteId)

        composeTestRule.onNodeWithTag("empty_trash_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Empty Notes Trash?").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_empty_trash_button").performClick()
        assertTrue(emptiedNotes)
        assertFalse(emptiedLists)
    }

    @Test
    fun `merge lists dialog selects target and toggles move source to trash`() {
        val candidate1 = ShoppingListWithItems(
            list = ShoppingListEntity(id = 1L, title = "Weekly List"),
            items = listOf(ShoppingItemEntity(id = 1L, listId = 1L, name = "Milk", quantity = 1.0, unit = "L", category = "DAIRY"))
        )
        val candidate2 = ShoppingListWithItems(
            list = ShoppingListEntity(id = 2L, title = "Party List"),
            items = listOf(ShoppingItemEntity(id = 2L, listId = 2L, name = "Chips", quantity = 2.0, unit = "pack", category = "SNACKS"))
        )
        var confirmedTargetId: Long? = null
        var confirmedMoveToTrash: Boolean? = null

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                MergeListsDialog(
                    sourceListTitle = "Quick Run",
                    sourceItemCount = 3,
                    targetCandidates = listOf(candidate1, candidate2),
                    onDismiss = {},
                    onConfirm = { target, moveToTrash ->
                        confirmedTargetId = target.list.id
                        confirmedMoveToTrash = moveToTrash
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("merge_target_2").performClick()
        composeTestRule.onNodeWithTag("merge_delete_source_toggle").performClick()
        composeTestRule.onNodeWithTag("confirm_merge_lists_button").performClick()

        assertEquals(2L, confirmedTargetId)
        assertEquals(true, confirmedMoveToTrash)
    }
}
