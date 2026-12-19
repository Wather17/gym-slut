package com.gymslut.app.core.academy

import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologyEntry
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AcademyFallbackPromptBuilderTest {

    @Test
    fun equipmentCard_usesCustomPhotoWhenAvailableAndNeverRendersPlaceholder() {
        val fakeFile = File("/tmp/custom_leg_press.jpg")
        val eq = EquipmentEntity(
            id = 1L,
            name = "Leg Press 45°",
            category = EquipmentCategory.MACHINE,
            notes = "Empurre a plataforma com os pés firmes no Leg Press 45°",
            customImagePath = "equipment/leg_press.jpg"
        )

        val withPhoto = AcademyFallbackPromptBuilder.buildEquipmentContent(
            equipment = eq,
            fileResolver = { path -> if (path != null) fakeFile else null }
        )
        assertFalse(withPhoto.isTextFallbackMode)
        assertTrue(withPhoto.mediaImage is ResolvedCatalogImage.LocalFile)
        assertTrue(withPhoto.mediaImage!!.isRealOrEmbedded)
        assertTrue(withPhoto.fallbackClues.isEmpty())
        assertEquals("Leg Press 45°", withPhoto.answerTitle)

        val withoutPhoto = AcademyFallbackPromptBuilder.buildEquipmentContent(
            equipment = eq.copy(customImagePath = null),
            fileResolver = { null }
        )
        assertTrue(withoutPhoto.isTextFallbackMode)
        assertNull(withoutPhoto.mediaImage)
        assertTrue(withoutPhoto.fallbackClues.isNotEmpty())
        val normAnswer = AcademyFallbackPromptBuilder.normalizeForComparison(eq.name)
        withoutPhoto.fallbackClues.forEach { clue ->
            val normClue = AcademyFallbackPromptBuilder.normalizeForComparison(clue)
            assertFalse("Dica vazou nome do aparelho: $clue", normClue.contains(normAnswer))
        }
    }

    @Test
    fun exerciseCard_neverInheritsEquipmentPhotoAndUsesOwnPhotoOnly() {
        val equipmentPhoto = File("/tmp/equipment_only.jpg")
        val exercisePhoto = File("/tmp/exercise_own.jpg")

        val itemWithOnlyEquipmentPhoto = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 10L,
                name = "Supino Máquina",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscle = MuscleGroup.TRICEPS,
                equipmentId = 2L,
                notes = "Empurre à frente mantendo escápulas firmes no Supino Máquina",
                customImagePath = null,
                trackingType = ExerciseTrackingType.WEIGHT_REPS
            ),
            equipmentName = "Supino Máquina",
            equipmentCategory = EquipmentCategory.MACHINE,
            equipmentCustomImagePath = "equipment/supino_maquina.jpg"
        )

        val fallback = AcademyFallbackPromptBuilder.buildExerciseContent(
            item = itemWithOnlyEquipmentPhoto,
            fileResolver = { path ->
                when (path) {
                    "equipment/supino_maquina.jpg" -> equipmentPhoto
                    "exercises/supino_own.jpg" -> exercisePhoto
                    else -> null
                }
            }
        )
        assertTrue(fallback.isTextFallbackMode)
        assertNull("Exercício nunca deve herdar foto isolada do aparelho", fallback.mediaImage)
        assertTrue(fallback.fallbackClues.any { it.contains("Peito") })
        assertTrue(fallback.fallbackClues.any { it.contains("Tríceps") })
        assertTrue(fallback.fallbackClues.any { it.contains("Carga × Repetições") })
        // Equipment name matches exercise name -> must NOT leak "Supino Máquina" in front clues
        val normName = AcademyFallbackPromptBuilder.normalizeForComparison("Supino Máquina")
        fallback.fallbackClues.forEach { clue ->
            assertFalse(
                "Nome do exercício vazou na frente: $clue",
                AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normName)
            )
        }

        val withOwnPhoto = AcademyFallbackPromptBuilder.buildExerciseContent(
            item = itemWithOnlyEquipmentPhoto.copy(
                exercise = itemWithOnlyEquipmentPhoto.exercise.copy(customImagePath = "exercises/supino_own.jpg")
            ),
            fileResolver = { path -> if (path == "exercises/supino_own.jpg") exercisePhoto else null }
        )
        assertFalse(withOwnPhoto.isTextFallbackMode)
        assertEquals(ResolvedCatalogImage.LocalFile(exercisePhoto, inherited = false), withOwnPhoto.mediaImage)
    }

    @Test
    fun muscleGroupCard_showsExerciseNameOnFrontAndPrimarySecondaryMusclesOnBack() {
        val itemWithSecondary = ExerciseWithEquipment(
            exercise = ExerciseEntity(
                id = 1L,
                name = "Supino Reto com Barra",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscle = MuscleGroup.TRICEPS,
                equipmentId = 1L
            ),
            equipmentName = "Supino Reto",
            equipmentCategory = EquipmentCategory.BENCH_RACK
        )
        val content = AcademyFallbackPromptBuilder.buildMuscleGroupContent(itemWithSecondary)
        assertFalse(content.isTextFallbackMode)
        assertNull(content.mediaImage)
        assertEquals("Supino Reto com Barra", content.promptHeadline)
        assertEquals("Peito", content.answerTitle)
        assertTrue(content.answerDetails.any { it.contains("Peito") })
        assertTrue(content.answerDetails.any { it.contains("Tríceps") })

        val itemWithoutSecondary = itemWithSecondary.copy(
            exercise = itemWithSecondary.exercise.copy(secondaryMuscle = null)
        )
        val contentSingle = AcademyFallbackPromptBuilder.buildMuscleGroupContent(itemWithoutSecondary)
        assertFalse(contentSingle.answerDetails.any { it.contains("secundário", ignoreCase = true) })
    }

    @Test
    fun defaultSeedCatalog_neverLeaksAnswerNameInAnyTextFallbackFront() {
        val equipment = CatalogSeedData.defaultEquipment.mapIndexed { idx, seed ->
            EquipmentEntity(
                id = (idx + 1).toLong(),
                name = seed.name,
                category = seed.category,
                notes = seed.notes
            )
        }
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
        }
        val exercisesByEquipmentId = exercises.groupBy { it.exercise.equipmentId }

        equipment.forEach { eq ->
            val content = AcademyFallbackPromptBuilder.buildEquipmentContent(
                equipment = eq,
                linkedExercises = exercisesByEquipmentId[eq.id].orEmpty(),
                fileResolver = { null }
            )
            assertTrue(content.isTextFallbackMode)
            assertNull(content.mediaImage)
            assertTrue("Aparelho ${eq.name} deve ter pistas textuais", content.fallbackClues.isNotEmpty())
            val normAnswer = AcademyFallbackPromptBuilder.normalizeForComparison(eq.name)
            content.fallbackClues.forEach { clue ->
                assertFalse(
                    "Vazamento no aparelho '${eq.name}' -> dica: '$clue'",
                    AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normAnswer)
                )
            }
        }

        exercises.forEach { ex ->
            val content = AcademyFallbackPromptBuilder.buildExerciseContent(
                item = ex,
                fileResolver = { null }
            )
            assertTrue(content.isTextFallbackMode)
            assertNull(content.mediaImage)
            assertTrue("Exercício ${ex.exercise.name} deve ter pistas textuais", content.fallbackClues.isNotEmpty())
            val normAnswer = AcademyFallbackPromptBuilder.normalizeForComparison(ex.exercise.name)
            content.fallbackClues.forEach { clue ->
                assertFalse(
                    "Vazamento no exercício '${ex.exercise.name}' -> dica: '$clue'",
                    AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normAnswer)
                )
            }
        }
    }

    @Test
    fun accessoryCard_reusesRealEquipmentPhotoOrTextFallbackWithPurposeAndNeverLeaksName() {
        val fakePhoto = File("/tmp/custom_kettlebell.jpg")
        val kettlebell = EquipmentEntity(
            id = 42L,
            name = "Kettlebell",
            category = EquipmentCategory.FREE_WEIGHT,
            notes = "Alça firme",
            customImagePath = "equipment/kettlebell.jpg"
        )
        val guide = requireNotNull(AcademyAccessoryGuideSeedData.findByStableKey("accessory:kettlebell"))
        val swing = ExerciseWithEquipment(
            exercise = ExerciseEntity(200L, "Kettlebell Swing", MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, 42L),
            equipmentName = kettlebell.name,
            equipmentCategory = kettlebell.category
        )
        val goblet = ExerciseWithEquipment(
            exercise = ExerciseEntity(201L, "Agachamento Taça (Goblet)", MuscleGroup.QUADS, MuscleGroup.GLUTES, 42L),
            equipmentName = kettlebell.name,
            equipmentCategory = kettlebell.category
        )

        val withPhoto = AcademyFallbackPromptBuilder.buildAccessoryContent(
            equipment = kettlebell,
            guide = guide,
            linkedExercises = listOf(swing, goblet),
            fileResolver = { path -> if (path != null) fakePhoto else null }
        )
        assertFalse(withPhoto.isTextFallbackMode)
        assertTrue(withPhoto.mediaImage is ResolvedCatalogImage.LocalFile)
        assertEquals("Kettlebell", withPhoto.answerTitle)
        assertTrue(withPhoto.answerDetails.any { it.startsWith("Finalidade:") })
        assertTrue(withPhoto.answerDetails.any { it.startsWith("Uso seguro:") })
        assertTrue(withPhoto.answerDetails.any { it.contains("Agachamento Taça") })

        val withoutPhoto = AcademyFallbackPromptBuilder.buildAccessoryContent(
            equipment = kettlebell.copy(customImagePath = null),
            guide = guide,
            linkedExercises = listOf(swing, goblet),
            fileResolver = { null }
        )
        assertTrue(withoutPhoto.isTextFallbackMode)
        assertNull(withoutPhoto.mediaImage)
        assertTrue(withoutPhoto.fallbackClues.isNotEmpty())
        val normAnswer = AcademyFallbackPromptBuilder.normalizeForComparison(kettlebell.name)
        withoutPhoto.fallbackClues.forEach { clue ->
            assertFalse(
                "Dica de acessório vazou nome '${kettlebell.name}': $clue",
                AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normAnswer)
            )
        }

        // All 12 default accessories (including "Peso Corporal") render clean text fallback without name leaks
        AcademyAccessoryGuideSeedData.defaultGuides.forEachIndexed { idx, defaultGuide ->
            val eq = EquipmentEntity(
                id = (idx + 1).toLong(),
                name = defaultGuide.equipmentName,
                category = defaultGuide.expectedCategory
            )
            val content = AcademyFallbackPromptBuilder.buildAccessoryContent(
                equipment = eq,
                guide = defaultGuide,
                fileResolver = { null }
            )
            assertTrue(content.isTextFallbackMode)
            assertNull(content.mediaImage)
            assertTrue(content.fallbackClues.isNotEmpty())
            val normName = AcademyFallbackPromptBuilder.normalizeForComparison(eq.name)
            content.fallbackClues.forEach { clue ->
                assertFalse(
                    "Vazamento no acessório '${eq.name}': $clue",
                    AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normName)
                )
            }
        }

        // Renamed equipment colliding with frontCue text is sanitized safely
        val renamedToCue = EquipmentEntity(
            id = 99L,
            name = "Peso livre esférico",
            category = EquipmentCategory.FREE_WEIGHT
        )
        val sanitizedRenamed = AcademyFallbackPromptBuilder.buildAccessoryContent(
            equipment = renamedToCue,
            guide = guide,
            fileResolver = { null }
        )
        assertTrue(sanitizedRenamed.fallbackClues.isNotEmpty())
        val normRenamed = AcademyFallbackPromptBuilder.normalizeForComparison(renamedToCue.name)
        sanitizedRenamed.fallbackClues.forEach { clue ->
            assertFalse(
                AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normRenamed)
            )
        }
    }

    @Test
    fun anatomyAndTerminologyCards_renderCleanTextualFrontAndCompleteBackWithoutPlaceholders() {
        val sampleExercises = CatalogSeedData.defaultExercises.mapIndexed { idx, seed ->
            ExerciseWithEquipment(
                exercise = ExerciseEntity(
                    id = (idx + 1).toLong(),
                    name = seed.name,
                    primaryMuscle = seed.primaryMuscle,
                    secondaryMuscle = seed.secondaryMuscle,
                    equipmentId = 1L
                ),
                equipmentName = seed.equipmentName,
                equipmentCategory = EquipmentCategory.MACHINE
            )
        }

        AcademyAnatomySeedData.defaultEntries.forEach { entry ->
            val matching = sampleExercises.filter { it.exercise.primaryMuscle == entry.muscleGroup }
            val content = AcademyFallbackPromptBuilder.buildAnatomyContent(
                entry = entry,
                catalogExercisesForMuscle = matching
            )
            assertEquals(AcademyCardCategory.ANATOMY, content.category)
            assertNull("Anatomia textual nunca deve usar placeholder visual", content.mediaImage)
            assertFalse(content.isTextFallbackMode)
            assertEquals(2, content.fallbackClues.size)
            assertEquals(entry.muscleGroup.labelPtBr, content.answerTitle)
            assertTrue(content.answerDetails.any { it.startsWith("Principais músculos:") })
            assertTrue(content.answerDetails.any { it.startsWith("Exemplos de exercícios:") })
            val normAnswer = AcademyFallbackPromptBuilder.normalizeForComparison(entry.muscleGroup.labelPtBr)
            content.fallbackClues.forEach { clue ->
                assertFalse(
                    "Frente de anatomia vazou grupo '${entry.muscleGroup.labelPtBr}': $clue",
                    AcademyFallbackPromptBuilder.normalizeForComparison(clue).contains(normAnswer)
                )
            }
        }

        // Fallback when user catalog has no exercises for that muscle still shows seed examples
        val chestEmptyCatalog = AcademyFallbackPromptBuilder.buildAnatomyContent(
            entry = requireNotNull(AcademyAnatomySeedData.findByStableKey("anatomy:CHEST")),
            catalogExercisesForMuscle = emptyList()
        )
        assertTrue(chestEmptyCatalog.answerDetails.any { it.contains("Supino Reto com Barra") })

        AcademyTerminologySeedData.defaultTerms.forEach { entry ->
            val content = AcademyFallbackPromptBuilder.buildTerminologyContent(entry)
            assertEquals(AcademyCardCategory.TERMINOLOGY, content.category)
            assertNull(content.mediaImage)
            assertFalse(content.isTextFallbackMode)
            assertEquals(entry.question, content.promptHeadline)
            assertEquals(entry.term, content.answerTitle)
            assertTrue(content.answerDetails.contains(entry.definition))
            assertTrue(content.answerDetails.any { it.startsWith("Exemplo prático:") })
        }

        val noExampleTerm = AcademyFallbackPromptBuilder.buildTerminologyContent(
            AcademyTerminologyEntry(
                stableKey = "term:custom",
                term = "Teste",
                question = "O que é teste?",
                definition = "Definição curta.",
                practicalExample = null
            )
        )
        assertEquals(listOf("Definição curta."), noExampleTerm.answerDetails)
    }

    @Test
    fun buildCardContent_dispatchesAll6CategoriesAndRejectsOrphansOrUnknownKeys() {
        val eq = EquipmentEntity(1L, "Barra Reta", EquipmentCategory.FREE_WEIGHT)
        val ex = ExerciseWithEquipment(
            exercise = ExerciseEntity(10L, "Rosca Direta com Barra Reta", MuscleGroup.BICEPS, null, 1L),
            equipmentName = eq.name,
            equipmentCategory = eq.category
        )
        val eqMap = mapOf(1L to eq)
        val exMap = mapOf(10L to ex)
        val byEqMap = mapOf(1L to listOf(ex))
        val now = 1_000L

        val eqCard = AcademyCardEntity(1L, "equipment:1:equipment", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.EQUIPMENT, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val exCard = AcademyCardEntity(2L, "exercise:10:exercise", AcademyCardSourceType.EXERCISE, 10L, AcademyCardCategory.EXERCISE, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val mgCard = AcademyCardEntity(3L, "muscle_group:10:muscle_group", AcademyCardSourceType.MUSCLE_GROUP, 10L, AcademyCardCategory.MUSCLE_GROUP, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val accCard = AcademyCardEntity(4L, "accessory:barra_reta", AcademyCardSourceType.EQUIPMENT, 1L, AcademyCardCategory.ACCESSORY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val anatCard = AcademyCardEntity(5L, "anatomy:BICEPS", AcademyCardSourceType.ANATOMY, null, AcademyCardCategory.ANATOMY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val termCard = AcademyCardEntity(6L, "term:serie", AcademyCardSourceType.TERMINOLOGY, null, AcademyCardCategory.TERMINOLOGY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)

        val orphanCard = AcademyCardEntity(7L, "exercise:999:exercise", AcademyCardSourceType.EXERCISE, 999L, AcademyCardCategory.EXERCISE, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val nullSourceCard = AcademyCardEntity(8L, "equipment:null", AcademyCardSourceType.EQUIPMENT, null, AcademyCardCategory.EQUIPMENT, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val unknownTermCard = AcademyCardEntity(9L, "term:inexistente", AcademyCardSourceType.TERMINOLOGY, null, AcademyCardCategory.TERMINOLOGY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val unknownAnatCard = AcademyCardEntity(10L, "anatomy:UNKNOWN", AcademyCardSourceType.ANATOMY, null, AcademyCardCategory.ANATOMY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)
        val orphanAccCard = AcademyCardEntity(11L, "accessory:barra_reta", AcademyCardSourceType.EQUIPMENT, 999L, AcademyCardCategory.ACCESSORY, dueEpochMs = now, createdAtEpochMs = now, updatedAtEpochMs = now)

        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(eqCard, eqMap, exMap, byEqMap) { null })
        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(exCard, eqMap, exMap, byEqMap) { null })
        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(mgCard, eqMap, exMap, byEqMap) { null })
        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(accCard, eqMap, exMap, byEqMap) { null })
        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(anatCard, eqMap, exMap, byEqMap) { null })
        assertNotNull(AcademyFallbackPromptBuilder.buildCardContent(termCard, eqMap, exMap, byEqMap) { null })

        assertNull(AcademyFallbackPromptBuilder.buildCardContent(orphanCard, eqMap, exMap, byEqMap) { null })
        assertNull(AcademyFallbackPromptBuilder.buildCardContent(nullSourceCard, eqMap, exMap, byEqMap) { null })
        assertNull(AcademyFallbackPromptBuilder.buildCardContent(unknownTermCard, eqMap, exMap, byEqMap) { null })
        assertNull(AcademyFallbackPromptBuilder.buildCardContent(unknownAnatCard, eqMap, exMap, byEqMap) { null })
        assertNull(AcademyFallbackPromptBuilder.buildCardContent(orphanAccCard, eqMap, exMap, byEqMap) { null })

        assertEquals("Acessórios", AcademyFallbackPromptBuilder.categoryLabelPtBr(AcademyCardCategory.ACCESSORY))
        assertEquals("Anatomia", AcademyFallbackPromptBuilder.categoryLabelPtBr(AcademyCardCategory.ANATOMY))
        assertEquals("Terminologia", AcademyFallbackPromptBuilder.categoryLabelPtBr(AcademyCardCategory.TERMINOLOGY))
    }
}
