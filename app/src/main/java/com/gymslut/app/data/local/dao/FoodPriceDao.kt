package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gymslut.app.data.local.entity.FoodPriceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodPriceDao {

    @Query("SELECT * FROM food_prices ORDER BY foodItemId ASC")
    fun observeAll(): Flow<List<FoodPriceEntity>>

    @Query("SELECT * FROM food_prices ORDER BY foodItemId ASC")
    suspend fun getAll(): List<FoodPriceEntity>

    @Query("SELECT * FROM food_prices WHERE foodItemId = :foodItemId")
    suspend fun getByFoodId(foodItemId: Long): FoodPriceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(price: FoodPriceEntity)

    @Query("DELETE FROM food_prices WHERE foodItemId = :foodItemId")
    suspend fun deleteByFoodId(foodItemId: Long)
}
