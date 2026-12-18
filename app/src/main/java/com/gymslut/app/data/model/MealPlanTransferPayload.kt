package com.gymslut.app.data.model

import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import kotlinx.serialization.Serializable

@Serializable
data class MealPlanTransferPayload(
    val schemaVersion: Int? = null,
    val plan: MealPlanTransferPlanDto,
    val foods: List<MealPlanTransferFoodDto> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class MealPlanTransferPlanDto(
    val name: String,
    val notes: String? = null,
    val meals: List<MealPlanTransferMealDto>,
    val targetKcal: Double? = null,
    val targetProteinGrams: Double? = null,
    val targetCarbsGrams: Double? = null,
    val targetFatGrams: Double? = null
)

@Serializable
data class MealPlanTransferMealDto(
    val mealType: MealType,
    val label: String,
    val options: List<MealPlanTransferOptionDto>
)

@Serializable
data class MealPlanTransferOptionDto(
    val name: String,
    val occurrencesPerWeek: Int = 0,
    val prepTimeMinutes: Int? = null,
    val practicalityLevel: MealPracticality? = null,
    val yieldServings: Double? = null,
    val notes: String? = null,
    val assignedDays: List<Int>? = null,
    val items: List<MealPlanTransferItemDto>
)

@Serializable
data class MealPlanTransferItemDto(
    val foodKey: String? = null,
    val foodName: String,
    val foodVariant: String? = null,
    val quantity: Double,
    val unit: FoodUnit,
    val prepState: FoodPrepState
)

@Serializable
data class MealPlanTransferFoodDto(
    val stableKey: String? = null,
    val name: String,
    val variant: String? = null,
    val category: FoodCategory = FoodCategory.OTHER,
    val referenceQuantity: Double,
    val referenceUnit: FoodUnit,
    val referencePrepState: FoodPrepState,
    val kcal: Double,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val gramsPerUnit: Double? = null,
    val gramsPerMl: Double? = null,
    val preparedPerRawFactor: Double? = null,
    val notes: String? = null
)

class MealPlanTransferValidationException(message: String) : IllegalArgumentException(message)
