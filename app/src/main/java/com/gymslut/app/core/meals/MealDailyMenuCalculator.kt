package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealSlotEntity

data class MealDailyMenuEntry(
    val slot: MealSlotEntity,
    val option: MealOptionEntity?,
    val nutrition: MealOptionNutrition?
)

data class MealDailyMenu(
    val dayOfWeek: Int,
    val entries: List<MealDailyMenuEntry>,
    val total: NutritionSummary,
    val isComplete: Boolean
)

object MealDailyMenuCalculator {
    fun calculate(
        dayOfWeek: Int,
        slots: List<MealSlotEntity>,
        schedules: List<MealDayScheduleEntity>,
        optionsById: Map<Long, MealOptionEntity>,
        nutritionByOptionId: Map<Long, MealOptionNutrition>
    ): MealDailyMenu {
        require(dayOfWeek in 1..7)
        val entries = slots.map { slot ->
            val schedule = schedules.firstOrNull { it.mealSlotId == slot.id && it.dayOfWeek == dayOfWeek }
            val option = schedule?.mealOptionId?.let(optionsById::get)
            MealDailyMenuEntry(slot, option, option?.id?.let(nutritionByOptionId::get))
        }
        var total = NutritionSummary.ZERO
        var complete = true
        entries.forEach { entry ->
            if (entry.option != null) {
                val nutrition = entry.nutrition
                if (nutrition == null || !nutrition.isComplete) complete = false
                if (nutrition != null) total += nutrition.totalSummary
            }
        }
        return MealDailyMenu(dayOfWeek, entries, total, complete)
    }
}
