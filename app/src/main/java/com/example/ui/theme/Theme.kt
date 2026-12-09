package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ObsidianColorScheme = darkColorScheme(
    primary = CyanLaser,
    onPrimary = ObsidianTrueBlack,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanLaser,
    secondary = EmeraldEco,
    onSecondary = ObsidianTrueBlack,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldEco,
    tertiary = AmberSniper,
    onTertiary = ObsidianTrueBlack,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberSniper,
    error = CoralAlert,
    onError = ObsidianTrueBlack,
    errorContainer = CoralContainer,
    onErrorContainer = CoralAlert,
    background = ObsidianCanvas,
    onBackground = InkPrimary,
    surface = SurfaceElevated,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceKeycap,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
    outlineVariant = OutlineBright,
    surfaceContainerLowest = ObsidianTrueBlack,
    surfaceContainerLow = SurfaceTrackpad,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceKeycap,
    surfaceContainerHighest = SurfaceKeycapPressed
)

val GlideHidShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GlideHidTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = GlideHidTypography,
        shapes = GlideHidShapes,
        content = content
    )
}
