package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AccentPalette
import com.example.data.AppSettings
import com.example.data.AppUpdateManager
import com.example.data.BackupStatus
import com.example.data.CardCornerStyle
import com.example.data.CardDensity
import com.example.data.DayFormatStyle
import com.example.data.FontScaleOption
import com.example.data.GitHubReleaseInfo
import com.example.data.HomeLayoutMode
import com.example.data.ItemSortOrder
import com.example.data.ListSortOrder
import com.example.data.RefreshRatePreference
import com.example.data.ThemeMode
import com.example.data.TintIntensity
import com.example.data.UpdateCheckState
import com.example.data.UpdateDownloadState
import com.example.domain.DayNameFormatter
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.ui.CloudSyncStatus
import com.example.ui.CloudSyncUiState
import com.example.ui.SettingsViewModel
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsChoiceRow
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsPageCard
import com.example.ui.components.SettingsSwitchRow

@Composable
internal fun AppearanceSettingsPageContent(
    settings: AppSettings,
    viewModel: SettingsViewModel
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_appearance")) {
        SettingsChoiceRow(
            title = "Theme Mode",
            subtitle = "System, Light, Dark, AMOLED, or Liquid Glass",
            options = ThemeMode.entries,
            selectedOption = settings.themeMode,
            labelFor = { it.label },
            onSelect = viewModel::setThemeMode,
            testTagPrefix = "setting_theme_mode"
        )
        SettingsDivider()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsSwitchRow(
                title = "Material You Dynamic Color",
                subtitle = "Match colors to your device wallpaper",
                checked = settings.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
                testTag = "setting_dynamic_color"
            )
            SettingsDivider()
        }
        if (!settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            SettingsChoiceRow(
                title = "App Accent Palette",
                subtitle = "Color scheme when Dynamic Color is off",
                options = AccentPalette.entries,
                selectedOption = settings.accentPalette,
                labelFor = { it.label },
                onSelect = viewModel::setAccentPalette,
                testTagPrefix = "setting_accent_palette"
            )
            SettingsDivider()
        }
        SettingsChoiceRow(
            title = "Text Size",
            subtitle = "Scale typography across all screens",
            options = FontScaleOption.entries,
            selectedOption = settings.fontScale,
            labelFor = { it.label },
            onSelect = viewModel::setFontScale,
            testTagPrefix = "setting_font_scale"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Card Density",
            subtitle = "Adjust spacing and height of list & item cards",
            options = CardDensity.entries,
            selectedOption = settings.cardDensity,
            labelFor = { it.label },
            onSelect = viewModel::setCardDensity,
            testTagPrefix = "setting_card_density"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Card Corner Style",
            subtitle = "Roundness of cards and item rows",
            options = CardCornerStyle.entries,
            selectedOption = settings.cardCornerStyle,
            labelFor = { it.label },
            onSelect = viewModel::setCardCornerStyle,
            testTagPrefix = "setting_corner_style"
        )
    }
}

@Composable
internal fun ColorsSettingsPageContent(
    settings: AppSettings,
    viewModel: SettingsViewModel
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_colors")) {
        SettingsSwitchRow(
            title = "Subtle Random List Colors",
            subtitle = "Give each shopping list card a soft unique tint",
            checked = settings.subtleListColors,
            onCheckedChange = viewModel::setSubtleListColors,
            testTag = "setting_subtle_list_colors"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Subtle Random Item Colors",
            subtitle = "Give every item row inside a list a soft tint",
            checked = settings.subtleItemColors,
            onCheckedChange = viewModel::setSubtleItemColors,
            testTag = "setting_subtle_item_colors"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Color Tint Strength",
            subtitle = "How pronounced subtle random card colors appear",
            options = TintIntensity.entries,
            selectedOption = settings.tintIntensity,
            labelFor = { it.label },
            onSelect = viewModel::setTintIntensity,
            testTagPrefix = "setting_tint_intensity"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Accent Card Borders",
            subtitle = "Show thin tinted outline around cards and items",
            checked = settings.showCardBorders,
            onCheckedChange = viewModel::setShowCardBorders,
            testTag = "setting_card_borders"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Home Item Preview Chips",
            subtitle = "Show top items directly on home list cards",
            checked = settings.showPreviewChips,
            onCheckedChange = viewModel::setShowPreviewChips,
            testTag = "setting_preview_chips"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Progress Bars",
            subtitle = "Show completion progress bars on lists",
            checked = settings.showProgressBars,
            onCheckedChange = viewModel::setShowProgressBars,
            testTag = "setting_progress_bars"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Display Refresh Rate",
            subtitle = "Choose target screen smoothness (Auto uses device max)",
            options = RefreshRatePreference.entries,
            selectedOption = settings.refreshRatePreference,
            labelFor = { it.label },
            onSelect = viewModel::setRefreshRatePreference,
            testTagPrefix = "setting_refresh_rate"
        )
    }
}

@Composable
internal fun ListsSettingsPageContent(
    settings: AppSettings,
    prefixInput: String,
    onPrefixChange: (String) -> Unit,
    viewModel: SettingsViewModel
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_lists")) {
        SettingsChoiceRow(
            title = "Automatic Day Name Format",
            subtitle = "How new lists are automatically named by day",
            options = DayFormatStyle.entries,
            selectedOption = settings.dayFormatStyle,
            labelFor = { it.label },
            onSelect = viewModel::setDayFormatStyle,
            testTagPrefix = "setting_day_format"
        )
        SettingsDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Custom List Name Prefix",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Optional text before day name (e.g. \"Groceries •\")",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prefixInput,
                    onValueChange = {
                        onPrefixChange(it)
                        viewModel.setListNamePrefix(it)
                    },
                    placeholder = { Text("None") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("setting_list_prefix_input")
                )
            }
        }
        SettingsDivider()
        SettingsSwitchRow(
            title = "Show Created Time",
            subtitle = "Display date & time stamp under list titles",
            checked = settings.showCreatedTimestamp,
            onCheckedChange = viewModel::setShowCreatedTimestamp,
            testTag = "setting_show_timestamp"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Home Grid Columns",
            subtitle = "Single list column or responsive 2-column grid",
            options = HomeLayoutMode.entries,
            selectedOption = settings.homeLayoutMode,
            labelFor = { it.label },
            onSelect = viewModel::setHomeLayoutMode,
            testTagPrefix = "setting_home_layout"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Sort Saved Lists By",
            subtitle = "Ordering on the home screen",
            options = ListSortOrder.entries,
            selectedOption = settings.listSortOrder,
            labelFor = { it.label },
            onSelect = viewModel::setListSortOrder,
            testTagPrefix = "setting_list_sort"
        )
    }
}

@Composable
internal fun ParserSettingsPageContent(
    settings: AppSettings,
    viewModel: SettingsViewModel
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_parser")) {
        SettingsChoiceRow(
            title = "Default Unit",
            subtitle = "Used when an item has no unit specified",
            options = ShoppingUnit.quickChoices.map { it.code },
            selectedOption = settings.defaultUnit,
            labelFor = { it },
            onSelect = viewModel::setDefaultUnit,
            testTagPrefix = "setting_default_unit"
        )
        SettingsDivider()
        val qtyChoices = listOf(0.5, 1.0, 2.0, 3.0, 5.0)
        SettingsChoiceRow(
            title = "Default Quantity",
            subtitle = "Used when an item line has no number",
            options = qtyChoices,
            selectedOption = qtyChoices.minByOrNull {
                kotlin.math.abs(it - settings.defaultQuantity)
            } ?: 1.0,
            labelFor = { formatQuantity(it) },
            onSelect = viewModel::setDefaultQuantity,
            testTagPrefix = "setting_default_qty"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Last Number After Space as Quantity",
            subtitle = "Treat trailing numbers (e.g. \"Tomatoes 2\") as quantity",
            checked = settings.trailingNumberAsQuantity,
            onCheckedChange = viewModel::setTrailingNumberAsQuantity,
            testTag = "setting_trailing_number"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Strip Bullets & Numbering",
            subtitle = "Clean leading -, *, •, 1., and [ ] prefixes on paste",
            checked = settings.stripBulletsAndNumbers,
            onCheckedChange = viewModel::setStripBulletsAndNumbers,
            testTag = "setting_strip_bullets"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Auto-Detect Item Categories",
            subtitle = "Automatically tag Produce, Dairy, Bakery, etc.",
            checked = settings.autoInferCategory,
            onCheckedChange = viewModel::setAutoInferCategory,
            testTag = "setting_auto_category"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Include Quantities When Copying",
            subtitle = "Copy lines as \"2 kg Tomatoes\" vs \"Tomatoes\"",
            checked = settings.copyIncludeQuantities,
            onCheckedChange = viewModel::setCopyIncludeQuantities,
            testTag = "setting_copy_quantities"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Copy Only Remaining Items",
            subtitle = "Skip already ticked items when copying list to clipboard",
            checked = settings.copyOnlyUnchecked,
            onCheckedChange = viewModel::setCopyOnlyUnchecked,
            testTag = "setting_copy_unchecked"
        )
    }
}

@Composable
internal fun ShoppingSettingsPageContent(
    settings: AppSettings,
    viewModel: SettingsViewModel,
    onOpenCustomCategories: () -> Unit
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_shopping")) {
        SettingsSwitchRow(
            title = "Show Category Tags on Items",
            subtitle = "Display color-coded tags inline on each item",
            checked = settings.showCategoryTags,
            onCheckedChange = viewModel::setShowCategoryTags,
            testTag = "setting_show_category_tags"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Show Category Filter Bar",
            subtitle = "Show Group and category filter chips above items",
            checked = settings.showCategoryFilterBar,
            onCheckedChange = viewModel::setShowCategoryFilterBar,
            testTag = "setting_show_filter_bar"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Group by Category by Default",
            subtitle = "Organize items under category headings when opening a list",
            checked = settings.defaultGroupByCategory,
            onCheckedChange = viewModel::setDefaultGroupByCategory,
            testTag = "setting_default_group"
        )
        SettingsDivider()
        SettingsChoiceRow(
            title = "Sort Items Inside Lists",
            subtitle = "Order of items within each shopping list",
            options = ItemSortOrder.entries,
            selectedOption = settings.itemSortOrder,
            labelFor = { it.label },
            onSelect = viewModel::setItemSortOrder,
            testTagPrefix = "setting_item_sort"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Show Ticked Items Section",
            subtitle = "Keep checked items visible at the bottom or hide them",
            checked = settings.showTickedSection,
            onCheckedChange = viewModel::setShowTickedSection,
            testTag = "setting_show_ticked"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Collapse Ticked Items by Default",
            subtitle = "Start lists with the Ticked section minimized",
            checked = settings.collapseTickedByDefault,
            onCheckedChange = viewModel::setCollapseTickedByDefault,
            enabled = settings.showTickedSection,
            testTag = "setting_collapse_ticked"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Strikethrough Ticked Items",
            subtitle = "Cross out item names once ticked off",
            checked = settings.strikeThroughTicked,
            onCheckedChange = viewModel::setStrikeThroughTicked,
            testTag = "setting_strikethrough"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Swipe Left to Delete",
            subtitle = "Swipe any item row left to remove it with Undo",
            checked = settings.swipeToDeleteEnabled,
            onCheckedChange = viewModel::setSwipeToDeleteEnabled,
            testTag = "setting_swipe_delete"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Haptic Vibration Feedback",
            subtitle = "Gentle tactile pulse when ticking or deleting items",
            checked = settings.hapticFeedback,
            onCheckedChange = viewModel::setHapticFeedback,
            testTag = "setting_haptics"
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Confirm Before Deleting Ticked",
            subtitle = "Ask confirmation before clearing all ticked items",
            checked = settings.confirmBeforeClearTicked,
            onCheckedChange = viewModel::setConfirmBeforeClearTicked,
            testTag = "setting_confirm_clear"
        )
        SettingsDivider()
        val customCatCount = settings.customCategories.size
        SettingsActionRow(
            title = "Custom Categories",
            subtitle = if (customCatCount == 0) {
                "Create your own category tags & colors"
            } else {
                "$customCatCount custom categor${if (customCatCount == 1) "y" else "ies"} active"
            },
            icon = Icons.Rounded.Category,
            onClick = onOpenCustomCategories,
            testTag = "setting_custom_categories"
        )
    }
}

@Composable
internal fun BackupSettingsPageContent(
    settings: AppSettings,
    backupStatus: BackupStatus,
    viewModel: SettingsViewModel,
    onChooseBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestResetSettings: () -> Unit,
    onRequestClearLists: () -> Unit,
    cloudSyncState: CloudSyncUiState = CloudSyncUiState(),
    userEmail: String? = null,
    userDisplayName: String? = null,
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    isCloudSyncConfigured: Boolean = false
) {
    val backupSubtitle = if (backupStatus.lastBackupTimestamp != null) {
        "Once everyday • Last: ${DayNameFormatter.formatBackupTime(backupStatus.lastBackupTimestamp)} (${backupStatus.listCount} lists)"
    } else {
        "Automatically save a JSON snapshot once everyday"
    }

    val syncStatusText = when (val status = cloudSyncState.status) {
        is CloudSyncStatus.Syncing -> "Syncing with cloud..."
        is CloudSyncStatus.Error -> "Sync error: ${status.message}"
        is CloudSyncStatus.Synced -> {
            val timeLabel = cloudSyncState.lastSyncedAtMs?.let {
                " • Last: ${DayNameFormatter.formatBackupTime(it)}"
            }.orEmpty()
            "Up to date$timeLabel"
        }
        is CloudSyncStatus.Idle -> {
            val timeLabel = cloudSyncState.lastSyncedAtMs?.let {
                "Last synced: ${DayNameFormatter.formatBackupTime(it)}"
            } ?: "Ready to sync across devices"
            timeLabel
        }
    }

    SettingsPageCard(modifier = Modifier.testTag("settings_page_backup")) {
        if (!userEmail.isNullOrBlank() || !userDisplayName.isNullOrBlank()) {
            val accountLabel = when {
                !userDisplayName.isNullOrBlank() && !userEmail.isNullOrBlank() ->
                    "$userDisplayName ($userEmail)"
                !userEmail.isNullOrBlank() -> userEmail
                else -> userDisplayName.orEmpty()
            }
            val syncIcon = when {
                !isCloudSyncConfigured -> Icons.Rounded.ErrorOutline
                cloudSyncState.status is CloudSyncStatus.Syncing -> Icons.Rounded.CloudSync
                cloudSyncState.status is CloudSyncStatus.Error -> Icons.Rounded.ErrorOutline
                else -> Icons.Rounded.CloudDone
            }
            val effectiveSubtitle = if (isCloudSyncConfigured) {
                "$accountLabel\n$syncStatusText"
            } else {
                "$accountLabel\nCloud Sync database unavailable in this build"
            }
            SettingsActionRow(
                title = "Cloud Sync",
                subtitle = effectiveSubtitle,
                icon = syncIcon,
                onClick = onSyncNow,
                testTag = "setting_cloud_sync_now"
            )
            SettingsDivider()
            SettingsActionRow(
                title = "Sign Out",
                subtitle = "Disconnect this Google account from Cloud Sync",
                icon = Icons.AutoMirrored.Rounded.Logout,
                onClick = onSignOut,
                testTag = "setting_cloud_sign_out",
                isDestructive = true
            )
            SettingsDivider()
        } else {
            SettingsActionRow(
                title = "Cloud Sync",
                subtitle = if (isCloudSyncConfigured) {
                    "Sign in with Google to sync lists, notes, and audit history across devices"
                } else {
                    "Firebase config (google-services.json) is missing in this build"
                },
                icon = if (isCloudSyncConfigured) Icons.Rounded.CloudSync else Icons.Rounded.ErrorOutline,
                onClick = {
                    if (isCloudSyncConfigured) {
                        onSyncNow()
                    } else {
                        viewModel.notifyStatus(
                            "Add app/google-services.json (or GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets) to enable Cloud Sync."
                        )
                    }
                },
                testTag = "setting_cloud_sync_status"
            )
            SettingsDivider()
        }
        SettingsSwitchRow(
            title = "Daily Automatic Backup",
            subtitle = backupSubtitle,
            checked = settings.autoBackupEnabled,
            onCheckedChange = viewModel::setAutoBackupEnabled,
            testTag = "setting_auto_backup"
        )
        SettingsDivider()
        val activeFolder = settings.autoBackupFolderLabel.ifBlank {
            backupStatus.activeLocationLabel.ifBlank {
                "Documents/Shop ticker/backups"
            }
        }
        SettingsActionRow(
            title = "Auto-Backup Folder",
            subtitle = "$activeFolder (kept after uninstall)",
            icon = Icons.Rounded.FolderOpen,
            onClick = onChooseBackupFolder,
            testTag = "setting_choose_backup_folder"
        )
        if (settings.autoBackupFolderUri.isNotBlank()) {
            SettingsDivider()
            SettingsActionRow(
                title = "Use Default Backup Folder",
                subtitle = "Reset back to Documents/Shop ticker/backups",
                icon = Icons.Rounded.Restore,
                onClick = viewModel::clearAutoBackupFolder,
                testTag = "setting_reset_backup_folder"
            )
        }
        SettingsDivider()
        SettingsActionRow(
            title = "Save Backup Snapshot Now",
            subtitle = "Write an updated backup to your folder immediately",
            icon = Icons.Rounded.Save,
            onClick = viewModel::runBackupSnapshotNow,
            testTag = "setting_backup_now"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Export Backup File (JSON)",
            subtitle = "Save all lists and items to Downloads or Drive",
            icon = Icons.Rounded.Download,
            onClick = onExportBackup,
            testTag = "setting_export_json"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Restore from Backup File",
            subtitle = "Load lists from a previously exported JSON file",
            icon = Icons.Rounded.Upload,
            onClick = onImportBackup,
            testTag = "setting_import_json"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Restore Latest Auto-Backup",
            subtitle = "Recover lists from your automatic on-device snapshot",
            icon = Icons.Rounded.Restore,
            onClick = viewModel::restoreAutoBackup,
            testTag = "setting_restore_auto"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Reset All Settings to Defaults",
            subtitle = "Restore every preference back to factory defaults",
            icon = Icons.Rounded.RestartAlt,
            onClick = onRequestResetSettings,
            testTag = "setting_reset_all"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Clear All Shopping Lists",
            subtitle = "Delete all saved lists from this device",
            icon = Icons.Rounded.DeleteForever,
            onClick = onRequestClearLists,
            testTag = "setting_clear_all_lists",
            isDestructive = true
        )
    }
}

@Composable
internal fun UpdatesSettingsPageContent(
    updateState: UpdateCheckState,
    downloadState: UpdateDownloadState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (GitHubReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val isChecking = updateState is UpdateCheckState.Checking
    val isDownloading = downloadState is UpdateDownloadState.Downloading

    SettingsPageCard(modifier = Modifier.testTag("settings_page_updates")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row: current version + Check Update button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Shop Ticker",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isChecking && !isDownloading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("check_update_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check")
                    }
                }
            }

            when (updateState) {
                UpdateCheckState.Idle -> {
                    Text(
                        text = "Check for a newer version of Shop Ticker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                UpdateCheckState.Checking -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .testTag("update_check_progress")
                        )
                        Text(
                            text = "Checking for updates...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is UpdateCheckState.UpdateAvailable -> {
                    val release = updateState.release
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Update ${release.tagName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                release.apkSizeBytes?.let { bytes ->
                                    Text(
                                        text = AppUpdateManager.formatByteSize(bytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            if (release.releaseNotes.isNotBlank()) {
                                Text(
                                    text = release.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            when (downloadState) {
                                is UpdateDownloadState.Downloading -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (downloadState.progress != null) {
                                            LinearProgressIndicator(
                                                progress = { downloadState.progress },
                                                strokeCap = StrokeCap.Round,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .testTag("update_download_progress")
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                strokeCap = StrokeCap.Round,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .testTag("update_download_progress")
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val progressLabel = buildString {
                                                downloadState.progress?.let { p ->
                                                    append("${(p * 100).toInt().coerceIn(0, 100)}% · ")
                                                }
                                                append(AppUpdateManager.formatByteSize(downloadState.downloadedBytes))
                                                downloadState.totalBytes?.takeIf { it > 0L }?.let { total ->
                                                    append(" / ${AppUpdateManager.formatByteSize(total)}")
                                                }
                                            }
                                            Text(
                                                text = progressLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            TextButton(
                                                onClick = onCancelDownload,
                                                modifier = Modifier.testTag("cancel_download_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Cancel")
                                            }
                                        }
                                    }
                                }

                                is UpdateDownloadState.ReadyToInstall -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Downloaded (${AppUpdateManager.formatByteSize(downloadState.sizeBytes)}) · Ready to install",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        Button(
                                            onClick = onInstallUpdate,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("install_update_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.InstallMobile,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Install Update")
                                        }
                                    }
                                }

                                is UpdateDownloadState.Failed -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = downloadState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Button(
                                            onClick = { onDownloadUpdate(release) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("retry_download_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Retry Download")
                                        }
                                    }
                                }

                                UpdateDownloadState.Idle -> {
                                    Button(
                                        onClick = {
                                            if (release.apkDownloadUrl != null) {
                                                onDownloadUpdate(release)
                                            } else {
                                                onOpenExternalUrl(release.releasePageUrl)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("download_update_apk_button")
                                    ) {
                                        Icon(
                                            imageVector = if (release.apkDownloadUrl != null) {
                                                Icons.Rounded.Download
                                            } else {
                                                Icons.AutoMirrored.Rounded.OpenInNew
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (release.apkDownloadUrl != null) {
                                                "Download Update"
                                            } else {
                                                "Open Release"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is UpdateCheckState.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "You are on the latest version already",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                is UpdateCheckState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            updateState.releasePageUrl?.let { url ->
                                TextButton(
                                    onClick = { onOpenExternalUrl(url) },
                                    modifier = Modifier.testTag("open_github_release_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Releases")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
