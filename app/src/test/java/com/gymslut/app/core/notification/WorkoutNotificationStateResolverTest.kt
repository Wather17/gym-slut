package com.gymslut.app.core.notification

import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.feature.workout.RestTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutNotificationStateResolverTest {

    private val session = WorkoutSessionEntity(
        id = 7L,
        workoutNameSnapshot = "Treino A",
        startedAtEpochMs = 100L
    )

    @Test
    fun pendingStateFocusesFirstPendingSetAndReportsProgress() {
        val state = resolve(
            sets = listOf(
                set(id = 1, order = 1, number = 1, completed = false),
                set(id = 2, order = 0, number = 1, completed = true),
                set(id = 3, order = 0, number = 2, completed = false)
            )
        ) as WorkoutNotificationRenderState.PendingSet

        assertEquals(3L, state.set.id)
        assertEquals("Supino", state.set.exerciseNameSnapshot)
        assertEquals(1, state.completedSetsCount)
        assertEquals(3, state.totalSetsCount)
        assertEquals(listOf(0, 1), state.pendingExerciseOrderIndexes)
        assertEquals("80,5 × 10", state.metricsSummary)
    }

    @Test
    fun focusRemainsOnExerciseWithPendingSetsThenFallsForwardWhenItIsComplete() {
        val sets = listOf(
            set(id = 1, order = 0, number = 1, completed = true),
            set(id = 2, order = 0, number = 2, completed = false),
            set(id = 3, order = 1, number = 1, completed = false)
        )
        val focused = resolve(sets, focusedOrder = 0) as WorkoutNotificationRenderState.PendingSet
        assertEquals(2L, focused.set.id)

        val afterCurrentExercise = resolve(
            sets = sets.map { if (it.id == 2L) it.copy(completed = true) else it },
            focusedOrder = 0
        ) as WorkoutNotificationRenderState.PendingSet
        assertEquals(3L, afterCurrentExercise.set.id)
    }

    @Test
    fun timerRemainsVisibleWithoutWorkoutToggleAndHidesWorkoutDetails() {
        val timer = RestTimerState(
            isActive = true,
            exerciseName = "Supino",
            remainingSeconds = 15,
            ownerSessionId = session.id,
            ownerExerciseOrderIndex = 0
        )
        val state = resolve(
            sets = listOf(set(id = 1, order = 0, number = 1, completed = false)),
            timer = timer,
            preferences = WorkoutPreferences(workoutNotificationControlEnabled = false)
        ) as WorkoutNotificationRenderState.RestTimer

        assertEquals(WorkoutNotificationMode.REST_TIMER, state.mode)
        assertNull(state.sessionId)
        assertNull(state.nextSetId)
    }

    @Test
    fun disabledWorkoutAndInactiveTimerResolvesInactive() {
        assertEquals(
            WorkoutNotificationRenderState.Inactive,
            resolve(
                sets = listOf(set(id = 1, order = 0, number = 1, completed = false)),
                preferences = WorkoutPreferences(workoutNotificationControlEnabled = false)
            )
        )
    }

    @Test
    fun allCompletedStateHasNoActionableSeries() {
        val state = resolve(
            sets = listOf(set(id = 1, order = 0, number = 1, completed = true))
        ) as WorkoutNotificationRenderState.AllSetsCompleted
        assertEquals(WorkoutNotificationMode.ALL_COMPLETED, state.mode)
        assertEquals(1, state.completedSetsCount)
        assertEquals(1, state.totalSetsCount)
    }

    @Test
    fun invalidInputErrorIsAttachedToFocusedPendingState() {
        val state = resolve(
            sets = listOf(set(id = 1, order = 0, number = 1, completed = false)),
            error = "Formato inválido"
        ) as WorkoutNotificationRenderState.PendingSet
        assertEquals("Formato inválido", state.lastInputError)
    }

    private fun resolve(
        sets: List<SessionSetEntity>,
        timer: RestTimerState = RestTimerState(),
        preferences: WorkoutPreferences = WorkoutPreferences(),
        focusedOrder: Int? = null,
        error: String? = null
    ) = WorkoutNotificationStateResolver.resolve(
        session = session,
        sets = sets,
        timer = timer,
        preferences = preferences,
        focusedExerciseOrderIndex = focusedOrder,
        lastInputError = error
    )

    private fun set(id: Long, order: Int, number: Int, completed: Boolean) = SessionSetEntity(
        id = id,
        sessionId = session.id,
        exerciseNameSnapshot = if (order == 0) "Supino" else "Remada",
        equipmentNameSnapshot = "Barra",
        exerciseOrderIndex = order,
        setNumber = number,
        weightKg = 80.5,
        reps = 10,
        completed = completed,
        trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS
    )
}
