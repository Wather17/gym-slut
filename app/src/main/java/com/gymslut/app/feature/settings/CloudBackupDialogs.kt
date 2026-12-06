package com.gymslut.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.cloud.RemoteBackupObject
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun CloudBackupConfigDialog(
    state: CloudBackupUiState,
    onDismiss: () -> Unit,
    onTestAndSave: (
        accountId: String,
        bucketName: String,
        accessKeyId: String,
        secretAccessKey: String,
        keyPrefix: String
    ) -> Unit,
    onDisconnect: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var accountId by rememberSaveable { mutableStateOf(state.accountId) }
    var bucketName by rememberSaveable { mutableStateOf(state.bucketName.orEmpty()) }
    var accessKeyId by remember { mutableStateOf(state.accessKeyId) }
    var secretAccessKey by remember { mutableStateOf("") }
    var keyPrefix by rememberSaveable { mutableStateOf(state.keyPrefix) }
    var showSecret by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Configurar Cloudflare R2",
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = "Informe as credenciais do seu bucket R2. As chaves ficam criptografadas apenas neste aparelho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                GymSlutTextField(
                    value = accountId,
                    onValueChange = { accountId = it },
                    label = { Text("Account ID") },
                    placeholder = { Text("ex.: 8f2a1c3d4e5f...") },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = bucketName,
                    onValueChange = { bucketName = it },
                    label = { Text("Bucket") },
                    placeholder = { Text("ex.: gymslut-backups") },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = accessKeyId,
                    onValueChange = { accessKeyId = it },
                    label = { Text("Access Key ID") },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        autoCorrectEnabled = false
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secretAccessKey,
                    onValueChange = { secretAccessKey = it },
                    label = { Text("Secret Access Key") },
                    placeholder = if (state.hasSavedSecretKey) {
                        { Text("Manter chave atual (deixe em branco)") }
                    } else {
                        null
                    },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    visualTransformation = if (showSecret) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (showSecret) "Ocultar chave" else "Mostrar chave"
                            )
                        }
                    }
                )
                GymSlutTextField(
                    value = keyPrefix,
                    onValueChange = { keyPrefix = it },
                    label = { Text("Prefixo") },
                    placeholder = { Text("gymslut/") },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )

                state.configDialogError?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (state.isConfigured) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutDestructiveButton(
                        onClick = { showDisconnectConfirm = true },
                        enabled = !state.isTestingConnection,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Desconectar")
                    }
                }
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = {
                    onTestAndSave(
                        accountId,
                        bucketName,
                        accessKeyId,
                        secretAccessKey,
                        keyPrefix
                    )
                },
                enabled = !state.isTestingConnection
            ) {
                if (state.isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Testar e salvar")
                }
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = onDismiss,
                enabled = !state.isTestingConnection
            ) {
                Text("Cancelar")
            }
        }
    )

    if (showDisconnectConfirm) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            title = "Desconectar Cloudflare R2",
            message = "As credenciais salvas neste aparelho serão removidas e o backup automático será desativado. Os arquivos já enviados para o bucket não serão apagados.",
            confirmLabel = "Desconectar",
            isDestructive = true,
            onConfirm = {
                showDisconnectConfirm = false
                onDisconnect()
            }
        )
    }
}

@Composable
internal fun CloudRestoreListDialog(
    state: CloudBackupUiState,
    onDismiss: () -> Unit,
    onSelectBackup: (String) -> Unit,
    onRetryList: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Restaurar da nuvem",
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = "Escolha um snapshot para baixar e validar antes de substituir os dados locais.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    state.isLoadingRemoteBackups || state.isDownloadingRestore -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.lg),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(
                                text = if (state.isDownloadingRestore) {
                                    "  Baixando e validando backup..."
                                } else {
                                    "  Carregando backups..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    state.remoteBackupsError != null -> {
                        Text(
                            text = state.remoteBackupsError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        GymSlutSecondaryButton(
                            onClick = onRetryList,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tentar novamente")
                        }
                    }

                    state.remoteBackups.isEmpty() -> {
                        Text(
                            text = "Nenhum backup encontrado neste bucket/prefixo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = spacing.md)
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                        ) {
                            items(state.remoteBackups, key = { it.key }) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectBackup(item.key) }
                                        .padding(vertical = spacing.sm)
                                ) {
                                    Text(
                                        text = formatSnapshotTitle(item),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${item.key.substringAfterLast('/')} • ${formatBytes(item.sizeBytes)}",
                                        style = numeric.metricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = onDismiss,
                enabled = !state.isDownloadingRestore
            ) {
                Text("Fechar")
            }
        }
    )
}

private val CLOUD_DATE_FORMATTER = DateTimeFormatter
    .ofPattern("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-BR"))

internal fun formatEpochTimestamp(epochMs: Long): String {
    return CLOUD_DATE_FORMATTER.format(
        Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
    )
}

internal fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

private fun formatSnapshotTitle(item: RemoteBackupObject): String {
    return if (item.lastModifiedEpochMs > 0L) {
        formatEpochTimestamp(item.lastModifiedEpochMs)
    } else {
        item.key.substringAfterLast('/')
    }
}
