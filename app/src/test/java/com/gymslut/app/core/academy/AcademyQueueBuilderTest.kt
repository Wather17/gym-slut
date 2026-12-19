package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class AcademyQueueBuilderTest {

    private val eq1 = EquipmentEntity(1L, "Banco Reto", EquipmentCategory.BENCH_RACK)
    private val eq2 = EquipmentEntity(2L, "Polia Alta", EquipmentCategory.CABLE)
    private val eq3 = EquipmentEntity(3L, "Hack Machine", EquipmentCategory.MACHINE)

    private val ex1 = ExerciseWithEquipment(
        ExerciseEntity(10L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
        eq1.name,
        eq1.category
    )
    private val ex2 = ExerciseWithEquipment(
        ExerciseEntity(20L, "Puxada Frontal", MuscleGroup.BACK, MuscleGroup.BICEPS, 2L),
        eq2.name,
        eq2.category
    )
    private val ex3 = ExerciseWithEquipment(
        ExerciseEntity(30L, "Agachamento Hack", MuscleGroup.QUADS, MuscleGroup.GLUTES, 3L),
        eq3.name,
        eq3.category
    )

    private val equipmentById = mapOf(1L to eq1, 2L to eq2, 3L to eq3)
    private val exercisesById = mapOf(10L to ex1, 20L to ex2, 30L to ex3)

    @Test
    fun buildDailyQueue_ordersDueFirstIntradayIncludedAndDoesNotReduceNewQuota() {
        val now = 1_700_000_000_000L
        val dueOldest = card(1L, AcademyCardCategory.EXERCISE, 10L, state = AcademyCardState.REVIEW, dueEpochMs = now - 3_600_000L)
        val dueIntraday = card(2L, AcademyCardCategory.EXERCISE, 20L, state = AcademyCardState.LEARNING, dueEpochMs = now - 60_000L)
        val futureCard = card(3L, AcademyCardCategory.EXERCISE, 30L, state = AcademyCardState.REVIEW, dueEpochMs = now + 600_000L)
        val new1 = card(4L, AcademyCardCategory.EQUIPMENT, 1L, state = AcademyCardState.NEW, dueEpochMs = now)
        val new2 = card(5L, AcademyCardCategory.EQUIPMENT, 2L, state = AcademyCardState.NEW, dueEpochMs = now)
        val new3 = card(6L, AcademyCardCategory.EQUIPMENT, 3L, state = AcademyCardState.NEW, dueEpochMs = now)
        val archivedDue = card(7L, AcademyCardCategory.EQUIPMENT, 1L, state = AcademyCardState.REVIEW, dueEpochMs = now - 1_000L, status = AcademyCardStatus.ARCHIVED)
        val orphanDue = card(8L, AcademyCardCategory.EQUIPMENT, 999L, state = AcademyCardState.REVIEW, dueEpochMs = now - 1_000L)

        val queue = AcademyQueueBuilder.buildDailyQueue(
            cards = listOf(dueIntraday, dueOldest, futureCard, new3, new2, new1, archivedDue, orphanDue),
            nowEpochMs = now,
            dailyNewLimit = 2,
            newReviewedToday = 0,
            equipmentById = equipmentById,
            exercisesById = exercisesById
        )

        // Due cards come first, sorted by dueEpochMs ascending; archived & orphan excluded
        assertEquals(listOf(1L, 2L), queue.dueCards.map { it.id })
        // Due cards do NOT consume dailyNewLimit -> 2 new cards still returned
        assertEquals(2, queue.newCards.size)
        assertEquals(2, queue.remainingNewQuota)
        assertEquals(listOf(1L, 2L) + queue.newCards.map { it.id }, queue.orderedCards.map { it.id })
        assertEquals(now + 600_000L, queue.nextUpcomingDueEpochMs)
        // FSRS due timestamps untouched
        assertEquals(now - 3_600_000L, queue.dueCards[0].dueEpochMs)
        assertEquals(now - 60_000L, queue.dueCards[1].dueEpochMs)

        // When 1 new card was already reviewed today, only 1 remaining new card enters queue
        val afterOneNew = AcademyQueueBuilder.buildDailyQueue(
            cards = listOf(dueIntraday, dueOldest, new1, new2, new3),
            nowEpochMs = now,
            dailyNewLimit = 2,
            newReviewedToday = 1,
            equipmentById = equipmentById,
            exercisesById = exercisesById
        )
        assertEquals(1, afterOneNew.remainingNewQuota)
        assertEquals(1, afterOneNew.newCards.size)
        assertEquals(2, afterOneNew.dueCards.size)
    }

    @Test
    fun buildDailyQueue_prioritizesNextWorkoutThenHistoryFrequencyThenNameId() {
        val now = 1_700_000_000_000L
        val cards = listOf(
            card(101L, AcademyCardCategory.EXERCISE, 10L, state = AcademyCardState.NEW, dueEpochMs = now), // Supino Reto (tier 2)
            card(102L, AcademyCardCategory.EXERCISE, 20L, state = AcademyCardState.NEW, dueEpochMs = now), // Puxada Frontal (tier 1 - history)
            card(103L, AcademyCardCategory.EXERCISE, 30L, state = AcademyCardState.NEW, dueEpochMs = now), // Agachamento Hack (tier 0 - next workout)
            card(104L, AcademyCardCategory.EQUIPMENT, 3L, state = AcademyCardState.NEW, dueEpochMs = now), // Hack Machine (tier 0 - next workout equip)
            card(105L, AcademyCardCategory.EQUIPMENT, 1L, state = AcademyCardState.NEW, dueEpochMs = now)  // Banco Reto (tier 2)
        )

        val nextWorkout = AcademyNextWorkoutContext(
            templateName = "Treino C — Pernas",
            orderedExerciseIds = listOf(30L),
            orderedEquipmentIds = listOf(3L)
        )
        val historySets = listOf(
            SessionSetEntity(1L, 1L, 20L, "Puxada Frontal", "Polia Alta", 0, 1, 50.0, 10, true),
            SessionSetEntity(2L, 1L, 20L, "Puxada Frontal", "Polia Alta", 0, 2, 50.0, 10, true)
        )

        val queue = AcademyQueueBuilder.buildDailyQueue(
            cards = cards,
            nowEpochMs = now,
            dailyNewLimit = 10,
            newReviewedToday = 0,
            equipmentById = equipmentById,
            exercisesById = exercisesById,
            nextWorkout = nextWorkout,
            historySessionSets = historySets
        )

        // Tier 0 (Agachamento Hack + Hack Machine) -> Tier 1 (Puxada Frontal) -> Tier 2 (Banco Reto, Supino Reto)
        assertEquals(listOf(103L, 104L, 102L, 105L, 101L), queue.newCards.map { it.id })
    }

    @Test
    fun resolveNextWorkoutContext_respectsWeeklyScheduleCircularAndFallsBackToTemplateOrder() {
        val tplA = WorkoutTemplateEntity(100L, 1L, "Treino A", 0)
        val tplB = WorkoutTemplateEntity(200L, 1L, "Treino B", 1)
        val detailsA = listOf(
            WorkoutExerciseDetail(1L, 100L, 10L, 0, 3, 10, 60, "Supino Reto", "Banco Reto")
        )
        val detailsB = listOf(
            WorkoutExerciseDetail(2L, 200L, 30L, 0, 3, 10, 90, "Agachamento Hack", "Hack Machine"),
            WorkoutExerciseDetail(3L, 200L, 20L, 1, 3, 12, 60, "Puxada Frontal", "Polia Alta")
        )
        val schedule = listOf(
            WeeklyScheduleEntity(1L, 1, 100L), // Segunda = Treino A
            WeeklyScheduleEntity(1L, 5, 200L)  // Sexta = Treino B
        )

        // Today is Wednesday (3) -> next scheduled workout is Friday (5) = Treino B
        val wedNext = AcademyQueueBuilder.resolveNextWorkoutContext(
            todayDayOfWeek = 3,
            schedule = schedule,
            templates = listOf(tplA, tplB),
            exercisesByTemplateId = mapOf(100L to detailsA, 200L to detailsB),
            exercisesById = exercisesById
        )
        assertEquals("Treino B", wedNext.templateName)
        assertEquals(listOf(30L, 20L), wedNext.orderedExerciseIds)
        assertEquals(listOf(3L, 2L), wedNext.orderedEquipmentIds)

        // Today is Saturday (6) -> wraps around to Monday (1) = Treino A
        val satNext = AcademyQueueBuilder.resolveNextWorkoutContext(
            todayDayOfWeek = 6,
            schedule = schedule,
            templates = listOf(tplA, tplB),
            exercisesByTemplateId = mapOf(100L to detailsA, 200L to detailsB),
            exercisesById = exercisesById
        )
        assertEquals("Treino A", satNext.templateName)
        assertEquals(listOf(10L), satNext.orderedExerciseIds)

        // Empty schedule falls back to first template by orderIndex
        val fallback = AcademyQueueBuilder.resolveNextWorkoutContext(
            todayDayOfWeek = 3,
            schedule = emptyList(),
            templates = listOf(tplB, tplA),
            exercisesByTemplateId = mapOf(100L to detailsA, 200L to detailsB),
            exercisesById = exercisesById
        )
        assertEquals("Treino A", fallback.templateName)

        // No templates -> empty context
        val none = AcademyQueueBuilder.resolveNextWorkoutContext(
            todayDayOfWeek = 3,
            schedule = emptyList(),
            templates = emptyList(),
            exercisesByTemplateId = emptyMap(),
            exercisesById = exercisesById
        )
        assertNull(none.templateName)
        assertTrue(none.orderedExerciseIds.isEmpty())
    }

    @Test
    fun buildDailyQueue_acceptsCuratedCategoriesPrioritizesAccessoriesAndFiltersUnknownKeys() {
        val now = 1_700_000_000_000L
        val halteres = EquipmentEntity(4L, "Halteres", EquipmentCategory.FREE_WEIGHT)
        val step = EquipmentEntity(5L, "Step", EquipmentCategory.OTHER)
        val eqMap = equipmentById + (4L to halteres) + (5L to step)
        val exStep = ExerciseWithEquipment(
            ExerciseEntity(40L, "Panturrilha Unilateral no Step", MuscleGroup.CALVES, null, 5L),
            step.name,
            step.category
        )
        val exMap = exercisesById + (40L to exStep)

        val validAccessory = AcademyCardEntity(
            id = 201L,
            stableKey = "accessory:halteres",
            sourceType = AcademyCardSourceType.EQUIPMENT,
            sourceId = 4L,
            category = AcademyCardCategory.ACCESSORY,
            state = AcademyCardState.NEW,
            dueEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val historyAccessory = AcademyCardEntity(
            id = 207L,
            stableKey = "accessory:step",
            sourceType = AcademyCardSourceType.EQUIPMENT,
            sourceId = 5L,
            category = AcademyCardCategory.ACCESSORY,
            state = AcademyCardState.NEW,
            dueEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val validAnatomy = AcademyCardEntity(
            id = 202L,
            stableKey = "anatomy:CHEST",
            sourceType = AcademyCardSourceType.ANATOMY,
            sourceId = null,
            category = AcademyCardCategory.ANATOMY,
            state = AcademyCardState.NEW,
            dueEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val validTerm = AcademyCardEntity(
            id = 203L,
            stableKey = "term:serie",
            sourceType = AcademyCardSourceType.TERMINOLOGY,
            sourceId = null,
            category = AcademyCardCategory.TERMINOLOGY,
            state = AcademyCardState.NEW,
            dueEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        val orphanAccessory = validAccessory.copy(id = 204L, sourceId = 999L)
        val unknownTerm = validTerm.copy(id = 205L, stableKey = "term:desconhecido")
        val unknownAnatomy = validAnatomy.copy(id = 206L, stableKey = "anatomy:INVALID")

        val nextWorkout = AcademyNextWorkoutContext(
            templateName = "Treino com Halteres",
            orderedEquipmentIds = listOf(4L)
        )
        val historySets = listOf(
            SessionSetEntity(10L, 1L, 40L, "Panturrilha Unilateral no Step", "Step", 0, 1, 0.0, 15, true)
        )

        val queue = AcademyQueueBuilder.buildDailyQueue(
            cards = listOf(validTerm, validAnatomy, historyAccessory, validAccessory, orphanAccessory, unknownTerm, unknownAnatomy),
            nowEpochMs = now,
            dailyNewLimit = 10,
            newReviewedToday = 0,
            equipmentById = eqMap,
            exercisesById = exMap,
            nextWorkout = nextWorkout,
            historySessionSets = historySets
        )

        // NextWorkout accessory (tier 0) -> History accessory (tier 1) -> Anatomy ("Peito") and Terminology ("Série") (tier 2)
        assertEquals(listOf(201L, 207L, 202L, 203L), queue.newCards.map { it.id })
    }

    @Test
    fun localCivilDayBounds_spansExactlyLocalMidnightToNextMidnight() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val midday = Instant.parse("2026-12-19T15:30:00Z").toEpochMilli()
        val (start, end) = AcademyQueueBuilder.localCivilDayBounds(midday, zone)

        assertEquals(Instant.parse("2026-12-19T03:00:00Z").toEpochMilli(), start)
        assertEquals(Instant.parse("2026-12-20T03:00:00Z").toEpochMilli(), end)
    }

    private fun card(
        id: Long,
        category: AcademyCardCategory,
        sourceId: Long,
        state: AcademyCardState,
        dueEpochMs: Long,
        status: AcademyCardStatus = AcademyCardStatus.ACTIVE
    ): AcademyCardEntity {
        val sourceType = when (category) {
            AcademyCardCategory.EQUIPMENT -> AcademyCardSourceType.EQUIPMENT
            AcademyCardCategory.EXERCISE -> AcademyCardSourceType.EXERCISE
            AcademyCardCategory.MUSCLE_GROUP -> AcademyCardSourceType.MUSCLE_GROUP
            else -> AcademyCardSourceType.TERMINOLOGY
        }
        return AcademyCardEntity(
            id = id,
            stableKey = "${sourceType.name.lowercase()}:$sourceId:${category.name.lowercase()}:$id",
            sourceType = sourceType,
            sourceId = sourceId,
            category = category,
            status = status,
            state = state,
            dueEpochMs = dueEpochMs,
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 1_000L
        )
    }
}
