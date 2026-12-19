package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AcademyIntervalFormatterAndStatsTest {

    @Test
    fun intervalFormatter_formatsSubMinuteMinutesHoursDaysMonthsYearsAndPercentagesInPtBr() {
        assertEquals("< 1 min", AcademyIntervalFormatter.formatDurationMillis(0L))
        assertEquals("< 1 min", AcademyIntervalFormatter.formatDurationMillis(30_000L))
        assertEquals("1 min", AcademyIntervalFormatter.formatDurationMillis(60_000L))
        assertEquals("10 min", AcademyIntervalFormatter.formatDurationMillis(600_000L))
        assertEquals("1 h", AcademyIntervalFormatter.formatDurationMillis(3_600_000L))
        assertEquals("6 h", AcademyIntervalFormatter.formatDurationMillis(6 * 3_600_000L))
        assertEquals("1 dia", AcademyIntervalFormatter.formatDurationMillis(86_400_000L))
        assertEquals("4 dias", AcademyIntervalFormatter.formatDays(4))
        assertEquals("1 mês", AcademyIntervalFormatter.formatDays(30))
        assertEquals("3 meses", AcademyIntervalFormatter.formatDays(90))
        assertEquals("1 ano", AcademyIntervalFormatter.formatDays(360))
        assertEquals("1 ano", AcademyIntervalFormatter.formatDays(365))
        assertEquals("1,5 anos", AcademyIntervalFormatter.formatDays(548))
        assertEquals("2 anos", AcademyIntervalFormatter.formatDays(730))

        val prediction = FsrsIntervalPrediction(
            rating = AcademyRating.GOOD,
            nextState = AcademyCardState.LEARNING,
            scheduledDays = 10.0 / 1440.0,
            scheduledMillis = 600_000L,
            nextDueEpochMs = 1_600_000L
        )
        assertEquals("10 min", AcademyIntervalFormatter.formatPrediction(prediction))

        assertEquals("90%", AcademyIntervalFormatter.formatPercentage(0.90))
        assertEquals("0%", AcademyIntervalFormatter.formatPercentage(-0.5))
        assertEquals("100%", AcademyIntervalFormatter.formatPercentage(1.5))
    }

    @Test
    fun statsCalculator_separatesDesiredRetentionFromObservedAccuracyAndComputesCategoryProgress() {
        val now = 1_700_000_000_000L
        val cards = listOf(
            AcademyCardEntity(1L, "eq:1", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = now - 1_000L, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(2L, "eq:2", AcademyCardSourceType.EQUIPMENT, 2L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.LEARNING, dueEpochMs = now + 5_000L, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(3L, "ex:1", AcademyCardSourceType.EXERCISE, 10L, AcademyCardCategory.EXERCISE, AcademyCardStatus.ACTIVE, AcademyCardState.NEW, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(4L, "ex:2", AcademyCardSourceType.EXERCISE, 11L, AcademyCardCategory.EXERCISE, AcademyCardStatus.ARCHIVED, AcademyCardState.REVIEW, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        )
        val queue = AcademyDailyQueue(
            dueCards = listOf(cards[0]),
            newCards = listOf(cards[2]),
            dailyNewLimit = 5,
            newReviewedToday = 1,
            remainingNewQuota = 4
        )

        // Zero review logs -> observedAccuracy is null, desiredRetention remains 0.90
        val emptyLogsStats = AcademyStatsCalculator.calculate(
            activeCards = cards,
            reviewLogs = emptyList(),
            queue = queue,
            desiredRetention = 0.90,
            nowEpochMs = now
        )
        assertEquals(3, emptyLogsStats.totalActiveCards)
        assertEquals(1, emptyLogsStats.dueCount)
        assertEquals(1, emptyLogsStats.newAvailableToday)
        assertEquals(2, emptyLogsStats.totalStudyTodayCount)
        assertEquals(1, emptyLogsStats.learnedCount)
        assertEquals(1, emptyLogsStats.learningCount)
        assertEquals(1, emptyLogsStats.newTotalCount)
        assertEquals(0.90, emptyLogsStats.desiredRetention, 1e-6)
        assertNull(emptyLogsStats.observedAccuracy)
        assertEquals(0, emptyLogsStats.totalReviewCount)
        assertEquals(2, emptyLogsStats.categoryProgress.size)
        assertEquals("Aparelhos", emptyLogsStats.categoryProgress[0].labelPtBr)
        assertEquals(0.5f, emptyLogsStats.categoryProgress[0].progressFraction, 1e-4f)
        assertEquals(0, emptyLogsStats.categoryProgress[0].newCount)
        assertEquals("Exercícios", emptyLogsStats.categoryProgress[1].labelPtBr)
        assertEquals(1, emptyLogsStats.categoryProgress[1].newCount)

        // With 4 logs (3 passed, 1 AGAIN) -> observedAccuracy is 0.75 while desiredRetention is 0.90
        val logs = listOf(
            log(1L, AcademyRating.GOOD),
            log(2L, AcademyRating.EASY),
            log(3L, AcademyRating.HARD),
            log(4L, AcademyRating.AGAIN)
        )
        val withLogsStats = AcademyStatsCalculator.calculate(
            activeCards = cards,
            reviewLogs = logs,
            queue = queue,
            desiredRetention = 0.90,
            nowEpochMs = now
        )
        assertEquals(0.90, withLogsStats.desiredRetention, 1e-6)
        assertEquals(0.75, withLogsStats.observedAccuracy!!, 1e-6)
        assertEquals(4, withLogsStats.totalReviewCount)
        assertEquals(3, withLogsStats.passedReviewCount)
    }

    @Test
    fun statsCalculator_reportsAll6CategoriesSeparatelyInCanonicalOrder() {
        val now = 1_700_000_000_000L
        val cards = listOf(
            AcademyCardEntity(1L, "equipment:1:equipment", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = now + 10_000L, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(2L, "exercise:1:exercise", AcademyCardSourceType.EXERCISE, 1L, AcademyCardCategory.EXERCISE, AcademyCardStatus.ACTIVE, AcademyCardState.NEW, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(3L, "muscle_group:1:muscle_group", AcademyCardSourceType.MUSCLE_GROUP, 1L, AcademyCardCategory.MUSCLE_GROUP, AcademyCardStatus.ACTIVE, AcademyCardState.LEARNING, dueEpochMs = now - 1_000L, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(4L, "accessory:halteres", AcademyCardSourceType.EQUIPMENT, 2L, AcademyCardCategory.ACCESSORY, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = now - 500L, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(5L, "anatomy:CHEST", AcademyCardSourceType.ANATOMY, null, AcademyCardCategory.ANATOMY, AcademyCardStatus.ACTIVE, AcademyCardState.NEW, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now),
            AcademyCardEntity(6L, "term:serie", AcademyCardSourceType.TERMINOLOGY, null, AcademyCardCategory.TERMINOLOGY, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = now + 5_000L, createdAtEpochMs = now, updatedAtEpochMs = now)
        )
        val stats = AcademyStatsCalculator.calculate(
            activeCards = cards,
            reviewLogs = emptyList(),
            queue = AcademyDailyQueue(dueCards = listOf(cards[2], cards[3]), newCards = listOf(cards[1], cards[4])),
            desiredRetention = 0.90,
            nowEpochMs = now
        )

        assertEquals(6, stats.categoryProgress.size)
        assertEquals(
            listOf("Aparelhos", "Exercícios", "Grupos Musculares", "Acessórios", "Anatomia", "Terminologia"),
            stats.categoryProgress.map { it.labelPtBr }
        )
        assertEquals(1, stats.categoryProgress[3].learnedCount)
        assertEquals(1, stats.categoryProgress[3].dueCount)
        assertEquals(1, stats.categoryProgress[4].newCount)
        assertEquals(1, stats.categoryProgress[5].learnedCount)
    }

    private fun log(id: Long, rating: AcademyRating) = AcademyReviewLogEntity(
        id = id,
        cardId = 1L,
        requestKey = "k-$id",
        rating = rating,
        reviewedAtEpochMs = 1_700_000_000_000L + id,
        previousState = AcademyCardState.REVIEW,
        nextState = AcademyCardState.REVIEW,
        previousIntervalDays = 1.0,
        nextIntervalDays = 4.0,
        stabilityBefore = 2.0,
        stabilityAfter = 5.0,
        difficultyBefore = 5.0,
        difficultyAfter = 4.8,
        elapsedDays = 1.0,
        scheduledDays = 4.0,
        desiredRetention = 0.90
    )
}
