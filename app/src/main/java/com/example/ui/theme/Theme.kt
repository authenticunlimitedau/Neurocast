package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OmniOledDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OledBlack,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricVioletContainer,
    onSecondaryContainer = ElectricViolet,
    tertiary = CastSkyBlue,
    onTertiary = OledBlack,
    tertiaryContainer = CastSkyBlueContainer,
    onTertiaryContainer = CastSkyBlue,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = OledBlack,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = SurfaceObsidian,
    surfaceContainer = SurfaceSlate,
    surfaceContainerHigh = SurfaceCard,
    surfaceContainerHighest = SurfaceCardElevated,
    outline = BorderHairline,
    outlineVariant = BorderGlass,
    error = StatusError,
    onError = TextPrimary,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError,
)

val OmniShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun OmniRouterTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OmniOledDarkColorScheme,
        typography = OmniTypography,
        shapes = OmniShapes,
        content = content,
    )
}
