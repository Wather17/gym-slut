package com.gymslut.app.feature.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.core.health.HydrationFreshness
import com.gymslut.app.core.health.HydrationReference
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import java.time.ZoneId

@Composable
internal fun HydrationSectionCard(
    summary: HealthWindowSummary?,
    reference: HydrationReference,
    freshness: HydrationFreshness,
    windowDays: Int,
    todayTotalMl: Int?,
    todaySource: HydrationEntrySource?,
    todayEntries: List<HydrationEntryEntity>,
    zoneId: ZoneId,
    permissions: HealthPermissionsState,
    onQuickAdd: (Int) -> Unit,
    onOpenCustomDialog: () -> Unit,
    onOpenDailyTotalDialog: () -> Unit,
    onDeleteEntry: (Long) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val refLabel = if (reference.isWeightBased) {
        stringResource(
            R.string.health_hydration_ref_weight,
            HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
        )
    } else {
        stringResource(
            R.string.health_hydration_ref,
            HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
        )
    }
    val add250Cd = stringResource(R.string.health_hydration_add_250_cd)
    val add500Cd = stringResource(R.string.health_hydration_add_500_cd)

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
                    text = stringResource(R.string.health_hydration_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.primary
                )
                todaySource?.let { source ->
                    Text(
                        text = stringResource(
                            R.string.health_hydration_source_label,
                            stringResource(source.labelRes())
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
            if (todaySource == HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH) {
                Text(
                    text = stringResource(R.string.health_hydration_imported_priority_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            if (freshness.isStale && freshness.daysSinceLastRecord != null) {
                Text(
                    text = pluralStringResource(
                        R.plurals.health_hydration_stale_note,
                        freshness.daysSinceLastRecord.toInt(),
                        freshness.daysSinceLastRecord.toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric(
                    stringResource(R.string.health_today_upper),
                    HealthFormatters.formatHydrationLiters(todayTotalMl, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_average_window_label, windowDays),
                    HealthFormatters.formatHydrationLiters(summary?.averageHydrationMl, locale)
                )
                val targetMetDays = summary?.hydrationTargetMetDaysCount ?: 0
                MiniMetric(
                    stringResource(R.string.health_hydration_target_met),
                    pluralStringResource(R.plurals.health_days_count, targetMetDays, targetMetDays)
                )
            }
            Text(
                text = refLabel,
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutSecondaryButton(
                        onClick = { onQuickAdd(250) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_250")
                            .semantics { contentDescription = add250Cd }
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_250),
                            textAlign = TextAlign.Center
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = { onQuickAdd(500) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_500")
                            .semantics { contentDescription = add500Cd }
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_500),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutSecondaryButton(
                        onClick = onOpenCustomDialog,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_other")
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_other),
                            textAlign = TextAlign.Center
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = onOpenDailyTotalDialog,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_total")
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_close_daily_total),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (todayEntries.isNotEmpty()) {
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = GymSlutTheme.colors.outlineVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    todayEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = HealthFormatters.formatHydrationMl(entry.volumeMl, locale),
                                    style = numeric.metricSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                val timeSuffix = entry.recordedAtEpochMs?.let {
                                    " • ${HealthFormatters.formatTime(it, zoneId)}"
                                }.orEmpty()
                                Text(
                                    text = "${stringResource(entry.source.labelRes())}$timeSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            if (entry.source.isManual) {
                                val deleteCd = stringResource(
                                    R.string.health_hydration_delete_entry_cd,
                                    HealthFormatters.formatHydrationMl(entry.volumeMl, locale)
                                )
                                IconButton(
                                    onClick = { onDeleteEntry(entry.id) },
                                    modifier = Modifier.semantics {
                                        contentDescription = deleteCd
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (summary != null) {
                val points = summary.metrics.mapNotNull { entry ->
                    entry.hydrationMl?.let {
                        HealthBarPoint(
                            epochDay = entry.dateEpochDay,
                            label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                            value = it.toDouble()
                        )
                    }
                }
                val hydrationEmptyText = stringResource(
                    if (permissions.hydrationGranted) R.string.health_hydration_empty_hc
                    else R.string.health_hydration_no_permission
                )
                HealthBarTrendChart(
                    points = points,
                    referenceValue = reference.targetMl.toDouble(),
                    referenceLabel = refLabel,
                    barColor = GymSlutTheme.colors.primary,
                    emptyStateText = hydrationEmptyText,
                    a11ySummary = stringResource(
                        R.string.health_hydration_chart_a11y,
                        windowDays,
                        HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
                    )
                )
            }
        }
    }
}

private fun HydrationEntrySource.labelRes(): Int = when (this) {
    HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH -> R.string.health_hydration_source_imported
    HydrationEntrySource.MANUAL_DAILY_TOTAL -> R.string.health_hydration_source_daily_total
    HydrationEntrySource.MANUAL_LOG -> R.string.health_hydration_source_manual
    HydrationEntrySource.HEALTH_CONNECT -> R.string.health_hydration_source_hc
}

@Composable
internal fun CustomHydrationDialog(
    defaultTimeText: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, String?) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var volumeInput by remember { mutableStateOf("350") }
    var timeInput by remember { mutableStateOf(defaultTimeText) }
    val parsedVolume = volumeInput.trim().toIntOrNull()
    val isValidVolume = parsedVolume != null &&
        parsedVolume in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.health_hydration_dialog_custom_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.health_hydration_dialog_volume_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) {
                        stringResource(R.string.health_hydration_dialog_volume_error)
                    } else null
                )
                GymSlutTextField(
                    value = timeInput,
                    onValueChange = { timeInput = it },
                    label = { Text(stringResource(R.string.health_hydration_dialog_time_label)) },
                    placeholder = { Text(stringResource(R.string.health_hydration_dialog_time_placeholder)) }
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let { onConfirm(it, timeInput.ifBlank { null }) } },
                enabled = isValidVolume
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
internal fun DailyTotalHydrationDialog(
    initialMl: Int?,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var volumeInput by remember { mutableStateOf(initialMl?.toString().orEmpty()) }
    val parsedVolume = volumeInput.trim().toIntOrNull()
    val isValidVolume = parsedVolume != null &&
        parsedVolume in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.health_hydration_dialog_total_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.health_hydration_dialog_total_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.health_hydration_dialog_total_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) {
                        stringResource(R.string.health_hydration_dialog_volume_error)
                    } else null
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let(onConfirm) },
                enabled = isValidVolume
            ) {
                Text(stringResource(R.string.health_hydration_dialog_total_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
