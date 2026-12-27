package com.example.domain

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class CustomCategory(
    val code: String,
    val label: String,
    val colorIndex: Int = 0
)

@Immutable
data class CategoryInfo(
    val code: String,
    val label: String,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color,
    val dotColor: Color,
    val isCustom: Boolean = false
) {
    fun containerColor(isDark: Boolean): Color = if (isDark) darkBg else lightBg
    fun contentColor(isDark: Boolean): Color = if (isDark) darkFg else lightFg
}

data class CustomCategorySwatch(
    val name: String,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color,
    val dotColor: Color
)

enum class ShoppingCategory(
    val code: String,
    val label: String,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color,
    val dotColor: Color
) {
    PRODUCE(
        code = "PRODUCE",
        label = "Produce",
        lightBg = Color(0xFFD6F3DF),
        lightFg = Color(0xFF0E4424),
        darkBg = Color(0xFF173B25),
        darkFg = Color(0xFFA7F3C0),
        dotColor = Color(0xFF16A34A)
    ),
    DAIRY(
        code = "DAIRY",
        label = "Dairy",
        lightBg = Color(0xFFD4EAFF),
        lightFg = Color(0xFF083A58),
        darkBg = Color(0xFF13334D),
        darkFg = Color(0xFFBAE6FD),
        dotColor = Color(0xFF0284C7)
    ),
    BAKERY(
        code = "BAKERY",
        label = "Bakery",
        lightBg = Color(0xFFFCEBC4),
        lightFg = Color(0xFF662B09),
        darkBg = Color(0xFF452B0F),
        darkFg = Color(0xFFFDE68A),
        dotColor = Color(0xFFD97706)
    ),
    MEAT_SEAFOOD(
        code = "MEAT_SEAFOOD",
        label = "Meat & Fish",
        lightBg = Color(0xFFFFDCE0),
        lightFg = Color(0xFF750E2D),
        darkBg = Color(0xFF4A1925),
        darkFg = Color(0xFFFECDD3),
        dotColor = Color(0xFFE11D48)
    ),
    PANTRY(
        code = "PANTRY",
        label = "Pantry",
        lightBg = Color(0xFFFFE3CE),
        lightFg = Color(0xFF6A240B),
        darkBg = Color(0xFF442414),
        darkFg = Color(0xFFFED7AA),
        dotColor = Color(0xFFEA580C)
    ),
    BEVERAGES(
        code = "BEVERAGES",
        label = "Drinks",
        lightBg = Color(0xFFCFF2F4),
        lightFg = Color(0xFF0D413D),
        darkBg = Color(0xFF12383A),
        darkFg = Color(0xFF99F6E4),
        dotColor = Color(0xFF0D9488)
    ),
    FROZEN(
        code = "FROZEN",
        label = "Frozen",
        lightBg = Color(0xFFDFE2FF),
        lightFg = Color(0xFF262370),
        darkBg = Color(0xFF22234F),
        darkFg = Color(0xFFC7D2FE),
        dotColor = Color(0xFF4F46E5)
    ),
    HOUSEHOLD(
        code = "HOUSEHOLD",
        label = "Household",
        lightBg = Color(0xFFEDDFFF),
        lightFg = Color(0xFF4B1575),
        darkBg = Color(0xFF361D4F),
        darkFg = Color(0xFFE9D5FF),
        dotColor = Color(0xFF9333EA)
    ),
    OTHER(
        code = "OTHER",
        label = "Other",
        lightBg = Color(0xFFE2E7E3),
        lightFg = Color(0xFF252E28),
        darkBg = Color(0xFF2B312D),
        darkFg = Color(0xFFD1D8D3),
        dotColor = Color(0xFF56635B)
    );

    fun containerColor(isDark: Boolean): Color = if (isDark) darkBg else lightBg
    fun contentColor(isDark: Boolean): Color = if (isDark) darkFg else lightFg

    fun toInfo(): CategoryInfo = CategoryInfo(
        code = code,
        label = label,
        lightBg = lightBg,
        lightFg = lightFg,
        darkBg = darkBg,
        darkFg = darkFg,
        dotColor = dotColor,
        isCustom = false
    )

    companion object {
        val customSwatches: List<CustomCategorySwatch> = listOf(
            CustomCategorySwatch(
                name = "Teal",
                lightBg = Color(0xFFCCF2EC),
                lightFg = Color(0xFF0A433D),
                darkBg = Color(0xFF103835),
                darkFg = Color(0xFF99F6E4),
                dotColor = Color(0xFF0D9488)
            ),
            CustomCategorySwatch(
                name = "Cobalt",
                lightBg = Color(0xFFD9E6FF),
                lightFg = Color(0xFF123470),
                darkBg = Color(0xFF172B52),
                darkFg = Color(0xFFBFDBFE),
                dotColor = Color(0xFF2563EB)
            ),
            CustomCategorySwatch(
                name = "Coral",
                lightBg = Color(0xFFFFDFD6),
                lightFg = Color(0xFF6B2212),
                darkBg = Color(0xFF472017),
                darkFg = Color(0xFFFECACA),
                dotColor = Color(0xFFEA580C)
            ),
            CustomCategorySwatch(
                name = "Berry",
                lightBg = Color(0xFFFADDF0),
                lightFg = Color(0xFF69144A),
                darkBg = Color(0xFF441835),
                darkFg = Color(0xFFFBCFE8),
                dotColor = Color(0xFFDB2777)
            ),
            CustomCategorySwatch(
                name = "Olive",
                lightBg = Color(0xFFE4F0C8),
                lightFg = Color(0xFF33440E),
                darkBg = Color(0xFF2A3614),
                darkFg = Color(0xFFD9F99D),
                dotColor = Color(0xFF65A30D)
            ),
            CustomCategorySwatch(
                name = "Gold",
                lightBg = Color(0xFFFEF0BF),
                lightFg = Color(0xFF5D3A07),
                darkBg = Color(0xFF3F2D0D),
                darkFg = Color(0xFFFDE68A),
                dotColor = Color(0xFFCA8A04)
            ),
            CustomCategorySwatch(
                name = "Violet",
                lightBg = Color(0xFFE9DFFF),
                lightFg = Color(0xFF431A75),
                darkBg = Color(0xFF2E1C4D),
                darkFg = Color(0xFFDDD6FE),
                dotColor = Color(0xFF7C3AED)
            ),
            CustomCategorySwatch(
                name = "Slate",
                lightBg = Color(0xFFE0E7EC),
                lightFg = Color(0xFF1F2D38),
                darkBg = Color(0xFF232E36),
                darkFg = Color(0xFFCBD5E1),
                dotColor = Color(0xFF475569)
            )
        )

        fun customInfo(custom: CustomCategory): CategoryInfo {
            val idx = ((custom.colorIndex % customSwatches.size) + customSwatches.size) % customSwatches.size
            val swatch = customSwatches[idx]
            return CategoryInfo(
                code = custom.code,
                label = custom.label,
                lightBg = swatch.lightBg,
                lightFg = swatch.lightFg,
                darkBg = swatch.darkBg,
                darkFg = swatch.darkFg,
                dotColor = swatch.dotColor,
                isCustom = true
            )
        }

        fun allCategories(
            customCategories: List<CustomCategory> = emptyList(),
            categoryOrder: List<String> = emptyList()
        ): List<CategoryInfo> {
            val builtIns = entries.filter { it != OTHER }.map { it.toInfo() }
            val customs = customCategories.map { customInfo(it) }
            val combined = builtIns + customs + OTHER.toInfo()
            if (categoryOrder.isEmpty()) return combined
            return combined.sortedBy { sortOrderIndex(it.code, customCategories, categoryOrder) }
        }

        fun resolve(code: String?, customCategories: List<CustomCategory> = emptyList()): CategoryInfo {
            if (code.isNullOrBlank()) return OTHER.toInfo()
            val trimmed = code.trim()
            entries.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.let {
                return it.toInfo()
            }
            customCategories.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.let {
                return customInfo(it)
            }
            return OTHER.toInfo()
        }

        fun sortOrderIndex(
            code: String?,
            customCategories: List<CustomCategory>,
            categoryOrder: List<String> = emptyList()
        ): Int {
            if (code.isNullOrBlank()) return Int.MAX_VALUE
            val trimmed = code.trim()
            if (categoryOrder.isNotEmpty()) {
                val customOrderIdx = categoryOrder.indexOfFirst { it.equals(trimmed, ignoreCase = true) }
                if (customOrderIdx >= 0) return customOrderIdx
            }
            val defaultOffset = if (categoryOrder.isEmpty()) 0 else 10_000
            val builtIn = entries.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }
            if (builtIn != null) {
                return if (builtIn == OTHER) defaultOffset + 10_000 else defaultOffset + builtIn.ordinal
            }
            val customIdx = customCategories.indexOfFirst { it.code.equals(trimmed, ignoreCase = true) }
            return if (customIdx >= 0) defaultOffset + 1_000 + customIdx else defaultOffset + 10_000
        }

        fun sanitizeCode(code: String?, customCategories: List<CustomCategory>): String {
            if (code.isNullOrBlank()) return OTHER.code
            val trimmed = code.trim()
            entries.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.let { return it.code }
            customCategories.firstOrNull { it.code.equals(trimmed, ignoreCase = true) }?.let { return it.code }
            return OTHER.code
        }

        fun fromCode(code: String?): ShoppingCategory {
            if (code.isNullOrBlank()) return OTHER
            return entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: OTHER
        }

        private val keywordRules: List<Pair<ShoppingCategory, List<String>>> = listOf(
            FROZEN to listOf("frozen", "ice cream", "gelato", "sorbet", "popsicle"),
            PRODUCE to listOf(
                "tomato", "potato", "onion", "garlic", "ginger", "carrot", "spinach",
                "lettuce", "cucumber", "pepper", "chili", "broccoli", "cauliflower",
                "cabbage", "apple", "banana", "orange", "lemon", "lime", "mango",
                "grape", "berry", "berries", "strawberry", "blueberry", "avocado",
                "cilantro", "coriander", "mint", "parsley", "mushroom", "corn",
                "peas", "zucchini", "eggplant", "okra", "melon", "watermelon",
                "pineapple", "peach", "pear", "plum", "fruit", "vegetable", "veggie",
                "salad", "greens", "herb"
            ),
            DAIRY to listOf(
                "milk", "cheese", "butter", "yogurt", "yoghurt", "curd", "paneer",
                "cream", "ghee", "egg", "eggs", "cheddar", "mozzarella", "parmesan",
                "margarine", "buttermilk", "kefir"
            ),
            BAKERY to listOf(
                "bread", "bun", "buns", "roll", "rolls", "bagel", "croissant",
                "muffin", "cake", "pastry", "loaf", "toast", "tortilla", "pita",
                "naan", "donut", "doughnut", "baguette", "cookie", "biscuit"
            ),
            MEAT_SEAFOOD to listOf(
                "chicken", "beef", "pork", "lamb", "mutton", "turkey", "duck",
                "fish", "salmon", "tuna", "shrimp", "prawn", "crab", "lobster",
                "bacon", "sausage", "ham", "steak", "mince", "meat", "seafood", "fillet"
            ),
            BEVERAGES to listOf(
                "water", "juice", "soda", "cola", "7 up", "7up", "sprite", "pepsi",
                "coke", "coffee", "tea", "matcha", "drink", "beverage", "beer",
                "wine", "sparkling", "lemonade", "smoothie", "energy"
            ),
            PANTRY to listOf(
                "rice", "pasta", "noodle", "spaghetti", "flour", "sugar", "salt",
                "oil", "olive oil", "vinegar", "sauce", "ketchup", "mayo", "mustard",
                "honey", "jam", "peanut butter", "cereal", "oats", "oatmeal", "lentil",
                "dal", "bean", "chickpea", "spice", "turmeric", "cumin", "cinnamon",
                "nut", "almond", "cashew", "walnut", "snack", "chips", "chocolate",
                "cocoa", "baking", "yeast", "soy", "broth", "stock", "soup", "canned"
            ),
            HOUSEHOLD to listOf(
                "soap", "shampoo", "conditioner", "toothpaste", "toothbrush",
                "detergent", "bleach", "cleaner", "sponge", "tissue", "paper towel",
                "toilet paper", "napkin", "trash bag", "garbage bag", "foil",
                "wrap", "dish", "laundry", "deodorant", "lotion", "sanitizer"
            )
        )

        fun inferFromName(itemName: String): ShoppingCategory {
            val lower = itemName.lowercase()
            for ((category, keywords) in keywordRules) {
                if (keywords.any { kw -> lower.contains(kw) }) {
                    return category
                }
            }
            return OTHER
        }
    }
}
