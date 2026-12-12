package com.gymslut.app.data.repository

import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.dao.ShoppingDao
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface ShoppingRepository {
    fun observePreferences(): Flow<List<FoodShoppingPreferenceEntity>>
    fun observeManualItems(): Flow<List<ShoppingManualItemEntity>>
    fun observeCheckedStates(): Flow<List<ShoppingCheckedStateEntity>>

    suspend fun setFoodPriority(foodItemId: Long, priority: ShoppingPriority)
    suspend fun addManualItem(
        foodItemId: Long,
        quantity: Double? = null,
        unit: FoodUnit? = null,
        prepState: FoodPrepState? = null
    ): Long

    suspend fun toggleManualItemChecked(id: Long, checked: Boolean)
    suspend fun removeManualItem(id: Long)
    suspend fun setEntryChecked(entryKey: String, checked: Boolean)
    suspend fun startNewShoppingTrip()
}

@Singleton
class RoomShoppingRepository @Inject constructor(
    private val shoppingDao: ShoppingDao,
    private val foodDao: FoodDao,
    private val transactionRunner: DatabaseTransactionRunner
) : ShoppingRepository {

    override fun observePreferences(): Flow<List<FoodShoppingPreferenceEntity>> = shoppingDao.observePreferences()
    override fun observeManualItems(): Flow<List<ShoppingManualItemEntity>> = shoppingDao.observeManualItems()
    override fun observeCheckedStates(): Flow<List<ShoppingCheckedStateEntity>> = shoppingDao.observeCheckedStates()

    override suspend fun setFoodPriority(foodItemId: Long, priority: ShoppingPriority) {
        transactionRunner.runInTransaction {
            foodDao.getById(foodItemId)
                ?: throw IllegalArgumentException("Alimento não encontrado no catálogo.")
            shoppingDao.upsertPreference(FoodShoppingPreferenceEntity(foodItemId, priority))
        }
    }

    override suspend fun addManualItem(
        foodItemId: Long,
        quantity: Double?,
        unit: FoodUnit?,
        prepState: FoodPrepState?
    ): Long {
        if (quantity != null) {
            require(quantity.isFinite() && quantity > 0.0) {
                "A quantidade do item manual deve ser maior que zero."
            }
        }
        return transactionRunner.runInTransaction {
            foodDao.getById(foodItemId)
                ?: throw IllegalArgumentException("Alimento não encontrado no catálogo.")
            shoppingDao.insertManualItem(
                ShoppingManualItemEntity(
                    foodItemId = foodItemId,
                    quantity = quantity,
                    unit = unit,
                    prepState = prepState,
                    checked = false
                )
            )
        }
    }

    override suspend fun toggleManualItemChecked(id: Long, checked: Boolean) {
        shoppingDao.updateManualItemChecked(id, checked)
    }

    override suspend fun removeManualItem(id: Long) {
        shoppingDao.deleteManualItemById(id)
    }

    override suspend fun setEntryChecked(entryKey: String, checked: Boolean) {
        shoppingDao.upsertCheckedState(ShoppingCheckedStateEntity(entryKey, checked))
    }

    override suspend fun startNewShoppingTrip() {
        shoppingDao.startNewShoppingTrip()
    }
}
