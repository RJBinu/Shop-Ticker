package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.domain.MealPlanDays
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeStep
import com.example.domain.SavedRecipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class RecipesScreenUiState(
    val recipes: List<SavedRecipe> = emptyList(),
    val dayFilter: String? = null,
    val targetLists: List<ShoppingListWithItems> = emptyList()
)

class RecipesViewModel(
    private val repository: ShoppingRepository
) : ViewModel() {

    private val _dayFilter = MutableStateFlow<String?>(null)

    val targetLists: StateFlow<List<ShoppingListWithItems>> = repository.allLists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allRecipes: StateFlow<List<SavedRecipe>> = repository.allRecipes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val uiState: StateFlow<RecipesScreenUiState> = combine(
        repository.allRecipes,
        _dayFilter,
        repository.allLists
    ) { recipes, filter, lists ->
        val filtered = when {
            filter == null -> recipes
            filter.isEmpty() -> recipes.filter { it.mealPlanDay.isBlank() }
            else -> recipes.filter { it.mealPlanDay.equals(filter, ignoreCase = true) }
        }
        RecipesScreenUiState(
            recipes = filtered,
            dayFilter = filter,
            targetLists = lists
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RecipesScreenUiState()
    )

    fun observeRecipe(recipeId: Long) = repository.observeRecipe(recipeId)

    fun setDayFilter(day: String?) {
        _dayFilter.value = day
    }

    fun adjustDesiredServings(recipe: SavedRecipe, delta: Int) {
        val next = (recipe.desiredServings + delta).coerceIn(1, 50)
        if (next == recipe.desiredServings) return
        viewModelScope.launch {
            repository.updateRecipeDesiredServings(recipe.id, next)
        }
    }

    fun setMealPlanDay(recipeId: Long, day: String) {
        val normalized = if (day in MealPlanDays.choices) day else day.trim().take(32)
        viewModelScope.launch {
            repository.updateRecipeMealPlanDay(recipeId, normalized)
        }
    }

    fun toggleStepCompleted(recipeId: Long, stepNumber: Int) {
        viewModelScope.launch {
            repository.toggleRecipeStepCompleted(recipeId, stepNumber)
        }
    }

    fun resetRecipeProgress(recipeId: Long) {
        viewModelScope.launch {
            repository.resetRecipeProgress(recipeId)
        }
    }

    fun setStepCompleted(recipe: SavedRecipe, stepNumber: Int, completed: Boolean) {
        val currentlyCompleted = stepNumber in recipe.completedSteps
        if (currentlyCompleted == completed) return
        viewModelScope.launch {
            repository.toggleRecipeStepCompleted(recipe.id, stepNumber)
        }
    }

    fun updateRecipeMetadata(
        recipe: SavedRecipe,
        title: String,
        summary: String,
        prepTimeMinutes: Int,
        cookTimeMinutes: Int
    ) {
        viewModelScope.launch {
            repository.updateRecipeDetails(
                recipeId = recipe.id,
                title = title,
                summary = summary,
                prepTimeMinutes = prepTimeMinutes,
                cookTimeMinutes = cookTimeMinutes,
                ingredients = recipe.ingredients,
                steps = recipe.steps
            )
        }
    }

    fun upsertIngredient(
        recipe: SavedRecipe,
        ingredient: RecipeIngredient,
        isNew: Boolean
    ) {
        val cleanName = ingredient.name.trim()
        if (cleanName.isEmpty()) return
        val nextList = if (isNew) {
            val newId = "ing_${System.currentTimeMillis()}_${recipe.ingredients.size + 1}"
            recipe.ingredients + ingredient.copy(
                id = newId,
                name = cleanName,
                unit = RecipeHelpers.normalizeCulinaryUnit(ingredient.unit)
            )
        } else {
            recipe.ingredients.map { existing ->
                if (existing.id == ingredient.id) {
                    ingredient.copy(
                        name = cleanName,
                        unit = RecipeHelpers.normalizeCulinaryUnit(ingredient.unit)
                    )
                } else {
                    existing
                }
            }
        }
        viewModelScope.launch {
            repository.updateRecipeDetails(
                recipeId = recipe.id,
                title = recipe.title,
                summary = recipe.summary,
                prepTimeMinutes = recipe.prepTimeMinutes,
                cookTimeMinutes = recipe.cookTimeMinutes,
                ingredients = nextList,
                steps = recipe.steps
            )
        }
    }

    fun deleteIngredient(recipe: SavedRecipe, ingredientId: String) {
        val nextList = recipe.ingredients.filterNot { it.id == ingredientId }
        viewModelScope.launch {
            repository.updateRecipeDetails(
                recipeId = recipe.id,
                title = recipe.title,
                summary = recipe.summary,
                prepTimeMinutes = recipe.prepTimeMinutes,
                cookTimeMinutes = recipe.cookTimeMinutes,
                ingredients = nextList,
                steps = recipe.steps
            )
        }
    }

    fun upsertStep(
        recipe: SavedRecipe,
        step: RecipeStep,
        isNew: Boolean
    ) {
        val cleanInstruction = step.instruction.trim()
        val cleanTitle = step.title.trim()
        if (cleanInstruction.isEmpty() && cleanTitle.isEmpty()) return
        val nextSteps = if (isNew) {
            recipe.steps + step.copy(
                stepNumber = recipe.steps.size + 1,
                title = cleanTitle.ifEmpty { "Step ${recipe.steps.size + 1}" },
                instruction = cleanInstruction
            )
        } else {
            recipe.steps.map { existing ->
                if (existing.stepNumber == step.stepNumber) {
                    step.copy(
                        title = cleanTitle.ifEmpty { "Step ${step.stepNumber}" },
                        instruction = cleanInstruction
                    )
                } else {
                    existing
                }
            }
        }
        viewModelScope.launch {
            repository.updateRecipeDetails(
                recipeId = recipe.id,
                title = recipe.title,
                summary = recipe.summary,
                prepTimeMinutes = recipe.prepTimeMinutes,
                cookTimeMinutes = recipe.cookTimeMinutes,
                ingredients = recipe.ingredients,
                steps = nextSteps
            )
        }
    }

    fun deleteStep(recipe: SavedRecipe, stepNumber: Int) {
        val nextSteps = recipe.steps.filterNot { it.stepNumber == stepNumber }
        viewModelScope.launch {
            repository.updateRecipeDetails(
                recipeId = recipe.id,
                title = recipe.title,
                summary = recipe.summary,
                prepTimeMinutes = recipe.prepTimeMinutes,
                cookTimeMinutes = recipe.cookTimeMinutes,
                ingredients = recipe.ingredients,
                steps = nextSteps
            )
        }
    }

    fun deleteRecipe(recipeId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRecipe(recipeId)
            onDeleted()
        }
    }

    fun addIngredientsToShoppingList(
        recipe: SavedRecipe,
        ingredientsToAdd: List<RecipeIngredient>,
        targetListId: Long?,
        onCompleted: (listId: Long, summaryMessage: String) -> Unit
    ) {
        if (ingredientsToAdd.isEmpty()) return
        viewModelScope.launch {
            val resultListId = repository.addRecipeIngredientsToList(
                recipeTitle = recipe.title,
                ingredients = ingredientsToAdd,
                baseServings = recipe.baseServings,
                desiredServings = recipe.desiredServings,
                targetListId = targetListId,
                customNewListTitle = recipe.title
            )
            val count = ingredientsToAdd.size
            val msg = if (targetListId == null) {
                "Created \"${recipe.title}\" list with $count item${if (count == 1) "" else "s"}"
            } else {
                "Added $count recipe ingredient${if (count == 1) "" else "s"} to shopping list"
            }
            onCompleted(resultListId, msg)
        }
    }

    fun addMultipleRecipesToShoppingList(
        recipes: List<SavedRecipe>,
        targetListId: Long?,
        onCompleted: (listId: Long, summaryMessage: String) -> Unit
    ) {
        val nonEmpty = recipes.filter { it.ingredients.isNotEmpty() }
        if (nonEmpty.isEmpty()) return
        viewModelScope.launch {
            val listTitle = if (nonEmpty.size == 1) nonEmpty.first().title else "Meal Plan (${nonEmpty.size} recipes)"
            val resultListId = repository.addMultiRecipeIngredientsToList(
                recipes = nonEmpty,
                targetListId = targetListId,
                customNewListTitle = listTitle
            )
            val msg = if (targetListId == null) {
                "Created \"$listTitle\" consolidated shopping list"
            } else {
                "Combined ${nonEmpty.size} recipe${if (nonEmpty.size == 1) "" else "s"} into shopping list"
            }
            onCompleted(resultListId, msg)
        }
    }

    class Factory(
        private val repository: ShoppingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RecipesViewModel(repository = repository) as T
        }
    }
}
