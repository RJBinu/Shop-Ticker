package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.ShoppingListWithItems
import com.example.data.ThemeMode
import com.example.domain.MealPlanDays
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeStep
import com.example.domain.SavedRecipe
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.components.CategoryTag
import com.example.ui.components.CookingModeDialog
import com.example.ui.components.EditRecipeIngredientDialog
import com.example.ui.components.EditRecipeMetadataDialog
import com.example.ui.components.EditRecipeStepDialog
import com.example.ui.components.TargetListPickerDialog
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    recipe: SavedRecipe?,
    settings: AppSettings,
    targetLists: List<ShoppingListWithItems>,
    onBack: () -> Unit,
    onAdjustServings: (SavedRecipe, Int) -> Unit,
    onSetMealPlanDay: (Long, String) -> Unit,
    onToggleStepCompleted: (Long, Int) -> Unit,
    onResetProgress: (Long) -> Unit,
    onDeleteRecipe: (Long) -> Unit,
    onAddIngredientsToList: (
        recipe: SavedRecipe,
        ingredients: List<RecipeIngredient>,
        targetListId: Long?,
        onCompleted: (listId: Long, message: String) -> Unit
    ) -> Unit,
    onOpenShoppingList: (Long) -> Unit,
    onUpdateMetadata: (SavedRecipe, String, String, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onUpsertIngredient: (SavedRecipe, RecipeIngredient, Boolean) -> Unit = { _, _, _ -> },
    onDeleteIngredient: (SavedRecipe, String) -> Unit = { _, _ -> },
    onUpsertStep: (SavedRecipe, RecipeStep, Boolean) -> Unit = { _, _, _ -> },
    onDeleteStep: (SavedRecipe, Int) -> Unit = { _, _ -> },
    onSetStepCompleted: (SavedRecipe, Int, Boolean) -> Unit = { r, step, _ ->
        onToggleStepCompleted(r.id, step)
    }
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
        ThemeMode.LIQUID_GLASS -> systemDark
    }
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedIngredientIds by remember(recipe?.id) {
        mutableStateOf(recipe?.ingredients?.map { it.id }?.toSet() ?: emptySet())
    }
    LaunchedEffect(recipe?.id, recipe?.ingredients) {
        if (recipe != null && selectedIngredientIds.isEmpty()) {
            selectedIngredientIds = recipe.ingredients.map { it.id }.toSet()
        }
    }

    var pendingIngredientsToShop by remember { mutableStateOf<List<RecipeIngredient>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCookingMode by remember { mutableStateOf(false) }
    var showEditMetadata by remember { mutableStateOf(false) }
    var editingIngredientTarget by remember { mutableStateOf<Pair<RecipeIngredient?, Boolean>?>(null) }
    var editingStepTarget by remember { mutableStateOf<Pair<RecipeStep?, Boolean>?>(null) }

    LiquidGlassBackdrop(isDark = isDark) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = if (isLiquidGlass) Color.Transparent else MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isLiquidGlass) {
                            LiquidGlassStyle.barColor(isDark)
                        } else {
                            MaterialTheme.colorScheme.background
                        }
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("recipe_detail_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = recipe?.title ?: "Recipe",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        if (recipe != null) {
                            IconButton(
                                onClick = { showEditMetadata = true },
                                modifier = Modifier.testTag("recipe_edit_metadata_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit recipe info"
                                )
                            }
                            if (recipe.sourceUrl.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(recipe.sourceUrl))
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("recipe_open_source_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.OpenInNew,
                                        contentDescription = "Open source video link"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("recipe_detail_delete_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.DeleteOutline,
                                    contentDescription = "Delete recipe"
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            if (recipe == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Recipe not found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val cardCorner = settings.cardCornerStyle.radiusDp.dp
                    val itemCorner = (settings.cardCornerStyle.radiusDp - 4).coerceAtLeast(10).dp
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .testTag("recipe_detail_list")
                    ) {
                        item(key = "overview_card") {
                            Surface(
                                shape = RoundedCornerShape(cardCorner),
                                color = if (isLiquidGlass) {
                                    LiquidGlassStyle.surfaceColor(isDark, elevated = true)
                                } else if (isDark) {
                                    MaterialTheme.colorScheme.surfaceContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = when {
                                    isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                    settings.showCardBorders -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    else -> null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSheen(isLiquidGlass, isDark, cardCorner)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = recipe.sourcePlatform.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (recipe.prepTimeMinutes > 0) {
                                            TimeBadge("Prep ${recipe.prepTimeMinutes}m")
                                        }
                                        if (recipe.cookTimeMinutes > 0) {
                                            TimeBadge("Cook ${recipe.cookTimeMinutes}m")
                                        }
                                    }

                                    if (recipe.summary.isNotBlank()) {
                                        Text(
                                            text = recipe.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Meal Plan Day",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            items(MealPlanDays.choices, key = { it.ifEmpty { "UNSCHEDULED" } }) { day ->
                                                FilterChip(
                                                    selected = recipe.mealPlanDay == day,
                                                    onClick = { onSetMealPlanDay(recipe.id, day) },
                                                    label = { Text(MealPlanDays.labelFor(day)) },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                )
                                            }
                                        }
                                    }

                                    if (recipe.steps.isNotEmpty()) {
                                        FilledTonalButton(
                                            onClick = { showCookingMode = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("recipe_start_cooking_mode")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Start Hands-Free Cooking Mode",
                                                modifier = Modifier.padding(start = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "ingredients_header") {
                            Surface(
                                shape = RoundedCornerShape(cardCorner),
                                color = if (isLiquidGlass) {
                                    LiquidGlassStyle.surfaceColor(isDark)
                                } else if (isDark) {
                                    MaterialTheme.colorScheme.surfaceContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = when {
                                    isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                    settings.showCardBorders -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    else -> null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassSheen(isLiquidGlass, isDark, cardCorner)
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
                                        Text(
                                            text = "Ingredients (${recipe.ingredients.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = { onAdjustServings(recipe, -1) },
                                                enabled = recipe.desiredServings > 1,
                                                modifier = Modifier.testTag("recipe_servings_minus")
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Remove,
                                                    contentDescription = "Decrease servings"
                                                )
                                            }
                                            Text(
                                                text = "${recipe.desiredServings} serv.",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.testTag("recipe_servings_value")
                                            )
                                            IconButton(
                                                onClick = { onAdjustServings(recipe, 1) },
                                                enabled = recipe.desiredServings < 50,
                                                modifier = Modifier.testTag("recipe_servings_plus")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Increase servings"
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val allSelected = recipe.ingredients.isNotEmpty() &&
                                            selectedIngredientIds.size == recipe.ingredients.size
                                        TextButton(
                                            onClick = {
                                                selectedIngredientIds = if (allSelected) {
                                                    emptySet()
                                                } else {
                                                    recipe.ingredients.map { it.id }.toSet()
                                                }
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("recipe_select_all_ingredients")
                                        ) {
                                            Icon(
                                                imageVector = if (allSelected) AppIcons.Deselect else AppIcons.SelectAll,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (allSelected) "Clear selection" else "Select all",
                                                modifier = Modifier.padding(start = 6.dp)
                                            )
                                        }
                                        Text(
                                            text = "${selectedIngredientIds.size} selected",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        items(
                            items = recipe.ingredients,
                            key = { "ing_${it.id}" }
                        ) { ing ->
                            val isSelected = ing.id in selectedIngredientIds
                            val scaledQty = RecipeHelpers.scaleIngredientQuantity(
                                baseQuantity = ing.quantity,
                                baseServings = recipe.baseServings,
                                targetServings = recipe.desiredServings
                            )
                            val catInfo = ShoppingCategory.resolve(
                                code = ing.category,
                                customCategories = settings.customCategories
                            )
                            Surface(
                                shape = RoundedCornerShape(itemCorner),
                                color = if (isLiquidGlass) {
                                    LiquidGlassStyle.surfaceColor(isDark)
                                } else if (isDark) {
                                    MaterialTheme.colorScheme.surfaceContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = when {
                                    isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
                                    settings.showCardBorders -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    else -> null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(itemCorner))
                                    .liquidGlassSheen(isLiquidGlass, isDark, itemCorner)
                                    .clickable {
                                        selectedIngredientIds = if (isSelected) {
                                            selectedIngredientIds - ing.id
                                        } else {
                                            selectedIngredientIds + ing.id
                                        }
                                    }
                                    .testTag("recipe_ingredient_${ing.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedIngredientIds = if (checked) {
                                                selectedIngredientIds + ing.id
                                            } else {
                                                selectedIngredientIds - ing.id
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = formatQuantityWithUnit(scaledQty, ing.unit),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = ing.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CategoryTag(category = catInfo, isDark = isDark)
                                            if (ing.prepNote.isNotBlank()) {
                                                Text(
                                                    text = ing.prepNote,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { editingIngredientTarget = ing to false },
                                        modifier = Modifier.testTag("recipe_edit_ing_${ing.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${ing.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingIngredientsToShop = listOf(ing) },
                                        modifier = Modifier.testTag("recipe_add_single_ing_${ing.id}")
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.AddShoppingCart,
                                            contentDescription = "Add ${ing.name} to shopping list",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "add_ingredient_cta") {
                            OutlinedButton(
                                onClick = { editingIngredientTarget = null to true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("recipe_add_ingredient_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Add Ingredient", modifier = Modifier.padding(start = 6.dp))
                            }
                        }

                        if (recipe.ingredients.isNotEmpty()) {
                            item(key = "add_selected_cta") {
                                val chosen = recipe.ingredients.filter { it.id in selectedIngredientIds }
                                Button(
                                    onClick = { pendingIngredientsToShop = chosen },
                                    enabled = chosen.isNotEmpty(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("recipe_add_selected_to_list_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.AddShoppingCart,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Add ${chosen.size} Item${if (chosen.size == 1) "" else "s"} to Shopping List",
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }

                        item(key = "steps_header") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Step-by-Step Instructions",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (recipe.completedSteps.isNotEmpty()) {
                                        TextButton(
                                            onClick = { onResetProgress(recipe.id) },
                                            modifier = Modifier.testTag("recipe_reset_steps_button")
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.RestartAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text("Reset", modifier = Modifier.padding(start = 4.dp))
                                        }
                                    }
                                }
                                if (recipe.steps.isNotEmpty()) {
                                    val progress = recipe.completedSteps.size.toFloat() / recipe.steps.size.toFloat()
                                    LinearProgressIndicator(
                                        progress = { progress.coerceIn(0f, 1f) },
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = recipe.steps,
                            key = { "step_${it.stepNumber}" }
                        ) { step ->
                            RecipeStepCard(
                                step = step,
                                isCompleted = step.stepNumber in recipe.completedSteps,
                                isDark = isDark,
                                isLiquidGlass = isLiquidGlass,
                                cornerRadius = cardCorner,
                                showBorders = settings.showCardBorders,
                                onToggle = { onToggleStepCompleted(recipe.id, step.stepNumber) },
                                onEdit = { editingStepTarget = step to false }
                            )
                        }

                        item(key = "add_step_cta") {
                            OutlinedButton(
                                onClick = { editingStepTarget = null to true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("recipe_add_step_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Add Cooking Step", modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (recipe != null && pendingIngredientsToShop != null) {
        val toAdd = pendingIngredientsToShop!!
        TargetListPickerDialog(
            title = "Add ${toAdd.size} item${if (toAdd.size == 1) "" else "s"} to list",
            subtitle = "Choose an existing shopping list (matching items merge automatically) or create a new list.",
            targetLists = targetLists,
            newListLabel = "Create \"${recipe.title}\" list",
            onSelectList = { candidate ->
                pendingIngredientsToShop = null
                onAddIngredientsToList(recipe, toAdd, candidate.list.id) { listId, msg ->
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = "Open List",
                            duration = SnackbarDuration.Long
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            onOpenShoppingList(listId)
                        }
                    }
                }
            },
            onCreateNewList = {
                pendingIngredientsToShop = null
                onAddIngredientsToList(recipe, toAdd, null) { listId, msg ->
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = "Open List",
                            duration = SnackbarDuration.Long
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            onOpenShoppingList(listId)
                        }
                    }
                }
            },
            onDismiss = { pendingIngredientsToShop = null },
            icon = AppIcons.AddShoppingCart
        )
    }

    if (showDeleteConfirm && recipe != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = if (isLiquidGlass) {
                LiquidGlassStyle.dialogColor(isDark)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            tonalElevation = if (isLiquidGlass) 0.dp else 6.dp,
            title = { Text("Delete saved recipe?") },
            text = { Text("This removes \"${recipe.title}\" from your saved recipes. Existing shopping lists are kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteRecipe(recipe.id)
                    },
                    modifier = Modifier.testTag("recipe_confirm_delete_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditMetadata && recipe != null) {
        EditRecipeMetadataDialog(
            recipe = recipe,
            onDismiss = { showEditMetadata = false },
            onSave = { title, summary, prep, cook ->
                showEditMetadata = false
                onUpdateMetadata(recipe, title, summary, prep, cook)
            }
        )
    }

    if (editingIngredientTarget != null && recipe != null) {
        val (targetIng, isNew) = editingIngredientTarget!!
        EditRecipeIngredientDialog(
            initialIngredient = targetIng,
            customCategories = settings.customCategories,
            onDismiss = { editingIngredientTarget = null },
            onSave = { updated ->
                editingIngredientTarget = null
                onUpsertIngredient(recipe, updated, isNew)
            },
            onDelete = if (!isNew && targetIng != null) {
                {
                    editingIngredientTarget = null
                    onDeleteIngredient(recipe, targetIng.id)
                }
            } else {
                null
            }
        )
    }

    if (editingStepTarget != null && recipe != null) {
        val (targetStep, isNew) = editingStepTarget!!
        EditRecipeStepDialog(
            initialStep = targetStep,
            nextStepNumber = recipe.steps.size + 1,
            onDismiss = { editingStepTarget = null },
            onSave = { updated ->
                editingStepTarget = null
                onUpsertStep(recipe, updated, isNew)
            },
            onDelete = if (!isNew && targetStep != null) {
                {
                    editingStepTarget = null
                    onDeleteStep(recipe, targetStep.stepNumber)
                }
            } else {
                null
            }
        )
    }

    if (showCookingMode && recipe != null && recipe.steps.isNotEmpty()) {
        CookingModeDialog(
            recipe = recipe,
            onSetStepCompleted = { stepNumber, completed ->
                onSetStepCompleted(recipe, stepNumber, completed)
            },
            onDismiss = { showCookingMode = false }
        )
    }
}

@Composable
private fun TimeBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = AppIcons.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecipeStepCard(
    step: RecipeStep,
    isCompleted: Boolean,
    isDark: Boolean,
    isLiquidGlass: Boolean,
    cornerRadius: androidx.compose.ui.unit.Dp,
    showBorders: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = when {
            isCompleted && isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark).copy(alpha = 0.55f)
            isCompleted -> MaterialTheme.colorScheme.surfaceContainerLow
            isLiquidGlass -> LiquidGlassStyle.surfaceColor(isDark, elevated = true)
            isDark -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = when {
            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
            showBorders -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .liquidGlassSheen(isLiquidGlass, isDark, cornerRadius)
            .clickable(onClick = onToggle)
            .testTag("recipe_step_${step.stepNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isCompleted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Step completed",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = step.stepNumber.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else null,
                        color = if (isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (step.durationMinutes != null && step.durationMinutes > 0) {
                        TimeBadge("${step.durationMinutes} min")
                    }
                }
                Text(
                    text = step.instruction,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("recipe_edit_step_${step.stepNumber}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit step ${step.stepNumber}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
