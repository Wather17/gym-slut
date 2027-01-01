package com.gymslut.app.core.notification

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutNotificationQuickReplyParserTest {

    @Test
    fun weightAndReps_acceptsPairsPartialValuesAndDecimalComma() {
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = 80.0, reps = 10)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "80x10")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = 80.5, reps = 10)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "80,5 x 10")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = 80.0, reps = 10)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "80*10")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = 80.0, reps = 10)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "80 10")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(reps = 12)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "12")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = 82.5)),
            parse(ExerciseTrackingType.WEIGHT_REPS, "82,5kg")
        )
        assertInvalid(ExerciseTrackingType.WEIGHT_REPS, "-2x10")
        assertInvalid(ExerciseTrackingType.WEIGHT_REPS, "10001kg")
        assertInvalid(ExerciseTrackingType.WEIGHT_REPS, "abc")
    }

    @Test
    fun bodyweight_acceptsNonNegativeRepetitions() {
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(reps = 12)),
            parse(ExerciseTrackingType.BODYWEIGHT_REPS, "12")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(reps = 12)),
            parse(ExerciseTrackingType.BODYWEIGHT_REPS, "12 reps")
        )
        assertInvalid(ExerciseTrackingType.BODYWEIGHT_REPS, "-1")
        assertInvalid(ExerciseTrackingType.BODYWEIGHT_REPS, "1.5")
    }

    @Test
    fun duration_acceptsSecondsMinuteUnitsAndClockNotationWithinDay() {
        listOf("45", "45s").forEach { value ->
            assertEquals(
                WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 45)),
                parse(ExerciseTrackingType.DURATION, value)
            )
        }
        listOf("1m30s", "1m 30s", "1:30").forEach { value ->
            assertEquals(
                WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 90)),
                parse(ExerciseTrackingType.DURATION, value)
            )
        }
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 120)),
            parse(ExerciseTrackingType.DURATION, "2m")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 86_400)),
            parse(ExerciseTrackingType.DURATION, "1440:00")
        )
        assertInvalid(ExerciseTrackingType.DURATION, "-45s")
        assertInvalid(ExerciseTrackingType.DURATION, "1:60")
        assertInvalid(ExerciseTrackingType.DURATION, "86401")
        assertInvalid(ExerciseTrackingType.DURATION, "999999999999999999999999999999m")
    }

    @Test
    fun cardioAcceptsMinutesAndOptionalDistanceWithoutOverwritingUnspecifiedMetrics() {
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 1_200)),
            parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "20")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 1_200)),
            parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "20min")
        )
        listOf("20 3,5", "20min 3.5km", "20/3,5").forEach { value ->
            assertEquals(
                WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 1_200, distanceKm = 3.5)),
                parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, value)
            )
        }
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(distanceKm = 3.5)),
            parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "3,5km")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 246)),
            parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "4.1")
        )
        assertEquals(
            WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = 246, distanceKm = 1.0)),
            parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "4,1 1,0km")
        )
        assertInvalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "-20")
        assertInvalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "20 1001")
        assertInvalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "abc")
    }

    @Test
    fun invalidResponsesIncludeShortExpectedFormat() {
        val invalid = parse(ExerciseTrackingType.CARDIO_TIME_DISTANCE, "inválido")
        assertTrue(invalid is WorkoutQuickReplyResult.Invalid)
        assertTrue((invalid as WorkoutQuickReplyResult.Invalid).message.contains("ex: 20 ou 20 3,5"))
    }

    private fun parse(type: ExerciseTrackingType, value: String) =
        WorkoutNotificationQuickReplyParser.parse(type, value)

    private fun assertInvalid(type: ExerciseTrackingType, value: String) {
        assertTrue(parse(type, value) is WorkoutQuickReplyResult.Invalid)
    }
}
