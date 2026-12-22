package com.gymslut.app.data.repository

import android.content.Context
import android.os.Build
import android.os.Looper
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.media.CatalogMediaPaths
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.core.notification.ReminderScheduler
import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.NoOpCloudBackupScheduler
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.model.AcademyPreferencesBackupDto
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.data.model.CloudBackupSettingsBackupDto
import com.gymslut.app.data.model.UserPreferencesBackupDto
import com.gymslut.app.data.model.toBackupDto
import com.gymslut.app.data.model.toEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.util.UUID
import java.time.LocalDate
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

class BackupValidationException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

data class PreparedBackupSummary(
    val schemaVersion: Int,
    val isLegacyJson: Boolean,
    val equipmentCount: Int,
    val exerciseCount: Int,
    val planCount: Int,
    val sessionCount: Int,
    val customPhotoCount: Int,
    val includesUserPreferences: Boolean = false,
    val bodyWeightCount: Int = 0,
    val waistMeasurementCount: Int = 0,
    val foodItemCount: Int = 0,
    val mealPlanCount: Int = 0,
    val academyCardCount: Int = 0,
    val academyReviewLogCount: Int = 0,
    val dailyHealthMetricCount: Int = 0,
    val hydrationEntryCount: Int = 0
)

data class PreparedBackup(
    val payload: BackupPayload,
    val stagingDir: File?,
    val summary: PreparedBackupSummary
)

/**
 * Contrato de exportação, validação e restauração atômica do banco (ZIP portátil e JSON legado).
 */
interface BackupRepository {
    suspend fun exportToJson(exportedAtEpochMs: Long = System.currentTimeMillis()): String
    fun validateJson(jsonString: String): BackupPayload
    suspend fun restoreFromJson(jsonString: String)

    suspend fun exportToZip(
        outputStream: OutputStream,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    )

    suspend fun prepareRestore(inputStream: InputStream): PreparedBackup
    suspend fun confirmRestore(prepared: PreparedBackup)
    fun discardPreparedRestore(prepared: PreparedBackup?)
}

@Singleton
class RoomBackupRepository internal constructor(
    private val backupDao: BackupDao,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    @ApplicationContext private val context: Context? = null,
    private val reminderScheduler: ReminderScheduler? = null,
    private val preferencesRepository: PreferencesRepository? = null,
    private val cloudBackupPreferencesStore: CloudBackupPreferencesStore? = null,
    private val cloudBackupScheduler: CloudBackupScheduler = NoOpCloudBackupScheduler,
    @Suppress("UNUSED_PARAMETER") constructorMarker: Unit = Unit
) : BackupRepository {

    @Inject
    constructor(
        backupDao: BackupDao,
        mediaStorage: CatalogMediaStorage,
        preferencesRepository: PreferencesRepository,
        cloudBackupPreferencesStore: CloudBackupPreferencesStore,
        cloudBackupScheduler: CloudBackupScheduler,
        reminderScheduler: ReminderScheduler,
        @ApplicationContext context: Context
    ) : this(
        backupDao = backupDao,
        mediaStorage = mediaStorage,
        context = context,
        reminderScheduler = reminderScheduler,
        preferencesRepository = preferencesRepository,
        cloudBackupPreferencesStore = cloudBackupPreferencesStore,
        cloudBackupScheduler = cloudBackupScheduler,
        constructorMarker = Unit
    )

    private val ioMutex = Mutex()

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    override suspend fun exportToJson(exportedAtEpochMs: Long): String = ioMutex.withLock {
        withContext(Dispatchers.IO) {
            val snapshot = backupDao.readFullSnapshot()
            val exportedPreferences = readExportedPreferences()
            val payload = BackupPayload(
                schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAtEpochMs = exportedAtEpochMs,
                equipment = snapshot.equipment.map { it.toBackupDto() },
                exercises = snapshot.exercises.map { it.toBackupDto() },
                trainingPlans = snapshot.plans.map { it.toBackupDto() },
                workoutTemplates = snapshot.templates.map { it.toBackupDto() },
                workoutExercises = snapshot.workoutExercises.map { it.toBackupDto() },
                weeklySchedule = snapshot.weeklySchedule.map { it.toBackupDto() },
                workoutSessions = snapshot.sessions.map { it.toBackupDto() },
                sessionSets = snapshot.sessionSets.map { it.toBackupDto() },
                bodyWeights = snapshot.bodyWeights.map { it.toBackupDto() },
                waistMeasurements = snapshot.waistMeasurements.map { it.toBackupDto() },
                foodItems = snapshot.foodItems.map { it.toBackupDto() },
                mealPlans = snapshot.mealPlans.map { it.toBackupDto() },
                mealSlots = snapshot.mealSlots.map { it.toBackupDto() },
                mealOptions = snapshot.mealOptions.map { it.toBackupDto() },
                mealOptionItems = snapshot.mealOptionItems.map { it.toBackupDto() },
                foodPrices = snapshot.foodPrices.map { it.toBackupDto() },
                foodShoppingPreferences = snapshot.foodShoppingPreferences.map { it.toBackupDto() },
                shoppingManualItems = snapshot.shoppingManualItems.map { it.toBackupDto() },
                shoppingCheckedStates = snapshot.shoppingCheckedStates.map { it.toBackupDto() },
                mealDaySchedules = snapshot.mealDaySchedules.map { it.toBackupDto() },
                mealCheckIns = snapshot.mealCheckIns.map { it.toBackupDto() },
                reminders = snapshot.reminders.map { it.toBackupDto() },
                userPreferences = exportedPreferences.userPreferences,
                cloudBackupSettings = exportedPreferences.cloudBackupSettings,
                metabolicProfile = snapshot.metabolicProfile?.toBackupDto(),
                academyCards = snapshot.academyCards.map { it.toBackupDto() },
                academyReviewLogs = snapshot.academyReviewLogs.map { it.toBackupDto() },
                academyPreferences = exportedPreferences.academyPreferences,
                dailyHealthMetrics = snapshot.dailyHealthMetrics.map { it.toBackupDto() },
                telemetryEvents = exportedPreferences.includeTelemetryInBackup
                    .takeIf { it }
                    ?.let { snapshot.usageEvents.mapNotNull { event -> event.toBackupDto() } },
                hydrationEntries = snapshot.hydrationEntries.map { it.toBackupDto() }
            )
            json.encodeToString(BackupPayload.serializer(), payload)
        }
    }

    override suspend fun exportToZip(outputStream: OutputStream, exportedAtEpochMs: Long) = ioMutex.withLock {
        withContext(Dispatchers.IO) {
            val snapshot = backupDao.readFullSnapshot()
            val exportedPreferences = readExportedPreferences()
            val mediaFilesToPack = linkedMapOf<String, File>()

            val equipmentDtos = snapshot.equipment.map { entity ->
                val resolved = entity.customImagePath?.let { path ->
                    mediaStorage.resolveFile(path)?.also { file ->
                        mediaFilesToPack[path] = file
                    }
                }
                entity.toBackupDto().copy(customImagePath = if (resolved != null) entity.customImagePath else null)
            }

            val exerciseDtos = snapshot.exercises.map { entity ->
                val resolved = entity.customImagePath?.let { path ->
                    mediaStorage.resolveFile(path)?.also { file ->
                        mediaFilesToPack[path] = file
                    }
                }
                entity.toBackupDto().copy(customImagePath = if (resolved != null) entity.customImagePath else null)
            }

            val payload = BackupPayload(
                schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
                exportedAtEpochMs = exportedAtEpochMs,
                equipment = equipmentDtos,
                exercises = exerciseDtos,
                trainingPlans = snapshot.plans.map { it.toBackupDto() },
                workoutTemplates = snapshot.templates.map { it.toBackupDto() },
                workoutExercises = snapshot.workoutExercises.map { it.toBackupDto() },
                weeklySchedule = snapshot.weeklySchedule.map { it.toBackupDto() },
                workoutSessions = snapshot.sessions.map { it.toBackupDto() },
                sessionSets = snapshot.sessionSets.map { it.toBackupDto() },
                bodyWeights = snapshot.bodyWeights.map { it.toBackupDto() },
                waistMeasurements = snapshot.waistMeasurements.map { it.toBackupDto() },
                foodItems = snapshot.foodItems.map { it.toBackupDto() },
                mealPlans = snapshot.mealPlans.map { it.toBackupDto() },
                mealSlots = snapshot.mealSlots.map { it.toBackupDto() },
                mealOptions = snapshot.mealOptions.map { it.toBackupDto() },
                mealOptionItems = snapshot.mealOptionItems.map { it.toBackupDto() },
                foodPrices = snapshot.foodPrices.map { it.toBackupDto() },
                foodShoppingPreferences = snapshot.foodShoppingPreferences.map { it.toBackupDto() },
                shoppingManualItems = snapshot.shoppingManualItems.map { it.toBackupDto() },
                shoppingCheckedStates = snapshot.shoppingCheckedStates.map { it.toBackupDto() },
                mealDaySchedules = snapshot.mealDaySchedules.map { it.toBackupDto() },
                mealCheckIns = snapshot.mealCheckIns.map { it.toBackupDto() },
                reminders = snapshot.reminders.map { it.toBackupDto() },
                userPreferences = exportedPreferences.userPreferences,
                cloudBackupSettings = exportedPreferences.cloudBackupSettings,
                metabolicProfile = snapshot.metabolicProfile?.toBackupDto(),
                academyCards = snapshot.academyCards.map { it.toBackupDto() },
                academyReviewLogs = snapshot.academyReviewLogs.map { it.toBackupDto() },
                academyPreferences = exportedPreferences.academyPreferences,
                dailyHealthMetrics = snapshot.dailyHealthMetrics.map { it.toBackupDto() },
                telemetryEvents = exportedPreferences.includeTelemetryInBackup
                    .takeIf { it }
                    ?.let { snapshot.usageEvents.mapNotNull { event -> event.toBackupDto() } },
                hydrationEntries = snapshot.hydrationEntries.map { it.toBackupDto() }
            )
            val jsonBytes = json.encodeToString(BackupPayload.serializer(), payload).toByteArray(Charsets.UTF_8)

            ZipOutputStream(BufferedOutputStream(outputStream)).use { zipOut ->
                zipOut.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                zipOut.write(jsonBytes)
                zipOut.closeEntry()

                val buffer = ByteArray(IO_BUFFER_SIZE)
                mediaFilesToPack.forEach { (relativePath, file) ->
                    zipOut.putNextEntry(ZipEntry("$MEDIA_ENTRY_PREFIX$relativePath"))
                    FileInputStream(file).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            zipOut.write(buffer, 0, read)
                        }
                    }
                    zipOut.closeEntry()
                }
            }
        }
    }

    private data class ExportedPreferences(
        val userPreferences: UserPreferencesBackupDto?,
        val cloudBackupSettings: CloudBackupSettingsBackupDto?,
        val academyPreferences: AcademyPreferencesBackupDto?,
        val includeTelemetryInBackup: Boolean
    )

    private suspend fun readExportedPreferences(): ExportedPreferences {
        val userPreferences = preferencesRepository?.let { repository ->
            UserPreferencesBackupDto.from(
                themeMode = repository.themeMode.first(),
                preferences = repository.workoutPreferences.first(),
                gamificationEnabled = repository.gamificationEnabled.first(),
                telemetryCollectionEnabled = repository.telemetryCollectionEnabled.first(),
                includeTelemetryInBackup = repository.includeTelemetryInBackup.first()
            )
        }
        val academyPreferences = preferencesRepository?.let { repository ->
            AcademyPreferencesBackupDto.from(repository.academyPreferences.first())
        }
        val cloudSettings = cloudBackupPreferencesStore?.getSettings()?.let(CloudBackupSettingsBackupDto::from)
        return ExportedPreferences(
            userPreferences = userPreferences,
            cloudBackupSettings = cloudSettings,
            academyPreferences = academyPreferences,
            includeTelemetryInBackup = preferencesRepository?.includeTelemetryInBackup?.first() ?: true
        )
    }

    override suspend fun prepareRestore(inputStream: InputStream): PreparedBackup {
        return withContext(Dispatchers.IO) {
            inputStream.use { raw ->
                PushbackInputStream(BufferedInputStream(raw), ZIP_MAGIC.size).use { pushback ->
                    val header = ByteArray(ZIP_MAGIC.size)
                    val headerBytesRead = readFullyUpTo(pushback, header)
                    if (headerBytesRead > 0) {
                        pushback.unread(header, 0, headerBytesRead)
                    }

                    val isZip = headerBytesRead == ZIP_MAGIC.size && header.contentEquals(ZIP_MAGIC)
                    if (!isZip) {
                        val jsonText = readStreamLimited(pushback, MAX_JSON_BYTES, "Arquivo JSON excede o limite de 10 MB.")
                            .toString(Charsets.UTF_8)
                        val validated = validateJson(jsonText)
                        val sanitizedPayload = validated.copy(
                            equipment = validated.equipment.map { it.copy(customImagePath = null) },
                            exercises = validated.exercises.map { it.copy(customImagePath = null) }
                        )
                        return@withContext PreparedBackup(
                            payload = sanitizedPayload,
                            stagingDir = null,
                            summary = PreparedBackupSummary(
                                schemaVersion = sanitizedPayload.schemaVersion,
                                isLegacyJson = true,
                                equipmentCount = sanitizedPayload.equipment.size,
                                exerciseCount = sanitizedPayload.exercises.size,
                                planCount = sanitizedPayload.trainingPlans.size,
                                sessionCount = sanitizedPayload.workoutSessions.size,
                                customPhotoCount = 0,
                                includesUserPreferences = sanitizedPayload.userPreferences != null ||
                                    sanitizedPayload.cloudBackupSettings != null ||
                                    sanitizedPayload.academyPreferences != null,
                                bodyWeightCount = sanitizedPayload.bodyWeights.size,
                                waistMeasurementCount = sanitizedPayload.waistMeasurements.size,
                                foodItemCount = sanitizedPayload.foodItems.size,
                                mealPlanCount = sanitizedPayload.mealPlans.size,
                                academyCardCount = sanitizedPayload.academyCards.size,
                                academyReviewLogCount = sanitizedPayload.academyReviewLogs.size,
                                dailyHealthMetricCount = sanitizedPayload.dailyHealthMetrics.size,
                                hydrationEntryCount = sanitizedPayload.hydrationEntries.size
                            )
                        )
                    }

                    val stagingDir = createStagingDir()
                    try {
                        var parsedPayload: BackupPayload? = null
                        var entryCount = 0
                        var totalUncompressedBytes = 0L

                        ZipInputStream(pushback).use { zipIn ->
                            while (true) {
                                val entry = zipIn.nextEntry ?: break
                                entryCount++
                                if (entryCount > MAX_ZIP_ENTRIES) {
                                    throw BackupValidationException("Arquivo ZIP inválido: excesso de entradas (máx. $MAX_ZIP_ENTRIES).")
                                }

                                val entryName = entry.name
                                validateZipEntryName(entryName, entry.isDirectory)

                                if (entry.isDirectory) {
                                    zipIn.closeEntry()
                                    continue
                                }

                                if (entryName == BACKUP_JSON_ENTRY) {
                                    val jsonBytes = readZipEntryLimited(
                                        zipIn = zipIn,
                                        maxEntryBytes = MAX_JSON_BYTES,
                                        currentTotalBytes = totalUncompressedBytes,
                                        maxTotalBytes = MAX_TOTAL_UNCOMPRESSED_BYTES,
                                        entryTooLargeMessage = "Arquivo backup.json dentro do ZIP excede 10 MB."
                                    )
                                    totalUncompressedBytes += jsonBytes.size
                                    parsedPayload = validateJson(jsonBytes.toString(Charsets.UTF_8))
                                } else {
                                    val relativePath = entryName.removePrefix(MEDIA_ENTRY_PREFIX)
                                    if (!CatalogMediaPaths.isValidRelativePath(relativePath)) {
                                        throw BackupValidationException("Arquivo ZIP inválido: mídia fora do padrão permitido ($entryName).")
                                    }
                                    val outFile = File(stagingDir, relativePath)
                                    val stagingCanonical = stagingDir.canonicalPath
                                    val outCanonical = outFile.canonicalPath
                                    if (!outCanonical.startsWith("$stagingCanonical${File.separator}")) {
                                        throw BackupValidationException("Arquivo ZIP inválido: caminho de mídia não permitido ($entryName).")
                                    }
                                    outFile.parentFile?.mkdirs()
                                    val written = copyZipEntryToFileLimited(
                                        zipIn = zipIn,
                                        destFile = outFile,
                                        maxEntryBytes = MAX_IMAGE_BYTES,
                                        currentTotalBytes = totalUncompressedBytes,
                                        maxTotalBytes = MAX_TOTAL_UNCOMPRESSED_BYTES
                                    )
                                    totalUncompressedBytes += written
                                }
                                zipIn.closeEntry()
                            }
                        }

                        val payload = parsedPayload
                            ?: throw BackupValidationException("Arquivo ZIP inválido: backup.json não encontrado.")

                        val sanitizedEquipment = payload.equipment.map { eq ->
                            val path = eq.customImagePath
                            val exists = path != null && File(stagingDir, path).let { it.isFile && it.length() > 0L }
                            eq.copy(customImagePath = if (exists) path else null)
                        }
                        val sanitizedExercises = payload.exercises.map { ex ->
                            val path = ex.customImagePath
                            val exists = path != null && File(stagingDir, path).let { it.isFile && it.length() > 0L }
                            ex.copy(customImagePath = if (exists) path else null)
                        }

                        val finalPayload = payload.copy(
                            equipment = sanitizedEquipment,
                            exercises = sanitizedExercises
                        )
                        val photoCount = (
                            sanitizedEquipment.mapNotNull { it.customImagePath } +
                                sanitizedExercises.mapNotNull { it.customImagePath }
                            ).toSet().size

                        PreparedBackup(
                            payload = finalPayload,
                            stagingDir = stagingDir,
                            summary = PreparedBackupSummary(
                                schemaVersion = finalPayload.schemaVersion,
                                isLegacyJson = false,
                                equipmentCount = finalPayload.equipment.size,
                                exerciseCount = finalPayload.exercises.size,
                                planCount = finalPayload.trainingPlans.size,
                                sessionCount = finalPayload.workoutSessions.size,
                                customPhotoCount = photoCount,
                                includesUserPreferences = finalPayload.userPreferences != null ||
                                    finalPayload.cloudBackupSettings != null ||
                                    finalPayload.academyPreferences != null,
                                bodyWeightCount = finalPayload.bodyWeights.size,
                                waistMeasurementCount = finalPayload.waistMeasurements.size,
                                foodItemCount = finalPayload.foodItems.size,
                                mealPlanCount = finalPayload.mealPlans.size,
                                academyCardCount = finalPayload.academyCards.size,
                                academyReviewLogCount = finalPayload.academyReviewLogs.size,
                                dailyHealthMetricCount = finalPayload.dailyHealthMetrics.size,
                                hydrationEntryCount = finalPayload.hydrationEntries.size
                            )
                        )
                    } catch (e: Exception) {
                        stagingDir.deleteRecursively()
                        if (e is BackupValidationException) throw e
                        throw BackupValidationException("Arquivo ZIP inválido ou corrompido.", e)
                    }
                }
            }
        }
    }

    override suspend fun confirmRestore(prepared: PreparedBackup) {
        try {
            swapMediaAndReplaceData(prepared.payload, prepared.stagingDir)
            prepared.payload.userPreferences?.let { restored ->
                preferencesRepository?.let { repository ->
                    repository.setThemeMode(restored.toThemeMode())
                    val workout = restored.toWorkoutPreferences()
                    repository.setKeepScreenOn(workout.keepScreenOn)
                    repository.setHapticFeedbackEnabled(workout.hapticFeedbackEnabled)
                    repository.setAutoStartRestTimer(workout.autoStartRestTimer)
                    repository.setRestTimerVibrationEnabled(workout.restTimerVibrationEnabled)
                    repository.setWorkoutNotificationControlEnabled(workout.workoutNotificationControlEnabled)
                    restored.gamificationEnabled?.let { enabled ->
                        repository.setGamificationEnabled(enabled)
                    }
                    restored.telemetryCollectionEnabled?.let { repository.setTelemetryCollectionEnabled(it) }
                    restored.includeTelemetryInBackup?.let { repository.setIncludeTelemetryInBackup(it) }
                }
            }
            prepared.payload.cloudBackupSettings?.let { restored ->
                cloudBackupPreferencesStore?.let { store ->
                    val settings = restored.toSettings()
                    store.setAutoBackupEnabled(settings.autoBackupEnabled)
                    store.setWifiOnly(settings.wifiOnly)
                    store.setRetentionCount(settings.retentionCount)
                    cloudBackupScheduler.syncPeriodicSchedule()
                }
            }
            prepared.payload.academyPreferences?.let { restored ->
                preferencesRepository?.let { repository ->
                    val academy = restored.toPreferences()
                    repository.setAcademyDailyNewLimit(academy.dailyNewLimit)
                    repository.setAcademyDesiredRetention(academy.desiredRetention)
                    repository.setAcademyReminderEnabled(academy.reminderEnabled)
                    repository.setAcademyReminderTimeLocal(academy.reminderTimeLocal)
                }
            }
            reminderScheduler?.rescheduleAll()
        } finally {
            withContext(Dispatchers.IO) {
                discardPreparedRestore(prepared)
            }
        }
    }

    private suspend fun swapMediaAndReplaceData(payload: BackupPayload, stagingDir: File?) = ioMutex.withLock {
        withContext(Dispatchers.IO) {
            val mediaRoot = mediaStorage.mediaRootDir()
            var backupOldMediaDir: File? = null
            var mediaRootExisted = false

            try {
                if (mediaRoot != null) {
                    cleanupOrphanOldMediaDirs(mediaRoot.parentFile)
                    if (mediaRoot.exists()) {
                        mediaRootExisted = true
                        val tempOld = File(mediaRoot.parentFile, "catalog_media_old_${UUID.randomUUID()}")
                        if (!mediaRoot.renameTo(tempOld)) {
                            val copied = runCatching {
                                mediaRoot.copyRecursively(tempOld, overwrite = true)
                            }.getOrDefault(false)
                            if (!copied) {
                                tempOld.deleteRecursively()
                                throw IOException("Não foi possível mover a pasta de mídia atual para rollback seguro.")
                            }
                            if (!mediaRoot.deleteRecursively()) {
                                tempOld.deleteRecursively()
                                throw IOException("Não foi possível substituir a pasta de mídia atual.")
                            }
                        }
                        backupOldMediaDir = tempOld
                    }

                    if (stagingDir != null && stagingDir.exists()) {
                        val referencedPaths = (
                            payload.equipment.mapNotNull { it.customImagePath } +
                                payload.exercises.mapNotNull { it.customImagePath }
                            ).toSet()

                        referencedPaths.forEach { relPath ->
                            val src = File(stagingDir, relPath)
                            if (src.isFile && src.length() > 0L) {
                                val dst = File(mediaRoot, relPath)
                                dst.parentFile?.mkdirs()
                                src.copyTo(dst, overwrite = true)
                            }
                        }
                    }
                }

                // Backups created before the Dieta catalog existed (schema <= 6)
                // have no foodItems field. Re-seed only that legacy format;
                // an empty catalog in a current backup is an intentional snapshot.
                val restoredFoodItems = if (
                    payload.schemaVersion < FOOD_CATALOG_BACKUP_SCHEMA_VERSION &&
                    payload.foodItems.isEmpty()
                ) {
                    FoodSeedData.defaultFoods
                } else {
                    payload.foodItems.map { it.toEntity() }
                }

                backupDao.replaceAllData(
                    equipment = payload.equipment.map { it.toEntity() },
                    exercises = payload.exercises.map { it.toEntity() },
                    plans = payload.trainingPlans.map { it.toEntity() },
                    templates = payload.workoutTemplates.map { it.toEntity() },
                    workoutExercises = payload.workoutExercises.map { it.toEntity() },
                    weeklySchedule = payload.weeklySchedule.map { it.toEntity() },
                    sessions = payload.workoutSessions.map { it.toEntity() },
                    sessionSets = payload.sessionSets.map { it.toEntity() },
                    bodyWeights = payload.bodyWeights.map { it.toEntity() },
                    waistMeasurements = payload.waistMeasurements.map { it.toEntity() },
                    foodItems = restoredFoodItems,
                    mealPlans = payload.mealPlans.map { it.toEntity() },
                    mealSlots = payload.mealSlots.map { it.toEntity() },
                    mealOptions = payload.mealOptions.map { it.toEntity() },
                    mealOptionItems = payload.mealOptionItems.map { it.toEntity() },
                    foodPrices = payload.foodPrices.map { it.toEntity() },
                    foodShoppingPreferences = payload.foodShoppingPreferences.map { it.toEntity() },
                    shoppingManualItems = payload.shoppingManualItems.map { it.toEntity() },
                    shoppingCheckedStates = payload.shoppingCheckedStates.map { it.toEntity() },
                    mealDaySchedules = payload.mealDaySchedules.map { it.toEntity() },
                    mealCheckIns = payload.mealCheckIns.map { it.toEntity() },
                    reminders = payload.reminders.map { it.toEntity() },
                    metabolicProfile = payload.metabolicProfile?.toEntity(),
                    academyCards = payload.academyCards.map { it.toEntity() },
                    academyReviewLogs = payload.academyReviewLogs.map { it.toEntity() },
                    dailyHealthMetrics = payload.dailyHealthMetrics.map { it.toEntity() },
                    usageEvents = payload.telemetryEvents?.map { it.toEntity() },
                    hydrationEntries = payload.hydrationEntries.map { it.toEntity() }
                )

                backupOldMediaDir?.deleteRecursively()
            } catch (t: Throwable) {
                if (mediaRoot != null) {
                    if (mediaRootExisted && backupOldMediaDir != null && backupOldMediaDir.exists()) {
                        mediaRoot.deleteRecursively()
                        if (!backupOldMediaDir.renameTo(mediaRoot)) {
                            runCatching {
                                backupOldMediaDir.copyRecursively(mediaRoot, overwrite = true)
                                backupOldMediaDir.deleteRecursively()
                            }
                        }
                    } else if (!mediaRootExisted && mediaRoot.exists()) {
                        mediaRoot.deleteRecursively()
                    }
                }
                throw t
            }
        }
    }

    override fun discardPreparedRestore(prepared: PreparedBackup?) {
        val dir = prepared?.stagingDir ?: return
        val isMainThread = runCatching { Looper.myLooper() == Looper.getMainLooper() }.getOrDefault(false)
        val isRobolectric = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
        if (isMainThread && !isRobolectric) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                if (dir.exists()) {
                    dir.deleteRecursively()
                }
            }
        } else if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    override fun validateJson(jsonString: String): BackupPayload {
        if (jsonString.isBlank()) {
            throw BackupValidationException("O arquivo de backup está vazio.")
        }

        val payload = try {
            json.decodeFromString(BackupPayload.serializer(), jsonString)
        } catch (e: SerializationException) {
            throw BackupValidationException("Arquivo JSON inválido ou incompatível.", e)
        } catch (e: IllegalArgumentException) {
            throw BackupValidationException("Estrutura de backup inválida.", e)
        }

        if (payload.schemaVersion !in 1..BackupPayload.CURRENT_SCHEMA_VERSION) {
            throw BackupValidationException(
                "Versão de backup não suportada (${payload.schemaVersion}). Suportado: 1..${BackupPayload.CURRENT_SCHEMA_VERSION}."
            )
        }
        if (payload.schemaVersion < TELEMETRY_BACKUP_SCHEMA_VERSION &&
            (payload.telemetryEvents != null ||
                payload.userPreferences?.telemetryCollectionEnabled != null ||
                payload.userPreferences?.includeTelemetryInBackup != null)
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta preferências de telemetria."
            )
        }
        payload.telemetryEvents?.forEach { event ->
            if (UsageEventType.fromStorageKey(event.eventId) == null) {
                throw BackupValidationException("Backup inválido: ID de evento de telemetria desconhecido.")
            }
            if (event.occurredAtEpochMs < 0L) {
                throw BackupValidationException("Backup inválido: instante de evento de telemetria inválido.")
            }
        }
        if (payload.schemaVersion == 1 && payload.bodyWeights.isNotEmpty()) {
            throw BackupValidationException(
                "Backup inválido: versão 1 não suporta registros de peso corporal."
            )
        }
        if (payload.schemaVersion < 3 && payload.sessionSets.any { it.restSeconds != null }) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta descanso por série."
            )
        }
        if (payload.schemaVersion < 4 && payload.waistMeasurements.isNotEmpty()) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta registros de cintura."
            )
        }
        if (payload.schemaVersion < 15 &&
            (payload.userPreferences != null || payload.cloudBackupSettings != null)
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta preferências do usuário."
            )
        }
        if (payload.schemaVersion < METABOLIC_PROFILE_BACKUP_SCHEMA_VERSION &&
            (payload.metabolicProfile != null || payload.mealPlans.any { plan ->
                plan.targetKcal != null || plan.targetProteinGrams != null ||
                    plan.targetCarbsGrams != null || plan.targetFatGrams != null
            })
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta perfil metabólico ou metas nutricionais."
            )
        }
        if (payload.schemaVersion < FOOD_CATALOG_BACKUP_SCHEMA_VERSION && payload.foodItems.isNotEmpty()) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta o catálogo de alimentos."
            )
        }
        if (payload.schemaVersion < MEAL_PLANS_BACKUP_SCHEMA_VERSION &&
            (payload.mealPlans.isNotEmpty() || payload.mealSlots.isNotEmpty() ||
                payload.mealOptions.isNotEmpty() || payload.mealOptionItems.isNotEmpty())
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta planos alimentares."
            )
        }
        if (payload.schemaVersion < FOOD_PRICES_BACKUP_SCHEMA_VERSION && payload.foodPrices.isNotEmpty()) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta preços de alimentos."
            )
        }
        if (payload.schemaVersion < SHOPPING_BACKUP_SCHEMA_VERSION &&
            (payload.foodShoppingPreferences.isNotEmpty() || payload.shoppingManualItems.isNotEmpty() ||
                payload.shoppingCheckedStates.isNotEmpty())
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta dados da lista de compras."
            )
        }
        if (payload.schemaVersion < MEAL_DAY_SCHEDULES_BACKUP_SCHEMA_VERSION &&
            payload.mealDaySchedules.isNotEmpty()
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta o cronograma alimentar."
            )
        }
        if (payload.schemaVersion < MEAL_CHECK_INS_BACKUP_SCHEMA_VERSION && payload.mealCheckIns.isNotEmpty()) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta check-ins alimentares."
            )
        }
        if (payload.schemaVersion < ACADEMY_BACKUP_SCHEMA_VERSION &&
            (payload.academyCards.isNotEmpty() || payload.academyReviewLogs.isNotEmpty() ||
                payload.academyPreferences != null)
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta dados da Gym Academy."
            )
        }
        if (payload.schemaVersion < GAMIFICATION_BACKUP_SCHEMA_VERSION &&
            payload.userPreferences?.gamificationEnabled != null
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta preferência de gamificação."
            )
        }
        if (payload.schemaVersion < HEALTH_METRICS_BACKUP_SCHEMA_VERSION &&
            payload.dailyHealthMetrics.isNotEmpty()
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta métricas de saúde."
            )
        }
        if (payload.schemaVersion < HYDRATION_ENTRIES_BACKUP_SCHEMA_VERSION &&
            payload.hydrationEntries.isNotEmpty()
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta registros granulares de hidratação."
            )
        }
        if (payload.schemaVersion < HEALTH_EXTRAS_BACKUP_SCHEMA_VERSION &&
            payload.dailyHealthMetrics.any { m ->
                m.sleepScore != null ||
                    m.sleepEfficiencyPercent != null ||
                    m.activeCaloriesKcal != null ||
                    m.restCaloriesKcal != null ||
                    m.exerciseCaloriesKcal != null ||
                    m.activeTimeMinutes != null ||
                    m.exerciseTimeMinutes != null ||
                    m.dynamicActiveTimeMinutes != null ||
                    m.floorsClimbed != null ||
                    m.minHeartRateBpm != null ||
                    m.avgHeartRateBpm != null
            }
        ) {
            throw BackupValidationException(
                "Backup inválido: versão ${payload.schemaVersion} não suporta extras de saúde (gasto, qualidade do sono e FC)."
            )
        }
        payload.userPreferences?.let { preferences ->
            if (ThemeMode.entries.none { it.name == preferences.themeMode }) {
                throw BackupValidationException("Backup inválido: modo de tema desconhecido.")
            }
        }
        payload.cloudBackupSettings?.let { settings ->
            if (settings.retentionCount !in 1..50) {
                throw BackupValidationException("Backup inválido: retenção de backup na nuvem deve estar entre 1 e 50.")
            }
        }

        val equipmentIds = payload.equipment.map { it.id }.toSet()
        if (payload.equipment.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de aparelhos devem ser positivos.")
        }
        if (equipmentIds.size != payload.equipment.size) {
            throw BackupValidationException("Backup inválido: IDs de aparelhos duplicados.")
        }
        if (payload.equipment.any { it.name.isBlank() }) {
            throw BackupValidationException("Backup inválido: aparelho sem nome.")
        }
        val equipmentNames = payload.equipment.map { it.name.trim().lowercase() }.toSet()
        if (equipmentNames.size != payload.equipment.size) {
            throw BackupValidationException("Backup inválido: nomes de aparelhos duplicados.")
        }
        payload.equipment.forEach { eq ->
            if (eq.customImagePath != null && !CatalogMediaPaths.isValidRelativePath(eq.customImagePath)) {
                throw BackupValidationException("Backup inválido: caminho de imagem inválido no aparelho \"${eq.name}\".")
            }
        }

        val exerciseIds = payload.exercises.map { it.id }.toSet()
        if (payload.exercises.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de exercícios devem ser positivos.")
        }
        if (exerciseIds.size != payload.exercises.size) {
            throw BackupValidationException("Backup inválido: IDs de exercícios duplicados.")
        }
        if (payload.exercises.any { it.equipmentId !in equipmentIds || it.name.isBlank() }) {
            throw BackupValidationException("Backup inválido: exercício com aparelho inexistente ou sem nome.")
        }
        val normalizedExercises = payload.exercises.map { exercise ->
            val normalizedUrl = YouTubeLinkHelper.normalizeAndValidateUrl(exercise.youtubeUrl).getOrElse {
                throw BackupValidationException(
                    "Backup inválido: link do YouTube inválido no exercício \"${exercise.name}\"."
                )
            }
            if (exercise.customImagePath != null && !CatalogMediaPaths.isValidRelativePath(exercise.customImagePath)) {
                throw BackupValidationException(
                    "Backup inválido: caminho de imagem inválido no exercício \"${exercise.name}\"."
                )
            }
            exercise.copy(youtubeUrl = normalizedUrl)
        }

        val planIds = payload.trainingPlans.map { it.id }.toSet()
        if (payload.trainingPlans.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de planos devem ser positivos.")
        }
        if (planIds.size != payload.trainingPlans.size) {
            throw BackupValidationException("Backup inválido: IDs de planos duplicados.")
        }
        if (payload.trainingPlans.any { it.name.isBlank() }) {
            throw BackupValidationException("Backup inválido: plano sem nome.")
        }
        if (payload.trainingPlans.count { it.isActive } > 1) {
            throw BackupValidationException("Backup inválido: há mais de um plano ativo.")
        }

        val templateIds = payload.workoutTemplates.map { it.id }.toSet()
        if (payload.workoutTemplates.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de treinos devem ser positivos.")
        }
        if (templateIds.size != payload.workoutTemplates.size) {
            throw BackupValidationException("Backup inválido: IDs de treinos duplicados.")
        }
        if (payload.workoutTemplates.any { it.planId !in planIds || it.name.isBlank() || it.orderIndex < 0 }) {
            throw BackupValidationException("Backup inválido: treino vinculado a plano inexistente ou inválido.")
        }
        val templatePlanById = payload.workoutTemplates.associate { it.id to it.planId }

        val workoutExerciseIds = payload.workoutExercises.map { it.id }.toSet()
        if (payload.workoutExercises.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de exercícios da ficha devem ser positivos.")
        }
        if (workoutExerciseIds.size != payload.workoutExercises.size) {
            throw BackupValidationException("Backup inválido: IDs de exercícios da ficha duplicados.")
        }
        if (payload.workoutExercises.any {
                it.workoutTemplateId !in templateIds ||
                    it.exerciseId !in exerciseIds ||
                    it.orderIndex < 0 ||
                    it.targetSets < 1 ||
                    it.targetReps < 1 ||
                    (it.targetRepsMin != null && it.targetRepsMin !in 1..it.targetReps) ||
                    it.restSeconds < 0 ||
                    (it.targetDurationSeconds != null && it.targetDurationSeconds < 1) ||
                    (it.targetDistanceKm != null && (!it.targetDistanceKm.isFinite() || it.targetDistanceKm < 0.0))
            }
        ) {
            throw BackupValidationException("Backup inválido: prescrição de treino com referência ou valores inválidos.")
        }

        val scheduleKeys = payload.weeklySchedule.map { it.planId to it.dayOfWeek }.toSet()
        if (scheduleKeys.size != payload.weeklySchedule.size) {
            throw BackupValidationException("Backup inválido: cronograma semanal duplicado.")
        }
        if (payload.weeklySchedule.any {
                it.planId !in planIds ||
                    it.dayOfWeek !in 1..7 ||
                    (it.workoutTemplateId != null && templatePlanById[it.workoutTemplateId] != it.planId)
            }
        ) {
            throw BackupValidationException("Backup inválido: cronograma semanal inconsistente.")
        }

        val sessionIds = payload.workoutSessions.map { it.id }.toSet()
        if (payload.workoutSessions.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de sessões devem ser positivos.")
        }
        if (sessionIds.size != payload.workoutSessions.size) {
            throw BackupValidationException("Backup inválido: IDs de sessões duplicados.")
        }
        if (payload.workoutSessions.any { session ->
                session.workoutNameSnapshot.isBlank() ||
                    (session.finishedAtEpochMs != null && session.finishedAtEpochMs < session.startedAtEpochMs) ||
                    (session.planId != null && session.planId !in planIds) ||
                    (session.workoutTemplateId != null && session.workoutTemplateId !in templateIds) ||
                    (session.planId != null && session.workoutTemplateId != null && templatePlanById[session.workoutTemplateId] != session.planId)
            }
        ) {
            throw BackupValidationException("Backup inválido: sessão de treino inconsistente.")
        }

        val setIds = payload.sessionSets.map { it.id }.toSet()
        if (payload.sessionSets.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de séries devem ser positivos.")
        }
        if (setIds.size != payload.sessionSets.size) {
            throw BackupValidationException("Backup inválido: IDs de séries duplicados.")
        }
        if (payload.sessionSets.any { set ->
                set.sessionId !in sessionIds ||
                    (set.exerciseId != null && set.exerciseId !in exerciseIds) ||
                    set.exerciseNameSnapshot.isBlank() ||
                    set.equipmentNameSnapshot.isBlank() ||
                    set.exerciseOrderIndex < 0 ||
                    set.setNumber < 1 ||
                    set.weightKg < 0.0 ||
                    set.reps < 0 ||
                    (set.restSeconds != null && set.restSeconds < 0) ||
                    (set.durationSeconds != null && set.durationSeconds < 0) ||
                    (set.distanceKm != null && (!set.distanceKm.isFinite() || set.distanceKm < 0.0))
            }
        ) {
            throw BackupValidationException("Backup inválido: série com referência ou valores inválidos.")
        }

        val bodyWeightIds = payload.bodyWeights.map { it.id }.toSet()
        if (payload.bodyWeights.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de pesagens devem ser positivos.")
        }
        if (bodyWeightIds.size != payload.bodyWeights.size) {
            throw BackupValidationException("Backup inválido: IDs de pesagens duplicados.")
        }
        if (payload.bodyWeights.any { entry ->
                !entry.weightKg.isFinite() ||
                    entry.weightKg <= 0.0 ||
                    entry.measuredAtEpochMs < 0L
            }
        ) {
            throw BackupValidationException("Backup inválido: registro de peso corporal inválido.")
        }

        val waistIds = payload.waistMeasurements.map { it.id }.toSet()
        if (payload.waistMeasurements.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de medidas de cintura devem ser positivos.")
        }
        if (waistIds.size != payload.waistMeasurements.size) {
            throw BackupValidationException("Backup inválido: IDs de medidas de cintura duplicados.")
        }
        if (payload.waistMeasurements.any { entry ->
                !entry.circumferenceCm.isFinite() ||
                    entry.circumferenceCm <= 0.0 ||
                    entry.measuredAtEpochMs < 0L
            }
        ) {
            throw BackupValidationException("Backup inválido: registro de medida de cintura inválido.")
        }

        val reminderIds = payload.reminders.map { it.id }
        if (reminderIds.any(String::isBlank) || reminderIds.toSet().size != reminderIds.size) {
            throw BackupValidationException("Backup inválido: IDs de lembretes vazios ou duplicados.")
        }
        payload.reminders.forEach { reminder ->
            val recurrence = runCatching { ReminderRecurrence.valueOf(reminder.recurrence) }.getOrNull()
            val weekdays = reminder.weekdays.split(',').filter(String::isNotBlank).mapNotNull(String::toIntOrNull)
            val validDateAndTime = runCatching {
                LocalDate.ofEpochDay(reminder.anchorDateEpochDay)
                LocalTime.parse(reminder.localTime)
            }.isSuccess
            if (
                recurrence == null || !validDateAndTime || reminder.title.isBlank() ||
                reminder.domainKey.isBlank() || reminder.route.isBlank() || reminder.intervalDays < 1 ||
                weekdays.any { it !in 1..7 } ||
                (recurrence == ReminderRecurrence.WEEKLY_DAYS && weekdays.isEmpty()) ||
                (reminder.snoozedUntilEpochMs != null && reminder.snoozedUntilEpochMs < 0L) ||
                (reminder.lastNotifiedDateEpochDay != null &&
                    runCatching { LocalDate.ofEpochDay(reminder.lastNotifiedDateEpochDay) }.isFailure)
            ) {
                throw BackupValidationException("Backup inválido: configuração do lembrete \"${reminder.id}\" inválida.")
            }
        }

        validateDietAndShopping(payload)
        validateAcademy(payload)
        validateHealthMetrics(payload)
        validateHydrationEntries(payload)

        return payload.copy(exercises = normalizedExercises)
    }

    private fun validateHydrationEntries(payload: BackupPayload) {
        val entries = payload.hydrationEntries
        if (entries.isEmpty()) return

        val seenIds = HashSet<Long>(entries.size)
        val seenExternalIds = HashSet<String>()
        for (entry in entries) {
            if (entry.id <= 0L || !seenIds.add(entry.id)) {
                throw BackupValidationException(
                    "Backup inválido: IDs de registros de hidratação devem ser positivos e únicos."
                )
            }
            if (runCatching { LocalDate.ofEpochDay(entry.dateEpochDay) }.isFailure) {
                throw BackupValidationException(
                    "Backup inválido: data de registro de hidratação fora do intervalo permitido."
                )
            }
            if (entry.volumeMl !in 1..MAX_HEALTH_HYDRATION_ML) {
                throw BackupValidationException(
                    "Backup inválido: volume de hidratação fora dos limites permitidos (${entry.volumeMl} mL)."
                )
            }
            if ((entry.recordedAtEpochMs != null && entry.recordedAtEpochMs < 0L) ||
                entry.createdAtEpochMs < 0L
            ) {
                throw BackupValidationException(
                    "Backup inválido: timestamp inválido em registro de hidratação."
                )
            }
            if (entry.externalId != null) {
                if (entry.externalId.isBlank() || !seenExternalIds.add(entry.externalId)) {
                    throw BackupValidationException(
                        "Backup inválido: externalId vazio ou duplicado em registro de hidratação."
                    )
                }
            }
        }
    }

    private fun validateHealthMetrics(payload: BackupPayload) {
        val metrics = payload.dailyHealthMetrics
        if (metrics.isEmpty()) return

        val seenDays = HashSet<Long>(metrics.size)
        for (entry in metrics) {
            if (runCatching { LocalDate.ofEpochDay(entry.dateEpochDay) }.isFailure) {
                throw BackupValidationException(
                    "Backup inválido: data de métrica de saúde fora do intervalo permitido."
                )
            }
            if (!seenDays.add(entry.dateEpochDay)) {
                throw BackupValidationException(
                    "Backup inválido: datas duplicadas em métricas de saúde (${entry.dateEpochDay})."
                )
            }
            val sleepMinutesInvalid = entry.sleepDurationMinutes != null &&
                entry.sleepDurationMinutes !in 0..MAX_HEALTH_SLEEP_MINUTES
            val stagesInvalid = listOfNotNull(
                entry.sleepDeepMinutes,
                entry.sleepRemMinutes,
                entry.sleepLightMinutes,
                entry.sleepAwakeMinutes
            ).any { it !in 0..MAX_HEALTH_SLEEP_MINUTES }
            val sleepRangeInvalid =
                (entry.sleepStartEpochMs != null && entry.sleepStartEpochMs < 0L) ||
                    (entry.sleepEndEpochMs != null && entry.sleepEndEpochMs < 0L) ||
                    (entry.sleepStartEpochMs != null &&
                        entry.sleepEndEpochMs != null &&
                        entry.sleepStartEpochMs > entry.sleepEndEpochMs)
            val stepsInvalid = entry.stepsCount != null && entry.stepsCount !in 0..MAX_HEALTH_STEPS
            val hydrationInvalid = entry.hydrationMl != null && entry.hydrationMl !in 0..MAX_HEALTH_HYDRATION_ML
            val extrasInvalid =
                (entry.sleepScore != null && entry.sleepScore !in 0..100) ||
                    (entry.sleepEfficiencyPercent != null &&
                        (!entry.sleepEfficiencyPercent.isFinite() || entry.sleepEfficiencyPercent !in 0.0..100.0)) ||
                    (entry.activeCaloriesKcal != null &&
                        (!entry.activeCaloriesKcal.isFinite() || entry.activeCaloriesKcal !in 0.0..MAX_ACTIVE_KCAL)) ||
                    (entry.restCaloriesKcal != null &&
                        (!entry.restCaloriesKcal.isFinite() || entry.restCaloriesKcal !in 0.0..MAX_REST_KCAL)) ||
                    (entry.exerciseCaloriesKcal != null &&
                        (!entry.exerciseCaloriesKcal.isFinite() || entry.exerciseCaloriesKcal !in 0.0..MAX_ACTIVE_KCAL)) ||
                    (entry.activeTimeMinutes != null && entry.activeTimeMinutes !in 0..MAX_HEALTH_SLEEP_MINUTES) ||
                    (entry.exerciseTimeMinutes != null && entry.exerciseTimeMinutes !in 0..MAX_HEALTH_SLEEP_MINUTES) ||
                    (entry.dynamicActiveTimeMinutes != null && entry.dynamicActiveTimeMinutes !in 0..MAX_HEALTH_SLEEP_MINUTES) ||
                    (entry.floorsClimbed != null && entry.floorsClimbed !in 0..MAX_FLOORS_CLIMBED) ||
                    (entry.minHeartRateBpm != null && entry.minHeartRateBpm !in MIN_HEART_RATE_BPM..MAX_HEART_RATE_BPM) ||
                    (entry.avgHeartRateBpm != null && entry.avgHeartRateBpm !in MIN_HEART_RATE_BPM..MAX_HEART_RATE_BPM)
            if (
                sleepMinutesInvalid ||
                stagesInvalid ||
                sleepRangeInvalid ||
                stepsInvalid ||
                hydrationInvalid ||
                extrasInvalid ||
                entry.syncedAtEpochMs < 0L
            ) {
                throw BackupValidationException(
                    "Backup inválido: registro de métrica de saúde com valores fora dos limites permitidos."
                )
            }
        }
    }

    private fun validateAcademy(payload: BackupPayload) {
        payload.academyPreferences?.let { prefs ->
            if (!AcademyPreferences.isValidDailyNewLimit(prefs.dailyNewLimit) ||
                !AcademyPreferences.isValidDesiredRetention(prefs.desiredRetention) ||
                !AcademyPreferences.isValidReminderTimeLocal(prefs.reminderTimeLocal)
            ) {
                throw BackupValidationException(
                    "Backup inválido: preferências da Gym Academy fora dos limites permitidos."
                )
            }
        }

        val cardIds = payload.academyCards.map { it.id }.toSet()
        if (payload.academyCards.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de cartões da Academy devem ser positivos.")
        }
        if (cardIds.size != payload.academyCards.size) {
            throw BackupValidationException("Backup inválido: IDs de cartões da Academy duplicados.")
        }
        if (payload.academyCards.any { it.stableKey.isBlank() }) {
            throw BackupValidationException("Backup inválido: cartão da Academy sem stableKey.")
        }
        if (payload.academyCards.map { it.stableKey }.toSet().size != payload.academyCards.size) {
            throw BackupValidationException("Backup inválido: stableKey duplicada em cartões da Academy.")
        }
        if (payload.academyCards.any { card ->
                val validDifficulty = card.difficulty.isFinite() && if (card.state == AcademyCardState.NEW) {
                    card.difficulty == 0.0 ||
                        card.difficulty in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY
                } else {
                    card.difficulty in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY
                }
                val validStability = card.stability.isFinite() && if (card.state == AcademyCardState.NEW) {
                    card.stability >= 0.0
                } else {
                    card.stability > 0.0
                }
                val validParams = card.parametersJson.isNotBlank() && (
                    card.schedulerVersion != Fsrs6Parameters.SCHEDULER_VERSION ||
                        Fsrs6Parameters.fromJsonOrNull(card.parametersJson) != null
                    )
                (card.sourceId != null && card.sourceId <= 0L) ||
                    !validStability ||
                    !validDifficulty ||
                    card.reps < 0 ||
                    card.lapses < 0 ||
                    (card.lastReviewEpochMs != null && card.lastReviewEpochMs < 0L) ||
                    card.dueEpochMs < 0L ||
                    card.createdAtEpochMs < 0L ||
                    card.updatedAtEpochMs < 0L ||
                    card.schedulerVersion.isBlank() ||
                    !validParams
            }
        ) {
            throw BackupValidationException("Backup inválido: cartão da Academy com estado ou parâmetros FSRS inválidos.")
        }

        val logIds = payload.academyReviewLogs.map { it.id }.toSet()
        if (payload.academyReviewLogs.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de revisões da Academy devem ser positivos.")
        }
        if (logIds.size != payload.academyReviewLogs.size) {
            throw BackupValidationException("Backup inválido: IDs de revisões da Academy duplicados.")
        }
        if (payload.academyReviewLogs.any { it.requestKey.isBlank() }) {
            throw BackupValidationException("Backup inválido: revisão da Academy sem requestKey.")
        }
        if (payload.academyReviewLogs.map { it.requestKey }.toSet().size != payload.academyReviewLogs.size) {
            throw BackupValidationException("Backup inválido: requestKey duplicada em revisões da Academy.")
        }
        if (payload.academyReviewLogs.any { it.cardId !in cardIds }) {
            throw BackupValidationException("Backup inválido: revisão da Academy referencia cartão inexistente.")
        }
        if (payload.academyReviewLogs.any { log ->
                val validDifficultyBefore = log.difficultyBefore.isFinite() && (
                    log.difficultyBefore == 0.0 ||
                        log.difficultyBefore in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY
                    )
                val validDifficultyAfter = log.difficultyAfter.isFinite() &&
                    log.difficultyAfter in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY
                log.reviewedAtEpochMs < 0L ||
                    !log.previousIntervalDays.isFinite() || log.previousIntervalDays < 0.0 ||
                    !log.nextIntervalDays.isFinite() || log.nextIntervalDays < 0.0 ||
                    !log.stabilityBefore.isFinite() || log.stabilityBefore < 0.0 ||
                    !log.stabilityAfter.isFinite() || log.stabilityAfter <= 0.0 ||
                    !validDifficultyBefore ||
                    !validDifficultyAfter ||
                    !log.elapsedDays.isFinite() || log.elapsedDays < 0.0 ||
                    !log.scheduledDays.isFinite() || log.scheduledDays < 0.0 ||
                    !AcademyPreferences.isValidDesiredRetention(log.desiredRetention)
            }
        ) {
            throw BackupValidationException("Backup inválido: registro de revisão da Academy com valores numéricos inválidos.")
        }
    }

    private fun validateDietAndShopping(payload: BackupPayload) {
        val foodIds = payload.foodItems.map { it.id }.toSet()
        if (payload.foodItems.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de alimentos devem ser positivos.")
        }
        if (foodIds.size != payload.foodItems.size) {
            throw BackupValidationException("Backup inválido: IDs de alimentos duplicados.")
        }
        if (payload.foodItems.any { it.stableKey.isBlank() }) {
            throw BackupValidationException("Backup inválido: alimento sem chave estável.")
        }
        if (payload.foodItems.map { it.stableKey }.toSet().size != payload.foodItems.size) {
            throw BackupValidationException("Backup inválido: chaves estáveis de alimentos duplicadas.")
        }
        if (payload.foodItems.any { it.name.isBlank() }) {
            throw BackupValidationException("Backup inválido: alimento sem nome.")
        }
        if (payload.foodItems.any { food ->
                !food.referenceQuantity.isFinite() || food.referenceQuantity <= 0.0 ||
                    listOf(food.kcal, food.proteinGrams, food.carbsGrams, food.fatGrams)
                        .any { !it.isFinite() || it < 0.0 } ||
                    listOfNotNull(food.gramsPerUnit, food.gramsPerMl, food.preparedPerRawFactor)
                        .any { !it.isFinite() || it <= 0.0 } ||
                    ((food.purchaseUnit == null) != (food.purchasePrepState == null))
            }
        ) {
            throw BackupValidationException("Backup inválido: dados nutricionais ou de conversão do alimento inválidos.")
        }

        val mealPlanIds = payload.mealPlans.map { it.id }.toSet()
        if (payload.mealPlans.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de planos alimentares devem ser positivos.")
        }
        if (mealPlanIds.size != payload.mealPlans.size) {
            throw BackupValidationException("Backup inválido: IDs de planos alimentares duplicados.")
        }
        if (payload.mealPlans.any { it.name.isBlank() || it.createdAtEpochMs < 0L }) {
            throw BackupValidationException("Backup inválido: plano alimentar sem nome ou data inválida.")
        }
        if (payload.mealPlans.any { plan ->
                listOfNotNull(
                    plan.targetKcal,
                    plan.targetProteinGrams,
                    plan.targetCarbsGrams,
                    plan.targetFatGrams
                ).any { !it.isFinite() || it < 0.0 }
            }
        ) {
            throw BackupValidationException("Backup inválido: metas nutricionais devem ser finitas e não negativas.")
        }
        if (payload.mealPlans.count { it.isActive } > 1) {
            throw BackupValidationException("Backup inválido: há mais de um plano alimentar ativo.")
        }

        val mealSlotIds = payload.mealSlots.map { it.id }.toSet()
        val mealSlotsById = payload.mealSlots.associateBy { it.id }
        if (payload.mealSlots.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de refeições devem ser positivos.")
        }
        if (mealSlotIds.size != payload.mealSlots.size) {
            throw BackupValidationException("Backup inválido: IDs de refeições duplicados.")
        }
        if (payload.mealSlots.any {
                it.mealPlanId !in mealPlanIds || it.label.isBlank() || it.orderIndex < 0
            }
        ) {
            throw BackupValidationException("Backup inválido: refeição sem plano ou com dados inválidos.")
        }

        val mealOptionIds = payload.mealOptions.map { it.id }.toSet()
        val mealOptionsById = payload.mealOptions.associateBy { it.id }
        if (payload.mealOptions.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de opções alimentares devem ser positivos.")
        }
        if (mealOptionIds.size != payload.mealOptions.size) {
            throw BackupValidationException("Backup inválido: IDs de opções alimentares duplicados.")
        }
        if (payload.mealOptions.any { option ->
                option.mealSlotId !in mealSlotIds || option.name.isBlank() || option.orderIndex < 0 ||
                    option.occurrencesPerWeek < 0 ||
                    (option.prepTimeMinutes != null && option.prepTimeMinutes < 0) ||
                    (option.yieldServings != null &&
                        (!option.yieldServings.isFinite() || option.yieldServings <= 0.0))
            }
        ) {
            throw BackupValidationException("Backup inválido: opção alimentar sem refeição ou com dados inválidos.")
        }

        val mealOptionItemIds = payload.mealOptionItems.map { it.id }.toSet()
        if (payload.mealOptionItems.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de ingredientes devem ser positivos.")
        }
        if (mealOptionItemIds.size != payload.mealOptionItems.size) {
            throw BackupValidationException("Backup inválido: IDs de ingredientes duplicados.")
        }
        if (payload.mealOptionItems.any {
                it.mealOptionId !in mealOptionIds || it.foodItemId !in foodIds ||
                    it.orderIndex < 0 || !it.quantity.isFinite() || it.quantity <= 0.0
            }
        ) {
            throw BackupValidationException("Backup inválido: ingrediente sem referência ou com quantidade inválida.")
        }

        if (payload.foodPrices.map { it.foodItemId }.toSet().size != payload.foodPrices.size) {
            throw BackupValidationException("Backup inválido: há mais de um preço para o mesmo alimento.")
        }
        if (payload.foodPrices.any {
                it.foodItemId !in foodIds || it.priceCents < 0L ||
                    !it.packageQuantity.isFinite() || it.packageQuantity <= 0.0 || it.updatedAtEpochMs < 0L
            }
        ) {
            throw BackupValidationException("Backup inválido: preço sem alimento ou com valores inválidos.")
        }

        if (payload.foodShoppingPreferences.map { it.foodItemId }.toSet().size !=
            payload.foodShoppingPreferences.size
        ) {
            throw BackupValidationException("Backup inválido: preferências de compra duplicadas para o alimento.")
        }
        if (payload.foodShoppingPreferences.any { it.foodItemId !in foodIds }) {
            throw BackupValidationException("Backup inválido: preferência de compra sem alimento correspondente.")
        }

        val manualItemIds = payload.shoppingManualItems.map { it.id }.toSet()
        if (payload.shoppingManualItems.any { it.id <= 0L }) {
            throw BackupValidationException("Backup inválido: IDs de itens manuais devem ser positivos.")
        }
        if (manualItemIds.size != payload.shoppingManualItems.size) {
            throw BackupValidationException("Backup inválido: IDs de itens manuais duplicados.")
        }
        if (payload.shoppingManualItems.any {
                it.foodItemId !in foodIds ||
                    (it.quantity != null && (!it.quantity.isFinite() || it.quantity <= 0.0))
            }
        ) {
            throw BackupValidationException("Backup inválido: item manual sem alimento ou com quantidade inválida.")
        }

        if (payload.shoppingCheckedStates.any { it.entryKey.isBlank() }) {
            throw BackupValidationException("Backup inválido: chave de item marcado vazia.")
        }
        if (payload.shoppingCheckedStates.map { it.entryKey }.toSet().size !=
            payload.shoppingCheckedStates.size
        ) {
            throw BackupValidationException("Backup inválido: chaves de itens marcados duplicadas.")
        }

        val scheduleKeys = payload.mealDaySchedules.map { it.mealSlotId to it.dayOfWeek }.toSet()
        val scheduleIds = payload.mealDaySchedules.map { it.id }.toSet()
        if (payload.mealDaySchedules.any { it.id <= 0L } || scheduleIds.size != payload.mealDaySchedules.size) {
            throw BackupValidationException("Backup inválido: IDs de cronogramas alimentares vazios ou duplicados.")
        }
        if (scheduleKeys.size != payload.mealDaySchedules.size) {
            throw BackupValidationException("Backup inválido: cronogramas alimentares duplicados para a refeição.")
        }
        if (payload.mealDaySchedules.any { schedule ->
                val slot = mealSlotsById[schedule.mealSlotId]
                schedule.mealPlanId !in mealPlanIds ||
                    slot == null ||
                    slot.mealPlanId != schedule.mealPlanId ||
                    schedule.dayOfWeek !in 1..7 ||
                    (schedule.mealOptionId != null &&
                        mealOptionsById[schedule.mealOptionId]?.mealSlotId != schedule.mealSlotId)
            }
        ) {
            throw BackupValidationException("Backup inválido: cronograma alimentar sem referência ou com dados inválidos.")
        }

        val checkInKeys = payload.mealCheckIns.map { it.dateEpochDay to it.mealSlotId }
        val checkInIds = payload.mealCheckIns.map { it.id }.toSet()
        if (payload.mealCheckIns.any {
                runCatching { LocalDate.ofEpochDay(it.dateEpochDay) }.isFailure
            }
        ) {
            throw BackupValidationException("Backup inválido: data de check-in alimentar fora do intervalo permitido.")
        }
        if (payload.mealCheckIns.any { it.id <= 0L } || checkInIds.size != payload.mealCheckIns.size) {
            throw BackupValidationException("Backup inválido: IDs de check-ins alimentares vazios ou duplicados.")
        }
        if (checkInKeys.toSet().size != payload.mealCheckIns.size) {
            throw BackupValidationException("Backup inválido: check-ins alimentares duplicados para a refeição e data.")
        }
        if (payload.mealCheckIns.any { checkIn ->
                val slot = mealSlotsById[checkIn.mealSlotId]
                val option = checkIn.followedOptionId?.let(mealOptionsById::get)
                checkIn.updatedAtEpochMs < 0L ||
                    checkIn.mealPlanId !in mealPlanIds ||
                    slot == null ||
                    slot.mealPlanId != checkIn.mealPlanId ||
                    (checkIn.followedOptionId != null &&
                        (option == null || option.mealSlotId != checkIn.mealSlotId)) ||
                    when (checkIn.status) {
                        com.gymslut.app.data.local.entity.MealCheckInStatus.FOLLOWED_PLAN -> false
                        com.gymslut.app.data.local.entity.MealCheckInStatus.SWAPPED_OPTION -> false
                        com.gymslut.app.data.local.entity.MealCheckInStatus.OFF_PLAN ->
                            checkIn.followedOptionId != null
                    }
            }
        ) {
            throw BackupValidationException("Backup inválido: check-in alimentar sem referência ou com dados inválidos.")
        }

        payload.metabolicProfile?.let { profile ->
            if (profile.id != com.gymslut.app.data.local.entity.MetabolicProfileEntity.SINGLETON_ID ||
                profile.ageYears !in 14..100 || profile.heightCm !in 100..250 ||
                profile.updatedAtEpochMs < 0L
            ) {
                throw BackupValidationException("Backup inválido: perfil metabólico fora dos limites permitidos.")
            }
        }
    }

    override suspend fun restoreFromJson(jsonString: String) {
        val validated = validateJson(jsonString)
        val sanitized = validated.copy(
            equipment = validated.equipment.map { it.copy(customImagePath = null) },
            exercises = validated.exercises.map { it.copy(customImagePath = null) }
        )
        swapMediaAndReplaceData(sanitized, stagingDir = null)
    }

    private fun readFullyUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun cleanupOrphanOldMediaDirs(parentDir: File?) {
        parentDir?.listFiles()?.forEach { file ->
            if (file.isDirectory && file.name.startsWith("catalog_media_old_")) {
                runCatching { file.deleteRecursively() }
            }
        }
    }

    private fun createStagingDir(): File {
        val baseDir = context?.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        return File(baseDir, "backup_staging/${UUID.randomUUID()}").apply { mkdirs() }
    }

    private fun validateZipEntryName(name: String, isDirectory: Boolean) {
        if (name.isBlank() || name.startsWith("/") || name.contains("\\") || name.contains("..")) {
            throw BackupValidationException("Arquivo ZIP inválido: caminho não permitido ($name).")
        }
        if (isDirectory) {
            val allowedDir = name == "media/" || name == "media/equipment/" || name == "media/exercises/"
            if (!allowedDir) {
                throw BackupValidationException("Arquivo ZIP inválido: diretório não permitido ($name).")
            }
            return
        }
        if (name != BACKUP_JSON_ENTRY && !name.startsWith(MEDIA_ENTRY_PREFIX)) {
            throw BackupValidationException("Arquivo ZIP inválido: entrada inesperada ($name).")
        }
    }

    private fun readStreamLimited(input: InputStream, maxBytes: Long, errorMessage: String): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw BackupValidationException(errorMessage)
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun readZipEntryLimited(
        zipIn: ZipInputStream,
        maxEntryBytes: Long,
        currentTotalBytes: Long,
        maxTotalBytes: Long,
        entryTooLargeMessage: String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var entryTotal = 0L
        while (true) {
            val read = zipIn.read(buffer)
            if (read <= 0) break
            entryTotal += read
            if (entryTotal > maxEntryBytes) {
                throw BackupValidationException(entryTooLargeMessage)
            }
            if (currentTotalBytes + entryTotal > maxTotalBytes) {
                throw BackupValidationException("Arquivo ZIP inválido: tamanho total descompactado excede 100 MB.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyZipEntryToFileLimited(
        zipIn: ZipInputStream,
        destFile: File,
        maxEntryBytes: Long,
        currentTotalBytes: Long,
        maxTotalBytes: Long
    ): Long {
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var entryTotal = 0L
        FileOutputStream(destFile).use { out ->
            while (true) {
                val read = zipIn.read(buffer)
                if (read <= 0) break
                entryTotal += read
                if (entryTotal > maxEntryBytes) {
                    throw BackupValidationException("Arquivo ZIP inválido: imagem excede o limite de 5 MB.")
                }
                if (currentTotalBytes + entryTotal > maxTotalBytes) {
                    throw BackupValidationException("Arquivo ZIP inválido: tamanho total descompactado excede 100 MB.")
                }
                out.write(buffer, 0, read)
            }
        }
        return entryTotal
    }

    companion object {
        private const val FOOD_CATALOG_BACKUP_SCHEMA_VERSION = 7
        private const val MEAL_PLANS_BACKUP_SCHEMA_VERSION = 8
        private const val FOOD_PRICES_BACKUP_SCHEMA_VERSION = 9
        private const val SHOPPING_BACKUP_SCHEMA_VERSION = 10
        private const val MEAL_DAY_SCHEDULES_BACKUP_SCHEMA_VERSION = 12
        private const val METABOLIC_PROFILE_BACKUP_SCHEMA_VERSION = 16
        private const val MEAL_CHECK_INS_BACKUP_SCHEMA_VERSION = 17
        private const val ACADEMY_BACKUP_SCHEMA_VERSION = 18
        private const val GAMIFICATION_BACKUP_SCHEMA_VERSION = 19
        private const val HEALTH_METRICS_BACKUP_SCHEMA_VERSION = 20
        private const val TELEMETRY_BACKUP_SCHEMA_VERSION = 21
        private const val HYDRATION_ENTRIES_BACKUP_SCHEMA_VERSION = 22
        private const val HEALTH_EXTRAS_BACKUP_SCHEMA_VERSION = 23
        private const val MAX_HEALTH_SLEEP_MINUTES = 1440
        private const val MAX_HEALTH_STEPS = 300_000
        private const val MAX_HEALTH_HYDRATION_ML = 30_000
        private const val MAX_ACTIVE_KCAL = 20_000.0
        private const val MAX_REST_KCAL = 10_000.0
        private const val MAX_FLOORS_CLIMBED = 1_000
        private const val MIN_HEART_RATE_BPM = 25
        private const val MAX_HEART_RATE_BPM = 240
        private const val BACKUP_JSON_ENTRY = "backup.json"
        private const val MEDIA_ENTRY_PREFIX = "media/"
        private const val IO_BUFFER_SIZE = 8192
        private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

        const val MAX_ZIP_ENTRIES = 500
        const val MAX_JSON_BYTES = 10L * 1024L * 1024L
        const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L
        const val MAX_TOTAL_UNCOMPRESSED_BYTES = 100L * 1024L * 1024L
    }
}
