package com.gymslut.app.feature.gamification

import androidx.annotation.StringRes
import com.gymslut.app.R
import com.gymslut.app.core.gamification.GamificationAchievement
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationAchievementId
import com.gymslut.app.core.gamification.GamificationDomain
import com.gymslut.app.core.gamification.GamificationRankTier
import com.gymslut.app.core.gamification.GamificationSnapshot
import com.gymslut.app.core.locale.AppLocaleHelper
import java.util.Locale

/**
 * Resumo compacto exibido no card opcional da aba Hoje.
 */
data class GamificationTodayCardState(
    val level: Int,
    val totalXp: Long,
    val xpIntoLevel: Long,
    val xpRequiredForNextLevel: Long,
    val progressFraction: Float,
    val currentStreakDays: Int,
    val rankTierLabel: String = "",
    val rankTier: GamificationRankTier? = null
)

enum class AchievementStatusFilter(
    val labelPtBr: String,
    @StringRes val labelRes: Int
) {
    ALL("Todas", R.string.gamification_filter_status_all),
    IN_PROGRESS("Em progresso", R.string.gamification_filter_status_in_progress),
    UNLOCKED("Desbloqueadas", R.string.gamification_filter_status_unlocked)
}

@StringRes
internal fun GamificationDomain.labelRes(): Int = when (this) {
    GamificationDomain.WORKOUT -> R.string.gamification_domain_workout
    GamificationDomain.DIET -> R.string.gamification_domain_diet
    GamificationDomain.BODY_MEASUREMENT -> R.string.gamification_domain_body_measurement
    GamificationDomain.ACADEMY -> R.string.gamification_domain_academy
}

@StringRes
internal fun GamificationRankTier.labelRes(): Int = when (this) {
    GamificationRankTier.BEGINNER -> R.string.gamification_rank_beginner
    GamificationRankTier.CONSISTENT -> R.string.gamification_rank_consistent
    GamificationRankTier.DISCIPLINED -> R.string.gamification_rank_disciplined
    GamificationRankTier.VETERAN -> R.string.gamification_rank_veteran
    GamificationRankTier.REFERENCE -> R.string.gamification_rank_reference
    GamificationRankTier.LEGEND -> R.string.gamification_rank_legend
}

@StringRes
internal fun GamificationAchievementCategory.labelRes(): Int = when (this) {
    GamificationAchievementCategory.CONSISTENCY -> R.string.gamification_category_consistency
    GamificationAchievementCategory.WORKOUT -> R.string.gamification_category_workout
    GamificationAchievementCategory.DIET -> R.string.gamification_category_diet
    GamificationAchievementCategory.BODY_MEASUREMENT -> R.string.gamification_category_body_measurement
    GamificationAchievementCategory.ACADEMY -> R.string.gamification_category_academy
    GamificationAchievementCategory.MULTI_DOMAIN -> R.string.gamification_category_multi_domain
}

@StringRes
internal fun GamificationAchievementId.titleRes(): Int = when (this) {
    GamificationAchievementId.FIRST_WORKOUT -> R.string.achievement_first_workout_title
    GamificationAchievementId.TEN_WORKOUTS -> R.string.achievement_ten_workouts_title
    GamificationAchievementId.TWENTY_FIVE_WORKOUTS -> R.string.achievement_twenty_five_workouts_title
    GamificationAchievementId.FIFTY_WORKOUTS -> R.string.achievement_fifty_workouts_title
    GamificationAchievementId.HUNDRED_WORKOUTS -> R.string.achievement_hundred_workouts_title
    GamificationAchievementId.FIRST_WEEK_STREAK -> R.string.achievement_first_week_streak_title
    GamificationAchievementId.STREAK_14_DAYS -> R.string.achievement_streak_14_days_title
    GamificationAchievementId.STREAK_30_DAYS -> R.string.achievement_streak_30_days_title
    GamificationAchievementId.STREAK_60_DAYS -> R.string.achievement_streak_60_days_title
    GamificationAchievementId.STREAK_100_DAYS -> R.string.achievement_streak_100_days_title
    GamificationAchievementId.STREAK_180_DAYS -> R.string.achievement_streak_180_days_title
    GamificationAchievementId.STREAK_365_DAYS -> R.string.achievement_streak_365_days_title
    GamificationAchievementId.ACTIVE_DAYS_30 -> R.string.achievement_active_days_30_title
    GamificationAchievementId.ACTIVE_DAYS_90 -> R.string.achievement_active_days_90_title
    GamificationAchievementId.ACTIVE_DAYS_180 -> R.string.achievement_active_days_180_title
    GamificationAchievementId.ACTIVE_DAYS_365 -> R.string.achievement_active_days_365_title
    GamificationAchievementId.FIRM_WORKOUT_WEEKS_4 -> R.string.achievement_firm_workout_weeks_4_title
    GamificationAchievementId.FIRM_WORKOUT_WEEKS_12 -> R.string.achievement_firm_workout_weeks_12_title
    GamificationAchievementId.ACTIVE_WEEKS_12 -> R.string.achievement_active_weeks_12_title
    GamificationAchievementId.FIRST_DIET_CHECK_IN -> R.string.achievement_first_diet_check_in_title
    GamificationAchievementId.THIRTY_DIET_CHECK_INS -> R.string.achievement_thirty_diet_check_ins_title
    GamificationAchievementId.DIET_REGISTERED_DAYS_7 -> R.string.achievement_diet_registered_days_7_title
    GamificationAchievementId.DIET_REGISTERED_DAYS_30 -> R.string.achievement_diet_registered_days_30_title
    GamificationAchievementId.DIET_ADHERENT_DAYS_7 -> R.string.achievement_diet_adherent_days_7_title
    GamificationAchievementId.DIET_ADHERENT_DAYS_30 -> R.string.achievement_diet_adherent_days_30_title
    GamificationAchievementId.FIRST_BODY_MEASUREMENT -> R.string.achievement_first_body_measurement_title
    GamificationAchievementId.BODY_MEASUREMENT_DAYS_7 -> R.string.achievement_body_measurement_days_7_title
    GamificationAchievementId.BODY_MEASUREMENT_DAYS_30 -> R.string.achievement_body_measurement_days_30_title
    GamificationAchievementId.TEN_ACADEMY_REVIEWS -> R.string.achievement_ten_academy_reviews_title
    GamificationAchievementId.FIFTY_ACADEMY_REVIEWS -> R.string.achievement_fifty_academy_reviews_title
    GamificationAchievementId.TWO_HUNDRED_ACADEMY_REVIEWS -> R.string.achievement_two_hundred_academy_reviews_title
    GamificationAchievementId.ACADEMY_STUDY_DAYS_14 -> R.string.achievement_academy_study_days_14_title
    GamificationAchievementId.COMPLETE_DAY_1 -> R.string.achievement_complete_day_1_title
    GamificationAchievementId.COMPLETE_DAY_7 -> R.string.achievement_complete_day_7_title
    GamificationAchievementId.COMPLETE_DAY_30 -> R.string.achievement_complete_day_30_title
}

@StringRes
internal fun GamificationAchievementId.descriptionRes(): Int = when (this) {
    GamificationAchievementId.FIRST_WORKOUT -> R.string.achievement_first_workout_desc
    GamificationAchievementId.TEN_WORKOUTS -> R.string.achievement_ten_workouts_desc
    GamificationAchievementId.TWENTY_FIVE_WORKOUTS -> R.string.achievement_twenty_five_workouts_desc
    GamificationAchievementId.FIFTY_WORKOUTS -> R.string.achievement_fifty_workouts_desc
    GamificationAchievementId.HUNDRED_WORKOUTS -> R.string.achievement_hundred_workouts_desc
    GamificationAchievementId.FIRST_WEEK_STREAK -> R.string.achievement_first_week_streak_desc
    GamificationAchievementId.STREAK_14_DAYS -> R.string.achievement_streak_14_days_desc
    GamificationAchievementId.STREAK_30_DAYS -> R.string.achievement_streak_30_days_desc
    GamificationAchievementId.STREAK_60_DAYS -> R.string.achievement_streak_60_days_desc
    GamificationAchievementId.STREAK_100_DAYS -> R.string.achievement_streak_100_days_desc
    GamificationAchievementId.STREAK_180_DAYS -> R.string.achievement_streak_180_days_desc
    GamificationAchievementId.STREAK_365_DAYS -> R.string.achievement_streak_365_days_desc
    GamificationAchievementId.ACTIVE_DAYS_30 -> R.string.achievement_active_days_30_desc
    GamificationAchievementId.ACTIVE_DAYS_90 -> R.string.achievement_active_days_90_desc
    GamificationAchievementId.ACTIVE_DAYS_180 -> R.string.achievement_active_days_180_desc
    GamificationAchievementId.ACTIVE_DAYS_365 -> R.string.achievement_active_days_365_desc
    GamificationAchievementId.FIRM_WORKOUT_WEEKS_4 -> R.string.achievement_firm_workout_weeks_4_desc
    GamificationAchievementId.FIRM_WORKOUT_WEEKS_12 -> R.string.achievement_firm_workout_weeks_12_desc
    GamificationAchievementId.ACTIVE_WEEKS_12 -> R.string.achievement_active_weeks_12_desc
    GamificationAchievementId.FIRST_DIET_CHECK_IN -> R.string.achievement_first_diet_check_in_desc
    GamificationAchievementId.THIRTY_DIET_CHECK_INS -> R.string.achievement_thirty_diet_check_ins_desc
    GamificationAchievementId.DIET_REGISTERED_DAYS_7 -> R.string.achievement_diet_registered_days_7_desc
    GamificationAchievementId.DIET_REGISTERED_DAYS_30 -> R.string.achievement_diet_registered_days_30_desc
    GamificationAchievementId.DIET_ADHERENT_DAYS_7 -> R.string.achievement_diet_adherent_days_7_desc
    GamificationAchievementId.DIET_ADHERENT_DAYS_30 -> R.string.achievement_diet_adherent_days_30_desc
    GamificationAchievementId.FIRST_BODY_MEASUREMENT -> R.string.achievement_first_body_measurement_desc
    GamificationAchievementId.BODY_MEASUREMENT_DAYS_7 -> R.string.achievement_body_measurement_days_7_desc
    GamificationAchievementId.BODY_MEASUREMENT_DAYS_30 -> R.string.achievement_body_measurement_days_30_desc
    GamificationAchievementId.TEN_ACADEMY_REVIEWS -> R.string.achievement_ten_academy_reviews_desc
    GamificationAchievementId.FIFTY_ACADEMY_REVIEWS -> R.string.achievement_fifty_academy_reviews_desc
    GamificationAchievementId.TWO_HUNDRED_ACADEMY_REVIEWS -> R.string.achievement_two_hundred_academy_reviews_desc
    GamificationAchievementId.ACADEMY_STUDY_DAYS_14 -> R.string.achievement_academy_study_days_14_desc
    GamificationAchievementId.COMPLETE_DAY_1 -> R.string.achievement_complete_day_1_desc
    GamificationAchievementId.COMPLETE_DAY_7 -> R.string.achievement_complete_day_7_desc
    GamificationAchievementId.COMPLETE_DAY_30 -> R.string.achievement_complete_day_30_desc
}

data class AchievementCategoryGroup(
    val category: GamificationAchievementCategory,
    val achievements: List<GamificationAchievement>,
    val unlockedCount: Int,
    val totalCount: Int
)

object GamificationAchievementFilter {

    fun filter(
        achievements: List<GamificationAchievement>,
        statusFilter: AchievementStatusFilter,
        categoryFilter: GamificationAchievementCategory?
    ): List<GamificationAchievement> = achievements.filter { achievement ->
        val matchesStatus = when (statusFilter) {
            AchievementStatusFilter.ALL -> true
            AchievementStatusFilter.IN_PROGRESS -> !achievement.unlocked
            AchievementStatusFilter.UNLOCKED -> achievement.unlocked
        }
        val matchesCategory = categoryFilter == null || achievement.category == categoryFilter
        matchesStatus && matchesCategory
    }

    fun groupByCategory(
        achievements: List<GamificationAchievement>
    ): List<AchievementCategoryGroup> {
        val byCategory = achievements.groupBy { it.category }
        return GamificationAchievementCategory.entries.mapNotNull { category ->
            val items = byCategory[category].orEmpty()
            if (items.isEmpty()) {
                null
            } else {
                AchievementCategoryGroup(
                    category = category,
                    achievements = items,
                    unlockedCount = items.count { it.unlocked },
                    totalCount = items.size
                )
            }
        }
    }
}

object GamificationSummaryFormatter {

    fun toTodayCardState(snapshot: GamificationSnapshot): GamificationTodayCardState =
        GamificationTodayCardState(
            level = snapshot.levelProgress.level,
            totalXp = snapshot.totalXp,
            xpIntoLevel = snapshot.levelProgress.xpIntoLevel,
            xpRequiredForNextLevel = snapshot.levelProgress.xpRequiredForNextLevel,
            progressFraction = snapshot.levelProgress.progressFraction,
            currentStreakDays = snapshot.streak.currentDays,
            rankTierLabel = snapshot.levelProgress.rankTier.labelPtBr,
            rankTier = snapshot.levelProgress.rankTier
        )

    fun formatLevelTitle(
        level: Int,
        rankTierLabel: String,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String {
        val levelText = if (AppLocaleHelper.isEnglish(locale)) "Level $level" else "Nível $level" // i18n-ignore: JVM PT-BR formatter fallback
        return if (rankTierLabel.isBlank()) {
            levelText
        } else {
            "$levelText • $rankTierLabel"
        }
    }

    fun formatStreakLabel(
        days: Int,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String = if (AppLocaleHelper.isEnglish(locale)) {
        when {
            days <= 0 -> "No streak"
            else -> "$days day streak"
        }
    } else {
        when {
            days <= 0 -> "Sem sequência" // i18n-ignore: JVM PT-BR formatter fallback
            days == 1 -> "1 dia seguido"
            else -> "$days dias seguidos"
        }
    }

    fun formatLevelXpSubtitle(
        state: GamificationTodayCardState,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String = if (state.xpRequiredForNextLevel <= 0L) {
        if (AppLocaleHelper.isEnglish(locale)) {
            "${state.totalXp} XP • max level"
        } else {
            "${state.totalXp} XP • nível máximo" // i18n-ignore: JVM PT-BR formatter fallback
        }
    } else {
        "${state.xpIntoLevel}/${state.xpRequiredForNextLevel} XP • ${formatStreakLabel(state.currentStreakDays, locale)}"
    }

    fun formatWeekStreakSummary(
        current: Int,
        best: Int,
        total: Int,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String = if (AppLocaleHelper.isEnglish(locale)) {
        "Current $current • Best $best • Total $total"
    } else {
        "Atual $current • Recorde $best • Total $total"
    }

    fun formatDietDaysSummary(
        registeredDays: Int,
        adherentDays: Int,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String = if (AppLocaleHelper.isEnglish(locale)) {
        "$registeredDays logged • $adherentDays on plan"
    } else {
        "$registeredDays reg. • $adherentDays ader."
    }

    fun nextRankTier(level: Int): GamificationRankTier? =
        GamificationRankTier.entries.firstOrNull { it.minLevel > level }

    fun unlockedPercentage(unlockedCount: Int, totalCount: Int): Int =
        if (totalCount <= 0) {
            0
        } else {
            ((unlockedCount.coerceIn(0, totalCount) * 100.0) / totalCount.toDouble()).toInt()
        }
}
