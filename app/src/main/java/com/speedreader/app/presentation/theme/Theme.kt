package com.speedreader.app.presentation.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

internal object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val touchTarget = 48.dp
}

internal object AppElevation {
    val card = 1.dp
    val dock = 2.dp
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

enum class AppTheme(val displayName: String) {
    SYSTEM("Sistem"),
    LIGHT("Açık"),
    DARK("Koyu"),
    SEPIA("Sepya"),
    BOOK("Kitap"),
    NIGHT_BLUE("Gece Mavisi"),
    OLED("OLED"),
    FOREST("Forest"),
    WARM_CREAM("Sıcak Krem");

    companion object {
        fun fromDisplayName(name: String): AppTheme {
            return entries.find { it.displayName == name } ?: LIGHT
        }
    }
}

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    surfaceTint = LightPrimary
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    surfaceTint = DarkPrimary
)

private val SepiaColorScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = SepiaOnPrimaryContainer,
    secondary = SepiaSecondary,
    onSecondary = SepiaOnSecondary,
    secondaryContainer = SepiaSecondaryContainer,
    onSecondaryContainer = SepiaOnSecondaryContainer,
    tertiary = SepiaTertiary,
    onTertiary = SepiaOnTertiary,
    tertiaryContainer = SepiaTertiaryContainer,
    onTertiaryContainer = SepiaOnTertiaryContainer,
    background = SepiaBackground,
    onBackground = SepiaOnBackground,
    surface = SepiaSurface,
    onSurface = SepiaOnSurface,
    surfaceContainerLowest = SepiaBackground,
    surfaceContainerLow = SepiaSurfaceContainerLow,
    surfaceContainer = SepiaSurfaceContainer,
    surfaceContainerHigh = SepiaSurfaceContainerHigh,
    surfaceVariant = SepiaSurfaceContainerHigh,
    onSurfaceVariant = SepiaOnSurfaceVariant,
    outline = SepiaOutline,
    outlineVariant = SepiaOutlineVariant,
    error = SepiaError,
    onError = SepiaOnError,
    errorContainer = SepiaErrorContainer,
    onErrorContainer = SepiaOnErrorContainer,
    inverseSurface = SepiaInverseSurface,
    inverseOnSurface = SepiaInverseOnSurface,
    surfaceTint = SepiaPrimary
)

private val BookColorScheme = lightColorScheme(
    primary = BookPrimary,
    onPrimary = BookOnPrimary,
    primaryContainer = BookPrimaryContainer,
    onPrimaryContainer = BookOnPrimaryContainer,
    secondary = BookSecondary,
    onSecondary = BookOnSecondary,
    secondaryContainer = BookSecondaryContainer,
    onSecondaryContainer = BookOnSecondaryContainer,
    tertiary = BookTertiary,
    onTertiary = BookOnTertiary,
    tertiaryContainer = BookTertiaryContainer,
    onTertiaryContainer = BookOnTertiaryContainer,
    background = BookBackground,
    onBackground = BookOnBackground,
    surface = BookSurface,
    onSurface = BookOnSurface,
    surfaceContainerLowest = BookBackground,
    surfaceContainerLow = BookSurfaceContainerLow,
    surfaceContainer = BookSurfaceContainer,
    surfaceContainerHigh = BookSurfaceContainerHigh,
    surfaceVariant = BookSurfaceContainerHigh,
    onSurfaceVariant = BookOnSurfaceVariant,
    outline = BookOutline,
    outlineVariant = BookOutlineVariant,
    error = BookError,
    onError = BookOnError,
    errorContainer = BookErrorContainer,
    onErrorContainer = BookOnErrorContainer,
    inverseSurface = BookInverseSurface,
    inverseOnSurface = BookInverseOnSurface,
    surfaceTint = BookPrimary
)

private val NightBlueColorScheme = darkColorScheme(
    primary = NightBluePrimary,
    onPrimary = NightBlueOnPrimary,
    primaryContainer = NightBluePrimaryContainer,
    onPrimaryContainer = NightBlueOnPrimaryContainer,
    secondary = NightBlueSecondary,
    onSecondary = NightBlueOnSecondary,
    secondaryContainer = NightBlueSecondaryContainer,
    onSecondaryContainer = NightBlueOnSecondaryContainer,
    tertiary = NightBlueTertiary,
    onTertiary = NightBlueOnTertiary,
    tertiaryContainer = NightBlueTertiaryContainer,
    onTertiaryContainer = NightBlueOnTertiaryContainer,
    background = NightBlueBackground,
    onBackground = NightBlueOnBackground,
    surface = NightBlueSurface,
    onSurface = NightBlueOnSurface,
    surfaceContainerLowest = NightBlueBackground,
    surfaceContainerLow = NightBlueSurfaceContainerLow,
    surfaceContainer = NightBlueSurfaceContainer,
    surfaceContainerHigh = NightBlueSurfaceContainerHigh,
    surfaceVariant = NightBlueSurfaceContainerHigh,
    onSurfaceVariant = NightBlueOnSurfaceVariant,
    outline = NightBlueOutline,
    outlineVariant = NightBlueOutlineVariant,
    error = NightBlueError,
    onError = NightBlueOnError,
    errorContainer = NightBlueErrorContainer,
    onErrorContainer = NightBlueOnErrorContainer,
    inverseSurface = NightBlueInverseSurface,
    inverseOnSurface = NightBlueInverseOnSurface,
    surfaceTint = NightBluePrimary
)

private val OledColorScheme = darkColorScheme(
    primary = OledPrimary,
    onPrimary = OledOnPrimary,
    primaryContainer = OledPrimaryContainer,
    onPrimaryContainer = OledOnPrimaryContainer,
    secondary = OledSecondary,
    onSecondary = OledOnSecondary,
    secondaryContainer = OledSecondaryContainer,
    onSecondaryContainer = OledOnSecondaryContainer,
    tertiary = OledTertiary,
    onTertiary = OledOnTertiary,
    tertiaryContainer = OledTertiaryContainer,
    onTertiaryContainer = OledOnTertiaryContainer,
    background = OledBackground,
    onBackground = OledOnBackground,
    surface = OledSurface,
    onSurface = OledOnSurface,
    surfaceContainerLowest = OledBackground,
    surfaceContainerLow = OledSurfaceContainerLow,
    surfaceContainer = OledSurfaceContainer,
    surfaceContainerHigh = OledSurfaceContainerHigh,
    surfaceVariant = OledSurfaceContainerHigh,
    onSurfaceVariant = OledOnSurfaceVariant,
    outline = OledOutline,
    outlineVariant = OledOutlineVariant,
    error = OledError,
    onError = OledOnError,
    errorContainer = OledErrorContainer,
    onErrorContainer = OledOnErrorContainer,
    inverseSurface = OledInverseSurface,
    inverseOnSurface = OledInverseOnSurface,
    surfaceTint = OledPrimary
)

private val ForestColorScheme = darkColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = ForestOnPrimaryContainer,
    secondary = ForestSecondary,
    onSecondary = ForestOnSecondary,
    secondaryContainer = ForestSecondaryContainer,
    onSecondaryContainer = ForestOnSecondaryContainer,
    tertiary = ForestTertiary,
    onTertiary = ForestOnTertiary,
    tertiaryContainer = ForestTertiaryContainer,
    onTertiaryContainer = ForestOnTertiaryContainer,
    background = ForestBackground,
    onBackground = ForestOnBackground,
    surface = ForestSurface,
    onSurface = ForestOnSurface,
    surfaceContainerLowest = ForestBackground,
    surfaceContainerLow = ForestSurfaceContainerLow,
    surfaceContainer = ForestSurfaceContainer,
    surfaceContainerHigh = ForestSurfaceContainerHigh,
    surfaceVariant = ForestSurfaceContainerHigh,
    onSurfaceVariant = ForestOnSurfaceVariant,
    outline = ForestOutline,
    outlineVariant = ForestOutlineVariant,
    error = ForestError,
    onError = ForestOnError,
    errorContainer = ForestErrorContainer,
    onErrorContainer = ForestOnErrorContainer,
    inverseSurface = ForestInverseSurface,
    inverseOnSurface = ForestInverseOnSurface,
    surfaceTint = ForestPrimary
)

private val WarmCreamColorScheme = lightColorScheme(
    primary = WarmCreamPrimary,
    onPrimary = WarmCreamOnPrimary,
    primaryContainer = WarmCreamPrimaryContainer,
    onPrimaryContainer = WarmCreamOnPrimaryContainer,
    secondary = WarmCreamSecondary,
    onSecondary = WarmCreamOnSecondary,
    secondaryContainer = WarmCreamSecondaryContainer,
    onSecondaryContainer = WarmCreamOnSecondaryContainer,
    tertiary = WarmCreamTertiary,
    onTertiary = WarmCreamOnTertiary,
    tertiaryContainer = WarmCreamTertiaryContainer,
    onTertiaryContainer = WarmCreamOnTertiaryContainer,
    background = WarmCreamBackground,
    onBackground = WarmCreamOnBackground,
    surface = WarmCreamSurface,
    onSurface = WarmCreamOnSurface,
    surfaceContainerLowest = WarmCreamBackground,
    surfaceContainerLow = WarmCreamSurfaceContainerLow,
    surfaceContainer = WarmCreamSurfaceContainer,
    surfaceContainerHigh = WarmCreamSurfaceContainerHigh,
    surfaceVariant = WarmCreamSurfaceContainerHigh,
    onSurfaceVariant = WarmCreamOnSurfaceVariant,
    outline = WarmCreamOutline,
    outlineVariant = WarmCreamOutlineVariant,
    error = WarmCreamError,
    onError = WarmCreamOnError,
    errorContainer = WarmCreamErrorContainer,
    onErrorContainer = WarmCreamOnErrorContainer,
    inverseSurface = WarmCreamInverseSurface,
    inverseOnSurface = WarmCreamInverseOnSurface,
    surfaceTint = WarmCreamPrimary
)

internal fun appColorScheme(theme: AppTheme, darkTheme: Boolean = false): ColorScheme =
    when (theme) {
        AppTheme.SYSTEM -> if (darkTheme) DarkColorScheme else LightColorScheme
        AppTheme.LIGHT -> LightColorScheme
        AppTheme.DARK -> DarkColorScheme
        AppTheme.SEPIA -> SepiaColorScheme
        AppTheme.BOOK -> BookColorScheme
        AppTheme.NIGHT_BLUE -> NightBlueColorScheme
        AppTheme.OLED -> OledColorScheme
        AppTheme.FOREST -> ForestColorScheme
        AppTheme.WARM_CREAM -> WarmCreamColorScheme
    }

@Composable
fun SpeedReaderTheme(
    theme: AppTheme = AppTheme.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (theme == AppTheme.SYSTEM && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        appColorScheme(theme, darkTheme)
    }
    // Check if the current color scheme is considered light or dark
    val isLight = when (theme) {
        AppTheme.LIGHT, AppTheme.SEPIA, AppTheme.BOOK, AppTheme.WARM_CREAM -> true
        AppTheme.DARK, AppTheme.NIGHT_BLUE, AppTheme.OLED, AppTheme.FOREST -> false
        AppTheme.SYSTEM -> !darkTheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = isLight
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = isLight
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
