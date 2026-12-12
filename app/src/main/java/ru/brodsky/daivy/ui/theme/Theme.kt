package ru.brodsky.daivy.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import ru.brodsky.daivy.domain.model.ThemeMode

// Палитра Daivy: нейтральные серые + небесно-голубой акцент. Без фиолетового и градиентов.

private val SkyLight = Color(0xFF1F8FCC)
private val SkyDark = Color(0xFF8CD3F5)

private val LightColors = lightColorScheme(
    primary = SkyLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8EEFA),
    onPrimaryContainer = Color(0xFF0A3550),
    inversePrimary = SkyDark,
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8EEFA),
    onSecondaryContainer = Color(0xFF0A3550),
    tertiary = Color(0xFF5F6368),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6E8EA),
    onTertiaryContainer = Color(0xFF1D1F21),
    background = Color(0xFFF3F4F5),
    onBackground = Color(0xFF1D1F21),
    surface = Color(0xFFF3F4F5),
    onSurface = Color(0xFF1D1F21),
    surfaceVariant = Color(0xFFE6E8EA),
    onSurfaceVariant = Color(0xFF65696E),
    surfaceTint = Color(0xFF9AA0A6),
    inverseSurface = Color(0xFF2E3033),
    inverseOnSurface = Color(0xFFF1F2F3),
    outline = Color(0xFFBFC3C7),
    outlineVariant = Color(0xFFDDE0E3),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADCDE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDEEF0),
    surfaceContainerHighest = Color(0xFFE6E8EA)
)

private val DarkColors = darkColorScheme(
    primary = SkyDark,
    onPrimary = Color(0xFF062536),
    primaryContainer = Color(0xFF1C465E),
    onPrimaryContainer = Color(0xFFD8EEFA),
    inversePrimary = SkyLight,
    secondary = Color(0xFFA3A7AB),
    onSecondary = Color(0xFF1D1F21),
    secondaryContainer = Color(0xFF1C465E),
    onSecondaryContainer = Color(0xFFD8EEFA),
    tertiary = Color(0xFFA3A7AB),
    onTertiary = Color(0xFF1D1F21),
    tertiaryContainer = Color(0xFF2E3033),
    onTertiaryContainer = Color(0xFFE6E7E8),
    background = Color(0xFF121314),
    onBackground = Color(0xFFE6E7E8),
    surface = Color(0xFF121314),
    onSurface = Color(0xFFE6E7E8),
    surfaceVariant = Color(0xFF2A2C2F),
    onSurfaceVariant = Color(0xFFA3A7AB),
    surfaceTint = Color(0xFF5F6368),
    inverseSurface = Color(0xFFE6E7E8),
    inverseOnSurface = Color(0xFF1D1F21),
    outline = Color(0xFF4A4E52),
    outlineVariant = Color(0xFF34373A),
    surfaceBright = Color(0xFF37393C),
    surfaceDim = Color(0xFF121314),
    surfaceContainerLowest = Color(0xFF0E0F10),
    surfaceContainerLow = Color(0xFF1B1C1E),
    surfaceContainer = Color(0xFF1D1F21),
    surfaceContainerHigh = Color(0xFF25272A),
    surfaceContainerHighest = Color(0xFF2E3033)
)

/** Дополнительные цвета секвенсора, которых нет в стандартной схеме Material. */
@Immutable
data class DaivyColors(
    val stepOn: Color,      // включённый шаг
    val stepOff: Color,     // выключенный шаг
    val stepOffAlt: Color,  // выключенный шаг во второй/четвёртой доле (для читаемости)
    val accent: Color       // небесно-голубой акцент (текущий шаг, активный пэд)
)

private val LightExtra = DaivyColors(Color(0xFF2E3033), Color(0xFFE4E6E8), Color(0xFFD9DCDF), SkyLight)
private val DarkExtra = DaivyColors(Color(0xFFD7D9DB), Color(0xFF26282B), Color(0xFF2F3235), SkyDark)

val LocalDaivyColors = staticCompositionLocalOf { LightExtra }

@Composable
fun DaivyTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalDaivyColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
    }
}
