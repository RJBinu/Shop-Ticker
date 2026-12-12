package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.random.Random

data class SubtleTone(
    val lightTint: Color,
    val darkTint: Color,
    val accent: Color
) {
    fun surfaceTint(isDark: Boolean): Color = if (isDark) darkTint else lightTint
}

object SubtlePalette {
    private val tones = listOf(
        SubtleTone(Color(0xFFE7F4EC), Color(0xFF1A2B22), Color(0xFF4FA87B)), // Soft Sage
        SubtleTone(Color(0xFFEDF2FA), Color(0xFF1A2433), Color(0xFF5D89C7)), // Mist Blue
        SubtleTone(Color(0xFFFCF1E3), Color(0xFF2D2218), Color(0xFFD68E49)), // Warm Apricot
        SubtleTone(Color(0xFFF3ECFA), Color(0xFF251D30), Color(0xFF936BC4)), // Lavender Fog
        SubtleTone(Color(0xFFFCEBF0), Color(0xFF2E1B22), Color(0xFFCC6B8B)), // Rose Blush
        SubtleTone(Color(0xFFF8F5E1), Color(0xFF2A2717), Color(0xFFC2AC46)), // Butter Cream
        SubtleTone(Color(0xFFE5F6F4), Color(0xFF172B2A), Color(0xFF47A69D)), // Mint Dew
        SubtleTone(Color(0xFFFAECE6), Color(0xFF2E1F1A), Color(0xFFD17A5A)), // Sand Peach
        SubtleTone(Color(0xFFEBEFFB), Color(0xFF1C2033), Color(0xFF6B7FD1)), // Periwinkle
        SubtleTone(Color(0xFFF0F4E4), Color(0xFF23291A), Color(0xFF88A34E)), // Olive Whisper
        SubtleTone(Color(0xFFE6F3F8), Color(0xFF17272E), Color(0xFF539AB8)), // Sky Frost
        SubtleTone(Color(0xFFF7ECF7), Color(0xFF2C1E2C), Color(0xFFB36CB3))  // Lilac Mist
    )

    fun toneForList(listId: Long, createdAt: Long): SubtleTone {
        val seed = (listId * 0x9E3779B97F4A7C15UL.toLong()) xor createdAt
        val index = Random(seed).nextInt(tones.size)
        return tones[index]
    }

    fun toneForItem(itemId: Long, createdAt: Long, sortOrder: Int): SubtleTone {
        val seed = (itemId * 0xBF58476D1CE4E5B9UL.toLong()) xor
            createdAt xor
            (sortOrder.toLong() * 0x94D049BB133111EBUL.toLong())
        val index = Random(seed).nextInt(tones.size)
        return tones[index]
    }

    fun blendedSurface(baseSurface: Color, tone: SubtleTone, isDark: Boolean, ratio: Float = 0.55f): Color {
        return lerp(baseSurface, tone.surfaceTint(isDark), ratio)
    }
}
