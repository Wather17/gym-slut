package com.gymslut.app.core.health

import com.gymslut.app.data.local.entity.HydrationEntrySource
import kotlinx.coroutines.CancellationException
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.zip.ZipInputStream
import kotlin.math.roundToInt

class SamsungHealthParseException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

enum class SamsungHealthDatasetType {
    WATER_INTAKE,
    SLEEP,
    SLEEP_STAGE,
    STEP_DAILY_TREND
}

data class ParsedSamsungHydrationEntry(
    val dateEpochDay: Long,
    val volumeMl: Int,
    val recordedAtEpochMs: Long,
    val externalId: String
)

data class ParsedSamsungStepsDay(
    val dateEpochDay: Long,
    val stepsCount: Int,
    val updateTimeRaw: String
)

data class SamsungHealthParsedData(
    val hydrationEntries: List<ParsedSamsungHydrationEntry> = emptyList(),
    val sleepDays: Map<Long, NormalizedSleepDay> = emptyMap(),
    val stepsByDay: Map<Long, Int> = emptyMap(),
    val skippedRows: Int = 0,
    val recognizedFilesCount: Int = 0
) {
    val hydrationDaysCount: Int
        get() = hydrationEntries.map { it.dateEpochDay }.toSet().size

    val sleepDaysCount: Int
        get() = sleepDays.size

    val stepsDaysCount: Int
        get() = stepsByDay.size

    val isEmpty: Boolean
        get() = hydrationEntries.isEmpty() && sleepDays.isEmpty() && stepsByDay.isEmpty()

    val minEpochDay: Long?
        get() = buildList {
            hydrationEntries.minOfOrNull { it.dateEpochDay }?.let(this::add)
            sleepDays.keys.minOrNull()?.let(this::add)
            stepsByDay.keys.minOrNull()?.let(this::add)
        }.minOrNull()

    val maxEpochDay: Long?
        get() = buildList {
            hydrationEntries.maxOfOrNull { it.dateEpochDay }?.let(this::add)
            sleepDays.keys.maxOrNull()?.let(this::add)
            stepsByDay.keys.maxOrNull()?.let(this::add)
        }.maxOrNull()
}

/**
 * Parser defensivo para exports do Samsung Health (validado contra schema `7014003`).
 *
 * Trata explicitamente as peculiaridades reais:
 * - UTF-8 BOM no início dos CSVs.
 * - Linha 1 de metadados (`<tipo>,<versao_app>,<versao_schema>`) antes dos headers na linha 2.
 * - Vírgula extra no final de cada linha de dados (sem vírgula no header).
 * - Timestamps UTC + `time_offset` (ex.: `UTC-0500`) em `water_intake`/`sleep`/`sleep_stage`.
 * - Data civil local em `step_daily_trend.day_time`.
 * - Múltiplos registros de `water_intake` no mesmo segundo (chave única = `datauuid`).
 * - Filtro obrigatório `source_type == -2` em `step_daily_trend` (total consolidado).
 * - Proteções contra Zip Slip e Zip Bomb (ignorando `jsons/` e `files/` sem descomprimir).
 */
object SamsungHealthCsvParser {

    const val MAX_ZIP_ENTRIES: Int = 20_000
    const val MAX_CSV_BYTES: Long = 16L * 1024L * 1024L
    const val MAX_SELECTED_UNCOMPRESSED_BYTES: Long = 64L * 1024L * 1024L
    const val MAX_COMPRESSION_RATIO: Double = 50.0
    const val MAX_STEPS_VALUE: Int = 300_000
    private const val IO_BUFFER_SIZE = 8192
    private const val UTF8_BOM = '\uFEFF'
    private val DRIVE_LETTER_REGEX = Regex("^[A-Za-z]:")
    private val TIME_OFFSET_REGEX = Regex("^(?:UTC|GMT)?([+-])(\\d{2}):?(\\d{2})$", RegexOption.IGNORE_CASE)
    private val DATE_TIME_FORMATTERS = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SS"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.S"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME
    )

    private data class RawSamsungSleepRow(
        val dataUuid: String,
        val startEpochMs: Long,
        val endEpochMs: Long,
        val wakeZoneId: ZoneId
    )

    private data class RawSamsungSleepStageRow(
        val sleepId: String,
        val startEpochMs: Long,
        val endEpochMs: Long,
        val stageType: HealthSleepStageType
    )

    fun parseZip(
        inputStream: InputStream,
        defaultZoneId: ZoneId = ZoneId.systemDefault()
    ): SamsungHealthParsedData {
        var entryCount = 0
        var totalSelectedBytes = 0L
        val csvPayloads = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(inputStream).use { zipIn ->
            while (true) {
                val entry = zipIn.nextEntry ?: break
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw SamsungHealthParseException(
                        "Arquivo ZIP inválido: excesso de entradas (máx. $MAX_ZIP_ENTRIES)."
                    )
                }

                val name = entry.name
                validateZipEntryPath(name)

                if (entry.isDirectory || !shouldReadCsvEntry(name)) {
                    zipIn.closeEntry()
                    continue
                }

                val compressedHint = entry.compressedSize
                val remainingBudget = MAX_SELECTED_UNCOMPRESSED_BYTES - totalSelectedBytes
                if (remainingBudget <= 0L) {
                    throw SamsungHealthParseException(
                        "Arquivo ZIP excede o limite de 64 MB para os CSVs selecionados."
                    )
                }
                val bytes = readLimitedBytes(
                    input = zipIn,
                    maxBytes = minOf(MAX_CSV_BYTES, remainingBudget),
                    compressedSizeHint = compressedHint,
                    entryName = name
                )
                totalSelectedBytes += bytes.size
                val fileName = name.substringAfterLast('/')
                csvPayloads += fileName to bytes
                zipIn.closeEntry()
            }
        }

        return parseNamedCsvStreams(
            files = csvPayloads.asSequence().map { (fileName, bytes) ->
                fileName to ByteArrayInputStream(bytes)
            },
            defaultZoneId = defaultZoneId
        )
    }

    fun parseNamedCsvStreams(
        files: Sequence<Pair<String, InputStream>>,
        defaultZoneId: ZoneId = ZoneId.systemDefault()
    ): SamsungHealthParsedData {
        val hydration = mutableListOf<ParsedSamsungHydrationEntry>()
        val sleepRows = mutableListOf<RawSamsungSleepRow>()
        val sleepStageRows = mutableListOf<RawSamsungSleepStageRow>()
        val stepsMap = mutableMapOf<Long, ParsedSamsungStepsDay>()
        var skippedRows = 0
        var recognizedFilesCount = 0

        for ((fileName, rawStream) in files) {
            try {
                rawStream.use { stream ->
                    val reader = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8))
                    val firstRawLine = reader.readLine() ?: return@use
                    val firstLine = firstRawLine.trimStart(UTF8_BOM)
                    val datasetType = detectDatasetType(fileName, firstLine) ?: return@use
                    recognizedFilesCount++

                    val headerLine = reader.readLine()
                        ?: throw SamsungHealthParseException(
                            "Arquivo $fileName inválido: linha de cabeçalho ausente."
                        )
                    val headers = parseCsvLine(headerLine.trimStart(UTF8_BOM))
                        .map { it.trim() }
                    val indexByHeader = headers.withIndex().associate { (idx, name) -> name to idx }

                    when (datasetType) {
                        SamsungHealthDatasetType.WATER_INTAKE -> {
                            skippedRows += readWaterIntake(reader, fileName, indexByHeader, defaultZoneId, hydration)
                        }
                        SamsungHealthDatasetType.SLEEP -> {
                            skippedRows += readSleepRows(reader, fileName, indexByHeader, defaultZoneId, sleepRows)
                        }
                        SamsungHealthDatasetType.SLEEP_STAGE -> {
                            skippedRows += readSleepStageRows(reader, fileName, indexByHeader, sleepStageRows)
                        }
                        SamsungHealthDatasetType.STEP_DAILY_TREND -> {
                            skippedRows += readStepDailyTrend(reader, fileName, indexByHeader, stepsMap)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }

        val stagesBySleepId = sleepStageRows.groupBy { it.sleepId }
        val sleepDays = buildSleepDays(sleepRows, stagesBySleepId, defaultZoneId)

        return SamsungHealthParsedData(
            hydrationEntries = hydration,
            sleepDays = sleepDays,
            stepsByDay = stepsMap.mapValues { it.value.stepsCount }.toSortedMap(),
            skippedRows = skippedRows,
            recognizedFilesCount = recognizedFilesCount
        )
    }

    internal fun shouldReadCsvEntry(entryName: String): Boolean {
        if (!entryName.endsWith(".csv", ignoreCase = true)) return false
        val normalized = entryName.trimStart('/')
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        // Aceita CSV na raiz ou em exatamente 1 nível de pasta (ex.: samsunghealth_<id>/<arquivo>.csv).
        if (segments.size > 2) return false
        if (segments.size == 2 && (segments[0].equals("jsons", true) || segments[0].equals("files", true))) {
            return false
        }
        val fileName = segments.last()
        return detectDatasetTypeByName(fileName) != null
    }

    internal fun validateZipEntryPath(entryName: String) {
        if (
            entryName.isBlank() ||
            entryName.startsWith("/") ||
            entryName.startsWith("\\") ||
            entryName.contains("\\") ||
            DRIVE_LETTER_REGEX.containsMatchIn(entryName)
        ) {
            throw SamsungHealthParseException("Arquivo ZIP inválido: caminho não permitido ($entryName).")
        }
        if (entryName.split('/').any { it == ".." }) {
            throw SamsungHealthParseException("Arquivo ZIP inválido: path traversal detectado ($entryName).")
        }
    }

    internal fun detectDatasetType(fileName: String, metadataLine: String): SamsungHealthDatasetType? =
        detectDatasetTypeByName(fileName) ?: detectDatasetTypeByName(metadataLine.substringBefore(','))

    private fun detectDatasetTypeByName(raw: String): SamsungHealthDatasetType? {
        val lower = raw.lowercase()
        return when {
            lower.startsWith("com.samsung.health.water_intake") -> SamsungHealthDatasetType.WATER_INTAKE
            lower.startsWith("com.samsung.shealth.sleep_stage") ||
                lower.startsWith("com.samsung.health.sleep_stage") -> SamsungHealthDatasetType.SLEEP_STAGE
            lower.startsWith("com.samsung.shealth.sleep.") ||
                lower == "com.samsung.shealth.sleep" ||
                lower.startsWith("com.samsung.health.sleep.") ||
                lower == "com.samsung.health.sleep" -> SamsungHealthDatasetType.SLEEP
            lower.startsWith("com.samsung.shealth.step_daily_trend") ||
                lower.startsWith("com.samsung.health.step_daily_trend") -> SamsungHealthDatasetType.STEP_DAILY_TREND
            else -> null
        }
    }

    private fun readWaterIntake(
        reader: BufferedReader,
        fileName: String,
        indexByHeader: Map<String, Int>,
        defaultZoneId: ZoneId,
        output: MutableList<ParsedSamsungHydrationEntry>
    ): Int {
        val startIdx = requireColumn(indexByHeader, fileName, "start_time")
        val amountIdx = requireColumn(indexByHeader, fileName, "amount")
        val offsetIdx = requireColumn(indexByHeader, fileName, "time_offset")
        val uuidIdx = requireColumn(indexByHeader, fileName, "datauuid")
        val requiredSize = indexByHeader.size
        var skipped = 0

        reader.forEachLine { line ->
            if (line.isBlank()) return@forEachLine
            val row = parseCsvLine(line)
            if (row.size < requiredSize) {
                skipped++
                return@forEachLine
            }
            val uuid = row[uuidIdx].trim()
            val amount = row[amountIdx].trim().toDoubleOrNull()?.roundToInt()
            val instant = parseUtcTimestamp(row[startIdx])
            if (
                uuid.isEmpty() ||
                amount == null ||
                amount !in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML ||
                instant == null
            ) {
                skipped++
                return@forEachLine
            }
            val zone = parseTimeOffset(row[offsetIdx], defaultZoneId)
            val epochDay = instant.atZone(zone).toLocalDate().toEpochDay()
            output += ParsedSamsungHydrationEntry(
                dateEpochDay = epochDay,
                volumeMl = amount,
                recordedAtEpochMs = instant.toEpochMilli(),
                externalId = uuid
            )
        }
        return skipped
    }

    private fun readSleepRows(
        reader: BufferedReader,
        fileName: String,
        indexByHeader: Map<String, Int>,
        defaultZoneId: ZoneId,
        output: MutableList<RawSamsungSleepRow>
    ): Int {
        val startIdx = requireAnyColumn(indexByHeader, fileName, "com.samsung.health.sleep.start_time", "start_time")
        val endIdx = requireAnyColumn(indexByHeader, fileName, "com.samsung.health.sleep.end_time", "end_time")
        val offsetIdx = requireAnyColumn(indexByHeader, fileName, "com.samsung.health.sleep.time_offset", "time_offset")
        val uuidIdx = requireAnyColumn(indexByHeader, fileName, "com.samsung.health.sleep.datauuid", "datauuid")
        val requiredSize = indexByHeader.size
        var skipped = 0

        reader.forEachLine { line ->
            if (line.isBlank()) return@forEachLine
            val row = parseCsvLine(line)
            if (row.size < requiredSize) {
                skipped++
                return@forEachLine
            }
            val uuid = row[uuidIdx].trim()
            val startInstant = parseUtcTimestamp(row[startIdx])
            val endInstant = parseUtcTimestamp(row[endIdx])
            if (uuid.isEmpty() || startInstant == null || endInstant == null || !endInstant.isAfter(startInstant)) {
                skipped++
                return@forEachLine
            }
            output += RawSamsungSleepRow(
                dataUuid = uuid,
                startEpochMs = startInstant.toEpochMilli(),
                endEpochMs = endInstant.toEpochMilli(),
                wakeZoneId = parseTimeOffset(row[offsetIdx], defaultZoneId)
            )
        }
        return skipped
    }

    private fun readSleepStageRows(
        reader: BufferedReader,
        fileName: String,
        indexByHeader: Map<String, Int>,
        output: MutableList<RawSamsungSleepStageRow>
    ): Int {
        val sleepIdIdx = requireColumn(indexByHeader, fileName, "sleep_id")
        val startIdx = requireColumn(indexByHeader, fileName, "start_time")
        val endIdx = requireColumn(indexByHeader, fileName, "end_time")
        val stageIdx = requireColumn(indexByHeader, fileName, "stage")
        val requiredSize = indexByHeader.size
        var skipped = 0

        reader.forEachLine { line ->
            if (line.isBlank()) return@forEachLine
            val row = parseCsvLine(line)
            if (row.size < requiredSize) {
                skipped++
                return@forEachLine
            }
            val sleepId = row[sleepIdIdx].trim()
            val startInstant = parseUtcTimestamp(row[startIdx])
            val endInstant = parseUtcTimestamp(row[endIdx])
            if (sleepId.isEmpty() || startInstant == null || endInstant == null || !endInstant.isAfter(startInstant)) {
                skipped++
                return@forEachLine
            }
            output += RawSamsungSleepStageRow(
                sleepId = sleepId,
                startEpochMs = startInstant.toEpochMilli(),
                endEpochMs = endInstant.toEpochMilli(),
                stageType = mapSamsungSleepStage(row[stageIdx].trim())
            )
        }
        return skipped
    }

    private fun buildSleepDays(
        sleepRows: List<RawSamsungSleepRow>,
        stagesBySleepId: Map<String, List<RawSamsungSleepStageRow>>,
        defaultZoneId: ZoneId
    ): Map<Long, NormalizedSleepDay> {
        if (sleepRows.isEmpty()) return emptyMap()
        // Agrupa sessões pelo fuso individual de cada noite para preservar o dia civil local correto.
        return sleepRows
            .groupBy { it.wakeZoneId }
            .flatMap { (zone, rows) ->
                val rawSessions = rows.map { row ->
                    RawSleepSession(
                        startEpochMs = row.startEpochMs,
                        endEpochMs = row.endEpochMs,
                        stages = stagesBySleepId[row.dataUuid].orEmpty().map { st ->
                            RawSleepStage(st.startEpochMs, st.endEpochMs, st.stageType)
                        }
                    )
                }
                HealthSleepNormalizer.normalize(rawSessions, zone).entries
            }
            .associate { it.key to it.value }
            .toSortedMap()
    }

    private fun readStepDailyTrend(
        reader: BufferedReader,
        fileName: String,
        indexByHeader: Map<String, Int>,
        output: MutableMap<Long, ParsedSamsungStepsDay>
    ): Int {
        val dayTimeIdx = requireColumn(indexByHeader, fileName, "day_time")
        val countIdx = requireColumn(indexByHeader, fileName, "count")
        val sourceTypeIdx = requireColumn(indexByHeader, fileName, "source_type")
        val updateTimeIdx = indexByHeader["update_time"]
        val requiredSize = indexByHeader.size
        var skipped = 0

        reader.forEachLine { line ->
            if (line.isBlank()) return@forEachLine
            val row = parseCsvLine(line)
            if (row.size < requiredSize) {
                skipped++
                return@forEachLine
            }
            // Filtra estritamente source_type == -2 (total consolidado deduplicado do Samsung Health).
            if (row[sourceTypeIdx].trim() != "-2") return@forEachLine

            val date = parseLocalDatePrefix(row[dayTimeIdx])
            val count = row[countIdx].trim().toDoubleOrNull()?.roundToInt()
            if (date == null || count == null || count !in 0..MAX_STEPS_VALUE) {
                skipped++
                return@forEachLine
            }
            val epochDay = date.toEpochDay()
            val updateTimeRaw = updateTimeIdx?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val current = output[epochDay]
            if (current == null ||
                updateTimeRaw > current.updateTimeRaw ||
                (updateTimeRaw == current.updateTimeRaw && count > current.stepsCount)
            ) {
                output[epochDay] = ParsedSamsungStepsDay(epochDay, count, updateTimeRaw)
            }
        }
        return skipped
    }

    internal fun mapSamsungSleepStage(raw: String): HealthSleepStageType = when (raw) {
        "40001" -> HealthSleepStageType.AWAKE
        "40002" -> HealthSleepStageType.LIGHT
        "40003" -> HealthSleepStageType.DEEP
        "40004" -> HealthSleepStageType.REM
        else -> HealthSleepStageType.UNKNOWN
    }

    internal fun parseTimeOffset(raw: String?, fallback: ZoneId): ZoneId {
        val cleaned = raw?.trim().orEmpty()
        val match = TIME_OFFSET_REGEX.matchEntire(cleaned) ?: return fallback
        val sign = if (match.groupValues[1] == "-") -1 else 1
        val hours = match.groupValues[2].toIntOrNull() ?: return fallback
        val minutes = match.groupValues[3].toIntOrNull() ?: return fallback
        if (hours > 18 || minutes > 59) return fallback
        return runCatching { ZoneOffset.ofHoursMinutes(sign * hours, sign * minutes) }
            .getOrDefault(fallback)
    }

    internal fun parseUtcTimestamp(raw: String?): java.time.Instant? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val normalized = cleaned.removeSuffix("Z")
        for (formatter in DATE_TIME_FORMATTERS) {
            try {
                return LocalDateTime.parse(normalized, formatter).toInstant(ZoneOffset.UTC)
            } catch (_: DateTimeParseException) {
            }
        }
        return null
    }

    internal fun parseLocalDatePrefix(raw: String?): LocalDate? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.length < 10) return null
        return runCatching { LocalDate.parse(cleaned.substring(0, 10)) }.getOrNull()
    }

    internal fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    fields += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        fields += current.toString()
        return fields
    }

    private fun requireColumn(indexByHeader: Map<String, Int>, fileName: String, name: String): Int =
        indexByHeader[name] ?: throw SamsungHealthParseException(
            "Arquivo $fileName inválido: coluna obrigatória '$name' ausente."
        )

    private fun requireAnyColumn(
        indexByHeader: Map<String, Int>,
        fileName: String,
        primary: String,
        fallback: String
    ): Int = indexByHeader[primary] ?: indexByHeader[fallback]
        ?: throw SamsungHealthParseException(
            "Arquivo $fileName inválido: coluna obrigatória '$primary' ausente."
        )

    private fun readLimitedBytes(
        input: InputStream,
        maxBytes: Long,
        compressedSizeHint: Long,
        entryName: String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw SamsungHealthParseException(
                    "CSV excede o limite de segurança permitido ($entryName)."
                )
            }
            if (compressedSizeHint > 0L && total.toDouble() / compressedSizeHint.toDouble() > MAX_COMPRESSION_RATIO) {
                throw SamsungHealthParseException(
                    "Possível Zip Bomb detectado (taxa de compressão excessiva em $entryName)."
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
