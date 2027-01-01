package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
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
            """{"schemaVersion":3,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"  ","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[]},{"name":"T","exercises":[]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":0,"reps":10}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":0}]}]}""",
            """{"schemaVersion":1,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":3,"reps":10,"restSeconds":-1}]}]}""",
            """{"schemaVersion":2,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":1,"durationSeconds":45,"durationMinutes":2}]}]}""",
            """{"schemaVersion":2,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":1,"durationMinutes":20,"distanceKm":-1.0}]}]}""",
            """{"schemaVersion":2,"planName":"A","workouts":[{"name":"T","exercises":[{"name":"X","sets":1}]}]}""",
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
        assertTrue(prompt.contains("\"schemaVersion\": 2"))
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
                    equipmentId = 1L,
                    trackingType = seed.trackingType
                ),
                equipmentName = seed.equipmentName,
                equipmentCategory = EquipmentCategory.MACHINE
            )
        }
        val preview = PlanTransferManager.buildPreview(parsed, defaultCatalog)
        assertEquals(0, preview.unresolvedCount)
        assertEquals(0, preview.typeErrorCount)
        assertTrue(preview.canConfirm)
    }

    @Test
    fun v2MixedModes_validatesByTrackingTypeAndPromptAnnotatesTypes() {
        val mixedCatalog = catalog + listOf(
            ExerciseWithEquipment(
                ExerciseEntity(5L, "Prancha Isométrica", MuscleGroup.CORE, null, 4L, trackingType = ExerciseTrackingType.DURATION),
                "Peso Corporal",
                EquipmentCategory.BODYWEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(6L, "Esteira", MuscleGroup.FULL_BODY, null, 5L, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE),
                "Esteira",
                EquipmentCategory.MACHINE
            ),
            ExerciseWithEquipment(
                ExerciseEntity(7L, "Flexão", MuscleGroup.CHEST, null, 4L, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS),
                "Peso Corporal",
                EquipmentCategory.BODYWEIGHT
            )
        )

        val prompt = PlanAiPromptBuilder.buildPrompt(mixedCatalog)
        assertTrue(prompt.contains("[peso corporal]"))
        assertTrue(prompt.contains("[tempo: use durationSeconds]"))
        assertTrue(prompt.contains("[cardio: use durationMinutes e distanceKm opcional]"))
        assertTrue(prompt.contains("\"schemaVersion\": 2"))

        // Cardio sem duração (apenas reps) -> bloqueado no preview
        val invalidCardio = """
            {
              "schemaVersion": 2,
              "planName": "Cardio Inválido",
              "workouts": [
                {
                  "name": "Treino",
                  "exercises": [{ "name": "Esteira", "sets": 1, "reps": 10 }]
                }
              ]
            }
        """.trimIndent()
        val invalidPreview = PlanTransferManager.buildPreview(PlanTransferManager.parseAndValidate(invalidCardio), mixedCatalog)
        assertEquals(1, invalidPreview.typeErrorCount)
        assertNotNull(invalidPreview.firstTypeError)

        // Cardio válido com durationMinutes omitindo sets e restSeconds -> defaults 1 e 0
        val validMixed = """
            {
              "schemaVersion": 2,
              "planName": "Misto Válido",
              "workouts": [
                {
                  "name": "Treino",
                  "exercises": [
                    { "name": "Prancha Isométrica", "sets": 3, "durationSeconds": 45 },
                    { "name": "Esteira", "durationMinutes": 20, "distanceKm": 2.5 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val validPreview = PlanTransferManager.buildPreview(PlanTransferManager.parseAndValidate(validMixed), mixedCatalog)
        assertTrue(validPreview.canConfirm)
        val prancha = validPreview.workouts.first().exercises[0]
        assertEquals(45, prancha.durationSeconds)
        assertEquals(60, prancha.effectiveRestSeconds)
        val esteira = validPreview.workouts.first().exercises[1]
        assertEquals(1, esteira.sets)
        assertEquals(1200, esteira.durationSeconds)
        assertEquals(2.5, esteira.distanceKm!!, 0.001)
        assertEquals(0, esteira.effectiveRestSeconds)
    }

    @Test
    fun `v1 compatibility, multi-block extraction, strict matcher and upper limits work safely`() {
        val mixedCatalog = listOf(
            ExerciseWithEquipment(
                ExerciseEntity(id = 1L, name = "Prancha Isométrica", primaryMuscle = MuscleGroup.CORE, equipmentId = 1L, trackingType = ExerciseTrackingType.DURATION),
                "Peso Corporal", EquipmentCategory.BODYWEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(id = 2L, name = "Esteira", primaryMuscle = MuscleGroup.FULL_BODY, equipmentId = 2L, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE),
                "Esteira", EquipmentCategory.MACHINE
            ),
            ExerciseWithEquipment(
                ExerciseEntity(id = 3L, name = "Rosca Direta", primaryMuscle = MuscleGroup.BICEPS, equipmentId = 3L, trackingType = ExerciseTrackingType.WEIGHT_REPS),
                "Barra Reta", EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(id = 4L, name = "Rosca Direta", primaryMuscle = MuscleGroup.BICEPS, equipmentId = 4L, trackingType = ExerciseTrackingType.WEIGHT_REPS),
                "Halteres", EquipmentCategory.FREE_WEIGHT
            )
        )

        // 1. v1 com apenas sets e reps para DURATION e CARDIO -> compatível com defaults seguros
        val v1Json = """
            {
              "schemaVersion": 1,
              "planName": "Legado V1",
              "workouts": [
                {
                  "name": "Treino A",
                  "exercises": [
                    { "name": "Prancha Isométrica", "sets": 3, "reps": 10 },
                    { "name": "Esteira", "sets": 1, "reps": 1 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val v1Preview = PlanTransferManager.buildPreview(PlanTransferManager.parseAndValidate(v1Json), mixedCatalog)
        assertTrue(v1Preview.canConfirm)
        assertEquals(0, v1Preview.typeErrorCount)
        assertEquals(45, v1Preview.workouts[0].exercises[0].durationSeconds)
        assertEquals(1200, v1Preview.workouts[0].exercises[1].durationSeconds)

        // 2. extractJsonPayload prioriza bloco ```json mesmo após outro bloco ``` e texto com chaves
        val multiBlock = """
            Aqui vai uma explicação {com chaves} e um exemplo:
            ```
            nota qualquer
            ```
            ```json
            {"schemaVersion":2,"planName":"Multi","workouts":[{"name":"A","exercises":[{"name":"Esteira","durationMinutes":15}]}]}
            ```
        """.trimIndent()
        val extracted = PlanTransferManager.parseAndValidate(multiBlock)
        assertEquals("Multi", extracted.payload.planName)

        // 3. Matcher não faz fallback silencioso para aparelho errado e retorna null em homônimo ambíguo
        val wrongEq = com.gymslut.app.data.model.PlanTransferExerciseDto(
            name = "Rosca Direta", equipmentName = "Polia", sets = 3, reps = 10
        )
        assertNull(ExerciseCatalogMatcher.match(wrongEq, mixedCatalog))
        val ambiguous = com.gymslut.app.data.model.PlanTransferExerciseDto(
            name = "Rosca Direta", equipmentName = null, sets = 3, reps = 10
        )
        assertNull(ExerciseCatalogMatcher.match(ambiguous, mixedCatalog))

        // 4. Limites superiores rejeitam sets extremos e durationMinutes com risco de overflow
        val extremeSets = """{"schemaVersion":2,"planName":"X","workouts":[{"name":"A","exercises":[{"name":"Esteira","sets":100000,"durationMinutes":10}]}]}"""
        try {
            PlanTransferManager.parseAndValidate(extremeSets)
            org.junit.Assert.fail("Deveria rejeitar sets > 50")
        } catch (_: com.gymslut.app.data.model.PlanTransferValidationException) {
        }

        val extremeMinutes = """{"schemaVersion":2,"planName":"X","workouts":[{"name":"A","exercises":[{"name":"Esteira","sets":1,"durationMinutes":71582789}]}]}"""
        try {
            PlanTransferManager.parseAndValidate(extremeMinutes)
            org.junit.Assert.fail("Deveria rejeitar durationMinutes > 1440")
        } catch (_: com.gymslut.app.data.model.PlanTransferValidationException) {
        }
    }

    @Test
    fun `ai prompt includes active plan, factual history summary, omits signals when toggled off and avoids opinionated labels`() {
        val catalog = listOf(
            ExerciseWithEquipment(
                ExerciseEntity(1L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L, trackingType = ExerciseTrackingType.WEIGHT_REPS),
                "Barra Reta", EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(2L, "Flexão de Braço", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, 2L, trackingType = ExerciseTrackingType.BODYWEIGHT_REPS),
                "Peso Corporal", EquipmentCategory.BODYWEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(3L, "Prancha Isométrica", MuscleGroup.CORE, null, 2L, trackingType = ExerciseTrackingType.DURATION),
                "Peso Corporal", EquipmentCategory.BODYWEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(4L, "Esteira", MuscleGroup.FULL_BODY, null, 3L, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE),
                "Esteira", EquipmentCategory.MACHINE
            )
        )
        val activePlan = com.gymslut.app.core.workout.ActivePlanAiContext(
            planName = "ABC Atual",
            workouts = listOf(
                com.gymslut.app.core.workout.ActivePlanWorkoutContext(
                    name = "Treino A",
                    exercises = listOf(
                        com.gymslut.app.data.model.WorkoutExerciseDetail(1L, 10L, 1L, 0, 3, 10, 90, "Supino Reto", "Barra Reta", ExerciseTrackingType.WEIGHT_REPS, targetRepsMin = 8),
                        com.gymslut.app.data.model.WorkoutExerciseDetail(2L, 10L, 3L, 1, 3, 1, 45, "Prancha Isométrica", "Peso Corporal", ExerciseTrackingType.DURATION, targetDurationSeconds = 45),
                        com.gymslut.app.data.model.WorkoutExerciseDetail(3L, 10L, 4L, 2, 1, 1, 0, "Esteira", "Esteira", ExerciseTrackingType.CARDIO_TIME_DISTANCE, targetDurationSeconds = 1200, targetDistanceKm = 2.5)
                    )
                ),
                com.gymslut.app.core.workout.ActivePlanWorkoutContext(name = "Treino Vazio", exercises = emptyList())
            ),
            weeklyScheduleByDay = mapOf(1 to "Treino A")
        )
        val today = java.time.LocalDate.of(2026, 12, 27)
        val zoneId = java.time.ZoneId.of("America/Sao_Paulo")
        val started = today.atTime(18, 0).atZone(zoneId).toInstant().toEpochMilli()
        val sessions = listOf(
            com.gymslut.app.data.model.SessionWithSets(
                session = com.gymslut.app.data.local.entity.WorkoutSessionEntity(
                    id = 1L,
                    planId = 1L,
                    workoutTemplateId = 10L,
                    workoutNameSnapshot = "Treino A",
                    startedAtEpochMs = started,
                    finishedAtEpochMs = started + 52 * 60_000L,
                    readiness = com.gymslut.app.data.local.entity.SessionReadiness.NORMAL
                ),
                sets = listOf(
                    com.gymslut.app.data.local.entity.SessionSetEntity(
                        id = 1L, sessionId = 1L, exerciseId = 1L,
                        exerciseNameSnapshot = "Supino Reto", equipmentNameSnapshot = "Barra Reta",
                        exerciseOrderIndex = 0, setNumber = 1, weightKg = 60.0, reps = 10,
                        completed = true, restSeconds = 90, trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS,
                        rir = 2, setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING, hasDiscomfort = true
                    ),
                    com.gymslut.app.data.local.entity.SessionSetEntity(
                        id = 2L, sessionId = 1L, exerciseId = 1L,
                        exerciseNameSnapshot = "Supino Reto", equipmentNameSnapshot = "Barra Reta",
                        exerciseOrderIndex = 0, setNumber = 2, weightKg = 30.0, reps = 12,
                        completed = true, restSeconds = 60, trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS,
                        setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP
                    ),
                    com.gymslut.app.data.local.entity.SessionSetEntity(
                        id = 3L, sessionId = 1L, exerciseId = 2L,
                        exerciseNameSnapshot = "Flexão de Braço", equipmentNameSnapshot = "Peso Corporal",
                        exerciseOrderIndex = 1, setNumber = 1, weightKg = 0.0, reps = 15,
                        completed = true, restSeconds = 60, trackingTypeSnapshot = ExerciseTrackingType.BODYWEIGHT_REPS
                    ),
                    com.gymslut.app.data.local.entity.SessionSetEntity(
                        id = 4L, sessionId = 1L, exerciseId = 3L,
                        exerciseNameSnapshot = "Prancha Isométrica", equipmentNameSnapshot = "Peso Corporal",
                        exerciseOrderIndex = 2, setNumber = 1, weightKg = 0.0, reps = 0,
                        completed = true, restSeconds = 45, trackingTypeSnapshot = ExerciseTrackingType.DURATION, durationSeconds = 45
                    ),
                    com.gymslut.app.data.local.entity.SessionSetEntity(
                        id = 5L, sessionId = 1L, exerciseId = 4L,
                        exerciseNameSnapshot = "Esteira", equipmentNameSnapshot = "Esteira",
                        exerciseOrderIndex = 3, setNumber = 1, weightKg = 0.0, reps = 0,
                        completed = true, restSeconds = 0, trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE, durationSeconds = 1200, distanceKm = 2.5
                    )
                )
            )
        )
        val summary = com.gymslut.app.core.workout.WorkoutHistoryAiSummaryBuilder.buildSummary(
            sessions = sessions,
            catalogByExerciseId = catalog.associateBy { it.exercise.id },
            window = com.gymslut.app.core.workout.HistoryWindow.FOUR_WEEKS,
            today = today,
            zoneId = zoneId
        )!!.copy(omittedExerciseCount = 2)

        val fullPrompt = PlanAiPromptBuilder.buildPrompt(
            catalog = catalog,
            activePlan = activePlan,
            historySummary = summary,
            includeLoadAndSignals = true
        )
        assertTrue(fullPrompt.contains("PLANO ATIVO ATUAL (PRESCRITO):"))
        assertTrue(fullPrompt.contains("3x 8–10 reps"))
        assertTrue(fullPrompt.contains("MON: Treino A"))
        assertTrue(fullPrompt.contains("(Sem exercícios)"))
        assertTrue(fullPrompt.contains("HISTÓRICO RECENTE EXECUTADO (RESUMO FACTUAL):"))
        assertTrue(fullPrompt.contains("NOTA DE LEITURA E LIMITAÇÕES:"))
        assertTrue(fullPrompt.contains("Últimas 1 sessões"))
        assertTrue(fullPrompt.contains("27/12 Treino A (52 min, 4 séries, prontidão Normal)"))
        assertTrue(fullPrompt.contains("diretas"))
        assertTrue(fullPrompt.contains("indiretas"))
        assertTrue(fullPrompt.contains("carga última 60 kg"))
        assertTrue(fullPrompt.contains("RIR 2 (1/1 séries)"))
        assertTrue(fullPrompt.contains("desconforto em 1 sessão(ões), último em 27/12"))
        assertTrue(fullPrompt.contains("(+2 exercício(s) adicional(is) omitido(s)"))

        val lower = fullPrompt.lowercase()
        org.junit.Assert.assertFalse(lower.contains("estagnado"))
        org.junit.Assert.assertFalse(lower.contains("overtraining"))
        org.junit.Assert.assertFalse(lower.contains("volume baixo"))
        org.junit.Assert.assertFalse(lower.contains("exercício ruim"))

        val sanitizedPrompt = PlanAiPromptBuilder.buildPrompt(
            catalog = catalog,
            activePlan = activePlan.copy(weeklyScheduleByDay = emptyMap()),
            historySummary = summary.copy(readinessCounts = emptyMap(), omittedExerciseCount = 0),
            includeLoadAndSignals = false
        )
        assertTrue(sanitizedPrompt.contains("Cronograma semanal: não definido"))
        assertTrue(sanitizedPrompt.contains("Cargas, RIR e sinais de desconforto foram omitidos"))
        org.junit.Assert.assertFalse(sanitizedPrompt.contains("carga última"))
        org.junit.Assert.assertFalse(sanitizedPrompt.contains("RIR 2"))
        org.junit.Assert.assertFalse(sanitizedPrompt.contains("desconforto em 1"))
    }

    @Test
    fun extractJsonPayload_and_parseAndValidate_rejectInputsExceedingMaxImportBytes() {
        val oversizedAscii = """{"planName":"${"a".repeat(PlanTransferManager.MAX_IMPORT_BYTES)}"}"""
        val asciiError = org.junit.Assert.assertThrows(PlanTransferValidationException::class.java) {
            PlanTransferManager.extractJsonPayload(oversizedAscii)
        }
        assertTrue(asciiError.message!!.contains("1 MB"))

        // Multibyte UTF-8 where length < MAX_IMPORT_BYTES but UTF-8 byte count > MAX_IMPORT_BYTES
        val charCount = (PlanTransferManager.MAX_IMPORT_BYTES / 2) + 100
        val oversizedUtf8 = "é".repeat(charCount)
        assertTrue(oversizedUtf8.length < PlanTransferManager.MAX_IMPORT_BYTES)
        assertTrue(oversizedUtf8.toByteArray(Charsets.UTF_8).size > PlanTransferManager.MAX_IMPORT_BYTES)
        org.junit.Assert.assertThrows(PlanTransferValidationException::class.java) {
            PlanTransferManager.parseAndValidate(oversizedUtf8)
        }
    }
}
