package com.gymslut.app.data.local.localization

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ShoppingPriority
import java.util.Locale

/**
 * Rótulos localizados (PT-BR e EN) para os enums de domínio do aplicativo.
 *
 * Mantém os valores persistidos no Room/DataStore e os nomes `.name` inalterados.
 */
fun EquipmentCategory.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        EquipmentCategory.MACHINE -> "Machine"
        EquipmentCategory.FREE_WEIGHT -> "Free Weight"
        EquipmentCategory.CABLE -> "Cable / Pulley"
        EquipmentCategory.BODYWEIGHT -> "Bodyweight"
        EquipmentCategory.BENCH_RACK -> "Bench / Rack"
        EquipmentCategory.OTHER -> "Other"
    }

fun MuscleGroup.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        MuscleGroup.CHEST -> "Chest"
        MuscleGroup.BACK -> "Back"
        MuscleGroup.SHOULDERS -> "Shoulders"
        MuscleGroup.BICEPS -> "Biceps"
        MuscleGroup.TRICEPS -> "Triceps"
        MuscleGroup.QUADS -> "Quads"
        MuscleGroup.HAMSTRINGS -> "Hamstrings"
        MuscleGroup.GLUTES -> "Glutes"
        MuscleGroup.CALVES -> "Calves"
        MuscleGroup.CORE -> "Abs / Core"
        MuscleGroup.FULL_BODY -> "Full Body"
    }

fun ExerciseTrackingType.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        ExerciseTrackingType.WEIGHT_REPS -> "Weight × Reps"
        ExerciseTrackingType.BODYWEIGHT_REPS -> "Bodyweight"
        ExerciseTrackingType.DURATION -> "Duration (Isometric)"
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> "Cardio (Time + km)"
    }

fun FoodUnit.localizedSymbol(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) symbolPtBr else when (this) {
        FoodUnit.GRAM -> "g"
        FoodUnit.MILLILITER -> "ml"
        FoodUnit.UNIT -> "unit"
    }

fun FoodUnit.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        FoodUnit.GRAM -> "Grams (g)"
        FoodUnit.MILLILITER -> "Milliliters (ml)"
        FoodUnit.UNIT -> "Unit (unit)"
    }

fun FoodPrepState.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        FoodPrepState.RAW -> "Raw"
        FoodPrepState.PREPARED -> "Prepared"
    }

fun FoodCategory.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        FoodCategory.PROTEIN -> "Protein"
        FoodCategory.CARB -> "Carbohydrates"
        FoodCategory.FRUIT -> "Fruits"
        FoodCategory.VEGETABLE -> "Vegetables"
        FoodCategory.DAIRY -> "Dairy"
        FoodCategory.REGIONAL -> "Regional foods"
        FoodCategory.BEVERAGE -> "Beverages"
        FoodCategory.OTHER -> "Other"
    }

fun MealType.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        MealType.BREAKFAST -> "Breakfast"
        MealType.LUNCH -> "Lunch"
        MealType.DINNER -> "Dinner"
        MealType.SNACK -> "Snack"
    }

fun MealPracticality.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        MealPracticality.QUICK -> "Quick"
        MealPracticality.MODERATE -> "Moderate"
        MealPracticality.ELABORATE -> "Elaborate"
    }

fun ShoppingPriority.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        ShoppingPriority.ESSENTIAL -> "Essential"
        ShoppingPriority.OPTIONAL -> "Optional"
    }

fun AcademyCardCategory.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) when (this) {
        AcademyCardCategory.EQUIPMENT -> "Aparelhos"
        AcademyCardCategory.EXERCISE -> "Exercícios"
        AcademyCardCategory.MUSCLE_GROUP -> "Grupos Musculares"
        AcademyCardCategory.ACCESSORY -> "Acessórios"
        AcademyCardCategory.ANATOMY -> "Anatomia"
        AcademyCardCategory.TERMINOLOGY -> "Terminologia"
    } else when (this) {
        AcademyCardCategory.EQUIPMENT -> "Equipment"
        AcademyCardCategory.EXERCISE -> "Exercises"
        AcademyCardCategory.MUSCLE_GROUP -> "Muscle groups"
        AcademyCardCategory.ACCESSORY -> "Accessories"
        AcademyCardCategory.ANATOMY -> "Anatomy"
        AcademyCardCategory.TERMINOLOGY -> "Terminology"
    }

fun AcademyCardSourceType.localizedLabel(locale: Locale = AppLocaleHelper.activeLocale()): String =
    if (!AppLocaleHelper.isEnglish(locale)) when (this) {
        AcademyCardSourceType.EQUIPMENT -> "Aparelho"
        AcademyCardSourceType.EXERCISE -> "Exercício"
        AcademyCardSourceType.MUSCLE_GROUP -> "Grupo muscular"
        AcademyCardSourceType.TERMINOLOGY -> "Terminologia"
        AcademyCardSourceType.ANATOMY -> "Anatomia"
    } else when (this) {
        AcademyCardSourceType.EQUIPMENT -> "Equipment"
        AcademyCardSourceType.EXERCISE -> "Exercise"
        AcademyCardSourceType.MUSCLE_GROUP -> "Muscle group"
        AcademyCardSourceType.TERMINOLOGY -> "Terminology"
        AcademyCardSourceType.ANATOMY -> "Anatomy"
    }
