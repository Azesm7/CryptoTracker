package com.example.cryptotracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CryptoTrackerColorScheme = darkColorScheme(
    primary = AccentGold,
    onPrimary = OnAccentGold,
    primaryContainer = Color(0xFF3A2F14),
    onPrimaryContainer = Color(0xFFFFE7A3),
    secondary = AccentBlue,
    onSecondary = Color(0xFF07142E),
    secondaryContainer = Color(0xFF1A2B4D),
    onSecondaryContainer = Color(0xFFD7E3FF),
    tertiary = PriceUp,
    onTertiary = Color(0xFF00301F),
    background = AppBackground,
    onBackground = TextPrimary,
    surface = AppSurface,
    onSurface = TextPrimary,
    surfaceVariant = AppSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = Color(0xFF0D1322),
    surfaceContainer = AppSurface,
    surfaceContainerHigh = AppSurfaceElevated,
    surfaceContainerHighest = AppSurfaceHighest,
    outline = AppOutline,
    outlineVariant = AppOutlineVariant,
    error = PriceDown,
    onError = Color.White,
    errorContainer = Color(0xFF3A1A1D),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Приложение всегда использует собственную тёмную тему,
 * чтобы графики и цветовые акценты выглядели одинаково на всех устройствах.
 */
@Composable
fun CryptoTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CryptoTrackerColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
