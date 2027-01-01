package com.gymslut.app.feature.academy

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.RoomAcademyRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademyViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: GymSlutDatabase
    private lateinit var timeProvider: MutableTimeProvider
    private lateinit var prefsRepo: FakePreferencesRepository
    private lateinit var catalogRepo: RoomCatalogRepository
    private lateinit var planRepo: RoomPlanRepository
    private lateinit var sessionRepo: RoomSessionRepository
    private lateinit var academyRepo: RoomAcademyRepository
    private lateinit var synchronizer: AcademyCatalogSynchronizer
    private val fixedDate = LocalDate.of(2026, 12, 19)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        timeProvider = MutableTimeProvider(Instant.parse("2026-12-19T12:00:00Z").toEpochMilli())
        prefsRepo = FakePreferencesRepository()
        catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
        planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
        sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao(), RoomDatabaseTransactionRunner(db))
        academyRepo = RoomAcademyRepository(
            academyDao = db.academyDao(),
            transactionRunner = RoomDatabaseTransactionRunner(db),
            scheduler = Fsrs6Scheduler(),
            currentTimeProvider = timeProvider,
            preferencesRepository = prefsRepo
        )
        synchronizer = AcademyCatalogSynchronizer(catalogRepo, academyRepo, timeProvider)
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun dashboardViewModel_syncsCatalogComputesMetricsAndNextWorkoutHint() = runTest(testDispatcher) {
        val eqId = catalogRepo.createEquipment("Supino Reto", EquipmentCategory.BENCH_RACK)
        val exId = catalogRepo.createExercise("Supino Reto com Barra", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eqId)
        val planId = planRepo.createPlan("ABC", timeProvider.nowEpochMs())
        val tplId = planRepo.createWorkoutTemplate(planId, "Treino A — Peito")
        planRepo.addExerciseToWorkout(tplId, exId, 3, 10, 90)
        planRepo.setScheduleDay(planId, fixedDate.dayOfWeek.value, tplId)

        val vm = AcademyDashboardViewModel(
            academyRepository = academyRepo,
            catalogRepository = catalogRepo,
            planRepository = planRepo,
            sessionRepository = sessionRepo,
            preferencesRepository = prefsRepo,
            synchronizer = synchronizer,
            currentTimeProvider = timeProvider,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val expectedTotal = 3 + AcademyAnatomySeedData.defaultEntries.size + AcademyTerminologySeedData.defaultTerms.size
        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(expectedTotal, state.stats.totalActiveCards)
        assertEquals(0, state.stats.dueCount)
        assertEquals(5, state.stats.newAvailableToday)
        assertEquals(0.90, state.stats.desiredRetention, 1e-6)
        assertNull(state.stats.observedAccuracy)
        assertEquals("Treino A — Peito", state.nextWorkoutHint)

        // Review one card -> observed accuracy becomes factual (100%) and newAvailableToday drops
        val firstCard = academyRepo.getAllCards().first()
        academyRepo.recordReview(firstCard.id, AcademyRating.EASY, "dash-rev-1")
        vm.refresh()
        advanceUntilIdle()

        val updated = vm.uiState.value
        assertEquals(1, updated.stats.learnedCount)
        assertEquals(1, updated.stats.newReviewedToday)
        assertEquals(1.0, updated.stats.observedAccuracy!!, 1e-6)
        assertEquals(4, updated.stats.newAvailableToday)

        vm.retrySync()
        vm.clearError()
        advanceUntilIdle()
        job.cancel()
    }

    @Test
    fun studyViewModel_revealsSubmitsGuardsDoubleTapAndResumesAfterProcessDeath() = runTest(testDispatcher) {
        val eqId = catalogRepo.createEquipment("Polia Alta", EquipmentCategory.CABLE, "Puxe com controle")
        catalogRepo.createExercise("Puxada Frontal", MuscleGroup.BACK, MuscleGroup.BICEPS, eqId)
        prefsRepo.academyFlow.value = AcademyPreferences(dailyNewLimit = 2, desiredRetention = 0.90)

        var seq = 0
        val keyFactory: (Long) -> String = { cardId -> "req-$cardId-${++seq}" }
        val savedState = SavedStateHandle()

        val vm1 = AcademyStudyViewModel(
            savedStateHandle = savedState,
            academyRepository = academyRepo,
            catalogRepository = catalogRepo,
            planRepository = planRepo,
            sessionRepository = sessionRepo,
            preferencesRepository = prefsRepo,
            synchronizer = synchronizer,
            mediaStorage = NoOpCatalogMediaStorage,
            currentTimeProvider = timeProvider,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC,
            requestKeyFactory = keyFactory,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        val initial = vm1.uiState.value
        assertFalse(initial.isLoading)
        assertNotNull(initial.currentCard)
        assertFalse(initial.isAnswerRevealed)
        assertEquals(4, initial.currentCard!!.ratingOptions.size)
        assertEquals(2, initial.remainingNewCount)

        // Rating before revealing is ignored
        vm1.submitRating(AcademyRating.GOOD)
        advanceUntilIdle()
        assertEquals(0, vm1.uiState.value.reviewedInSessionCount)

        // Reveal answer -> persisted in SavedStateHandle
        vm1.revealAnswer()
        assertTrue(vm1.uiState.value.isAnswerRevealed)
        val firstCardId = vm1.uiState.value.currentCard!!.cardId
        val firstRequestKey = vm1.uiState.value.currentCard!!.requestKey

        // Simulate process death BEFORE submit: new ViewModel with same SavedStateHandle restores exact card + requestKey + revealed state
        val vmRestoredBeforeSubmit = AcademyStudyViewModel(
            savedStateHandle = savedState,
            academyRepository = academyRepo,
            catalogRepository = catalogRepo,
            planRepository = planRepo,
            sessionRepository = sessionRepo,
            preferencesRepository = prefsRepo,
            synchronizer = synchronizer,
            mediaStorage = NoOpCatalogMediaStorage,
            currentTimeProvider = timeProvider,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC,
            requestKeyFactory = keyFactory,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()
        assertEquals(firstCardId, vmRestoredBeforeSubmit.uiState.value.currentCard!!.cardId)
        assertEquals(firstRequestKey, vmRestoredBeforeSubmit.uiState.value.currentCard!!.requestKey)
        assertTrue(vmRestoredBeforeSubmit.uiState.value.isAnswerRevealed)

        // Rapid double-tap on rating submits only ONCE
        vmRestoredBeforeSubmit.submitRating(AcademyRating.EASY)
        vmRestoredBeforeSubmit.submitRating(AcademyRating.AGAIN)
        advanceUntilIdle()

        assertEquals(1, academyRepo.getReviewLogsForCard(firstCardId).size)
        assertEquals(AcademyRating.EASY, academyRepo.getReviewLogsForCard(firstCardId).single().rating)
        assertEquals(1, vmRestoredBeforeSubmit.uiState.value.reviewedInSessionCount)

        val secondCardId = vmRestoredBeforeSubmit.uiState.value.currentCard!!.cardId
        assertNotEquals(firstCardId, secondCardId)

        // Simulate full app restart (fresh SavedStateHandle) after first review -> resumes at second card
        val vmAfterRestart = AcademyStudyViewModel(
            savedStateHandle = SavedStateHandle(),
            academyRepository = academyRepo,
            catalogRepository = catalogRepo,
            planRepository = planRepo,
            sessionRepository = sessionRepo,
            preferencesRepository = prefsRepo,
            synchronizer = synchronizer,
            mediaStorage = NoOpCatalogMediaStorage,
            currentTimeProvider = timeProvider,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC,
            requestKeyFactory = keyFactory,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()
        assertEquals(secondCardId, vmAfterRestart.uiState.value.currentCard!!.cardId)
        assertEquals(1, vmAfterRestart.uiState.value.remainingNewCount)

        // Complete second (last daily new) card with AGAIN -> session completes with upcoming intraday interval
        vmAfterRestart.revealAnswer()
        vmAfterRestart.submitRating(AcademyRating.AGAIN)
        advanceUntilIdle()

        assertTrue(vmAfterRestart.uiState.value.isSessionCompleted)
        assertNull(vmAfterRestart.uiState.value.currentCard)
        assertNotNull(vmAfterRestart.uiState.value.nextUpcomingIntervalLabel)
        assertTrue(vmAfterRestart.uiState.value.nextUpcomingIntervalLabel!!.contains("1 min"))

        // Advance clock by 2 min -> reloadQueue brings intraday card back as DUE!
        timeProvider.epochMs += 120_000L
        vmAfterRestart.reloadQueue()
        advanceUntilIdle()
        assertFalse(vmAfterRestart.uiState.value.isSessionCompleted)
        assertEquals(secondCardId, vmAfterRestart.uiState.value.currentCard!!.cardId)
        assertEquals(AcademyCardState.LEARNING, vmAfterRestart.uiState.value.currentCard!!.state)
        assertEquals(1, vmAfterRestart.uiState.value.remainingDueCount)
        assertEquals(0, vmAfterRestart.uiState.value.remainingNewCount)
    }

    @Test
    fun settingsViewModel_validatesClampsPersistsAndResetsDefaults() = runTest(testDispatcher) {
        val vm = AcademySettingsViewModel(prefsRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(5, vm.uiState.value.dailyNewLimit)
        assertEquals(90, vm.uiState.value.desiredRetentionPercent)

        vm.setDailyNewLimit(250) // clamped to 100
        advanceUntilIdle()
        assertEquals(100, vm.uiState.value.dailyNewLimit)

        vm.setDailyNewLimit(0) // clamped to 1
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.dailyNewLimit)

        vm.stepDailyNewLimit(4)
        advanceUntilIdle()
        assertEquals(5, vm.uiState.value.dailyNewLimit)

        vm.setDesiredRetentionPercent(50) // clamped to 70
        advanceUntilIdle()
        assertEquals(70, vm.uiState.value.desiredRetentionPercent)

        vm.setDesiredRetentionPercent(99) // clamped to 97
        advanceUntilIdle()
        assertEquals(97, vm.uiState.value.desiredRetentionPercent)
        assertEquals(0.97, vm.uiState.value.desiredRetention, 1e-6)

        vm.stepDesiredRetentionPercent(-2)
        advanceUntilIdle()
        assertEquals(95, vm.uiState.value.desiredRetentionPercent)

        vm.resetToDefaults()
        advanceUntilIdle()
        assertEquals(5, vm.uiState.value.dailyNewLimit)
        assertEquals(90, vm.uiState.value.desiredRetentionPercent)
        assertNotNull(vm.uiState.value.feedbackMessage)

        vm.clearFeedback()
        vm.clearError()
        advanceUntilIdle()
        assertNull(vm.uiState.value.feedbackMessage)
        job.cancel()
    }

    private class MutableTimeProvider(var epochMs: Long) : CurrentTimeProvider {
        override fun nowInstant(): Instant = Instant.ofEpochMilli(epochMs)
    }

    private class FakePreferencesRepository : PreferencesRepository {
        val academyFlow = MutableStateFlow(AcademyPreferences())
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
        override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
        override val academyPreferences: Flow<AcademyPreferences> = academyFlow
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        override suspend fun setAcademyDailyNewLimit(limit: Int) {
            academyFlow.value = academyFlow.value.copy(dailyNewLimit = limit)
        }
        override suspend fun setAcademyDesiredRetention(retention: Double) {
            academyFlow.value = academyFlow.value.copy(desiredRetention = retention)
        }
    }
}
