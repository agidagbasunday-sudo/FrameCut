package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FrameCutDeepPinkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    onPrimary = TextPrimary,
    primaryContainer = PrimaryAccentDark,
    onPrimaryContainer = TextPrimary,
    secondary = SecondaryAccent,
    onSecondary = StudioVoid,
    secondaryContainer = SecondaryAccentDark,
    onSecondaryContainer = SecondaryAccent,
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
    surfaceContainerLowest = DeepPinkBottom,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceRaised,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHigh,
    outline = StudioDivider,
    outlineVariant = StudioSurfaceBorder,
    error = ErrorCrimson,
    onError = StudioVoid,
)

private val FrameCutShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun FrameCutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FrameCutDeepPinkColorScheme,
        typography = FrameCutTypography,
        shapes = FrameCutShapes,
        content = content,
    )
}
