package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * Preço de referência vigente (em centavos de BRL) por apresentação comercial de um alimento.
 */
@Entity(
    tableName = "food_prices",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FoodPriceEntity(
    @PrimaryKey
    val foodItemId: Long,
    val priceCents: Long,
    val packageQuantity: Double,
    val packageUnit: FoodUnit,
    val packagePrepState: FoodPrepState = FoodPrepState.RAW,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
