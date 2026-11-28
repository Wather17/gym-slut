package com.gymslut.app.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ColorContrastTest {

    @Test
    fun darkColorSchemeExposesFiveBrandColorsInExpectedRoles() {
        assertEquals(Color(0xFF000000), GymSlutDarkColorScheme.background)
        assertEquals(Color(0xFF121212), GymSlutDarkColorScheme.surface)
        assertEquals(Color(0xFFF5F2F4), GymSlutDarkColorScheme.onBackground)
        assertEquals(Color(0xFFF5F2F4), GymSlutDarkColorScheme.onSurface)
        assertEquals(Color(0xFFFF0A78), GymSlutDarkColorScheme.primary)
        assertEquals(Color(0xFF000000), GymSlutDarkColorScheme.onPrimary)
        assertEquals(Color(0xFF8A3FFC), GymSlutDarkColorScheme.secondary)
        assertEquals(Color.Transparent, GymSlutDarkColorScheme.surfaceTint)
    }

    @Test
    fun colorSchemesDoNotContainLegacyLimeAccent() {
        val legacyLime = Color(0xFFC8FF3D)
        val allDark = listOf(
            GymSlutDarkColorScheme.primary,
            GymSlutDarkColorScheme.primaryContainer,
            GymSlutDarkColorScheme.secondary,
            GymSlutDarkColorScheme.tertiary
        )
        val allLight = listOf(
            GymSlutLightColorScheme.primary,
            GymSlutLightColorScheme.primaryContainer,
            GymSlutLightColorScheme.secondary,
            GymSlutLightColorScheme.tertiary
        )
        (allDark + allLight).forEach { color ->
            assertNotEquals("Cor verde-lima legada não deve permanecer", legacyLime, color)
        }
    }

    @Test
    fun darkThemeMeetsWcagAaContrastRequirements() {
        val scheme = GymSlutDarkColorScheme
        assertContrastAtLeast("dark onBackground/background", scheme.onBackground, scheme.background, 4.5)
        assertContrastAtLeast("dark onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
        assertContrastAtLeast("dark onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
        assertContrastAtLeast("dark onSurfaceVariant/background", scheme.onSurfaceVariant, scheme.background, 4.5)
        assertContrastAtLeast("dark onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
        assertContrastAtLeast("dark primary/background", scheme.primary, scheme.background, 4.5)
        assertContrastAtLeast("dark primary/surface", scheme.primary, scheme.surface, 4.5)
        assertContrastAtLeast("dark onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
        assertContrastAtLeast("dark onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
        assertContrastAtLeast("dark secondary/background (UI/large)", scheme.secondary, scheme.background, 3.0)
        assertContrastAtLeast("dark secondary/surface (UI/large)", scheme.secondary, scheme.surface, 3.0)
        assertContrastAtLeast("dark onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
        assertContrastAtLeast("dark onError/error", scheme.onError, scheme.error, 4.5)
        assertContrastAtLeast("dark error/surface", scheme.error, scheme.surface, 4.5)
        assertContrastAtLeast("dark onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
        assertContrastAtLeast("dark outline/surface (UI)", scheme.outline, scheme.surface, 3.0)
    }

    @Test
    fun lightThemeMeetsWcagAaContrastRequirements() {
        val scheme = GymSlutLightColorScheme
        assertContrastAtLeast("light onBackground/background", scheme.onBackground, scheme.background, 4.5)
        assertContrastAtLeast("light onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
        assertContrastAtLeast("light onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
        assertContrastAtLeast("light onSurfaceVariant/background", scheme.onSurfaceVariant, scheme.background, 4.5)
        assertContrastAtLeast("light onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
        assertContrastAtLeast("light primary/surface", scheme.primary, scheme.surface, 4.5)
        assertContrastAtLeast("light onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
        assertContrastAtLeast("light onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
        assertContrastAtLeast("light secondary/surface", scheme.secondary, scheme.surface, 4.5)
        assertContrastAtLeast("light onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
        assertContrastAtLeast("light onError/error", scheme.onError, scheme.error, 4.5)
        assertContrastAtLeast("light error/surface", scheme.error, scheme.surface, 4.5)
        assertContrastAtLeast("light onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer, 4.5)
        assertContrastAtLeast("light outline/surface (UI)", scheme.outline, scheme.surface, 3.0)
    }

    @Test
    fun typographyDefinesGeistSansAcrossAllMaterialSlotsAndTabularGeistMono() {
        val allStyles = listOf(
            GymSlutTypography.displayLarge,
            GymSlutTypography.displayMedium,
            GymSlutTypography.displaySmall,
            GymSlutTypography.headlineLarge,
            GymSlutTypography.headlineMedium,
            GymSlutTypography.headlineSmall,
            GymSlutTypography.titleLarge,
            GymSlutTypography.titleMedium,
            GymSlutTypography.titleSmall,
            GymSlutTypography.bodyLarge,
            GymSlutTypography.bodyMedium,
            GymSlutTypography.bodySmall,
            GymSlutTypography.labelLarge,
            GymSlutTypography.labelMedium,
            GymSlutTypography.labelSmall
        )
        allStyles.forEach { style ->
            assertEquals(GeistSansFontFamily, style.fontFamily)
            assertTrue("Tamanho de fonte deve ser positivo em sp", style.fontSize.value > 0f)
        }

        val numeric = GymSlutNumericTypography()
        listOf(
            numeric.timerDisplay,
            numeric.metricLarge,
            numeric.metricMedium,
            numeric.metricSmall
        ).forEach { style ->
            assertEquals(GeistMonoFontFamily, style.fontFamily)
            assertEquals("tnum", style.fontFeatureSettings)
        }
    }

    private fun assertContrastAtLeast(label: String, foreground: Color, background: Color, minRatio: Double) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$label falhou WCAG AA: contraste ${"%.2f".format(ratio)}:1 < mínimo ${"%.1f".format(minRatio)}:1",
            ratio >= minRatio
        )
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val b = linearize(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double {
        return if (channel <= 0.03928) {
            channel / 12.92
        } else {
            ((channel + 0.055) / 1.055).pow(2.4)
        }
    }
}
