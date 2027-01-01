package com.gymslut.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato do catálogo pessoal de alimentos.
 */
interface FoodRepository {
    fun observeAllFoods(): Flow<List<FoodItemEntity>>
    suspend fun getAllFoods(): List<FoodItemEntity>
    suspend fun getFoodById(id: Long): FoodItemEntity?
    suspend fun createFood(
        name: String,
        variant: String = "",
        category: FoodCategory,
        referenceQuantity: Double,
        referenceUnit: FoodUnit,
        referencePrepState: FoodPrepState,
        kcal: Double,
        proteinGrams: Double,
        carbsGrams: Double,
        fatGrams: Double,
        gramsPerUnit: Double? = null,
        gramsPerMl: Double? = null,
        preparedPerRawFactor: Double? = null,
        purchaseUnit: FoodUnit? = null,
        purchasePrepState: FoodPrepState? = null,
        notes: String = ""
    ): Long

    suspend fun updateFood(food: FoodItemEntity)
    suspend fun deleteFood(id: Long)
}

@Singleton
class RoomFoodRepository @Inject constructor(
    private val foodDao: FoodDao,
    private val transactionRunner: DatabaseTransactionRunner
) : FoodRepository {

    override fun observeAllFoods(): Flow<List<FoodItemEntity>> = foodDao.observeAll()

    override suspend fun getAllFoods(): List<FoodItemEntity> = foodDao.getAll()

    override suspend fun getFoodById(id: Long): FoodItemEntity? = foodDao.getById(id)

    override suspend fun createFood(
        name: String,
        variant: String,
        category: FoodCategory,
        referenceQuantity: Double,
        referenceUnit: FoodUnit,
        referencePrepState: FoodPrepState,
        kcal: Double,
        proteinGrams: Double,
        carbsGrams: Double,
        fatGrams: Double,
        gramsPerUnit: Double?,
        gramsPerMl: Double?,
        preparedPerRawFactor: Double?,
        purchaseUnit: FoodUnit?,
        purchasePrepState: FoodPrepState?,
        notes: String
    ): Long {
        val cleanName = name.trim()
        val cleanVariant = variant.trim()
        val cleanNotes = notes.trim()
        validateFoodFields(
            name = cleanName,
            referenceQuantity = referenceQuantity,
            kcal = kcal,
            proteinGrams = proteinGrams,
            carbsGrams = carbsGrams,
            fatGrams = fatGrams,
            gramsPerUnit = gramsPerUnit,
            gramsPerMl = gramsPerMl,
            preparedPerRawFactor = preparedPerRawFactor
        )
        validatePurchaseForm(purchaseUnit, purchasePrepState)

        return transactionRunner.runInTransaction {
            val existing = foodDao.getAll()
            ensureUniqueNameVariant(existing, cleanName, cleanVariant, excludeId = null)
            val stableKey = generateUniqueStableKey(
                name = cleanName,
                variant = cleanVariant,
                existingKeys = existing.map { it.stableKey }.toSet()
            )
            foodDao.insert(
                FoodItemEntity(
                    stableKey = stableKey,
                    name = cleanName,
                    variant = cleanVariant,
                    category = category,
                    referenceQuantity = referenceQuantity,
                    referenceUnit = referenceUnit,
                    referencePrepState = referencePrepState,
                    kcal = kcal,
                    proteinGrams = proteinGrams,
                    carbsGrams = carbsGrams,
                    fatGrams = fatGrams,
                    gramsPerUnit = gramsPerUnit,
                    gramsPerMl = gramsPerMl,
                    preparedPerRawFactor = preparedPerRawFactor,
                    notes = cleanNotes,
                    purchaseUnit = purchaseUnit,
                    purchasePrepState = purchasePrepState
                )
            )
        }
    }

    override suspend fun updateFood(food: FoodItemEntity) {
        val cleanName = food.name.trim()
        val cleanVariant = food.variant.trim()
        val cleanNotes = food.notes.trim()
        validateFoodFields(
            name = cleanName,
            referenceQuantity = food.referenceQuantity,
            kcal = food.kcal,
            proteinGrams = food.proteinGrams,
            carbsGrams = food.carbsGrams,
            fatGrams = food.fatGrams,
            gramsPerUnit = food.gramsPerUnit,
            gramsPerMl = food.gramsPerMl,
            preparedPerRawFactor = food.preparedPerRawFactor
        )
        validatePurchaseForm(food.purchaseUnit, food.purchasePrepState)

        transactionRunner.runInTransaction {
            val current = foodDao.getById(food.id)
                ?: throw IllegalArgumentException("Alimento não encontrado.")
            val existing = foodDao.getAll()
            ensureUniqueNameVariant(existing, cleanName, cleanVariant, excludeId = food.id)
            // Preserva stableKey existente em edições
            foodDao.update(
                food.copy(
                    stableKey = current.stableKey,
                    name = cleanName,
                    variant = cleanVariant,
                    notes = cleanNotes
                )
            )
        }
    }

    override suspend fun deleteFood(id: Long) {
        try {
            transactionRunner.runInTransaction {
                if (foodDao.countMealOptionReferences(id) > 0) {
                    throw ResourceInUseException(
                        "Este alimento está sendo usado em planos alimentares e não pode ser excluído."
                    )
                }
                foodDao.deleteById(id)
            }
        } catch (constraint: SQLiteConstraintException) {
            throw ResourceInUseException(
                "Este alimento está sendo usado em planos ou preços cadastrados e não pode ser excluído."
            )
        }
    }

    private fun validateFoodFields(
        name: String,
        referenceQuantity: Double,
        kcal: Double,
        proteinGrams: Double,
        carbsGrams: Double,
        fatGrams: Double,
        gramsPerUnit: Double?,
        gramsPerMl: Double?,
        preparedPerRawFactor: Double?
    ) {
        if (name.isBlank()) {
            throw IllegalArgumentException("Informe o nome do alimento.")
        }
        if (!referenceQuantity.isFinite() || referenceQuantity <= 0.0) {
            throw IllegalArgumentException("A quantidade de referência deve ser maior que zero.")
        }
        if (!kcal.isFinite() || kcal < 0.0 ||
            !proteinGrams.isFinite() || proteinGrams < 0.0 ||
            !carbsGrams.isFinite() || carbsGrams < 0.0 ||
            !fatGrams.isFinite() || fatGrams < 0.0
        ) {
            throw IllegalArgumentException("Calorias e macronutrientes devem ser maiores ou iguais a zero.")
        }
        if (gramsPerUnit != null && (!gramsPerUnit.isFinite() || gramsPerUnit <= 0.0)) {
            throw IllegalArgumentException("Gramas por unidade deve ser maior que zero.")
        }
        if (gramsPerMl != null && (!gramsPerMl.isFinite() || gramsPerMl <= 0.0)) {
            throw IllegalArgumentException("Densidade (g/ml) deve ser maior que zero.")
        }
        if (preparedPerRawFactor != null && (!preparedPerRawFactor.isFinite() || preparedPerRawFactor <= 0.0)) {
            throw IllegalArgumentException("O rendimento (cru → preparado) deve ser maior que zero.")
        }
    }

    private fun validatePurchaseForm(unit: FoodUnit?, prepState: FoodPrepState?) {
        require((unit == null) == (prepState == null)) {
            "Unidade e estado da forma de compra devem ser configurados juntos."
        }
    }

    private fun ensureUniqueNameVariant(
        existing: List<FoodItemEntity>,
        name: String,
        variant: String,
        excludeId: Long?
    ) {
        val targetPair = name.normalizePtBrUniqueKey() to variant.normalizePtBrUniqueKey()
        val conflict = existing.firstOrNull { item ->
            item.id != excludeId &&
                (item.name.normalizePtBrUniqueKey() to item.variant.normalizePtBrUniqueKey()) == targetPair
        }
        if (conflict != null) {
            val label = if (variant.isBlank()) name else "$name ($variant)"
            throw DuplicateResourceException("Já existe um alimento cadastrado como \"$label\".")
        }
    }

    private fun generateUniqueStableKey(
        name: String,
        variant: String,
        existingKeys: Set<String>
    ): String {
        val baseRaw = if (variant.isBlank()) name else "$name $variant"
        val baseSlug = baseRaw.normalizePtBrSearch()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "alimento" }
        if (existingKeys.none { it.equals(baseSlug, ignoreCase = true) }) return baseSlug
        var suffix = 2
        while (existingKeys.any { it.equals("${baseSlug}_$suffix", ignoreCase = true) }) {
            suffix++
        }
        return "${baseSlug}_$suffix"
    }
}
