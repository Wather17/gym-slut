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
    const val CATALOG_VERSION: Int = 1

    val allMetadata: List<UsageEventMetadata> = listOf(
        // Screens (baseline)
        UsageEventMetadata(UsageEventType.SCREEN_TODAY_OPENED, TelemetryFeatureGroup.TODAY, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_PLANS_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_PLAN_DETAIL_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_WORKOUT_EDITOR_OPENED, TelemetryFeatureGroup.PLANS, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_ACTIVE_WORKOUT_OPENED, TelemetryFeatureGroup.ACTIVE_WORKOUT, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_CATALOG_OPENED, TelemetryFeatureGroup.CATALOG, TelemetryEventKind.SCREEN),
        UsageEventMetadata(UsageEventType.SCREEN_MEALS_OPENED, TelemetryFeatureGroup.MEALS, TelemetryEventKind.SCREEN),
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
        UsageEventMetadata(UsageEventType.R2_BACKUP_COMPLETED, TelemetryFeatureGroup.BACKUP_CLOUD, TelemetryEventKind.SYSTEM)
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
