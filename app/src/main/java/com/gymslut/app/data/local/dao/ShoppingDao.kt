package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {

    @Query("SELECT * FROM food_shopping_preferences ORDER BY foodItemId ASC")
    fun observePreferences(): Flow<List<FoodShoppingPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreference(pref: FoodShoppingPreferenceEntity)

    @Query("SELECT * FROM shopping_manual_items ORDER BY id ASC")
    fun observeManualItems(): Flow<List<ShoppingManualItemEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertManualItem(item: ShoppingManualItemEntity): Long

    @Query("UPDATE shopping_manual_items SET checked = :checked WHERE id = :id")
    suspend fun updateManualItemChecked(id: Long, checked: Boolean)

    @Query("UPDATE shopping_manual_items SET checked = 0")
    suspend fun uncheckAllManualItems()

    @Query("DELETE FROM shopping_manual_items WHERE id = :id")
    suspend fun deleteManualItemById(id: Long)

    @Query("SELECT * FROM shopping_checked_states")
    fun observeCheckedStates(): Flow<List<ShoppingCheckedStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckedState(state: ShoppingCheckedStateEntity)

    @Query("DELETE FROM shopping_checked_states")
    suspend fun clearAllCheckedStates()

    @Transaction
    suspend fun startNewShoppingTrip() {
        clearAllCheckedStates()
        uncheckAllManualItems()
    }
}
