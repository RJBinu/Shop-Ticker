package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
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
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ThemeMode
import com.example.domain.DayNameFormatter
import com.example.domain.ParserOptions
import com.example.domain.formatQuantityWithUnit
import com.example.ui.components.BackupSheet
import com.example.ui.components.ItemQuantityDialog
import com.example.ui.components.PasteListSheet
import com.example.ui.theme.SubtlePalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    lists: List<ShoppingListWithItems>,
    settings: AppSettings,
    backupStatus: BackupStatus,
    suggestedDayTitle: String,
    statusMessage: String?,
    pendingSharedText: String?,
    onClearPendingSharedText: () -> Unit,
    onRefreshSuggestedTitle: () -> Unit,
    onCreateFromText: (rawText: String, title: String?) -> Unit,
    onCreateEmptyList: () -> Unit,
    onOpenList: (Long) -> Unit,
    onRenameList: (Long, String) -> Unit,
    onUpdateItemDetails: (ShoppingItemEntity, String, Double, String, String) -> Unit,
    onDeleteList: (ShoppingListWithItems) -> Unit,
    onRestoreDeletedList: (ShoppingListWithItems) -> Unit,
    onChooseBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRestoreAutoBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearStatusMessage: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showPasteSheet by remember { mutableStateOf(false) }
    var pasteInitialText by remember { mutableStateOf("") }
    var showBackupSheet by remember { mutableStateOf(false) }
    var renamingTarget by remember { mutableStateOf<ShoppingListWithItems?>(null) }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }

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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingBasket,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showBackupSheet = true }
                            .testTag("backup_status_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = stringResource(R.string.backup_cd),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (settings.autoBackupEnabled) "Backed up" else "Manual",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            Row(
                modifier = Modifier.navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingActionButton(
                    onClick = onCreateEmptyList,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("new_empty_list_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.new_empty_list_cta)
                    )
                }

                FloatingActionButton(
                    onClick = {
                        onRefreshSuggestedTitle()
                        pasteInitialText = ""
                        showPasteSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_paste_list")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = stringResource(R.string.paste_list_cta)
                    )
                }
            }
        }
    ) { innerPadding ->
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
                if (lists.isEmpty()) {
                    EmptyListsState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    )
                } else {
                    Text(
                        text = "Saved Lists (${lists.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )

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
                        items(lists, key = { it.list.id }) { listWithItems ->
                            ShoppingListCard(
                                item = listWithItems,
                                settings = settings,
                                isDark = isDark,
                                onClick = { onOpenList(listWithItems.list.id) },
                                onRename = { renamingTarget = listWithItems },
                                onEditItem = { entry -> editingItem = entry },
                                onDelete = {
                                    onDeleteList(listWithItems)
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Deleted \"${listWithItems.list.title}\"",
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
            onDismiss = { editingItem = null },
            onSave = { newName, newQty, newUnit, newCategory ->
                onUpdateItemDetails(item, newName, newQty, newUnit, newCategory)
                editingItem = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ShoppingListCard(
    item: ShoppingListWithItems,
    settings: AppSettings,
    isDark: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onEditItem: (ShoppingItemEntity) -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val progressTarget = if (item.totalCount == 0) 0f else {
        item.checkedCount.toFloat() / item.totalCount.toFloat()
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        label = "list_progress"
    )
    val allDone = item.totalCount > 0 && item.checkedCount == item.totalCount
    val listTone = remember(item.list.id, item.list.createdAt) {
        SubtlePalette.toneForList(item.list.id, item.list.createdAt)
    }
    val cardBg = if (settings.subtleListColors) {
        SubtlePalette.blendedSurface(
            baseSurface = MaterialTheme.colorScheme.surfaceContainer,
            tone = listTone,
            isDark = isDark,
            ratio = settings.tintIntensity.ratio
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val cardBorder = if (settings.showCardBorders) {
        val borderColor = if (settings.subtleListColors) {
            listTone.accent.copy(alpha = if (isDark) 0.24f else 0.22f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
        BorderStroke(1.dp, borderColor)
    } else {
        null
    }

    val (horizPad, vertPad, innerGap) = when (settings.cardDensity) {
        CardDensity.COMPACT -> Triple(12.dp, 10.dp, 6.dp)
        CardDensity.STANDARD -> Triple(14.dp, 12.dp, 8.dp)
        CardDensity.COMFORTABLE -> Triple(18.dp, 16.dp, 10.dp)
    }

    val cardShape = RoundedCornerShape(settings.cardCornerStyle.radiusDp.dp)
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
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
                    Text(
                        text = item.list.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (settings.showCreatedTimestamp) {
                        Text(
                            text = DayNameFormatter.formatDateTimeSubtitle(item.list.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (allDone) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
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
                                text = "${item.checkedCount}/${item.totalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (allDone) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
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
                                text = { Text("Delete list") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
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

            if (item.totalCount > 0) {
                if (settings.showProgressBars) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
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
                    val previewItems = item.items
                        .sortedWith(compareBy({ it.isChecked }, { it.sortOrder }, { it.id }))
                        .take(4)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewItems.forEach { entry ->
                            val entryTone = remember(entry.id, entry.createdAt, entry.sortOrder) {
                                SubtlePalette.toneForItem(entry.id, entry.createdAt, entry.sortOrder)
                            }
                            val chipBg = if (settings.subtleItemColors) {
                                SubtlePalette.blendedSurface(
                                    baseSurface = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tone = entryTone,
                                    isDark = isDark,
                                    ratio = settings.tintIntensity.ratio * 0.9f
                                )
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = chipBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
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
                                    text = "${formatQuantityWithUnit(entry.quantity, entry.unit)} ${entry.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (entry.isChecked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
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
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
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
