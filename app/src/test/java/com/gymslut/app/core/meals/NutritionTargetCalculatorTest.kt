package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTargetCalculatorTest {

    @Test
    fun calculatesMifflinStJeorMaintenanceTargetsAndMacros() {
        val result = NutritionTargetCalculator.calculate(
            weightKg = 80.0,
            profile = profile(goal = NutritionGoal.MAINTENANCE)
        )

        assertEquals(1_780.0, result.basalMetabolicRateKcal, 0.001)
        assertEquals(2_759.0, result.maintenanceKcal, 0.001)
        assertEquals(2_759.0, result.targetKcal, 0.001)
        assertEquals(144.0, result.proteinGrams, 0.001)
        assertEquals(68.0, result.fatGrams, 0.001)
        assertEquals(392.75, result.carbsGrams, 0.001)
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun appliesCuttingAndBulkingAdjustmentsAndGoalSpecificMacros() {
        val cutting = NutritionTargetCalculator.calculate(
            80.0,
            profile(goal = NutritionGoal.CUTTING)
        )
        val bulking = NutritionTargetCalculator.calculate(
            80.0,
            profile(goal = NutritionGoal.BULKING)
        )

        assertEquals(2_345.15, cutting.targetKcal, 0.001)
        assertEquals(160.0, cutting.proteinGrams, 0.001)
        assertEquals(60.0, cutting.fatGrams, 0.001)
        assertEquals(291.2875, cutting.carbsGrams, 0.001)
        assertEquals(3_034.9, bulking.targetKcal, 0.001)
        assertEquals(144.0, bulking.proteinGrams, 0.001)
        assertEquals(68.0, bulking.fatGrams, 0.001)
    }

    @Test
    fun usesFemaleOffsetAndEachActivityFactor() {
        val profile = profile(
            sex = BiologicalSex.FEMALE,
            goal = NutritionGoal.MAINTENANCE
        )

        ActivityLevel.entries.forEach { activity ->
            val result = NutritionTargetCalculator.calculate(70.0, profile.copy(activityLevel = activity))
            val expectedBmr = 10.0 * 70.0 + 6.25 * 180 - 5.0 * 30 - 161.0
            assertEquals(expectedBmr, result.basalMetabolicRateKcal, 0.001)
            assertEquals(expectedBmr * activity.factor, result.maintenanceKcal, 0.001)
        }
    }

    @Test
    fun reportsLowCuttingCaloriesAndClampsCarbohydratesAtZeroWhenMacrosExceedEnergy() {
        val result = NutritionTargetCalculator.calculate(
            weightKg = 25.0,
            profile = profile(
                sex = BiologicalSex.FEMALE,
                age = 100,
                height = 100,
                activity = ActivityLevel.SEDENTARY,
                goal = NutritionGoal.CUTTING
            )
        )

        assertEquals(0.0, result.carbsGrams, 0.0)
        assertEquals(2, result.warnings.size)
        assertTrue(result.warnings.any { it.contains("1.200 kcal") })
        assertTrue(result.warnings.any { it.contains("excedem") })
    }

    @Test
    fun acceptsDocumentedInputBoundaries() {
        val minResult = NutritionTargetCalculator.calculate(
            weightKg = 25.0,
            profile = profile(age = 14, height = 100)
        )
        val maxResult = NutritionTargetCalculator.calculate(
            weightKg = 350.0,
            profile = profile(age = 100, height = 250)
        )
        assertTrue(minResult.targetKcal.isFinite() && minResult.targetKcal > 0.0)
        assertTrue(minResult.proteinGrams > 0.0 && minResult.fatGrams > 0.0 && minResult.carbsGrams >= 0.0)
        assertTrue(maxResult.targetKcal.isFinite() && maxResult.targetKcal > minResult.targetKcal)
        assertTrue(maxResult.proteinGrams > minResult.proteinGrams && maxResult.fatGrams > minResult.fatGrams)
    }

    @Test
    fun rejectsOutOfRangeOrNonFiniteMeasurements() {
        val valid = profile()
        listOf(24.99, 350.01, Double.NaN, Double.POSITIVE_INFINITY).forEach { weight ->
            assertInvalid { NutritionTargetCalculator.calculate(weight, valid) }
        }
        listOf(13, 101).forEach { age ->
            assertInvalid { NutritionTargetCalculator.calculate(80.0, profile(age = age)) }
        }
        listOf(99, 251).forEach { height ->
            assertInvalid { NutritionTargetCalculator.calculate(80.0, profile(height = height)) }
        }
    }

    private fun profile(
        sex: BiologicalSex = BiologicalSex.MALE,
        age: Int = 30,
        height: Int = 180,
        activity: ActivityLevel = ActivityLevel.MODERATE,
        goal: NutritionGoal = NutritionGoal.MAINTENANCE
    ) = MetabolicProfileEntity(
        biologicalSex = sex,
        ageYears = age,
        heightCm = height,
        activityLevel = activity,
        goal = goal,
        updatedAtEpochMs = 0L
    )

    private fun assertInvalid(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Era esperada uma entrada inválida.")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }
}
