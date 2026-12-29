package com.gymslut.app.core.telemetry

/** Logical module grouping used to summarize usage telemetry over time. */
enum class TelemetryFeatureGroup {
    CORE_APP,
    TODAY,
    ACTIVE_WORKOUT,
    PLANS,
    CATALOG,
    ACADEMY,
    MEALS,
    SHOPPING,
    BUDGET,
    FOOD_CATALOG,
    HISTORY,
    BODY_MEASUREMENTS,
    HEALTH_HYDRATION,
    GAMIFICATION,
    REMINDERS,
    BACKUP_CLOUD,
    SETTINGS
}

/** Semantic category of a telemetry event. */
enum class TelemetryEventKind {
    SESSION,
    SCREEN,
    ACTION,
    SUBFEATURE,
    SYSTEM
}

/** Static metadata describing how an allowlisted telemetry event should be analyzed. */
data class UsageEventMetadata(
    val eventType: UsageEventType,
    val featureGroup: TelemetryFeatureGroup,
    val kind: TelemetryEventKind,
    val trackedSinceIsoDate: String? = null,
    val isHighFrequencyDeduplicated: Boolean = false
)

/** Source of truth for static metadata covering every [UsageEventType]. */
object UsageTelemetryCatalog {
    const val CATALOG_VERSION: Int = 3
    private const val V2_TRACKED_SINCE = "2026-12-27"
    private const val V3_TRACKED_SINCE = "2026-12-29"

    val allMetadata: List<UsageEventMetadata> = listOf(
        // Screens (baseline)
        UsageEventMetadata(UsageEventType.SCREEN_TODAY_OPENED, TelemetryFeatureGroup.TODAY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_PLANS_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_PLAN_DETAIL_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_WORKOUT_EDITOR_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_ACTIVE_WORKOUT_OPENED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_CATALOG_OPENED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_MEALS_OPENED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_MEAL_OVERVIEW_OPENED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SCREEN, V3_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_MEAL_PLAN_DETAIL_OPENED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_MEAL_OPTION_EDITOR_OPENED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_HISTORY_OPENED, TelemetryFeatureGroup.HISTORY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_SESSION_DETAIL_OPENED, TelemetryFeatureGroup.HISTORY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_EXERCISE_HISTORY_OPENED, TelemetryFeatureGroup.HISTORY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_BODY_MEASUREMENTS_OPENED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_ACADEMY_OPENED, TelemetryFeatureGroup.ACADEMY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_ACADEMY_STUDY_OPENED, TelemetryFeatureGroup.ACADEMY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_ACADEMY_SETTINGS_OPENED, TelemetryFeatureGroup.ACADEMY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_GAMIFICATION_OPENED, TelemetryFeatureGroup.GAMIFICATION, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_HEALTH_OPENED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_SETTINGS_OPENED, TelemetryFeatureGroup.SETTINGS, TelemetryEventKind.SCREEN),

        // Domain actions (baseline)
        UsageEventMetadata(UsageEventType.WORKOUT_FINISHED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.TRAINING_PLAN_SAVED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.TRAINING_PLAN_DELETED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.WORKOUT_TEMPLATE_SAVED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.WORKOUT_TEMPLATE_DELETED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.PLAN_IMPORTED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SUBFEATURE),
        UsageEventMetadata(UsageEventType.EQUIPMENT_SAVED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.EQUIPMENT_DELETED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.EXERCISE_SAVED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.EXERCISE_DELETED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_PLAN_SAVED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_PLAN_DELETED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_OPTION_SAVED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_OPTION_DELETED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_CHECK_IN_SAVED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.MEAL_CHECK_IN_DELETED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.FOOD_SAVED, TelemetryFeatureGroup.FOOD_CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.FOOD_DELETED, TelemetryFeatureGroup.FOOD_CATALOG, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.FOOD_PRICE_SAVED, TelemetryFeatureGroup.BUDGET, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.FOOD_PRICE_DELETED, TelemetryFeatureGroup.BUDGET, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.BODY_WEIGHT_SAVED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.BODY_WEIGHT_DELETED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.WAIST_MEASUREMENT_SAVED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.WAIST_MEASUREMENT_DELETED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.ACADEMY_REVIEW_SUBMITTED, TelemetryFeatureGroup.ACADEMY, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.HEALTH_SYNC_COMPLETED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.SYSTEM),
        UsageEventMetadata(UsageEventType.BACKUP_EXPORTED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.BACKUP_RESTORED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.ACTION),
        UsageEventMetadata(UsageEventType.R2_BACKUP_COMPLETED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.SYSTEM),

        // Catalog v2 — foreground session & sub-tabs
        UsageEventMetadata(UsageEventType.APP_FOREGROUND_OPENED, TelemetryFeatureGroup.CORE_APP, TelemetryEventKind.SESSION, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.SCREEN_MEAL_SHOPPING_OPENED, TelemetryFeatureGroup.SHOPPING, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_MEAL_BUDGET_OPENED, TelemetryFeatureGroup.BUDGET, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_FOOD_CATALOG_OPENED, TelemetryFeatureGroup.FOOD_CATALOG, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_BODY_WEIGHT_TAB_OPENED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_WAIST_TAB_OPENED, TelemetryFeatureGroup.BODY_MEASUREMENTS, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_EQUIPMENT_TAB_OPENED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SCREEN_EXERCISES_TAB_OPENED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.SCREEN, V2_TRACKED_SINCE),

        // Catalog v2 — active workout
        UsageEventMetadata(UsageEventType.WORKOUT_DISCARDED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_PROGRESSION_KEPT_PREVIOUS, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_EXERCISE_ADDED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_EXERCISE_REPLACED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_EXERCISE_REMOVED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_EXTRA_SET_ADDED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_REST_TIMER_ADJUSTED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.WORKOUT_RIR_USED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.WORKOUT_WARMUP_TOGGLED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.WORKOUT_DISCOMFORT_TOGGLED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.WORKOUT_READINESS_SET, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),

        // Catalog v2 — plans, meals, shopping, budget
        UsageEventMetadata(UsageEventType.TRAINING_PLAN_ACTIVATED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.TRAINING_PLAN_EXPORTED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.TRAINING_PLAN_AI_PROMPT_COPIED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.WORKOUT_SCHEDULE_UPDATED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.MEAL_PLAN_ACTIVATED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.MEAL_PLAN_IMPORTED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.MEAL_PLAN_AI_PROMPT_COPIED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SHOPPING_ITEM_CHECKED, TelemetryFeatureGroup.SHOPPING, TelemetryEventKind.ACTION, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),
        UsageEventMetadata(UsageEventType.SHOPPING_MANUAL_ITEM_ADDED, TelemetryFeatureGroup.SHOPPING, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SHOPPING_TRIP_RESET, TelemetryFeatureGroup.SHOPPING, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SHOPPING_PERIOD_CHANGED, TelemetryFeatureGroup.SHOPPING, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.MEAL_BUDGET_DAYS_CHANGED, TelemetryFeatureGroup.BUDGET, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE, isHighFrequencyDeduplicated = true),

        // Catalog v2 — health, history, reminders, backup/cloud, settings
        UsageEventMetadata(UsageEventType.HYDRATION_QUICK_ADDED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.HYDRATION_CUSTOM_ADDED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.HYDRATION_DAILY_SET, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SAMSUNG_HEALTH_IMPORTED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.HEALTH_WINDOW_CHANGED, TelemetryFeatureGroup.HEALTH_HYDRATION, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.SESSION_DELETED, TelemetryFeatureGroup.HISTORY, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.REMINDER_SAVED, TelemetryFeatureGroup.REMINDERS, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.R2_CONFIGURED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.SUBFEATURE, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.R2_MANUAL_BACKUP_TRIGGERED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.R2_RESTORE_COMPLETED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.THEME_CHANGED, TelemetryFeatureGroup.SETTINGS, TelemetryEventKind.ACTION, V2_TRACKED_SINCE),
        UsageEventMetadata(UsageEventType.GAMIFICATION_TOGGLED, TelemetryFeatureGroup.GAMIFICATION, TelemetryEventKind.ACTION, V2_TRACKED_SINCE)
    )

    private val metadataByEvent: Map<UsageEventType, UsageEventMetadata> =
        allMetadata.associateBy(UsageEventMetadata::eventType)

    fun metadataFor(eventType: UsageEventType): UsageEventMetadata =
        requireNotNull(metadataByEvent[eventType]) {
            "Missing UsageTelemetryCatalog metadata for $eventType"
        }

    fun eventsInGroup(group: TelemetryFeatureGroup): List<UsageEventMetadata> =
        allMetadata.filter { it.featureGroup == group }
}
