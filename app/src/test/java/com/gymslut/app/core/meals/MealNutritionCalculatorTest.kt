package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealNutritionCalculatorTest {

    private fun seedFood(key: String, id: Long) =
        FoodSeedData.defaultFoods.first { it.stableKey == key }.copy(id = id)

    @Test
    fun calculateOption_andWeeklyAverage_handleCompleteAndPartialItems() {
        val rice = seedFood("arroz", 1L) // 250g PREPARED -> 100g RAW = 358 kcal
        val chicken = seedFood("frango", 2L) // 150g PREPARED -> 200g RAW = 238 kcal
        val potato = seedFood("batata", 3L) // preparedPerRawFactor = null

        val completeOpt = MealOptionEntity(id = 10L, mealSlotId = 1L, name = "Opção A", orderIndex = 0, occurrencesPerWeek = 3)
        val completeNutrition = MealNutritionCalculator.calculateOption(
            listOf(
                MealOptionItemEntity(1L, 10L, 1L, 0, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to rice,
                MealOptionItemEntity(2L, 10L, 2L, 1, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to chicken
            )
        )
        assertTrue(completeNutrition.isComplete)
        assertTrue(completeNutrition.unavailableItems.isEmpty())
        assertEquals(596.0, completeNutrition.totalSummary.kcal, 0.1)

        val partialOpt = MealOptionEntity(id = 11L, mealSlotId = 1L, name = "Opção B", orderIndex = 1, occurrencesPerWeek = 4)
        val partialNutrition = MealNutritionCalculator.calculateOption(
            listOf(
                MealOptionItemEntity(3L, 11L, 3L, 0, 200.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to potato,
                MealOptionItemEntity(4L, 11L, 2L, 1, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to chicken
            )
        )
        assertFalse(partialNutrition.isComplete)
        assertEquals(1, partialNutrition.unavailableItems.size)
        assertEquals("Batata", partialNutrition.unavailableItems.first().food.name)
        assertEquals(238.0, partialNutrition.totalSummary.kcal, 0.1)

        val weekly = MealNutritionCalculator.calculateWeeklyDailyAverage(
            listOf(completeOpt to completeNutrition, partialOpt to partialNutrition)
        )
        assertEquals(7, weekly.totalWeeklyOccurrences)
        assertFalse(weekly.isComplete)
        assertEquals((596.0 * 3 + 238.0 * 4) / 7.0, weekly.dailyAverageSummary.kcal, 0.1)
    }
}
