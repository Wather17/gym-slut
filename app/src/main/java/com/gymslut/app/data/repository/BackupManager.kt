package com.gymslut.app.data.repository

import android.content.Context
import android.os.Build
import android.os.Looper
import com.gymslut.app.core.media.CatalogMediaPaths
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.notification.ReminderScheduler
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.NoOpCloudBackupScheduler
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.model.AcademyPreferencesBackupDto
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.data.model.CloudBackupSettingsBackupDto
import com.gymslut.app.data.model.UserPreferencesBackupDto
import com.gymslut.app.data.model.toBackupDto
import com.gymslut.app.data.model.toEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.util.UUID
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

    private val payloadValidator = BackupPayloadValidator(json)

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
                zipOut.putNextEntry(ZipEntry(BackupZipArchive.BACKUP_JSON_ENTRY))
                zipOut.write(jsonBytes)
                zipOut.closeEntry()

                val buffer = ByteArray(BackupZipArchive.IO_BUFFER_SIZE)
                mediaFilesToPack.forEach { (relativePath, file) ->
                    zipOut.putNextEntry(ZipEntry("${BackupZipArchive.MEDIA_ENTRY_PREFIX}$relativePath"))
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
                PushbackInputStream(BufferedInputStream(raw), BackupZipArchive.ZIP_MAGIC.size).use { pushback ->
                    val header = ByteArray(BackupZipArchive.ZIP_MAGIC.size)
                    val headerBytesRead = BackupZipArchive.readFullyUpTo(pushback, header)
                    if (headerBytesRead > 0) {
                        pushback.unread(header, 0, headerBytesRead)
                    }

                    val isZip = headerBytesRead == BackupZipArchive.ZIP_MAGIC.size && header.contentEquals(BackupZipArchive.ZIP_MAGIC)
                    if (!isZip) {
                        val jsonText = BackupZipArchive.readStreamLimited(pushback, MAX_JSON_BYTES, "Arquivo JSON excede o limite de 10 MB.")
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

                    val stagingDir = BackupZipArchive.createStagingDir(context)
                    try {
                        var parsedPayload: BackupPayload? = null
                        val seenEntries = mutableSetOf<String>()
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
                                BackupZipArchive.validateZipEntryName(entryName, entry.isDirectory)

                                if (entry.isDirectory) {
                                    zipIn.closeEntry()
                                    continue
                                }
                                if (!seenEntries.add(entryName)) {
                                    throw BackupValidationException("Arquivo ZIP inválido: entrada duplicada ($entryName).")
                                }

                                if (entryName == BackupZipArchive.BACKUP_JSON_ENTRY) {
                                    val jsonBytes = BackupZipArchive.readZipEntryLimited(
                                        zipIn = zipIn,
                                        maxEntryBytes = MAX_JSON_BYTES,
                                        currentTotalBytes = totalUncompressedBytes,
                                        maxTotalBytes = MAX_TOTAL_UNCOMPRESSED_BYTES,
                                        entryTooLargeMessage = "Arquivo backup.json dentro do ZIP excede 10 MB."
                                    )
                                    totalUncompressedBytes += jsonBytes.size
                                    parsedPayload = validateJson(jsonBytes.toString(Charsets.UTF_8))
                                } else {
                                    val relativePath = entryName.removePrefix(BackupZipArchive.MEDIA_ENTRY_PREFIX)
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
                                    val written = BackupZipArchive.copyZipEntryToFileLimited(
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
                    } catch (e: CancellationException) {
                        stagingDir.deleteRecursively()
                        throw e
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
            preferencesRepository?.clearAllProgressionCooldowns()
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
            withContext(NonCancellable + Dispatchers.IO) {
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
                    BackupZipArchive.cleanupOrphanOldMediaDirs(mediaRoot.parentFile)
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
                    payload.schemaVersion < BackupPayloadValidator.FOOD_CATALOG_BACKUP_SCHEMA_VERSION &&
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
            runCatching { backupOldMediaDir?.deleteRecursively() }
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


    override fun validateJson(jsonString: String): BackupPayload =
        payloadValidator.validateJson(jsonString)

    override suspend fun restoreFromJson(jsonString: String) {
        val validated = validateJson(jsonString)
        val sanitized = validated.copy(
            equipment = validated.equipment.map { it.copy(customImagePath = null) },
            exercises = validated.exercises.map { it.copy(customImagePath = null) }
        )
        swapMediaAndReplaceData(sanitized, stagingDir = null)
        preferencesRepository?.clearAllProgressionCooldowns()
    }

    companion object {
        const val MAX_ZIP_ENTRIES = 500
        const val MAX_JSON_BYTES = 10L * 1024L * 1024L
        const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L
        const val MAX_TOTAL_UNCOMPRESSED_BYTES = 100L * 1024L * 1024L
    }
}
