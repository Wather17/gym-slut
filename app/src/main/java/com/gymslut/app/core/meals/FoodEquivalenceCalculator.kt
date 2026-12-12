package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import kotlin.math.abs
import kotlin.math.round

enum class EquivalenceCriterion(val labelPtBr: String) {
    KCAL("Calorias"),
    PROTEIN("Proteína"),
    CARBS("Carbo"),
    FAT("Gordura")
}

data class NutrientDivergence(
    val criterion: EquivalenceCriterion,
    val before: Double,
    val after: Double,
    val delta: Double,
    val relativeDiff: Double?,
    val isHighDivergence: Boolean
)

sealed interface EquivalenceResult {
    data class Success(
        val criterion: EquivalenceCriterion,
        val targetValue: Double,
        val exactQuantity: Double,
        val practicalQuantity: Double,
        val targetUnit: FoodUnit,
        val targetPrepState: FoodPrepState,
        val sourceSummary: NutritionSummary,
        val candidateSummary: NutritionSummary,
        val divergences: List<NutrientDivergence>,
        val hasHighDivergence: Boolean
    ) : EquivalenceResult

    data class Unavailable(val reason: String) : EquivalenceResult
}

/**
 * Calcula porções equivalentes entre alimentos segundo um critério nutricional explícito,
 * arredonda de forma prática e destaca divergências > 15% nos demais nutrientes.
 */
object FoodEquivalenceCalculator {

    private const val EPSILON = 1e-9

    fun suggestDefaultCriterion(sourceSummary: NutritionSummary): EquivalenceCriterion {
        val proteinKcal = sourceSummary.proteinGrams * 4.0
        val carbsKcal = sourceSummary.carbsGrams * 4.0
        val fatKcal = sourceSummary.fatGrams * 9.0
        val entries = listOf(
            EquivalenceCriterion.PROTEIN to proteinKcal,
            EquivalenceCriterion.CARBS to carbsKcal,
            EquivalenceCriterion.FAT to fatKcal
        )
        val maxVal = entries.maxOf { it.second }
        if (maxVal <= EPSILON) return EquivalenceCriterion.KCAL
        val winners = entries.filter { abs(it.second - maxVal) <= EPSILON }
        return if (winners.size == 1) winners.first().first else EquivalenceCriterion.KCAL
    }

    fun calculate(
        sourceFood: FoodItemEntity,
        sourceQuantity: Double,
        sourceUnit: FoodUnit,
        sourcePrepState: FoodPrepState,
        candidateFood: FoodItemEntity,
        criterion: EquivalenceCriterion,
        targetUnit: FoodUnit = candidateFood.referenceUnit,
        targetPrepState: FoodPrepState = candidateFood.referencePrepState
    ): EquivalenceResult {
        if (!sourceQuantity.isFinite() || sourceQuantity <= 0.0) {
            return EquivalenceResult.Unavailable("Quantidade de origem inválida.")
        }

        val sourceNutrition = when (
            val res = FoodNutritionCalculator.calculateForPortion(
                food = sourceFood,
                quantity = sourceQuantity,
                unit = sourceUnit,
                prepState = sourcePrepState
            )
        ) {
            is FoodNutritionResult.Unavailable ->
                return EquivalenceResult.Unavailable(
                    "Conversão indisponível na origem: falta ${res.missingFactors.joinToString { it.labelPtBr }}."
                )
            is FoodNutritionResult.Success -> res.summary
        }

        val targetValue = valueFor(sourceNutrition, criterion)
        if (!targetValue.isFinite() || targetValue <= EPSILON) {
            return EquivalenceResult.Unavailable(
                "O item de origem possui 0 de ${criterion.labelPtBr.lowercase()}."
            )
        }

        val unitNutrition = when (
            val res = FoodNutritionCalculator.calculateForPortion(
                food = candidateFood,
                quantity = 1.0,
                unit = targetUnit,
                prepState = targetPrepState
            )
        ) {
            is FoodNutritionResult.Unavailable ->
                return EquivalenceResult.Unavailable(
                    "Conversão indisponível no substituto: falta ${res.missingFactors.joinToString { it.labelPtBr }}."
                )
            is FoodNutritionResult.Success -> res.summary
        }

        val nutrientPerUnit = valueFor(unitNutrition, criterion)
        if (!nutrientPerUnit.isFinite() || nutrientPerUnit <= EPSILON) {
            return EquivalenceResult.Unavailable(
                "\"${candidateFood.name}\" possui 0 de ${criterion.labelPtBr.lowercase()}."
            )
        }

        val exactQuantity = targetValue / nutrientPerUnit
        if (!exactQuantity.isFinite() || exactQuantity <= 0.0) {
            return EquivalenceResult.Unavailable("Não foi possível calcular uma porção equivalente válida.")
        }

        val practicalQuantity = roundPractical(exactQuantity, targetUnit)
        val candidateSummary = when (
            val res = FoodNutritionCalculator.calculateForPortion(
                food = candidateFood,
                quantity = practicalQuantity,
                unit = targetUnit,
                prepState = targetPrepState
            )
        ) {
            is FoodNutritionResult.Unavailable ->
                return EquivalenceResult.Unavailable("Conversão indisponível para a porção calculada.")
            is FoodNutritionResult.Success -> res.summary
        }

        val divergences = EquivalenceCriterion.entries
            .filter { it != criterion }
            .map { other ->
                val before = valueFor(sourceNutrition, other)
                val after = valueFor(candidateSummary, other)
                val delta = after - before
                val relDiff = if (before > EPSILON) abs(delta) / before else null
                val high = if (relDiff != null) {
                    relDiff > 0.15
                } else {
                    if (other == EquivalenceCriterion.KCAL) abs(delta) >= 50.0 else abs(delta) >= 5.0
                }
                NutrientDivergence(
                    criterion = other,
                    before = before,
                    after = after,
                    delta = delta,
                    relativeDiff = relDiff,
                    isHighDivergence = high
                )
            }

        return EquivalenceResult.Success(
            criterion = criterion,
            targetValue = targetValue,
            exactQuantity = exactQuantity,
            practicalQuantity = practicalQuantity,
            targetUnit = targetUnit,
            targetPrepState = targetPrepState,
            sourceSummary = sourceNutrition,
            candidateSummary = candidateSummary,
            divergences = divergences,
            hasHighDivergence = divergences.any { it.isHighDivergence }
        )
    }

    private fun roundPractical(exact: Double, unit: FoodUnit): Double = when (unit) {
        FoodUnit.UNIT -> (round(exact * 2.0) / 2.0).coerceAtLeast(0.5)
        FoodUnit.GRAM,
        FoodUnit.MILLILITER -> if (exact < 10.0) {
            (round(exact * 2.0) / 2.0).coerceAtLeast(0.5)
        } else {
            round(exact).coerceAtLeast(1.0)
        }
    }

    private fun valueFor(summary: NutritionSummary, criterion: EquivalenceCriterion): Double = when (criterion) {
        EquivalenceCriterion.KCAL -> summary.kcal
        EquivalenceCriterion.PROTEIN -> summary.proteinGrams
        EquivalenceCriterion.CARBS -> summary.carbsGrams
        EquivalenceCriterion.FAT -> summary.fatGrams
    }
}
