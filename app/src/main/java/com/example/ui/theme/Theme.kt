package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.core.view.WindowCompat
import com.example.data.AccentPalette
import com.example.data.ThemeMode

private val EmeraldDarkScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = SageOnSecondaryDark,
    secondaryContainer = SageSecondaryContainerDark,
    onSecondaryContainer = SageOnSecondaryContainerDark,
    tertiary = WarmAmberTertiaryDark,
    onTertiary = WarmAmberOnTertiaryDark,
    tertiaryContainer = WarmAmberTertiaryContainerDark,
    onTertiaryContainer = WarmAmberOnTertiaryContainerDark,
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurface = OnSurfaceDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark
)

private val EmeraldLightScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = SageSecondaryLight,
    onSecondary = SageOnSecondaryLight,
    secondaryContainer = SageSecondaryContainerLight,
    onSecondaryContainer = SageOnSecondaryContainerLight,
    tertiary = WarmAmberTertiaryLight,
    onTertiary = WarmAmberOnTertiaryLight,
    tertiaryContainer = WarmAmberTertiaryContainerLight,
    onTertiaryContainer = WarmAmberOnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurface = OnSurfaceLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight
)

private fun customSchemeForPalette(palette: AccentPalette, darkTheme: Boolean): ColorScheme {
    if (palette == AccentPalette.EMERALD) {
        return if (darkTheme) EmeraldDarkScheme else EmeraldLightScheme
    }
    return when (palette) {
        AccentPalette.OCEAN -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF90CAF9),
                onPrimary = Color(0xFF003258),
                primaryContainer = Color(0xFF00497D),
                onPrimaryContainer = Color(0xFFD1E4FF),
                secondary = Color(0xFFBBC7DB),
                onSecondary = Color(0xFF253140),
                secondaryContainer = Color(0xFF3B4858),
                onSecondaryContainer = Color(0xFFD7E3F7),
                background = Color(0xFF0E141A),
                surface = Color(0xFF0E141A)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1565C0),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1E4FF),
                onPrimaryContainer = Color(0xFF001D36),
                secondary = Color(0xFF535F70),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFD7E3F7),
                onSecondaryContainer = Color(0xFF101C2B),
                background = Color(0xFFF6F9FE),
                surface = Color(0xFFF6F9FE)
            )
        }

        AccentPalette.TERRACOTTA -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFFFB59D),
                onPrimary = Color(0xFF5C1900),
                primaryContainer = Color(0xFF812807),
                onPrimaryContainer = Color(0xFFFFDBD0),
                secondary = Color(0xFFE7BDB1),
                onSecondary = Color(0xFF442A22),
                secondaryContainer = Color(0xFF5D4037),
                onSecondaryContainer = Color(0xFFFFDBD0),
                background = Color(0xFF191210),
                surface = Color(0xFF191210)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB4431D),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDBD0),
                onPrimaryContainer = Color(0xFF3B0900),
                secondary = Color(0xFF77574D),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFDBD0),
                onSecondaryContainer = Color(0xFF2C160E),
                background = Color(0xFFFFF8F6),
                surface = Color(0xFFFFF8F6)
            )
        }

        AccentPalette.PLUM -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFDFB8F6),
                onPrimary = Color(0xFF422356),
                primaryContainer = Color(0xFF5A396F),
                onPrimaryContainer = Color(0xFFF3DAFF),
                secondary = Color(0xFFD0C1DA),
                onSecondary = Color(0xFF362C3F),
                secondaryContainer = Color(0xFF4D4357),
                onSecondaryContainer = Color(0xFFEDDCF6),
                background = Color(0xFF161218),
                surface = Color(0xFF161218)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF735088),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3DAFF),
                onPrimaryContainer = Color(0xFF2B0B3F),
                secondary = Color(0xFF665A6F),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFEDDCF6),
                onSecondaryContainer = Color(0xFF21182A),
                background = Color(0xFFFCF7FF),
                surface = Color(0xFFFCF7FF)
            )
        }

        AccentPalette.AMBER -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFF2C04C),
                onPrimary = Color(0xFF402D00),
                primaryContainer = Color(0xFF5C4200),
                onPrimaryContainer = Color(0xFFFFE09B),
                secondary = Color(0xFFD7C5A0),
                onSecondary = Color(0xFF3A2F15),
                secondaryContainer = Color(0xFF52452A),
                onSecondaryContainer = Color(0xFFF4E0BB),
                background = Color(0xFF16130D),
                surface = Color(0xFF16130D)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF7A5900),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE09B),
                onPrimaryContainer = Color(0xFF261900),
                secondary = Color(0xFF6B5C3F),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF4E0BB),
                onSecondaryContainer = Color(0xFF241A04),
                background = Color(0xFFFFFBF4),
                surface = Color(0xFFFFFBF4)
            )
        }

        AccentPalette.EMERALD -> if (darkTheme) EmeraldDarkScheme else EmeraldLightScheme
    }
}

private fun Typography.scaled(scale: Float): Typography {
    if (scale == 1.0f) return this
    fun TextStyle.s() = copy(
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale
    )
    return copy(
        displaySmall = displaySmall.s(),
        headlineMedium = headlineMedium.s(),
        headlineSmall = headlineSmall.s(),
        titleLarge = titleLarge.s(),
        titleMedium = titleMedium.s(),
        titleSmall = titleSmall.s(),
        bodyLarge = bodyLarge.s(),
        bodyMedium = bodyMedium.s(),
        bodySmall = bodySmall.s(),
        labelLarge = labelLarge.s(),
        labelMedium = labelMedium.s(),
        labelSmall = labelSmall.s()
    )
}

@Composable
fun DayCartTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    accentPalette: AccentPalette = AccentPalette.EMERALD,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
        ThemeMode.LIQUID_GLASS -> systemDark
    }
    val isAmoledBlack = themeMode == ThemeMode.BLACK
    val isLiquidGlass = themeMode == ThemeMode.LIQUID_GLASS

    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = remember(themeMode, useDynamic, accentPalette, darkTheme) {
        val baseScheme = when {
            isLiquidGlass && !useDynamic && accentPalette == AccentPalette.EMERALD -> {
                if (darkTheme) LiquidGlassDarkScheme else LiquidGlassLightScheme
            }
            useDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            else -> customSchemeForPalette(accentPalette, darkTheme)
        }
        when {
            isAmoledBlack -> baseScheme.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0A0A0A),
                surfaceContainer = Color(0xFF0F0F0F),
                surfaceContainerHigh = Color(0xFF161616),
                surfaceContainerHighest = Color(0xFF1E1E1E),
                surfaceVariant = Color(0xFF141414),
                surfaceBright = Color(0xFF1C1C1C)
            )
            isLiquidGlass -> baseScheme.applyLiquidGlassSurfaces(darkTheme)
            !darkTheme -> baseScheme.boostLightContrast()
            else -> baseScheme
        }
    }

    val typography = remember(fontScale) {
        DayCartTypography.scaled(fontScale)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(darkTheme, view) {
            val activity = view.context.findActivity()
            if (activity != null) {
                WindowCompat.getInsetsController(activity.window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalLiquidGlassEnabled provides isLiquidGlass) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

private val LiquidGlassLightScheme = lightColorScheme(
    primary = Color(0xFF0066CC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2E8FF),
    onPrimaryContainer = Color(0xFF001E42),
    secondary = Color(0xFF127A8C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCEFF7),
    onSecondaryContainer = Color(0xFF04262E),
    tertiary = Color(0xFF4F5FD6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E4FF),
    onTertiaryContainer = Color(0xFF0C1559),
    background = Color(0xFFE6F0FA),
    onBackground = Color(0xFF0B1726),
    surface = Color(0xFFEAF3FC),
    onSurface = Color(0xFF0B1726),
    surfaceVariant = Color(0xFFD8E8F8),
    onSurfaceVariant = Color(0xFF33475C),
    outline = Color(0xFF5D7690),
    outlineVariant = Color(0xFFB5CDE4)
)

private val LiquidGlassDarkScheme = darkColorScheme(
    primary = Color(0xFF72C8FF),
    onPrimary = Color(0xFF002D4F),
    primaryContainer = Color(0xFF0C4876),
    onPrimaryContainer = Color(0xFFD4ECFF),
    secondary = Color(0xFF7EE6E1),
    onSecondary = Color(0xFF003735),
    secondaryContainer = Color(0xFF144B57),
    onSecondaryContainer = Color(0xFFCFF7F5),
    tertiary = Color(0xFFB0BDFF),
    onTertiary = Color(0xFF1A2563),
    tertiaryContainer = Color(0xFF2E3B82),
    onTertiaryContainer = Color(0xFFE1E6FF),
    background = Color(0xFF07111F),
    onBackground = Color(0xFFE8F2FF),
    surface = Color(0xFF0A1729),
    onSurface = Color(0xFFE8F2FF),
    surfaceVariant = Color(0xFF182A42),
    onSurfaceVariant = Color(0xFFB5CBE3),
    outline = Color(0xFF6B85A3),
    outlineVariant = Color(0xFF2B415C)
)

private fun ColorScheme.applyLiquidGlassSurfaces(darkTheme: Boolean): ColorScheme {
    return if (darkTheme) {
        copy(
            background = Color(0xFF07111F),
            onBackground = Color(0xFFEAF3FF),
            surface = Color(0xFF0D1B2E),
            onSurface = Color(0xFFEAF3FF),
            onSurfaceVariant = Color(0xFFB6CCE3),
            surfaceContainerLowest = Color(0xFF091423),
            surfaceContainerLow = Color(0xFF102035),
            surfaceContainer = Color(0xFF152841),
            surfaceContainerHigh = Color(0xFF1C3250),
            surfaceContainerHighest = Color(0xFF253E61),
            surfaceVariant = Color(0xFF1B304B),
            outline = Color(0xFF7593B5),
            outlineVariant = Color(0xFF334C6B)
        )
    } else {
        copy(
            background = Color(0xFFE6F0FA),
            onBackground = Color(0xFF0A1726),
            surface = Color(0xFFF3F8FE),
            onSurface = Color(0xFF0A1726),
            onSurfaceVariant = Color(0xFF32475D),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF1F7FE),
            surfaceContainer = Color(0xFFE8F2FC),
            surfaceContainerHigh = Color(0xFFDEECF9),
            surfaceContainerHighest = Color(0xFFD2E4F5),
            surfaceVariant = Color(0xFFDCEBFA),
            outline = Color(0xFF5D7690),
            outlineVariant = Color(0xFFB9CFE5)
        )
    }
}

private fun ColorScheme.boostLightContrast(): ColorScheme {
    val deepOnSurface = lerp(onSurface, Color.Black, 0.25f)
    val crispOnSurfaceVariant = lerp(onSurfaceVariant, deepOnSurface, 0.36f)
    val crispOutline = lerp(outline, deepOnSurface, 0.24f)
    val crispOutlineVariant = lerp(outlineVariant, crispOutline, 0.35f)
    val subtleBackdrop = lerp(background, surfaceContainerLow, 0.32f)
    return copy(
        background = subtleBackdrop,
        surface = subtleBackdrop,
        onBackground = deepOnSurface,
        onSurface = deepOnSurface,
        onSurfaceVariant = crispOnSurfaceVariant,
        outline = crispOutline,
        outlineVariant = crispOutlineVariant,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(subtleBackdrop, surfaceContainer, 0.55f),
        surfaceContainer = lerp(surfaceContainer, surfaceContainerHigh, 0.35f),
        surfaceContainerHigh = lerp(surfaceContainerHigh, outlineVariant, 0.16f),
        surfaceContainerHighest = lerp(surfaceContainerHighest, outlineVariant, 0.22f)
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
