package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.local.entity.ReminderEntity
import com.gymslut.app.data.local.entity.UsageEventEntity

data class DatabaseBackupSnapshot(
    val equipment: List<EquipmentEntity>,
    val exercises: List<ExerciseEntity>,
    val plans: List<TrainingPlanEntity>,
    val templates: List<WorkoutTemplateEntity>,
    val workoutExercises: List<WorkoutExerciseEntity>,
    val weeklySchedule: List<WeeklyScheduleEntity>,
    val sessions: List<WorkoutSessionEntity>,
    val sessionSets: List<SessionSetEntity>,
    val bodyWeights: List<BodyWeightEntity> = emptyList(),
    val waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
    val foodItems: List<FoodItemEntity> = emptyList(),
    val mealPlans: List<MealPlanEntity> = emptyList(),
    val mealSlots: List<MealSlotEntity> = emptyList(),
    val mealOptions: List<MealOptionEntity> = emptyList(),
    val mealOptionItems: List<MealOptionItemEntity> = emptyList(),
    val foodPrices: List<FoodPriceEntity> = emptyList(),
    val foodShoppingPreferences: List<FoodShoppingPreferenceEntity> = emptyList(),
    val shoppingManualItems: List<ShoppingManualItemEntity> = emptyList(),
    val shoppingCheckedStates: List<ShoppingCheckedStateEntity> = emptyList(),
    val mealDaySchedules: List<MealDayScheduleEntity> = emptyList(),
    val mealCheckIns: List<MealCheckInEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val metabolicProfile: MetabolicProfileEntity? = null,
    val academyCards: List<AcademyCardEntity> = emptyList(),
    val academyReviewLogs: List<AcademyReviewLogEntity> = emptyList(),
    val dailyHealthMetrics: List<DailyHealthMetricEntity> = emptyList(),
    val usageEvents: List<UsageEventEntity> = emptyList(),
    val hydrationEntries: List<HydrationEntryEntity> = emptyList()
)

@Dao
interface BackupDao {

    @Transaction
    suspend fun readFullSnapshot(): DatabaseBackupSnapshot = DatabaseBackupSnapshot(
        equipment = getAllEquipment(),
        exercises = getAllExercises(),
        plans = getAllPlans(),
        templates = getAllTemplates(),
        workoutExercises = getAllWorkoutExercises(),
        weeklySchedule = getAllWeeklySchedules(),
        sessions = getAllSessions(),
        sessionSets = getAllSessionSets(),
        bodyWeights = getAllBodyWeights(),
        waistMeasurements = getAllWaistMeasurements(),
        foodItems = getAllFoodItems(),
        mealPlans = getAllMealPlans(),
        mealSlots = getAllMealSlots(),
        mealOptions = getAllMealOptions(),
        mealOptionItems = getAllMealOptionItems(),
        foodPrices = getAllFoodPrices(),
        foodShoppingPreferences = getAllFoodShoppingPreferences(),
        shoppingManualItems = getAllShoppingManualItems(),
        shoppingCheckedStates = getAllShoppingCheckedStates(),
        mealDaySchedules = getAllMealDaySchedules(),
        mealCheckIns = getAllMealCheckIns(),
        reminders = getAllReminders(),
        metabolicProfile = getMetabolicProfile(),
        academyCards = getAllAcademyCards(),
        academyReviewLogs = getAllAcademyReviewLogs(),
        dailyHealthMetrics = getAllDailyHealthMetrics(),
        usageEvents = getAllUsageEvents(),
        hydrationEntries = getAllHydrationEntries()
    )

    @Query("SELECT * FROM equipment ORDER BY id ASC")
    suspend fun getAllEquipment(): List<EquipmentEntity>

    @Query("SELECT * FROM exercises ORDER BY id ASC")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Query("SELECT * FROM training_plans ORDER BY id ASC")
    suspend fun getAllPlans(): List<TrainingPlanEntity>

    @Query("SELECT * FROM workout_templates ORDER BY id ASC")
    suspend fun getAllTemplates(): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM workout_exercises ORDER BY id ASC")
    suspend fun getAllWorkoutExercises(): List<WorkoutExerciseEntity>

    @Query("SELECT * FROM weekly_schedule ORDER BY planId ASC, dayOfWeek ASC")
    suspend fun getAllWeeklySchedules(): List<WeeklyScheduleEntity>

    @Query("SELECT * FROM workout_sessions ORDER BY id ASC")
    suspend fun getAllSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM session_sets ORDER BY id ASC")
    suspend fun getAllSessionSets(): List<SessionSetEntity>

    @Query("SELECT * FROM body_weights ORDER BY id ASC")
    suspend fun getAllBodyWeights(): List<BodyWeightEntity>

    @Query("SELECT * FROM waist_measurements ORDER BY id ASC")
    suspend fun getAllWaistMeasurements(): List<WaistMeasurementEntity>

    @Query("SELECT * FROM food_items ORDER BY id ASC")
    suspend fun getAllFoodItems(): List<FoodItemEntity>

    @Query("SELECT * FROM meal_plans ORDER BY id ASC")
    suspend fun getAllMealPlans(): List<MealPlanEntity>

    @Query("SELECT * FROM meal_slots ORDER BY id ASC")
    suspend fun getAllMealSlots(): List<MealSlotEntity>

    @Query("SELECT * FROM meal_options ORDER BY id ASC")
    suspend fun getAllMealOptions(): List<MealOptionEntity>

    @Query("SELECT * FROM meal_option_items ORDER BY id ASC")
    suspend fun getAllMealOptionItems(): List<MealOptionItemEntity>

    @Query("SELECT * FROM meal_day_schedules ORDER BY id ASC")
    suspend fun getAllMealDaySchedules(): List<MealDayScheduleEntity>

    @Query("SELECT * FROM meal_check_ins ORDER BY dateEpochDay, mealSlotId")
    suspend fun getAllMealCheckIns(): List<MealCheckInEntity>

    @Query("SELECT * FROM reminders ORDER BY id ASC")
    suspend fun getAllReminders(): List<ReminderEntity>

    @Query("SELECT * FROM metabolic_profile WHERE id = 1 LIMIT 1")
    suspend fun getMetabolicProfile(): MetabolicProfileEntity?

    @Query("SELECT * FROM academy_cards ORDER BY id ASC")
    suspend fun getAllAcademyCards(): List<AcademyCardEntity>

    @Query("SELECT * FROM academy_review_logs ORDER BY id ASC")
    suspend fun getAllAcademyReviewLogs(): List<AcademyReviewLogEntity>

    @Query("SELECT * FROM daily_health_metrics ORDER BY dateEpochDay ASC")
    suspend fun getAllDailyHealthMetrics(): List<DailyHealthMetricEntity>

    @Query("SELECT * FROM hydration_entries ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getAllHydrationEntries(): List<HydrationEntryEntity>

    @Query("DELETE FROM hydration_entries")
    suspend fun clearHydrationEntries()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHydrationEntries(items: List<HydrationEntryEntity>)

    @Query("SELECT * FROM usage_events ORDER BY occurredAtEpochMs ASC, id ASC")
    suspend fun getAllUsageEvents(): List<UsageEventEntity>

    @Query("DELETE FROM usage_events")
    suspend fun clearUsageEvents()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsageEvents(items: List<UsageEventEntity>)

    @Query("DELETE FROM daily_health_metrics")
    suspend fun clearDailyHealthMetrics()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyHealthMetrics(items: List<DailyHealthMetricEntity>)

    @Query("DELETE FROM academy_review_logs")
    suspend fun clearAcademyReviewLogs()

    @Query("DELETE FROM academy_cards")
    suspend fun clearAcademyCards()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcademyCards(items: List<AcademyCardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcademyReviewLogs(items: List<AcademyReviewLogEntity>)

    @Query("DELETE FROM metabolic_profile")
    suspend fun clearMetabolicProfile()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMetabolicProfile(profile: MetabolicProfileEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    @Query("DELETE FROM meal_day_schedules")
    suspend fun clearMealDaySchedules()

    @Query("DELETE FROM meal_check_ins")
    suspend fun clearMealCheckIns()

    @Query("SELECT * FROM food_prices ORDER BY foodItemId ASC")
    suspend fun getAllFoodPrices(): List<FoodPriceEntity>

    @Query("SELECT * FROM food_shopping_preferences ORDER BY foodItemId ASC")
    suspend fun getAllFoodShoppingPreferences(): List<FoodShoppingPreferenceEntity>

    @Query("SELECT * FROM shopping_manual_items ORDER BY id ASC")
    suspend fun getAllShoppingManualItems(): List<ShoppingManualItemEntity>

    @Query("SELECT * FROM shopping_checked_states ORDER BY entryKey ASC")
    suspend fun getAllShoppingCheckedStates(): List<ShoppingCheckedStateEntity>

    @Query("DELETE FROM shopping_checked_states")
    suspend fun clearShoppingCheckedStates()

    @Query("DELETE FROM shopping_manual_items")
    suspend fun clearShoppingManualItems()

    @Query("DELETE FROM food_shopping_preferences")
    suspend fun clearFoodShoppingPreferences()

    @Query("DELETE FROM food_prices")
    suspend fun clearFoodPrices()

    @Query("DELETE FROM meal_option_items")
    suspend fun clearMealOptionItems()

    @Query("DELETE FROM meal_options")
    suspend fun clearMealOptions()

    @Query("DELETE FROM meal_slots")
    suspend fun clearMealSlots()

    @Query("DELETE FROM meal_plans")
    suspend fun clearMealPlans()

    @Query("DELETE FROM food_items")
    suspend fun clearFoodItems()

    @Query("DELETE FROM waist_measurements")
    suspend fun clearWaistMeasurements()

    @Query("DELETE FROM body_weights")
    suspend fun clearBodyWeights()

    @Query("DELETE FROM session_sets")
    suspend fun clearSessionSets()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM weekly_schedule")
    suspend fun clearWeeklySchedule()

    @Query("DELETE FROM workout_exercises")
    suspend fun clearWorkoutExercises()

    @Query("DELETE FROM workout_templates")
    suspend fun clearTemplates()

    @Query("DELETE FROM training_plans")
    suspend fun clearPlans()

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    @Query("DELETE FROM equipment")
    suspend fun clearEquipment()

    @Transaction
    suspend fun clearSessionsOnly() {
        clearSessionSets()
        clearSessions()
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEquipment(items: List<EquipmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(items: List<TrainingPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(items: List<WorkoutTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkoutExercises(items: List<WorkoutExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeeklySchedule(items: List<WeeklyScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(items: List<WorkoutSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionSets(items: List<SessionSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyWeights(items: List<BodyWeightEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaistMeasurements(items: List<WaistMeasurementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItems(items: List<FoodItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPlans(items: List<MealPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealSlots(items: List<MealSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealOptions(items: List<MealOptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealOptionItems(items: List<MealOptionItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealDaySchedules(items: List<MealDayScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealCheckIns(items: List<MealCheckInEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(items: List<ReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodPrices(items: List<FoodPriceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodShoppingPreferences(items: List<FoodShoppingPreferenceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingManualItems(items: List<ShoppingManualItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingCheckedStates(items: List<ShoppingCheckedStateEntity>)

    @Transaction
    suspend fun replaceAllData(
        equipment: List<EquipmentEntity>,
        exercises: List<ExerciseEntity>,
        plans: List<TrainingPlanEntity>,
        templates: List<WorkoutTemplateEntity>,
        workoutExercises: List<WorkoutExerciseEntity>,
        weeklySchedule: List<WeeklyScheduleEntity>,
        sessions: List<WorkoutSessionEntity>,
        sessionSets: List<SessionSetEntity>,
        bodyWeights: List<BodyWeightEntity> = emptyList(),
        waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
        foodItems: List<FoodItemEntity> = emptyList(),
        mealPlans: List<MealPlanEntity> = emptyList(),
        mealSlots: List<MealSlotEntity> = emptyList(),
        mealOptions: List<MealOptionEntity> = emptyList(),
        mealOptionItems: List<MealOptionItemEntity> = emptyList(),
        foodPrices: List<FoodPriceEntity> = emptyList(),
        foodShoppingPreferences: List<FoodShoppingPreferenceEntity> = emptyList(),
        shoppingManualItems: List<ShoppingManualItemEntity> = emptyList(),
        shoppingCheckedStates: List<ShoppingCheckedStateEntity> = emptyList(),
        mealDaySchedules: List<MealDayScheduleEntity> = emptyList(),
        mealCheckIns: List<MealCheckInEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList(),
        metabolicProfile: MetabolicProfileEntity? = null,
        academyCards: List<AcademyCardEntity> = emptyList(),
        academyReviewLogs: List<AcademyReviewLogEntity> = emptyList(),
        dailyHealthMetrics: List<DailyHealthMetricEntity> = emptyList(),
        usageEvents: List<UsageEventEntity>? = null,
        hydrationEntries: List<HydrationEntryEntity> = emptyList()
    ) {
        if (usageEvents != null) clearUsageEvents()
        clearHydrationEntries()
        clearDailyHealthMetrics()
        clearAcademyReviewLogs()
        clearAcademyCards()
        clearMetabolicProfile()
        clearShoppingCheckedStates()
        clearShoppingManualItems()
        clearFoodShoppingPreferences()
        clearFoodPrices()
        clearMealDaySchedules()
        clearMealCheckIns()
        clearReminders()
        clearMealOptionItems()
        clearMealOptions()
        clearMealSlots()
        clearMealPlans()
        clearFoodItems()
        clearWaistMeasurements()
        clearBodyWeights()
        clearSessionSets()
        clearSessions()
        clearWeeklySchedule()
        clearWorkoutExercises()
        clearTemplates()
        clearPlans()
        clearExercises()
        clearEquipment()

        insertEquipment(equipment)
        insertExercises(exercises)
        insertPlans(plans)
        insertTemplates(templates)
        insertWorkoutExercises(workoutExercises)
        insertWeeklySchedule(weeklySchedule)
        insertSessions(sessions)
        insertSessionSets(sessionSets)
        insertBodyWeights(bodyWeights)
        insertWaistMeasurements(waistMeasurements)
        insertFoodItems(foodItems)
        insertMealPlans(mealPlans)
        insertMealSlots(mealSlots)
        insertMealOptions(mealOptions)
        insertMealOptionItems(mealOptionItems)
        insertMealDaySchedules(mealDaySchedules)
        insertMealCheckIns(mealCheckIns)
        insertReminders(reminders)
        insertFoodPrices(foodPrices)
        insertFoodShoppingPreferences(foodShoppingPreferences)
        insertShoppingManualItems(shoppingManualItems)
        insertShoppingCheckedStates(shoppingCheckedStates)
        if (metabolicProfile != null) {
            insertMetabolicProfile(metabolicProfile)
        }
        insertAcademyCards(academyCards)
        insertAcademyReviewLogs(academyReviewLogs)
        insertDailyHealthMetrics(dailyHealthMetrics)
        insertHydrationEntries(hydrationEntries)
        usageEvents?.let { insertUsageEvents(it) }
    }
}
