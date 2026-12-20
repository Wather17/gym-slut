package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MealPlanDao {

    @Query("SELECT * FROM meal_plans ORDER BY isActive DESC, createdAtEpochMs DESC, id DESC")
    fun observeAllPlans(): Flow<List<MealPlanEntity>>

    @Query("SELECT * FROM meal_plans WHERE isActive = 1 LIMIT 1")
    fun observeActivePlan(): Flow<MealPlanEntity?>

    @Query("SELECT * FROM meal_plans WHERE id = :planId")
    fun observePlanById(planId: Long): Flow<MealPlanEntity?>

    @Query("SELECT * FROM meal_plans ORDER BY id ASC")
    suspend fun getAllPlans(): List<MealPlanEntity>

    @Query("SELECT * FROM meal_plans WHERE id = :planId")
    suspend fun getPlanById(planId: Long): MealPlanEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlan(plan: MealPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: MealPlanEntity)

    @Query(
        """
        UPDATE meal_plans
        SET targetKcal = :targetKcal,
            targetProteinGrams = :targetProteinGrams,
            targetCarbsGrams = :targetCarbsGrams,
            targetFatGrams = :targetFatGrams
        WHERE id = :planId
        """
    )
    suspend fun updatePlanTargets(
        planId: Long,
        targetKcal: Double?,
        targetProteinGrams: Double?,
        targetCarbsGrams: Double?,
        targetFatGrams: Double?
    )

    @Query("SELECT * FROM metabolic_profile WHERE id = 1 LIMIT 1")
    fun observeMetabolicProfile(): Flow<MetabolicProfileEntity?>

    @Query("SELECT * FROM metabolic_profile WHERE id = 1 LIMIT 1")
    suspend fun getMetabolicProfile(): MetabolicProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetabolicProfile(profile: MetabolicProfileEntity)

    @Query("UPDATE meal_plans SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE meal_plans SET isActive = 1 WHERE id = :planId")
    suspend fun markPlanActive(planId: Long)

    @Query("DELETE FROM meal_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Query("SELECT * FROM meal_slots WHERE mealPlanId = :planId ORDER BY orderIndex ASC, id ASC")
    fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>>

    @Query("SELECT * FROM meal_slots WHERE mealPlanId = :planId ORDER BY orderIndex ASC, id ASC")
    suspend fun getSlotsForPlan(planId: Long): List<MealSlotEntity>

    @Query("SELECT * FROM meal_slots WHERE id = :slotId")
    suspend fun getSlotById(slotId: Long): MealSlotEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSlot(slot: MealSlotEntity): Long

    @Update
    suspend fun updateSlot(slot: MealSlotEntity)

    @Query("DELETE FROM meal_slots WHERE id = :slotId")
    suspend fun deleteSlotById(slotId: Long)

    @Query(
        """
        SELECT o.* FROM meal_options o
        INNER JOIN meal_slots s ON s.id = o.mealSlotId
        WHERE s.mealPlanId = :planId
        ORDER BY o.orderIndex ASC, o.id ASC
        """
    )
    fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>>

    @Query("SELECT * FROM meal_options WHERE mealSlotId = :slotId ORDER BY orderIndex ASC, id ASC")
    suspend fun getOptionsForSlot(slotId: Long): List<MealOptionEntity>

    @Query("SELECT * FROM meal_options WHERE id = :optionId")
    suspend fun getOptionById(optionId: Long): MealOptionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOption(option: MealOptionEntity): Long

    @Update
    suspend fun updateOption(option: MealOptionEntity)

    @Query("DELETE FROM meal_options WHERE id = :optionId")
    suspend fun deleteOptionById(optionId: Long)

    @Query(
        """
        SELECT i.* FROM meal_option_items i
        INNER JOIN meal_options o ON o.id = i.mealOptionId
        INNER JOIN meal_slots s ON s.id = o.mealSlotId
        WHERE s.mealPlanId = :planId
        ORDER BY i.orderIndex ASC, i.id ASC
        """
    )
    fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>>

    @Query("SELECT * FROM meal_option_items WHERE mealOptionId = :optionId ORDER BY orderIndex ASC, id ASC")
    suspend fun getItemsForOption(optionId: Long): List<MealOptionItemEntity>

    @Query("SELECT * FROM meal_day_schedules WHERE mealPlanId = :planId ORDER BY mealSlotId, dayOfWeek")
    fun observeDaySchedulesForPlan(planId: Long): Flow<List<MealDayScheduleEntity>>

    @Query("SELECT * FROM meal_day_schedules WHERE mealPlanId = :planId ORDER BY mealSlotId, dayOfWeek")
    suspend fun getDaySchedulesForPlan(planId: Long): List<MealDayScheduleEntity>

    @Query("SELECT * FROM meal_day_schedules WHERE mealSlotId = :slotId ORDER BY dayOfWeek")
    suspend fun getDaySchedulesForSlot(slotId: Long): List<MealDayScheduleEntity>

    @Query("DELETE FROM meal_day_schedules WHERE mealSlotId = :slotId AND dayOfWeek = :dayOfWeek")
    suspend fun clearDaySchedule(slotId: Long, dayOfWeek: Int)

    @Query("DELETE FROM meal_day_schedules WHERE mealSlotId = :slotId")
    suspend fun deleteDaySchedulesForSlot(slotId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDaySchedule(schedule: MealDayScheduleEntity)

    @Query("DELETE FROM meal_day_schedules WHERE mealPlanId = :planId")
    suspend fun deleteDaySchedulesForPlan(planId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDaySchedules(schedules: List<MealDayScheduleEntity>)

    @Query("SELECT * FROM meal_check_ins ORDER BY dateEpochDay, mealSlotId")
    fun observeAllMealCheckIns(): Flow<List<MealCheckInEntity>>

    @Query(
        """
        SELECT * FROM meal_check_ins
        WHERE mealPlanId = :planId AND dateEpochDay BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY dateEpochDay, mealSlotId
        """
    )
    fun observeMealCheckIns(
        planId: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<MealCheckInEntity>>

    @Query(
        """
        SELECT * FROM meal_check_ins
        WHERE dateEpochDay = :dateEpochDay AND mealSlotId = :mealSlotId
        LIMIT 1
        """
    )
    suspend fun getMealCheckIn(dateEpochDay: Long, mealSlotId: Long): MealCheckInEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMealCheckIn(checkIn: MealCheckInEntity)

    @Query("DELETE FROM meal_check_ins WHERE dateEpochDay = :dateEpochDay AND mealSlotId = :mealSlotId")
    suspend fun deleteMealCheckIn(dateEpochDay: Long, mealSlotId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOptionItems(items: List<MealOptionItemEntity>): List<Long>

    @Query("DELETE FROM meal_option_items WHERE mealOptionId = :optionId")
    suspend fun deleteItemsForOption(optionId: Long)

    @Transaction
    suspend fun replaceOptionItems(optionId: Long, items: List<MealOptionItemEntity>) {
        deleteItemsForOption(optionId)
        if (items.isNotEmpty()) {
            insertOptionItems(items)
        }
    }
}
