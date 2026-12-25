package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ShoppingItemEntity
import com.example.data.StapleTemplateItemEntity
import com.example.data.StapleTemplateWithItems
import com.example.domain.CustomCategory
import com.example.domain.ItemSuggestion
import com.example.domain.ItemSuggestionEngine
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StapleTemplatesSheet(
    templates: List<StapleTemplateWithItems>,
    customCategories: List<CustomCategory>,
    itemSuggestions: List<ItemSuggestion> = emptyList(),
    targetListTitle: String? = null,
    onDismiss: () -> Unit,
    onUseTemplate: (StapleTemplateWithItems) -> Unit,
    onCreateTemplate: ((String, (Long) -> Unit) -> Unit)? = null,
    onRenameTemplate: ((Long, String) -> Unit)? = null,
    onDeleteTemplate: ((StapleTemplateWithItems) -> Unit)? = null,
    onAddTemplateItem: ((Long, String, Double?, String?, String?, String) -> Unit)? = null,
    onUpdateTemplateItem: ((StapleTemplateItemEntity, String, Double, String, String, String) -> Unit)? = null,
    onDeleteTemplateItem: ((Long, Long) -> Unit)? = null,
    onAddCustomCategory: ((String, Int, (String) -> Unit) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var editingTemplateId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingTemplate by remember { mutableStateOf<StapleTemplateWithItems?>(null) }
    var editingTemplateItem by remember { mutableStateOf<StapleTemplateItemEntity?>(null) }
    var quickItemInput by remember { mutableStateOf("") }

    val activeTemplate = remember(templates, editingTemplateId) {
        editingTemplateId?.let { id -> templates.firstOrNull { it.template.id == id } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dockColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeTemplate == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Staple Templates",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = if (targetListTitle != null) {
                                    "Add saved staples to $targetListTitle"
                                } else {
                                    "Start a fresh day list from saved staples"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (onCreateTemplate != null) {
                        FilledTonalButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("templates_new_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("New", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }

                if (templates.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isLiquidGlass) {
                            LiquidGlassStyle.surfaceColor(isDark)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = when {
                            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                            isDark -> null
                            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .liquidGlassSheen(isLiquidGlass, isDark, 18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No staple templates yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Save any existing list from its menu or create a staple set for items you buy every week.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onCreateTemplate != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.testTag("templates_empty_new_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Create Staple Template", modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(templates, key = { it.template.id }) { templateWithItems ->
                            TemplateCard(
                                templateWithItems = templateWithItems,
                                isDark = isDark,
                                actionLabel = if (targetListTitle != null) "Add to List" else "Use Template",
                                canEdit = onAddTemplateItem != null || onUpdateTemplateItem != null,
                                onUse = { onUseTemplate(templateWithItems) },
                                onEditItems = {
                                    quickItemInput = ""
                                    editingTemplateId = templateWithItems.template.id
                                },
                                onRename = onRenameTemplate?.let {
                                    { renamingTemplate = templateWithItems }
                                },
                                onDelete = onDeleteTemplate?.let { callback ->
                                    { callback(templateWithItems) }
                                }
                            )
                        }
                    }
                }
            } else {
                // Inline Template Editor
                val sortedItems = remember(activeTemplate.items) {
                    activeTemplate.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
                }
                val existingLower = remember(sortedItems) {
                    sortedItems.mapTo(HashSet()) { it.name.trim().lowercase() }
                }
                val matchingSuggestions = remember(itemSuggestions, quickItemInput, existingLower) {
                    ItemSuggestionEngine.filterSuggestions(
                        allSuggestions = itemSuggestions,
                        rawQuery = quickItemInput,
                        existingUncheckedNames = existingLower,
                        limit = 6
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { editingTemplateId = null },
                        modifier = Modifier.testTag("template_editor_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to templates"
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = onRenameTemplate != null) {
                                renamingTemplate = activeTemplate
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = activeTemplate.template.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${sortedItems.size} staple item${if (sortedItems.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onUseTemplate(activeTemplate) },
                        enabled = sortedItems.isNotEmpty(),
                        modifier = Modifier.testTag("template_editor_use_button")
                    ) {
                        Text(if (targetListTitle != null) "Add" else "Create List")
                    }
                }

                if (onAddTemplateItem != null) {
                    AnimatedVisibility(visible = matchingSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            matchingSuggestions.forEach { suggestion ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onAddTemplateItem(
                                                activeTemplate.template.id,
                                                suggestion.name,
                                                suggestion.quantity,
                                                suggestion.unit,
                                                suggestion.category,
                                                suggestion.note
                                            )
                                            quickItemInput = ""
                                        }
                                        .testTag("template_suggestion_${suggestion.name}")
                                ) {
                                    Text(
                                        text = "${suggestion.name} · ${formatQuantityWithUnit(suggestion.quantity, suggestion.unit)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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
                        OutlinedTextField(
                            value = quickItemInput,
                            onValueChange = { quickItemInput = it },
                            placeholder = { Text("Add staple (e.g. 2 L Milk)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val trimmed = quickItemInput.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onAddTemplateItem(
                                            activeTemplate.template.id,
                                            trimmed,
                                            null,
                                            null,
                                            null,
                                            ""
                                        )
                                        quickItemInput = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("template_add_item_input")
                        )
                        FilledIconButton(
                            onClick = {
                                val trimmed = quickItemInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddTemplateItem(
                                        activeTemplate.template.id,
                                        trimmed,
                                        null,
                                        null,
                                        null,
                                        ""
                                    )
                                    quickItemInput = ""
                                }
                            },
                            enabled = quickItemInput.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("template_add_item_submit")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add staple item")
                        }
                    }
                }

                if (sortedItems.isEmpty()) {
                    Text(
                        text = "Add staple items above to reuse them anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sortedItems, key = { it.id }) { templateItem ->
                            val category = remember(templateItem.category, customCategories) {
                                ShoppingCategory.resolve(templateItem.category, customCategories)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLiquidGlass) {
                                    LiquidGlassStyle.surfaceColor(isDark)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = when {
                                    isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                    isDark -> null
                                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .liquidGlassSheen(isLiquidGlass, isDark, 14.dp)
                                    .clickable(enabled = onUpdateTemplateItem != null) {
                                        editingTemplateItem = templateItem
                                    }
                                    .testTag("template_item_row_${templateItem.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(category.dotColor)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = templateItem.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (templateItem.note.isNotBlank()) {
                                            Text(
                                                text = templateItem.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = formatQuantityWithUnit(templateItem.quantity, templateItem.unit),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (onDeleteTemplateItem != null) {
                                        IconButton(
                                            onClick = {
                                                onDeleteTemplateItem(templateItem.id, activeTemplate.template.id)
                                            },
                                            modifier = Modifier.testTag("template_item_delete_${templateItem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${templateItem.name}",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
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
    }

    if (showCreateDialog && onCreateTemplate != null) {
        SaveTemplateNameDialog(
            title = "New Staple Template",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                onCreateTemplate(name) { createdId ->
                    editingTemplateId = createdId
                }
            }
        )
    }

    renamingTemplate?.let { target ->
        if (onRenameTemplate != null) {
            SaveTemplateNameDialog(
                title = "Rename Template",
                initialName = target.template.title,
                confirmLabel = "Save",
                onDismiss = { renamingTemplate = null },
                onConfirm = { newTitle ->
                    onRenameTemplate(target.template.id, newTitle)
                    renamingTemplate = null
                }
            )
        }
    }

    editingTemplateItem?.let { item ->
        if (onUpdateTemplateItem != null) {
            val pseudoItem = remember(item) {
                ShoppingItemEntity(
                    id = item.id,
                    listId = 0L,
                    name = item.name,
                    note = item.note,
                    quantity = item.quantity,
                    unit = item.unit,
                    category = item.category,
                    sortOrder = item.sortOrder
                )
            }
            ItemQuantityDialog(
                item = pseudoItem,
                customCategories = customCategories,
                onAddCustomCategory = onAddCustomCategory,
                onDismiss = { editingTemplateItem = null },
                onSave = { newName, newQty, newUnit, newCategory, newNote ->
                    onUpdateTemplateItem(item, newName, newQty, newUnit, newCategory, newNote)
                    editingTemplateItem = null
                },
                onDelete = onDeleteTemplateItem?.let { deleteFn ->
                    {
                        deleteFn(item.id, item.templateId)
                        editingTemplateItem = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateCard(
    templateWithItems: StapleTemplateWithItems,
    isDark: Boolean,
    actionLabel: String,
    canEdit: Boolean,
    onUse: () -> Unit,
    onEditItems: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    var menuOpen by remember { mutableStateOf(false) }
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val sortedItems = remember(templateWithItems.items) {
        templateWithItems.items.sortedWith(compareBy({ it.sortOrder }, { it.id }))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = when {
            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
            isDark -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = when {
            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
            isDark -> null
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSheen(isLiquidGlass, isDark, 18.dp)
            .testTag("template_card_${templateWithItems.template.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = templateWithItems.template.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${sortedItems.size} item${if (sortedItems.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onUse,
                        enabled = sortedItems.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("template_use_${templateWithItems.template.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 5.dp)
                        )
                    }

                    if (canEdit || onRename != null || onDelete != null) {
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.testTag("template_menu_${templateWithItems.template.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Template options"
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                shape = RoundedCornerShape(16.dp),
                                containerColor = if (isLiquidGlass) {
                                    LiquidGlassStyle.dialogColor(isDark)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ) {
                                if (canEdit) {
                                    DropdownMenuItem(
                                        text = { Text("Edit items") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Edit, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onEditItems()
                                        }
                                    )
                                }
                                if (onRename != null) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onRename()
                                        }
                                    )
                                }
                                if (onDelete != null) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Delete template") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (sortedItems.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sortedItems.take(5).forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "${formatQuantityWithUnit(entry.quantity, entry.unit)} ${entry.name}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (sortedItems.size > 5) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "+${sortedItems.size - 5} more",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else if (canEdit) {
                TextButton(
                    onClick = onEditItems,
                    modifier = Modifier.testTag("template_add_first_item_${templateWithItems.template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Add staple items", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@Composable
fun SaveTemplateNameDialog(
    title: String = "Save as Staple Template",
    initialName: String,
    confirmLabel: String = "Save Template",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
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
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Template name") },
                placeholder = { Text("Weekly Groceries") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_template_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
