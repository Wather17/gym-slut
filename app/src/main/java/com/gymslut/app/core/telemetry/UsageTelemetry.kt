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
    SCREEN_MEAL_OVERVIEW_OPENED("screen.meal_overview.opened"),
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
    R2_BACKUP_COMPLETED("backup.r2_completed"),
    APP_FOREGROUND_OPENED("app.foreground.opened"),
    SCREEN_MEAL_SHOPPING_OPENED("screen.meal_shopping.opened"),
    SCREEN_MEAL_BUDGET_OPENED("screen.meal_budget.opened"),
    SCREEN_FOOD_CATALOG_OPENED("screen.food_catalog.opened"),
    SCREEN_BODY_WEIGHT_TAB_OPENED("screen.body_weight_tab.opened"),
    SCREEN_WAIST_TAB_OPENED("screen.waist_tab.opened"),
    SCREEN_EQUIPMENT_TAB_OPENED("screen.equipment_tab.opened"),
    SCREEN_EXERCISES_TAB_OPENED("screen.exercises_tab.opened"),
    WORKOUT_DISCARDED("workout.discarded"),
    WORKOUT_PROGRESSION_KEPT_PREVIOUS("workout.progression_kept_previous"),
    WORKOUT_EXERCISE_ADDED("workout.exercise_added"),
    WORKOUT_EXERCISE_REPLACED("workout.exercise_replaced"),
    WORKOUT_EXERCISE_REMOVED("workout.exercise_removed"),
    WORKOUT_EXTRA_SET_ADDED("workout.extra_set_added"),
    WORKOUT_REST_TIMER_ADJUSTED("workout.rest_timer_adjusted"),
    WORKOUT_RIR_USED("workout.rir_used"),
    WORKOUT_WARMUP_TOGGLED("workout.warmup_toggled"),
    WORKOUT_DISCOMFORT_TOGGLED("workout.discomfort_toggled"),
    WORKOUT_READINESS_SET("workout.readiness_set"),
    TRAINING_PLAN_ACTIVATED("training_plan.activated"),
    TRAINING_PLAN_EXPORTED("training_plan.exported"),
    TRAINING_PLAN_AI_PROMPT_COPIED("training_plan.ai_prompt_copied"),
    WORKOUT_SCHEDULE_UPDATED("workout_schedule.updated"),
    MEAL_PLAN_ACTIVATED("meal_plan.activated"),
    MEAL_PLAN_IMPORTED("meal_plan.imported"),
    MEAL_PLAN_AI_PROMPT_COPIED("meal_plan.ai_prompt_copied"),
    SHOPPING_ITEM_CHECKED("shopping.item_checked"),
    SHOPPING_MANUAL_ITEM_ADDED("shopping.manual_item_added"),
    SHOPPING_TRIP_RESET("shopping.trip_reset"),
    SHOPPING_PERIOD_CHANGED("shopping.period_changed"),
    MEAL_BUDGET_DAYS_CHANGED("meal_budget.days_changed"),
    HYDRATION_QUICK_ADDED("hydration.quick_added"),
    HYDRATION_CUSTOM_ADDED("hydration.custom_added"),
    HYDRATION_DAILY_SET("hydration.daily_set"),
    SAMSUNG_HEALTH_IMPORTED("health.samsung_imported"),
    HEALTH_WINDOW_CHANGED("health.window_changed"),
    SESSION_DELETED("session.deleted"),
    REMINDER_SAVED("reminder.saved"),
    R2_CONFIGURED("backup.r2_configured"),
    R2_MANUAL_BACKUP_TRIGGERED("backup.r2_manual_triggered"),
    R2_RESTORE_COMPLETED("backup.r2_restore_completed"),
    THEME_CHANGED("settings.theme_changed"),
    GAMIFICATION_TOGGLED("settings.gamification_toggled");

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
