package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.entity.FoodPriceEntity

data class ShoppingPortion(
    val quantity: Double,
    val unit: FoodUnit,
    val prepState: FoodPrepState
)

data class ShoppingPurchaseForm(val unit: FoodUnit, val prepState: FoodPrepState)

data class ShoppingListItem(
    val entryKey: String,
    val food: FoodItemEntity,
    val priority: ShoppingPriority,
    val portions: List<ShoppingPortion>,
    val hasPendingConversion: Boolean,
    val checked: Boolean
)

data class ShoppingManualEntry(
    val manualItem: ShoppingManualItemEntity,
    val food: FoodItemEntity
)

data class ShoppingListResult(
    val periodWeeks: Int,
    val hasPlannedFrequencies: Boolean,
    val essentialItems: List<ShoppingListItem>,
    val optionalPlannedItems: List<ShoppingListItem>,
    val manualOptionalItems: List<ShoppingManualEntry>
)

/**
 * Gera lista de compras consolidada a partir das combinações com `occurrencesPerWeek > 0`
 * multiplicadas pelo período (`1`, `2` ou `4` semanas), separando itens essenciais,
 * opcionais planejados e opcionais manuais.
 */
object ShoppingListGenerator {

    fun resolvePurchaseForm(food: FoodItemEntity, price: FoodPriceEntity?): ShoppingPurchaseForm {
        val unit = food.purchaseUnit ?: price?.packageUnit ?: food.referenceUnit
        val prep = food.purchasePrepState ?: price?.packagePrepState ?: food.referencePrepState
        return ShoppingPurchaseForm(unit, prep)
    }

    fun generate(
        options: List<MealOptionEntity>,
        itemsByOption: Map<Long, List<MealOptionItemEntity>>,
        foodsById: Map<Long, FoodItemEntity>,
        preferencesByFoodId: Map<Long, ShoppingPriority>,
        manualItems: List<ShoppingManualItemEntity>,
        checkedByKey: Map<String, Boolean>,
        periodWeeks: Int,
        purchaseFormsByFoodId: Map<Long, ShoppingPurchaseForm> = emptyMap()
    ): ShoppingListResult {
        require(periodWeeks in listOf(1, 2, 4)) {
            "Período de compras deve ser 1, 2 ou 4 semanas."
        }

        val activeOptions = options.filter { it.occurrencesPerWeek > 0 }
        val hasPlanned = activeOptions.isNotEmpty()

        val rawPortionsByFoodId = linkedMapOf<Long, MutableList<ShoppingPortion>>()
        activeOptions.forEach { option ->
            val multiplier = option.occurrencesPerWeek.toDouble() * periodWeeks.toDouble()
            itemsByOption[option.id].orEmpty().forEach { item ->
                val list = rawPortionsByFoodId.getOrPut(item.foodItemId) { mutableListOf() }
                list += ShoppingPortion(
                    quantity = item.quantity * multiplier,
                    unit = item.unit,
                    prepState = item.prepState
                )
            }
        }

        val plannedItems = rawPortionsByFoodId.mapNotNull { (foodId, rawList) ->
            val food = foodsById[foodId] ?: return@mapNotNull null
            val (consolidated, pendingConversion) = consolidatePortions(
                food,
                rawList,
                purchaseFormsByFoodId[foodId] ?: resolvePurchaseForm(food, null)
            )
            val entryKey = "food_$foodId"
            ShoppingListItem(
                entryKey = entryKey,
                food = food,
                priority = preferencesByFoodId[foodId] ?: ShoppingPriority.ESSENTIAL,
                portions = consolidated,
                hasPendingConversion = pendingConversion,
                checked = checkedByKey[entryKey] == true
            )
        }.sortedBy { it.food.name.lowercase() }

        val manualEntries = manualItems.mapNotNull { manual ->
            val food = foodsById[manual.foodItemId] ?: return@mapNotNull null
            ShoppingManualEntry(manualItem = manual, food = food)
        }

        return ShoppingListResult(
            periodWeeks = periodWeeks,
            hasPlannedFrequencies = hasPlanned,
            essentialItems = plannedItems.filter { it.priority == ShoppingPriority.ESSENTIAL },
            optionalPlannedItems = plannedItems.filter { it.priority == ShoppingPriority.OPTIONAL },
            manualOptionalItems = manualEntries
        )
    }

    private fun consolidatePortions(
        food: FoodItemEntity,
        rawList: List<ShoppingPortion>,
        target: ShoppingPurchaseForm
    ): Pair<List<ShoppingPortion>, Boolean> {
        var targetTotal = 0.0
        var hasTargetPortion = false
        val unconverted = linkedMapOf<Pair<FoodUnit, FoodPrepState>, Double>()
        var pending = false

        rawList.forEach { portion ->
            when (
                val res = FoodQuantityConverter.convert(
                    food = food,
                    quantity = portion.quantity,
                    fromUnit = portion.unit,
                    fromPrepState = portion.prepState,
                    toUnit = target.unit,
                    toPrepState = target.prepState
                )
            ) {
                is FoodConversionResult.Success -> {
                    targetTotal += res.quantity
                    hasTargetPortion = true
                }
                is FoodConversionResult.Unavailable -> {
                    pending = true
                    val key = portion.unit to portion.prepState
                    unconverted[key] = (unconverted[key] ?: 0.0) + portion.quantity
                }
            }
        }

        val result = mutableListOf<ShoppingPortion>()
        if (hasTargetPortion) {
            result += ShoppingPortion(targetTotal, target.unit, target.prepState)
        }
        unconverted.forEach { (unitPrep, qty) ->
            result += ShoppingPortion(qty, unitPrep.first, unitPrep.second)
        }
        return result to pending
    }
}
