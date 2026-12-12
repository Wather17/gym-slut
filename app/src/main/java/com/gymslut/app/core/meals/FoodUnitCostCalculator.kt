package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import java.math.BigDecimal
import java.math.MathContext

sealed interface PortionCostResult {
    data class Calculated(val costBrl: BigDecimal) : PortionCostResult
    data object MissingPrice : PortionCostResult
    data class ConversionUnavailable(val missingFactors: Set<MissingConversionFactor>) : PortionCostResult
}

/**
 * Calcula custo unitário e custo por porção em BRL com alta precisão ([MathContext.DECIMAL128]),
 * distinguindo ausência de preço de conversão indisponível.
 */
object FoodUnitCostCalculator {

    fun unitCostBrl(price: FoodPriceEntity): BigDecimal {
        require(price.priceCents >= 0L) { "Preço em centavos não pode ser negativo." }
        require(price.packageQuantity.isFinite() && price.packageQuantity > 0.0) {
            "Quantidade comercial deve ser maior que zero."
        }
        val totalBrl = BigDecimal(price.priceCents).movePointLeft(2)
        val packageQty = BigDecimal.valueOf(price.packageQuantity)
        return totalBrl.divide(packageQty, MathContext.DECIMAL128)
    }

    fun calculatePortionCost(
        food: FoodItemEntity,
        price: FoodPriceEntity?,
        portionQuantity: Double,
        portionUnit: FoodUnit,
        portionPrepState: FoodPrepState
    ): PortionCostResult {
        if (price == null) return PortionCostResult.MissingPrice
        return when (
            val conversion = FoodQuantityConverter.convert(
                food = food,
                quantity = portionQuantity,
                fromUnit = portionUnit,
                fromPrepState = portionPrepState,
                toUnit = price.packageUnit,
                toPrepState = price.packagePrepState
            )
        ) {
            is FoodConversionResult.Unavailable ->
                PortionCostResult.ConversionUnavailable(conversion.missingFactors)
            is FoodConversionResult.Success -> {
                val unitCost = unitCostBrl(price)
                val cost = unitCost.multiply(BigDecimal.valueOf(conversion.quantity), MathContext.DECIMAL128)
                PortionCostResult.Calculated(cost)
            }
        }
    }
}
