package com.gymslut.app.feature.health

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.locale.rememberAppLocale

data class HealthTodayCardState(
    val sleepMinutes: Int? = null,
    val stepsCount: Int? = null,
    val hydrationMl: Int? = null
)

/**
 * Card discreto e condicional na aba Hoje exibindo a tríade de saúde (Sono • Passos • Água)
 * com atalho rápido para registrar água (`+250 mL` / `+500 mL`).
 * Visível quando conectado ao Health Connect ou quando já existem métricas/hidratação salvas no Room.
 */
@Composable
internal fun HealthTodayCard(
    state: HealthTodayCardState,
    onClick: () -> Unit,
    onQuickAddHydration: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    val sleepText = HealthFormatters.formatDurationMinutes(state.sleepMinutes)
    val stepsText = HealthFormatters.formatSteps(state.stepsCount, locale)
    val hydrationText = HealthFormatters.formatHydrationLiters(state.hydrationMl, locale)
    val a11yDescription = stringResource(
        R.string.health_today_card_a11y,
        sleepText,
        stepsText,
        hydrationText
    )
    val add250Cd = stringResource(R.string.health_hydration_add_250_today_cd)
    val add500Cd = stringResource(R.string.health_hydration_add_500_today_cd)

    GymSlutCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = a11yDescription
                    },
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = null,
                    tint = GymSlutTheme.colors.onSurfaceVariant
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.health_today_card_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactTriadItem(
                            label = stringResource(R.string.health_today_sleep_label),
                            value = sleepText,
                            valueStyle = numeric.metricSmall
                        )
                        CompactTriadItem(
                            label = stringResource(R.string.health_today_steps_label),
                            value = stepsText,
                            valueStyle = numeric.metricSmall
                        )
                        CompactTriadItem(
                            label = stringResource(R.string.health_today_water_label),
                            value = hydrationText,
                            valueStyle = numeric.metricSmall
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = GymSlutTheme.colors.onSurfaceVariant
                )
            }

            if (onQuickAddHydration != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutSecondaryButton(
                        onClick = { onQuickAddHydration(250) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription = add250Cd
                            }
                    ) {
                        Text(stringResource(R.string.health_hydration_add_250))
                    }
                    GymSlutSecondaryButton(
                        onClick = { onQuickAddHydration(500) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription = add500Cd
                            }
                    ) {
                        Text(stringResource(R.string.health_hydration_add_500))
                    }
                }
            }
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
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = valueStyle,
            color = GymSlutTheme.colors.onSurface
        )
    }
}
