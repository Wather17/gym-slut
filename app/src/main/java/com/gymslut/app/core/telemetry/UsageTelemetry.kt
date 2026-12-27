package com.gymslut.app.core.telemetry

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.dao.UsageEventDao
import com.gymslut.app.data.local.entity.UsageEventEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/** Stable, payload-free event identifiers persisted by the app. */
enum class UsageEventType(val storageKey: String) {
    SCREEN_TODAY_OPENED("screen.today.opened"),
    SCREEN_PLANS_OPENED("screen.plans.opened"),
    SCREEN_PLAN_DETAIL_OPENED("screen.plan_detail.opened"),
    SCREEN_WORKOUT_EDITOR_OPENED("screen.workout_editor.opened"),
    SCREEN_ACTIVE_WORKOUT_OPENED("screen.active_workout.opened"),
    SCREEN_CATALOG_OPENED("screen.catalog.opened"),
    SCREEN_MEALS_OPENED("screen.meals.opened"),
    SCREEN_MEAL_PLAN_DETAIL_OPENED("screen.meal_plan_detail.opened"),
    SCREEN_MEAL_OPTION_EDITOR_OPENED("screen.meal_option_editor.opened"),
    SCREEN_HISTORY_OPENED("screen.history.opened"),
    SCREEN_SESSION_DETAIL_OPENED("screen.session_detail.opened"),
    SCREEN_EXERCISE_HISTORY_OPENED("screen.exercise_history.opened"),
    SCREEN_BODY_MEASUREMENTS_OPENED("screen.body_measurements.opened"),
    SCREEN_ACADEMY_OPENED("screen.academy.opened"),
    SCREEN_ACADEMY_STUDY_OPENED("screen.academy_study.opened"),
    SCREEN_ACADEMY_SETTINGS_OPENED("screen.academy_settings.opened"),
    SCREEN_GAMIFICATION_OPENED("screen.gamification.opened"),
    SCREEN_HEALTH_OPENED("screen.health.opened"),
    SCREEN_SETTINGS_OPENED("screen.settings.opened"),
    WORKOUT_FINISHED("workout.finished"),
    TRAINING_PLAN_SAVED("training_plan.saved"),
    TRAINING_PLAN_DELETED("training_plan.deleted"),
    WORKOUT_TEMPLATE_SAVED("workout_template.saved"),
    WORKOUT_TEMPLATE_DELETED("workout_template.deleted"),
    EQUIPMENT_SAVED("equipment.saved"),
    EQUIPMENT_DELETED("equipment.deleted"),
    EXERCISE_SAVED("exercise.saved"),
    EXERCISE_DELETED("exercise.deleted"),
    MEAL_PLAN_SAVED("meal_plan.saved"),
    MEAL_PLAN_DELETED("meal_plan.deleted"),
    MEAL_OPTION_SAVED("meal_option.saved"),
    MEAL_OPTION_DELETED("meal_option.deleted"),
    MEAL_CHECK_IN_SAVED("meal_check_in.saved"),
    MEAL_CHECK_IN_DELETED("meal_check_in.deleted"),
    FOOD_SAVED("food.saved"),
    FOOD_DELETED("food.deleted"),
    FOOD_PRICE_SAVED("food_price.saved"),
    FOOD_PRICE_DELETED("food_price.deleted"),
    PLAN_IMPORTED("training_plan.imported"),
    BODY_WEIGHT_SAVED("body_weight.saved"),
    BODY_WEIGHT_DELETED("body_weight.deleted"),
    WAIST_MEASUREMENT_SAVED("waist_measurement.saved"),
    WAIST_MEASUREMENT_DELETED("waist_measurement.deleted"),
    ACADEMY_REVIEW_SUBMITTED("academy.review_submitted"),
    HEALTH_SYNC_COMPLETED("health.sync_completed"),
    BACKUP_EXPORTED("backup.exported"),
    BACKUP_RESTORED("backup.restored"),
    R2_BACKUP_COMPLETED("backup.r2_completed");

    companion object {
        private val byStorageKey = entries.associateBy(UsageEventType::storageKey)

        fun fromStorageKey(value: String): UsageEventType? = byStorageKey[value]
    }
}

data class UsageEvent(
    val eventType: UsageEventType,
    val occurredAtEpochMs: Long
)

interface UsageTelemetry {
    val events: Flow<List<UsageEvent>>
    val eventCount: Flow<Int>
    suspend fun record(eventType: UsageEventType)
    suspend fun getAll(): List<UsageEvent>
    suspend fun clearAll()
}

object NoOpUsageTelemetry : UsageTelemetry {
    override val events: Flow<List<UsageEvent>> = emptyFlow()
    override val eventCount: Flow<Int> = flowOf(0)
    override suspend fun record(eventType: UsageEventType) = Unit
    override suspend fun getAll(): List<UsageEvent> = emptyList()
    override suspend fun clearAll() = Unit
}

@Singleton
class RoomUsageTelemetry @Inject constructor(
    private val usageEventDao: UsageEventDao,
    private val preferencesRepository: PreferencesRepository,
    private val currentTimeProvider: CurrentTimeProvider
) : UsageTelemetry {
    override val events: Flow<List<UsageEvent>> = usageEventDao.observeAll().map { rows ->
        rows.mapNotNull(UsageEventEntity::toUsageEventOrNull)
    }

    override val eventCount: Flow<Int> = usageEventDao.observeCount()

    override suspend fun record(eventType: UsageEventType) {
        try {
            if (!preferencesRepository.telemetryCollectionEnabled.first()) return
            usageEventDao.insert(
                UsageEventEntity(
                    eventType = eventType.storageKey,
                    occurredAtEpochMs = currentTimeProvider.nowEpochMs()
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Usage collection must not break the domain action it observes.
        }
    }

    override suspend fun getAll(): List<UsageEvent> =
        usageEventDao.getAll().mapNotNull(UsageEventEntity::toUsageEventOrNull)

    override suspend fun clearAll() {
        usageEventDao.deleteAll()
    }
}

private fun UsageEventEntity.toUsageEventOrNull(): UsageEvent? =
    UsageEventType.fromStorageKey(eventType)?.let { type ->
        UsageEvent(eventType = type, occurredAtEpochMs = occurredAtEpochMs)
    }
