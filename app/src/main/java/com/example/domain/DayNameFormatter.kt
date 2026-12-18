package com.example.domain

import com.example.data.DayFormatStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DayNameFormatter {

    private val formatterCache = ThreadLocal.withInitial {
        HashMap<String, SimpleDateFormat>()
    }

    private fun formatterFor(pattern: String, locale: Locale): SimpleDateFormat {
        val map = formatterCache.get()!!
        val key = "$pattern|${locale.toLanguageTag()}"
        return map.getOrPut(key) { SimpleDateFormat(pattern, locale) }
    }

    fun baseNameForTimestamp(
        timestampMillis: Long,
        locale: Locale = Locale.getDefault(),
        style: DayFormatStyle = DayFormatStyle.FULL_DAY,
        prefix: String = ""
    ): String {
        val formattedDate = formatterFor(style.pattern, locale).format(Date(timestampMillis))
        val cleanPrefix = prefix.trim()
        return if (cleanPrefix.isEmpty()) formattedDate else "$cleanPrefix $formattedDate"
    }

    fun uniqueDayName(
        timestampMillis: Long,
        existingTitlesWithSamePrefix: List<String>,
        locale: Locale = Locale.getDefault(),
        style: DayFormatStyle = DayFormatStyle.FULL_DAY,
        prefix: String = ""
    ): String {
        val base = baseNameForTimestamp(timestampMillis, locale, style, prefix)
        if (existingTitlesWithSamePrefix.none { it.equals(base, ignoreCase = true) }) {
            return base
        }
        var index = 2
        while (true) {
            val candidate = "$base ($index)"
            if (existingTitlesWithSamePrefix.none { it.equals(candidate, ignoreCase = true) }) {
                return candidate
            }
            index++
        }
    }

    fun formatDateTimeSubtitle(timestampMillis: Long, locale: Locale = Locale.getDefault()): String {
        return formatterFor("EEE, MMM d • h:mm a", locale).format(Date(timestampMillis))
    }

    fun formatBackupTime(timestampMillis: Long, locale: Locale = Locale.getDefault()): String {
        return formatterFor("MMM d, h:mm a", locale).format(Date(timestampMillis))
    }
}
