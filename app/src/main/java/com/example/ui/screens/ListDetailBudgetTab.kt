package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ShoppingItemEntity
import com.example.domain.CategoryInfo
import com.example.domain.CurrencyFormatter
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.ListDetailUiState
import com.example.ui.theme.AppIcons

private data class BudgetCategoryRowData(
    val category: CategoryInfo,
    val totalSpend: Double,
    val share: Float,
    val itemCount: Int
)

@Composable
internal fun ListDetailBudgetTab(
    uiState: ListDetailUiState,
    isDark: Boolean,
    onUpdateListBudget: (Double?) -> Unit,
    onUpdateItemUnitPrice: (ShoppingItemEntity, Double?) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 96.dp),
    onOpenReceiptScanner: () -> Unit = {},
    onStepItemQuantity: (ShoppingItemEntity, Int) -> Unit = { _, _ -> }
) {
    val s = uiState.settings
    val symbol = s.currencySymbol
    val allItems = remember(uiState.uncheckedItems, uiState.checkedItems) {
        uiState.uncheckedItems + uiState.checkedItems
    }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var expandedItemId by remember { mutableStateOf<Long?>(null) }

    val categorySpendRows = remember(allItems, s.customCategories, uiState.totalEstimatedCost) {
        val priced = allItems.filter { (it.lineTotal ?: 0.0) > 0.0 }
        val grandTotal = priced.sumOf { it.lineTotal ?: 0.0 }
        if (grandTotal <= 0.0) {
            emptyList()
        } else {
            priced
                .groupBy { ShoppingCategory.resolve(it.category, s.customCategories) }
                .map { (cat, items) ->
                    val spend = items.sumOf { it.lineTotal ?: 0.0 }
                    BudgetCategoryRowData(
                        category = cat,
                        totalSpend = spend,
                        share = (spend / grandTotal).toFloat().coerceIn(0f, 1f),
                        itemCount = items.size
                    )
                }
                .sortedByDescending { it.totalSpend }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_budget_tab_content")
    ) {
        item(key = "budget_summary") {
            BudgetSummaryCard(
                uiState = uiState,
                currencySymbol = symbol,
                isDark = isDark,
                onEditBudget = { showBudgetDialog = true }
            )
        }

        if (categorySpendRows.isNotEmpty()) {
            item(key = "budget_category_bars") {
                BudgetCategoryBreakdownCard(
                    rows = categorySpendRows,
                    currencySymbol = symbol,
                    isDark = isDark
                )
            }
        }

        item(key = "budget_items_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Item prices",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${uiState.pricedItemCount} of ${uiState.totalCount} priced",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onOpenReceiptScanner,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("budget_scan_receipt_button")
                ) {
                    Icon(
                        imageVector = AppIcons.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan receipt", maxLines = 1)
                }
            }
        }

        if (allItems.isEmpty()) {
            item(key = "budget_empty_items") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Add items on the Checklist tab, or include prices like \"2 kg Apples $4.50\" when quick-adding.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = allItems,
                key = { "budget_item_${it.id}" }
            ) { item ->
                val isExpanded = expandedItemId == item.id
                BudgetItemPriceRow(
                    item = item,
                    currencySymbol = symbol,
                    customCategories = s.customCategories,
                    isDark = isDark,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedItemId = if (isExpanded) null else item.id
                    },
                    onSavePrice = { price ->
                        onUpdateItemUnitPrice(item, price)
                        expandedItemId = null
                    },
                    onStepQuantity = { delta ->
                        onStepItemQuantity(item, delta)
                    }
                )
            }
        }
    }

    if (showBudgetDialog) {
        EditListBudgetDialog(
            currentBudget = uiState.budget,
            currencySymbol = symbol,
            onDismiss = { showBudgetDialog = false },
            onSave = { budget ->
                onUpdateListBudget(budget)
                showBudgetDialog = false
            }
        )
    }
}

@Composable
private fun BudgetSummaryCard(
    uiState: ListDetailUiState,
    currencySymbol: String,
    isDark: Boolean,
    onEditBudget: () -> Unit
) {
    val isOver = uiState.isOverBudget
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.budgetProgress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "budget_progress"
    )
    val accentColor = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val remaining = uiState.remainingBudget

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isOver) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.40f else 0.55f)
        } else if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            1.dp,
            if (isOver) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.AccountBalanceWallet,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (uiState.budget != null) "List budget" else "No budget set",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.budget != null) {
                                "Target: ${CurrencyFormatter.format(uiState.budget, currencySymbol)}"
                            } else {
                                "Set a spending target for this trip"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onEditBudget,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("budget_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.budget != null) "Edit" else "Set")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BudgetMetricTile(
                    label = "Estimated",
                    value = CurrencyFormatter.format(uiState.totalEstimatedCost, currencySymbol),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    testTag = "budget_estimated_value"
                )
                BudgetMetricTile(
                    label = "In cart",
                    value = CurrencyFormatter.format(uiState.checkedCost, currencySymbol),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    testTag = "budget_in_cart_value"
                )
                if (remaining != null) {
                    BudgetMetricTile(
                        label = if (isOver) "Over by" else "Left",
                        value = CurrencyFormatter.format(kotlin.math.abs(remaining), currencySymbol),
                        valueColor = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        testTag = "budget_remaining_value"
                    )
                }
            }

            if (uiState.budget != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .testTag("budget_progress_bar")
                    )
                    if (isOver) {
                        Text(
                            text = "Over budget by ${CurrencyFormatter.format(kotlin.math.abs(remaining ?: 0.0), currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("budget_status_banner")
                        )
                    } else if (uiState.unpricedItemCount > 0) {
                        Text(
                            text = "${uiState.unpricedItemCount} item${if (uiState.unpricedItemCount == 1) "" else "s"} still without a price",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("budget_status_banner")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetMetricTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun BudgetCategoryBreakdownCard(
    rows: List<BudgetCategoryRowData>,
    currencySymbol: String,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_category_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Spend by aisle",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            rows.forEach { row ->
                val animatedShare by animateFloatAsState(
                    targetValue = row.share,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                    label = "budget_aisle_${row.category.code}"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(row.category.dotColor)
                            )
                            Text(
                                text = row.category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = CurrencyFormatter.format(row.totalSpend, currencySymbol),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedShare.coerceIn(0.03f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(row.category.dotColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetItemPriceRow(
    item: ShoppingItemEntity,
    currencySymbol: String,
    customCategories: List<com.example.domain.CustomCategory>,
    isDark: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSavePrice: (Double?) -> Unit,
    onStepQuantity: (Int) -> Unit
) {
    val category = remember(item.category, customCategories) {
        ShoppingCategory.resolve(item.category, customCategories)
    }
    val lineTotal = item.lineTotal
    var priceInput by remember(item.id, item.unitPrice, isExpanded) {
        mutableStateOf(item.unitPrice?.let { CurrencyFormatter.formatRawAmount(it, currencySymbol) }.orEmpty())
    }
    val parsedPrice = CurrencyFormatter.parsePrice(priceInput)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.8f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("budget_item_price_button_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(category.dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val qtyLabel = formatQuantityWithUnit(item.quantity, item.unit)
                    val subtitle = if (item.unitPrice != null) {
                        "$qtyLabel × ${CurrencyFormatter.format(item.unitPrice, currencySymbol)}"
                    } else {
                        "$qtyLabel · Tap to edit price & qty"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (lineTotal != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = if (lineTotal != null) {
                            CurrencyFormatter.format(lineTotal, currencySymbol)
                        } else {
                            "Add"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (lineTotal != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Inline quantity stepper
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
                                        .clickable { onStepQuantity(-1) }
                                        .testTag("budget_inline_qty_minus_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Remove,
                                        contentDescription = "Decrease ${item.name} quantity",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = formatQuantityWithUnit(item.quantity, item.unit),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
                                        .clickable { onStepQuantity(1) }
                                        .testTag("budget_inline_qty_plus_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Increase ${item.name} quantity",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Inline unit price input
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it.take(12) },
                            placeholder = { Text("0.00") },
                            prefix = { Text(currencySymbol) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { onSavePrice(CurrencyFormatter.parsePrice(priceInput)) }
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .testTag("budget_inline_price_input_${item.id}")
                        )

                        if (item.unitPrice != null) {
                            IconButton(
                                onClick = { onSavePrice(null) },
                                modifier = Modifier.testTag("budget_inline_price_clear_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear price for ${item.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSavePrice(CurrencyFormatter.parsePrice(priceInput)) },
                            modifier = Modifier.testTag("budget_inline_price_save_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Save price for ${item.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (parsedPrice != null) {
                        Text(
                            text = "Line total: ${CurrencyFormatter.format(parsedPrice * item.quantity, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditListBudgetDialog(
    currentBudget: Double?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    var input by remember(currentBudget) {
        mutableStateOf(currentBudget?.let { CurrencyFormatter.formatRawAmount(it, currencySymbol) }.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("List budget") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(14) },
                label = { Text("Target spend ($currencySymbol)") },
                placeholder = { Text("e.g. 75.00") },
                prefix = { Text(currencySymbol) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSave(CurrencyFormatter.parsePrice(input)) }
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_target_dialog_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(CurrencyFormatter.parsePrice(input)) },
                modifier = Modifier.testTag("budget_target_dialog_save")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (currentBudget != null) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("budget_target_dialog_clear")
                    ) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
internal fun EditItemPriceDialog(
    item: ShoppingItemEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit
) {
    var input by remember(item) {
        mutableStateOf(item.unitPrice?.let { CurrencyFormatter.formatRawAmount(it, currencySymbol) }.orEmpty())
    }
    val parsed = CurrencyFormatter.parsePrice(input)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = item.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(12) },
                label = { Text("Unit price ($currencySymbol)") },
                placeholder = { Text("e.g. 3.50") },
                prefix = { Text(currencySymbol) },
                supportingText = {
                    val qtyText = formatQuantityWithUnit(item.quantity, item.unit)
                    if (parsed != null) {
                        Text("$qtyText total: ${CurrencyFormatter.format(parsed * item.quantity, currencySymbol)}")
                    } else {
                        Text("Quantity: $qtyText")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSave(CurrencyFormatter.parsePrice(input)) }
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_price_dialog_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(CurrencyFormatter.parsePrice(input)) },
                modifier = Modifier.testTag("budget_price_dialog_save")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (item.unitPrice != null) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("budget_price_dialog_clear")
                    ) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
