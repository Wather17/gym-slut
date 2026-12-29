package com.gymslut.app.debugtools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.gymslut.app.BuildConfig
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.gamification.GamificationAchievementId
import com.gymslut.app.core.gamification.GamificationDomain
import com.gymslut.app.core.gamification.GamificationEngine
import com.gymslut.app.core.gamification.GamificationInput
import com.gymslut.app.core.gamification.GamificationRankTier
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.feature.health.HealthSyncFeedbackFormatter
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.notification.ActiveWorkoutNotificationController
import com.gymslut.app.core.notification.WorkoutNotificationMode
import com.gymslut.app.core.notification.WorkoutNotificationRenderState
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.feature.settings.formatEpochTimestamp
import com.gymslut.app.feature.workout.RestTimerSessionManager
import com.gymslut.app.feature.workout.RestTimerState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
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
    val waistMeasurements: Int = 0,
    val foodItems: Int = 0,
    val mealPlans: Int = 0,
    val mealOptions: Int = 0,
    val mealDaySchedules: Int = 0,
    val mealCheckIns: Int = 0,
    val reminders: Int = 0,
    val foodPrices: Int = 0,
    val shoppingPreferences: Int = 0,
    val shoppingManualItems: Int = 0,
    val metabolicProfile: Int = 0,
    val academyCards: Int = 0,
    val academyReviewLogs: Int = 0,
    val dailyHealthMetrics: Int = 0,
    val hydrationEntries: Int = 0
)

data class DebugHealthDiagnostics(
    val availability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val totalDays: Int = 0,
    val latestSleepMinutes: Int? = null,
    val latestSleepDateEpochDay: Long? = null,
    val todaySteps: Int? = null,
    val todayHydrationMl: Int? = null,
    val lastSyncFormatted: String = "-",
    val hydrationEntriesCount: Int = 0,
    val daysSinceLastHydration: Long? = null,
    val initialBackfillCompleted: Boolean = false,
    val lastSyncOutcome: String = "IDLE",
    val lastSyncSummary: String = "-",
    val latestEstimatedTotalKcal: Double? = null,
    val latestMinHeartRateBpm: Int? = null
)

data class DebugAcademyDiagnostics(
    val activeCards: Int = 0,
    val archivedCards: Int = 0,
    val newCards: Int = 0,
    val dueNowCards: Int = 0,
    val learnedCards: Int = 0,
    val learningOrRelearningCards: Int = 0,
    val totalReviews: Int = 0
) {
    val totalCards: Int
        get() = activeCards + archivedCards
}

data class DebugMediaDiagnostics(
    val equipmentWithCustomPhoto: Int = 0,
    val exercisesWithCustomPhoto: Int = 0,
    val exercisesWithYouTubeUrl: Int = 0,
    val diskFileCount: Int = 0,
    val orphanFileCount: Int = 0,
    val totalDiskBytes: Long = 0L
) {
    val formattedDiskSize: String
        get() = when {
            totalDiskBytes < 1024L -> "${totalDiskBytes} B"
            totalDiskBytes < 1024L * 1024L -> "${totalDiskBytes / 1024L} KB"
            else -> String.format(java.util.Locale.US, "%.2f MB", totalDiskBytes / (1024.0 * 1024.0))
        }
}

data class DebugCloudDiagnostics(
    val configured: Boolean = false,
    val bucketAndPrefix: String = "-",
    val modeLabel: String = DebugCloudBackupMode.REAL.name,
    val autoBackupEnabled: Boolean = true,
    val wifiOnly: Boolean = true,
    val retentionCount: Int = 5,
    val lastStatus: String = "IDLE",
    val lastSuccessFormatted: String = "-",
    val fakeSnapshotCount: Int? = null
)

data class DebugWorkoutNotificationDiagnostics(
    val permissionGranted: Boolean = true,
    val mode: WorkoutNotificationMode = WorkoutNotificationMode.INACTIVE,
    val sessionId: Long? = null,
    val exerciseName: String? = null,
    val exerciseOrderIndex: Int? = null,
    val setNumber: Int? = null,
    val isServiceRunning: Boolean = false,
    val startAttempts: Int = 0,
    val startFailures: Int = 0,
    val lastFailureReason: String? = null,
    val repostCount: Int = 0
)

data class DebugGamificationDiagnostics(
    val enabled: Boolean = true,
    val level: Int = 1,
    val rankTierLabel: String = GamificationRankTier.BEGINNER.labelPtBr,
    val totalXp: Long = 0L,
    val todayXp: Int = 0,
    val todayCapXp: Int = GamificationDomain.totalDailyCapXp,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val currentFirmWorkoutWeeks: Int = 0,
    val totalFirmWorkoutWeeks: Int = 0,
    val unlockedAchievements: Int = 0,
    val totalAchievements: Int = GamificationAchievementId.entries.size
)

data class DebugProgressionExerciseDiagnostic(
    val workoutName: String,
    val exerciseName: String,
    val trackingType: ExerciseTrackingType,
    val guidance: String,
    val consolidationReason: String?,
    val consolidatedSessions: Int?,
    val requiredSessions: Int?,
    val baseLoadKg: Double?,
    val suggestedLoadKg: Double?,
    val jumpPercent: Double?,
    val inCooldown: Boolean,
    val gateSummary: String
)

data class DebugProgressionDiagnostics(
    val activePlanName: String? = null,
    val activeCooldownCount: Int = 0,
    val exercises: List<DebugProgressionExerciseDiagnostic> = emptyList(),
    val emptyMessage: String = "Nenhum plano ativo com exercícios prescritos."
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
    val workoutNotification: DebugWorkoutNotificationDiagnostics = DebugWorkoutNotificationDiagnostics(),
    val tableCounts: DebugTableCounts = DebugTableCounts(),
    val academy: DebugAcademyDiagnostics = DebugAcademyDiagnostics(),
    val gamification: DebugGamificationDiagnostics = DebugGamificationDiagnostics(),
    val media: DebugMediaDiagnostics = DebugMediaDiagnostics(),
    val cloud: DebugCloudDiagnostics = DebugCloudDiagnostics(),
    val health: DebugHealthDiagnostics = DebugHealthDiagnostics(),
    val progression: DebugProgressionDiagnostics = DebugProgressionDiagnostics()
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
                "timerVibration=${workoutPreferences.restTimerVibrationEnabled}, " +
                "workoutNotificationControl=${workoutPreferences.workoutNotificationControlEnabled}"
        )
        appendLine(
            "Notificação de treino: mode=${workoutNotification.mode}, " +
                "permission=${workoutNotification.permissionGranted}, " +
                "serviceRunning=${workoutNotification.isServiceRunning}, " +
                "startAttempts=${workoutNotification.startAttempts}, " +
                "startFailures=${workoutNotification.startFailures}, " +
                "reposts=${workoutNotification.repostCount}, " +
                "lastFailure=${workoutNotification.lastFailureReason ?: "-"}, " +
                "session=${workoutNotification.sessionId ?: "-"}, " +
                "exercise=${workoutNotification.exerciseName ?: "-"}, " +
                "set=${workoutNotification.setNumber ?: "-"}"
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
        appendLine("  food_items=${tableCounts.foodItems}")
        appendLine("  meal_plans=${tableCounts.mealPlans}")
        appendLine("  metabolic_profile=${tableCounts.metabolicProfile}")
        appendLine("  meal_options=${tableCounts.mealOptions}")
        appendLine("  meal_day_schedules=${tableCounts.mealDaySchedules}")
        appendLine("  meal_check_ins=${tableCounts.mealCheckIns}")
        appendLine("  reminders=${tableCounts.reminders}")
        appendLine("  food_prices=${tableCounts.foodPrices}")
        appendLine("  shopping_preferences=${tableCounts.shoppingPreferences}")
        appendLine("  shopping_manual_items=${tableCounts.shoppingManualItems}")
        appendLine("  academy_cards=${tableCounts.academyCards}")
        appendLine("  academy_review_logs=${tableCounts.academyReviewLogs}")
        appendLine("  daily_health_metrics=${tableCounts.dailyHealthMetrics}")
        appendLine("  hydration_entries=${tableCounts.hydrationEntries}")
        appendLine("Saúde (Health Connect):")
        appendLine(
            "  availability=${health.availability.name}, days=${health.totalDays}, " +
                "last_sync=${health.lastSyncFormatted}"
        )
        val sleepLabel = health.latestSleepMinutes?.let { mins ->
            "${mins / 60}h${(mins % 60).toString().padStart(2, '0')}m"
        } ?: "-"
        appendLine(
            "  last_sleep=$sleepLabel, today_steps=${health.todaySteps ?: "-"}, " +
                "today_hydration_ml=${health.todayHydrationMl ?: "-"}, " +
                "hydration_entries=${health.hydrationEntriesCount}, " +
                "days_since_hydration=${health.daysSinceLastHydration ?: "-"}"
        )
        appendLine(
            "  backfill_completed=${health.initialBackfillCompleted}, " +
                "last_outcome=${health.lastSyncOutcome}, " +
                "last_summary=${health.lastSyncSummary}"
        )
        appendLine(
            "  latest_total_kcal_est=${health.latestEstimatedTotalKcal?.toInt() ?: "-"}, " +
                "latest_min_hr_bpm=${health.latestMinHeartRateBpm ?: "-"}"
        )
        appendLine("Gym Academy:")
        appendLine(
            "  active=${academy.activeCards}, archived=${academy.archivedCards}, " +
                "due_now=${academy.dueNowCards}, new=${academy.newCards}, " +
                "learned=${academy.learnedCards}, learning=${academy.learningOrRelearningCards}, " +
                "reviews=${academy.totalReviews}"
        )
        appendLine("Gamificação:")
        appendLine(
            "  enabled=${gamification.enabled}, level=${gamification.level}, rank=${gamification.rankTierLabel}, " +
                "xp=${gamification.totalXp} (${gamification.todayXp}/${gamification.todayCapXp} hoje)"
        )
        appendLine(
            "  streak=${gamification.currentStreakDays}/${gamification.bestStreakDays}d, " +
                "firm_weeks=${gamification.currentFirmWorkoutWeeks}/${gamification.totalFirmWorkoutWeeks}, " +
                "achievements=${gamification.unlockedAchievements}/${gamification.totalAchievements}"
        )
        appendLine("Mídia & Guia:")
        appendLine("  equipment_photos=${media.equipmentWithCustomPhoto}")
        appendLine("  exercise_photos=${media.exercisesWithCustomPhoto}")
        appendLine("  youtube_urls=${media.exercisesWithYouTubeUrl}")
        appendLine("  disk_files=${media.diskFileCount}, orphans=${media.orphanFileCount}, size=${media.formattedDiskSize}")
        appendLine("Nuvem (R2):")
        appendLine("  configured=${if (cloud.configured) "Sim" else "Não"}")
        appendLine("  bucket_prefix=${cloud.bucketAndPrefix}")
        appendLine("  debug_mode=${cloud.modeLabel}")
        appendLine("  auto_backup=${cloud.autoBackupEnabled}, wifi_only=${cloud.wifiOnly}, retention=${cloud.retentionCount}")
        appendLine("  last_status=${cloud.lastStatus}, last_success=${cloud.lastSuccessFormatted}")
        appendLine("Progressão:")
        appendLine("  active_plan=${progression.activePlanName ?: "-"}, cooldowns=${progression.activeCooldownCount}")
        progression.exercises.forEach { exercise ->
            appendLine(
                "  ${exercise.workoutName} / ${exercise.exerciseName}: ${exercise.trackingType}, " +
                    "${exercise.guidance} (${exercise.consolidationReason ?: "-"}), " +
                    "${exercise.consolidatedSessions ?: "-"}/${exercise.requiredSessions ?: "-"}, " +
                    "load=${exercise.baseLoadKg ?: "-"}->${exercise.suggestedLoadKg ?: "-"}, " +
                    "jump=${exercise.jumpPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "-"}, " +
                    "cooldown=${exercise.inCooldown}; ${exercise.gateSummary}"
            )
        }
        cloud.fakeSnapshotCount?.let { count ->
            appendLine("  fake_bucket_snapshots=$count")
        }
    }.trimEnd()
}

interface DebugDiagnosticsProvider {
    suspend fun loadSnapshot(): DebugDiagnosticsSnapshot
}

@Singleton
class DebugDiagnosticsRepository internal constructor(
    private val backupDao: BackupDao,
    private val preferencesRepository: PreferencesRepository,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val r2CredentialsStore: R2CredentialsStore? = null,
    private val cloudPreferencesStore: CloudBackupPreferencesStore? = null,
    private val cloudOverrideStore: DebugCloudBackupOverrideStore? = null,
    private val debugCloudClient: DebugCloudBackupClient? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val context: Context? = null,
    private val notificationController: ActiveWorkoutNotificationController? = null,
    private val currentTimeProvider: CurrentTimeProvider = object : CurrentTimeProvider {
        override fun nowInstant(): Instant = Instant.now()
    },
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val healthSyncManager: HealthSyncManager? = null
) : DebugDiagnosticsProvider {

    @Inject
    constructor(
        backupDao: BackupDao,
        preferencesRepository: PreferencesRepository,
        restTimerSessionManager: RestTimerSessionManager,
        mediaStorage: CatalogMediaStorage,
        r2CredentialsStore: R2CredentialsStore?,
        cloudPreferencesStore: CloudBackupPreferencesStore?,
        cloudOverrideStore: DebugCloudBackupOverrideStore?,
        debugCloudClient: DebugCloudBackupClient?,
        @ApplicationContext context: Context,
        notificationController: ActiveWorkoutNotificationController,
        currentTimeProvider: CurrentTimeProvider,
        healthConnectGateway: HealthConnectGateway,
        healthSyncManager: HealthSyncManager
    ) : this(
        backupDao = backupDao,
        preferencesRepository = preferencesRepository,
        restTimerSessionManager = restTimerSessionManager,
        mediaStorage = mediaStorage,
        r2CredentialsStore = r2CredentialsStore,
        cloudPreferencesStore = cloudPreferencesStore,
        cloudOverrideStore = cloudOverrideStore,
        debugCloudClient = debugCloudClient,
        ioDispatcher = Dispatchers.IO,
        context = context,
        notificationController = notificationController,
        currentTimeProvider = currentTimeProvider,
        healthConnectGateway = healthConnectGateway,
        healthSyncManager = healthSyncManager
    )

    override suspend fun loadSnapshot(): DebugDiagnosticsSnapshot {
        val db = backupDao.readFullSnapshot()
        val theme = preferencesRepository.themeMode.first()
        val prefs = preferencesRepository.workoutPreferences.first()
        val progressionCooldowns = preferencesRepository.observeProgressionCooldownSessions().first()
        val gamificationEnabled = preferencesRepository.gamificationEnabled.first()
        val lastHealthSyncEpochMs = preferencesRepository.healthConnectLastSyncEpochMs.first()
        val initialBackfillCompleted = preferencesRepository.healthConnectInitialBackfillCompleted.first()
        val lastSyncDiag = healthSyncManager?.lastSyncDiagnostics?.value
        val healthAvailability = healthConnectGateway?.getAvailability()
            ?: HealthConnectAvailability.NOT_SUPPORTED
        val timer = restTimerSessionManager.state.value
        val notificationState = notificationController?.renderState?.value
            ?: WorkoutNotificationRenderState.Inactive
        val (diskPaths, stats, r2Config) = withContext(ioDispatcher) {
            Triple(
                mediaStorage.listRelativePaths(),
                mediaStorage.inspectStats(),
                r2CredentialsStore?.getConfig()
            )
        }
        val referencedPaths = (
            db.equipment.mapNotNull { it.customImagePath } +
                db.exercises.mapNotNull { it.customImagePath }
            ).toSet()
        val orphanCount = diskPaths.count { it !in referencedPaths }
        val cloudSettings = cloudPreferencesStore?.settings?.first()
        val cloudStatus = cloudPreferencesStore?.status?.first()
        val cloudMode = cloudOverrideStore?.mode?.value ?: DebugCloudBackupMode.REAL
        val fakeCount = if (cloudMode != DebugCloudBackupMode.REAL) {
            debugCloudClient?.countFakeSnapshots()
        } else {
            null
        }

        val nowEpochMs = currentTimeProvider.nowEpochMs()
        val zoneId = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val activePlanId = db.plans.firstOrNull { it.isActive }?.id
        val activePlan = db.plans.firstOrNull { it.id == activePlanId }
        val activeTemplates = db.templates.filter { it.planId == activePlanId }
        val activeTemplateIds = activeTemplates.map { it.id }.toSet()
        val activeExerciseRows = db.workoutExercises.filter { it.workoutTemplateId in activeTemplateIds }
        val finishedSessionsById = db.sessions.filter { it.finishedAtEpochMs != null }.associateBy { it.id }
        val progressionExerciseDiagnostics = activeExerciseRows.mapNotNull { prescribed ->
                val exercise = db.exercises.firstOrNull { it.id == prescribed.exerciseId } ?: return@mapNotNull null
                val equipmentIncrement = db.equipment.firstOrNull { it.id == exercise.equipmentId }?.loadIncrementKg
                val recentSessions = db.sessionSets
                    .asSequence()
                    .filter {
                        it.exerciseId == prescribed.exerciseId && it.completed &&
                            it.trackingTypeSnapshot == exercise.trackingType && it.setType == SessionSetType.WORKING
                    }
                    .groupBy { it.sessionId }
                    .mapNotNull { (sessionId, sets) ->
                        val session = finishedSessionsById[sessionId] ?: return@mapNotNull null
                        ProgressionSuggestionEngine.SessionSnapshot(
                            sets = sets,
                            finishedAtEpochMs = session.finishedAtEpochMs,
                            exerciseOrderIndex = sets.minOfOrNull { it.exerciseOrderIndex },
                            prescribedRestSeconds = sets.firstNotNullOfOrNull { it.restSeconds },
                            readiness = session.readiness
                        )
                    }
                    .sortedByDescending { it.finishedAtEpochMs ?: 0L }
                    .take(3)
                val cooldownSessionId = progressionCooldowns[prescribed.exerciseId]
                val inCooldown = cooldownSessionId != null &&
                    recentSessions.firstOrNull()?.sets?.firstOrNull()?.sessionId == cooldownSessionId
                val suggestion = ProgressionSuggestionEngine.evaluateSessions(
                    trackingType = exercise.trackingType,
                    targetSets = prescribed.targetSets,
                    targetReps = prescribed.targetReps,
                    targetRepsMin = prescribed.targetRepsMin,
                    targetDurationSeconds = prescribed.targetDurationSeconds,
                    recentSessions = recentSessions,
                    customLoadIncrementKg = equipmentIncrement,
                    nowEpochMs = nowEpochMs,
                    currentExerciseOrderIndex = prescribed.orderIndex,
                    prescribedRestSeconds = prescribed.restSeconds,
                    isInCooldown = inCooldown
                )
                val latestWorking = recentSessions.firstOrNull()?.sets.orEmpty()
                    .filter { it.completed && it.setType == SessionSetType.WORKING }
                val baseLoad = latestWorking.minOfOrNull { it.weightKg }
                val suggestedLoad = suggestion?.suggestedWeightKg
                val jumpPercent = if (baseLoad != null && baseLoad > 0.0 && suggestedLoad != null) {
                    ((suggestedLoad - baseLoad) / baseLoad) * 100.0
                } else null
                DebugProgressionExerciseDiagnostic(
                    workoutName = activeTemplates.firstOrNull { it.id == prescribed.workoutTemplateId }?.name ?: "-",
                    exerciseName = exercise.name,
                    trackingType = exercise.trackingType,
                    guidance = suggestion?.guidance?.name ?: "NO_SUGGESTION",
                    consolidationReason = suggestion?.consolidationReason?.name,
                    consolidatedSessions = suggestion?.consolidatedSessions,
                    requiredSessions = suggestion?.requiredSessions,
                    baseLoadKg = baseLoad,
                    suggestedLoadKg = suggestedLoad,
                    jumpPercent = jumpPercent,
                    inCooldown = inCooldown,
                    gateSummary = when {
                        suggestion == null -> "histórico insuficiente"
                        suggestion.consolidationReason != null -> "gate=${suggestion.consolidationReason.name}"
                        suggestion.orderChangedContext -> "ordem do exercício mudou"
                        else -> "gates aprovados"
                    }
                )
            }
        val progressionDiagnostics = DebugProgressionDiagnostics(
            activePlanName = activePlan?.name,
            activeCooldownCount = progressionExerciseDiagnostics.count { it.inCooldown },
            exercises = progressionExerciseDiagnostics
        )
        val activeSchedule = activePlanId?.let { id -> db.weeklySchedule.filter { it.planId == id } }.orEmpty()
        val gamificationSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = zoneId,
                workoutSessions = db.sessions.filter { it.finishedAtEpochMs != null },
                mealCheckIns = db.mealCheckIns,
                bodyWeights = db.bodyWeights,
                waistMeasurements = db.waistMeasurements,
                academyReviewLogs = db.academyReviewLogs,
                activeWeeklySchedule = activeSchedule
            )
        )
        val activeAcademyCards = db.academyCards.filter { it.status == AcademyCardStatus.ACTIVE }
        val archivedAcademyCards = db.academyCards.count { it.status == AcademyCardStatus.ARCHIVED }
        val dueNowAcademyCards = activeAcademyCards.count {
            it.state != AcademyCardState.NEW && it.dueEpochMs <= nowEpochMs
        }
        val newAcademyCards = activeAcademyCards.count { it.state == AcademyCardState.NEW }
        val learnedAcademyCards = activeAcademyCards.count { it.state == AcademyCardState.REVIEW }
        val learningAcademyCards = activeAcademyCards.count {
            it.state == AcademyCardState.LEARNING || it.state == AcademyCardState.RELEARNING
        }

        return DebugDiagnosticsSnapshot(
            themeMode = theme,
            workoutPreferences = prefs,
            progression = progressionDiagnostics,
            timerState = timer,
            workoutNotification = notificationDiagnostics(notificationState),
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
                waistMeasurements = db.waistMeasurements.size,
                foodItems = db.foodItems.size,
                mealPlans = db.mealPlans.size,
                mealOptions = db.mealOptions.size,
                mealDaySchedules = db.mealDaySchedules.size,
                mealCheckIns = db.mealCheckIns.size,
                reminders = db.reminders.size,
                foodPrices = db.foodPrices.size,
                shoppingPreferences = db.foodShoppingPreferences.size,
                shoppingManualItems = db.shoppingManualItems.size,
                metabolicProfile = if (db.metabolicProfile == null) 0 else 1,
                academyCards = db.academyCards.size,
                academyReviewLogs = db.academyReviewLogs.size,
                dailyHealthMetrics = db.dailyHealthMetrics.size,
                hydrationEntries = db.hydrationEntries.size
            ),
            academy = DebugAcademyDiagnostics(
                activeCards = activeAcademyCards.size,
                archivedCards = archivedAcademyCards,
                newCards = newAcademyCards,
                dueNowCards = dueNowAcademyCards,
                learnedCards = learnedAcademyCards,
                learningOrRelearningCards = learningAcademyCards,
                totalReviews = db.academyReviewLogs.size
            ),
            gamification = DebugGamificationDiagnostics(
                enabled = gamificationEnabled,
                level = gamificationSnapshot.levelProgress.level,
                rankTierLabel = gamificationSnapshot.levelProgress.rankTier.labelPtBr,
                totalXp = gamificationSnapshot.totalXp,
                todayXp = gamificationSnapshot.todayXp,
                todayCapXp = gamificationSnapshot.todayCapXp,
                currentStreakDays = gamificationSnapshot.streak.currentDays,
                bestStreakDays = gamificationSnapshot.streak.bestDays,
                currentFirmWorkoutWeeks = gamificationSnapshot.consistency.currentFirmWorkoutWeeks,
                totalFirmWorkoutWeeks = gamificationSnapshot.consistency.totalFirmWorkoutWeeks,
                unlockedAchievements = gamificationSnapshot.achievements.count { it.unlocked },
                totalAchievements = gamificationSnapshot.achievements.size
            ),
            media = DebugMediaDiagnostics(
                equipmentWithCustomPhoto = db.equipment.count { !it.customImagePath.isNullOrBlank() },
                exercisesWithCustomPhoto = db.exercises.count { !it.customImagePath.isNullOrBlank() },
                exercisesWithYouTubeUrl = db.exercises.count { !it.youtubeUrl.isNullOrBlank() },
                diskFileCount = stats.fileCount,
                orphanFileCount = orphanCount,
                totalDiskBytes = stats.totalBytes
            ),
            cloud = DebugCloudDiagnostics(
                configured = r2Config != null,
                bucketAndPrefix = r2Config?.let {
                    "${it.bucketName} • ${it.keyPrefix.ifEmpty { "/" }}"
                } ?: "-",
                modeLabel = cloudMode.name,
                autoBackupEnabled = cloudSettings?.autoBackupEnabled ?: true,
                wifiOnly = cloudSettings?.wifiOnly ?: true,
                retentionCount = cloudSettings?.retentionCount ?: 5,
                lastStatus = cloudStatus?.lastStatus?.name ?: "IDLE",
                lastSuccessFormatted = cloudStatus?.lastSuccessEpochMs?.let(::formatEpochTimestamp) ?: "-",
                fakeSnapshotCount = fakeCount
            ),
            health = run {
                val eligibleHealth = db.dailyHealthMetrics.filter { it.dateEpochDay <= today.toEpochDay() }
                val latestSleep = eligibleHealth
                    .filter { it.sleepDurationMinutes != null }
                    .maxByOrNull { it.dateEpochDay }
                val latestHydrationDay = eligibleHealth
                    .filter { it.hydrationMl != null }
                    .maxOfOrNull { it.dateEpochDay }
                val daysSinceHydration = latestHydrationDay?.let { (today.toEpochDay() - it).coerceAtLeast(0L) }
                val todayHealth = eligibleHealth.lastOrNull { it.dateEpochDay == today.toEpochDay() }
                val lastSyncSummary = lastSyncDiag?.let { diag ->
                    val windowPart = diag.windowDays?.let { "${it}d" } ?: "-"
                    val countsPart = "sono=${diag.domainCounts.sleepDays} passos=${diag.domainCounts.stepsDays} agua=${diag.domainCounts.hydrationDays}"
                    val failPart = "falhas=${HealthSyncFeedbackFormatter.formatFailures(diag.failedDomains)}"
                    "$windowPart | $countsPart | $failPart"
                } ?: "-"
                val latestTotalKcal = eligibleHealth
                    .mapNotNull { m ->
                        if (m.activeCaloriesKcal != null && m.restCaloriesKcal != null) {
                            m.activeCaloriesKcal + m.restCaloriesKcal
                        } else null
                    }.lastOrNull()
                val latestMinHr = eligibleHealth.lastOrNull { it.minHeartRateBpm != null }?.minHeartRateBpm
                DebugHealthDiagnostics(
                    availability = healthAvailability,
                    totalDays = db.dailyHealthMetrics.size,
                    latestSleepMinutes = latestSleep?.sleepDurationMinutes,
                    latestSleepDateEpochDay = latestSleep?.dateEpochDay,
                    todaySteps = todayHealth?.stepsCount,
                    todayHydrationMl = todayHealth?.hydrationMl,
                    lastSyncFormatted = lastHealthSyncEpochMs?.let(::formatEpochTimestamp) ?: "-",
                    hydrationEntriesCount = db.hydrationEntries.size,
                    daysSinceLastHydration = daysSinceHydration,
                    initialBackfillCompleted = initialBackfillCompleted,
                    lastSyncOutcome = lastSyncDiag?.outcome ?: "IDLE",
                    lastSyncSummary = lastSyncSummary,
                    latestEstimatedTotalKcal = latestTotalKcal,
                    latestMinHeartRateBpm = latestMinHr
                )
            }
        )
    }

    private fun notificationDiagnostics(state: WorkoutNotificationRenderState): DebugWorkoutNotificationDiagnostics {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || context?.let {
            ContextCompat.checkSelfPermission(it, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } == true
        val service = notificationController?.serviceDiagnostics?.value
            ?: ActiveWorkoutNotificationController.ServiceDiagnostics()
        return when (state) {
            WorkoutNotificationRenderState.Inactive -> DebugWorkoutNotificationDiagnostics(
                permissionGranted = permissionGranted,
                isServiceRunning = service.isServiceRunning,
                startAttempts = service.startAttempts,
                startFailures = service.startFailures,
                lastFailureReason = service.lastFailureReason,
                repostCount = service.repostCount
            )
            is WorkoutNotificationRenderState.RestTimer -> DebugWorkoutNotificationDiagnostics(
                permissionGranted = permissionGranted,
                mode = state.mode,
                sessionId = state.sessionId,
                exerciseName = state.timer.exerciseName,
                exerciseOrderIndex = state.timer.ownerExerciseOrderIndex,
                setNumber = state.nextSetNumber,
                isServiceRunning = service.isServiceRunning,
                startAttempts = service.startAttempts,
                startFailures = service.startFailures,
                lastFailureReason = service.lastFailureReason,
                repostCount = service.repostCount
            )
            is WorkoutNotificationRenderState.PendingSet -> DebugWorkoutNotificationDiagnostics(
                permissionGranted = permissionGranted,
                mode = state.mode,
                sessionId = state.sessionId,
                exerciseName = state.set.exerciseNameSnapshot,
                exerciseOrderIndex = state.set.exerciseOrderIndex,
                setNumber = state.set.setNumber,
                isServiceRunning = service.isServiceRunning,
                startAttempts = service.startAttempts,
                startFailures = service.startFailures,
                lastFailureReason = service.lastFailureReason,
                repostCount = service.repostCount
            )
            is WorkoutNotificationRenderState.AllSetsCompleted -> DebugWorkoutNotificationDiagnostics(
                permissionGranted = permissionGranted,
                mode = state.mode,
                sessionId = state.sessionId,
                exerciseName = state.workoutName,
                isServiceRunning = service.isServiceRunning,
                startAttempts = service.startAttempts,
                startFailures = service.startFailures,
                lastFailureReason = service.lastFailureReason,
                repostCount = service.repostCount
            )
        }
    }
}
