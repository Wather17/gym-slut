package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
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
        val expectedAccessoryCount = AcademyAccessoryGuideSeedData.defaultGuides.size
        val expectedAnatomyCount = AcademyAnatomySeedData.defaultEntries.size
        val expectedTerminologyCount = AcademyTerminologySeedData.defaultTerms.size
        val expectedTotal = expectedEquipmentCount +
            expectedExerciseCount * 2 +
            expectedAccessoryCount +
            expectedAnatomyCount +
            expectedTerminologyCount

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
            expectedAccessoryCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.ACCESSORY }
        )
        assertEquals(
            expectedAnatomyCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.ANATOMY }
        )
        assertEquals(
            expectedTerminologyCount,
            firstPlan.cardsToInsert.count { it.category == AcademyCardCategory.TERMINOLOGY }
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
        assertTrue(secondPlan.cardsToRebind.isEmpty())
    }

    @Test
    fun computeSyncPlan_preservesProgressOnRenameArchivesDeletedAndRebindsRecreatedAccessories() {
        val eq1 = EquipmentEntity(1L, "Supino Reto", EquipmentCategory.BENCH_RACK)
        val eq2 = EquipmentEntity(2L, "Polia Alta", EquipmentCategory.CABLE)
        val halteres = EquipmentEntity(3L, "Halteres", EquipmentCategory.FREE_WEIGHT)
        val stepRecreated = EquipmentEntity(99L, "Step", EquipmentCategory.OTHER)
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
            AcademyCardEntity(
                id = 104L,
                stableKey = "accessory:halteres",
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = 3L,
                category = AcademyCardCategory.ACCESSORY,
                status = AcademyCardStatus.ACTIVE,
                state = AcademyCardState.REVIEW,
                stability = 9.0,
                difficulty = 4.5,
                reps = 3,
                dueEpochMs = now + 86_400_000L,
                createdAtEpochMs = now - 5_000L,
                updatedAtEpochMs = now - 1_000L
            ),
            AcademyCardEntity(
                id = 105L,
                stableKey = "accessory:step",
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = 55L, // old deleted equipment id
                category = AcademyCardCategory.ACCESSORY,
                status = AcademyCardStatus.ARCHIVED,
                state = AcademyCardState.REVIEW,
                stability = 6.0,
                difficulty = 5.0,
                reps = 2,
                dueEpochMs = now + 86_400_000L,
                createdAtEpochMs = now - 5_000L,
                updatedAtEpochMs = now - 1_000L
            ),
            AcademyCardEntity(
                id = 106L,
                stableKey = "term:obsoleto",
                sourceType = AcademyCardSourceType.TERMINOLOGY,
                sourceId = null,
                category = AcademyCardCategory.TERMINOLOGY,
                status = AcademyCardStatus.ACTIVE,
                dueEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )

        // Rename eq1 and halteres, delete eq2, recreate Step with new id 99L, keep ex1
        val renamedEq1 = eq1.copy(name = "Banco de Supino Olímpico")
        val renamedHalteres = halteres.copy(name = "Halteres Sextavados")
        val plan = AcademyCardGenerator.computeSyncPlan(
            equipment = listOf(renamedEq1, renamedHalteres, stepRecreated),
            exercises = listOf(ex1),
            existingCards = existing,
            nowEpochMs = now + 1_000L,
            accessoryGuides = AcademyAccessoryGuideSeedData.defaultGuides,
            anatomyEntries = listOf(AcademyAnatomySeedData.defaultEntries.first()),
            terminologyEntries = listOf(AcademyTerminologySeedData.defaultTerms.first())
        )

        // Renamed eq1 and renamed halteres accessory are NOT duplicated or archived
        assertFalse(plan.cardsToInsert.any { it.stableKey == "accessory:halteres" })
        assertFalse(plan.cardIdsToArchive.contains(104L))
        // Deleted eq2 and retired terminology card archived
        assertEquals(listOf(102L, 106L), plan.cardIdsToArchive)
        // Archived exercise card reactivated
        assertEquals(listOf(103L), plan.cardIdsToReactivate)
        // Recreated Step accessory rebound to new equipment id 99L preserving FSRS stability
        assertEquals(1, plan.cardsToRebind.size)
        val reboundStep = plan.cardsToRebind.single()
        assertEquals(105L, reboundStep.id)
        assertEquals(99L, reboundStep.sourceId)
        assertEquals(AcademyCardStatus.ACTIVE, reboundStep.status)
        assertEquals(6.0, reboundStep.stability, 1e-6)
        // Expected inserts: equipment:3, equipment:99, muscle_group:10, 1 anatomy, 1 terminology
        assertEquals(
            setOf(
                "equipment:3:equipment",
                "equipment:99:equipment",
                "muscle_group:10:muscle_group",
                AcademyAnatomySeedData.defaultEntries.first().stableKey,
                AcademyTerminologySeedData.defaultTerms.first().stableKey
            ),
            plan.cardsToInsert.map { it.stableKey }.toSet()
        )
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
