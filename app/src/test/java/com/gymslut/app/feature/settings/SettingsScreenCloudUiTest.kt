package com.gymslut.app.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudBackupStatus
import com.gymslut.app.core.cloud.CloudSyncStatus
import com.gymslut.app.core.cloud.RemoteBackupObject
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.repository.PreparedBackupSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsScreenCloudUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun restoreConfirmationExplainsWhenAppPreferencesAreIncluded() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                SettingsScreenContent(
                    state = SettingsUiState(
                        pendingRestore = PreparedBackupSummary(
                            schemaVersion = 16,
                            isLegacyJson = false,
                            equipmentCount = 1,
                            exerciseCount = 2,
                            planCount = 3,
                            sessionCount = 4,
                            customPhotoCount = 0,
                            includesUserPreferences = true,
                            bodyWeightCount = 5,
                            waistMeasurementCount = 6,
                            foodItemCount = 7,
                            mealPlanCount = 8
                        )
                    ),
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

        composeRule.onNodeWithText(
            "O tema, as preferências de treino e as políticas de backup na nuvem também serão restaurados.",
            substring = true
        ).assertIsDisplayed()
        composeRule.onNodeWithText("8 plano(s) alimentar(es) e 7 alimento(s)", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("5 pesagem(ns) e 6 medida(s) de cintura", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun settingsScreen_switchesThemeAndTriggersCloudToggles() {
        var selectedTheme: ThemeMode? = null
        var autoBackupSet: Boolean? = null
        var wifiOnlySet: Boolean? = null
        var retentionSet: Int? = null
        var notificationControlSet: Boolean? = null
        var telemetryCollectionSet: Boolean? = null
        var includeTelemetrySet: Boolean? = null
        var telemetryCsvRequested = false
        var telemetryJsonRequested = false
        var state by mutableStateOf(
            SettingsUiState(
                themeMode = ThemeMode.DARK,
                cloudBackup = CloudBackupUiState(
                    isConfigured = true,
                    bucketName = "gymslut-backups",
                    settings = CloudBackupSettings(autoBackupEnabled = true, wifiOnly = true, retentionCount = 5),
                    status = CloudBackupStatus(lastStatus = CloudSyncStatus.SUCCESS)
                )
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = state.themeMode) {
                SettingsScreenContent(
                    state = state,
                    onSelectThemeMode = {
                        selectedTheme = it
                        state = state.copy(themeMode = it)
                    },
                    onSetKeepScreenOn = {},
                    onSetHapticFeedbackEnabled = {},
                    onSetAutoStartRestTimer = {},
                    onSetRestTimerVibrationEnabled = {},
                    onSetWorkoutNotificationControlEnabled = { notificationControlSet = it },
                    onSetTelemetryCollectionEnabled = { telemetryCollectionSet = it },
                    onSetIncludeTelemetryInBackup = { includeTelemetrySet = it },
                    onExportTelemetryCsvClick = { telemetryCsvRequested = true },
                    onExportTelemetryJsonClick = { telemetryJsonRequested = true },
                    onExportBackupClick = {},
                    onRestoreBackupClick = {},
                    onConfirmRestore = {},
                    onCancelRestore = {},
                    onClearFeedback = {},
                    onSetAutoBackupEnabled = { autoBackupSet = it },
                    onSetWifiOnly = { wifiOnlySet = it },
                    onSetRetentionCount = { retentionSet = it }
                )
            }
        }

        composeRule.onNodeWithText("Claro").performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithText("Backup automático").performScrollTo().performClick()
        assertEquals(false, autoBackupSet)

        composeRule.onNodeWithText("Somente no Wi-Fi").performScrollTo().performClick()
        assertEquals(false, wifiOnlySet)

        composeRule.onNodeWithText("Controle na barra de notificações").performScrollTo().performClick()
        assertEquals(false, notificationControlSet)

        composeRule.onNodeWithText("Coletar telemetria de uso").performScrollTo().performClick()
        assertEquals(false, telemetryCollectionSet)

        composeRule.onNodeWithText("Incluir telemetria nos backups").performScrollTo().performClick()
        assertEquals(false, includeTelemetrySet)

        composeRule.onNodeWithText("Exportar telemetria (CSV)").performScrollTo().performClick()
        composeRule.onNodeWithText("Exportar telemetria (JSON)").performScrollTo().performClick()
        assertTrue(telemetryCsvRequested)
        assertTrue(telemetryJsonRequested)

        composeRule.onNodeWithText("10").performScrollTo().performClick()
        assertEquals(10, retentionSet)
    }

    @Test
    fun cloudBackupConfigDialog_validatesSavesAndConfirmsDisconnect() {
        var savedArgs: List<String>? = null
        var disconnected = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                CloudBackupConfigDialog(
                    state = CloudBackupUiState(
                        isConfigured = true,
                        accountId = "acc123",
                        bucketName = "gymslut-bucket",
                        keyPrefix = "gymslut/",
                        accessKeyId = "AK123",
                        hasSavedSecretKey = true
                    ),
                    onDismiss = {},
                    onTestAndSave = { acc, bucket, ak, sk, prefix ->
                        savedArgs = listOf(acc, bucket, ak, sk, prefix)
                    },
                    onDisconnect = { disconnected = true }
                )
            }
        }

        composeRule.onNodeWithText("Testar e salvar").performClick()
        assertEquals(listOf("acc123", "gymslut-bucket", "AK123", "", "gymslut/"), savedArgs)

        composeRule.onNodeWithText("Desconectar").performScrollTo().performClick()
        composeRule.onNodeWithText("Desconectar Cloudflare R2").assertIsDisplayed()
        composeRule.onAllNodesWithText("Desconectar").onLast().performClick()
        assertTrue(disconnected)
    }

    @Test
    fun cloudBackupConfigDialog_disablesButtonsWhileTestingConnection() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                CloudBackupConfigDialog(
                    state = CloudBackupUiState(isTestingConnection = true),
                    onDismiss = {},
                    onTestAndSave = { _, _, _, _, _ -> },
                    onDisconnect = {}
                )
            }
        }

        composeRule.onNodeWithText("Testar e salvar").assertDoesNotExist()
        composeRule.onNodeWithText("Cancelar").assertIsNotEnabled()
    }

    @Test
    fun cloudRestoreListDialog_handlesErrorRetryAndSelection() {
        var retried = false
        var selectedKey: String? = null
        var state by mutableStateOf(
            CloudBackupUiState(
                showRestoreListDialog = true,
                remoteBackupsError = "Falha de rede"
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                CloudRestoreListDialog(
                    state = state,
                    onDismiss = {},
                    onSelectBackup = { selectedKey = it },
                    onRetryList = {
                        retried = true
                        state = state.copy(
                            remoteBackupsError = null,
                            remoteBackups = listOf(
                                RemoteBackupObject("gymslut/backup-1.zip", 1_733_000_000_000L, 4096L)
                            )
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithText("Falha de rede").assertIsDisplayed()
        composeRule.onNodeWithText("Tentar novamente").performClick()
        assertTrue(retried)

        composeRule.onNodeWithText("backup-1.zip", substring = true).assertIsDisplayed().performClick()
        assertEquals("gymslut/backup-1.zip", selectedKey)
    }

    @Test
    fun preferenceSwitchRow_exposesSingleSwitchSemanticsNode() {
        var checked by mutableStateOf(false)
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                PreferenceSwitchRow(
                    title = "Manter tela ligada",
                    subtitle = "Evita desligar durante o treino.",
                    checked = checked,
                    onCheckedChange = { checked = it }
                )
            }
        }

        val switchNodes = composeRule.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.Switch
            )
        )
        assertEquals(1, switchNodes.fetchSemanticsNodes().size)
        val node = switchNodes[0]
        assertEquals(
            androidx.compose.ui.state.ToggleableState.Off,
            node.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState]
        )
        node.performClick()
        composeRule.waitForIdle()
        assertTrue(checked)
        assertEquals(
            androidx.compose.ui.state.ToggleableState.On,
            node.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState]
        )
    }
}
