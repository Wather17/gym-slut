package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class BiologicalSex {
    MALE,
    FEMALE
}

enum class ActivityLevel(val factor: Double, val labelPtBr: String) {
    SEDENTARY(1.2, "Sedentário"),
    LIGHT(1.375, "Leve"),
    MODERATE(1.55, "Moderado"),
    INTENSE(1.725, "Intenso"),
    VERY_INTENSE(1.9, "Muito intenso")
}

enum class NutritionGoal(val labelPtBr: String) {
    CUTTING("Cutting"),
    MAINTENANCE("Manutenção"),
    BULKING("Bulking")
}

@Entity(tableName = "metabolic_profile")
data class MetabolicProfileEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val biologicalSex: BiologicalSex,
    val ageYears: Int,
    val heightCm: Int,
    val activityLevel: ActivityLevel,
    val goal: NutritionGoal,
    val updatedAtEpochMs: Long
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
