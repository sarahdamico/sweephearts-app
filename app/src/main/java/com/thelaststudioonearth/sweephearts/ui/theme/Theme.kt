package com.thelaststudioonearth.sweephearts.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// One light theme everywhere. The app doesn't follow the system's dark mode or wallpaper colors, so it
// looks the same on every phone.
private val SweepHeartsColors = lightColorScheme(
    primary = Rose,
    onPrimary = Color.White,
    primaryContainer = RoseLight,
    onPrimaryContainer = RoseInk,
    secondary = Ocean,
    onSecondary = Color.White,
    secondaryContainer = OceanLight,
    onSecondaryContainer = Ocean,
    tertiary = Apricot,
    onTertiary = Color.White,
    tertiaryContainer = ApricotLight,
    onTertiaryContainer = Color(0xFF8A3A12),
    background = Slate50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Slate50,
    surfaceContainer = Slate50,
    surfaceContainerHigh = Slate100,
    surfaceContainerHighest = Slate100,
    outline = Slate300,
    outlineVariant = Slate200,
    error = Tone.Red,
)

private val SweepHeartsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun SweepHeartsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SweepHeartsColors, typography = Typography, shapes = SweepHeartsShapes, content = content)
}