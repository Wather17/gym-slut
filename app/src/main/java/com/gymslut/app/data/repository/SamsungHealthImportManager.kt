package com.gymslut.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.gymslut.app.core.health.HydrationAggregationResolver
import com.gymslut.app.core.health.SamsungHealthCsvParser
import com.gymslut.app.core.health.SamsungHealthParsedData
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.HealthMetricDao
import com.gymslut.app.data.local.dao.HydrationEntryDao
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.PushbackInputStream
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class SamsungHealthDomainSelection(
    val importHydration: Boolean,
    val importSleep: Boolean,
    val importSleepQuality: Boolean = false,
    val importSteps: Boolean,
    val importActivity: Boolean = false,
    val importHeartRate: Boolean = false
) {
    val hasAnySelected: Boolean
        get() = importHydration || importSleep || importSleepQuality || importSteps || importActivity || importHeartRate
}

data class SamsungHealthImportPreview(
    val parsedData: SamsungHealthParsedData,
    val manualHydrationDaysToReplace: Int,
    val defaultSelection: SamsungHealthDomainSelection
)

data class SamsungHealthImportResult(
    val hydrationDaysImported: Int = 0,
    val hydrationEntriesImported: Int = 0,
    val manualHydrationDaysReplaced: Int = 0,
    val sleepDaysImported: Int = 0,
    val sleepQualityDaysImported: Int = 0,
    val stepsDaysImported: Int = 0,
    val activityDaysImported: Int = 0,
    val heartRateDaysImported: Int = 0,
    val skippedRows: Int = 0
) {
    fun formatSummaryPtBr(): String = buildString {
        val parts = buildList {
            if (hydrationDaysImported > 0) add("Hidratação: $hydrationDaysImported dias ($hydrationEntriesImported reg.)")
            if (sleepDaysImported > 0) add("Sono: $sleepDaysImported dias")
            if (sleepQualityDaysImported > 0) add("Qualidade do sono: $sleepQualityDaysImported dias")
            if (stepsDaysImported > 0) add("Passos: $stepsDaysImported dias")
            if (activityDaysImported > 0) add("Gasto/Atividade: $activityDaysImported dias")
            if (heartRateDaysImported > 0) add("FC diária: $heartRateDaysImported dias")
        }
        if (parts.isEmpty()) {
            append("Nenhum domínio novo importado.")
        } else {
            append("Importado — ${parts.joinToString(", ")}.")
        }
        if (manualHydrationDaysReplaced > 0) {
            append(" $manualHydrationDaysReplaced dia(s) manual(is) substituído(s).")
        }
        if (skippedRows > 0) {
            append(" $skippedRows linha(s) ignorada(s).")
        }
    }
}

@Singleton
class SamsungHealthImportManager internal constructor(
    private val hydrationEntryDao: HydrationEntryDao,
    private val healthMetricDao: HealthMetricDao,
    private val transactionRunner: DatabaseTransactionRunner,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    @Inject
    constructor(
        hydrationEntryDao: HydrationEntryDao,
        healthMetricDao: HealthMetricDao,
        transactionRunner: DatabaseTransactionRunner,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        hydrationEntryDao = hydrationEntryDao,
        healthMetricDao = healthMetricDao,
        transactionRunner = transactionRunner,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() },
        ioDispatcher = Dispatchers.IO
    )

    suspend fun prepareFromZip(inputStream: InputStream): SamsungHealthImportPreview =
        withContext(ioDispatcher) {
            val parsed = inputStream.use { SamsungHealthCsvParser.parseZip(it, zoneIdProvider()) }
            buildPreview(parsed)
        }

    suspend fun prepareFromSingleCsv(fileName: String, inputStream: InputStream): SamsungHealthImportPreview =
        withContext(ioDispatcher) {
            val parsed = SamsungHealthCsvParser.parseNamedCsvStreams(
                files = sequenceOf(fileName to inputStream),
                defaultZoneId = zoneIdProvider()
            )
            buildPreview(parsed)
        }

    suspend fun prepareFromDocumentUri(context: Context, uri: Uri): SamsungHealthImportPreview =
        withContext(ioDispatcher) {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(resolver, uri)
            val stream = resolver.openInputStream(uri)
                ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")
            stream.use { raw ->
                PushbackInputStream(BufferedInputStream(raw), 4).use { pushback ->
                    val magic = ByteArray(4)
                    val read = pushback.read(magic)
                    if (read > 0) pushback.unread(magic, 0, read)
                    val isZip = read == 4 &&
                        magic[0] == 0x50.toByte() &&
                        magic[1] == 0x4B.toByte() &&
                        magic[2] == 0x03.toByte() &&
                        magic[3] == 0x04.toByte()
                    val parsed = if (isZip || displayName.endsWith(".zip", ignoreCase = true)) {
                        SamsungHealthCsvParser.parseZip(pushback, zoneIdProvider())
                    } else {
                        SamsungHealthCsvParser.parseNamedCsvStreams(
                            files = sequenceOf(displayName to pushback),
                            defaultZoneId = zoneIdProvider()
                        )
                    }
                    buildPreview(parsed)
                }
            }
        }

    suspend fun prepareFromDocumentTree(context: Context, treeUri: Uri): SamsungHealthImportPreview =
        withContext(ioDispatcher) {
            val resolver = context.contentResolver
            val csvEntries = collectCsvDocumentsFromTree(resolver, treeUri)
            val parsed = SamsungHealthCsvParser.parseNamedCsvStreams(
                files = csvEntries.asSequence().mapNotNull { (name, uri) ->
                    resolver.openInputStream(uri)?.let { name to it }
                },
                defaultZoneId = zoneIdProvider()
            )
            buildPreview(parsed)
        }

    suspend fun commitImport(
        preview: SamsungHealthImportPreview,
        selection: SamsungHealthDomainSelection
    ): SamsungHealthImportResult = withContext(ioDispatcher) {
        if (!selection.hasAnySelected) return@withContext SamsungHealthImportResult()

        val nowEpochMs = currentTimeProvider.nowEpochMs()
        val data = preview.parsedData

        transactionRunner.runInTransaction {
            var hydrationDaysImported = 0
            var hydrationEntriesImported = 0
            var manualDaysReplaced = 0
            var sleepDaysImported = 0
            var sleepQualityDaysImported = 0
            var stepsDaysImported = 0
            var activityDaysImported = 0
            var heartRateDaysImported = 0

            val affectedDays = buildSet {
                if (selection.importHydration) addAll(data.hydrationEntries.map { it.dateEpochDay })
                if (selection.importSleep) addAll(data.sleepDays.keys)
                if (selection.importSleepQuality) addAll(data.sleepQualityByDay.keys)
                if (selection.importSteps) addAll(data.stepsByDay.keys)
                if (selection.importActivity) addAll(data.activityByDay.keys)
                if (selection.importHeartRate) addAll(data.heartRateByDay.keys)
            }
            val existingMetricsByDay = if (affectedDays.isNotEmpty()) {
                healthMetricDao.getRange(affectedDays.min(), affectedDays.max())
                    .associateBy { it.dateEpochDay }
                    .toMutableMap()
            } else {
                mutableMapOf()
            }

            if (selection.importHydration && data.hydrationEntries.isNotEmpty()) {
                val hydrationDays = data.hydrationEntries.map { it.dateEpochDay }.toSet()
                val existingByDay = getHydrationEntriesByDaysChunked(hydrationDays.toList())
                    .groupBy { it.dateEpochDay }
                manualDaysReplaced = hydrationDays.count { day ->
                    existingByDay[day].orEmpty().any { it.source.isManual }
                }

                // Idempotência por externalId: preserva o ID existente para evitar duplicar/dobrar volumes.
                val externalIds = data.hydrationEntries.map { it.externalId }
                val existingIdByExternal = mutableMapOf<String, Long>()
                externalIds.chunked(500).forEach { chunk ->
                    hydrationEntryDao.getByExternalIds(chunk).forEach { entity ->
                        entity.externalId?.let { existingIdByExternal[it] = entity.id }
                    }
                }
                val entities = data.hydrationEntries.map { entry ->
                    HydrationEntryEntity(
                        id = existingIdByExternal[entry.externalId] ?: 0L,
                        dateEpochDay = entry.dateEpochDay,
                        volumeMl = entry.volumeMl,
                        recordedAtEpochMs = entry.recordedAtEpochMs,
                        source = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                        externalId = entry.externalId,
                        createdAtEpochMs = nowEpochMs
                    )
                }
                hydrationEntryDao.upsertAll(entities)
                hydrationEntriesImported = entities.size
                hydrationDaysImported = hydrationDays.size

                val refreshedByDay = getHydrationEntriesByDaysChunked(hydrationDays.toList())
                    .groupBy { it.dateEpochDay }
                hydrationDays.forEach { day ->
                    val resolved = HydrationAggregationResolver.resolve(refreshedByDay[day].orEmpty())
                    val current = existingMetricsByDay[day]
                    existingMetricsByDay[day] = current?.copy(
                        hydrationMl = resolved.volumeMl,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        hydrationMl = resolved.volumeMl,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
            }

            if (selection.importSleep && data.sleepDays.isNotEmpty()) {
                data.sleepDays.forEach { (day, sleep) ->
                    val current = existingMetricsByDay[day]
                    val sleepWindowChanged = current != null && (
                        sleep.sleepStartEpochMs != current.sleepStartEpochMs ||
                            sleep.sleepEndEpochMs != current.sleepEndEpochMs ||
                            sleep.sleepDurationMinutes != current.sleepDurationMinutes
                        )
                    existingMetricsByDay[day] = current?.copy(
                        sleepDurationMinutes = sleep.sleepDurationMinutes,
                        sleepStartEpochMs = sleep.sleepStartEpochMs,
                        sleepEndEpochMs = sleep.sleepEndEpochMs,
                        sleepDeepMinutes = sleep.sleepDeepMinutes,
                        sleepRemMinutes = sleep.sleepRemMinutes,
                        sleepLightMinutes = sleep.sleepLightMinutes,
                        sleepAwakeMinutes = sleep.sleepAwakeMinutes,
                        sleepScore = if (sleepWindowChanged) null else current.sleepScore,
                        sleepEfficiencyPercent = if (sleepWindowChanged) null else current.sleepEfficiencyPercent,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        sleepDurationMinutes = sleep.sleepDurationMinutes,
                        sleepStartEpochMs = sleep.sleepStartEpochMs,
                        sleepEndEpochMs = sleep.sleepEndEpochMs,
                        sleepDeepMinutes = sleep.sleepDeepMinutes,
                        sleepRemMinutes = sleep.sleepRemMinutes,
                        sleepLightMinutes = sleep.sleepLightMinutes,
                        sleepAwakeMinutes = sleep.sleepAwakeMinutes,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
                sleepDaysImported = data.sleepDays.size
            }

            if (selection.importSteps && data.stepsByDay.isNotEmpty()) {
                data.stepsByDay.forEach { (day, steps) ->
                    val current = existingMetricsByDay[day]
                    existingMetricsByDay[day] = current?.copy(
                        stepsCount = steps,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        stepsCount = steps,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
                stepsDaysImported = data.stepsByDay.size
            }

            if (selection.importSleepQuality && data.sleepQualityByDay.isNotEmpty()) {
                data.sleepQualityByDay.forEach { (day, quality) ->
                    val current = existingMetricsByDay[day]
                    existingMetricsByDay[day] = current?.copy(
                        sleepScore = quality.sleepScore ?: current.sleepScore,
                        sleepEfficiencyPercent = quality.sleepEfficiencyPercent ?: current.sleepEfficiencyPercent,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        sleepScore = quality.sleepScore,
                        sleepEfficiencyPercent = quality.sleepEfficiencyPercent,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
                sleepQualityDaysImported = data.sleepQualityByDay.size
            }

            if (selection.importActivity && data.activityByDay.isNotEmpty()) {
                data.activityByDay.forEach { (day, activity) ->
                    val current = existingMetricsByDay[day]
                    existingMetricsByDay[day] = current?.copy(
                        activeCaloriesKcal = activity.activeCaloriesKcal ?: current.activeCaloriesKcal,
                        restCaloriesKcal = activity.restCaloriesKcal ?: current.restCaloriesKcal,
                        exerciseCaloriesKcal = activity.exerciseCaloriesKcal ?: current.exerciseCaloriesKcal,
                        activeTimeMinutes = activity.activeTimeMinutes ?: current.activeTimeMinutes,
                        exerciseTimeMinutes = activity.exerciseTimeMinutes ?: current.exerciseTimeMinutes,
                        dynamicActiveTimeMinutes = activity.dynamicActiveTimeMinutes ?: current.dynamicActiveTimeMinutes,
                        floorsClimbed = activity.floorsClimbed ?: current.floorsClimbed,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        activeCaloriesKcal = activity.activeCaloriesKcal,
                        restCaloriesKcal = activity.restCaloriesKcal,
                        exerciseCaloriesKcal = activity.exerciseCaloriesKcal,
                        activeTimeMinutes = activity.activeTimeMinutes,
                        exerciseTimeMinutes = activity.exerciseTimeMinutes,
                        dynamicActiveTimeMinutes = activity.dynamicActiveTimeMinutes,
                        floorsClimbed = activity.floorsClimbed,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
                activityDaysImported = data.activityByDay.size
            }

            if (selection.importHeartRate && data.heartRateByDay.isNotEmpty()) {
                data.heartRateByDay.forEach { (day, hr) ->
                    val current = existingMetricsByDay[day]
                    existingMetricsByDay[day] = current?.copy(
                        minHeartRateBpm = hr.minHeartRateBpm,
                        avgHeartRateBpm = hr.avgHeartRateBpm,
                        syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
                    ) ?: DailyHealthMetricEntity(
                        dateEpochDay = day,
                        minHeartRateBpm = hr.minHeartRateBpm,
                        avgHeartRateBpm = hr.avgHeartRateBpm,
                        syncedAtEpochMs = nowEpochMs
                    )
                }
                heartRateDaysImported = data.heartRateByDay.size
            }

            if (existingMetricsByDay.isNotEmpty()) {
                healthMetricDao.upsertAll(existingMetricsByDay.values.sortedBy { it.dateEpochDay })
            }

            SamsungHealthImportResult(
                hydrationDaysImported = hydrationDaysImported,
                hydrationEntriesImported = hydrationEntriesImported,
                manualHydrationDaysReplaced = manualDaysReplaced,
                sleepDaysImported = sleepDaysImported,
                sleepQualityDaysImported = sleepQualityDaysImported,
                stepsDaysImported = stepsDaysImported,
                activityDaysImported = activityDaysImported,
                heartRateDaysImported = heartRateDaysImported,
                skippedRows = data.skippedRows
            )
        }
    }

    private suspend fun buildPreview(parsed: SamsungHealthParsedData): SamsungHealthImportPreview {
        val hydrationDays = parsed.hydrationEntries.map { it.dateEpochDay }.toSet()
        val manualDays = if (hydrationDays.isNotEmpty()) {
            try {
                getHydrationEntriesByDaysChunked(hydrationDays.toList())
                    .groupBy { it.dateEpochDay }
                    .count { (_, list) -> list.any { it.source.isManual } }
            } catch (ce: CancellationException) {
                throw ce
            }
        } else {
            0
        }
        return SamsungHealthImportPreview(
            parsedData = parsed,
            manualHydrationDaysToReplace = manualDays,
            defaultSelection = SamsungHealthDomainSelection(
                // Regra padrão: indisponível no Health Connect vem marcado; já obtido via HC vem desmarcado.
                importHydration = parsed.hydrationEntries.isNotEmpty(),
                importSleep = false,
                importSleepQuality = parsed.sleepQualityByDay.isNotEmpty(),
                importSteps = false,
                importActivity = parsed.activityByDay.isNotEmpty(),
                importHeartRate = parsed.heartRateByDay.isNotEmpty()
            )
        )
    }

    private fun collectCsvDocumentsFromTree(
        resolver: android.content.ContentResolver,
        treeUri: Uri
    ): List<Pair<String, Uri>> {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val result = mutableListOf<Pair<String, Uri>>()

        fun scanDirectory(parentDocId: String, depth: Int) {
            if (depth > 1) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                if (idIdx < 0 || nameIdx < 0 || mimeIdx < 0) return@use
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx) ?: continue
                    val displayName = cursor.getString(nameIdx) ?: continue
                    val mime = cursor.getString(mimeIdx)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth == 0 && !displayName.equals("jsons", true) && !displayName.equals("files", true)) {
                            scanDirectory(docId, depth + 1)
                        }
                    } else if (SamsungHealthCsvParser.shouldReadCsvEntry(displayName)) {
                        result += displayName to DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    }
                }
            }
        }

        scanDirectory(rootDocId, 0)
        return result
    }

    private fun resolveDisplayName(resolver: android.content.ContentResolver, uri: Uri): String {
        val queried = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "export.csv"
    }

    private suspend fun getHydrationEntriesByDaysChunked(dates: List<Long>): List<HydrationEntryEntity> =
        dates.distinct().chunked(500).flatMap { chunk -> hydrationEntryDao.getByDates(chunk) }
}
