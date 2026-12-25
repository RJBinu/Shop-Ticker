package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import com.example.domain.CustomCategory
import com.example.domain.ShoppingCategory
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomCategoriesDialog(
    customCategories: List<CustomCategory>,
    onAddCategory: (label: String, colorIndex: Int) -> Unit,
    onUpdateCategory: (code: String, label: String, colorIndex: Int) -> Unit,
    onDeleteCategory: (code: String) -> Unit,
    onDismiss: () -> Unit
) {
    var editingCode by remember { mutableStateOf<String?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var selectedColorIndex by remember { mutableIntStateOf(0) }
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
                text = "Custom Categories",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(28) },
                    label = {
                        Text(if (editingCode != null) "Edit category name" else "New category name")
                    },
                    placeholder = { Text("e.g. Pet Supplies, Pharmacy, Spices") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_name_input")
                )

                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShoppingCategory.customSwatches.forEachIndexed { index, swatch ->
                        val isSelected = selectedColorIndex == index
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch.dotColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(
                                    role = Role.RadioButton,
                                    onClickLabel = swatch.name
                                ) { selectedColorIndex = index }
                                .testTag("custom_category_color_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmed = nameInput.trim()
                            if (trimmed.isNotEmpty()) {
                                val target = editingCode
                                if (target != null) {
                                    onUpdateCategory(target, trimmed, selectedColorIndex)
                                    editingCode = null
                                } else {
                                    onAddCategory(trimmed, selectedColorIndex)
                                }
                                nameInput = ""
                                selectedColorIndex = (selectedColorIndex + 1) % ShoppingCategory.customSwatches.size
                            }
                        },
                        enabled = nameInput.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_custom_category_button")
                    ) {
                        Icon(
                            imageVector = if (editingCode != null) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (editingCode != null) "Save Changes" else "Add Category")
                    }

                    if (editingCode != null) {
                        TextButton(
                            onClick = {
                                editingCode = null
                                nameInput = ""
                            }
                        ) {
                            Text("Cancel Edit")
                        }
                    }
                }

                if (customCategories.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "Your Categories (${customCategories.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        customCategories.forEach { cat ->
                            val info = ShoppingCategory.customInfo(cat)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    CategoryTag(
                                        category = info,
                                        isDark = isDark,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                editingCode = cat.code
                                                nameInput = cat.label
                                                selectedColorIndex = cat.colorIndex
                                            },
                                            modifier = Modifier.testTag("edit_custom_cat_${cat.code}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit ${cat.label}",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (editingCode == cat.code) {
                                                    editingCode = null
                                                    nameInput = ""
                                                }
                                                onDeleteCategory(cat.code)
                                            },
                                            modifier = Modifier.testTag("delete_custom_cat_${cat.code}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete ${cat.label}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "No custom categories yet. Built-in grocery categories are always available.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_custom_categories_button")
            ) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickCreateCategoryDialog(
    onDismiss: () -> Unit,
    onCreate: (label: String, colorIndex: Int) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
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
        title = { Text("New Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(28) },
                    label = { Text("Category name") },
                    placeholder = { Text("e.g. Pharmacy, Pet Care") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_custom_cat_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShoppingCategory.customSwatches.forEachIndexed { index, swatch ->
                        val isSelected = colorIndex == index
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(swatch.dotColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorIndex = index },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = label.isNotBlank(),
                onClick = {
                    val trimmed = label.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreate(trimmed, colorIndex)
                    }
                }
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
