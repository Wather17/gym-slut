package com.gymslut.app.debugtools

import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.feature.workout.RestTimerSessionManager
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra aplicação atômica de presets mockados e resets seletivos/de fábrica na variante Debug.
 */
@Singleton
class DebugDataManager @Inject constructor(
    private val backupDao: BackupDao,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val datasetGenerator: DebugMockDatasetGenerator,
    private val simulatedWeightStore: DebugSimulatedWeightStore,
    private val simulatedWaistStore: DebugSimulatedWaistStore,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val debugCloudBackupClient: DebugCloudBackupClient? = null
) {

    suspend fun applyPreset(preset: DebugMockPreset) {
        restTimerSessionManager.cancel()
        simulatedWeightStore.clear()
        simulatedWaistStore.clear()
        mediaStorage.clearAllCustomMedia()
        val snapshot = datasetGenerator.generate(
            preset = preset,
            referenceDate = currentDateProvider.today()
        )
        backupDao.replaceAllData(
            equipment = snapshot.equipment,
            exercises = snapshot.exercises,
            plans = snapshot.plans,
            templates = snapshot.templates,
            workoutExercises = snapshot.workoutExercises,
            weeklySchedule = snapshot.weeklySchedule,
            sessions = snapshot.sessions,
            sessionSets = snapshot.sessionSets,
            bodyWeights = snapshot.bodyWeights,
            waistMeasurements = snapshot.waistMeasurements
        )
    }

    suspend fun clearHistoryOnly() {
        restTimerSessionManager.cancel()
        backupDao.clearSessionsOnly()
    }

    suspend fun resetPreferences() {
        preferencesRepository.resetToDefaults()
    }

    suspend fun factoryReset() {
        applyPreset(DebugMockPreset.EMPTY_FRESH)
        preferencesRepository.resetToDefaults()
        debugCloudBackupClient?.clearFakeBucket()
    }
}
