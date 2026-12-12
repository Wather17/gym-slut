package com.gymslut.app.debugtools

import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra aplicação atômica de presets mockados e resets seletivos/de fábrica na variante Debug.
 */
@Singleton
class DebugDataManager internal constructor(
    private val backupDao: BackupDao,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val datasetGenerator: DebugMockDatasetGenerator,
    private val simulatedWeightStore: DebugSimulatedWeightStore,
    private val simulatedWaistStore: DebugSimulatedWaistStore,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val debugCloudBackupClient: DebugCloudBackupClient? = null,
    private val r2CredentialsStore: R2CredentialsStore? = null,
    private val cloudBackupPreferencesStore: CloudBackupPreferencesStore? = null,
    private val cloudBackupScheduler: CloudBackupScheduler? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    @Inject
    constructor(
        backupDao: BackupDao,
        preferencesRepository: PreferencesRepository,
        currentDateProvider: CurrentDateProvider,
        restTimerSessionManager: RestTimerSessionManager,
        datasetGenerator: DebugMockDatasetGenerator,
        simulatedWeightStore: DebugSimulatedWeightStore,
        simulatedWaistStore: DebugSimulatedWaistStore,
        mediaStorage: CatalogMediaStorage,
        debugCloudBackupClient: DebugCloudBackupClient?,
        r2CredentialsStore: R2CredentialsStore?,
        cloudBackupPreferencesStore: CloudBackupPreferencesStore?,
        cloudBackupScheduler: CloudBackupScheduler?
    ) : this(
        backupDao = backupDao,
        preferencesRepository = preferencesRepository,
        currentDateProvider = currentDateProvider,
        restTimerSessionManager = restTimerSessionManager,
        datasetGenerator = datasetGenerator,
        simulatedWeightStore = simulatedWeightStore,
        simulatedWaistStore = simulatedWaistStore,
        mediaStorage = mediaStorage,
        debugCloudBackupClient = debugCloudBackupClient,
        r2CredentialsStore = r2CredentialsStore,
        cloudBackupPreferencesStore = cloudBackupPreferencesStore,
        cloudBackupScheduler = cloudBackupScheduler,
        ioDispatcher = Dispatchers.IO
    )

    suspend fun applyPreset(preset: DebugMockPreset) {
        restTimerSessionManager.cancel()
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
        simulatedWeightStore.clear()
        simulatedWaistStore.clear()
        withContext(ioDispatcher) {
            mediaStorage.clearAllCustomMedia()
        }
    }

    suspend fun clearHistoryOnly() {
        restTimerSessionManager.cancel()
        backupDao.clearSessionsOnly()
    }

    suspend fun resetPreferences() {
        preferencesRepository.resetToDefaults()
    }

    suspend fun factoryReset() {
        cloudBackupScheduler?.cancelAll()
        withContext(ioDispatcher) {
            r2CredentialsStore?.clearConfig()
        }
        cloudBackupPreferencesStore?.resetToDefaults()
        applyPreset(DebugMockPreset.EMPTY_FRESH)
        preferencesRepository.resetToDefaults()
        debugCloudBackupClient?.clearFakeBucket()
    }

    suspend fun restoreDefaultFoods(): Int = withContext(ioDispatcher) {
        val existing = backupDao.getAllFoodItems()
        val existingKeys = existing.map { it.stableKey }.toSet()
        val existingPairs = existing.map {
            it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
        }.toSet()
        val missing = FoodSeedData.defaultFoods.filter { food ->
            val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
            food.stableKey !in existingKeys && pair !in existingPairs
        }
        if (missing.isNotEmpty()) {
            backupDao.insertFoodItems(missing)
        }
        missing.size
    }

    suspend fun addTestFoodVariants(): Int = withContext(ioDispatcher) {
        val existing = backupDao.getAllFoodItems()
        val existingKeys = existing.map { it.stableKey }.toSet()
        val existingPairs = existing.map {
            it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
        }.toSet()
        val candidates = listOf(
            FoodItemEntity(
                stableKey = "arroz_integral_debug",
                name = "Arroz",
                variant = "Integral",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 360.0,
                proteinGrams = 7.3,
                carbsGrams = 77.5,
                fatGrams = 1.9,
                preparedPerRawFactor = 2.6,
                notes = "Variante de teste Debug"
            ),
            FoodItemEntity(
                stableKey = "arroz_parboilizado_debug",
                name = "Arroz",
                variant = "Parboilizado",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 355.0,
                proteinGrams = 7.0,
                carbsGrams = 78.0,
                fatGrams = 0.4,
                preparedPerRawFactor = 2.5,
                notes = "Variante de teste Debug"
            )
        ).filter { food ->
            val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
            food.stableKey !in existingKeys && pair !in existingPairs
        }
        if (candidates.isNotEmpty()) {
            backupDao.insertFoodItems(candidates)
        }
        candidates.size
    }
}
