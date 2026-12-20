package com.gymslut.app.feature.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard

data class HealthTodayCardState(
    val sleepMinutes: Int? = null,
    val stepsCount: Int? = null,
    val hydrationMl: Int? = null
)

/**
 * Card discreto e condicional na aba Hoje exibindo a tríade de saúde (Sono • Passos • Água).
 * Visível somente quando conectado ao Health Connect ou quando já existem métricas salvas no Room.
 */
@Composable
internal fun HealthTodayCard(
    state: HealthTodayCardState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    val sleepText = HealthFormatters.formatDurationMinutes(state.sleepMinutes)
    val stepsText = HealthFormatters.formatSteps(state.stepsCount)
    val hydrationText = HealthFormatters.formatHydrationLiters(state.hydrationMl)
    val a11yDescription =
        "Saúde. Sono: $sleepText. Passos: $stepsText. Água: $hydrationText. Toque para abrir detalhes."

    GymSlutCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = a11yDescription
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = "Saúde",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactTriadItem(label = "SONO", value = sleepText, valueStyle = numeric.metricSmall)
                    CompactTriadItem(label = "PASSOS", value = stepsText, valueStyle = numeric.metricSmall)
                    CompactTriadItem(label = "ÁGUA", value = hydrationText, valueStyle = numeric.metricSmall)
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactTriadItem(
    label: String,
    value: String,
    valueStyle: androidx.compose.ui.text.TextStyle
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = valueStyle,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
