package com.gymslut.app.core.health

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class HealthInsightsCalculatorTest {

    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 6, 20)

    private fun epochMs(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date.year, date.month, date.dayOfMonth, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun circularMeanMinuteOfDay_handlesMidnightWraparoundSafely() {
        // 23:30 (1410) e 00:30 (30) → 00:00 (0)
        assertEquals(0, HealthInsightsCalculator.circularMeanMinuteOfDay(listOf(23 * 60 + 30, 30)))
        // 23:00 (1380) e 01:00 (60) → 00:00 (0)
        assertEquals(0, HealthInsightsCalculator.circularMeanMinuteOfDay(listOf(23 * 60, 60)))
        // Lista vazia → null
        assertNull(HealthInsightsCalculator.circularMeanMinuteOfDay(emptyList()))
        // Vetores exatamente opostos → null
        assertNull(HealthInsightsCalculator.circularMeanMinuteOfDay(listOf(0, 12 * 60)))
        // Horários normais: 06:30 e 07:30 → 07:00
        assertEquals(7 * 60, HealthInsightsCalculator.circularMeanMinuteOfDay(listOf(6 * 60 + 30, 7 * 60 + 30)))
    }

    @Test
    fun hydrationReference_uses35MlPerKgWithRoundingClampAndFallback() {
        // Sem peso → fallback 2.000 mL
        val fallback = HealthInsightsCalculator.calculateHydrationReference(emptyList(), today, zone)
        assertEquals(2_000, fallback.targetMl)
        assertEquals(false, fallback.isWeightBased)
        assertNull(fallback.referenceWeightKg)

        // 80 kg * 35 = 2.800 mL (ignora pesagem futura)
        val normal = HealthInsightsCalculator.calculateHydrationReference(
            bodyWeights = listOf(
                BodyWeightEntity(id = 1, weightKg = 80.0, measuredAtEpochMs = epochMs(today.minusDays(1), 8)),
                BodyWeightEntity(id = 2, weightKg = 120.0, measuredAtEpochMs = epochMs(today.plusDays(1), 8))
            ),
            today = today,
            zoneId = zone
        )
        assertEquals(2_800, normal.targetMl)
        assertTrue(normal.isWeightBased)
        assertEquals(80.0, normal.referenceWeightKg!!, 0.001)

        // Arredondamento para múltiplo de 50: 72.0 * 35 = 2520 → 2500
        val rounded = HealthInsightsCalculator.calculateHydrationReference(
            bodyWeights = listOf(
                BodyWeightEntity(id = 1, weightKg = 72.0, measuredAtEpochMs = epochMs(today, 7))
            ),
            today = today,
            zoneId = zone
        )
        assertEquals(2_500, rounded.targetMl)

        // Clamp mínimo (1.500 mL) e máximo (5.000 mL)
        val low = HealthInsightsCalculator.calculateHydrationReference(
            bodyWeights = listOf(BodyWeightEntity(id = 1, weightKg = 30.0, measuredAtEpochMs = epochMs(today, 7))),
            today = today,
            zoneId = zone
        )
        assertEquals(1_500, low.targetMl)

        val high = HealthInsightsCalculator.calculateHydrationReference(
            bodyWeights = listOf(BodyWeightEntity(id = 1, weightKg = 180.0, measuredAtEpochMs = epochMs(today, 7))),
            today = today,
            zoneId = zone
        )
        assertEquals(5_000, high.targetMl)
    }

    @Test
    fun allFiveCorrelations_returnInsufficientDataWhenBelowMinimumSamples() {
        val snapshot = HealthInsightsCalculator.calculate(
            metrics = listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = today.toEpochDay(),
                    sleepDurationMinutes = 450,
                    stepsCount = 7000,
                    hydrationMl = 2500,
                    syncedAtEpochMs = epochMs(today, 9)
                )
            ),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = zone
        )

        assertTrue(snapshot.correlations.sleepVsDiet is CorrelationResult.InsufficientData)
        assertTrue(snapshot.correlations.sleepVsWorkouts is CorrelationResult.InsufficientData)
        assertTrue(snapshot.correlations.sleepVsWeightFluctuation is CorrelationResult.InsufficientData)
        assertTrue(snapshot.correlations.stepsVsWeight is CorrelationResult.InsufficientData)
        assertTrue(snapshot.correlations.hydrationVsRoutine is CorrelationResult.InsufficientData)
    }

    @Test
    fun fullScenario_calculatesWindowsStagesCircularTimesAndAllFiveCorrelations() {
        val metrics = mutableListOf<DailyHealthMetricEntity>()
        val checkIns = mutableListOf<MealCheckInEntity>()
        val sessions = mutableListOf<WorkoutSessionEntity>()
        val weights = mutableListOf<BodyWeightEntity>()

        // 14 dias: 7 antigos (sono >= 7h, passos 10.000, água 3.000 mL, peso 80.0 -> 79.4)
        //          7 recentes (sono < 6h, passos 6.000 (-40%), água 1.500 mL, peso 79.6 -> 80.2)
        for (offset in 13 downTo 0) {
            val date = today.minusDays(offset.toLong())
            val isRecent = offset <= 6
            val bedtimeHour = if (offset % 2 == 0) 23 else 0
            val bedtimeMin = 30
            val bedtimeDate = if (bedtimeHour == 23) date.minusDays(1) else date

            metrics += DailyHealthMetricEntity(
                dateEpochDay = date.toEpochDay(),
                sleepDurationMinutes = if (isRecent) 320 else 450,
                sleepStartEpochMs = epochMs(bedtimeDate, bedtimeHour, bedtimeMin),
                sleepEndEpochMs = epochMs(date, 7, 0),
                sleepDeepMinutes = if (isRecent) 50 else 95,
                sleepRemMinutes = if (isRecent) 60 else 100,
                sleepLightMinutes = if (isRecent) 210 else 255,
                sleepAwakeMinutes = 20,
                stepsCount = if (isRecent) 6_000 else 10_000,
                hydrationMl = if (isRecent) 1_500 else 3_000,
                syncedAtEpochMs = epochMs(date, 22)
            )

            // Dieta: 100% aderência nos dias bons, 50% nos dias ruins
            checkIns += MealCheckInEntity(
                id = (offset * 2 + 1).toLong(),
                dateEpochDay = date.toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 1L,
                status = MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = 1L,
                updatedAtEpochMs = epochMs(date, 12)
            )
            checkIns += MealCheckInEntity(
                id = (offset * 2 + 2).toLong(),
                dateEpochDay = date.toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 2L,
                status = if (isRecent) MealCheckInStatus.OFF_PLAN else MealCheckInStatus.SWAPPED_OPTION,
                followedOptionId = if (isRecent) null else 2L,
                updatedAtEpochMs = epochMs(date, 19)
            )

            // Treinos: 6/7 dias bons vs 2/7 dias ruins
            val trained = if (isRecent) offset in listOf(0, 3) else offset != 10
            if (trained) {
                sessions += WorkoutSessionEntity(
                    id = (offset + 1).toLong(),
                    workoutNameSnapshot = "Treino",
                    startedAtEpochMs = epochMs(date, 18),
                    finishedAtEpochMs = epochMs(date, 19)
                )
            }

            // Peso: cai 0.1kg/dia nos dias bons, sobe 0.2kg/dia nos dias ruins
            val kg = if (isRecent) 79.6 + (6 - offset) * 0.2 else 80.5 - (13 - offset) * 0.1
            weights += BodyWeightEntity(
                id = (offset + 1).toLong(),
                weightKg = kg,
                measuredAtEpochMs = epochMs(date, 7, 30)
            )
        }

        // Registro futuro deve ser ignorado
        metrics += DailyHealthMetricEntity(
            dateEpochDay = today.plusDays(1).toEpochDay(),
            sleepDurationMinutes = 900,
            stepsCount = 50_000,
            hydrationMl = 10_000,
            syncedAtEpochMs = epochMs(today.plusDays(1), 8)
        )

        val snapshot = HealthInsightsCalculator.calculate(
            metrics = metrics,
            mealCheckIns = checkIns,
            workoutSessions = sessions,
            bodyWeights = weights,
            today = today,
            zoneId = zone
        )

        assertEquals(today.toEpochDay(), snapshot.latestMetric?.dateEpochDay)
        assertEquals(0, snapshot.last14Days.averageBedtimeMinuteOfDay) // média circular 23:30 + 00:30 = 00:00
        assertEquals(7 * 60, snapshot.last14Days.averageWakeTimeMinuteOfDay)
        assertEquals(7, snapshot.last14Days.shortNightsCount)
        assertEquals(7, snapshot.last14Days.adequateNightsCount)
        assertEquals(14, snapshot.last14Days.stageDaysCount)
        assertEquals(-40.0, snapshot.last14Days.stepsWeeklyDeltaPercent!!, 0.001)
        assertEquals(6_000, snapshot.last7Days.todaySteps)
        assertEquals(1_500, snapshot.last7Days.todayHydrationMl)
        assertEquals(7, snapshot.last14Days.hydrationTargetMetDaysCount)

        // 1. Sono × Dieta
        val sleepDiet = (snapshot.correlations.sleepVsDiet as CorrelationResult.Available).data
        assertEquals(7, sleepDiet.adequateSleepDays)
        assertEquals(100.0, sleepDiet.adequateSleepAdherencePercent, 0.001)
        assertEquals(7, sleepDiet.shortSleepDays)
        assertEquals(50.0, sleepDiet.shortSleepAdherencePercent, 0.001)

        // 2. Sono × Treinos
        val sleepWorkout = (snapshot.correlations.sleepVsWorkouts as CorrelationResult.Available).data
        assertEquals(6, sleepWorkout.adequateSleepWorkoutDays)
        assertEquals(2, sleepWorkout.shortSleepWorkoutDays)
        assertTrue(sleepWorkout.adequateSleepWorkoutRatePercent > sleepWorkout.shortSleepWorkoutRatePercent)

        // 3. Sono × Oscilação de Peso
        val sleepWeight = (snapshot.correlations.sleepVsWeightFluctuation as CorrelationResult.Available).data
        assertTrue(sleepWeight.shortSleepAverageDeltaKg > 0.0)
        assertTrue(sleepWeight.adequateSleepAverageDeltaKg < 0.0)

        // 4. Passos × Peso
        val stepsWeight = (snapshot.correlations.stepsVsWeight as CorrelationResult.Available).data
        assertEquals(6_000.0, stepsWeight.recentWeekAverageSteps, 0.001)
        assertEquals(10_000.0, stepsWeight.previousWeekAverageSteps, 0.001)
        assertEquals(-40.0, stepsWeight.stepsDeltaPercent, 0.001)
        assertNotNull(stepsWeight.weightWeeklyDeltaKg)

        // 5. Hidratação × Rotina
        val hydration = (snapshot.correlations.hydrationVsRoutine as CorrelationResult.Available).data
        assertEquals(7, hydration.wellHydratedDays)
        assertEquals(7, hydration.lowHydrationDays)
        assertEquals(100.0, hydration.wellHydratedDietAdherencePercent!!, 0.001)
        assertEquals(50.0, hydration.lowHydrationDietAdherencePercent!!, 0.001)
        assertEquals(6, hydration.wellHydratedWorkoutDays)
        assertEquals(2, hydration.lowHydrationWorkoutDays)
    }

    @Test
    fun hydrationFreshness_marksStaleAtThreeOrMoreDaysAndAddsDietContextNote() {
        val today = LocalDate.of(2026, 5, 20)
        val freshMetric = DailyHealthMetricEntity(
            dateEpochDay = today.minusDays(2).toEpochDay(),
            hydrationMl = 2_400,
            syncedAtEpochMs = 1_000L
        )
        val fresh = HealthInsightsCalculator.calculateHydrationFreshness(listOf(freshMetric), today)
        assertEquals(2L, fresh.daysSinceLastRecord)
        assertEquals(false, fresh.isStale)
        assertTrue(
            HealthInsightsCalculator.buildDietContextNotes(
                metrics = listOf(freshMetric),
                bodyWeights = emptyList(),
                today = today,
                zoneId = ZoneId.of("UTC")
            ).none { it.contains("defasados", ignoreCase = true) }
        )

        val staleMetric = DailyHealthMetricEntity(
            dateEpochDay = today.minusDays(3).toEpochDay(),
            hydrationMl = 2_400,
            syncedAtEpochMs = 1_000L
        )
        val stale = HealthInsightsCalculator.calculateHydrationFreshness(listOf(staleMetric), today)
        assertEquals(3L, stale.daysSinceLastRecord)
        assertEquals(true, stale.isStale)
        assertTrue(
            HealthInsightsCalculator.buildDietContextNotes(
                metrics = listOf(staleMetric),
                bodyWeights = emptyList(),
                today = today,
                zoneId = ZoneId.of("UTC")
            ).any { it.contains("defasados", ignoreCase = true) && it.contains("3 dias") }
        )
    }

    @Test
    fun energyVsWeightCorrelation_computesWeeklyDeltaWhenSufficientAndInsufficientOtherwise() {
        val today = LocalDate.of(2026, 5, 20)
        val insufficient = HealthInsightsCalculator.calculate(
            metrics = listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = today.toEpochDay(),
                    activeCaloriesKcal = 500.0,
                    restCaloriesKcal = 1_600.0,
                    syncedAtEpochMs = 1_000L
                )
            ),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = ZoneId.of("UTC")
        )
        assertTrue(insufficient.correlations.energyVsWeight is CorrelationResult.InsufficientData)

        val metrics = (13 downTo 0).map { offset ->
            val active = if (offset >= 7) 400.0 else 600.0
            DailyHealthMetricEntity(
                dateEpochDay = today.minusDays(offset.toLong()).toEpochDay(),
                activeCaloriesKcal = active,
                restCaloriesKcal = 1_600.0,
                syncedAtEpochMs = 1_000L
            )
        }
        val snapshot = HealthInsightsCalculator.calculate(
            metrics = metrics,
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = ZoneId.of("UTC")
        )
        val available = snapshot.correlations.energyVsWeight as CorrelationResult.Available
        assertEquals(2_000.0, available.data.previousWeekAverageTotalKcal, 0.01)
        assertEquals(2_200.0, available.data.recentWeekAverageTotalKcal, 0.01)
        assertEquals(10.0, available.data.energyDeltaPercent, 0.01)

        // Sem passos (NEAT) e com alta >= 15% no gasto ativo -> nota educativa opcional presente
        val notes = HealthInsightsCalculator.buildDietContextNotes(
            metrics = metrics,
            bodyWeights = emptyList(),
            today = today,
            zoneId = ZoneId.of("UTC")
        )
        assertTrue(notes.any { it.contains("gasto ativo estimado", ignoreCase = true) })
    }

    @Test
    fun calculateHydrationReference_extremeWeightClampsToMaxTargetWithoutOverflow() {
        val today = LocalDate.of(2026, 12, 15)
        val ref = HealthInsightsCalculator.calculateHydrationReference(
            bodyWeights = listOf(
                BodyWeightEntity(
                    id = 1L,
                    weightKg = 1e10,
                    measuredAtEpochMs = today.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
                )
            ),
            today = today,
            zoneId = ZoneId.of("UTC")
        )
        assertEquals(HydrationReference.MAX_TARGET_ML, ref.targetMl)
    }
}
