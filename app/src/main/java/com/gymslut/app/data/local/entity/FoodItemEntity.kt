package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Alimento do catálogo pessoal com base nutricional explícita e fatores opcionais de conversão.
 */
@Entity(
    tableName = "food_items",
    indices = [
        Index(value = ["stableKey"], unique = true)
    ]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val stableKey: String,
    val name: String,
    val variant: String = "",
    val category: FoodCategory,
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
    val notes: String = "",
    val purchaseUnit: FoodUnit? = null,
    val purchasePrepState: FoodPrepState? = null
)
