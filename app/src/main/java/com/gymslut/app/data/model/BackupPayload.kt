package com.gymslut.app.data.model

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.telemetry.UsageEvent
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.local.entity.UsageEventEntity
import com.gymslut.app.data.local.entity.ReminderEntity
import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val equipment: List<EquipmentBackupDto> = emptyList(),
    val exercises: List<ExerciseBackupDto> = emptyList(),
    val trainingPlans: List<TrainingPlanBackupDto> = emptyList(),
    val workoutTemplates: List<WorkoutTemplateBackupDto> = emptyList(),
    val workoutExercises: List<WorkoutExerciseBackupDto> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleBackupDto> = emptyList(),
    val workoutSessions: List<WorkoutSessionBackupDto> = emptyList(),
    val sessionSets: List<SessionSetBackupDto> = emptyList(),
    val bodyWeights: List<BodyWeightBackupDto> = emptyList(),
    val waistMeasurements: List<WaistMeasurementBackupDto> = emptyList(),
    val foodItems: List<FoodItemBackupDto> = emptyList(),
    val mealPlans: List<MealPlanBackupDto> = emptyList(),
    val mealSlots: List<MealSlotBackupDto> = emptyList(),
    val mealOptions: List<MealOptionBackupDto> = emptyList(),
    val mealOptionItems: List<MealOptionItemBackupDto> = emptyList(),
    val foodPrices: List<FoodPriceBackupDto> = emptyList(),
    val foodShoppingPreferences: List<FoodShoppingPreferenceBackupDto> = emptyList(),
    val shoppingManualItems: List<ShoppingManualItemBackupDto> = emptyList(),
    val shoppingCheckedStates: List<ShoppingCheckedStateBackupDto> = emptyList(),
    val mealDaySchedules: List<MealDayScheduleBackupDto> = emptyList(),
    val mealCheckIns: List<MealCheckInBackupDto> = emptyList(),
    val reminders: List<ReminderBackupDto> = emptyList(),
    val userPreferences: UserPreferencesBackupDto? = null,
    val cloudBackupSettings: CloudBackupSettingsBackupDto? = null,
    val metabolicProfile: MetabolicProfileBackupDto? = null,
    val academyCards: List<AcademyCardBackupDto> = emptyList(),
    val academyReviewLogs: List<AcademyReviewLogBackupDto> = emptyList(),
    val academyPreferences: AcademyPreferencesBackupDto? = null,
    val dailyHealthMetrics: List<DailyHealthMetricBackupDto> = emptyList(),
    /** Null means the backup intentionally does not represent the device's local telemetry history. */
    val telemetryEvents: List<UsageEventBackupDto>? = null,
    val hydrationEntries: List<HydrationEntryBackupDto> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 24
    }
}

@Serializable
data class HydrationEntryBackupDto(
    val id: Long,
    val dateEpochDay: Long,
    val volumeMl: Int,
    val recordedAtEpochMs: Long? = null,
    val source: HydrationEntrySource,
    val externalId: String? = null,
    val createdAtEpochMs: Long
)

fun HydrationEntryEntity.toBackupDto() = HydrationEntryBackupDto(
    id = id,
    dateEpochDay = dateEpochDay,
    volumeMl = volumeMl,
    recordedAtEpochMs = recordedAtEpochMs,
    source = source,
    externalId = externalId,
    createdAtEpochMs = createdAtEpochMs
)

fun HydrationEntryBackupDto.toEntity() = HydrationEntryEntity(
    id = id,
    dateEpochDay = dateEpochDay,
    volumeMl = volumeMl,
    recordedAtEpochMs = recordedAtEpochMs,
    source = source,
    externalId = externalId,
    createdAtEpochMs = createdAtEpochMs
)

@Serializable
data class UsageEventBackupDto(
    val eventId: String,
    val occurredAtEpochMs: Long
)

fun UsageEventEntity.toBackupDto(): UsageEventBackupDto? =
    UsageEventType.fromStorageKey(eventType)
        ?.takeIf { occurredAtEpochMs >= 0L }
        ?.let { UsageEventBackupDto(eventId = it.storageKey, occurredAtEpochMs = occurredAtEpochMs) }

fun UsageEvent.toBackupDto() = UsageEventBackupDto(
    eventId = eventType.storageKey,
    occurredAtEpochMs = occurredAtEpochMs
)

fun UsageEventBackupDto.toEntity() = UsageEventEntity(
    eventType = eventId,
    occurredAtEpochMs = occurredAtEpochMs
)

@Serializable
data class DailyHealthMetricBackupDto(
    val dateEpochDay: Long,
    val sleepDurationMinutes: Int? = null,
    val sleepStartEpochMs: Long? = null,
    val sleepEndEpochMs: Long? = null,
    val sleepDeepMinutes: Int? = null,
    val sleepRemMinutes: Int? = null,
    val sleepLightMinutes: Int? = null,
    val sleepAwakeMinutes: Int? = null,
    val stepsCount: Int? = null,
    val hydrationMl: Int? = null,
    val syncedAtEpochMs: Long,
    val sleepScore: Int? = null,
    val sleepEfficiencyPercent: Double? = null,
    val activeCaloriesKcal: Double? = null,
    val restCaloriesKcal: Double? = null,
    val exerciseCaloriesKcal: Double? = null,
    val activeTimeMinutes: Int? = null,
    val exerciseTimeMinutes: Int? = null,
    val dynamicActiveTimeMinutes: Int? = null,
    val floorsClimbed: Int? = null,
    val minHeartRateBpm: Int? = null,
    val avgHeartRateBpm: Int? = null
)

fun DailyHealthMetricEntity.toBackupDto() = DailyHealthMetricBackupDto(
    dateEpochDay = dateEpochDay,
    sleepDurationMinutes = sleepDurationMinutes,
    sleepStartEpochMs = sleepStartEpochMs,
    sleepEndEpochMs = sleepEndEpochMs,
    sleepDeepMinutes = sleepDeepMinutes,
    sleepRemMinutes = sleepRemMinutes,
    sleepLightMinutes = sleepLightMinutes,
    sleepAwakeMinutes = sleepAwakeMinutes,
    stepsCount = stepsCount,
    hydrationMl = hydrationMl,
    syncedAtEpochMs = syncedAtEpochMs,
    sleepScore = sleepScore,
    sleepEfficiencyPercent = sleepEfficiencyPercent,
    activeCaloriesKcal = activeCaloriesKcal,
    restCaloriesKcal = restCaloriesKcal,
    exerciseCaloriesKcal = exerciseCaloriesKcal,
    activeTimeMinutes = activeTimeMinutes,
    exerciseTimeMinutes = exerciseTimeMinutes,
    dynamicActiveTimeMinutes = dynamicActiveTimeMinutes,
    floorsClimbed = floorsClimbed,
    minHeartRateBpm = minHeartRateBpm,
    avgHeartRateBpm = avgHeartRateBpm
)

fun DailyHealthMetricBackupDto.toEntity() = DailyHealthMetricEntity(
    dateEpochDay = dateEpochDay,
    sleepDurationMinutes = sleepDurationMinutes,
    sleepStartEpochMs = sleepStartEpochMs,
    sleepEndEpochMs = sleepEndEpochMs,
    sleepDeepMinutes = sleepDeepMinutes,
    sleepRemMinutes = sleepRemMinutes,
    sleepLightMinutes = sleepLightMinutes,
    sleepAwakeMinutes = sleepAwakeMinutes,
    stepsCount = stepsCount,
    hydrationMl = hydrationMl,
    syncedAtEpochMs = syncedAtEpochMs,
    sleepScore = sleepScore,
    sleepEfficiencyPercent = sleepEfficiencyPercent,
    activeCaloriesKcal = activeCaloriesKcal,
    restCaloriesKcal = restCaloriesKcal,
    exerciseCaloriesKcal = exerciseCaloriesKcal,
    activeTimeMinutes = activeTimeMinutes,
    exerciseTimeMinutes = exerciseTimeMinutes,
    dynamicActiveTimeMinutes = dynamicActiveTimeMinutes,
    floorsClimbed = floorsClimbed,
    minHeartRateBpm = minHeartRateBpm,
    avgHeartRateBpm = avgHeartRateBpm
)

@Serializable
data class AcademyPreferencesBackupDto(
    val dailyNewLimit: Int,
    val desiredRetention: Double,
    val reminderEnabled: Boolean,
    val reminderTimeLocal: String
) {
    fun toPreferences() = AcademyPreferences(
        dailyNewLimit = dailyNewLimit,
        desiredRetention = desiredRetention,
        reminderEnabled = reminderEnabled,
        reminderTimeLocal = reminderTimeLocal
    )

    companion object {
        fun from(preferences: AcademyPreferences) = AcademyPreferencesBackupDto(
            dailyNewLimit = preferences.dailyNewLimit,
            desiredRetention = preferences.desiredRetention,
            reminderEnabled = preferences.reminderEnabled,
            reminderTimeLocal = preferences.reminderTimeLocal
        )
    }
}

@Serializable
data class AcademyCardBackupDto(
    val id: Long,
    val stableKey: String,
    val sourceType: AcademyCardSourceType,
    val sourceId: Long? = null,
    val category: AcademyCardCategory,
    val status: AcademyCardStatus,
    val state: AcademyCardState,
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val lastReviewEpochMs: Long? = null,
    val dueEpochMs: Long,
    val schedulerVersion: String,
    val parametersJson: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

fun AcademyCardEntity.toBackupDto() = AcademyCardBackupDto(
    id = id,
    stableKey = stableKey,
    sourceType = sourceType,
    sourceId = sourceId,
    category = category,
    status = status,
    state = state,
    stability = stability,
    difficulty = difficulty,
    reps = reps,
    lapses = lapses,
    lastReviewEpochMs = lastReviewEpochMs,
    dueEpochMs = dueEpochMs,
    schedulerVersion = schedulerVersion,
    parametersJson = parametersJson,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

fun AcademyCardBackupDto.toEntity() = AcademyCardEntity(
    id = id,
    stableKey = stableKey,
    sourceType = sourceType,
    sourceId = sourceId,
    category = category,
    status = status,
    state = state,
    stability = stability,
    difficulty = difficulty,
    reps = reps,
    lapses = lapses,
    lastReviewEpochMs = lastReviewEpochMs,
    dueEpochMs = dueEpochMs,
    schedulerVersion = schedulerVersion,
    parametersJson = parametersJson,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs
)

@Serializable
data class AcademyReviewLogBackupDto(
    val id: Long,
    val cardId: Long,
    val requestKey: String,
    val rating: AcademyRating,
    val reviewedAtEpochMs: Long,
    val previousState: AcademyCardState,
    val nextState: AcademyCardState,
    val previousIntervalDays: Double,
    val nextIntervalDays: Double,
    val stabilityBefore: Double,
    val stabilityAfter: Double,
    val difficultyBefore: Double,
    val difficultyAfter: Double,
    val elapsedDays: Double,
    val scheduledDays: Double,
    val desiredRetention: Double
)

fun AcademyReviewLogEntity.toBackupDto() = AcademyReviewLogBackupDto(
    id = id,
    cardId = cardId,
    requestKey = requestKey,
    rating = rating,
    reviewedAtEpochMs = reviewedAtEpochMs,
    previousState = previousState,
    nextState = nextState,
    previousIntervalDays = previousIntervalDays,
    nextIntervalDays = nextIntervalDays,
    stabilityBefore = stabilityBefore,
    stabilityAfter = stabilityAfter,
    difficultyBefore = difficultyBefore,
    difficultyAfter = difficultyAfter,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    desiredRetention = desiredRetention
)

fun AcademyReviewLogBackupDto.toEntity() = AcademyReviewLogEntity(
    id = id,
    cardId = cardId,
    requestKey = requestKey,
    rating = rating,
    reviewedAtEpochMs = reviewedAtEpochMs,
    previousState = previousState,
    nextState = nextState,
    previousIntervalDays = previousIntervalDays,
    nextIntervalDays = nextIntervalDays,
    stabilityBefore = stabilityBefore,
    stabilityAfter = stabilityAfter,
    difficultyBefore = difficultyBefore,
    difficultyAfter = difficultyAfter,
    elapsedDays = elapsedDays,
    scheduledDays = scheduledDays,
    desiredRetention = desiredRetention
)

@Serializable
data class MealCheckInBackupDto(
    val id: Long,
    val dateEpochDay: Long,
    val mealPlanId: Long,
    val mealSlotId: Long,
    val status: MealCheckInStatus,
    val followedOptionId: Long?,
    val updatedAtEpochMs: Long
)

fun MealCheckInEntity.toBackupDto() = MealCheckInBackupDto(
    id = id,
    dateEpochDay = dateEpochDay,
    mealPlanId = mealPlanId,
    mealSlotId = mealSlotId,
    status = status,
    followedOptionId = followedOptionId,
    updatedAtEpochMs = updatedAtEpochMs
)

fun MealCheckInBackupDto.toEntity() = MealCheckInEntity(
    id = id,
    dateEpochDay = dateEpochDay,
    mealPlanId = mealPlanId,
    mealSlotId = mealSlotId,
    status = status,
    followedOptionId = followedOptionId,
    updatedAtEpochMs = updatedAtEpochMs
)

@Serializable
data class UserPreferencesBackupDto(
    val themeMode: String,
    val keepScreenOn: Boolean,
    val hapticFeedbackEnabled: Boolean,
    val autoStartRestTimer: Boolean,
    val restTimerVibrationEnabled: Boolean,
    val workoutNotificationControlEnabled: Boolean,
    val gamificationEnabled: Boolean? = null,
    val telemetryCollectionEnabled: Boolean? = null,
    val includeTelemetryInBackup: Boolean? = null
) {
    fun toWorkoutPreferences() = WorkoutPreferences(
        keepScreenOn = keepScreenOn,
        hapticFeedbackEnabled = hapticFeedbackEnabled,
        autoStartRestTimer = autoStartRestTimer,
        restTimerVibrationEnabled = restTimerVibrationEnabled,
        workoutNotificationControlEnabled = workoutNotificationControlEnabled
    )

    fun toThemeMode(): ThemeMode = ThemeMode.valueOf(themeMode)

    companion object {
        fun from(
            themeMode: ThemeMode,
            preferences: WorkoutPreferences,
            gamificationEnabled: Boolean = true,
            telemetryCollectionEnabled: Boolean = true,
            includeTelemetryInBackup: Boolean = true
        ) = UserPreferencesBackupDto(
            themeMode = themeMode.name,
            keepScreenOn = preferences.keepScreenOn,
            hapticFeedbackEnabled = preferences.hapticFeedbackEnabled,
            autoStartRestTimer = preferences.autoStartRestTimer,
            restTimerVibrationEnabled = preferences.restTimerVibrationEnabled,
            workoutNotificationControlEnabled = preferences.workoutNotificationControlEnabled,
            gamificationEnabled = gamificationEnabled,
            telemetryCollectionEnabled = telemetryCollectionEnabled,
            includeTelemetryInBackup = includeTelemetryInBackup
        )
    }
}

@Serializable
data class CloudBackupSettingsBackupDto(
    val autoBackupEnabled: Boolean,
    val wifiOnly: Boolean,
    val retentionCount: Int
) {
    fun toSettings() = CloudBackupSettings(
        autoBackupEnabled = autoBackupEnabled,
        wifiOnly = wifiOnly,
        retentionCount = retentionCount
    )

    companion object {
        fun from(settings: CloudBackupSettings) = CloudBackupSettingsBackupDto(
            autoBackupEnabled = settings.autoBackupEnabled,
            wifiOnly = settings.wifiOnly,
            retentionCount = settings.retentionCount
        )
    }
}

@Serializable
data class ReminderBackupDto(
    val id: String,
    val title: String,
    val message: String,
    val domainKey: String,
    val route: String,
    val recurrence: String,
    val anchorDateEpochDay: Long,
    val localTime: String,
    val weekdays: String = "",
    val intervalDays: Int = 1,
    val enabled: Boolean = true,
    val snoozeEnabled: Boolean = false,
    val suppressIfSatisfiedToday: Boolean = false,
    val snoozedUntilEpochMs: Long? = null,
    val lastNotifiedDateEpochDay: Long? = null
)

fun ReminderEntity.toBackupDto() = ReminderBackupDto(
    id, title, message, domainKey, route, recurrence, anchorDateEpochDay, localTime,
    weekdays, intervalDays, enabled, snoozeEnabled, suppressIfSatisfiedToday, snoozedUntilEpochMs, lastNotifiedDateEpochDay
)

fun ReminderBackupDto.toEntity() = ReminderEntity(
    id, title, message, domainKey, route, recurrence, anchorDateEpochDay, localTime,
    weekdays, intervalDays, enabled, snoozeEnabled, suppressIfSatisfiedToday, snoozedUntilEpochMs, lastNotifiedDateEpochDay
)

@Serializable
data class EquipmentBackupDto(
    val id: Long,
    val name: String,
    val category: EquipmentCategory,
    val notes: String = "",
    val isCustom: Boolean = false,
    val defaultImageKey: String? = null,
    val customImagePath: String? = null,
    val loadIncrementKg: Double? = null
)

@Serializable
data class ExerciseBackupDto(
    val id: Long,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscle: MuscleGroup? = null,
    val equipmentId: Long,
    val notes: String = "",
    val isCustom: Boolean = false,
    val youtubeUrl: String? = null,
    val defaultImageKey: String? = null,
    val customImagePath: String? = null,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
)

@Serializable
data class TrainingPlanBackupDto(
    val id: Long,
    val name: String,
    val isActive: Boolean = false,
    val createdAtEpochMs: Long
)

@Serializable
data class WorkoutTemplateBackupDto(
    val id: Long,
    val planId: Long,
    val name: String,
    val orderIndex: Int
)

@Serializable
data class WorkoutExerciseBackupDto(
    val id: Long,
    val workoutTemplateId: Long,
    val exerciseId: Long,
    val orderIndex: Int,
    val targetSets: Int,
    val targetReps: Int,
    val restSeconds: Int,
    val targetDurationSeconds: Int? = null,
    val targetDistanceKm: Double? = null,
    val targetRepsMin: Int? = null
)

@Serializable
data class WeeklyScheduleBackupDto(
    val planId: Long,
    val dayOfWeek: Int,
    val workoutTemplateId: Long? = null
)

@Serializable
data class WorkoutSessionBackupDto(
    val id: Long,
    val planId: Long? = null,
    val workoutTemplateId: Long? = null,
    val workoutNameSnapshot: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val readiness: SessionReadiness? = null
)

@Serializable
data class SessionSetBackupDto(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long? = null,
    val exerciseNameSnapshot: String,
    val equipmentNameSnapshot: String,
    val exerciseOrderIndex: Int,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val restSeconds: Int? = null,
    val trackingTypeSnapshot: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
    val durationSeconds: Int? = null,
    val distanceKm: Double? = null,
    val rir: Int? = null,
    val setType: SessionSetType = SessionSetType.WORKING,
    val hasDiscomfort: Boolean = false
)

@Serializable
data class BodyWeightBackupDto(
    val id: Long,
    val weightKg: Double,
    val measuredAtEpochMs: Long
)

@Serializable
data class WaistMeasurementBackupDto(
    val id: Long,
    val circumferenceCm: Double,
    val measuredAtEpochMs: Long
)

@Serializable
data class MetabolicProfileBackupDto(
    val id: Int = MetabolicProfileEntity.SINGLETON_ID,
    val biologicalSex: BiologicalSex,
    val ageYears: Int,
    val heightCm: Int,
    val activityLevel: ActivityLevel,
    val goal: NutritionGoal,
    val updatedAtEpochMs: Long
)

fun MetabolicProfileEntity.toBackupDto() = MetabolicProfileBackupDto(
    id = id,
    biologicalSex = biologicalSex,
    ageYears = ageYears,
    heightCm = heightCm,
    activityLevel = activityLevel,
    goal = goal,
    updatedAtEpochMs = updatedAtEpochMs
)

fun MetabolicProfileBackupDto.toEntity() = MetabolicProfileEntity(
    id = id,
    biologicalSex = biologicalSex,
    ageYears = ageYears,
    heightCm = heightCm,
    activityLevel = activityLevel,
    goal = goal,
    updatedAtEpochMs = updatedAtEpochMs
)

fun EquipmentEntity.toBackupDto() =
    EquipmentBackupDto(id, name, category, notes, isCustom, defaultImageKey, customImagePath, loadIncrementKg)

fun EquipmentBackupDto.toEntity() =
    EquipmentEntity(id, name, category, notes, isCustom, defaultImageKey, customImagePath, loadIncrementKg)

fun ExerciseEntity.toBackupDto() =
    ExerciseBackupDto(id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom, youtubeUrl, defaultImageKey, customImagePath, trackingType)

fun ExerciseBackupDto.toEntity() =
    ExerciseEntity(id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom, youtubeUrl, defaultImageKey, customImagePath, trackingType)

fun TrainingPlanEntity.toBackupDto() = TrainingPlanBackupDto(id, name, isActive, createdAtEpochMs)
fun TrainingPlanBackupDto.toEntity() = TrainingPlanEntity(id, name, isActive, createdAtEpochMs)

fun WorkoutTemplateEntity.toBackupDto() = WorkoutTemplateBackupDto(id, planId, name, orderIndex)
fun WorkoutTemplateBackupDto.toEntity() = WorkoutTemplateEntity(id, planId, name, orderIndex)

fun WorkoutExerciseEntity.toBackupDto() =
    WorkoutExerciseBackupDto(
        id, workoutTemplateId, exerciseId, orderIndex, targetSets, targetReps, restSeconds,
        targetDurationSeconds, targetDistanceKm, targetRepsMin
    )

fun WorkoutExerciseBackupDto.toEntity() =
    WorkoutExerciseEntity(
        id, workoutTemplateId, exerciseId, orderIndex, targetSets, targetReps, restSeconds,
        targetDurationSeconds, targetDistanceKm, targetRepsMin
    )

fun WeeklyScheduleEntity.toBackupDto() = WeeklyScheduleBackupDto(planId, dayOfWeek, workoutTemplateId)
fun WeeklyScheduleBackupDto.toEntity() = WeeklyScheduleEntity(planId, dayOfWeek, workoutTemplateId)

fun WorkoutSessionEntity.toBackupDto() =
    WorkoutSessionBackupDto(id, planId, workoutTemplateId, workoutNameSnapshot, startedAtEpochMs, finishedAtEpochMs, readiness)

fun WorkoutSessionBackupDto.toEntity() =
    WorkoutSessionEntity(id, planId, workoutTemplateId, workoutNameSnapshot, startedAtEpochMs, finishedAtEpochMs, readiness)

fun SessionSetEntity.toBackupDto() = SessionSetBackupDto(
    id, sessionId, exerciseId, exerciseNameSnapshot, equipmentNameSnapshot,
    exerciseOrderIndex, setNumber, weightKg, reps, completed, completedAtEpochMs, restSeconds,
    trackingTypeSnapshot, durationSeconds, distanceKm, rir, setType, hasDiscomfort
)

fun SessionSetBackupDto.toEntity() = SessionSetEntity(
    id, sessionId, exerciseId, exerciseNameSnapshot, equipmentNameSnapshot,
    exerciseOrderIndex, setNumber, weightKg, reps, completed, completedAtEpochMs, restSeconds,
    trackingTypeSnapshot, durationSeconds, distanceKm, rir, setType, hasDiscomfort
)

fun BodyWeightEntity.toBackupDto() = BodyWeightBackupDto(id, weightKg, measuredAtEpochMs)
fun BodyWeightBackupDto.toEntity() = BodyWeightEntity(id, weightKg, measuredAtEpochMs)

fun WaistMeasurementEntity.toBackupDto() = WaistMeasurementBackupDto(id, circumferenceCm, measuredAtEpochMs)
fun WaistMeasurementBackupDto.toEntity() = WaistMeasurementEntity(id, circumferenceCm, measuredAtEpochMs)

@Serializable
data class FoodItemBackupDto(
    val id: Long,
    val stableKey: String,
    val name: String,
    val variant: String = "",
    val category: FoodCategory = FoodCategory.OTHER,
    val referenceQuantity: Double,
    val referenceUnit: FoodUnit = FoodUnit.GRAM,
    val referencePrepState: FoodPrepState = FoodPrepState.RAW,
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

fun FoodItemEntity.toBackupDto() = FoodItemBackupDto(
    id = id,
    stableKey = stableKey,
    name = name,
    variant = variant,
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
    notes = notes,
    purchaseUnit = purchaseUnit,
    purchasePrepState = purchasePrepState
)

fun FoodItemBackupDto.toEntity(): FoodItemEntity {
    require((purchaseUnit == null) == (purchasePrepState == null)) {
        "Unidade e estado da forma de compra devem ser restaurados juntos."
    }
    return FoodItemEntity(
        id = id,
        stableKey = stableKey,
        name = name,
        variant = variant,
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
        notes = notes,
        purchaseUnit = purchaseUnit,
        purchasePrepState = purchasePrepState
    )
}

@Serializable
data class MealPlanBackupDto(
    val id: Long,
    val name: String,
    val isActive: Boolean = false,
    val notes: String = "",
    val createdAtEpochMs: Long,
    val targetKcal: Double? = null,
    val targetProteinGrams: Double? = null,
    val targetCarbsGrams: Double? = null,
    val targetFatGrams: Double? = null
)

@Serializable
data class MealSlotBackupDto(
    val id: Long,
    val mealPlanId: Long,
    val mealType: MealType = MealType.SNACK,
    val label: String,
    val orderIndex: Int
)

@Serializable
data class MealOptionBackupDto(
    val id: Long,
    val mealSlotId: Long,
    val name: String,
    val orderIndex: Int,
    val occurrencesPerWeek: Int = 0,
    val prepTimeMinutes: Int? = null,
    val practicalityLevel: MealPracticality? = null,
    val yieldServings: Double? = null,
    val notes: String = ""
)

@Serializable
data class MealOptionItemBackupDto(
    val id: Long,
    val mealOptionId: Long,
    val foodItemId: Long,
    val orderIndex: Int,
    val quantity: Double,
    val unit: FoodUnit = FoodUnit.GRAM,
    val prepState: FoodPrepState = FoodPrepState.RAW
)

@Serializable
data class MealDayScheduleBackupDto(
    val id: Long,
    val mealPlanId: Long,
    val mealSlotId: Long,
    val dayOfWeek: Int,
    val mealOptionId: Long?
)

fun MealDayScheduleEntity.toBackupDto() =
    MealDayScheduleBackupDto(id, mealPlanId, mealSlotId, dayOfWeek, mealOptionId)

fun MealDayScheduleBackupDto.toEntity() =
    MealDayScheduleEntity(id, mealPlanId, mealSlotId, dayOfWeek, mealOptionId)

fun MealPlanEntity.toBackupDto() = MealPlanBackupDto(
    id, name, isActive, notes, createdAtEpochMs,
    targetKcal, targetProteinGrams, targetCarbsGrams, targetFatGrams
)

fun MealPlanBackupDto.toEntity() = MealPlanEntity(
    id, name, isActive, notes, createdAtEpochMs,
    targetKcal, targetProteinGrams, targetCarbsGrams, targetFatGrams
)

fun MealSlotEntity.toBackupDto() = MealSlotBackupDto(id, mealPlanId, mealType, label, orderIndex)
fun MealSlotBackupDto.toEntity() = MealSlotEntity(id, mealPlanId, mealType, label, orderIndex)

fun MealOptionEntity.toBackupDto() = MealOptionBackupDto(
    id, mealSlotId, name, orderIndex, occurrencesPerWeek, prepTimeMinutes, practicalityLevel, yieldServings, notes
)

fun MealOptionBackupDto.toEntity() = MealOptionEntity(
    id, mealSlotId, name, orderIndex, occurrencesPerWeek, prepTimeMinutes, practicalityLevel, yieldServings, notes
)

fun MealOptionItemEntity.toBackupDto() = MealOptionItemBackupDto(
    id, mealOptionId, foodItemId, orderIndex, quantity, unit, prepState
)

fun MealOptionItemBackupDto.toEntity() = MealOptionItemEntity(
    id, mealOptionId, foodItemId, orderIndex, quantity, unit, prepState
)

@Serializable
data class FoodPriceBackupDto(
    val foodItemId: Long,
    val priceCents: Long,
    val packageQuantity: Double,
    val packageUnit: FoodUnit = FoodUnit.GRAM,
    val packagePrepState: FoodPrepState = FoodPrepState.RAW,
    val updatedAtEpochMs: Long
)

fun FoodPriceEntity.toBackupDto() = FoodPriceBackupDto(
    foodItemId, priceCents, packageQuantity, packageUnit, packagePrepState, updatedAtEpochMs
)

fun FoodPriceBackupDto.toEntity() = FoodPriceEntity(
    foodItemId, priceCents, packageQuantity, packageUnit, packagePrepState, updatedAtEpochMs
)

@Serializable
data class FoodShoppingPreferenceBackupDto(
    val foodItemId: Long,
    val priority: ShoppingPriority = ShoppingPriority.ESSENTIAL
)

@Serializable
data class ShoppingManualItemBackupDto(
    val id: Long,
    val foodItemId: Long,
    val quantity: Double? = null,
    val unit: FoodUnit? = null,
    val prepState: FoodPrepState? = null,
    val checked: Boolean = false
)

@Serializable
data class ShoppingCheckedStateBackupDto(
    val entryKey: String,
    val checked: Boolean
)

fun FoodShoppingPreferenceEntity.toBackupDto() = FoodShoppingPreferenceBackupDto(foodItemId, priority)
fun FoodShoppingPreferenceBackupDto.toEntity() = FoodShoppingPreferenceEntity(foodItemId, priority)

fun ShoppingManualItemEntity.toBackupDto() = ShoppingManualItemBackupDto(id, foodItemId, quantity, unit, prepState, checked)
fun ShoppingManualItemBackupDto.toEntity() = ShoppingManualItemEntity(id, foodItemId, quantity, unit, prepState, checked)

fun ShoppingCheckedStateEntity.toBackupDto() = ShoppingCheckedStateBackupDto(entryKey, checked)
fun ShoppingCheckedStateBackupDto.toEntity() = ShoppingCheckedStateEntity(entryKey, checked)
