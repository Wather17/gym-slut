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
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.data.repository.SamsungHealthImportPreview
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PREVIEW_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
internal fun SamsungHealthImportSheet(
    preview: SamsungHealthImportPreview,
    isImporting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (SamsungHealthDomainSelection) -> Unit
) {
    val spacing = GymSlutTheme.spacing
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
        "${LocalDate.ofEpochDay(data.minEpochDay!!).format(PREVIEW_DATE_FORMAT)} – " +
            LocalDate.ofEpochDay(data.maxEpochDay!!).format(PREVIEW_DATE_FORMAT)
    } else {
        "Sem registros válidos"
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Importar do Samsung Health",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Período encontrado: $rangeLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Por padrão, apenas dados indisponíveis no Health Connect vêm marcados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ImportDomainCheckboxRow(
                    title = "Hidratação",
                    subtitle = if (data.hydrationEntries.isNotEmpty()) {
                        "${data.hydrationEntries.size} registros / ${data.hydrationDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importHydration,
                    enabled = data.hydrationEntries.isNotEmpty() && !isImporting,
                    onCheckedChange = { importHydration = it }
                )

                ImportDomainCheckboxRow(
                    title = "Qualidade do sono (score e eficiência)",
                    subtitle = if (data.sleepQualityByDay.isNotEmpty()) {
                        "${data.sleepQualityDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importSleepQuality,
                    enabled = data.sleepQualityByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSleepQuality = it }
                )

                ImportDomainCheckboxRow(
                    title = "Gasto e Atividade",
                    subtitle = if (data.activityByDay.isNotEmpty()) {
                        "${data.activityDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importActivity,
                    enabled = data.activityByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importActivity = it }
                )

                ImportDomainCheckboxRow(
                    title = "Frequência Cardíaca (diária)",
                    subtitle = if (data.heartRateByDay.isNotEmpty()) {
                        "${data.heartRateDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importHeartRate,
                    enabled = data.heartRateByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importHeartRate = it }
                )

                ImportDomainCheckboxRow(
                    title = "Sono (duração e estágios)",
                    subtitle = if (data.sleepDays.isNotEmpty()) {
                        "${data.sleepDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importSleep,
                    enabled = data.sleepDays.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSleep = it }
                )

                ImportDomainCheckboxRow(
                    title = "Passos",
                    subtitle = if (data.stepsByDay.isNotEmpty()) {
                        "${data.stepsDaysCount} dias"
                    } else {
                        "Ausente neste arquivo"
                    },
                    checked = importSteps,
                    enabled = data.stepsByDay.isNotEmpty() && !isImporting,
                    onCheckedChange = { importSteps = it }
                )

                if (importHydration && preview.manualHydrationDaysToReplace > 0) {
                    Text(
                        text = "Atenção: ${preview.manualHydrationDaysToReplace} dia(s) de Hidratação com lançamento manual serão substituídos pelos dados importados (dono da verdade).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (data.skippedRows > 0) {
                    Text(
                        text = "${data.skippedRows} linha(s) inválida(s) serão ignoradas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { onConfirm(selection) },
                enabled = selection.hasAnySelected && !isImporting
            ) {
                Text(if (isImporting) "Importando..." else "Importar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss, enabled = !isImporting) {
                Text("Cancelar")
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
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
