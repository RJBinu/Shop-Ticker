package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.RefreshRatePreference
import com.example.data.SettingsRepository
import com.example.data.ShoppingRepository
import com.example.ui.SettingsViewModel
import com.example.ui.screens.SettingsCategoryPage
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DayCartTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsCategoryNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `clicking each settings category opens its dedicated page and back returns to hub`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = ShoppingRepository.getInstance(context)
        val vm = SettingsViewModel(settingsRepo, shoppingRepo)
        var exitedSettings = false

        composeTestRule.setContent {
            DayCartTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    backupStatus = BackupStatus(),
                    statusMessage = null,
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onBack = { exitedSettings = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Hub shows Settings header and category cards without inline expanded content
        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_page_appearance").assertDoesNotExist()

        // Open Appearance category page
        composeTestRule.onNodeWithTag("settings_header_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(SettingsCategoryPage.APPEARANCE.title).assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_page_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_theme_mode_3").assertExists()

        // Header back returns to hub without exiting SettingsScreen
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse(exitedSettings)
        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_categories_list")
            .performScrollToNode(hasTestTag("settings_header_parser"))
        composeTestRule.onNodeWithTag("settings_header_parser").performClick()
        composeTestRule.waitForIdle()

        // Parser category page opens
        composeTestRule.onNodeWithText(SettingsCategoryPage.PARSER.title).assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_page_parser").assertIsDisplayed()

        // Back to hub, then back from hub exits Settings
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(exitedSettings)
    }

    @Test
    fun `search filters settings categories and lets user open matching page`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = ShoppingRepository.getInstance(context)
        val vm = SettingsViewModel(settingsRepo, shoppingRepo)

        composeTestRule.setContent {
            DayCartTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    backupStatus = BackupStatus(),
                    statusMessage = null,
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("theme")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_header_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_backup").assertDoesNotExist()

        composeTestRule.onNodeWithTag("settings_header_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_page_appearance").assertIsDisplayed()
    }

    @Test
    fun `colors page exposes display refresh rate options and updates setting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = ShoppingRepository.getInstance(context)
        val vm = SettingsViewModel(settingsRepo, shoppingRepo)

        composeTestRule.setContent {
            val liveSettings by vm.settings.collectAsStateWithLifecycle()
            DayCartTheme {
                SettingsScreen(
                    settings = liveSettings,
                    backupStatus = BackupStatus(),
                    statusMessage = null,
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("refresh")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_header_colors").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_backup").assertDoesNotExist()

        composeTestRule.onNodeWithTag("settings_header_colors").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_page_colors").assertIsDisplayed()
        composeTestRule.onNodeWithText("Display Refresh Rate").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_refresh_rate_0").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_refresh_rate_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_refresh_rate_2").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_refresh_rate_3").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("setting_refresh_rate_2").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithTag("setting_refresh_rate_2")
                .fetchSemanticsNodes()
                .isNotEmpty() &&
                vm.settings.value.refreshRatePreference == RefreshRatePreference.HZ_90
        }
        composeTestRule.onNodeWithTag("setting_refresh_rate_2").assertIsSelected()
    }

    @Test
    fun `settings repository persists refresh rate preference`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.setRefreshRatePreference(RefreshRatePreference.HZ_90)
        assertEquals(RefreshRatePreference.HZ_90, repo.settings.first().refreshRatePreference)

        repo.setRefreshRatePreference(RefreshRatePreference.HZ_60)
        assertEquals(RefreshRatePreference.HZ_60, repo.settings.first().refreshRatePreference)
    }

    @Test
    fun `updates page shows requested message when already on latest version`() {
        composeTestRule.setContent {
            DayCartTheme {
                com.example.ui.screens.UpdatesSettingsPageContent(
                    updateState = com.example.data.UpdateCheckState.UpToDate(
                        currentVersion = "1.0.18",
                        latestVersion = "v1.0.18",
                        releasePageUrl = "https://github.com/RJBinu/Shop-Ticker/releases/tag/v1.0.18"
                    ),
                    downloadState = com.example.data.UpdateDownloadState.Idle,
                    onCheckForUpdates = {},
                    onDownloadUpdate = {},
                    onCancelDownload = {},
                    onInstallUpdate = {},
                    onOpenExternalUrl = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("You are on the latest version already").assertIsDisplayed()
    }

    @Test
    fun `updates page shows progress bar while downloading update`() {
        val sampleRelease = com.example.data.GitHubReleaseInfo(
            tagName = "v2.0.0",
            releaseName = "Shop Ticker v2.0.0",
            releaseNotes = "Bug fixes",
            releasePageUrl = "https://github.com/RJBinu/Shop-Ticker/releases/tag/v2.0.0",
            apkDownloadUrl = "https://example.com/app.apk",
            apkFileName = "shopticker-v2.0.0.apk",
            apkSizeBytes = 10_000_000L
        )
        composeTestRule.setContent {
            DayCartTheme {
                com.example.ui.screens.UpdatesSettingsPageContent(
                    updateState = com.example.data.UpdateCheckState.UpdateAvailable(
                        currentVersion = "1.0.18",
                        release = sampleRelease
                    ),
                    downloadState = com.example.data.UpdateDownloadState.Downloading(
                        progress = 0.45f,
                        downloadedBytes = 4_500_000L,
                        totalBytes = 10_000_000L
                    ),
                    onCheckForUpdates = {},
                    onDownloadUpdate = {},
                    onCancelDownload = {},
                    onInstallUpdate = {},
                    onOpenExternalUrl = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("update_download_progress").assertIsDisplayed()
        composeTestRule.onNodeWithText("45%", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_download_button").assertIsDisplayed()
    }

    @Test
    fun `updates page shows install button after download finishes`() {
        val sampleRelease = com.example.data.GitHubReleaseInfo(
            tagName = "v2.0.0",
            releaseName = "Shop Ticker v2.0.0",
            releaseNotes = "Bug fixes",
            releasePageUrl = "https://github.com/RJBinu/Shop-Ticker/releases/tag/v2.0.0",
            apkDownloadUrl = "https://example.com/app.apk",
            apkFileName = "shopticker-v2.0.0.apk",
            apkSizeBytes = 10_000_000L
        )
        var installTapped = false
        composeTestRule.setContent {
            DayCartTheme {
                com.example.ui.screens.UpdatesSettingsPageContent(
                    updateState = com.example.data.UpdateCheckState.UpdateAvailable(
                        currentVersion = "1.0.18",
                        release = sampleRelease
                    ),
                    downloadState = com.example.data.UpdateDownloadState.ReadyToInstall(
                        apkFile = java.io.File("/tmp/fake.apk"),
                        fileName = "shopticker-v2.0.0.apk",
                        sizeBytes = 10_000_000L
                    ),
                    onCheckForUpdates = {},
                    onDownloadUpdate = {},
                    onCancelDownload = {},
                    onInstallUpdate = { installTapped = true },
                    onOpenExternalUrl = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("install_update_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("install_update_button").performClick()
        assertEquals(true, installTapped)
    }

    @Test
    fun `cloud sync row remains visible even when unconfigured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = com.example.data.ShoppingRepository.getInstance(context)
        val vm = com.example.ui.SettingsViewModel(settingsRepo, shoppingRepo)
        composeTestRule.setContent {
            DayCartTheme {
                com.example.ui.screens.BackupSettingsPageContent(
                    settings = com.example.data.AppSettings(),
                    backupStatus = com.example.data.BackupStatus(),
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onRequestResetSettings = {},
                    onRequestClearLists = {},
                    isCloudSyncConfigured = false
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("setting_cloud_sync_status").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cloud Sync").assertIsDisplayed()
    }

    @Test
    fun `parser page exposes currency option and updates setting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = ShoppingRepository.getInstance(context)
        val vm = SettingsViewModel(settingsRepo, shoppingRepo)

        composeTestRule.setContent {
            val liveSettings by vm.settings.collectAsStateWithLifecycle()
            DayCartTheme {
                SettingsScreen(
                    settings = liveSettings,
                    backupStatus = BackupStatus(),
                    statusMessage = null,
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("currency")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_header_parser").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_lists").assertDoesNotExist()

        composeTestRule.onNodeWithTag("settings_header_parser").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_page_parser").assertIsDisplayed()
        composeTestRule.onNodeWithText("Currency").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_currency_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("setting_currency_1").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithTag("setting_currency_1")
                .fetchSemanticsNodes()
                .isNotEmpty() &&
                vm.settings.value.currencySymbol == "€"
        }
        composeTestRule.onNodeWithTag("setting_currency_1").assertIsSelected()
    }

    @Test
    fun `settings hub exposes searchable trash bin card that opens trash sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        val shoppingRepo = ShoppingRepository.getInstance(context)
        val vm = SettingsViewModel(settingsRepo, shoppingRepo)

        composeTestRule.setContent {
            DayCartTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    backupStatus = BackupStatus(),
                    statusMessage = null,
                    viewModel = vm,
                    onChooseBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("trash")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("open_trash_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_header_appearance").assertDoesNotExist()

        composeTestRule.onNodeWithTag("open_trash_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Trash is empty").assertIsDisplayed()
    }
}
