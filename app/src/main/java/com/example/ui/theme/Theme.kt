package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.AppThemeMode

private val JavigationDarkColorScheme = darkColorScheme(
    primary = JvgPrimary,
    onPrimary = Color.White,
    primaryContainer = JvgPrimaryContainerDark,
    onPrimaryContainer = JvgOnPrimaryContainerDark,
    secondary = JvgSecondary,
    onSecondary = JvgOnSecondaryDark,
    secondaryContainer = JvgSecondaryContainerDark,
    onSecondaryContainer = JvgOnSecondaryContainerDark,
    tertiary = JvgWarning,
    background = JvgBgDark,
    onBackground = JvgTextDark,
    surface = JvgSurfaceDark,
    onSurface = JvgTextDark,
    surfaceVariant = JvgSurfaceVariantDark,
    onSurfaceVariant = JvgTextMutedDark,
    surfaceContainerLowest = JvgBgDark,
    surfaceContainerLow = JvgSurfaceDark,
    surfaceContainer = JvgSurfaceDark,
    surfaceContainerHigh = JvgSurfaceVariantDark,
    surfaceContainerHighest = JvgSurfaceHighDark,
    outline = JvgBorderDark,
    outlineVariant = JvgSurfaceVariantDark,
    error = JvgDanger,
    onError = Color.White
)

private val JavigationLightColorScheme = lightColorScheme(
    primary = JvgPrimary,
    onPrimary = Color.White,
    primaryContainer = JvgPrimaryContainerLight,
    onPrimaryContainer = JvgOnPrimaryContainerLight,
    secondary = JvgSecondary,
    onSecondary = JvgOnSecondaryDark,
    secondaryContainer = JvgSecondaryContainerLight,
    onSecondaryContainer = JvgOnSecondaryContainerLight,
    tertiary = JvgWarning,
    background = JvgBgLight,
    onBackground = JvgTextLight,
    surface = JvgSurfaceLight,
    onSurface = JvgTextLight,
    surfaceVariant = JvgSurfaceVariantLight,
    onSurfaceVariant = JvgTextMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = JvgBgLight,
    surfaceContainer = JvgSurfaceLight,
    surfaceContainerHigh = JvgSurfaceVariantLight,
    surfaceContainerHighest = JvgSurfaceHighLight,
    outline = JvgBorderLight,
    outlineVariant = JvgSurfaceHighLight,
    error = JvgDanger,
    onError = Color.White
)

val JavigationShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JavigationTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) JavigationDarkColorScheme else JavigationLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JavigationTypography,
        shapes = JavigationShapes,
        content = content
    )
}
