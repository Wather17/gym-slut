package com.gymslut.app.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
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
class BrandAssetsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun brandSheetDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                BrandAssetsSheet()
            }
        }
        composeRule.onNodeWithContentDescription("Gym Slut").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun brandSheetLight() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                BrandAssetsSheet()
            }
        }
        composeRule.onNodeWithContentDescription("Gym Slut").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }
}

@Composable
private fun BrandAssetsSheet() {
    val spacing = GymSlutTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        Text(
            text = "Identidade de Marca",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
                .padding(spacing.xl),
            contentAlignment = Alignment.Center
        ) {
            GymSlutWordmark(fontSize = 36.sp)
        }

        Text(
            text = "Máscaras do Launcher (48–64 dp) e Monochrome",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LauncherMaskSample("Círculo", CircleShape, Color(0xFF050608), R.drawable.ic_launcher_foreground, null)
            LauncherMaskSample("Arredond.", RoundedCornerShape(16.dp), Color(0xFF050608), R.drawable.ic_launcher_foreground, null)
            LauncherMaskSample("Quadrado", RectangleShape, Color(0xFF050608), R.drawable.ic_launcher_foreground, null)
            LauncherMaskSample(
                "Themed",
                CircleShape,
                Color(0xFF161B22),
                R.drawable.ic_launcher_monochrome,
                ColorFilter.tint(Color(0xFFCBD5E1))
            )
        }

        Text(
            text = "Splash Screen Obsidian (#050608)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF050608), MaterialTheme.shapes.medium)
                .padding(vertical = 40.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "Splash icon",
                modifier = Modifier.size(120.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun LauncherMaskSample(
    label: String,
    shape: Shape,
    background: Color,
    drawableRes: Int,
    colorFilter: ColorFilter?
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(shape)
                .background(background),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = label,
                modifier = Modifier.size(96.dp),
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
