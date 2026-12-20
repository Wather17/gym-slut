package com.gymslut.app.feature.settings

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.data.repository.BackupRepository
import com.gymslut.app.data.repository.BackupValidationException
import com.gymslut.app.data.repository.PreparedBackup
import com.gymslut.app.data.repository.PreparedBackupSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var prefsRepo: FakePrefsRepo
    private lateinit var backupRepo: FakeBackupRepo
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        prefsRepo = FakePrefsRepo()
        backupRepo = FakeBackupRepo()
        viewModel = SettingsViewModel(prefsRepo, backupRepo)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectThemeMode_updatesState() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)

        viewModel.selectThemeMode(ThemeMode.LIGHT)
        advanceUntilIdle()
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)

        assertEquals(WorkoutPreferences(), viewModel.uiState.value.workoutPreferences)
        viewModel.setKeepScreenOn(false)
        viewModel.setHapticFeedbackEnabled(false)
        viewModel.setAutoStartRestTimer(false)
        viewModel.setRestTimerVibrationEnabled(false)
        viewModel.setWorkoutNotificationControlEnabled(false)
        advanceUntilIdle()
        assertEquals(
            WorkoutPreferences(
                keepScreenOn = false,
                hapticFeedbackEnabled = false,
                autoStartRestTimer = false,
                restTimerVibrationEnabled = false,
                workoutNotificationControlEnabled = false
            ),
            viewModel.uiState.value.workoutPreferences
        )
        job.cancel()
    }

    @Test
    fun exportAndRestoreAndErrorBranches_handleAllStates() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        // Exportar com sucesso
        val out = ByteArrayOutputStream()
        viewModel.exportBackupToZip(out)
        assertTrue(out.size() > 0)

        viewModel.reportExportCompleted(success = true)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isError)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("sucesso"))

        viewModel.reportExportCompleted(success = false, errorMessage = "Sem permissão")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isError)
        assertEquals("Sem permissão", viewModel.uiState.value.feedbackMessage)

        viewModel.clearFeedback()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.feedbackMessage)

        val fixedDateVm = SettingsViewModel(
            prefsRepo,
            backupRepo,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 7, 19) }
        )
        assertEquals("gym-slut-backup-2026-07-19.zip", fixedDateVm.suggestedBackupFileName())

        // confirmRestore sem backup pendente é no-op
        viewModel.confirmRestore()
        advanceUntilIdle()
        assertNull(backupRepo.lastConfirmed)

        // Preparar inválido -> erro
        viewModel.prepareRestore(ByteArrayInputStream("INVALID".toByteArray()))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestore)
        assertTrue(viewModel.uiState.value.isError)

        // Preparar válido e cancelar
        viewModel.prepareRestore(ByteArrayInputStream("VALID_JSON".toByteArray()))
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.pendingRestore)
        viewModel.cancelRestore()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestore)
        assertTrue(backupRepo.discardedCount > 0)

        // Preparar válido e confirmar com erro genérico no restore
        backupRepo.shouldFailRestoreWithRuntime = true
        viewModel.prepareRestore(ByteArrayInputStream("VALID_JSON".toByteArray()))
        advanceUntilIdle()
        viewModel.confirmRestore()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isError)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Erro ao restaurar"))
        backupRepo.shouldFailRestoreWithRuntime = false

        // Preparar válido e confirmar com sucesso
        viewModel.prepareRestore(ByteArrayInputStream("VALID_JSON".toByteArray()))
        advanceUntilIdle()
        viewModel.confirmRestore()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestore)
        assertFalse(viewModel.uiState.value.isError)
        assertNotNull(backupRepo.lastConfirmed)

        // Toggle gamificação opt-out
        assertTrue(viewModel.uiState.value.gamificationEnabled)
        viewModel.setGamificationEnabled(false)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.gamificationEnabled)
        viewModel.setGamificationEnabled(true)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.gamificationEnabled)
        job.cancel()
    }

    private class FakePrefsRepo : PreferencesRepository {
        private val flow = MutableStateFlow(ThemeMode.DARK)
        private val workoutFlow = MutableStateFlow(WorkoutPreferences())
        private val gamificationFlow = MutableStateFlow(true)
        override val themeMode: Flow<ThemeMode> = flow
        override val workoutPreferences: Flow<WorkoutPreferences> = workoutFlow
        override val gamificationEnabled: Flow<Boolean> = gamificationFlow
        override suspend fun setThemeMode(mode: ThemeMode) {
            flow.value = mode
        }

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

        override suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) {
            workoutFlow.value = workoutFlow.value.copy(workoutNotificationControlEnabled = enabled)
        }

        override suspend fun setGamificationEnabled(enabled: Boolean) {
            gamificationFlow.value = enabled
        }
    }

    private class FakeBackupRepo : BackupRepository {
        var lastRestoredJson: String? = null
        var lastConfirmed: PreparedBackup? = null
        var discardedCount = 0
        var shouldFailRestoreWithRuntime = false

        override suspend fun exportToJson(exportedAtEpochMs: Long): String = "{\"schemaVersion\":1}"

        override suspend fun exportToZip(outputStream: OutputStream, exportedAtEpochMs: Long) {
            outputStream.write(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }

        override fun validateJson(jsonString: String): BackupPayload {
            if (jsonString != "VALID_JSON") {
                throw BackupValidationException("Backup inválido")
            }
            return BackupPayload(exportedAtEpochMs = 1L)
        }

        override suspend fun restoreFromJson(jsonString: String) {
            validateJson(jsonString)
            if (shouldFailRestoreWithRuntime) throw IllegalStateException("Falha SQL")
            lastRestoredJson = jsonString
        }

        override suspend fun prepareRestore(inputStream: InputStream): PreparedBackup {
            val content = inputStream.bufferedReader().readText()
            val payload = validateJson(content)
            return PreparedBackup(
                payload = payload,
                stagingDir = null,
                summary = PreparedBackupSummary(
                    schemaVersion = payload.schemaVersion,
                    isLegacyJson = true,
                    equipmentCount = 0,
                    exerciseCount = 0,
                    planCount = 0,
                    sessionCount = 0,
                    customPhotoCount = 0
                )
            )
        }

        override suspend fun confirmRestore(prepared: PreparedBackup) {
            if (shouldFailRestoreWithRuntime) throw IllegalStateException("Falha SQL")
            lastConfirmed = prepared
        }

        override fun discardPreparedRestore(prepared: PreparedBackup?) {
            if (prepared != null) discardedCount++
        }
    }
}
