package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.BackupStatus
import com.example.data.CardDensity
import com.example.data.HomeLayoutMode
import com.example.data.NoteEntity
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.data.ThemeMode
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.AuditViewMode
import com.example.domain.DayNameFormatter
import com.example.domain.ItemSuggestion
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.AuditUiState
import com.example.ui.components.AccountSwitcherIconButton
import com.example.ui.components.AccountSwitcherSheet
import com.example.ui.components.BackupSheet
import com.example.ui.components.ItemQuantityDialog
import com.example.ui.components.MathConfirmWarningDialog
import com.example.ui.components.MergeListsDialog
import com.example.ui.components.PasteListSheet
import com.example.ui.components.SaveTemplateNameDialog
import com.example.ui.components.StapleTemplatesSheet
import com.example.ui.components.TrashBinSheet
import com.example.ui.components.TrashTab
import com.example.ui.theme.SubtlePalette
import kotlinx.coroutines.launch
import com.example.ui.theme.AppIcons

private val HomeCountBadgeShape = RoundedCornerShape(12.dp)
private val HomePreviewChipShape = RoundedCornerShape(8.dp)

enum class HomeTab {
    LISTS,
    AUDIT,
    NOTES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lists: List<ShoppingListWithItems>,
    totalListCount: Int,
    searchQuery: String,
    settings: AppSettings,
    backupStatus: BackupStatus,
    suggestedDayTitle: String,
    statusMessage: String?,
    pendingSharedText: String?,
    auditUiState: AuditUiState,
    notes: List<NoteEntity>,
    totalNotesCount: Int,
    notesSearchQuery: String,
    templates: List<StapleTemplateWithItems> = emptyList(),
    itemSuggestions: List<ItemSuggestion> = emptyList(),
    trashedLists: List<ShoppingListWithItems> = emptyList(),
    trashedNotes: List<NoteEntity> = emptyList(),
    onClearPendingSharedText: () -> Unit,
    onRefreshSuggestedTitle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCreateFromText: (rawText: String, title: String?) -> Unit,
    onCreateEmptyList: () -> Unit,
    onCreateListFromTemplate: (Long) -> Unit = {},
    onSaveListAsTemplate: (Long, String?) -> Unit = { _, _ -> },
    onCreateEmptyTemplate: (String, (Long) -> Unit) -> Unit = { _, _ -> },
    onRenameTemplate: (Long, String) -> Unit = { _, _ -> },
    onDeleteTemplate: (Long) -> Unit = {},
    onAddTemplateItem: (Long, String, Double?, String?, String?, String) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateTemplateItemDetails: (StapleTemplateItemEntity, String, Double, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteTemplateItem: (Long, Long) -> Unit = { _, _ -> },
    onOpenList: (Long) -> Unit,
    onRenameList: (Long, String) -> Unit,
    onToggleListPinned: (Long, Boolean) -> Unit,
    onUpdateItemDetails: (ShoppingItemEntity, String, Double, String, String, String) -> Unit,
    onAddCustomCategory: (String, Int, (String) -> Unit) -> Unit,
    onDeleteList: (ShoppingListWithItems) -> Unit,
    onRestoreDeletedList: (ShoppingListWithItems) -> Unit,
    onRestoreListFromTrash: (ShoppingListWithItems) -> Unit = {},
    onPermanentlyDeleteList: (ShoppingListWithItems) -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    onDuplicateList: (ShoppingListWithItems) -> Unit = {},
    onMoveUncheckedToNewList: (ShoppingListWithItems) -> Unit = {},
    onMergeLists: (ShoppingListWithItems, ShoppingListWithItems, Boolean) -> Unit = { _, _, _ -> },
    onChooseBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRestoreAutoBackup: () -> Unit,
    onRetryAutoBackup: () -> Unit = {},
    onSelectAuditPeriod: (AuditPeriod) -> Unit,
    onStepAuditPeriod: (Int) -> Unit,
    onSelectAuditViewMode: (AuditViewMode) -> Unit,
    onSelectAuditSortField: (AuditSortField) -> Unit,
    onToggleAuditSortDirection: () -> Unit,
    onAuditSearchQueryChange: (String) -> Unit,
    onSelectAuditCategoryFilter: (String?) -> Unit,
    onSelectAuditUnitFilter: (String?) -> Unit,
    onSelectAuditListFilter: (String?) -> Unit,
    onClearAuditFilters: () -> Unit,
    onDeleteAuditRecord: (Long) -> Unit,
    onClearAuditHistory: () -> Unit,
    onOpenReceiptScanner: () -> Unit = {},
    auditTargetLists: List<ShoppingListWithItems> = emptyList(),
    onAddAuditItemToList: (targetListId: Long?, name: String, quantity: Double, unit: String, category: String) -> Unit = { _, _, _, _, _ -> },
    onNotesSearchQueryChange: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onCreateListFromNote: (NoteEntity) -> Unit = {},
    onDeleteNote: (NoteEntity) -> Unit,
    onRestoreNote: (NoteEntity) -> Unit,
    onRestoreNoteFromTrash: (NoteEntity) -> Unit = {},
    onPermanentlyDeleteNote: (NoteEntity) -> Unit = {},
    onEmptyNotesTrash: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onClearStatusMessage: () -> Unit,
    workspaces: List<WorkspaceEntity> = emptyList(),
    activeWorkspace: WorkspaceEntity? = null,
    workspaceCounts: Map<String, WorkspaceCounts> = emptyMap(),
    onSwitchWorkspace: (String) -> Unit = {},
    onCreateWorkspace: (name: String, iconKey: String, colorIndex: Int) -> Unit = { _, _, _ -> },
    onUpdateWorkspace: (workspaceId: String, name: String, iconKey: String, colorIndex: Int) -> Unit = { _, _, _, _ -> },
    onDeleteWorkspace: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(HomeTab.LISTS) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var showPasteSheet by remember { mutableStateOf(false) }
    var pasteInitialText by remember { mutableStateOf("") }
    var showBackupSheet by remember { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var trashInitialTab by remember { mutableStateOf(TrashTab.LISTS) }
    var showClearAuditDialog by remember { mutableStateOf(false) }
    var renamingTarget by remember { mutableStateOf<ShoppingListWithItems?>(null) }
    var savingTemplateTarget by remember { mutableStateOf<ShoppingListWithItems?>(null) }
    var mergingSourceTarget by remember { mutableStateOf<ShoppingListWithItems?>(null) }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }

    BackHandler(enabled = fabMenuExpanded && activeTab == HomeTab.LISTS) {
        fabMenuExpanded = false
    }

    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
    }

    val parserOptions = remember(
        settings.defaultUnit,
        settings.defaultQuantity,
        settings.trailingNumberAsQuantity,
        settings.stripBulletsAndNumbers
    ) {
        ParserOptions(
            defaultUnit = settings.defaultUnit,
            defaultQuantity = settings.defaultQuantity,
            trailingNumberAsQuantity = settings.trailingNumberAsQuantity,
            stripBulletsAndNumbers = settings.stripBulletsAndNumbers
        )
    }

    LaunchedEffect(pendingSharedText) {
        if (!pendingSharedText.isNullOrBlank()) {
            activeTab = HomeTab.LISTS
            onRefreshSuggestedTitle()
            pasteInitialText = pendingSharedText
            showPasteSheet = true
            onClearPendingSharedText()
        }
    }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    val todayLabel = remember(settings.dayFormatStyle, settings.listNamePrefix) {
        DayNameFormatter.baseNameForTimestamp(
            timestampMillis = System.currentTimeMillis(),
            style = settings.dayFormatStyle,
            prefix = settings.listNamePrefix
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val titleLineHeight = MaterialTheme.typography.titleLarge.lineHeight
                        val subtitleLineHeight = MaterialTheme.typography.bodySmall.lineHeight
                        val headerIconSize = with(LocalDensity.current) {
                            val titlePx = if (titleLineHeight.isSp) titleLineHeight.toPx() else 26.dp.toPx()
                            val subtitlePx = if (subtitleLineHeight.isSp) subtitleLineHeight.toPx() else 16.dp.toPx()
                            (titlePx + subtitlePx).toDp()
                        }.coerceIn(36.dp, 52.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(headerIconSize)
                        ) {
                            when (activeTab) {
                                HomeTab.LISTS -> Icon(
                                    painter = painterResource(R.drawable.ic_shop_ticker_bw),
                                    contentDescription = stringResource(R.string.app_name),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(headerIconSize)
                                        .scale(1.25f)
                                )

                                HomeTab.AUDIT -> Icon(
                                    imageVector = AppIcons.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(headerIconSize)
                                )

                                HomeTab.NOTES -> Icon(
                                    painter = painterResource(R.drawable.ic_clipboard_pen),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(headerIconSize)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = when (activeTab) {
                                    HomeTab.LISTS -> stringResource(R.string.lists_title)
                                    HomeTab.AUDIT -> stringResource(R.string.audit_title)
                                    HomeTab.NOTES -> stringResource(R.string.notes_title)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (activeTab) {
                                    HomeTab.LISTS -> todayLabel
                                    HomeTab.AUDIT -> "${auditUiState.analytics.totalEntries} shopped · ${auditUiState.analytics.uniqueItemCount} unique items"
                                    HomeTab.NOTES -> "$totalNotesCount note${if (totalNotesCount == 1) "" else "s"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    AccountSwitcherIconButton(
                        activeWorkspace = activeWorkspace,
                        isDark = isDark,
                        onClick = {
                            fabMenuExpanded = false
                            showWorkspaceSheet = true
                        }
                    )
                    if (activeTab == HomeTab.AUDIT) {
                        IconButton(
                            onClick = onOpenReceiptScanner,
                            modifier = Modifier.testTag("scan_receipt_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.DocumentScanner,
                                contentDescription = "Scan receipt",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (auditUiState.totalAllTimeCount > 0) {
                            IconButton(
                                onClick = { showClearAuditDialog = true },
                                modifier = Modifier.testTag("audit_clear_all_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.DeleteSweep,
                                    contentDescription = "Clear audit history",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else {
                        BackupHeaderIconButton(
                            settings = settings,
                            backupStatus = backupStatus,
                            isDark = isDark,
                            onClick = { showBackupSheet = true }
                        )
                        if (activeTab == HomeTab.LISTS || activeTab == HomeTab.NOTES) {
                            val badgeCount = if (activeTab == HomeTab.NOTES) {
                                trashedNotes.size
                            } else {
                                trashedLists.size
                            }
                            IconButton(
                                onClick = {
                                    trashInitialTab = if (activeTab == HomeTab.NOTES) {
                                        TrashTab.NOTES
                                    } else {
                                        TrashTab.LISTS
                                    }
                                    showTrashSheet = true
                                },
                                modifier = Modifier.testTag("open_trash_button")
                            ) {
                                if (badgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text(badgeCount.coerceAtMost(99).toString())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.RestoreFromTrash,
                                            contentDescription = "Trash bin ($badgeCount)",
                                            tint = if (isDark) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = AppIcons.RestoreFromTrash,
                                        contentDescription = "Trash bin",
                                        tint = if (isDark) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings_cd),
                            tint = if (isDark) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            when (activeTab) {
                HomeTab.LISTS -> {
                    val fabIconRotation by animateFloatAsState(
                        targetValue = if (fabMenuExpanded) 45f else 0f,
                        animationSpec = tween(180),
                        label = "home_fab_rotation"
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(
                            visible = fabMenuExpanded,
                            enter = fadeIn(tween(150)) + slideInVertically(initialOffsetY = { it / 2 }) + scaleIn(initialScale = 0.9f),
                            exit = fadeOut(tween(120)) + slideOutVertically(targetOffsetY = { it / 2 }) + scaleOut(targetScale = 0.9f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SpeedDialFabOption(
                                    label = stringResource(R.string.new_empty_list_cta),
                                    icon = AppIcons.NoteAdd,
                                    testTag = "new_empty_list_button",
                                    onClick = {
                                        fabMenuExpanded = false
                                        onCreateEmptyList()
                                    }
                                )
                                SpeedDialFabOption(
                                    label = "From Staple Template",
                                    icon = AppIcons.Bookmarks,
                                    testTag = "fab_from_template",
                                    onClick = {
                                        fabMenuExpanded = false
                                        showTemplatesSheet = true
                                    }
                                )
                                SpeedDialFabOption(
                                    label = stringResource(R.string.paste_list_cta),
                                    icon = AppIcons.ContentPaste,
                                    testTag = "fab_paste_list",
                                    onClick = {
                                        fabMenuExpanded = false
                                        onRefreshSuggestedTitle()
                                        pasteInitialText = ""
                                        showPasteSheet = true
                                    }
                                )
                            }
                        }

                        FloatingActionButton(
                            onClick = { fabMenuExpanded = !fabMenuExpanded },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_create_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (fabMenuExpanded) "Close create options" else "Create shopping list",
                                modifier = Modifier.rotate(fabIconRotation)
                            )
                        }
                    }
                }

                HomeTab.AUDIT -> Unit

                HomeTab.NOTES -> {
                    FloatingActionButton(
                        onClick = { onOpenNote(0L) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_add_note")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New note"
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = if (isDark) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                tonalElevation = if (isDark) 3.dp else 0.dp,
                shadowElevation = if (isDark) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(
                            alpha = if (isDark) 0.35f else 0.9f
                        )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(NavigationBarDefaults.windowInsets),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomNavPillItem(
                                selected = activeTab == HomeTab.LISTS,
                                label = stringResource(R.string.tab_lists),
                                isDark = isDark,
                                onClick = { activeTab = HomeTab.LISTS },
                                testTag = "tab_lists",
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == HomeTab.LISTS) {
                                            Icons.Rounded.ShoppingCart
                                        } else {
                                            Icons.Outlined.ShoppingCart
                                        },
                                        contentDescription = stringResource(R.string.tab_lists),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            )

                            BottomNavPillItem(
                                selected = activeTab == HomeTab.AUDIT,
                                label = stringResource(R.string.tab_audit),
                                isDark = isDark,
                                onClick = { activeTab = HomeTab.AUDIT },
                                testTag = "tab_audit",
                                icon = {
                                    Icon(
                                        imageVector = AppIcons.ReceiptLong,
                                        contentDescription = stringResource(R.string.tab_audit),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            )

                            BottomNavPillItem(
                                selected = activeTab == HomeTab.NOTES,
                                label = stringResource(R.string.tab_notes),
                                isDark = isDark,
                                onClick = { activeTab = HomeTab.NOTES },
                                testTag = "tab_notes",
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_clipboard_pen),
                                        contentDescription = stringResource(R.string.tab_notes),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (activeTab) {
            HomeTab.LISTS -> {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val isWide = maxWidth >= 600.dp
                    val columnCount = when (settings.homeLayoutMode) {
                        HomeLayoutMode.AUTO -> if (isWide) 2 else 1
                        HomeLayoutMode.ONE_COLUMN -> 1
                        HomeLayoutMode.TWO_COLUMNS -> 2
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        if (totalListCount == 0 && lists.isEmpty()) {
                            EmptyListsState(
                                templateCount = templates.size,
                                onPasteList = {
                                    onRefreshSuggestedTitle()
                                    pasteInitialText = ""
                                    showPasteSheet = true
                                },
                                onOpenTemplates = { showTemplatesSheet = true },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            )
                        } else {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = { Text("Search lists, items, or notes...") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSearchQueryChange("") },
                                            modifier = Modifier.testTag("home_clear_search_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = if (isDark) {
                                        Color.Transparent
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    unfocusedContainerColor = if (isDark) {
                                        Color.Transparent
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("home_search_input")
                            )

                            if (lists.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No matching lists",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "No list title, item, or sub-note matched \"$searchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    TextButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("home_empty_search_clear")
                                    ) {
                                        Text("Clear search")
                                    }
                                }
                            } else {
                                val headerLabel = if (searchQuery.isNotBlank()) {
                                    "Matching Lists"
                                } else {
                                    "Saved Lists"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = headerLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                                        ) {
                                            Text(
                                                text = "${lists.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showTemplatesSheet = true }
                                            .testTag("home_open_templates_chip")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Bookmarks,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (templates.isNotEmpty()) {
                                                    "Staples (${templates.size})"
                                                } else {
                                                    "Staples"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(columnCount),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = 96.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(
                                        when (settings.cardDensity) {
                                            CardDensity.COMPACT -> 8.dp
                                            CardDensity.STANDARD -> 10.dp
                                            CardDensity.COMFORTABLE -> 14.dp
                                        }
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = lists,
                                        key = { it.list.id },
                                        contentType = { "shopping_list_card" }
                                    ) { listWithItems ->
                                        ShoppingListCard(
                                            item = listWithItems,
                                            searchQuery = searchQuery,
                                            settings = settings,
                                            isDark = isDark,
                                            canMerge = lists.size >= 2 && listWithItems.totalCount > 0,
                                            onClick = { onOpenList(listWithItems.list.id) },
                                            onRename = { renamingTarget = listWithItems },
                                            onSaveAsTemplate = { savingTemplateTarget = listWithItems },
                                            onDuplicate = { onDuplicateList(listWithItems) },
                                            onMoveUnchecked = { onMoveUncheckedToNewList(listWithItems) },
                                            onMerge = { mergingSourceTarget = listWithItems },
                                            onTogglePinned = {
                                                onToggleListPinned(
                                                    listWithItems.list.id,
                                                    listWithItems.list.isPinned
                                                )
                                            },
                                            onEditItem = { entry -> editingItem = entry },
                                            onDelete = {
                                                onDeleteList(listWithItems)
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "Moved \"${listWithItems.list.title}\" to Trash",
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        onRestoreDeletedList(listWithItems)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (fabMenuExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { fabMenuExpanded = false }
                                )
                        )
                    }
                }
            }

            HomeTab.AUDIT -> {
                AuditTabContent(
                    uiState = auditUiState,
                    onSelectPeriod = onSelectAuditPeriod,
                    onStepPeriod = onStepAuditPeriod,
                    onSelectViewMode = onSelectAuditViewMode,
                    onSelectSortField = onSelectAuditSortField,
                    onToggleSortDirection = onToggleAuditSortDirection,
                    onSearchQueryChange = onAuditSearchQueryChange,
                    onSelectCategoryFilter = onSelectAuditCategoryFilter,
                    onSelectUnitFilter = onSelectAuditUnitFilter,
                    onSelectListFilter = onSelectAuditListFilter,
                    onClearAllFilters = onClearAuditFilters,
                    onDeleteAuditRecord = onDeleteAuditRecord,
                    targetLists = auditTargetLists,
                    onAddAuditItemToList = onAddAuditItemToList,
                    onOpenList = onOpenList,
                    onOpenReceiptScanner = onOpenReceiptScanner,
                    onAuditItemAdded = { message ->
                        scope.launch {
                            snackbarHostState.showSnackbar(message)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }

            HomeTab.NOTES -> {
                NotesTabContent(
                    notes = notes,
                    totalCount = totalNotesCount,
                    searchQuery = notesSearchQuery,
                    settings = settings,
                    isDark = isDark,
                    onSearchQueryChange = onNotesSearchQueryChange,
                    onOpenNote = onOpenNote,
                    onCreateListFromNote = onCreateListFromNote,
                    onDeleteNote = { note ->
                        onDeleteNote(note)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                message = "Moved note to Trash",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                onRestoreNote(note)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }

    if (showPasteSheet) {
        PasteListSheet(
            title = stringResource(R.string.paste_sheet_title),
            initialText = pasteInitialText,
            suggestedListTitle = suggestedDayTitle,
            showTitleField = true,
            confirmLabel = "Create List",
            parserOptions = parserOptions,
            autoInferCategory = settings.autoInferCategory,
            onDismiss = { showPasteSheet = false },
            onConfirm = { rawText, customTitle ->
                showPasteSheet = false
                onCreateFromText(rawText, customTitle)
            }
        )
    }

    if (showBackupSheet) {
        BackupSheet(
            backupStatus = backupStatus,
            configuredFolderLabel = settings.autoBackupFolderLabel,
            autoBackupEnabled = settings.autoBackupEnabled,
            onChooseBackupFolder = {
                showBackupSheet = false
                onChooseBackupFolder()
            },
            onExportBackup = {
                showBackupSheet = false
                onExportBackup()
            },
            onImportBackup = {
                showBackupSheet = false
                onImportBackup()
            },
            onRestoreAutoBackup = {
                showBackupSheet = false
                onRestoreAutoBackup()
            },
            onRetryBackup = {
                showBackupSheet = false
                onRetryAutoBackup()
            },
            onDismiss = { showBackupSheet = false }
        )
    }

    renamingTarget?.let { target ->
        RenameListDialog(
            currentTitle = target.list.title,
            onDismiss = { renamingTarget = null },
            onSave = { newTitle ->
                onRenameList(target.list.id, newTitle)
                renamingTarget = null
            }
        )
    }

    editingItem?.let { item ->
        ItemQuantityDialog(
            item = item,
            customCategories = settings.customCategories,
            onAddCustomCategory = onAddCustomCategory,
            onDismiss = { editingItem = null },
            onSave = { newName, newQty, newUnit, newCategory, newNote ->
                onUpdateItemDetails(item, newName, newQty, newUnit, newCategory, newNote)
                editingItem = null
            }
        )
    }

    if (showTemplatesSheet) {
        StapleTemplatesSheet(
            templates = templates,
            customCategories = settings.customCategories,
            itemSuggestions = itemSuggestions,
            targetListTitle = null,
            onDismiss = { showTemplatesSheet = false },
            onUseTemplate = { template ->
                showTemplatesSheet = false
                onCreateListFromTemplate(template.template.id)
            },
            onCreateTemplate = onCreateEmptyTemplate,
            onRenameTemplate = onRenameTemplate,
            onDeleteTemplate = { template ->
                onDeleteTemplate(template.template.id)
            },
            onAddTemplateItem = onAddTemplateItem,
            onUpdateTemplateItem = onUpdateTemplateItemDetails,
            onDeleteTemplateItem = onDeleteTemplateItem,
            onAddCustomCategory = onAddCustomCategory
        )
    }

    if (showTrashSheet) {
        TrashBinSheet(
            trashedLists = trashedLists,
            trashedNotes = trashedNotes,
            initialTab = trashInitialTab,
            onRestoreList = onRestoreListFromTrash,
            onPermanentlyDeleteList = onPermanentlyDeleteList,
            onEmptyTrash = onEmptyTrash,
            onRestoreNote = onRestoreNoteFromTrash,
            onPermanentlyDeleteNote = onPermanentlyDeleteNote,
            onEmptyNotesTrash = onEmptyNotesTrash,
            onDismiss = { showTrashSheet = false }
        )
    }

    mergingSourceTarget?.let { source ->
        val candidates = lists.filter { it.list.id != source.list.id }
        if (candidates.isNotEmpty()) {
            MergeListsDialog(
                sourceListTitle = source.list.title,
                sourceItemCount = source.totalCount,
                targetCandidates = candidates,
                onDismiss = { mergingSourceTarget = null },
                onConfirm = { target, moveSourceToTrash ->
                    mergingSourceTarget = null
                    onMergeLists(source, target, moveSourceToTrash)
                }
            )
        }
    }

    savingTemplateTarget?.let { target ->
        SaveTemplateNameDialog(
            initialName = target.list.title.takeIf { it.isNotBlank() }?.let { "$it Staples" } ?: "Weekly Staples",
            onDismiss = { savingTemplateTarget = null },
            onConfirm = { templateTitle ->
                onSaveListAsTemplate(target.list.id, templateTitle)
                savingTemplateTarget = null
            }
        )
    }

    if (showClearAuditDialog) {
        MathConfirmWarningDialog(
            title = "Clear shopping audit history?",
            message = "This permanently deletes all ${auditUiState.totalAllTimeCount} recorded audit entries in ${activeWorkspace?.name ?: "this account"} without removing items from your active shopping lists.",
            confirmLabel = "Clear Audit",
            confirmTestTag = "confirm_clear_audit_button",
            onDismiss = { showClearAuditDialog = false },
            onConfirm = {
                showClearAuditDialog = false
                onClearAuditHistory()
            }
        )
    }

    if (showWorkspaceSheet) {
        AccountSwitcherSheet(
            workspaces = workspaces,
            activeWorkspaceId = activeWorkspace?.id ?: settings.activeWorkspaceId,
            workspaceCounts = workspaceCounts,
            isDark = isDark,
            onSelectWorkspace = { id ->
                fabMenuExpanded = false
                onSwitchWorkspace(id)
            },
            onCreateWorkspace = onCreateWorkspace,
            onUpdateWorkspace = onUpdateWorkspace,
            onDeleteWorkspace = onDeleteWorkspace,
            onDismiss = { showWorkspaceSheet = false }
        )
    }
}

@Composable
private fun SpeedDialFabOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ShoppingListCard(
    item: ShoppingListWithItems,
    searchQuery: String,
    settings: AppSettings,
    isDark: Boolean,
    canMerge: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onSaveAsTemplate: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUnchecked: () -> Unit,
    onMerge: () -> Unit,
    onTogglePinned: () -> Unit,
    onEditItem: (ShoppingItemEntity) -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val checkedCount = remember(item.items) { item.checkedCount }
    val progressTarget = if (item.totalCount == 0) 0f else {
        checkedCount.toFloat() / item.totalCount.toFloat()
    }
    val allDone = item.totalCount > 0 && checkedCount == item.totalCount
    val listTone = remember(item.list.id, item.list.createdAt) {
        SubtlePalette.toneForList(item.list.id, item.list.createdAt)
    }
    val baseCardSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardBg = remember(
        baseCardSurface,
        listTone,
        isDark,
        settings.subtleListColors,
        settings.tintIntensity
    ) {
        if (settings.subtleListColors) {
            SubtlePalette.blendedSurface(
                baseSurface = baseCardSurface,
                tone = listTone,
                isDark = isDark,
                ratio = settings.tintIntensity.ratio
            )
        } else {
            baseCardSurface
        }
    }
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val cardBorder = remember(
        settings.showCardBorders,
        settings.subtleListColors,
        item.list.isPinned,
        listTone,
        isDark,
        outlineVariantColor,
        primaryColor
    ) {
        when {
            item.list.isPinned -> BorderStroke(1.5.dp, primaryColor.copy(alpha = if (isDark) 0.55f else 0.7f))
            settings.showCardBorders -> {
                val borderColor = if (settings.subtleListColors) {
                    listTone.accent.copy(alpha = if (isDark) 0.24f else 0.44f)
                } else {
                    outlineVariantColor
                }
                BorderStroke(1.dp, borderColor)
            }
            else -> null
        }
    }

    val (horizPad, vertPad, innerGap) = when (settings.cardDensity) {
        CardDensity.COMPACT -> Triple(12.dp, 10.dp, 6.dp)
        CardDensity.STANDARD -> Triple(14.dp, 12.dp, 8.dp)
        CardDensity.COMFORTABLE -> Triple(18.dp, 16.dp, 10.dp)
    }

    val createdSubtitle = remember(item.list.createdAt) {
        DayNameFormatter.formatDateTimeSubtitle(item.list.createdAt)
    }
    val cardCornerRadius = settings.cardCornerStyle.radiusDp.dp
    val cardShape = remember(settings.cardCornerStyle) {
        RoundedCornerShape(cardCornerRadius)
    }
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (settings.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onRename()
                },
                onLongClickLabel = "Rename ${item.list.title}"
            )
            .testTag("shopping_list_card_${item.list.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizPad, vertical = vertPad),
            verticalArrangement = Arrangement.spacedBy(innerGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.list.isPinned) {
                            Icon(
                                imageVector = AppIcons.PushPin,
                                contentDescription = "Pinned list",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .testTag("pinned_badge_${item.list.id}")
                            )
                        }
                        Text(
                            text = item.list.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (settings.showCreatedTimestamp) {
                        Text(
                            text = createdSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = HomeCountBadgeShape,
                        color = if (allDone) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else if (isDark) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isDark) {
                            null
                        } else {
                            BorderStroke(
                                1.dp,
                                if (allDone) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (allDone) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "$checkedCount/${item.totalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (allDone) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else if (isDark) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("list_menu_${item.list.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.more_options_cd),
                                tint = if (isDark) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (menuExpanded) {
                            val hasUnchecked = remember(item.items) {
                                item.items.any { !it.isChecked }
                            }
                            DropdownMenu(
                                expanded = true,
                                onDismissRequest = { menuExpanded = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (item.list.isPinned) "Unpin list" else "Pin to top") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (item.list.isPinned) {
                                                AppIcons.PushPinOutlined
                                            } else {
                                                AppIcons.PushPin
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePinned()
                                    },
                                    modifier = Modifier.testTag("pin_list_menu_${item.list.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename list") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Edit, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRename()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save as staple template") },
                                    leadingIcon = {
                                        Icon(AppIcons.BookmarkAdd, contentDescription = null)
                                    },
                                    enabled = item.totalCount > 0,
                                    onClick = {
                                        menuExpanded = false
                                        onSaveAsTemplate()
                                    },
                                    modifier = Modifier.testTag("save_template_menu_${item.list.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate list") },
                                    leadingIcon = {
                                        Icon(AppIcons.ContentCopy, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicate()
                                    },
                                    modifier = Modifier.testTag("duplicate_list_menu_${item.list.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Move unchecked to new list") },
                                    leadingIcon = {
                                        Icon(AppIcons.DriveFileMove, contentDescription = null)
                                    },
                                    enabled = hasUnchecked,
                                    onClick = {
                                        menuExpanded = false
                                        onMoveUnchecked()
                                    },
                                    modifier = Modifier.testTag("move_unchecked_menu_${item.list.id}")
                                )
                                DropdownMenuItem(
                                    text = { Text("Merge into another list...") },
                                    leadingIcon = {
                                        Icon(AppIcons.MergeType, contentDescription = null)
                                    },
                                    enabled = canMerge,
                                    onClick = {
                                        menuExpanded = false
                                        onMerge()
                                    },
                                    modifier = Modifier.testTag("merge_list_menu_${item.list.id}")
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Delete list") },
                                    leadingIcon = {
                                        Icon(AppIcons.DeleteOutline, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (item.totalCount > 0) {
                if (settings.showProgressBars) {
                    LinearProgressIndicator(
                        progress = { progressTarget },
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        color = if (allDone) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }

                if (settings.showPreviewChips) {
                    val previewItems = remember(item.items, searchQuery) {
                        val trimmedQuery = searchQuery.trim().lowercase()
                        val comparator = if (trimmedQuery.isEmpty()) {
                            compareBy<ShoppingItemEntity>({ it.isChecked }, { it.sortOrder }, { it.id })
                        } else {
                            compareByDescending<ShoppingItemEntity> {
                                it.name.lowercase().contains(trimmedQuery) ||
                                    it.note.lowercase().contains(trimmedQuery)
                            }.thenBy { it.isChecked }.thenBy { it.sortOrder }.thenBy { it.id }
                        }
                        item.items.sortedWith(comparator).take(4)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewItems.forEach { entry ->
                            val chipBase = if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                            val entryTone = remember(entry.id, entry.createdAt, entry.sortOrder) {
                                SubtlePalette.toneForItem(entry.id, entry.createdAt, entry.sortOrder)
                            }
                            val chipBg = remember(
                                chipBase,
                                entryTone,
                                isDark,
                                settings.subtleItemColors,
                                settings.tintIntensity
                            ) {
                                if (settings.subtleItemColors) {
                                    SubtlePalette.blendedSurface(
                                        baseSurface = chipBase,
                                        tone = entryTone,
                                        isDark = isDark,
                                        ratio = settings.tintIntensity.ratio * (if (isDark) 0.9f else 0.72f)
                                    )
                                } else {
                                    chipBase
                                }
                            }
                            val chipBorder = remember(
                                isDark,
                                settings.subtleItemColors,
                                entryTone,
                                outlineVariantColor
                            ) {
                                if (isDark) {
                                    null
                                } else {
                                    BorderStroke(
                                        1.dp,
                                        if (settings.subtleItemColors) {
                                            entryTone.accent.copy(alpha = 0.40f)
                                        } else {
                                            outlineVariantColor
                                        }
                                    )
                                }
                            }
                            val chipLabel = remember(entry.quantity, entry.unit, entry.name) {
                                "${formatQuantityWithUnit(entry.quantity, entry.unit)} ${entry.name}"
                            }
                            Surface(
                                shape = HomePreviewChipShape,
                                color = chipBg,
                                border = chipBorder,
                                modifier = Modifier
                                    .combinedClickable(
                                        onClick = onClick,
                                        onLongClick = {
                                            if (settings.hapticFeedback) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            onEditItem(entry)
                                        },
                                        onLongClickLabel = "Edit ${entry.name}"
                                    )
                                    .testTag("home_preview_item_${entry.id}")
                            ) {
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (entry.isChecked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = if (isDark) 0.6f else 0.72f
                                        )
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (item.totalCount > 4) {
                            Surface(
                                shape = HomePreviewChipShape,
                                color = if (isDark) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                border = if (isDark) {
                                    null
                                } else {
                                    BorderStroke(1.dp, outlineVariantColor)
                                }
                            ) {
                                Text(
                                    text = "+${item.totalCount - 4} more",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Empty list — tap to add items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyListsState(
    templateCount: Int,
    onPasteList: () -> Unit,
    onOpenTemplates: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_lists),
            contentDescription = stringResource(R.string.empty_illustration_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .height(185.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.empty_state_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_state_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPasteList,
                modifier = Modifier.testTag("empty_home_paste_button")
            ) {
                Icon(
                    imageVector = AppIcons.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text("Paste List", modifier = Modifier.padding(start = 6.dp))
            }
            FilledTonalButton(
                onClick = onOpenTemplates,
                modifier = Modifier.testTag("empty_home_templates_button")
            ) {
                Icon(
                    imageVector = AppIcons.Bookmarks,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (templateCount > 0) "Staples ($templateCount)" else "Staples",
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
fun RenameListDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        title = { Text("Rename List") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("List name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_list_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onSave(title) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_rename_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BottomNavPillItem(
    selected: Boolean,
    label: String,
    isDark: Boolean,
    onClick: () -> Unit,
    testTag: String,
    icon: @Composable () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(160),
        label = "bottom_nav_container"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            isDark -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
        },
        animationSpec = tween(160),
        label = "bottom_nav_content"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = if (selected && !isDark) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
        } else {
            null
        },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .animateContentSize(animationSpec = tween(160))
            .testTag(testTag)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (selected) 16.dp else 13.dp,
                    vertical = 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                icon()
                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(tween(150)) + expandHorizontally(
                        animationSpec = tween(160),
                        expandFrom = Alignment.Start
                    ),
                    exit = fadeOut(tween(120)) + shrinkHorizontally(
                        animationSpec = tween(140),
                        shrinkTowards = Alignment.Start
                    )
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupHeaderIconButton(
    settings: AppSettings,
    backupStatus: BackupStatus,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val defaultTint = if (isDark) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val hasError = backupStatus.lastError != null && !backupStatus.isBackingUp
    val iconVector = when {
        backupStatus.isBackingUp -> AppIcons.CloudSync
        hasError -> AppIcons.CloudOff
        settings.autoBackupEnabled && backupStatus.lastBackupTimestamp != null -> AppIcons.CloudDone
        settings.autoBackupEnabled -> AppIcons.CloudSync
        else -> AppIcons.Backup
    }
    val targetTint = when {
        backupStatus.isBackingUp -> MaterialTheme.colorScheme.primary
        hasError -> MaterialTheme.colorScheme.error
        settings.autoBackupEnabled && backupStatus.lastBackupTimestamp != null -> MaterialTheme.colorScheme.primary
        settings.autoBackupEnabled -> defaultTint
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tint by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(180),
        label = "backup_header_icon_tint"
    )
    val contentDescription = when {
        backupStatus.isBackingUp -> stringResource(R.string.backup_status_syncing_cd)
        hasError -> "${stringResource(R.string.backup_status_failed_cd)}: ${backupStatus.lastError}"
        settings.autoBackupEnabled && backupStatus.lastBackupTimestamp != null ->
            "${stringResource(R.string.backup_status_done_cd)} · ${DayNameFormatter.formatBackupTime(backupStatus.lastBackupTimestamp)}"
        settings.autoBackupEnabled -> stringResource(R.string.backup_status_pending_cd)
        backupStatus.lastBackupTimestamp != null ->
            "${stringResource(R.string.backup_status_manual_cd)} · ${DayNameFormatter.formatBackupTime(backupStatus.lastBackupTimestamp)}"
        else -> stringResource(R.string.backup_status_manual_cd)
    }

    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag("backup_status_button")
    ) {
        if (hasError) {
            BadgedBox(
                badge = {
                    Badge(containerColor = MaterialTheme.colorScheme.error)
                }
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = contentDescription,
                    tint = tint
                )
            }
        } else {
            Icon(
                imageVector = iconVector,
                contentDescription = contentDescription,
                tint = tint
            )
        }
    }
}
