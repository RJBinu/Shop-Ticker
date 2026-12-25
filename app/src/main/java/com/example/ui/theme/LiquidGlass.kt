package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalLiquidGlassEnabled = compositionLocalOf { false }

object LiquidGlassStyle {

    fun surfaceColor(isDark: Boolean, elevated: Boolean = false): Color {
        return when {
            isDark && elevated -> Color(0xFF17273C).copy(alpha = 0.72f)
            isDark -> Color(0xFF101D2E).copy(alpha = 0.64f)
            elevated -> Color.White.copy(alpha = 0.74f)
            else -> Color.White.copy(alpha = 0.60f)
        }
    }

    fun barColor(isDark: Boolean): Color {
        return if (isDark) {
            Color(0xFF0B1624).copy(alpha = 0.72f)
        } else {
            Color.White.copy(alpha = 0.68f)
        }
    }

    fun dockColor(isDark: Boolean): Color {
        return if (isDark) {
            Color(0xFF122135).copy(alpha = 0.78f)
        } else {
            Color.White.copy(alpha = 0.76f)
        }
    }

    fun sheetColor(isDark: Boolean): Color = dockColor(isDark)

    fun dialogColor(isDark: Boolean): Color {
        return if (isDark) {
            Color(0xFF132236).copy(alpha = 0.90f)
        } else {
            Color(0xFFF6FAFF).copy(alpha = 0.92f)
        }
    }

    fun innerCardColor(isDark: Boolean): Color {
        return if (isDark) {
            Color(0xFF1B2E46).copy(alpha = 0.62f)
        } else {
            Color.White.copy(alpha = 0.66f)
        }
    }

    fun tintedSurfaceColor(
        tone: SubtleTone?,
        isDark: Boolean,
        subtleEnabled: Boolean,
        tintRatio: Float
    ): Color {
        val glassBase = surfaceColor(isDark = isDark)
        if (!subtleEnabled || tone == null) return glassBase
        val blendTarget = if (isDark) {
            lerp(Color(0xFF122236), tone.darkTint, 0.75f).copy(alpha = 0.66f)
        } else {
            lerp(Color.White, tone.lightTint, 0.72f).copy(alpha = 0.64f)
        }
        return lerp(glassBase, blendTarget, (tintRatio * 0.75f).coerceIn(0.18f, 0.70f))
    }

    fun borderStroke(
        isDark: Boolean,
        highlighted: Boolean = false,
        accent: Color? = null,
        width: Dp = if (highlighted) 1.4.dp else 1.dp
    ): BorderStroke {
        val topLeft = when {
            highlighted && accent != null -> lerp(Color.White, accent, 0.35f).copy(
                alpha = if (isDark) 0.75f else 0.95f
            )
            isDark -> Color(0xFFD6EEFF).copy(alpha = 0.34f)
            else -> Color.White.copy(alpha = 0.92f)
        }
        val mid = when {
            accent != null -> accent.copy(alpha = if (isDark) 0.24f else 0.28f)
            isDark -> Color(0xFF6EC8F5).copy(alpha = 0.16f)
            else -> Color(0xFF8CD3F8).copy(alpha = 0.32f)
        }
        val bottomRight = when {
            highlighted && accent != null -> accent.copy(alpha = if (isDark) 0.55f else 0.60f)
            isDark -> Color(0xFF9CD8FF).copy(alpha = 0.20f)
            else -> Color.White.copy(alpha = 0.45f)
        }
        return BorderStroke(
            width = width,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to topLeft,
                    0.48f to mid,
                    1.0f to bottomRight
                )
            )
        )
    }
}

fun Modifier.liquidGlassSheen(
    enabled: Boolean,
    isDark: Boolean,
    cornerRadius: Dp = 18.dp
): Modifier {
    if (!enabled) return this
    return this.drawBehind {
        val radiusPx = cornerRadius.toPx()
        val sheenBrush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFF7AD7F0).copy(alpha = 0.04f),
                    Color.Transparent
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.12f),
                    Color.Transparent
                )
            },
            startY = 0f,
            endY = size.height * 0.58f
        )
        drawRoundRect(
            brush = sheenBrush,
            cornerRadius = CornerRadius(radiusPx, radiusPx)
        )
        val topRimInset = 1.dp.toPx()
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.20f else 0.62f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.22f
            ),
            topLeft = Offset(topRimInset, topRimInset),
            size = Size(
                (size.width - topRimInset * 2f).coerceAtLeast(0f),
                (size.height - topRimInset * 2f).coerceAtLeast(0f)
            ),
            cornerRadius = CornerRadius(
                (radiusPx - topRimInset).coerceAtLeast(0f),
                (radiusPx - topRimInset).coerceAtLeast(0f)
            ),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    if (!isLiquidGlass) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            content = content
        )
        return
    }

    val baseBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF060E1A),
                    Color(0xFF0B192C),
                    Color(0xFF071322)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFDCECFB),
                    Color(0xFFEAF3FC),
                    Color(0xFFDFEBFA)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(brush = baseBrush)

                // Top-left luminous aqua/cyan orb
                val orb1Center = Offset(size.width * 0.14f, size.height * 0.14f)
                val orb1Radius = size.maxDimension * 0.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF1478A6).copy(alpha = 0.40f),
                                Color(0xFF0E4A73).copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color(0xFF7AD7FA).copy(alpha = 0.55f),
                                Color(0xFFA7E3FC).copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        },
                        center = orb1Center,
                        radius = orb1Radius
                    ),
                    radius = orb1Radius,
                    center = orb1Center
                )

                // Mid-right iridescent sapphire/violet orb
                val orb2Center = Offset(size.width * 0.88f, size.height * 0.42f)
                val orb2Radius = size.maxDimension * 0.44f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF3E4EB8).copy(alpha = 0.34f),
                                Color(0xFF23307A).copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color(0xFFB7C8FF).copy(alpha = 0.52f),
                                Color(0xFFD6E0FF).copy(alpha = 0.22f),
                                Color.Transparent
                            )
                        },
                        center = orb2Center,
                        radius = orb2Radius
                    ),
                    radius = orb2Radius,
                    center = orb2Center
                )

                // Bottom-left seafoam mint orb
                val orb3Center = Offset(size.width * 0.26f, size.height * 0.86f)
                val orb3Radius = size.maxDimension * 0.46f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF0E8078).copy(alpha = 0.30f),
                                Color(0xFF0A4D4A).copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color(0xFF8BE8DC).copy(alpha = 0.46f),
                                Color(0xFFC2F5EE).copy(alpha = 0.18f),
                                Color.Transparent
                            )
                        },
                        center = orb3Center,
                        radius = orb3Radius
                    ),
                    radius = orb3Radius,
                    center = orb3Center
                )
            },
        content = content
    )
}
