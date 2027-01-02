package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.LocalBackupManager
import com.example.data.SettingsRepository
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.data.WORKSPACE_HOME_ID
import com.example.data.WORKSPACE_ICON_TRAVEL
import com.example.data.WORKSPACE_WORK_ID
import com.example.data.WorkspaceEntity
import com.example.domain.ParsedShoppingItem
import com.example.ui.AuditUiState
import com.example.ui.HomeViewModel
import com.example.ui.SettingsViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeTab
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DayCartTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkspaceMigrationAndIsolationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun clearWorkspacePreference() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsRepository(context).setActiveWorkspaceId("")
    }

    @Test
    fun `migration 11 to 12 seeds Work and Home accounts and assigns legacy rows to Work`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(11) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS shopping_lists (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            title TEXT NOT NULL,
                            createdAt INTEGER NOT NULL,
                            isPinned INTEGER NOT NULL DEFAULT 0,
                            deletedAt INTEGER,
                            budget REAL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS shopped_audit_log (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            sourceItemId INTEGER,
                            listId INTEGER NOT NULL,
                            listTitle TEXT NOT NULL,
                            itemName TEXT NOT NULL,
                            quantity REAL NOT NULL,
                            unit TEXT NOT NULL,
                            category TEXT NOT NULL DEFAULT 'OTHER',
                            shoppedAt INTEGER NOT NULL,
                            unitPrice REAL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS notes (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            header TEXT NOT NULL,
                            body TEXT NOT NULL,
                            createdAt INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL,
                            deletedAt INTEGER
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO shopping_lists (id, title, createdAt, isPinned) VALUES (1, 'Office Coffee', 1000, 0)")
                    db.execSQL("INSERT INTO shopped_audit_log (id, listId, listTitle, itemName, quantity, unit, category, shoppedAt) VALUES (1, 1, 'Office Coffee', 'Espresso Beans', 2.0, 'bags', 'BEVERAGES', 2000)")
                    db.execSQL("INSERT INTO notes (id, header, body, createdAt, updatedAt) VALUES (1, 'Supplier', 'Roaster #4', 1000, 1500)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_11_12.migrate(db)

        val workspaces = mutableListOf<Pair<String, String>>()
        db.query("SELECT id, name FROM workspaces ORDER BY sortOrder ASC").use { cursor ->
            while (cursor.moveToNext()) {
                workspaces.add(cursor.getString(0) to cursor.getString(1))
            }
        }
        assertTrue(workspaces.any { it.first == WORKSPACE_WORK_ID && it.second == "Work" })
        assertTrue(workspaces.any { it.first == WORKSPACE_HOME_ID && it.second == "Home" })

        db.query("SELECT workspaceId FROM shopping_lists WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(WORKSPACE_WORK_ID, c.getString(0))
        }
        db.query("SELECT workspaceId FROM shopped_audit_log WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(WORKSPACE_WORK_ID, c.getString(0))
        }
        db.query("SELECT workspaceId FROM notes WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(WORKSPACE_WORK_ID, c.getString(0))
        }
        helper.close()
    }

    @Test
    fun `repository isolates lists audit notes and settings per workspace while sharing templates`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val settingsRepo = SettingsRepository(context)
            settingsRepo.resetAllSettings()
            settingsRepo.setActiveWorkspaceId("")

            val backupManager = LocalBackupManager(context)
            val repo = ShoppingRepository(db.shoppingDao(), backupManager, settingsRepo)

            // Fresh empty DB selects "home"
            val initialWsId = repo.ensureWorkspacesInitialized()
            assertEquals(WORKSPACE_HOME_ID, initialWsId)

            val homeListId = repo.createListFromParsedItems(
                items = listOf(ParsedShoppingItem(name = "Milk", quantity = 1.0, unit = "L")),
                customTitle = "Home Fridge"
            )
            val homeItem = db.shoppingDao().getListWithItemsOnce(homeListId)!!.items.first()
            repo.toggleItemChecked(homeItem)
            val homeNoteId = repo.saveNote(0L, "Weekend Dinner", "Pasta & salad", System.currentTimeMillis())

            // Customize Home currency so we can verify Work reset doesn't affect Home
            settingsRepo.setCurrencySymbol("¥")

            // Switch to Work -> Work should be empty with default settings while Home stays intact
            repo.switchWorkspace(WORKSPACE_WORK_ID)
            assertEquals(0, repo.allLists.first().size)
            assertEquals(0, repo.allAuditRecords.first().size)
            assertEquals(0, repo.allNotes.first().size)
            assertEquals("$", settingsRepo.settings.first().currencySymbol)
            assertEquals(ThemeMode.SYSTEM, settingsRepo.settings.first().themeMode)

            val workListId = repo.createListFromParsedItems(
                items = listOf(ParsedShoppingItem(name = "Toner", quantity = 2.0, unit = "pcs")),
                customTitle = "Office Supplies"
            )
            val workItem = db.shoppingDao().getListWithItemsOnce(workListId)!!.items.first()
            repo.toggleItemChecked(workItem)
            repo.saveNote(0L, "Meeting Snacks", "Sparkling water", System.currentTimeMillis())

            assertEquals(listOf("Office Supplies"), repo.allLists.first().map { it.list.title })
            assertEquals(listOf("Toner"), repo.allAuditRecords.first().map { it.itemName })
            assertEquals(listOf("Meeting Snacks"), repo.allNotes.first().map { it.header })

            // Templates are shared across workspaces; settings & custom categories are isolated
            val templateId = repo.saveListAsTemplate(workListId, "Office Staples")
            assertNotNull(templateId)
            val customCat = settingsRepo.addCustomCategory("Office", 1)
            assertNotNull(customCat)
            settingsRepo.setThemeMode(ThemeMode.DARK)
            settingsRepo.setCurrencySymbol("£")
            settingsRepo.setDefaultUnit("kg")
            settingsRepo.setCategoryOrder(listOf(customCat!!.code, "BEVERAGES"))

            repo.switchWorkspace(WORKSPACE_HOME_ID)
            assertEquals(listOf("Home Fridge"), repo.allLists.first().map { it.list.title })
            assertEquals(listOf("Milk"), repo.allAuditRecords.first().map { it.itemName })
            assertEquals(listOf("Weekend Dinner"), repo.allNotes.first().map { it.header })
            assertEquals(listOf("Office Staples"), repo.allTemplates.first().map { it.template.title })
            val homeSettings = settingsRepo.settings.first()
            assertFalse(homeSettings.customCategories.any { it.label == "Office" })
            assertEquals(ThemeMode.SYSTEM, homeSettings.themeMode)
            assertEquals("¥", homeSettings.currencySymbol)
            assertEquals("pcs", homeSettings.defaultUnit)
            assertTrue(homeSettings.categoryOrder.isEmpty())

            // Switching back to Work restores its customized settings
            repo.switchWorkspace(WORKSPACE_WORK_ID)
            val workSettings = settingsRepo.settings.first()
            assertTrue(workSettings.customCategories.any { it.label == "Office" })
            assertEquals(ThemeMode.DARK, workSettings.themeMode)
            assertEquals("£", workSettings.currencySymbol)
            assertEquals("kg", workSettings.defaultUnit)
            assertEquals(listOf(customCat.code, "BEVERAGES"), workSettings.categoryOrder)

            // Create custom Travel workspace -> starts clean with default settings
            val travelWs = repo.createWorkspace("Travel", WORKSPACE_ICON_TRAVEL, 3)!!
            assertEquals(travelWs.id, repo.activeWorkspaceId.first())
            val travelSettings = settingsRepo.settings.first()
            assertEquals(ThemeMode.SYSTEM, travelSettings.themeMode)
            assertEquals("$", travelSettings.currencySymbol)
            assertEquals("pcs", travelSettings.defaultUnit)
            assertTrue(travelSettings.customCategories.isEmpty())

            settingsRepo.setCurrencySymbol("€")
            repo.createListFromParsedItems(
                items = listOf(ParsedShoppingItem(name = "Sunscreen", quantity = 1.0, unit = "pcs")),
                customTitle = "Beach Bag"
            )
            assertEquals(1, repo.allLists.first().size)

            assertTrue(repo.deleteWorkspace(travelWs.id))
            // Deleted profile settings are cleared
            assertEquals("$", settingsRepo.settingsForWorkspace(travelWs.id).first().currencySymbol)

            // Resetting active profile (Work) resets ONLY Work, leaving Home intact
            repo.switchWorkspace(WORKSPACE_WORK_ID)
            settingsRepo.resetActiveProfileSettings()
            val resetWorkSettings = settingsRepo.settings.first()
            assertEquals(ThemeMode.SYSTEM, resetWorkSettings.themeMode)
            assertEquals("$", resetWorkSettings.currencySymbol)
            assertTrue(resetWorkSettings.customCategories.isEmpty())
            assertEquals("¥", settingsRepo.settingsForWorkspace(WORKSPACE_HOME_ID).first().currencySymbol)

            // Copying settings from Home into Work applies Home's customizations to Work
            settingsRepo.copyProfileSettings(WORKSPACE_HOME_ID, WORKSPACE_WORK_ID)
            assertEquals("¥", settingsRepo.settingsForWorkspace(WORKSPACE_WORK_ID).first().currencySymbol)
            assertEquals("¥", settingsRepo.settingsForWorkspace(WORKSPACE_HOME_ID).first().currencySymbol)

            // Cannot delete down to zero
            assertTrue(repo.deleteWorkspace(WORKSPACE_WORK_ID))
            assertFalse(repo.deleteWorkspace(WORKSPACE_HOME_ID))

            // Home data survived untouched (and clean up created note)
            assertEquals(listOf(homeNoteId), repo.allNotes.first().map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun `json v9 backup preserves multi-workspace data and per-profile settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val settingsRepo = SettingsRepository(context)
            settingsRepo.resetAllSettings()
            val backupManager = LocalBackupManager(context)
            val repo = ShoppingRepository(db.shoppingDao(), backupManager, settingsRepo)
            repo.ensureWorkspacesInitialized()

            repo.switchWorkspace(WORKSPACE_HOME_ID)
            settingsRepo.setCurrencySymbol("€")
            settingsRepo.setThemeMode(ThemeMode.LIGHT)
            settingsRepo.addCustomCategory("Pantry", 2)
            repo.createListFromParsedItems(
                listOf(ParsedShoppingItem("Apples", 4.0, "pcs")),
                customTitle = "Home Apples"
            )

            repo.switchWorkspace(WORKSPACE_WORK_ID)
            settingsRepo.setCurrencySymbol("£")
            settingsRepo.setThemeMode(ThemeMode.DARK)
            settingsRepo.addCustomCategory("Stationery", 4)
            repo.createListFromParsedItems(
                listOf(ParsedShoppingItem("Copy Paper", 1.0, "pack")),
                customTitle = "Work Paper"
            )

            val outFile = File(context.cacheDir, "workspace_backup_v9.json")
            val exported = repo.exportBackupToUri(Uri.fromFile(outFile))
            assertTrue(exported.isSuccess)

            // Wipe DB and settings, then restore
            db.shoppingDao().deleteListsByWorkspace(WORKSPACE_HOME_ID)
            db.shoppingDao().deleteListsByWorkspace(WORKSPACE_WORK_ID)
            settingsRepo.resetAllSettings()

            val imported = repo.importBackupFromUri(Uri.fromFile(outFile))
            assertTrue(imported.isSuccess)

            repo.switchWorkspace(WORKSPACE_HOME_ID)
            assertEquals(listOf("Home Apples"), repo.allLists.first().map { it.list.title })
            val restoredHome = settingsRepo.settings.first()
            assertEquals("€", restoredHome.currencySymbol)
            assertEquals(ThemeMode.LIGHT, restoredHome.themeMode)
            assertTrue(restoredHome.customCategories.any { it.label == "Pantry" })
            assertFalse(restoredHome.customCategories.any { it.label == "Stationery" })

            repo.switchWorkspace(WORKSPACE_WORK_ID)
            assertEquals(listOf("Work Paper"), repo.allLists.first().map { it.list.title })
            val restoredWork = settingsRepo.settings.first()
            assertEquals("£", restoredWork.currencySymbol)
            assertEquals(ThemeMode.DARK, restoredWork.themeMode)
            assertTrue(restoredWork.customCategories.any { it.label == "Stationery" })
            assertFalse(restoredWork.customCategories.any { it.label == "Pantry" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `home screen switcher displays across tabs and switches workspace via bottom sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val settingsRepo = SettingsRepository(context)
            val repo = ShoppingRepository(db.shoppingDao(), LocalBackupManager(context), settingsRepo)
            runBlocking {
                settingsRepo.resetAllSettings()
                repo.ensureWorkspacesInitialized()
                repo.switchWorkspace(WORKSPACE_WORK_ID)
                repo.createListFromParsedItems(
                    listOf(ParsedShoppingItem("Markers", 3.0, "pcs")),
                    customTitle = "Work Stationery"
                )
                repo.switchWorkspace(WORKSPACE_HOME_ID)
                repo.createListFromParsedItems(
                    listOf(ParsedShoppingItem("Strawberries", 1.0, "box")),
                    customTitle = "Home Fruit"
                )
            }
            val vm = HomeViewModel(repo, settingsRepo)

            composeTestRule.setContent {
                val lists by vm.lists.collectAsStateWithLifecycle()
                val totalCount by vm.totalListCount.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val workspaces by vm.workspaces.collectAsStateWithLifecycle()
                val activeWs by vm.activeWorkspace.collectAsStateWithLifecycle()
                val counts by vm.workspaceCounts.collectAsStateWithLifecycle()

                DayCartTheme {
                    HomeScreen(
                        lists = lists,
                        totalListCount = totalCount,
                        searchQuery = "",
                        settings = settings,
                        backupStatus = BackupStatus(),
                        suggestedDayTitle = "Friday",
                        statusMessage = null,
                        pendingSharedText = null,
                        auditUiState = AuditUiState(),
                        notes = emptyList(),
                        totalNotesCount = 0,
                        notesSearchQuery = "",
                        onClearPendingSharedText = {},
                        onRefreshSuggestedTitle = {},
                        onSearchQueryChange = {},
                        onCreateFromText = { _, _ -> },
                        onCreateEmptyList = {},
                        onOpenList = {},
                        onRenameList = { _, _ -> },
                        onToggleListPinned = { _, _ -> },
                        onUpdateItemDetails = { _, _, _, _, _, _ -> },
                        onAddCustomCategory = { _, _, _ -> },
                        onDeleteList = {},
                        onRestoreDeletedList = {},
                        onChooseBackupFolder = {},
                        onExportBackup = {},
                        onImportBackup = {},
                        onRestoreAutoBackup = {},
                        onSelectAuditPeriod = {},
                        onStepAuditPeriod = {},
                        onSelectAuditViewMode = {},
                        onSelectAuditSortField = {},
                        onToggleAuditSortDirection = {},
                        onAuditSearchQueryChange = {},
                        onSelectAuditCategoryFilter = {},
                        onSelectAuditUnitFilter = {},
                        onSelectAuditListFilter = {},
                        onClearAuditFilters = {},
                        onDeleteAuditRecord = {},
                        onClearAuditHistory = {},
                        onNotesSearchQueryChange = {},
                        onOpenNote = {},
                        onDeleteNote = {},
                        onRestoreNote = {},
                        onOpenSettings = {},
                        onClearStatusMessage = {},
                        workspaces = workspaces,
                        activeWorkspace = activeWs,
                        workspaceCounts = counts,
                        onSwitchWorkspace = vm::switchWorkspace,
                        onCreateWorkspace = vm::createWorkspace,
                        onUpdateWorkspace = vm::updateWorkspace,
                        onDeleteWorkspace = vm::deleteWorkspace
                    )
                }
            }

            fun waitForState(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (!condition() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(25)
                    composeTestRule.waitForIdle()
                }
                assertTrue("Timed out waiting for workspace Home UI state", condition())
            }

            waitForState {
                vm.lists.value.any { it.list.title == "Home Fruit" }
            }
            composeTestRule.onNodeWithTag("workspace_switcher_chip").assertIsDisplayed()
            composeTestRule.onNodeWithText("Home Fruit").assertIsDisplayed()

            // Switcher stays visible on Audit and Notes tabs too
            composeTestRule.onNodeWithTag("tab_audit").performClick()
            composeTestRule.onNodeWithTag("workspace_switcher_chip").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tab_notes").performClick()
            composeTestRule.onNodeWithTag("workspace_switcher_chip").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tab_lists").performClick()

            // Open switcher sheet and switch to Work
            composeTestRule.onNodeWithTag("workspace_switcher_chip").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("workspace_row_$WORKSPACE_WORK_ID")
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("workspace_row_$WORKSPACE_WORK_ID").assertDoesNotExist()

            waitForState {
                vm.activeWorkspace.value?.id == WORKSPACE_WORK_ID &&
                    vm.lists.value.any { it.list.title == "Work Stationery" }
            }
            composeTestRule.onNodeWithText("Work Stationery").assertIsDisplayed()
            composeTestRule.onNodeWithText("Home Fruit").assertDoesNotExist()
        } finally {
            db.close()
        }
    }

    @Test
    fun `settings screen shows workspace accounts and creates custom account`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val settingsRepo = SettingsRepository(context)
            val repo = ShoppingRepository(db.shoppingDao(), LocalBackupManager(context), settingsRepo)
            runBlocking {
                settingsRepo.resetAllSettings()
                repo.ensureWorkspacesInitialized()
            }
            val vm = SettingsViewModel(settingsRepo, repo)

            composeTestRule.setContent {
                val settings by vm.settings.collectAsStateWithLifecycle()
                val workspaces by vm.workspaces.collectAsStateWithLifecycle()
                val activeWs by vm.activeWorkspace.collectAsStateWithLifecycle()
                val counts by vm.workspaceCounts.collectAsStateWithLifecycle()

                DayCartTheme {
                    SettingsScreen(
                        settings = settings,
                        backupStatus = BackupStatus(),
                        statusMessage = null,
                        viewModel = vm,
                        onChooseBackupFolder = {},
                        onExportBackup = {},
                        onImportBackup = {},
                        onBack = {},
                        workspaces = workspaces,
                        activeWorkspace = activeWs,
                        workspaceCounts = counts,
                        onSwitchWorkspace = vm::switchWorkspace,
                        onCreateWorkspace = vm::createWorkspace,
                        onUpdateWorkspace = vm::updateWorkspace,
                        onDeleteWorkspace = vm::deleteWorkspace
                    )
                }
            }

            fun waitForSettingsState(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (!condition() && System.currentTimeMillis() < deadline) {
                    Thread.sleep(25)
                    composeTestRule.waitForIdle()
                }
                assertTrue("Timed out waiting for workspace Settings UI state", condition())
            }

            composeTestRule.onNodeWithTag("settings_categories_list")
                .performScrollToNode(hasTestTag("settings_header_backup"))
            composeTestRule.onNodeWithTag("settings_header_backup").performClick()
            waitForSettingsState {
                vm.workspaces.value.size >= 2
            }
            composeTestRule.onNodeWithTag("settings_workspaces_section").assertIsDisplayed()
            composeTestRule.onNodeWithTag("setting_add_workspace")
                .performScrollTo()
                .performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("workspace_name_input").performTextInput("Family")
            composeTestRule.onNodeWithTag("save_workspace_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("save_workspace_button").assertDoesNotExist()

            waitForSettingsState {
                vm.workspaces.value.any { it.name == "Family" } &&
                    vm.activeWorkspace.value?.name == "Family"
            }
            assertEquals("Family", vm.activeWorkspace.value?.name)
        } finally {
            db.close()
        }
    }
}
