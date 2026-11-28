package com.gymslut.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.gymslut.app.core.designsystem.components.GymSlutBottomBar
import com.gymslut.app.core.designsystem.components.GymSlutBottomNavItem
import com.gymslut.app.core.designsystem.components.GymSlutComponentShowcase
import com.gymslut.app.core.designsystem.components.GymSlutTopBar
import com.gymslut.app.core.navigation.AppDestination
import com.gymslut.app.core.navigation.BottomNavTabs
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
class ComponentsScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun componentShowcaseDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                GymSlutComponentShowcase()
            }
        }
        composeRule.onNodeWithText("Iniciar").assertIsEnabled().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Desabilitado").assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Secundário").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Descartar").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Informe um valor maior que zero").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun componentShowcaseLight() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                GymSlutComponentShowcase()
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun navigationShellDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ShellPreviewScaffold(activeRoute = AppDestination.Today.route)
            }
        }
        composeRule.onAllNodesWithText("Hoje").assertCountEquals(2)
        composeRule.onNodeWithText("Planos").assertIsDisplayed()
        composeRule.onNodeWithText("Catálogo").assertIsDisplayed()
        composeRule.onNodeWithText("Histórico").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun navigationShellLight() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ShellPreviewScaffold(activeRoute = AppDestination.Plans.route)
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}

@Composable
private fun ShellPreviewScaffold(activeRoute: String) {
    val labels = mapOf(
        AppDestination.Today.route to "Hoje",
        AppDestination.Plans.route to "Planos",
        AppDestination.Catalog.route to "Catálogo",
        AppDestination.History.route to "Histórico"
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GymSlutTopBar(
                title = {
                    Text(
                        text = labels[activeRoute] ?: "Gym Slut",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                showBackButton = false,
                backContentDescription = "Voltar",
                onBackClick = {},
                showSettingsAction = true,
                settingsContentDescription = "Configurações",
                onSettingsClick = {}
            )
        },
        bottomBar = {
            GymSlutBottomBar(
                items = BottomNavTabs.map { tab ->
                    GymSlutBottomNavItem(
                        route = tab.destination.route,
                        label = labels[tab.destination.route] ?: "",
                        icon = tab.icon,
                        selected = tab.destination.route == activeRoute,
                        onClick = {}
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Conteúdo da aba ${labels[activeRoute]}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
