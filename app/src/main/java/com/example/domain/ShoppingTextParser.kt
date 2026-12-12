package com.example.domain

data class ParsedShoppingItem(
    val name: String,
    val quantity: Double,
    val unit: String
)

data class ParserOptions(
    val defaultUnit: String = "pcs",
    val defaultQuantity: Double = 1.0,
    val trailingNumberAsQuantity: Boolean = true,
    val stripBulletsAndNumbers: Boolean = true
)

object ShoppingTextParser {

    private val unitAliases: Map<String, String> = mapOf(
        "kg" to "kg",
        "kgs" to "kg",
        "kilo" to "kg",
        "kilos" to "kg",
        "kilogram" to "kg",
        "kilograms" to "kg",
        "g" to "g",
        "gm" to "g",
        "gms" to "g",
        "gram" to "g",
        "grams" to "g",
        "l" to "L",
        "lt" to "L",
        "ltr" to "L",
        "ltrs" to "L",
        "liter" to "L",
        "liters" to "L",
        "litre" to "L",
        "litres" to "L",
        "ml" to "ml",
        "mls" to "ml",
        "milliliter" to "ml",
        "milliliters" to "ml",
        "millilitre" to "ml",
        "millilitres" to "ml",
        "pc" to "pcs",
        "pcs" to "pcs",
        "piece" to "pcs",
        "pieces" to "pcs",
        "no" to "pcs",
        "nos" to "pcs",
        "ea" to "pcs",
        "each" to "pcs",
        "count" to "pcs",
        "qty" to "pcs",
        "pack" to "pack",
        "packs" to "pack",
        "pkt" to "pack",
        "pkts" to "pack",
        "packet" to "pack",
        "packets" to "pack",
        "box" to "box",
        "boxes" to "box",
        "bottle" to "bottle",
        "bottles" to "bottle",
        "btl" to "bottle",
        "btls" to "bottle",
        "bag" to "bag",
        "bags" to "bag",
        "dozen" to "dozen",
        "doz" to "dozen",
        "dz" to "dozen",
        "lb" to "lb",
        "lbs" to "lb",
        "pound" to "lb",
        "pounds" to "lb",
        "oz" to "oz",
        "ounce" to "oz",
        "ounces" to "oz"
    )

    private val unitPattern = unitAliases.keys
        .sortedByDescending { it.length }
        .joinToString("|") { Regex.escape(it) }

    // Leading bullets, checkboxes, or numbered list prefixes like "1.", "2)", "- ", "• ", "[ ] "
    private val bulletPrefixRegex = Regex(
        """^\s*(?:\[\s*[xX✓✔]?\s*\]\s*|[-*•◦▪▸▹✓✔]+\s*|\d+[.)]\s+)"""
    )

    // Leading quantity + explicit unit: e.g. "2 kg Tomatoes", "1/2 kg Ginger", "2 packs Butter"
    private val leadingQtyWithUnitRegex = Regex(
        """^(\d+(?:[.,]\d+)?|\d+/\d+)\s*(?:[x×]\s*)?($unitPattern)(?:\b|[x×])?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Leading bare number without unit: e.g. "4 Apples", "2 Bread"
    private val leadingBareNumberRegex = Regex(
        """^(\d+(?:[.,]\d+)?|\d+/\d+)\s+(.+)$"""
    )

    // Leading compact count like "3x Eggs" or "x3 Eggs"
    private val leadingMultiplierRegex = Regex(
        """^(?:(\d+(?:[.,]\d+)?)\s*[x×]|[x×]\s*(\d+(?:[.,]\d+)?))\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing quantity + unit: e.g. "Tomatoes - 2 kg", "Milk 1.5L", "Sugar (500g)", "Eggs x6"
    private val trailingQtyUnitRegex = Regex(
        """^(.+?)\s*(?:[-–—:,]|\s)\s*\(?(\d+(?:[.,]\d+)?|\d+/\d+)\s*($unitPattern)\)?\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing multiplier or bare count (including any last number after space):
    // e.g. "Eggs x6", "Bread - 2", "Apples (4)", "Tomatoes 2", "7 Up 3"
    private val trailingCountWithSpaceNumberRegex = Regex(
        """^(.+?)\s*(?:[x×]\s*(\d+(?:[.,]\d+)?|\d+/\d+)|[-–—:]\s*(\d+(?:[.,]\d+)?|\d+/\d+)|\(\s*(\d+(?:[.,]\d+)?|\d+/\d+)\s*\)|\s+(\d+(?:[.,]\d+)?|\d+/\d+))\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing multiplier or punctuated count without bare trailing number after space
    private val trailingCountStrictRegex = Regex(
        """^(.+?)\s*(?:[x×]\s*(\d+(?:[.,]\d+)?|\d+/\d+)|[-–—:]\s*(\d+(?:[.,]\d+)?|\d+/\d+)|\(\s*(\d+(?:[.,]\d+)?|\d+/\d+)\s*\))\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Leading number glued directly to unit without space: e.g. "500g Sugar", "1.5L Milk"
    private val leadingAttachedUnitRegex = Regex(
        """^(\d+(?:[.,]\d+)?|\d+/\d+)($unitPattern)\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing number glued directly to unit: e.g. "Milk 1.5L", "Sugar 500g"
    private val trailingAttachedUnitRegex = Regex(
        """^(.+?)\s+(?:\(?)(\d+(?:[.,]\d+)?|\d+/\d+)($unitPattern)(?:\)?)\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun parseVerticalList(
        rawText: String,
        options: ParserOptions = ParserOptions()
    ): List<ParsedShoppingItem> {
        if (rawText.isBlank()) return emptyList()
        return rawText
            .lineSequence()
            .mapNotNull { line -> parseSingleLine(line, options) }
            .toList()
    }

    fun parseSingleLine(
        rawLine: String,
        options: ParserOptions = ParserOptions()
    ): ParsedShoppingItem? {
        var line = rawLine.trim()
        if (line.isEmpty()) return null

        if (options.stripBulletsAndNumbers) {
            while (true) {
                val cleaned = bulletPrefixRegex.replaceFirst(line, "").trim()
                if (cleaned == line) break
                line = cleaned
            }
            if (line.isEmpty()) return null
        }

        val fallbackUnit = options.defaultUnit.trim().ifEmpty { "pcs" }
        val fallbackQty = options.defaultQuantity.takeIf { it > 0.0 } ?: 1.0

        // 1. Leading attached unit: "500g Sugar", "1.5L Milk"
        leadingAttachedUnitRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val unit = normalizeUnit(m.groupValues[2])
            val name = cleanItemName(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit)
            }
        }

        // 2. Leading multiplier: "3x Eggs", "x4 Bananas"
        leadingMultiplierRegex.matchEntire(line)?.let { m ->
            val rawNum = m.groupValues[1].ifEmpty { m.groupValues[2] }
            val qty = parseNumber(rawNum)
            val name = cleanItemName(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit)
            }
        }

        // 3. Leading quantity + space + explicit unit: "2 kg Tomatoes", "1/2 kg Ginger"
        leadingQtyWithUnitRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val rawUnit = m.groupValues[2]
            val rest = m.groupValues[3].trim()
            if (qty != null && qty > 0 && rest.isNotEmpty()) {
                val name = cleanItemName(rest.removePrefix("of ").removePrefix("OF "))
                if (name.isNotEmpty()) {
                    return ParsedShoppingItem(
                        name = name,
                        quantity = qty,
                        unit = normalizeUnit(rawUnit)
                    )
                }
            }
        }

        // 4. Trailing attached unit: "Milk 1.5L", "Sugar 500g"
        trailingAttachedUnitRegex.matchEntire(line)?.let { m ->
            val name = cleanItemName(m.groupValues[1])
            val qty = parseNumber(m.groupValues[2])
            val unit = normalizeUnit(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit)
            }
        }

        // 5. Trailing separated quantity + unit: "Tomatoes - 2 kg", "Olive oil: 1 liter"
        trailingQtyUnitRegex.matchEntire(line)?.let { m ->
            val name = cleanItemName(m.groupValues[1])
            val qty = parseNumber(m.groupValues[2])
            val unit = normalizeUnit(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit)
            }
        }

        // 6. Trailing count or last number after space: "Eggs x6", "Bread - 2", "Apples (4)", "Tomatoes 2"
        val trailingRegex = if (options.trailingNumberAsQuantity) {
            trailingCountWithSpaceNumberRegex
        } else {
            trailingCountStrictRegex
        }
        trailingRegex.matchEntire(line)?.let { m ->
            val name = cleanItemName(m.groupValues[1])
            val rawNum = m.groupValues[2]
                .ifEmpty { m.groupValues[3] }
                .ifEmpty { m.groupValues[4] }
                .ifEmpty { if (m.groupValues.size > 5) m.groupValues[5] else "" }
            val qty = parseNumber(rawNum)
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit)
            }
        }

        // 7. Leading bare number without unit: "4 Apples", "2 Bread"
        leadingBareNumberRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val name = cleanItemName(m.groupValues[2])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit)
            }
        }

        // 8. Plain text item with no explicit quantity -> configurable default quantity & unit
        val plainName = cleanItemName(line)
        if (plainName.isEmpty()) return null
        return ParsedShoppingItem(name = plainName, quantity = fallbackQty, unit = fallbackUnit)
    }

    fun normalizeUnit(rawUnit: String): String {
        val key = rawUnit.trim().lowercase()
        return unitAliases[key] ?: rawUnit.trim().ifEmpty { "pcs" }
    }

    private fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.contains('/')) {
            val parts = cleaned.split('/')
            if (parts.size == 2) {
                val num = parts[0].toDoubleOrNull()
                val den = parts[1].toDoubleOrNull()
                if (num != null && den != null && den != 0.0) {
                    return num / den
                }
            }
            return null
        }
        return cleaned.toDoubleOrNull()
    }

    private fun cleanItemName(raw: String): String {
        return raw
            .trim()
            .trimStart('-', '–', '—', ':', ',', '.')
            .trimEnd('-', '–', '—', ':', ',')
            .trim()
    }
}
