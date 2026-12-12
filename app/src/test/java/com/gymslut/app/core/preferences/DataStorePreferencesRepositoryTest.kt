package com.gymslut.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
