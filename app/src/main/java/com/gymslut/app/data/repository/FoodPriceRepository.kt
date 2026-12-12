package com.gymslut.app.data.repository

import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.FoodDao
import com.gymslut.app.data.local.dao.FoodPriceDao
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface FoodPriceRepository {
    fun observeAllPrices(): Flow<List<FoodPriceEntity>>
    suspend fun getAllPrices(): List<FoodPriceEntity>
    suspend fun getPriceForFood(foodItemId: Long): FoodPriceEntity?
    suspend fun upsertPrice(
        foodItemId: Long,
        priceCents: Long,
        packageQuantity: Double,
        packageUnit: FoodUnit,
        packagePrepState: FoodPrepState = FoodPrepState.RAW,
        updatedAtEpochMs: Long = System.currentTimeMillis()
    )

    suspend fun removePrice(foodItemId: Long)
}

@Singleton
class RoomFoodPriceRepository @Inject constructor(
    private val foodPriceDao: FoodPriceDao,
    private val foodDao: FoodDao,
    private val transactionRunner: DatabaseTransactionRunner
) : FoodPriceRepository {

    override fun observeAllPrices(): Flow<List<FoodPriceEntity>> = foodPriceDao.observeAll()
    override suspend fun getAllPrices(): List<FoodPriceEntity> = foodPriceDao.getAll()
    override suspend fun getPriceForFood(foodItemId: Long): FoodPriceEntity? = foodPriceDao.getByFoodId(foodItemId)

    override suspend fun upsertPrice(
        foodItemId: Long,
        priceCents: Long,
        packageQuantity: Double,
        packageUnit: FoodUnit,
        packagePrepState: FoodPrepState,
        updatedAtEpochMs: Long
    ) {
        require(priceCents >= 0L) { "O preço não pode ser negativo." }
        require(packageQuantity.isFinite() && packageQuantity > 0.0) {
            "A quantidade da embalagem deve ser maior que zero."
        }
        transactionRunner.runInTransaction {
            foodDao.getById(foodItemId)
                ?: throw IllegalArgumentException("Alimento não encontrado no catálogo.")
            foodPriceDao.upsert(
                FoodPriceEntity(
                    foodItemId = foodItemId,
                    priceCents = priceCents,
                    packageQuantity = packageQuantity,
                    packageUnit = packageUnit,
                    packagePrepState = packagePrepState,
                    updatedAtEpochMs = updatedAtEpochMs
                )
            )
        }
    }

    override suspend fun removePrice(foodItemId: Long) {
        transactionRunner.runInTransaction {
            foodPriceDao.deleteByFoodId(foodItemId)
        }
    }
}
