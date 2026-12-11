package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6F7),
    onPrimaryContainer = NavyDeep,
    secondary = TealVibrant,
    onSecondary = Color.White,
    secondaryContainer = TealSoft,
    onSecondaryContainer = TealDarkContainer,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldSoft,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = TealLuminous,
    onPrimary = NavyDeep,
    primaryContainer = NavyElevated,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = TealGlow,
    onSecondary = NavyDeep,
    secondaryContainer = TealDarkContainer,
    onSecondaryContainer = TealSoft,
    tertiary = Color(0xFFFBBF24),
    onTertiary = NavyDeep,
    tertiaryContainer = Color(0xFF451A03),
    onTertiaryContainer = GoldSoft,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = NavyDeep,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = CoralSoft
)

val LifeOSShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LifeOSTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColors else LightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = LifeOSShapes,
        content = content
    )
}
