package com.gymslut.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.gymSlutDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gym_slut_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

data class WorkoutPreferences(
    val keepScreenOn: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val autoStartRestTimer: Boolean = true,
    val restTimerVibrationEnabled: Boolean = true,
    val workoutNotificationControlEnabled: Boolean = true
)

/**
 * Repositório de preferências do usuário persistidas via DataStore Preferences.
 */
interface PreferencesRepository {
    val themeMode: Flow<ThemeMode>
    val workoutPreferences: Flow<WorkoutPreferences>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setKeepScreenOn(enabled: Boolean)
    suspend fun setHapticFeedbackEnabled(enabled: Boolean)
    suspend fun setAutoStartRestTimer(enabled: Boolean)
    suspend fun setRestTimerVibrationEnabled(enabled: Boolean)
    suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) = Unit
    suspend fun resetToDefaults() {
        setThemeMode(ThemeMode.DEFAULT)
        setKeepScreenOn(true)
        setHapticFeedbackEnabled(true)
        setAutoStartRestTimer(true)
        setRestTimerVibrationEnabled(true)
        setWorkoutNotificationControlEnabled(true)
    }
}

@Singleton
class DataStorePreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>
) : PreferencesRepository {

    @Inject
    constructor(@ApplicationContext context: Context) : this(context.gymSlutDataStore)

    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) {
            emit(emptyPreferences())
        } else {
            throw e
        }
    }

    override val themeMode: Flow<ThemeMode> =
        safeData.map { prefs ->
            ThemeMode.fromStorageValue(prefs[THEME_MODE_KEY])
        }

    override val workoutPreferences: Flow<WorkoutPreferences> =
        safeData.map { prefs ->
            WorkoutPreferences(
                keepScreenOn = prefs[KEEP_SCREEN_ON_KEY] ?: true,
                hapticFeedbackEnabled = prefs[HAPTIC_FEEDBACK_KEY] ?: true,
                autoStartRestTimer = prefs[AUTO_START_REST_TIMER_KEY] ?: true,
                restTimerVibrationEnabled = prefs[REST_TIMER_VIBRATION_KEY] ?: true,
                workoutNotificationControlEnabled = prefs[WORKOUT_NOTIFICATION_CONTROL_KEY] ?: true
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = mode.name
        }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEEP_SCREEN_ON_KEY] = enabled
        }
    }

    override suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[HAPTIC_FEEDBACK_KEY] = enabled
        }
    }

    override suspend fun setAutoStartRestTimer(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[AUTO_START_REST_TIMER_KEY] = enabled
        }
    }

    override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[REST_TIMER_VIBRATION_KEY] = enabled
        }
    }

    override suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[WORKOUT_NOTIFICATION_CONTROL_KEY] = enabled
        }
    }

    override suspend fun resetToDefaults() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
        val HAPTIC_FEEDBACK_KEY = booleanPreferencesKey("haptic_feedback_enabled")
        val AUTO_START_REST_TIMER_KEY = booleanPreferencesKey("auto_start_rest_timer")
        val REST_TIMER_VIBRATION_KEY = booleanPreferencesKey("rest_timer_vibration_enabled")
        val WORKOUT_NOTIFICATION_CONTROL_KEY = booleanPreferencesKey("workout_notification_control_enabled")
    }
}
