package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity

data class MealItemNutrition(
    val item: MealOptionItemEntity,
    val food: FoodItemEntity,
    val result: FoodNutritionResult
)

data class MealOptionNutrition(
    val totalSummary: NutritionSummary,
    val isComplete: Boolean,
    val unavailableItems: List<MealItemNutrition>,
    val itemBreakdowns: List<MealItemNutrition>
)

data class MealWeeklyAverage(
    val totalWeeklySummary: NutritionSummary,
    val dailyAverageSummary: NutritionSummary,
    val totalWeeklyOccurrences: Int,
    val isComplete: Boolean
)

/**
 * Deriva totais nutricionais de uma combinação e médias diárias semanais a partir do catálogo
 * de alimentos, sinalizando explicitamente itens sem conversão disponível.
 */
object MealNutritionCalculator {

    fun calculateOption(
        items: List<Pair<MealOptionItemEntity, FoodItemEntity>>
    ): MealOptionNutrition {
        var total = NutritionSummary.ZERO
        val breakdowns = mutableListOf<MealItemNutrition>()
        val unavailable = mutableListOf<MealItemNutrition>()

        items.forEach { (item, food) ->
            val res = FoodNutritionCalculator.calculateForPortion(
                food = food,
                quantity = item.quantity,
                unit = item.unit,
                prepState = item.prepState
            )
            val entry = MealItemNutrition(item = item, food = food, result = res)
            breakdowns += entry
            when (res) {
                is FoodNutritionResult.Success -> total += res.summary
                is FoodNutritionResult.Unavailable -> unavailable += entry
            }
        }

        return MealOptionNutrition(
            totalSummary = total,
            isComplete = unavailable.isEmpty(),
            unavailableItems = unavailable,
            itemBreakdowns = breakdowns
        )
    }

    fun calculateWeeklyDailyAverage(
        options: List<Pair<MealOptionEntity, MealOptionNutrition>>
    ): MealWeeklyAverage {
        var weeklyTotal = NutritionSummary.ZERO
        var totalOccurrences = 0
        var complete = true

        options.forEach { (option, nutrition) ->
            val occ = option.occurrencesPerWeek.coerceAtLeast(0)
            if (occ > 0) {
                totalOccurrences += occ
                if (!nutrition.isComplete) complete = false
                weeklyTotal += NutritionSummary(
                    kcal = nutrition.totalSummary.kcal * occ,
                    proteinGrams = nutrition.totalSummary.proteinGrams * occ,
                    carbsGrams = nutrition.totalSummary.carbsGrams * occ,
                    fatGrams = nutrition.totalSummary.fatGrams * occ
                )
            }
        }

        val daily = NutritionSummary(
            kcal = weeklyTotal.kcal / 7.0,
            proteinGrams = weeklyTotal.proteinGrams / 7.0,
            carbsGrams = weeklyTotal.carbsGrams / 7.0,
            fatGrams = weeklyTotal.fatGrams / 7.0
        )

        return MealWeeklyAverage(
            totalWeeklySummary = weeklyTotal,
            dailyAverageSummary = daily,
            totalWeeklyOccurrences = totalOccurrences,
            isComplete = complete
        )
    }
}
