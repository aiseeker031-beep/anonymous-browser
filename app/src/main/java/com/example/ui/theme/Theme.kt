package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VeilDarkColorScheme = darkColorScheme(
    primary = EmeraldSignal,
    onPrimary = VoidBlack,
    primaryContainer = EmeraldDim,
    onPrimaryContainer = EmeraldSignal,
    secondary = OnionViolet,
    onSecondary = VoidBlack,
    secondaryContainer = OnionVioletDim,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanContainer,
    onTertiary = VoidBlack,
    error = CrimsonBurn,
    onError = TextPrimary,
    errorContainer = CrimsonDim,
    onErrorContainer = CrimsonBurn,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateElevated,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder
)

private val VeilShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun VeilTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VeilDarkColorScheme,
        typography = VeilTypography,
        shapes = VeilShapes,
        content = content
    )
}
