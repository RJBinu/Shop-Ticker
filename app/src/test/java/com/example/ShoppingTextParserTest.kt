package com.example

import com.example.data.DayFormatStyle
import com.example.domain.DayNameFormatter
import com.example.domain.ParserOptions
import com.example.domain.ShoppingTextParser
import com.example.domain.formatQuantityWithUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ShoppingTextParserTest {

    @Test
    fun parsesVerticalListWithVariousQuantitiesAndUnits() {
        val raw = """
            - 2 kg Tomatoes
            * Milk 1.5L
            • 500g Sugar
            1. 3x Eggs
            2) Bread
            [ ] Olive oil - 2 liters
            1/2 kg Ginger
            Apples (4)
        """.trimIndent()

        val items = ShoppingTextParser.parseVerticalList(raw)
        assertEquals(8, items.size)

        assertEquals("Tomatoes", items[0].name)
        assertEquals(2.0, items[0].quantity, 0.001)
        assertEquals("kg", items[0].unit)

        assertEquals("Milk", items[1].name)
        assertEquals(1.5, items[1].quantity, 0.001)
        assertEquals("L", items[1].unit)

        assertEquals("Sugar", items[2].name)
        assertEquals(500.0, items[2].quantity, 0.001)
        assertEquals("g", items[2].unit)

        assertEquals("Eggs", items[3].name)
        assertEquals(3.0, items[3].quantity, 0.001)
        assertEquals("pcs", items[3].unit)

        assertEquals("Bread", items[4].name)
        assertEquals(1.0, items[4].quantity, 0.001)
        assertEquals("pcs", items[4].unit)

        assertEquals("Olive oil", items[5].name)
        assertEquals(2.0, items[5].quantity, 0.001)
        assertEquals("L", items[5].unit)

        assertEquals("Ginger", items[6].name)
        assertEquals(0.5, items[6].quantity, 0.001)
        assertEquals("kg", items[6].unit)

        assertEquals("Apples", items[7].name)
        assertEquals(4.0, items[7].quantity, 0.001)
        assertEquals("pcs", items[7].unit)
    }

    @Test
    fun parsesTrailingNumberAfterSpaceAsQuantity() {
        val raw = """
            Tomatoes 2
            Milk 1.5
            7 Up 3
            Vitamin B12 2
            Vitamin B12
            Ginger 1/2
            4 Oranges
        """.trimIndent()

        val items = ShoppingTextParser.parseVerticalList(raw)
        assertEquals(7, items.size)

        assertEquals("Tomatoes", items[0].name)
        assertEquals(2.0, items[0].quantity, 0.001)
        assertEquals("pcs", items[0].unit)

        assertEquals("Milk", items[1].name)
        assertEquals(1.5, items[1].quantity, 0.001)
        assertEquals("pcs", items[1].unit)

        assertEquals("7 Up", items[2].name)
        assertEquals(3.0, items[2].quantity, 0.001)
        assertEquals("pcs", items[2].unit)

        assertEquals("Vitamin B12", items[3].name)
        assertEquals(2.0, items[3].quantity, 0.001)
        assertEquals("pcs", items[3].unit)

        assertEquals("Vitamin B12", items[4].name)
        assertEquals(1.0, items[4].quantity, 0.001)
        assertEquals("pcs", items[4].unit)

        assertEquals("Ginger", items[5].name)
        assertEquals(0.5, items[5].quantity, 0.001)
        assertEquals("pcs", items[5].unit)

        assertEquals("Oranges", items[6].name)
        assertEquals(4.0, items[6].quantity, 0.001)
        assertEquals("pcs", items[6].unit)
    }

    @Test
    fun formatsQuantityCleanly() {
        assertEquals("2 kg", formatQuantityWithUnit(2.0, "kg"))
        assertEquals("1.5 L", formatQuantityWithUnit(1.5, "L"))
        assertEquals("500 g", formatQuantityWithUnit(500.0, "g"))
        assertEquals("3 pcs", formatQuantityWithUnit(3.0, "pcs"))
    }

    @Test
    fun generatesUniqueDayNamesWhenMultipleCreatedSameDay() {
        val ts = 1795721100000L // Nov 26, 2026
        val base = DayNameFormatter.baseNameForTimestamp(ts, Locale.US)
        val first = DayNameFormatter.uniqueDayName(ts, emptyList(), Locale.US)
        assertEquals(base, first)

        val second = DayNameFormatter.uniqueDayName(ts, listOf(base), Locale.US)
        assertEquals("$base (2)", second)

        val third = DayNameFormatter.uniqueDayName(ts, listOf(base, "$base (2)"), Locale.US)
        assertEquals("$base (3)", third)
    }

    @Test
    fun infersCategoriesFromItemNames() {
        assertEquals(
            com.example.domain.ShoppingCategory.PRODUCE,
            com.example.domain.ShoppingCategory.inferFromName("Tomatoes")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.DAIRY,
            com.example.domain.ShoppingCategory.inferFromName("Whole Milk")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.BAKERY,
            com.example.domain.ShoppingCategory.inferFromName("Sourdough Bread")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.MEAT_SEAFOOD,
            com.example.domain.ShoppingCategory.inferFromName("Chicken Breast")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.BEVERAGES,
            com.example.domain.ShoppingCategory.inferFromName("7 Up")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.PANTRY,
            com.example.domain.ShoppingCategory.inferFromName("Olive oil")
        )
        assertEquals(
            com.example.domain.ShoppingCategory.HOUSEHOLD,
            com.example.domain.ShoppingCategory.inferFromName("Dish Soap")
        )
    }

    @Test
    fun respectsParserOptionsSettings() {
        val options = ParserOptions(
            defaultUnit = "kg",
            defaultQuantity = 2.0,
            trailingNumberAsQuantity = false,
            stripBulletsAndNumbers = false
        )
        val parsed = ShoppingTextParser.parseVerticalList(
            "Tomatoes 2\n1) Apples",
            options
        )
        assertEquals(2, parsed.size)
        assertEquals("Tomatoes 2", parsed[0].name)
        assertEquals(2.0, parsed[0].quantity, 0.001)
        assertEquals("kg", parsed[0].unit)

        assertEquals("1) Apples", parsed[1].name)
        assertEquals(2.0, parsed[1].quantity, 0.001)
        assertEquals("kg", parsed[1].unit)
    }

    @Test
    fun formatsDayNameWithCustomStyleAndPrefix() {
        val ts = 1795721100000L // Nov 26, 2026
        val name = DayNameFormatter.baseNameForTimestamp(
            timestampMillis = ts,
            locale = Locale.US,
            style = DayFormatStyle.ISO_DATE,
            prefix = "Groceries •"
        )
        assertEquals("Groceries • 2026-11-26", name)

        val second = DayNameFormatter.uniqueDayName(
            timestampMillis = ts,
            existingTitlesWithSamePrefix = listOf(name),
            locale = Locale.US,
            style = DayFormatStyle.ISO_DATE,
            prefix = "Groceries •"
        )
        assertEquals("Groceries • 2026-11-26 (2)", second)
    }

    @Test
    fun parsesCommaSeparatedListWithQuantitiesAndPlainItems() {
        val raw = "2kg rice, 3l milk, 6 pcs eggs, 2 packs bread, tomatoes, apples"
        val items = ShoppingTextParser.parseList(raw)

        assertEquals(6, items.size)

        assertEquals("rice", items[0].name)
        assertEquals(2.0, items[0].quantity, 0.001)
        assertEquals("kg", items[0].unit)

        assertEquals("milk", items[1].name)
        assertEquals(3.0, items[1].quantity, 0.001)
        assertEquals("L", items[1].unit)

        assertEquals("eggs", items[2].name)
        assertEquals(6.0, items[2].quantity, 0.001)
        assertEquals("pcs", items[2].unit)

        assertEquals("bread", items[3].name)
        assertEquals(2.0, items[3].quantity, 0.001)
        assertEquals("pack", items[3].unit)

        assertEquals("tomatoes", items[4].name)
        assertEquals(1.0, items[4].quantity, 0.001)
        assertEquals("pcs", items[4].unit)

        assertEquals("apples", items[5].name)
        assertEquals(1.0, items[5].quantity, 0.001)
        assertEquals("pcs", items[5].unit)
    }

    @Test
    fun parsesCommaDecimalNumbersSemicolonsInlineBulletsAndAndClauses() {
        val raw = "1,5kg tomatoes,2,5 l milk; • rice • butter, and 6 pcs eggs"
        val items = ShoppingTextParser.parseList(raw)

        assertEquals(5, items.size)

        assertEquals("tomatoes", items[0].name)
        assertEquals(1.5, items[0].quantity, 0.001)
        assertEquals("kg", items[0].unit)

        assertEquals("milk", items[1].name)
        assertEquals(2.5, items[1].quantity, 0.001)
        assertEquals("L", items[1].unit)

        assertEquals("rice", items[2].name)
        assertEquals("butter", items[3].name)

        assertEquals("eggs", items[4].name)
        assertEquals(6.0, items[4].quantity, 0.001)
        assertEquals("pcs", items[4].unit)
    }

    @Test
    fun replacesCommaSeparatedItemInPlace() {
        val raw = "2kg rice, 3l milk, 6 pcs eggs"
        val updated = ShoppingTextParser.replaceParsedItemAt(
            rawText = raw,
            itemIndex = 1,
            replacement = "2 L Whole Milk"
        )
        assertEquals("2kg rice, 2 L Whole Milk, 6 pcs eggs", updated)
    }
}
