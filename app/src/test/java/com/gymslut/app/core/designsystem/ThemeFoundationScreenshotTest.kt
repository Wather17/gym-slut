package com.gymslut.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pt-rBR-w390dp-h844dp-xhdpi")
class ThemeFoundationScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun foundationSpecimenDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                FoundationSpecimen("Cold Monochrome — Dark Obsidian")
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun foundationSpecimenLight() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                FoundationSpecimen("Cold Porcelain — Light")
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}

@Composable
private fun FoundationSpecimen(title: String) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val colors = GymSlutTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.onBackground
        )
        Text(
            text = "Ação rápida, precisão técnica e acentuação PT-BR: séries, repetições, configuração.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            ColorSwatch("Primary", colors.primary, colors.onPrimary, Modifier.weight(1f))
            ColorSwatch("Secondary", colors.secondary, colors.onSecondary, Modifier.weight(1f))
            ColorSwatch("Error", colors.error, colors.onError, Modifier.weight(1f))
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = colors.surface,
            border = BorderStroke(spacing.hairline, colors.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = "Geist Mono — Métricas Tabulares",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Text(
                    text = "01:30",
                    style = numeric.timerDisplay,
                    color = colors.primary
                )
                Text(
                    text = "122.5 kg × 10 • Volume 4.820 kg",
                    style = numeric.metricMedium,
                    color = colors.onSurface
                )
                Text(
                    text = "S1 • S2 • S3 • 4/12 séries",
                    style = numeric.metricSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .background(container, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content
        )
    }
}
