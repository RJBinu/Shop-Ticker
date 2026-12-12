package com.example.domain

import androidx.compose.ui.graphics.Color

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
        lightBg = Color(0xFFDCF5E3),
        lightFg = Color(0xFF14532D),
        darkBg = Color(0xFF173B25),
        darkFg = Color(0xFFA7F3C0),
        dotColor = Color(0xFF22C55E)
    ),
    DAIRY(
        code = "DAIRY",
        label = "Dairy",
        lightBg = Color(0xFFDCEEFF),
        lightFg = Color(0xFF0C4A6E),
        darkBg = Color(0xFF13334D),
        darkFg = Color(0xFFBAE6FD),
        dotColor = Color(0xFF38BDF8)
    ),
    BAKERY(
        code = "BAKERY",
        label = "Bakery",
        lightBg = Color(0xFFFEF0D1),
        lightFg = Color(0xFF78350F),
        darkBg = Color(0xFF452B0F),
        darkFg = Color(0xFFFDE68A),
        dotColor = Color(0xFFF59E0B)
    ),
    MEAT_SEAFOOD(
        code = "MEAT_SEAFOOD",
        label = "Meat & Fish",
        lightBg = Color(0xFFFFE2E5),
        lightFg = Color(0xFF881337),
        darkBg = Color(0xFF4A1925),
        darkFg = Color(0xFFFECDD3),
        dotColor = Color(0xFFF43F5E)
    ),
    PANTRY(
        code = "PANTRY",
        label = "Pantry",
        lightBg = Color(0xFFFFE8D6),
        lightFg = Color(0xFF7C2D12),
        darkBg = Color(0xFF442414),
        darkFg = Color(0xFFFED7AA),
        dotColor = Color(0xFFF97316)
    ),
    BEVERAGES(
        code = "BEVERAGES",
        label = "Drinks",
        lightBg = Color(0xFFD5F5F6),
        lightFg = Color(0xFF134E4A),
        darkBg = Color(0xFF12383A),
        darkFg = Color(0xFF99F6E4),
        dotColor = Color(0xFF14B8A6)
    ),
    FROZEN(
        code = "FROZEN",
        label = "Frozen",
        lightBg = Color(0xFFE5E7FF),
        lightFg = Color(0xFF312E81),
        darkBg = Color(0xFF22234F),
        darkFg = Color(0xFFC7D2FE),
        dotColor = Color(0xFF6366F1)
    ),
    HOUSEHOLD(
        code = "HOUSEHOLD",
        label = "Household",
        lightBg = Color(0xFFF1E4FF),
        lightFg = Color(0xFF581C87),
        darkBg = Color(0xFF361D4F),
        darkFg = Color(0xFFE9D5FF),
        dotColor = Color(0xFFA855F7)
    ),
    OTHER(
        code = "OTHER",
        label = "Other",
        lightBg = Color(0xFFE8ECE9),
        lightFg = Color(0xFF37413B),
        darkBg = Color(0xFF2B312D),
        darkFg = Color(0xFFD1D8D3),
        dotColor = Color(0xFF78857D)
    );

    fun containerColor(isDark: Boolean): Color = if (isDark) darkBg else lightBg
    fun contentColor(isDark: Boolean): Color = if (isDark) darkFg else lightFg

    companion object {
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
