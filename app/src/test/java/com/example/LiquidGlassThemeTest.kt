package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.ui.theme.DayCartTheme
import com.example.ui.theme.LiquidGlassStyle
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.SubtleTone
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiquidGlassThemeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `theme mode enum includes Liquid Glass with display label`() {
        assertTrue(ThemeMode.entries.contains(ThemeMode.LIQUID_GLASS))
        assertEquals("Liquid Glass", ThemeMode.LIQUID_GLASS.label)
    }

    @Test
    fun `settings repository persists Liquid Glass theme mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.setThemeMode(ThemeMode.LIQUID_GLASS)
        assertEquals(ThemeMode.LIQUID_GLASS, repo.settings.first().themeMode)

        repo.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repo.settings.first().themeMode)
    }

    @Test
    fun `DayCartTheme enables LocalLiquidGlassEnabled only for LIQUID_GLASS`() {
        var liquidGlassActive = false
        var lightActive = true

        composeTestRule.setContent {
            DayCartTheme(themeMode = ThemeMode.LIQUID_GLASS, dynamicColor = false) {
                liquidGlassActive = LocalLiquidGlassEnabled.current
            }
            DayCartTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                lightActive = LocalLiquidGlassEnabled.current
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(liquidGlassActive)
        assertFalse(lightActive)
    }

    @Test
    fun `LiquidGlassStyle produces translucent glass fills for light and dark`() {
        listOf(false, true).forEach { isDark ->
            val surface = LiquidGlassStyle.surfaceColor(isDark = isDark)
            val bar = LiquidGlassStyle.barColor(isDark = isDark)
            val dock = LiquidGlassStyle.dockColor(isDark = isDark)
            val sheet = LiquidGlassStyle.sheetColor(isDark = isDark)
            val dialog = LiquidGlassStyle.dialogColor(isDark = isDark)
            val innerCard = LiquidGlassStyle.innerCardColor(isDark = isDark)

            assertTrue(surface.alpha in 0.45f..0.85f)
            assertTrue(bar.alpha in 0.45f..0.85f)
            assertTrue(dock.alpha in 0.50f..0.90f)
            assertEquals(dock, sheet)
            assertTrue(dialog.alpha in 0.85f..0.95f)
            assertTrue(innerCard.alpha in 0.50f..0.80f)

            val tone = SubtleTone(
                lightTint = Color(0xFFE6F4FF),
                darkTint = Color(0xFF153048),
                accent = Color(0xFF2B8CBE)
            )
            val tinted = LiquidGlassStyle.tintedSurfaceColor(
                tone = tone,
                isDark = isDark,
                subtleEnabled = true,
                tintRatio = 0.6f
            )
            assertTrue(tinted.alpha in 0.45f..0.85f)
        }
    }
}
