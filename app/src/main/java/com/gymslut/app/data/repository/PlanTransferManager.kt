package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.PlanTransferExerciseDto
import com.gymslut.app.data.model.PlanTransferPayload
import com.gymslut.app.data.model.PlanTransferValidationException
import com.gymslut.app.data.model.PlanTransferWorkoutDto
import com.gymslut.app.data.model.WorkoutExerciseDetail
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.text.Normalizer
import java.util.Locale

data class PlanImportExerciseItem(
    val key: String,
    val sourceName: String,
    val sourceEquipmentName: String?,
    val sets: Int,
    val reps: Int,
    val restSeconds: Int,
    val resolvedExercise: ExerciseWithEquipment?,
    val ignored: Boolean = false
)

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

    val hasEmptyWorkout: Boolean
        get() = workouts.any { w -> w.exercises.none { !it.ignored && it.resolvedExercise != null } }

    val canConfirm: Boolean
        get() = planName.trim().isNotEmpty() &&
            workouts.isNotEmpty() &&
            unresolvedCount == 0 &&
            !hasEmptyWorkout
}

object ExerciseCatalogMatcher {
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
        return combiningMarksRegex.replace(decomposed, "")
            .replace(whitespaceRegex, " ")
            .lowercase(Locale.ROOT)
    }

    fun match(
        dto: PlanTransferExerciseDto,
        catalog: List<ExerciseWithEquipment>
    ): ExerciseWithEquipment? {
        val normalizedName = normalize(dto.name)
        val rawEq = dto.equipmentName?.trim().orEmpty()
        if (rawEq.isNotEmpty()) {
            val normalizedEq = normalize(rawEq)
            val exactPair = catalog.firstOrNull {
                normalize(it.exercise.name) == normalizedName &&
                    normalize(it.equipmentName) == normalizedEq
            }
            if (exactPair != null) return exactPair
        }
        return catalog.firstOrNull { normalize(it.exercise.name) == normalizedName }
    }
}

object PlanTransferManager {
    private val parserJson = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    private val fencedBlockRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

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
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            throw PlanTransferValidationException("Cole um JSON válido ou selecione um arquivo .json.")
        }
        val fencedMatch = fencedBlockRegex.find(trimmed)
        if (fencedMatch != null) {
            val inner = fencedMatch.groupValues[1].trim()
            if (inner.startsWith("{") && inner.endsWith("}")) {
                return inner
            }
            val start = inner.indexOf('{')
            val end = inner.lastIndexOf('}')
            if (start != -1 && end > start) {
                return inner.substring(start, end + 1)
            }
        }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start != -1 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        throw PlanTransferValidationException("Nenhum objeto JSON encontrado no texto informado.")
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

        if (payload.schemaVersion != PlanTransferPayload.CURRENT_SCHEMA_VERSION) {
            throw PlanTransferValidationException(
                "Versão de schema não suportada: ${payload.schemaVersion}. Esperado: ${PlanTransferPayload.CURRENT_SCHEMA_VERSION}."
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
                if (ex.sets < 1) {
                    throw PlanTransferValidationException("Séries inválidas em \"$cleanExName\" (mínimo 1).")
                }
                if (ex.reps < 1) {
                    throw PlanTransferValidationException("Repetições inválidas em \"$cleanExName\" (mínimo 1).")
                }
                if (ex.restSeconds < 0) {
                    throw PlanTransferValidationException("Descanso negativo não é permitido em \"$cleanExName\".")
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
                    PlanImportExerciseItem(
                        key = "$wIdx-$eIdx",
                        sourceName = ex.name,
                        sourceEquipmentName = ex.equipmentName,
                        sets = ex.sets,
                        reps = ex.reps,
                        restSeconds = ex.restSeconds,
                        resolvedExercise = ExerciseCatalogMatcher.match(ex, catalog)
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
                    PlanTransferExerciseDto(
                        name = detail.exerciseName,
                        equipmentName = detail.equipmentName,
                        sets = detail.targetSets,
                        reps = detail.targetReps,
                        restSeconds = detail.restSeconds
                    )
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
    fun buildPrompt(catalog: List<ExerciseWithEquipment>): String {
        val grouped = catalog.groupBy { it.exercise.primaryMuscle }
        return buildString {
            appendLine("Você é um treinador especialista em musculação. Monte um plano de treino completo para o aplicativo Gym Slut.")
            appendLine()
            appendLine("REGRAS DO FORMATO DE RESPOSTA:")
            appendLine("1. Responda com um bloco ```json ... ``` válido seguindo exatamente o schema v1 abaixo.")
            appendLine("2. Use APENAS nomes de exercícios e aparelhos da lista do meu catálogo abaixo (para o app vincular automaticamente).")
            appendLine("3. Em weeklySchedule, use as chaves MON, TUE, WED, THU, FRI, SAT, SUN (omita ou use null para dias de descanso).")
            appendLine()
            appendLine("SCHEMA JSON v1 (EXEMPLO MÍNIMO):")
            appendLine("```json")
            appendLine("""{""")
            appendLine("""  "schemaVersion": 1,""")
            appendLine("""  "planName": "ABC Iniciante — Hipertrofia",""")
            appendLine("""  "workouts": [""")
            appendLine("""    {""")
            appendLine("""      "name": "Treino A — Peito e Tríceps",""")
            appendLine("""      "exercises": [""")
            appendLine("""        { "name": "Supino Máquina", "equipmentName": "Supino Máquina", "sets": 3, "reps": 12, "restSeconds": 60 }""")
            appendLine("""      ]""")
            appendLine("""    }""")
            appendLine("""  ],""")
            appendLine("""  "weeklySchedule": { "MON": "Treino A — Peito e Tríceps" }""")
            appendLine("""}""")
            appendLine("```")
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
                            appendLine("- ${item.exercise.name} (${item.equipmentName})")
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
}
