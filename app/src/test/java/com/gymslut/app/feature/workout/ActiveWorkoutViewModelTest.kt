package com.gymslut.app.feature.workout

import androidx.lifecycle.SavedStateHandle
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.workout.RestTimerDurationResolver
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveWorkoutViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var sessionRepo: FakeWorkoutSessionRepository
    private lateinit var planRepo: FakeWorkoutPlanRepository
    private lateinit var catalogRepo: FakeWorkoutCatalogRepository
    private lateinit var prefsRepo: FakeWorkoutPreferencesRepository
    private lateinit var notifier: FakeRestNotifier
    private lateinit var serviceController: FakeRestServiceController
    private var nowMs = 1_000L

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        sessionRepo = FakeWorkoutSessionRepository()
        planRepo = FakeWorkoutPlanRepository()
        catalogRepo = FakeWorkoutCatalogRepository()
        prefsRepo = FakeWorkoutPreferencesRepository()
        notifier = FakeRestNotifier()
        serviceController = FakeRestServiceController()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun parseWeight_handlesValidInvalidAndDecimalCommaInputs() {
        assertEquals(80.0, ActiveWorkoutViewModel.parseWeight("80")!!, 0.001)
        assertEquals(82.5, ActiveWorkoutViewModel.parseWeight("82,5")!!, 0.001)
        assertEquals(82.5, ActiveWorkoutViewModel.parseWeight(" 82.5 ")!!, 0.001)
        assertEquals(0.0, ActiveWorkoutViewModel.parseWeight("0")!!, 0.001)
        assertNull(ActiveWorkoutViewModel.parseWeight(""))
        assertNull(ActiveWorkoutViewModel.parseWeight("abc"))
        assertNull(ActiveWorkoutViewModel.parseWeight("-1"))
        assertNull(ActiveWorkoutViewModel.parseWeight("Infinity"))
        assertNull(ActiveWorkoutViewModel.parseWeight("NaN"))
        assertNull(ActiveWorkoutViewModel.parseWeight("1e309"))
        assertNull(ActiveWorkoutViewModel.parseWeight("999999"))
        assertEquals("12.25", formatWeightInput(12.25))
        assertEquals("100", formatWeightInput(100.0))
    }

    @Test
    fun previousReferencesStayFixedWhileEditingAndReloadWhenExerciseIsReplaced() = runTest(testDispatcher) {
        sessionRepo.historyFor(5L).value = listOf(
            historyRow(sessionId = 20L, finishedAt = 2_000L, exerciseName = "Supino Reto", weight = 80.0, reps = 10)
        )
        sessionRepo.historyFor(6L).value = listOf(
            historyRow(sessionId = 21L, finishedAt = 2_100L, exerciseName = "Supino Inclinado", weight = 60.0, reps = 12)
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val originalGroup = vm.uiState.value.exerciseGroups.first()
        assertEquals("80 kg × 10", originalGroup.progressionBySetId.getValue(1L).previousSummary)
        assertEquals(listOf(5L), sessionRepo.historyObservations)

        vm.updateSetWeight(originalGroup.sets.first(), "85")
        vm.updateSetReps(originalGroup.sets.first(), "12")
        runCurrent()
        val editedProgress = vm.uiState.value.exerciseGroups.first().progressionBySetId.getValue(1L)
        assertEquals("80 kg × 10", editedProgress.previousSummary)
        assertEquals(listOf(5L), sessionRepo.historyObservations)

        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets.first(), restSeconds = 0)
        runCurrent()
        assertTrue(vm.uiState.value.exerciseGroups.first().progressionBySetId.getValue(1L).isPr)
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets.first(), restSeconds = 0)
        runCurrent()
        assertFalse(vm.uiState.value.exerciseGroups.first().progressionBySetId.getValue(1L).isPr)

        vm.replaceExercise(originalGroup, newExerciseId = 6L, alsoUpdateTemplate = false)
        advanceUntilIdle()
        val replacedGroup = vm.uiState.value.exerciseGroups.first()
        assertEquals(6L, replacedGroup.exerciseId)
        assertEquals("60 kg × 12", replacedGroup.progressionBySetId.values.first().previousSummary)
        assertEquals(listOf(5L, 6L), sessionRepo.historyObservations)
        job.cancel()
    }

    @Test
    fun progressionSuggestionCanBeRevertedOnlyForPendingSets() = runTest(testDispatcher) {
        planRepo.exercises = listOf(planRepo.exercises.single().copy(targetRepsMin = 8))
        sessionRepo.setsFlow.value = listOf(
            SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 1, 82.5, 8),
            SessionSetEntity(2L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 2, 90.0, 5, completed = true)
        )
        sessionRepo.historyFor(5L).value = listOf(
            historyRow(20L, 2_000L, "Supino Reto", 80.0, 12, setNumber = 1),
            historyRow(20L, 2_000L, "Supino Reto", 80.0, 12, setNumber = 2),
            historyRow(19L, 1_500L, "Supino Reto", 80.0, 12, setNumber = 1),
            historyRow(19L, 1_500L, "Supino Reto", 80.0, 12, setNumber = 2)
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val fixedClock = object : com.gymslut.app.core.time.CurrentTimeProvider {
            override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(5_000L)
        }
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            currentTimeProvider = fixedClock
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val group = vm.uiState.value.exerciseGroups.single()
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD, group.progressionSuggestion?.guidance)
        assertEquals(82.5, group.progressionSuggestion?.suggestedWeightKg ?: 0.0, 0.0)

        vm.keepPreviousProgression(group.exerciseOrderIndex)
        advanceUntilIdle()
        val restored = vm.uiState.value.exerciseGroups.single().sets
        assertNull(vm.uiState.value.exerciseGroups.single().progressionSuggestion)
        assertEquals(80.0, restored[0].weightKg, 0.0)
        assertEquals(12, restored[0].reps)
        assertEquals(90.0, restored[1].weightKg, 0.0)
        assertEquals(5, restored[1].reps)
        assertTrue(restored[1].completed)
        job.cancel()
    }

    @Test
    fun keepPreviousProgression_usesLastPreviousSetAsFallbackForExtraPendingSets() = runTest(testDispatcher) {
        planRepo.exercises = listOf(planRepo.exercises.single().copy(targetSets = 3, targetRepsMin = 8))
        sessionRepo.setsFlow.value = listOf(
            SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 1, 82.5, 8),
            SessionSetEntity(2L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 2, 82.5, 8),
            SessionSetEntity(3L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 3, 90.0, 5, completed = true)
        )
        sessionRepo.historyFor(5L).value = listOf(
            historyRow(20L, 2_000L, "Supino Reto", 80.0, 12, setNumber = 1)
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            currentTimeProvider = object : com.gymslut.app.core.time.CurrentTimeProvider {
                override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(5_000L)
            }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val group = vm.uiState.value.exerciseGroups.single()
        vm.keepPreviousProgression(group.exerciseOrderIndex)
        advanceUntilIdle()

        val restored = vm.uiState.value.exerciseGroups.single().sets
        assertEquals(80.0, restored[0].weightKg, 0.0)
        assertEquals(12, restored[0].reps)
        assertEquals(80.0, restored[1].weightKg, 0.0)
        assertEquals(12, restored[1].reps)
        assertEquals(90.0, restored[2].weightKg, 0.0)
        assertEquals(5, restored[2].reps)
        assertTrue(restored[2].completed)
        job.cancel()
    }

    @Test
    fun dismissedProgression_persistsAcrossViewModelRecreationAndClearsOnFinishOrDiscard() = runTest(testDispatcher) {
        planRepo.exercises = listOf(planRepo.exercises.single().copy(targetRepsMin = 8))
        sessionRepo.setsFlow.value = listOf(
            SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 1, 82.5, 8),
            SessionSetEntity(2L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 2, 82.5, 8)
        )
        sessionRepo.historyFor(5L).value = listOf(
            historyRow(20L, 2_000L, "Supino Reto", 80.0, 12, setNumber = 1),
            historyRow(20L, 2_000L, "Supino Reto", 80.0, 12, setNumber = 2),
            historyRow(19L, 1_500L, "Supino Reto", 80.0, 12, setNumber = 1),
            historyRow(19L, 1_500L, "Supino Reto", 80.0, 12, setNumber = 2)
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val fixedClock = object : com.gymslut.app.core.time.CurrentTimeProvider {
            override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(5_000L)
        }
        val vm1 = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            currentTimeProvider = fixedClock
        )
        val job1 = launch { vm1.uiState.collect() }
        advanceUntilIdle()
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
            vm1.uiState.value.exerciseGroups.single().progressionSuggestion?.guidance
        )
        vm1.keepPreviousProgression(0)
        advanceUntilIdle()
        job1.cancel()

        // Recria ViewModel para a mesma sessão: sugestão deve continuar oculta.
        val vm2 = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            currentTimeProvider = fixedClock
        )
        val job2 = launch { vm2.uiState.collect() }
        advanceUntilIdle()
        assertNull(vm2.uiState.value.exerciseGroups.single().progressionSuggestion)

        // Finalizar limpa o estado da sessão no PreferencesRepository.
        sessionRepo.setsFlow.value = sessionRepo.setsFlow.value.map { it.copy(completed = true) }
        vm2.finishWorkout {}
        advanceUntilIdle()
        assertEquals(emptySet<Long>(), prefsRepo.observeDismissedProgressionExerciseIds(1L).first())
        assertEquals(mapOf(5L to 1L), prefsRepo.observeProgressionCooldownSessions().first())
        job2.cancel()

        // Novo descarte em outra sessão também limpa corretamente.
        prefsRepo.dismissProgressionExercise(2L, 5L)
        val vm3 = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 2L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job3 = launch { vm3.uiState.collect() }
        advanceUntilIdle()
        assertNull(vm3.uiState.value.exerciseGroups.single().progressionSuggestion)
        vm3.discardWorkout {}
        advanceUntilIdle()
        assertEquals(emptySet<Long>(), prefsRepo.observeDismissedProgressionExerciseIds(2L).first())
        assertEquals(mapOf(5L to 1L), prefsRepo.observeProgressionCooldownSessions().first())
        job3.cancel()
    }

    @Test
    fun editWeightRepsTimerControlsAddRemoveAndFinish_workAsExpected() = runTest(testDispatcher) {
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        var scheduleCalls = 0
        val recordingScheduler = object : com.gymslut.app.core.cloud.CloudBackupScheduler {
            override suspend fun schedulePostWorkoutBackup(): Boolean {
                scheduleCalls++
                return true
            }
            override suspend fun syncPeriodicSchedule() = Unit
            override fun cancelAll() = Unit
        }
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            cloudBackupScheduler = recordingScheduler
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.exerciseGroups.size)
        val group = vm.uiState.value.exerciseGroups.first()
        assertEquals(90, group.restSeconds)
        assertEquals(2, group.sets.size)

        // Entradas inválidas são ignoradas sem alterar valores existentes
        val firstSet = group.sets.first()
        vm.updateSetWeight(firstSet, "-5")
        vm.updateSetWeight(firstSet, "abc")
        vm.updateSetReps(firstSet, "-2")
        vm.updateSetReps(firstSet, "xyz")
        runCurrent()
        assertEquals(80.0, vm.uiState.value.exerciseGroups.first().sets.first().weightKg, 0.001)
        assertEquals(10, vm.uiState.value.exerciseGroups.first().sets.first().reps)

        vm.updateSetWeight(firstSet, "82,5")
        runCurrent()
        assertEquals(82.5, vm.uiState.value.exerciseGroups.first().sets.first().weightKg, 0.001)

        vm.updateSetReps(vm.uiState.value.exerciseGroups.first().sets.first(), "12")
        runCurrent()
        assertEquals(12, vm.uiState.value.exerciseGroups.first().sets.first().reps)

        // restSeconds == 0 não inicia timer
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 0)
        runCurrent()
        assertFalse(vm.timerState.value.isActive)

        // Desmarcar série não inicia timer
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 90)
        runCurrent()
        assertFalse(vm.timerState.value.isActive)

        // Marcar série com restSeconds > 0 inicia timer e suporta +15s, pausa, retomada, notificação e skip
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets.first(), group.restSeconds)
        runCurrent()
        assertEquals(1, vm.uiState.value.completedSetsCount)
        assertTrue(vm.timerState.value.isActive)
        assertEquals(90, vm.timerState.value.remainingSeconds)

        vm.addTimerSeconds(15)
        runCurrent()
        assertEquals(105, vm.timerState.value.remainingSeconds)

        vm.toggleTimerPause()
        runCurrent()
        assertTrue(vm.timerState.value.isPaused)

        vm.toggleTimerPause()
        runCurrent()
        assertFalse(vm.timerState.value.isPaused)

        vm.skipTimer()
        runCurrent()
        assertFalse(vm.timerState.value.isActive)

        // Deixar o timer expirar naturalmente dispara notificação
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 2)
        runCurrent()
        nowMs += 2_000L
        advanceTimeBy(2_500L)
        runCurrent()
        assertEquals(listOf("Supino Reto"), notifier.notified)

        vm.addExtraSet(0)
        runCurrent()
        assertEquals(3, vm.uiState.value.totalSetsCount)

        val extraSetId = vm.uiState.value.exerciseGroups.first().sets.last().id
        vm.removeSet(extraSetId)
        runCurrent()
        assertEquals(2, vm.uiState.value.totalSetsCount)

        var finished = false
        vm.finishWorkout { finished = true }
        advanceUntilIdle()
        assertTrue(finished)
        assertFalse(vm.timerState.value.isActive)
        assertNotNull(sessionRepo.sessionFlow.value?.finishedAtEpochMs)
        assertEquals(1, scheduleCalls)
        job.cancel()
    }

    @Test
    fun sessionWithoutTemplate_usesDefaultRestSecondsAndDiscardCancelsTimer() = runTest(testDispatcher) {
        sessionRepo.sessionFlow.value = WorkoutSessionEntity(1L, null, null, "Treino Antigo", 1000L, null)
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val group = vm.uiState.value.exerciseGroups.first()
        assertEquals(ActiveWorkoutViewModel.DEFAULT_REST_SECONDS, group.restSeconds)

        vm.toggleSetCompleted(group.sets.first(), group.restSeconds)
        runCurrent()
        assertTrue(vm.timerState.value.isActive)

        var discarded = false
        vm.discardWorkout { discarded = true }
        advanceUntilIdle()
        assertTrue(discarded)
        assertFalse(vm.timerState.value.isActive)
        assertNull(sessionRepo.sessionFlow.value)
        job.cancel()
    }

    @Test
    fun concurrentStaleSetUpdatesAndTemplateReorder_doNotOverwriteFieldsOrMismatchRest() = runTest(testDispatcher) {
        // Template tem outro exercício (id=99, rest=180s) na posição 0 e o exercício da sessão (id=5, rest=75s) na posição 1
        planRepo.exercises = listOf(
            WorkoutExerciseDetail(1L, 10L, 99L, 0, 3, 10, 180, "Outro", "Máquina"),
            WorkoutExerciseDetail(2L, 10L, 5L, 1, 2, 10, 75, "Supino Reto", "Supino Reto")
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val group = vm.uiState.value.exerciseGroups.first()
        // Deve usar 75s do exercício id=5, nunca 180s do exercício id=99 que ocupou a posição 0
        assertEquals(75, group.restSeconds)

        // Passa o MESMO snapshot obsoleto para peso, reps e conclusão antes do Flow re-emitir
        val staleSet = group.sets.first()
        vm.updateSetWeight(staleSet, "95,5")
        vm.updateSetReps(staleSet, "15")
        vm.toggleSetCompleted(staleSet, group.restSeconds)
        runCurrent()

        val updated = vm.uiState.value.exerciseGroups.first().sets.first()
        assertEquals(95.5, updated.weightKg, 0.001)
        assertEquals(15, updated.reps)
        assertTrue(updated.completed)
        assertNotNull(updated.completedAtEpochMs)

        // Duplo clique em finishWorkout executa apenas uma vez enquanto em andamento
        var finishCallbacks = 0
        vm.finishWorkout { finishCallbacks++ }
        vm.finishWorkout { finishCallbacks++ }
        advanceUntilIdle()
        assertEquals(1, finishCallbacks)

        job.cancel()
    }

    @Test
    fun workoutPreferencesDisabled_skipsAutoStartAndDisablesRestVibration() = runTest(testDispatcher) {
        prefsRepo.setAutoStartRestTimer(false)
        prefsRepo.setRestTimerVibrationEnabled(false)
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val firstSet = vm.uiState.value.exerciseGroups.first().sets.first()
        vm.toggleSetCompleted(firstSet, 90)
        runCurrent()
        assertTrue(vm.uiState.value.exerciseGroups.first().sets.first().completed)
        assertFalse(vm.timerState.value.isActive)

        // Reabilita autoStart com vibração desligada -> alerta chega com vibrate=false
        prefsRepo.setAutoStartRestTimer(true)
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 2)
        runCurrent()
        assertTrue(vm.timerState.value.isActive)
        nowMs += 2_000L
        advanceTimeBy(2_500L)
        runCurrent()
        assertEquals(listOf("Supino Reto" to false), notifier.notifiedWithVibrate)

        // Recriar ViewModel mantém timer em andamento (sobrevive à navegação para outra aba)
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 60)
        runCurrent()
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups.first().sets[1], 60)
        runCurrent()
        assertTrue(vm.timerState.value.isActive)

        val recreatedVm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        assertTrue(recreatedVm.timerState.value.isActive)
        assertEquals(60, recreatedVm.timerState.value.remainingSeconds)
        recreatedVm.skipTimer()
        job.cancel()
    }

    @Test
    fun restTimerDurationResolver_overridesAutoStartDuration() = runTest(testDispatcher) {
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager,
            RestTimerDurationResolver { defaultSeconds -> if (defaultSeconds > 0) 5 else 0 }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val firstSet = vm.uiState.value.exerciseGroups.first().sets.first()
        vm.toggleSetCompleted(firstSet, 90)
        runCurrent()

        assertTrue(vm.timerState.value.isActive)
        assertEquals(5, vm.timerState.value.remainingSeconds)
        assertEquals("Supino Reto", vm.timerState.value.exerciseName)

        vm.skipTimer()
        job.cancel()
    }

    @Test
    fun completionHandler_usesInjectedResolverAndCurrentTimeProvider() = runTest(testDispatcher) {
        val fakeEpochMs = 1_750_000_000_000L
        val fakeClock = object : com.gymslut.app.core.time.CurrentTimeProvider {
            override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(fakeEpochMs)
        }
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val handler = com.gymslut.app.core.notification.WorkoutSetCompletionHandler(
            sessionRepository = sessionRepo,
            preferencesRepository = prefsRepo,
            restTimerSessionManager = timerManager,
            restTimerDurationResolver = RestTimerDurationResolver { defaultSeconds -> if (defaultSeconds > 0) 7 else 0 },
            currentTimeProvider = fakeClock
        )
        val vm = ActiveWorkoutViewModel(
            savedStateHandle = SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepository = sessionRepo,
            planRepository = planRepo,
            catalogRepository = catalogRepo,
            preferencesRepository = prefsRepo,
            restTimerSessionManager = timerManager,
            restTimerDurationResolver = RestTimerDurationResolver { defaultSeconds -> if (defaultSeconds > 0) 7 else 0 },
            workoutSetCompletionHandler = handler,
            currentTimeProvider = fakeClock
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val firstSet = vm.uiState.value.exerciseGroups.first().sets.first()
        vm.toggleSetCompleted(firstSet, 90)
        runCurrent()

        val updated = sessionRepo.observeSetsForSession(1L).first().first { it.id == firstSet.id }
        assertTrue(updated.completed)
        assertEquals(fakeEpochMs, updated.completedAtEpochMs)
        assertTrue(vm.timerState.value.isActive)
        assertEquals(7, vm.timerState.value.remainingSeconds)

        var finished = false
        vm.finishWorkout { finished = true }
        runCurrent()
        assertTrue(finished)
        assertEquals(fakeEpochMs, sessionRepo.observeSession(1L).first()?.finishedAtEpochMs)

        vm.skipTimer()
        job.cancel()
    }

    @Test
    fun catalogSearchAndFilterAndResetWorkInActiveWorkout() = runTest(testDispatcher) {
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.catalogExercises.size)

        vm.updatePickerSearch("Supino")
        runCurrent()
        assertEquals(listOf("Supino Reto", "Supino Inclinado com Halteres"), vm.uiState.value.catalogExercises.map { it.exercise.name })

        vm.selectPickerMuscle(MuscleGroup.BACK)
        runCurrent()
        assertTrue(vm.uiState.value.catalogExercises.isEmpty())

        vm.resetPickerFilters()
        runCurrent()
        assertEquals("", vm.uiState.value.pickerSearchQuery)
        assertNull(vm.uiState.value.pickerMuscleFilter)
        assertEquals(3, vm.uiState.value.catalogExercises.size)

        job.cancel()
    }

    @Test
    fun replaceExercise_preservesRestAcrossRecreationAndCancelsOnlyOwnedTimer() = runTest(testDispatcher) {
        sessionRepo.setsFlow.value = listOf(
            SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Banco Reto", 0, 1, 80.0, 10, restSeconds = 90),
            SessionSetEntity(2L, 1L, 5L, "Supino Reto", "Banco Reto", 0, 2, 80.0, 10, restSeconds = 90),
            SessionSetEntity(3L, 1L, 7L, "Puxada Frontal", "Polia Alta", 1, 1, 60.0, 12, restSeconds = 60)
        )
        planRepo.exercises = listOf(
            WorkoutExerciseDetail(1L, 10L, 5L, 0, 2, 10, 90, "Supino Reto", "Banco Reto"),
            WorkoutExerciseDetail(2L, 10L, 7L, 1, 1, 12, 60, "Puxada Frontal", "Polia Alta")
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canDeleteExercise)
        val firstGroup = vm.uiState.value.exerciseGroups[0]
        val secondGroup = vm.uiState.value.exerciseGroups[1]
        assertTrue(firstGroup.existsInTemplate)

        // Timer ativo no card 1 não deve ser cancelado ao substituir card 0
        vm.toggleSetCompleted(secondGroup.sets.first(), secondGroup.restSeconds)
        runCurrent()
        assertTrue(vm.timerState.value.isActive)
        assertEquals(1, vm.timerState.value.ownerExerciseOrderIndex)

        vm.replaceExercise(firstGroup, newExerciseId = 6L, alsoUpdateTemplate = true)
        runCurrent()
        assertTrue(vm.timerState.value.isActive)
        assertEquals(listOf(Triple(10L, 5L, 6L)), sessionRepo.templateReplacements)

        val replacedGroup = vm.uiState.value.exerciseGroups[0]
        assertEquals(6L, replacedGroup.exerciseId)
        assertEquals("Supino Inclinado com Halteres", replacedGroup.exerciseName)
        assertEquals(90, replacedGroup.restSeconds)

        // Recriar ViewModel mantém descanso herdado mesmo após substituição
        val recreatedVm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val recreatedJob = launch { recreatedVm.uiState.collect() }
        advanceUntilIdle()
        assertEquals(90, recreatedVm.uiState.value.exerciseGroups[0].restSeconds)

        // Timer ativo NO card substituído é cancelado
        recreatedVm.toggleSetCompleted(recreatedVm.uiState.value.exerciseGroups[0].sets.first(), 90)
        runCurrent()
        assertEquals(0, recreatedVm.timerState.value.ownerExerciseOrderIndex)

        recreatedVm.replaceExercise(recreatedVm.uiState.value.exerciseGroups[0], newExerciseId = 5L, alsoUpdateTemplate = false)
        runCurrent()
        assertFalse(recreatedVm.timerState.value.isActive)

        recreatedJob.cancel()
        job.cancel()
    }

    @Test
    fun removeExercise_blocksLastItemShiftsEarlierTimerOwnerAndCancelsOwnedTimer() = runTest(testDispatcher) {
        sessionRepo.setsFlow.value = listOf(
            SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Banco Reto", 0, 1, 80.0, 10, restSeconds = 90),
            SessionSetEntity(2L, 1L, 7L, "Puxada Frontal", "Polia Alta", 1, 1, 60.0, 12, restSeconds = 60)
        )
        planRepo.exercises = listOf(
            WorkoutExerciseDetail(1L, 10L, 5L, 0, 1, 10, 90, "Supino Reto", "Banco Reto"),
            WorkoutExerciseDetail(2L, 10L, 7L, 1, 1, 12, 60, "Puxada Frontal", "Polia Alta")
        )
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        // Timer no exercício 1 -> remover exercício 0 reindexa ownerExerciseOrderIndex para 0 sem cancelar
        vm.toggleSetCompleted(vm.uiState.value.exerciseGroups[1].sets.first(), 60)
        runCurrent()
        assertEquals(1, vm.timerState.value.ownerExerciseOrderIndex)

        vm.removeExercise(vm.uiState.value.exerciseGroups[0], alsoUpdateTemplate = false)
        runCurrent()
        assertEquals(1, vm.uiState.value.exerciseGroups.size)
        assertFalse(vm.uiState.value.canDeleteExercise)
        assertTrue(vm.timerState.value.isActive)
        assertEquals(0, vm.timerState.value.ownerExerciseOrderIndex)

        // Último exercício não pode ser excluído
        vm.removeExercise(vm.uiState.value.exerciseGroups[0], alsoUpdateTemplate = true)
        runCurrent()
        assertEquals(1, vm.uiState.value.exerciseGroups.size)

        // Com 2 exercícios novamente, excluir o exercício dono do timer o cancela e respeita template
        sessionRepo.setsFlow.value = sessionRepo.setsFlow.value + SessionSetEntity(
            3L, 1L, 5L, "Supino Reto", "Banco Reto", 1, 1, 80.0, 10, restSeconds = 90
        )
        runCurrent()
        assertTrue(vm.uiState.value.canDeleteExercise)
        vm.removeExercise(vm.uiState.value.exerciseGroups[0], alsoUpdateTemplate = true)
        runCurrent()
        assertFalse(vm.timerState.value.isActive)
        assertEquals(listOf(10L to 7L), sessionRepo.templateRemovals)

        job.cancel()
    }

    @Test
    fun adaptiveTrackingSets_updateDurationCardioMinutesAndDistance_andZeroRestDoesNotStartTimer() = runTest(testDispatcher) {
        val durationSet = SessionSetEntity(
            id = 10L, sessionId = 1L, exerciseId = 5L,
            exerciseNameSnapshot = "Prancha", equipmentNameSnapshot = "Peso Corporal",
            exerciseOrderIndex = 0, setNumber = 1, weightKg = 0.0, reps = 1,
            restSeconds = 45,
            trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION,
            durationSeconds = 45
        )
        val cardioSet = SessionSetEntity(
            id = 11L, sessionId = 1L, exerciseId = 6L,
            exerciseNameSnapshot = "Esteira", equipmentNameSnapshot = "Esteira",
            exerciseOrderIndex = 1, setNumber = 1, weightKg = 0.0, reps = 1,
            restSeconds = 0,
            trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            durationSeconds = 1200, distanceKm = 2.5
        )
        sessionRepo.setsFlow.value = listOf(durationSet, cardioSet)

        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION, vm.uiState.value.exerciseGroups[0].trackingType)
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE, vm.uiState.value.exerciseGroups[1].trackingType)

        vm.updateSetDurationSeconds(durationSet, "60")
        vm.updateSetCardioMinutes(cardioSet, "25,5")
        vm.updateSetDistanceKm(cardioSet, "3,2")
        runCurrent()

        assertEquals(60, sessionRepo.setsFlow.value.first { it.id == 10L }.durationSeconds)
        assertEquals(1530, sessionRepo.setsFlow.value.first { it.id == 11L }.durationSeconds)
        assertEquals(3.2, sessionRepo.setsFlow.value.first { it.id == 11L }.distanceKm!!, 0.001)

        // Limpar distância grava null
        vm.updateSetDistanceKm(cardioSet, "   ")
        runCurrent()
        assertEquals(null, sessionRepo.setsFlow.value.first { it.id == 11L }.distanceKm)

        // Cardio com restSeconds = 0 não inicia timer ao marcar OK
        vm.toggleSetCompleted(cardioSet, restSeconds = 0)
        runCurrent()
        assertFalse(vm.timerState.value.isActive)

        job.cancel()
    }

    @Test
    fun addExercise_appendsGroupAndRespectsClosingGuard() = runTest(testDispatcher) {
        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.exerciseGroups.size)

        vm.addExercise(exerciseId = 99L, targetSets = 3, restSeconds = 60, alsoUpdateTemplate = true)
        advanceUntilIdle()

        assertEquals(1, sessionRepo.addExerciseCalls)
        assertEquals(2, vm.uiState.value.exerciseGroups.size)
        assertEquals(3, vm.uiState.value.exerciseGroups[1].sets.size)
        assertEquals(listOf(Triple(10L, 99L, 3 to 60)), sessionRepo.templateAdditions)

        // Enquanto finishWorkout está em andamento, novas adições são ignoradas
        vm.finishWorkout {}
        vm.addExercise(exerciseId = 100L, targetSets = 2, restSeconds = 45, alsoUpdateTemplate = false)
        advanceUntilIdle()
        assertEquals(1, sessionRepo.addExerciseCalls)

        job.cancel()
    }

    @Test
    fun keepPreviousProgression_skipsWarmupSets_andPreviousHistoryUsesLowestOrderIndex() = runTest(testDispatcher) {
        val warmup = SessionSetEntity(
            id = 1L, sessionId = 1L, exerciseId = 5L,
            exerciseNameSnapshot = "Supino", equipmentNameSnapshot = "Barra",
            exerciseOrderIndex = 0, setNumber = 1, weightKg = 40.0, reps = 10,
            restSeconds = 60, completed = false,
            setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP
        )
        val working = SessionSetEntity(
            id = 2L, sessionId = 1L, exerciseId = 5L,
            exerciseNameSnapshot = "Supino", equipmentNameSnapshot = "Barra",
            exerciseOrderIndex = 0, setNumber = 2, weightKg = 105.0, reps = 8,
            restSeconds = 90, completed = false,
            setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING
        )
        sessionRepo.setsFlow.value = listOf(warmup, working)
        sessionRepo.historyFor(5L).value = listOf(
            com.gymslut.app.data.model.ExerciseHistoryRow(
                sessionId = 9L, workoutNameSnapshot = "A",
                startedAtEpochMs = 1_000L, finishedAtEpochMs = 2_000L,
                exerciseNameSnapshot = "Supino", equipmentNameSnapshot = "Barra",
                exerciseOrderIndex = 0, setNumber = 1, weightKg = 100.0, reps = 8,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS,
                setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING
            ),
            com.gymslut.app.data.model.ExerciseHistoryRow(
                sessionId = 9L, workoutNameSnapshot = "A",
                startedAtEpochMs = 1_000L, finishedAtEpochMs = 2_000L,
                exerciseNameSnapshot = "Supino", equipmentNameSnapshot = "Barra",
                exerciseOrderIndex = 3, setNumber = 1, weightKg = 70.0, reps = 12,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS,
                setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING
            )
        )

        val timerManager = RestTimerSessionManager(
            ElapsedTimeProvider { nowMs },
            prefsRepo,
            notifier,
            serviceController,
            backgroundScope
        )
        val vm = ActiveWorkoutViewModel(
            SavedStateHandle(mapOf("sessionId" to 1L)),
            sessionRepo,
            planRepo,
            catalogRepo,
            prefsRepo,
            timerManager
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val prev = vm.uiState.value.exerciseGroups.first().previousSessionSets
        assertEquals(1, prev.size)
        assertEquals(100.0, prev.single().weightKg, 0.001)

        vm.keepPreviousProgression(exerciseOrderIndex = 0)
        advanceUntilIdle()

        assertEquals(40.0, sessionRepo.setsFlow.value.first { it.id == 1L }.weightKg, 0.001)
        assertEquals(100.0, sessionRepo.setsFlow.value.first { it.id == 2L }.weightKg, 0.001)

        job.cancel()
    }

    private class FakeRestServiceController : RestTimerServiceController {
        var starts = 0
        var stops = 0
        override fun start() {
            starts++
        }

        override fun stop() {
            stops++
        }
    }

    private class FakeRestNotifier : RestAlertNotifier {
        val notified = mutableListOf<String>()
        val notifiedWithVibrate = mutableListOf<Pair<String, Boolean>>()
        override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) {
            notified += exerciseName
            notifiedWithVibrate += exerciseName to vibrate
        }

        override fun cancelNotification() = Unit
    }

    private class FakeWorkoutPreferencesRepository : PreferencesRepository {
        private val workoutFlow = MutableStateFlow(WorkoutPreferences())
        private val dismissedBySession = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())
        private val cooldownByExercise = MutableStateFlow<Map<Long, Long>>(emptyMap())
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DARK)
        override val workoutPreferences: Flow<WorkoutPreferences> = workoutFlow
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) {
            workoutFlow.value = workoutFlow.value.copy(keepScreenOn = enabled)
        }

        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
            workoutFlow.value = workoutFlow.value.copy(hapticFeedbackEnabled = enabled)
        }

        override suspend fun setAutoStartRestTimer(enabled: Boolean) {
            workoutFlow.value = workoutFlow.value.copy(autoStartRestTimer = enabled)
        }

        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) {
            workoutFlow.value = workoutFlow.value.copy(restTimerVibrationEnabled = enabled)
        }

        override fun observeDismissedProgressionExerciseIds(sessionId: Long): Flow<Set<Long>> =
            dismissedBySession.map { it[sessionId].orEmpty() }

        override suspend fun dismissProgressionExercise(sessionId: Long, exerciseId: Long) {
            val current = dismissedBySession.value
            dismissedBySession.value = current + (sessionId to (current[sessionId].orEmpty() + exerciseId))
        }

        override suspend fun clearDismissedProgressionForSession(sessionId: Long) {
            dismissedBySession.value = dismissedBySession.value - sessionId
        }

        override fun observeProgressionCooldownSessions(): Flow<Map<Long, Long>> = cooldownByExercise
        override suspend fun setProgressionCooldownSession(exerciseId: Long, sessionId: Long) {
            cooldownByExercise.value = cooldownByExercise.value + (exerciseId to sessionId)
        }
        override suspend fun clearProgressionCooldownSession(exerciseId: Long) {
            cooldownByExercise.value = cooldownByExercise.value - exerciseId
        }
        override suspend fun clearAllProgressionCooldowns() {
            cooldownByExercise.value = emptyMap()
        }
    }

    private class FakeWorkoutSessionRepository : SessionRepository {
        val sessionFlow = MutableStateFlow<WorkoutSessionEntity?>(
            WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1000L, null)
        )
        val setsFlow = MutableStateFlow(
            listOf(
                SessionSetEntity(1L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 1, 80.0, 10),
                SessionSetEntity(2L, 1L, 5L, "Supino Reto", "Supino Reto", 0, 2, 80.0, 10)
            )
        )
        val templateReplacements = mutableListOf<Triple<Long, Long?, Long>>()
        val templateRemovals = mutableListOf<Pair<Long, Long?>>()
        val historyObservations = mutableListOf<Long>()
        private val historyFlows = mutableMapOf<Long, MutableStateFlow<List<ExerciseHistoryRow>>>()
        private var nextId = 10L

        fun historyFor(exerciseId: Long): MutableStateFlow<List<ExerciseHistoryRow>> =
            historyFlows.getOrPut(exerciseId) { MutableStateFlow(emptyList()) }

        override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> = sessionFlow
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> = flowOf(emptyList())
        override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> = flowOf(emptyList())
        override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> {
            historyObservations += exerciseId
            return historyFor(exerciseId)
        }
        override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> = sessionFlow
        override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> = setsFlow

        override suspend fun startWorkoutSession(workoutTemplateId: Long, startedAtEpochMs: Long) = 1L

        override suspend fun updateSet(set: SessionSetEntity) {
            setsFlow.value = setsFlow.value.map { if (it.id == set.id) set else it }
        }

        override suspend fun updateSetWeight(setId: Long, weightKg: Double) {
            setsFlow.value = setsFlow.value.map { if (it.id == setId) it.copy(weightKg = weightKg) else it }
        }

        override suspend fun updateSetReps(setId: Long, reps: Int) {
            setsFlow.value = setsFlow.value.map { if (it.id == setId) it.copy(reps = reps) else it }
        }

        override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) {
            setsFlow.value = setsFlow.value.map { if (it.id == setId) it.copy(durationSeconds = durationSeconds) else it }
        }

        override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) {
            setsFlow.value = setsFlow.value.map { if (it.id == setId) it.copy(distanceKm = distanceKm) else it }
        }

        override suspend fun updateSetCompleted(
            setId: Long,
            completed: Boolean,
            completedAtEpochMs: Long?
        ) {
            setsFlow.value = setsFlow.value.map {
                if (it.id == setId) it.copy(completed = completed, completedAtEpochMs = completedAtEpochMs) else it
            }
        }

        override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int): Long {
            val last = setsFlow.value.last { it.exerciseOrderIndex == exerciseOrderIndex }
            val id = nextId++
            setsFlow.value = setsFlow.value + last.copy(id = id, setNumber = last.setNumber + 1, completed = false)
            return id
        }

        override suspend fun removeSet(setId: Long) {
            setsFlow.value = setsFlow.value.filterNot { it.id == setId }
        }

        override suspend fun replaceSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            newExerciseId: Long,
            fallbackRestSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) {
            val catalog = catalogExercisesFixture.first { it.exercise.id == newExerciseId }
            val currentGroup = setsFlow.value.filter { it.exerciseOrderIndex == exerciseOrderIndex }
            val preservedRest = currentGroup.firstOrNull()?.restSeconds ?: fallbackRestSeconds
            val oldExerciseId = currentGroup.firstOrNull()?.exerciseId
            val replacementSets = currentGroup.indices.map { idx ->
                SessionSetEntity(
                    id = nextId++,
                    sessionId = sessionId,
                    exerciseId = newExerciseId,
                    exerciseNameSnapshot = catalog.exercise.name,
                    equipmentNameSnapshot = catalog.equipmentName,
                    exerciseOrderIndex = exerciseOrderIndex,
                    setNumber = idx + 1,
                    weightKg = 0.0,
                    reps = currentGroup[idx].reps,
                    completed = false,
                    completedAtEpochMs = null,
                    restSeconds = preservedRest
                )
            }
            setsFlow.value = (setsFlow.value.filterNot { it.exerciseOrderIndex == exerciseOrderIndex } + replacementSets)
                .sortedWith(compareBy({ it.exerciseOrderIndex }, { it.setNumber }))
            if (alsoUpdateTemplate) {
                sessionFlow.value?.workoutTemplateId?.let { templateId ->
                    templateReplacements += Triple(templateId, oldExerciseId, newExerciseId)
                }
            }
        }

        override suspend fun removeSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            alsoUpdateTemplate: Boolean
        ) {
            val removedGroup = setsFlow.value.filter { it.exerciseOrderIndex == exerciseOrderIndex }
            val oldExerciseId = removedGroup.firstOrNull()?.exerciseId
            val remainingGroups = setsFlow.value
                .filterNot { it.exerciseOrderIndex == exerciseOrderIndex }
                .groupBy { it.exerciseOrderIndex }
                .toSortedMap()
                .values
                .flatMapIndexed { newOrder, list ->
                    list.map { it.copy(exerciseOrderIndex = newOrder) }
                }
            setsFlow.value = remainingGroups
            if (alsoUpdateTemplate) {
                sessionFlow.value?.workoutTemplateId?.let { templateId ->
                    templateRemovals += templateId to oldExerciseId
                }
            }
        }

        var addExerciseCalls = 0
        val templateAdditions = mutableListOf<Triple<Long, Long, Pair<Int, Int>>>()

        override suspend fun addSessionExercise(
            sessionId: Long,
            exerciseId: Long,
            targetSets: Int,
            restSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) {
            addExerciseCalls++
            val nextOrder = (setsFlow.value.maxOfOrNull { it.exerciseOrderIndex } ?: -1) + 1
            val nextIdBase = (setsFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L
            val newSets = (1..targetSets).map { setNumber ->
                SessionSetEntity(
                    id = nextIdBase + setNumber - 1,
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    exerciseNameSnapshot = "Exercicio $exerciseId",
                    equipmentNameSnapshot = "Equipamento",
                    exerciseOrderIndex = nextOrder,
                    setNumber = setNumber,
                    weightKg = 0.0,
                    reps = 10,
                    completed = false,
                    completedAtEpochMs = null,
                    restSeconds = restSeconds
                )
            }
            setsFlow.value = setsFlow.value + newSets
            if (alsoUpdateTemplate) {
                sessionFlow.value?.workoutTemplateId?.let { templateId ->
                    templateAdditions += Triple(templateId, exerciseId, targetSets to restSeconds)
                }
            }
        }

        override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
            sessionFlow.value = sessionFlow.value?.copy(finishedAtEpochMs = finishedAtEpochMs)
        }

        override suspend fun discardSession(sessionId: Long) {
            sessionFlow.value = null
            setsFlow.value = emptyList()
        }
    }

    private class FakeWorkoutPlanRepository : PlanRepository {
        var exercises: List<WorkoutExerciseDetail> = listOf(
            WorkoutExerciseDetail(1L, 10L, 5L, 0, 2, 10, 90, "Supino Reto", "Supino Reto")
        )

        override fun observeAllPlans(): Flow<List<TrainingPlanEntity>> = flowOf(emptyList())
        override fun observeActivePlan(): Flow<TrainingPlanEntity?> = flowOf(null)
        override fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>> = flowOf(emptyList())
        override fun observeWorkoutExercises(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>> =
            flowOf(exercises)

        override fun observeScheduleForPlan(planId: Long): Flow<List<WeeklyScheduleEntity>> = flowOf(emptyList())
        override suspend fun getPlanById(planId: Long) = null
        override suspend fun getTemplateById(templateId: Long) = null
        override suspend fun createPlan(name: String, createdAtEpochMs: Long) = 0L
        override suspend fun renamePlan(planId: Long, newName: String) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override suspend fun setActivePlan(planId: Long) = Unit
        override suspend fun createWorkoutTemplate(planId: Long, name: String) = 0L
        override suspend fun renameWorkoutTemplate(templateId: Long, newName: String) = Unit
        override suspend fun deleteWorkoutTemplate(templateId: Long) = Unit
        override suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean) = Unit
        override suspend fun addExerciseToWorkout(workoutTemplateId: Long, exerciseId: Long, targetSets: Int, targetReps: Int, restSeconds: Int, targetDurationSeconds: Int?, targetDistanceKm: Double?, targetRepsMin: Int?) = 0L
        override suspend fun updateWorkoutExercise(id: Long, targetSets: Int, targetReps: Int, restSeconds: Int, targetDurationSeconds: Int?, targetDistanceKm: Double?, targetRepsMin: Int?) = Unit
        override suspend fun removeWorkoutExercise(id: Long) = Unit
        override suspend fun moveWorkoutExercise(workoutTemplateId: Long, workoutExerciseId: Long, moveUp: Boolean) = Unit
        override suspend fun setScheduleDay(planId: Long, dayOfWeek: Int, workoutTemplateId: Long?) = Unit
        override suspend fun importPlan(preview: com.gymslut.app.data.repository.PlanImportPreview, activateOnImport: Boolean, createdAtEpochMs: Long) = 0L
        override suspend fun exportPlanToJson(planId: Long) = "{}"
    }

    private class FakeWorkoutCatalogRepository : CatalogRepository {
        override fun observeEquipment(): Flow<List<EquipmentEntity>> = flowOf(emptyList())
        override fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>> =
            flowOf(catalogExercisesFixture)

        override suspend fun createEquipment(name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = 0L
        override suspend fun updateEquipment(id: Long, name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = Unit
        override suspend fun deleteEquipment(id: Long) = Unit
        override suspend fun createExercise(name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: com.gymslut.app.data.local.entity.ExerciseTrackingType) = 0L
        override suspend fun updateExercise(id: Long, name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: com.gymslut.app.data.local.entity.ExerciseTrackingType) = Unit
        override suspend fun deleteExercise(id: Long) = Unit
    }

    companion object {
        private fun historyRow(
            sessionId: Long,
            finishedAt: Long,
            exerciseName: String,
            weight: Double,
            reps: Int,
            setNumber: Int = 1
        ) = ExerciseHistoryRow(
            sessionId = sessionId,
            workoutNameSnapshot = "Treino anterior",
            startedAtEpochMs = finishedAt - 1_000L,
            finishedAtEpochMs = finishedAt,
            exerciseNameSnapshot = exerciseName,
            equipmentNameSnapshot = "Aparelho",
            setNumber = setNumber,
            weightKg = weight,
            reps = reps,
            completed = true
        )

        private val catalogExercisesFixture = listOf(
            ExerciseWithEquipment(
                exercise = ExerciseEntity(5L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
                equipmentName = "Banco Reto",
                equipmentCategory = EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                exercise = ExerciseEntity(6L, "Supino Inclinado com Halteres", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, 2L),
                equipmentName = "Halteres",
                equipmentCategory = EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                exercise = ExerciseEntity(7L, "Puxada Frontal", MuscleGroup.BACK, MuscleGroup.BICEPS, 3L),
                equipmentName = "Polia Alta",
                equipmentCategory = EquipmentCategory.CABLE
            )
        )
    }
}
