package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixHigh = androidx.compose.ui.graphics.Color(0xFF253042)
private val ColorMixBorder = androidx.compose.ui.graphics.Color(0xFF1D2534)

private val FrameCutDarkColorScheme = darkColorScheme(
    primary = ElectricCoral,
    onPrimary = TextPrimary,
    primaryContainer = ElectricCoralDark,
    onPrimaryContainer = ElectricCoral,
    secondary = LuminousTeal,
    onSecondary = StudioVoid,
    secondaryContainer = LuminousTealDark,
    onSecondaryContainer = LuminousTeal,
    tertiary = AmberGold,
    onTertiary = StudioVoid,
    tertiaryContainer = AmberGoldDark,
    onTertiaryContainer = AmberGold,
    background = StudioVoid,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceRaised,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioVoid,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceRaised,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = ColorMixHigh,
    outline = StudioSurfaceBorder,
    outlineVariant = ColorMixBorder,
    error = ErrorCrimson,
    onError = StudioVoid,
)

private val FrameCutShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun FrameCutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FrameCutDarkColorScheme,
        typography = FrameCutTypography,
        shapes = FrameCutShapes,
        content = content,
    )
}
