package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodConversionAndNutritionTest {

    private fun seedFood(key: String) = FoodSeedData.defaultFoods.first { it.stableKey == key }

    @Test
    fun convert_ricePreparedToRaw_preservesTotalNutrients() {
        val rice = seedFood("arroz") // 100g RAW = 358 kcal, preparedPerRawFactor = 2.5
        val result = FoodNutritionCalculator.calculateForPortion(
            food = rice,
            quantity = 250.0,
            unit = FoodUnit.GRAM,
            prepState = FoodPrepState.PREPARED
        )
        assertTrue(result is FoodNutritionResult.Success)
        val success = result as FoodNutritionResult.Success
        assertEquals(100.0, success.equivalentReferenceQuantity, 0.001)
        assertEquals(358.0, success.summary.kcal, 0.001)
        assertEquals(7.2, success.summary.proteinGrams, 0.001)
        assertEquals(78.8, success.summary.carbsGrams, 0.001)
    }

    @Test
    fun convert_eggUnitsToGrams_andCoffeeMlToGrams() {
        val egg = seedFood("ovo") // 1 un RAW = 50g
        val grams = FoodQuantityConverter.convert(
            food = egg,
            quantity = 2.0,
            fromUnit = FoodUnit.UNIT,
            fromPrepState = FoodPrepState.RAW,
            toUnit = FoodUnit.GRAM,
            toPrepState = FoodPrepState.RAW
        )
        assertEquals(100.0, (grams as FoodConversionResult.Success).quantity, 0.001)

        val coffee = seedFood("cafe") // 100ml PREPARED, 1.0 g/ml
        val coffeeGrams = FoodQuantityConverter.convert(
            food = coffee,
            quantity = 150.0,
            fromUnit = FoodUnit.MILLILITER,
            fromPrepState = FoodPrepState.PREPARED,
            toUnit = FoodUnit.GRAM,
            toPrepState = FoodPrepState.PREPARED
        )
        assertEquals(150.0, (coffeeGrams as FoodConversionResult.Success).quantity, 0.001)
    }

    @Test
    fun convert_missingFactors_returnsUnavailableWithoutEstimating() {
        val potato = seedFood("batata") // preparedPerRawFactor = null
        val prepResult = FoodNutritionCalculator.calculateForPortion(
            food = potato,
            quantity = 150.0,
            unit = FoodUnit.GRAM,
            prepState = FoodPrepState.PREPARED
        )
        assertTrue(prepResult is FoodNutritionResult.Unavailable)
        assertEquals(
            setOf(MissingConversionFactor.PREPARED_PER_RAW_FACTOR),
            (prepResult as FoodNutritionResult.Unavailable).missingFactors
        )

        val unitAndPrep = FoodQuantityConverter.convert(
            food = potato,
            quantity = 1.0,
            fromUnit = FoodUnit.UNIT,
            fromPrepState = FoodPrepState.PREPARED,
            toUnit = FoodUnit.MILLILITER,
            toPrepState = FoodPrepState.RAW
        )
        assertTrue(unitAndPrep is FoodConversionResult.Unavailable)
        assertEquals(
            setOf(
                MissingConversionFactor.GRAMS_PER_UNIT,
                MissingConversionFactor.GRAMS_PER_ML,
                MissingConversionFactor.PREPARED_PER_RAW_FACTOR
            ),
            (unitAndPrep as FoodConversionResult.Unavailable).missingFactors
        )
    }
}
