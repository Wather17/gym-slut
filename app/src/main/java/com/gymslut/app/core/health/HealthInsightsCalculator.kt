package com.gymslut.app.core.health

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.feature.bodyweight.BodyWeightTrendCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class HydrationReference(
    val targetMl: Int,
    val isWeightBased: Boolean,
    val referenceWeightKg: Double?
) {
    val lowThresholdMl: Double
        get() = targetMl * LOW_HYDRATION_RATIO

    companion object {
        const val DEFAULT_TARGET_ML = 2_000
        const val MIN_TARGET_ML = 1_500
        const val MAX_TARGET_ML = 5_000
        const val ML_PER_KG = 35.0
        const val ROUNDING_STEP_ML = 50
        const val LOW_HYDRATION_RATIO = 0.75
    }
}

data class HealthWindowSummary(
    val days: Int,
    val metrics: List<DailyHealthMetricEntity>,
    // Sono
    val sleepDaysCount: Int,
    val averageSleepMinutes: Double?,
    val shortNightsCount: Int,
    val adequateNightsCount: Int,
    val stageDaysCount: Int,
    val averageDeepMinutes: Double?,
    val averageRemMinutes: Double?,
    val averageLightMinutes: Double?,
    val averageAwakeMinutes: Double?,
    val averageBedtimeMinuteOfDay: Int?,
    val averageWakeTimeMinuteOfDay: Int?,
    // Passos (NEAT)
    val stepsDaysCount: Int,
    val averageSteps: Double?,
    val todaySteps: Int?,
    val recentWeekStepsAverage: Double?,
    val previousWeekStepsAverage: Double?,
    val recentWeekStepsDaysCount: Int,
    val previousWeekStepsDaysCount: Int,
    val stepsWeeklyDeltaPercent: Double?,
    // Hidratação
    val hydrationDaysCount: Int,
    val averageHydrationMl: Double?,
    val todayHydrationMl: Int?,
    val hydrationTargetMetDaysCount: Int,
    // Extras Samsung Health
    val sleepScoreDaysCount: Int = 0,
    val averageSleepScore: Double? = null,
    val averageSleepEfficiencyPercent: Double? = null,
    val activityDaysCount: Int = 0,
    val averageActiveCaloriesKcal: Double? = null,
    val averageRestCaloriesKcal: Double? = null,
    val averageTotalCaloriesKcal: Double? = null,
    val averageActiveTimeMinutes: Double? = null,
    val averageExerciseTimeMinutes: Double? = null,
    val recentWeekTotalCaloriesAverage: Double? = null,
    val previousWeekTotalCaloriesAverage: Double? = null,
    val recentWeekEnergyDaysCount: Int = 0,
    val previousWeekEnergyDaysCount: Int = 0,
    val energyWeeklyDeltaPercent: Double? = null,
    val recentWeekActiveCaloriesAverage: Double? = null,
    val previousWeekActiveCaloriesAverage: Double? = null,
    val activeCaloriesWeeklyDeltaPercent: Double? = null,
    val heartRateDaysCount: Int = 0,
    val averageMinHeartRateBpm: Double? = null,
    val averageMeanHeartRateBpm: Double? = null
)

sealed interface CorrelationResult<out T> {
    data class Available<T>(val data: T) : CorrelationResult<T>
    data class InsufficientData(
        val primaryCount: Int,
        val secondaryCount: Int,
        val requiredPerBucket: Int,
        val message: String
    ) : CorrelationResult<Nothing>
}

data class SleepDietCorrelation(
    val adequateSleepDays: Int,
    val adequateSleepAdherencePercent: Double,
    val shortSleepDays: Int,
    val shortSleepAdherencePercent: Double
)

data class SleepWorkoutCorrelation(
    val adequateSleepDays: Int,
    val adequateSleepWorkoutDays: Int,
    val adequateSleepWorkoutRatePercent: Double,
    val shortSleepDays: Int,
    val shortSleepWorkoutDays: Int,
    val shortSleepWorkoutRatePercent: Double
)

data class SleepWeightCorrelation(
    val adequateSleepPairs: Int,
    val adequateSleepAverageDeltaKg: Double,
    val shortSleepPairs: Int,
    val shortSleepAverageDeltaKg: Double
)

data class StepsWeightCorrelation(
    val recentWeekAverageSteps: Double,
    val previousWeekAverageSteps: Double,
    val recentWeekDaysCount: Int,
    val previousWeekDaysCount: Int,
    val stepsDeltaPercent: Double,
    val weightWeeklyDeltaKg: Double?,
    val weightWeeklyDeltaPercent: Double?
)

data class HydrationRoutineCorrelation(
    val wellHydratedDays: Int,
    val lowHydrationDays: Int,
    val wellHydratedWorkoutDays: Int,
    val wellHydratedWorkoutRatePercent: Double,
    val lowHydrationWorkoutDays: Int,
    val lowHydrationWorkoutRatePercent: Double,
    val wellHydratedDietAdherencePercent: Double?,
    val lowHydrationDietAdherencePercent: Double?,
    val referenceMl: Int
)

data class EnergyWeightCorrelation(
    val recentWeekAverageTotalKcal: Double,
    val previousWeekAverageTotalKcal: Double,
    val recentWeekDaysCount: Int,
    val previousWeekDaysCount: Int,
    val energyDeltaPercent: Double,
    val weightWeeklyDeltaKg: Double?,
    val weightWeeklyDeltaPercent: Double?
)

data class HealthRoutineCorrelations(
    val sleepVsDiet: CorrelationResult<SleepDietCorrelation>,
    val sleepVsWorkouts: CorrelationResult<SleepWorkoutCorrelation>,
    val sleepVsWeightFluctuation: CorrelationResult<SleepWeightCorrelation>,
    val stepsVsWeight: CorrelationResult<StepsWeightCorrelation>,
    val hydrationVsRoutine: CorrelationResult<HydrationRoutineCorrelation>,
    val energyVsWeight: CorrelationResult<EnergyWeightCorrelation>
)

data class HydrationFreshness(
    val lastRecordEpochDay: Long?,
    val daysSinceLastRecord: Long?,
    val isStale: Boolean
) {
    companion object {
        const val STALE_THRESHOLD_DAYS: Long = 3L
    }
}

data class HealthInsightsSnapshot(
    val today: LocalDate,
    val latestMetric: DailyHealthMetricEntity?,
    val hydrationReference: HydrationReference,
    val hydrationFreshness: HydrationFreshness,
    val last7Days: HealthWindowSummary,
    val last14Days: HealthWindowSummary,
    val last28Days: HealthWindowSummary,
    val correlations: HealthRoutineCorrelations
)

/**
 * Calculadora pura de tendências de Sono, Passos (NEAT) e Hidratação e seus cruzamentos
 * educativos com Dieta, Treinos e Peso corporal.
 *
 * Totalmente determinística, sem I/O e sem acesso direto ao relógio do sistema.
 */
object HealthInsightsCalculator {

    const val SHORT_SLEEP_MAX_EXCLUSIVE_MINUTES = 360 // < 6h
    const val ADEQUATE_SLEEP_MIN_MINUTES = 420 // >= 7h
    const val MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON = 4
    const val MIN_SAMPLES_PER_CORRELATION_BUCKET = 3
    const val NEAT_RELEVANT_DELTA_PERCENT = 20.0
    const val ACTIVE_ENERGY_RELEVANT_DELTA_PERCENT = 15.0
    const val MIN_RECENT_DAYS_FOR_DIET_NOTES = 4

    private const val MINUTES_PER_DAY = 1440
    private val PT_BR = Locale.forLanguageTag("pt-BR")

    fun calculate(
        metrics: List<DailyHealthMetricEntity>,
        mealCheckIns: List<MealCheckInEntity>,
        workoutSessions: List<WorkoutSessionEntity>,
        bodyWeights: List<BodyWeightEntity>,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = PT_BR
    ): HealthInsightsSnapshot {
        val todayEpochDay = today.toEpochDay()
        val eligibleMetrics = metrics
            .filter { it.dateEpochDay <= todayEpochDay }
            .sortedBy { it.dateEpochDay }

        val hydrationRef = calculateHydrationReference(bodyWeights, today, zoneId)
        val hydrationFreshness = calculateHydrationFreshness(eligibleMetrics, today)
        val window7 = summarizeWindow(eligibleMetrics, today, 7, hydrationRef, zoneId)
        val window14 = summarizeWindow(eligibleMetrics, today, 14, hydrationRef, zoneId)
        val window28 = summarizeWindow(eligibleMetrics, today, 28, hydrationRef, zoneId)

        val correlations = calculateCorrelations(
            metrics28 = window28.metrics,
            window14 = window14,
            mealCheckIns = mealCheckIns,
            workoutSessions = workoutSessions,
            bodyWeights = bodyWeights,
            hydrationRef = hydrationRef,
            today = today,
            zoneId = zoneId,
            locale = locale
        )

        return HealthInsightsSnapshot(
            today = today,
            latestMetric = eligibleMetrics.lastOrNull(),
            hydrationReference = hydrationRef,
            hydrationFreshness = hydrationFreshness,
            last7Days = window7,
            last14Days = window14,
            last28Days = window28,
            correlations = correlations
        )
    }

    fun calculateHydrationFreshness(
        metrics: List<DailyHealthMetricEntity>,
        today: LocalDate
    ): HydrationFreshness {
        val todayEpochDay = today.toEpochDay()
        val lastDay = metrics
            .filter { it.dateEpochDay <= todayEpochDay && it.hydrationMl != null }
            .maxOfOrNull { it.dateEpochDay }
            ?: return HydrationFreshness(
                lastRecordEpochDay = null,
                daysSinceLastRecord = null,
                isStale = false
            )
        val daysSince = (todayEpochDay - lastDay).coerceAtLeast(0L)
        return HydrationFreshness(
            lastRecordEpochDay = lastDay,
            daysSinceLastRecord = daysSince,
            isStale = daysSince >= HydrationFreshness.STALE_THRESHOLD_DAYS
        )
    }

    fun calculateHydrationReference(
        bodyWeights: List<BodyWeightEntity>,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): HydrationReference {
        val latestWeight = bodyWeights
            .filter {
                it.weightKg.isFinite() && it.weightKg > 0.0 &&
                    Instant.ofEpochMilli(it.measuredAtEpochMs).atZone(zoneId).toLocalDate() <= today
            }
            .maxWithOrNull(compareBy<BodyWeightEntity> { it.measuredAtEpochMs }.thenBy { it.id })
            ?.weightKg

        if (latestWeight == null) {
            return HydrationReference(
                targetMl = HydrationReference.DEFAULT_TARGET_ML,
                isWeightBased = false,
                referenceWeightKg = null
            )
        }

        val rawMl = latestWeight * HydrationReference.ML_PER_KG
        val targetMl = when {
            !rawMl.isFinite() || rawMl >= HydrationReference.MAX_TARGET_ML -> HydrationReference.MAX_TARGET_ML
            rawMl <= HydrationReference.MIN_TARGET_ML -> HydrationReference.MIN_TARGET_ML
            else -> ((rawMl / HydrationReference.ROUNDING_STEP_ML).roundToInt() * HydrationReference.ROUNDING_STEP_ML)
                .coerceIn(HydrationReference.MIN_TARGET_ML, HydrationReference.MAX_TARGET_ML)
        }
        return HydrationReference(
            targetMl = targetMl,
            isWeightBased = true,
            referenceWeightKg = latestWeight
        )
    }

    /**
     * Gera notas educativas (PT-BR ou EN) determinísticas para o `DietAdherenceAndReviewCalculator`.
     * Nunca altera metas, porções ou cronograma alimentar.
     */
    fun buildDietContextNotes(
        metrics: List<DailyHealthMetricEntity>,
        bodyWeights: List<BodyWeightEntity>,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = PT_BR
    ): List<String> {
        if (metrics.isEmpty()) return emptyList()
        val eligible = metrics.filter { it.dateEpochDay <= today.toEpochDay() }
        if (eligible.isEmpty()) return emptyList()
        val en = locale.language.equals("en", ignoreCase = true)
        val numLocale = if (en) Locale.US else PT_BR

        val hydrationRef = calculateHydrationReference(bodyWeights, today, zoneId)
        val window14 = summarizeWindow(eligible, today, 14, hydrationRef, zoneId)
        val window7 = summarizeWindow(eligible, today, 7, hydrationRef, zoneId)

        return buildList {
            val neatDelta = window14.stepsWeeklyDeltaPercent
            if (neatDelta != null) {
                if (neatDelta <= -NEAT_RELEVANT_DELTA_PERCENT) {
                    val pct = String.format(numLocale, "%.0f", kotlin.math.abs(neatDelta))
                    add(
                        if (en) {
                            "Steps (NEAT) dropped $pct% over the last 7 days — evaluate daily non-exercise activity before adjusting calories."
                        } else {
                            "Queda de $pct% nos passos (NEAT) nos últimos 7 dias — avalie o gasto diário fora do treino antes de ajustar calorias."
                        }
                    )
                } else if (neatDelta >= NEAT_RELEVANT_DELTA_PERCENT) {
                    val pct = String.format(numLocale, "%.0f", neatDelta)
                    add(
                        if (en) {
                            "Steps (NEAT) rose $pct% over the last 7 days — higher daily expenditure may accelerate weight changes."
                        } else {
                            "Alta de $pct% nos passos (NEAT) nos últimos 7 dias — seu gasto diário aumentou, o que pode acelerar a variação de peso."
                        }
                    )
                }
            }

            val avgSleep = window7.averageSleepMinutes
            if (
                window7.sleepDaysCount >= MIN_RECENT_DAYS_FOR_DIET_NOTES &&
                avgSleep != null &&
                avgSleep < SHORT_SLEEP_MAX_EXCLUSIVE_MINUTES
            ) {
                val dur = formatDuration(avgSleep.roundToInt())
                add(
                    if (en) {
                        "Average sleep below 6h over the last 7 days ($dur) — short nights may increase water retention and make adherence harder."
                    } else {
                        "Média de sono abaixo de 6h nos últimos 7 dias ($dur) — noites curtas podem aumentar retenção hídrica e dificultar a aderência."
                    }
                )
            }

            val avgHydration = window7.averageHydrationMl
            if (
                window7.hydrationDaysCount >= MIN_RECENT_DAYS_FOR_DIET_NOTES &&
                avgHydration != null &&
                avgHydration < hydrationRef.lowThresholdMl
            ) {
                val avgL = formatLiters(avgHydration, numLocale)
                val refL = formatLiters(hydrationRef.targetMl.toDouble(), numLocale)
                add(
                    if (en) {
                        "Low average hydration over the last 7 days ($avgL vs ref. $refL) — low water intake can affect recovery, performance, satiety, and weight fluctuations."
                    } else {
                        "Hidratação média baixa nos últimos 7 dias ($avgL vs ref. $refL) — beber pouca água pode afetar recuperação, desempenho, saciedade e flutuações de peso."
                    }
                )
            }

            val freshness = calculateHydrationFreshness(eligible, today)
            if (freshness.isStale && freshness.daysSinceLastRecord != null) {
                val days = freshness.daysSinceLastRecord
                add(
                    if (en) {
                        "Hydration data is outdated (last entry $days days ago) — log water or import history before interpreting this metric."
                    } else {
                        "Dados de hidratação defasados (último registro há $days dias) — registre água ou importe o histórico antes de interpretar esta métrica."
                    }
                )
            }

            // Nota educativa opcional de gasto ativo estimado quando não há nota de NEAT conflitante.
            val activeDelta = window14.activeCaloriesWeeklyDeltaPercent
            if (neatDelta == null && activeDelta != null && kotlin.math.abs(activeDelta) >= ACTIVE_ENERGY_RELEVANT_DELTA_PERCENT) {
                val pct = String.format(numLocale, "%.0f", kotlin.math.abs(activeDelta))
                add(
                    if (en) {
                        val direction = if (activeDelta > 0) "Increase" else "Drop"
                        "$direction of $pct% in estimated active expenditure over the last 7 days — educational context for evaluating weight swings."
                    } else {
                        val direction = if (activeDelta > 0) "Alta" else "Queda"
                        "$direction de $pct% no gasto ativo estimado nos últimos 7 dias — contexto educativo para avaliar oscilações de peso."
                    }
                )
            }
        }
    }

    /**
     * Calcula a média circular de minutos do dia (`0..1439`) para evitar erros na travessia
     * da meia-noite (ex.: 23:30 e 00:30 → 00:00).
     */
    fun circularMeanMinuteOfDay(minutesOfDay: List<Int>): Int? {
        if (minutesOfDay.isEmpty()) return null
        var sumSin = 0.0
        var sumCos = 0.0
        for (minute in minutesOfDay) {
            val normalized = ((minute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
            val angle = 2.0 * PI * normalized / MINUTES_PER_DAY
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        val meanSin = sumSin / minutesOfDay.size
        val meanCos = sumCos / minutesOfDay.size
        if (kotlin.math.hypot(meanSin, meanCos) < 1e-6) return null
        var meanAngle = atan2(meanSin, meanCos)
        if (meanAngle < 0.0) meanAngle += 2.0 * PI
        val meanMinute = (meanAngle * MINUTES_PER_DAY / (2.0 * PI)).roundToInt()
        return meanMinute % MINUTES_PER_DAY
    }

    private fun summarizeWindow(
        eligibleMetrics: List<DailyHealthMetricEntity>,
        today: LocalDate,
        days: Int,
        hydrationRef: HydrationReference,
        zoneId: ZoneId
    ): HealthWindowSummary {
        val todayDay = today.toEpochDay()
        val startDay = today.minusDays((days - 1).toLong()).toEpochDay()
        val inWindow = eligibleMetrics.filter { it.dateEpochDay in startDay..todayDay }
        val todayMetric = eligibleMetrics.lastOrNull { it.dateEpochDay == todayDay }

        val sleepValues = inWindow.mapNotNull { it.sleepDurationMinutes }
        val deepValues = inWindow.mapNotNull { it.sleepDeepMinutes }
        val remValues = inWindow.mapNotNull { it.sleepRemMinutes }
        val lightValues = inWindow.mapNotNull { it.sleepLightMinutes }
        val awakeValues = inWindow.mapNotNull { it.sleepAwakeMinutes }
        val stageDaysCount = inWindow.count {
            it.sleepDeepMinutes != null ||
                it.sleepRemMinutes != null ||
                it.sleepLightMinutes != null ||
                it.sleepAwakeMinutes != null
        }

        val bedtimes = inWindow.mapNotNull { entry ->
            entry.sleepStartEpochMs?.let { epochMs ->
                val time = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()
                time.hour * 60 + time.minute
            }
        }
        val wakeTimes = inWindow.mapNotNull { entry ->
            entry.sleepEndEpochMs?.let { epochMs ->
                val time = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime()
                time.hour * 60 + time.minute
            }
        }

        val stepsValues = inWindow.mapNotNull { it.stepsCount }
        val recentStart = today.minusDays(6).toEpochDay()
        val prevStart = today.minusDays(13).toEpochDay()
        val prevEnd = today.minusDays(7).toEpochDay()
        val recentSteps = eligibleMetrics
            .filter { it.dateEpochDay in recentStart..todayDay }
            .mapNotNull { it.stepsCount }
        val prevSteps = eligibleMetrics
            .filter { it.dateEpochDay in prevStart..prevEnd }
            .mapNotNull { it.stepsCount }
        val recentAvg = recentSteps.averageOrNull()
        val prevAvg = prevSteps.averageOrNull()
        val deltaPercent = if (
            recentSteps.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            prevSteps.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            recentAvg != null &&
            prevAvg != null &&
            prevAvg > 0.0
        ) {
            (recentAvg - prevAvg) / prevAvg * 100.0
        } else {
            null
        }

        val hydrationValues = inWindow.mapNotNull { it.hydrationMl }
        val sleepScores = inWindow.mapNotNull { it.sleepScore }
        val sleepEfficiencies = inWindow.mapNotNull { it.sleepEfficiencyPercent }
        val activeKcalValues = inWindow.mapNotNull { it.activeCaloriesKcal }
        val restKcalValues = inWindow.mapNotNull { it.restCaloriesKcal }
        val totalKcalValues = inWindow.mapNotNull { totalEstimatedKcal(it) }
        val activeTimeValues = inWindow.mapNotNull { it.activeTimeMinutes }
        val exerciseTimeValues = inWindow.mapNotNull { it.exerciseTimeMinutes }

        val recentTotalEnergy = eligibleMetrics
            .filter { it.dateEpochDay in recentStart..todayDay }
            .mapNotNull { totalEstimatedKcal(it) }
        val prevTotalEnergy = eligibleMetrics
            .filter { it.dateEpochDay in prevStart..prevEnd }
            .mapNotNull { totalEstimatedKcal(it) }
        val recentTotalEnergyAvg = recentTotalEnergy.averageDoubleOrNull()
        val prevTotalEnergyAvg = prevTotalEnergy.averageDoubleOrNull()
        val energyDeltaPercent = if (
            recentTotalEnergy.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            prevTotalEnergy.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            recentTotalEnergyAvg != null &&
            prevTotalEnergyAvg != null &&
            prevTotalEnergyAvg > 0.0
        ) {
            (recentTotalEnergyAvg - prevTotalEnergyAvg) / prevTotalEnergyAvg * 100.0
        } else {
            null
        }

        val recentActiveEnergy = eligibleMetrics
            .filter { it.dateEpochDay in recentStart..todayDay }
            .mapNotNull { it.activeCaloriesKcal }
        val prevActiveEnergy = eligibleMetrics
            .filter { it.dateEpochDay in prevStart..prevEnd }
            .mapNotNull { it.activeCaloriesKcal }
        val recentActiveAvg = recentActiveEnergy.averageDoubleOrNull()
        val prevActiveAvg = prevActiveEnergy.averageDoubleOrNull()
        val activeDeltaPercent = if (
            recentActiveEnergy.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            prevActiveEnergy.size >= MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON &&
            recentActiveAvg != null &&
            prevActiveAvg != null &&
            prevActiveAvg > 0.0
        ) {
            (recentActiveAvg - prevActiveAvg) / prevActiveAvg * 100.0
        } else {
            null
        }

        val minHrValues = inWindow.mapNotNull { it.minHeartRateBpm }
        val avgHrValues = inWindow.mapNotNull { it.avgHeartRateBpm }

        return HealthWindowSummary(
            days = days,
            metrics = inWindow,
            sleepDaysCount = sleepValues.size,
            averageSleepMinutes = sleepValues.averageOrNull(),
            shortNightsCount = sleepValues.count { it < SHORT_SLEEP_MAX_EXCLUSIVE_MINUTES },
            adequateNightsCount = sleepValues.count { it >= ADEQUATE_SLEEP_MIN_MINUTES },
            stageDaysCount = stageDaysCount,
            averageDeepMinutes = deepValues.averageOrNull(),
            averageRemMinutes = remValues.averageOrNull(),
            averageLightMinutes = lightValues.averageOrNull(),
            averageAwakeMinutes = awakeValues.averageOrNull(),
            averageBedtimeMinuteOfDay = circularMeanMinuteOfDay(bedtimes),
            averageWakeTimeMinuteOfDay = circularMeanMinuteOfDay(wakeTimes),
            stepsDaysCount = stepsValues.size,
            averageSteps = stepsValues.averageOrNull(),
            todaySteps = todayMetric?.stepsCount,
            recentWeekStepsAverage = recentAvg,
            previousWeekStepsAverage = prevAvg,
            recentWeekStepsDaysCount = recentSteps.size,
            previousWeekStepsDaysCount = prevSteps.size,
            stepsWeeklyDeltaPercent = deltaPercent,
            hydrationDaysCount = hydrationValues.size,
            averageHydrationMl = hydrationValues.averageOrNull(),
            todayHydrationMl = todayMetric?.hydrationMl,
            hydrationTargetMetDaysCount = hydrationValues.count { it >= hydrationRef.targetMl },
            sleepScoreDaysCount = sleepScores.size,
            averageSleepScore = sleepScores.averageOrNull(),
            averageSleepEfficiencyPercent = sleepEfficiencies.averageDoubleOrNull(),
            activityDaysCount = maxOf(activeKcalValues.size, totalKcalValues.size, activeTimeValues.size),
            averageActiveCaloriesKcal = activeKcalValues.averageDoubleOrNull(),
            averageRestCaloriesKcal = restKcalValues.averageDoubleOrNull(),
            averageTotalCaloriesKcal = totalKcalValues.averageDoubleOrNull(),
            averageActiveTimeMinutes = activeTimeValues.averageOrNull(),
            averageExerciseTimeMinutes = exerciseTimeValues.averageOrNull(),
            recentWeekTotalCaloriesAverage = recentTotalEnergyAvg,
            previousWeekTotalCaloriesAverage = prevTotalEnergyAvg,
            recentWeekEnergyDaysCount = recentTotalEnergy.size,
            previousWeekEnergyDaysCount = prevTotalEnergy.size,
            energyWeeklyDeltaPercent = energyDeltaPercent,
            recentWeekActiveCaloriesAverage = recentActiveAvg,
            previousWeekActiveCaloriesAverage = prevActiveAvg,
            activeCaloriesWeeklyDeltaPercent = activeDeltaPercent,
            heartRateDaysCount = maxOf(minHrValues.size, avgHrValues.size),
            averageMinHeartRateBpm = minHrValues.averageOrNull(),
            averageMeanHeartRateBpm = avgHrValues.averageOrNull()
        )
    }

    private fun calculateCorrelations(
        metrics28: List<DailyHealthMetricEntity>,
        window14: HealthWindowSummary,
        mealCheckIns: List<MealCheckInEntity>,
        workoutSessions: List<WorkoutSessionEntity>,
        bodyWeights: List<BodyWeightEntity>,
        hydrationRef: HydrationReference,
        today: LocalDate,
        zoneId: ZoneId,
        locale: Locale = PT_BR
    ): HealthRoutineCorrelations {
        val en = locale.language.equals("en", ignoreCase = true)
        val start28 = today.minusDays(27).toEpochDay()
        val endDay = today.toEpochDay()

        val checkInsByDay = mealCheckIns
            .filter { it.dateEpochDay in start28..endDay }
            .groupBy { it.dateEpochDay }

        val completedWorkoutDays = workoutSessions
            .filter { it.finishedAtEpochMs != null }
            .map { session ->
                Instant.ofEpochMilli(session.finishedAtEpochMs ?: session.startedAtEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                    .toEpochDay()
            }
            .toSet()

        val adequateSleepDays = metrics28.filter {
            (it.sleepDurationMinutes ?: -1) >= ADEQUATE_SLEEP_MIN_MINUTES
        }
        val shortSleepDays = metrics28.filter {
            val s = it.sleepDurationMinutes
            s != null && s < SHORT_SLEEP_MAX_EXCLUSIVE_MINUTES
        }

        // 1. Sono × Aderência da Dieta
        val adequateWithDiet = adequateSleepDays.filter { checkInsByDay[it.dateEpochDay]?.isNotEmpty() == true }
        val shortWithDiet = shortSleepDays.filter { checkInsByDay[it.dateEpochDay]?.isNotEmpty() == true }
        val sleepVsDiet: CorrelationResult<SleepDietCorrelation> =
            if (
                adequateWithDiet.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET &&
                shortWithDiet.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET
            ) {
                CorrelationResult.Available(
                    SleepDietCorrelation(
                        adequateSleepDays = adequateWithDiet.size,
                        adequateSleepAdherencePercent = adherencePercentForDays(adequateWithDiet, checkInsByDay) ?: 0.0,
                        shortSleepDays = shortWithDiet.size,
                        shortSleepAdherencePercent = adherencePercentForDays(shortWithDiet, checkInsByDay) ?: 0.0
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = adequateWithDiet.size,
                    secondaryCount = shortWithDiet.size,
                    requiredPerBucket = MIN_SAMPLES_PER_CORRELATION_BUCKET,
                    message = if (en) {
                        "Needs at least $MIN_SAMPLES_PER_CORRELATION_BUCKET days with sleep and nutrition check-in in each range (≥ 7h: ${adequateWithDiet.size}, < 6h: ${shortWithDiet.size})."
                    } else {
                        "Precisa de pelo menos $MIN_SAMPLES_PER_CORRELATION_BUCKET dias com sono e check-in de dieta em cada faixa (≥ 7h: ${adequateWithDiet.size}, < 6h: ${shortWithDiet.size})."
                    }
                )
            }

        // 2. Sono × Treinos
        val sleepVsWorkouts: CorrelationResult<SleepWorkoutCorrelation> =
            if (
                adequateSleepDays.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET &&
                shortSleepDays.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET
            ) {
                val adequateWorkouts = adequateSleepDays.count { it.dateEpochDay in completedWorkoutDays }
                val shortWorkouts = shortSleepDays.count { it.dateEpochDay in completedWorkoutDays }
                CorrelationResult.Available(
                    SleepWorkoutCorrelation(
                        adequateSleepDays = adequateSleepDays.size,
                        adequateSleepWorkoutDays = adequateWorkouts,
                        adequateSleepWorkoutRatePercent = adequateWorkouts * 100.0 / adequateSleepDays.size,
                        shortSleepDays = shortSleepDays.size,
                        shortSleepWorkoutDays = shortWorkouts,
                        shortSleepWorkoutRatePercent = shortWorkouts * 100.0 / shortSleepDays.size
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = adequateSleepDays.size,
                    secondaryCount = shortSleepDays.size,
                    requiredPerBucket = MIN_SAMPLES_PER_CORRELATION_BUCKET,
                    message = if (en) {
                        "Needs at least $MIN_SAMPLES_PER_CORRELATION_BUCKET nights in each range (≥ 7h: ${adequateSleepDays.size}, < 6h: ${shortSleepDays.size})."
                    } else {
                        "Precisa de pelo menos $MIN_SAMPLES_PER_CORRELATION_BUCKET noites em cada faixa (≥ 7h: ${adequateSleepDays.size}, < 6h: ${shortSleepDays.size})."
                    }
                )
            }

        // 3. Sono × Oscilação de Peso (variação diária vs pesagem anterior)
        val dailyWeights = bodyWeights
            .filter {
                it.weightKg.isFinite() && it.weightKg > 0.0 &&
                    Instant.ofEpochMilli(it.measuredAtEpochMs).atZone(zoneId).toLocalDate() <= today
            }
            .groupBy {
                Instant.ofEpochMilli(it.measuredAtEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
            }
            .mapValues { (_, list) ->
                // Primeira pesagem cronológica do dia (mesmo padrão de MeasurementTrendCalculator).
                list.minWith(compareBy<BodyWeightEntity> { it.measuredAtEpochMs }.thenBy { it.id }).weightKg
            }
            .toSortedMap()

        val sortedWeightDays = dailyWeights.keys.toList()
        val weightDeltasByDay = buildMap<Long, Double> {
            for (i in 1 until sortedWeightDays.size) {
                val day = sortedWeightDays[i]
                val prevDay = sortedWeightDays[i - 1]
                put(day, dailyWeights.getValue(day) - dailyWeights.getValue(prevDay))
            }
        }

        val adequateWeightDeltas = adequateSleepDays.mapNotNull { weightDeltasByDay[it.dateEpochDay] }
        val shortWeightDeltas = shortSleepDays.mapNotNull { weightDeltasByDay[it.dateEpochDay] }
        val sleepVsWeight: CorrelationResult<SleepWeightCorrelation> =
            if (
                adequateWeightDeltas.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET &&
                shortWeightDeltas.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET
            ) {
                CorrelationResult.Available(
                    SleepWeightCorrelation(
                        adequateSleepPairs = adequateWeightDeltas.size,
                        adequateSleepAverageDeltaKg = adequateWeightDeltas.average(),
                        shortSleepPairs = shortWeightDeltas.size,
                        shortSleepAverageDeltaKg = shortWeightDeltas.average()
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = adequateWeightDeltas.size,
                    secondaryCount = shortWeightDeltas.size,
                    requiredPerBucket = MIN_SAMPLES_PER_CORRELATION_BUCKET,
                    message = if (en) {
                        "Needs at least $MIN_SAMPLES_PER_CORRELATION_BUCKET sleep + weigh-in pairs in each range (≥ 7h: ${adequateWeightDeltas.size}, < 6h: ${shortWeightDeltas.size})."
                    } else {
                        "Precisa de pelo menos $MIN_SAMPLES_PER_CORRELATION_BUCKET pares sono + pesagem em cada faixa (≥ 7h: ${adequateWeightDeltas.size}, < 6h: ${shortWeightDeltas.size})."
                    }
                )
            }

        // 4. Passos (NEAT) × Peso (14 dias)
        val weightPoints = BodyWeightTrendCalculator.calculate(
            entries = bodyWeights,
            referenceDate = today,
            zoneId = zoneId
        ).dailyPoints
        val latestWeightAvg = weightPoints.lastOrNull { it.date <= today && it.movingAverageKg != null }?.movingAverageKg
        val prevWeightAvg = weightPoints.lastOrNull { it.date <= today.minusDays(7) && it.movingAverageKg != null }?.movingAverageKg
        val weightWeeklyDeltaKg = if (latestWeightAvg != null && prevWeightAvg != null) {
            latestWeightAvg - prevWeightAvg
        } else {
            null
        }
        val weightWeeklyDeltaPercent = if (latestWeightAvg != null && prevWeightAvg != null && prevWeightAvg > 0.0) {
            (latestWeightAvg - prevWeightAvg) / prevWeightAvg * 100.0
        } else {
            null
        }
        val stepsVsWeight: CorrelationResult<StepsWeightCorrelation> =
            if (
                window14.stepsWeeklyDeltaPercent != null &&
                window14.recentWeekStepsAverage != null &&
                window14.previousWeekStepsAverage != null
            ) {
                CorrelationResult.Available(
                    StepsWeightCorrelation(
                        recentWeekAverageSteps = window14.recentWeekStepsAverage,
                        previousWeekAverageSteps = window14.previousWeekStepsAverage,
                        recentWeekDaysCount = window14.recentWeekStepsDaysCount,
                        previousWeekDaysCount = window14.previousWeekStepsDaysCount,
                        stepsDeltaPercent = window14.stepsWeeklyDeltaPercent,
                        weightWeeklyDeltaKg = weightWeeklyDeltaKg,
                        weightWeeklyDeltaPercent = weightWeeklyDeltaPercent
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = window14.recentWeekStepsDaysCount,
                    secondaryCount = window14.previousWeekStepsDaysCount,
                    requiredPerBucket = MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON,
                    message = if (en) {
                        "Needs at least $MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON step days in each week (last 7d: ${window14.recentWeekStepsDaysCount}, prior 7d: ${window14.previousWeekStepsDaysCount})."
                    } else {
                        "Precisa de pelo menos $MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON dias de passos em cada semana (últimos 7d: ${window14.recentWeekStepsDaysCount}, 7d anteriores: ${window14.previousWeekStepsDaysCount})."
                    }
                )
            }

        // 5. Hidratação × Rotina (28 dias)
        val wellHydratedDays = metrics28.filter {
            (it.hydrationMl ?: -1) >= hydrationRef.targetMl
        }
        val lowHydrationDays = metrics28.filter {
            val ml = it.hydrationMl
            ml != null && ml < hydrationRef.lowThresholdMl
        }
        val hydrationVsRoutine: CorrelationResult<HydrationRoutineCorrelation> =
            if (
                wellHydratedDays.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET &&
                lowHydrationDays.size >= MIN_SAMPLES_PER_CORRELATION_BUCKET
            ) {
                val wellWorkouts = wellHydratedDays.count { it.dateEpochDay in completedWorkoutDays }
                val lowWorkouts = lowHydrationDays.count { it.dateEpochDay in completedWorkoutDays }
                CorrelationResult.Available(
                    HydrationRoutineCorrelation(
                        wellHydratedDays = wellHydratedDays.size,
                        lowHydrationDays = lowHydrationDays.size,
                        wellHydratedWorkoutDays = wellWorkouts,
                        wellHydratedWorkoutRatePercent = wellWorkouts * 100.0 / wellHydratedDays.size,
                        lowHydrationWorkoutDays = lowWorkouts,
                        lowHydrationWorkoutRatePercent = lowWorkouts * 100.0 / lowHydrationDays.size,
                        wellHydratedDietAdherencePercent = adherencePercentForDays(wellHydratedDays, checkInsByDay),
                        lowHydrationDietAdherencePercent = adherencePercentForDays(lowHydrationDays, checkInsByDay),
                        referenceMl = hydrationRef.targetMl
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = wellHydratedDays.size,
                    secondaryCount = lowHydrationDays.size,
                    requiredPerBucket = MIN_SAMPLES_PER_CORRELATION_BUCKET,
                    message = if (en) {
                        "Needs at least $MIN_SAMPLES_PER_CORRELATION_BUCKET well-hydrated days and $MIN_SAMPLES_PER_CORRELATION_BUCKET low-hydration days (target: ${wellHydratedDays.size}, low: ${lowHydrationDays.size})."
                    } else {
                        "Precisa de pelo menos $MIN_SAMPLES_PER_CORRELATION_BUCKET dias bem hidratados e $MIN_SAMPLES_PER_CORRELATION_BUCKET com baixa hidratação (meta: ${wellHydratedDays.size}, baixa: ${lowHydrationDays.size})."
                    }
                )
            }

        // 6. Gasto estimado × Tendência de peso (14 dias)
        val energyVsWeight: CorrelationResult<EnergyWeightCorrelation> =
            if (
                window14.energyWeeklyDeltaPercent != null &&
                window14.recentWeekTotalCaloriesAverage != null &&
                window14.previousWeekTotalCaloriesAverage != null
            ) {
                CorrelationResult.Available(
                    EnergyWeightCorrelation(
                        recentWeekAverageTotalKcal = window14.recentWeekTotalCaloriesAverage,
                        previousWeekAverageTotalKcal = window14.previousWeekTotalCaloriesAverage,
                        recentWeekDaysCount = window14.recentWeekEnergyDaysCount,
                        previousWeekDaysCount = window14.previousWeekEnergyDaysCount,
                        energyDeltaPercent = window14.energyWeeklyDeltaPercent,
                        weightWeeklyDeltaKg = weightWeeklyDeltaKg,
                        weightWeeklyDeltaPercent = weightWeeklyDeltaPercent
                    )
                )
            } else {
                CorrelationResult.InsufficientData(
                    primaryCount = window14.recentWeekEnergyDaysCount,
                    secondaryCount = window14.previousWeekEnergyDaysCount,
                    requiredPerBucket = MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON,
                    message = if (en) {
                        "Needs at least $MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON days with estimated total expenditure in each week (last 7d: ${window14.recentWeekEnergyDaysCount}, prior 7d: ${window14.previousWeekEnergyDaysCount})."
                    } else {
                        "Precisa de pelo menos $MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON dias com gasto total estimado em cada semana (últimos 7d: ${window14.recentWeekEnergyDaysCount}, 7d anteriores: ${window14.previousWeekEnergyDaysCount})."
                    }
                )
            }

        return HealthRoutineCorrelations(
            sleepVsDiet = sleepVsDiet,
            sleepVsWorkouts = sleepVsWorkouts,
            sleepVsWeightFluctuation = sleepVsWeight,
            stepsVsWeight = stepsVsWeight,
            hydrationVsRoutine = hydrationVsRoutine,
            energyVsWeight = energyVsWeight
        )
    }

    private fun adherencePercentForDays(
        days: List<DailyHealthMetricEntity>,
        checkInsByDay: Map<Long, List<MealCheckInEntity>>
    ): Double? {
        val records = days.flatMap { checkInsByDay[it.dateEpochDay].orEmpty() }
        if (records.isEmpty()) return null
        val adhered = records.count {
            it.status == MealCheckInStatus.FOLLOWED_PLAN ||
                it.status == MealCheckInStatus.SWAPPED_OPTION
        }
        return adhered * 100.0 / records.size
    }

    private fun totalEstimatedKcal(entry: DailyHealthMetricEntity): Double? {
        val active = entry.activeCaloriesKcal
        val rest = entry.restCaloriesKcal
        return if (active != null && rest != null) active + rest else null
    }

    private fun List<Int>.averageOrNull(): Double? =
        if (isEmpty()) null else average()

    private fun List<Double>.averageDoubleOrNull(): Double? =
        if (isEmpty()) null else average()

    private fun formatDuration(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}min" else "${minutes}min"
    }

    private fun formatLiters(ml: Double, locale: Locale = PT_BR): String =
        String.format(locale, "%.1f L", ml / 1000.0)
}
