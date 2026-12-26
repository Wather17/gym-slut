package com.gymslut.app.feature.meals

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.meals.PortionCostResult
import com.gymslut.app.data.local.localization.FoodLocalization

@Composable
fun MealBudgetScreen(
    onOpenFood: (Long) -> Unit,
    onGoToPlans: () -> Unit = {},
    viewModel: MealBudgetViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MealBudgetScreenContent(
        state = state,
        onMonthlyDaysChange = viewModel::updateMonthlyDaysInput,
        onSelectDaysPreset = viewModel::selectMonthlyDaysPreset,
        onOpenFood = onOpenFood,
        onGoToPlans = onGoToPlans
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealBudgetScreenContent(
    state: MealBudgetUiState,
    onMonthlyDaysChange: (String) -> Unit,
    onSelectDaysPreset: (Int) -> Unit,
    onOpenFood: (Long) -> Unit,
    onGoToPlans: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val projection = state.projection

    if (projection == null) {
        GymSlutEmptyState(
            title = stringResource(R.string.meals_budget_empty_title),
            description = stringResource(R.string.meals_budget_no_plan),
            action = {
                GymSlutPrimaryButton(onClick = onGoToPlans) {
                    Text(stringResource(R.string.meals_budget_go_to_plans))
                }
            }
        )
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
                            text = state.activePlanName ?: stringResource(R.string.meals_tab_budget),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (projection.isPartial) {
                            GymSlutStatusBadge(text = stringResource(R.string.meals_budget_badge_partial))
                        }
                    }
                    Text(
                        text = stringResource(R.string.meals_budget_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.meals_budget_weekly_total, BrlCurrencyFormatter.formatBrl(projection.weeklyTotalBrl)),
                        style = numeric.metricLarge,
                        color = GymSlutTheme.colors.primary
                    )
                    Text(
                        text = stringResource(R.string.meals_budget_biweekly_total, BrlCurrencyFormatter.formatBrl(projection.biweeklyTotalBrl)),
                        style = numeric.metricMedium
                    )
                    Text(
                        text = stringResource(
                            R.string.meals_budget_monthly_total,
                            projection.monthlyDays,
                            BrlCurrencyFormatter.formatBrl(projection.monthlyTotalBrl)
                        ),
                        style = numeric.metricMedium
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        listOf(28, 30, 31).forEach { preset ->
                            GymSlutFilterChip(
                                selected = projection.monthlyDays == preset,
                                onClick = { onSelectDaysPreset(preset) },
                                label = pluralStringResource(R.plurals.meals_budget_days_preset, preset, preset)
                            )
                        }
                    }
                    GymSlutTextField(
                        value = state.monthlyDaysInput,
                        onValueChange = onMonthlyDaysChange,
                        label = { Text(stringResource(R.string.meals_budget_days_label)) },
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
                                text = stringResource(R.string.meals_budget_missing_items_title, projection.missingItems.size),
                                style = MaterialTheme.typography.titleSmall,
                                color = GymSlutTheme.colors.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            GymSlutTextButton(
                                onClick = {
                                    projection.missingItems.firstOrNull()?.let { onOpenFood(it.food.id) }
                                }
                            ) {
                                Text(stringResource(R.string.meals_budget_open_foods))
                            }
                        }
                        projection.missingItems.forEach { missing ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${FoodLocalization.localizedName(missing.food, locale)}: ${missing.reason.localizedLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                GymSlutTextButton(onClick = { onOpenFood(missing.food.id) }) {
                                    Text(stringResource(R.string.action_open))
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
                            text = stringResource(R.string.meals_budget_slot_weekly, BrlCurrencyFormatter.formatBrl(slotBudget.weeklyTotalBrl)),
                            style = numeric.metricSmall,
                            color = if (slotBudget.isPartial) GymSlutTheme.colors.onSurfaceVariant else GymSlutTheme.colors.primary
                        )
                    }
                    slotBudget.options.forEach { optBudget ->
                        val partialLabel = if (optBudget.isPartial) stringResource(R.string.meals_budget_option_partial_suffix) else ""
                        Text(
                            text = stringResource(
                                R.string.meals_budget_option_line,
                                optBudget.option.name,
                                optBudget.option.occurrencesPerWeek,
                                BrlCurrencyFormatter.formatBrl(optBudget.totalCostBrl),
                                partialLabel
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        optBudget.itemCosts.forEach { itemCost ->
                            val costText = when (val r = itemCost.result) {
                                is PortionCostResult.Calculated -> BrlCurrencyFormatter.formatBrl(r.costBrl)
                                PortionCostResult.MissingPrice -> stringResource(R.string.meals_budget_missing_price)
                                is PortionCostResult.ConversionUnavailable -> stringResource(R.string.meals_budget_conversion_unavailable)
                            }
                            Text(
                                text = "  • ${FoodLocalization.localizedName(itemCost.food, locale)}: $costText",
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
