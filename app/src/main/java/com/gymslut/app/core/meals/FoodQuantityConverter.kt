package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit

/**
 * Fator de conversão ausente para transformar unidade ou estado de preparo de um alimento.
 */
enum class MissingConversionFactor(val labelPtBr: String) {
    GRAMS_PER_UNIT("gramas por unidade (g/un)"),
    GRAMS_PER_ML("densidade (g/ml)"),
    PREPARED_PER_RAW_FACTOR("rendimento cru → preparado")
}

sealed interface FoodConversionResult {
    data class Success(val quantity: Double) : FoodConversionResult
    data class Unavailable(val missingFactors: Set<MissingConversionFactor>) : FoodConversionResult
}

/**
 * Converte quantidades entre unidades ([FoodUnit]) e estados de preparo ([FoodPrepState])
 * sem jamais estimar fatores ausentes.
 */
object FoodQuantityConverter {

    fun convert(
        food: FoodItemEntity,
        quantity: Double,
        fromUnit: FoodUnit,
        fromPrepState: FoodPrepState,
        toUnit: FoodUnit,
        toPrepState: FoodPrepState
    ): FoodConversionResult {
        require(quantity.isFinite() && quantity >= 0.0) {
            "Quantidade inválida para conversão."
        }

        val missing = linkedSetOf<MissingConversionFactor>()
        var factor = 1.0

        if (fromUnit != toUnit) {
            val toGramsFactor = when (fromUnit) {
                FoodUnit.GRAM -> 1.0
                FoodUnit.UNIT -> food.gramsPerUnit?.takeIf { it.isFinite() && it > 0.0 }
                    ?: run {
                        missing += MissingConversionFactor.GRAMS_PER_UNIT
                        1.0
                    }
                FoodUnit.MILLILITER -> food.gramsPerMl?.takeIf { it.isFinite() && it > 0.0 }
                    ?: run {
                        missing += MissingConversionFactor.GRAMS_PER_ML
                        1.0
                    }
            }
            val fromGramsFactor = when (toUnit) {
                FoodUnit.GRAM -> 1.0
                FoodUnit.UNIT -> food.gramsPerUnit?.takeIf { it.isFinite() && it > 0.0 }
                    ?.let { 1.0 / it }
                    ?: run {
                        missing += MissingConversionFactor.GRAMS_PER_UNIT
                        1.0
                    }
                FoodUnit.MILLILITER -> food.gramsPerMl?.takeIf { it.isFinite() && it > 0.0 }
                    ?.let { 1.0 / it }
                    ?: run {
                        missing += MissingConversionFactor.GRAMS_PER_ML
                        1.0
                    }
            }
            factor *= toGramsFactor * fromGramsFactor
        }

        if (fromPrepState != toPrepState) {
            val prepFactor = food.preparedPerRawFactor?.takeIf { it.isFinite() && it > 0.0 }
            if (prepFactor == null) {
                missing += MissingConversionFactor.PREPARED_PER_RAW_FACTOR
            } else {
                factor *= when {
                    fromPrepState == FoodPrepState.RAW && toPrepState == FoodPrepState.PREPARED -> prepFactor
                    else -> 1.0 / prepFactor
                }
            }
        }

        if (missing.isNotEmpty()) {
            return FoodConversionResult.Unavailable(missing)
        }

        val converted = quantity * factor
        if (!converted.isFinite()) {
            return FoodConversionResult.Unavailable(setOf(MissingConversionFactor.PREPARED_PER_RAW_FACTOR))
        }
        return FoodConversionResult.Success(converted)
    }
}
