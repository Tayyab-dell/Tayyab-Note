package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SpreadsheetColors(
    val gridLine: Color,
    val headerBg: Color,
    val activeHeaderBg: Color,
    val activeRowBg: Color,
    val cellBg: Color,
    val selectedBorder: Color,
    val cellTints: List<Color>,
    val isDark: Boolean,
)

private val LightSpreadsheetColors = SpreadsheetColors(
    gridLine = PaperBorder,
    headerBg = PaperHeaderBg,
    activeHeaderBg = ActiveHeaderBg,
    activeRowBg = ActiveRowBg,
    cellBg = PaperWhite,
    selectedBorder = EmeraldPrimary,
    cellTints = CellTintsLight,
    isDark = false,
)

private val DarkSpreadsheetColors = SpreadsheetColors(
    gridLine = DarkBorder,
    headerBg = DarkSurfaceElevated,
    activeHeaderBg = DarkActiveHeaderBg,
    activeRowBg = DarkActiveRowBg,
    cellBg = DarkSurface,
    selectedBorder = DarkEmeraldPrimary,
    cellTints = CellTintsDark,
    isDark = true,
)

val LocalSpreadsheetColors = staticCompositionLocalOf { LightSpreadsheetColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = BrassTertiary,
    onTertiary = Color.White,
    tertiaryContainer = BrassContainer,
    onTertiaryContainer = OnBrassContainer,
    background = PaperIvory,
    onBackground = InkPrimary,
    surface = PaperIvory,
    onSurface = InkPrimary,
    surfaceVariant = PaperCream,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = PaperCream,
    surfaceContainer = PaperHeaderBg,
    surfaceContainerHigh = Color(0xFFE7E3D9),
    outline = PaperBorder,
    outlineVariant = Color(0xFFE8E4DA),
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = Color(0xFF06291B),
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkTerracotta,
    onSecondary = Color(0xFF3E1006),
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = DarkOnTerracottaContainer,
    tertiary = DarkBrass,
    onTertiary = Color(0xFF2B1D04),
    tertiaryContainer = DarkBrassContainer,
    onTertiaryContainer = DarkOnBrassContainer,
    background = DarkCanvas,
    onBackground = DarkInkPrimary,
    surface = DarkCanvas,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = Color(0xFF151C19),
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = Color(0xFF26302B),
    outline = DarkBorder,
    outlineVariant = Color(0xFF222B27),
)

val SheetNoteShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun SheetNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val sheetColors = if (darkTheme) DarkSpreadsheetColors else LightSpreadsheetColors

    CompositionLocalProvider(LocalSpreadsheetColors provides sheetColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SheetNoteTypography,
            shapes = SheetNoteShapes,
            content = content,
        )
    }
}
