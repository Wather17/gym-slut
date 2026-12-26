package com.gymslut.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.gymslut.app.core.preferences.ThemeMode

/**
 * Tokens semânticos próprios do Gym Slut (Cold Monochrome + Razor Pink / Cold Porcelain + Razor Pink),
 * desacoplados do Material 3 e expostos via [GymSlutTheme.colors].
 */
@Immutable
data class GymSlutColorPalette(
    val isDark: Boolean,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val scrim: Color,
    val skeleton: Color
)

val GymSlutDarkColors = GymSlutColorPalette(
    isDark = true,
    background = GymSlutColors.DarkBackground,
    onBackground = GymSlutColors.DarkOnSurface,
    surface = GymSlutColors.DarkSurface,
    onSurface = GymSlutColors.DarkOnSurface,
    surfaceVariant = GymSlutColors.DarkSurfaceVariant,
    onSurfaceVariant = GymSlutColors.DarkOnSurfaceVariant,
    surfaceContainerLowest = GymSlutColors.DarkSurfaceContainerLowest,
    surfaceContainerLow = GymSlutColors.DarkSurfaceContainerLow,
    surfaceContainer = GymSlutColors.DarkSurfaceContainer,
    surfaceContainerHigh = GymSlutColors.DarkSurfaceContainerHigh,
    surfaceContainerHighest = GymSlutColors.DarkSurfaceContainerHighest,
    outline = GymSlutColors.DarkOutline,
    outlineVariant = GymSlutColors.DarkOutlineVariant,
    primary = GymSlutColors.DarkPrimary,
    onPrimary = GymSlutColors.DarkOnPrimary,
    primaryContainer = GymSlutColors.DarkPrimaryContainer,
    onPrimaryContainer = GymSlutColors.DarkOnPrimaryContainer,
    secondary = GymSlutColors.DarkSecondary,
    onSecondary = GymSlutColors.DarkOnSecondary,
    secondaryContainer = GymSlutColors.DarkSecondaryContainer,
    onSecondaryContainer = GymSlutColors.DarkOnSecondaryContainer,
    error = GymSlutColors.DarkError,
    onError = GymSlutColors.DarkOnError,
    errorContainer = GymSlutColors.DarkErrorContainer,
    onErrorContainer = GymSlutColors.DarkOnErrorContainer,
    scrim = GymSlutColors.Scrim,
    skeleton = GymSlutColors.DarkSurfaceContainerHigh
)

val GymSlutLightColors = GymSlutColorPalette(
    isDark = false,
    background = GymSlutColors.LightBackground,
    onBackground = GymSlutColors.LightOnSurface,
    surface = GymSlutColors.LightSurface,
    onSurface = GymSlutColors.LightOnSurface,
    surfaceVariant = GymSlutColors.LightSurfaceVariant,
    onSurfaceVariant = GymSlutColors.LightOnSurfaceVariant,
    surfaceContainerLowest = GymSlutColors.LightSurfaceContainerLowest,
    surfaceContainerLow = GymSlutColors.LightSurfaceContainerLow,
    surfaceContainer = GymSlutColors.LightSurfaceContainer,
    surfaceContainerHigh = GymSlutColors.LightSurfaceContainerHigh,
    surfaceContainerHighest = GymSlutColors.LightSurfaceContainerHighest,
    outline = GymSlutColors.LightOutline,
    outlineVariant = GymSlutColors.LightOutlineVariant,
    primary = GymSlutColors.LightPrimary,
    onPrimary = GymSlutColors.LightOnPrimary,
    primaryContainer = GymSlutColors.LightPrimaryContainer,
    onPrimaryContainer = GymSlutColors.LightOnPrimaryContainer,
    secondary = GymSlutColors.LightSecondary,
    onSecondary = GymSlutColors.LightOnSecondary,
    secondaryContainer = GymSlutColors.LightSecondaryContainer,
    onSecondaryContainer = GymSlutColors.LightOnSecondaryContainer,
    error = GymSlutColors.LightError,
    onError = GymSlutColors.LightOnError,
    errorContainer = GymSlutColors.LightErrorContainer,
    onErrorContainer = GymSlutColors.LightOnErrorContainer,
    scrim = GymSlutColors.Scrim,
    skeleton = GymSlutColors.LightSurfaceContainerHigh
)

internal val LocalGymSlutColors = staticCompositionLocalOf { GymSlutDarkColors }

private fun GymSlutColorPalette.toMaterialColorScheme(inversePrimary: Color, inverseSurface: Color, inverseOnSurface: Color): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = inversePrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onSecondaryContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = Color.Transparent,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = scrim,
            surfaceBright = surfaceContainerHighest,
            surfaceDim = background,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = inversePrimary,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = secondary,
            onTertiary = onSecondary,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onSecondaryContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = Color.Transparent,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = scrim,
            surfaceBright = surface,
            surfaceDim = surfaceContainerHighest,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest
        )
    }

val GymSlutDarkColorScheme = GymSlutDarkColors.toMaterialColorScheme(
    inversePrimary = GymSlutColors.LightPrimary,
    inverseSurface = GymSlutColors.IceWhite,
    inverseOnSurface = GymSlutColors.SlateSurface
)

val GymSlutLightColorScheme = GymSlutLightColors.toMaterialColorScheme(
    inversePrimary = GymSlutColors.RazorPink,
    inverseSurface = GymSlutColors.SlateSurface,
    inverseOnSurface = GymSlutColors.IceWhite
)

object GymSlutTheme {
    val colors: GymSlutColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalGymSlutColors.current

    val spacing: GymSlutSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalGymSlutSpacing.current

    val numericTypography: GymSlutNumericTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalGymSlutNumericTypography.current

    val shapes: androidx.compose.material3.Shapes
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.shapes

    val typography: androidx.compose.material3.Typography
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography
}

/**
 * Tema do Gym Slut com identidade Cold Monochrome + Razor Pink (Dark, padrão)
 * e Cold Porcelain + Razor Pink (Light).
 *
 * Expõe [GymSlutTheme.colors] via CompositionLocal e alimenta [MaterialTheme] como ponte
 * para controles nativos e telas ainda em migração.
 */
@Composable
fun GymSlutTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDarkTheme) GymSlutDarkColors else GymSlutLightColors
    val colorScheme = if (useDarkTheme) GymSlutDarkColorScheme else GymSlutLightColorScheme

    CompositionLocalProvider(
        LocalGymSlutColors provides palette,
        LocalGymSlutSpacing provides GymSlutSpacing(),
        LocalGymSlutNumericTypography provides GymSlutNumericTypography()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GymSlutTypography,
            shapes = GymSlutShapes,
            content = content
        )
    }
}
