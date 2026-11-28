package com.gymslut.app.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Paleta oficial Industrial Neon do Gym Slut.
 *
 * Cinco cores-base de marca:
 * - AMOLED Black (#000000)
 * - Charcoal (#121212)
 * - Off-white (#F5F2F4)
 * - Hot Pink (#FF0A78)
 * - Tech Violet (#8A3FFC)
 *
 * Demais valores são derivados neutros, containers de estado e exceções semânticas (erro)
 * calibrados para contraste WCAG AA nos modos escuro e claro.
 */
object GymSlutColors {
    // 5 cores-base de marca
    val AmoledBlack = Color(0xFF000000)
    val Charcoal = Color(0xFF121212)
    val OffWhite = Color(0xFFF5F2F4)
    val HotPink = Color(0xFFFF0A78)
    val TechViolet = Color(0xFF8A3FFC)

    // Derivados Dark (AMOLED)
    val DarkSurfaceContainerLowest = AmoledBlack
    val DarkSurfaceContainerLow = Color(0xFF0B0B0C)
    val DarkSurfaceContainer = Charcoal
    val DarkSurfaceContainerHigh = Color(0xFF1A1A1C)
    val DarkSurfaceContainerHighest = Color(0xFF242427)
    val DarkSurfaceVariant = Color(0xFF1C1C1E)
    val DarkOnSurfaceVariant = Color(0xFFA39DA1)
    val DarkOutline = Color(0xFF7A7478)
    val DarkOutlineVariant = Color(0xFF262426)

    val DarkPrimaryContainer = Color(0xFF3D041E)
    val DarkOnPrimaryContainer = Color(0xFFFFD6E7)
    val DarkSecondaryContainer = Color(0xFF241440)
    val DarkOnSecondaryContainer = Color(0xFFE5D4FF)

    val DarkError = Color(0xFFFF5C6C)
    val DarkOnError = AmoledBlack
    val DarkErrorContainer = Color(0xFF400B12)
    val DarkOnErrorContainer = Color(0xFFFFD9DD)

    // Derivados Light (mesma marca, contraste AA calibrado)
    val LightBackground = Color(0xFFFAFAFA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
    val LightSurfaceContainerLow = Color(0xFFF7F6F7)
    val LightSurfaceContainer = Color(0xFFF2F0F2)
    val LightSurfaceContainerHigh = Color(0xFFEAE7EA)
    val LightSurfaceContainerHighest = Color(0xFFE2DEE2)
    val LightSurfaceVariant = Color(0xFFF0EEF0)
    val LightOnSurface = Color(0xFF121012)
    val LightOnSurfaceVariant = Color(0xFF575256)
    val LightOutline = Color(0xFF756E73)
    val LightOutlineVariant = Color(0xFFE4E0E3)

    val LightPrimary = Color(0xFFC8005B)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFFFE4F0)
    val LightOnPrimaryContainer = Color(0xFF69002D)

    val LightSecondary = Color(0xFF6929C4)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFEFE6FF)
    val LightOnSecondaryContainer = Color(0xFF2E0F66)

    val LightError = Color(0xFFC62839)
    val LightOnError = Color(0xFFFFFFFF)
    val LightErrorContainer = Color(0xFFFDE7EA)
    val LightOnErrorContainer = Color(0xFF5C0A14)

    val PureWhite = Color(0xFFFFFFFF)
    val Scrim = Color(0x99000000)
}
