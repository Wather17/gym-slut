package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode

@Composable
internal fun GymSlutComponentShowcase() {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        GymSlutSectionHeader(
            title = "Controles e Estados",
            subtitle = "Cold Monochrome + Razor Pink • Grid 4 dp • Alvo ≥ 48 dp"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            GymSlutPrimaryButton(onClick = {}, modifier = Modifier.weight(1f)) {
                Text("Iniciar")
            }
            GymSlutPrimaryButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) {
                Text("Desabilitado")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            GymSlutSecondaryButton(onClick = {}, modifier = Modifier.weight(1f)) {
                Text("Secundário")
            }
            GymSlutDestructiveButton(onClick = {}, modifier = Modifier.weight(1f)) {
                Text("Descartar")
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Exercícios", "Aparelhos").forEachIndexed { index, label ->
                SegmentedButton(
                    selected = index == 0,
                    onClick = {},
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = 2,
                        baseShape = MaterialTheme.shapes.small
                    ),
                    colors = gymSlutSegmentedButtonColors()
                ) {
                    Text(label)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            GymSlutFilterChip(selected = true, onClick = {}, label = "Peito")
            GymSlutFilterChip(selected = false, onClick = {}, label = "Costas")
            GymSlutFilterChip(selected = false, enabled = false, onClick = {}, label = "Inativo")
        }

        GymSlutTextField(
            value = "Supino reto",
            onValueChange = {},
            label = { Text("Exercício") },
            modifier = Modifier.fillMaxWidth()
        )

        GymSlutTextField(
            value = "",
            onValueChange = {},
            label = { Text("Carga (kg)") },
            errorText = "Informe um valor maior que zero",
            modifier = Modifier.fillMaxWidth()
        )

        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text("Card Hairline", style = MaterialTheme.typography.titleMedium)
                    GymSlutStatusBadge("Plano ativo")
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = true, onCheckedChange = {})
                    Switch(checked = true, onCheckedChange = {})
                    GymSlutFab(onClick = {}) {
                        Icon(Icons.Outlined.Add, contentDescription = "Adicionar")
                    }
                }
            }
        }

        GymSlutAccentCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text("Treino em andamento", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "4/12 séries concluídas • 01:30",
                    style = GymSlutTheme.numericTypography.metricSmall
                )
            }
        }
    }
}

@Preview(name = "Components Dark", showBackground = true, widthDp = 390)
@Composable
private fun GymSlutComponentShowcaseDarkPreview() {
    GymSlutTheme(themeMode = ThemeMode.DARK) {
        GymSlutComponentShowcase()
    }
}

@Preview(name = "Components Light", showBackground = true, widthDp = 390)
@Composable
private fun GymSlutComponentShowcaseLightPreview() {
    GymSlutTheme(themeMode = ThemeMode.LIGHT) {
        GymSlutComponentShowcase()
    }
}

@Preview(name = "Components Dark Large Font", showBackground = true, widthDp = 360, fontScale = 1.5f)
@Composable
private fun GymSlutComponentShowcaseLargeFontPreview() {
    GymSlutTheme(themeMode = ThemeMode.DARK) {
        GymSlutComponentShowcase()
    }
}
