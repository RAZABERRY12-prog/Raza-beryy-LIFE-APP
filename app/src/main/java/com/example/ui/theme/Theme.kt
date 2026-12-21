package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RazaberryDarkColorScheme = darkColorScheme(
    primary = BrightAmber,
    onPrimary = Color(0xFF1A0900),
    primaryContainer = DeepTerracotta,
    onPrimaryContainer = WarmCream,
    secondary = SoftApricot,
    onSecondary = BurntEspresso,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = SoftApricot,
    tertiary = FriendAccentBlue,
    onTertiary = Color.White,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF262933),
    error = CoralError,
    onError = Color(0xFF2B0707)
)

private val RazaberryLightColorScheme = lightColorScheme(
    primary = SignatureTangerine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = BurntEspresso,
    secondary = DeepTerracotta,
    onSecondary = Color.White,
    secondaryContainer = WarmCream,
    onSecondaryContainer = BurntEspresso,
    tertiary = FriendAccentBlue,
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextMuted,
    outline = LightOutline,
    outlineVariant = Color(0xFFFFEDD5),
    error = RedStatus,
    onError = Color.White
)

val RazaberryShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RazaberryTheme(
    darkTheme: Boolean = true, // Default dark mode on mobile builds per spec
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RazaberryDarkColorScheme else RazaberryLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RazaberryTypography,
        shapes = RazaberryShapes,
        content = content
    )
}
