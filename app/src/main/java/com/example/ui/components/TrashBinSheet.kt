package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NoteEntity
import com.example.data.ShoppingListWithItems
import com.example.domain.DayNameFormatter
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen

enum class TrashTab {
    LISTS,
    NOTES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashBinSheet(
    trashedLists: List<ShoppingListWithItems>,
    onRestoreList: (ShoppingListWithItems) -> Unit,
    onPermanentlyDeleteList: (ShoppingListWithItems) -> Unit,
    onEmptyTrash: () -> Unit,
    onDismiss: () -> Unit,
    trashedNotes: List<NoteEntity> = emptyList(),
    initialTab: TrashTab = TrashTab.LISTS,
    onRestoreNote: (NoteEntity) -> Unit = {},
    onPermanentlyDeleteNote: (NoteEntity) -> Unit = {},
    onEmptyNotesTrash: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    val activeCount = if (activeTab == TrashTab.LISTS) trashedLists.size else trashedNotes.size
    val activeNounSingular = if (activeTab == TrashTab.LISTS) "list" else "note"
    val activeNounPlural = if (activeTab == TrashTab.LISTS) "lists" else "notes"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.sheetColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Trash Bin",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (activeCount == 0) {
                                "No deleted $activeNounPlural"
                            } else {
                                "$activeCount recently deleted ${if (activeCount == 1) activeNounSingular else activeNounPlural}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (activeCount > 0) {
                    TextButton(
                        onClick = { showEmptyConfirm = true },
                        modifier = Modifier.testTag("empty_trash_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Empty",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                SegmentedButton(
                    selected = activeTab == TrashTab.LISTS,
                    onClick = { activeTab = TrashTab.LISTS },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("trash_tab_lists")
                ) {
                    Text(
                        text = if (trashedLists.isNotEmpty()) {
                            "Lists (${trashedLists.size})"
                        } else {
                            "Lists"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SegmentedButton(
                    selected = activeTab == TrashTab.NOTES,
                    onClick = { activeTab = TrashTab.NOTES },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("trash_tab_notes")
                ) {
                    Text(
                        text = if (trashedNotes.isNotEmpty()) {
                            "Notes (${trashedNotes.size})"
                        } else {
                            "Notes"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when (activeTab) {
                TrashTab.LISTS -> {
                    if (trashedLists.isEmpty()) {
                        TrashEmptyCard(
                            description = "Deleted shopping lists stay here so you can restore them anytime.",
                            isLiquidGlass = isLiquidGlass,
                            isDark = isDark
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .testTag("trash_lists_column")
                        ) {
                            items(trashedLists, key = { "trash_list_${it.list.id}" }) { entry ->
                                val itemCount = entry.items.size
                                val deletedLabel = entry.list.deletedAt?.let {
                                    "Deleted ${DayNameFormatter.formatDateTimeSubtitle(it)}"
                                } ?: "Recently deleted"

                                TrashEntryCard(
                                    title = entry.list.title,
                                    subtitle = "$itemCount item${if (itemCount == 1) "" else "s"} · $deletedLabel",
                                    deleteContentDescription = "Delete ${entry.list.title} permanently",
                                    cardTestTag = "trash_list_card_${entry.list.id}",
                                    restoreTestTag = "restore_trash_list_${entry.list.id}",
                                    deleteForeverTestTag = "delete_forever_trash_list_${entry.list.id}",
                                    isLiquidGlass = isLiquidGlass,
                                    isDark = isDark,
                                    onRestore = { onRestoreList(entry) },
                                    onDeleteForever = { onPermanentlyDeleteList(entry) }
                                )
                            }
                        }
                    }
                }

                TrashTab.NOTES -> {
                    if (trashedNotes.isEmpty()) {
                        TrashEmptyCard(
                            description = "Deleted notes stay here so you can recover them anytime.",
                            isLiquidGlass = isLiquidGlass,
                            isDark = isDark
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .testTag("trash_notes_column")
                        ) {
                            items(trashedNotes, key = { "trash_note_${it.id}" }) { note ->
                                val displayTitle = note.header.trim().ifEmpty {
                                    note.body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
                                        ?: "Untitled note"
                                }
                                val deletedLabel = note.deletedAt?.let {
                                    "Deleted ${DayNameFormatter.formatDateTimeSubtitle(it)}"
                                } ?: "Recently deleted"
                                val lineCount = note.body.lineSequence().count { it.isNotBlank() }
                                val subtitle = if (lineCount > 0) {
                                    "$lineCount line${if (lineCount == 1) "" else "s"} · $deletedLabel"
                                } else {
                                    deletedLabel
                                }

                                TrashEntryCard(
                                    title = displayTitle,
                                    subtitle = subtitle,
                                    deleteContentDescription = "Delete $displayTitle permanently",
                                    cardTestTag = "trash_note_card_${note.id}",
                                    restoreTestTag = "restore_trash_note_${note.id}",
                                    deleteForeverTestTag = "delete_forever_trash_note_${note.id}",
                                    isLiquidGlass = isLiquidGlass,
                                    isDark = isDark,
                                    onRestore = { onRestoreNote(note) },
                                    onDeleteForever = { onPermanentlyDeleteNote(note) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            containerColor = if (isLiquidGlass) {
                LiquidGlassStyle.dialogColor(isDark)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
            title = {
                Text(
                    if (activeTab == TrashTab.LISTS) "Empty Trash?" else "Empty Notes Trash?"
                )
            },
            text = {
                Text(
                    "All $activeCount ${if (activeCount == 1) activeNounSingular else activeNounPlural} in Trash will be permanently deleted. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyConfirm = false
                        if (activeTab == TrashTab.LISTS) {
                            onEmptyTrash()
                        } else {
                            onEmptyNotesTrash()
                        }
                    },
                    modifier = Modifier.testTag("confirm_empty_trash_button")
                ) {
                    Text("Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TrashEmptyCard(
    description: String,
    isLiquidGlass: Boolean,
    isDark: Boolean
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isLiquidGlass) {
            LiquidGlassStyle.innerCardColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(isDark)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .liquidGlassSheen(enabled = isLiquidGlass, isDark = isDark, cornerRadius = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestoreFromTrash,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Trash is empty",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TrashEntryCard(
    title: String,
    subtitle: String,
    deleteContentDescription: String,
    cardTestTag: String,
    restoreTestTag: String,
    deleteForeverTestTag: String,
    isLiquidGlass: Boolean,
    isDark: Boolean,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isLiquidGlass) {
            LiquidGlassStyle.innerCardColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = if (isLiquidGlass) {
            LiquidGlassStyle.borderStroke(isDark)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .liquidGlassSheen(enabled = isLiquidGlass, isDark = isDark, cornerRadius = 16.dp)
            .testTag(cardTestTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onRestore,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag(restoreTestTag)
            ) {
                Text("Restore")
            }

            IconButton(
                onClick = onDeleteForever,
                modifier = Modifier.testTag(deleteForeverTestTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = deleteContentDescription,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
