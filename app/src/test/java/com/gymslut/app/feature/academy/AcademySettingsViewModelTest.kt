package com.gymslut.app.feature.academy

import com.gymslut.app.core.navigation.AppDestination
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.core.notification.ReminderScheduler
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.repository.ReminderRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class AcademySettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedDate = LocalDate.of(2026, 12, 19)
    private val fixedNow = Instant.parse("2026-12-19T15:00:00Z")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsAreOptOutAt2000AndEnablingCreatesSingleAcademyReminderWithoutTouchingOthers() = runTest(testDispatcher) {
        val reminderRepo = InMemoryReminderRepository()
        val scheduler = RecordingReminderScheduler()
        val reminderManager = ReminderManager(reminderRepo, scheduler)
        // Pré-popula lembretes de peso e cintura para provar zero interferência
        reminderManager.ensureBodyMeasurementDefaults(fixedDate)
        val initialBodyWeight = reminderRepo.get(ReminderManager.BODY_WEIGHT_ID)!!
        val initialWaist = reminderRepo.get(ReminderManager.WAIST_MEASUREMENT_ID)!!

        val vm = AcademySettingsViewModel(
            preferencesRepository = FakePreferencesRepository(),
            reminderManager = reminderManager,
            currentDateProvider = CurrentDateProvider { fixedDate },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = fixedNow
            },
            zoneIdProvider = { ZoneOffset.UTC }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        // Default opt-in desligado às 20:00
        assertFalse(vm.uiState.value.reminderEnabled)
        assertEquals(LocalTime.of(20, 0), vm.uiState.value.reminderTime)
        assertNull(vm.uiState.value.reminderNextOccurrenceLabel)

        // Ativar toggle opt-in cria o registro academy_review
        vm.setReminderEnabled(true)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.reminderEnabled)
        assertEquals(LocalTime.of(20, 0), vm.uiState.value.reminderTime)
        assertNotNull(vm.uiState.value.reminderNextOccurrenceLabel)
        val saved = reminderRepo.get(ReminderManager.ACADEMY_REVIEW_ID)
        assertNotNull(saved)
        assertEquals(ReminderManager.ACADEMY_REVIEW_ID, saved!!.domainKey)
        assertEquals(AppDestination.Academy.route, saved.route)
        assertEquals(ReminderRecurrence.DAILY, saved.recurrence)
        assertTrue(saved.enabled)

        // Alterar horário atualiza o mesmo registro sem duplicidade
        vm.setReminderTime(LocalTime.of(19, 30, 45))
        advanceUntilIdle()

        assertEquals(LocalTime.of(19, 30), vm.uiState.value.reminderTime)
        assertTrue(vm.uiState.value.reminderEnabled)
        assertEquals(1, reminderRepo.entriesFlow.value.count { it.id == ReminderManager.ACADEMY_REVIEW_ID })
        assertEquals(LocalTime.of(19, 30), reminderRepo.get(ReminderManager.ACADEMY_REVIEW_ID)!!.localTime)

        // Desativar mantém horário e desliga agendamento
        vm.setReminderEnabled(false)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.reminderEnabled)
        assertEquals(LocalTime.of(19, 30), vm.uiState.value.reminderTime)
        assertNull(vm.uiState.value.reminderNextOccurrenceLabel)

        // Lembretes de peso e cintura permanecem intactos
        assertEquals(initialBodyWeight, reminderRepo.get(ReminderManager.BODY_WEIGHT_ID))
        assertEquals(initialWaist, reminderRepo.get(ReminderManager.WAIST_MEASUREMENT_ID))
        assertTrue(scheduler.scheduled.any { it.id == ReminderManager.ACADEMY_REVIEW_ID && it.enabled })

        job.cancel()
    }

    @Test
    fun permissionDeniedKeepsReminderDisabledAndProvidesNonBlockingFeedback() = runTest(testDispatcher) {
        val reminderRepo = InMemoryReminderRepository()
        val scheduler = RecordingReminderScheduler()
        val reminderManager = ReminderManager(reminderRepo, scheduler)
        reminderManager.save(
            ReminderManager.defaultAcademyReminder(
                anchorDate = fixedDate,
                localTime = LocalTime.of(21, 0),
                enabled = true
            )
        )

        val vm = AcademySettingsViewModel(
            preferencesRepository = FakePreferencesRepository(),
            reminderManager = reminderManager,
            currentDateProvider = CurrentDateProvider { fixedDate },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = fixedNow
            },
            zoneIdProvider = { ZoneOffset.UTC }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.reportReminderPermissionDenied()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.reminderEnabled)
        assertNull(vm.uiState.value.errorMessage)
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("Permissão de notificação negada"))
        assertFalse(reminderRepo.get(ReminderManager.ACADEMY_REVIEW_ID)!!.enabled)

        job.cancel()
    }

    @Test
    fun settingTimeBeforeEnablingPersistsDisabledReminderWithChosenTime() = runTest(testDispatcher) {
        val reminderRepo = InMemoryReminderRepository()
        val reminderManager = ReminderManager(reminderRepo, RecordingReminderScheduler())
        val vm = AcademySettingsViewModel(
            preferencesRepository = FakePreferencesRepository(),
            reminderManager = reminderManager,
            currentDateProvider = CurrentDateProvider { fixedDate },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = fixedNow
            },
            zoneIdProvider = { ZoneOffset.UTC }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.setReminderTime(LocalTime.of(8, 15))
        advanceUntilIdle()

        assertFalse(vm.uiState.value.reminderEnabled)
        assertEquals(LocalTime.of(8, 15), vm.uiState.value.reminderTime)
        val persisted = reminderRepo.get(ReminderManager.ACADEMY_REVIEW_ID)!!
        assertFalse(persisted.enabled)
        assertEquals(LocalTime.of(8, 15), persisted.localTime)

        job.cancel()
    }

    @Test
    fun repositoryFailureSetsErrorMessageWithoutCrashing() = runTest(testDispatcher) {
        val failingRepo = object : ReminderRepository {
            override fun observeAll(): Flow<List<ReminderConfig>> = flowOf(emptyList())
            override suspend fun get(id: String): ReminderConfig? = null
            override suspend fun getEnabled(): List<ReminderConfig> = emptyList()
            override suspend fun upsert(reminder: ReminderConfig) {
                throw IllegalStateException("erro ao gravar lembrete")
            }
            override suspend fun delete(id: String) = Unit
        }
        val vm = AcademySettingsViewModel(
            preferencesRepository = FakePreferencesRepository(),
            reminderManager = ReminderManager(failingRepo, RecordingReminderScheduler()),
            currentDateProvider = CurrentDateProvider { fixedDate },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = fixedNow
            },
            zoneIdProvider = { ZoneOffset.UTC }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.setReminderEnabled(true)
        advanceUntilIdle()

        assertEquals("erro ao gravar lembrete", vm.uiState.value.errorMessage)
        vm.clearError()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)

        job.cancel()
    }

    private class InMemoryReminderRepository : ReminderRepository {
        private val map = linkedMapOf<String, ReminderConfig>()
        val entriesFlow = MutableStateFlow<List<ReminderConfig>>(emptyList())

        override fun observeAll(): Flow<List<ReminderConfig>> = entriesFlow
        override suspend fun get(id: String): ReminderConfig? = map[id]
        override suspend fun getEnabled(): List<ReminderConfig> = map.values.filter { it.enabled }
        override suspend fun upsert(reminder: ReminderConfig) {
            map[reminder.id] = reminder
            entriesFlow.value = map.values.toList()
        }
        override suspend fun delete(id: String) {
            map.remove(id)
            entriesFlow.value = map.values.toList()
        }
    }

    private class RecordingReminderScheduler : ReminderScheduler {
        val scheduled = mutableListOf<ReminderConfig>()
        val cancelled = mutableListOf<String>()
        override suspend fun schedule(reminder: ReminderConfig) {
            scheduled += reminder
        }
        override suspend fun cancel(id: String) {
            cancelled += id
        }
        override fun cancelNotification(id: String) = Unit
        override suspend fun rescheduleAll() = Unit
        override suspend fun dispatchNow(id: String) = Unit
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val academyFlow = MutableStateFlow(AcademyPreferences())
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
