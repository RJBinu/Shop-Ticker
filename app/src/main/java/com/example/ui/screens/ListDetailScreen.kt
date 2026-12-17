package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.CardDensity
import com.example.data.ShoppingItemEntity
import com.example.data.ThemeMode
import com.example.domain.DayNameFormatter
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.domain.formatQuantityWithUnit
import com.example.ui.ListDetailUiState
import com.example.ui.components.CategoryTag
import com.example.ui.components.ItemQuantityDialog
import com.example.ui.components.PasteListSheet
import com.example.ui.theme.SubtlePalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    uiState: ListDetailUiState,
    onBack: () -> Unit,
    onToggleItem: (ShoppingItemEntity) -> Unit,
    onAddQuickItem: (
        rawInput: String,
        overrideQty: Double?,
        overrideUnit: String?,
        overrideCategory: String?
    ) -> Unit,
    onAppendVerticalText: (String) -> Unit,
    onUpdateItemDetails: (ShoppingItemEntity, String, Double, String, String) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onRestoreItem: (ShoppingItemEntity) -> Unit,
    onRenameList: (String) -> Unit,
    onUncheckAll: () -> Unit,
    onDeleteAllChecked: () -> Unit,
    onSelectCategoryFilter: (ShoppingCategory?) -> Unit,
    onToggleGroupByCategory: () -> Unit,
    onBuildCopyText: () -> String,
    onOpenSettings: () -> Unit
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
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var showCheckedSection by remember(s.collapseTickedByDefault) {
        mutableStateOf(!s.collapseTickedByDefault)
    }

    // Quick-Add bar state (hidden by default until + FAB is pressed)
    var showQuickAddBar by remember { mutableStateOf(false) }
    var quickInput by remember { mutableStateOf("") }
    var selectedUnitOverride by remember { mutableStateOf<String?>(null) }
    var selectedCategoryOverride by remember { mutableStateOf<ShoppingCategory?>(null) }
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

    fun submitQuickAdd() {
        val trimmed = quickInput.trim()
        if (trimmed.isEmpty()) return
        onAddQuickItem(
            trimmed,
            if (useManualQty) manualQtyOverride else null,
            selectedUnitOverride,
            selectedCategoryOverride?.code
        )
        quickInput = ""
        selectedUnitOverride = null
        selectedCategoryOverride = null
        manualQtyOverride = 1.0
        useManualQty = false
    }

    fun handleDeleteWithUndo(item: ShoppingItemEntity) {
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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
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
                },
                actions = {
                    IconButton(
                        onClick = { showPasteMoreSheet = true },
                        modifier = Modifier.testTag("paste_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste more items"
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
                            imageVector = Icons.Rounded.ContentCopy,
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
                            onDismissRequest = { showMenu = false }
                        ) {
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
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null)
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
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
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
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !showQuickAddBar,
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
                visible = showQuickAddBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                QuickAddItemBar(
                    isDark = isDark,
                    input = quickInput,
                    onInputChange = { quickInput = it },
                    selectedUnit = selectedUnitOverride,
                    onSelectUnit = { unit ->
                        selectedUnitOverride = if (selectedUnitOverride == unit) null else unit
                    },
                    selectedCategory = selectedCategoryOverride,
                    onSelectCategory = { category ->
                        selectedCategoryOverride =
                            if (selectedCategoryOverride == category) null else category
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
                        shape = RoundedCornerShape(s.cardCornerStyle.radiusDp.dp),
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
                                    imageVector = Icons.Rounded.Category,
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
                            val isSelected = uiState.selectedCategoryFilter == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCategoryFilter(category) },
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
                            text = "Tap the + button to add items like \"2 kg Tomatoes\" or tap the paste icon above to add a vertical list.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val rowSpacing = when (s.cardDensity) {
                        CardDensity.COMPACT -> 4.dp
                        CardDensity.STANDARD -> 6.dp
                        CardDensity.COMFORTABLE -> 8.dp
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = if (showQuickAddBar) 20.dp else 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(rowSpacing),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (uiState.groupByCategory && uiState.uncheckedItems.isNotEmpty()) {
                            val grouped = uiState.uncheckedItems
                                .groupBy { ShoppingCategory.fromCode(it.category) }
                                .toSortedMap(compareBy { it.ordinal })

                            grouped.forEach { (category, groupItems) ->
                                item(key = "cat_header_${category.code}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryTag(category = category)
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
                                    ShoppingItemRow(
                                        item = item,
                                        settings = s,
                                        isDark = isDark,
                                        showCategoryTag = false,
                                        onToggle = {
                                            if (s.hapticFeedback) {
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.TextHandleMove
                                                )
                                            }
                                            onToggleItem(item)
                                        },
                                        onEditItem = { editingItem = item },
                                        onDelete = { handleDeleteWithUndo(item) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        } else {
                            items(
                                items = uiState.uncheckedItems,
                                key = { "u_${it.id}" }
                            ) { item ->
                                ShoppingItemRow(
                                    item = item,
                                    settings = s,
                                    isDark = isDark,
                                    showCategoryTag = true,
                                    onToggle = {
                                        if (s.hapticFeedback) {
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove
                                            )
                                        }
                                        onToggleItem(item)
                                    },
                                    onEditItem = { editingItem = item },
                                    onDelete = { handleDeleteWithUndo(item) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        if (s.showTickedSection && uiState.checkedItems.isNotEmpty()) {
                            item(key = "checked_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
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
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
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
                                    ShoppingItemRow(
                                        item = item,
                                        settings = s,
                                        isDark = isDark,
                                        showCategoryTag = true,
                                        onToggle = {
                                            if (s.hapticFeedback) {
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.TextHandleMove
                                                )
                                            }
                                            onToggleItem(item)
                                        },
                                        onEditItem = { editingItem = item },
                                        onDelete = { handleDeleteWithUndo(item) },
                                        modifier = Modifier.animateItem()
                                    )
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

    if (showPasteMoreSheet) {
        PasteListSheet(
            title = "Add Vertical Items",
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

    editingItem?.let { item ->
        ItemQuantityDialog(
            item = item,
            onDismiss = { editingItem = null },
            onSave = { newName, newQty, newUnit, newCategory ->
                onUpdateItemDetails(item, newName, newQty, newUnit, newCategory)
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
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    settings: AppSettings,
    isDark: Boolean,
    showCategoryTag: Boolean,
    onToggle: () -> Unit,
    onEditItem: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (settings.swipeToDeleteEnabled && value == SwipeToDismissBoxValue.EndToStart) {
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

    val itemTone = remember(item.id, item.createdAt, item.sortOrder) {
        SubtlePalette.toneForItem(item.id, item.createdAt, item.sortOrder)
    }
    val uncheckedBase = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val uncheckedBg = if (settings.subtleItemColors) {
        SubtlePalette.blendedSurface(
            baseSurface = uncheckedBase,
            tone = itemTone,
            isDark = isDark,
            ratio = settings.tintIntensity.ratio
        )
    } else {
        uncheckedBase
    }
    val checkedBg = if (settings.subtleItemColors) {
        SubtlePalette.blendedSurface(
            baseSurface = MaterialTheme.colorScheme.surfaceContainerLow,
            tone = itemTone,
            isDark = isDark,
            ratio = settings.tintIntensity.ratio * 0.42f
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    val containerColor by animateColorAsState(
        targetValue = if (item.isChecked) checkedBg else uncheckedBg,
        label = "item_bg"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (item.isChecked) {
            if (isDark) 0.58f else 0.72f
        } else {
            1f
        },
        label = "item_alpha"
    )
    val category = remember(item.category) {
        ShoppingCategory.fromCode(item.category)
    }
    val cornerShape = RoundedCornerShape(settings.cardCornerStyle.radiusDp.dp)
    val rowPadding = when (settings.cardDensity) {
        CardDensity.COMPACT -> PaddingValues(start = 4.dp, end = 10.dp, top = 0.dp, bottom = 0.dp)
        CardDensity.STANDARD -> PaddingValues(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
        CardDensity.COMFORTABLE -> PaddingValues(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = settings.swipeToDeleteEnabled,
        modifier = modifier
            .fillMaxWidth()
            .testTag("swipe_item_${item.id}"),
        backgroundContent = {
            val isArmed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val swipeBgColor by animateColorAsState(
                targetValue = if (isArmed) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                label = "swipe_delete_bg"
            )
            val swipeIconTint by animateColorAsState(
                targetValue = if (isArmed) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                },
                label = "swipe_delete_tint"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cornerShape)
                    .background(swipeBgColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.delete_item_cd),
                    tint = swipeIconTint
                )
            }
        }
    ) {
        val borderColor = if (settings.subtleItemColors) {
            itemTone.accent.copy(alpha = if (isDark) 0.22f else 0.42f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
        val rowBorder = when {
            !settings.showCardBorders -> null
            item.isChecked && isDark -> null
            item.isChecked -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            else -> BorderStroke(1.dp, borderColor)
        }

        Surface(
            shape = cornerShape,
            color = containerColor,
            border = rowBorder,
            shadowElevation = if (isDark || item.isChecked) 0.dp else 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cornerShape)
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = {
                        if (settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onEditItem()
                    },
                    onLongClickLabel = "Edit ${item.name}"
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
                    onClick = onToggle,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(contentAlpha)
                        .testTag("tick_item_${item.id}")
                ) {
                    Icon(
                        imageVector = if (item.isChecked) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Outlined.Circle
                        },
                        contentDescription = if (item.isChecked) {
                            "Untick ${item.name}"
                        } else {
                            "Tick ${item.name}"
                        },
                        tint = when {
                            item.isChecked -> MaterialTheme.colorScheme.primary
                            isDark -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                        },
                        modifier = Modifier.size(28.dp)
                    )
                }

                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.isChecked && settings.strikeThroughTicked) {
                        TextDecoration.LineThrough
                    } else {
                        TextDecoration.None
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                        .padding(end = 6.dp)
                )

                if (showCategoryTag && settings.showCategoryTags) {
                    CategoryTag(
                        category = category,
                        onClick = onEditItem,
                        modifier = Modifier
                            .alpha(contentAlpha)
                            .testTag("item_category_tag_${item.id}")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Tappable Quantity & Unit pill (opens item editor for qty/unit/category)
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    border = if (isDark) {
                        null
                    } else {
                        BorderStroke(
                            1.dp,
                            if (item.isChecked) {
                                MaterialTheme.colorScheme.outlineVariant
                            } else {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                            }
                        )
                    },
                    modifier = Modifier
                        .alpha(contentAlpha)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onEditItem)
                        .testTag("qty_pill_${item.id}")
                ) {
                    Text(
                        text = formatQuantityWithUnit(item.quantity, item.unit),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isChecked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                if (item.isChecked) {
                    Spacer(modifier = Modifier.width(2.dp))
                    IconButton(
                        onClick = {
                            if (settings.hapticFeedback) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onDelete()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_ticked_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_item_cd),
                            tint = if (isDark) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                            } else {
                                Color(0xFFE55353)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddItemBar(
    isDark: Boolean,
    input: String,
    onInputChange: (String) -> Unit,
    selectedUnit: String?,
    onSelectUnit: (String) -> Unit,
    selectedCategory: ShoppingCategory?,
    onSelectCategory: (ShoppingCategory) -> Unit,
    manualQty: Double,
    useManualQty: Boolean,
    onStepManualQty: (Double) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    Surface(
        tonalElevation = if (isDark) 3.dp else 0.dp,
        shadowElevation = if (isDark) 0.dp else 6.dp,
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
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = input.isNotBlank() ||
                    selectedUnit != null ||
                    selectedCategory != null ||
                    useManualQty
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                IconButton(
                                    onClick = { onStepManualQty(-1.0) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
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
                                IconButton(
                                    onClick = { onStepManualQty(1.0) },
                                    modifier = Modifier.size(34.dp)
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
                        ShoppingCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCategory(category) },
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
