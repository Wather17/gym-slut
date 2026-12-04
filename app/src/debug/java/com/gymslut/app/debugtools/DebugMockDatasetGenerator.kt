package com.gymslut.app.debugtools

import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.dao.DatabaseBackupSnapshot
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Gera snapshots completos e determinísticos do Room para testes manuais e automatizados em Debug.
 * Todos os datasets respeitam integralmente as chaves estrangeiras e regras de `RoomBackupRepository.validateJson`.
 */
@Singleton
class DebugMockDatasetGenerator @Inject constructor() {

    fun generate(preset: DebugMockPreset, referenceDate: LocalDate): DatabaseBackupSnapshot {
        val (equipment, exercises) = buildSeedCatalog()
        val equipmentById = equipment.associateBy { it.id }

        if (preset == DebugMockPreset.EMPTY_FRESH) {
            return DatabaseBackupSnapshot(
                equipment = equipment,
                exercises = exercises,
                plans = emptyList(),
                templates = emptyList(),
                workoutExercises = emptyList(),
                weeklySchedule = emptyList(),
                sessions = emptyList(),
                sessionSets = emptyList(),
                bodyWeights = emptyList()
            )
        }

        val random = Random(SEED)
        val referenceEpochMs = referenceDate.atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        val plans = mutableListOf<TrainingPlanEntity>()
        val templates = mutableListOf<WorkoutTemplateEntity>()
        val workoutExercises = mutableListOf<WorkoutExerciseEntity>()
        val schedules = mutableListOf<WeeklyScheduleEntity>()
        val sessions = mutableListOf<WorkoutSessionEntity>()
        val sessionSets = mutableListOf<SessionSetEntity>()

        var nextTemplateId = 1L
        var nextWorkoutExerciseId = 1L
        var nextSessionId = 1L
        var nextSetId = 1L

        fun findExercise(name: String): ExerciseEntity =
            requireNotNull(exercises.firstOrNull { it.name.equals(name, ignoreCase = true) }) {
                "Exercício seed não encontrado: $name"
            }

        // Plano 1 (Ativo): ABC Hipertrofia
        val planAbcId = 1L
        plans += TrainingPlanEntity(
            id = planAbcId,
            name = if (preset == DebugMockPreset.ONE_YEAR_STRESS) {
                "ABC Hipertrofia — Periodização Completa Força & Volume"
            } else {
                "ABC Hipertrofia"
            },
            isActive = true,
            createdAtEpochMs = referenceDate.minusDays(365).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )

        val templateAId = nextTemplateId++
        val templateBId = nextTemplateId++
        val templateCId = nextTemplateId++
        templates += WorkoutTemplateEntity(templateAId, planAbcId, "Treino A — Peito e Tríceps", 0)
        templates += WorkoutTemplateEntity(templateBId, planAbcId, "Treino B — Costas e Bíceps", 1)
        templates += WorkoutTemplateEntity(templateCId, planAbcId, "Treino C — Pernas e Ombros", 2)

        val planAExercises = listOf(
            PrescriptionSpec(findExercise("Supino Reto com Barra"), 4, 8, 90, 60.0),
            PrescriptionSpec(findExercise("Supino Inclinado com Halteres"), 3, 10, 75, 24.0),
            PrescriptionSpec(findExercise("Crucifixo no Cross Over"), 3, 12, 60, 17.5),
            PrescriptionSpec(findExercise("Tríceps Corda na Polia"), 3, 12, 60, 25.0)
        )
        val planBExercises = listOf(
            PrescriptionSpec(findExercise("Puxada Frontal Aberta"), 4, 10, 90, 45.0),
            PrescriptionSpec(findExercise("Remada Baixa Sentada"), 3, 10, 75, 50.0),
            PrescriptionSpec(findExercise("Remada Unilateral (Serrote)"), 3, 10, 60, 22.0),
            PrescriptionSpec(findExercise("Rosca Direta com Barra W"), 3, 12, 60, 26.0)
        )
        val planCExercises = listOf(
            PrescriptionSpec(findExercise("Leg Press 45°"), 4, 10, 120, 120.0),
            PrescriptionSpec(findExercise("Cadeira Extensora"), 3, 12, 60, 45.0),
            PrescriptionSpec(findExercise("Mesa Flexora"), 3, 12, 60, 35.0),
            PrescriptionSpec(findExercise("Elevação Lateral com Halteres"), 3, 15, 45, 10.0)
        )

        val exercisesByTemplate = mapOf(
            templateAId to planAExercises,
            templateBId to planBExercises,
            templateCId to planCExercises
        )

        exercisesByTemplate.forEach { (tplId, specs) ->
            specs.forEachIndexed { orderIdx, spec ->
                workoutExercises += WorkoutExerciseEntity(
                    id = nextWorkoutExerciseId++,
                    workoutTemplateId = tplId,
                    exerciseId = spec.exercise.id,
                    orderIndex = orderIdx,
                    targetSets = spec.sets,
                    targetReps = spec.reps,
                    restSeconds = spec.restSeconds
                )
            }
        }

        // Cronograma semanal do plano ABC (Qua e Dom descanso)
        val abcSchedule = mapOf(
            1 to templateAId,
            2 to templateBId,
            3 to null,
            4 to templateCId,
            5 to templateAId,
            6 to templateBId,
            7 to null
        )
        abcSchedule.forEach { (day, tplId) ->
            schedules += WeeklyScheduleEntity(planAbcId, day, tplId)
        }

        // Planos adicionais inativos para testar múltiplos planos
        val planUpperLowerId = 2L
        plans += TrainingPlanEntity(
            id = planUpperLowerId,
            name = "Upper / Lower Força",
            isActive = false,
            createdAtEpochMs = referenceDate.minusDays(200).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        val upperId = nextTemplateId++
        val lowerId = nextTemplateId++
        templates += WorkoutTemplateEntity(upperId, planUpperLowerId, "Upper — Superiores", 0)
        templates += WorkoutTemplateEntity(lowerId, planUpperLowerId, "Lower — Inferiores", 1)
        listOf(planAExercises[0], planBExercises[0]).forEachIndexed { idx, spec ->
            workoutExercises += WorkoutExerciseEntity(
                id = nextWorkoutExerciseId++,
                workoutTemplateId = upperId,
                exerciseId = spec.exercise.id,
                orderIndex = idx,
                targetSets = 4,
                targetReps = 6,
                restSeconds = 120
            )
        }
        listOf(planCExercises[0], planCExercises[2]).forEachIndexed { idx, spec ->
            workoutExercises += WorkoutExerciseEntity(
                id = nextWorkoutExerciseId++,
                workoutTemplateId = lowerId,
                exerciseId = spec.exercise.id,
                orderIndex = idx,
                targetSets = 4,
                targetReps = 8,
                restSeconds = 120
            )
        }
        (1..7).forEach { day ->
            val tpl = when (day) {
                1, 4 -> upperId
                2, 5 -> lowerId
                else -> null
            }
            schedules += WeeklyScheduleEntity(planUpperLowerId, day, tpl)
        }

        if (preset == DebugMockPreset.THREE_MONTHS_HISTORY || preset == DebugMockPreset.ONE_YEAR_STRESS) {
            val planFullBodyId = 3L
            plans += TrainingPlanEntity(
                id = planFullBodyId,
                name = "Full Body 3x",
                isActive = false,
                createdAtEpochMs = referenceDate.minusDays(120).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            )
            val fbId = nextTemplateId++
            templates += WorkoutTemplateEntity(fbId, planFullBodyId, "Full Body A", 0)
            listOf(planAExercises[0], planBExercises[0], planCExercises[0]).forEachIndexed { idx, spec ->
                workoutExercises += WorkoutExerciseEntity(
                    id = nextWorkoutExerciseId++,
                    workoutTemplateId = fbId,
                    exerciseId = spec.exercise.id,
                    orderIndex = idx,
                    targetSets = 3,
                    targetReps = 10,
                    restSeconds = 90
                )
            }
            (1..7).forEach { day ->
                schedules += WeeklyScheduleEntity(planFullBodyId, day, if (day in listOf(1, 3, 5)) fbId else null)
            }
        }

        if (preset == DebugMockPreset.ONE_YEAR_STRESS) {
            val planStressId = 4L
            plans += TrainingPlanEntity(
                id = planStressId,
                name = "Especialização Posterior e Ombros — Ciclo Avançado de 16 Semanas",
                isActive = false,
                createdAtEpochMs = referenceDate.minusDays(90).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            )
            val stressTplId = nextTemplateId++
            templates += WorkoutTemplateEntity(stressTplId, planStressId, "Treino Especializado Ombros e Posterior", 0)
            workoutExercises += WorkoutExerciseEntity(
                id = nextWorkoutExerciseId++,
                workoutTemplateId = stressTplId,
                exerciseId = planCExercises[3].exercise.id,
                orderIndex = 0,
                targetSets = 5,
                targetReps = 15,
                restSeconds = 45
            )
            (1..7).forEach { day ->
                schedules += WeeklyScheduleEntity(planStressId, day, if (day == 6) stressTplId else null)
            }
        }

        val orderedTemplates = listOf(
            templateAId to "Treino A — Peito e Tríceps",
            templateBId to "Treino B — Costas e Bíceps",
            templateCId to "Treino C — Pernas e Ombros"
        )

        val completedSessionsCount = when (preset) {
            DebugMockPreset.THREE_MONTHS_HISTORY -> 36
            DebugMockPreset.ONE_YEAR_STRESS -> 180
            DebugMockPreset.IN_PROGRESS_EDGE_CASES -> 6
            DebugMockPreset.EMPTY_FRESH -> 0
        }

        val spanDays = when (preset) {
            DebugMockPreset.THREE_MONTHS_HISTORY -> 90L
            DebugMockPreset.ONE_YEAR_STRESS -> 360L
            DebugMockPreset.IN_PROGRESS_EDGE_CASES -> 14L
            DebugMockPreset.EMPTY_FRESH -> 0L
        }

        for (index in 0 until completedSessionsCount) {
            val progressRatio = if (completedSessionsCount <= 1) {
                1.0
            } else {
                index.toDouble() / (completedSessionsCount - 1).toDouble()
            }
            val daysAgo = (spanDays - (progressRatio * (spanDays - 1)).roundToInt().toLong()).coerceAtLeast(1L)
            val sessionDate = referenceDate.minusDays(daysAgo)
            val startEpochMs = sessionDate.atTime(18, (index % 3) * 15).toInstant(ZoneOffset.UTC).toEpochMilli()
            val durationMinutes = 42L + (index % 20)
            val finishEpochMs = startEpochMs + durationMinutes * 60_000L

            val (tplId, tplName) = orderedTemplates[index % orderedTemplates.size]
            val specs = exercisesByTemplate.getValue(tplId)

            val sessionId = nextSessionId++
            sessions += WorkoutSessionEntity(
                id = sessionId,
                planId = planAbcId,
                workoutTemplateId = tplId,
                workoutNameSnapshot = tplName,
                startedAtEpochMs = startEpochMs,
                finishedAtEpochMs = finishEpochMs
            )

            specs.forEachIndexed { exOrder, spec ->
                val eqName = equipmentById[spec.exercise.equipmentId]?.name ?: "Aparelho"
                val maxIncrement = when (preset) {
                    DebugMockPreset.ONE_YEAR_STRESS -> spec.baseWeightKg * 0.55
                    else -> spec.baseWeightKg * 0.35
                }
                val progressedWeight = roundToHalfKg(spec.baseWeightKg + progressRatio * maxIncrement)
                for (setNum in 1..spec.sets) {
                    val setWeight = if (preset == DebugMockPreset.ONE_YEAR_STRESS && exOrder == 0 && setNum == spec.sets) {
                        roundToHalfKg(progressedWeight + 2.5)
                    } else {
                        progressedWeight
                    }
                    val repsDelta = if (setNum == spec.sets && random.nextInt(3) == 0) -1 else 0
                    val reps = (spec.reps + repsDelta).coerceAtLeast(1)
                    sessionSets += SessionSetEntity(
                        id = nextSetId++,
                        sessionId = sessionId,
                        exerciseId = spec.exercise.id,
                        exerciseNameSnapshot = spec.exercise.name,
                        equipmentNameSnapshot = eqName,
                        exerciseOrderIndex = exOrder,
                        setNumber = setNum,
                        weightKg = setWeight,
                        reps = reps,
                        completed = true,
                        completedAtEpochMs = startEpochMs + ((exOrder * 6 + setNum) * 90_000L)
                    )
                }
            }
        }

        if (preset == DebugMockPreset.IN_PROGRESS_EDGE_CASES) {
            val openSessionId = nextSessionId++
            sessions += WorkoutSessionEntity(
                id = openSessionId,
                planId = planAbcId,
                workoutTemplateId = templateAId,
                workoutNameSnapshot = "Treino A — Peito e Tríceps (Sessão Longa de Teste)",
                startedAtEpochMs = referenceEpochMs - 20 * 60_000L,
                finishedAtEpochMs = null
            )

            val edgeSpecs = listOf(
                Triple(planAExercises[0].exercise, 122.5, 5),
                Triple(planAExercises[1].exercise, 32.5, 3),
                Triple(planAExercises[3].exercise, 27.5, 3)
            )
            edgeSpecs.forEachIndexed { exOrder, (exercise, weight, setCount) ->
                val eqName = equipmentById[exercise.equipmentId]?.name ?: "Aparelho"
                for (setNum in 1..setCount) {
                    val completed = exOrder == 0 && setNum <= 2
                    sessionSets += SessionSetEntity(
                        id = nextSetId++,
                        sessionId = openSessionId,
                        exerciseId = exercise.id,
                        exerciseNameSnapshot = exercise.name,
                        equipmentNameSnapshot = eqName,
                        exerciseOrderIndex = exOrder,
                        setNumber = setNum,
                        weightKg = weight,
                        reps = if (exOrder == 0) 8 else 12,
                        completed = completed,
                        completedAtEpochMs = if (completed) referenceEpochMs - (15 - setNum * 3) * 60_000L else null
                    )
                }
            }
        }

        return DatabaseBackupSnapshot(
            equipment = equipment,
            exercises = exercises,
            plans = plans,
            templates = templates,
            workoutExercises = workoutExercises,
            weeklySchedule = schedules,
            sessions = sessions,
            sessionSets = sessionSets,
            bodyWeights = emptyList()
        )
    }

    private fun buildSeedCatalog(): Pair<List<EquipmentEntity>, List<ExerciseEntity>> {
        val equipment = CatalogSeedData.defaultEquipment.mapIndexed { index, item ->
            EquipmentEntity(
                id = (index + 1).toLong(),
                name = item.name,
                category = item.category,
                notes = item.notes,
                isCustom = false
            )
        }
        val equipmentIdByName = equipment.associate { it.name to it.id }
        val exercises = CatalogSeedData.defaultExercises.mapIndexed { index, item ->
            ExerciseEntity(
                id = (index + 1).toLong(),
                name = item.name,
                primaryMuscle = item.primaryMuscle,
                secondaryMuscle = item.secondaryMuscle,
                equipmentId = equipmentIdByName.getValue(item.equipmentName),
                notes = item.notes,
                isCustom = false
            )
        }
        return equipment to exercises
    }

    private fun roundToHalfKg(value: Double): Double = (value * 2.0).roundToInt() / 2.0

    private data class PrescriptionSpec(
        val exercise: ExerciseEntity,
        val sets: Int,
        val reps: Int,
        val restSeconds: Int,
        val baseWeightKg: Double
    )

    private companion object {
        const val SEED = 42
    }
}
