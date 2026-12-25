package com.gymslut.app.feature.health

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.data.repository.SamsungHealthImportPreview
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun previewDateFormatter(locale: Locale): DateTimeFormatter =
    if (AppLocaleHelper.isEnglish(locale)) {
        DateTimeFormatter.ofPattern("MM/dd/yyyy", AppLocaleHelper.EN)
    } else {
        DateTimeFormatter.ofPattern("dd/MM/yyyy", AppLocaleHelper.PT_BR)
    }

@Composable
internal fun SamsungHealthImportSheet(
    preview: SamsungHealthImportPreview,
    isImporting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (SamsungHealthDomainSelection) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val dateFormat = remember(locale) { previewDateFormatter(locale) }
    val data = preview.parsedData
    var importHydration by remember(preview) { mutableStateOf(preview.defaultSelection.importHydration) }
    var importSleep by remember(preview) { mutableStateOf(preview.defaultSelection.importSleep) }
    var importSleepQuality by remember(preview) { mutableStateOf(preview.defaultSelection.importSleepQuality) }
    var importSteps by remember(preview) { mutableStateOf(preview.defaultSelection.importSteps) }
    var importActivity by remember(preview) { mutableStateOf(preview.defaultSelection.importActivity) }
    var importHeartRate by remember(preview) { mutableStateOf(preview.defaultSelection.importHeartRate) }

    val selection = SamsungHealthDomainSelection(
        importHydration = importHydration && data.hydrationEntries.isNotEmpty(),
        importSleep = importSleep && data.sleepDays.isNotEmpty(),
        importSleepQuality = importSleepQuality && data.sleepQualityByDay.isNotEmpty(),
        importSteps = importSteps && data.stepsByDay.isNotEmpty(),
        importActivity = importActivity && data.activityByDay.isNotEmpty(),
        importHeartRate = importHeartRate && data.heartRateByDay.isNotEmpty()
    )

    val rangeLabel = if (data.minEpochDay != null && data.maxEpochDay != null) {
        "${LocalDate.ofEpochDay(data.minEpochDay!!).format(dateFormat)} – " +
            LocalDate.ofEpochDay(data.maxEpochDay!!).format(dateFormat)
    } else {
        stringResource(R.string.samsung_import_no_valid_records)
    }
    val missingLabel = stringResource(R.string.samsung_import_missing_in_file)

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.samsung_import_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.samsung_import_range, rangeLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.samsung_import_default_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_hydration),
                    subtitle = if (data.hydrationEntries.isNotEmpty()) {
                        stringResource(
                            R.string.samsung_import_hydration_counts,
                            data.hydrationEntries.size,
                            data.hydrationDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importHydration,
                    enabled = data.hydrationEntries.isNotEmpty() && !isImporting,
                    onCheckedChange = { importHydration = it }
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_sleep_quality),
                    subtitle = if (data.sleepQualityByDay.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.health_days_count,
                            data.sleepQualityDaysCount,
                            data.sleepQualityDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importSleepQuality,
                    enabled = data.sleepQualityByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSleepQuality = it }
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_activity),
                    subtitle = if (data.activityByDay.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.health_days_count,
                            data.activityDaysCount,
                            data.activityDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importActivity,
                    enabled = data.activityByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importActivity = it }
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_heart_rate),
                    subtitle = if (data.heartRateByDay.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.health_days_count,
                            data.heartRateDaysCount,
                            data.heartRateDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importHeartRate,
                    enabled = data.heartRateByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importHeartRate = it }
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_sleep),
                    subtitle = if (data.sleepDays.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.health_days_count,
                            data.sleepDaysCount,
                            data.sleepDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importSleep,
                    enabled = data.sleepDays.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSleep = it }
                )

                ImportDomainCheckboxRow(
                    title = stringResource(R.string.samsung_import_domain_steps),
                    subtitle = if (data.stepsByDay.isNotEmpty()) {
                        pluralStringResource(
                            R.plurals.health_days_count,
                            data.stepsDaysCount,
                            data.stepsDaysCount
                        )
                    } else {
                        missingLabel
                    },
                    checked = importSteps,
                    enabled = data.stepsByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSteps = it }
                )

                if (importHydration && preview.manualHydrationDaysToReplace > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.samsung_import_manual_replace_warning,
                            preview.manualHydrationDaysToReplace,
                            preview.manualHydrationDaysToReplace
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }

                if (data.skippedRows > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.samsung_import_skipped_rows_warning,
                            data.skippedRows,
                            data.skippedRows
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { onConfirm(selection) },
                enabled = selection.hasAnySelected && !isImporting
            ) {
                Text(
                    stringResource(
                        if (isImporting) R.string.samsung_import_in_progress else R.string.action_import
                    )
                )
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss, enabled = !isImporting) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun ImportDomainCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Checkbox(
            checked = checked && enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            enabled = enabled
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) {
                    GymSlutTheme.colors.onSurface
                } else {
                    GymSlutTheme.colors.onSurfaceVariant
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}
