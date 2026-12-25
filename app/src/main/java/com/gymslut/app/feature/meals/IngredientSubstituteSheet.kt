package com.gymslut.app.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.EquivalenceCriterion
import com.gymslut.app.core.meals.EquivalenceResult
import com.gymslut.app.core.meals.FoodEquivalenceCalculator
import com.gymslut.app.core.meals.FoodNutritionCalculator
import com.gymslut.app.core.meals.FoodNutritionResult
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
import com.gymslut.app.data.model.normalizePtBrSearch
import java.util.Locale
import kotlin.math.round

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IngredientSubstituteSheet(
    sourceItem: MealOptionEditorItemUi,
    sourceQuantity: Double,
    allFoods: List<FoodItemEntity>,
    canSaveAsVariation: Boolean,
    onDismiss: () -> Unit,
    onApplyInPlace: (candidate: FoodItemEntity, quantity: Double, unit: FoodUnit, prepState: FoodPrepState) -> Unit,
    onSaveAsVariation: (candidate: FoodItemEntity, quantity: Double, unit: FoodUnit, prepState: FoodPrepState) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    val defaultCriterion = remember(sourceItem.localId, sourceQuantity) {
        when (
            val nut = FoodNutritionCalculator.calculateForPortion(
                sourceItem.food,
                sourceQuantity,
                sourceItem.unit,
                sourceItem.prepState
            )
        ) {
            is FoodNutritionResult.Success -> FoodEquivalenceCalculator.suggestDefaultCriterion(nut.summary)
            is FoodNutritionResult.Unavailable -> EquivalenceCriterion.KCAL
        }
    }

    var criterion by remember(sourceItem.localId) { mutableStateOf(defaultCriterion) }
    var sameCategoryOnly by remember(sourceItem.localId) { mutableStateOf(true) }
    var searchQuery by remember(sourceItem.localId) { mutableStateOf("") }
    var selectedCandidate by remember(sourceItem.localId) { mutableStateOf<FoodItemEntity?>(null) }
    var targetUnit by remember(selectedCandidate?.id) {
        mutableStateOf(selectedCandidate?.referenceUnit ?: FoodUnit.GRAM)
    }
    var targetPrepState by remember(selectedCandidate?.id) {
        mutableStateOf(selectedCandidate?.referencePrepState ?: FoodPrepState.RAW)
    }

    val cleanQuery = searchQuery.trim().normalizePtBrSearch()
    val candidates = remember(allFoods, sourceItem.food.id, sameCategoryOnly, cleanQuery) {
        allFoods.filter { food ->
            food.id != sourceItem.food.id &&
                (!sameCategoryOnly || food.category == sourceItem.food.category) &&
                food.matchesSearchQuery(cleanQuery)
        }
    }

    val previewResult = selectedCandidate?.let { candidate ->
        FoodEquivalenceCalculator.calculate(
            sourceFood = sourceItem.food,
            sourceQuantity = sourceQuantity,
            sourceUnit = sourceItem.unit,
            sourcePrepState = sourceItem.prepState,
            candidateFood = candidate,
            criterion = criterion,
            targetUnit = targetUnit,
            targetPrepState = targetPrepState
        )
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (selectedCandidate == null) {
            stringResource(R.string.meals_substitute_title, FoodLocalization.localizedName(sourceItem.food, locale))
        } else {
            stringResource(R.string.meals_substitute_preview_title, FoodLocalization.localizedName(selectedCandidate!!, locale))
        },
        text = {
            if (selectedCandidate == null) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        GymSlutFilterChip(
                            selected = sameCategoryOnly,
                            onClick = { sameCategoryOnly = true },
                            label = stringResource(R.string.meals_substitute_same_category)
                        )
                        GymSlutFilterChip(
                            selected = !sameCategoryOnly,
                            onClick = { sameCategoryOnly = false },
                            label = stringResource(R.string.meals_substitute_all_foods)
                        )
                    }
                    GymSlutTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.meals_substitute_search_placeholder)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        items(candidates, key = { it.id }) { candidate ->
                            val quickResult = FoodEquivalenceCalculator.calculate(
                                sourceFood = sourceItem.food,
                                sourceQuantity = sourceQuantity,
                                sourceUnit = sourceItem.unit,
                                sourcePrepState = sourceItem.prepState,
                                candidateFood = candidate,
                                criterion = criterion
                            )
                            val title = localizedFoodTitleDash(candidate, locale)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCandidate = candidate }
                                    .padding(vertical = spacing.sm),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        candidate.category.localizedLabel(locale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                                when (quickResult) {
                                    is EquivalenceResult.Success -> GymSlutStatusBadge(
                                        text = "${formatEqNum(quickResult.practicalQuantity)} ${quickResult.targetUnit.localizedSymbol(locale)}"
                                    )
                                    is EquivalenceResult.Unavailable -> GymSlutStatusBadge(text = stringResource(R.string.meals_substitute_unavailable))
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(stringResource(R.string.meals_substitute_criterion_label), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        EquivalenceCriterion.entries.forEach { c ->
                            GymSlutFilterChip(
                                selected = criterion == c,
                                onClick = { criterion = c },
                                label = c.localizedLabel()
                            )
                        }
                    }

                    Text(stringResource(R.string.meals_substitute_target_unit_prep), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        FoodUnit.entries.forEach { u ->
                            GymSlutFilterChip(
                                selected = targetUnit == u,
                                onClick = { targetUnit = u },
                                label = u.localizedSymbol(locale)
                            )
                        }
                        FoodPrepState.entries.forEach { p ->
                            GymSlutFilterChip(
                                selected = targetPrepState == p,
                                onClick = { targetPrepState = p },
                                label = p.localizedLabel(locale)
                            )
                        }
                    }

                    when (previewResult) {
                        is EquivalenceResult.Unavailable -> Text(
                            text = stringResource(R.string.meals_substitute_unavailable_reason, previewResult.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
                        )
                        is EquivalenceResult.Success -> {
                            Text(
                                text = stringResource(
                                    R.string.meals_substitute_equivalent_portion,
                                    formatEqNum(previewResult.practicalQuantity),
                                    previewResult.targetUnit.localizedSymbol(locale),
                                    previewResult.targetPrepState.localizedLabel(locale)
                                ),
                                style = numeric.metricMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = GymSlutTheme.colors.primary
                            )
                            Text(
                                text = stringResource(
                                    R.string.meals_substitute_before,
                                    stringResource(
                                        R.string.meals_macros_compact,
                                        formatEqNum(previewResult.sourceSummary.kcal),
                                        formatEqNum(previewResult.sourceSummary.proteinGrams),
                                        formatEqNum(previewResult.sourceSummary.carbsGrams),
                                        formatEqNum(previewResult.sourceSummary.fatGrams)
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = stringResource(
                                    R.string.meals_substitute_after,
                                    stringResource(
                                        R.string.meals_macros_compact,
                                        formatEqNum(previewResult.candidateSummary.kcal),
                                        formatEqNum(previewResult.candidateSummary.proteinGrams),
                                        formatEqNum(previewResult.candidateSummary.carbsGrams),
                                        formatEqNum(previewResult.candidateSummary.fatGrams)
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (previewResult.hasHighDivergence) {
                                val significant = stringResource(R.string.meals_substitute_significant)
                                val alerts = previewResult.divergences
                                    .filter { it.isHighDivergence }
                                    .map { div ->
                                        val pct = div.relativeDiff?.let { "${round(it * 100).toInt()}%" } ?: significant
                                        "${div.criterion.localizedLabel()} ($pct)"
                                    }
                                    .joinToString()
                                Text(
                                    text = stringResource(R.string.meals_substitute_divergence_alert, alerts),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.error
                                )
                            }

                            GymSlutPrimaryButton(
                                onClick = {
                                    onApplyInPlace(
                                        selectedCandidate!!,
                                        previewResult.practicalQuantity,
                                        previewResult.targetUnit,
                                        previewResult.targetPrepState
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.meals_substitute_apply))
                            }
                            if (canSaveAsVariation) {
                                GymSlutSecondaryButton(
                                    onClick = {
                                        onSaveAsVariation(
                                            selectedCandidate!!,
                                            previewResult.practicalQuantity,
                                            previewResult.targetUnit,
                                            previewResult.targetPrepState
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.meals_substitute_save_variation))
                                }
                            }
                        }
                        null -> Unit
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (selectedCandidate != null) {
                GymSlutTextButton(onClick = { selectedCandidate = null }) {
                    Text(stringResource(R.string.meals_action_back))
                }
            }
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun formatEqNum(value: Double): String {
    val rounded = round(value * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rounded)
    }
}
