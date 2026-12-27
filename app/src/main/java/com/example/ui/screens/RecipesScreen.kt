package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.domain.MealPlanDays
import com.example.domain.RecipeHelpers
import com.example.domain.SavedRecipe
import com.example.ui.RecipesScreenUiState
import com.example.ui.components.TargetListPickerDialog
import com.example.ui.theme.AppIcons
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.liquidGlassSheen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipesTabContent(
    uiState: RecipesScreenUiState,
    totalRecipeCount: Int,
    settings: AppSettings,
    isDark: Boolean,
    onSelectDayFilter: (String?) -> Unit,
    onOpenRecipe: (Long) -> Unit,
    onQuickShopRecipe: (SavedRecipe, Long?) -> Unit,
    onQuickShopMultipleRecipes: (recipes: List<SavedRecipe>, targetListId: Long?) -> Unit = { _, _ -> },
    onDeleteRecipe: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    var quickShopTargetRecipe by remember { mutableStateOf<SavedRecipe?>(null) }
    var multiShopTargetRecipes by remember { mutableStateOf<List<SavedRecipe>?>(null) }

    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedRecipeIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    LaunchedEffect(uiState.recipes) {
        val validIds = uiState.recipes.map { it.id }.toSet()
        val pruned = selectedRecipeIds.filter { it in validIds }
        if (pruned.size != selectedRecipeIds.size) {
            selectedRecipeIds = pruned
        }
        if (uiState.recipes.size < 2 && selectionMode) {
            selectionMode = false
            selectedRecipeIds = emptyList()
        }
    }

    val selectedIdSet = remember(selectedRecipeIds) { selectedRecipeIds.toSet() }
    val selectedRecipes = remember(uiState.recipes, selectedIdSet) {
        uiState.recipes.filter { it.id in selectedIdSet }
    }

    val cardCorner = settings.cardCornerStyle.radiusDp.dp
    val innerCorner = (settings.cardCornerStyle.radiusDp - 2).coerceAtLeast(10).dp

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .testTag("recipes_lazy_list")
        ) {
            if (totalRecipeCount > 0) {
                item(key = "recipe_day_filter_row") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Saved Meal Plan (${uiState.recipes.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (uiState.recipes.size >= 2) {
                                FilterChip(
                                    selected = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            selectionMode = false
                                            selectedRecipeIds = emptyList()
                                        } else {
                                            selectionMode = true
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.MergeType,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(if (selectionMode) "Done" else "Combine") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("recipes_toggle_multi_select")
                                )
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = uiState.dayFilter == null,
                                    onClick = { onSelectDayFilter(null) },
                                    label = { Text("All ($totalRecipeCount)") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                            items(MealPlanDays.choices, key = { "filter_${it.ifEmpty { "UNSCHEDULED" }}" }) { day ->
                                FilterChip(
                                    selected = uiState.dayFilter == day,
                                    onClick = { onSelectDayFilter(day) },
                                    label = { Text(MealPlanDays.labelFor(day)) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                }
            }

            if (selectionMode && uiState.recipes.isNotEmpty()) {
                item(key = "recipe_multi_select_bar") {
                    Surface(
                        shape = RoundedCornerShape(innerCorner),
                        color = if (isLiquidGlass) {
                            LiquidGlassStyle.surfaceColor(isDark, elevated = true)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        },
                        border = if (isLiquidGlass) {
                            LiquidGlassStyle.borderStroke(isDark, highlighted = true)
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .liquidGlassSheen(isLiquidGlass, isDark, innerCorner)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${selectedRecipes.size} recipe${if (selectedRecipes.size == 1) "" else "s"} selected",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val allSelected = selectedRecipes.size == uiState.recipes.size
                                TextButton(
                                    onClick = {
                                        selectedRecipeIds = if (allSelected) {
                                            emptyList()
                                        } else {
                                            uiState.recipes.map { it.id }
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("recipes_select_all_toggle")
                                ) {
                                    Text(if (allSelected) "Clear" else "Select all")
                                }
                            }
                            Button(
                                onClick = { multiShopTargetRecipes = selectedRecipes },
                                enabled = selectedRecipes.any { it.ingredients.isNotEmpty() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("recipes_combine_shop_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.AddShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (selectedRecipes.isEmpty()) {
                                        "Pick recipes below to combine"
                                    } else {
                                        "Combine ${selectedRecipes.size} Recipe${if (selectedRecipes.size == 1) "" else "s"} to List"
                                    },
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.recipes.isEmpty()) {
                item(key = "recipes_empty_state") {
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
                            .widthIn(max = 720.dp)
                            .liquidGlassSheen(isLiquidGlass, isDark, cardCorner)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.RestaurantMenu,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (totalRecipeCount == 0) {
                                    "No saved recipes yet"
                                } else {
                                    "No recipes scheduled for this day"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (totalRecipeCount == 0) {
                                    "Your saved recipes will appear here for meal planning, scaling, and adding ingredients to shopping lists."
                                } else {
                                    "Assign a recipe to this day or clear the day filter to see all saved recipes."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.recipes,
                    key = { it.id },
                    contentType = { "saved_recipe_card" }
                ) { recipe ->
                    val isSelected = recipe.id in selectedIdSet
                    SavedRecipeCard(
                        recipe = recipe,
                        settings = settings,
                        isDark = isDark,
                        isLiquidGlass = isLiquidGlass,
                        selectionMode = selectionMode,
                        isSelected = isSelected,
                        onToggleSelect = {
                            selectedRecipeIds = if (isSelected) {
                                selectedRecipeIds - recipe.id
                            } else {
                                selectedRecipeIds + recipe.id
                            }
                        },
                        onOpen = { onOpenRecipe(recipe.id) },
                        onShopIngredients = { quickShopTargetRecipe = recipe },
                        onDelete = { onDeleteRecipe(recipe.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
            }
        }
    }

    quickShopTargetRecipe?.let { target ->
        TargetListPickerDialog(
            title = "Add ${target.ingredients.size} ingredients",
            subtitle = "Choose a shopping list or create one named \"${target.title}\".",
            targetLists = uiState.targetLists,
            newListLabel = "Create \"${target.title}\" list",
            onSelectList = { candidate ->
                quickShopTargetRecipe = null
                onQuickShopRecipe(target, candidate.list.id)
            },
            onCreateNewList = {
                quickShopTargetRecipe = null
                onQuickShopRecipe(target, null)
            },
            onDismiss = { quickShopTargetRecipe = null },
            icon = AppIcons.AddShoppingCart
        )
    }

    multiShopTargetRecipes?.let { chosen ->
        val consolidatedCount = remember(chosen) {
            chosen.flatMap { recipe ->
                recipe.ingredients.map { ing ->
                    "${ing.name.trim().lowercase()}|${RecipeHelpers.normalizeCulinaryUnit(ing.unit).lowercase()}"
                }
            }.distinct().size
        }
        val listLabel = if (chosen.size == 1) {
            chosen.first().title
        } else {
            "Meal Plan (${chosen.size} recipes)"
        }
        TargetListPickerDialog(
            title = "Combine ${chosen.size} recipe${if (chosen.size == 1) "" else "s"}",
            subtitle = "Adds $consolidatedCount consolidated ingredient${if (consolidatedCount == 1) "" else "s"} across ${chosen.size} recipe${if (chosen.size == 1) "" else "s"} and merges duplicates automatically.",
            targetLists = uiState.targetLists,
            newListLabel = "Create \"$listLabel\" list",
            onSelectList = { candidate ->
                multiShopTargetRecipes = null
                selectionMode = false
                selectedRecipeIds = emptyList()
                onQuickShopMultipleRecipes(chosen, candidate.list.id)
            },
            onCreateNewList = {
                multiShopTargetRecipes = null
                selectionMode = false
                selectedRecipeIds = emptyList()
                onQuickShopMultipleRecipes(chosen, null)
            },
            onDismiss = { multiShopTargetRecipes = null },
            icon = AppIcons.AddShoppingCart
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedRecipeCard(
    recipe: SavedRecipe,
    settings: AppSettings,
    isDark: Boolean,
    isLiquidGlass: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onShopIngredients: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardCorner = settings.cardCornerStyle.radiusDp.dp
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = if (isLiquidGlass) {
            LiquidGlassStyle.surfaceColor(isDark, elevated = isSelected)
        } else if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        } else if (isDark) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            isLiquidGlass -> LiquidGlassStyle.borderStroke(isDark)
            settings.showCardBorders -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            else -> null
        },
        modifier = modifier
            .clip(RoundedCornerShape(cardCorner))
            .liquidGlassSheen(isLiquidGlass, isDark, cardCorner)
            .clickable(onClick = if (selectionMode) onToggleSelect else onOpen)
            .testTag("recipe_card_${recipe.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = recipe.sourcePlatform.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (recipe.mealPlanDay.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = recipe.mealPlanDay,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect() },
                        modifier = Modifier.testTag("recipe_select_checkbox_${recipe.id}")
                    )
                } else {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("recipe_delete_${recipe.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.DeleteOutline,
                            contentDescription = "Delete recipe",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (recipe.summary.isNotBlank()) {
                    Text(
                        text = recipe.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (recipe.totalTimeMinutes > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${recipe.totalTimeMinutes} min",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "${recipe.desiredServings} servings",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${recipe.ingredients.size} ingredients",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (recipe.steps.isNotEmpty()) {
                    Text(
                        text = "${recipe.completedSteps.size}/${recipe.steps.size} steps",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = !selectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onShopIngredients,
                        enabled = recipe.ingredients.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("recipe_card_shop_${recipe.id}")
                    ) {
                        Icon(
                            imageVector = AppIcons.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Shop Ingredients",
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onOpen,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("recipe_card_open_${recipe.id}")
                    ) {
                        Text("View Steps")
                    }
                }
            }
        }
    }
}
