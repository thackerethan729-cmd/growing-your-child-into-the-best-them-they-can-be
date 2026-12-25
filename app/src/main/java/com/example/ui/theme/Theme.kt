package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GuidelightLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = CreamOnPrimary,
    primaryContainer = SageContainer,
    onPrimaryContainer = DeepForestOnContainer,
    secondary = AmberSecondary,
    onSecondary = WhiteOnSecondary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = DeepAmberOnContainer,
    tertiary = TerracottaTertiary,
    onTertiary = WhiteOnTertiary,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = DeepTerracottaOnContainer,
    background = ParchmentBackground,
    onBackground = InkOnBackground,
    surface = CreamSurface,
    onSurface = InkOnBackground,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = CreamSurface,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceMid,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHighest,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = AlertCoral,
    onError = CreamOnPrimary,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoralOnContainer,
)

private val GuidelightDarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkOnSageContainer,
    secondary = DarkAmberSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = DarkOnAmberContainer,
    tertiary = DarkTerracottaTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTerracottaContainer,
    onTertiaryContainer = DarkOnTerracottaContainer,
    background = DarkPineBackground,
    onBackground = DarkPineOnBackground,
    surface = DarkPineBackground,
    onSurface = DarkPineOnBackground,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = DarkPineBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceMid,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkTerracottaTertiary,
    onError = DarkOnTertiary,
    errorContainer = DarkTerracottaContainer,
    onErrorContainer = DarkOnTerracottaContainer,
)

val GuidelightShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GuidelightTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) GuidelightDarkColorScheme else GuidelightLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GuidelightTypography,
        shapes = GuidelightShapes,
        content = content,
    )
}
