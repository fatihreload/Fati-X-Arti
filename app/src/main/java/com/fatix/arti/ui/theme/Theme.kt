package com.fatix.arti.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val ElectricBlue = Color(0xFF1E6BFF)
val Navy = Color(0xFF0A1F5C)
val AccentYellow = Color(0xFFFFC107)

private val LightColors = lightColorScheme(
    primary = ElectricBlue, onPrimary = Color.White,
    secondary = AccentYellow, onSecondary = Navy,
    background = Color(0xFFF4F8FF), onBackground = Navy,
    surface = Color.White, onSurface = Navy,
    surfaceVariant = Color(0xFFE3ECFF), onSurfaceVariant = Color(0xFF39477A),
    primaryContainer = Color(0xFFD6E4FF), onPrimaryContainer = Navy,
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5B9BFF), onPrimary = Navy,
    secondary = AccentYellow, onSecondary = Navy,
    background = Color(0xFF060F2E), onBackground = Color.White,
    surface = Color(0xFF0E1B47), onSurface = Color.White,
    surfaceVariant = Color(0xFF172662), onSurfaceVariant = Color(0xFFC3CEF5),
    primaryContainer = Color(0xFF1B3A8F), onPrimaryContainer = Color.White,
    error = Color(0xFFFFB4AB),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun FatiXTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, shapes = AppShapes, content = content)
}
