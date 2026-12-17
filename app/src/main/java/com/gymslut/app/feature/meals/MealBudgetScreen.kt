package com.gymslut.app.feature.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.meals.PortionCostResult

@Composable
fun MealBudgetScreen(
    onOpenFood: (Long) -> Unit,
    viewModel: MealBudgetViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MealBudgetScreenContent(
        state = state,
        onMonthlyDaysChange = viewModel::updateMonthlyDaysInput,
        onSelectDaysPreset = viewModel::selectMonthlyDaysPreset,
        onOpenFood = onOpenFood
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealBudgetScreenContent(
    state: MealBudgetUiState,
    onMonthlyDaysChange: (String) -> Unit,
    onSelectDaysPreset: (Int) -> Unit,
    onOpenFood: (Long) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val projection = state.projection

    if (projection == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.lg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Ative um plano alimentar para projetar o orçamento.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
        contentPadding = PaddingValues(vertical = spacing.md)
    ) {
        item {
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.activePlanName ?: "Orçamento",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (projection.isPartial) {
                            GymSlutStatusBadge(text = "Total parcial")
                        }
                    }
                    Text(
                        text = "Custo proporcional das porções planejadas (não arredonda para embalagens fechadas).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Semanal (7d): ${BrlCurrencyFormatter.formatBrl(projection.weeklyTotalBrl)}",
                        style = numeric.metricLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Quinzenal (14d): ${BrlCurrencyFormatter.formatBrl(projection.biweeklyTotalBrl)}",
                        style = numeric.metricMedium
                    )
                    Text(
                        text = "Mensal (${projection.monthlyDays}d): ${BrlCurrencyFormatter.formatBrl(projection.monthlyTotalBrl)}",
                        style = numeric.metricMedium
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        listOf(28, 30, 31).forEach { preset ->
                            GymSlutFilterChip(
                                selected = projection.monthlyDays == preset,
                                onClick = { onSelectDaysPreset(preset) },
                                label = "$preset dias"
                            )
                        }
                    }
                    GymSlutTextField(
                        value = state.monthlyDaysInput,
                        onValueChange = onMonthlyDaysChange,
                        label = { Text("Dias do mês (1..90)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (projection.missingItems.isNotEmpty()) {
            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Itens pendentes (${projection.missingItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                            GymSlutTextButton(
                                onClick = {
                                    projection.missingItems.firstOrNull()?.let { onOpenFood(it.food.id) }
                                }
                            ) {
                                Text("Abrir Alimentos")
                            }
                        }
                        projection.missingItems.forEach { missing ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${missing.food.name}: ${missing.reason.labelPtBr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                GymSlutTextButton(onClick = { onOpenFood(missing.food.id) }) {
                                    Text("Abrir")
                                }
                            }
                        }
                    }
                }
            }
        }

        items(projection.slots, key = { it.slot.id }) { slotBudget ->
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slotBudget.slot.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${BrlCurrencyFormatter.formatBrl(slotBudget.weeklyTotalBrl)}/sem",
                            style = numeric.metricSmall,
                            color = if (slotBudget.isPartial) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    slotBudget.options.forEach { optBudget ->
                        val partialLabel = if (optBudget.isPartial) " (parcial)" else ""
                        Text(
                            text = "${optBudget.option.name} (${optBudget.option.occurrencesPerWeek}×/sem): ${BrlCurrencyFormatter.formatBrl(optBudget.totalCostBrl)}$partialLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        optBudget.itemCosts.forEach { itemCost ->
                            val costText = when (val r = itemCost.result) {
                                is PortionCostResult.Calculated -> BrlCurrencyFormatter.formatBrl(r.costBrl)
                                PortionCostResult.MissingPrice -> "Sem preço"
                                is PortionCostResult.ConversionUnavailable -> "Conversão indisponível"
                            }
                            Text(
                                text = "  • ${itemCost.food.name}: $costText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
