package com.gymslut.app.data.local

import androidx.room.TypeConverter
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup

/**
 * Conversores de tipos enum para persistência no Room.
 */
class Converters {

    @TypeConverter
    fun fromEquipmentCategory(value: EquipmentCategory): String = value.name

    @TypeConverter
    fun toEquipmentCategory(raw: String): EquipmentCategory =
        runCatching { EquipmentCategory.valueOf(raw) }.getOrDefault(EquipmentCategory.OTHER)

    @TypeConverter
    fun fromMuscleGroup(value: MuscleGroup?): String? = value?.name

    @TypeConverter
    fun toMuscleGroup(raw: String?): MuscleGroup? =
        raw?.let { name ->
            runCatching { MuscleGroup.valueOf(name) }.getOrDefault(MuscleGroup.FULL_BODY)
        }

    @TypeConverter
    fun fromExerciseTrackingType(value: ExerciseTrackingType): String = value.name

    @TypeConverter
    fun toExerciseTrackingType(raw: String?): ExerciseTrackingType =
        raw?.let { name ->
            runCatching { ExerciseTrackingType.valueOf(name) }.getOrNull()
        } ?: ExerciseTrackingType.WEIGHT_REPS
}
