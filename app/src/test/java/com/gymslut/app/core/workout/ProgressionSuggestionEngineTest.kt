package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionSuggestionEngineTest {
    private val dayMs = ProgressionSuggestionEngine.MILLIS_PER_DAY
    private val nowMs = 30L * dayMs

    @Test
    fun singleSessionHittingTargetRequestsConsolidation1Of2() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12),
                        set(2, weight = 82.5, reps = 13),
                        set(3, weight = 80.0, reps = 12)
                    ),
                    finishedAtEpochMs = nowMs - 2 * dayMs
                )
            ),
            nowEpochMs = nowMs
        )

        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result?.guidance)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.NEEDS_MORE_SESSIONS,
            result?.consolidationReason
        )
        assertEquals(1, result?.consolidatedSessions)
        assertEquals(2, result?.requiredSessions)
        assertEquals(80.0, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(12, result?.suggestedReps)
    }

    @Test
    fun twoConsecutiveSessionsSuggestLoadIncrementAndStartAtRangeFloor() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12),
                        set(2, weight = 82.5, reps = 13),
                        set(3, weight = 80.0, reps = 12)
                    ),
                    finishedAtEpochMs = nowMs - 2 * dayMs
                ),
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12),
                        set(2, weight = 80.0, reps = 12),
                        set(3, weight = 80.0, reps = 12)
                    ),
                    finishedAtEpochMs = nowMs - 5 * dayMs
                )
            ),
            nowEpochMs = nowMs
        )

        assertEquals(82.5, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(8, result?.suggestedReps)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, result?.guidance)
        assertEquals(2, result?.consolidatedSessions)
        assertEquals(2, result?.requiredSessions)
    }

    @Test
    fun largeJumpOver10PercentRequires3SessionsOrTwoExtraRepsShortcut() {
        val oneSession = session(listOf(set(1, weight = 25.0, reps = 12)), finishedAtEpochMs = nowMs - 2 * dayMs)
        val twoSessions = listOf(oneSession, session(listOf(set(1, weight = 25.0, reps = 12)), finishedAtEpochMs = nowMs - 5 * dayMs))
        val threeSessions = twoSessions + session(listOf(set(1, weight = 25.0, reps = 12)), finishedAtEpochMs = nowMs - 8 * dayMs)

        val r1 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(oneSession),
            customLoadIncrementKg = 5.0, // +20% jump!
            nowEpochMs = nowMs
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, r1?.guidance)
        assertEquals(1, r1?.consolidatedSessions)
        assertEquals(3, r1?.requiredSessions)

        val r2 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = twoSessions,
            customLoadIncrementKg = 5.0,
            nowEpochMs = nowMs
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, r2?.guidance)
        assertEquals(2, r2?.consolidatedSessions)
        assertEquals(3, r2?.requiredSessions)

        val r3 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = threeSessions,
            customLoadIncrementKg = 5.0,
            nowEpochMs = nowMs
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, r3?.guidance)
        assertEquals(30.0, r3?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(8, r3?.suggestedReps)

        // +2 reps shortcut on 1st session unlocks INCREASE_LOAD even for >= 10% jump.
        val shortcut = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(session(listOf(set(1, weight = 25.0, reps = 14)), finishedAtEpochMs = nowMs - 2 * dayMs)),
            customLoadIncrementKg = 5.0,
            nowEpochMs = nowMs
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, shortcut?.guidance)
        assertEquals(30.0, shortcut?.suggestedWeightKg ?: 0.0, 0.0)
    }

    @Test
    fun weightRepsWithinRangeSuggestsGradualPlusOneRepAndIgnoresExtraSet() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 10),
                        set(2, weight = 80.0, reps = 9),
                        set(3, weight = 80.0, reps = 11),
                        set(4, weight = 100.0, reps = 20)
                    ),
                    finishedAtEpochMs = nowMs - 2 * dayMs
                )
            ),
            nowEpochMs = nowMs
        )

        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS, result?.guidance)
        assertEquals(80.0, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(10, result?.suggestedReps)
    }

    @Test
    fun incompletePrescriptionWithoutRangeKeepsWorking() {
        val result = ProgressionSuggestionEngine.evaluate(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            previousSets = listOf(
                set(1, weight = 80.0, reps = 12),
                set(2, weight = 80.0, reps = 11),
                set(3, weight = 80.0, reps = 12)
            )
        )

        assertEquals(80.0, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(12, result?.suggestedReps)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING, result?.guidance)
    }

    @Test
    fun loadIncrementUsesSpecifiedBoundariesWhenConsolidated() {
        val cases = listOf(
            14.5 to 15.5,
            15.0 to 17.0,
            39.8 to 42.0,
            39.5 to 41.5,
            40.0 to 42.5,
            99.5 to 102.0,
            100.0 to 105.0
        )

        cases.forEach { (weight, expected) ->
            val result = ProgressionSuggestionEngine.evaluateSessions(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                targetSets = 1,
                targetReps = 10,
                recentSessions = listOf(
                    session(listOf(set(1, weight = weight, reps = 10))),
                    session(listOf(set(1, weight = weight, reps = 10))),
                    session(listOf(set(1, weight = weight, reps = 10)))
                )
            )
            assertEquals(expected, result?.suggestedWeightKg ?: 0.0, 0.0)
        }
    }

    @Test
    fun bodyweightAndDurationRequireTwoConsecutiveSessions() {
        val bw1 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            recentSessions = listOf(session(listOf(set(1, reps = 10), set(2, reps = 11))))
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, bw1?.guidance)
        assertEquals(1, bw1?.consolidatedSessions)

        val bw2 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            recentSessions = listOf(
                session(listOf(set(1, reps = 10), set(2, reps = 11))),
                session(listOf(set(1, reps = 10), set(2, reps = 10)))
            )
        )
        assertEquals(11, bw2?.suggestedReps)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS, bw2?.guidance)

        val dur1 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.DURATION,
            targetSets = 2,
            targetReps = 1,
            targetDurationSeconds = 45,
            recentSessions = listOf(
                session(
                    listOf(
                        set(1, durationSeconds = 45, trackingType = ExerciseTrackingType.DURATION),
                        set(2, durationSeconds = 50, trackingType = ExerciseTrackingType.DURATION)
                    )
                )
            )
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, dur1?.guidance)

        val dur2 = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.DURATION,
            targetSets = 2,
            targetReps = 1,
            targetDurationSeconds = 45,
            recentSessions = listOf(
                session(
                    listOf(
                        set(1, durationSeconds = 45, trackingType = ExerciseTrackingType.DURATION),
                        set(2, durationSeconds = 50, trackingType = ExerciseTrackingType.DURATION)
                    )
                ),
                session(
                    listOf(
                        set(1, durationSeconds = 45, trackingType = ExerciseTrackingType.DURATION),
                        set(2, durationSeconds = 45, trackingType = ExerciseTrackingType.DURATION)
                    )
                )
            )
        )
        assertEquals(50, dur2?.suggestedDurationSeconds)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION, dur2?.guidance)
    }

    @Test
    fun longBreakForcesConsolidationEvenAfterMultipleQualifyingSessions() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            recentSessions = listOf(
                session(listOf(set(1, weight = 80.0, reps = 12)), finishedAtEpochMs = nowMs - 14 * dayMs),
                session(listOf(set(1, weight = 80.0, reps = 12)), finishedAtEpochMs = nowMs - 17 * dayMs)
            ),
            nowEpochMs = nowMs
        )

        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result?.guidance)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LONG_BREAK,
            result?.consolidationReason
        )
    }

    @Test
    fun excessiveRealRestBlocksIncreaseWhileOutliersAreIgnored() {
        val excessive = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12, completedAtEpochMs = 1_000L, restSeconds = 90),
                        set(2, weight = 80.0, reps = 12, completedAtEpochMs = 181_000L, restSeconds = 90) // 180s > 150s
                    ),
                    prescribedRestSeconds = 90
                ),
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12),
                        set(2, weight = 80.0, reps = 12)
                    )
                )
            )
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, excessive?.guidance)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.EXCESSIVE_REST,
            excessive?.consolidationReason
        )

        // Outliers (> 600s or < 10s) are safely ignored as late/batch checkoffs.
        val outlierIgnored = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12, completedAtEpochMs = 1_000L, restSeconds = 90),
                        set(2, weight = 80.0, reps = 12, completedAtEpochMs = 901_000L, restSeconds = 90) // 900s outlier
                    ),
                    prescribedRestSeconds = 90
                ),
                session(
                    sets = listOf(
                        set(1, weight = 80.0, reps = 12),
                        set(2, weight = 80.0, reps = 12)
                    )
                )
            )
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, outlierIgnored?.guidance)
    }

    @Test
    fun orderShiftSetsContextAndSkipsDisplacedOlderSessionsInStreak() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            recentSessions = listOf(
                session(listOf(set(1, weight = 80.0, reps = 12)), exerciseOrderIndex = 0),
                // Displaced session (order 4) failed target, should not break streak from equivalent order 0.
                session(listOf(set(1, weight = 80.0, reps = 9)), exerciseOrderIndex = 4),
                session(listOf(set(1, weight = 80.0, reps = 12)), exerciseOrderIndex = 0)
            ),
            currentExerciseOrderIndex = 3
        )

        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, result?.guidance)
        assertTrue(result?.orderChangedContext == true)

        val sameOrder = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            recentSessions = listOf(session(listOf(set(1, weight = 80.0, reps = 12)), exerciseOrderIndex = 0)),
            currentExerciseOrderIndex = 1
        )
        assertFalse(sameOrder?.orderChangedContext == true)
    }

    @Test
    fun noCompletedBaseSetsHasNoSuggestionAndCardioOnlyReportsPreviousSession() {
        val noHistory = ProgressionSuggestionEngine.evaluate(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            previousSets = listOf(set(1, reps = 10, completed = false))
        )
        val cardio = ProgressionSuggestionEngine.evaluate(
            trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            targetSets = 1,
            targetReps = 1,
            previousSets = listOf(set(1, completed = true, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE))
        )

        assertNull(noHistory)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.PREVIOUS_SESSION_ONLY,
            cardio?.guidance
        )
    }

    private fun session(
        sets: List<SessionSetEntity>,
        finishedAtEpochMs: Long? = null,
        exerciseOrderIndex: Int? = null,
        prescribedRestSeconds: Int? = null
    ) = ProgressionSuggestionEngine.SessionSnapshot(
        sets = sets,
        finishedAtEpochMs = finishedAtEpochMs,
        exerciseOrderIndex = exerciseOrderIndex,
        prescribedRestSeconds = prescribedRestSeconds
    )

    private fun set(
        number: Int,
        weight: Double = 0.0,
        reps: Int = 0,
        durationSeconds: Int? = null,
        completed: Boolean = true,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        completedAtEpochMs: Long? = null,
        restSeconds: Int? = null
    ) = SessionSetEntity(
        id = number.toLong(),
        sessionId = 1L,
        exerciseId = 1L,
        exerciseNameSnapshot = "Exercício",
        equipmentNameSnapshot = "Equipamento",
        exerciseOrderIndex = 0,
        setNumber = number,
        weightKg = weight,
        reps = reps,
        completed = completed,
        completedAtEpochMs = completedAtEpochMs,
        restSeconds = restSeconds,
        trackingTypeSnapshot = trackingType,
        durationSeconds = durationSeconds
    )
}
