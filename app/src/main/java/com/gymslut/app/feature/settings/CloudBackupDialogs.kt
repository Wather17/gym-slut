package com.gymslut.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.cloud.RemoteBackupObject
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutErrorState
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.locale.rememberAppLocale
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
        title = stringResource(R.string.settings_cloud_configure),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.settings_cloud_config_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                GymSlutTextField(
                    value = accountId,
                    onValueChange = { accountId = it },
                    label = { Text(stringResource(R.string.settings_cloud_account_id_label)) },
                    placeholder = { Text(stringResource(R.string.settings_cloud_account_id_placeholder)) },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = bucketName,
                    onValueChange = { bucketName = it },
                    label = { Text(stringResource(R.string.settings_cloud_bucket_label)) },
                    placeholder = { Text(stringResource(R.string.settings_cloud_bucket_placeholder)) },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = accessKeyId,
                    onValueChange = { accessKeyId = it },
                    label = { Text(stringResource(R.string.settings_cloud_access_key_label)) },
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
                    label = { Text(stringResource(R.string.settings_cloud_secret_key_label)) },
                    placeholder = if (state.hasSavedSecretKey) {
                        { Text(stringResource(R.string.settings_cloud_secret_key_keep_hint)) }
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
                        focusedBorderColor = GymSlutTheme.colors.primary,
                        unfocusedBorderColor = GymSlutTheme.colors.outlineVariant,
                        focusedContainerColor = GymSlutTheme.colors.surfaceContainerLow,
                        unfocusedContainerColor = GymSlutTheme.colors.surfaceContainerLow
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
                                contentDescription = stringResource(
                                    if (showSecret) R.string.settings_cloud_secret_hide_cd
                                    else R.string.settings_cloud_secret_show_cd
                                )
                            )
                        }
                    }
                )
                GymSlutTextField(
                    value = keyPrefix,
                    onValueChange = { keyPrefix = it },
                    label = { Text(stringResource(R.string.settings_cloud_prefix_label)) },
                    placeholder = { Text(stringResource(R.string.settings_cloud_prefix_placeholder)) },
                    singleLine = true,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier.fillMaxWidth()
                )

                state.configDialogError?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }

                if (state.isConfigured) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutDestructiveButton(
                        onClick = { showDisconnectConfirm = true },
                        enabled = !state.isTestingConnection,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_cloud_disconnect))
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
                        color = GymSlutTheme.colors.onPrimary
                    )
                } else {
                    Text(stringResource(R.string.settings_cloud_test_and_save))
                }
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = onDismiss,
                enabled = !state.isTestingConnection
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )

    if (showDisconnectConfirm) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDisconnectConfirm = false },
            title = stringResource(R.string.settings_cloud_disconnect_dialog_title),
            message = stringResource(R.string.settings_cloud_disconnect_dialog_message),
            confirmLabel = stringResource(R.string.settings_cloud_disconnect),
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
    val locale = rememberAppLocale()

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_cloud_restore),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.settings_cloud_restore_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                when {
                    state.isLoadingRemoteBackups || state.isDownloadingRestore -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Text(
                                text = stringResource(
                                    if (state.isDownloadingRestore) {
                                        R.string.settings_cloud_restore_downloading
                                    } else {
                                        R.string.settings_cloud_restore_loading
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                            GymSlutLoadingState(rows = 2)
                        }
                    }

                    state.remoteBackupsError != null -> {
                        GymSlutErrorState(
                            title = stringResource(R.string.settings_cloud_restore_error_title),
                            description = state.remoteBackupsError,
                            retryLabel = stringResource(R.string.action_retry),
                            onRetry = onRetryList
                        )
                    }

                    state.remoteBackups.isEmpty() -> {
                        GymSlutEmptyState(
                            title = stringResource(R.string.settings_cloud_restore_empty_title),
                            description = stringResource(R.string.settings_cloud_restore_empty_description)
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
                                        text = formatSnapshotTitle(item, locale),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GymSlutTheme.colors.onSurface
                                    )
                                    Text(
                                        text = "${item.key.substringAfterLast('/')} • ${formatBytes(item.sizeBytes)}",
                                        style = numeric.metricSmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider(
                                    color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f)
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
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

private fun cloudDateFormatter(locale: Locale): DateTimeFormatter =
    if (AppLocaleHelper.isEnglish(locale)) {
        DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm", AppLocaleHelper.EN)
    } else {
        DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", AppLocaleHelper.PT_BR) // i18n-ignore: DateTimeFormatter pattern
    }

internal fun formatEpochTimestamp(
    epochMs: Long,
    locale: Locale = AppLocaleHelper.PT_BR
): String {
    return cloudDateFormatter(locale).format(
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

private fun formatSnapshotTitle(item: RemoteBackupObject, locale: Locale): String {
    return if (item.lastModifiedEpochMs > 0L) {
        formatEpochTimestamp(item.lastModifiedEpochMs, locale)
    } else {
        item.key.substringAfterLast('/')
    }
}
