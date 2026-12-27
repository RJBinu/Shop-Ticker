package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.AppSettings
import com.example.data.CardDensity
import com.example.data.ShoppingItemEntity
import com.example.data.ShoppingListWithItems
import com.example.data.StapleTemplateWithItems
import com.example.data.ThemeMode
import com.example.domain.CategoryInfo
import com.example.domain.DayNameFormatter
import com.example.domain.ItemSuggestion
import com.example.domain.ItemSuggestionEngine
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.domain.formatQuantityWithUnit
import com.example.ui.ListDetailUiState
import com.example.ui.components.AisleOrderDialog
import com.example.ui.components.BulkCategoryPickerDialog
import com.example.ui.components.CategoryTag
import com.example.ui.components.ItemQuantityDialog
import com.example.ui.components.MergeListsDialog
import com.example.ui.components.PasteListSheet
import com.example.ui.components.SaveTemplateNameDialog
import com.example.ui.components.StapleTemplatesSheet
import com.example.ui.components.TargetListPickerDialog
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.SubtlePalette
import com.example.ui.theme.liquidGlassSheen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.theme.AppIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    uiState: ListDetailUiState,
    itemSuggestions: List<ItemSuggestion> = emptyList(),
    templates: List<StapleTemplateWithItems> = emptyList(),
    onBack: () -> Unit,
    onToggleItem: (ShoppingItemEntity) -> Unit,
    onAddQuickItem: (
        rawInput: String,
        overrideQty: Double?,
        overrideUnit: String?,
        overrideCategory: String?,
        overrideNote: String
    ) -> Unit,
    onAppendVerticalText: (String) -> Unit,
    onUpdateItemDetails: (ShoppingItemEntity, String, Double, String, String, String) -> Unit,
    onStepItemQuantity: (ShoppingItemEntity, Int) -> Unit,
    onReorderUncheckedItems: (List<ShoppingItemEntity>) -> Unit,
    onAddCustomCategory: (String, Int, (String) -> Unit) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onRestoreItem: (ShoppingItemEntity) -> Unit,
    onRenameList: (String) -> Unit,
    onUncheckAll: () -> Unit,
    onDeleteAllChecked: () -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onToggleGroupByCategory: () -> Unit,
    onSaveAsTemplate: (String?, (Boolean) -> Unit) -> Unit = { _, onDone -> onDone(false) },
    onAppendTemplateToList: (Long, (Int) -> Unit) -> Unit = { _, onDone -> onDone(0) },
    otherLists: List<ShoppingListWithItems> = emptyList(),
    onDuplicateList: () -> Unit = {},
    onMoveUncheckedToNewList: () -> Unit = {},
    onMergeWithList: (targetListId: Long, moveCurrentToTrash: Boolean) -> Unit = { _, _ -> },
    onBulkDeleteItems: (Set<Long>) -> Unit = {},
    onBulkRecategorizeItems: (Set<Long>, String) -> Unit = { _, _ -> },
    onBulkMoveItemsToList: (Set<Long>, Long) -> Unit = { _, _ -> },
    onBulkMoveItemsToNewList: (Set<Long>) -> Unit = {},
    onBuildCopyText: () -> String,
    onOpenSettings: () -> Unit,
    onUpdateCategoryOrder: (List<String>) -> Unit = {},
    onResetCategoryOrder: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val s = uiState.settings
    val systemDark = isSystemInDarkTheme()
    val isDark = when (s.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
        ThemeMode.LIQUID_GLASS -> systemDark
    }
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showPasteMoreSheet by remember { mutableStateOf(false) }
    var showClearTickedConfirm by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showAisleOrderDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf(setOf<Long>()) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showCheckedSection by remember(s.collapseTickedByDefault) {
        mutableStateOf(!s.collapseTickedByDefault)
    }
    val initialKeysHolder = remember { InitialItemKeysHolder() }
    if (!uiState.isLoading && !initialKeysHolder.seeded) {
        uiState.uncheckedItems.forEach { initialKeysHolder.keys.add("u_${it.id}") }
        uiState.checkedItems.forEach { initialKeysHolder.keys.add("c_${it.id}") }
        initialKeysHolder.seeded = true
    }

    val allVisibleItemIds = remember(uiState.uncheckedItems, uiState.checkedItems) {
        buildSet {
            uiState.uncheckedItems.forEach { add(it.id) }
            uiState.checkedItems.forEach { add(it.id) }
        }
    }
    LaunchedEffect(allVisibleItemIds, selectionMode) {
        if (selectionMode && selectedItemIds.isNotEmpty()) {
            val pruned = selectedItemIds.intersect(allVisibleItemIds)
            if (pruned.size != selectedItemIds.size) {
                selectedItemIds = pruned
            }
        }
    }
    fun exitSelectionMode() {
        selectionMode = false
        selectedItemIds = emptySet()
    }
    fun toggleSelection(itemId: Long) {
        selectedItemIds = if (itemId in selectedItemIds) {
            selectedItemIds - itemId
        } else {
            selectedItemIds + itemId
        }
    }

    var keepScreenAwake by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(view, keepScreenAwake) {
        view.keepScreenOn = keepScreenAwake
        onDispose {
            view.keepScreenOn = false
        }
    }

    var activeStepperItemId by remember { mutableStateOf<Long?>(null) }
    var stepperInteractionNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(activeStepperItemId, stepperInteractionNonce) {
        if (activeStepperItemId != null) {
            delay(6000)
            activeStepperItemId = null
        }
    }
    // Quick-Add bar state (hidden by default until + FAB is pressed)
    var showQuickAddBar by remember { mutableStateOf(false) }

    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }
    BackHandler(enabled = !selectionMode && activeStepperItemId != null && !showQuickAddBar) {
        activeStepperItemId = null
    }
    var quickInput by remember { mutableStateOf("") }
    var quickNote by remember { mutableStateOf("") }
    var selectedUnitOverride by remember { mutableStateOf<String?>(null) }
    var selectedCategoryCodeOverride by remember { mutableStateOf<String?>(null) }
    var manualQtyOverride by remember { mutableDoubleStateOf(1.0) }
    var useManualQty by remember { mutableStateOf(false) }

    fun closeQuickAddBar() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        showQuickAddBar = false
    }

    BackHandler(enabled = showQuickAddBar) {
        closeQuickAddBar()
    }

    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = spring(),
        label = "detail_progress"
    )

    val parserOptions = remember(
        s.defaultUnit,
        s.defaultQuantity,
        s.trailingNumberAsQuantity,
        s.stripBulletsAndNumbers
    ) {
        ParserOptions(
            defaultUnit = s.defaultUnit,
            defaultQuantity = s.defaultQuantity,
            trailingNumberAsQuantity = s.trailingNumberAsQuantity,
            stripBulletsAndNumbers = s.stripBulletsAndNumbers
        )
    }

    val existingUncheckedNames = remember(uiState.uncheckedItems) {
        uiState.uncheckedItems.mapTo(HashSet()) { it.name.trim().lowercase() }
    }
    val matchingSuggestions = remember(itemSuggestions, quickInput, existingUncheckedNames) {
        ItemSuggestionEngine.filterSuggestions(
            allSuggestions = itemSuggestions,
            rawQuery = quickInput,
            existingUncheckedNames = existingUncheckedNames,
            limit = 8
        )
    }
    val smartRebuyPicks = remember(itemSuggestions, existingUncheckedNames) {
        ItemSuggestionEngine.smartRebuyPicks(
            allSuggestions = itemSuggestions,
            existingUncheckedNames = existingUncheckedNames,
            limit = 8
        )
    }
    val orderedCategories = remember(s.customCategories, s.categoryOrder) {
        ShoppingCategory.allCategories(s.customCategories, s.categoryOrder)
    }

    fun resetQuickAddFields() {
        quickInput = ""
        quickNote = ""
        selectedUnitOverride = null
        selectedCategoryCodeOverride = null
        manualQtyOverride = 1.0
        useManualQty = false
    }

    fun submitQuickAdd() {
        val trimmed = quickInput.trim()
        if (trimmed.isEmpty()) return
        onAddQuickItem(
            trimmed,
            if (useManualQty) manualQtyOverride else null,
            selectedUnitOverride,
            selectedCategoryCodeOverride,
            quickNote.trim()
        )
        resetQuickAddFields()
    }

    fun applyQuickSuggestion(suggestion: ItemSuggestion) {
        if (s.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onAddQuickItem(
            suggestion.name,
            suggestion.quantity,
            suggestion.unit,
            suggestion.category,
            suggestion.note
        )
        resetQuickAddFields()
    }

    fun populateQuickSuggestion(suggestion: ItemSuggestion) {
        if (s.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        quickInput = suggestion.name
        quickNote = suggestion.note
        manualQtyOverride = suggestion.quantity
        useManualQty = true
        selectedUnitOverride = suggestion.unit
        selectedCategoryCodeOverride = suggestion.category
    }

    fun handleToggleWithEntryPrep(item: ShoppingItemEntity) {
        val targetKey = if (item.isChecked) "u_${item.id}" else "c_${item.id}"
        initialKeysHolder.keys.remove(targetKey)
        onToggleItem(item)
    }

    fun handleDeleteWithUndo(item: ShoppingItemEntity) {
        initialKeysHolder.keys.remove("u_${item.id}")
        initialKeysHolder.keys.remove("c_${item.id}")
        onDeleteItem(item)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = "Removed ${item.name}",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                onRestoreItem(item)
            }
        }
    }

    LiquidGlassBackdrop(isDark = isDark) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = if (isLiquidGlass) Color.Transparent else MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isLiquidGlass) {
                            LiquidGlassStyle.barColor(isDark)
                        } else {
                            MaterialTheme.colorScheme.background
                        }
                    ),
                navigationIcon = {
                    if (selectionMode) {
                        IconButton(
                            onClick = { exitSelectionMode() },
                            modifier = Modifier.testTag("exit_selection_mode")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Exit selection mode"
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd)
                            )
                        }
                    }
                },
                title = {
                    if (selectionMode) {
                        Text(
                            text = "${selectedItemIds.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("selection_count_title")
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showRenameDialog = true }
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = uiState.listTitle.ifEmpty { "Shopping List" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename list",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (uiState.createdAt > 0L && s.showCreatedTimestamp) {
                                Text(
                                    text = DayNameFormatter.formatDateTimeSubtitle(uiState.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (selectionMode) {
                        val allSelected = allVisibleItemIds.isNotEmpty() &&
                            selectedItemIds.size == allVisibleItemIds.size
                        IconButton(
                            onClick = {
                                selectedItemIds = if (allSelected) emptySet() else allVisibleItemIds
                            },
                            modifier = Modifier.testTag("selection_select_all_toggle")
                        ) {
                            Icon(
                                imageVector = if (allSelected) {
                                    AppIcons.Deselect
                                } else {
                                    AppIcons.SelectAll
                                },
                                contentDescription = if (allSelected) "Clear selection" else "Select all items"
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val next = !keepScreenAwake
                                keepScreenAwake = next
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = if (next) {
                                            "Screen will stay awake while shopping"
                                        } else {
                                            "Screen auto-sleep restored"
                                        },
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            },
                            colors = if (keepScreenAwake) {
                                IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                IconButtonDefaults.iconButtonColors()
                            },
                            modifier = Modifier.testTag("keep_awake_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (keepScreenAwake) {
                                    AppIcons.LightMode
                                } else {
                                    AppIcons.LightModeOutlined
                                },
                                contentDescription = if (keepScreenAwake) {
                                    "Keep screen awake enabled"
                                } else {
                                    "Keep screen awake while shopping"
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                val text = onBuildCopyText()
                                if (text.isNotBlank()) {
                                    clipboardManager.setText(AnnotatedString(text))
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Copied list to clipboard")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("copy_list_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.ContentCopy,
                                contentDescription = "Copy remaining items"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("detail_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.more_options_cd)
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = if (isLiquidGlass) {
                                    LiquidGlassStyle.dialogColor(isDark)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Select items") },
                                    leadingIcon = {
                                        Icon(AppIcons.Checklist, contentDescription = null)
                                    },
                                    enabled = uiState.totalCount > 0,
                                    onClick = {
                                        showMenu = false
                                        activeStepperItemId = null
                                        if (showQuickAddBar) closeQuickAddBar()
                                        selectionMode = true
                                        selectedItemIds = emptySet()
                                    },
                                    modifier = Modifier.testTag("detail_select_items")
                                )
                                DropdownMenuItem(
                                    text = { Text("Paste more items") },
                                    leadingIcon = {
                                        Icon(AppIcons.ContentPaste, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showPasteMoreSheet = true
                                    },
                                    modifier = Modifier.testTag("paste_more_button")
                                )
                                DropdownMenuItem(
                                    text = { Text("Add from template") },
                                    leadingIcon = {
                                        Icon(AppIcons.Bookmarks, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showTemplatesSheet = true
                                    },
                                    modifier = Modifier.testTag("detail_add_from_template")
                                )
                                DropdownMenuItem(
                                    text = { Text("Save as staple template") },
                                    leadingIcon = {
                                        Icon(AppIcons.BookmarkAdd, contentDescription = null)
                                    },
                                    enabled = uiState.totalCount > 0,
                                    onClick = {
                                        showMenu = false
                                        showSaveTemplateDialog = true
                                    },
                                    modifier = Modifier.testTag("detail_save_as_template")
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate list") },
                                    leadingIcon = {
                                        Icon(AppIcons.ContentCopy, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDuplicateList()
                                    },
                                    modifier = Modifier.testTag("detail_duplicate_list")
                                )
                                DropdownMenuItem(
                                    text = { Text("Move unchecked to new list") },
                                    leadingIcon = {
                                        Icon(AppIcons.DriveFileMove, contentDescription = null)
                                    },
                                    enabled = uiState.allUncheckedCount > 0,
                                    onClick = {
                                        showMenu = false
                                        onMoveUncheckedToNewList()
                                    },
                                    modifier = Modifier.testTag("detail_move_unchecked")
                                )
                                DropdownMenuItem(
                                    text = { Text("Merge into another list...") },
                                    leadingIcon = {
                                        Icon(AppIcons.MergeType, contentDescription = null)
                                    },
                                    enabled = otherLists.isNotEmpty() && uiState.totalCount > 0,
                                    onClick = {
                                        showMenu = false
                                        showMergeDialog = true
                                    },
                                    modifier = Modifier.testTag("detail_merge_list")
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Store aisle order") },
                                    leadingIcon = {
                                        Icon(AppIcons.Sort, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showAisleOrderDialog = true
                                    },
                                    modifier = Modifier.testTag("detail_aisle_order")
                                )
                                DropdownMenuItem(
                                    text = { Text("Keep screen awake") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (keepScreenAwake) {
                                                AppIcons.LightMode
                                            } else {
                                                AppIcons.LightModeOutlined
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    trailingIcon = if (keepScreenAwake) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "On",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        showMenu = false
                                        keepScreenAwake = !keepScreenAwake
                                    },
                                    modifier = Modifier.testTag("menu_keep_awake")
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename list") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Edit, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        showRenameDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Untick all items") },
                                    leadingIcon = {
                                        Icon(AppIcons.DoneAll, contentDescription = null)
                                    },
                                    enabled = uiState.checkedCount > 0,
                                    onClick = {
                                        showMenu = false
                                        onUncheckAll()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete ticked items") },
                                    leadingIcon = {
                                        Icon(AppIcons.DeleteOutline, contentDescription = null)
                                    },
                                    enabled = uiState.checkedCount > 0,
                                    onClick = {
                                        showMenu = false
                                        if (s.confirmBeforeClearTicked) {
                                            showClearTickedConfirm = true
                                        } else {
                                            onDeleteAllChecked()
                                        }
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings_title)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Settings, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.testTag("detail_open_settings")
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !showQuickAddBar && !selectionMode,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                FloatingActionButton(
                    onClick = { showQuickAddBar = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("fab_show_quick_add")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add item"
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selectionMode,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                BulkSelectionActionBar(
                    selectedCount = selectedItemIds.size,
                    isDark = isDark,
                    onRecategorize = { showBulkCategoryDialog = true },
                    onMove = { showBulkMoveDialog = true },
                    onDelete = { showBulkDeleteConfirm = true }
                )
            }
            AnimatedVisibility(
                visible = showQuickAddBar && !selectionMode,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                QuickAddItemBar(
                    isDark = isDark,
                    input = quickInput,
                    onInputChange = { quickInput = it },
                    note = quickNote,
                    onNoteChange = { quickNote = it.take(160) },
                    suggestions = matchingSuggestions,
                    smartRebuyPicks = smartRebuyPicks,
                    customCategories = s.customCategories,
                    onApplySuggestion = ::applyQuickSuggestion,
                    onPopulateSuggestion = ::populateQuickSuggestion,
                    selectedUnit = selectedUnitOverride,
                    onSelectUnit = { unit ->
                        selectedUnitOverride = if (selectedUnitOverride == unit) null else unit
                    },
                    allCategories = orderedCategories,
                    selectedCategoryCode = selectedCategoryCodeOverride,
                    onSelectCategory = { code ->
                        selectedCategoryCodeOverride =
                            if (selectedCategoryCodeOverride.equals(code, ignoreCase = true)) null else code
                    },
                    manualQty = manualQtyOverride,
                    useManualQty = useManualQty,
                    onStepManualQty = { delta ->
                        useManualQty = true
                        val step = ShoppingUnit.stepFor(selectedUnitOverride ?: s.defaultUnit)
                        val next =
                            if (delta > 0) manualQtyOverride + step else manualQtyOverride - step
                        manualQtyOverride = next.coerceAtLeast(step)
                    },
                    onSubmit = ::submitQuickAdd,
                    onClose = ::closeQuickAddBar
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter)
            ) {
                // Progress strip
                if (uiState.totalCount > 0 && s.showProgressBars) {
                    val allDone = uiState.checkedCount == uiState.totalCount
                    val progressCornerRadius = s.cardCornerStyle.radiusDp.dp
                    Surface(
                        color = when {
                            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                            isDark -> MaterialTheme.colorScheme.surfaceContainerLow
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = when {
                            isLiquidGlass -> LiquidGlassStyle.borderStroke(
                                isDark = isDark,
                                highlighted = allDone,
                                accent = if (allDone) MaterialTheme.colorScheme.primary else null
                            )
                            isDark -> null
                            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        shape = RoundedCornerShape(progressCornerRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .liquidGlassSheen(isLiquidGlass, isDark, progressCornerRadius)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (allDone) {
                                        "All items ticked!"
                                    } else {
                                        "${uiState.checkedCount} of ${uiState.totalCount} ticked"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (allDone) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = "${uiState.allUncheckedCount} left",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                strokeCap = StrokeCap.Round,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                            )
                        }
                    }
                }

                // Category filter & grouping strip
                if (uiState.totalCount > 0 && s.showCategoryFilterBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = uiState.groupByCategory,
                            onClick = onToggleGroupByCategory,
                            leadingIcon = {
                                Icon(
                                    imageVector = AppIcons.Category,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Group") },
                            modifier = Modifier.testTag("toggle_group_category_chip")
                        )

                        FilterChip(
                            selected = uiState.selectedCategoryFilter == null,
                            onClick = { onSelectCategoryFilter(null) },
                            label = { Text("All") },
                            modifier = Modifier.testTag("filter_category_all")
                        )

                        uiState.availableCategories.forEach { category ->
                            val isSelected = uiState.selectedCategoryFilter?.code?.equals(
                                category.code,
                                ignoreCase = true
                            ) == true
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCategoryFilter(category.code) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(category.dotColor)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.containerColor(isDark),
                                    selectedLabelColor = category.contentColor(isDark)
                                ),
                                label = { Text(category.label) },
                                modifier = Modifier.testTag("filter_category_${category.code}")
                            )
                        }
                    }
                }

                if (!uiState.isLoading && uiState.totalCount == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "List is empty",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap + below to add items like \"2 kg Tomatoes\", paste a list, or fill from a staple template.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { showPasteMoreSheet = true },
                                modifier = Modifier.testTag("empty_detail_paste_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Paste List", modifier = Modifier.padding(start = 6.dp))
                            }
                            if (templates.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = { showTemplatesSheet = true },
                                    modifier = Modifier.testTag("empty_detail_template_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Bookmarks,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Staples", modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                        }
                        if (smartRebuyPicks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(22.dp))
                            Text(
                                text = "Smart Re-buy Picks",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.widthIn(max = 420.dp)
                            ) {
                                smartRebuyPicks.take(6).forEach { pick ->
                                    val category = remember(pick.category, s.customCategories) {
                                        ShoppingCategory.resolve(pick.category, s.customCategories)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = if (isDark) {
                                            null
                                        } else {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { applyQuickSuggestion(pick) }
                                            .testTag("empty_rebuy_chip_${pick.name}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(category.dotColor)
                                            )
                                            Text(
                                                text = "${pick.name} · ${formatQuantityWithUnit(pick.quantity, pick.unit)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val rowSpacing = when (s.cardDensity) {
                        CardDensity.COMPACT -> 4.dp
                        CardDensity.STANDARD -> 6.dp
                        CardDensity.COMFORTABLE -> 8.dp
                    }
                    val groupedByCategory = remember(
                        uiState.uncheckedItems,
                        uiState.groupByCategory,
                        s.customCategories,
                        s.categoryOrder
                    ) {
                        if (uiState.groupByCategory && uiState.uncheckedItems.isNotEmpty()) {
                            uiState.uncheckedItems
                                .groupBy { ShoppingCategory.resolve(it.category, s.customCategories) }
                                .toSortedMap(
                                    compareBy<CategoryInfo> {
                                        ShoppingCategory.sortOrderIndex(
                                            it.code,
                                            s.customCategories,
                                            s.categoryOrder
                                        )
                                    }.thenBy { it.label.lowercase() }
                                )
                        } else {
                            emptyMap()
                        }
                    }

                    val listState = rememberLazyListState()
                    val canReorder = !uiState.groupByCategory &&
                        uiState.selectedCategoryFilter == null &&
                        uiState.uncheckedItems.size > 1
                    var draggingItemId by remember { mutableStateOf<Long?>(null) }
                    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
                    var localUncheckedItems by remember { mutableStateOf(uiState.uncheckedItems) }
                    LaunchedEffect(uiState.uncheckedItems, draggingItemId) {
                        if (draggingItemId == null) {
                            localUncheckedItems = uiState.uncheckedItems
                        }
                    }

                    LaunchedEffect(draggingItemId) {
                        val activeId = draggingItemId ?: return@LaunchedEffect
                        while (draggingItemId == activeId) {
                            val layoutInfo = listState.layoutInfo
                            val currentInfo = layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == "u_$activeId" }
                            if (currentInfo != null) {
                                val itemTop = currentInfo.offset + draggingOffsetY
                                val itemBottom = itemTop + currentInfo.size
                                val threshold = 90f
                                val scrollDelta = when {
                                    itemTop < layoutInfo.viewportStartOffset + threshold -> -14f
                                    itemBottom > layoutInfo.viewportEndOffset - threshold -> 14f
                                    else -> 0f
                                }
                                if (scrollDelta != 0f) {
                                    val consumed = listState.scrollBy(scrollDelta)
                                    if (consumed != 0f) {
                                        draggingOffsetY += consumed
                                    }
                                }
                            }
                            delay(16)
                        }
                    }

                    fun handleDragDelta(itemId: Long, deltaY: Float) {
                        if (draggingItemId != itemId) return
                        draggingOffsetY += deltaY
                        val layoutInfo = listState.layoutInfo
                        val currentIndex = localUncheckedItems.indexOfFirst { it.id == itemId }
                        if (currentIndex < 0) return
                        val currentInfo = layoutInfo.visibleItemsInfo
                            .firstOrNull { it.key == "u_$itemId" } ?: return
                        val draggedCenter = currentInfo.offset + draggingOffsetY + currentInfo.size / 2f

                        val neighborIndex = when {
                            draggingOffsetY > 0f && currentIndex < localUncheckedItems.lastIndex -> currentIndex + 1
                            draggingOffsetY < 0f && currentIndex > 0 -> currentIndex - 1
                            else -> -1
                        }
                        if (neighborIndex >= 0) {
                            val neighborId = localUncheckedItems[neighborIndex].id
                            val neighborInfo = layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == "u_$neighborId" } ?: return
                            val neighborMid = neighborInfo.offset + neighborInfo.size / 2f
                            val crossed = if (draggingOffsetY > 0f) {
                                draggedCenter > neighborMid
                            } else {
                                draggedCenter < neighborMid
                            }
                            if (crossed) {
                                val mutable = localUncheckedItems.toMutableList()
                                val moved = mutable.removeAt(currentIndex)
                                mutable.add(neighborIndex, moved)
                                localUncheckedItems = mutable
                                draggingOffsetY -= (neighborInfo.offset - currentInfo.offset)
                                if (s.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    }

                    fun commitReorder() {
                        val finalOrder = localUncheckedItems
                        val previousIds = uiState.uncheckedItems.map { it.id }
                        draggingItemId = null
                        draggingOffsetY = 0f
                        if (finalOrder.map { it.id } != previousIds) {
                            onReorderUncheckedItems(finalOrder)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = if (showQuickAddBar) 20.dp else 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(rowSpacing),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.groupByCategory && groupedByCategory.isNotEmpty()) {
                            groupedByCategory.forEach { (category, groupItems) ->
                                item(key = "cat_header_${category.code}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = ChecklistFadeInSpec,
                                                placementSpec = ChecklistPlacementSpec,
                                                fadeOutSpec = ChecklistFadeOutSpec
                                            )
                                            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryTag(category = category, isDark = isDark)
                                        Text(
                                            text = "${groupItems.size} item${if (groupItems.size == 1) "" else "s"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                items(
                                    items = groupItems,
                                    key = { "u_${it.id}" }
                                ) { item ->
                                    val entryKey = "u_${item.id}"
                                    ShoppingItemRow(
                                        item = item,
                                        settings = s,
                                        isDark = isDark,
                                        showCategoryTag = false,
                                        showDragHandle = false,
                                        selectionMode = selectionMode,
                                        isSelected = item.id in selectedItemIds,
                                        onToggleSelection = { toggleSelection(item.id) },
                                        isDragging = false,
                                        isAnyDragging = false,
                                        dragOffsetY = 0f,
                                        isStepperExpanded = !selectionMode && activeStepperItemId == item.id,
                                        onOpenStepper = {
                                            activeStepperItemId = item.id
                                            stepperInteractionNonce++
                                        },
                                        onCloseStepper = { activeStepperItemId = null },
                                        onStepQuantity = { deltaSign ->
                                            stepperInteractionNonce++
                                            onStepItemQuantity(item, deltaSign)
                                        },
                                        onDragStart = {},
                                        onDragDelta = {},
                                        onDragEnd = {},
                                        onToggle = {
                                            if (activeStepperItemId == item.id) activeStepperItemId = null
                                            handleToggleWithEntryPrep(item)
                                        },
                                        onEditItem = {
                                            activeStepperItemId = null
                                            editingItem = item
                                        },
                                        onDelete = {
                                            if (activeStepperItemId == item.id) activeStepperItemId = null
                                            handleDeleteWithUndo(item)
                                        },
                                        animateEntry = entryKey !in initialKeysHolder.keys,
                                        onEntryShown = { initialKeysHolder.keys.add(entryKey) },
                                        commitScope = scope,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = ChecklistFadeInSpec,
                                            placementSpec = ChecklistPlacementSpec,
                                            fadeOutSpec = ChecklistFadeOutSpec
                                        )
                                    )
                                }
                            }
                        } else {
                            items(
                                items = localUncheckedItems,
                                key = { "u_${it.id}" }
                            ) { item ->
                                val isThisDragging = draggingItemId == item.id
                                val isAnyDragging = draggingItemId != null
                                val entryKey = "u_${item.id}"
                                val rowModifier = if (isThisDragging) {
                                    Modifier.zIndex(1f)
                                } else {
                                    Modifier.animateItem(
                                        fadeInSpec = ChecklistFadeInSpec,
                                        placementSpec = ChecklistPlacementSpec,
                                        fadeOutSpec = ChecklistFadeOutSpec
                                    )
                                }
                                ShoppingItemRow(
                                    item = item,
                                    settings = s,
                                    isDark = isDark,
                                    showCategoryTag = true,
                                    showDragHandle = canReorder && !selectionMode,
                                    selectionMode = selectionMode,
                                    isSelected = item.id in selectedItemIds,
                                    onToggleSelection = { toggleSelection(item.id) },
                                    isDragging = isThisDragging,
                                    isAnyDragging = isAnyDragging,
                                    dragOffsetY = if (isThisDragging) draggingOffsetY else 0f,
                                    isStepperExpanded = !selectionMode && activeStepperItemId == item.id,
                                    onOpenStepper = {
                                        activeStepperItemId = item.id
                                        stepperInteractionNonce++
                                    },
                                    onCloseStepper = { activeStepperItemId = null },
                                    onStepQuantity = { deltaSign ->
                                        stepperInteractionNonce++
                                        onStepItemQuantity(item, deltaSign)
                                    },
                                    onDragStart = {
                                        activeStepperItemId = null
                                        if (s.hapticFeedback) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        draggingItemId = item.id
                                        draggingOffsetY = 0f
                                    },
                                    onDragDelta = { deltaY -> handleDragDelta(item.id, deltaY) },
                                    onDragEnd = { commitReorder() },
                                    onToggle = {
                                        if (activeStepperItemId == item.id) activeStepperItemId = null
                                        handleToggleWithEntryPrep(item)
                                    },
                                    onEditItem = {
                                        activeStepperItemId = null
                                        editingItem = item
                                    },
                                    onDelete = {
                                        if (activeStepperItemId == item.id) activeStepperItemId = null
                                        handleDeleteWithUndo(item)
                                    },
                                    animateEntry = entryKey !in initialKeysHolder.keys,
                                    onEntryShown = { initialKeysHolder.keys.add(entryKey) },
                                    commitScope = scope,
                                    modifier = rowModifier
                                )
                            }
                        }

                        if (s.showTickedSection && uiState.checkedItems.isNotEmpty()) {
                            item(key = "checked_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .animateItem(
                                            fadeInSpec = ChecklistFadeInSpec,
                                            placementSpec = ChecklistPlacementSpec,
                                            fadeOutSpec = ChecklistFadeOutSpec
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showCheckedSection = !showCheckedSection }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Ticked (${uiState.checkedItems.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = if (showCheckedSection) {
                                            AppIcons.ExpandLess
                                        } else {
                                            AppIcons.ExpandMore
                                        },
                                        contentDescription = if (showCheckedSection) {
                                            "Collapse ticked items"
                                        } else {
                                            "Expand ticked items"
                                        },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (showCheckedSection) {
                                items(
                                    items = uiState.checkedItems,
                                    key = { "c_${it.id}" }
                                ) { item ->
                                    val entryKey = "c_${item.id}"
                                    ShoppingItemRow(
                                        item = item,
                                        settings = s,
                                        isDark = isDark,
                                        showCategoryTag = true,
                                        showDragHandle = false,
                                        selectionMode = selectionMode,
                                        isSelected = item.id in selectedItemIds,
                                        onToggleSelection = { toggleSelection(item.id) },
                                        isDragging = false,
                                        isAnyDragging = draggingItemId != null,
                                        dragOffsetY = 0f,
                                        isStepperExpanded = !selectionMode && activeStepperItemId == item.id,
                                        onOpenStepper = {
                                            activeStepperItemId = item.id
                                            stepperInteractionNonce++
                                        },
                                        onCloseStepper = { activeStepperItemId = null },
                                        onStepQuantity = { deltaSign ->
                                            stepperInteractionNonce++
                                            onStepItemQuantity(item, deltaSign)
                                        },
                                        onDragStart = {},
                                        onDragDelta = {},
                                        onDragEnd = {},
                                        onToggle = {
                                            if (activeStepperItemId == item.id) activeStepperItemId = null
                                            handleToggleWithEntryPrep(item)
                                        },
                                        onEditItem = {
                                            activeStepperItemId = null
                                            editingItem = item
                                        },
                                        onDelete = {
                                            if (activeStepperItemId == item.id) activeStepperItemId = null
                                            handleDeleteWithUndo(item)
                                        },
                                        animateEntry = entryKey !in initialKeysHolder.keys,
                                        onEntryShown = { initialKeysHolder.keys.add(entryKey) },
                                        commitScope = scope,
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = ChecklistFadeInSpec,
                                            placementSpec = ChecklistPlacementSpec,
                                            fadeOutSpec = ChecklistFadeOutSpec
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showRenameDialog) {
        RenameListDialog(
            currentTitle = uiState.listTitle,
            onDismiss = { showRenameDialog = false },
            onSave = { newTitle ->
                onRenameList(newTitle)
                showRenameDialog = false
            }
        )
    }

    if (showClearTickedConfirm) {
        AlertDialog(
            onDismissRequest = { showClearTickedConfirm = false },
            containerColor = if (isLiquidGlass) {
                LiquidGlassStyle.dialogColor(isDark)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
            title = { Text("Delete ticked items?") },
            text = { Text("Remove all ${uiState.checkedCount} ticked items from this list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearTickedConfirm = false
                        onDeleteAllChecked()
                    },
                    modifier = Modifier.testTag("confirm_clear_ticked_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearTickedConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkDeleteConfirm && selectedItemIds.isNotEmpty()) {
        val deleteCount = selectedItemIds.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            containerColor = if (isLiquidGlass) {
                LiquidGlassStyle.dialogColor(isDark)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
            title = { Text("Delete $deleteCount selected item${if (deleteCount == 1) "" else "s"}?") },
            text = { Text("These items will be permanently removed from \"${uiState.listTitle}\".") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ids = selectedItemIds
                        showBulkDeleteConfirm = false
                        exitSelectionMode()
                        onBulkDeleteItems(ids)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "Deleted $deleteCount item${if (deleteCount == 1) "" else "s"}"
                            )
                        }
                    },
                    modifier = Modifier.testTag("confirm_bulk_delete_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkCategoryDialog && selectedItemIds.isNotEmpty()) {
        val selectedCount = selectedItemIds.size
        BulkCategoryPickerDialog(
            selectedCount = selectedCount,
            categories = orderedCategories,
            onSelectCategory = { category ->
                val ids = selectedItemIds
                showBulkCategoryDialog = false
                exitSelectionMode()
                onBulkRecategorizeItems(ids, category.code)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Moved $selectedCount item${if (selectedCount == 1) "" else "s"} to ${category.label}"
                    )
                }
            },
            onDismiss = { showBulkCategoryDialog = false }
        )
    }

    if (showBulkMoveDialog && selectedItemIds.isNotEmpty()) {
        val selectedCount = selectedItemIds.size
        TargetListPickerDialog(
            title = "Move $selectedCount item${if (selectedCount == 1) "" else "s"}",
            subtitle = "Choose a destination list or move them to a brand new list. Matching unchecked items combine automatically.",
            targetLists = otherLists,
            newListLabel = "Move to a new list",
            onSelectList = { target ->
                val ids = selectedItemIds
                showBulkMoveDialog = false
                exitSelectionMode()
                onBulkMoveItemsToList(ids, target.list.id)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Moved $selectedCount item${if (selectedCount == 1) "" else "s"} to \"${target.list.title}\""
                    )
                }
            },
            onCreateNewList = {
                val ids = selectedItemIds
                showBulkMoveDialog = false
                exitSelectionMode()
                onBulkMoveItemsToNewList(ids)
            },
            onDismiss = { showBulkMoveDialog = false }
        )
    }

    if (showPasteMoreSheet) {
        PasteListSheet(
            title = "Paste List Items",
            initialText = "",
            suggestedListTitle = null,
            showTitleField = false,
            confirmLabel = "Add to List",
            parserOptions = parserOptions,
            autoInferCategory = s.autoInferCategory,
            onDismiss = { showPasteMoreSheet = false },
            onConfirm = { rawText, _ ->
                onAppendVerticalText(rawText)
                showPasteMoreSheet = false
            }
        )
    }

    if (showSaveTemplateDialog) {
        SaveTemplateNameDialog(
            initialName = uiState.listTitle.takeIf { it.isNotBlank() }?.let { "$it Staples" } ?: "Weekly Staples",
            onDismiss = { showSaveTemplateDialog = false },
            onConfirm = { templateTitle ->
                showSaveTemplateDialog = false
                onSaveAsTemplate(templateTitle) { saved ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (saved) {
                                "Saved \"$templateTitle\" to Staple Templates"
                            } else {
                                "Add at least one item before saving a template"
                            }
                        )
                    }
                }
            }
        )
    }

    if (showTemplatesSheet) {
        StapleTemplatesSheet(
            templates = templates,
            customCategories = s.customCategories,
            itemSuggestions = itemSuggestions,
            targetListTitle = uiState.listTitle.ifBlank { "this list" },
            onDismiss = { showTemplatesSheet = false },
            onUseTemplate = { chosen ->
                showTemplatesSheet = false
                onAppendTemplateToList(chosen.template.id) { addedCount ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (addedCount > 0) {
                                "Added $addedCount item${if (addedCount == 1) "" else "s"} from ${chosen.template.title}"
                            } else {
                                "All items from ${chosen.template.title} are already on your list"
                            }
                        )
                    }
                }
            }
        )
    }

    if (showMergeDialog && otherLists.isNotEmpty()) {
        MergeListsDialog(
            sourceListTitle = uiState.listTitle,
            sourceItemCount = uiState.totalCount,
            targetCandidates = otherLists,
            onDismiss = { showMergeDialog = false },
            onConfirm = { target, moveCurrentToTrash ->
                showMergeDialog = false
                onMergeWithList(target.list.id, moveCurrentToTrash)
                if (!moveCurrentToTrash) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Merged items into \"${target.list.title}\"")
                    }
                }
            }
        )
    }

    editingItem?.let { item ->
        ItemQuantityDialog(
            item = item,
            customCategories = s.customCategories,
            onAddCustomCategory = onAddCustomCategory,
            onDismiss = { editingItem = null },
            onSave = { newName, newQty, newUnit, newCategory, newNote ->
                onUpdateItemDetails(item, newName, newQty, newUnit, newCategory, newNote)
                editingItem = null
            },
            onDelete = if (!s.swipeToDeleteEnabled) {
                {
                    editingItem = null
                    handleDeleteWithUndo(item)
                }
            } else {
                null
            }
        )
    }

    if (showAisleOrderDialog) {
        AisleOrderDialog(
            customCategories = s.customCategories,
            currentOrder = s.categoryOrder,
            onSaveOrder = { order ->
                onUpdateCategoryOrder(order)
                scope.launch {
                    snackbarHostState.showSnackbar("Saved custom aisle order")
                }
            },
            onResetOrder = {
                onResetCategoryOrder()
                scope.launch {
                    snackbarHostState.showSnackbar("Aisle order reset to default")
                }
            },
            onDismiss = { showAisleOrderDialog = false }
        )
    }
}

@Composable
private fun BulkSelectionActionBar(
    selectedCount: Int,
    isDark: Boolean,
    onRecategorize: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val enabled = selectedCount > 0
    Surface(
        color = if (isLiquidGlass) {
            LiquidGlassStyle.barColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (isLiquidGlass) LiquidGlassStyle.borderStroke(isDark) else null,
        tonalElevation = if (isLiquidGlass) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("bulk_action_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onRecategorize,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_action_category")
            ) {
                Icon(
                    imageVector = AppIcons.Category,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Category", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onMove,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_action_move")
            ) {
                Icon(
                    imageVector = AppIcons.DriveFileMove,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Move", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onDelete,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(
                        alpha = if (enabled) 0.9f else 0.4f
                    ),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_action_delete")
            ) {
                Icon(
                    imageVector = AppIcons.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private const val CHECKLIST_ENTER_MS = 220
private const val CHECKLIST_CHECK_EXIT_MS = 185
private const val CHECKLIST_DELETE_EXIT_MS = 210

private val ChecklistPlacementSpec = spring<IntOffset>(
    stiffness = Spring.StiffnessMediumLow,
    dampingRatio = Spring.DampingRatioNoBouncy
)
private val ChecklistFadeInSpec = tween<Float>(
    durationMillis = CHECKLIST_ENTER_MS,
    easing = FastOutSlowInEasing
)
private val ChecklistFadeOutSpec = tween<Float>(
    durationMillis = CHECKLIST_CHECK_EXIT_MS,
    easing = FastOutSlowInEasing
)

private enum class ChecklistExitMode {
    NONE,
    CHECK_TOGGLE,
    DELETE
}

private class InitialItemKeysHolder {
    var seeded: Boolean = false
    val keys: MutableSet<String> = mutableSetOf()
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    settings: AppSettings,
    isDark: Boolean,
    showCategoryTag: Boolean,
    showDragHandle: Boolean,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    isDragging: Boolean,
    isAnyDragging: Boolean,
    dragOffsetY: Float,
    isStepperExpanded: Boolean,
    onOpenStepper: () -> Unit,
    onCloseStepper: () -> Unit,
    onStepQuantity: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggle: () -> Unit,
    onEditItem: () -> Unit,
    onDelete: () -> Unit,
    animateEntry: Boolean = false,
    onEntryShown: () -> Unit = {},
    commitScope: CoroutineScope? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val localScope = rememberCoroutineScope()
    val rowScope = commitScope ?: localScope
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    var exitMode by remember(item.id, item.isChecked) { mutableStateOf(ChecklistExitMode.NONE) }
    val visibilityState = remember(item.id, item.isChecked) {
        MutableTransitionState(!animateEntry).apply {
            targetState = true
        }
    }
    LaunchedEffect(item.id, item.isChecked, animateEntry) {
        if (animateEntry) {
            onEntryShown()
        }
    }

    val displayChecked = if (exitMode == ChecklistExitMode.CHECK_TOGGLE) {
        !item.isChecked
    } else {
        item.isChecked
    }
    val checkIconScale by animateFloatAsState(
        targetValue = if (exitMode == ChecklistExitMode.CHECK_TOGGLE) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_icon_scale"
    )

    fun triggerAnimatedToggle() {
        if (exitMode != ChecklistExitMode.NONE) return
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        exitMode = ChecklistExitMode.CHECK_TOGGLE
        visibilityState.targetState = false
        rowScope.launch {
            delay(CHECKLIST_CHECK_EXIT_MS.toLong())
            onToggle()
        }
    }

    fun triggerAnimatedDelete() {
        if (exitMode != ChecklistExitMode.NONE) return
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        exitMode = ChecklistExitMode.DELETE
        visibilityState.targetState = false
        rowScope.launch {
            delay(CHECKLIST_DELETE_EXIT_MS.toLong())
            onDelete()
        }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (settings.swipeToDeleteEnabled && !isAnyDragging && value == SwipeToDismissBoxValue.EndToStart) {
                if (settings.hapticFeedback) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onDelete()
                true
            } else {
                false
            }
        }
    )

    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val itemTone = remember(item.id, item.createdAt, item.sortOrder) {
        SubtlePalette.toneForItem(item.id, item.createdAt, item.sortOrder)
    }
    val uncheckedBase = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val checkedBase = MaterialTheme.colorScheme.surfaceContainerLow
    val uncheckedBg = remember(
        uncheckedBase,
        itemTone,
        isDark,
        isLiquidGlass,
        settings.subtleItemColors,
        settings.tintIntensity
    ) {
        if (isLiquidGlass) {
            LiquidGlassStyle.tintedSurfaceColor(
                tone = itemTone,
                isDark = isDark,
                subtleEnabled = settings.subtleItemColors,
                tintRatio = settings.tintIntensity.ratio
            )
        } else if (settings.subtleItemColors) {
            SubtlePalette.blendedSurface(
                baseSurface = uncheckedBase,
                tone = itemTone,
                isDark = isDark,
                ratio = settings.tintIntensity.ratio
            )
        } else {
            uncheckedBase
        }
    }
    val checkedBg = remember(
        checkedBase,
        itemTone,
        isDark,
        isLiquidGlass,
        settings.subtleItemColors,
        settings.tintIntensity
    ) {
        if (isLiquidGlass) {
            LiquidGlassStyle.tintedSurfaceColor(
                tone = itemTone,
                isDark = isDark,
                subtleEnabled = settings.subtleItemColors,
                tintRatio = settings.tintIntensity.ratio * 0.42f
            ).copy(alpha = if (isDark) 0.46f else 0.44f)
        } else if (settings.subtleItemColors) {
            SubtlePalette.blendedSurface(
                baseSurface = checkedBase,
                tone = itemTone,
                isDark = isDark,
                ratio = settings.tintIntensity.ratio * 0.42f
            )
        } else {
            checkedBase
        }
    }

    val containerColor by animateColorAsState(
        targetValue = if (displayChecked) checkedBg else uncheckedBg,
        animationSpec = tween(140),
        label = "item_bg"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (displayChecked) {
            if (isDark) 0.58f else 0.72f
        } else {
            1f
        },
        animationSpec = tween(140),
        label = "item_alpha"
    )
    val category = remember(item.category, settings.customCategories) {
        ShoppingCategory.resolve(item.category, settings.customCategories)
    }
    val formattedQty = remember(item.quantity, item.unit) {
        formatQuantityWithUnit(item.quantity, item.unit)
    }
    val cornerShape = remember(settings.cardCornerStyle) {
        RoundedCornerShape(settings.cardCornerStyle.radiusDp.dp)
    }
    val rowPadding = when (settings.cardDensity) {
        CardDensity.COMPACT -> PaddingValues(start = 4.dp, end = 8.dp, top = 0.dp, bottom = 0.dp)
        CardDensity.STANDARD -> PaddingValues(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
        CardDensity.COMFORTABLE -> PaddingValues(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
    }

    val enterTransition = fadeIn(animationSpec = ChecklistFadeInSpec) +
        expandVertically(
            animationSpec = spring(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy
            ),
            expandFrom = Alignment.Top,
            clip = !isDragging
        ) +
        scaleIn(
            initialScale = 0.95f,
            animationSpec = ChecklistFadeInSpec
        )
    val exitTransition = when (exitMode) {
        ChecklistExitMode.DELETE ->
            fadeOut(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(CHECKLIST_DELETE_EXIT_MS, easing = FastOutSlowInEasing)
                ) { fullWidth -> -fullWidth / 4 } +
                shrinkVertically(
                    animationSpec = tween(CHECKLIST_DELETE_EXIT_MS, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top
                )
        ChecklistExitMode.CHECK_TOGGLE, ChecklistExitMode.NONE ->
            fadeOut(animationSpec = ChecklistFadeOutSpec) +
                shrinkVertically(
                    animationSpec = tween(CHECKLIST_CHECK_EXIT_MS, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Top
                ) +
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = ChecklistFadeOutSpec
                )
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier.fillMaxWidth()
    ) {
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = settings.swipeToDeleteEnabled && !isAnyDragging && !selectionMode && exitMode == ChecklistExitMode.NONE,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (isDragging) 1.02f else 1f
                scaleX = scale
                scaleY = scale
            }
            .testTag("swipe_item_${item.id}"),
        backgroundContent = {
            val isArmed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val swipeBgColor = if (isArmed) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            }
            val swipeIconTint = if (isArmed) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cornerShape)
                    .background(swipeBgColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = AppIcons.DeleteOutline,
                    contentDescription = stringResource(R.string.delete_item_cd),
                    tint = swipeIconTint
                )
            }
        }
    ) {
        val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
        val primaryColor = MaterialTheme.colorScheme.primary
        val rowCornerRadius = settings.cardCornerStyle.radiusDp.dp
        val rowBorder = remember(
            settings.showCardBorders,
            displayChecked,
            isDragging,
            isSelected,
            selectionMode,
            isDark,
            isLiquidGlass,
            settings.subtleItemColors,
            itemTone,
            outlineVariantColor,
            primaryColor
        ) {
            when {
                isDragging || (selectionMode && isSelected) -> BorderStroke(1.8.dp, primaryColor)
                isLiquidGlass -> LiquidGlassStyle.borderStroke(
                    isDark = isDark,
                    accent = if (settings.subtleItemColors && !displayChecked) itemTone.accent else null
                )
                !settings.showCardBorders -> null
                displayChecked && isDark -> null
                displayChecked -> BorderStroke(1.dp, outlineVariantColor.copy(alpha = 0.7f))
                else -> {
                    val borderColor = if (settings.subtleItemColors) {
                        itemTone.accent.copy(alpha = if (isDark) 0.22f else 0.42f)
                    } else {
                        outlineVariantColor
                    }
                    BorderStroke(1.dp, borderColor)
                }
            }
        }

        Surface(
            shape = cornerShape,
            color = containerColor,
            border = rowBorder,
            shadowElevation = if (isDragging) 8.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cornerShape)
                .liquidGlassSheen(
                    enabled = isLiquidGlass && !displayChecked,
                    isDark = isDark,
                    cornerRadius = rowCornerRadius
                )
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (selectionMode) {
                            onToggleSelection()
                        } else if (isStepperExpanded) {
                            onCloseStepper()
                        }
                    },
                    onLongClick = {
                        if (selectionMode) {
                            onToggleSelection()
                        } else {
                            if (settings.hapticFeedback) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onEditItem()
                        }
                    },
                    onLongClickLabel = if (selectionMode) "Toggle ${item.name} selection" else "Edit ${item.name}"
                )
                .testTag("shopping_item_row_${item.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(rowPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectionMode) {
                            onToggleSelection()
                        } else {
                            triggerAnimatedToggle()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(if (selectionMode) 1f else contentAlpha)
                        .testTag(if (selectionMode) "select_item_${item.id}" else "tick_item_${item.id}")
                ) {
                    Icon(
                        imageVector = when {
                            selectionMode && isSelected -> AppIcons.CheckBox
                            selectionMode -> AppIcons.CheckBoxOutlineBlank
                            displayChecked -> Icons.Rounded.CheckCircle
                            else -> AppIcons.CircleOutlined
                        },
                        contentDescription = when {
                            selectionMode && isSelected -> "Deselect ${item.name}"
                            selectionMode -> "Select ${item.name}"
                            displayChecked -> "Untick ${item.name}"
                            else -> "Tick ${item.name}"
                        },
                        tint = when {
                            selectionMode && isSelected -> MaterialTheme.colorScheme.primary
                            selectionMode -> MaterialTheme.colorScheme.onSurfaceVariant
                            displayChecked -> MaterialTheme.colorScheme.primary
                            isDark -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                        },
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                scaleX = checkIconScale
                                scaleY = checkIconScale
                            }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (displayChecked && settings.strikeThroughTicked) {
                            TextDecoration.LineThrough
                        } else {
                            TextDecoration.None
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.note.isNotBlank()) {
                        Text(
                            text = item.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("item_sub_note_${item.id}")
                        )
                    }
                }

                if (showCategoryTag && settings.showCategoryTags && !isStepperExpanded) {
                    CategoryTag(
                        category = category,
                        isDark = isDark,
                        onClick = onEditItem,
                        modifier = Modifier
                            .alpha(contentAlpha)
                            .testTag("item_category_tag_${item.id}")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Quantity & unit pill: tap opens full editor; long-press reveals inline - / + steppers
                if (isStepperExpanded) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .alpha(contentAlpha)
                            .testTag("inline_stepper_bar_${item.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f))
                                    .clickable {
                                        if (settings.hapticFeedback) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onStepQuantity(-1)
                                    }
                                    .testTag("inline_qty_minus_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Remove,
                                    contentDescription = "Decrease ${item.name} quantity",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onCloseStepper() }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .testTag("inline_qty_value_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = formattedQty,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f))
                                    .clickable {
                                        if (settings.hapticFeedback) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onStepQuantity(1)
                                    }
                                    .testTag("inline_qty_plus_${item.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Increase ${item.name} quantity",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (displayChecked) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        border = if (isDark) {
                            null
                        } else {
                            BorderStroke(
                                1.dp,
                                if (displayChecked) {
                                    MaterialTheme.colorScheme.outlineVariant
                                } else {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                                }
                            )
                        },
                        modifier = Modifier
                            .alpha(contentAlpha)
                            .clip(RoundedCornerShape(9.dp))
                            .combinedClickable(
                                onClick = onEditItem,
                                onLongClick = {
                                    if (settings.hapticFeedback) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    onOpenStepper()
                                },
                                onLongClickLabel = "Adjust ${item.name} quantity inline"
                            )
                            .testTag("qty_pill_${item.id}")
                    ) {
                        Text(
                            text = formattedQty,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (displayChecked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (showDragHandle && !item.isChecked && !isStepperExpanded && !selectionMode) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .pointerInput(item.id) {
                                detectDragGestures(
                                    onDragStart = { currentOnDragStart() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        currentOnDragDelta(dragAmount.y)
                                    },
                                    onDragEnd = { currentOnDragEnd() },
                                    onDragCancel = { currentOnDragEnd() }
                                )
                            }
                            .testTag("drag_handle_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.DragHandle,
                            contentDescription = "Drag to reorder ${item.name}",
                            tint = if (isDragging) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (item.isChecked && !selectionMode) {
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = { triggerAnimatedDelete() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_ticked_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_item_cd),
                            tint = if (isDark) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickAddItemBar(
    isDark: Boolean,
    input: String,
    onInputChange: (String) -> Unit,
    note: String,
    onNoteChange: (String) -> Unit,
    suggestions: List<ItemSuggestion>,
    smartRebuyPicks: List<ItemSuggestion>,
    customCategories: List<com.example.domain.CustomCategory>,
    onApplySuggestion: (ItemSuggestion) -> Unit,
    onPopulateSuggestion: (ItemSuggestion) -> Unit,
    selectedUnit: String?,
    onSelectUnit: (String) -> Unit,
    allCategories: List<CategoryInfo>,
    selectedCategoryCode: String?,
    onSelectCategory: (String) -> Unit,
    manualQty: Double,
    useManualQty: Boolean,
    onStepManualQty: (Double) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val showTypingSuggestions = suggestions.isNotEmpty()
    val showRebuyStrip = !showTypingSuggestions && input.isBlank() && smartRebuyPicks.isNotEmpty()
    val displayedPicks = if (showTypingSuggestions) suggestions else smartRebuyPicks

    Surface(
        tonalElevation = if (isDark && !isLiquidGlass) 3.dp else 0.dp,
        shadowElevation = if (isDark || isLiquidGlass) 0.dp else 6.dp,
        color = when {
            isLiquidGlass -> LiquidGlassStyle.dockColor(isDark)
            isDark -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = when {
            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark = isDark, highlighted = true)
            isDark -> null
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSheen(enabled = isLiquidGlass, isDark = isDark, cornerRadius = 22.dp)
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = showTypingSuggestions || showRebuyStrip) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (showRebuyStrip) {
                            "Smart Re-buy Picks · Tap to add · Hold to edit"
                        } else {
                            "Tap to add · Hold to edit"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayedPicks.forEach { suggestion ->
                            val category = remember(suggestion.category, customCategories) {
                                ShoppingCategory.resolve(suggestion.category, customCategories)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = if (isDark) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = { onApplySuggestion(suggestion) },
                                        onLongClick = { onPopulateSuggestion(suggestion) },
                                        onLongClickLabel = "Edit ${suggestion.name} before adding"
                                    )
                                    .testTag(
                                        if (showRebuyStrip) {
                                            "smart_rebuy_chip_${suggestion.name}"
                                        } else {
                                            "quick_add_suggestion_${suggestion.name}"
                                        }
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(category.dotColor)
                                    )
                                    Text(
                                        text = "${suggestion.name} · ${formatQuantityWithUnit(suggestion.quantity, suggestion.unit)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = input.isNotBlank() ||
                    note.isNotBlank() ||
                    selectedUnit != null ||
                    selectedCategoryCode != null ||
                    useManualQty
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = onNoteChange,
                        placeholder = { Text("Optional sub-note (brand, aisle...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_note_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { onStepManualQty(-1.0) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Remove,
                                        contentDescription = "Decrease quantity",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (useManualQty) formatQuantity(manualQty) else "Auto",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { onStepManualQty(1.0) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Increase quantity",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        ShoppingUnit.quickChoices.forEach { unitChoice ->
                            FilterChip(
                                selected = selectedUnit.equals(unitChoice.code, ignoreCase = true),
                                onClick = { onSelectUnit(unitChoice.code) },
                                label = { Text(unitChoice.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tag:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                        allCategories.forEach { category ->
                            val isSelected = selectedCategoryCode != null &&
                                selectedCategoryCode.equals(category.code, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCategory(category.code) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(category.dotColor)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = category.containerColor(isDark),
                                    selectedLabelColor = category.contentColor(isDark)
                                ),
                                label = { Text(category.label) }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quick_add_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close add item bar"
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text(stringResource(R.string.quick_add_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("quick_add_input")
                )

                FilledIconButton(
                    onClick = onSubmit,
                    enabled = input.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("quick_add_submit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add item"
                    )
                }
            }
        }
    }
}
