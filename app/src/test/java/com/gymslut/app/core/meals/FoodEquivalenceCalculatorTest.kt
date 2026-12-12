package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodEquivalenceCalculatorTest {

    private fun seedFood(key: String, id: Long) =
        FoodSeedData.defaultFoods.first { it.stableKey == key }.copy(id = id)

    @Test
    fun calculate_exactProteinMatch_proposes200gFor10gPer100gSubstitute() {
        val source = FoodItemEntity(
            id = 1L,
            stableKey = "fonte",
            name = "Fonte Proteína",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 100.0,
            proteinGrams = 20.0,
            carbsGrams = 0.0,
            fatGrams = 1.0
        )
        val candidate = FoodItemEntity(
            id = 2L,
            stableKey = "sub",
            name = "Substituto",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 150.0,
            proteinGrams = 10.0,
            carbsGrams = 10.0,
            fatGrams = 5.0
        )

        val result = FoodEquivalenceCalculator.calculate(
            sourceFood = source,
            sourceQuantity = 100.0,
            sourceUnit = FoodUnit.GRAM,
            sourcePrepState = FoodPrepState.RAW,
            candidateFood = candidate,
            criterion = EquivalenceCriterion.PROTEIN
        )

        assertTrue(result is EquivalenceResult.Success)
        val success = result as EquivalenceResult.Success
        assertEquals(200.0, success.exactQuantity, 0.001)
        assertEquals(200.0, success.practicalQuantity, 0.001)
        assertTrue(success.hasHighDivergence)
    }

    @Test
    fun suggestDefaultCriterion_andUnavailableCases_workAsExpected() {
        val chicken = seedFood("frango", 1L)
        val soda = seedFood("coca_cola", 2L)
        val potato = seedFood("batata", 3L)
        val egg = seedFood("ovo", 4L)

        val chickenNut = (FoodNutritionCalculator.calculateForPortion(chicken, 100.0, FoodUnit.GRAM, FoodPrepState.RAW) as FoodNutritionResult.Success).summary
        assertEquals(EquivalenceCriterion.PROTEIN, FoodEquivalenceCalculator.suggestDefaultCriterion(chickenNut))

        // Coca-Cola possui 0g de proteína -> Unavailable
        val zeroProtein = FoodEquivalenceCalculator.calculate(
            sourceFood = chicken,
            sourceQuantity = 100.0,
            sourceUnit = FoodUnit.GRAM,
            sourcePrepState = FoodPrepState.RAW,
            candidateFood = soda,
            criterion = EquivalenceCriterion.PROTEIN
        )
        assertTrue(zeroProtein is EquivalenceResult.Unavailable)

        // Batata sem rendimento cru->preparado -> Unavailable
        val missingYield = FoodEquivalenceCalculator.calculate(
            sourceFood = chicken,
            sourceQuantity = 100.0,
            sourceUnit = FoodUnit.GRAM,
            sourcePrepState = FoodPrepState.RAW,
            candidateFood = potato,
            criterion = EquivalenceCriterion.KCAL,
            targetUnit = FoodUnit.GRAM,
            targetPrepState = FoodPrepState.PREPARED
        )
        assertTrue(missingYield is EquivalenceResult.Unavailable)

        // Frango -> Ovo em unidades (arredondamento 0,5 un)
        val toEggs = FoodEquivalenceCalculator.calculate(
            sourceFood = chicken,
            sourceQuantity = 100.0,
            sourceUnit = FoodUnit.GRAM,
            sourcePrepState = FoodPrepState.RAW,
            candidateFood = egg,
            criterion = EquivalenceCriterion.PROTEIN
        )
        assertTrue(toEggs is EquivalenceResult.Success)
        assertEquals(FoodUnit.UNIT, (toEggs as EquivalenceResult.Success).targetUnit)
        assertEquals(3.5, toEggs.practicalQuantity, 0.001)
    }
}
