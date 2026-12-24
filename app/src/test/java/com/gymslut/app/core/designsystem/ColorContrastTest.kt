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
    fun darkColorSchemeExposesColdMonochromeBrandColorsInExpectedRoles() {
        assertEquals(Color(0xFF050608), GymSlutDarkColorScheme.background)
        assertEquals(Color(0xFF0E1116), GymSlutDarkColorScheme.surface)
        assertEquals(Color(0xFF090B0F), GymSlutDarkColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFF161B22), GymSlutDarkColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFF1F2630), GymSlutDarkColorScheme.surfaceContainerHighest)
        assertEquals(Color(0xFFF1F5F9), GymSlutDarkColorScheme.onBackground)
        assertEquals(Color(0xFFF1F5F9), GymSlutDarkColorScheme.onSurface)
        assertEquals(Color(0xFF8B95A5), GymSlutDarkColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF64748B), GymSlutDarkColorScheme.outline)
        assertEquals(Color(0xFF1F2630), GymSlutDarkColorScheme.outlineVariant)
        assertEquals(Color(0xFFFF1F7D), GymSlutDarkColorScheme.primary)
        assertEquals(Color(0xFF050608), GymSlutDarkColorScheme.onPrimary)
        assertEquals(Color(0xFF2E0818), GymSlutDarkColorScheme.primaryContainer)
        assertEquals(Color(0xFFFFD1E3), GymSlutDarkColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF64748B), GymSlutDarkColorScheme.secondary)
        assertEquals(Color(0xFFFFFFFF), GymSlutDarkColorScheme.onSecondary)
        assertEquals(Color(0xFF161B22), GymSlutDarkColorScheme.secondaryContainer)
        assertEquals(Color(0xFFCBD5E1), GymSlutDarkColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFFFF5C6C), GymSlutDarkColorScheme.error)
        assertEquals(Color(0xFF050608), GymSlutDarkColorScheme.onError)
        assertEquals(Color(0xFF3B0A12), GymSlutDarkColorScheme.errorContainer)
        assertEquals(Color(0xFFFFD9DD), GymSlutDarkColorScheme.onErrorContainer)
        assertEquals(Color.Transparent, GymSlutDarkColorScheme.surfaceTint)
    }

    @Test
    fun lightColorSchemeExposesColdPorcelainColorsInExpectedRoles() {
        assertEquals(Color(0xFFF6F8FA), GymSlutLightColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), GymSlutLightColorScheme.surface)
        assertEquals(Color(0xFF0B0E14), GymSlutLightColorScheme.onBackground)
        assertEquals(Color(0xFF0B0E14), GymSlutLightColorScheme.onSurface)
        assertEquals(Color(0xFF4E5868), GymSlutLightColorScheme.onSurfaceVariant)
        assertEquals(Color(0xFF64748B), GymSlutLightColorScheme.outline)
        assertEquals(Color(0xFFDCE2EA), GymSlutLightColorScheme.outlineVariant)
        assertEquals(Color(0xFFC8005B), GymSlutLightColorScheme.primary)
        assertEquals(Color(0xFFFFFFFF), GymSlutLightColorScheme.onPrimary)
        assertEquals(Color(0xFFFFE4F0), GymSlutLightColorScheme.primaryContainer)
        assertEquals(Color(0xFF69002D), GymSlutLightColorScheme.onPrimaryContainer)
        assertEquals(Color(0xFF475569), GymSlutLightColorScheme.secondary)
        assertEquals(Color(0xFFFFFFFF), GymSlutLightColorScheme.onSecondary)
        assertEquals(Color(0xFFEEF2F6), GymSlutLightColorScheme.secondaryContainer)
        assertEquals(Color(0xFF1E293B), GymSlutLightColorScheme.onSecondaryContainer)
        assertEquals(Color(0xFFC62839), GymSlutLightColorScheme.error)
        assertEquals(Color(0xFFFFFFFF), GymSlutLightColorScheme.onError)
        assertEquals(Color.Transparent, GymSlutLightColorScheme.surfaceTint)
    }

    @Test
    fun colorSchemesDoNotContainLegacyLimeOrVioletOrHotPink() {
        val forbidden = listOf(
            Color(0xFFC8FF3D), // verde-lima legado
            Color(0xFF8A3FFC), // Tech Violet legado
            Color(0xFFFF0A78)  // Hot Pink anterior
        )
        val allDark = listOf(
            GymSlutDarkColors.background,
            GymSlutDarkColors.surface,
            GymSlutDarkColors.primary,
            GymSlutDarkColors.primaryContainer,
            GymSlutDarkColors.secondary,
            GymSlutDarkColors.secondaryContainer,
            GymSlutDarkColors.error,
            GymSlutDarkColorScheme.primary,
            GymSlutDarkColorScheme.primaryContainer,
            GymSlutDarkColorScheme.secondary,
            GymSlutDarkColorScheme.tertiary
        )
        val allLight = listOf(
            GymSlutLightColors.background,
            GymSlutLightColors.surface,
            GymSlutLightColors.primary,
            GymSlutLightColors.primaryContainer,
            GymSlutLightColors.secondary,
            GymSlutLightColors.secondaryContainer,
            GymSlutLightColors.error,
            GymSlutLightColorScheme.primary,
            GymSlutLightColorScheme.primaryContainer,
            GymSlutLightColorScheme.secondary,
            GymSlutLightColorScheme.tertiary
        )
        (allDark + allLight).forEach { color ->
            forbidden.forEach { banned ->
                assertNotEquals("Cor legada proibida encontrada no tema: $banned", banned, color)
            }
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
