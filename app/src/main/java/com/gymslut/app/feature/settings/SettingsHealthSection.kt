package com.gymslut.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.feature.health.HealthFormatters
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton

@Composable
internal fun HealthConnectSectionCard(
    healthState: HealthConnectSettingsUiState,
    isImportingSamsungHealth: Boolean,
    onRequestPermissions: () -> Unit,
    onSyncNow: () -> Unit,
    onReimportHistory: () -> Unit,
    onImportSamsungHealthFile: () -> Unit,
    onImportSamsungHealthFolder: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenHealthConnectApp: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    val statusText = when {
        healthState.availability == HealthConnectAvailability.NOT_INSTALLED ->
            stringResource(R.string.settings_hc_status_not_installed)
        healthState.availability == HealthConnectAvailability.NOT_SUPPORTED ->
            stringResource(R.string.settings_hc_status_not_supported)
        healthState.permissions.allDataPermissionsGranted ->
            stringResource(R.string.settings_hc_status_connected)
        healthState.permissions.hasAnyDataPermission ->
            stringResource(R.string.settings_hc_status_partial)
        else ->
            stringResource(R.string.settings_hc_status_pending)
    }

    val sleepLabel = stringResource(R.string.health_domain_sleep)
    val stepsLabel = stringResource(R.string.health_domain_steps)
    val hydrationLabel = stringResource(R.string.health_domain_hydration)
    val historyLabel = stringResource(R.string.settings_hc_perm_history)
    val activePermissionsSummary = buildList {
        if (healthState.permissions.sleepGranted) add(sleepLabel)
        if (healthState.permissions.stepsGranted) add(stepsLabel)
        if (healthState.permissions.hydrationGranted) add(hydrationLabel)
        if (healthState.permissions.historyGranted) add(historyLabel)
    }.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        ?: stringResource(R.string.settings_hc_perm_none)

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_hc_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(
                    text = statusText.uppercase(locale),
                    containerColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.primaryContainer
                    } else {
                        GymSlutTheme.colors.surfaceContainerHighest
                    },
                    contentColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.onPrimaryContainer
                    } else {
                        GymSlutTheme.colors.onSurfaceVariant
                    },
                    borderColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.primary
                    } else {
                        GymSlutTheme.colors.outlineVariant
                    }
                )
            }

            Text(
                text = stringResource(R.string.settings_hc_active_permissions, activePermissionsSummary),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.settings_hc_last_sync,
                    HealthFormatters.formatLastSync(healthState.lastSyncEpochMs, locale = locale)
                ),
                style = numeric.metricSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.settings_hc_samsung_tip),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            when (healthState.availability) {
                HealthConnectAvailability.AVAILABLE -> {
                    GymSlutPrimaryButton(
                        onClick = onRequestPermissions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                if (healthState.permissions.hasAnyDataPermission) {
                                    R.string.settings_hc_manage_permissions
                                } else {
                                    R.string.settings_hc_connect
                                }
                            )
                        )
                    }
                    if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutSecondaryButton(
                            onClick = onSyncNow,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    if (healthState.isSyncing) R.string.health_syncing_ellipsis
                                    else R.string.health_sync_now
                                )
                            )
                        }
                        GymSlutSecondaryButton(
                            onClick = onReimportHistory,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_hc_reimport_history))
                        }
                    }
                }
                HealthConnectAvailability.NOT_INSTALLED -> {
                    GymSlutSecondaryButton(
                        onClick = onOpenHealthConnectApp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.health_install_hc))
                    }
                }
                HealthConnectAvailability.NOT_SUPPORTED -> {
                    Text(
                        text = stringResource(R.string.settings_hc_not_supported_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }

            GymSlutSecondaryButton(
                onClick = onImportSamsungHealthFile,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(
                        if (isImportingSamsungHealth) R.string.settings_hc_reading_export
                        else R.string.settings_hc_import_samsung_file
                    )
                )
            }
            GymSlutTextButton(
                onClick = onImportSamsungHealthFolder,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_hc_import_samsung_folder))
            }

            GymSlutTextButton(
                onClick = onOpenHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_hc_open_health))
            }
        }
    }
}
