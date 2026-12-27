package com.gymslut.app.feature.today

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.AcademyReviewResult
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var planRepo: FakeTodayPlanRepository
    private lateinit var sessionRepo: FakeTodaySessionRepository
    private lateinit var bodyWeightRepo: FakeTodayBodyWeightRepository
    private lateinit var waistRepo: FakeTodayWaistMeasurementRepository
    private var fixedDate: LocalDate = LocalDate.of(2026, 11, 25) // Quarta-feira (dayOfWeek = 3)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        planRepo = FakeTodayPlanRepository()
        sessionRepo = FakeTodaySessionRepository()
        bodyWeightRepo = FakeTodayBodyWeightRepository()
        waistRepo = FakeTodayWaistMeasurementRepository()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun noActivePlan_showsNullActivePlanAndEmptySchedule() = runTest(testDispatcher) {
        val vm = TodayViewModel(planRepo, sessionRepo, bodyWeightRepo, waistRepo, CurrentDateProvider { fixedDate })
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertNull(vm.uiState.value.activePlan)
        assertNull(vm.uiState.value.scheduledTemplate)
        job.cancel()
    }

    @Test
    fun scheduledWorkoutRestDayAndDiscardAndStart_workAsExpected() = runTest(testDispatcher) {
        val planId = planRepo.createPlan("ABC")
        val treinoA = planRepo.createWorkoutTemplate(planId, "Treino A")
        val treinoB = planRepo.createWorkoutTemplate(planId, "Treino B")
        planRepo.addExerciseToWorkout(treinoA, 1L, 3, 10, 60)
        planRepo.setScheduleDay(planId, 3, treinoA) // Quarta = Treino A
        planRepo.setScheduleDay(planId, 4, null) // Quinta = Descanso

        // Quarta-feira
        val vmWednesday = TodayViewModel(planRepo, sessionRepo, bodyWeightRepo, waistRepo, CurrentDateProvider { fixedDate })
        val job1 = launch { vmWednesday.uiState.collect() }
        advanceUntilIdle()

        assertEquals(3, vmWednesday.uiState.value.todayDayOfWeek)
        assertEquals("Treino A", vmWednesday.uiState.value.scheduledTemplate?.name)
        assertEquals(1, vmWednesday.uiState.value.scheduledExercises.size)
        assertEquals(2, vmWednesday.uiState.value.allTemplates.size)

        var startedSessionId: Long? = null
        vmWednesday.startWorkout(treinoB) { startedSessionId = it }
        advanceUntilIdle()
        assertNotNull(startedSessionId)
        assertNotNull(vmWednesday.uiState.value.inProgressSession)

        // Descartar sessão existente e iniciar outra
        var replacedSessionId: Long? = null
        vmWednesday.discardAndStartWorkout(startedSessionId!!, treinoA) { replacedSessionId = it }
        advanceUntilIdle()
        assertNotNull(replacedSessionId)
        assertEquals(replacedSessionId, vmWednesday.uiState.value.inProgressSession?.id)
        // Virada de dia na mesma instância de ViewModel via refreshDate()
        vmWednesday.refreshDate() // mesmo dia -> no-op
        advanceUntilIdle()
        assertEquals(3, vmWednesday.uiState.value.todayDayOfWeek)

        fixedDate = LocalDate.of(2026, 11, 26)
        vmWednesday.refreshDate()
        advanceUntilIdle()
        assertEquals(4, vmWednesday.uiState.value.todayDayOfWeek)
        assertEquals(4, vmWednesday.uiState.value.selectedDayOfWeek)
        assertNull(vmWednesday.uiState.value.scheduledTemplate)
        assertEquals(0, vmWednesday.uiState.value.scheduledExercises.size)
        job1.cancel()

        // Quinta-feira (Descanso)
        val vmThursday = TodayViewModel(planRepo, sessionRepo, bodyWeightRepo, waistRepo, CurrentDateProvider { fixedDate })
        val job2 = launch { vmThursday.uiState.collect() }
        advanceUntilIdle()

        assertEquals(4, vmThursday.uiState.value.todayDayOfWeek)
        assertNull(vmThursday.uiState.value.scheduledTemplate)
        assertEquals(2, vmThursday.uiState.value.allTemplates.size)

        vmThursday.discardInProgressSession(replacedSessionId!!)
        advanceUntilIdle()
        assertNull(vmThursday.uiState.value.inProgressSession)

        // Duplo clique em startWorkout cria apenas uma sessão; erro de template inexistente não gera crash
        val startedIds = mutableListOf<Long>()
        vmThursday.startWorkout(treinoA) { startedIds += it }
        vmThursday.startWorkout(treinoA) { startedIds += it }
        advanceUntilIdle()
        assertEquals(1, startedIds.size)

        sessionRepo.failOnStart = true
        vmThursday.startWorkout(999L) { startedIds += it }
        assertTrue(vmThursday.uiState.value.inProgressSession != null)
        assertFalse(vmThursday.uiState.value.isLoading)
        assertEquals(1, vmThursday.uiState.value.templateExerciseCounts.values.firstOrNull())

        sessionRepo.failOnStart = true
        vmThursday.discardAndStartWorkout(startedIds.first(), 999L) { startedIds += it }
        advanceUntilIdle()
        assertEquals(1, startedIds.size)
        assertTrue(vmThursday.uiState.value.inProgressSession != null)
        assertEquals("Treino não encontrado.", vmThursday.uiState.value.errorMessage)
        vmThursday.clearError()
        advanceUntilIdle()
        assertNull(vmThursday.uiState.value.errorMessage)
        job2.cancel()
    }

    @Test
    fun selectingWeekDayShowsItsScheduleAndResetTracksTodayAndScheduleChanges() = runTest(testDispatcher) {
        val planId = planRepo.createPlan("ABC")
        val mondayTemplateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        val wednesdayTemplateId = planRepo.createWorkoutTemplate(planId, "Treino B")
        planRepo.addExerciseToWorkout(mondayTemplateId, 1L, 3, 10, 60)
        planRepo.addExerciseToWorkout(wednesdayTemplateId, 2L, 4, 8, 90)
        planRepo.setScheduleDay(planId, 1, mondayTemplateId)
        planRepo.setScheduleDay(planId, 3, wednesdayTemplateId)
        planRepo.setScheduleDay(planId, 4, null)

        val vm = TodayViewModel(
            planRepo,
            sessionRepo,
            bodyWeightRepo,
            waistRepo,
            CurrentDateProvider { fixedDate }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.selectedDayOfWeek)
        assertEquals("Treino B", vm.uiState.value.scheduledTemplate?.name)

        vm.selectDayOfWeek(1)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.selectedDayOfWeek)
        assertTrue(vm.uiState.value.isPreviewingOtherDay)
        assertTrue(vm.uiState.value.weekDays.single { it.dayOfWeek == 1 }.isSelected)
        assertEquals("Treino A", vm.uiState.value.scheduledTemplate?.name)
        assertEquals(1, vm.uiState.value.scheduledExercises.single().exerciseId)

        vm.selectDayOfWeek(2)
        advanceUntilIdle()
        assertNull(vm.uiState.value.scheduledTemplate)
        assertTrue(vm.uiState.value.scheduledExercises.isEmpty())

        vm.selectDayOfWeek(1)
        planRepo.setScheduleDay(planId, 1, wednesdayTemplateId)
        advanceUntilIdle()
        assertEquals("Treino B", vm.uiState.value.scheduledTemplate?.name)
        assertEquals(2, vm.uiState.value.scheduledExercises.single().exerciseId)

        vm.resetToToday()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.selectedDayOfWeek)
        assertEquals("Treino B", vm.uiState.value.scheduledTemplate?.name)

        fixedDate = LocalDate.of(2026, 11, 26)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.todayDayOfWeek)
        assertEquals(4, vm.uiState.value.selectedDayOfWeek)
        assertNull(vm.uiState.value.scheduledTemplate)

        vm.selectDayOfWeek(8)
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.selectedDayOfWeek)
        job.cancel()
    }

    @Test
    fun todayUiState_startsWithIsLoadingTrue() {
        val vm = TodayViewModel(
            planRepo,
            sessionRepo,
            bodyWeightRepo,
            waistRepo,
            CurrentDateProvider { fixedDate }
        )
        assertTrue(vm.uiState.value.isLoading)
    }

    @Test
    fun academyDueCount_countsOnlyDueNonOrphanCardsAndRefreshesOnTimeAdvance() = runTest(testDispatcher) {
        var nowMs = 1_700_000_000_000L
        val timeProvider = object : CurrentTimeProvider {
            override fun nowInstant(): java.time.Instant = java.time.Instant.ofEpochMilli(nowMs)
        }
        val cardsFlow = MutableStateFlow(
            listOf(
                // Due valid equipment card
                AcademyCardEntity(1L, "eq:1", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = nowMs - 1_000L, createdAtEpochMs = nowMs, updatedAtEpochMs = nowMs),
                // Future card (not due yet)
                AcademyCardEntity(2L, "eq:2", AcademyCardSourceType.EQUIPMENT, 2L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.LEARNING, dueEpochMs = nowMs + 60_000L, createdAtEpochMs = nowMs, updatedAtEpochMs = nowMs),
                // NEW card (must not count as due)
                AcademyCardEntity(3L, "eq:3", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.NEW, dueEpochMs = nowMs - 1_000L, createdAtEpochMs = nowMs, updatedAtEpochMs = nowMs),
                // Orphan due card (equipment 999 does not exist)
                AcademyCardEntity(4L, "eq:999", AcademyCardSourceType.EQUIPMENT, 999L, AcademyCardCategory.EQUIPMENT, AcademyCardStatus.ACTIVE, AcademyCardState.REVIEW, dueEpochMs = nowMs - 1_000L, createdAtEpochMs = nowMs, updatedAtEpochMs = nowMs)
            )
        )
        val academyRepo = object : AcademyRepository {
            override fun observeActiveCards(): Flow<List<AcademyCardEntity>> = cardsFlow
            override suspend fun getCardById(cardId: Long) = null
            override suspend fun getCardByStableKey(stableKey: String) = null
            override suspend fun upsertCardByStableKey(card: AcademyCardEntity) = card
            override suspend fun setCardStatus(cardId: Long, status: AcademyCardStatus) = null
            override suspend fun getDueCards(nowEpochMs: Long?) = emptyList<AcademyCardEntity>()
            override suspend fun getNewCards(limit: Int) = emptyList<AcademyCardEntity>()
            override suspend fun getReviewLogsForCard(cardId: Long) = emptyList<AcademyReviewLogEntity>()
            override suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long) = 0
            override suspend fun predictIntervals(cardId: Long, atEpochMs: Long?, desiredRetention: Double?) = emptyMap<AcademyRating, FsrsIntervalPrediction>()
            override suspend fun recordReview(cardId: Long, rating: AcademyRating, requestKey: String, reviewedAtEpochMs: Long?, desiredRetention: Double?): AcademyReviewResult = error("unused")
        }
        val catalogRepo = object : CatalogRepository {
            override fun observeEquipment(): Flow<List<EquipmentEntity>> = flowOf(
                listOf(
                    EquipmentEntity(1L, "Supino Reto", EquipmentCategory.BENCH_RACK),
                    EquipmentEntity(2L, "Polia Alta", EquipmentCategory.CABLE)
                )
            )
            override fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>> = flowOf(emptyList())
            override suspend fun createEquipment(name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = 0L
            override suspend fun updateEquipment(id: Long, name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = Unit
            override suspend fun deleteEquipment(id: Long) = Unit
            override suspend fun createExercise(name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: ExerciseTrackingType) = 0L
            override suspend fun updateExercise(id: Long, name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: ExerciseTrackingType) = Unit
            override suspend fun deleteExercise(id: Long) = Unit
        }

        val vm = TodayViewModel(
            planRepository = planRepo,
            sessionRepository = sessionRepo,
            bodyWeightRepository = bodyWeightRepo,
            waistMeasurementRepository = waistRepo,
            currentDateProvider = CurrentDateProvider { fixedDate },
            restTimerSessionManager = null,
            academyRepository = academyRepo,
            catalogRepository = catalogRepo,
            currentTimeProvider = timeProvider
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.academyDueCount)

        nowMs += 120_000L
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.academyDueCount)
        job.cancel()
    }

    private class FakeTodayPlanRepository : PlanRepository {
        private val plans = MutableStateFlow<List<TrainingPlanEntity>>(emptyList())
        private val templates = MutableStateFlow<List<WorkoutTemplateEntity>>(emptyList())
        private val schedule = MutableStateFlow<List<WeeklyScheduleEntity>>(emptyList())
        private val exercises = MutableStateFlow<List<WorkoutExerciseDetail>>(emptyList())
        private var nextId = 1L

        override fun observeAllPlans(): Flow<List<TrainingPlanEntity>> = plans
        override fun observeActivePlan(): Flow<TrainingPlanEntity?> =
            plans.map { list -> list.firstOrNull { it.isActive } }

        override fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>> =
            templates.map { list -> list.filter { it.planId == planId } }

        override fun observeWorkoutExercises(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>> =
            exercises.map { list -> list.filter { it.workoutTemplateId == workoutTemplateId } }

        override fun observeScheduleForPlan(planId: Long): Flow<List<WeeklyScheduleEntity>> =
            schedule.map { list -> list.filter { it.planId == planId } }

        override suspend fun getPlanById(planId: Long) = plans.value.firstOrNull { it.id == planId }
        override suspend fun getTemplateById(templateId: Long) = templates.value.firstOrNull { it.id == templateId }

        override suspend fun createPlan(name: String, createdAtEpochMs: Long): Long {
            val id = nextId++
            plans.value = plans.value + TrainingPlanEntity(id, name, plans.value.isEmpty(), createdAtEpochMs)
            return id
        }

        override suspend fun renamePlan(planId: Long, newName: String) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override suspend fun setActivePlan(planId: Long) = Unit

        override suspend fun createWorkoutTemplate(planId: Long, name: String): Long {
            val id = nextId++
            templates.value = templates.value + WorkoutTemplateEntity(id, planId, name, 0)
            return id
        }

        override suspend fun renameWorkoutTemplate(templateId: Long, newName: String) = Unit
        override suspend fun deleteWorkoutTemplate(templateId: Long) = Unit
        override suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean) = Unit

        override suspend fun addExerciseToWorkout(
            workoutTemplateId: Long,
            exerciseId: Long,
            targetSets: Int,
            targetReps: Int,
            restSeconds: Int,
            targetDurationSeconds: Int?,
            targetDistanceKm: Double?,
            targetRepsMin: Int?
        ): Long {
            val id = nextId++
            exercises.value = exercises.value + WorkoutExerciseDetail(
                id, workoutTemplateId, exerciseId, 0, targetSets, targetReps, restSeconds, "Supino", "Barra",
                targetDurationSeconds = targetDurationSeconds,
                targetDistanceKm = targetDistanceKm,
                targetRepsMin = targetRepsMin
            )
            return id
        }

        override suspend fun updateWorkoutExercise(id: Long, targetSets: Int, targetReps: Int, restSeconds: Int, targetDurationSeconds: Int?, targetDistanceKm: Double?, targetRepsMin: Int?) = Unit
        override suspend fun removeWorkoutExercise(id: Long) = Unit
        override suspend fun moveWorkoutExercise(workoutTemplateId: Long, workoutExerciseId: Long, moveUp: Boolean) = Unit

        override suspend fun setScheduleDay(planId: Long, dayOfWeek: Int, workoutTemplateId: Long?) {
            schedule.value = schedule.value.filterNot { it.planId == planId && it.dayOfWeek == dayOfWeek } +
                WeeklyScheduleEntity(planId, dayOfWeek, workoutTemplateId)
        }

        override suspend fun importPlan(preview: com.gymslut.app.data.repository.PlanImportPreview, activateOnImport: Boolean, createdAtEpochMs: Long) = 0L
        override suspend fun exportPlanToJson(planId: Long) = "{}"
    }

    private class FakeTodaySessionRepository : SessionRepository {
        private val inProgress = MutableStateFlow<WorkoutSessionEntity?>(null)
        private var nextSessionId = 1L
        var failOnStart = false

        override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> = inProgress
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> = flowOf(emptyList())
        override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> = flowOf(emptyList())
        override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> = flowOf(emptyList())
        override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> = inProgress
        override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> = flowOf(emptyList())

        override suspend fun startWorkoutSession(workoutTemplateId: Long, startedAtEpochMs: Long): Long {
            if (failOnStart) throw IllegalArgumentException("Treino não encontrado.")
            val id = nextSessionId++
            inProgress.value = WorkoutSessionEntity(id, 1L, workoutTemplateId, "Treino", startedAtEpochMs, null)
            return id
        }

        override suspend fun replaceInProgressSessionWithNewWorkout(
            existingSessionId: Long,
            newWorkoutTemplateId: Long,
            startedAtEpochMs: Long
        ): Long {
            if (failOnStart) throw IllegalArgumentException("Treino não encontrado.")
            discardSession(existingSessionId)
            return startWorkoutSession(newWorkoutTemplateId, startedAtEpochMs)
        }

        override suspend fun updateSet(set: SessionSetEntity) = Unit
        override suspend fun updateSetWeight(setId: Long, weightKg: Double) = Unit
        override suspend fun updateSetReps(setId: Long, reps: Int) = Unit
        override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) = Unit
        override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) = Unit
        override suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?) = Unit
        override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int) = 0L
        override suspend fun removeSet(setId: Long) = Unit
        override suspend fun replaceSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            newExerciseId: Long,
            fallbackRestSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun removeSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun addSessionExercise(
            sessionId: Long,
            exerciseId: Long,
            targetSets: Int,
            restSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
            inProgress.value = null
        }

        override suspend fun discardSession(sessionId: Long) {
            if (inProgress.value?.id == sessionId) {
                inProgress.value = null
            }
        }
    }

    private class FakeTodayBodyWeightRepository : BodyWeightRepository {
        private val weights = MutableStateFlow<List<BodyWeightEntity>>(emptyList())
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = weights
        override suspend fun getWeightById(id: Long) = null
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>) = emptyList<Long>()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private class FakeTodayWaistMeasurementRepository : WaistMeasurementRepository {
        private val entries = MutableStateFlow<List<WaistMeasurementEntity>>(emptyList())
        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = entries
        override suspend fun getMeasurementById(id: Long) = null
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>) = emptyList<Long>()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }
}
