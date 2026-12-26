package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberSecondaryContainer,
    onSecondaryContainer = AmberOnSecondaryContainer,
    tertiary = SlateTertiary,
    onTertiary = SlateOnTertiary,
    tertiaryContainer = SlateTertiaryContainer,
    onTertiaryContainer = SlateOnTertiaryContainer,
    error = CrimsonError,
    onError = CrimsonOnError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = CrimsonOnErrorContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
)

@Immutable
data class AttendanceSemanticColors(
    val hadir: Color,
    val hadirContainer: Color,
    val onHadirContainer: Color,
    val sakit: Color,
    val sakitContainer: Color,
    val onSakitContainer: Color,
    val izin: Color,
    val izinContainer: Color,
    val onIzinContainer: Color,
    val alpa: Color,
    val alpaContainer: Color,
    val onAlpaContainer: Color,
)

private val LightAttendanceColors = AttendanceSemanticColors(
    hadir = Color(0xFF0F7B5F),
    hadirContainer = Color(0xFFD2F1E7),
    onHadirContainer = Color(0xFF05382B),
    sakit = Color(0xFF365E8A),
    sakitContainer = Color(0xFFD9E8F7),
    onSakitContainer = Color(0xFF0E2C4D),
    izin = Color(0xFFC86A04),
    izinContainer = Color(0xFFFFE8C8),
    onIzinContainer = Color(0xFF4A2500),
    alpa = Color(0xFFC53030),
    alpaContainer = Color(0xFFFFDCDC),
    onAlpaContainer = Color(0xFF530909),
)

private val DarkAttendanceColors = AttendanceSemanticColors(
    hadir = Color(0xFF69DFBE),
    hadirContainer = Color(0xFF0C4838),
    onHadirContainer = Color(0xFFC4F6E8),
    sakit = Color(0xFF9AC5F5),
    sakitContainer = Color(0xFF1A3C60),
    onSakitContainer = Color(0xFFD4E6FC),
    izin = Color(0xFFFFBD6B),
    izinContainer = Color(0xFF593300),
    onIzinContainer = Color(0xFFFFE3BD),
    alpa = Color(0xFFFF9B9B),
    alpaContainer = Color(0xFF5E1717),
    onAlpaContainer = Color(0xFFFFDADA),
)

val LocalAttendanceColors = staticCompositionLocalOf { LightAttendanceColors }

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AbsenKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkAttendanceColors else LightAttendanceColors

    CompositionLocalProvider(LocalAttendanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/**
 * Compatibility alias if referenced by template code or tests.
 */
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    AbsenKuTheme(darkTheme = darkTheme, content = content)
}
