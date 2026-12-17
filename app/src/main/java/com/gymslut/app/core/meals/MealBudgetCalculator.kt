package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import java.math.BigDecimal
import java.math.MathContext

enum class BudgetMissingReason(val labelPtBr: String) {
    MISSING_PRICE("Sem preço"),
    CONVERSION_UNAVAILABLE("Conversão indisponível")
}

data class BudgetMissingItem(
    val food: FoodItemEntity,
    val reason: BudgetMissingReason
)

data class MealBudgetItemCost(
    val item: MealOptionItemEntity,
    val food: FoodItemEntity,
    val result: PortionCostResult
)

data class MealOptionBudget(
    val option: MealOptionEntity,
    val totalCostBrl: BigDecimal,
    val isPartial: Boolean,
    val missingItems: List<BudgetMissingItem>,
    val itemCosts: List<MealBudgetItemCost>
)

data class MealSlotBudget(
    val slot: MealSlotEntity,
    val options: List<MealOptionBudget>,
    val weeklyTotalBrl: BigDecimal,
    val isPartial: Boolean
)

data class MealPlanBudgetProjection(
    val weeklyTotalBrl: BigDecimal,
    val biweeklyTotalBrl: BigDecimal,
    val monthlyDays: Int,
    val monthlyTotalBrl: BigDecimal,
    val isPartial: Boolean,
    val missingItems: List<BudgetMissingItem>,
    val slots: List<MealSlotBudget>
)

/**
 * Calcula custos por porção, combinação e projeções de orçamento (semanal, quinzenal e mensal
 * por dias configuráveis) usando [BigDecimal] sem arredondamento intermediário.
 */
object MealBudgetCalculator {

    const val DEFAULT_MONTHLY_DAYS = 30

    fun calculateOption(
        option: MealOptionEntity,
        items: List<MealOptionItemEntity>,
        foodsById: Map<Long, FoodItemEntity>,
        pricesByFoodId: Map<Long, FoodPriceEntity>
    ): MealOptionBudget {
        var total = BigDecimal.ZERO
        val itemCosts = mutableListOf<MealBudgetItemCost>()
        val missing = linkedMapOf<Pair<Long, BudgetMissingReason>, BudgetMissingItem>()

        items.forEach { item ->
            val food = foodsById[item.foodItemId] ?: return@forEach
            val price = pricesByFoodId[food.id]
            val res = FoodUnitCostCalculator.calculatePortionCost(
                food = food,
                price = price,
                portionQuantity = item.quantity,
                portionUnit = item.unit,
                portionPrepState = item.prepState
            )
            itemCosts += MealBudgetItemCost(item = item, food = food, result = res)
            when (res) {
                is PortionCostResult.Calculated -> total = total.add(res.costBrl, MathContext.DECIMAL128)
                PortionCostResult.MissingPrice ->
                    missing[food.id to BudgetMissingReason.MISSING_PRICE] =
                        BudgetMissingItem(food, BudgetMissingReason.MISSING_PRICE)
                is PortionCostResult.ConversionUnavailable ->
                    missing[food.id to BudgetMissingReason.CONVERSION_UNAVAILABLE] =
                        BudgetMissingItem(food, BudgetMissingReason.CONVERSION_UNAVAILABLE)
            }
        }

        val missingList = missing.values.toList()
        return MealOptionBudget(
            option = option,
            totalCostBrl = total,
            isPartial = missingList.isNotEmpty(),
            missingItems = missingList,
            itemCosts = itemCosts
        )
    }

    fun projectPlan(
        slots: List<MealSlotEntity>,
        optionsBySlot: Map<Long, List<MealOptionEntity>>,
        itemsByOption: Map<Long, List<MealOptionItemEntity>>,
        foodsById: Map<Long, FoodItemEntity>,
        pricesByFoodId: Map<Long, FoodPriceEntity>,
        monthlyDays: Int = DEFAULT_MONTHLY_DAYS
    ): MealPlanBudgetProjection {
        val safeDays = monthlyDays.coerceIn(1, 90)
        var planWeekly = BigDecimal.ZERO
        val planMissing = linkedMapOf<Pair<Long, BudgetMissingReason>, BudgetMissingItem>()

        val slotBudgets = slots.map { slot ->
            var slotWeekly = BigDecimal.ZERO
            var slotPartial = false
            val optionBudgets = optionsBySlot[slot.id].orEmpty().map { opt ->
                val budget = calculateOption(
                    option = opt,
                    items = itemsByOption[opt.id].orEmpty(),
                    foodsById = foodsById,
                    pricesByFoodId = pricesByFoodId
                )
                if (opt.occurrencesPerWeek > 0) {
                    val occBig = BigDecimal(opt.occurrencesPerWeek)
                    slotWeekly = slotWeekly.add(
                        budget.totalCostBrl.multiply(occBig, MathContext.DECIMAL128),
                        MathContext.DECIMAL128
                    )
                    if (budget.isPartial) {
                        slotPartial = true
                        budget.missingItems.forEach { m ->
                            planMissing[m.food.id to m.reason] = m
                        }
                    }
                }
                budget
            }
            planWeekly = planWeekly.add(slotWeekly, MathContext.DECIMAL128)
            MealSlotBudget(
                slot = slot,
                options = optionBudgets,
                weeklyTotalBrl = slotWeekly,
                isPartial = slotPartial
            )
        }

        val biweekly = planWeekly.multiply(BigDecimal(2), MathContext.DECIMAL128)
        val monthly = planWeekly
            .multiply(BigDecimal(safeDays), MathContext.DECIMAL128)
            .divide(BigDecimal(7), MathContext.DECIMAL128)
        val missingList = planMissing.values.toList()

        return MealPlanBudgetProjection(
            weeklyTotalBrl = planWeekly,
            biweeklyTotalBrl = biweekly,
            monthlyDays = safeDays,
            monthlyTotalBrl = monthly,
            isPartial = missingList.isNotEmpty(),
            missingItems = missingList,
            slots = slotBudgets
        )
    }
}
