package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WORKSPACE_HOME_ID
import com.example.data.WORKSPACE_ICON_FAMILY
import com.example.data.WORKSPACE_ICON_HOME
import com.example.data.WORKSPACE_ICON_PERSONAL
import com.example.data.WORKSPACE_ICON_STORE
import com.example.data.WORKSPACE_ICON_TRAVEL
import com.example.data.WORKSPACE_ICON_WORK
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import com.example.domain.CustomCategorySwatch
import com.example.domain.ShoppingCategory
import com.example.ui.theme.AppIcons

data class WorkspaceIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

val workspaceIconOptions: List<WorkspaceIconOption> by lazy {
    listOf(
        WorkspaceIconOption(WORKSPACE_ICON_HOME, "Home", Icons.Rounded.Home),
        WorkspaceIconOption(WORKSPACE_ICON_WORK, "Work", AppIcons.Work),
        WorkspaceIconOption(WORKSPACE_ICON_FAMILY, "Family", AppIcons.Group),
        WorkspaceIconOption(WORKSPACE_ICON_TRAVEL, "Travel", AppIcons.Flight),
        WorkspaceIconOption(WORKSPACE_ICON_STORE, "Store", AppIcons.Storefront),
        WorkspaceIconOption(WORKSPACE_ICON_PERSONAL, "Personal", Icons.Rounded.Person)
    )
}

fun workspaceIconForKey(iconKey: String): ImageVector = when (iconKey) {
    WORKSPACE_ICON_WORK -> AppIcons.Work
    WORKSPACE_ICON_FAMILY -> AppIcons.Group
    WORKSPACE_ICON_TRAVEL -> AppIcons.Flight
    WORKSPACE_ICON_STORE -> AppIcons.Storefront
    WORKSPACE_ICON_PERSONAL -> Icons.Rounded.Person
    else -> Icons.Rounded.Home
}

fun workspaceSwatch(colorIndex: Int): CustomCategorySwatch {
    val swatches = ShoppingCategory.customSwatches
    val idx = ((colorIndex % swatches.size) + swatches.size) % swatches.size
    return swatches[idx]
}

@Composable
fun AccountSwitcherIconButton(
    activeWorkspace: WorkspaceEntity?,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wsName = activeWorkspace?.name?.takeIf { it.isNotBlank() } ?: "Home"
    val iconKey = activeWorkspace?.iconKey ?: WORKSPACE_ICON_HOME
    val swatch = workspaceSwatch(activeWorkspace?.colorIndex ?: 0)
    val tint = if (isDark) swatch.darkFg else swatch.dotColor

    IconButton(
        onClick = onClick,
        modifier = modifier.testTag("workspace_switcher_chip")
    ) {
        Icon(
            imageVector = workspaceIconForKey(iconKey),
            contentDescription = "Switch account ($wsName)",
            tint = tint
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
    workspaces: List<WorkspaceEntity>,
    activeWorkspaceId: String,
    workspaceCounts: Map<String, WorkspaceCounts>,
    isDark: Boolean,
    onSelectWorkspace: (String) -> Unit,
    onCreateWorkspace: (name: String, iconKey: String, colorIndex: Int) -> Unit,
    onUpdateWorkspace: (workspaceId: String, name: String, iconKey: String, colorIndex: Int) -> Unit,
    onDeleteWorkspace: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }
    var deletingWorkspace by remember { mutableStateOf<WorkspaceEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Switch Account",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Separate lists, audit & notes per account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_workspace_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New")
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                workspaces.forEach { ws ->
                    val isActive = ws.id == activeWorkspaceId
                    val counts = workspaceCounts[ws.id] ?: WorkspaceCounts()
                    val swatch = workspaceSwatch(ws.colorIndex)
                    val badgeBg = if (isDark) swatch.darkBg else swatch.lightBg
                    val badgeFg = if (isDark) swatch.darkFg else swatch.lightFg

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = if (isDark) 0.42f else 0.55f
                            )
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectWorkspace(ws.id)
                                onDismiss()
                            }
                            .testTag("workspace_row_${ws.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = badgeBg,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = workspaceIconForKey(ws.iconKey),
                                        contentDescription = null,
                                        tint = if (isDark) badgeFg else swatch.dotColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ws.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isActive) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = "Active",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${counts.listCount} list${if (counts.listCount == 1) "" else "s"} · ${counts.noteCount} note${if (counts.noteCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingWorkspace = ws },
                                    modifier = Modifier.testTag("edit_workspace_${ws.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${ws.name}",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (workspaces.size > 1) {
                                    IconButton(
                                        onClick = { deletingWorkspace = ws },
                                        modifier = Modifier.testTag("delete_workspace_${ws.id}")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.DeleteOutline,
                                            contentDescription = "Delete ${ws.name}",
                                            modifier = Modifier.size(18.dp),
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

    if (showCreateDialog) {
        WorkspaceEditorDialog(
            existingWorkspace = null,
            defaultColorIndex = (workspaces.size + 1) % ShoppingCategory.customSwatches.size,
            onDismiss = { showCreateDialog = false },
            onSave = { name, iconKey, colorIndex ->
                showCreateDialog = false
                onCreateWorkspace(name, iconKey, colorIndex)
                onDismiss()
            }
        )
    }

    editingWorkspace?.let { target ->
        WorkspaceEditorDialog(
            existingWorkspace = target,
            defaultColorIndex = target.colorIndex,
            onDismiss = { editingWorkspace = null },
            onSave = { name, iconKey, colorIndex ->
                editingWorkspace = null
                onUpdateWorkspace(target.id, name, iconKey, colorIndex)
            }
        )
    }

    deletingWorkspace?.let { target ->
        DeleteWorkspaceDialog(
            workspace = target,
            counts = workspaceCounts[target.id] ?: WorkspaceCounts(),
            onDismiss = { deletingWorkspace = null },
            onConfirm = {
                deletingWorkspace = null
                onDeleteWorkspace(target.id)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceEditorDialog(
    existingWorkspace: WorkspaceEntity?,
    defaultColorIndex: Int = 0,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorIndex: Int) -> Unit
) {
    var nameInput by remember(existingWorkspace) {
        mutableStateOf(existingWorkspace?.name.orEmpty())
    }
    var selectedIconKey by remember(existingWorkspace) {
        mutableStateOf(existingWorkspace?.iconKey ?: WORKSPACE_ICON_PERSONAL)
    }
    var selectedColorIndex by remember(existingWorkspace) {
        mutableIntStateOf(existingWorkspace?.colorIndex ?: defaultColorIndex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        title = {
            Text(
                text = if (existingWorkspace == null) "Create Account" else "Edit Account",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(32) },
                    label = { Text("Account name") },
                    placeholder = { Text("e.g. Work, Family, Weekend Trip") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workspace_name_input")
                )

                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workspaceIconOptions.forEach { option ->
                        val isSelected = selectedIconKey == option.key
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) {
                                    selectedIconKey = option.key
                                }
                                .testTag("workspace_icon_${option.key}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }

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
                        val normalizedSelected = ((selectedColorIndex % ShoppingCategory.customSwatches.size) + ShoppingCategory.customSwatches.size) % ShoppingCategory.customSwatches.size
                        val isSelected = normalizedSelected == index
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
                                .testTag("workspace_color_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = nameInput.trim()
                    if (clean.isNotEmpty()) {
                        onSave(clean, selectedIconKey, selectedColorIndex)
                    }
                },
                enabled = nameInput.isNotBlank(),
                modifier = Modifier.testTag("save_workspace_button")
            ) {
                Text(if (existingWorkspace == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteWorkspaceDialog(
    workspace: WorkspaceEntity,
    counts: WorkspaceCounts,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val summary = "${counts.listCount} list${if (counts.listCount == 1) "" else "s"} and ${counts.noteCount} note${if (counts.noteCount == 1) "" else "s"}"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        title = { Text("Delete \"${workspace.name}\"?") },
        text = {
            Text(
                "This permanently deletes the \"${workspace.name}\" profile along with its $summary, audit history, and custom settings. Other profiles and shared staple templates stay intact."
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_workspace")
            ) {
                Text(
                    text = "Delete",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
