package com.example.domain

import com.example.data.DayFormatStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DayNameFormatter {

    fun baseNameForTimestamp(
        timestampMillis: Long,
        locale: Locale = Locale.getDefault(),
        style: DayFormatStyle = DayFormatStyle.FULL_DAY,
        prefix: String = ""
    ): String {
        val formatter = SimpleDateFormat(style.pattern, locale)
        val formattedDate = formatter.format(Date(timestampMillis))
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
        val formatter = SimpleDateFormat("EEE, MMM d • h:mm a", locale)
        return formatter.format(Date(timestampMillis))
    }

    fun formatBackupTime(timestampMillis: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("MMM d, h:mm a", locale)
        return formatter.format(Date(timestampMillis))
    }
}
