package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CalmDarkSagePrimary,
    onPrimary = CalmDarkSageOnPrimary,
    primaryContainer = CalmDarkSageContainer,
    onPrimaryContainer = CalmDarkSageOnContainer,
    secondary = CalmDarkSlateSecondary,
    onSecondary = CalmDarkBackground,
    secondaryContainer = CalmDarkSlateContainer,
    onSecondaryContainer = CalmDarkSlateOnContainer,
    tertiary = CalmDarkClayTertiary,
    onTertiary = CalmDarkBackground,
    tertiaryContainer = CalmDarkClayContainer,
    onTertiaryContainer = CalmDarkClayOnContainer,
    background = CalmDarkBackground,
    onBackground = CalmDarkInkPrimary,
    surface = CalmDarkSurface,
    onSurface = CalmDarkInkPrimary,
    surfaceVariant = CalmDarkSurfaceVariant,
    onSurfaceVariant = CalmDarkInkSecondary,
    outline = CalmDarkBorder,
    outlineVariant = CalmDarkBorderSoft,
    error = CalmDarkSoftError,
    errorContainer = CalmDarkSoftErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = CalmSagePrimary,
    onPrimary = CalmLinenSurface,
    primaryContainer = CalmSageContainer,
    onPrimaryContainer = CalmSageOnContainer,
    secondary = CalmSlateSecondary,
    onSecondary = CalmLinenSurface,
    secondaryContainer = CalmSlateContainer,
    onSecondaryContainer = CalmSlateOnContainer,
    tertiary = CalmClayTertiary,
    onTertiary = CalmLinenSurface,
    tertiaryContainer = CalmClayContainer,
    onTertiaryContainer = CalmClayOnContainer,
    background = CalmStoneBackground,
    onBackground = CalmInkPrimary,
    surface = CalmLinenSurface,
    onSurface = CalmInkPrimary,
    surfaceVariant = CalmStoneVariant,
    onSurfaceVariant = CalmInkSecondary,
    outline = CalmBorder,
    outlineVariant = CalmBorderSoft,
    error = CalmSoftError,
    errorContainer = CalmSoftErrorContainer
)

val CalmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CalmShapes,
        content = content
    )
}
