package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TamimDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = InkOnCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanBright,
    secondary = IndigoPulse,
    onSecondary = TextPrimary,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoSoft,
    tertiary = EmeraldLive,
    onTertiary = InkOnCyan,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSoft,
    background = ObsidianBase,
    onBackground = TextPrimary,
    surface = SurfaceLayer1,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceLayer2,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = SurfaceLayer1,
    surfaceContainerHigh = SurfaceLayer2,
    surfaceContainerHighest = SurfaceLayer3,
    outline = HairlineBorder,
    outlineVariant = HairlineBright,
    error = RoseAlert,
    onError = ObsidianDeep,
    errorContainer = RoseContainer,
    onErrorContainer = RoseSoft
)

private val TamimShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TamimDownloaderTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TamimDarkColorScheme,
        typography = TamimTypography,
        shapes = TamimShapes,
        content = content
    )
}
