package com.gymslut.app.debugtools

import com.gymslut.app.core.academy.AcademyCardGenerator
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.academy.fsrs.FsrsCardSnapshot
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.DatabaseBackupSnapshot
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import java.time.DayOfWeek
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

        if (preset == DebugMockPreset.MIXED_TRACKING_MODES) {
            return generateMixedTrackingModesDataset(
                equipment = equipment,
                exercises = exercises,
                equipmentById = equipmentById,
                referenceDate = referenceDate,
                referenceEpochMs = referenceEpochMs
            )
        }

        if (preset == DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE) {
            return generateGamificationConsistencyShowcaseDataset(
                equipment = equipment,
                exercises = exercises,
                equipmentById = equipmentById,
                referenceDate = referenceDate
            )
        }

        if (preset == DebugMockPreset.FULL_DIET_SHOWCASE) {
            return generateFullDietShowcaseDataset(
                equipment = equipment,
                exercises = exercises,
                referenceDate = referenceDate
            )
        }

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
            PrescriptionSpec(findExercise("Supino Reto com Barra"), 4, 8, 90, 60.0, targetRepsMin = 6),
            PrescriptionSpec(findExercise("Supino Inclinado com Halteres"), 3, 10, 75, 24.0, targetRepsMin = 8),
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
                    restSeconds = spec.restSeconds,
                    targetRepsMin = spec.targetRepsMin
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
            DebugMockPreset.EMPTY_FRESH,
            DebugMockPreset.MIXED_TRACKING_MODES,
            DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE,
            DebugMockPreset.FULL_DIET_SHOWCASE -> 0
        }

        val spanDays = when (preset) {
            DebugMockPreset.THREE_MONTHS_HISTORY -> 90L
            DebugMockPreset.ONE_YEAR_STRESS -> 360L
            DebugMockPreset.IN_PROGRESS_EDGE_CASES -> 14L
            DebugMockPreset.EMPTY_FRESH,
            DebugMockPreset.MIXED_TRACKING_MODES,
            DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE,
            DebugMockPreset.FULL_DIET_SHOWCASE -> 0L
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
                    val repsDelta = when {
                        preset == DebugMockPreset.IN_PROGRESS_EDGE_CASES && tplId == templateAId && exOrder == 1 -> -1
                        preset == DebugMockPreset.IN_PROGRESS_EDGE_CASES -> 0
                        setNum == spec.sets && random.nextInt(3) == 0 -> -1
                        else -> 0
                    }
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
                isCustom = false,
                defaultImageKey = item.defaultImageKey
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
                isCustom = false,
                youtubeUrl = item.youtubeUrl,
                defaultImageKey = item.defaultImageKey,
                trackingType = item.trackingType
            )
        }
        return equipment to exercises
    }

    private fun generateMixedTrackingModesDataset(
        equipment: List<EquipmentEntity>,
        exercises: List<ExerciseEntity>,
        equipmentById: Map<Long, EquipmentEntity>,
        referenceDate: LocalDate,
        referenceEpochMs: Long
    ): DatabaseBackupSnapshot {
        fun findExercise(name: String): ExerciseEntity =
            requireNotNull(exercises.firstOrNull { it.name.equals(name, ignoreCase = true) }) {
                "Exercício seed não encontrado: $name"
            }

        val supinoMaquina = findExercise("Supino Máquina")
        val flexao = findExercise("Flexão de Braço")
        val agachamentoBw = findExercise("Agachamento Livre (Peso Corporal)")
        val prancha = findExercise("Prancha Isométrica")
        val esteira = findExercise("Caminhada / Trote na Esteira")

        val planId = 1L
        val plan = TrainingPlanEntity(
            id = planId,
            name = "Treino Misto (4 Modos)",
            isActive = true,
            createdAtEpochMs = referenceDate.minusDays(21).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        val templateId = 1L
        val template = WorkoutTemplateEntity(
            id = templateId,
            planId = planId,
            name = "Treino Misto — 4 Modos",
            orderIndex = 0
        )

        val workoutExercises = listOf(
            WorkoutExerciseEntity(1L, templateId, supinoMaquina.id, 0, targetSets = 3, targetReps = 10, restSeconds = 60),
            WorkoutExerciseEntity(2L, templateId, flexao.id, 1, targetSets = 3, targetReps = 15, restSeconds = 60),
            WorkoutExerciseEntity(3L, templateId, agachamentoBw.id, 2, targetSets = 3, targetReps = 15, restSeconds = 60),
            WorkoutExerciseEntity(4L, templateId, prancha.id, 3, targetSets = 3, targetReps = 1, restSeconds = 45, targetDurationSeconds = 45),
            WorkoutExerciseEntity(5L, templateId, esteira.id, 4, targetSets = 1, targetReps = 1, restSeconds = 0, targetDurationSeconds = 1200, targetDistanceKm = 2.5)
        )

        val schedules = (1..7).map { day ->
            WeeklyScheduleEntity(planId, day, if (day == 7) null else templateId)
        }

        val sessions = mutableListOf<WorkoutSessionEntity>()
        val sessionSets = mutableListOf<SessionSetEntity>()
        var nextSetId = 1L

        val mixedItems = listOf(supinoMaquina, flexao, agachamentoBw, prancha, esteira)
        listOf(7L, 3L).forEachIndexed { idx, daysAgo ->
            val sessionId = (idx + 1).toLong()
            val startMs = referenceDate.minusDays(daysAgo).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            sessions += WorkoutSessionEntity(
                id = sessionId,
                planId = planId,
                workoutTemplateId = templateId,
                workoutNameSnapshot = template.name,
                startedAtEpochMs = startMs,
                finishedAtEpochMs = startMs + 48 * 60_000L
            )
            mixedItems.forEachIndexed { exOrder, ex ->
                val we = workoutExercises[exOrder]
                val eqName = equipmentById[ex.equipmentId]?.name ?: "Aparelho"
                for (setNum in 1..we.targetSets) {
                    sessionSets += SessionSetEntity(
                        id = nextSetId++,
                        sessionId = sessionId,
                        exerciseId = ex.id,
                        exerciseNameSnapshot = ex.name,
                        equipmentNameSnapshot = eqName,
                        exerciseOrderIndex = exOrder,
                        setNumber = setNum,
                        weightKg = if (ex.trackingType == ExerciseTrackingType.WEIGHT_REPS) 40.0 + idx * 2.5 else 0.0,
                        reps = we.targetReps,
                        completed = true,
                        completedAtEpochMs = startMs + (exOrder * 8 + setNum * 2) * 60_000L,
                        restSeconds = we.restSeconds,
                        trackingTypeSnapshot = ex.trackingType,
                        durationSeconds = we.targetDurationSeconds,
                        distanceKm = we.targetDistanceKm?.let { it + idx * 0.2 }
                    )
                }
            }
        }

        val openSessionId = 3L
        val openStartMs = referenceEpochMs - 20 * 60_000L
        sessions += WorkoutSessionEntity(
            id = openSessionId,
            planId = planId,
            workoutTemplateId = templateId,
            workoutNameSnapshot = template.name,
            startedAtEpochMs = openStartMs,
            finishedAtEpochMs = null
        )
        mixedItems.forEachIndexed { exOrder, ex ->
            val we = workoutExercises[exOrder]
            val eqName = equipmentById[ex.equipmentId]?.name ?: "Aparelho"
            for (setNum in 1..we.targetSets) {
                val completed = exOrder == 0 && setNum <= 2
                sessionSets += SessionSetEntity(
                    id = nextSetId++,
                    sessionId = openSessionId,
                    exerciseId = ex.id,
                    exerciseNameSnapshot = ex.name,
                    equipmentNameSnapshot = eqName,
                    exerciseOrderIndex = exOrder,
                    setNumber = setNum,
                    weightKg = if (ex.trackingType == ExerciseTrackingType.WEIGHT_REPS) 42.5 else 0.0,
                    reps = we.targetReps,
                    completed = completed,
                    completedAtEpochMs = if (completed) openStartMs + setNum * 3 * 60_000L else null,
                    restSeconds = we.restSeconds,
                    trackingTypeSnapshot = ex.trackingType,
                    durationSeconds = we.targetDurationSeconds,
                    distanceKm = we.targetDistanceKm
                )
            }
        }

        return DatabaseBackupSnapshot(
            equipment = equipment,
            exercises = exercises,
            plans = listOf(plan),
            templates = listOf(template),
            workoutExercises = workoutExercises,
            weeklySchedule = schedules,
            sessions = sessions,
            sessionSets = sessionSets,
            bodyWeights = emptyList()
        )
    }

    private fun generateGamificationConsistencyShowcaseDataset(
        equipment: List<EquipmentEntity>,
        exercises: List<ExerciseEntity>,
        equipmentById: Map<Long, EquipmentEntity>,
        referenceDate: LocalDate
    ): DatabaseBackupSnapshot {
        fun findExercise(name: String): ExerciseEntity =
            requireNotNull(exercises.firstOrNull { it.name.equals(name, ignoreCase = true) }) {
                "Exercício seed não encontrado: $name"
            }

        fun noonUtcMs(date: LocalDate, hourOffset: Int = 0, minute: Int = 0): Long =
            date.atTime(12 + hourOffset, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

        val planId = 1L
        val plan = TrainingPlanEntity(
            id = planId,
            name = "ABC Constância (Gamificação)",
            isActive = true,
            createdAtEpochMs = referenceDate.minusDays(45).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        )
        val templates = listOf(
            WorkoutTemplateEntity(1L, planId, "Treino A — Peito e Tríceps", 0),
            WorkoutTemplateEntity(2L, planId, "Treino B — Costas e Bíceps", 1),
            WorkoutTemplateEntity(3L, planId, "Treino C — Pernas e Ombros", 2)
        )
        val tplExercises = mapOf(
            1L to listOf(
                PrescriptionSpec(findExercise("Supino Reto com Barra"), 4, 8, 90, 70.0, targetRepsMin = 6),
                PrescriptionSpec(findExercise("Tríceps Corda na Polia"), 3, 12, 60, 25.0)
            ),
            2L to listOf(
                PrescriptionSpec(findExercise("Puxada Frontal Aberta"), 4, 10, 90, 50.0),
                PrescriptionSpec(findExercise("Rosca Direta com Barra W"), 3, 12, 60, 26.0)
            ),
            3L to listOf(
                PrescriptionSpec(findExercise("Leg Press 45°"), 4, 10, 120, 130.0),
                PrescriptionSpec(findExercise("Elevação Lateral com Halteres"), 3, 15, 45, 10.0)
            )
        )

        val workoutExercises = mutableListOf<WorkoutExerciseEntity>()
        var nextWeId = 1L
        tplExercises.forEach { (tplId, specs) ->
            specs.forEachIndexed { idx, spec ->
                workoutExercises += WorkoutExerciseEntity(
                    id = nextWeId++,
                    workoutTemplateId = tplId,
                    exerciseId = spec.exercise.id,
                    orderIndex = idx,
                    targetSets = spec.sets,
                    targetReps = spec.reps,
                    restSeconds = spec.restSeconds,
                    targetRepsMin = spec.targetRepsMin
                )
            }
        }

        // Quarta (3) e Domingo (7) são descanso explícito
        val weeklySchedule = listOf(
            WeeklyScheduleEntity(planId, 1, 1L),
            WeeklyScheduleEntity(planId, 2, 2L),
            WeeklyScheduleEntity(planId, 3, null),
            WeeklyScheduleEntity(planId, 4, 3L),
            WeeklyScheduleEntity(planId, 5, 1L),
            WeeklyScheduleEntity(planId, 6, 2L),
            WeeklyScheduleEntity(planId, 7, null)
        )
        val templateIdByDayOfWeek = weeklySchedule
            .mapNotNull { entry -> entry.workoutTemplateId?.let { entry.dayOfWeek to it } }
            .toMap()
        val templateById = templates.associateBy { it.id }

        val spanDays = 45L
        val dates = (spanDays - 1L downTo 0L).map { referenceDate.minusDays(it) }
        // Domingo mais recente (<= referenceDate - 1) fica SOMENTE com medida corporal
        // para demonstrar que BODY_MEASUREMENT dá XP sem contar como dia ativo de constância.
        val measurementOnlyDay = dates
            .filter { it.dayOfWeek == DayOfWeek.SUNDAY && it.isBefore(referenceDate) }
            .maxOrNull() ?: referenceDate.minusDays(2)

        val sessions = mutableListOf<WorkoutSessionEntity>()
        val sessionSets = mutableListOf<SessionSetEntity>()
        var nextSessionId = 1L
        var nextSetId = 1L
        val bodyWeights = mutableListOf<BodyWeightEntity>()
        var nextWeightId = 1L
        val waistMeasurements = mutableListOf<WaistMeasurementEntity>()
        var nextWaistId = 1L

        // Catálogo alimentar base + plano alimentar ativo com 2 refeições/dia
        val foodItems: List<FoodItemEntity> = FoodSeedData.defaultFoods.mapIndexed { idx, seed ->
            seed.copy(id = (idx + 1).toLong())
        }
        val foodIdByKey = foodItems.associate { it.stableKey to it.id }
        val mealPlan = MealPlanEntity(
            id = 1L,
            name = "Plano Alimentar Constância",
            isActive = true,
            notes = "Dataset de vitrine para Gamificação v2 (inclui dias aderentes e OFF_PLAN).",
            targetKcal = 2_200.0,
            targetProteinGrams = 160.0,
            targetCarbsGrams = 250.0,
            targetFatGrams = 65.0
        )
        val mealSlots = listOf(
            MealSlotEntity(id = 1L, mealPlanId = 1L, mealType = MealType.BREAKFAST, label = "Café da manhã", orderIndex = 0),
            MealSlotEntity(id = 2L, mealPlanId = 1L, mealType = MealType.LUNCH, label = "Almoço", orderIndex = 1)
        )
        val mealOptions = listOf(
            MealOptionEntity(1L, 1L, "Pão com Ovo", orderIndex = 0, occurrencesPerWeek = 4, prepTimeMinutes = 10, practicalityLevel = MealPracticality.QUICK),
            MealOptionEntity(2L, 1L, "Aveia com Banana", orderIndex = 1, occurrencesPerWeek = 3, prepTimeMinutes = 8, practicalityLevel = MealPracticality.QUICK),
            MealOptionEntity(3L, 2L, "Arroz, Frango e Salada", orderIndex = 0, occurrencesPerWeek = 5, prepTimeMinutes = 30, practicalityLevel = MealPracticality.MODERATE),
            MealOptionEntity(4L, 2L, "Batata e Carne Bovina", orderIndex = 1, occurrencesPerWeek = 2, prepTimeMinutes = 35, practicalityLevel = MealPracticality.MODERATE)
        )
        val mealOptionItems = listOf(
            MealOptionItemEntity(1L, 1L, foodIdByKey.getValue("pao_frances"), 0, 2.0, FoodUnit.UNIT, FoodPrepState.PREPARED),
            MealOptionItemEntity(2L, 1L, foodIdByKey.getValue("ovo"), 1, 2.0, FoodUnit.UNIT, FoodPrepState.RAW),
            MealOptionItemEntity(3L, 2L, foodIdByKey.getValue("aveia"), 0, 50.0, FoodUnit.GRAM, FoodPrepState.RAW),
            MealOptionItemEntity(4L, 2L, foodIdByKey.getValue("banana"), 1, 1.0, FoodUnit.UNIT, FoodPrepState.RAW),
            MealOptionItemEntity(5L, 3L, foodIdByKey.getValue("arroz"), 0, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(6L, 3L, foodIdByKey.getValue("frango"), 1, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(7L, 4L, foodIdByKey.getValue("batata"), 0, 220.0, FoodUnit.GRAM, FoodPrepState.RAW),
            MealOptionItemEntity(8L, 4L, foodIdByKey.getValue("carne_bovina"), 1, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        )
        val mealDaySchedules = buildList {
            var scheduleId = 1L
            for (day in 1..7) {
                add(
                    MealDayScheduleEntity(
                        id = scheduleId++,
                        mealPlanId = 1L,
                        mealSlotId = 1L,
                        dayOfWeek = day,
                        mealOptionId = if (day in listOf(1, 3, 5, 7)) 1L else 2L
                    )
                )
                add(
                    MealDayScheduleEntity(
                        id = scheduleId++,
                        mealPlanId = 1L,
                        mealSlotId = 2L,
                        dayOfWeek = day,
                        mealOptionId = if (day in listOf(2, 6)) 4L else 3L
                    )
                )
            }
        }

        val offPlanDates = dates
            .filter { it != measurementOnlyDay && it.isBefore(referenceDate) }
            .let { candidates ->
                setOfNotNull(
                    candidates.getOrNull(candidates.size / 3),
                    candidates.getOrNull((candidates.size * 2) / 3)
                )
            }
        val mealCheckIns = mutableListOf<MealCheckInEntity>()
        var nextCheckInId = 1L

        // Gym Academy: 10 cartões ativos com revisões válidas espalhadas ao longo dos 45 dias
        val scheduler = Fsrs6Scheduler()
        val desiredRetention = 0.90
        val academyCards = mutableListOf<AcademyCardEntity>()
        val academyReviewLogs = mutableListOf<AcademyReviewLogEntity>()
        val cardStates = mutableListOf<FsrsCardSnapshot>()
        val startMs = noonUtcMs(dates.first())
        val selectedEquipments = equipment.take(4)
        val selectedExercises = exercises.take(6)
        var nextCardId = 1L
        selectedEquipments.forEach { eq ->
            val cardId = nextCardId++
            cardStates += FsrsCardSnapshot(dueEpochMs = startMs)
            academyCards += AcademyCardEntity(
                id = cardId,
                stableKey = AcademyCardGenerator.buildStableKey(AcademyCardSourceType.EQUIPMENT, eq.id, AcademyCardCategory.EQUIPMENT),
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = eq.id,
                category = AcademyCardCategory.EQUIPMENT,
                status = AcademyCardStatus.ACTIVE,
                state = AcademyCardState.NEW,
                dueEpochMs = startMs,
                schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
                parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
                createdAtEpochMs = startMs,
                updatedAtEpochMs = startMs
            )
        }
        selectedExercises.forEach { ex ->
            val cardId = nextCardId++
            cardStates += FsrsCardSnapshot(dueEpochMs = startMs)
            academyCards += AcademyCardEntity(
                id = cardId,
                stableKey = AcademyCardGenerator.buildStableKey(AcademyCardSourceType.EXERCISE, ex.id, AcademyCardCategory.EXERCISE),
                sourceType = AcademyCardSourceType.EXERCISE,
                sourceId = ex.id,
                category = AcademyCardCategory.EXERCISE,
                status = AcademyCardStatus.ACTIVE,
                state = AcademyCardState.NEW,
                dueEpochMs = startMs,
                schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
                parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
                createdAtEpochMs = startMs,
                updatedAtEpochMs = startMs
            )
        }
        var nextLogId = 1L

        dates.forEachIndexed { dayIndex, date ->
            val isMeasurementOnly = date == measurementOnlyDay
            val weightDay = isMeasurementOnly || date.dayOfWeek == DayOfWeek.MONDAY || date.dayOfWeek == DayOfWeek.THURSDAY
            if (weightDay) {
                val weightKg = ((84.0 - (dayIndex * 0.055)) * 10.0).roundToInt() / 10.0
                bodyWeights += BodyWeightEntity(
                    id = nextWeightId++,
                    weightKg = weightKg,
                    measuredAtEpochMs = noonUtcMs(date, hourOffset = -4)
                )
            }
            if (!isMeasurementOnly && date.dayOfWeek == DayOfWeek.MONDAY) {
                val waistCm = ((92.0 - (dayIndex * 0.045)) * 10.0).roundToInt() / 10.0
                waistMeasurements += WaistMeasurementEntity(
                    id = nextWaistId++,
                    circumferenceCm = waistCm,
                    measuredAtEpochMs = noonUtcMs(date, hourOffset = -4, minute = 15)
                )
            }

            if (isMeasurementOnly) {
                return@forEachIndexed
            }

            // Treino conforme cronograma semanal (Seg, Ter, Qui, Sex, Sáb)
            val tplId = templateIdByDayOfWeek[date.dayOfWeek.value]
            if (tplId != null) {
                val tpl = templateById.getValue(tplId)
                val workoutStart = noonUtcMs(date, hourOffset = 4)
                val workoutFinish = workoutStart + 50 * 60_000L
                val sessionId = nextSessionId++
                sessions += WorkoutSessionEntity(
                    id = sessionId,
                    planId = planId,
                    workoutTemplateId = tplId,
                    workoutNameSnapshot = tpl.name,
                    startedAtEpochMs = workoutStart,
                    finishedAtEpochMs = workoutFinish
                )
                val ratio = dayIndex.toDouble() / (dates.size - 1).coerceAtLeast(1)
                tplExercises.getValue(tplId).forEachIndexed { exOrder, spec ->
                    val eqName = equipmentById[spec.exercise.equipmentId]?.name ?: "Aparelho"
                    val weight = roundToHalfKg(spec.baseWeightKg + ratio * 10.0)
                    for (setNum in 1..spec.sets) {
                        sessionSets += SessionSetEntity(
                            id = nextSetId++,
                            sessionId = sessionId,
                            exerciseId = spec.exercise.id,
                            exerciseNameSnapshot = spec.exercise.name,
                            equipmentNameSnapshot = eqName,
                            exerciseOrderIndex = exOrder,
                            setNumber = setNum,
                            weightKg = weight,
                            reps = spec.reps,
                            completed = true,
                            completedAtEpochMs = workoutStart + (exOrder * 8 + setNum * 2) * 60_000L,
                            restSeconds = spec.restSeconds
                        )
                    }
                }
            }

            // Check-ins de dieta (2 slots/dia; dias em offPlanDates têm slot 2 como OFF_PLAN)
            val isOffPlanDay = date in offPlanDates
            mealCheckIns += MealCheckInEntity(
                id = nextCheckInId++,
                dateEpochDay = date.toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 1L,
                status = if (dayIndex % 3 == 0) MealCheckInStatus.SWAPPED_OPTION else MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = if (dayIndex % 3 == 0) 2L else 1L,
                updatedAtEpochMs = noonUtcMs(date, hourOffset = -2)
            )
            mealCheckIns += MealCheckInEntity(
                id = nextCheckInId++,
                dateEpochDay = date.toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 2L,
                status = if (isOffPlanDay) MealCheckInStatus.OFF_PLAN else MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = if (isOffPlanDay) null else 3L,
                updatedAtEpochMs = noonUtcMs(date, hourOffset = 1)
            )

            // 2 revisões da Gym Academy por dia (chaves requestKey únicas e determinísticas)
            repeat(2) { revIdx ->
                val cardIdx = (dayIndex * 2 + revIdx) % academyCards.size
                val currentCard = academyCards[cardIdx]
                val reviewedAt = noonUtcMs(date, hourOffset = 6, minute = revIdx * 5)
                val outcome = scheduler.review(
                    card = cardStates[cardIdx],
                    rating = if ((dayIndex + revIdx) % 4 == 0) AcademyRating.EASY else AcademyRating.GOOD,
                    reviewedAtEpochMs = reviewedAt,
                    desiredRetention = desiredRetention
                )
                cardStates[cardIdx] = outcome.updatedCard
                academyCards[cardIdx] = currentCard.copy(
                    state = outcome.updatedCard.state,
                    stability = outcome.updatedCard.stability,
                    difficulty = outcome.updatedCard.difficulty,
                    reps = outcome.updatedCard.reps,
                    lapses = outcome.updatedCard.lapses,
                    lastReviewEpochMs = outcome.updatedCard.lastReviewEpochMs,
                    dueEpochMs = outcome.updatedCard.dueEpochMs,
                    updatedAtEpochMs = reviewedAt
                )
                academyReviewLogs += AcademyReviewLogEntity(
                    id = nextLogId++,
                    cardId = currentCard.id,
                    requestKey = "debug-gamif-$dayIndex-$revIdx",
                    rating = if ((dayIndex + revIdx) % 4 == 0) AcademyRating.EASY else AcademyRating.GOOD,
                    reviewedAtEpochMs = reviewedAt,
                    previousState = outcome.previousState,
                    nextState = outcome.nextState,
                    previousIntervalDays = outcome.previousIntervalDays,
                    nextIntervalDays = outcome.nextIntervalDays,
                    stabilityBefore = outcome.stabilityBefore,
                    stabilityAfter = outcome.stabilityAfter,
                    difficultyBefore = outcome.difficultyBefore,
                    difficultyAfter = outcome.difficultyAfter,
                    elapsedDays = outcome.elapsedDays,
                    scheduledDays = outcome.scheduledDays,
                    desiredRetention = outcome.desiredRetention
                )
            }
        }

        return DatabaseBackupSnapshot(
            equipment = equipment,
            exercises = exercises,
            plans = listOf(plan),
            templates = templates,
            workoutExercises = workoutExercises,
            weeklySchedule = weeklySchedule,
            sessions = sessions,
            sessionSets = sessionSets,
            bodyWeights = bodyWeights,
            waistMeasurements = waistMeasurements,
            foodItems = foodItems,
            mealPlans = listOf(mealPlan),
            mealSlots = mealSlots,
            mealOptions = mealOptions,
            mealOptionItems = mealOptionItems,
            mealDaySchedules = mealDaySchedules,
            mealCheckIns = mealCheckIns,
            academyCards = academyCards,
            academyReviewLogs = academyReviewLogs
        )
    }

    private fun generateFullDietShowcaseDataset(
        equipment: List<EquipmentEntity>,
        exercises: List<ExerciseEntity>,
        referenceDate: LocalDate
    ): DatabaseBackupSnapshot {
        val nowMs = referenceDate.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val foodItems: List<FoodItemEntity> = FoodSeedData.defaultFoods.mapIndexed { idx, seed ->
            seed.copy(id = (idx + 1).toLong())
        }
        val foodIdByKey = foodItems.associate { it.stableKey to it.id }

        val mealPlan = MealPlanEntity(
            id = 1L,
            name = "Dieta Hipertrofia — Completa",
            isActive = true,
            notes = "Preset Debug com metas nutricionais, preços preenchidos, lista de compras e check-ins.",
            targetKcal = 2_450.0,
            targetProteinGrams = 175.0,
            targetCarbsGrams = 285.0,
            targetFatGrams = 68.0
        )
        val mealSlots = listOf(
            MealSlotEntity(id = 1L, mealPlanId = 1L, mealType = MealType.BREAKFAST, label = "Café da manhã", orderIndex = 0),
            MealSlotEntity(id = 2L, mealPlanId = 1L, mealType = MealType.LUNCH, label = "Almoço", orderIndex = 1),
            MealSlotEntity(id = 3L, mealPlanId = 1L, mealType = MealType.DINNER, label = "Jantar", orderIndex = 2)
        )
        val mealOptions = listOf(
            MealOptionEntity(1L, 1L, "Pão com Ovo", orderIndex = 0, occurrencesPerWeek = 4, prepTimeMinutes = 10, practicalityLevel = MealPracticality.QUICK),
            MealOptionEntity(2L, 1L, "Aveia com Banana", orderIndex = 1, occurrencesPerWeek = 3, prepTimeMinutes = 8, practicalityLevel = MealPracticality.QUICK),
            MealOptionEntity(3L, 2L, "Arroz e Frango", orderIndex = 0, occurrencesPerWeek = 5, prepTimeMinutes = 25, practicalityLevel = MealPracticality.MODERATE),
            MealOptionEntity(4L, 2L, "Batata e Carne", orderIndex = 1, occurrencesPerWeek = 2, prepTimeMinutes = 30, practicalityLevel = MealPracticality.MODERATE),
            MealOptionEntity(5L, 3L, "Frango com Batata", orderIndex = 0, occurrencesPerWeek = 7, prepTimeMinutes = 25, practicalityLevel = MealPracticality.MODERATE)
        )
        val mealOptionItems = listOf(
            MealOptionItemEntity(1L, 1L, foodIdByKey.getValue("pao_frances"), 0, 2.0, FoodUnit.UNIT, FoodPrepState.PREPARED),
            MealOptionItemEntity(2L, 1L, foodIdByKey.getValue("ovo"), 1, 3.0, FoodUnit.UNIT, FoodPrepState.RAW),
            MealOptionItemEntity(3L, 2L, foodIdByKey.getValue("aveia"), 0, 60.0, FoodUnit.GRAM, FoodPrepState.RAW),
            MealOptionItemEntity(4L, 2L, foodIdByKey.getValue("banana"), 1, 2.0, FoodUnit.UNIT, FoodPrepState.RAW),
            MealOptionItemEntity(5L, 3L, foodIdByKey.getValue("arroz"), 0, 280.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(6L, 3L, foodIdByKey.getValue("frango"), 1, 180.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(7L, 4L, foodIdByKey.getValue("batata"), 0, 250.0, FoodUnit.GRAM, FoodPrepState.RAW),
            MealOptionItemEntity(8L, 4L, foodIdByKey.getValue("carne_bovina"), 1, 160.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(9L, 5L, foodIdByKey.getValue("frango"), 0, 160.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
            MealOptionItemEntity(10L, 5L, foodIdByKey.getValue("batata"), 1, 220.0, FoodUnit.GRAM, FoodPrepState.RAW)
        )
        val mealDaySchedules = buildList {
            var scheduleId = 1L
            for (day in 1..7) {
                add(MealDayScheduleEntity(scheduleId++, 1L, 1L, day, if (day % 2 == 1) 1L else 2L))
                add(MealDayScheduleEntity(scheduleId++, 1L, 2L, day, if (day in listOf(3, 7)) 4L else 3L))
                add(MealDayScheduleEntity(scheduleId++, 1L, 3L, day, 5L))
            }
        }
        val foodPrices = listOf(
            FoodPriceEntity(foodIdByKey.getValue("pao_frances"), 80L, 1.0, FoodUnit.UNIT, FoodPrepState.PREPARED, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("ovo"), 2490L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("aveia"), 990L, 500.0, FoodUnit.GRAM, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("banana"), 790L, 6.0, FoodUnit.UNIT, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("arroz"), 690L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("frango"), 2290L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("batata"), 590L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW, nowMs),
            FoodPriceEntity(foodIdByKey.getValue("carne_bovina"), 4490L, 1000.0, FoodUnit.GRAM, FoodPrepState.RAW, nowMs)
        )
        val foodShoppingPreferences = listOf(
            FoodShoppingPreferenceEntity(foodIdByKey.getValue("frango"), ShoppingPriority.ESSENTIAL),
            FoodShoppingPreferenceEntity(foodIdByKey.getValue("ovo"), ShoppingPriority.ESSENTIAL),
            FoodShoppingPreferenceEntity(foodIdByKey.getValue("aveia"), ShoppingPriority.OPTIONAL)
        )
        val shoppingManualItems = listOf(
            ShoppingManualItemEntity(
                id = 1L,
                foodItemId = foodIdByKey.getValue("banana"),
                quantity = 6.0,
                unit = FoodUnit.UNIT,
                prepState = FoodPrepState.RAW,
                checked = false
            )
        )
        val mealCheckIns = listOf(
            MealCheckInEntity(
                id = 1L,
                dateEpochDay = referenceDate.toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 1L,
                status = MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = 1L,
                updatedAtEpochMs = nowMs
            ),
            MealCheckInEntity(
                id = 2L,
                dateEpochDay = referenceDate.minusDays(1).toEpochDay(),
                mealPlanId = 1L,
                mealSlotId = 2L,
                status = MealCheckInStatus.SWAPPED_OPTION,
                followedOptionId = 4L,
                updatedAtEpochMs = nowMs - 86_400_000L
            )
        )

        return DatabaseBackupSnapshot(
            equipment = equipment,
            exercises = exercises,
            plans = emptyList(),
            templates = emptyList(),
            workoutExercises = emptyList(),
            weeklySchedule = emptyList(),
            sessions = emptyList(),
            sessionSets = emptyList(),
            foodItems = foodItems,
            mealPlans = listOf(mealPlan),
            mealSlots = mealSlots,
            mealOptions = mealOptions,
            mealOptionItems = mealOptionItems,
            mealDaySchedules = mealDaySchedules,
            mealCheckIns = mealCheckIns,
            foodPrices = foodPrices,
            foodShoppingPreferences = foodShoppingPreferences,
            shoppingManualItems = shoppingManualItems
        )
    }

    private fun roundToHalfKg(value: Double): Double = (value * 2.0).roundToInt() / 2.0

    private data class PrescriptionSpec(
        val exercise: ExerciseEntity,
        val sets: Int,
        val reps: Int,
        val restSeconds: Int,
        val baseWeightKg: Double,
        val targetRepsMin: Int? = null
    )

    private companion object {
        const val SEED = 42
    }
}
