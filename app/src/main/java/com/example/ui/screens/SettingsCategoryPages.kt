package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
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
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.DayNameFormatter
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.ui.CloudSyncStatus
import com.example.ui.CloudSyncUiState
import com.example.ui.SettingsViewModel
import com.example.ui.components.DeleteWorkspaceDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsChoiceRow
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsPageCard
import com.example.ui.components.SettingsSectionCard
import com.example.ui.components.SettingsSwitchRow
import com.example.ui.components.WorkspaceEditorDialog
import com.example.ui.components.workspaceIconForKey
import com.example.ui.components.workspaceSwatch
import com.example.ui.theme.AppIcons

@Composable
internal fun AppearanceSettingsPageContent(
    settings: AppSettings,
    viewModel: SettingsViewModel
) {
    SettingsPageCard(modifier = Modifier.testTag("settings_page_appearance")) {
        SettingsChoiceRow(
            title = "Theme Mode",
            subtitle = "System, Light, Dark, or AMOLED",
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
        SettingsChoiceRow(
            title = "Currency",
            subtitle = "Used for item prices, list budgets, and spending summaries",
            options = CurrencyFormatter.supportedSymbols,
            selectedOption = settings.currencySymbol,
            labelFor = { it },
            onSelect = viewModel::setCurrencySymbol,
            testTagPrefix = "setting_currency"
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
    onOpenCustomCategories: () -> Unit,
    onOpenAisleOrder: () -> Unit = {}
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
            icon = AppIcons.Category,
            onClick = onOpenCustomCategories,
            testTag = "setting_custom_categories"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Store Aisle Order",
            subtitle = if (settings.categoryOrder.isEmpty()) {
                "Customize category order to match your store"
            } else {
                "Custom aisle sequence active"
            },
            icon = AppIcons.Sort,
            onClick = onOpenAisleOrder,
            testTag = "setting_aisle_order"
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
    isLocalAccount: Boolean = false,
    isCloudSyncConfigured: Boolean = false,
    workspaces: List<WorkspaceEntity> = emptyList(),
    activeWorkspace: WorkspaceEntity? = null,
    workspaceCounts: Map<String, WorkspaceCounts> = emptyMap(),
    onSwitchWorkspace: (String) -> Unit = {},
    onCreateWorkspace: (name: String, iconKey: String, colorIndex: Int) -> Unit = { _, _, _ -> },
    onUpdateWorkspace: (workspaceId: String, name: String, iconKey: String, colorIndex: Int) -> Unit = { _, _, _, _ -> },
    onDeleteWorkspace: (String) -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var showCreateWorkspaceDialog by remember { mutableStateOf(false) }
    var showCopySettingsDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }
    var deletingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }

    val backupSubtitle = when {
        backupStatus.lastError != null -> "Last backup failed: ${backupStatus.lastError}"
        backupStatus.lastBackupTimestamp != null ->
            "Runs when opened • Last: ${DayNameFormatter.formatBackupTime(backupStatus.lastBackupTimestamp)} (${backupStatus.listCount} lists)"
        else -> "Save a JSON snapshot once a day when you open the app"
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

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (workspaces.isNotEmpty()) {
            val activeWsId = activeWorkspace?.id ?: settings.activeWorkspaceId
            SettingsSectionCard(
                title = "Workspace Accounts",
                icon = AppIcons.Group,
                summary = "${activeWorkspace?.name ?: "Home"} active · ${workspaces.size} account${if (workspaces.size == 1) "" else "s"}",
                expanded = true,
                headerTestTag = "settings_workspaces_section"
            ) {
                Text(
                    text = "Keep shopping lists, audit history, notes, settings, and customizations separate per profile. Staple templates are shared.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workspaces.forEach { ws ->
                        val isActive = ws.id == activeWsId
                        val counts = workspaceCounts[ws.id] ?: WorkspaceCounts()
                        val swatch = workspaceSwatch(ws.colorIndex)
                        val badgeBg = if (isDark) swatch.darkBg else swatch.lightBg
                        val badgeFg = if (isDark) swatch.darkFg else swatch.lightFg

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(
                                    alpha = if (isDark) 0.42f else 0.55f
                                )
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSwitchWorkspace(ws.id) }
                                .testTag("settings_workspace_row_${ws.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeBg,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = workspaceIconForKey(ws.iconKey),
                                            contentDescription = null,
                                            tint = if (isDark) badgeFg else swatch.dotColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ws.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActive) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${counts.listCount} list${if (counts.listCount == 1) "" else "s"} · ${counts.noteCount} note${if (counts.noteCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingWorkspace = ws },
                                        modifier = Modifier.testTag("settings_edit_workspace_${ws.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${ws.name}",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (workspaces.size > 1) {
                                        IconButton(
                                            onClick = { deletingWorkspace = ws },
                                            modifier = Modifier.testTag("settings_delete_workspace_${ws.id}")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.DeleteOutline,
                                                contentDescription = "Delete ${ws.name}",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsDivider()
                SettingsActionRow(
                    title = "Add Account",
                    subtitle = "Create another separate workspace (e.g. Family, Travel)",
                    icon = Icons.Rounded.Add,
                    onClick = { showCreateWorkspaceDialog = true },
                    testTag = "setting_add_workspace"
                )
                if (workspaces.size > 1) {
                    SettingsDivider()
                    SettingsActionRow(
                        title = "Copy Settings from Profile",
                        subtitle = "Apply another profile's theme, layout, categories, and currency to ${activeWorkspace?.name ?: "this profile"}",
                        icon = AppIcons.ContentCopy,
                        onClick = { showCopySettingsDialog = true },
                        testTag = "setting_copy_profile_settings"
                    )
                }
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
                !isCloudSyncConfigured -> AppIcons.ErrorOutline
                cloudSyncState.status is CloudSyncStatus.Syncing -> AppIcons.CloudSync
                cloudSyncState.status is CloudSyncStatus.Error -> AppIcons.ErrorOutline
                else -> AppIcons.CloudDone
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
                icon = AppIcons.Logout,
                onClick = onSignOut,
                testTag = "setting_cloud_sign_out",
                isDestructive = true
            )
            SettingsDivider()
        } else if (isLocalAccount && isCloudSyncConfigured) {
            SettingsActionRow(
                title = "Cloud Sync",
                subtitle = "Local Account (stored on this device only)\nTap to sign in with Google",
                icon = AppIcons.CloudSync,
                onClick = onSyncNow,
                testTag = "setting_cloud_sync_status"
            )
            SettingsDivider()
            SettingsActionRow(
                title = "Switch Account",
                subtitle = "Return to sign-in screen to choose Google or Local",
                icon = AppIcons.Logout,
                onClick = onSignOut,
                testTag = "setting_switch_account"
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
                icon = if (isCloudSyncConfigured) AppIcons.CloudSync else AppIcons.ErrorOutline,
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
            icon = AppIcons.FolderOpen,
            onClick = onChooseBackupFolder,
            testTag = "setting_choose_backup_folder"
        )
        if (settings.autoBackupFolderUri.isNotBlank()) {
            SettingsDivider()
            SettingsActionRow(
                title = "Use Default Backup Folder",
                subtitle = "Reset back to Documents/Shop ticker/backups",
                icon = AppIcons.Restore,
                onClick = viewModel::clearAutoBackupFolder,
                testTag = "setting_reset_backup_folder"
            )
        }
        SettingsDivider()
        SettingsActionRow(
            title = "Save Backup Snapshot Now",
            subtitle = "Write an updated backup to your folder immediately",
            icon = AppIcons.Save,
            onClick = viewModel::runBackupSnapshotNow,
            testTag = "setting_backup_now"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Export Backup File (JSON)",
            subtitle = "Save all lists and items to Downloads or Drive",
            icon = AppIcons.Download,
            onClick = onExportBackup,
            testTag = "setting_export_json"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Restore from Backup File",
            subtitle = "Load lists from a previously exported JSON file",
            icon = AppIcons.Upload,
            onClick = onImportBackup,
            testTag = "setting_import_json"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Restore Latest Auto-Backup",
            subtitle = "Recover lists from your automatic on-device snapshot",
            icon = AppIcons.Restore,
            onClick = viewModel::restoreAutoBackup,
            testTag = "setting_restore_auto"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Reset All Settings to Defaults",
            subtitle = "Restore every preference back to factory defaults",
            icon = AppIcons.RestartAlt,
            onClick = onRequestResetSettings,
            testTag = "setting_reset_all"
        )
        SettingsDivider()
        SettingsActionRow(
            title = "Clear All Shopping Lists",
            subtitle = "Delete saved lists in ${activeWorkspace?.name ?: "this account"}",
            icon = AppIcons.DeleteForever,
            onClick = onRequestClearLists,
            testTag = "setting_clear_all_lists",
            isDestructive = true
        )
        }
    }

    if (showCreateWorkspaceDialog) {
        WorkspaceEditorDialog(
            existingWorkspace = null,
            defaultColorIndex = (workspaces.size + 1) % ShoppingCategory.customSwatches.size,
            onDismiss = { showCreateWorkspaceDialog = false },
            onSave = { name, iconKey, colorIndex ->
                showCreateWorkspaceDialog = false
                onCreateWorkspace(name, iconKey, colorIndex)
            }
        )
    }

    editingWorkspace?.let { target ->
        WorkspaceEditorDialog(
            existingWorkspace = target,
            defaultColorIndex = target.colorIndex,
            onDismiss = { editingWorkspace = null },
            onSave = { name, iconKey, colorIndex ->
                editingWorkspace = null
                onUpdateWorkspace(target.id, name, iconKey, colorIndex)
            }
        )
    }

    deletingWorkspace?.let { target ->
        DeleteWorkspaceDialog(
            workspace = target,
            counts = workspaceCounts[target.id] ?: WorkspaceCounts(),
            onDismiss = { deletingWorkspace = null },
            onConfirm = {
                deletingWorkspace = null
                onDeleteWorkspace(target.id)
            }
        )
    }

    if (showCopySettingsDialog) {
        val activeWsId = activeWorkspace?.id ?: settings.activeWorkspaceId
        val activeName = activeWorkspace?.name ?: "this profile"
        val sources = workspaces.filter { it.id != activeWsId }
        AlertDialog(
            onDismissRequest = { showCopySettingsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            title = { Text("Copy settings to $activeName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose a profile to copy its theme, colors, layout, parser defaults, currency, custom categories, and aisle order into \"$activeName\". Shopping lists stay untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    sources.forEach { source ->
                        val swatch = workspaceSwatch(source.colorIndex)
                        val badgeBg = if (isDark) swatch.darkBg else swatch.lightBg
                        val badgeFg = if (isDark) swatch.darkFg else swatch.lightFg
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showCopySettingsDialog = false
                                    viewModel.copySettingsFromWorkspace(source.id)
                                }
                                .testTag("copy_settings_source_${source.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeBg,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = workspaceIconForKey(source.iconKey),
                                            contentDescription = null,
                                            tint = if (isDark) badgeFg else swatch.dotColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap to copy customizations",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCopySettingsDialog = false }) {
                    Text("Cancel")
                }
            }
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
    val isTestChannel = AppUpdateManager.isTestBuild()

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
                        color = if (isTestChannel) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.SystemUpdate,
                            contentDescription = null,
                            tint = if (isTestChannel) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isTestChannel) "Shop Ticker Test" else "Shop Ticker",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isTestChannel) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.testTag("test_channel_badge")
                                ) {
                                    Text(
                                        text = "Pre-release",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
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
                        text = if (isTestChannel) {
                            "Checks GitHub pre-releases for newer test builds."
                        } else {
                            "Check for a newer version of Shop Ticker."
                        },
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
                            text = if (isTestChannel) {
                                "Checking GitHub pre-releases..."
                            } else {
                                "Checking for updates..."
                            },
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Text(
                                        text = "Update ${release.tagName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (release.isPreRelease) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = "Pre-release",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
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
                                                imageVector = AppIcons.InstallMobile,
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
                                                imageVector = AppIcons.Download,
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
                                                AppIcons.Download
                                            } else {
                                                AppIcons.OpenInNew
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
                                text = if (isTestChannel) {
                                    "You are on the latest test build already"
                                } else {
                                    "You are on the latest version already"
                                },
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
                                        imageVector = AppIcons.OpenInNew,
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
