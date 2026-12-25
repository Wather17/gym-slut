package com.gymslut.app.core.gamification

import com.gymslut.app.core.locale.AppLocaleHelper
import java.util.Locale

/**
 * Rótulos, títulos e descrições localizados (PT-BR e EN) para os enums de gamificação.
 * Preserva os campos `*PtBr` originais para compatibilidade com testes existentes.
 */
fun GamificationDomain.localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        GamificationDomain.WORKOUT -> "Workouts"
        GamificationDomain.DIET -> "Nutrition"
        GamificationDomain.BODY_MEASUREMENT -> "Measurements"
        GamificationDomain.ACADEMY -> "Gym Academy"
    }

fun GamificationRankTier.localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        GamificationRankTier.BEGINNER -> "Beginner"
        GamificationRankTier.CONSISTENT -> "Consistent"
        GamificationRankTier.DISCIPLINED -> "Disciplined"
        GamificationRankTier.VETERAN -> "Veteran"
        GamificationRankTier.REFERENCE -> "Standout"
        GamificationRankTier.LEGEND -> "Legend"
    }

fun GamificationAchievementCategory.localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
    if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
        GamificationAchievementCategory.CONSISTENCY -> "Consistency"
        GamificationAchievementCategory.WORKOUT -> "Workouts"
        GamificationAchievementCategory.DIET -> "Nutrition"
        GamificationAchievementCategory.BODY_MEASUREMENT -> "Measurements"
        GamificationAchievementCategory.ACADEMY -> "Gym Academy"
        GamificationAchievementCategory.MULTI_DOMAIN -> "Complete Day"
    }

fun GamificationAchievementId.localizedTitle(locale: Locale = AppLocaleHelper.PT_BR): String =
    if (!AppLocaleHelper.isEnglish(locale)) titlePtBr else when (this) {
        GamificationAchievementId.FIRST_WORKOUT -> "First workout"
        GamificationAchievementId.TEN_WORKOUTS -> "Steady rhythm"
        GamificationAchievementId.TWENTY_FIVE_WORKOUTS -> "25 workouts"
        GamificationAchievementId.FIFTY_WORKOUTS -> "50 workouts"
        GamificationAchievementId.HUNDRED_WORKOUTS -> "Workout centurion"
        GamificationAchievementId.FIRST_WEEK_STREAK -> "Consistent week"
        GamificationAchievementId.STREAK_14_DAYS -> "Two weeks straight"
        GamificationAchievementId.STREAK_30_DAYS -> "Month of consistency"
        GamificationAchievementId.STREAK_60_DAYS -> "Two months in rhythm"
        GamificationAchievementId.STREAK_100_DAYS -> "Hundred-day streak"
        GamificationAchievementId.STREAK_180_DAYS -> "Steady half-year"
        GamificationAchievementId.STREAK_365_DAYS -> "Year of consistency"
        GamificationAchievementId.ACTIVE_DAYS_30 -> "30 active days"
        GamificationAchievementId.ACTIVE_DAYS_90 -> "90 active days"
        GamificationAchievementId.ACTIVE_DAYS_180 -> "180 active days"
        GamificationAchievementId.ACTIVE_DAYS_365 -> "365 active days"
        GamificationAchievementId.FIRM_WORKOUT_WEEKS_4 -> "4 solid weeks"
        GamificationAchievementId.FIRM_WORKOUT_WEEKS_12 -> "12 solid weeks"
        GamificationAchievementId.ACTIVE_WEEKS_12 -> "12 active weeks"
        GamificationAchievementId.FIRST_DIET_CHECK_IN -> "First check-in"
        GamificationAchievementId.THIRTY_DIET_CHECK_INS -> "Nutrition consistency"
        GamificationAchievementId.DIET_REGISTERED_DAYS_7 -> "7 logged days"
        GamificationAchievementId.DIET_REGISTERED_DAYS_30 -> "30 logged days"
        GamificationAchievementId.DIET_ADHERENT_DAYS_7 -> "7 on-plan days"
        GamificationAchievementId.DIET_ADHERENT_DAYS_30 -> "30 on-plan days"
        GamificationAchievementId.FIRST_BODY_MEASUREMENT -> "First measurement"
        GamificationAchievementId.BODY_MEASUREMENT_DAYS_7 -> "7 measured days"
        GamificationAchievementId.BODY_MEASUREMENT_DAYS_30 -> "30 measured days"
        GamificationAchievementId.TEN_ACADEMY_REVIEWS -> "Academy apprentice"
        GamificationAchievementId.FIFTY_ACADEMY_REVIEWS -> "Form master"
        GamificationAchievementId.TWO_HUNDRED_ACADEMY_REVIEWS -> "Training scholar"
        GamificationAchievementId.ACADEMY_STUDY_DAYS_14 -> "14 study days"
        GamificationAchievementId.COMPLETE_DAY_1 -> "First complete day"
        GamificationAchievementId.COMPLETE_DAY_7 -> "7 complete days"
        GamificationAchievementId.COMPLETE_DAY_30 -> "30 complete days"
    }

fun GamificationAchievementId.localizedDescription(locale: Locale = AppLocaleHelper.PT_BR): String =
    if (!AppLocaleHelper.isEnglish(locale)) descriptionPtBr else when (this) {
        GamificationAchievementId.FIRST_WORKOUT -> "Complete your first logged workout."
        GamificationAchievementId.TEN_WORKOUTS -> "Complete 10 logged workouts."
        GamificationAchievementId.TWENTY_FIVE_WORKOUTS -> "Complete 25 logged workouts."
        GamificationAchievementId.FIFTY_WORKOUTS -> "Complete 50 logged workouts."
        GamificationAchievementId.HUNDRED_WORKOUTS -> "Complete 100 logged workouts."
        GamificationAchievementId.FIRST_WEEK_STREAK -> "Reach a 7-day active streak (rest days don't break it)."
        GamificationAchievementId.STREAK_14_DAYS -> "Reach a 14-day active streak."
        GamificationAchievementId.STREAK_30_DAYS -> "Reach a 30-day active streak."
        GamificationAchievementId.STREAK_60_DAYS -> "Reach a 60-day active streak."
        GamificationAchievementId.STREAK_100_DAYS -> "Reach a 100-day active streak."
        GamificationAchievementId.STREAK_180_DAYS -> "Reach a 180-day active streak."
        GamificationAchievementId.STREAK_365_DAYS -> "Reach a 365-day active streak."
        GamificationAchievementId.ACTIVE_DAYS_30 -> "Accumulate 30 days with a workout, nutrition log, or study session."
        GamificationAchievementId.ACTIVE_DAYS_90 -> "Accumulate 90 days with a workout, nutrition log, or study session."
        GamificationAchievementId.ACTIVE_DAYS_180 -> "Accumulate 180 days with a workout, nutrition log, or study session."
        GamificationAchievementId.ACTIVE_DAYS_365 -> "Accumulate 365 days with a workout, nutrition log, or study session."
        GamificationAchievementId.FIRM_WORKOUT_WEEKS_4 -> "Complete 4 ISO weeks with at least 3 workouts."
        GamificationAchievementId.FIRM_WORKOUT_WEEKS_12 -> "Complete 12 ISO weeks with at least 3 workouts."
        GamificationAchievementId.ACTIVE_WEEKS_12 -> "Complete 12 ISO weeks with at least 5 active days."
        GamificationAchievementId.FIRST_DIET_CHECK_IN -> "Log your first meal check-in."
        GamificationAchievementId.THIRTY_DIET_CHECK_INS -> "Log 30 meal check-ins."
        GamificationAchievementId.DIET_REGISTERED_DAYS_7 -> "Log meals on 7 different days."
        GamificationAchievementId.DIET_REGISTERED_DAYS_30 -> "Log meals on 30 different days."
        GamificationAchievementId.DIET_ADHERENT_DAYS_7 -> "Complete 7 nutrition days with no off-plan entries."
        GamificationAchievementId.DIET_ADHERENT_DAYS_30 -> "Complete 30 nutrition days with no off-plan entries."
        GamificationAchievementId.FIRST_BODY_MEASUREMENT -> "Log a body weight or waist measurement."
        GamificationAchievementId.BODY_MEASUREMENT_DAYS_7 -> "Log weight or waist on 7 different days."
        GamificationAchievementId.BODY_MEASUREMENT_DAYS_30 -> "Log weight or waist on 30 different days."
        GamificationAchievementId.TEN_ACADEMY_REVIEWS -> "Complete 10 reviews in Gym Academy."
        GamificationAchievementId.FIFTY_ACADEMY_REVIEWS -> "Complete 50 reviews in Gym Academy."
        GamificationAchievementId.TWO_HUNDRED_ACADEMY_REVIEWS -> "Complete 200 reviews in Gym Academy."
        GamificationAchievementId.ACADEMY_STUDY_DAYS_14 -> "Study in Gym Academy on 14 different days."
        GamificationAchievementId.COMPLETE_DAY_1 -> "Log a workout, nutrition, and Academy study on the same day."
        GamificationAchievementId.COMPLETE_DAY_7 -> "Complete 7 days with workout, nutrition, and Academy."
        GamificationAchievementId.COMPLETE_DAY_30 -> "Complete 30 days with workout, nutrition, and Academy."
    }

fun GamificationAchievement.localizedTitle(locale: Locale = AppLocaleHelper.PT_BR): String =
    id.localizedTitle(locale)

fun GamificationAchievement.localizedDescription(locale: Locale = AppLocaleHelper.PT_BR): String =
    id.localizedDescription(locale)
