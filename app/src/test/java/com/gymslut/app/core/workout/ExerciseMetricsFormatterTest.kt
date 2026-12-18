package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.feature.history.HistoryFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseMetricsFormatterTest {

    @Test
    fun formatPrescription_handlesAllTrackingTypesWithAndWithoutRest() {
        val weight = WorkoutExerciseDetail(
            id = 1L, workoutTemplateId = 1L, exerciseId = 1L, orderIndex = 0,
            targetSets = 3, targetReps = 12, restSeconds = 60,
            exerciseName = "Supino", equipmentName = "Barra",
            trackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals("3×12", ExerciseMetricsFormatter.formatPrescription(weight, includeRest = false))
        assertEquals("3×12 • 60s", ExerciseMetricsFormatter.formatPrescription(weight, includeRest = true))
        assertEquals(
            "3×8–12",
            ExerciseMetricsFormatter.formatPrescription(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                targetSets = 3,
                targetReps = 12,
                restSeconds = 60,
                targetDurationSeconds = null,
                targetDistanceKm = null,
                includeRest = false,
                targetRepsMin = 8
            )
        )

        val duration = weight.copy(
            trackingType = ExerciseTrackingType.DURATION,
            targetReps = 1,
            restSeconds = 45,
            targetDurationSeconds = 90
        )
        assertEquals("3×1m 30s", ExerciseMetricsFormatter.formatPrescription(duration, includeRest = false))
        assertEquals("3×1m 30s • 45s", ExerciseMetricsFormatter.formatPrescription(duration, includeRest = true))

        val cardio = weight.copy(
            trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            targetSets = 1,
            targetReps = 1,
            restSeconds = 0,
            targetDurationSeconds = 1200,
            targetDistanceKm = 2.5
        )
        assertEquals("20 min • 2,5 km", ExerciseMetricsFormatter.formatPrescription(cardio, includeRest = false))
        assertEquals("20 min • 2,5 km", ExerciseMetricsFormatter.formatPrescription(cardio, includeRest = true))

        val cardioMulti = cardio.copy(targetSets = 2, restSeconds = 30, targetDistanceKm = null)
        assertEquals("2×20 min • 30s", ExerciseMetricsFormatter.formatPrescription(cardioMulti, includeRest = true))
    }

    @Test
    fun formatSetSummary_handlesAllTrackingTypesAndHistoryRows() {
        val base = SessionSetEntity(
            id = 1L, sessionId = 1L, exerciseId = 1L,
            exerciseNameSnapshot = "Ex", equipmentNameSnapshot = "Eq",
            exerciseOrderIndex = 0, setNumber = 1, weightKg = 60.0, reps = 10,
            completed = true, completedAtEpochMs = 100L
        )
        assertEquals("60 kg × 10", ExerciseMetricsFormatter.formatSetSummary(base, HistoryFormatters::formatKg))
        assertEquals(
            "15 reps (Peso Corporal)",
            ExerciseMetricsFormatter.formatSetSummary(
                base.copy(trackingTypeSnapshot = ExerciseTrackingType.BODYWEIGHT_REPS, weightKg = 0.0, reps = 15),
                HistoryFormatters::formatKg
            )
        )
        assertEquals(
            "45s",
            ExerciseMetricsFormatter.formatSetSummary(
                base.copy(trackingTypeSnapshot = ExerciseTrackingType.DURATION, durationSeconds = 45),
                HistoryFormatters::formatKg
            )
        )
        assertEquals(
            "20 min • 2,5 km",
            ExerciseMetricsFormatter.formatSetSummary(
                base.copy(
                    trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                    durationSeconds = 1200,
                    distanceKm = 2.5
                ),
                HistoryFormatters::formatKg
            )
        )
        val row = ExerciseHistoryRow(
            sessionId = 1L, workoutNameSnapshot = "T", startedAtEpochMs = 1L, finishedAtEpochMs = 2L,
            exerciseNameSnapshot = "Esteira", equipmentNameSnapshot = "Esteira",
            setNumber = 1, weightKg = 0.0, reps = 1, completed = true,
            trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            durationSeconds = 1200, distanceKm = null
        )
        assertEquals("20 min", ExerciseMetricsFormatter.formatSetSummary(row, HistoryFormatters::formatKg))
    }

    @Test
    fun minuteAndDecimalConversion_parsesCommaDotAndRoundsCleanly() {
        assertEquals("20", ExerciseMetricsFormatter.secondsToMinutesInput(1200))
        assertEquals("1.5", ExerciseMetricsFormatter.secondsToMinutesInput(90))
        assertEquals(150, ExerciseMetricsFormatter.parseMinutesToSeconds("2,5"))
        assertEquals(1200, ExerciseMetricsFormatter.parseMinutesToSeconds("20"))
        assertNull(ExerciseMetricsFormatter.parseMinutesToSeconds("0"))
        assertNull(ExerciseMetricsFormatter.parseDecimalInput("   "))
        assertEquals("50000000", ExerciseMetricsFormatter.distanceToInput(50_000_000.0))
        assertEquals("50000000", ExerciseMetricsFormatter.formatDistanceNumber(50_000_000.0))
        assertEquals(2.75, ExerciseMetricsFormatter.parseDecimalInput(" 2,75 ")!!, 0.001)
    }
}
