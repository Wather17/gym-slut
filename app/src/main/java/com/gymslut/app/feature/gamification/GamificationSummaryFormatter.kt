package com.gymslut.app.feature.gamification

import com.gymslut.app.core.gamification.GamificationAchievement
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationSnapshot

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
    val rankTierLabel: String = ""
)

enum class AchievementStatusFilter(val labelPtBr: String) {
    ALL("Todas"),
    IN_PROGRESS("Em progresso"),
    UNLOCKED("Desbloqueadas")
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
            rankTierLabel = snapshot.levelProgress.rankTier.labelPtBr
        )

    fun formatLevelTitle(level: Int, rankTierLabel: String): String =
        if (rankTierLabel.isBlank()) {
            "Nível $level"
        } else {
            "Nível $level • $rankTierLabel"
        }

    fun formatStreakLabel(days: Int): String = when {
        days <= 0 -> "Sem sequência"
        days == 1 -> "1 dia seguido"
        else -> "$days dias seguidos"
    }

    fun formatLevelXpSubtitle(state: GamificationTodayCardState): String =
        if (state.xpRequiredForNextLevel <= 0L) {
            "${state.totalXp} XP • nível máximo"
        } else {
            "${state.xpIntoLevel}/${state.xpRequiredForNextLevel} XP • ${formatStreakLabel(state.currentStreakDays)}"
        }

    fun formatWeekStreakSummary(current: Int, best: Int, total: Int): String =
        "Atual $current • Recorde $best • Total $total"

    fun formatDietDaysSummary(registeredDays: Int, adherentDays: Int): String =
        "$registeredDays reg. • $adherentDays ader."
}
