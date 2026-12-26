package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.CustomCategory
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeStep
import com.example.domain.SavedRecipe
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantity
import com.example.domain.formatQuantityWithUnit
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun EditRecipeMetadataDialog(
    recipe: SavedRecipe,
    onDismiss: () -> Unit,
    onSave: (title: String, summary: String, prepMinutes: Int, cookMinutes: Int) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var title by remember(recipe.id) { mutableStateOf(recipe.title) }
    var summary by remember(recipe.id) { mutableStateOf(recipe.summary) }
    var prepText by remember(recipe.id) { mutableStateOf(recipe.prepTimeMinutes.toString()) }
    var cookText by remember(recipe.id) { mutableStateOf(recipe.cookTimeMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dialogColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
        title = { Text("Edit Recipe Info") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Recipe title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_recipe_title_input")
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Summary") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_recipe_summary_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = prepText,
                        onValueChange = { prepText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Prep (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_recipe_prep_input")
                    )
                    OutlinedTextField(
                        value = cookText,
                        onValueChange = { cookText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Cook (min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_recipe_cook_input")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val prep = prepText.toIntOrNull()?.coerceIn(0, 1440) ?: 0
                    val cook = cookText.toIntOrNull()?.coerceIn(0, 1440) ?: 0
                    onSave(title, summary, prep, cook)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("edit_recipe_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditRecipeIngredientDialog(
    initialIngredient: RecipeIngredient?,
    customCategories: List<CustomCategory>,
    onDismiss: () -> Unit,
    onSave: (RecipeIngredient) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var name by remember(initialIngredient) { mutableStateOf(initialIngredient?.name ?: "") }
    var quantityText by remember(initialIngredient) {
        mutableStateOf(formatQuantity(initialIngredient?.quantity ?: 1.0))
    }
    var unit by remember(initialIngredient) { mutableStateOf(initialIngredient?.unit ?: "pcs") }
    var categoryCode by remember(initialIngredient) {
        mutableStateOf(initialIngredient?.category ?: ShoppingCategory.OTHER.code)
    }
    var prepNote by remember(initialIngredient) { mutableStateOf(initialIngredient?.prepNote ?: "") }

    val quickUnits = remember { listOf("pcs", "g", "kg", "ml", "tbsp", "tsp", "cup", "cloves", "pack") }
    val allCategories = remember(customCategories) {
        ShoppingCategory.entries.map { it.toInfo() } + customCategories.map { ShoppingCategory.customInfo(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dialogColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
        title = {
            Text(if (initialIngredient == null) "Add Ingredient" else "Edit Ingredient")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ingredient name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_ing_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { raw ->
                            quantityText = raw.filter { it.isDigit() || it == '.' }.take(8)
                        },
                        label = { Text("Quantity") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_ing_qty_input")
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_ing_unit_input")
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(quickUnits, key = { it }) { candidate ->
                        FilterChip(
                            selected = unit.equals(candidate, ignoreCase = true),
                            onClick = { unit = candidate },
                            label = { Text(candidate) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                OutlinedTextField(
                    value = prepNote,
                    onValueChange = { prepNote = it },
                    label = { Text("Prep note (optional)") },
                    placeholder = { Text("e.g. finely diced, room temp") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_ing_prep_input")
                )

                Text(
                    text = "Aisle category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryCode.equals(cat.code, ignoreCase = true),
                            onClick = { categoryCode = cat.code },
                            label = { Text(cat.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val qty = quantityText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
                    onSave(
                        RecipeIngredient(
                            id = initialIngredient?.id ?: "",
                            name = name.trim(),
                            quantity = qty,
                            unit = RecipeHelpers.normalizeCulinaryUnit(unit),
                            category = categoryCode,
                            prepNote = prepNote.trim()
                        )
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("edit_ing_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("edit_ing_delete_button")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun EditRecipeStepDialog(
    initialStep: RecipeStep?,
    nextStepNumber: Int,
    onDismiss: () -> Unit,
    onSave: (RecipeStep) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var title by remember(initialStep) {
        mutableStateOf(initialStep?.title ?: "Step $nextStepNumber")
    }
    var instruction by remember(initialStep) {
        mutableStateOf(initialStep?.instruction ?: "")
    }
    var durationText by remember(initialStep) {
        mutableStateOf(initialStep?.durationMinutes?.toString() ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isLiquidGlass) {
            LiquidGlassStyle.dialogColor(isDark)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
        title = {
            Text(if (initialStep == null) "Add Cooking Step" else "Edit Step ${initialStep.stepNumber}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Step heading") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_step_title_input")
                )
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text("Instruction") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_step_instruction_input")
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Timer duration in minutes (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_step_duration_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val duration = durationText.toIntOrNull()?.takeIf { it > 0 }
                    onSave(
                        RecipeStep(
                            stepNumber = initialStep?.stepNumber ?: nextStepNumber,
                            title = title.trim().ifEmpty { "Step ${initialStep?.stepNumber ?: nextStepNumber}" },
                            instruction = instruction.trim(),
                            durationMinutes = duration
                        )
                    )
                },
                enabled = instruction.isNotBlank() || title.isNotBlank(),
                modifier = Modifier.testTag("edit_step_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("edit_step_delete_button")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun CookingModeDialog(
    recipe: SavedRecipe,
    onSetStepCompleted: (stepNumber: Int, completed: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val steps = recipe.steps
    if (steps.isEmpty()) return

    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val initialStepIdx = remember(recipe.id) {
        steps.indexOfFirst { it.stepNumber !in recipe.completedSteps }.takeIf { it >= 0 } ?: 0
    }
    var currentIndex by remember(recipe.id) { mutableIntStateOf(initialStepIdx) }
    val safeIndex = currentIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]

    var keepScreenOn by remember { mutableStateOf(true) }
    var showIngredientsPeek by remember { mutableStateOf(false) }

    val initialDurationSeconds = (currentStep.durationMinutes ?: 0).coerceAtLeast(0) * 60
    var totalSeconds by remember(currentStep.stepNumber, currentStep.durationMinutes) {
        mutableIntStateOf(initialDurationSeconds)
    }
    var remainingSeconds by remember(currentStep.stepNumber, currentStep.durationMinutes) {
        mutableIntStateOf(initialDurationSeconds)
    }
    var timerRunning by remember(currentStep.stepNumber) { mutableStateOf(false) }
    var timerFinished by remember(currentStep.stepNumber) { mutableStateOf(false) }

    DisposableEffect(keepScreenOn, view) {
        view.keepScreenOn = keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(timerRunning, currentStep.stepNumber) {
        while (timerRunning && remainingSeconds > 0) {
            delay(1000L)
            if (remainingSeconds > 0) {
                remainingSeconds -= 1
                if (remainingSeconds == 0) {
                    timerRunning = false
                    timerFinished = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassBackdrop(isDark = isDark) {
            Surface(
                color = if (isLiquidGlass) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .testTag("cooking_mode_dialog")
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cooking Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Keep awake",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = keepScreenOn,
                            onCheckedChange = { keepScreenOn = it },
                            modifier = Modifier.testTag("cooking_keep_awake_switch")
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("cooking_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close cooking mode")
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Step ${safeIndex + 1} of ${steps.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${recipe.completedSteps.size}/${steps.size} done",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ((safeIndex + 1).toFloat() / steps.size.toFloat()).coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                }

                if (recipe.ingredients.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { showIngredientsPeek = !showIngredientsPeek },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("cooking_ingredients_toggle")
                    ) {
                        Icon(
                            imageVector = AppIcons.RestaurantMenu,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (showIngredientsPeek) {
                                "Hide Ingredients"
                            } else {
                                "Quick-Peek Ingredients (${recipe.ingredients.size})"
                            },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showIngredientsPeek) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark)
                            isDark -> MaterialTheme.colorScheme.surfaceContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (isLiquidGlass) {
                            LiquidGlassStyle.borderStroke(isDark)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp)
                            .liquidGlassSheen(isLiquidGlass, isDark, 16.dp)
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(recipe.ingredients, key = { "peek_${it.id}" }) { ing ->
                                val scaled = RecipeHelpers.scaleIngredientQuantity(
                                    baseQuantity = ing.quantity,
                                    baseServings = recipe.baseServings,
                                    targetServings = recipe.desiredServings
                                )
                                Text(
                                    text = "• ${formatQuantityWithUnit(scaled, ing.unit)} ${ing.name}" +
                                        if (ing.prepNote.isNotBlank()) " (${ing.prepNote})" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                val stepScrollState = rememberScrollState()
                LaunchedEffect(currentStep.stepNumber) {
                    stepScrollState.scrollTo(0)
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = when {
                        isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark, elevated = true)
                        isDark -> MaterialTheme.colorScheme.surfaceContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = if (isLiquidGlass) {
                        LiquidGlassStyle.borderStroke(isDark)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .liquidGlassSheen(isLiquidGlass, isDark, 22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(stepScrollState)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val isDone = currentStep.stepNumber in recipe.completedSteps
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        color = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Step completed",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(
                                        text = currentStep.stepNumber.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Text(
                                text = currentStep.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = currentStep.instruction,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 18.sp,
                                lineHeight = 27.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Interactive Step Timer Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (timerFinished) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Timer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (timerFinished) "Timer finished!" else "Step Timer",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text(
                                        text = formatTimerSeconds(remainingSeconds),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.testTag("cooking_timer_display")
                                    )
                                }

                                if (totalSeconds > 0) {
                                    LinearProgressIndicator(
                                        progress = {
                                            (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
                                        },
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (remainingSeconds == 0) {
                                                val added = if (initialDurationSeconds > 0) initialDurationSeconds else 60
                                                totalSeconds = added
                                                remainingSeconds = added
                                                timerFinished = false
                                                timerRunning = true
                                            } else {
                                                timerFinished = false
                                                timerRunning = !timerRunning
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("cooking_timer_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (timerRunning) AppIcons.Pause else AppIcons.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = when {
                                                timerRunning -> "Pause"
                                                remainingSeconds > 0 && remainingSeconds < totalSeconds -> "Resume"
                                                remainingSeconds == 0 && initialDurationSeconds == 0 -> "Start 1m"
                                                else -> "Start"
                                            },
                                            modifier = Modifier.padding(start = 6.dp)
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            timerFinished = false
                                            remainingSeconds += 60
                                            totalSeconds = maxOf(totalSeconds + 60, remainingSeconds)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("cooking_timer_add_minute")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text("1m", modifier = Modifier.padding(start = 2.dp))
                                    }

                                    IconButton(
                                        onClick = {
                                            timerRunning = false
                                            timerFinished = false
                                            totalSeconds = initialDurationSeconds
                                            remainingSeconds = initialDurationSeconds
                                        },
                                        modifier = Modifier.testTag("cooking_timer_reset")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.RestartAlt,
                                            contentDescription = "Reset step timer"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                        enabled = safeIndex > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("cooking_prev_step")
                    ) {
                        Text("Previous")
                    }

                    val isLastStep = safeIndex == steps.lastIndex
                    Button(
                        onClick = {
                            onSetStepCompleted(currentStep.stepNumber, true)
                            if (isLastStep) {
                                onDismiss()
                            } else {
                                currentIndex = safeIndex + 1
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 52.dp)
                            .testTag("cooking_next_step")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isLastStep) "Finish Cooking" else "Done & Next",
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
}

private fun formatTimerSeconds(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    val mins = clamped / 60
    val secs = clamped % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
