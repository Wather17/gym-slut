package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.SessionWithSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutAnalyticsCalculatorTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 1, 5) // Monday, year boundary.

    @Test
    fun `summarizes week previous week recent sets and active streak`() {
        val sessions = listOf(
            session(1, LocalDate.of(2025, 12, 29), listOf(set(1, 10.0))),
            session(2, LocalDate.of(2026, 1, 5), listOf(set(2, 20.0), set(3, 0.0, completed = false)))
        )
        val result = WorkoutAnalyticsCalculator.calculate(
            sessions, mapOf(10L to MuscleGroup.CHEST), today, zone
        )
        assertEquals(1, result.currentWeek.sessions)
        assertEquals(1, result.currentWeek.completedSets)
        assertEquals(40.0, result.currentWeek.volumeKg, 0.0)
        assertEquals(1, result.previousWeek.sessions)
        assertEquals(2, result.last30DaysSessions)
        assertEquals(2, result.activeWeekStreak)
        assertEquals(2, result.setsByMuscle[MuscleGroup.CHEST])
    }

    @Test
    fun `distribution counts deleted catalog exercise as other and ignores sessions outside local window`() {
        val recent = session(1, today, listOf(set(1, 0.0, exerciseId = null), set(2, 0.0, exerciseId = 999)))
        val old = session(2, today.minusDays(8), listOf(set(3, 0.0)))
        val result = WorkoutAnalyticsCalculator.muscleDistribution(
            listOf(recent, old), emptyMap(), today, zone, 7
        )
        assertEquals(2, result[null])
        assertNull(result[MuscleGroup.CHEST])
    }

    @Test
    fun `streak starts last week when current week has no sessions and skips gaps`() {
        val sessions = listOf(
            session(1, today.minusWeeks(1), emptyList()),
            session(2, today.minusWeeks(2), emptyList()),
            session(3, today.minusWeeks(4), emptyList())
        )
        val result = WorkoutAnalyticsCalculator.calculate(sessions, emptyMap(), today, zone)
        assertEquals(2, result.activeWeekStreak)
    }

    @Test
    fun `completed cardio contributes sessions sets and time but no weighted volume`() {
        val cardio = set(1, 0.0).copy(
            trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            durationSeconds = 1_800,
            distanceKm = 4.0
        )
        val result = WorkoutAnalyticsCalculator.calculate(
            listOf(session(1, today, listOf(cardio))),
            emptyMap(),
            today,
            zone
        )
        assertEquals(1, result.currentWeek.sessions)
        assertEquals(1, result.currentWeek.completedSets)
        assertEquals(3_600L, result.currentWeek.durationSeconds)
        assertEquals(0.0, result.currentWeek.volumeKg, 0.0)
    }

    @Test
    fun `previous comparison requires same template and earlier finish`() {
        val current = workoutSession(3, today, template = 10)
        val previous = workoutSession(2, today.minusDays(1), template = 10)
        val other = workoutSession(1, today.minusDays(2), template = 11)
        assertEquals(2L, WorkoutAnalyticsCalculator.previousComparableSession(current, listOf(other, previous))?.id)
        assertNull(WorkoutAnalyticsCalculator.previousComparableSession(current.copy(workoutTemplateId = null), listOf(previous)))
    }

    private fun session(id: Long, date: LocalDate, sets: List<SessionSetEntity>): SessionWithSets {
        val start = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val workout = WorkoutSessionEntity(id, workoutNameSnapshot = "Treino", startedAtEpochMs = start, finishedAtEpochMs = start + 3_600_000)
        return SessionWithSets(workout, sets.map { it.copy(sessionId = id) })
    }

    private fun workoutSession(id: Long, date: LocalDate, template: Long): WorkoutSessionEntity {
        val start = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        return WorkoutSessionEntity(id, workoutTemplateId = template, workoutNameSnapshot = "Treino", startedAtEpochMs = start, finishedAtEpochMs = start + 60_000)
    }

    private fun set(id: Long, weight: Double, completed: Boolean = true, exerciseId: Long? = 10) =
        SessionSetEntity(
            id = id, sessionId = 0, exerciseId = exerciseId, exerciseNameSnapshot = "Exercício",
            equipmentNameSnapshot = "Barra", exerciseOrderIndex = 0, setNumber = id.toInt(),
            weightKg = weight, reps = 2, completed = completed
        )
}
