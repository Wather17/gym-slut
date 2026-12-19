package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity

/**
 * Progresso factual por categoria na Gym Academy.
 */
data class AcademyCategoryProgress(
    val category: AcademyCardCategory,
    val labelPtBr: String,
    val totalCount: Int,
    val learnedCount: Int,
    val learningCount: Int,
    val dueCount: Int
) {
    val newCount: Int
        get() = (totalCount - learnedCount - learningCount).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (totalCount == 0) 0f else (learnedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

/**
 * Métricas factuais do painel da Gym Academy.
 *
 * Distingue explicitamente [desiredRetention] (meta configurada do FSRS-6) de
 * [observedAccuracy] (taxa de acerto observada nas revisões registradas), sem gamificação.
 */
data class AcademyDashboardStats(
    val totalActiveCards: Int = 0,
    val dueCount: Int = 0,
    val newAvailableToday: Int = 0,
    val newReviewedToday: Int = 0,
    val dailyNewLimit: Int = AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT,
    val learnedCount: Int = 0,
    val learningCount: Int = 0,
    val newTotalCount: Int = 0,
    val desiredRetention: Double = AcademyPreferences.DEFAULT_DESIRED_RETENTION,
    val observedAccuracy: Double? = null,
    val totalReviewCount: Int = 0,
    val passedReviewCount: Int = 0,
    val categoryProgress: List<AcademyCategoryProgress> = emptyList()
) {
    val totalStudyTodayCount: Int
        get() = dueCount + newAvailableToday

    companion object {
        val EMPTY = AcademyDashboardStats()
    }
}

/**
 * Calculador puro das estatísticas factuais exibidas no Dashboard da Gym Academy.
 */
object AcademyStatsCalculator {

    private val DISPLAY_ORDER = listOf(
        AcademyCardCategory.EQUIPMENT,
        AcademyCardCategory.EXERCISE,
        AcademyCardCategory.MUSCLE_GROUP,
        AcademyCardCategory.ACCESSORY,
        AcademyCardCategory.ANATOMY,
        AcademyCardCategory.TERMINOLOGY
    )

    fun calculate(
        activeCards: List<AcademyCardEntity>,
        reviewLogs: List<AcademyReviewLogEntity>,
        queue: AcademyDailyQueue,
        desiredRetention: Double,
        nowEpochMs: Long
    ): AcademyDashboardStats {
        val eligibleActive = activeCards.filter { it.status == AcademyCardStatus.ACTIVE }

        val learnedCount = eligibleActive.count { it.state == AcademyCardState.REVIEW }
        val learningCount = eligibleActive.count {
            it.state == AcademyCardState.LEARNING || it.state == AcademyCardState.RELEARNING
        }
        val newTotalCount = eligibleActive.count { it.state == AcademyCardState.NEW }

        val totalReviewCount = reviewLogs.size
        val passedReviewCount = reviewLogs.count { it.rating != AcademyRating.AGAIN }
        val observedAccuracy = if (totalReviewCount == 0) {
            null
        } else {
            passedReviewCount.toDouble() / totalReviewCount.toDouble()
        }

        val cardsByCategory = eligibleActive.groupBy { it.category }
        val categoryProgress = DISPLAY_ORDER.mapNotNull { category ->
            val items = cardsByCategory[category].orEmpty()
            if (items.isEmpty()) return@mapNotNull null
            AcademyCategoryProgress(
                category = category,
                labelPtBr = AcademyFallbackPromptBuilder.categoryLabelPtBr(category),
                totalCount = items.size,
                learnedCount = items.count { it.state == AcademyCardState.REVIEW },
                learningCount = items.count {
                    it.state == AcademyCardState.LEARNING || it.state == AcademyCardState.RELEARNING
                },
                dueCount = items.count { it.state != AcademyCardState.NEW && it.dueEpochMs <= nowEpochMs }
            )
        }

        return AcademyDashboardStats(
            totalActiveCards = eligibleActive.size,
            dueCount = queue.dueCards.size,
            newAvailableToday = queue.newCards.size,
            newReviewedToday = queue.newReviewedToday,
            dailyNewLimit = queue.dailyNewLimit,
            learnedCount = learnedCount,
            learningCount = learningCount,
            newTotalCount = newTotalCount,
            desiredRetention = desiredRetention,
            observedAccuracy = observedAccuracy,
            totalReviewCount = totalReviewCount,
            passedReviewCount = passedReviewCount,
            categoryProgress = categoryProgress
        )
    }
}
