package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AcademyCardGeneratorTest {

    @Test
    fun computeSyncPlan_generatesAllDefaultAndCustomCatalogCardsIdempotently() {
        val equipment = CatalogSeedData.defaultEquipment.mapIndexed { idx, seed ->
            EquipmentEntity(
                id = (idx + 1).toLong(),
                name = seed.name,
                category = seed.category,
                notes = seed.notes
            )
        } + EquipmentEntity(
            id = 500L,
            name = "Belt Squat Custom",
            category = EquipmentCategory.MACHINE,
            isCustom = true
        )
        val equipmentByName = equipment.associateBy { it.name }

        val exercises = CatalogSeedData.defaultExercises.mapIndexed { idx, seed ->
            val eq = equipmentByName.getValue(seed.equipmentName)
            ExerciseWithEquipment(
                exercise = ExerciseEntity(
                    id = (idx + 1).toLong(),
                    name = seed.name,
                    primaryMuscle = seed.primaryMuscle,
                    secondaryMuscle = seed.secondaryMuscle,
                    equipmentId = eq.id,
                    notes = seed.notes,
                    trackingType = seed.trackingType
                ),
                equipmentName = eq.name,
                equipmentCategory = eq.category,
                equipmentNotes = eq.notes
            )
        } + ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 900L,
                name = "Belt Squat Profundo",
                primaryMuscle = MuscleGroup.QUADS,
                secondaryMuscle = MuscleGroup.GLUTES,
                equipmentId = 500L,
                isCustom = true
            ),
            equipmentName = "Belt Squat Custom",
            equipmentCategory = EquipmentCategory.MACHINE
        )

        val now = 1_700_000_000_000L
        val firstPlan = AcademyCardGenerator.computeSyncPlan(
            equipment = equipment,
            exercises = exercises,
            existingCards = emptyList(),
            nowEpochMs = now
        )

        val expectedEquipmentCount = CatalogSeedData.defaultEquipment.size + 1
        val expectedExerciseCount = CatalogSeedData.defaultExercises.size + 1
        val expectedTotal = expectedEquipmentCount + expectedExerciseCount * 2

        assertTrue(firstPlan.hasChanges)
        assertEquals(expectedTotal, firstPlan.cardsToInsert.size)
        assertEquals(
            expectedEquipmentCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.EQUIPMENT }
        )
        assertEquals(
            expectedExerciseCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.EXERCISE }
        )
        assertEquals(
            expectedExerciseCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.MUSCLE_GROUP }
        )
        assertEquals(
            expectedTotal,
            firstPlan.cardsToInsert.map { it.stableKey }.toSet().size
        )

        // Running again with persisted cards is a no-op
        val persisted = firstPlan.cardsToInsert.mapIndexed { i, card -> card.copy(id = (i + 1).toLong()) }
        val secondPlan = AcademyCardGenerator.computeSyncPlan(
            equipment = equipment,
            exercises = exercises,
            existingCards = persisted,
            nowEpochMs = now + 60_000L
        )
        assertFalse(secondPlan.hasChanges)
        assertTrue(secondPlan.cardsToInsert.isEmpty())
        assertTrue(secondPlan.cardIdsToArchive.isEmpty())
        assertTrue(secondPlan.cardIdsToReactivate.isEmpty())
    }

    @Test
    fun computeSyncPlan_preservesProgressOnRenameAndArchivesDeletedItemsWithoutTouchingOtherCategories() {
        val eq1 = EquipmentEntity(1L, "Supino Reto", EquipmentCategory.BENCH_RACK)
        val eq2 = EquipmentEntity(2L, "Polia Alta", EquipmentCategory.CABLE)
        val ex1 = ExerciseWithEquipment(
            exercise = ExerciseEntity(10L, "Supino Reto com Barra", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
            equipmentName = eq1.name,
            equipmentCategory = eq1.category
        )
        val now = 1_700_000_000_000L

        val existing = listOf(
            AcademyCardEntity(
                id = 101L,
                stableKey = AcademyCardGenerator.buildStableKey(
                    AcademyCardSourceType.EQUIPMENT,
                    1L,
                    AcademyCardCategory.EQUIPMENT
                ),
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = 1L,
                category = AcademyCardCategory.EQUIPMENT,
                status = AcademyCardStatus.ACTIVE,
                state = AcademyCardState.REVIEW,
                stability = 12.5,
                difficulty = 4.2,
                reps = 5,
                dueEpochMs = now + 86_400_000L,
                createdAtEpochMs = now - 10_000L,
                updatedAtEpochMs = now - 5_000L
            ),
            AcademyCardEntity(
                id = 102L,
                stableKey = AcademyCardGenerator.buildStableKey(
                    AcademyCardSourceType.EQUIPMENT,
                    2L,
                    AcademyCardCategory.EQUIPMENT
                ),
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = 2L,
                category = AcademyCardCategory.EQUIPMENT,
                status = AcademyCardStatus.ACTIVE,
                dueEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ),
            AcademyCardEntity(
                id = 103L,
                stableKey = AcademyCardGenerator.buildStableKey(
                    AcademyCardSourceType.EXERCISE,
                    10L,
                    AcademyCardCategory.EXERCISE
                ),
                sourceType = AcademyCardSourceType.EXERCISE,
                sourceId = 10L,
                category = AcademyCardCategory.EXERCISE,
                status = AcademyCardStatus.ARCHIVED,
                dueEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ),
            // Future Slice 4/4 card must NOT be archived by catalog sync
            AcademyCardEntity(
                id = 104L,
                stableKey = "terminology:1:terminology",
                sourceType = AcademyCardSourceType.TERMINOLOGY,
                sourceId = 1L,
                category = AcademyCardCategory.TERMINOLOGY,
                status = AcademyCardStatus.ACTIVE,
                dueEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )

        // Rename eq1, delete eq2, keep ex1
        val renamedEq1 = eq1.copy(name = "Banco de Supino Olímpico")
        val plan = AcademyCardGenerator.computeSyncPlan(
            equipment = listOf(renamedEq1),
            exercises = listOf(ex1),
            existingCards = existing,
            nowEpochMs = now + 1_000L
        )

        // Only MUSCLE_GROUP for ex1 needs insertion; renamed eq1 is NOT duplicated
        assertEquals(1, plan.cardsToInsert.size)
        assertEquals(AcademyCardCategory.MUSCLE_GROUP, plan.cardsToInsert.single().category)
        assertEquals(10L, plan.cardsToInsert.single().sourceId)
        // Archived exercise card reactivated
        assertEquals(listOf(103L), plan.cardIdsToReactivate)
        // Deleted eq2 archived; terminology card untouched
        assertEquals(listOf(102L), plan.cardIdsToArchive)
    }

    @Test
    fun buildStableKey_andValidationRejectInvalidInputs() {
        assertEquals(
            "equipment:7:equipment",
            AcademyCardGenerator.buildStableKey(
                AcademyCardSourceType.EQUIPMENT,
                7L,
                AcademyCardCategory.EQUIPMENT
            )
        )
        try {
            AcademyCardGenerator.buildStableKey(
                AcademyCardSourceType.EQUIPMENT,
                0L,
                AcademyCardCategory.EQUIPMENT
            )
            fail("sourceId <= 0 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            AcademyCardGenerator.computeSyncPlan(emptyList(), emptyList(), emptyList(), -1L)
            fail("nowEpochMs < 0 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
    }
}
