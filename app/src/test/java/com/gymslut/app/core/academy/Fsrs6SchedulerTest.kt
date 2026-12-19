package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.academy.fsrs.FsrsCardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.exp
import kotlin.math.pow

class Fsrs6SchedulerTest {

    private val scheduler = Fsrs6Scheduler()
    private val baseTimeMs = 1_700_000_000_000L

    @Test
    fun newCard_initialStabilityAndDifficultyMatchFsrs6ReferenceForAllRatings() {
        val newCard = FsrsCardSnapshot(dueEpochMs = baseTimeMs)

        val again = scheduler.review(newCard, AcademyRating.AGAIN, baseTimeMs)
        val hard = scheduler.review(newCard, AcademyRating.HARD, baseTimeMs)
        val good = scheduler.review(newCard, AcademyRating.GOOD, baseTimeMs)
        val easy = scheduler.review(newCard, AcademyRating.EASY, baseTimeMs)

        // S_0(G) = w[G - 1]
        assertEquals(0.212, again.stabilityAfter, TOLERANCE)
        assertEquals(1.2931, hard.stabilityAfter, TOLERANCE)
        assertEquals(2.3065, good.stabilityAfter, TOLERANCE)
        assertEquals(8.2956, easy.stabilityAfter, TOLERANCE)

        // D_0(G) = clamp(w[4] - exp(w[5] * (G - 1)) + 1, 1, 10)
        assertEquals(6.4133, again.difficultyAfter, TOLERANCE)
        assertEquals(6.4133 - exp(0.8334) + 1.0, hard.difficultyAfter, TOLERANCE)
        assertEquals(6.4133 - exp(0.8334 * 2.0) + 1.0, good.difficultyAfter, TOLERANCE)
        assertEquals(1.0, easy.difficultyAfter, TOLERANCE)

        // State transitions & intraday steps
        assertEquals(AcademyCardState.LEARNING, again.nextState)
        assertEquals(Fsrs6Scheduler.LEARNING_STEP_AGAIN_MS, again.scheduledMillis)
        assertEquals(AcademyCardState.LEARNING, hard.nextState)
        assertEquals(Fsrs6Scheduler.LEARNING_STEP_HARD_NEW_MS, hard.scheduledMillis)
        assertEquals(AcademyCardState.LEARNING, good.nextState)
        assertEquals(Fsrs6Scheduler.LEARNING_STEP_GOOD_MS, good.scheduledMillis)

        // Easy graduates directly to REVIEW with round(8.2956) = 8 days at DR=0.90
        assertEquals(AcademyCardState.REVIEW, easy.nextState)
        assertEquals(8.0, easy.scheduledDays, TOLERANCE)
        assertEquals(8L * Fsrs6Scheduler.MILLIS_PER_DAY, easy.scheduledMillis)

        assertEquals(1, good.updatedCard.reps)
        assertEquals(0, good.updatedCard.lapses)
        assertEquals(0.0, good.elapsedDays, TOLERANCE)
        assertEquals(Fsrs6Parameters.SCHEDULER_VERSION, good.schedulerVersion)
        assertEquals(Fsrs6Parameters.DEFAULT_PARAMETERS_JSON, good.parametersJson)
    }

    @Test
    fun learningCard_sameDayShortTermStabilityAndGraduationMatchFsrs6Reference() {
        val newCard = FsrsCardSnapshot(dueEpochMs = baseTimeMs)
        val firstGood = scheduler.review(newCard, AcademyRating.GOOD, baseTimeMs)
        assertEquals(AcademyCardState.LEARNING, firstGood.nextState)

        val tenMinutesLater = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_MINUTE
        val secondGood = scheduler.review(firstGood.updatedCard, AcademyRating.GOOD, tenMinutesLater)
        val secondAgain = scheduler.review(firstGood.updatedCard, AcademyRating.AGAIN, tenMinutesLater)
        val secondHard = scheduler.review(firstGood.updatedCard, AcademyRating.HARD, tenMinutesLater)
        val secondEasy = scheduler.review(firstGood.updatedCard, AcademyRating.EASY, tenMinutesLater)

        val s0 = firstGood.stabilityAfter
        val expectedSincGood = (exp(0.5425 * (3 - 3 + 0.0912)) * s0.pow(-0.0658)).coerceAtLeast(1.0)
        assertEquals(s0 * expectedSincGood, secondGood.stabilityAfter, TOLERANCE)
        assertEquals(AcademyCardState.REVIEW, secondGood.nextState)
        assertEquals(2.0, secondGood.scheduledDays, TOLERANCE)

        val expectedSincAgain = exp(0.5425 * (1 - 3 + 0.0912)) * s0.pow(-0.0658)
        assertEquals(s0 * expectedSincAgain, secondAgain.stabilityAfter, TOLERANCE)
        assertEquals(AcademyCardState.LEARNING, secondAgain.nextState)
        assertEquals(Fsrs6Scheduler.LEARNING_STEP_AGAIN_MS, secondAgain.scheduledMillis)

        assertEquals(AcademyCardState.LEARNING, secondHard.nextState)
        assertEquals(Fsrs6Scheduler.LEARNING_STEP_GOOD_MS, secondHard.scheduledMillis)

        assertEquals(AcademyCardState.REVIEW, secondEasy.nextState)
        assertTrue(secondEasy.stabilityAfter > secondGood.stabilityAfter)
        assertTrue(secondEasy.scheduledDays >= secondGood.scheduledDays)
    }

    @Test
    fun reviewCard_recallAndOverdueSpacingMatchFsrs6Reference() {
        val reviewCard = FsrsCardSnapshot(
            state = AcademyCardState.REVIEW,
            stability = 10.0,
            difficulty = 5.0,
            reps = 3,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_DAY
        )

        val onTimeMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_DAY
        val rOnTime = scheduler.retrievability(reviewCard, onTimeMs)
        // At elapsed == stability, FSRS-6 forgetting curve guarantees R == 0.90
        assertEquals(0.90, rOnTime, TOLERANCE)

        val hard = scheduler.review(reviewCard, AcademyRating.HARD, onTimeMs)
        val good = scheduler.review(reviewCard, AcademyRating.GOOD, onTimeMs)
        val easy = scheduler.review(reviewCard, AcademyRating.EASY, onTimeMs)

        val w = Fsrs6Parameters.DEFAULT_WEIGHTS
        val baseGrowth = exp(w[8]) * (11.0 - 5.0) * 10.0.pow(-w[9]) * (exp((1.0 - rOnTime) * w[10]) - 1.0)
        assertEquals(10.0 * (1.0 + baseGrowth * w[15]), hard.stabilityAfter, TOLERANCE)
        assertEquals(10.0 * (1.0 + baseGrowth), good.stabilityAfter, TOLERANCE)
        assertEquals(10.0 * (1.0 + baseGrowth * w[16]), easy.stabilityAfter, TOLERANCE)

        assertTrue(hard.scheduledDays < good.scheduledDays)
        assertTrue(good.scheduledDays < easy.scheduledDays)
        assertEquals(10.0, good.previousIntervalDays, TOLERANCE)
        assertEquals(10.0, good.elapsedDays, TOLERANCE)

        // Overdue review (20 days elapsed instead of 10) yields lower R and larger stability jump on GOOD
        val overdueMs = baseTimeMs + 20L * Fsrs6Scheduler.MILLIS_PER_DAY
        val rOverdue = scheduler.retrievability(reviewCard, overdueMs)
        assertTrue(rOverdue < rOnTime)
        val overdueGood = scheduler.review(reviewCard, AcademyRating.GOOD, overdueMs)
        assertTrue(overdueGood.stabilityAfter > good.stabilityAfter)
        assertTrue(overdueGood.scheduledDays > good.scheduledDays)
    }

    @Test
    fun reviewCard_lapseTransitionsToRelearningAndThenGraduates() {
        val reviewCard = FsrsCardSnapshot(
            state = AcademyCardState.REVIEW,
            stability = 15.0,
            difficulty = 5.5,
            reps = 4,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 15L * Fsrs6Scheduler.MILLIS_PER_DAY
        )

        val lapseTimeMs = baseTimeMs + 15L * Fsrs6Scheduler.MILLIS_PER_DAY
        val lapse = scheduler.review(reviewCard, AcademyRating.AGAIN, lapseTimeMs)

        assertEquals(AcademyCardState.RELEARNING, lapse.nextState)
        assertEquals(1, lapse.updatedCard.lapses)
        assertEquals(5, lapse.updatedCard.reps)
        assertEquals(Fsrs6Scheduler.RELEARNING_STEP_AGAIN_MS, lapse.scheduledMillis)
        assertTrue(lapse.stabilityAfter < reviewCard.stability)
        assertTrue(lapse.difficultyAfter > reviewCard.difficulty)

        // Expected forget stability formula
        val w = Fsrs6Parameters.DEFAULT_WEIGHTS
        val r = scheduler.retrievability(reviewCard, lapseTimeMs)
        val longTerm = w[11] * 5.5.pow(-w[12]) * ((15.0 + 1.0).pow(w[13]) - 1.0) * exp((1.0 - r) * w[14])
        val shortCap = 15.0 / exp(w[17] * w[18])
        assertEquals(minOf(longTerm, shortCap), lapse.stabilityAfter, TOLERANCE)

        // Relearning intraday steps and graduation
        val retryMs = lapseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_MINUTE
        val relearnAgain = scheduler.review(lapse.updatedCard, AcademyRating.AGAIN, retryMs)
        val relearnHard = scheduler.review(lapse.updatedCard, AcademyRating.HARD, retryMs)
        val relearnGood = scheduler.review(lapse.updatedCard, AcademyRating.GOOD, retryMs)
        val relearnEasy = scheduler.review(lapse.updatedCard, AcademyRating.EASY, retryMs)

        assertEquals(AcademyCardState.RELEARNING, relearnAgain.nextState)
        assertEquals(Fsrs6Scheduler.RELEARNING_STEP_AGAIN_MS, relearnAgain.scheduledMillis)
        assertEquals(1, relearnAgain.updatedCard.lapses)

        assertEquals(AcademyCardState.RELEARNING, relearnHard.nextState)
        assertEquals(Fsrs6Scheduler.RELEARNING_STEP_HARD_MS, relearnHard.scheduledMillis)

        assertEquals(AcademyCardState.REVIEW, relearnGood.nextState)
        assertTrue(relearnGood.scheduledDays >= 1.0)

        assertEquals(AcademyCardState.REVIEW, relearnEasy.nextState)
        assertTrue(relearnEasy.stabilityAfter >= relearnGood.stabilityAfter)
    }

    @Test
    fun sameDayReviewCardAndOverdueLearningCardUseProperBranches() {
        val reviewCard = FsrsCardSnapshot(
            state = AcademyCardState.REVIEW,
            stability = 12.0,
            difficulty = 5.0,
            reps = 3,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 12L * Fsrs6Scheduler.MILLIS_PER_DAY
        )
        // Same-day review of a REVIEW card (6 hours later) uses short-term stability
        val sixHoursLater = baseTimeMs + 6L * 3_600_000L
        val sameDayGood = scheduler.review(reviewCard, AcademyRating.GOOD, sixHoursLater)
        assertEquals(AcademyCardState.REVIEW, sameDayGood.nextState)
        assertTrue(sameDayGood.stabilityAfter >= reviewCard.stability)

        // Overdue LEARNING card (2 days later) uses long-term stability
        val learningCard = FsrsCardSnapshot(
            state = AcademyCardState.LEARNING,
            stability = 2.3065,
            difficulty = 4.0,
            reps = 1,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_MINUTE
        )
        val twoDaysLater = baseTimeMs + 2L * Fsrs6Scheduler.MILLIS_PER_DAY
        val delayedLearningGood = scheduler.review(learningCard, AcademyRating.GOOD, twoDaysLater)
        assertEquals(AcademyCardState.REVIEW, delayedLearningGood.nextState)
        assertTrue(delayedLearningGood.stabilityAfter > learningCard.stability)
    }

    @Test
    fun desiredRetentionChangesScheduledIntervalsMonotonically() {
        val reviewCard = FsrsCardSnapshot(
            state = AcademyCardState.REVIEW,
            stability = 10.0,
            difficulty = 5.0,
            reps = 3,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_DAY
        )
        val atMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_DAY

        val r70 = scheduler.review(reviewCard, AcademyRating.GOOD, atMs, desiredRetention = 0.70)
        val r85 = scheduler.review(reviewCard, AcademyRating.GOOD, atMs, desiredRetention = 0.85)
        val r90 = scheduler.review(reviewCard, AcademyRating.GOOD, atMs, desiredRetention = 0.90)
        val r97 = scheduler.review(reviewCard, AcademyRating.GOOD, atMs, desiredRetention = 0.97)

        assertTrue(r70.scheduledDays > r85.scheduledDays)
        assertTrue(r85.scheduledDays > r90.scheduledDays)
        assertTrue(r90.scheduledDays > r97.scheduledDays)
    }

    @Test
    fun predictIntervals_matchesReviewExactlyWithoutMutatingState() {
        val snapshots = listOf(
            FsrsCardSnapshot(dueEpochMs = baseTimeMs),
            FsrsCardSnapshot(
                state = AcademyCardState.LEARNING,
                stability = 2.3065,
                difficulty = 2.1181,
                reps = 1,
                lapses = 0,
                lastReviewEpochMs = baseTimeMs,
                dueEpochMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_MINUTE
            ),
            FsrsCardSnapshot(
                state = AcademyCardState.REVIEW,
                stability = 12.5,
                difficulty = 4.8,
                reps = 5,
                lapses = 1,
                lastReviewEpochMs = baseTimeMs,
                dueEpochMs = baseTimeMs + 12L * Fsrs6Scheduler.MILLIS_PER_DAY
            ),
            FsrsCardSnapshot(
                state = AcademyCardState.RELEARNING,
                stability = 3.2,
                difficulty = 6.7,
                reps = 6,
                lapses = 2,
                lastReviewEpochMs = baseTimeMs,
                dueEpochMs = baseTimeMs + 10L * Fsrs6Scheduler.MILLIS_PER_MINUTE
            )
        )

        snapshots.forEach { card ->
            val reviewTime = baseTimeMs + 12L * Fsrs6Scheduler.MILLIS_PER_DAY
            val beforeCopy = card.copy()
            val predictions = scheduler.predictIntervals(card, reviewTime, desiredRetention = 0.88)

            assertEquals(beforeCopy, card)
            assertEquals(AcademyRating.entries.toSet(), predictions.keys)

            AcademyRating.entries.forEach { rating ->
                val prediction = predictions.getValue(rating)
                val outcome = scheduler.review(card, rating, reviewTime, desiredRetention = 0.88)
                assertEquals(outcome.nextState, prediction.nextState)
                assertEquals(outcome.scheduledDays, prediction.scheduledDays, 0.0)
                assertEquals(outcome.scheduledMillis, prediction.scheduledMillis)
                assertEquals(outcome.updatedCard.dueEpochMs, prediction.nextDueEpochMs)
            }
        }
    }

    @Test
    fun retrievability_handlesNewCardClockSkewAndDecay() {
        val newCard = FsrsCardSnapshot(dueEpochMs = baseTimeMs)
        assertEquals(0.0, scheduler.retrievability(newCard, baseTimeMs), 0.0)

        val reviewed = FsrsCardSnapshot(
            state = AcademyCardState.REVIEW,
            stability = 5.0,
            difficulty = 4.5,
            reps = 2,
            lapses = 0,
            lastReviewEpochMs = baseTimeMs,
            dueEpochMs = baseTimeMs + 5L * Fsrs6Scheduler.MILLIS_PER_DAY
        )
        // Backwards clock skew clamps elapsed to 0 -> R = 1.0
        assertEquals(1.0, scheduler.retrievability(reviewed, baseTimeMs - 60_000L), TOLERANCE)
        assertEquals(1.0, scheduler.retrievability(reviewed, baseTimeMs), TOLERANCE)
        assertEquals(0.90, scheduler.retrievability(reviewed, baseTimeMs + 5L * Fsrs6Scheduler.MILLIS_PER_DAY), TOLERANCE)
        assertTrue(scheduler.retrievability(reviewed, baseTimeMs + 20L * Fsrs6Scheduler.MILLIS_PER_DAY) < 0.90)
        assertEquals(0.0, scheduler.forgettingCurve(5.0, 0.0), 0.0)
    }

    @Test
    fun parametersSerializationAndValidationRejectInvalidInputs() {
        val parsed = Fsrs6Parameters.fromJson(Fsrs6Parameters.DEFAULT_PARAMETERS_JSON)
        assertEquals(Fsrs6Parameters.DEFAULT, parsed)
        assertNotNull(Fsrs6Parameters.fromJsonOrNull(Fsrs6Parameters.DEFAULT_PARAMETERS_JSON))
        assertNull(Fsrs6Parameters.fromJsonOrNull("not-json"))
        assertNull(Fsrs6Parameters.fromJsonOrNull("[1.0, 2.0]"))

        assertIllegalArgument { Fsrs6Parameters(listOf(1.0)) }
        assertIllegalArgument {
            Fsrs6Parameters(Fsrs6Parameters.DEFAULT_WEIGHTS.toMutableList().apply { this[0] = Double.NaN })
        }
        assertIllegalArgument {
            Fsrs6Parameters(Fsrs6Parameters.DEFAULT_WEIGHTS.toMutableList().apply { this[20] = 0.05 })
        }

        val validCard = FsrsCardSnapshot(dueEpochMs = baseTimeMs)
        assertIllegalArgument { scheduler.review(validCard, AcademyRating.GOOD, baseTimeMs, desiredRetention = 0.69) }
        assertIllegalArgument { scheduler.review(validCard, AcademyRating.GOOD, baseTimeMs, desiredRetention = 0.98) }
        assertIllegalArgument { scheduler.review(validCard, AcademyRating.GOOD, baseTimeMs, desiredRetention = Double.NaN) }
        assertIllegalArgument { scheduler.review(validCard, AcademyRating.GOOD, -1L) }
        assertIllegalArgument { scheduler.retrievability(validCard, -1L) }

        assertIllegalArgument {
            scheduler.review(validCard.copy(stability = -0.1), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(difficulty = Double.POSITIVE_INFINITY), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(difficulty = 0.5), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(
                validCard.copy(state = AcademyCardState.REVIEW, stability = 0.0, difficulty = 5.0),
                AcademyRating.GOOD,
                baseTimeMs
            )
        }
        assertIllegalArgument {
            scheduler.review(
                validCard.copy(state = AcademyCardState.REVIEW, stability = 2.0, difficulty = 11.0),
                AcademyRating.GOOD,
                baseTimeMs
            )
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(reps = -1), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(lapses = -1), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(lastReviewEpochMs = -5L), AcademyRating.GOOD, baseTimeMs)
        }
        assertIllegalArgument {
            scheduler.review(validCard.copy(dueEpochMs = -1L), AcademyRating.GOOD, baseTimeMs)
        }
    }

    private fun assertIllegalArgument(block: () -> Unit) {
        try {
            block()
            fail("Esperava IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    companion object {
        private const val TOLERANCE = 1e-4
    }
}
