package com.se114.recipeandmealplanner.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = TerracottaOnPrimary,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = TerracottaOnContainer,
    secondary = HerbSecondary,
    onSecondary = HerbOnSecondary,
    secondaryContainer = HerbContainer,
    onSecondaryContainer = HerbOnContainer,
    tertiary = WarmAmberTertiary,
    onTertiary = TerracottaOnPrimary,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = WarmAmberOnContainer,
    background = WarmBackgroundLight,
    onBackground = OnSurfaceLight,
    surface = WarmSurfaceLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurface = OnSurfaceLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    inverseSurface = InverseOnSurfaceDark,
    inverseOnSurface = OnSurfaceDark,
    inversePrimary = TerracottaPrimaryDark,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaPrimaryDark,
    onPrimary = TerracottaOnPrimaryDark,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = TerracottaOnContainerDark,
    secondary = HerbSecondaryDark,
    onSecondary = HerbOnSecondaryDark,
    secondaryContainer = HerbContainerDark,
    onSecondaryContainer = HerbOnContainerDark,
    tertiary = WarmAmberTertiaryDark,
    onTertiary = WarmAmberOnTertiaryDark,
    tertiaryContainer = WarmAmberContainerDark,
    onTertiaryContainer = WarmAmberOnContainerDark,
    background = WarmBackgroundDark,
    onBackground = OnSurfaceDark,
    surface = WarmSurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = WarmSurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    inverseSurface = OnSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    inversePrimary = TerracottaPrimary,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark
)

@Composable
fun RecipePlannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
