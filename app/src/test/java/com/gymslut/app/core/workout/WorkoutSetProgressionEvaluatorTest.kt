package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSetProgressionEvaluatorTest {
    @Test
    fun weightRepsKeepsPreviousReferenceAndReportsPositiveDeltasAndPrs() {
        val result = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            currentSets = listOf(set(id = 50L, sessionId = 9L, number = 1, weight = 82.5, reps = 12, completed = true)),
            history = listOf(
                history(sessionId = 8L, finishedAt = 800L, number = 1, weight = 80.0, reps = 10),
                history(sessionId = 7L, finishedAt = 700L, number = 1, weight = 75.0, reps = 10)
            )
        ).getValue(50L)

        assertEquals("80 kg × 10", result.previousSummary)
        assertEquals("+2,5 kg • +2 reps", result.deltaLabel)
        assertTrue(result.isPr)
        assertTrue(result.prReasonLabel.orEmpty().contains("carga"))
        assertTrue(result.prReasonLabel.orEmpty().contains("1RM estimado"))
        assertTrue(result.prReasonLabel.orEmpty().contains("volume"))
    }

    @Test
    fun equalRecordAndCurrentSessionHistoryDoNotCreateFalsePr() {
        val result = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            currentSets = listOf(set(id = 50L, sessionId = 9L, number = 1, weight = 80.0, reps = 10, completed = true)),
            history = listOf(
                history(sessionId = 9L, finishedAt = 900L, number = 1, weight = 200.0, reps = 20),
                history(sessionId = 8L, finishedAt = 800L, number = 1, weight = 80.0, reps = 10)
            )
        ).getValue(50L)

        assertFalse(result.isPr)
        assertEquals("80 kg × 10", result.previousSummary)
        assertEquals(null, result.deltaLabel)
    }

    @Test
    fun extraCurrentSetWithoutMatchingPreviousSetShowsDashAndCanSetBodyweightPr() {
        val result = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            currentSets = listOf(set(id = 51L, sessionId = 9L, number = 3, reps = 15, completed = true)),
            history = listOf(
                history(
                    sessionId = 8L,
                    finishedAt = 800L,
                    number = 1,
                    reps = 12,
                    trackingType = ExerciseTrackingType.BODYWEIGHT_REPS
                )
            )
        ).getValue(51L)

        assertEquals(null, result.previousSummary)
        assertEquals(null, result.deltaLabel)
        assertTrue(result.isPr)
    }

    @Test
    fun durationAndCardioCompareTheirOwnMetrics() {
        val duration = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.DURATION,
            currentSets = listOf(
                set(
                    id = 52L,
                    sessionId = 9L,
                    number = 1,
                    duration = 60,
                    trackingType = ExerciseTrackingType.DURATION,
                    completed = true
                )
            ),
            history = listOf(
                history(
                    sessionId = 8L,
                    finishedAt = 800L,
                    number = 1,
                    duration = 45,
                    trackingType = ExerciseTrackingType.DURATION
                )
            )
        ).getValue(52L)
        val cardio = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            currentSets = listOf(
                set(
                    id = 53L,
                    sessionId = 9L,
                    number = 1,
                    duration = 1_320,
                    distance = 3.5,
                    trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                    completed = true
                )
            ),
            history = listOf(
                history(
                    sessionId = 8L,
                    finishedAt = 800L,
                    number = 1,
                    duration = 1_200,
                    distance = 3.2,
                    trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
                )
            )
        ).getValue(53L)

        assertEquals("45s", duration.previousSummary)
        assertEquals("+15s", duration.deltaLabel)
        assertTrue(duration.isPr)
        assertEquals("20 min • 3,2 km", cardio.previousSummary)
        assertEquals("+0,3 km • +2 min", cardio.deltaLabel)
        assertTrue(cardio.isPr)
    }

    @Test
    fun onlyBestCurrentSetReceivesPrWhenSeveralSetsBeatHistoricalBest() {
        val results = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 9L,
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            currentSets = listOf(
                set(id = 50L, sessionId = 9L, number = 1, reps = 15, completed = true),
                set(id = 51L, sessionId = 9L, number = 2, reps = 20, completed = true)
            ),
            history = listOf(history(sessionId = 8L, finishedAt = 800L, number = 1, reps = 12))
        )

        assertFalse(results.getValue(50L).isPr)
        assertTrue(results.getValue(51L).isPr)
    }

    private fun set(
        id: Long,
        sessionId: Long,
        number: Int,
        weight: Double = 0.0,
        reps: Int = 1,
        duration: Int? = null,
        distance: Double? = null,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        completed: Boolean = false
    ) = SessionSetEntity(
        id = id,
        sessionId = sessionId,
        exerciseId = 1L,
        exerciseNameSnapshot = "Exercício",
        equipmentNameSnapshot = "Aparelho",
        exerciseOrderIndex = 0,
        setNumber = number,
        weightKg = weight,
        reps = reps,
        completed = completed,
        trackingTypeSnapshot = trackingType,
        durationSeconds = duration,
        distanceKm = distance
    )

    @Test
    fun phaseB_excludesWarmupAndUsesRirForE1rm() {
        val result = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 2L,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            currentSets = listOf(
                SessionSetEntity(
                    id = 10L,
                    sessionId = 2L,
                    exerciseNameSnapshot = "Supino",
                    equipmentNameSnapshot = "Barra",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 150.0,
                    reps = 5,
                    completed = true,
                    setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP
                ),
                SessionSetEntity(
                    id = 11L,
                    sessionId = 2L,
                    exerciseNameSnapshot = "Supino",
                    equipmentNameSnapshot = "Barra",
                    exerciseOrderIndex = 0,
                    setNumber = 2,
                    weightKg = 100.0,
                    reps = 10,
                    completed = true,
                    rir = 2
                )
            ),
            history = listOf(
                history(sessionId = 1L, finishedAt = 1_000L, number = 1, weight = 100.0, reps = 10, rir = 0),
                history(sessionId = 1L, finishedAt = 1_000L, number = 2, weight = 100.0, reps = 10, rir = 0)
            )
        )
        assertFalse(result[10L]!!.isPr)
        org.junit.Assert.assertNull(result[10L]!!.previousSummary)
        assertTrue(result[11L]!!.isPr)
        assertTrue(result[11L]!!.prReasonLabel!!.contains("1RM estimado"))
    }

    @Test
    fun evaluate_usesEnglishDecimalSeparatorAndLabels() {
        val resultEn = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 2L,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            currentSets = listOf(
                SessionSetEntity(
                    id = 20L,
                    sessionId = 2L,
                    exerciseNameSnapshot = "Bench",
                    equipmentNameSnapshot = "Barbell",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 85.0,
                    reps = 8,
                    completed = true
                )
            ),
            history = listOf(
                history(sessionId = 1L, finishedAt = 1_000L, number = 1, weight = 82.5, reps = 8)
            ),
            locale = java.util.Locale.ENGLISH
        )
        val progression = resultEn[20L]!!
        assertEquals("82.5 kg × 8", progression.previousSummary)
        assertEquals("+2.5 kg", progression.deltaLabel)
        assertTrue(progression.prReasonLabel!!.contains("estimated 1RM"))

        val resultPt = WorkoutSetProgressionEvaluator.evaluate(
            currentSessionId = 2L,
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            currentSets = listOf(
                SessionSetEntity(
                    id = 20L,
                    sessionId = 2L,
                    exerciseNameSnapshot = "Supino",
                    equipmentNameSnapshot = "Barra",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 85.0,
                    reps = 8,
                    completed = true
                )
            ),
            history = listOf(
                history(sessionId = 1L, finishedAt = 1_000L, number = 1, weight = 82.5, reps = 8)
            )
        )
        assertEquals("82,5 kg × 8", resultPt[20L]!!.previousSummary)
        assertEquals("+2,5 kg", resultPt[20L]!!.deltaLabel)
    }

    private fun history(
        sessionId: Long,
        finishedAt: Long,
        number: Int,
        weight: Double = 0.0,
        reps: Int = 1,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        duration: Int? = null,
        distance: Double? = null,
        rir: Int? = null
    ) = ExerciseHistoryRow(
        sessionId = sessionId,
        workoutNameSnapshot = "Treino",
        startedAtEpochMs = finishedAt - 1_000L,
        finishedAtEpochMs = finishedAt,
        exerciseNameSnapshot = "Exercício",
        equipmentNameSnapshot = "Aparelho",
        setNumber = number,
        weightKg = weight,
        reps = reps,
        completed = true,
        trackingTypeSnapshot = trackingType,
        durationSeconds = duration,
        distanceKm = distance,
        rir = rir
    )
}
