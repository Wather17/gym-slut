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
    fun largeJumpOver10PercentAlwaysRequires3Sessions() {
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

        // Extra reps do not bypass the three-session consolidation gate.
        val shortcut = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(session(listOf(set(1, weight = 25.0, reps = 14)), finishedAtEpochMs = nowMs - 2 * dayMs)),
            customLoadIncrementKg = 5.0,
            nowEpochMs = nowMs
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, shortcut?.guidance)
        assertEquals(3, shortcut?.requiredSessions)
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
                        set(2, weight = 80.0, reps = 12, completedAtEpochMs = 197_000L, restSeconds = 90) // estimated rest 151s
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

    @Test
    fun phaseB_discomfortBlocksProgressionAcrossModes() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, 60.0, 12, rir = 3),
                        set(2, 60.0, 12, rir = 3, hasDiscomfort = true),
                        set(3, 60.0, 12, rir = 3)
                    ),
                    readiness = com.gymslut.app.data.local.entity.SessionReadiness.LOW
                )
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result.guidance)
        assertEquals(ProgressionSuggestionEngine.Suggestion.ConsolidationReason.DISCOMFORT_REPORTED, result.consolidationReason)
        assertEquals(com.gymslut.app.data.local.entity.SessionReadiness.LOW, result.readinessContext)
    }

    @Test
    fun rirZeroBlocksAndRirTwoDoesNotAccelerateConsolidation() {
        val blocked = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            recentSessions = listOf(
                session(sets = listOf(set(1, 60.0, 10), set(2, 60.0, 10, rir = 0))),
                session(sets = listOf(set(1, 60.0, 10, rir = 2), set(2, 60.0, 10, rir = 2)))
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, blocked.guidance)
        assertEquals(ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LOW_RIR, blocked.consolidationReason)

        // Small jump (< 10%) still needs two consolidated sessions when RIR is comfortable.
        val fastSmallJump = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            recentSessions = listOf(
                session(sets = listOf(set(1, 60.0, 10, rir = 2), set(2, 60.0, 10, rir = 3)))
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, fastSmallJump.guidance)
        assertEquals(2, fastSmallJump.requiredSessions)

        // Large jump (>= 10% via custom 5 kg on 20 kg) always requires three sessions.
        val oneSessionLarge = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            customLoadIncrementKg = 5.0,
            recentSessions = listOf(
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2)))
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, oneSessionLarge.guidance)
        assertEquals(3, oneSessionLarge.requiredSessions)

        val twoSessionsLarge = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            customLoadIncrementKg = 5.0,
            recentSessions = listOf(
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2))),
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2)))
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, twoSessionsLarge.guidance)
        assertEquals(3, twoSessionsLarge.requiredSessions)

        val threeSessionsLarge = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            customLoadIncrementKg = 5.0,
            recentSessions = listOf(
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2))),
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2))),
                session(sets = listOf(set(1, 20.0, 12, rir = 2), set(2, 20.0, 12, rir = 2)))
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, threeSessionsLarge.guidance)
        assertEquals(25.0, threeSessionsLarge.suggestedWeightKg!!, 0.001)
    }

    @Test
    fun phaseB_warmupSetsAreExcludedFromProgressionAndCustomDecimalUsesBigDecimal() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            customLoadIncrementKg = 1.25,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, 10.0, 10, setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP, hasDiscomfort = true),
                        set(2, 20.0, 10, rir = 2),
                        set(3, 20.0, 10, rir = 2)
                    )
                ),
                session(
                    sets = listOf(
                        set(1, 20.0, 10, rir = 2),
                        set(2, 20.0, 10, rir = 2)
                    )
                )
            )
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, result.guidance)
        assertEquals(21.25, result.suggestedWeightKg!!, 0.001)
    }

    @Test
    fun cooldownConvertsProgressionIncreaseToConsolidationAtPreviousValues() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            recentSessions = listOf(
                session(listOf(set(1, 60.0, 10), set(2, 60.0, 10))),
                session(listOf(set(1, 60.0, 10), set(2, 60.0, 10)))
            ),
            isInCooldown = true
        )!!

        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result.guidance)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.RECENTLY_KEPT_PREVIOUS,
            result.consolidationReason
        )
        assertEquals(60.0, result.suggestedWeightKg!!, 0.0)
        assertEquals(10, result.suggestedReps)
    }

    @Test
    fun cooldownAlsoConvertsRepAndDurationIncreases() {
        val bodyweight = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            targetSets = 1,
            targetReps = 10,
            recentSessions = listOf(
                session(listOf(set(1, 0.0, 10, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS))),
                session(listOf(set(1, 0.0, 10, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS)))
            ),
            isInCooldown = true
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, bodyweight.guidance)
        assertEquals(10, bodyweight.suggestedReps)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.RECENTLY_KEPT_PREVIOUS,
            bodyweight.consolidationReason
        )

        val duration = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.DURATION,
            targetSets = 1,
            targetReps = 0,
            targetDurationSeconds = 60,
            recentSessions = listOf(
                session(listOf(set(1, 0.0, 0, durationSeconds = 60, trackingType = ExerciseTrackingType.DURATION))),
                session(listOf(set(1, 0.0, 0, durationSeconds = 60, trackingType = ExerciseTrackingType.DURATION)))
            ),
            isInCooldown = true
        )!!
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, duration.guidance)
        assertEquals(60, duration.suggestedDurationSeconds)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.RECENTLY_KEPT_PREVIOUS,
            duration.consolidationReason
        )
    }

    @Test
    fun dirtyOlderSessionAndFourteenDayGapBreakConsolidationSequence() {
        val latest = session(
            sets = listOf(set(1, 60.0, 10)),
            finishedAtEpochMs = nowMs - 2 * dayMs
        )
        val dirtyOlder = session(
            sets = listOf(set(1, 60.0, 10, hasDiscomfort = true)),
            finishedAtEpochMs = nowMs - 5 * dayMs
        )
        val dirtyResult = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 10,
            recentSessions = listOf(latest, dirtyOlder)
        )!!
        assertEquals(1, dirtyResult.consolidatedSessions)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, dirtyResult.guidance)

        val longGapOlder = dirtyOlder.copy(
            sets = listOf(set(1, 60.0, 10)),
            finishedAtEpochMs = latest.finishedAtEpochMs!! - 14 * dayMs
        )
        val longGapResult = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 10,
            recentSessions = listOf(latest, longGapOlder)
        )!!
        assertEquals(1, longGapResult.consolidatedSessions)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, longGapResult.guidance)
    }

    @Test
    fun lowerLoadDoesNotInheritConsolidationFromHeavierSessions() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 10,
            recentSessions = listOf(
                session(listOf(set(1, 60.0, 10))),
                session(listOf(set(1, 70.0, 10)))
            )
        )!!
        assertEquals(1, result.consolidatedSessions)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result.guidance)
    }

    @Test
    fun increaseReps_isBlockedByLongBreakExcessiveRestAndLowRir() {
        val baseSets = listOf(set(1, 60.0, 9), set(2, 60.0, 9))

        val lowRir = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            targetRepsMin = 8,
            recentSessions = listOf(session(listOf(set(1, 60.0, 9, rir = 0), set(2, 60.0, 9))))
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, lowRir?.guidance)
        assertEquals(ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LOW_RIR, lowRir?.consolidationReason)

        val longBreak = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            targetRepsMin = 8,
            nowEpochMs = 20L * ProgressionSuggestionEngine.MILLIS_PER_DAY,
            recentSessions = listOf(session(baseSets, finishedAtEpochMs = 1L))
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, longBreak?.guidance)
        assertEquals(ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LONG_BREAK, longBreak?.consolidationReason)

        val excessiveRest = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 12,
            targetRepsMin = 8,
            prescribedRestSeconds = 60,
            recentSessions = listOf(
                session(
                    sets = listOf(
                        set(1, 60.0, 9, completedAtEpochMs = 0L),
                        set(2, 60.0, 9, completedAtEpochMs = 300_000L)
                    ),
                    prescribedRestSeconds = 60
                )
            )
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, excessiveRest?.guidance)
        assertEquals(ProgressionSuggestionEngine.Suggestion.ConsolidationReason.EXCESSIVE_REST, excessiveRest?.consolidationReason)
    }

    @Test
    fun cooldownUsesPrescribedSetsAndIgnoresZeroOrNonFiniteWeights() {
        val result = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            isInCooldown = true,
            recentSessions = listOf(
                session(listOf(set(1, 60.0, 10), set(2, 60.0, 10), set(3, 0.0, 4))),
                session(listOf(set(1, 60.0, 10), set(2, 60.0, 10)))
            )
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE, result?.guidance)
        assertEquals(60.0, result?.suggestedWeightKg)
        assertEquals(10, result?.suggestedReps)
    }

    @Test
    fun groupRecentSessions_usesLookbackLimitOfSixSoDisplacedSessionDoesNotBreakStreak() {
        assertEquals(6, ProgressionSuggestionEngine.CONSOLIDATION_LOOKBACK_LIMIT)
        val rows = listOf(
            historyRow(sessionId = 4, orderIndex = 0, weight = 60.0, reps = 10),
            historyRow(sessionId = 3, orderIndex = 3, weight = 50.0, reps = 8), // displaced >= ORDER_SHIFT_THRESHOLD
            historyRow(sessionId = 2, orderIndex = 0, weight = 60.0, reps = 10),
            historyRow(sessionId = 1, orderIndex = 0, weight = 60.0, reps = 10)
        )
        val grouped = ProgressionSuggestionEngine.groupRecentSessions(rows, ExerciseTrackingType.WEIGHT_REPS)
        assertEquals(4, grouped.size)
        val suggestion = ProgressionSuggestionEngine.evaluateSessions(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 1,
            targetReps = 10,
            recentSessions = grouped
        )
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, suggestion?.guidance)
    }

    private fun historyRow(
        sessionId: Long,
        orderIndex: Int,
        weight: Double,
        reps: Int
    ) = com.gymslut.app.data.model.ExerciseHistoryRow(
        sessionId = sessionId,
        workoutNameSnapshot = "Treino",
        startedAtEpochMs = sessionId * 86_400_000L,
        finishedAtEpochMs = sessionId * 86_400_000L + 3_600_000L,
        exerciseNameSnapshot = "Supino",
        equipmentNameSnapshot = "Barra",
        exerciseOrderIndex = orderIndex,
        setNumber = 1,
        weightKg = weight,
        reps = reps,
        completed = true,
        trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS,
        setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING
    )

    private fun session(
        sets: List<SessionSetEntity>,
        finishedAtEpochMs: Long? = null,
        exerciseOrderIndex: Int? = null,
        prescribedRestSeconds: Int? = null,
        readiness: com.gymslut.app.data.local.entity.SessionReadiness? = null
    ) = ProgressionSuggestionEngine.SessionSnapshot(
        sets = sets,
        finishedAtEpochMs = finishedAtEpochMs,
        exerciseOrderIndex = exerciseOrderIndex,
        prescribedRestSeconds = prescribedRestSeconds,
        readiness = readiness
    )

    private fun set(
        number: Int,
        weight: Double = 0.0,
        reps: Int = 0,
        durationSeconds: Int? = null,
        completed: Boolean = true,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        completedAtEpochMs: Long? = null,
        restSeconds: Int? = null,
        rir: Int? = null,
        setType: com.gymslut.app.data.local.entity.SessionSetType = com.gymslut.app.data.local.entity.SessionSetType.WORKING,
        hasDiscomfort: Boolean = false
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
        durationSeconds = durationSeconds,
        rir = rir,
        setType = setType,
        hasDiscomfort = hasDiscomfort
    )
}
