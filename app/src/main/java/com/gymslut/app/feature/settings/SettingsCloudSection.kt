package com.gymslut.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudSyncStatus
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CloudBackupSectionCard(
    cloudState: CloudBackupUiState,
    onOpenCloudConfig: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetRetentionCount: (Int) -> Unit,
    onTriggerManualCloudBackup: () -> Unit,
    onOpenCloudRestore: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    val (badgeText, badgeContainer, badgeContent, badgeBorder) = when {
        !cloudState.isConfigured -> Tuple4(
            stringResource(R.string.settings_cloud_badge_unconfigured),
            GymSlutTheme.colors.surfaceVariant,
            GymSlutTheme.colors.onSurfaceVariant,
            GymSlutTheme.colors.outlineVariant
        )
        cloudState.isSyncing -> Tuple4(
            stringResource(R.string.settings_cloud_badge_syncing),
            GymSlutTheme.colors.secondaryContainer,
            GymSlutTheme.colors.onSecondaryContainer,
            GymSlutTheme.colors.secondary
        )
        cloudState.status.lastStatus == CloudSyncStatus.ERROR -> Tuple4(
            stringResource(R.string.settings_cloud_badge_error),
            GymSlutTheme.colors.errorContainer,
            GymSlutTheme.colors.onErrorContainer,
            GymSlutTheme.colors.error
        )
        else -> Tuple4(
            stringResource(R.string.settings_cloud_badge_connected),
            GymSlutTheme.colors.primaryContainer,
            GymSlutTheme.colors.onPrimaryContainer,
            GymSlutTheme.colors.primary
        )
    }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_cloud_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(
                    text = badgeText,
                    containerColor = badgeContainer,
                    contentColor = badgeContent,
                    borderColor = badgeBorder
                )
            }

            if (!cloudState.isConfigured) {
                Text(
                    text = stringResource(R.string.settings_cloud_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                GymSlutPrimaryButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_configure))
                }
            } else {
                Text(
                    text = "${cloudState.bucketName} • ${cloudState.keyPrefix.ifEmpty { "/" }}",
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                val lastSuccessMs = cloudState.status.lastSuccessEpochMs
                val lastBytes = cloudState.status.lastUploadedBytes
                if (lastSuccessMs != null) {
                    val sizeLabel = lastBytes?.let { " (${formatBytes(it)})" }.orEmpty()
                    Text(
                        text = stringResource(
                            R.string.settings_cloud_last_backup,
                            formatEpochTimestamp(lastSuccessMs, locale),
                            sizeLabel
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }

                cloudState.status.lastErrorMessage?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }

                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))

                PreferenceSwitchRow(
                    title = stringResource(R.string.settings_cloud_auto_title),
                    subtitle = stringResource(R.string.settings_cloud_auto_subtitle),
                    checked = cloudState.settings.autoBackupEnabled,
                    onCheckedChange = onSetAutoBackupEnabled
                )
                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))
                PreferenceSwitchRow(
                    title = stringResource(R.string.settings_cloud_wifi_title),
                    subtitle = stringResource(R.string.settings_cloud_wifi_subtitle),
                    checked = cloudState.settings.wifiOnly,
                    onCheckedChange = onSetWifiOnly
                )
                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.settings_cloud_retention_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    CloudBackupSettings.RETENTION_OPTIONS.forEach { option ->
                        GymSlutFilterChip(
                            selected = cloudState.settings.retentionCount == option,
                            onClick = { onSetRetentionCount(option) },
                            label = "$option"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xs))
                val isSyncing = cloudState.isSyncing
                GymSlutPrimaryButton(
                    onClick = onTriggerManualCloudBackup,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            if (isSyncing) R.string.health_syncing_ellipsis
                            else R.string.settings_cloud_backup_now
                        )
                    )
                }
                GymSlutSecondaryButton(
                    onClick = onOpenCloudRestore,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_restore))
                }
                GymSlutTextButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_manage))
                }
            }
        }
    }
}

private data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
