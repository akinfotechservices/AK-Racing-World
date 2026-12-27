package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AkDarkColorScheme = darkColorScheme(
    primary = IgnitionSaffron,
    onPrimary = MidnightAsphalt,
    primaryContainer = DeepSaffron,
    onPrimaryContainer = SaffronGlow,
    secondary = NitroCyan,
    onSecondary = MidnightAsphalt,
    secondaryContainer = DeepCyan,
    onSecondaryContainer = CyanGlow,
    tertiary = VictoryEmerald,
    onTertiary = MidnightAsphalt,
    tertiaryContainer = DeepEmerald,
    onTertiaryContainer = VictoryEmerald,
    background = MidnightAsphalt,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = MidnightAsphalt,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = CarbonCard,
    surfaceContainerHigh = ElevatedCarbon,
    surfaceContainerHighest = Color(0xFF263550),
    outline = BorderHairline,
    outlineVariant = Color(0xFF1D2940),
    error = RedlineCrimson,
    onError = TextPrimary
)

private val AkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AkRacingWorldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AkDarkColorScheme,
        typography = AppTypography,
        shapes = AkShapes,
        content = content
    )
}
