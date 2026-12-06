package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.PlanTransferExerciseDto
import com.gymslut.app.data.model.PlanTransferValidationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PlanTransferManagerTest {

    private val catalog = listOf(
        ExerciseWithEquipment(
            ExerciseEntity(1L, "Supino Reto com Barra", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
            "Barra Reta",
            EquipmentCategory.FREE_WEIGHT
        ),
        ExerciseWithEquipment(
            ExerciseEntity(2L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 2L),
            "Supino Reto",
            EquipmentCategory.BENCH_RACK
        ),
        ExerciseWithEquipment(
            ExerciseEntity(3L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 3L),
            "Halteres",
            EquipmentCategory.FREE_WEIGHT
        ),
        ExerciseWithEquipment(
            ExerciseEntity(4L, "Elevação Lateral", MuscleGroup.SHOULDERS, null, 3L),
            "Halteres",
            EquipmentCategory.FREE_WEIGHT
        )
    )

    @Test
    fun parseAndValidate_extractsMarkdownAndAcceptsFutureUnknownFields() {
        val raw = """
            Claro! Aqui está o seu treino:

            ```json
            {
              "schemaVersion": 1,
              "planName": "ABC Híbrido",
              "futurePlanNote": "ignored",
              "workouts": [
                {
                  "name": "Treino A",
                  "exercises": [
                    { "name": "Supino Reto com Barra", "sets": 4, "reps": 8, "restSeconds": 90, "trackingType": "WEIGHT_REPS" }
                  ]
                }
              ],
              "weeklySchedule": {
                "seg": "Treino A",
                "3": "Treino A",
                "FRI": null
              }
            }
            ```

            Espero que goste!
        """.trimIndent()

        val parsed = PlanTransferManager.parseAndValidate(raw)
        assertEquals("ABC Híbrido", parsed.payload.planName)
        assertEquals("Treino A", parsed.normalizedSchedule[1])
        assertEquals("Treino A", parsed.normalizedSchedule[3])
        assertNull(parsed.normalizedSchedule[5])
        assertNull(parsed.normalizedSchedule[7])
    }

    @Test
    fun parseAndValidate_rejectsInvalidSchemasFieldsAndSchedules() {
        val badInputs = listOf(
            "",
            "sem json aqui",
            "{ invalid }",
            """{"schemaVersion":2,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"  ","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[]},{"name":"T","exercises":[]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":0,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":0}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10,"restSeconds":-1}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}],"weeklySchedule":{"XXX":"T"}}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}],"weeklySchedule":{"MON":"Inexistente"}}"""
        )

        for (bad in badInputs) {
            try {
                PlanTransferManager.parseAndValidate(bad)
                fail("Deveria rejeitar entrada inválida: $bad")
            } catch (_: PlanTransferValidationException) {
            }
        }
    }

    @Test
    fun matcher_normalizesAccentsSpacesAndDisambiguatesByEquipment() {
        val byAccent = ExerciseCatalogMatcher.match(
            PlanTransferExerciseDto(name = "  elevacao   lateral ", sets = 3, reps = 12),
            catalog
        )
        assertEquals(4L, byAccent?.exercise?.id)

        val byEquipment = ExerciseCatalogMatcher.match(
            PlanTransferExerciseDto(name = "supino reto", equipmentName = "Halteres", sets = 3, reps = 10),
            catalog
        )
        assertEquals(3L, byEquipment?.exercise?.id)

        val missing = ExerciseCatalogMatcher.match(
            PlanTransferExerciseDto(name = "Exercício Inexistente", sets = 3, reps = 10),
            catalog
        )
        assertNull(missing)
    }

    @Test
    fun aiPromptBuilder_includesCatalogExercisesAndSchema() {
        val prompt = PlanAiPromptBuilder.buildPrompt(catalog)
        assertTrue(prompt.contains("Supino Reto com Barra (Barra Reta)"))
        assertTrue(prompt.contains("Elevação Lateral (Halteres)"))
        assertTrue(prompt.contains("\"schemaVersion\": 1"))
        assertNotNull(PlanTransferManager.suggestExportFileName("ABC Iniciante — Hipertrofia"))
    }

    @Test
    fun workoutPlanBuilderSkill_jsonExampleValidatesAndResolves100PercentAgainstDefaultCatalog() {
        val skillFile = listOf(
            java.io.File(".agents/skills/workout-plan-builder/SKILL.md"),
            java.io.File("../.agents/skills/workout-plan-builder/SKILL.md")
        ).first { it.exists() }
        val markdown = skillFile.readText()
        val parsed = PlanTransferManager.parseAndValidate(markdown)

        val defaultCatalog = com.gymslut.app.data.local.CatalogSeedData.defaultExercises.mapIndexed { idx, seed ->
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
        val preview = PlanTransferManager.buildPreview(parsed, defaultCatalog)
        assertEquals(0, preview.unresolvedCount)
        assertTrue(preview.canConfirm)
    }
}
