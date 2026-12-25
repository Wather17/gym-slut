package com.gymslut.app.feature.meals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.BudgetMissingReason
import com.gymslut.app.core.meals.EquivalenceCriterion
import com.gymslut.app.core.meals.MissingConversionFactor
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.localization.FoodLocalization
import java.util.Locale

private const val RES_PREFIX = "@res:"
private const val ARG_SEPARATOR = '\u001F'
private const val FOOD_NAME_PREFIX = "\u001E"
private const val FOOD_FIELD_SEPARATOR = "\u001D"

internal fun encodeMealRes(@StringRes resId: Int): String = "$RES_PREFIX$resId"

internal fun encodeMealRes(@StringRes resId: Int, vararg args: String): String =
    buildString {
        append(RES_PREFIX)
        append(resId)
        args.forEach { arg ->
            append(ARG_SEPARATOR)
            append(arg)
        }
    }

internal fun encodeMealFoodNameArg(food: FoodItemEntity): String =
    "$FOOD_NAME_PREFIX${food.stableKey}$FOOD_FIELD_SEPARATOR${food.name}"

@Composable
internal fun resolveMealMessage(raw: String): String {
    if (!raw.startsWith(RES_PREFIX)) return raw
    val parts = raw.removePrefix(RES_PREFIX).split(ARG_SEPARATOR)
    val resId = parts.firstOrNull()?.toIntOrNull() ?: return raw
    val locale = rememberAppLocale()
    val args = parts.drop(1).map { arg ->
        if (arg.startsWith(FOOD_NAME_PREFIX)) {
            val fields = arg.removePrefix(FOOD_NAME_PREFIX).split(FOOD_FIELD_SEPARATOR, limit = 2)
            if (fields.size == 2) {
                FoodLocalization.localizedDisplayLabel(
                    stableKey = fields[0],
                    fallbackName = fields[1],
                    fallbackVariant = "",
                    locale = locale
                )
            } else {
                arg.removePrefix(FOOD_NAME_PREFIX)
            }
        } else {
            arg
        }
    }.toTypedArray()
    return if (args.isEmpty()) stringResource(resId) else stringResource(resId, *args)
}

internal fun FoodItemEntity.matchesSearchQuery(normalizedQuery: String): Boolean =
    normalizedQuery.isEmpty() || FoodLocalization.searchTerms(this).any { it.contains(normalizedQuery) }

internal fun localizedFoodTitleDash(food: FoodItemEntity, locale: Locale): String {
    val name = FoodLocalization.localizedName(food, locale)
    val variant = FoodLocalization.localizedVariant(food, locale)
    return if (variant.isBlank()) name else "$name — $variant"
}

@Composable
internal fun MissingConversionFactor.localizedLabel(): String = when (this) {
    MissingConversionFactor.GRAMS_PER_UNIT -> stringResource(R.string.meals_missing_factor_g_per_unit)
    MissingConversionFactor.GRAMS_PER_ML -> stringResource(R.string.meals_missing_factor_g_per_ml)
    MissingConversionFactor.PREPARED_PER_RAW_FACTOR -> stringResource(R.string.meals_missing_factor_prepared_per_raw)
}

@Composable
internal fun BudgetMissingReason.localizedLabel(): String = when (this) {
    BudgetMissingReason.MISSING_PRICE -> stringResource(R.string.meals_budget_missing_price)
    BudgetMissingReason.CONVERSION_UNAVAILABLE -> stringResource(R.string.meals_budget_conversion_unavailable)
}

@Composable
internal fun EquivalenceCriterion.localizedLabel(): String = when (this) {
    EquivalenceCriterion.KCAL -> stringResource(R.string.meals_eq_criterion_kcal)
    EquivalenceCriterion.PROTEIN -> stringResource(R.string.meals_eq_criterion_protein)
    EquivalenceCriterion.CARBS -> stringResource(R.string.meals_eq_criterion_carbs)
    EquivalenceCriterion.FAT -> stringResource(R.string.meals_eq_criterion_fat)
}

@Composable
internal fun MealCheckInStatus.localizedLabel(): String = when (this) {
    MealCheckInStatus.FOLLOWED_PLAN -> stringResource(R.string.meals_checkin_followed)
    MealCheckInStatus.SWAPPED_OPTION -> stringResource(R.string.meals_checkin_swapped)
    MealCheckInStatus.OFF_PLAN -> stringResource(R.string.meals_checkin_off_plan)
}

@Composable
internal fun ActivityLevel.localizedLabel(): String = when (this) {
    ActivityLevel.SEDENTARY -> stringResource(R.string.meals_activity_sedentary)
    ActivityLevel.LIGHT -> stringResource(R.string.meals_activity_light)
    ActivityLevel.MODERATE -> stringResource(R.string.meals_activity_moderate)
    ActivityLevel.INTENSE -> stringResource(R.string.meals_activity_intense)
    ActivityLevel.VERY_INTENSE -> stringResource(R.string.meals_activity_very_intense)
}

@Composable
internal fun NutritionGoal.localizedLabel(): String = when (this) {
    NutritionGoal.CUTTING -> stringResource(R.string.meals_goal_cutting)
    NutritionGoal.MAINTENANCE -> stringResource(R.string.meals_goal_maintenance)
    NutritionGoal.BULKING -> stringResource(R.string.meals_goal_bulking)
}
