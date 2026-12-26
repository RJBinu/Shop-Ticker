package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeJsonCodec
import com.example.domain.SavedRecipe
import com.example.domain.SocialPlatform

@Immutable
@Entity(
    tableName = "saved_recipes",
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["createdAt"])
    ]
)
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val summary: String = "",
    val sourceUrl: String = "",
    val sourcePlatform: String = SocialPlatform.WEB.code,
    val sourceCaption: String = "",
    val servings: Int = 2,
    val desiredServings: Int = 2,
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val mealPlanDay: String = "",
    val ingredientsJson: String,
    val stepsJson: String,
    val completedStepNumbersCsv: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun RecipeEntity.toDomain(): SavedRecipe = SavedRecipe(
    id = id,
    title = title,
    summary = summary,
    sourceUrl = sourceUrl,
    sourcePlatform = SocialPlatform.fromCode(sourcePlatform),
    sourceCaption = sourceCaption,
    baseServings = servings.coerceAtLeast(1),
    desiredServings = desiredServings.coerceAtLeast(1),
    prepTimeMinutes = prepTimeMinutes.coerceAtLeast(0),
    cookTimeMinutes = cookTimeMinutes.coerceAtLeast(0),
    mealPlanDay = mealPlanDay.trim(),
    ingredients = RecipeJsonCodec.decodeIngredients(ingredientsJson),
    steps = RecipeJsonCodec.decodeSteps(stepsJson),
    completedSteps = RecipeHelpers.parseCompletedStepsCsv(completedStepNumbersCsv),
    createdAt = createdAt,
    updatedAt = updatedAt
)
