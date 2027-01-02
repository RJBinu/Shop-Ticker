package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.CardDensity
import com.example.data.ShoppingItemEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.components.CategoryTag
import com.example.ui.theme.AppIcons
import com.example.ui.theme.SubtlePalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val CHECKLIST_ENTER_MS = 220
internal const val CHECKLIST_CHECK_EXIT_MS = 185
internal const val CHECKLIST_DELETE_EXIT_MS = 210

internal val ChecklistPlacementSpec = spring<IntOffset>(
    stiffness = Spring.StiffnessMediumLow,
    dampingRatio = Spring.DampingRatioNoBouncy
)
internal val ChecklistFadeInSpec = tween<Float>(
    durationMillis = CHECKLIST_ENTER_MS,
    easing = FastOutSlowInEasing
)
internal val ChecklistFadeOutSpec = tween<Float>(
    durationMillis = CHECKLIST_CHECK_EXIT_MS,
    easing = FastOutSlowInEasing
)

internal enum class ChecklistExitMode {
    NONE,
    CHECK_TOGGLE,
    DELETE
}

internal class InitialItemKeysHolder {
    var seeded: Boolean = false
    val keys: MutableSet<String> = mutableSetOf()
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ShoppingItemRow(
    item: ShoppingItemEntity,
    settings: AppSettings,
    isDark: Boolean,
    showCategoryTag: Boolean,
    showDragHandle: Boolean,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelection: () -> Unit = {},
    isDragging: Boolean,
    isAnyDragging: Boolean,
    dragOffsetY: Float,
    isStepperExpanded: Boolean,
    onOpenStepper: () -> Unit,
    onCloseStepper: () -> Unit,
    onStepQuantity: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggle: () -> Unit,
    onEditItem: () -> Unit,
    onDelete: () -> Unit,
    onQuickEditPrice: (() -> Unit)? = null,
    animateEntry: Boolean = false,
    onEntryShown: () -> Unit = {},
    commitScope: CoroutineScope? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val localScope = rememberCoroutineScope()
    val rowScope = commitScope ?: localScope
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    var exitMode by remember(item.id, item.isChecked) { mutableStateOf(ChecklistExitMode.NONE) }
    val visibilityState = remember(item.id, item.isChecked) {
        MutableTransitionState(!animateEntry).apply { targetState = true }
    }
    LaunchedEffect(item.id, item.isChecked, animateEntry) {
        if (animateEntry) onEntryShown()
    }

    val displayChecked = if (exitMode == ChecklistExitMode.CHECK_TOGGLE) !item.isChecked else item.isChecked
    val checkIconScale by animateFloatAsState(
        targetValue = if (exitMode == ChecklistExitMode.CHECK_TOGGLE) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_icon_scale"
    )

    fun triggerAnimatedToggle() {
        if (exitMode != ChecklistExitMode.NONE) return
        if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        exitMode = ChecklistExitMode.CHECK_TOGGLE
        visibilityState.targetState = false
        rowScope.launch {
            delay(CHECKLIST_CHECK_EXIT_MS.toLong())
            onToggle()
        }
    }

    fun triggerAnimatedDelete() {
        if (exitMode != ChecklistExitMode.NONE) return
        if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        exitMode = ChecklistExitMode.DELETE
        visibilityState.targetState = false
        rowScope.launch {
            delay(CHECKLIST_DELETE_EXIT_MS.toLong())
            onDelete()
        }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (settings.swipeToDeleteEnabled && !isAnyDragging && value == SwipeToDismissBoxValue.EndToStart) {
                if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDelete()
                true
            } else {
                false
            }
        }
    )

    val itemTone = remember(item.id, item.createdAt, item.sortOrder) {
        SubtlePalette.toneForItem(item.id, item.createdAt, item.sortOrder)
    }
    val uncheckedBase = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val checkedBase = MaterialTheme.colorScheme.surfaceContainerLow
    val uncheckedBg = remember(uncheckedBase, itemTone, isDark, settings.subtleItemColors, settings.tintIntensity) {
        if (settings.subtleItemColors) {
            SubtlePalette.blendedSurface(uncheckedBase, itemTone, isDark, settings.tintIntensity.ratio)
        } else {
            uncheckedBase
        }
    }
    val checkedBg = remember(checkedBase, itemTone, isDark, settings.subtleItemColors, settings.tintIntensity) {
        if (settings.subtleItemColors) {
            SubtlePalette.blendedSurface(checkedBase, itemTone, isDark, settings.tintIntensity.ratio * 0.42f)
        } else {
            checkedBase
        }
    }

    val containerColor by animateColorAsState(
        targetValue = if (displayChecked) checkedBg else uncheckedBg,
        animationSpec = tween(140),
        label = "item_bg"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (displayChecked) (if (isDark) 0.58f else 0.72f) else 1f,
        animationSpec = tween(140),
        label = "item_alpha"
    )
    val category = remember(item.category, settings.customCategories) {
        ShoppingCategory.resolve(item.category, settings.customCategories)
    }
    val formattedQty = remember(item.quantity, item.unit) {
        formatQuantityWithUnit(item.quantity, item.unit)
    }
    val formattedPrice = remember(item.unitPrice, item.quantity, settings.currencySymbol) {
        item.lineTotal?.let { CurrencyFormatter.format(it, settings.currencySymbol) }
    }
    val cornerShape = remember(settings.cardCornerStyle) {
        RoundedCornerShape(settings.cardCornerStyle.radiusDp.dp)
    }
    val rowPadding = when (settings.cardDensity) {
        CardDensity.COMPACT -> PaddingValues(start = 4.dp, end = 8.dp, top = 0.dp, bottom = 0.dp)
        CardDensity.STANDARD -> PaddingValues(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
        CardDensity.COMFORTABLE -> PaddingValues(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
    }

    val enterTransition = fadeIn(animationSpec = ChecklistFadeInSpec) +
        expandVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
            expandFrom = Alignment.Top,
            clip = !isDragging
        ) +
        scaleIn(initialScale = 0.95f, animationSpec = ChecklistFadeInSpec)
    val exitTransition = when (exitMode) {
        ChecklistExitMode.DELETE ->
            fadeOut(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(animationSpec = tween(CHECKLIST_DELETE_EXIT_MS, easing = FastOutSlowInEasing)) { -it / 4 } +
                shrinkVertically(animationSpec = tween(CHECKLIST_DELETE_EXIT_MS, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top)
        ChecklistExitMode.CHECK_TOGGLE, ChecklistExitMode.NONE ->
            fadeOut(animationSpec = ChecklistFadeOutSpec) +
                shrinkVertically(animationSpec = tween(CHECKLIST_CHECK_EXIT_MS, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                scaleOut(targetScale = 0.94f, animationSpec = ChecklistFadeOutSpec)
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier.fillMaxWidth()
    ) {
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            enableDismissFromEndToStart = settings.swipeToDeleteEnabled && !isAnyDragging && !selectionMode && exitMode == ChecklistExitMode.NONE,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = dragOffsetY
                    val scale = if (isDragging) 1.02f else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .testTag("swipe_item_${item.id}"),
            backgroundContent = {
                val isArmed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                val swipeBgColor = if (isArmed) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val swipeIconTint = if (isArmed) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cornerShape)
                        .background(swipeBgColor)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(
                        imageVector = AppIcons.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_item_cd),
                        tint = swipeIconTint
                    )
                }
            }
        ) {
            val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
            val primaryColor = MaterialTheme.colorScheme.primary
            val rowBorder = remember(
                settings.showCardBorders, displayChecked, isDragging, isSelected, selectionMode,
                isDark, settings.subtleItemColors, itemTone, outlineVariantColor, primaryColor
            ) {
                when {
                    isDragging || (selectionMode && isSelected) -> BorderStroke(1.8.dp, primaryColor)
                    !settings.showCardBorders -> null
                    displayChecked && isDark -> null
                    displayChecked -> BorderStroke(1.dp, outlineVariantColor.copy(alpha = 0.7f))
                    else -> BorderStroke(
                        1.dp,
                        if (settings.subtleItemColors) itemTone.accent.copy(alpha = if (isDark) 0.22f else 0.42f) else outlineVariantColor
                    )
                }
            }

            Surface(
                shape = cornerShape,
                color = containerColor,
                border = rowBorder,
                shadowElevation = if (isDragging) 8.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cornerShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (selectionMode) onToggleSelection() else if (isStepperExpanded) onCloseStepper()
                        },
                        onLongClick = {
                            if (selectionMode) {
                                onToggleSelection()
                            } else {
                                if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEditItem()
                            }
                        },
                        onLongClickLabel = if (selectionMode) "Toggle ${item.name} selection" else "Edit ${item.name}"
                    )
                    .testTag("shopping_item_row_${item.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(rowPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (selectionMode) onToggleSelection() else triggerAnimatedToggle() },
                        modifier = Modifier
                            .size(48.dp)
                            .alpha(if (selectionMode) 1f else contentAlpha)
                            .testTag(if (selectionMode) "select_item_${item.id}" else "tick_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = when {
                                selectionMode && isSelected -> AppIcons.CheckBox
                                selectionMode -> AppIcons.CheckBoxOutlineBlank
                                displayChecked -> Icons.Rounded.CheckCircle
                                else -> AppIcons.CircleOutlined
                            },
                            contentDescription = when {
                                selectionMode && isSelected -> "Deselect ${item.name}"
                                selectionMode -> "Select ${item.name}"
                                displayChecked -> "Untick ${item.name}"
                                else -> "Tick ${item.name}"
                            },
                            tint = when {
                                selectionMode && isSelected -> MaterialTheme.colorScheme.primary
                                selectionMode -> MaterialTheme.colorScheme.onSurfaceVariant
                                displayChecked -> MaterialTheme.colorScheme.primary
                                isDark -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                            },
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    scaleX = checkIconScale
                                    scaleY = checkIconScale
                                }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(contentAlpha)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (displayChecked && settings.strikeThroughTicked) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.note.isNotBlank() || formattedPrice != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .testTag("item_sub_note_${item.id}")
                                    )
                                }
                                if (formattedPrice != null) {
                                    Text(
                                        text = formattedPrice,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (displayChecked) 0.72f else 0.90f),
                                        maxLines = 1,
                                        modifier = Modifier.testTag("item_price_hint_${item.id}")
                                    )
                                }
                            }
                        }
                    }

                    if (showCategoryTag && settings.showCategoryTags && !isStepperExpanded) {
                        CategoryTag(
                            category = category,
                            isDark = isDark,
                            onClick = onEditItem,
                            modifier = Modifier
                                .alpha(contentAlpha)
                                .testTag("item_category_tag_${item.id}")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    if (isStepperExpanded) {
                        InlineQuantityStepper(
                            item = item,
                            formattedQty = formattedQty,
                            hapticsEnabled = settings.hapticFeedback,
                            contentAlpha = contentAlpha,
                            currencySymbol = settings.currencySymbol,
                            onStepQuantity = onStepQuantity,
                            onCloseStepper = onCloseStepper,
                            onQuickEditPrice = onQuickEditPrice
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (displayChecked) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            border = if (isDark) {
                                null
                            } else {
                                BorderStroke(
                                    1.dp,
                                    if (displayChecked) MaterialTheme.colorScheme.outlineVariant
                                    else MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)
                                )
                            },
                            modifier = Modifier
                                .alpha(contentAlpha)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(9.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenStepper()
                                    },
                                    onLongClick = {
                                        if (settings.hapticFeedback) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onEditItem()
                                    },
                                    onClickLabel = "Adjust ${item.name} quantity inline",
                                    onLongClickLabel = "Edit ${item.name} details"
                                )
                                .testTag("qty_pill_${item.id}")
                        ) {
                            Text(
                                text = formattedQty,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (displayChecked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (showDragHandle && !item.isChecked && !isStepperExpanded && !selectionMode) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .pointerInput(item.id) {
                                    detectDragGestures(
                                        onDragStart = { currentOnDragStart() },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            currentOnDragDelta(dragAmount.y)
                                        },
                                        onDragEnd = { currentOnDragEnd() },
                                        onDragCancel = { currentOnDragEnd() }
                                    )
                                }
                                .testTag("drag_handle_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.DragHandle,
                                contentDescription = "Drag to reorder ${item.name}",
                                tint = if (isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (item.isChecked && !selectionMode) {
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { triggerAnimatedDelete() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_ticked_item_${item.id}")
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = stringResource(R.string.delete_item_cd),
                                tint = if (isDark) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineQuantityStepper(
    item: ShoppingItemEntity,
    formattedQty: String,
    hapticsEnabled: Boolean,
    contentAlpha: Float,
    currencySymbol: String,
    onStepQuantity: (Int) -> Unit,
    onCloseStepper: () -> Unit,
    onQuickEditPrice: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .alpha(contentAlpha)
            .testTag("inline_stepper_bar_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            if (onQuickEditPrice != null) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                        .clickable {
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onQuickEditPrice()
                        }
                        .testTag("inline_price_button_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = currencySymbol,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f))
                    .clickable {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStepQuantity(-1)
                    }
                    .testTag("inline_qty_minus_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Remove,
                    contentDescription = "Decrease ${item.name} quantity",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCloseStepper() }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("inline_qty_value_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formattedQty,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f))
                    .clickable {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onStepQuantity(1)
                    }
                    .testTag("inline_qty_plus_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase ${item.name} quantity",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
