package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TouchAiDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = TextWhite,
    primaryContainer = ElectricIndigo,
    onPrimaryContainer = TextWhite,
    secondary = ElectricBlue,
    onSecondary = CosmicBlack,
    secondaryContainer = SurfaceCardTop,
    onSecondaryContainer = CyanGlow,
    tertiary = NeonPink,
    onTertiary = TextWhite,
    background = CosmicBlack,
    onBackground = TextWhite,
    surface = SurfaceDark,
    onSurface = TextWhite,
    surfaceVariant = SurfaceCardTop,
    onSurfaceVariant = TextMuted,
    outline = BorderHighlight,
    outlineVariant = BorderSubtle,
    error = ErrorCrimson,
    onError = TextWhite
)

private val TouchAiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun TouchAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TouchAiDarkColorScheme,
        typography = Typography,
        shapes = TouchAiShapes,
        content = content
    )
}
