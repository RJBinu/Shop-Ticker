package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ShoppingListWithItems
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen

@Composable
fun MergeListsDialog(
    sourceListTitle: String,
    sourceItemCount: Int,
    targetCandidates: List<ShoppingListWithItems>,
    onDismiss: () -> Unit,
    onConfirm: (target: ShoppingListWithItems, moveSourceToTrash: Boolean) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    var selectedTargetId by remember(targetCandidates) {
        mutableStateOf(targetCandidates.firstOrNull()?.list?.id)
    }
    var moveSourceToTrash by remember { mutableStateOf(false) }

    val selectedTarget = targetCandidates.firstOrNull { it.list.id == selectedTargetId }
    val displaySourceTitle = sourceListTitle.ifBlank { "this list" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dialogColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MergeType,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        },
        title = {
            Text(
                text = "Merge \"$displaySourceTitle\"",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose a destination list for $sourceItemCount item${if (sourceItemCount == 1) "" else "s"}. Matching unchecked items with the same name and unit will combine their quantities automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .testTag("merge_target_list")
                ) {
                    items(targetCandidates, key = { it.list.id }) { candidate ->
                        val isSelected = candidate.list.id == selectedTargetId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(
                                    alpha = if (isLiquidGlass) 0.80f else 1f
                                )
                                isLiquidGlass -> LiquidGlassStyle.innerCardColor(isDark)
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = when {
                                isSelected -> BorderStroke(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                )
                                isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .liquidGlassSheen(
                                    enabled = isLiquidGlass && !isSelected,
                                    isDark = isDark,
                                    cornerRadius = 14.dp
                                )
                                .clickable { selectedTargetId = candidate.list.id }
                                .testTag("merge_target_${candidate.list.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { selectedTargetId = candidate.list.id }
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = candidate.list.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val total = candidate.totalCount
                                    val unchecked = total - candidate.checkedCount
                                    Text(
                                        text = "$total item${if (total == 1) "" else "s"} · $unchecked remaining",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { moveSourceToTrash = !moveSourceToTrash }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("merge_delete_source_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Checkbox(
                        checked = moveSourceToTrash,
                        onCheckedChange = { moveSourceToTrash = it }
                    )
                    Text(
                        text = "Move \"$displaySourceTitle\" to Trash after merging",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val target = selectedTarget ?: return@TextButton
                    onConfirm(target, moveSourceToTrash)
                },
                enabled = selectedTarget != null,
                modifier = Modifier.testTag("confirm_merge_lists_button")
            ) {
                Text("Merge")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
