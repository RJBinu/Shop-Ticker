package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuditRecordEntity
import com.example.data.ThemeMode
import com.example.domain.AuditBucket
import com.example.domain.AuditComputationResult
import com.example.domain.AuditPeriod
import com.example.domain.AuditSortField
import com.example.domain.AuditViewMode
import com.example.domain.CategoryAuditStat
import com.example.domain.DayNameFormatter
import com.example.domain.GroupedAuditItem
import com.example.domain.ShoppingCategory
import com.example.domain.SortDirection
import com.example.domain.formatQuantityWithUnit
import com.example.ui.AuditUiState
import com.example.ui.components.CategoryTag
import com.example.ui.theme.SubtlePalette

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
    onSelectCategoryFilter: (ShoppingCategory?) -> Unit,
    onSelectUnitFilter: (String?) -> Unit,
    onSelectListFilter: (String?) -> Unit,
    onClearAllFilters: () -> Unit,
    onDeleteAuditRecord: (Long) -> Unit,
    onClearAuditHistory: () -> Unit
) {
    val controls = uiState.controls
    val analytics = uiState.analytics
    val settings = uiState.settings
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
    }

    var showClearDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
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
                                imageVector = Icons.Rounded.DeleteSweep,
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear shopping audit history?") },
            text = {
                Text(
                    "This deletes all ${uiState.totalAllTimeCount} recorded audit entries without removing items from your active shopping lists."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAuditHistory()
                    },
                    modifier = Modifier.testTag("confirm_clear_audit_button")
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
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
    onSelectCategoryFilter: (ShoppingCategory?) -> Unit,
    onSelectUnitFilter: (String?) -> Unit,
    onSelectListFilter: (String?) -> Unit,
    onClearAllFilters: () -> Unit,
    onDeleteAuditRecord: (Long) -> Unit,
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
    }

    var showFiltersPanel by remember { mutableStateOf(false) }
    var showCategoryDropdown by remember { mutableStateOf(false) }
    var showUnitDropdown by remember { mutableStateOf(false) }
    var showListDropdown by remember { mutableStateOf(false) }

        Box(
            modifier = modifier.fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter)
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
                if (controls.period != AuditPeriod.ALL) {
                    item(key = "period_navigator") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(
                                    alpha = if (isDark) 0.6f else 1f
                                )
                            ),
                            modifier = Modifier.fillMaxWidth()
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
                                        imageVector = Icons.Rounded.ChevronLeft,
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
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Next ${controls.period.label.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Analytics Overview Card + Bar Chart
                item(key = "summary_card") {
                    AuditOverviewCard(
                        analytics = analytics,
                        period = controls.period,
                        isDark = isDark
                    )
                }

                // 4. Category Breakdown (clickable to filter)
                if (analytics.categoryBreakdown.isNotEmpty()) {
                    item(key = "category_breakdown") {
                        CategoryBreakdownCard(
                            stats = analytics.categoryBreakdown,
                            selectedCategory = controls.categoryFilter,
                            onSelectCategory = onSelectCategoryFilter,
                            isDark = isDark
                        )
                    }
                }

                // 5. Search, View Mode, Sort-by-Everything Controls, and Input Filters
                item(key = "controls_panel") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = controls.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search items, lists, units, or categories") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (controls.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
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
                                focusedContainerColor = if (isDark) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = if (isDark) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audit_search_input")
                        )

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
                                controls.categoryFilter,
                                controls.unitFilter,
                                controls.listTitleFilter
                            ).size
                            FilterChip(
                                selected = showFiltersPanel || activeFilterCount > 0,
                                onClick = { showFiltersPanel = !showFiltersPanel },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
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
                        AnimatedVisibility(visible = showFiltersPanel || controls.hasActiveFilters) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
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
                                modifier = Modifier.fillMaxWidth()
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
                                        Box {
                                            FilterChip(
                                                selected = controls.categoryFilter != null,
                                                onClick = { showCategoryDropdown = true },
                                                label = {
                                                    Text(
                                                        controls.categoryFilter?.let { "Category: ${it.label}" }
                                                            ?: "Category: All"
                                                    )
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("audit_filter_category_chip")
                                            )
                                            DropdownMenu(
                                                expanded = showCategoryDropdown,
                                                onDismissRequest = { showCategoryDropdown = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("All categories") },
                                                    onClick = {
                                                        showCategoryDropdown = false
                                                        if (controls.categoryFilter != null) {
                                                            onSelectCategoryFilter(controls.categoryFilter)
                                                        }
                                                    }
                                                )
                                                ShoppingCategory.entries.forEach { cat ->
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
                                                            if (controls.categoryFilter != cat) {
                                                                onSelectCategoryFilter(cat)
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
                                                onDismissRequest = { showUnitDropdown = false }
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
                                                onDismissRequest = { showListDropdown = false }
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
                                                onClick = onClearAllFilters,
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
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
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
                                            Icons.Rounded.ArrowUpward
                                        } else {
                                            Icons.Rounded.ArrowDownward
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ReceiptLong,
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
                                    TextButton(onClick = onClearAllFilters) {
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
                            isDark = isDark,
                            onDelete = { onDeleteAuditRecord(record.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                } else {
                    items(
                        items = analytics.groupedItems,
                        key = { "audit_group_${it.key}" }
                    ) { grouped ->
                        GroupedAuditRow(
                            grouped = grouped,
                            isDark = isDark,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuditOverviewCard(
    analytics: AuditComputationResult,
    period: AuditPeriod,
    isDark: Boolean
) {
    val gradientColors = listOf(
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.78f),
        if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
    )
    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.2f else 0.38f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        modifier = Modifier.fillMaxWidth()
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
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
                animationSpec = spring(),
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
    selectedCategory: ShoppingCategory?,
    onSelectCategory: (ShoppingCategory?) -> Unit,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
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
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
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
                val isSelected = selectedCategory == stat.category
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectCategory(stat.category) }
                        .background(
                            if (isSelected) {
                                stat.category.containerColor(isDark).copy(alpha = if (isDark) 0.55f else 0.85f)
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
    isDark: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = remember(record.category) { ShoppingCategory.fromCode(record.category) }
    val tone = remember(record.id, record.shoppedAt) {
        SubtlePalette.toneForItem(record.id, record.shoppedAt, 0)
    }
    val baseRowSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardColor = SubtlePalette.blendedSurface(
        baseSurface = baseRowSurface,
        tone = tone,
        isDark = isDark,
        ratio = 0.35f
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(
            1.dp,
            tone.accent.copy(alpha = if (isDark) 0.2f else 0.42f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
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
                    CategoryTag(category = category)
                }
                Text(
                    text = "${record.listTitle} · ${DayNameFormatter.formatDateTimeSubtitle(record.shoppedAt)}",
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
                    text = formatQuantityWithUnit(record.quantity, record.unit),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_audit_entry_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete audit entry",
                    tint = if (isDark) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                    } else {
                        Color(0xFFE55353)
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
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) {
            grouped.category.containerColor(true).copy(alpha = 0.25f)
        } else {
            androidx.compose.ui.graphics.lerp(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                grouped.category.containerColor(false),
                0.45f
            )
        },
        border = BorderStroke(
            1.dp,
            grouped.category.dotColor.copy(alpha = if (isDark) 0.25f else 0.45f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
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
                    CategoryTag(category = grouped.category)
                }
                val listsSummary = grouped.listTitles.take(2).joinToString(", ") +
                    if (grouped.listTitles.size > 2) " +${grouped.listTitles.size - 2}" else ""
                Text(
                    text = "${grouped.purchaseCount}× bought · $listsSummary · Last ${
                        DayNameFormatter.formatBackupTime(grouped.latestShoppedAt)
                    }",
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
                    text = formatQuantityWithUnit(grouped.totalQuantity, grouped.unit),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
