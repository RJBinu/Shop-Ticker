package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.domain.CurrencyFormatter
import com.example.domain.DayNameFormatter
import com.example.domain.ItemSuggestion
import com.example.domain.ItemSuggestionEngine
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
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
import com.example.ui.theme.SubtlePalette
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
    onResetCategoryOrder: () -> Unit = {},
    onUpdateListBudget: (Double?) -> Unit = {},
    onUpdateItemUnitPrice: (ShoppingItemEntity, Double?) -> Unit = { _, _ -> },
    onAddQuickItemWithPrice: ((
        rawInput: String,
        overrideQty: Double?,
        overrideUnit: String?,
        overrideCategory: String?,
        overrideNote: String,
        overrideUnitPrice: Double?
    ) -> Unit)? = null,
    onUpdateItemDetailsWithPrice: ((ShoppingItemEntity, String, Double, String, String, String, Double?) -> Unit)? = null,
    onOpenReceiptScanner: () -> Unit = {}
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
    }

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showPasteMoreSheet by remember { mutableStateOf(false) }
    var showClearTickedConfirm by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showAisleOrderDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var quickPriceItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf(setOf<Long>()) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var activeDetailTab by rememberSaveable { mutableIntStateOf(0) }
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
    var quickPriceInput by remember { mutableStateOf("") }
    var selectedUnitOverride by remember { mutableStateOf<String?>(null) }
    var selectedCategoryCodeOverride by remember { mutableStateOf<String?>(null) }
    var manualQtyOverride by remember { mutableDoubleStateOf(1.0) }
    var useManualQty by remember { mutableStateOf(false) }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                quickInput = if (quickInput.isBlank()) spoken else "${quickInput.trim()} $spoken"
                showQuickAddBar = true
            }
        }
    }

    fun launchVoiceQuickAdd() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say item, quantity, or price")
        }
        try {
            voiceInputLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            scope.launch {
                snackbarHostState.showSnackbar("Voice input is not available on this device")
            }
        }
    }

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
        quickPriceInput = ""
        selectedUnitOverride = null
        selectedCategoryCodeOverride = null
        manualQtyOverride = 1.0
        useManualQty = false
    }

    fun submitQuickAdd() {
        val trimmed = quickInput.trim()
        if (trimmed.isEmpty()) return
        val parsedPrice = CurrencyFormatter.parsePrice(quickPriceInput)
        val qtyArg = if (useManualQty) manualQtyOverride else null
        if (onAddQuickItemWithPrice != null) {
            onAddQuickItemWithPrice(
                trimmed,
                qtyArg,
                selectedUnitOverride,
                selectedCategoryCodeOverride,
                quickNote.trim(),
                parsedPrice
            )
        } else {
            onAddQuickItem(
                trimmed,
                qtyArg,
                selectedUnitOverride,
                selectedCategoryCodeOverride,
                quickNote.trim()
            )
        }
        resetQuickAddFields()
    }

    fun applyQuickSuggestion(suggestion: ItemSuggestion) {
        if (s.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        val rememberedPrice = suggestion.lastUnitPrice
        if (onAddQuickItemWithPrice != null && rememberedPrice != null) {
            onAddQuickItemWithPrice(
                suggestion.name,
                suggestion.quantity,
                suggestion.unit,
                suggestion.category,
                suggestion.note,
                rememberedPrice
            )
        } else {
            onAddQuickItem(
                suggestion.name,
                suggestion.quantity,
                suggestion.unit,
                suggestion.category,
                suggestion.note
            )
        }
        resetQuickAddFields()
    }

    fun populateQuickSuggestion(suggestion: ItemSuggestion) {
        if (s.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        quickInput = suggestion.name
        quickNote = suggestion.note
        quickPriceInput = suggestion.lastUnitPrice?.let {
            CurrencyFormatter.formatRawAmount(it, s.currencySymbol)
        }.orEmpty()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((-8).dp)
                        ) {
                        IconButton(
                            onClick = onOpenReceiptScanner,
                            modifier = Modifier.testTag("scan_list_receipt_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.DocumentScanner,
                                contentDescription = "Scan receipt for prices",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = !keepScreenAwake
                                keepScreenAwake = next
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = if (next) {
                                            "Shop Mode on · Screen stays awake"
                                        } else {
                                            "Shop Mode off"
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
                                    "Shop Mode enabled, keeping screen awake"
                                } else {
                                    "Enable Shop Mode and keep screen awake"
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
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Scan receipt for prices") },
                                    leadingIcon = {
                                        Icon(AppIcons.DocumentScanner, contentDescription = null)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onOpenReceiptScanner()
                                    },
                                    modifier = Modifier.testTag("detail_scan_receipt_menu")
                                )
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
                                    text = { Text("Shop Mode (keep awake)") },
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
                    currencySymbol = s.currencySymbol,
                    input = quickInput,
                    onInputChange = { quickInput = it },
                    note = quickNote,
                    onNoteChange = { quickNote = it.take(160) },
                    priceInput = quickPriceInput,
                    onPriceInputChange = { quickPriceInput = it.take(12) },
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
                    onVoiceInput = ::launchVoiceQuickAdd,
                    onSubmit = ::submitQuickAdd,
                    onClose = ::closeQuickAddBar
                )
            }
            AnimatedVisibility(
                visible = keepScreenAwake && !showQuickAddBar && !selectionMode,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                ShopModeCartBar(
                    uiState = uiState,
                    currencySymbol = s.currencySymbol,
                    isDark = isDark,
                    onExitShopMode = { keepScreenAwake = false }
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
                if (!selectionMode) {
                    val budgetLabel = if (uiState.totalEstimatedCost > 0.0) {
                        "Budget · ${CurrencyFormatter.format(uiState.totalEstimatedCost, s.currencySymbol)}"
                    } else {
                        "Budget"
                    }
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        SegmentedButton(
                            selected = activeDetailTab == 0,
                            onClick = { activeDetailTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = AppIcons.Checklist,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("detail_tab_checklist")
                        ) {
                            Text("Checklist", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = activeDetailTab == 1,
                            onClick = { activeDetailTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = AppIcons.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("detail_tab_budget")
                        ) {
                            Text(budgetLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (!selectionMode && activeDetailTab == 1) {
                    ListDetailBudgetTab(
                        uiState = uiState,
                        isDark = isDark,
                        onUpdateListBudget = onUpdateListBudget,
                        onUpdateItemUnitPrice = onUpdateItemUnitPrice,
                        bottomPadding = PaddingValues(bottom = if (showQuickAddBar) 20.dp else 96.dp),
                        onOpenReceiptScanner = onOpenReceiptScanner,
                        onStepItemQuantity = onStepItemQuantity
                    )
                } else {
                // Progress strip
                if (uiState.totalCount > 0 && s.showProgressBars) {
                    val allDone = uiState.checkedCount == uiState.totalCount
                    val progressCornerRadius = s.cardCornerStyle.radiusDp.dp
                    Surface(
                        color = if (isDark) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = if (isDark) {
                            null
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        shape = RoundedCornerShape(progressCornerRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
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
                                        onQuickEditPrice = {
                                            activeStepperItemId = null
                                            quickPriceItem = item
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
                                    onQuickEditPrice = {
                                        activeStepperItemId = null
                                        quickPriceItem = item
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
                                        onQuickEditPrice = {
                                            activeStepperItemId = null
                                            quickPriceItem = item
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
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
            currencySymbol = s.currencySymbol,
            onAddCustomCategory = onAddCustomCategory,
            onDismiss = { editingItem = null },
            onSave = { newName, newQty, newUnit, newCategory, newNote ->
                onUpdateItemDetails(item, newName, newQty, newUnit, newCategory, newNote)
                editingItem = null
            },
            onSaveWithPrice = if (onUpdateItemDetailsWithPrice != null) {
                { newName, newQty, newUnit, newCategory, newNote, newPrice ->
                    onUpdateItemDetailsWithPrice(item, newName, newQty, newUnit, newCategory, newNote, newPrice)
                    editingItem = null
                }
            } else {
                null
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

    quickPriceItem?.let { item ->
        EditItemPriceDialog(
            item = item,
            currencySymbol = s.currencySymbol,
            onDismiss = { quickPriceItem = null },
            onSave = { price ->
                onUpdateItemUnitPrice(item, price)
                quickPriceItem = null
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

