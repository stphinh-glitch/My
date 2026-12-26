package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VelaDarkColorScheme = darkColorScheme(
    primary = VelaTeal,
    onPrimary = VelaObsidian,
    primaryContainer = VelaTealContainer,
    onPrimaryContainer = VelaTealBright,
    secondary = VelaCyan,
    onSecondary = VelaObsidian,
    secondaryContainer = VelaCyanContainer,
    onSecondaryContainer = VelaCyan,
    tertiary = VelaAmber,
    onTertiary = VelaObsidian,
    tertiaryContainer = VelaAmberContainer,
    onTertiaryContainer = VelaAmber,
    error = VelaRose,
    onError = VelaObsidian,
    errorContainer = VelaRoseContainer,
    onErrorContainer = VelaRose,
    background = VelaObsidian,
    onBackground = VelaInkLight,
    surface = VelaSlateDeep,
    onSurface = VelaInkLight,
    surfaceVariant = VelaSlateCard,
    onSurfaceVariant = VelaInkMutedDark,
    surfaceContainerLowest = VelaObsidian,
    surfaceContainerLow = VelaSlateDeep,
    surfaceContainer = VelaSlateCard,
    surfaceContainerHigh = VelaSlateElevated,
    surfaceContainerHighest = VelaOutlineDark,
    outline = VelaOutlineDark,
    outlineVariant = VelaOutlineSubtleDark
)

private val VelaLightColorScheme = lightColorScheme(
    primary = VelaTealLightPrimary,
    onPrimary = VelaLightSurface,
    primaryContainer = VelaTealLightContainer,
    onPrimaryContainer = VelaTealLightPrimary,
    secondary = VelaTealDeep,
    onSecondary = VelaLightSurface,
    secondaryContainer = VelaLightSurfaceVar,
    onSecondaryContainer = VelaInkDark,
    tertiary = VelaAmber,
    onTertiary = VelaInkDark,
    error = VelaRose,
    onError = VelaLightSurface,
    background = VelaMistBg,
    onBackground = VelaInkDark,
    surface = VelaLightSurface,
    onSurface = VelaInkDark,
    surfaceVariant = VelaLightSurfaceVar,
    onSurfaceVariant = VelaInkMutedLight,
    outline = VelaLightOutline
)

val VelaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VelaBrowserTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VelaDarkColorScheme else VelaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VelaTypography,
        shapes = VelaShapes,
        content = content
    )
}
