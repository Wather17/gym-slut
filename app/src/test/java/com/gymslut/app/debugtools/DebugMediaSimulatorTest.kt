package com.gymslut.app.debugtools

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.media.AndroidCatalogMediaStorage
import com.gymslut.app.core.media.MediaKind
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugMediaSimulatorTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var mediaStorage: AndroidCatalogMediaStorage
    private lateinit var catalogRepo: RoomCatalogRepository
    private lateinit var simulator: DebugMediaSimulator

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mediaStorage = AndroidCatalogMediaStorage(context)
        mediaStorage.clearAllCustomMedia()
        catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao(), mediaStorage)
        simulator = DebugMediaSimulator(db.equipmentDao(), db.exerciseDao(), mediaStorage)
    }

    @After
    fun teardown() {
        mediaStorage.clearAllCustomMedia()
        db.close()
    }

    @Test
    fun generateMockPhotos_applyYoutubeLinks_andClearLocalMedia_workAndUpdateDiagnostics() = runTest {
        val eq1 = catalogRepo.createEquipment("Supino Máquina", EquipmentCategory.MACHINE)
        val eq2 = catalogRepo.createEquipment("Polia Alta", EquipmentCategory.CABLE)
        val eq3 = catalogRepo.createEquipment("Leg Press", EquipmentCategory.MACHINE)

        catalogRepo.createExercise("Supino Articulado", MuscleGroup.CHEST, null, eq1)
        catalogRepo.createExercise("Supino Fechado", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eq1)
        catalogRepo.createExercise("Puxada Frontal", MuscleGroup.BACK, null, eq2)
        catalogRepo.createExercise("Leg Press 45", MuscleGroup.QUADS, null, eq3)

        val result = simulator.generateMockCatalogPhotos()
        assertEquals(3, result.equipmentPhotosGenerated)
        assertEquals(1, result.exercisePhotosGenerated)
        assertEquals(1, result.brokenPathExercises)

        val linksUpdated = simulator.applyTestYouTubeLinks()
        assertEquals(4, linksUpdated)

        // Cria arquivo órfão proposital para validar diagnóstico de órfãos
        val orphanBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        mediaStorage.saveBitmap(MediaKind.EXERCISES, orphanBitmap)
        orphanBitmap.recycle()

        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
            override val workoutPreferences: Flow<WorkoutPreferences> = MutableStateFlow(WorkoutPreferences())
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
            override suspend fun resetToDefaults() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = object : RestAlertNotifier {
                override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
                override fun cancelNotification() = Unit
            },
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testScheduler)
        )
        val diagnosticsRepo = DebugDiagnosticsRepository(
            backupDao = db.backupDao(),
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            mediaStorage = mediaStorage
        )

        val snapshot = diagnosticsRepo.loadSnapshot()
        assertEquals(3, snapshot.media.equipmentWithCustomPhoto)
        assertEquals(2, snapshot.media.exercisesWithCustomPhoto)
        assertEquals(4, snapshot.media.exercisesWithYouTubeUrl)
        assertEquals(5, snapshot.media.diskFileCount) // 3 eq + 1 ex + 1 orphan
        assertEquals(1, snapshot.media.orphanFileCount)
        assertTrue(snapshot.media.totalDiskBytes > 0L)

        val report = snapshot.formatAsClipboardReport()
        assertTrue(report.contains("Mídia & Guia:"))
        assertTrue(report.contains("orphans=1"))

        val cleared = simulator.clearLocalMediaOnly()
        assertEquals(5, cleared) // 3 equipamentos + 2 exercícios (1 real + 1 caminho quebrado)
        assertEquals(0, mediaStorage.inspectStats().fileCount)
        assertTrue(db.equipmentDao().getAll().all { it.customImagePath == null })
        assertTrue(db.exerciseDao().getAll().all { it.customImagePath == null })
    }

    @Test
    fun debugDataManager_applyPresetAndFactoryReset_clearsCatalogMedia() = runTest {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val savedPath = mediaStorage.saveBitmap(MediaKind.EQUIPMENT, bitmap)
        bitmap.recycle()
        assertNotNull(mediaStorage.resolveFile(savedPath))

        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
            override val workoutPreferences: Flow<WorkoutPreferences> = MutableStateFlow(WorkoutPreferences())
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
            override suspend fun resetToDefaults() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = object : RestAlertNotifier {
                override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
                override fun cancelNotification() = Unit
            },
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testScheduler)
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 5) }
        val dataManager = DebugDataManager(
            backupDao = db.backupDao(),
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore(context),
            simulatedWaistStore = DebugSimulatedWaistStore(context),
            mediaStorage = mediaStorage
        )

        dataManager.factoryReset()
        assertNull(mediaStorage.resolveFile(savedPath))
        assertEquals(0, mediaStorage.inspectStats().fileCount)
    }
}
