package com.gymslut.app.core.meals

import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FoodUnitCostCalculatorTest {

    private fun seedFood(key: String, id: Long) =
        FoodSeedData.defaultFoods.first { it.stableKey == key }.copy(id = id)

    @Test
    fun brlCurrencyFormatter_parsesAndFormatsPtBr() {
        assertEquals(2400L, BrlCurrencyFormatter.parseBrlToCents("24,00"))
        assertEquals(2450L, BrlCurrencyFormatter.parseBrlToCents("R$ 24.5"))
        assertEquals(0L, BrlCurrencyFormatter.parseBrlToCents("0"))
        assertNull(BrlCurrencyFormatter.parseBrlToCents("-1,00"))
        assertNull(BrlCurrencyFormatter.parseBrlToCents("12,345"))
        assertNull(BrlCurrencyFormatter.parseBrlToCents("abc"))
        assertEquals("R$ 24,00", BrlCurrencyFormatter.formatCents(2400L))
        assertEquals("R$ 0,80", BrlCurrencyFormatter.formatBrl(BigDecimal("0.8")))
    }

    @Test
    fun unitCostAndPortionCost_handleEggsRiceAndMissingOrIncompatiblePrices() {
        val egg = seedFood("ovo", 1L)
        val eggPrice = FoodPriceEntity(
            foodItemId = 1L,
            priceCents = 2400L,
            packageQuantity = 30.0,
            packageUnit = FoodUnit.UNIT,
            packagePrepState = FoodPrepState.RAW
        )
        assertEquals("R$ 0,80", BrlCurrencyFormatter.formatBrl(FoodUnitCostCalculator.unitCostBrl(eggPrice)))

        val twoEggs = FoodUnitCostCalculator.calculatePortionCost(egg, eggPrice, 2.0, FoodUnit.UNIT, FoodPrepState.RAW)
        assertTrue(twoEggs is PortionCostResult.Calculated)
        assertEquals("R$ 1,60", BrlCurrencyFormatter.formatBrl((twoEggs as PortionCostResult.Calculated).costBrl))

        // Arroz: pacote 1000g cru a R$ 7,50 -> 250g cozido (fator 2.5 = 100g cru) = R$ 0,75
        val rice = seedFood("arroz", 2L)
        val ricePrice = FoodPriceEntity(
            foodItemId = 2L,
            priceCents = 750L,
            packageQuantity = 1000.0,
            packageUnit = FoodUnit.GRAM,
            packagePrepState = FoodPrepState.RAW
        )
        val ricePortion = FoodUnitCostCalculator.calculatePortionCost(rice, ricePrice, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        assertTrue(ricePortion is PortionCostResult.Calculated)
        assertEquals("R$ 0,75", BrlCurrencyFormatter.formatBrl((ricePortion as PortionCostResult.Calculated).costBrl))

        // Sem preço
        assertEquals(
            PortionCostResult.MissingPrice,
            FoodUnitCostCalculator.calculatePortionCost(rice, null, 100.0, FoodUnit.GRAM, FoodPrepState.RAW)
        )

        // Batata sem rendimento cru->preparado
        val potato = seedFood("batata", 3L)
        val potatoPrice = FoodPriceEntity(3L, 500L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW)
        val unavailable = FoodUnitCostCalculator.calculatePortionCost(potato, potatoPrice, 200.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        assertTrue(unavailable is PortionCostResult.ConversionUnavailable)
    }
}
