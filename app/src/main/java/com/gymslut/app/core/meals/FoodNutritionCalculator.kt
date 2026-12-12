package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit

data class NutritionSummary(
    val kcal: Double,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double
) {
    operator fun plus(other: NutritionSummary): NutritionSummary = NutritionSummary(
        kcal = kcal + other.kcal,
        proteinGrams = proteinGrams + other.proteinGrams,
        carbsGrams = carbsGrams + other.carbsGrams,
        fatGrams = fatGrams + other.fatGrams
    )

    companion object {
        val ZERO = NutritionSummary(0.0, 0.0, 0.0, 0.0)
    }
}

sealed interface FoodNutritionResult {
    data class Success(
        val summary: NutritionSummary,
        val equivalentReferenceQuantity: Double
    ) : FoodNutritionResult

    data class Unavailable(val missingFactors: Set<MissingConversionFactor>) : FoodNutritionResult
}

/**
 * Calcula calorias e macronutrientes de uma porção convertendo-a para a base nutricional
 * explícita do alimento (conservando os nutrientes totais da porção original no rendimento).
 */
object FoodNutritionCalculator {

    fun calculateForPortion(
        food: FoodItemEntity,
        quantity: Double,
        unit: FoodUnit,
        prepState: FoodPrepState
    ): FoodNutritionResult {
        require(food.referenceQuantity.isFinite() && food.referenceQuantity > 0.0) {
            "Quantidade de referência do alimento inválida."
        }
        return when (
            val conversion = FoodQuantityConverter.convert(
                food = food,
                quantity = quantity,
                fromUnit = unit,
                fromPrepState = prepState,
                toUnit = food.referenceUnit,
                toPrepState = food.referencePrepState
            )
        ) {
            is FoodConversionResult.Unavailable -> FoodNutritionResult.Unavailable(conversion.missingFactors)
            is FoodConversionResult.Success -> {
                val ratio = conversion.quantity / food.referenceQuantity
                FoodNutritionResult.Success(
                    summary = NutritionSummary(
                        kcal = food.kcal * ratio,
                        proteinGrams = food.proteinGrams * ratio,
                        carbsGrams = food.carbsGrams * ratio,
                        fatGrams = food.fatGrams * ratio
                    ),
                    equivalentReferenceQuantity = conversion.quantity
                )
            }
        }
    }
}
