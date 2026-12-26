package com.gymslut.app.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h2400dp-xxhdpi")
class SettingsHierarchyRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsScreen_ordersSectionsAndUpdatesAboutFooter_ptBr() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                SettingsScreenContent(
                    state = SettingsUiState(themeMode = ThemeMode.DARK),
                    onSelectThemeMode = {},
                    onSetKeepScreenOn = {},
                    onSetHapticFeedbackEnabled = {},
                    onSetAutoStartRestTimer = {},
                    onSetRestTimerVibrationEnabled = {},
                    onExportBackupClick = {},
                    onRestoreBackupClick = {},
                    onConfirmRestore = {},
                    onCancelRestore = {},
                    onClearFeedback = {}
                )
            }
        }

        val appearance = composeRule.onNodeWithText("Aparência").assertIsDisplayed().getUnclippedBoundsInRoot()
        val language = composeRule.onNodeWithText("Idioma").assertIsDisplayed().getUnclippedBoundsInRoot()
        val workout = composeRule.onNodeWithText("Treino e descanso").assertIsDisplayed().getUnclippedBoundsInRoot()
        val reminders = composeRule.onNodeWithText("Lembretes de medidas corporais").assertIsDisplayed().getUnclippedBoundsInRoot()
        val gamification = composeRule.onNodeWithText("Gamificação", substring = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val health = composeRule.onNodeWithText("Saúde (Health Connect)").assertIsDisplayed().getUnclippedBoundsInRoot()
        val localBackup = composeRule.onNodeWithText("Backup de dados").assertIsDisplayed().getUnclippedBoundsInRoot()
        val cloudBackup = composeRule.onNodeWithText("Backup na Nuvem (Cloudflare R2)").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val telemetry = composeRule.onNodeWithText("Telemetria de uso").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val about = composeRule.onNodeWithText("Sobre").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("Local-first • sync R2 opcional • MIT License")
            .performScrollTo()
            .assertIsDisplayed()

        assertTrue("Appearance < Language", appearance.top < language.top)
        assertTrue("Language < Workout", language.top < workout.top)
        assertTrue("Workout < Reminders", workout.top < reminders.top)
        assertTrue("Reminders < Gamification", reminders.top < gamification.top)
        assertTrue("Gamification < Health Connect", gamification.top < health.top)
        assertTrue("Health Connect < Local Backup", health.top < localBackup.top)
        assertTrue("Local Backup < Cloud Backup", localBackup.top < cloudBackup.top)
        assertTrue("Cloud Backup < Telemetry", cloudBackup.top < telemetry.top)
        assertTrue("Telemetry < About", telemetry.top < about.top)
    }

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w384dp-h2400dp-xxhdpi")
    fun settingsScreen_aboutFooter_en() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                SettingsScreenContent(
                    state = SettingsUiState(themeMode = ThemeMode.DARK),
                    onSelectThemeMode = {},
                    onSetKeepScreenOn = {},
                    onSetHapticFeedbackEnabled = {},
                    onSetAutoStartRestTimer = {},
                    onSetRestTimerVibrationEnabled = {},
                    onExportBackupClick = {},
                    onRestoreBackupClick = {},
                    onConfirmRestore = {},
                    onCancelRestore = {},
                    onClearFeedback = {}
                )
            }
        }

        composeRule.onNodeWithText("Local-first • optional R2 sync • MIT License")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
