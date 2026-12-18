package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
data class SubtleTone(
    val lightTint: Color,
    val darkTint: Color,
    val accent: Color
) {
    fun surfaceTint(isDark: Boolean): Color = if (isDark) darkTint else lightTint
}

object SubtlePalette {
    private val tones = listOf(
        SubtleTone(Color(0xFFE5F4EB), Color(0xFF1A2B22), Color(0xFF2D8A5B)), // Soft Sage
        SubtleTone(Color(0xFFEAF1FA), Color(0xFF1A2433), Color(0xFF3B6CB7)), // Mist Blue
        SubtleTone(Color(0xFFFCF0DF), Color(0xFF2D2218), Color(0xFFC46D24)), // Warm Apricot
        SubtleTone(Color(0xFFF1E9FA), Color(0xFF251D30), Color(0xFF7A4EB3)), // Lavender Fog
        SubtleTone(Color(0xFFFCE8EE), Color(0xFF2E1B22), Color(0xFFB84B6E)), // Rose Blush
        SubtleTone(Color(0xFFF7F3DC), Color(0xFF2A2717), Color(0xFF9C841E)), // Butter Cream
        SubtleTone(Color(0xFFE2F5F2), Color(0xFF172B2A), Color(0xFF27857B)), // Mint Dew
        SubtleTone(Color(0xFFFAEAE2), Color(0xFF2E1F1A), Color(0xFFBC5A3A)), // Sand Peach
        SubtleTone(Color(0xFFE8EDFA), Color(0xFF1C2033), Color(0xFF4A5EC0)), // Periwinkle
        SubtleTone(Color(0xFFEEF3E0), Color(0xFF23291A), Color(0xFF66852B)), // Olive Whisper
        SubtleTone(Color(0xFFE4F2F7), Color(0xFF17272E), Color(0xFF307D9E)), // Sky Frost
        SubtleTone(Color(0xFFF6E9F6), Color(0xFF2C1E2C), Color(0xFF994999))  // Lilac Mist
    )

    private fun mixSeed(seed: Long): Int {
        var x = seed
        x = (x xor (x ushr 30)) * -0x40a7b892e31b1a47L
        x = (x xor (x ushr 27)) * -0x6b2fb644ecceee15L
        x = x xor (x ushr 31)
        return ((x ushr 32).toInt() and Int.MAX_VALUE) % tones.size
    }

    fun toneForList(listId: Long, createdAt: Long): SubtleTone {
        val seed = (listId * 0x9E3779B97F4A7C15UL.toLong()) xor createdAt
        return tones[mixSeed(seed)]
    }

    fun toneForItem(itemId: Long, createdAt: Long, sortOrder: Int): SubtleTone {
        val seed = (itemId * 0xBF58476D1CE4E5B9UL.toLong()) xor
            createdAt xor
            (sortOrder.toLong() * 0x94D049BB133111EBUL.toLong())
        return tones[mixSeed(seed)]
    }

    fun blendedSurface(baseSurface: Color, tone: SubtleTone, isDark: Boolean, ratio: Float = 0.55f): Color {
        return lerp(baseSurface, tone.surfaceTint(isDark), ratio)
    }
}
