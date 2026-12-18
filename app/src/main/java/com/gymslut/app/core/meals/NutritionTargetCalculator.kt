package com.gymslut.app.core.meals

import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal

data class NutritionTargetResult(
    val basalMetabolicRateKcal: Double,
    val maintenanceKcal: Double,
    val targetKcal: Double,
    val proteinGrams: Double,
    val carbsGrams: Double,
    val fatGrams: Double,
    val warnings: List<String>
)

/**
 * Estimativa inicial de energia e macros. É uma ferramenta educativa, não uma prescrição clínica.
 */
object NutritionTargetCalculator {

    fun calculate(weightKg: Double, profile: MetabolicProfileEntity): NutritionTargetResult {
        require(weightKg.isFinite() && weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG) {
            "O peso deve estar entre 25 e 350 kg."
        }
        require(profile.ageYears in MIN_AGE_YEARS..MAX_AGE_YEARS) {
            "A idade deve estar entre 14 e 100 anos."
        }
        require(profile.heightCm in MIN_HEIGHT_CM..MAX_HEIGHT_CM) {
            "A altura deve estar entre 100 e 250 cm."
        }

        val sexOffset = when (profile.biologicalSex) {
            com.gymslut.app.data.local.entity.BiologicalSex.MALE -> 5.0
            com.gymslut.app.data.local.entity.BiologicalSex.FEMALE -> -161.0
        }
        val bmr = 10.0 * weightKg + 6.25 * profile.heightCm - 5.0 * profile.ageYears + sexOffset
        val maintenance = bmr * profile.activityLevel.factor
        val targetKcal = when (profile.goal) {
            NutritionGoal.CUTTING -> maintenance * CUTTING_FACTOR
            NutritionGoal.MAINTENANCE -> maintenance
            NutritionGoal.BULKING -> maintenance * BULKING_FACTOR
        }
        val proteinPerKg = if (profile.goal == NutritionGoal.CUTTING) CUTTING_PROTEIN_PER_KG
        else STANDARD_PROTEIN_PER_KG
        val fatPerKg = if (profile.goal == NutritionGoal.CUTTING) CUTTING_FAT_PER_KG
        else STANDARD_FAT_PER_KG
        val protein = weightKg * proteinPerKg
        val fat = weightKg * fatPerKg
        val macroEnergy = protein * PROTEIN_KCAL_PER_GRAM + fat * FAT_KCAL_PER_GRAM
        val carbs = ((targetKcal - macroEnergy) / CARB_KCAL_PER_GRAM).coerceAtLeast(0.0)

        val warnings = buildList {
            if (profile.goal == NutritionGoal.CUTTING && targetKcal < LOW_CALORIE_WARNING_KCAL) {
                add("A estimativa para cutting ficou abaixo de 1.200 kcal; procure orientação profissional.")
            }
            if (macroEnergy > targetKcal) {
                add("Proteína e gordura sugeridas excedem a meta calórica; revise os macros antes de aplicar.")
            }
        }

        return NutritionTargetResult(
            basalMetabolicRateKcal = bmr,
            maintenanceKcal = maintenance,
            targetKcal = targetKcal,
            proteinGrams = protein,
            carbsGrams = carbs,
            fatGrams = fat,
            warnings = warnings
        )
    }

    const val MIN_AGE_YEARS = 14
    const val MAX_AGE_YEARS = 100
    const val MIN_HEIGHT_CM = 100
    const val MAX_HEIGHT_CM = 250
    const val MIN_WEIGHT_KG = 25.0
    const val MAX_WEIGHT_KG = 350.0

    private const val CUTTING_FACTOR = 0.85
    private const val BULKING_FACTOR = 1.10
    private const val CUTTING_PROTEIN_PER_KG = 2.0
    private const val STANDARD_PROTEIN_PER_KG = 1.8
    private const val CUTTING_FAT_PER_KG = 0.75
    private const val STANDARD_FAT_PER_KG = 0.85
    private const val PROTEIN_KCAL_PER_GRAM = 4.0
    private const val FAT_KCAL_PER_GRAM = 9.0
    private const val CARB_KCAL_PER_GRAM = 4.0
    private const val LOW_CALORIE_WARNING_KCAL = 1_200.0
}
