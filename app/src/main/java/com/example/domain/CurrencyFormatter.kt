package com.example.domain

import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {

    val supportedSymbols: List<String> = listOf(
        "$", "€", "£", "₹", "¥", "CHF", "A$", "C$"
    )

    fun format(amount: Double, symbol: String = "$"): String {
        val cleanSymbol = symbol.trim().ifEmpty { "$" }
        val isNegative = amount < 0.0
        val absolute = abs(amount)
        val formattedNumber = if (cleanSymbol == "¥") {
            String.format(Locale.US, "%,.0f", absolute)
        } else {
            String.format(Locale.US, "%,.2f", absolute)
        }
        val spacedSymbol = if (cleanSymbol.length > 1 && cleanSymbol.all { it.isLetter() }) {
            "$cleanSymbol "
        } else {
            cleanSymbol
        }
        return if (isNegative) "-$spacedSymbol$formattedNumber" else "$spacedSymbol$formattedNumber"
    }

    fun formatRawAmount(amount: Double, symbol: String = "$"): String {
        val cleanSymbol = symbol.trim().ifEmpty { "$" }
        return if (cleanSymbol == "¥") {
            String.format(Locale.US, "%.0f", amount)
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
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
