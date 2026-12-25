package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.CardDensity
import com.example.data.NoteEntity
import com.example.domain.DayNameFormatter
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.SubtlePalette
import com.example.ui.theme.liquidGlassSheen

@Composable
fun NotesTabContent(
    notes: List<NoteEntity>,
    totalCount: Int,
    searchQuery: String,
    settings: AppSettings,
    isDark: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onCreateListFromNote: (NoteEntity) -> Unit = {},
    onDeleteNote: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerRadius = settings.cardCornerStyle.radiusDp.dp
    val cardSpacing = when (settings.cardDensity) {
        CardDensity.COMPACT -> 8.dp
        CardDensity.STANDARD -> 10.dp
        CardDensity.COMFORTABLE -> 14.dp
    }

    val isLiquidGlass = LocalLiquidGlassEnabled.current
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            if (totalCount > 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search notes by header or body") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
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
                        focusedContainerColor = when {
                            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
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
                        .testTag("notes_search_input")
                )
            }

            if (notes.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_clipboard_pen),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (totalCount == 0) "No notes yet" else "No matching notes",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (totalCount == 0) {
                            "Tap the + button to write a note with a header, body, and creation date & time."
                        } else {
                            "Try another keyword in your search."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(cardSpacing),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(notes, key = { "note_${it.id}" }) { note ->
                        NoteCard(
                            note = note,
                            settings = settings,
                            isDark = isDark,
                            cornerRadius = cornerRadius,
                            onClick = { onOpenNote(note.id) },
                            onCreateList = { onCreateListFromNote(note) },
                            onDelete = { onDeleteNote(note) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: NoteEntity,
    settings: AppSettings,
    isDark: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onCreateList: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val tone = remember(note.id, note.createdAt) {
        SubtlePalette.toneForList(note.id, note.createdAt)
    }
    val baseCardSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardColor = when {
        isLiquidGlass -> LiquidGlassStyle.tintedSurfaceColor(
            tone = tone,
            isDark = isDark,
            subtleEnabled = settings.subtleListColors,
            tintRatio = settings.tintIntensity.ratio
        )
        settings.subtleListColors -> SubtlePalette.blendedSurface(
            baseSurface = baseCardSurface,
            tone = tone,
            isDark = isDark,
            ratio = settings.tintIntensity.ratio
        )
        else -> baseCardSurface
    }
    val cardBorder = when {
        isLiquidGlass -> LiquidGlassStyle.borderStroke(
            isDark = isDark,
            accent = if (settings.subtleListColors) tone.accent else null
        )
        settings.showCardBorders -> BorderStroke(
            1.dp,
            if (settings.subtleListColors) {
                tone.accent.copy(alpha = if (isDark) 0.28f else 0.44f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
        else -> null
    }

    val formattedCreatedAt = remember(note.createdAt) {
        DayNameFormatter.formatDateTimeSubtitle(note.createdAt)
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = cardColor,
        border = cardBorder,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .liquidGlassSheen(enabled = isLiquidGlass, isDark = isDark, cornerRadius = cornerRadius)
            .clickable(onClick = onClick)
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = formattedCreatedAt,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.body.isNotBlank()) {
                        IconButton(
                            onClick = onCreateList,
                            modifier = Modifier.testTag("note_to_list_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddShoppingCart,
                                contentDescription = "Create shopping list from note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_note_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete note",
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

            if (note.header.isNotBlank()) {
                Text(
                    text = note.header,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }

            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
        }
    }
}
