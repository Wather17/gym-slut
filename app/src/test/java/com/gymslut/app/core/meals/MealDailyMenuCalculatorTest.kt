package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealDailyMenuCalculatorTest {
    @Test
    fun computesSelectedDayTotalsAndMarksUnavailableNutritionPartial() {
        val plan = MealPlanEntity(id = 1, name = "Plano")
        val slot1 = MealSlotEntity(id = 10, mealPlanId = plan.id, mealType = MealType.BREAKFAST, label = "Café", orderIndex = 0)
        val slot2 = MealSlotEntity(id = 11, mealPlanId = plan.id, mealType = MealType.LUNCH, label = "Almoço", orderIndex = 1)
        val option = MealOptionEntity(id = 20, mealSlotId = slot1.id, name = "Ovos", orderIndex = 0)
        val nutrition = MealOptionNutrition(
            totalSummary = NutritionSummary(200.0, 12.0, 20.0, 5.0),
            isComplete = true,
            unavailableItems = emptyList(),
            itemBreakdowns = emptyList()
        )
        val menu = MealDailyMenuCalculator.calculate(
            dayOfWeek = 3,
            slots = listOf(slot1, slot2),
            schedules = listOf(MealDayScheduleEntity(mealPlanId = 1, mealSlotId = 10, dayOfWeek = 3, mealOptionId = 20)),
            optionsById = mapOf(option.id to option),
            nutritionByOptionId = mapOf(option.id to nutrition)
        )
        assertEquals(200.0, menu.total.kcal, 0.001)
        assertEquals(12.0, menu.total.proteinGrams, 0.001)
        assertEquals(2, menu.entries.size)
        assertTrue(menu.isComplete)

        val partial = nutrition.copy(isComplete = false)
        val partialMenu = MealDailyMenuCalculator.calculate(
            3, listOf(slot1), listOf(MealDayScheduleEntity(mealPlanId = 1, mealSlotId = 10, dayOfWeek = 3, mealOptionId = 20)),
            mapOf(option.id to option), mapOf(option.id to partial)
        )
        assertFalse(partialMenu.isComplete)
    }
}
