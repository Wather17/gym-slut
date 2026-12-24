package com.gymslut.app.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Paleta oficial Cold Monochrome + Razor Pink do Gym Slut.
 *
 * Cinco cores-base de marca (Dark):
 * - Obsidian (#050608)
 * - Slate Surface (#0E1116)
 * - Ice White (#F1F5F9)
 * - Razor Pink (#FF1F7D)
 * - Slate Steel (#64748B)
 *
 * Demais valores são derivados neutros, containers de estado e exceções semânticas (erro)
 * calibrados para contraste WCAG AA nos modos escuro e claro (Cold Porcelain + Razor Pink).
 */
object GymSlutColors {
    // 5 cores-base de marca (Dark — Cold Monochrome + Razor Pink)
    val Obsidian = Color(0xFF050608)
    val SlateSurface = Color(0xFF0E1116)
    val IceWhite = Color(0xFFF1F5F9)
    val RazorPink = Color(0xFFFF1F7D)
    val SlateSteel = Color(0xFF64748B)

    // Derivados Dark (Cold Monochrome)
    val DarkBackground = Obsidian
    val DarkSurface = SlateSurface
    val DarkSurfaceContainerLowest = Obsidian
    val DarkSurfaceContainerLow = Color(0xFF090B0F)
    val DarkSurfaceContainer = SlateSurface
    val DarkSurfaceContainerHigh = Color(0xFF161B22)
    val DarkSurfaceContainerHighest = Color(0xFF1F2630)
    val DarkSurfaceVariant = Color(0xFF161B22)
    val DarkOnSurface = IceWhite
    val DarkOnSurfaceVariant = Color(0xFF8B95A5)
    val DarkOutline = SlateSteel
    val DarkOutlineVariant = Color(0xFF1F2630)

    val DarkPrimary = RazorPink
    val DarkOnPrimary = Obsidian
    val DarkPrimaryContainer = Color(0xFF2E0818)
    val DarkOnPrimaryContainer = Color(0xFFFFD1E3)

    val DarkSecondary = SlateSteel
    val DarkOnSecondary = Color(0xFFFFFFFF)
    val DarkSecondaryContainer = Color(0xFF161B22)
    val DarkOnSecondaryContainer = Color(0xFFCBD5E1)

    val DarkError = Color(0xFFFF5C6C)
    val DarkOnError = Obsidian
    val DarkErrorContainer = Color(0xFF3B0A12)
    val DarkOnErrorContainer = Color(0xFFFFD9DD)

    // Derivados Light (Cold Porcelain + Razor Pink)
    val LightBackground = Color(0xFFF6F8FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
    val LightSurfaceContainerLow = Color(0xFFF1F4F8)
    val LightSurfaceContainer = Color(0xFFEEF2F6)
    val LightSurfaceContainerHigh = Color(0xFFE5EAF0)
    val LightSurfaceContainerHighest = Color(0xFFDCE2EA)
    val LightSurfaceVariant = Color(0xFFEEF2F6)
    val LightOnSurface = Color(0xFF0B0E14)
    val LightOnSurfaceVariant = Color(0xFF4E5868)
    val LightOutline = SlateSteel
    val LightOutlineVariant = Color(0xFFDCE2EA)

    val LightPrimary = Color(0xFFC8005B)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightPrimaryContainer = Color(0xFFFFE4F0)
    val LightOnPrimaryContainer = Color(0xFF69002D)

    val LightSecondary = Color(0xFF475569)
    val LightOnSecondary = Color(0xFFFFFFFF)
    val LightSecondaryContainer = Color(0xFFEEF2F6)
    val LightOnSecondaryContainer = Color(0xFF1E293B)

    val LightError = Color(0xFFC62839)
    val LightOnError = Color(0xFFFFFFFF)
    val LightErrorContainer = Color(0xFFFDE7EA)
    val LightOnErrorContainer = Color(0xFF5C0A14)

    val PureWhite = Color(0xFFFFFFFF)
    val Scrim = Color(0x99000000)
}
