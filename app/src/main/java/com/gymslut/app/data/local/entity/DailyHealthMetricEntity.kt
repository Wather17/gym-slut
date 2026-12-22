package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Métricas diárias agregadas de saúde importadas do Android Health Connect (somente leitura).
 * Cada registro representa um dia civil local (`dateEpochDay`).
 */
@Entity(tableName = "daily_health_metrics")
data class DailyHealthMetricEntity(
    @PrimaryKey val dateEpochDay: Long,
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
