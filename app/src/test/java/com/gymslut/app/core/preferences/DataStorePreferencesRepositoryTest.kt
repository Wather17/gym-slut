package com.gymslut.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataStorePreferencesRepositoryTest {

    @Test
    fun themeMode_defaultsToDarkAndPersistsUpdates() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)

        assertEquals(ThemeMode.DARK, repo.themeMode.first())
        assertEquals(true, repo.includeTelemetryInBackup.first())
        repo.setIncludeTelemetryInBackup(false)
        assertEquals(false, repo.includeTelemetryInBackup.first())
        repo.setIncludeTelemetryInBackup(true)

        repo.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repo.themeMode.first())

        repo.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())

        repo.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repo.themeMode.first())

        assertEquals(WorkoutPreferences(), repo.workoutPreferences.first())

        repo.setKeepScreenOn(false)
        repo.setHapticFeedbackEnabled(false)
        repo.setAutoStartRestTimer(false)
        repo.setRestTimerVibrationEnabled(false)
        repo.setWorkoutNotificationControlEnabled(false)
        assertEquals(
            WorkoutPreferences(
                keepScreenOn = false,
                hapticFeedbackEnabled = false,
                autoStartRestTimer = false,
                restTimerVibrationEnabled = false,
                workoutNotificationControlEnabled = false
            ),
            repo.workoutPreferences.first()
        )

        repo.setKeepScreenOn(true)
        repo.setHapticFeedbackEnabled(true)
        repo.setAutoStartRestTimer(true)
        repo.setRestTimerVibrationEnabled(true)
        repo.setWorkoutNotificationControlEnabled(true)
        assertEquals(WorkoutPreferences(), repo.workoutPreferences.first())

        repo.setThemeMode(ThemeMode.LIGHT)
        repo.setKeepScreenOn(false)
        repo.setWorkoutNotificationControlEnabled(false)
        repo.resetToDefaults()
        assertEquals(ThemeMode.DARK, repo.themeMode.first())
        assertEquals(WorkoutPreferences(), repo.workoutPreferences.first())
        assertEquals(true, repo.includeTelemetryInBackup.first())
    }

    @Test
    fun academyPreferences_defaultsUpdatesValidationAndCorruptFallback() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)
        repo.resetToDefaults()

        assertEquals(AcademyPreferences(), repo.academyPreferences.first())

        repo.setAcademyDailyNewLimit(1)
        repo.setAcademyDesiredRetention(0.70)
        repo.setAcademyReminderEnabled(true)
        repo.setAcademyReminderTimeLocal("07:30")
        assertEquals(
            AcademyPreferences(
                dailyNewLimit = 1,
                desiredRetention = 0.70,
                reminderEnabled = true,
                reminderTimeLocal = "07:30"
            ),
            repo.academyPreferences.first()
        )

        repo.setAcademyDailyNewLimit(100)
        repo.setAcademyDesiredRetention(0.97)
        repo.setAcademyReminderTimeLocal("23:59")
        assertEquals(
            AcademyPreferences(
                dailyNewLimit = 100,
                desiredRetention = 0.97,
                reminderEnabled = true,
                reminderTimeLocal = "23:59"
            ),
            repo.academyPreferences.first()
        )

        assertRejects { repo.setAcademyDailyNewLimit(0) }
        assertRejects { repo.setAcademyDailyNewLimit(101) }
        assertRejects { repo.setAcademyDesiredRetention(0.69) }
        assertRejects { repo.setAcademyDesiredRetention(0.98) }
        assertRejects { repo.setAcademyDesiredRetention(Double.NaN) }
        assertRejects { repo.setAcademyDesiredRetention(Double.POSITIVE_INFINITY) }
        assertRejects { repo.setAcademyReminderTimeLocal("25:00") }
        assertRejects { repo.setAcademyReminderTimeLocal("8:00") }
        assertRejects { repo.setAcademyReminderTimeLocal("invalido") }

        repo.resetToDefaults()
        assertEquals(AcademyPreferences(), repo.academyPreferences.first())

        // Corrupted DataStore values fall back safely to defaults
        val corruptPrefs = mutablePreferencesOf(
            DataStorePreferencesRepository.ACADEMY_DAILY_NEW_LIMIT_KEY to 0,
            DataStorePreferencesRepository.ACADEMY_DESIRED_RETENTION_KEY to 1.5,
            DataStorePreferencesRepository.ACADEMY_REMINDER_ENABLED_KEY to true,
            DataStorePreferencesRepository.ACADEMY_REMINDER_TIME_LOCAL_KEY to "99:99"
        )
        val corruptStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flowOf(corruptPrefs)
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                corruptPrefs
        }
        val corruptRepo = DataStorePreferencesRepository(corruptStore)
        assertEquals(
            AcademyPreferences(
                dailyNewLimit = AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT,
                desiredRetention = AcademyPreferences.DEFAULT_DESIRED_RETENTION,
                reminderEnabled = true,
                reminderTimeLocal = AcademyPreferences.DEFAULT_REMINDER_TIME_LOCAL
            ),
            corruptRepo.academyPreferences.first()
        )

        // Exercise default interface methods on PreferencesRepository
        val minimalImpl = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
            override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        }
        assertEquals(AcademyPreferences(), minimalImpl.academyPreferences.first())
        assertEquals(true, minimalImpl.gamificationEnabled.first())
        minimalImpl.resetToDefaults()
        assertTrue(AcademyPreferences.isValidReminderTimeLocal("00:00"))
    }

    @Test
    fun gamificationEnabled_defaultsTruePersistsAndResets() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)
        repo.resetToDefaults()

        assertEquals(true, repo.gamificationEnabled.first())

        repo.setGamificationEnabled(false)
        assertEquals(false, repo.gamificationEnabled.first())

        repo.resetToDefaults()
        assertEquals(true, repo.gamificationEnabled.first())
    }

    @Test
    fun telemetryCollectionEnabled_defaultsTruePersistsAndResets() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)
        repo.resetToDefaults()

        assertEquals(true, repo.telemetryCollectionEnabled.first())

        repo.setTelemetryCollectionEnabled(false)
        assertEquals(false, repo.telemetryCollectionEnabled.first())

        repo.setTelemetryCollectionEnabled(true)
        assertEquals(true, repo.telemetryCollectionEnabled.first())

        repo.setTelemetryCollectionEnabled(false)
        repo.resetToDefaults()
        assertEquals(true, repo.telemetryCollectionEnabled.first())
    }

    @Test
    fun dismissedProgressionExerciseIds_persistsPerSessionClearsAndResets() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)
        repo.resetToDefaults()

        assertEquals(emptySet<Long>(), repo.observeDismissedProgressionExerciseIds(1L).first())

        repo.dismissProgressionExercise(sessionId = 1L, exerciseId = 10L)
        repo.dismissProgressionExercise(sessionId = 1L, exerciseId = 20L)
        repo.dismissProgressionExercise(sessionId = 2L, exerciseId = 30L)

        assertEquals(setOf(10L, 20L), repo.observeDismissedProgressionExerciseIds(1L).first())
        assertEquals(setOf(30L), repo.observeDismissedProgressionExerciseIds(2L).first())

        repo.clearDismissedProgressionForSession(1L)
        assertEquals(emptySet<Long>(), repo.observeDismissedProgressionExerciseIds(1L).first())
        assertEquals(setOf(30L), repo.observeDismissedProgressionExerciseIds(2L).first())

        repo.resetToDefaults()
        assertEquals(emptySet<Long>(), repo.observeDismissedProgressionExerciseIds(2L).first())
    }

    @Test
    fun progressionCooldowns_persistReplaceClearAndReset() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = DataStorePreferencesRepository(context)
        repo.resetToDefaults()
        repo.setProgressionCooldownSession(10L, 100L)
        repo.setProgressionCooldownSession(20L, 200L)
        repo.setProgressionCooldownSession(10L, 101L)
        assertEquals(mapOf(10L to 101L, 20L to 200L), repo.observeProgressionCooldownSessions().first())
        repo.clearProgressionCooldownSession(10L)
        assertEquals(mapOf(20L to 200L), repo.observeProgressionCooldownSessions().first())
        repo.clearAllProgressionCooldowns()
        assertEquals(emptyMap<Long, Long>(), repo.observeProgressionCooldownSessions().first())
        repo.setProgressionCooldownSession(30L, 300L)
        repo.resetToDefaults()
        assertEquals(emptyMap<Long, Long>(), repo.observeProgressionCooldownSessions().first())
    }

    private suspend fun assertRejects(block: suspend () -> Unit) {
        try {
            block()
            fail("Esperava IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun ioExceptionInDataStore_fallsBackToDefaults_whileCancellationRethrows() = runTest {
        val ioFailingStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("disk error") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                throw UnsupportedOperationException()
            }
        }
        val repo = DataStorePreferencesRepository(ioFailingStore)
        assertEquals(ThemeMode.DEFAULT, repo.themeMode.first())
        assertEquals(WorkoutPreferences(), repo.workoutPreferences.first())
        assertEquals(true, repo.gamificationEnabled.first())

        val cancellingStore = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw CancellationException("cancelled") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                throw UnsupportedOperationException()
            }
        }
        val cancellingRepo = DataStorePreferencesRepository(cancellingStore)
        var caughtCancel = false
        try {
            cancellingRepo.themeMode.first()
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertEquals(true, caughtCancel)
    }
}
