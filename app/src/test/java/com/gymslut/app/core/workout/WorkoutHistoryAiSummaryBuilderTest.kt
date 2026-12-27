package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutHistoryAiSummaryBuilderTest {

    private val zoneId = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 12, 27)

    private fun epochAt(date: LocalDate, hour: Int = 18, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()

    private fun sampleCatalog(): Map<Long, ExerciseWithEquipment> = mapOf(
        1L to ExerciseWithEquipment(
            ExerciseEntity(1L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L, trackingType = ExerciseTrackingType.WEIGHT_REPS),
            "Barra Reta", EquipmentCategory.FREE_WEIGHT
        ),
        2L to ExerciseWithEquipment(
            ExerciseEntity(2L, "Flexão de Braço", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, 2L, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS),
            "Peso Corporal", EquipmentCategory.BODYWEIGHT
        ),
        3L to ExerciseWithEquipment(
            ExerciseEntity(3L, "Prancha Isométrica", MuscleGroup.CORE, null, 2L, trackingType = ExerciseTrackingType.DURATION),
            "Peso Corporal", EquipmentCategory.BODYWEIGHT
        ),
        4L to ExerciseWithEquipment(
            ExerciseEntity(4L, "Esteira", MuscleGroup.FULL_BODY, null, 3L, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE),
            "Esteira", EquipmentCategory.MACHINE
        )
    )

    private fun session(
        id: Long,
        date: LocalDate,
        durationMinutes: Long,
        workoutName: String = "Treino A",
        planId: Long? = 1L,
        readiness: SessionReadiness? = SessionReadiness.NORMAL,
        finished: Boolean = true,
        sets: List<SessionSetEntity>
    ): SessionWithSets {
        val start = epochAt(date, 18, 0)
        val end = if (finished) start + durationMinutes * 60_000L else null
        return SessionWithSets(
            session = WorkoutSessionEntity(
                id = id,
                planId = planId,
                workoutTemplateId = 10L,
                workoutNameSnapshot = workoutName,
                startedAtEpochMs = start,
                finishedAtEpochMs = end,
                readiness = readiness
            ),
            sets = sets
        )
    }

    private fun set(
        id: Long,
        sessionId: Long,
        exerciseId: Long?,
        name: String,
        equipment: String = "Barra Reta",
        order: Int = 0,
        setNumber: Int = 1,
        weightKg: Double = 60.0,
        reps: Int = 10,
        completed: Boolean = true,
        restSeconds: Int? = 90,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        durationSeconds: Int? = null,
        distanceKm: Double? = null,
        rir: Int? = null,
        setType: SessionSetType = SessionSetType.WORKING,
        hasDiscomfort: Boolean = false
    ) = SessionSetEntity(
        id = id,
        sessionId = sessionId,
        exerciseId = exerciseId,
        exerciseNameSnapshot = name,
        equipmentNameSnapshot = equipment,
        exerciseOrderIndex = order,
        setNumber = setNumber,
        weightKg = weightKg,
        reps = reps,
        completed = completed,
        restSeconds = restSeconds,
        trackingTypeSnapshot = trackingType,
        durationSeconds = durationSeconds,
        distanceKm = distanceKm,
        rir = rir,
        setType = setType,
        hasDiscomfort = hasDiscomfort
    )

    @Test
    fun `none window and empty sessions return null summary and zero preview stats`() {
        val s1 = session(1L, today, 50, sets = listOf(set(1L, 1L, 1L, "Supino Reto")))
        assertNull(WorkoutHistoryAiSummaryBuilder.buildSummary(listOf(s1), sampleCatalog(), HistoryWindow.NONE, today, zoneId))
        assertEquals(
            AiPromptPreviewStats(0, 0, 0),
            WorkoutHistoryAiSummaryBuilder.previewStats(listOf(s1), HistoryWindow.NONE, today, zoneId)
        )
        assertNull(WorkoutHistoryAiSummaryBuilder.buildSummary(emptyList(), sampleCatalog(), HistoryWindow.FOUR_WEEKS, today, zoneId))
        val inProgress = session(2L, today, 40, finished = false, sets = listOf(set(2L, 2L, 1L, "Supino Reto")))
        assertNull(WorkoutHistoryAiSummaryBuilder.buildSummary(listOf(inProgress), sampleCatalog(), HistoryWindow.FOUR_WEEKS, today, zoneId))
    }

    @Test
    fun `excludes warmup and incomplete sets from working volume and separates primary and secondary muscles`() {
        val s1 = session(
            id = 1L,
            date = today.minusDays(2),
            durationMinutes = 45,
            readiness = null,
            sets = listOf(
                set(1L, 1L, 1L, "Supino Reto", setNumber = 1, weightKg = 30.0, reps = 12, setType = SessionSetType.WARMUP, hasDiscomfort = true),
                set(2L, 1L, 1L, "Supino Reto", setNumber = 2, weightKg = 60.0, reps = 10, rir = 2, hasDiscomfort = true),
                set(3L, 1L, 1L, "Supino Reto", setNumber = 3, weightKg = 60.0, reps = 8, rir = 1, hasDiscomfort = true),
                set(4L, 1L, 1L, "Supino Reto", setNumber = 4, weightKg = 60.0, reps = 8, completed = false),
                set(5L, 1L, null, "Exercício Removido", setNumber = 1, weightKg = 20.0, reps = 15, restSeconds = null)
            )
        )
        val outOfWindow = session(
            id = 2L,
            date = today.minusDays(28),
            durationMinutes = 50,
            sets = listOf(set(6L, 2L, 1L, "Supino Reto"))
        )

        val summary = WorkoutHistoryAiSummaryBuilder.buildSummary(
            sessions = listOf(s1, outOfWindow),
            catalogByExerciseId = sampleCatalog(),
            window = HistoryWindow.FOUR_WEEKS,
            today = today,
            zoneId = zoneId
        )
        assertNotNull(summary)
        summary!!
        assertEquals(1, summary.totalSessions)
        assertEquals(3, summary.workingSetsTotal)
        assertEquals(1, summary.warmupSetsTotal)
        assertEquals(1, summary.unmappedExerciseSets)
        assertEquals(2, summary.setsWithRirCount)
        assertEquals(2, summary.setsWithRestCount)
        assertEquals(1, summary.sessionsWithoutReadiness)

        val chest = summary.muscleDistribution.single { it.muscle == MuscleGroup.CHEST }
        assertEquals(2, chest.directSets)
        assertEquals(0, chest.indirectSets)
        assertEquals(0.5, chest.directSetsPerWeek, 0.001)

        val triceps = summary.muscleDistribution.single { it.muscle == MuscleGroup.TRICEPS }
        assertEquals(0, triceps.directSets)
        assertEquals(2, triceps.indirectSets)

        val bench = summary.exercises.single { it.exerciseName == "Supino Reto" }
        assertEquals(1, bench.sessionCount)
        assertEquals(2, bench.totalWorkingSets)
        assertEquals(1, bench.warmupSetsCount)
        assertEquals(8, bench.repsMin)
        assertEquals(10, bench.repsMax)
        assertEquals(1, bench.rirMin)
        assertEquals(2, bench.rirMax)
        // Two working sets with discomfort in the same session count as 1 session alert
        assertEquals(1, bench.discomfortSessionCount)
        assertEquals(today.minusDays(2), bench.lastDiscomfortDate)

        // previewStats matches buildSummary discomfortExerciseCount
        val preview = WorkoutHistoryAiSummaryBuilder.previewStats(listOf(s1, outOfWindow), HistoryWindow.FOUR_WEEKS, today, zoneId)
        assertEquals(AiPromptPreviewStats(1, 3, 1), preview)

        // Quality notes explicitly declare gaps
        assertTrue(summary.dataQualityNotes.any { it.contains("Amostra pequena") })
        assertTrue(summary.dataQualityNotes.any { it.contains("RIR registrado em 2 de 3") })
        assertTrue(summary.dataQualityNotes.any { it.contains("Descanso registrado em 2 de 3") })
        assertTrue(summary.dataQualityNotes.any { it.contains("Prontidão não informada em 1 de 1") })
        assertTrue(summary.dataQualityNotes.any { it.contains("removidos do catálogo") })
    }

    @Test
    fun `covers all four tracking types, timeline cap, short session, multi-plan and truncation`() {
        val sessions = (0L..5L).map { idx ->
            val date = today.minusDays(idx * 2L)
            val duration = if (idx == 0L) 10L else 40L + idx * 5L
            val planId = if (idx < 3L) 1L else 2L
            session(
                id = idx + 1L,
                date = date,
                durationMinutes = duration,
                workoutName = "Treino ${idx + 1}",
                planId = planId,
                readiness = if (idx % 2L == 0L) SessionReadiness.HIGH else SessionReadiness.LOW,
                sets = listOf(
                    set(idx * 10 + 1, idx + 1L, 1L, "Supino Reto", weightKg = 50.0 + idx * 2.5, reps = 10),
                    set(idx * 10 + 2, idx + 1L, 2L, "Flexão de Braço", equipment = "Peso Corporal", weightKg = 0.0, reps = 15, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS),
                    set(idx * 10 + 3, idx + 1L, 3L, "Prancha Isométrica", equipment = "Peso Corporal", weightKg = 0.0, reps = 0, trackingType = ExerciseTrackingType.DURATION, durationSeconds = 45),
                    set(idx * 10 + 4, idx + 1L, 4L, "Esteira", equipment = "Esteira", weightKg = 0.0, reps = 0, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, durationSeconds = 1200, distanceKm = 2.5)
                )
            )
        }

        val summary = WorkoutHistoryAiSummaryBuilder.buildSummary(
            sessions = sessions,
            catalogByExerciseId = sampleCatalog(),
            window = HistoryWindow.TWO_WEEKS,
            today = today,
            zoneId = zoneId
        )!!
        assertEquals(6, summary.totalSessions)
        assertEquals(1, summary.shortSessionCount)
        assertEquals(2, summary.distinctPlanCount)
        assertEquals(5, summary.recentTimeline.size)
        assertEquals(today, summary.recentTimeline.first().date)
        assertEquals(52L, summary.medianDurationMinutes) // sorted: 10,45,50,55,60,65 -> (50+55)/2 = 52
        assertEquals(10L, summary.minDurationMinutes)
        assertEquals(65L, summary.maxDurationMinutes)
        assertTrue(summary.dataQualityNotes.any { it.contains("inferior a 15 min") })
        assertTrue(summary.dataQualityNotes.any { it.contains("2 planos diferentes") })
        assertTrue(summary.dataQualityNotes.any { it.contains("RIR não registrado em nenhuma série") })

        val bodyweight = summary.exercises.single { it.trackingType == ExerciseTrackingType.BODYWEIGHT_REPS }
        assertNull(bodyweight.latestWeightKg)
        assertEquals(15, bodyweight.repsMin)

        val duration = summary.exercises.single { it.trackingType == ExerciseTrackingType.DURATION }
        assertNull(duration.repsMin)
        assertEquals(45, duration.durationMinSeconds)

        val cardio = summary.exercises.single { it.trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE }
        assertEquals(1200, cardio.durationMinSeconds)
        assertEquals(2.5, cardio.distanceMinKm!!, 0.001)
    }

    @Test
    fun `truncates exercises beyond max limit deterministically and handles negative duration`() {
        val manySets = (1..35).map { idx ->
            set(
                id = idx.toLong(),
                sessionId = 1L,
                exerciseId = null,
                name = "Exercicio ${idx.toString().padStart(2, '0')}",
                order = idx,
                restSeconds = 60 + idx
            )
        }
        val start = epochAt(today, 18, 0)
        val inverted = SessionWithSets(
            session = WorkoutSessionEntity(1L, 1L, 10L, "Treino", start, start - 5_000L),
            sets = manySets
        )
        val summary = WorkoutHistoryAiSummaryBuilder.buildSummary(
            sessions = listOf(inverted),
            catalogByExerciseId = emptyMap(),
            window = HistoryWindow.EIGHT_WEEKS,
            today = today,
            zoneId = zoneId
        )!!
        assertEquals(0L, summary.medianDurationMinutes)
        assertEquals(WorkoutHistoryAiSummaryBuilder.MAX_EXERCISES_IN_PROMPT, summary.exercises.size)
        assertEquals(5, summary.omittedExerciseCount)
        assertTrue(summary.dataQualityNotes.any { it.contains("5 exercício(s) adicional(is) omitido(s)") })
    }
}
