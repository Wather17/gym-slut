package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealBudgetCalculatorTest {

    private fun seedFood(key: String, id: Long) =
        FoodSeedData.defaultFoods.first { it.stableKey == key }.copy(id = id)

    @Test
    fun calculateOptionAndProjectPlan_computeExactWeeklyBiweeklyMonthly_andIgnoreZeroOccurrences() {
        val egg = seedFood("ovo", 1L) // 2 un * R$ 0,80 = R$ 1,60
        val chicken = seedFood("frango", 2L) // 100g cru * R$ 20,00/1000g = R$ 2,00
        val rice = seedFood("arroz", 3L) // 250g cozido (fator 2.5 = 100g cru) * R$ 50,00/1000g = R$ 5,00
        val potato = seedFood("batata", 4L) // sem preço, mas usada apenas na opção 0x

        val slot = MealSlotEntity(10L, 1L, MealType.LUNCH, "Almoço", 0)
        val optA = MealOptionEntity(100L, 10L, "Opção A", 0, occurrencesPerWeek = 2) // R$ 3,60 * 2 = 7,20
        val optB = MealOptionEntity(101L, 10L, "Opção B", 1, occurrencesPerWeek = 3) // R$ 5,00 * 3 = 15,00
        val optC = MealOptionEntity(102L, 10L, "Opção C", 2, occurrencesPerWeek = 0) // 0x não marca parcial!

        val projection = MealBudgetCalculator.projectPlan(
            slots = listOf(slot),
            optionsBySlot = mapOf(10L to listOf(optA, optB, optC)),
            itemsByOption = mapOf(
                100L to listOf(
                    MealOptionItemEntity(1L, 100L, 1L, 0, 2.0, FoodUnit.UNIT, FoodPrepState.RAW),
                    MealOptionItemEntity(2L, 100L, 2L, 1, 100.0, FoodUnit.GRAM, FoodPrepState.RAW)
                ),
                101L to listOf(
                    MealOptionItemEntity(3L, 101L, 3L, 0, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
                ),
                102L to listOf(
                    MealOptionItemEntity(4L, 102L, 4L, 0, 200.0, FoodUnit.GRAM, FoodPrepState.RAW)
                )
            ),
            foodsById = mapOf(1L to egg, 2L to chicken, 3L to rice, 4L to potato),
            pricesByFoodId = mapOf(
                1L to FoodPriceEntity(1L, 2400L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW),
                2L to FoodPriceEntity(2L, 2000L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW),
                3L to FoodPriceEntity(3L, 5000L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW)
            ),
            monthlyDays = 28
        )

        assertFalse(projection.isPartial)
        assertTrue(projection.missingItems.isEmpty())
        assertEquals("R$ 3,60", BrlCurrencyFormatter.formatBrl(projection.slots.first().options[0].totalCostBrl))
        assertEquals("R$ 22,20", BrlCurrencyFormatter.formatBrl(projection.weeklyTotalBrl))
        assertEquals("R$ 44,40", BrlCurrencyFormatter.formatBrl(projection.biweeklyTotalBrl))
        assertEquals("R$ 88,80", BrlCurrencyFormatter.formatBrl(projection.monthlyTotalBrl))
    }

    @Test
    fun projectPlan_marksPartialWhenActiveOptionHasMissingPriceOrUnavailableConversion() {
        val potato = seedFood("batata", 4L)
        val slot = MealSlotEntity(10L, 1L, MealType.LUNCH, "Almoço", 0)
        val opt = MealOptionEntity(100L, 10L, "Opção A", 0, occurrencesPerWeek = 2)

        val missingPriceProj = MealBudgetCalculator.projectPlan(
            slots = listOf(slot),
            optionsBySlot = mapOf(10L to listOf(opt)),
            itemsByOption = mapOf(100L to listOf(MealOptionItemEntity(1L, 100L, 4L, 0, 100.0, FoodUnit.GRAM, FoodPrepState.RAW))),
            foodsById = mapOf(4L to potato),
            pricesByFoodId = emptyMap(),
            monthlyDays = 30
        )
        assertTrue(missingPriceProj.isPartial)
        assertEquals(BudgetMissingReason.MISSING_PRICE, missingPriceProj.missingItems.first().reason)

        val unavailableConvProj = MealBudgetCalculator.projectPlan(
            slots = listOf(slot),
            optionsBySlot = mapOf(10L to listOf(opt)),
            itemsByOption = mapOf(100L to listOf(MealOptionItemEntity(1L, 100L, 4L, 0, 100.0, FoodUnit.GRAM, FoodPrepState.PREPARED))),
            foodsById = mapOf(4L to potato),
            pricesByFoodId = mapOf(4L to FoodPriceEntity(4L, 500L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW)),
            monthlyDays = 30
        )
        assertTrue(unavailableConvProj.isPartial)
        assertEquals(BudgetMissingReason.CONVERSION_UNAVAILABLE, unavailableConvProj.missingItems.first().reason)
    }
}
