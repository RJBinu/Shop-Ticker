package com.example.ui.components

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShoppingItemEntity
import com.example.domain.ParsedShoppingItem
import com.example.domain.ParserOptions
import com.example.domain.ShoppingCategory
import com.example.domain.ShoppingTextParser
import com.example.domain.formatQuantityWithUnit
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PasteListSheet(
    title: String,
    initialText: String = "",
    suggestedListTitle: String? = null,
    showTitleField: Boolean = true,
    confirmLabel: String = "Create List",
    parserOptions: ParserOptions = ParserOptions(),
    autoInferCategory: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (rawText: String, listTitle: String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current

    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var listTitle by remember(suggestedListTitle) {
        mutableStateOf(suggestedListTitle.orEmpty())
    }
    var pasteHideNonce by remember { mutableIntStateOf(0) }
    var editingPreviewIndex by remember { mutableStateOf<Int?>(null) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var titleFieldBounds by remember { mutableStateOf<Rect?>(null) }
    var inputFieldBounds by remember { mutableStateOf<Rect?>(null) }

    fun hideKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
        view.clearFocus()
    }

    LaunchedEffect(pasteHideNonce) {
        if (pasteHideNonce > 0) {
            hideKeyboard()
            delay(80)
            hideKeyboard()
        }
    }

    val parsedPreview: List<ParsedShoppingItem> = remember(rawText, parserOptions) {
        ShoppingTextParser.parseList(rawText, parserOptions)
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    ModalBottomSheet(
        onDismissRequest = {
            hideKeyboard()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.sheetColor(isDark)
        } else {
            MaterialTheme.colorScheme.surface
        },
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type == PointerEventType.Press) {
                                    hideKeyboard()
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                BottomSheetDefaults.DragHandle()
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { rootCoords = it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press) {
                                val change = event.changes.firstOrNull()
                                val coords = rootCoords
                                if (change != null && coords != null && coords.isAttached) {
                                    val windowPos = coords.localToWindow(change.position)
                                    val inTitle = titleFieldBounds?.contains(windowPos) == true
                                    val inInput = inputFieldBounds?.contains(windowPos) == true
                                    if (!inTitle && !inInput) {
                                        hideKeyboard()
                                    }
                                }
                            }
                        }
                    }
                }
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilledTonalButton(
                    onClick = {
                        val clip = clipboardManager.getText()?.text.orEmpty()
                        if (clip.isNotBlank()) {
                            rawText = if (rawText.isBlank()) clip else "$rawText\n$clip"
                        }
                        hideKeyboard()
                        pasteHideNonce++
                    },
                    modifier = Modifier.testTag("paste_clipboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.paste_from_clipboard))
                }
            }

            if (showTitleField) {
                OutlinedTextField(
                    value = listTitle,
                    onValueChange = { listTitle = it },
                    label = { Text("List name (auto-named by day)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) titleFieldBounds = coords.boundsInWindow()
                        }
                        .testTag("list_title_input")
                )
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = { newText ->
                    val delta = newText.length - rawText.length
                    val addedNewlines = newText.count { it == '\n' } > rawText.count { it == '\n' }
                    val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                    val matchesClip = clip.isNotEmpty() && delta > 1 && newText.contains(clip)
                    val looksLikePaste = (delta > 1 && addedNewlines) || matchesClip || delta >= 16
                    rawText = newText
                    if (looksLikePaste) {
                        hideKeyboard()
                        pasteHideNonce++
                    }
                },
                label = { Text("Paste list") },
                placeholder = {
                    Text(
                        "2kg rice, 3l milk, 6 pcs eggs, tomatoes\nor one item per line"
                    )
                },
                trailingIcon = {
                    if (rawText.isNotEmpty()) {
                        IconButton(onClick = { rawText = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear text"
                            )
                        }
                    }
                },
                minLines = 5,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) inputFieldBounds = coords.boundsInWindow()
                    }
                    .testTag("vertical_list_input")
            )

            AnimatedVisibility(visible = parsedPreview.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Detected ${parsedPreview.size} item${if (parsedPreview.size == 1) "" else "s"} with quantities",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(parsedPreview) { index, item ->
                                val inferredCategory = remember(item.name, autoInferCategory) {
                                    if (autoInferCategory) {
                                        ShoppingCategory.inferFromName(item.name)
                                    } else {
                                        ShoppingCategory.OTHER
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = { hideKeyboard() },
                                            onLongClick = {
                                                hideKeyboard()
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                editingPreviewIndex = index
                                            },
                                            onLongClickLabel = "Edit ${item.name}"
                                        )
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("paste_preview_item_$index"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}. ${item.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (autoInferCategory) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        CategoryTag(category = inferredCategory)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = formatQuantityWithUnit(item.quantity, item.unit),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 4.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (parsedPreview.isEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Supports: 2 kg, 500g, 1.5L, 3 pcs, x4, dozens, packs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    hideKeyboard()
                    onConfirm(rawText, listTitle.ifBlank { null })
                },
                enabled = parsedPreview.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_paste_list_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (parsedPreview.isNotEmpty()) {
                        "$confirmLabel (${parsedPreview.size})"
                    } else {
                        confirmLabel
                    }
                )
            }
        }
    }

    editingPreviewIndex?.let { index ->
        val previewItem = parsedPreview.getOrNull(index)
        if (previewItem != null) {
            val inferredCategory = if (autoInferCategory) {
                ShoppingCategory.inferFromName(previewItem.name)
            } else {
                ShoppingCategory.OTHER
            }
            ItemQuantityDialog(
                item = ShoppingItemEntity(
                    id = 0L,
                    listId = 0L,
                    name = previewItem.name,
                    quantity = previewItem.quantity,
                    unit = previewItem.unit,
                    category = inferredCategory.code
                ),
                onDismiss = { editingPreviewIndex = null },
                onSave = { newName, newQty, newUnit, _, _ ->
                    val cleanedName = newName.trim().ifEmpty { previewItem.name }
                    rawText = ShoppingTextParser.replaceParsedItemAt(
                        rawText = rawText,
                        itemIndex = index,
                        replacement = "${formatQuantityWithUnit(newQty, newUnit)} $cleanedName",
                        options = parserOptions
                    )
                    editingPreviewIndex = null
                }
            )
        }
    }
}
