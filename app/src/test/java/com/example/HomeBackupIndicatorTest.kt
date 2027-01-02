package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.LocalBackupManager
import com.example.ui.AuditUiState
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeBackupIndicatorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun renderHome(
        settings: AppSettings,
        backupStatus: BackupStatus,
        onRetryAutoBackup: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            DayCartTheme {
                HomeScreen(
                    lists = emptyList(),
                    totalListCount = 0,
                    searchQuery = "",
                    settings = settings,
                    backupStatus = backupStatus,
                    suggestedDayTitle = "Sunday",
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
                    onRetryAutoBackup = onRetryAutoBackup,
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
                    onClearStatusMessage = {}
                )
            }
        }
    }

    @Test
    fun `header hides sync and trash icons while keeping account switcher and settings`() {
        renderHome(
            settings = AppSettings(autoBackupEnabled = true),
            backupStatus = BackupStatus(
                lastBackupTimestamp = 1_700_000_000_000L,
                listCount = 2
            )
        )

        composeTestRule.onNodeWithTag("backup_status_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_trash_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("workspace_switcher_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_settings_button").assertIsDisplayed()
    }

    @Test
    fun `header keeps sync icon hidden even when backup has an error`() {
        renderHome(
            settings = AppSettings(autoBackupEnabled = true),
            backupStatus = BackupStatus(
                lastBackupTimestamp = 1_700_000_000_000L,
                lastError = "Selected folder is unavailable"
            )
        )

        composeTestRule.onNodeWithTag("backup_status_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_trash_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("open_settings_button").assertIsDisplayed()
    }

    @Test
    fun `failed export records error on BackupStatus and valid folder backup clears it`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = LocalBackupManager(context)

        val failResult = manager.exportToUri(
            uri = Uri.parse("content://invalid.authority.does.not.exist/backup.json"),
            lists = emptyList()
        )
        assertTrue(failResult.isFailure)
        assertNotNull(manager.status.value.lastError)

        val outFile = java.io.File(context.cacheDir, "recovery_backup.json")
        val okResult = manager.exportToUri(
            uri = Uri.fromFile(outFile),
            lists = emptyList()
        )
        assertTrue(okResult.isSuccess)
        assertNull(manager.status.value.lastError)
    }
}
