package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingListGeneratorTest {

    private fun seedFood(key: String, id: Long) =
        FoodSeedData.defaultFoods.first { it.stableKey == key }.copy(id = id)

    @Test
    fun generate_aggregatesByFrequencyAndPeriod_ignoresZeroOccurrences_andConsolidates() {
        val rice = seedFood("arroz", 1L)
        val chicken = seedFood("frango", 2L)
        val potato = seedFood("batata", 3L)
        val acai = seedFood("acai", 4L)

        val optA = MealOptionEntity(10L, 1L, "A", 0, occurrencesPerWeek = 2)
        val optB = MealOptionEntity(11L, 1L, "B", 1, occurrencesPerWeek = 3)
        val optC = MealOptionEntity(12L, 1L, "C", 2, occurrencesPerWeek = 0)

        val itemsByOption = mapOf(
            10L to listOf(
                MealOptionItemEntity(1L, 10L, 1L, 0, 100.0, FoodUnit.GRAM, FoodPrepState.RAW),
                MealOptionItemEntity(2L, 10L, 2L, 1, 150.0, FoodUnit.GRAM, FoodPrepState.RAW)
            ),
            11L to listOf(
                MealOptionItemEntity(3L, 11L, 1L, 0, 150.0, FoodUnit.GRAM, FoodPrepState.RAW)
            ),
            12L to listOf(
                MealOptionItemEntity(4L, 12L, 3L, 0, 200.0, FoodUnit.GRAM, FoodPrepState.RAW)
            )
        )

        val result = ShoppingListGenerator.generate(
            options = listOf(optA, optB, optC),
            itemsByOption = itemsByOption,
            foodsById = mapOf(1L to rice, 2L to chicken, 3L to potato, 4L to acai),
            preferencesByFoodId = mapOf(2L to ShoppingPriority.OPTIONAL),
            manualItems = listOf(ShoppingManualItemEntity(1L, 4L, 500.0, FoodUnit.GRAM, FoodPrepState.PREPARED)),
            checkedByKey = mapOf("food_1" to true),
            periodWeeks = 1
        )

        assertTrue(result.hasPlannedFrequencies)
        assertEquals(1, result.essentialItems.size)
        val riceItem = result.essentialItems.first()
        assertEquals(650.0, riceItem.portions.first().quantity, 0.001)
        assertTrue(riceItem.checked)

        assertEquals(1, result.optionalPlannedItems.size)
        assertEquals("Frango", result.optionalPlannedItems.first().food.name)
        assertEquals(300.0, result.optionalPlannedItems.first().portions.first().quantity, 0.001)

        // Alternativa C (0x) não aparece; Açaí manual aparece separado
        assertEquals(1, result.manualOptionalItems.size)
        assertEquals("Açaí", result.manualOptionalItems.first().food.name)

        // Período 2 semanas dobra as quantidades
        val twoWeeks = ShoppingListGenerator.generate(
            options = listOf(optA, optB),
            itemsByOption = itemsByOption,
            foodsById = mapOf(1L to rice, 2L to chicken),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 2
        )
        assertEquals(1300.0, twoWeeks.essentialItems.first { it.food.id == 1L }.portions.first().quantity, 0.001)
        val fourWeeks = ShoppingListGenerator.generate(
            options = listOf(optA),
            itemsByOption = itemsByOption,
            foodsById = mapOf(1L to rice, 2L to chicken),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 4
        )
        assertEquals(800.0, fourWeeks.essentialItems.first { it.food.id == 1L }.portions.single().quantity, 0.001)
    }

    @Test
    fun generate_marksPendingConversionAndNoPlannedFrequencies() {
        val potato = seedFood("batata", 3L) // preparedPerRawFactor = null
        val opt = MealOptionEntity(10L, 1L, "A", 0, occurrencesPerWeek = 1)
        val itemsByOption = mapOf(
            10L to listOf(
                MealOptionItemEntity(1L, 10L, 3L, 0, 100.0, FoodUnit.GRAM, FoodPrepState.RAW),
                MealOptionItemEntity(2L, 10L, 3L, 1, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
            )
        )

        val pending = ShoppingListGenerator.generate(
            options = listOf(opt),
            itemsByOption = itemsByOption,
            foodsById = mapOf(3L to potato),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 1
        )
        assertTrue(pending.essentialItems.first().hasPendingConversion)
        assertEquals(2, pending.essentialItems.first().portions.size)

        val emptyPlan = ShoppingListGenerator.generate(
            options = listOf(opt.copy(occurrencesPerWeek = 0)),
            itemsByOption = itemsByOption,
            foodsById = mapOf(3L to potato),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 1
        )
        assertFalse(emptyPlan.hasPlannedFrequencies)
        assertTrue(emptyPlan.essentialItems.isEmpty())
    }

    @Test
    fun purchaseFormConvertsHomogeneousCookedRiceWithoutPriceAndKeepsMissingFactorPending() {
        val rice = seedFood("arroz", 1L)
        val riceOption = MealOptionEntity(10L, 1L, "Arroz", 0, occurrencesPerWeek = 4)
        val riceResult = ShoppingListGenerator.generate(
            options = listOf(riceOption),
            itemsByOption = mapOf(10L to listOf(
                MealOptionItemEntity(1L, 10L, rice.id, 0, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
            )),
            foodsById = mapOf(rice.id to rice),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 1,
            purchaseFormsByFoodId = mapOf(rice.id to ShoppingPurchaseForm(FoodUnit.GRAM, FoodPrepState.RAW))
        )
        val ricePortion = riceResult.essentialItems.single().portions.single()
        assertEquals(400.0, ricePortion.quantity, 0.001)
        assertEquals(FoodPrepState.RAW, ricePortion.prepState)
        assertFalse(riceResult.essentialItems.single().hasPendingConversion)

        val potato = seedFood("batata", 3L).copy(preparedPerRawFactor = null)
        val potatoResult = ShoppingListGenerator.generate(
            options = listOf(riceOption),
            itemsByOption = mapOf(10L to listOf(
                MealOptionItemEntity(2L, 10L, potato.id, 0, 100.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
            )),
            foodsById = mapOf(potato.id to potato),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 1,
            purchaseFormsByFoodId = mapOf(potato.id to ShoppingPurchaseForm(FoodUnit.GRAM, FoodPrepState.RAW))
        )
        assertTrue(potatoResult.essentialItems.single().hasPendingConversion)
        assertEquals(FoodPrepState.PREPARED, potatoResult.essentialItems.single().portions.single().prepState)
    }

    @Test
    fun purchaseFormUsesExplicitCatalogThenPriceThenReferenceAndSupportsUnits() {
        val bread = seedFood("pao_frances", 7L)
        val price = FoodPriceEntity(7L, 1000L, 1.0, FoodUnit.UNIT, FoodPrepState.PREPARED)
        assertEquals(
            ShoppingPurchaseForm(FoodUnit.UNIT, FoodPrepState.PREPARED),
            ShoppingListGenerator.resolvePurchaseForm(bread, null)
        )
        val breadList = ShoppingListGenerator.generate(
            options = listOf(MealOptionEntity(11L, 1L, "Pão", 0, occurrencesPerWeek = 4)),
            itemsByOption = mapOf(11L to listOf(
                MealOptionItemEntity(3L, 11L, bread.id, 0, 1.0, FoodUnit.UNIT, FoodPrepState.PREPARED)
            )),
            foodsById = mapOf(bread.id to bread),
            preferencesByFoodId = emptyMap(),
            manualItems = emptyList(),
            checkedByKey = emptyMap(),
            periodWeeks = 1,
            purchaseFormsByFoodId = mapOf(bread.id to ShoppingListGenerator.resolvePurchaseForm(bread, null))
        )
        assertEquals(4.0, breadList.essentialItems.single().portions.single().quantity, 0.001)
        assertEquals(FoodUnit.UNIT, breadList.essentialItems.single().portions.single().unit)
        assertEquals(FoodPrepState.PREPARED, breadList.essentialItems.single().portions.single().prepState)
        val custom = bread.copy(purchaseUnit = FoodUnit.GRAM, purchasePrepState = FoodPrepState.RAW)
        assertEquals(
            ShoppingPurchaseForm(FoodUnit.GRAM, FoodPrepState.RAW),
            ShoppingListGenerator.resolvePurchaseForm(custom, price)
        )
        val noPriceNoCustom = bread.copy(purchaseUnit = null, purchasePrepState = null)
        assertEquals(
            ShoppingPurchaseForm(noPriceNoCustom.referenceUnit, noPriceNoCustom.referencePrepState),
            ShoppingListGenerator.resolvePurchaseForm(noPriceNoCustom, null)
        )
    }
}
