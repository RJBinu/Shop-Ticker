package com.example.ui.screens

import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.AccentPalette
import com.example.data.AppSettings
import com.example.data.AppUpdateManager
import com.example.data.BackupStatus
import com.example.data.CardCornerStyle
import com.example.data.CardDensity
import com.example.data.DayFormatStyle
import com.example.data.FontScaleOption
import com.example.data.HomeLayoutMode
import com.example.data.ItemSortOrder
import com.example.data.ListSortOrder
import com.example.data.ThemeMode
import com.example.data.TintIntensity
import com.example.data.UpdateCheckState
import com.example.domain.DayNameFormatter
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.ui.SettingsViewModel
import com.example.ui.components.CustomCategoriesDialog
import com.example.ui.components.MathConfirmWarningDialog
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsChoiceRow
import com.example.ui.components.SettingsDivider
import com.example.ui.components.SettingsSectionCard
import com.example.ui.components.SettingsSwitchRow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupStatus: BackupStatus,
    statusMessage: String?,
    viewModel: SettingsViewModel,
    onChooseBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearListsDialog by remember { mutableStateOf(false) }
    var showCustomCategoriesDialog by remember { mutableStateOf(false) }
    var prefixInput by remember(settings.listNamePrefix) {
        mutableStateOf(settings.listNamePrefix)
    }
    var hasQueuedApkDownload by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            viewModel.clearStatusMessage()
        }
    }

    fun matches(vararg keywords: String): Boolean {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            viewModel.notifyStatus("Could not open browser for $url")
        }
    }

    val appearanceVisible = matches(
        "appearance", "theme", "dark", "light", "system", "dynamic", "color",
        "accent", "palette", "font", "text", "size", "density", "compact", "corner", "radius"
    )
    val colorsVisible = matches(
        "color", "random", "subtle", "tint", "intensity", "border", "preview", "chip", "progress"
    )
    val listsVisible = matches(
        "list", "day", "name", "date", "format", "prefix", "timestamp", "time", "layout",
        "grid", "column", "sort", "order"
    )
    val parserVisible = matches(
        "parse", "parser", "text", "quantity", "unit", "default", "trailing", "number",
        "space", "bullet", "category", "infer", "copy", "clipboard"
    )
    val shoppingVisible = matches(
        "shopping", "item", "category", "categories", "custom", "tag", "filter", "group",
        "sort", "tick", "ticked", "collapse", "strikethrough", "haptic", "vibration",
        "swipe", "delete", "confirm"
    )
    val backupVisible = matches(
        "backup", "auto", "daily", "everyday", "export", "import", "restore", "json", "storage", "reset", "clear", "delete"
    )
    val updatesVisible = matches(
        "update", "updates", "version", "github", "release", "releases", "apk", "download", "check"
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 36.dp
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter)
            ) {
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search any setting (theme, parser, swipe, backup...)") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input")
                    )
                }

                if (appearanceVisible) {
                    item(key = "section_appearance") {
                        SettingsSectionCard(
                            title = "Appearance & Typography",
                            icon = Icons.Rounded.Palette
                        ) {
                            SettingsChoiceRow(
                                title = "Theme Mode",
                                subtitle = "System, Light, Dark, or pitch-black AMOLED",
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
                }

                if (colorsVisible) {
                    item(key = "section_colors") {
                        SettingsSectionCard(
                            title = "Colors & Card Visuals",
                            icon = Icons.Rounded.AutoAwesome
                        ) {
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
                        }
                    }
                }

                if (listsVisible) {
                    item(key = "section_lists") {
                        SettingsSectionCard(
                            title = "Lists, Naming & Home Layout",
                            icon = Icons.Rounded.CalendarToday
                        ) {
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
                                            prefixInput = it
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
                }

                if (parserVisible) {
                    item(key = "section_parser") {
                        SettingsSectionCard(
                            title = "Text Parser & Quantities",
                            icon = Icons.AutoMirrored.Rounded.FormatListBulleted
                        ) {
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
                }

                if (shoppingVisible) {
                    item(key = "section_shopping") {
                        SettingsSectionCard(
                            title = "Shopping & Item Behavior",
                            icon = Icons.Rounded.Checklist
                        ) {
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
                                onClick = { showCustomCategoriesDialog = true },
                                testTag = "setting_custom_categories"
                            )
                        }
                    }
                }

                if (backupVisible) {
                    item(key = "section_backup") {
                        val backupSubtitle = if (backupStatus.lastBackupTimestamp != null) {
                            "Once everyday • Last: ${DayNameFormatter.formatBackupTime(backupStatus.lastBackupTimestamp)} (${backupStatus.listCount} lists)"
                        } else {
                            "Automatically save a JSON snapshot once everyday"
                        }

                        SettingsSectionCard(
                            title = "Backup, Storage & Maintenance",
                            icon = Icons.Rounded.Backup
                        ) {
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
                                onClick = { showResetDialog = true },
                                testTag = "setting_reset_all"
                            )
                            SettingsDivider()
                            SettingsActionRow(
                                title = "Clear All Shopping Lists",
                                subtitle = "Delete all saved lists from this device",
                                icon = Icons.Rounded.DeleteForever,
                                onClick = { showClearListsDialog = true },
                                testTag = "setting_clear_all_lists",
                                isDestructive = true
                            )
                        }
                    }
                }

                if (updatesVisible) {
                    item(key = "section_updates") {
                        SettingsSectionCard(
                            title = "App Updates",
                            icon = Icons.Rounded.SystemUpdate
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Installed Version",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            hasQueuedApkDownload = false
                                            viewModel.checkForUpdates()
                                        },
                                        enabled = updateState !is UpdateCheckState.Checking,
                                        modifier = Modifier.testTag("check_update_button")
                                    ) {
                                        if (updateState is UpdateCheckState.Checking) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary,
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
                                            Text("Check Update")
                                        }
                                    }
                                }

                                when (val state = updateState) {
                                    UpdateCheckState.Idle -> {
                                        Text(
                                            text = "Tap Check Update to look for newer APK releases on GitHub.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    UpdateCheckState.Checking -> {
                                        Text(
                                            text = "Checking GitHub Releases for a newer version...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    is UpdateCheckState.UpdateAvailable -> {
                                        val release = state.release
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Update available: ${release.tagName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                val assetSummary = buildString {
                                                    append("Current: v${state.currentVersion}")
                                                    if (!release.apkFileName.isNullOrBlank()) {
                                                        append(" · ${release.apkFileName}")
                                                    }
                                                    release.apkSizeBytes?.let { bytes ->
                                                        append(" (${AppUpdateManager.formatByteSize(bytes)})")
                                                    }
                                                }
                                                Text(
                                                    text = assetSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                if (release.releaseNotes.isNotBlank()) {
                                                    Text(
                                                        text = release.releaseNotes,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 4,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            val url = release.apkDownloadUrl
                                                            if (url != null) {
                                                                val fileName = release.apkFileName
                                                                    ?: "shopticker-${release.tagName}.apk"
                                                                AppUpdateManager.enqueueApkDownload(
                                                                    context = context,
                                                                    downloadUrl = url,
                                                                    fileName = fileName
                                                                ).onSuccess {
                                                                    hasQueuedApkDownload = true
                                                                    viewModel.notifyStatus(
                                                                        "Downloading $fileName to Downloads"
                                                                    )
                                                                }.onFailure {
                                                                    openExternalUrl(url)
                                                                }
                                                            } else {
                                                                openExternalUrl(release.releasePageUrl)
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("download_update_apk_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Download,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            if (release.apkDownloadUrl != null) {
                                                                "Download in App"
                                                            } else {
                                                                "Download Release"
                                                            }
                                                        )
                                                    }

                                                    OutlinedButton(
                                                        onClick = { openExternalUrl(release.releasePageUrl) },
                                                        modifier = Modifier.testTag("open_github_release_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(17.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("GitHub Releases")
                                                    }

                                                    if (hasQueuedApkDownload) {
                                                        TextButton(
                                                            onClick = {
                                                                runCatching {
                                                                    context.startActivity(
                                                                        Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
                                                                    )
                                                                }
                                                            },
                                                            modifier = Modifier.testTag("open_downloads_button")
                                                        ) {
                                                            Text("Open Downloads")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    is UpdateCheckState.UpToDate -> {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = "Up to date (latest: ${state.latestVersion})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                                TextButton(
                                                    onClick = { openExternalUrl(state.releasePageUrl) },
                                                    modifier = Modifier.testTag("open_github_release_button")
                                                ) {
                                                    Text("GitHub")
                                                }
                                            }
                                        }
                                    }

                                    is UpdateCheckState.Error -> {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = state.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                                state.releasePageUrl?.let { url ->
                                                    TextButton(
                                                        onClick = { openExternalUrl(url) },
                                                        modifier = Modifier.testTag("open_github_release_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Open GitHub Releases")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all settings?") },
            text = { Text("This restores theme, parser, layout, and behavior settings to their defaults without deleting your shopping lists.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetAllSettings()
                    },
                    modifier = Modifier.testTag("confirm_reset_settings")
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearListsDialog) {
        MathConfirmWarningDialog(
            title = "Delete all shopping lists?",
            message = "Every saved shopping list and item will be permanently removed from device storage. This action cannot be undone.",
            confirmLabel = "Delete All",
            confirmTestTag = "confirm_clear_all_lists",
            onDismiss = { showClearListsDialog = false },
            onConfirm = {
                showClearListsDialog = false
                viewModel.clearAllLists()
            }
        )
    }

    if (showCustomCategoriesDialog) {
        CustomCategoriesDialog(
            customCategories = settings.customCategories,
            onAddCategory = viewModel::addCustomCategory,
            onUpdateCategory = viewModel::updateCustomCategory,
            onDeleteCategory = viewModel::deleteCustomCategory,
            onDismiss = { showCustomCategoriesDialog = false }
        )
    }
}
