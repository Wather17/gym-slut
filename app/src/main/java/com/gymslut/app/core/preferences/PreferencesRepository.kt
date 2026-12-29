package com.gymslut.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalTime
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

data class AcademyPreferences(
    val dailyNewLimit: Int = DEFAULT_DAILY_NEW_LIMIT,
    val desiredRetention: Double = DEFAULT_DESIRED_RETENTION,
    val reminderEnabled: Boolean = false,
    val reminderTimeLocal: String = DEFAULT_REMINDER_TIME_LOCAL
) {
    companion object {
        const val MIN_DAILY_NEW_LIMIT: Int = 1
        const val MAX_DAILY_NEW_LIMIT: Int = 100
        const val DEFAULT_DAILY_NEW_LIMIT: Int = 5

        const val MIN_DESIRED_RETENTION: Double = 0.70
        const val MAX_DESIRED_RETENTION: Double = 0.97
        const val DEFAULT_DESIRED_RETENTION: Double = 0.90

        const val DEFAULT_REMINDER_TIME_LOCAL: String = "20:00"

        private val TIME_HH_MM_REGEX = Regex("^\\d{2}:\\d{2}$")

        fun isValidDailyNewLimit(value: Int): Boolean =
            value in MIN_DAILY_NEW_LIMIT..MAX_DAILY_NEW_LIMIT

        fun isValidDesiredRetention(value: Double): Boolean =
            value.isFinite() && value in MIN_DESIRED_RETENTION..MAX_DESIRED_RETENTION

        fun isValidReminderTimeLocal(value: String): Boolean =
            TIME_HH_MM_REGEX.matches(value) && runCatching { LocalTime.parse(value) }.isSuccess
    }
}

/**
 * Repositório de preferências do usuário persistidas via DataStore Preferences.
 */
interface PreferencesRepository {
    val themeMode: Flow<ThemeMode>
    val workoutPreferences: Flow<WorkoutPreferences>
    val academyPreferences: Flow<AcademyPreferences>
        get() = flowOf(AcademyPreferences())
    val gamificationEnabled: Flow<Boolean>
        get() = flowOf(true)
    val telemetryCollectionEnabled: Flow<Boolean>
        get() = flowOf(true)
    val includeTelemetryInBackup: Flow<Boolean>
        get() = flowOf(true)
    val healthConnectLastSyncEpochMs: Flow<Long?>
        get() = flowOf(null)
    val healthConnectInitialBackfillCompleted: Flow<Boolean>
        get() = flowOf(false)

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setKeepScreenOn(enabled: Boolean)
    suspend fun setHapticFeedbackEnabled(enabled: Boolean)
    suspend fun setAutoStartRestTimer(enabled: Boolean)
    suspend fun setRestTimerVibrationEnabled(enabled: Boolean)
    suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) = Unit
    suspend fun setAcademyDailyNewLimit(limit: Int) = Unit
    suspend fun setAcademyDesiredRetention(retention: Double) = Unit
    suspend fun setAcademyReminderEnabled(enabled: Boolean) = Unit
    suspend fun setAcademyReminderTimeLocal(timeLocal: String) = Unit
    suspend fun setGamificationEnabled(enabled: Boolean) = Unit
    suspend fun setTelemetryCollectionEnabled(enabled: Boolean) = Unit
    suspend fun setIncludeTelemetryInBackup(enabled: Boolean) = Unit
    suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) = Unit
    suspend fun setHealthConnectInitialBackfillCompleted(completed: Boolean) = Unit

    /** Estado efêmero de UI por sessão em andamento (excluído do backup .zip/R2). */
    fun observeDismissedProgressionExerciseIds(sessionId: Long): Flow<Set<Long>> = flowOf(emptySet())
    suspend fun dismissProgressionExercise(sessionId: Long, exerciseId: Long) = Unit
    suspend fun clearDismissedProgressionForSession(sessionId: Long) = Unit

    /** Efêmero e excluído do backup; relaciona exercício à sessão em que o usuário manteve o valor. */
    fun observeProgressionCooldownSessions(): Flow<Map<Long, Long>> = flowOf(emptyMap())
    suspend fun setProgressionCooldownSession(exerciseId: Long, sessionId: Long) = Unit
    suspend fun clearProgressionCooldownSession(exerciseId: Long) = Unit
    suspend fun clearAllProgressionCooldowns() = Unit

    suspend fun resetToDefaults() {
        setThemeMode(ThemeMode.DEFAULT)
        setKeepScreenOn(true)
        setHapticFeedbackEnabled(true)
        setAutoStartRestTimer(true)
        setRestTimerVibrationEnabled(true)
        setWorkoutNotificationControlEnabled(true)
        setAcademyDailyNewLimit(AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT)
        setAcademyDesiredRetention(AcademyPreferences.DEFAULT_DESIRED_RETENTION)
        setAcademyReminderEnabled(false)
        setAcademyReminderTimeLocal(AcademyPreferences.DEFAULT_REMINDER_TIME_LOCAL)
        setGamificationEnabled(true)
        setHealthConnectLastSyncEpochMs(null)
        setHealthConnectInitialBackfillCompleted(false)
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

    override val academyPreferences: Flow<AcademyPreferences> =
        safeData.map { prefs ->
            val storedDailyLimit = prefs[ACADEMY_DAILY_NEW_LIMIT_KEY]
            val dailyNewLimit = if (
                storedDailyLimit != null &&
                AcademyPreferences.isValidDailyNewLimit(storedDailyLimit)
            ) {
                storedDailyLimit
            } else {
                AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT
            }

            val storedRetention = prefs[ACADEMY_DESIRED_RETENTION_KEY]
            val desiredRetention = if (
                storedRetention != null &&
                AcademyPreferences.isValidDesiredRetention(storedRetention)
            ) {
                storedRetention
            } else {
                AcademyPreferences.DEFAULT_DESIRED_RETENTION
            }

            val storedReminderTime = prefs[ACADEMY_REMINDER_TIME_LOCAL_KEY]
            val reminderTimeLocal = if (
                storedReminderTime != null &&
                AcademyPreferences.isValidReminderTimeLocal(storedReminderTime)
            ) {
                storedReminderTime
            } else {
                AcademyPreferences.DEFAULT_REMINDER_TIME_LOCAL
            }

            AcademyPreferences(
                dailyNewLimit = dailyNewLimit,
                desiredRetention = desiredRetention,
                reminderEnabled = prefs[ACADEMY_REMINDER_ENABLED_KEY] ?: false,
                reminderTimeLocal = reminderTimeLocal
            )
        }

    override val gamificationEnabled: Flow<Boolean> =
        safeData.map { prefs ->
            prefs[GAMIFICATION_ENABLED_KEY] ?: true
        }

    override val telemetryCollectionEnabled: Flow<Boolean> =
        safeData.map { prefs ->
            prefs[TELEMETRY_COLLECTION_ENABLED_KEY] ?: true
        }

    override val includeTelemetryInBackup: Flow<Boolean> =
        safeData.map { prefs ->
            prefs[INCLUDE_TELEMETRY_IN_BACKUP_KEY] ?: true
        }

    override val healthConnectLastSyncEpochMs: Flow<Long?> =
        safeData.map { prefs ->
            prefs[HEALTH_CONNECT_LAST_SYNC_EPOCH_MS_KEY]
        }

    override val healthConnectInitialBackfillCompleted: Flow<Boolean> =
        safeData.map { prefs ->
            prefs[HEALTH_CONNECT_INITIAL_BACKFILL_COMPLETED_KEY] ?: false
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

    override suspend fun setAcademyDailyNewLimit(limit: Int) {
        require(AcademyPreferences.isValidDailyNewLimit(limit)) {
            "Limite diário de cartões novos fora do intervalo [${AcademyPreferences.MIN_DAILY_NEW_LIMIT}, ${AcademyPreferences.MAX_DAILY_NEW_LIMIT}]: $limit."
        }
        dataStore.edit { prefs ->
            prefs[ACADEMY_DAILY_NEW_LIMIT_KEY] = limit
        }
    }

    override suspend fun setAcademyDesiredRetention(retention: Double) {
        require(AcademyPreferences.isValidDesiredRetention(retention)) {
            "Retenção desejada fora do intervalo [${AcademyPreferences.MIN_DESIRED_RETENTION}, ${AcademyPreferences.MAX_DESIRED_RETENTION}]: $retention."
        }
        dataStore.edit { prefs ->
            prefs[ACADEMY_DESIRED_RETENTION_KEY] = retention
        }
    }

    override suspend fun setAcademyReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[ACADEMY_REMINDER_ENABLED_KEY] = enabled
        }
    }

    override suspend fun setAcademyReminderTimeLocal(timeLocal: String) {
        require(AcademyPreferences.isValidReminderTimeLocal(timeLocal)) {
            "Horário de lembrete da Academy inválido (esperado HH:mm): $timeLocal."
        }
        dataStore.edit { prefs ->
            prefs[ACADEMY_REMINDER_TIME_LOCAL_KEY] = timeLocal
        }
    }

    override suspend fun setGamificationEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[GAMIFICATION_ENABLED_KEY] = enabled
        }
    }

    override suspend fun setTelemetryCollectionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[TELEMETRY_COLLECTION_ENABLED_KEY] = enabled
        }
    }

    override suspend fun setIncludeTelemetryInBackup(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[INCLUDE_TELEMETRY_IN_BACKUP_KEY] = enabled
        }
    }

    override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) {
        dataStore.edit { prefs ->
            if (epochMs == null) {
                prefs.remove(HEALTH_CONNECT_LAST_SYNC_EPOCH_MS_KEY)
            } else {
                prefs[HEALTH_CONNECT_LAST_SYNC_EPOCH_MS_KEY] = epochMs
            }
        }
    }

    override suspend fun setHealthConnectInitialBackfillCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[HEALTH_CONNECT_INITIAL_BACKFILL_COMPLETED_KEY] = completed
        }
    }

    override fun observeDismissedProgressionExerciseIds(sessionId: Long): Flow<Set<Long>> =
        safeData.map { prefs ->
            prefs[dismissedProgressionKey(sessionId)]
                ?.mapNotNull { it.toLongOrNull() }
                ?.toSet()
                .orEmpty()
        }

    override suspend fun dismissProgressionExercise(sessionId: Long, exerciseId: Long) {
        val key = dismissedProgressionKey(sessionId)
        dataStore.edit { prefs ->
            val current = prefs[key].orEmpty()
            prefs[key] = current + exerciseId.toString()
        }
    }

    override suspend fun clearDismissedProgressionForSession(sessionId: Long) {
        dataStore.edit { prefs ->
            prefs.remove(dismissedProgressionKey(sessionId))
        }
    }

    override fun observeProgressionCooldownSessions(): Flow<Map<Long, Long>> =
        safeData.map { prefs ->
            prefs[PROGRESSION_COOLDOWN_SESSIONS_KEY].orEmpty().mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size != 2) return@mapNotNull null
                val exerciseId = parts[0].toLongOrNull() ?: return@mapNotNull null
                val sessionId = parts[1].toLongOrNull() ?: return@mapNotNull null
                exerciseId to sessionId
            }.toMap()
        }

    override suspend fun setProgressionCooldownSession(exerciseId: Long, sessionId: Long) {
        require(exerciseId > 0L && sessionId > 0L)
        dataStore.edit { prefs ->
            val prefix = "$exerciseId:"
            val current = prefs[PROGRESSION_COOLDOWN_SESSIONS_KEY].orEmpty()
                .filterNot { it.startsWith(prefix) }
                .toSet()
            prefs[PROGRESSION_COOLDOWN_SESSIONS_KEY] = current + "$exerciseId:$sessionId"
        }
    }

    override suspend fun clearProgressionCooldownSession(exerciseId: Long) {
        dataStore.edit { prefs ->
            val prefix = "$exerciseId:"
            val remaining = prefs[PROGRESSION_COOLDOWN_SESSIONS_KEY].orEmpty()
                .filterNot { it.startsWith(prefix) }
                .toSet()
            if (remaining.isEmpty()) {
                prefs.remove(PROGRESSION_COOLDOWN_SESSIONS_KEY)
            } else {
                prefs[PROGRESSION_COOLDOWN_SESSIONS_KEY] = remaining
            }
        }
    }

    override suspend fun clearAllProgressionCooldowns() {
        dataStore.edit { prefs -> prefs.remove(PROGRESSION_COOLDOWN_SESSIONS_KEY) }
    }

    override suspend fun resetToDefaults() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    internal companion object {
        fun dismissedProgressionKey(sessionId: Long) =
            stringSetPreferencesKey("dismissed_progression_exercise_ids_$sessionId")
        val PROGRESSION_COOLDOWN_SESSIONS_KEY = stringSetPreferencesKey("progression_cooldown_sessions")

        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
        val KEEP_SCREEN_ON_KEY = booleanPreferencesKey("keep_screen_on")
        val HAPTIC_FEEDBACK_KEY = booleanPreferencesKey("haptic_feedback_enabled")
        val AUTO_START_REST_TIMER_KEY = booleanPreferencesKey("auto_start_rest_timer")
        val REST_TIMER_VIBRATION_KEY = booleanPreferencesKey("rest_timer_vibration_enabled")
        val WORKOUT_NOTIFICATION_CONTROL_KEY = booleanPreferencesKey("workout_notification_control_enabled")
        val ACADEMY_DAILY_NEW_LIMIT_KEY = intPreferencesKey("academy_daily_new_limit")
        val ACADEMY_DESIRED_RETENTION_KEY = doublePreferencesKey("academy_desired_retention")
        val ACADEMY_REMINDER_ENABLED_KEY = booleanPreferencesKey("academy_reminder_enabled")
        val ACADEMY_REMINDER_TIME_LOCAL_KEY = stringPreferencesKey("academy_reminder_time_local")
        val GAMIFICATION_ENABLED_KEY = booleanPreferencesKey("gamification_enabled")
        val TELEMETRY_COLLECTION_ENABLED_KEY = booleanPreferencesKey("telemetry_collection_enabled")
        val INCLUDE_TELEMETRY_IN_BACKUP_KEY = booleanPreferencesKey("include_telemetry_in_backup")
        val HEALTH_CONNECT_LAST_SYNC_EPOCH_MS_KEY = longPreferencesKey("health_connect_last_sync_epoch_ms")
        val HEALTH_CONNECT_INITIAL_BACKFILL_COMPLETED_KEY = booleanPreferencesKey("health_connect_initial_backfill_completed")
    }
}
