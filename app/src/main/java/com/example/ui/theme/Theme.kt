package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBorderSubtle = DenoSurfaceBorder.copy(alpha = 0.5f)

private val DenoColorScheme = darkColorScheme(
    primary = DenoCyan,
    onPrimary = DenoObsidian,
    primaryContainer = DenoCobalt,
    onPrimaryContainer = DenoIceBlue,
    secondary = DenoElectricBlue,
    onSecondary = DenoObsidian,
    secondaryContainer = DenoSurfaceHigh,
    onSecondaryContainer = DenoTextPrimary,
    tertiary = DenoEmerald,
    onTertiary = DenoObsidian,
    background = DenoObsidian,
    onBackground = DenoTextPrimary,
    surface = DenoDeepNavy,
    onSurface = DenoTextPrimary,
    surfaceVariant = DenoSurface,
    onSurfaceVariant = DenoTextSecondary,
    surfaceContainerLowest = DenoObsidian,
    surfaceContainerLow = DenoDeepNavy,
    surfaceContainer = DenoSurface,
    surfaceContainerHigh = DenoSurfaceHigh,
    outline = DenoSurfaceBorder,
    outlineVariant = ColorBorderSubtle,
    error = DenoCrimson,
    onError = DenoTextPrimary
)

val DenoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DenoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DenoColorScheme,
        typography = DenoTypography,
        shapes = DenoShapes,
        content = content
    )
}
