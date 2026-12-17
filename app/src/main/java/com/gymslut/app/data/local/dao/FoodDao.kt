package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gymslut.app.data.local.entity.FoodItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {

    @Query("SELECT * FROM food_items ORDER BY name COLLATE NOCASE ASC, variant COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY name COLLATE NOCASE ASC, variant COLLATE NOCASE ASC")
    suspend fun getAll(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE id = :id")
    suspend fun getById(id: Long): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE stableKey = :stableKey LIMIT 1")
    suspend fun getByStableKey(stableKey: String): FoodItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: FoodItemEntity): Long

    @Update
    suspend fun update(item: FoodItemEntity)

    @Query("DELETE FROM food_items WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM meal_option_items WHERE foodItemId = :foodId")
    suspend fun countMealOptionReferences(foodId: Long): Int
}
