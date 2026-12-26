package com.example.domain

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

enum class SocialPlatform(val code: String, val displayName: String) {
    TIKTOK("TIKTOK", "TikTok"),
    INSTAGRAM("INSTAGRAM", "Instagram"),
    YOUTUBE("YOUTUBE", "YouTube"),
    FACEBOOK("FACEBOOK", "Facebook"),
    PINTEREST("PINTEREST", "Pinterest"),
    VIDEO_CLIP("VIDEO_CLIP", "Uploaded Video"),
    WEB("WEB", "Web Link");

    companion object {
        fun fromCode(code: String?): SocialPlatform {
            if (code.isNullOrBlank()) return WEB
            return entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: WEB
        }
    }
}

@Immutable
data class RecipeIngredient(
    val id: String,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "pcs",
    val category: String = ShoppingCategory.OTHER.code,
    val prepNote: String = ""
)

@Immutable
data class RecipeStep(
    val stepNumber: Int,
    val title: String,
    val instruction: String,
    val durationMinutes: Int? = null
)

@Immutable
data class ExtractedRecipeDraft(
    val title: String,
    val summary: String,
    val sourceUrl: String,
    val sourcePlatform: SocialPlatform,
    val sourceCaption: String,
    val servings: Int,
    val prepTimeMinutes: Int,
    val cookTimeMinutes: Int,
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val mealPlanDay: String = ""
)

@Immutable
data class SavedRecipe(
    val id: Long,
    val title: String,
    val summary: String,
    val sourceUrl: String,
    val sourcePlatform: SocialPlatform,
    val sourceCaption: String,
    val baseServings: Int,
    val desiredServings: Int,
    val prepTimeMinutes: Int,
    val cookTimeMinutes: Int,
    val mealPlanDay: String,
    val ingredients: List<RecipeIngredient>,
    val steps: List<RecipeStep>,
    val completedSteps: Set<Int>,
    val createdAt: Long,
    val updatedAt: Long
) {
    val totalTimeMinutes: Int
        get() = (prepTimeMinutes + cookTimeMinutes).coerceAtLeast(0)
}

object MealPlanDays {
    val choices: List<String> = listOf(
        "",
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday",
        "Sunday"
    )

    fun labelFor(day: String): String = day.trim().ifEmpty { "Unscheduled" }
}

object RecipeHelpers {
    private val URL_REGEX = Regex("""https?://[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)
    private val SOCIAL_HOSTS = listOf(
        "tiktok.com",
        "vm.tiktok.com",
        "vt.tiktok.com",
        "instagram.com",
        "instagr.am",
        "youtube.com",
        "youtu.be",
        "facebook.com",
        "fb.watch",
        "pinterest.com",
        "pin.it",
        "threads.net"
    )

    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return URL_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ')', ']')
    }

    fun isSocialVideoShare(text: String?): Boolean {
        val url = extractFirstUrl(text)?.lowercase(Locale.ROOT) ?: return false
        return SOCIAL_HOSTS.any { host -> url.contains(host) }
    }

    fun detectSocialPlatform(url: String?, hasVideoFile: Boolean): SocialPlatform {
        if (hasVideoFile && url.isNullOrBlank()) return SocialPlatform.VIDEO_CLIP
        val lower = url.orEmpty().lowercase(Locale.ROOT)
        return when {
            lower.contains("tiktok.com") -> SocialPlatform.TIKTOK
            lower.contains("instagram.com") || lower.contains("instagr.am") -> SocialPlatform.INSTAGRAM
            lower.contains("youtube.com") || lower.contains("youtu.be") -> SocialPlatform.YOUTUBE
            lower.contains("facebook.com") || lower.contains("fb.watch") -> SocialPlatform.FACEBOOK
            lower.contains("pinterest.com") || lower.contains("pin.it") -> SocialPlatform.PINTEREST
            hasVideoFile -> SocialPlatform.VIDEO_CLIP
            else -> SocialPlatform.WEB
        }
    }

    fun scaleIngredientQuantity(
        baseQuantity: Double,
        baseServings: Int,
        targetServings: Int
    ): Double {
        if (baseQuantity <= 0.0) return 1.0
        val safeBase = baseServings.coerceAtLeast(1)
        val safeTarget = targetServings.coerceAtLeast(1)
        val raw = baseQuantity * (safeTarget.toDouble() / safeBase.toDouble())
        return when {
            raw < 0.25 -> ((raw * 100.0).roundToInt() / 100.0).coerceAtLeast(0.1)
            raw < 10.0 -> (raw * 4.0).roundToInt() / 4.0
            raw < 100.0 -> (raw * 2.0).roundToInt() / 2.0
            else -> raw.roundToInt().toDouble()
        }
    }

    fun normalizeCulinaryUnit(rawUnit: String?): String {
        val trimmed = rawUnit?.trim().orEmpty()
        if (trimmed.isEmpty()) return "pcs"
        return when (trimmed.lowercase(Locale.ROOT)) {
            "piece", "pieces", "pc", "pcs", "count", "whole", "unit", "units" -> "pcs"
            "gram", "grams", "g", "gr" -> "g"
            "kilogram", "kilograms", "kg", "kgs" -> "kg"
            "liter", "liters", "litre", "litres", "l" -> "L"
            "milliliter", "milliliters", "millilitre", "millilitres", "ml" -> "ml"
            "tablespoon", "tablespoons", "tbsp", "tbs" -> "tbsp"
            "teaspoon", "teaspoons", "tsp" -> "tsp"
            "cup", "cups", "c" -> "cup"
            "clove", "cloves" -> "cloves"
            "slice", "slices" -> "slices"
            "can", "cans" -> "can"
            "bunch", "bunches" -> "bunch"
            "package", "packages", "packet", "packets", "pack", "packs" -> "pack"
            "bottle", "bottles" -> "bottle"
            "bag", "bags" -> "bag"
            "box", "boxes" -> "box"
            "oz", "ounce", "ounces" -> "oz"
            "lb", "lbs", "pound", "pounds" -> "lb"
            else -> trimmed.take(40)
        }
    }

    fun parseCompletedStepsCsv(csv: String?): Set<Int> {
        if (csv.isNullOrBlank()) return emptySet()
        return csv.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .toSet()
    }

    fun formatCompletedStepsCsv(steps: Set<Int>): String {
        return steps.filter { it > 0 }.sorted().joinToString(",")
    }
}

object RecipeJsonCodec {
    fun encodeIngredients(ingredients: List<RecipeIngredient>): String {
        val arr = JSONArray()
        ingredients.forEachIndexed { idx, ing ->
            val obj = JSONObject()
            obj.put("id", ing.id.ifBlank { "ing_${idx + 1}" })
            obj.put("name", ing.name.trim().ifEmpty { "Ingredient" }.take(200))
            obj.put("quantity", ing.quantity.coerceIn(0.05, 100_000.0))
            obj.put("unit", ing.unit.trim().ifEmpty { "pcs" }.take(40))
            obj.put("category", ShoppingCategory.fromCode(ing.category).code)
            if (ing.prepNote.isNotBlank()) {
                obj.put("prepNote", ing.prepNote.trim().take(200))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeIngredients(rawJson: String): List<RecipeIngredient> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val qty = obj.optDouble("quantity", 1.0).let { if (it.isNaN() || it <= 0.0) 1.0 else it }
                    val unit = RecipeHelpers.normalizeCulinaryUnit(obj.optString("unit", "pcs"))
                    val rawCat = obj.optString("category", "")
                    val cat = if (rawCat.isNotBlank()) {
                        rawCat.trim()
                    } else {
                        ShoppingCategory.inferFromName(name).code
                    }
                    add(
                        RecipeIngredient(
                            id = obj.optString("id", "ing_${i + 1}").ifBlank { "ing_${i + 1}" },
                            name = name,
                            quantity = qty,
                            unit = unit,
                            category = cat,
                            prepNote = obj.optString("prepNote", "").trim()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSteps(steps: List<RecipeStep>): String {
        val arr = JSONArray()
        steps.forEachIndexed { idx, step ->
            val obj = JSONObject()
            val number = if (step.stepNumber > 0) step.stepNumber else idx + 1
            obj.put("stepNumber", number)
            obj.put("title", step.title.trim().ifEmpty { "Step $number" }.take(120))
            obj.put("instruction", step.instruction.trim().take(1200))
            if (step.durationMinutes != null && step.durationMinutes > 0) {
                obj.put("durationMinutes", step.durationMinutes)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeSteps(rawJson: String): List<RecipeStep> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val instruction = obj.optString("instruction", "").trim()
                    if (instruction.isEmpty()) continue
                    val number = obj.optInt("stepNumber", i + 1).coerceAtLeast(1)
                    val title = obj.optString("title", "Step $number").trim().ifEmpty { "Step $number" }
                    val duration = if (obj.has("durationMinutes") && !obj.isNull("durationMinutes")) {
                        obj.optInt("durationMinutes", 0).takeIf { it > 0 }
                    } else {
                        null
                    }
                    add(
                        RecipeStep(
                            stepNumber = number,
                            title = title,
                            instruction = instruction,
                            durationMinutes = duration
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
