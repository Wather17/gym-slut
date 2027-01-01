package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.model.ExerciseHistoryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExercisePrCalculatorTest {

    @Test
    fun weightedRecordsAreChronologicalIgnoreTiesAndLimitE1rmToFifteenReps() {
        val rows = listOf(
            row(sessionId = 3, startedAt = 3_000, weight = 105.0, reps = 8),
            row(sessionId = 2, startedAt = 2_000, weight = 100.0, reps = 8),
            row(sessionId = 1, startedAt = 1_000, weight = 100.0, reps = 8),
            row(sessionId = 4, startedAt = 4_000, weight = 50.0, reps = 16)
        )

        val result = ExercisePrCalculator.calculate(rows)

        assertEquals(ExerciseTrackingType.WEIGHT_REPS, result.trackingType)
        assertEquals(105.0, result.recordFor(ExerciseHistoryMetric.MAX_LOAD)?.value ?: 0.0, 0.001)
        assertEquals(133.0, result.recordFor(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX)?.value ?: 0.0, 0.001)
        assertEquals(840.0, result.recordFor(ExerciseHistoryMetric.MAX_SET_VOLUME)?.value ?: 0.0, 0.001)
        assertEquals(840.0, result.recordFor(ExerciseHistoryMetric.SESSION_VOLUME)?.value ?: 0.0, 0.001)
        assertEquals(3L, result.recordFor(ExerciseHistoryMetric.MAX_LOAD)?.sessionId)
        assertEquals(setOf(1L, 3L), result.personalRecordSessionIds)
        assertEquals(4, result.personalRecordCountBySessionId[1L])
        assertEquals(4, result.personalRecordCountBySessionId[3L])
        assertEquals(listOf(1L, 2L, 3L, 4L), result.pointsFor(ExerciseHistoryMetric.MAX_LOAD).map { it.sessionId })
        assertFalse(result.pointsFor(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX).any { it.sessionId == 4L })
    }

    @Test
    fun noEligibleE1rmAndEmptyHistoryReturnCleanly() {
        val onlyHighRepRows = listOf(
            row(sessionId = 1, startedAt = 1_000, weight = 50.0, reps = 16),
            row(sessionId = 1, startedAt = 1_000, weight = 55.0, reps = 20)
        )

        val withRows = ExercisePrCalculator.calculate(onlyHighRepRows)
        val empty = ExercisePrCalculator.calculate(emptyList())

        assertNull(withRows.recordFor(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX))
        assertEquals(emptyList<ExerciseHistoryMetric>(), empty.chartMetrics)
        assertTrue(empty.records.isEmpty())
        assertTrue(empty.personalRecordSessionIds.isEmpty())
    }

    @Test
    fun bodyweightAndDurationMetricsAggregatePerSetAndSession() {
        val bodyweightRows = listOf(
            row(
                sessionId = 1,
                startedAt = 1_000,
                type = ExerciseTrackingType.BODYWEIGHT_REPS,
                reps = 12
            ),
            row(
                sessionId = 1,
                startedAt = 1_000,
                type = ExerciseTrackingType.BODYWEIGHT_REPS,
                setNumber = 2,
                reps = 10
            ),
            row(
                sessionId = 2,
                startedAt = 2_000,
                type = ExerciseTrackingType.BODYWEIGHT_REPS,
                reps = 15
            )
        )
        val durationRows = listOf(
            row(
                sessionId = 10,
                startedAt = 10_000,
                type = ExerciseTrackingType.DURATION,
                duration = 45
            ),
            row(
                sessionId = 10,
                startedAt = 10_000,
                type = ExerciseTrackingType.DURATION,
                setNumber = 2,
                duration = 60
            )
        )

        val bodyweight = ExercisePrCalculator.calculate(bodyweightRows)
        val duration = ExercisePrCalculator.calculate(durationRows)

        assertEquals(15.0, bodyweight.recordFor(ExerciseHistoryMetric.MAX_REPS)?.value ?: 0.0, 0.001)
        assertEquals(22.0, bodyweight.recordFor(ExerciseHistoryMetric.TOTAL_REPS)?.value ?: 0.0, 0.001)
        assertEquals(60.0, duration.recordFor(ExerciseHistoryMetric.MAX_DURATION)?.value ?: 0.0, 0.001)
        assertEquals(105.0, duration.recordFor(ExerciseHistoryMetric.TOTAL_DURATION)?.value ?: 0.0, 0.001)
    }

    @Test
    fun cardioCalculatesDistanceDurationAndFastestPaceOnlyWhenBothValuesExist() {
        val rows = listOf(
            row(
                sessionId = 1,
                startedAt = 1_000,
                type = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                duration = 600,
                distance = 1.0
            ),
            row(
                sessionId = 1,
                startedAt = 1_000,
                type = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                setNumber = 2,
                duration = 900,
                distance = 2.0
            ),
            row(
                sessionId = 2,
                startedAt = 2_000,
                type = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                duration = 600,
                distance = 2.0
            ),
            row(
                sessionId = 3,
                startedAt = 3_000,
                type = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                distance = 3.0
            )
        )

        val result = ExercisePrCalculator.calculate(rows)

        assertEquals(3.0, result.recordFor(ExerciseHistoryMetric.MAX_DISTANCE)?.value ?: 0.0, 0.001)
        assertEquals(900.0, result.recordFor(ExerciseHistoryMetric.MAX_DURATION)?.value ?: 0.0, 0.001)
        assertEquals(5.0, result.recordFor(ExerciseHistoryMetric.FASTEST_PACE)?.value ?: 0.0, 0.001)
        assertEquals(3.0, result.pointsFor(ExerciseHistoryMetric.SESSION_DISTANCE).last().value, 0.001)
        assertEquals(1_500.0, result.pointsFor(ExerciseHistoryMetric.TOTAL_DURATION).first().value, 0.001)
        assertEquals(setOf(1L, 2L, 3L), result.personalRecordSessionIds)
    }

    @Test
    fun changedTrackingTypeKeepsChartOnMostRecentModeAndIncompleteRowsAreIgnored() {
        val rows = listOf(
            row(sessionId = 1, startedAt = 1_000, weight = 80.0, reps = 8),
            row(
                sessionId = 2,
                startedAt = 2_000,
                type = ExerciseTrackingType.BODYWEIGHT_REPS,
                reps = 12
            ),
            row(
                sessionId = 3,
                startedAt = 3_000,
                type = ExerciseTrackingType.BODYWEIGHT_REPS,
                reps = 30,
                completed = false
            )
        )

        val result = ExercisePrCalculator.calculate(rows)

        assertEquals(ExerciseTrackingType.BODYWEIGHT_REPS, result.trackingType)
        assertEquals(listOf(2L), result.pointsFor(ExerciseHistoryMetric.MAX_REPS).map { it.sessionId })
        assertNull(result.recordFor(ExerciseHistoryMetric.MAX_LOAD))
        assertEquals(setOf(1L, 2L), result.personalRecordSessionIds)
    }

    @Test
    fun phaseB_excludesWarmupAndUsesRirForE1rm() {
        val analysis = ExercisePrCalculator.calculate(
            listOf(
                row(
                    sessionId = 1,
                    startedAt = 1_000L,
                    setNumber = 1,
                    weight = 200.0,
                    reps = 5,
                    setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP
                ),
                row(
                    sessionId = 1,
                    startedAt = 1_000L,
                    setNumber = 2,
                    weight = 100.0,
                    reps = 10,
                    rir = 2
                )
            )
        )
        assertEquals(100.0, analysis.recordFor(ExerciseHistoryMetric.MAX_LOAD)!!.value, 0.001)
        assertEquals(1_000.0, analysis.recordFor(ExerciseHistoryMetric.SESSION_VOLUME)!!.value, 0.001)
        assertEquals(140.0, analysis.recordFor(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX)!!.value, 0.001)
    }

    @Test
    fun e1rm_returnsNullAbove15RepsRegardlessOfRir() {
        val analysis = ExercisePrCalculator.calculate(
            listOf(
                row(sessionId = 1, startedAt = 1_000L, setNumber = 1, weight = 50.0, reps = 20, rir = 0),
                row(sessionId = 1, startedAt = 1_000L, setNumber = 2, weight = 50.0, reps = 20, rir = null)
            )
        )
        assertNull(analysis.recordFor(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX))
    }

    private fun row(
        sessionId: Long,
        startedAt: Long,
        setNumber: Int = 1,
        type: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        weight: Double = 0.0,
        reps: Int = 1,
        duration: Int? = null,
        distance: Double? = null,
        completed: Boolean = true,
        rir: Int? = null,
        setType: com.gymslut.app.data.local.entity.SessionSetType = com.gymslut.app.data.local.entity.SessionSetType.WORKING
    ) = ExerciseHistoryRow(
        sessionId = sessionId,
        workoutNameSnapshot = "Treino",
        startedAtEpochMs = startedAt,
        finishedAtEpochMs = startedAt + 1_000,
        exerciseNameSnapshot = "Exercício",
        equipmentNameSnapshot = "Equipamento",
        setNumber = setNumber,
        weightKg = weight,
        reps = reps,
        completed = completed,
        trackingTypeSnapshot = type,
        durationSeconds = duration,
        distanceKm = distance,
        rir = rir,
        setType = setType
    )
}
