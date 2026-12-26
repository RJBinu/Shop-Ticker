package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuditRecordEntity
import com.example.data.ShoppingListWithItems
import com.example.data.ThemeMode
import com.example.domain.AuditBucket
import com.example.domain.AuditComputationResult
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.AuditViewMode
import com.example.domain.CategoryAuditStat
import com.example.domain.CustomCategory
import com.example.domain.DayNameFormatter
import com.example.domain.GroupedAuditItem
import com.example.domain.ShoppingCategory
import com.example.domain.SortDirection
import com.example.domain.formatQuantityWithUnit
import com.example.ui.AuditUiState
import com.example.ui.components.CategoryTag
import com.example.ui.components.MathConfirmWarningDialog
import com.example.ui.components.TargetListPickerDialog
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.SubtlePalette
import com.example.ui.theme.liquidGlassSheen
import kotlinx.coroutines.launch
import com.example.ui.theme.AppIcons

private data class AuditReAddRequest(
    val name: String,
    val quantity: Double,
    val unit: String,
    val category: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuditScreen(
    uiState: AuditUiState,
    onBack: () -> Unit,
    onSelectPeriod: (AuditPeriod) -> Unit,
    onStepPeriod: (Int) -> Unit,
    onSelectViewMode: (AuditViewMode) -> Unit,
    onSelectSortField: (AuditSortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onSelectUnitFilter: (String?) -> Unit,
    onSelectListFilter: (String?) -> Unit,
    onClearAllFilters: () -> Unit,
    onDeleteAuditRecord: (Long) -> Unit,
    onClearAuditHistory: () -> Unit,
    targetLists: List<ShoppingListWithItems> = emptyList(),
    onAddAuditItemToList: (targetListId: Long?, name: String, quantity: Double, unit: String, category: String) -> Unit = { _, _, _, _, _ -> },
    onOpenList: (Long) -> Unit = {}
) {
    val controls = uiState.controls
    val analytics = uiState.analytics
    val settings = uiState.settings
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
        ThemeMode.LIQUID_GLASS -> systemDark
    }
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var showClearDialog by remember { mutableStateOf(false) }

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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("audit_back_button")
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
                            text = stringResource(R.string.audit_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${analytics.totalEntries} shopped · ${analytics.uniqueItemCount} unique items",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (uiState.totalAllTimeCount > 0) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("audit_clear_all_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteSweep,
                                contentDescription = "Clear audit history",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        AuditTabContent(
            uiState = uiState,
            onSelectPeriod = onSelectPeriod,
            onStepPeriod = onStepPeriod,
            onSelectViewMode = onSelectViewMode,
            onSelectSortField = onSelectSortField,
            onToggleSortDirection = onToggleSortDirection,
            onSearchQueryChange = onSearchQueryChange,
            onSelectCategoryFilter = onSelectCategoryFilter,
            onSelectUnitFilter = onSelectUnitFilter,
            onSelectListFilter = onSelectListFilter,
            onClearAllFilters = onClearAllFilters,
            onDeleteAuditRecord = onDeleteAuditRecord,
            targetLists = targetLists,
            onAddAuditItemToList = onAddAuditItemToList,
            onOpenList = onOpenList,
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
    }

    if (showClearDialog) {
        MathConfirmWarningDialog(
            title = "Clear shopping audit history?",
            message = "This permanently deletes all ${uiState.totalAllTimeCount} recorded audit entries without removing items from your active shopping lists.",
            confirmLabel = "Clear Audit",
            confirmTestTag = "confirm_clear_audit_button",
            onDismiss = { showClearDialog = false },
            onConfirm = {
                showClearDialog = false
                onClearAuditHistory()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditTabContent(
    uiState: AuditUiState,
    onSelectPeriod: (AuditPeriod) -> Unit,
    onStepPeriod: (Int) -> Unit,
    onSelectViewMode: (AuditViewMode) -> Unit,
    onSelectSortField: (AuditSortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategoryFilter: (String?) -> Unit,
    onSelectUnitFilter: (String?) -> Unit,
    onSelectListFilter: (String?) -> Unit,
    onClearAllFilters: () -> Unit,
    onDeleteAuditRecord: (Long) -> Unit,
    targetLists: List<ShoppingListWithItems> = emptyList(),
    onAddAuditItemToList: (targetListId: Long?, name: String, quantity: Double, unit: String, category: String) -> Unit = { _, _, _, _, _ -> },
    onOpenList: (Long) -> Unit = {},
    onAuditItemAdded: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val controls = uiState.controls
    val analytics = uiState.analytics
    val settings = uiState.settings
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
        ThemeMode.LIQUID_GLASS -> systemDark
    }
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var showFiltersPanel by remember { mutableStateOf(false) }
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showUnitDropdown by remember { mutableStateOf(false) }
    var showListDropdown by remember { mutableStateOf(false) }
    var reAddTarget by remember { mutableStateOf<AuditReAddRequest?>(null) }
    var openListPickerTarget by remember {
        mutableStateOf<Pair<GroupedAuditItem, List<ShoppingListWithItems>>?>(null)
    }
    val focusManager = LocalFocusManager.current

    fun resolveActiveList(listId: Long, listTitle: String): ShoppingListWithItems? {
        return targetLists.firstOrNull { it.list.id == listId }
            ?: targetLists.firstOrNull { it.list.title.equals(listTitle, ignoreCase = true) }
    }

    var searchFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = controls.searchQuery,
                selection = TextRange(controls.searchQuery.length)
            )
        )
    }
    LaunchedEffect(controls.searchQuery) {
        if (controls.searchQuery != searchFieldValue.text) {
            searchFieldValue = TextFieldValue(
                text = controls.searchQuery,
                selection = TextRange(controls.searchQuery.length)
            )
        }
    }

    val isSearching = searchFieldValue.text.isNotBlank()
    val handleClearSearch: () -> Unit = {
        searchFieldValue = TextFieldValue("")
        onSearchQueryChange("")
    }
    val handleClearAllFilters: () -> Unit = {
        searchFieldValue = TextFieldValue("")
        onClearAllFilters()
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            // Pinned search input stays stationary while typing so keyboard insets and list updates never shift focus/cursor.
            OutlinedTextField(
                value = searchFieldValue,
                onValueChange = { next ->
                    searchFieldValue = next
                    onSearchQueryChange(next.text)
                },
                placeholder = { Text("Search items, lists, units, or categories") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchFieldValue.text.isNotEmpty()) {
                        IconButton(
                            onClick = handleClearSearch,
                            modifier = Modifier.testTag("audit_clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = when {
                        isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark, elevated = true)
                        isDark -> Color.Transparent
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    unfocusedContainerColor = when {
                        isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                        isDark -> Color.Transparent
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("audit_search_input")
            )

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // 1. Timeframe switcher: Week | Month | Year | All
                item(key = "period_selector") {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audit_period_row")
                    ) {
                        AuditPeriod.entries.forEachIndexed { index, period ->
                            SegmentedButton(
                                selected = controls.period == period,
                                onClick = { onSelectPeriod(period) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AuditPeriod.entries.size
                                ),
                                modifier = Modifier.testTag("audit_period_${period.name.lowercase()}")
                            ) {
                                Text(
                                    text = period.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Period Window Navigator (< Dec 14 – Dec 20, 2026 >)
                if (!isSearching && controls.period != AuditPeriod.ALL) {
                    item(key = "period_navigator") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                                isDark -> MaterialTheme.colorScheme.surfaceContainerLow
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = if (isLiquidGlass) {
                                LiquidGlassStyle.borderStroke(isDark)
                            } else {
                                BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(
                                        alpha = if (isDark) 0.6f else 1f
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSheen(isLiquidGlass, isDark, 16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { onStepPeriod(-1) },
                                    modifier = Modifier.testTag("audit_prev_period_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.ChevronLeft,
                                        contentDescription = "Previous ${controls.period.label.lowercase()}"
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = analytics.periodWindow.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = analytics.periodWindow.relativeHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onStepPeriod(1) },
                                    enabled = controls.periodOffset < 0,
                                    modifier = Modifier.testTag("audit_next_period_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.ChevronRight,
                                        contentDescription = "Next ${controls.period.label.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Analytics Overview Card + Bar Chart
                if (!isSearching) {
                    item(key = "summary_card") {
                        AuditOverviewCard(
                            analytics = analytics,
                            period = controls.period,
                            isDark = isDark
                        )
                    }
                }

                // 4. Category Breakdown (clickable to filter)
                if (!isSearching && analytics.categoryBreakdown.isNotEmpty()) {
                    item(key = "category_breakdown") {
                        CategoryBreakdownCard(
                            stats = analytics.categoryBreakdown,
                            selectedCategoryCode = controls.categoryCodeFilter,
                            onSelectCategory = onSelectCategoryFilter,
                            isDark = isDark
                        )
                    }
                }

                // 5. View Mode, Sort-by-Everything Controls, and Input Filters
                item(key = "controls_panel") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Log vs Grouped View + Filter Drawer Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                                AuditViewMode.entries.forEachIndexed { idx, mode ->
                                    SegmentedButton(
                                        selected = controls.viewMode == mode,
                                        onClick = { onSelectViewMode(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = idx,
                                            count = AuditViewMode.entries.size
                                        ),
                                        modifier = Modifier.testTag("audit_view_${mode.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = mode.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            val activeFilterCount = listOfNotNull(
                                controls.categoryCodeFilter,
                                controls.unitFilter,
                                controls.listTitleFilter
                            ).size
                            FilterChip(
                                selected = showFiltersPanel || activeFilterCount > 0,
                                onClick = { showFiltersPanel = !showFiltersPanel },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters"
                                    )
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("audit_toggle_filters_button")
                            )
                        }

                        // Expandable Input Filters (Category, Unit, List)
                        AnimatedVisibility(visible = showFiltersPanel || controls.hasActiveDropdownFilters) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = when {
                                    isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                                    isDark -> MaterialTheme.colorScheme.surfaceContainerLow
                                    else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = when {
                                    isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                    isDark -> null
                                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSheen(isLiquidGlass, isDark, 16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Filter by inputs",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        // Category filter menu
                                        val selectedCatInfo = remember(
                                            controls.categoryCodeFilter,
                                            settings.customCategories
                                        ) {
                                            controls.categoryCodeFilter?.let {
                                                ShoppingCategory.resolve(it, settings.customCategories)
                                            }
                                        }
                                        val allCategories = remember(settings.customCategories) {
                                            ShoppingCategory.allCategories(settings.customCategories)
                                        }
                                        Box {
                                            FilterChip(
                                                selected = selectedCatInfo != null,
                                                onClick = { showCategoryDropdown = true },
                                                label = {
                                                    Text(
                                                        selectedCatInfo?.let { "Category: ${it.label}" }
                                                            ?: "Category: All"
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_filter_category_chip")
                                            )
                                            DropdownMenu(
                                                expanded = showCategoryDropdown,
                                                onDismissRequest = { showCategoryDropdown = false },
                                                shape = RoundedCornerShape(16.dp),
                                                containerColor = if (isLiquidGlass) {
                                                    LiquidGlassStyle.dialogColor(isDark)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("All categories") },
                                                    onClick = {
                                                        showCategoryDropdown = false
                                                        if (controls.categoryCodeFilter != null) {
                                                            onSelectCategoryFilter(controls.categoryCodeFilter)
                                                        }
                                                    }
                                                )
                                                allCategories.forEach { cat ->
                                                    DropdownMenuItem(
                                                        text = { Text(cat.label) },
                                                        leadingIcon = {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(10.dp)
                                                                    .clip(CircleShape)
                                                                    .background(cat.dotColor)
                                                            )
                                                        },
                                                        onClick = {
                                                            showCategoryDropdown = false
                                                            if (!controls.categoryCodeFilter.equals(cat.code, ignoreCase = true)) {
                                                                onSelectCategoryFilter(cat.code)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        // Unit filter menu
                                        Box {
                                            FilterChip(
                                                selected = controls.unitFilter != null,
                                                onClick = { showUnitDropdown = true },
                                                label = {
                                                    Text(
                                                        controls.unitFilter?.let { "Unit: $it" } ?: "Unit: All"
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_filter_unit_chip")
                                            )
                                            DropdownMenu(
                                                expanded = showUnitDropdown,
                                                onDismissRequest = { showUnitDropdown = false },
                                                shape = RoundedCornerShape(16.dp),
                                                containerColor = if (isLiquidGlass) {
                                                    LiquidGlassStyle.dialogColor(isDark)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("All units") },
                                                    onClick = {
                                                        showUnitDropdown = false
                                                        onSelectUnitFilter(null)
                                                    }
                                                )
                                                analytics.availableUnits.forEach { unit ->
                                                    DropdownMenuItem(
                                                        text = { Text(unit) },
                                                        onClick = {
                                                            showUnitDropdown = false
                                                            if (!controls.unitFilter.equals(unit, ignoreCase = true)) {
                                                                onSelectUnitFilter(unit)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        // List filter menu
                                        Box {
                                            FilterChip(
                                                selected = controls.listTitleFilter != null,
                                                onClick = { showListDropdown = true },
                                                label = {
                                                    Text(
                                                        controls.listTitleFilter?.let { "List: $it" }
                                                            ?: "List: All",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_filter_list_chip")
                                            )
                                            DropdownMenu(
                                                expanded = showListDropdown,
                                                onDismissRequest = { showListDropdown = false },
                                                shape = RoundedCornerShape(16.dp),
                                                containerColor = if (isLiquidGlass) {
                                                    LiquidGlassStyle.dialogColor(isDark)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("All lists") },
                                                    onClick = {
                                                        showListDropdown = false
                                                        onSelectListFilter(null)
                                                    }
                                                )
                                                analytics.availableLists.forEach { listTitle ->
                                                    DropdownMenuItem(
                                                        text = { Text(listTitle) },
                                                        onClick = {
                                                            showListDropdown = false
                                                            if (!controls.listTitleFilter.equals(listTitle, ignoreCase = true)) {
                                                                onSelectListFilter(listTitle)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        if (controls.hasActiveFilters) {
                                            FilterChip(
                                                selected = false,
                                                onClick = handleClearAllFilters,
                                                label = { Text("Reset filters") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_clear_filters_chip")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Sort by ALL item attributes + Asc/Desc Direction button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Sort:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuditSortField.entries.forEach { field ->
                                    val selected = controls.sortField == field
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectSortField(field) },
                                        label = { Text(field.label) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("audit_sort_${field.name.lowercase()}")
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onToggleSortDirection)
                                    .testTag("audit_sort_direction_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (controls.sortDirection == SortDirection.ASCENDING) {
                                            AppIcons.ArrowUpward
                                        } else {
                                            AppIcons.ArrowDownward
                                        },
                                        contentDescription = "Sort direction: ${controls.sortDirection.label}",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = controls.sortDirection.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Empty State or List of Shopped Items
                val isEmptyResults = if (controls.viewMode == AuditViewMode.ENTRIES) {
                    analytics.filteredEntries.isEmpty()
                } else {
                    analytics.groupedItems.isEmpty()
                }

                if (isEmptyResults) {
                    item(key = "audit_empty") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = when {
                                isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                                isDark -> MaterialTheme.colorScheme.surfaceContainerLow
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = when {
                                isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                isDark -> null
                                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .liquidGlassSheen(isLiquidGlass, isDark, 20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (uiState.totalAllTimeCount == 0) {
                                        "No shopped items recorded yet"
                                    } else {
                                        "No shopped items match this period or filter"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (uiState.totalAllTimeCount == 0) {
                                        "Tick items off in any shopping list and they will automatically appear here for weekly, monthly, and yearly auditing."
                                    } else {
                                        "Try switching to another week, month, or year, or reset your active filters."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (controls.hasActiveFilters) {
                                    TextButton(onClick = handleClearAllFilters) {
                                        Text("Reset filters")
                                    }
                                }
                            }
                        }
                    }
                } else if (controls.viewMode == AuditViewMode.ENTRIES) {
                    items(
                        items = analytics.filteredEntries,
                        key = { "audit_entry_${it.id}" }
                    ) { record ->
                        AuditEntryRow(
                            record = record,
                            customCategories = settings.customCategories,
                            isDark = isDark,
                            onClick = {
                                focusManager.clearFocus()
                                val match = resolveActiveList(record.listId, record.listTitle)
                                if (match != null) {
                                    onOpenList(match.list.id)
                                } else {
                                    onAuditItemAdded("\"${record.listTitle}\" is no longer available")
                                }
                            },
                            onAddToList = {
                                reAddTarget = AuditReAddRequest(
                                    name = record.itemName,
                                    quantity = record.quantity,
                                    unit = record.unit,
                                    category = record.category
                                )
                            },
                            onDelete = { onDeleteAuditRecord(record.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                } else {
                    items(
                        items = analytics.groupedItems,
                        key = { "audit_group_${it.key}" }
                    ) { grouped ->
                        val defaultQty = if (grouped.purchaseCount > 0) {
                            (grouped.totalQuantity / grouped.purchaseCount).coerceAtLeast(1.0)
                        } else {
                            grouped.totalQuantity.coerceAtLeast(1.0)
                        }
                        GroupedAuditRow(
                            grouped = grouped,
                            isDark = isDark,
                            onClick = {
                                focusManager.clearFocus()
                                val filteredMatch = controls.listTitleFilter?.let { filterTitle ->
                                    targetLists.firstOrNull {
                                        it.list.title.equals(filterTitle, ignoreCase = true)
                                    }
                                }
                                if (filteredMatch != null) {
                                    onOpenList(filteredMatch.list.id)
                                    return@GroupedAuditRow
                                }
                                val matchedLists = if (grouped.listRefs.isNotEmpty()) {
                                    grouped.listRefs
                                        .mapNotNull { ref -> resolveActiveList(ref.listId, ref.listTitle) }
                                        .distinctBy { it.list.id }
                                } else {
                                    grouped.listTitles
                                        .mapNotNull { title ->
                                            targetLists.firstOrNull {
                                                it.list.title.equals(title, ignoreCase = true)
                                            }
                                        }
                                        .distinctBy { it.list.id }
                                }
                                when (matchedLists.size) {
                                    0 -> onAuditItemAdded("No active list found for \"${grouped.itemName}\"")
                                    1 -> onOpenList(matchedLists.first().list.id)
                                    else -> openListPickerTarget = grouped to matchedLists
                                }
                            },
                            onAddToList = {
                                reAddTarget = AuditReAddRequest(
                                    name = grouped.itemName,
                                    quantity = defaultQty,
                                    unit = grouped.unit,
                                    category = grouped.category.code
                                )
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    reAddTarget?.let { req ->
        TargetListPickerDialog(
            title = "Add \"${req.name}\" to list",
            subtitle = "${formatQuantityWithUnit(req.quantity, req.unit)} · Pick an active list or start a new one.",
            targetLists = targetLists,
            newListLabel = "Create a new list with this item",
            onSelectList = { target ->
                reAddTarget = null
                onAddAuditItemToList(
                    target.list.id,
                    req.name,
                    req.quantity,
                    req.unit,
                    req.category
                )
                onAuditItemAdded("Added ${req.name} to \"${target.list.title}\"")
            },
            onCreateNewList = {
                reAddTarget = null
                onAddAuditItemToList(
                    null,
                    req.name,
                    req.quantity,
                    req.unit,
                    req.category
                )
                onAuditItemAdded("Created a new list with ${req.name}")
            },
            onDismiss = { reAddTarget = null }
        )
    }

    openListPickerTarget?.let { (grouped, matchingLists) ->
        TargetListPickerDialog(
            title = "Open list for \"${grouped.itemName}\"",
            subtitle = "This item appears in ${matchingLists.size} active lists. Choose one to open.",
            targetLists = matchingLists,
            onSelectList = { target ->
                openListPickerTarget = null
                onOpenList(target.list.id)
            },
            onCreateNewList = null,
            onDismiss = { openListPickerTarget = null },
            icon = Icons.Rounded.ShoppingCart
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuditOverviewCard(
    analytics: AuditComputationResult,
    period: AuditPeriod,
    isDark: Boolean
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val gradientColors = if (isLiquidGlass) {
        listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f),
            LiquidGlassStyle.surfaceColor(isDark)
        )
    } else {
        listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.78f),
            if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
        )
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(
                isDark = isDark,
                highlighted = true,
                accent = MaterialTheme.colorScheme.primary
            )
        } else {
            BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.2f else 0.38f)
            )
        },
        shadowElevation = if (isDark || isLiquidGlass) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSheen(isLiquidGlass, isDark, 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuditStatTile(
                    label = "Shopped",
                    value = "${analytics.totalEntries}",
                    modifier = Modifier.weight(1f)
                )
                AuditStatTile(
                    label = "Unique Items",
                    value = "${analytics.uniqueItemCount}",
                    modifier = Modifier.weight(1f)
                )
                AuditStatTile(
                    label = "Top Category",
                    value = analytics.categoryBreakdown.firstOrNull()?.category?.label ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }

            if (analytics.unitTotals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quantity totals by unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        analytics.unitTotals.take(8).forEach { unitStat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                            ) {
                                Text(
                                    text = formatQuantityWithUnit(
                                        unitStat.totalQuantity,
                                        unitStat.unit
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (analytics.timelineBuckets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val caption = when (period) {
                        AuditPeriod.WEEK -> "Daily activity"
                        AuditPeriod.MONTH -> "Weekly breakdown"
                        AuditPeriod.YEAR -> "Monthly breakdown"
                        AuditPeriod.ALL -> "Recent months"
                    }
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TimelineBarChart(buckets = analytics.timelineBuckets)
                }
            }
        }
    }
}

@Composable
private fun AuditStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isLiquidGlass) {
            LiquidGlassStyle.surfaceColor(isDark, elevated = true)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.90f)
        },
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(isDark)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineBarChart(buckets: List<AuditBucket>) {
    val maxCount = (buckets.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        buckets.forEach { bucket ->
            val targetFraction = (bucket.count.toFloat() / maxCount.toFloat())
                .let { if (bucket.count > 0) it.coerceAtLeast(0.12f) else 0.04f }
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = tween(200),
                label = "bar_${bucket.label}"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (bucket.count > 0) {
                    Text(
                        text = "${bucket.count}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .fillMaxHeight(animatedFraction)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                if (bucket.count > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                }
                            )
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    stats: List<CategoryAuditStat>,
    selectedCategoryCode: String?,
    onSelectCategory: (String?) -> Unit,
    isDark: Boolean
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = when {
            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
            isDark -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = when {
            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
            isDark -> null
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        shadowElevation = if (isDark || isLiquidGlass) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSheen(isLiquidGlass, isDark, 18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "By category (tap to filter)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            stats.take(5).forEach { stat ->
                val isSelected = selectedCategoryCode != null &&
                    stat.category.code.equals(selectedCategoryCode, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectCategory(stat.category.code) }
                        .background(
                            if (isSelected) {
                                stat.category.containerColor(isDark).copy(alpha = if (isDark) 0.55f else 0.85f)
                            } else if (isLiquidGlass) {
                                Color.Transparent
                            } else if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(stat.category.dotColor)
                    )
                    Text(
                        text = stat.category.label,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.width(88.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LinearProgressIndicator(
                        progress = { stat.share },
                        strokeCap = StrokeCap.Round,
                        color = stat.category.dotColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                    )
                    Text(
                        text = "${stat.count}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditEntryRow(
    record: AuditRecordEntity,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onClick: () -> Unit,
    onAddToList: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val category = remember(record.category, customCategories) {
        ShoppingCategory.resolve(record.category, customCategories)
    }
    val tone = remember(record.id, record.shoppedAt) {
        SubtlePalette.toneForItem(record.id, record.shoppedAt, 0)
    }
    val baseRowSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardColor = remember(baseRowSurface, tone, isDark, isLiquidGlass) {
        if (isLiquidGlass) {
            LiquidGlassStyle.tintedSurfaceColor(
                tone = tone,
                isDark = isDark,
                subtleEnabled = true,
                tintRatio = 0.35f
            )
        } else {
            SubtlePalette.blendedSurface(
                baseSurface = baseRowSurface,
                tone = tone,
                isDark = isDark,
                ratio = 0.35f
            )
        }
    }
    val formattedShoppedAt = remember(record.shoppedAt) {
        DayNameFormatter.formatDateTimeSubtitle(record.shoppedAt)
    }
    val formattedQty = remember(record.quantity, record.unit) {
        formatQuantityWithUnit(record.quantity, record.unit)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(isDark = isDark, accent = tone.accent)
        } else {
            BorderStroke(
                1.dp,
                tone.accent.copy(alpha = if (isDark) 0.2f else 0.42f)
            )
        },
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSheen(isLiquidGlass, isDark, 16.dp)
            .testTag("audit_entry_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = record.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CategoryTag(category = category, isDark = isDark)
                }
                Text(
                    text = "${record.listTitle} · $formattedShoppedAt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = formattedQty,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            IconButton(
                onClick = onAddToList,
                modifier = Modifier.testTag("audit_add_entry_${record.id}")
            ) {
                Icon(
                    imageVector = AppIcons.AddShoppingCart,
                    contentDescription = "Add ${record.itemName} to a shopping list",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_audit_entry_${record.id}")
            ) {
                Icon(
                    imageVector = AppIcons.DeleteOutline,
                    contentDescription = "Delete audit entry",
                    tint = if (isDark) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupedAuditRow(
    grouped: GroupedAuditItem,
    isDark: Boolean,
    onClick: () -> Unit,
    onAddToList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val lowestSurface = MaterialTheme.colorScheme.surfaceContainerLowest
    val rowBg = remember(grouped.category, isDark, isLiquidGlass, lowestSurface) {
        if (isLiquidGlass) {
            androidx.compose.ui.graphics.lerp(
                LiquidGlassStyle.surfaceColor(isDark),
                grouped.category.containerColor(isDark),
                0.28f
            ).copy(alpha = if (isDark) 0.65f else 0.66f)
        } else if (isDark) {
            grouped.category.containerColor(true).copy(alpha = 0.25f)
        } else {
            androidx.compose.ui.graphics.lerp(
                lowestSurface,
                grouped.category.containerColor(false),
                0.45f
            )
        }
    }
    val formattedLastTime = remember(grouped.latestShoppedAt) {
        DayNameFormatter.formatBackupTime(grouped.latestShoppedAt)
    }
    val formattedTotalQty = remember(grouped.totalQuantity, grouped.unit) {
        formatQuantityWithUnit(grouped.totalQuantity, grouped.unit)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = rowBg,
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(isDark = isDark, accent = grouped.category.dotColor)
        } else {
            BorderStroke(
                1.dp,
                grouped.category.dotColor.copy(alpha = if (isDark) 0.25f else 0.45f)
            )
        },
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSheen(isLiquidGlass, isDark, 16.dp)
            .testTag("audit_grouped_${grouped.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = grouped.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CategoryTag(category = grouped.category, isDark = isDark)
                }
                val listsSummary = remember(grouped.listTitles) {
                    grouped.listTitles.take(2).joinToString(", ") +
                        if (grouped.listTitles.size > 2) " +${grouped.listTitles.size - 2}" else ""
                }
                Text(
                    text = "${grouped.purchaseCount}× bought · $listsSummary · Last $formattedLastTime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = formattedTotalQty,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            IconButton(
                onClick = onAddToList,
                modifier = Modifier.testTag("audit_add_grouped_${grouped.key}")
            ) {
                Icon(
                    imageVector = AppIcons.AddShoppingCart,
                    contentDescription = "Add ${grouped.itemName} to a shopping list",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
