package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.UpdateCheckState
import com.example.data.UpdateDownloadState
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import com.example.domain.DayNameFormatter
import com.example.domain.formatQuantity
import com.example.ui.CloudSyncStatus
import com.example.ui.CloudSyncUiState
import com.example.ui.SettingsViewModel
import com.example.ui.components.AisleOrderDialog
import com.example.ui.components.CustomCategoriesDialog
import com.example.ui.components.MathConfirmWarningDialog
import com.example.ui.components.SettingsCategoryNavCard
import com.example.ui.components.TrashBinSheet
import com.example.ui.components.TrashTab
import com.example.ui.theme.AppIcons

enum class SettingsCategoryPage(val title: String) {
    APPEARANCE("Appearance & Typography"),
    COLORS("Colors & Card Visuals"),
    LISTS("Lists, Naming & Home Layout"),
    PARSER("Text Parser & Quantities"),
    SHOPPING("Shopping & Item Behavior"),
    BACKUP("Cloud Sync & Backup"),
    UPDATES("App Updates")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupStatus: BackupStatus,
    statusMessage: String?,
    viewModel: SettingsViewModel,
    onChooseBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onBack: () -> Unit,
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
    onCreateWorkspace: (String, String, Int) -> Unit = { _, _, _ -> },
    onUpdateWorkspace: (String, String, String, Int) -> Unit = { _, _, _, _ -> },
    onDeleteWorkspace: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val trashedLists by viewModel.trashedLists.collectAsStateWithLifecycle()
    val trashedNotes by viewModel.trashedNotes.collectAsStateWithLifecycle()
    var selectedCategory by rememberSaveable { mutableStateOf<SettingsCategoryPage?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var showClearListsDialog by remember { mutableStateOf(false) }
    var showCustomCategoriesDialog by remember { mutableStateOf(false) }
    var showAisleOrderDialog by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var prefixInput by remember(settings.listNamePrefix) {
        mutableStateOf(settings.listNamePrefix)
    }

    BackHandler(enabled = selectedCategory != null) {
        selectedCategory = null
    }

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
        "color", "random", "subtle", "tint", "intensity", "border", "preview", "chip", "progress",
        "refresh", "rate", "hz", "fps", "60", "90", "120", "display", "smooth"
    )
    val listsVisible = matches(
        "list", "day", "name", "date", "format", "prefix", "timestamp", "time", "layout",
        "grid", "column", "sort", "order"
    )
    val parserVisible = matches(
        "parse", "parser", "text", "quantity", "unit", "default", "currency", "price", "budget",
        "money", "symbol", "trailing", "number", "space", "bullet", "category", "infer", "copy", "clipboard"
    )
    val shoppingVisible = matches(
        "shopping", "item", "category", "categories", "custom", "aisle", "route", "tag", "filter",
        "group", "sort", "tick", "ticked", "collapse", "strikethrough", "haptic", "vibration",
        "swipe", "delete", "confirm"
    )
    val backupVisible = matches(
        "backup", "cloud", "sync", "account", "accounts", "workspace", "workspaces", "work", "home",
        "profile", "switch", "google", "sign out", "logout", "auto", "daily",
        "everyday", "export", "import", "restore", "json", "storage", "reset", "clear", "delete"
    )
    val trashVisible = matches(
        "trash", "bin", "deleted", "restore", "recover", "empty", "list", "lists", "note", "notes"
    )
    val updatesVisible = matches(
        "update", "updates", "version", "github", "release", "releases", "apk", "download", "check"
    )

    val anySectionVisible = appearanceVisible || colorsVisible || listsVisible ||
        parserVisible || shoppingVisible || backupVisible || trashVisible || updatesVisible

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
                            onClick = {
                                if (selectedCategory != null) {
                                    selectedCategory = null
                                } else {
                                    onBack()
                                }
                            },
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd)
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = selectedCategory?.title ?: stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val wsName = activeWorkspace?.name?.takeIf { it.isNotBlank() }
                            if (wsName != null && selectedCategory != SettingsCategoryPage.UPDATES) {
                                Text(
                                    text = "Profile: $wsName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        val enteringDetail = targetState != null
                        if (enteringDetail) {
                            (slideInHorizontally(tween(200)) { it / 6 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(180)) { -it / 10 } + fadeOut(tween(130)))
                        } else {
                            (slideInHorizontally(tween(200)) { -it / 6 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(180)) { it / 10 } + fadeOut(tween(130)))
                        }
                    },
                    label = "settings_category_transition",
                    modifier = Modifier.fillMaxSize()
                ) { activeCategory ->
                    if (activeCategory == null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 36.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                                    .align(Alignment.TopCenter)
                                    .testTag("settings_categories_list")
                            ) {
                            item(key = "search_bar") {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search settings (theme, parser, backup...)") },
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
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_search_input")
                                )
                            }

                            if (!anySectionVisible) {
                                item(key = "empty_search") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 48.dp, horizontal = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = "No matching settings",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Try \"theme\", \"unit\", \"trash\", or \"backup\".",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (appearanceVisible) {
                                item(key = "nav_appearance") {
                                    val accentLabel = if (
                                        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                    ) {
                                        "Dynamic"
                                    } else {
                                        settings.accentPalette.label
                                    }
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.APPEARANCE.title,
                                        icon = AppIcons.Palette,
                                        summary = "${settings.themeMode.label} · $accentLabel · ${settings.fontScale.label} · ${settings.cardDensity.label}",
                                        onClick = { selectedCategory = SettingsCategoryPage.APPEARANCE },
                                        testTag = "settings_header_appearance"
                                    )
                                }
                            }

                            if (colorsVisible) {
                                item(key = "nav_colors") {
                                    val visualFlags = listOfNotNull(
                                        "Borders".takeIf { settings.showCardBorders },
                                        "Chips".takeIf { settings.showPreviewChips },
                                        "Progress".takeIf { settings.showProgressBars }
                                    ).joinToString(" · ").ifEmpty { "Minimal cards" }
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.COLORS.title,
                                        icon = AppIcons.AutoAwesome,
                                        summary = "${settings.tintIntensity.label} tint · ${settings.refreshRatePreference.label} · $visualFlags",
                                        onClick = { selectedCategory = SettingsCategoryPage.COLORS },
                                        testTag = "settings_header_colors"
                                    )
                                }
                            }

                            if (listsVisible) {
                                item(key = "nav_lists") {
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.LISTS.title,
                                        icon = AppIcons.CalendarToday,
                                        summary = "${settings.homeLayoutMode.label} · Sort: ${settings.listSortOrder.label}",
                                        onClick = { selectedCategory = SettingsCategoryPage.LISTS },
                                        testTag = "settings_header_lists"
                                    )
                                }
                            }

                            if (parserVisible) {
                                item(key = "nav_parser") {
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.PARSER.title,
                                        icon = AppIcons.FormatListBulleted,
                                        summary = "Default ${formatQuantity(settings.defaultQuantity)} ${settings.defaultUnit} · ${settings.currencySymbol} · ${if (settings.autoInferCategory) "Auto-category" else "Manual"}",
                                        onClick = { selectedCategory = SettingsCategoryPage.PARSER },
                                        testTag = "settings_header_parser"
                                    )
                                }
                            }

                            if (shoppingVisible) {
                                item(key = "nav_shopping") {
                                    val customCount = settings.customCategories.size
                                    val aisleSuffix = if (settings.categoryOrder.isNotEmpty()) " · Custom aisles" else ""
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.SHOPPING.title,
                                        icon = AppIcons.Checklist,
                                        summary = "Sort: ${settings.itemSortOrder.label} · $customCount custom categor${if (customCount == 1) "y" else "ies"}$aisleSuffix",
                                        onClick = { selectedCategory = SettingsCategoryPage.SHOPPING },
                                        testTag = "settings_header_shopping"
                                    )
                                }
                            }

                            if (backupVisible) {
                                item(key = "nav_backup") {
                                    val cloudSummary = when (cloudSyncState.status) {
                                        is CloudSyncStatus.Syncing -> "Syncing..."
                                        is CloudSyncStatus.Error -> "Sync issue"
                                        is CloudSyncStatus.Synced -> if (cloudSyncState.lastSyncedAtMs != null) {
                                            "Cloud synced · ${DayNameFormatter.formatBackupTime(cloudSyncState.lastSyncedAtMs)}"
                                        } else {
                                            "Cloud synced"
                                        }
                                        is CloudSyncStatus.Idle -> if (cloudSyncState.lastSyncedAtMs != null) {
                                            "Cloud sync · ${DayNameFormatter.formatBackupTime(cloudSyncState.lastSyncedAtMs)}"
                                        } else {
                                            "Cloud sync ready"
                                        }
                                    }
                                    val baseSummary = when {
                                        !isCloudSyncConfigured -> "Local account · Cloud Sync setup needed"
                                        !userEmail.isNullOrBlank() -> cloudSummary
                                        isLocalAccount -> "Local account · Sign in with Google for Cloud Sync"
                                        settings.autoBackupEnabled -> "Sign in for Cloud Sync · Auto-backup on"
                                        else -> "Sign in for Cloud Sync"
                                    }
                                    val workspacePrefix = activeWorkspace?.name?.takeIf { it.isNotBlank() }
                                        ?.let { "$it active · " }
                                        .orEmpty()
                                    val backupSummary = "$workspacePrefix$baseSummary"
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.BACKUP.title,
                                        icon = AppIcons.Backup,
                                        summary = backupSummary,
                                        onClick = { selectedCategory = SettingsCategoryPage.BACKUP },
                                        testTag = "settings_header_backup"
                                    )
                                }
                            }

                            if (trashVisible) {
                                item(key = "nav_trash") {
                                    val totalTrashCount = trashedLists.size + trashedNotes.size
                                    val trashSummary = if (totalTrashCount == 0) {
                                        "No deleted lists or notes"
                                    } else {
                                        buildList {
                                            if (trashedLists.isNotEmpty()) {
                                                add("${trashedLists.size} list${if (trashedLists.size == 1) "" else "s"}")
                                            }
                                            if (trashedNotes.isNotEmpty()) {
                                                add("${trashedNotes.size} note${if (trashedNotes.size == 1) "" else "s"}")
                                            }
                                        }.joinToString(" · ") + " · Tap to restore or empty"
                                    }
                                    SettingsCategoryNavCard(
                                        title = "Trash Bin",
                                        icon = AppIcons.RestoreFromTrash,
                                        summary = trashSummary,
                                        badgeCount = totalTrashCount,
                                        onClick = { showTrashSheet = true },
                                        testTag = "open_trash_button"
                                    )
                                }
                            }

                            if (updatesVisible) {
                                item(key = "nav_updates") {
                                    val isTestChannel = com.example.data.AppUpdateManager.isTestBuild()
                                    val updateSummary = when (val dl = updateDownloadState) {
                                        is UpdateDownloadState.Downloading -> {
                                            val pct = dl.progress?.let { "${(it * 100).toInt()}%" }
                                            if (pct != null) "Downloading update · $pct" else "Downloading update..."
                                        }
                                        is UpdateDownloadState.ReadyToInstall -> "Ready to install"
                                        else -> when (val state = updateState) {
                                            is UpdateCheckState.UpdateAvailable -> "Update available · ${state.release.tagName}"
                                            is UpdateCheckState.UpToDate -> if (isTestChannel) {
                                                "Pre-release up to date · v${BuildConfig.VERSION_NAME}"
                                            } else {
                                                "Up to date · v${BuildConfig.VERSION_NAME}"
                                            }
                                            else -> if (isTestChannel) {
                                                "Test pre-release channel · v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                                            } else {
                                                "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                                            }
                                        }
                                    }
                                    SettingsCategoryNavCard(
                                        title = SettingsCategoryPage.UPDATES.title,
                                        icon = AppIcons.SystemUpdate,
                                        summary = updateSummary,
                                        onClick = { selectedCategory = SettingsCategoryPage.UPDATES },
                                        testTag = "settings_header_updates"
                                    )
                                }
                            }
                        }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 36.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                                    .align(Alignment.TopCenter)
                            ) {
                                item(key = "category_${activeCategory.name}") {
                                    when (activeCategory) {
                                        SettingsCategoryPage.APPEARANCE -> AppearanceSettingsPageContent(
                                            settings = settings,
                                            viewModel = viewModel
                                        )

                                        SettingsCategoryPage.COLORS -> ColorsSettingsPageContent(
                                            settings = settings,
                                            viewModel = viewModel
                                        )

                                        SettingsCategoryPage.LISTS -> ListsSettingsPageContent(
                                            settings = settings,
                                            prefixInput = prefixInput,
                                            onPrefixChange = { prefixInput = it },
                                            viewModel = viewModel
                                        )

                                        SettingsCategoryPage.PARSER -> ParserSettingsPageContent(
                                            settings = settings,
                                            viewModel = viewModel
                                        )

                                        SettingsCategoryPage.SHOPPING -> ShoppingSettingsPageContent(
                                            settings = settings,
                                            viewModel = viewModel,
                                            onOpenCustomCategories = { showCustomCategoriesDialog = true },
                                            onOpenAisleOrder = { showAisleOrderDialog = true }
                                        )

                                        SettingsCategoryPage.BACKUP -> BackupSettingsPageContent(
                                            settings = settings,
                                            backupStatus = backupStatus,
                                            viewModel = viewModel,
                                            onChooseBackupFolder = onChooseBackupFolder,
                                            onExportBackup = onExportBackup,
                                            onImportBackup = onImportBackup,
                                            onRequestResetSettings = { showResetDialog = true },
                                            onRequestClearLists = { showClearListsDialog = true },
                                            cloudSyncState = cloudSyncState,
                                            userEmail = userEmail,
                                            userDisplayName = userDisplayName,
                                            onSyncNow = onSyncNow,
                                            onSignOut = onSignOut,
                                            isLocalAccount = isLocalAccount,
                                            isCloudSyncConfigured = isCloudSyncConfigured,
                                            workspaces = workspaces,
                                            activeWorkspace = activeWorkspace,
                                            workspaceCounts = workspaceCounts,
                                            onSwitchWorkspace = onSwitchWorkspace,
                                            onCreateWorkspace = onCreateWorkspace,
                                            onUpdateWorkspace = onUpdateWorkspace,
                                            onDeleteWorkspace = onDeleteWorkspace
                                        )

                                        SettingsCategoryPage.UPDATES -> UpdatesSettingsPageContent(
                                            updateState = updateState,
                                            downloadState = updateDownloadState,
                                            onCheckForUpdates = { viewModel.checkForUpdates(context) },
                                            onDownloadUpdate = { release ->
                                                viewModel.startUpdateDownload(context, release)
                                            },
                                            onCancelDownload = viewModel::cancelUpdateDownload,
                                            onInstallUpdate = { viewModel.installDownloadedUpdate(context) },
                                            onOpenExternalUrl = ::openExternalUrl
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }

    if (showResetDialog) {
        val activeWsName = activeWorkspace?.name?.takeIf { it.isNotBlank() }
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            title = {
                Text(
                    if (activeWsName != null) "Reset $activeWsName settings?" else "Reset all settings?"
                )
            },
            text = {
                Text(
                    if (activeWsName != null) {
                        "This restores theme, parser, layout, custom categories, and behavior settings to defaults for \"$activeWsName\" only. Other profiles and your shopping lists stay untouched."
                    } else {
                        "This restores theme, parser, layout, and behavior settings to their defaults without deleting your shopping lists."
                    }
                )
            },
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
        val activeWsName = activeWorkspace?.name
        MathConfirmWarningDialog(
            title = if (!activeWsName.isNullOrBlank()) {
                "Delete lists in $activeWsName?"
            } else {
                "Delete all shopping lists?"
            },
            message = if (!activeWsName.isNullOrBlank()) {
                "Every saved shopping list and item in \"$activeWsName\" will be permanently removed from device storage. Other accounts and shared templates stay untouched."
            } else {
                "Every saved shopping list and item will be permanently removed from device storage. This action cannot be undone."
            },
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

    if (showAisleOrderDialog) {
        AisleOrderDialog(
            customCategories = settings.customCategories,
            currentOrder = settings.categoryOrder,
            onSaveOrder = viewModel::setCategoryOrder,
            onResetOrder = viewModel::resetCategoryOrder,
            onDismiss = { showAisleOrderDialog = false }
        )
    }

    if (showTrashSheet) {
        val initialTab = if (trashedLists.isEmpty() && trashedNotes.isNotEmpty()) {
            TrashTab.NOTES
        } else {
            TrashTab.LISTS
        }
        TrashBinSheet(
            trashedLists = trashedLists,
            trashedNotes = trashedNotes,
            initialTab = initialTab,
            onRestoreList = viewModel::restoreListFromTrash,
            onPermanentlyDeleteList = viewModel::permanentlyDeleteList,
            onEmptyTrash = viewModel::emptyTrash,
            onRestoreNote = viewModel::restoreNoteFromTrash,
            onPermanentlyDeleteNote = viewModel::permanentlyDeleteNote,
            onEmptyNotesTrash = viewModel::emptyNotesTrash,
            onDismiss = { showTrashSheet = false }
        )
    }
}
