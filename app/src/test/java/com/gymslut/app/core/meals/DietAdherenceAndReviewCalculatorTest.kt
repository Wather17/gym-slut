package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DietAdherenceAndReviewCalculatorTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val zone = ZoneId.of("UTC")

    @Test
    fun adherenceUsesRecordedMealsOnlyAndReportsAllWindows() {
        val checkIns = buildList {
            for (offset in 27 downTo 0) {
                repeat(if (offset < 7) 2 else 1) { meal ->
                    add(checkIn(today.minusDays(offset.toLong()), if (meal == 0 && offset % 4 == 0) {
                        MealCheckInStatus.OFF_PLAN
                    } else {
                        MealCheckInStatus.FOLLOWED_PLAN
                    }, id = (offset * 2 + meal + 1).toLong()))
                }
            }
        }

        val result = DietAdherenceAndReviewCalculator.calculate(
            checkIns = checkIns,
            bodyWeights = emptyList(),
            waistMeasurements = emptyList(),
            profile = profile(NutritionGoal.MAINTENANCE),
            today = today,
            zoneId = zone
        )

        assertEquals(7, result.last7Days.days)
        assertEquals(14, result.last14Days.days)
        assertEquals(28, result.last28Days.days)
        assertEquals(7, result.last7Days.activeDays)
        assertEquals(14, result.last14Days.activeDays)
        assertEquals(28, result.last28Days.activeDays)
        assertEquals(14, result.last7Days.registeredMeals)
        assertEquals(100.0 * 12 / 14, result.last7Days.adherencePercent!!, 0.001)
        assertEquals(checkIns.size, result.last28Days.registeredMeals)
    }

    @Test
    fun insufficientDataNamesMissingCheckInsAndWeightMeasurements() {
        val result = DietAdherenceAndReviewCalculator.calculate(
            checkIns = (0..3).map { checkIn(today.minusDays(it.toLong())) },
            bodyWeights = listOf(weight(today, 80.0)),
            waistMeasurements = emptyList(),
            profile = profile(NutritionGoal.CUTTING),
            today = today,
            zoneId = zone
        )

        assertEquals("Coletando dados para leitura confiável.", result.review.message)
        assertEquals(2, result.review.missingData.size)
        assertTrue(result.review.missingData.any { it.contains("check-ins") })
        assertTrue(result.review.missingData.any { it.contains("pesagens") })
    }

    @Test
    fun lowAdherenceRecommendsConsistencyBeforeCalories() {
        val checkIns = (0..13).map { offset ->
            checkIn(
                today.minusDays(offset.toLong()),
                if (offset < 5) MealCheckInStatus.OFF_PLAN else MealCheckInStatus.FOLLOWED_PLAN
            )
        }
        val result = calculate(NutritionGoal.CUTTING, -0.5, checkIns = checkIns)

        assertEquals(64.285714, result.last14Days.adherencePercent!!, 0.001)
        assertTrue(result.review.message.contains("Aderência atual em 64%"))
        assertTrue(result.review.message.contains("antes de ajustar calorias"))
    }

    @Test
    fun cuttingGoalDistinguishesHealthyStableAndAcceleratedLoss() {
        assertTrue(calculate(NutritionGoal.CUTTING, -0.5).review.message.contains("Ritmo alinhado"))
        assertTrue(calculate(NutritionGoal.CUTTING, 0.0).review.message.contains("-150 a -250 kcal"))
        assertTrue(calculate(NutritionGoal.CUTTING, -1.5).review.message.contains("Queda acelerada"))
    }

    @Test
    fun bulkingGoalDistinguishesControlledStableAndAcceleratedGain() {
        assertTrue(calculate(NutritionGoal.BULKING, 0.3).review.message.contains("Evolução controlada"))
        assertTrue(calculate(NutritionGoal.BULKING, 0.0).review.message.contains("+150 a +250 kcal"))
        assertTrue(calculate(NutritionGoal.BULKING, 0.8).review.message.contains("Ganho acelerado"))
    }

    @Test
    fun maintenanceGoalAcceptsSmallChangeAndFlagsLargerChange() {
        assertEquals("Peso estável na manutenção.", calculate(NutritionGoal.MAINTENANCE, 0.4).review.message)
        assertTrue(calculate(NutritionGoal.MAINTENANCE, 0.8).review.message.contains("revisar"))
        assertTrue(calculate(NutritionGoal.MAINTENANCE, -0.8).review.message.contains("aumentar"))
    }

    @Test
    fun reducingWaistCanSupportCuttingEvenWhenWeightIsStable() {
        val result = calculate(
            NutritionGoal.CUTTING,
            0.0,
            waistMeasurements = (0..13).map { offset ->
                waist(today.minusDays(offset.toLong()), 90.0 - (13 - offset) * 0.1)
            }
        )

        assertNotNull(result.review.waistChangeCmPerWeek)
        assertTrue(result.review.waistChangeCmPerWeek!! < 0.0)
        assertTrue(result.review.message.contains("Ritmo alinhado"))
    }

    @Test
    fun adherenceAtThresholdIsConsistentAndDoesNotMutateInputs() {
        val checkIns = buildList {
            for (offset in 0..13) {
                repeat(4) { meal ->
                    add(
                        checkIn(
                            today.minusDays(offset.toLong()),
                            if (meal == 0) MealCheckInStatus.OFF_PLAN else MealCheckInStatus.SWAPPED_OPTION,
                            id = today.minusDays(offset.toLong()).toEpochDay() * 10 + meal
                        )
                    )
                }
            }
        }
        val profile = profile(NutritionGoal.BULKING)
        val result = calculate(NutritionGoal.BULKING, 0.3, checkIns = checkIns, profile = profile)

        assertEquals(75.0, result.last14Days.adherencePercent)
        assertTrue(result.review.message.contains("Evolução controlada"))
        assertEquals(NutritionGoal.BULKING, profile.goal)
        assertFalse(result.review.message.contains("altere automaticamente"))
    }

    private fun calculate(
        goal: NutritionGoal,
        weeklyPercentChange: Double,
        checkIns: List<MealCheckInEntity> = (0..13).map {
            checkIn(today.minusDays(it.toLong()))
        },
        waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
        profile: MetabolicProfileEntity = profile(goal)
    ): DietAdherenceAndReview {
        val weights = (13 downTo 0).map { offset ->
            val daysAgo = offset.toLong()
            val daysFromStart = 13 - offset
            weight(
                today.minusDays(daysAgo),
                80.0 * (1.0 + weeklyPercentChange / 100.0 * daysFromStart / 7.0)
            )
        }
        return DietAdherenceAndReviewCalculator.calculate(
            checkIns = checkIns,
            bodyWeights = weights,
            waistMeasurements = waistMeasurements,
            profile = profile,
            today = today,
            zoneId = zone
        )
    }

    private fun profile(goal: NutritionGoal) = MetabolicProfileEntity(
        biologicalSex = BiologicalSex.MALE,
        ageYears = 30,
        heightCm = 180,
        activityLevel = ActivityLevel.MODERATE,
        goal = goal,
        updatedAtEpochMs = 0L
    )

    private fun checkIn(
        date: LocalDate,
        status: MealCheckInStatus = MealCheckInStatus.FOLLOWED_PLAN,
        id: Long = date.toEpochDay()
    ) = MealCheckInEntity(
        id = id,
        dateEpochDay = date.toEpochDay(),
        mealPlanId = 1L,
        mealSlotId = (id % 10_000).let { if (it == 0L) 1L else it },
        status = status,
        followedOptionId = if (status == MealCheckInStatus.OFF_PLAN) null else 1L,
        updatedAtEpochMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
    )

    private fun weight(date: LocalDate, value: Double) = BodyWeightEntity(
        weightKg = value,
        measuredAtEpochMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
    )

    private fun waist(date: LocalDate, value: Double) = WaistMeasurementEntity(
        circumferenceCm = value,
        measuredAtEpochMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
    )
}
