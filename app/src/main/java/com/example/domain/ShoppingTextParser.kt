package com.example.domain

import androidx.compose.runtime.Immutable

@Immutable
data class ParsedShoppingItem(
    val name: String,
    val quantity: Double,
    val unit: String,
    val unitPrice: Double? = null
)

@Immutable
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

    // Explicit trailing price only when clearly marked with currency symbol, '@', or '='
    // e.g. "2 kg Apples $4.50", "Milk @ 3.25", "Bread = €2.80", "Milk KWD 1.250", "Rice 2.500 KD"
    private val trailingExplicitPriceRegex = Regex(
        """\s*(?:[@=]\s*(?:[$€£₹¥]|\bCHF\b|\bKWD\b|\bKD\b|A\$|C\$)?\s*(\d+(?:[.,]\d{1,3})?)|(?:[$€£₹¥]|\bCHF\b|\bKWD\b|\bKD\b|A\$|C\$)\s*(\d+(?:[.,]\d{1,3})?)|(\d+(?:[.,]\d{1,3})?)\s*\b(?:KWD|KD)\b)(?:\s*(?:each|ea|/ea))?\s*$""",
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

    // Leading number glued directly to unit without space: e.g. "500g Sugar", "1.5L Milk", "2kg rice"
    private val leadingAttachedUnitRegex = Regex(
        """^(\d+(?:[.,]\d+)?|\d+/\d+)($unitPattern)\.?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Leading quantity + explicit unit: e.g. "2 kg Tomatoes", "1/2 kg Ginger", "2 packs bread"
    private val leadingQtyWithUnitRegex = Regex(
        """^(\d+(?:[.,]\d+)?|\d+/\d+)\s*(?:[x×]\s*)?($unitPattern)\.?(?:\b|[x×])?\s+(.+)$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing number glued directly to unit: e.g. "Milk 1.5L", "Sugar 500g"
    private val trailingAttachedUnitRegex = Regex(
        """^(.+?)\s+(?:\(?)(\d+(?:[.,]\d+)?|\d+/\d+)($unitPattern)\.?(?:\)?)\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Trailing quantity + unit: e.g. "Tomatoes - 2 kg", "Milk 1.5L", "Sugar (500g)", "Eggs x6"
    private val trailingQtyUnitRegex = Regex(
        """^(.+?)\s*(?:[-–—:,]|\s)\s*\(?(\d+(?:[.,]\d+)?|\d+/\d+)\s*($unitPattern)\.?(?:\)?)\s*$""",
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

    // Item separator regex: newlines, semicolons, commas (preserving decimal commas like 1,5),
    // and inline bullet symbols. When stripBulletsAndNumbers is enabled, also splits before inline
    // numbered list markers like "1. Rice 2. Milk".
    private val separatorBaseRegex = Regex(
        """\r?\n|;|,(?!\d)|(?<!\d),|\s+(?=[•◦▪▸▹✓✔])"""
    )

    private val separatorWithNumbersRegex = Regex(
        """\r?\n|;|,(?!\d)|(?<!\d),|\s+(?=[•◦▪▸▹✓✔])|(?<=\S)\s+(?=\d+[.)]\s+\S)"""
    )

    private val leadingOfRegex = Regex("""^of\s+""", RegexOption.IGNORE_CASE)
    private val leadingAndAfterCommaRegex = Regex("""^and\s+(.+)$""", RegexOption.IGNORE_CASE)

    private data class RawSegment(
        val text: String,
        val range: IntRange,
        val precededByComma: Boolean
    )

    private data class ParsedSegment(
        val item: ParsedShoppingItem,
        val range: IntRange
    )

    fun parseList(
        rawText: String,
        options: ParserOptions = ParserOptions()
    ): List<ParsedShoppingItem> {
        if (rawText.isBlank()) return emptyList()
        return extractParsedSegments(rawText, options).map { it.item }
    }

    fun parseVerticalList(
        rawText: String,
        options: ParserOptions = ParserOptions()
    ): List<ParsedShoppingItem> = parseList(rawText, options)

    fun replaceParsedItemAt(
        rawText: String,
        itemIndex: Int,
        replacement: String,
        options: ParserOptions = ParserOptions()
    ): String {
        val segments = extractParsedSegments(rawText, options)
        val target = segments.getOrNull(itemIndex) ?: return rawText
        return rawText.replaceRange(target.range, replacement)
    }

    private fun extractParsedSegments(
        rawText: String,
        options: ParserOptions
    ): List<ParsedSegment> {
        return splitIntoRawSegments(rawText, options).mapNotNull { segment ->
            val effectiveText = if (segment.precededByComma) {
                leadingAndAfterCommaRegex.matchEntire(segment.text)?.groupValues?.get(1) ?: segment.text
            } else {
                segment.text
            }
            parseSingleLine(effectiveText, options)?.let { parsed ->
                ParsedSegment(item = parsed, range = segment.range)
            }
        }
    }

    private fun splitIntoRawSegments(
        rawText: String,
        options: ParserOptions
    ): List<RawSegment> {
        if (rawText.isBlank()) return emptyList()
        val separatorRegex = if (options.stripBulletsAndNumbers) {
            separatorWithNumbersRegex
        } else {
            separatorBaseRegex
        }

        val result = mutableListOf<RawSegment>()
        var cursor = 0
        var precededByComma = false

        for (match in separatorRegex.findAll(rawText)) {
            addTrimmedSegment(
                rawText = rawText,
                start = cursor,
                endExclusive = match.range.first,
                precededByComma = precededByComma,
                out = result
            )
            cursor = match.range.last + 1
            precededByComma = match.value.contains(',')
        }

        addTrimmedSegment(
            rawText = rawText,
            start = cursor,
            endExclusive = rawText.length,
            precededByComma = precededByComma,
            out = result
        )

        return result
    }

    private fun addTrimmedSegment(
        rawText: String,
        start: Int,
        endExclusive: Int,
        precededByComma: Boolean,
        out: MutableList<RawSegment>
    ) {
        var s = start
        var e = endExclusive
        while (s < e && rawText[s].isWhitespace()) s++
        while (e > s && rawText[e - 1].isWhitespace()) e--
        if (s < e) {
            out += RawSegment(
                text = rawText.substring(s, e),
                range = s until e,
                precededByComma = precededByComma
            )
        }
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

        // Extract explicit trailing unit price (only when marked with currency symbol, '@', or '=')
        // so plain trailing numbers like "Tomatoes 2" continue parsing as quantities.
        var extractedUnitPrice: Double? = null
        trailingExplicitPriceRegex.find(line)?.let { match ->
            val rawPrice = match.groupValues[1]
                .ifEmpty { match.groupValues[2] }
                .ifEmpty { match.groupValues[3] }
            val parsedPrice = CurrencyFormatter.parsePrice(rawPrice)
            val before = line.substring(0, match.range.first).trim()
            if (parsedPrice != null && before.isNotEmpty()) {
                extractedUnitPrice = parsedPrice
                line = before
            }
        }

        // 1. Leading attached unit: "500g Sugar", "1.5L Milk", "2kg rice"
        leadingAttachedUnitRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val unit = normalizeUnit(m.groupValues[2])
            val name = cleanItemName(leadingOfRegex.replaceFirst(m.groupValues[3].trim(), ""))
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit, unitPrice = extractedUnitPrice)
            }
        }

        // 2. Leading multiplier: "3x Eggs", "x4 Bananas"
        leadingMultiplierRegex.matchEntire(line)?.let { m ->
            val rawNum = m.groupValues[1].ifEmpty { m.groupValues[2] }
            val qty = parseNumber(rawNum)
            val name = cleanItemName(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit, unitPrice = extractedUnitPrice)
            }
        }

        // 3. Leading quantity + space + explicit unit: "2 kg Tomatoes", "6 pcs eggs", "2 packs bread"
        leadingQtyWithUnitRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val rawUnit = m.groupValues[2]
            val rest = m.groupValues[3].trim()
            if (qty != null && qty > 0 && rest.isNotEmpty()) {
                val name = cleanItemName(leadingOfRegex.replaceFirst(rest, ""))
                if (name.isNotEmpty()) {
                    return ParsedShoppingItem(
                        name = name,
                        quantity = qty,
                        unit = normalizeUnit(rawUnit),
                        unitPrice = extractedUnitPrice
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
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit, unitPrice = extractedUnitPrice)
            }
        }

        // 5. Trailing separated quantity + unit: "Tomatoes - 2 kg", "Olive oil: 1 liter"
        trailingQtyUnitRegex.matchEntire(line)?.let { m ->
            val name = cleanItemName(m.groupValues[1])
            val qty = parseNumber(m.groupValues[2])
            val unit = normalizeUnit(m.groupValues[3])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = unit, unitPrice = extractedUnitPrice)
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
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit, unitPrice = extractedUnitPrice)
            }
        }

        // 7. Leading bare number without unit: "4 Apples", "2 Bread"
        leadingBareNumberRegex.matchEntire(line)?.let { m ->
            val qty = parseNumber(m.groupValues[1])
            val name = cleanItemName(m.groupValues[2])
            if (qty != null && qty > 0 && name.isNotEmpty()) {
                return ParsedShoppingItem(name = name, quantity = qty, unit = fallbackUnit, unitPrice = extractedUnitPrice)
            }
        }

        // 8. Plain text item with no explicit quantity -> configurable default quantity & unit
        val plainName = cleanItemName(line)
        if (plainName.isEmpty()) return null
        return ParsedShoppingItem(name = plainName, quantity = fallbackQty, unit = fallbackUnit, unitPrice = extractedUnitPrice)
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
