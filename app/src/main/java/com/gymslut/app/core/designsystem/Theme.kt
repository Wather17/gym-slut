package com.gymslut.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.gymslut.app.core.preferences.ThemeMode

val GymSlutDarkColorScheme = darkColorScheme(
    primary = GymSlutColors.HotPink,
    onPrimary = GymSlutColors.AmoledBlack,
    primaryContainer = GymSlutColors.DarkPrimaryContainer,
    onPrimaryContainer = GymSlutColors.DarkOnPrimaryContainer,
    inversePrimary = GymSlutColors.LightPrimary,
    secondary = GymSlutColors.TechViolet,
    onSecondary = GymSlutColors.PureWhite,
    secondaryContainer = GymSlutColors.DarkSecondaryContainer,
    onSecondaryContainer = GymSlutColors.DarkOnSecondaryContainer,
    tertiary = GymSlutColors.TechViolet,
    onTertiary = GymSlutColors.PureWhite,
    tertiaryContainer = GymSlutColors.DarkSecondaryContainer,
    onTertiaryContainer = GymSlutColors.DarkOnSecondaryContainer,
    background = GymSlutColors.AmoledBlack,
    onBackground = GymSlutColors.OffWhite,
    surface = GymSlutColors.Charcoal,
    onSurface = GymSlutColors.OffWhite,
    surfaceVariant = GymSlutColors.DarkSurfaceVariant,
    onSurfaceVariant = GymSlutColors.DarkOnSurfaceVariant,
    surfaceTint = Color.Transparent,
    inverseSurface = GymSlutColors.OffWhite,
    inverseOnSurface = GymSlutColors.Charcoal,
    error = GymSlutColors.DarkError,
    onError = GymSlutColors.DarkOnError,
    errorContainer = GymSlutColors.DarkErrorContainer,
    onErrorContainer = GymSlutColors.DarkOnErrorContainer,
    outline = GymSlutColors.DarkOutline,
    outlineVariant = GymSlutColors.DarkOutlineVariant,
    scrim = GymSlutColors.Scrim,
    surfaceBright = GymSlutColors.DarkSurfaceContainerHighest,
    surfaceDim = GymSlutColors.AmoledBlack,
    surfaceContainerLowest = GymSlutColors.DarkSurfaceContainerLowest,
    surfaceContainerLow = GymSlutColors.DarkSurfaceContainerLow,
    surfaceContainer = GymSlutColors.DarkSurfaceContainer,
    surfaceContainerHigh = GymSlutColors.DarkSurfaceContainerHigh,
    surfaceContainerHighest = GymSlutColors.DarkSurfaceContainerHighest
)

val GymSlutLightColorScheme = lightColorScheme(
    primary = GymSlutColors.LightPrimary,
    onPrimary = GymSlutColors.LightOnPrimary,
    primaryContainer = GymSlutColors.LightPrimaryContainer,
    onPrimaryContainer = GymSlutColors.LightOnPrimaryContainer,
    inversePrimary = GymSlutColors.HotPink,
    secondary = GymSlutColors.LightSecondary,
    onSecondary = GymSlutColors.LightOnSecondary,
    secondaryContainer = GymSlutColors.LightSecondaryContainer,
    onSecondaryContainer = GymSlutColors.LightOnSecondaryContainer,
    tertiary = GymSlutColors.LightSecondary,
    onTertiary = GymSlutColors.LightOnSecondary,
    tertiaryContainer = GymSlutColors.LightSecondaryContainer,
    onTertiaryContainer = GymSlutColors.LightOnSecondaryContainer,
    background = GymSlutColors.LightBackground,
    onBackground = GymSlutColors.LightOnSurface,
    surface = GymSlutColors.LightSurface,
    onSurface = GymSlutColors.LightOnSurface,
    surfaceVariant = GymSlutColors.LightSurfaceVariant,
    onSurfaceVariant = GymSlutColors.LightOnSurfaceVariant,
    surfaceTint = Color.Transparent,
    inverseSurface = GymSlutColors.Charcoal,
    inverseOnSurface = GymSlutColors.OffWhite,
    error = GymSlutColors.LightError,
    onError = GymSlutColors.LightOnError,
    errorContainer = GymSlutColors.LightErrorContainer,
    onErrorContainer = GymSlutColors.LightOnErrorContainer,
    outline = GymSlutColors.LightOutline,
    outlineVariant = GymSlutColors.LightOutlineVariant,
    scrim = GymSlutColors.Scrim,
    surfaceBright = GymSlutColors.LightSurface,
    surfaceDim = GymSlutColors.LightSurfaceContainerHighest,
    surfaceContainerLowest = GymSlutColors.LightSurfaceContainerLowest,
    surfaceContainerLow = GymSlutColors.LightSurfaceContainerLow,
    surfaceContainer = GymSlutColors.LightSurfaceContainer,
    surfaceContainerHigh = GymSlutColors.LightSurfaceContainerHigh,
    surfaceContainerHighest = GymSlutColors.LightSurfaceContainerHighest
)

object GymSlutTheme {
    val spacing: GymSlutSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalGymSlutSpacing.current

    val numericTypography: GymSlutNumericTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalGymSlutNumericTypography.current
}

/**
 * Tema Material 3 do Gym Slut com identidade Industrial Neon.
 * Suporta modo Escuro AMOLED (padrão), Claro e Sistema, sem dynamic color.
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

    CompositionLocalProvider(
        LocalGymSlutSpacing provides GymSlutSpacing(),
        LocalGymSlutNumericTypography provides GymSlutNumericTypography()
    ) {
        MaterialTheme(
            colorScheme = if (useDarkTheme) GymSlutDarkColorScheme else GymSlutLightColorScheme,
            typography = GymSlutTypography,
            shapes = GymSlutShapes,
            content = content
        )
    }
}
