package com.gymslut.app.feature.gamification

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
    val currentStreakDays: Int
)

object GamificationSummaryFormatter {

    fun toTodayCardState(snapshot: GamificationSnapshot): GamificationTodayCardState =
        GamificationTodayCardState(
            level = snapshot.levelProgress.level,
            totalXp = snapshot.totalXp,
            xpIntoLevel = snapshot.levelProgress.xpIntoLevel,
            xpRequiredForNextLevel = snapshot.levelProgress.xpRequiredForNextLevel,
            progressFraction = snapshot.levelProgress.progressFraction,
            currentStreakDays = snapshot.streak.currentDays
        )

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
}
