package com.gymslut.app.debugtools

import com.gymslut.app.BuildConfig
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.feature.workout.RestTimerSessionManager
import com.gymslut.app.feature.workout.RestTimerState
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

data class DebugTableCounts(
    val equipment: Int = 0,
    val exercises: Int = 0,
    val trainingPlans: Int = 0,
    val workoutTemplates: Int = 0,
    val workoutExercises: Int = 0,
    val weeklySchedule: Int = 0,
    val workoutSessions: Int = 0,
    val sessionSets: Int = 0,
    val bodyWeights: Int = 0,
    val waistMeasurements: Int = 0
)

data class DebugDiagnosticsSnapshot(
    val applicationId: String = BuildConfig.APPLICATION_ID,
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val buildType: String = BuildConfig.BUILD_TYPE,
    val backupSchemaVersion: Int = BackupPayload.CURRENT_SCHEMA_VERSION,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val workoutPreferences: WorkoutPreferences = WorkoutPreferences(),
    val timerState: RestTimerState = RestTimerState(),
    val tableCounts: DebugTableCounts = DebugTableCounts()
) {
    fun formatAsClipboardReport(): String = buildString {
        appendLine("Gym Slut — Diagnóstico Debug")
        appendLine("App: $applicationId ($buildType)")
        appendLine("Versão: $versionName ($versionCode) • Backup schema v$backupSchemaVersion")
        appendLine("Tema: ${themeMode.name} (${themeMode.labelPtBr})")
        appendLine(
            "Preferências: keepScreenOn=${workoutPreferences.keepScreenOn}, " +
                "haptic=${workoutPreferences.hapticFeedbackEnabled}, " +
                "autoStartTimer=${workoutPreferences.autoStartRestTimer}, " +
                "timerVibration=${workoutPreferences.restTimerVibrationEnabled}"
        )
        appendLine(
            "Timer: active=${timerState.isActive}, paused=${timerState.isPaused}, " +
                "remaining=${timerState.remainingSeconds}s, exercise=${timerState.exerciseName.ifBlank { "-" }}"
        )
        appendLine("Room:")
        appendLine("  equipment=${tableCounts.equipment}")
        appendLine("  exercises=${tableCounts.exercises}")
        appendLine("  training_plans=${tableCounts.trainingPlans}")
        appendLine("  workout_templates=${tableCounts.workoutTemplates}")
        appendLine("  workout_exercises=${tableCounts.workoutExercises}")
        appendLine("  weekly_schedule=${tableCounts.weeklySchedule}")
        appendLine("  workout_sessions=${tableCounts.workoutSessions}")
        appendLine("  session_sets=${tableCounts.sessionSets}")
        appendLine("  body_weights=${tableCounts.bodyWeights}")
        appendLine("  waist_measurements=${tableCounts.waistMeasurements}")
    }.trimEnd()
}

interface DebugDiagnosticsProvider {
    suspend fun loadSnapshot(): DebugDiagnosticsSnapshot
}

@Singleton
class DebugDiagnosticsRepository @Inject constructor(
    private val backupDao: BackupDao,
    private val preferencesRepository: PreferencesRepository,
    private val restTimerSessionManager: RestTimerSessionManager
) : DebugDiagnosticsProvider {

    override suspend fun loadSnapshot(): DebugDiagnosticsSnapshot {
        val db = backupDao.readFullSnapshot()
        val theme = preferencesRepository.themeMode.first()
        val prefs = preferencesRepository.workoutPreferences.first()
        val timer = restTimerSessionManager.state.value

        return DebugDiagnosticsSnapshot(
            themeMode = theme,
            workoutPreferences = prefs,
            timerState = timer,
            tableCounts = DebugTableCounts(
                equipment = db.equipment.size,
                exercises = db.exercises.size,
                trainingPlans = db.plans.size,
                workoutTemplates = db.templates.size,
                workoutExercises = db.workoutExercises.size,
                weeklySchedule = db.weeklySchedule.size,
                workoutSessions = db.sessions.size,
                sessionSets = db.sessionSets.size,
                bodyWeights = db.bodyWeights.size,
                waistMeasurements = db.waistMeasurements.size
            )
        )
    }
}
