package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.PlanTransferExerciseDto
import com.gymslut.app.data.model.PlanTransferPayload
import com.gymslut.app.data.model.PlanTransferValidationException
import com.gymslut.app.data.model.PlanTransferWorkoutDto
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.model.normalizePtBrSearch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.Locale

data class PlanImportExerciseItem(
    val key: String,
    val sourceName: String,
    val sourceEquipmentName: String?,
    val sets: Int,
    val reps: Int?,
    val durationSeconds: Int?,
    val distanceKm: Double?,
    val restSeconds: Int?,
    val resolvedExercise: ExerciseWithEquipment?,
    val ignored: Boolean = false,
    val repsMin: Int? = null
) {
    val effectiveTrackingType: ExerciseTrackingType
        get() = resolvedExercise?.exercise?.trackingType ?: ExerciseTrackingType.WEIGHT_REPS

    val effectiveRestSeconds: Int
        get() = restSeconds ?: if (effectiveTrackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) 0 else 60

    val validationError: String?
        get() {
            if (ignored || resolvedExercise == null) return null
            return when (effectiveTrackingType) {
                ExerciseTrackingType.WEIGHT_REPS,
                ExerciseTrackingType.BODYWEIGHT_REPS ->
                    if ((reps ?: 0) < 1) "Informe repetições (>= 1) para ${resolvedExercise.exercise.name}." else null

                ExerciseTrackingType.DURATION ->
                    if ((durationSeconds ?: 0) < 1) {
                        "Informe durationSeconds (>= 1) para ${resolvedExercise.exercise.name}."
                    } else {
                        null
                    }

                ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                    if ((durationSeconds ?: 0) < 1) {
                        "Informe durationMinutes ou durationSeconds (>= 1) para ${resolvedExercise.exercise.name}."
                    } else {
                        null
                    }
            }
        }
}

data class PlanImportWorkoutPreview(
    val name: String,
    val exercises: List<PlanImportExerciseItem>
)

data class PlanImportPreview(
    val planName: String,
    val workouts: List<PlanImportWorkoutPreview>,
    val weeklySchedule: Map<Int, String?>
) {
    val unresolvedCount: Int
        get() = workouts.sumOf { w -> w.exercises.count { !it.ignored && it.resolvedExercise == null } }

    val typeErrorCount: Int
        get() = workouts.sumOf { w -> w.exercises.count { !it.ignored && it.validationError != null } }

    val firstTypeError: String?
        get() = workouts.asSequence()
            .flatMap { it.exercises.asSequence() }
            .filter { !it.ignored }
            .mapNotNull { it.validationError }
            .firstOrNull()

    val hasEmptyWorkout: Boolean
        get() = workouts.any { w -> w.exercises.none { !it.ignored && it.resolvedExercise != null } }

    val canConfirm: Boolean
        get() = planName.trim().isNotEmpty() &&
            workouts.isNotEmpty() &&
            unresolvedCount == 0 &&
            typeErrorCount == 0 &&
            !hasEmptyWorkout
}

object ExerciseCatalogMatcher {
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(value: String): String =
        value.normalizePtBrSearch().replace(whitespaceRegex, " ")

    fun match(
        dto: PlanTransferExerciseDto,
        catalog: List<ExerciseWithEquipment>
    ): ExerciseWithEquipment? {
        val normalizedName = normalize(dto.name)
        val rawEq = dto.equipmentName?.trim().orEmpty()
        if (rawEq.isNotEmpty()) {
            val normalizedEq = normalize(rawEq)
            return catalog.firstOrNull {
                normalize(it.exercise.name) == normalizedName &&
                    normalize(it.equipmentName) == normalizedEq
            }
        }
        val matches = catalog.filter { normalize(it.exercise.name) == normalizedName }
        return matches.singleOrNull()
    }
}

object PlanTransferManager {
    private val parserJson = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    @OptIn(ExperimentalSerializationApi::class)
    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    const val MAX_SETS = 50
    const val MAX_REPS = 1000
    const val MAX_REST_SECONDS = 3600
    const val MAX_DURATION_SECONDS = 86_400
    const val MAX_DURATION_MINUTES = 1440
    const val MAX_DISTANCE_KM = 1000.0
    const val MAX_IMPORT_BYTES = 1024 * 1024

    private val fencedBlockRegex = Regex("```(\\w*)\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    private val dayKeyMap = mapOf(
        "MON" to 1, "SEG" to 1, "1" to 1,
        "TUE" to 2, "TER" to 2, "2" to 2,
        "WED" to 3, "QUA" to 3, "3" to 3,
        "THU" to 4, "QUI" to 4, "4" to 4,
        "FRI" to 5, "SEX" to 5, "5" to 5,
        "SAT" to 6, "SAB" to 6, "6" to 6,
        "SUN" to 7, "DOM" to 7, "7" to 7
    )

    private val dayCodeByNumber = mapOf(
        1 to "MON",
        2 to "TUE",
        3 to "WED",
        4 to "THU",
        5 to "FRI",
        6 to "SAT",
        7 to "SUN"
    )

    fun extractJsonPayload(rawInput: String): String {
        if (rawInput.length > MAX_IMPORT_BYTES || rawInput.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            throw PlanTransferValidationException("O JSON informado excede o limite máximo de 1 MB.")
        }
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            throw PlanTransferValidationException("Cole um JSON válido ou selecione um arquivo .json.")
        }
        val fencedMatches = fencedBlockRegex.findAll(trimmed).toList()
        val prioritizedBlocks = fencedMatches.sortedByDescending {
            it.groupValues[1].trim().equals("json", ignoreCase = true)
        }
        for (match in prioritizedBlocks) {
            val inner = match.groupValues[2].trim()
            extractBalancedJsonObject(inner)?.let { return it }
        }
        extractBalancedJsonObject(trimmed)?.let { return it }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start != -1 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        throw PlanTransferValidationException("Nenhum objeto JSON encontrado no texto informado.")
    }

    private fun extractBalancedJsonObject(text: String): String? {
        var depth = 0
        var startIdx = -1
        var inString = false
        var escaped = false
        for (i in text.indices) {
            val c = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) startIdx = i
                    depth++
                } else if (c == '}') {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIdx != -1) {
                            return text.substring(startIdx, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    fun parseAndValidate(rawInput: String): ParsedPlanTransfer {
        val jsonText = extractJsonPayload(rawInput)
        val payload = try {
            parserJson.decodeFromString(PlanTransferPayload.serializer(), jsonText)
        } catch (e: SerializationException) {
            throw PlanTransferValidationException("JSON de plano inválido: ${e.message ?: "erro de sintaxe"}")
        } catch (e: IllegalArgumentException) {
            throw PlanTransferValidationException("JSON de plano inválido: ${e.message ?: "formato inválido"}")
        }

        if (payload.schemaVersion !in PlanTransferPayload.MIN_SUPPORTED_SCHEMA_VERSION..PlanTransferPayload.CURRENT_SCHEMA_VERSION) {
            throw PlanTransferValidationException(
                "Versão de schema não suportada: ${payload.schemaVersion}. Suportadas: 1..${PlanTransferPayload.CURRENT_SCHEMA_VERSION}."
            )
        }

        val cleanPlanName = payload.planName.trim()
        if (cleanPlanName.isEmpty()) {
            throw PlanTransferValidationException("O nome do plano (planName) não pode estar vazio.")
        }
        if (payload.workouts.isEmpty()) {
            throw PlanTransferValidationException("O plano deve conter ao menos 1 treino em \"workouts\".")
        }

        val workoutNamesByNormalized = mutableMapOf<String, String>()
        val cleanWorkouts = payload.workouts.map { workout ->
            val cleanWorkoutName = workout.name.trim()
            if (cleanWorkoutName.isEmpty()) {
                throw PlanTransferValidationException("Todo treino em \"workouts\" deve ter um nome válido.")
            }
            val normalizedWorkoutName = ExerciseCatalogMatcher.normalize(cleanWorkoutName)
            if (!workoutNamesByNormalized.containsKey(normalizedWorkoutName)) {
                workoutNamesByNormalized[normalizedWorkoutName] = cleanWorkoutName
            } else {
                throw PlanTransferValidationException("Há treinos com nome duplicado no plano: \"$cleanWorkoutName\".")
            }
            if (workout.exercises.isEmpty()) {
                throw PlanTransferValidationException("O treino \"$cleanWorkoutName\" deve conter ao menos 1 exercício.")
            }
            val cleanExercises = workout.exercises.map { ex ->
                val cleanExName = ex.name.trim()
                if (cleanExName.isEmpty()) {
                    throw PlanTransferValidationException("Exercício com nome vazio no treino \"$cleanWorkoutName\".")
                }
                if (ex.sets !in 1..MAX_SETS) {
                    throw PlanTransferValidationException("Séries inválidas em \"$cleanExName\" (1..$MAX_SETS).")
                }
                if (ex.reps != null && ex.reps !in 1..MAX_REPS) {
                    throw PlanTransferValidationException("Repetições inválidas em \"$cleanExName\" (1..$MAX_REPS).")
                }
                if (ex.repsMin != null && (ex.reps == null || ex.repsMin !in 1..ex.reps)) {
                    throw PlanTransferValidationException(
                        "Repetições mínimas inválidas em \"$cleanExName\" (1..reps)."
                    )
                }
                if (ex.durationSeconds != null && ex.durationSeconds !in 1..MAX_DURATION_SECONDS) {
                    throw PlanTransferValidationException("Duração em segundos inválida em \"$cleanExName\" (1..$MAX_DURATION_SECONDS).")
                }
                if (ex.durationMinutes != null && ex.durationMinutes !in 1..MAX_DURATION_MINUTES) {
                    throw PlanTransferValidationException("Duração em minutos inválida em \"$cleanExName\" (1..$MAX_DURATION_MINUTES).")
                }
                if (ex.durationSeconds != null && ex.durationMinutes != null && ex.durationSeconds.toLong() != ex.durationMinutes.toLong() * 60L) {
                    throw PlanTransferValidationException(
                        "\"$cleanExName\" possui durationSeconds (${ex.durationSeconds}) e durationMinutes (${ex.durationMinutes}) conflitantes."
                    )
                }
                if (ex.distanceKm != null && (!ex.distanceKm.isFinite() || ex.distanceKm < 0.0 || ex.distanceKm > MAX_DISTANCE_KM)) {
                    throw PlanTransferValidationException("Distância inválida em \"$cleanExName\" (0..$MAX_DISTANCE_KM km).")
                }
                if (ex.restSeconds != null && ex.restSeconds !in 0..MAX_REST_SECONDS) {
                    throw PlanTransferValidationException("Descanso inválido em \"$cleanExName\" (0..$MAX_REST_SECONDS s).")
                }
                if (ex.reps == null && ex.durationSeconds == null && ex.durationMinutes == null) {
                    throw PlanTransferValidationException(
                        "Informe reps, durationSeconds ou durationMinutes em \"$cleanExName\"."
                    )
                }
                ex.copy(name = cleanExName, equipmentName = ex.equipmentName?.trim()?.takeIf { it.isNotEmpty() })
            }
            workout.copy(name = cleanWorkoutName, exercises = cleanExercises)
        }

        val resolvedSchedule = (1..7).associateWith { null as String? }.toMutableMap()
        val seenDays = mutableSetOf<Int>()
        payload.weeklySchedule.forEach { (rawKey, rawWorkoutName) ->
            val normalizedKey = ExerciseCatalogMatcher.normalize(rawKey).uppercase(Locale.ROOT)
            val dayOfWeek = dayKeyMap[normalizedKey]
                ?: throw PlanTransferValidationException(
                    "Dia inválido em weeklySchedule: \"$rawKey\". Use MON..SUN, SEG..DOM ou 1..7."
                )
            if (!seenDays.add(dayOfWeek)) {
                throw PlanTransferValidationException("Dia duplicado em weeklySchedule: \"$rawKey\".")
            }
            val cleanTarget = rawWorkoutName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanTarget != null) {
                val matchedWorkout = workoutNamesByNormalized[ExerciseCatalogMatcher.normalize(cleanTarget)]
                    ?: throw PlanTransferValidationException(
                        "weeklySchedule aponta para treino inexistente: \"$cleanTarget\"."
                    )
                resolvedSchedule[dayOfWeek] = matchedWorkout
            }
        }

        return ParsedPlanTransfer(
            payload = payload.copy(planName = cleanPlanName, workouts = cleanWorkouts),
            normalizedSchedule = resolvedSchedule
        )
    }

    fun buildPreview(
        parsed: ParsedPlanTransfer,
        catalog: List<ExerciseWithEquipment>
    ): PlanImportPreview {
        val workouts = parsed.payload.workouts.mapIndexed { wIdx, workout ->
            PlanImportWorkoutPreview(
                name = workout.name,
                exercises = workout.exercises.mapIndexed { eIdx, ex ->
                    val rawDuration = ex.durationSeconds ?: ex.durationMinutes?.let {
                        (it.toLong() * 60L).coerceAtMost(MAX_DURATION_SECONDS.toLong()).toInt()
                    }
                    val resolved = ExerciseCatalogMatcher.match(ex, catalog)
                    val isV1Compat = parsed.payload.schemaVersion == 1 && resolved != null
                    val effectiveType = resolved?.exercise?.trackingType ?: ExerciseTrackingType.WEIGHT_REPS
                    val effectiveDuration = when {
                        rawDuration != null -> rawDuration
                        isV1Compat && effectiveType == ExerciseTrackingType.DURATION -> 45
                        isV1Compat && effectiveType == ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 1200
                        else -> null
                    }
                    val effectiveReps = when {
                        isV1Compat && (effectiveType == ExerciseTrackingType.DURATION || effectiveType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) -> 1
                        else -> ex.reps
                    }
                    val effectiveRest = when {
                        ex.restSeconds != null -> ex.restSeconds
                        isV1Compat && effectiveType == ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 0
                        else -> null
                    }
                    PlanImportExerciseItem(
                        key = "$wIdx-$eIdx",
                        sourceName = ex.name,
                        sourceEquipmentName = ex.equipmentName,
                        sets = ex.sets,
                        reps = effectiveReps,
                        repsMin = ex.repsMin,
                        durationSeconds = effectiveDuration,
                        distanceKm = ex.distanceKm,
                        restSeconds = effectiveRest,
                        resolvedExercise = resolved
                    )
                }
            )
        }
        return PlanImportPreview(
            planName = parsed.payload.planName,
            workouts = workouts,
            weeklySchedule = parsed.normalizedSchedule
        )
    }

    fun exportToJson(
        planName: String,
        templates: List<WorkoutTemplateEntity>,
        exercisesByTemplate: Map<Long, List<WorkoutExerciseDetail>>,
        schedule: List<WeeklyScheduleEntity>
    ): String {
        val templateNameById = templates.associate { it.id to it.name }
        val workoutsDto = templates.sortedBy { it.orderIndex }.map { tpl ->
            val details = exercisesByTemplate[tpl.id].orEmpty().sortedBy { it.orderIndex }
            PlanTransferWorkoutDto(
                name = tpl.name,
                exercises = details.map { detail ->
                    when (detail.trackingType) {
                        ExerciseTrackingType.WEIGHT_REPS,
                        ExerciseTrackingType.BODYWEIGHT_REPS -> PlanTransferExerciseDto(
                            name = detail.exerciseName,
                            equipmentName = detail.equipmentName,
                            sets = detail.targetSets,
                            reps = detail.targetReps,
                            restSeconds = detail.restSeconds,
                            repsMin = detail.targetRepsMin
                        )

                        ExerciseTrackingType.DURATION -> PlanTransferExerciseDto(
                            name = detail.exerciseName,
                            equipmentName = detail.equipmentName,
                            sets = detail.targetSets,
                            durationSeconds = detail.targetDurationSeconds ?: 45,
                            restSeconds = detail.restSeconds
                        )

                        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                            val secs = detail.targetDurationSeconds ?: 1200
                            val useMinutes = secs % 60 == 0
                            PlanTransferExerciseDto(
                                name = detail.exerciseName,
                                equipmentName = detail.equipmentName,
                                sets = detail.targetSets,
                                durationSeconds = if (useMinutes) null else secs,
                                durationMinutes = if (useMinutes) secs / 60 else null,
                                distanceKm = detail.targetDistanceKm,
                                restSeconds = detail.restSeconds
                            )
                        }
                    }
                }
            )
        }
        val scheduleDto = schedule
            .sortedBy { it.dayOfWeek }
            .mapNotNull { entry ->
                val dayCode = dayCodeByNumber[entry.dayOfWeek] ?: return@mapNotNull null
                val tplName = entry.workoutTemplateId?.let { templateNameById[it] } ?: return@mapNotNull null
                dayCode to tplName
            }
            .toMap()

        val payload = PlanTransferPayload(
            schemaVersion = PlanTransferPayload.CURRENT_SCHEMA_VERSION,
            planName = planName,
            workouts = workoutsDto,
            weeklySchedule = scheduleDto
        )
        return exportJson.encodeToString(PlanTransferPayload.serializer(), payload)
    }

    fun suggestExportFileName(planName: String): String {
        val slug = ExerciseCatalogMatcher.normalize(planName)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "treino" }
        return "gym-slut-plano-$slug.json"
    }
}

data class ParsedPlanTransfer(
    val payload: PlanTransferPayload,
    val normalizedSchedule: Map<Int, String?>
)

object PlanAiPromptBuilder {
    fun buildPrompt(catalog: List<ExerciseWithEquipment>): String =
        buildPrompt(
            catalog = catalog,
            activePlan = null,
            historySummary = null,
            includeLoadAndSignals = true
        )

    fun buildPrompt(
        catalog: List<ExerciseWithEquipment>,
        activePlan: com.gymslut.app.core.workout.ActivePlanAiContext?,
        historySummary: com.gymslut.app.core.workout.WorkoutHistoryAiSummary?,
        includeLoadAndSignals: Boolean
    ): String {
        val grouped = catalog.groupBy { it.exercise.primaryMuscle }
        return buildString {
            appendLine("Você é um treinador especialista em musculação e condicionamento. Monte um plano de treino completo para o aplicativo Gym Slut.")
            appendLine()
            appendLine("REGRAS DO FORMATO DE RESPOSTA:")
            appendLine("1. Responda com um bloco ```json ... ``` válido seguindo exatamente o schema v2 abaixo.")
            appendLine("2. Use APENAS nomes de exercícios e aparelhos da lista do meu catálogo abaixo (para o app vincular automaticamente).")
            appendLine("3. Respeite o tipo de cada exercício: exercícios padrão e [peso corporal] usam `sets` e `reps`; exercícios [tempo] usam `sets` e `durationSeconds`; exercícios [cardio] usam `durationMinutes` (inteiro >= 1, ou `durationSeconds`), `distanceKm` opcional e `restSeconds: 0`.")
            appendLine("4. Em weeklySchedule, use as chaves MON, TUE, WED, THU, FRI, SAT, SUN (omita ou use null para dias de descanso).")
            appendLine()
            appendLine("SCHEMA JSON v2 (EXEMPLO MISTO):")
            appendLine("```json")
            appendLine("""{""")
            appendLine("""  "schemaVersion": 2,""")
            appendLine("""  "planName": "Treino Misto — Musculação, Peso Corporal e Cardio",""")
            appendLine("""  "workouts": [""")
            appendLine("""    {""")
            appendLine("""      "name": "Treino A — Completo",""")
            appendLine("""      "exercises": [""")
            appendLine("""        { "name": "Supino Máquina", "equipmentName": "Supino Máquina", "sets": 3, "reps": 10, "restSeconds": 60 },""")
            appendLine("""        { "name": "Flexão de Braço", "equipmentName": "Peso Corporal", "sets": 3, "reps": 15, "restSeconds": 60 },""")
            appendLine("""        { "name": "Prancha Isométrica", "equipmentName": "Peso Corporal", "sets": 3, "durationSeconds": 45, "restSeconds": 45 },""")
            appendLine("""        { "name": "Caminhada / Trote na Esteira", "equipmentName": "Esteira", "sets": 1, "durationMinutes": 20, "distanceKm": 2.5, "restSeconds": 0 }""")
            appendLine("""      ]""")
            appendLine("""    }""")
            appendLine("""  ],""")
            appendLine("""  "weeklySchedule": { "MON": "Treino A — Completo" }""")
            appendLine("""}""")
            appendLine("```")
            if (activePlan != null) {
                appendLine()
                appendActivePlanSection(activePlan)
            }
            if (historySummary != null) {
                appendLine()
                appendHistorySummarySection(historySummary, includeLoadAndSignals)
            }
            appendLine()
            appendLine("MEU CATÁLOGO ATUAL DE EXERCÍCIOS:")
            if (catalog.isEmpty()) {
                appendLine("- (Catálogo vazio)")
            } else {
                MuscleGroup.entries.forEach { muscle ->
                    val items = grouped[muscle].orEmpty()
                    if (items.isNotEmpty()) {
                        appendLine("### ${muscle.labelPtBr}")
                        items.sortedBy { it.exercise.name }.forEach { item ->
                            val typeTag = when (item.exercise.trackingType) {
                                ExerciseTrackingType.WEIGHT_REPS -> ""
                                ExerciseTrackingType.BODYWEIGHT_REPS -> " [peso corporal]"
                                ExerciseTrackingType.DURATION -> " [tempo: use durationSeconds]"
                                ExerciseTrackingType.CARDIO_TIME_DISTANCE -> " [cardio: use durationMinutes e distanceKm opcional]"
                            }
                            appendLine("- ${item.exercise.name} (${item.equipmentName})$typeTag")
                        }
                    }
                }
            }
            appendLine()
            appendLine("MEU PERFIL (preencha antes de enviar):")
            appendLine("- Objetivo: [Hipertrofia / Força / Emagrecimento / Condicionamento]")
            appendLine("- Nível: [Iniciante / Intermediário / Avançado]")
            appendLine("- Dias disponíveis na semana: [ex.: 3, 4 ou 5 dias]")
            appendLine("- Limitações ou observações: [opcional]")
        }.trimEnd()
    }

    private fun StringBuilder.appendActivePlanSection(
        activePlan: com.gymslut.app.core.workout.ActivePlanAiContext
    ) {
        val dayLabels = mapOf(
            1 to "MON",
            2 to "TUE",
            3 to "WED",
            4 to "THU",
            5 to "FRI",
            6 to "SAT",
            7 to "SUN"
        )
        appendLine("PLANO ATIVO ATUAL (PRESCRITO):")
        appendLine("- Nome: ${activePlan.planName}")
        if (activePlan.weeklyScheduleByDay.isEmpty()) {
            appendLine("- Cronograma semanal: não definido")
        } else {
            val scheduleText = activePlan.weeklyScheduleByDay.entries
                .sortedBy { it.key }
                .mapNotNull { (day, name) -> dayLabels[day]?.let { "$it: $name" } }
                .joinToString(" | ")
            appendLine("- Cronograma semanal: $scheduleText")
        }
        activePlan.workouts.forEach { workout ->
            appendLine("### ${workout.name}")
            if (workout.exercises.isEmpty()) {
                appendLine("- (Sem exercícios)")
            } else {
                workout.exercises.forEach { detail ->
                    val target = formatPrescribedDetail(detail)
                    appendLine("- ${detail.exerciseName} (${detail.equipmentName}): $target")
                }
            }
        }
    }

    private fun StringBuilder.appendHistorySummarySection(
        summary: com.gymslut.app.core.workout.WorkoutHistoryAiSummary,
        includeLoadAndSignals: Boolean
    ) {
        appendLine("HISTÓRICO RECENTE EXECUTADO (RESUMO FACTUAL):")
        appendLine("- Período: ${formatShortDate(summary.fromDate)} a ${formatShortDate(summary.toDate)} (${summary.windowDays} dias)")
        appendLine()
        appendLine("NOTA DE LEITURA E LIMITAÇÕES:")
        appendLine("- Apenas séries concluídas marcadas como WORKING entram nos volumes, faixas e descansos; séries WARMUP são contadas separadamente.")
        appendLine("- Séries musculares diretas (músculo primário) e indiretas (músculo secundário) aparecem separadas — não some automaticamente como 1:1 sem considerar seu critério.")
        appendLine("- Faixas (mín–máx) e medianas são exibidas no lugar de médias simples para preservar a variação entre sessões.")
        appendLine("- Equivalentes por semana usam o total da janela dividido por ${formatDecimal1(summary.windowDays / 7.0)} semanas (consulte também o total bruto e as semanas ativas).")
        if (!includeLoadAndSignals) {
            appendLine("- Cargas, RIR e sinais de desconforto foram omitidos por escolha do usuário.")
        }
        summary.dataQualityNotes.forEach { note ->
            appendLine("- $note")
        }
        appendLine()
        appendLine("Visão geral da janela:")
        appendLine("- Sessões concluídas: ${summary.totalSessions} (em ${summary.activeWeeks} semana(s) civil(is) ativa(s))")
        val durationText = if (summary.minDurationMinutes == summary.maxDurationMinutes) {
            "${summary.medianDurationMinutes} min"
        } else {
            "mediana ${summary.medianDurationMinutes} min (faixa ${summary.minDurationMinutes}–${summary.maxDurationMinutes} min)"
        }
        appendLine("- Duração das sessões: $durationText")
        appendLine("- Séries concluídas: ${summary.workingSetsTotal} de trabalho (WORKING) | ${summary.warmupSetsTotal} de aquecimento (WARMUP)")
        if (summary.readinessCounts.isNotEmpty()) {
            val readinessText = com.gymslut.app.data.local.entity.SessionReadiness.entries
                .mapNotNull { r -> summary.readinessCounts[r]?.let { "${r.labelPtBr}: $it" } }
                .joinToString(", ")
            appendLine("- Prontidão informada: $readinessText (não informada em ${summary.sessionsWithoutReadiness})")
        } else {
            appendLine("- Prontidão informada: não registrada neste período")
        }
        if (summary.recentTimeline.isNotEmpty()) {
            val timeline = summary.recentTimeline.joinToString(" • ") { item ->
                val readinessSuffix = item.readiness?.let { ", prontidão ${it.labelPtBr}" }.orEmpty()
                "${formatShortDate(item.date)} ${item.workoutName} (${item.durationMinutes} min, ${item.workingSetCount} séries$readinessSuffix)"
            }
            appendLine("- Últimas ${summary.recentTimeline.size} sessões (mais recente primeiro): $timeline")
        }
        appendLine()
        appendLine("Volume por grupo muscular (séries WORKING na janela de ${summary.windowDays} dias):")
        if (summary.muscleDistribution.isEmpty()) {
            appendLine("- (Sem séries vinculadas ao catálogo atual)")
        } else {
            summary.muscleDistribution.forEach { row ->
                appendLine(
                    "- ${row.muscle.labelPtBr}: ${row.directSets} diretas (${formatDecimal1(row.directSetsPerWeek)}/sem) | " +
                        "${row.indirectSets} indiretas (${formatDecimal1(row.indirectSetsPerWeek)}/sem)"
                )
            }
        }
        appendLine()
        appendLine("Resumo por exercício:")
        summary.exercises.forEach { row ->
            appendLine("- ${formatExerciseHistoryRow(row, includeLoadAndSignals)}")
        }
        if (summary.omittedExerciseCount > 0) {
            appendLine("- (+${summary.omittedExerciseCount} exercício(s) adicional(is) omitido(s) por limite de compactação)")
        }
    }

    private fun formatPrescribedDetail(detail: WorkoutExerciseDetail): String {
        val parts = mutableListOf<String>()
        when (detail.trackingType) {
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val repText = detail.targetRepsMin?.takeIf { it in 1 until detail.targetReps }
                    ?.let { "${it}–${detail.targetReps} reps" }
                    ?: "${detail.targetReps} reps"
                parts += "${detail.targetSets}x $repText"
            }

            ExerciseTrackingType.DURATION -> {
                val secs = detail.targetDurationSeconds ?: 0
                parts += "${detail.targetSets}x ${formatDuration(secs)}"
            }

            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                val secs = detail.targetDurationSeconds ?: 0
                parts += "${detail.targetSets}x ${formatDuration(secs)}"
                detail.targetDistanceKm?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                    parts += "${formatNumber(it)} km"
                }
            }
        }
        parts += "descanso ${detail.restSeconds}s"
        return parts.joinToString(", ")
    }

    private fun formatExerciseHistoryRow(
        row: com.gymslut.app.core.workout.ExerciseHistoryAiRow,
        includeLoadAndSignals: Boolean
    ): String {
        val parts = mutableListOf<String>()
        val setsRange = formatIntRange(row.setsPerSessionMin, row.setsPerSessionMax)
        parts += "${row.sessionCount} sessão(ões)"
        parts += "$setsRange séries WORKING/sessão (total ${row.totalWorkingSets})"
        if (row.warmupSetsCount > 0) {
            parts += "${row.warmupSetsCount} WARMUP"
        }
        when (row.trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                if (row.repsMin != null && row.repsMax != null) {
                    parts += "reps ${formatIntRange(row.repsMin, row.repsMax)}"
                }
                if (includeLoadAndSignals && row.latestWeightKg != null && row.weightMinKg != null && row.weightMaxKg != null) {
                    val range = formatDoubleRange(row.weightMinKg, row.weightMaxKg)
                    parts += "carga última ${formatNumber(row.latestWeightKg)} kg (faixa $range kg)"
                }
            }

            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                if (row.repsMin != null && row.repsMax != null) {
                    parts += "reps ${formatIntRange(row.repsMin, row.repsMax)}"
                }
                parts += "peso corporal"
            }

            ExerciseTrackingType.DURATION -> {
                if (row.durationMinSeconds != null && row.durationMaxSeconds != null) {
                    parts += "duração ${formatDurationRange(row.durationMinSeconds, row.durationMaxSeconds)}"
                }
            }

            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                if (row.durationMinSeconds != null && row.durationMaxSeconds != null) {
                    parts += "duração ${formatDurationRange(row.durationMinSeconds, row.durationMaxSeconds)}"
                }
                if (row.distanceMinKm != null && row.distanceMaxKm != null) {
                    parts += "distância ${formatDoubleRange(row.distanceMinKm, row.distanceMaxKm)} km"
                }
            }
        }
        row.restMedianSeconds?.let {
            parts += "descanso mediano ${it}s"
        }
        if (includeLoadAndSignals) {
            if (row.rirMin != null && row.rirMax != null) {
                parts += "RIR ${formatIntRange(row.rirMin, row.rirMax)} (${row.setsWithRirCount}/${row.totalWorkingSets} séries)"
            }
            if (row.discomfortSessionCount > 0) {
                val datePart = row.lastDiscomfortDate?.let { ", último em ${formatShortDate(it)}" }.orEmpty()
                parts += "desconforto em ${row.discomfortSessionCount} sessão(ões)$datePart"
            }
        }
        return "${row.exerciseName} (${row.equipmentName}): ${parts.joinToString(" | ")}"
    }

    private fun formatShortDate(date: java.time.LocalDate): String =
        String.format(Locale.ROOT, "%02d/%02d", date.dayOfMonth, date.monthValue)

    private fun formatIntRange(min: Int, max: Int): String =
        if (min == max) min.toString() else "$min–$max"

    private fun formatDoubleRange(min: Double, max: Double): String {
        val minText = formatNumber(min)
        val maxText = formatNumber(max)
        return if (minText == maxText) minText else "$minText–$maxText"
    }

    private fun formatDurationRange(minSeconds: Int, maxSeconds: Int): String =
        if (minSeconds == maxSeconds) formatDuration(minSeconds) else "${formatDuration(minSeconds)}–${formatDuration(maxSeconds)}"

    private fun formatDuration(seconds: Int): String =
        if (seconds >= 60 && seconds % 60 == 0) "${seconds / 60} min" else "${seconds}s"

    private fun formatNumber(value: Double): String =
        java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    private fun formatDecimal1(value: Double): String =
        java.math.BigDecimal.valueOf(value)
            .setScale(1, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
}
