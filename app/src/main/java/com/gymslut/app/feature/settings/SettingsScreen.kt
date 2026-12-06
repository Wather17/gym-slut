package com.gymslut.app.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.BuildConfig
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
import com.gymslut.app.core.preferences.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsScreen(
    showDebugTools: Boolean = false,
    onOpenDebugTools: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        viewModel.exportBackupToZip(out)
                    } ?: throw IllegalStateException("Fluxo de saída indisponível.")
                }
                viewModel.reportExportCompleted(success = true)
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = "Erro ao gravar arquivo: ${e.message ?: "erro"}"
                )
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                val inputStream = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                } ?: throw IllegalStateException("Fluxo de entrada indisponível.")
                viewModel.prepareRestore(inputStream)
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = "Não foi possível ler o arquivo selecionado."
                )
            }
        }
    }

    SettingsScreenContent(
        state = state,
        onSelectThemeMode = viewModel::selectThemeMode,
        onSetKeepScreenOn = viewModel::setKeepScreenOn,
        onSetHapticFeedbackEnabled = viewModel::setHapticFeedbackEnabled,
        onSetAutoStartRestTimer = viewModel::setAutoStartRestTimer,
        onSetRestTimerVibrationEnabled = viewModel::setRestTimerVibrationEnabled,
        onExportBackupClick = {
            val fileName = "gym-slut-backup-${LocalDate.now()}.zip"
            createDocumentLauncher.launch(fileName)
        },
        onRestoreBackupClick = {
            openDocumentLauncher.launch(
                arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")
            )
        },
        onConfirmRestore = viewModel::confirmRestore,
        onCancelRestore = viewModel::cancelRestore,
        onClearFeedback = viewModel::clearFeedback,
        showDebugTools = showDebugTools,
        onOpenDebugTools = onOpenDebugTools
    )
}

@Composable
internal fun SettingsScreenContent(
    state: SettingsUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetHapticFeedbackEnabled: (Boolean) -> Unit,
    onSetAutoStartRestTimer: (Boolean) -> Unit,
    onSetRestTimerVibrationEnabled: (Boolean) -> Unit,
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onClearFeedback: () -> Unit,
    showDebugTools: Boolean = false,
    onOpenDebugTools: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = "Aparência",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .clickable { onSelectThemeMode(mode) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) }
                            )
                            Text(
                                text = mode.labelPtBr,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Treino e descanso",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PreferenceSwitchRow(
                        title = "Manter tela ligada durante o treino",
                        subtitle = "Evita que o celular apague no meio da série",
                        checked = state.workoutPreferences.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Feedback tátil nas séries",
                        subtitle = "Vibração leve ao marcar uma série como concluída",
                        checked = state.workoutPreferences.hapticFeedbackEnabled,
                        onCheckedChange = onSetHapticFeedbackEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Iniciar descanso automaticamente",
                        subtitle = "Começa o timer ao marcar uma série como concluída",
                        checked = state.workoutPreferences.autoStartRestTimer,
                        onCheckedChange = onSetAutoStartRestTimer
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Vibrar ao finalizar o descanso",
                        subtitle = "Avisa com vibração quando o tempo zerar",
                        checked = state.workoutPreferences.restTimerVibrationEnabled,
                        onCheckedChange = onSetRestTimerVibrationEnabled
                    )
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Backup de dados",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Exporte um pacote .zip com seus aparelhos, exercícios, planos, histórico e fotos customizadas, ou restaure backups .zip e .json antigos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutPrimaryButton(
                        onClick = onExportBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar backup (.zip)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onRestoreBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restaurar backup (.zip ou .json)")
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = "Sobre",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutWordmark()
                    val buildLabel = if (BuildConfig.DEBUG) " • Debug" else ""
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})$buildLabel",
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "100% offline • Licença MIT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showDebugTools) {
                GymSlutAccentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutStatusBadge(
                            text = "DEBUG ONLY",
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            borderColor = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Ferramentas de Debug",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Diagnóstico local do Room, vitrine do Design System e utilitários exclusivos desta variante de testes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        GymSlutPrimaryButton(
                            onClick = onOpenDebugTools,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Abrir ferramentas de Debug")
                        }
                    }
                }
            }
        }
    }

    state.pendingRestore?.let { summary ->
        val legacyNote = if (summary.isLegacyJson) {
            "\n\nFormato JSON legado (sem fotos locais)."
        } else {
            ""
        }
        GymSlutConfirmDialog(
            onDismissRequest = onCancelRestore,
            title = "Restaurar backup",
            message = "Esta ação substituirá todos os dados atuais por:\n" +
                "• ${summary.planCount} plano(s) e ${summary.sessionCount} sessão(ões)\n" +
                "• ${summary.equipmentCount} aparelho(s) e ${summary.exerciseCount} exercício(s)\n" +
                "• ${summary.customPhotoCount} foto(s) customizada(s)$legacyNote\n\n" +
                "Deseja continuar?",
            confirmLabel = "Restaurar",
            isDestructive = true,
            onConfirm = onConfirmRestore
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
