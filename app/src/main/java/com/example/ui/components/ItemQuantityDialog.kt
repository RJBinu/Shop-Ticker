package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ShoppingItemEntity
import com.example.domain.CustomCategory
import androidx.compose.ui.graphics.luminance
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingUnit
import com.example.domain.formatQuantity
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemQuantityDialog(
    item: ShoppingItemEntity,
    customCategories: List<CustomCategory> = emptyList(),
    onAddCustomCategory: ((label: String, colorIndex: Int, onCreated: (String) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, quantity: Double, unit: String, category: String, note: String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember(item) { mutableStateOf(item.name) }
    var note by remember(item) { mutableStateOf(item.note) }
    var qtyText by remember(item) { mutableStateOf(formatQuantity(item.quantity)) }
    var unit by remember(item) { mutableStateOf(item.unit) }
    var selectedCategoryCode by remember(item, customCategories) {
        mutableStateOf(ShoppingCategory.resolve(item.category, customCategories).code)
    }
    var showQuickCreateCategory by remember { mutableStateOf(false) }
    val allCategories = remember(customCategories) {
        ShoppingCategory.allCategories(customCategories)
    }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dialogColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
        title = {
            Text(
                text = "Edit Item",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_item_name_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("Brand, aisle, ripeness...") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_item_note_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val current = qtyText.toDoubleOrNull() ?: 1.0
                            val step = ShoppingUnit.stepFor(unit)
                            val next = (current - step).coerceAtLeast(step)
                            qtyText = formatQuantity(next)
                        },
                        modifier = Modifier.testTag("dialog_qty_minus")
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                    }

                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_item_qty_input")
                    )

                    FilledTonalIconButton(
                        onClick = {
                            val current = qtyText.toDoubleOrNull() ?: 0.0
                            val step = ShoppingUnit.stepFor(unit)
                            qtyText = formatQuantity(current + step)
                        },
                        modifier = Modifier.testTag("dialog_qty_plus")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                    }
                }

                Text(
                    text = "Unit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ShoppingUnit.quickChoices.forEach { choice ->
                        FilterChip(
                            selected = unit.equals(choice.code, ignoreCase = true),
                            onClick = { unit = choice.code },
                            label = { Text(choice.label) }
                        )
                    }
                }

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allCategories.forEach { category ->
                        val isSelected = selectedCategoryCode.equals(category.code, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryCode = category.code },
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
                            modifier = Modifier.testTag("dialog_category_${category.code}")
                        )
                    }
                    if (onAddCustomCategory != null) {
                        FilterChip(
                            selected = false,
                            onClick = { showQuickCreateCategory = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Custom") },
                            modifier = Modifier.testTag("dialog_add_custom_category_chip")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedQty = qtyText.replace(',', '.').toDoubleOrNull() ?: item.quantity
                    onSave(name, parsedQty, unit, selectedCategoryCode, note)
                },
                modifier = Modifier.testTag("save_item_edit_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("dialog_delete_item_button")
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )

    if (showQuickCreateCategory && onAddCustomCategory != null) {
        QuickCreateCategoryDialog(
            onDismiss = { showQuickCreateCategory = false },
            onCreate = { label, colorIndex ->
                showQuickCreateCategory = false
                onAddCustomCategory(label, colorIndex) { createdCode ->
                    selectedCategoryCode = createdCode
                }
            }
        )
    }
}
