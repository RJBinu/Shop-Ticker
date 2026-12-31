package com.example.domain

import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    val supportedSymbols: List<String> = listOf(
        "$", "€", "£", "₹", "¥", "KWD", "CHF", "A$", "C$"
    )

    private fun decimalPlacesFor(cleanSymbol: String): Int = when (cleanSymbol.uppercase(Locale.US)) {
        "¥" -> 0
        "KWD", "KD" -> 3
        else -> 2
    }

    fun format(amount: Double, symbol: String = "$"): String {
        val cleanSymbol = symbol.trim().ifEmpty { "$" }
        val isNegative = amount < 0.0
        val absolute = abs(amount)
        val formattedNumber = String.format(Locale.US, "%,.${decimalPlacesFor(cleanSymbol)}f", absolute)
        val spacedSymbol = if (cleanSymbol.length > 1 && cleanSymbol.all { it.isLetter() }) {
            "$cleanSymbol "
        } else {
            cleanSymbol
        }
        return if (isNegative) "-$spacedSymbol$formattedNumber" else "$spacedSymbol$formattedNumber"
    }

    fun formatRawAmount(amount: Double, symbol: String = "$"): String {
        val cleanSymbol = symbol.trim().ifEmpty { "$" }
        return String.format(Locale.US, "%.${decimalPlacesFor(cleanSymbol)}f", amount)
    }

    fun parsePrice(raw: String): Double? {
        val cleaned = raw
            .trim()
            .replace(Regex("""[$€£₹¥]"""), "")
            .replace(Regex("""[A-Za-z]+"""), "")
            .replace(",", ".")
            .trim()
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed >= 0.0 && parsed.isFinite() && parsed <= 1_000_000.0) {
            parsed
        } else {
            null
        }
    }
}
