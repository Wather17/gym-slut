package com.gymslut.app.data.local

import androidx.room.TypeConverter
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.local.entity.ShoppingPriority

/**
 * Conversores de tipos enum para persistência no Room.
 */
class Converters {

    @TypeConverter
    fun fromBiologicalSex(value: BiologicalSex): String = value.name

    @TypeConverter
    fun toBiologicalSex(raw: String): BiologicalSex =
        runCatching { BiologicalSex.valueOf(raw) }.getOrDefault(BiologicalSex.MALE)

    @TypeConverter
    fun fromActivityLevel(value: ActivityLevel): String = value.name

    @TypeConverter
    fun toActivityLevel(raw: String): ActivityLevel =
        runCatching { ActivityLevel.valueOf(raw) }.getOrDefault(ActivityLevel.MODERATE)

    @TypeConverter
    fun fromNutritionGoal(value: NutritionGoal): String = value.name

    @TypeConverter
    fun toNutritionGoal(raw: String): NutritionGoal =
        runCatching { NutritionGoal.valueOf(raw) }.getOrDefault(NutritionGoal.MAINTENANCE)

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

    @TypeConverter
    fun fromFoodUnit(value: FoodUnit): String = value.name

    @TypeConverter
    fun toFoodUnit(raw: String?): FoodUnit =
        raw?.let { name ->
            runCatching { FoodUnit.valueOf(name) }.getOrNull()
        } ?: FoodUnit.GRAM

    @TypeConverter
    fun fromFoodPrepState(value: FoodPrepState): String = value.name

    @TypeConverter
    fun toFoodPrepState(raw: String?): FoodPrepState =
        raw?.let { name ->
            runCatching { FoodPrepState.valueOf(name) }.getOrNull()
        } ?: FoodPrepState.RAW

    @TypeConverter
    fun fromFoodCategory(value: FoodCategory): String = value.name

    @TypeConverter
    fun toFoodCategory(raw: String?): FoodCategory =
        raw?.let { name ->
            runCatching { FoodCategory.valueOf(name) }.getOrNull()
        } ?: FoodCategory.OTHER

    @TypeConverter
    fun fromMealType(value: MealType): String = value.name

    @TypeConverter
    fun toMealType(raw: String?): MealType =
        raw?.let { name ->
            runCatching { MealType.valueOf(name) }.getOrNull()
        } ?: MealType.SNACK

    @TypeConverter
    fun fromMealPracticality(value: MealPracticality?): String? = value?.name

    @TypeConverter
    fun toMealPracticality(raw: String?): MealPracticality? =
        raw?.let { name ->
            runCatching { MealPracticality.valueOf(name) }.getOrNull()
        }

    @TypeConverter
    fun fromMealCheckInStatus(value: MealCheckInStatus): String = value.name

    @TypeConverter
    fun toMealCheckInStatus(raw: String?): MealCheckInStatus =
        raw?.let { name ->
            runCatching { MealCheckInStatus.valueOf(name) }.getOrNull()
        } ?: MealCheckInStatus.FOLLOWED_PLAN

    @TypeConverter
    fun fromShoppingPriority(value: ShoppingPriority): String = value.name

    @TypeConverter
    fun toShoppingPriority(raw: String?): ShoppingPriority =
        raw?.let { name ->
            runCatching { ShoppingPriority.valueOf(name) }.getOrNull()
        } ?: ShoppingPriority.ESSENTIAL

    @TypeConverter
    fun fromAcademyCardSourceType(value: AcademyCardSourceType): String = value.name

    @TypeConverter
    fun toAcademyCardSourceType(raw: String?): AcademyCardSourceType =
        raw?.let { name ->
            runCatching { AcademyCardSourceType.valueOf(name) }.getOrNull()
        } ?: AcademyCardSourceType.TERMINOLOGY

    @TypeConverter
    fun fromAcademyCardCategory(value: AcademyCardCategory): String = value.name

    @TypeConverter
    fun toAcademyCardCategory(raw: String?): AcademyCardCategory =
        raw?.let { name ->
            runCatching { AcademyCardCategory.valueOf(name) }.getOrNull()
        } ?: AcademyCardCategory.TERMINOLOGY

    @TypeConverter
    fun fromAcademyCardStatus(value: AcademyCardStatus): String = value.name

    @TypeConverter
    fun toAcademyCardStatus(raw: String?): AcademyCardStatus =
        raw?.let { name ->
            runCatching { AcademyCardStatus.valueOf(name) }.getOrNull()
        } ?: AcademyCardStatus.ACTIVE

    @TypeConverter
    fun fromAcademyCardState(value: AcademyCardState): String = value.name

    @TypeConverter
    fun toAcademyCardState(raw: String?): AcademyCardState =
        raw?.let { name ->
            runCatching { AcademyCardState.valueOf(name) }.getOrNull()
        } ?: AcademyCardState.NEW

    @TypeConverter
    fun fromAcademyRating(value: AcademyRating): String = value.name

    @TypeConverter
    fun toAcademyRating(raw: String?): AcademyRating =
        raw?.let { name ->
            runCatching { AcademyRating.valueOf(name) }.getOrNull()
        } ?: AcademyRating.GOOD

    @TypeConverter
    fun fromHydrationEntrySource(value: HydrationEntrySource): String = value.name

    @TypeConverter
    fun toHydrationEntrySource(raw: String?): HydrationEntrySource =
        raw?.let { name ->
            runCatching { HydrationEntrySource.valueOf(name) }.getOrNull()
        } ?: HydrationEntrySource.MANUAL_LOG

    @TypeConverter
    fun fromSessionSetType(value: SessionSetType): String = value.name

    @TypeConverter
    fun toSessionSetType(raw: String?): SessionSetType =
        raw?.let { name ->
            runCatching { SessionSetType.valueOf(name) }.getOrNull()
        } ?: SessionSetType.WORKING

    @TypeConverter
    fun fromSessionReadiness(value: SessionReadiness?): String? = value?.name

    @TypeConverter
    fun toSessionReadiness(raw: String?): SessionReadiness? =
        raw?.let { name ->
            runCatching { SessionReadiness.valueOf(name) }.getOrNull()
        }
}
