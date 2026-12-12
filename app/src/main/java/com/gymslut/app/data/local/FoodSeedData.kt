package com.gymslut.app.data.local

import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.normalizePtBrUniqueKey

/**
 * Seed inicial idempotente com os 24 alimentos pessoais base organizados por categoria
 * (referências nutricionais TACO/TBCA editáveis pelo usuário).
 */
object FoodSeedData {
    const val SEED_VERSION = 1
    const val DEFAULT_NOTE = "Referência inicial editável — ajuste pelo rótulo/preparo"

    val defaultFoods: List<FoodItemEntity> = listOf(
        // Proteínas (4)
        FoodItemEntity(
            stableKey = "carne_bovina",
            name = "Carne bovina",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 143.0,
            proteinGrams = 21.0,
            carbsGrams = 0.0,
            fatGrams = 6.0,
            preparedPerRawFactor = 0.75,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "ovo",
            name = "Ovo",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.RAW,
            kcal = 72.0,
            proteinGrams = 6.3,
            carbsGrams = 0.4,
            fatGrams = 4.8,
            gramsPerUnit = 50.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "frango",
            name = "Frango",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 119.0,
            proteinGrams = 21.5,
            carbsGrams = 0.0,
            fatGrams = 3.0,
            preparedPerRawFactor = 0.75,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "sardinha",
            name = "Sardinha",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 208.0,
            proteinGrams = 24.6,
            carbsGrams = 0.0,
            fatGrams = 11.5,
            notes = DEFAULT_NOTE
        ),

        // Carboidratos (7)
        FoodItemEntity(
            stableKey = "pao_frances",
            name = "Pão francês",
            category = FoodCategory.CARB,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 150.0,
            proteinGrams = 4.0,
            carbsGrams = 29.3,
            fatGrams = 1.6,
            gramsPerUnit = 50.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "pao_de_forma",
            name = "Pão de forma",
            category = FoodCategory.CARB,
            referenceQuantity = 1.0,
            referenceUnit = FoodUnit.UNIT,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 67.0,
            proteinGrams = 2.1,
            carbsGrams = 12.6,
            fatGrams = 0.9,
            gramsPerUnit = 25.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "arroz",
            name = "Arroz",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 358.0,
            proteinGrams = 7.2,
            carbsGrams = 78.8,
            fatGrams = 0.3,
            preparedPerRawFactor = 2.5,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "macarrao",
            name = "Macarrão",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 371.0,
            proteinGrams = 10.0,
            carbsGrams = 77.9,
            fatGrams = 1.3,
            preparedPerRawFactor = 2.4,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "aveia",
            name = "Aveia",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 394.0,
            proteinGrams = 13.9,
            carbsGrams = 66.6,
            fatGrams = 8.5,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "tapioca",
            name = "Tapioca",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 336.0,
            proteinGrams = 0.2,
            carbsGrams = 84.0,
            fatGrams = 0.0,
            preparedPerRawFactor = 0.9,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "batata",
            name = "Batata",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 64.0,
            proteinGrams = 1.8,
            carbsGrams = 14.7,
            fatGrams = 0.0,
            preparedPerRawFactor = null,
            notes = DEFAULT_NOTE
        ),

        // Frutas (3)
        FoodItemEntity(
            stableKey = "maca",
            name = "Maçã",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 56.0,
            proteinGrams = 0.3,
            carbsGrams = 15.2,
            fatGrams = 0.0,
            gramsPerUnit = 130.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "banana",
            name = "Banana",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 92.0,
            proteinGrams = 1.3,
            carbsGrams = 23.8,
            fatGrams = 0.1,
            gramsPerUnit = 86.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "mamao",
            name = "Mamão",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 40.0,
            proteinGrams = 0.5,
            carbsGrams = 10.4,
            fatGrams = 0.1,
            notes = DEFAULT_NOTE
        ),

        // Verduras e legumes (5)
        FoodItemEntity(
            stableKey = "repolho",
            name = "Repolho",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 17.0,
            proteinGrams = 0.9,
            carbsGrams = 3.9,
            fatGrams = 0.1,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "tomate",
            name = "Tomate",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 15.0,
            proteinGrams = 1.1,
            carbsGrams = 3.1,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "alface",
            name = "Alface",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 11.0,
            proteinGrams = 1.3,
            carbsGrams = 1.7,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "cenoura",
            name = "Cenoura",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 34.0,
            proteinGrams = 1.3,
            carbsGrams = 7.7,
            fatGrams = 0.2,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "couve",
            name = "Couve",
            category = FoodCategory.VEGETABLE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 27.0,
            proteinGrams = 2.9,
            carbsGrams = 4.3,
            fatGrams = 0.5,
            notes = DEFAULT_NOTE
        ),

        // Laticínios (1)
        FoodItemEntity(
            stableKey = "leite_em_po",
            name = "Leite em pó",
            category = FoodCategory.DAIRY,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 497.0,
            proteinGrams = 25.4,
            carbsGrams = 39.2,
            fatGrams = 26.9,
            notes = DEFAULT_NOTE
        ),

        // Alimentos regionais (2)
        FoodItemEntity(
            stableKey = "buriti",
            name = "Buriti",
            category = FoodCategory.REGIONAL,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 145.0,
            proteinGrams = 1.8,
            carbsGrams = 14.3,
            fatGrams = 9.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "acai",
            name = "Açaí",
            category = FoodCategory.REGIONAL,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 58.0,
            proteinGrams = 0.8,
            carbsGrams = 6.2,
            fatGrams = 3.9,
            notes = DEFAULT_NOTE
        ),

        // Bebidas (2)
        FoodItemEntity(
            stableKey = "cafe",
            name = "Café",
            category = FoodCategory.BEVERAGE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.MILLILITER,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 2.0,
            proteinGrams = 0.1,
            carbsGrams = 0.3,
            fatGrams = 0.0,
            gramsPerMl = 1.0,
            notes = DEFAULT_NOTE
        ),
        FoodItemEntity(
            stableKey = "coca_cola",
            name = "Coca-Cola",
            category = FoodCategory.BEVERAGE,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.MILLILITER,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 42.0,
            proteinGrams = 0.0,
            carbsGrams = 10.6,
            fatGrams = 0.0,
            gramsPerMl = 1.04,
            notes = DEFAULT_NOTE
        )
    )

    suspend fun seedIfNeeded(
        foodDao: FoodDao,
        fromVersion: Int,
        transactionRunner: DatabaseTransactionRunner
    ) {
        if (fromVersion >= SEED_VERSION) return
        insertMissingDefaults(foodDao, transactionRunner)
    }

    suspend fun restoreDefaults(
        foodDao: FoodDao,
        transactionRunner: DatabaseTransactionRunner
    ): Int = insertMissingDefaults(foodDao, transactionRunner)

    private suspend fun insertMissingDefaults(
        foodDao: FoodDao,
        transactionRunner: DatabaseTransactionRunner
    ): Int {
        var insertedCount = 0
        transactionRunner.runInTransaction {
            val existing = foodDao.getAll()
            val existingKeys = existing.map { it.stableKey }.toMutableSet()
            val existingPairs = existing.map {
                it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
            }.toMutableSet()

            defaultFoods.forEach { food ->
                val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
                if (food.stableKey !in existingKeys && pair !in existingPairs) {
                    foodDao.insert(food)
                    existingKeys += food.stableKey
                    existingPairs += pair
                    insertedCount++
                }
            }
        }
        return insertedCount
    }
}
