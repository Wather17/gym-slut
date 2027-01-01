package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.preferences.DataStorePreferencesRepository
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GymSlutDatabaseTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var catalogRepo: RoomCatalogRepository
    private lateinit var planRepo: RoomPlanRepository
    private lateinit var sessionRepo: RoomSessionRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
        planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
        sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun catalogSeed_populatesExpectedCountsAndIsIdempotent() = runTest {
        CatalogSeedData.seedIfNeeded(db.equipmentDao(), db.exerciseDao())
        val equipmentList = db.equipmentDao().getAll()
        val exerciseList = db.exerciseDao().getAll()

        assertEquals(CatalogSeedData.defaultEquipment.size, equipmentList.size)
        assertEquals(CatalogSeedData.defaultExercises.size, exerciseList.size)

        val equipmentNames = equipmentList.map { it.name }.toSet()
        val guidedMachines = listOf(
            "Supino Máquina",
            "Supino Inclinado Máquina",
            "Desenvolvimento Máquina",
            "Elevação Lateral Máquina",
            "Remada Máquina",
            "Crucifixo Inverso Máquina",
            "Tríceps Máquina",
            "Leg Press Horizontal",
            "Abdominal Máquina",
            "Esteira"
        )
        assertTrue(equipmentNames.containsAll(guidedMachines))

        val muscles = exerciseList.map { it.primaryMuscle }.toSet()
        assertTrue(muscles.containsAll(MuscleGroup.entries))

        val categories = equipmentList.map { it.category }.toSet()
        assertTrue(categories.containsAll(EquipmentCategory.entries))

        // Integridade do catálogo padrão: sem duplicatas nem referências quebradas
        assertEquals(55, CatalogSeedData.defaultEquipment.size)
        assertEquals(118, CatalogSeedData.defaultExercises.size)
        val distinctEquipmentKeys = CatalogSeedData.defaultEquipment
            .map { it.name.trim().lowercase() }
            .toSet()
        assertEquals(CatalogSeedData.defaultEquipment.size, distinctEquipmentKeys.size)

        val distinctExerciseKeys = CatalogSeedData.defaultExercises
            .map { "${it.name.trim().lowercase()}|${it.equipmentName.trim().lowercase()}" }
            .toSet()
        assertEquals(CatalogSeedData.defaultExercises.size, distinctExerciseKeys.size)
        assertTrue(
            CatalogSeedData.defaultExercises.all {
                it.equipmentName.trim().lowercase() in distinctEquipmentKeys
            }
        )

        CatalogSeedData.seedIfNeeded(db.equipmentDao(), db.exerciseDao(), fromVersion = 0)
        assertEquals(equipmentList.size, db.equipmentDao().getAll().size)
        assertEquals(exerciseList.size, db.exerciseDao().getAll().size)
    }

    @Test
    fun catalogSeed_upgradePreservesDeletedAndRenamedV1ItemsAndAddsOnlyV2() = runTest {
        // Simula banco existente da v1 onde o usuário renomeou "Peck Deck" e excluiu "Burpee" / "Paralelas"
        val renamedPeckId = catalogRepo.createEquipment("Voador da Academia", EquipmentCategory.MACHINE)
        catalogRepo.createExercise("Voador Custom", MuscleGroup.CHEST, null, renamedPeckId)

        // Upgrade vindo de v1.0.1 (fromVersion = 0 com banco já populado -> effectiveFromVersion = 1)
        CatalogSeedData.seedIfNeeded(db.equipmentDao(), db.exerciseDao(), fromVersion = 0)

        val equipmentNames = db.equipmentDao().getAll().map { it.name }.toSet()
        val exerciseNames = db.exerciseDao().getAll().map { it.name }.toSet()

        // Itens da v2 foram inseridos
        assertTrue(equipmentNames.contains("Supino Máquina"))
        assertTrue(equipmentNames.contains("Esteira"))
        assertTrue(exerciseNames.contains("Supino Máquina"))
        assertTrue(exerciseNames.contains("Caminhada / Trote na Esteira"))

        // Itens da v1 removidos/renomeados NÃO foram ressuscitados ou duplicados
        assertTrue("Voador da Academia" in equipmentNames)
        assertTrue("Peck Deck" !in equipmentNames)
        assertTrue("Paralelas" !in equipmentNames)
        assertTrue("Burpee" !in exerciseNames)

        // Chamada com fromVersion == SEED_VERSION é no-op
        val countBefore = db.equipmentDao().getAll().size
        CatalogSeedData.seedIfNeeded(
            db.equipmentDao(),
            db.exerciseDao(),
            fromVersion = CatalogSeedData.SEED_VERSION
        )
        assertEquals(countBefore, db.equipmentDao().getAll().size)
    }

    @Test
    fun catalogSeed_upgradeFromV2AddsOnlyV3ItemsAndPreservesDeletions() = runTest {
        // Simula banco existente da v2 com um aparelho v2 renomeado pelo usuário e sem alguns itens v1/v2
        val customRowId = catalogRepo.createEquipment("Remada Articulada da Academia", EquipmentCategory.MACHINE)
        catalogRepo.createExercise("Remada Custom", MuscleGroup.BACK, null, customRowId)

        CatalogSeedData.seedIfNeeded(db.equipmentDao(), db.exerciseDao(), fromVersion = 2)

        val equipmentNames = db.equipmentDao().getAll().map { it.name }.toSet()
        val exerciseNames = db.exerciseDao().getAll().map { it.name }.toSet()

        // Itens da v3 foram inseridos
        assertTrue("Graviton" in equipmentNames)
        assertTrue("Kettlebell" in equipmentNames)
        assertTrue("Roda Abdominal" in equipmentNames)
        assertTrue("Panturrilha Sentada (Gêmeos)" in equipmentNames)
        assertTrue("Agachamento Búlgaro" !in exerciseNames) // depende de "Halteres" (v1), que foi omitido no banco simulado
        assertTrue("Kettlebell Swing" in exerciseNames)
        assertTrue("Abdominal na Roda" in exerciseNames)

        // Itens da v2 NÃO foram inseridos nem ressuscitados no upgrade v2 -> v3
        assertTrue("Supino Máquina" !in equipmentNames)
        assertTrue("Esteira" !in equipmentNames)
        assertTrue("Remada Articulada da Academia" in equipmentNames)
    }

    @Test
    fun catalogRepository_fullCrudAndValidationEdgeCases() = runTest {
        // Nome em branco rejeitado
        try {
            catalogRepo.createEquipment("   ", EquipmentCategory.MACHINE)
            fail("Esperado IllegalArgumentException para aparelho sem nome")
        } catch (_: IllegalArgumentException) {
        }

        val eq1 = catalogRepo.createEquipment("Polia Articulada", EquipmentCategory.CABLE, "  obs  ")
        val eq2 = catalogRepo.createEquipment("Barra Livre", EquipmentCategory.FREE_WEIGHT)

        // Duplicidade ignorando caixa Unicode PT-BR e espaços
        try {
            catalogRepo.createEquipment("  polia articulada ", EquipmentCategory.CABLE)
            fail("Deveria lançar DuplicateResourceException")
        } catch (_: DuplicateResourceException) {
        }
        val eqAccented = catalogRepo.createEquipment("Tríceps Máquina", EquipmentCategory.MACHINE)
        try {
            catalogRepo.createEquipment("TRÍCEPS MÁQUINA", EquipmentCategory.MACHINE)
            fail("Deveria lançar DuplicateResourceException para acentos em maiúsculas")
        } catch (_: DuplicateResourceException) {
        }
        catalogRepo.deleteEquipment(eqAccented)

        // Update próprio nome com case diferente permitido; colidir com eq2 proibido; id inexistente falha
        catalogRepo.updateEquipment(eq1, "polia articulada v2", EquipmentCategory.MACHINE, "nova obs")
        assertEquals("polia articulada v2", db.equipmentDao().getById(eq1)?.name)

        try {
            catalogRepo.updateEquipment(eq1, "Barra Livre", EquipmentCategory.MACHINE)
            fail("Deveria impedir rename para nome já existente")
        } catch (_: DuplicateResourceException) {
        }
        try {
            catalogRepo.updateEquipment(eq1, "  ", EquipmentCategory.MACHINE)
            fail("Deveria impedir rename em branco")
        } catch (_: IllegalArgumentException) {
        }
        try {
            catalogRepo.updateEquipment(9999L, "Inexistente", EquipmentCategory.OTHER)
            fail("Deveria falhar para ID inexistente")
        } catch (_: IllegalArgumentException) {
        }

        // Exercício com secondaryMuscle == primaryMuscle deve normalizar para null
        val exId = catalogRepo.createExercise(
            name = "Tríceps Unilateral",
            primaryMuscle = MuscleGroup.TRICEPS,
            secondaryMuscle = MuscleGroup.TRICEPS,
            equipmentId = eq1,
            notes = "  foco cotovelo "
        )
        val joined = catalogRepo.observeExercisesWithEquipment().first()
        assertEquals(1, joined.size)
        assertNull(joined.first().exercise.secondaryMuscle)
        assertEquals("foco cotovelo", joined.first().exercise.notes)

        // Duplicidade de exercício no mesmo aparelho bloqueada (inclusive acentos em maiúsculas); mesmo nome em outro aparelho permitido
        try {
            catalogRepo.createExercise("  TRÍCEPS UNILATERAL ", MuscleGroup.TRICEPS, null, eq1)
            fail("Esperado DuplicateResourceException para exercício duplicado no mesmo aparelho")
        } catch (_: DuplicateResourceException) {
        }
        val otherEqExId = catalogRepo.createExercise("Tríceps Unilateral", MuscleGroup.TRICEPS, null, eq2)
        try {
            catalogRepo.updateExercise(exId, "Tríceps Unilateral", MuscleGroup.TRICEPS, null, eq2)
            fail("Esperado DuplicateResourceException ao mover exercício para aparelho com mesmo nome")
        } catch (_: DuplicateResourceException) {
        }
        catalogRepo.deleteExercise(otherEqExId)

        // Erros ao criar/atualizar exercício
        try {
            catalogRepo.createExercise(" ", MuscleGroup.CHEST, null, eq1)
            fail("Esperado erro nome vazio")
        } catch (_: IllegalArgumentException) {
        }
        try {
            catalogRepo.createExercise("Teste", MuscleGroup.CHEST, null, 9999L)
            fail("Esperado erro aparelho inexistente")
        } catch (_: IllegalArgumentException) {
        }
        try {
            catalogRepo.updateExercise(9999L, "Teste", MuscleGroup.CHEST, null, eq1)
            fail("Esperado erro exercício inexistente")
        } catch (_: IllegalArgumentException) {
        }
        catalogRepo.updateExercise(exId, "Tríceps Corda", MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS, eq2, "ajustado")
        assertEquals("Tríceps Corda", db.exerciseDao().getById(exId)?.name)

        // eq1 agora está livre e pode ser excluído; eq2 está em uso e deve falhar
        catalogRepo.deleteEquipment(eq1)
        catalogRepo.deleteEquipment(9999L) // no-op
        assertEquals(1, catalogRepo.observeEquipment().first().size)

        try {
            catalogRepo.deleteEquipment(eq2)
            fail("Deveria impedir exclusão de aparelho em uso")
        } catch (_: ResourceInUseException) {
        }

        val planId = planRepo.createPlan("Push Pull Legs")
        val templateId = planRepo.createWorkoutTemplate(planId, "Push")
        val weId = planRepo.addExerciseToWorkout(templateId, exId, targetSets = 3, targetReps = 12, restSeconds = 0)

        try {
            catalogRepo.deleteExercise(exId)
            fail("Deveria impedir exclusão de exercício em uso na ficha")
        } catch (_: ResourceInUseException) {
        }

        // Após remover da ficha, exercício e aparelho podem ser excluídos
        planRepo.removeWorkoutExercise(weId)
        catalogRepo.deleteExercise(exId)
        catalogRepo.deleteExercise(9999L) // no-op
        catalogRepo.deleteEquipment(eq2)
        assertTrue(catalogRepo.observeEquipment().first().isEmpty())
    }

    @Test
    fun planRepository_reorderScheduleBoundsAndActivePlanEdgeCases() = runTest {
        val eqId = catalogRepo.createEquipment("Banco", EquipmentCategory.BENCH_RACK)
        val ex1 = catalogRepo.createExercise("Supino", MuscleGroup.CHEST, null, eqId)
        val ex2 = catalogRepo.createExercise("Crucifixo", MuscleGroup.CHEST, null, eqId)

        try {
            planRepo.createPlan("  ")
            fail("Esperado erro nome vazio")
        } catch (_: IllegalArgumentException) {
        }

        val p1 = planRepo.createPlan("Plano A", createdAtEpochMs = 100L)
        val p2 = planRepo.createPlan("Plano B", createdAtEpochMs = 200L)
        assertEquals(p1, db.planDao().getActivePlan()?.id)
        assertEquals(7, planRepo.observeScheduleForPlan(p1).first().size)

        // setActivePlan para ID inexistente não deve desativar p1
        planRepo.setActivePlan(9999L)
        assertEquals(p1, planRepo.observeActivePlan().first()?.id)

        planRepo.renamePlan(p1, "Plano A Editado")
        assertEquals("Plano A Editado", planRepo.getPlanById(p1)?.name)

        planRepo.setActivePlan(p2)
        assertEquals(p2, db.planDao().getActivePlan()?.id)

        val t1 = planRepo.createWorkoutTemplate(p2, "Treino A")
        val t2 = planRepo.createWorkoutTemplate(p2, "Treino B")
        planRepo.renameWorkoutTemplate(t1, "Treino A1")
        assertEquals("Treino A1", planRepo.getTemplateById(t1)?.name)

        // Reordenação e limites (primeiro pra cima, último pra baixo, id desconhecido)
        planRepo.moveWorkoutTemplate(p2, t1, moveUp = true)
        planRepo.moveWorkoutTemplate(p2, t2, moveUp = false)
        planRepo.moveWorkoutTemplate(p2, 9999L, moveUp = true)
        planRepo.moveWorkoutTemplate(p2, t2, moveUp = true)
        assertEquals(listOf(t2, t1), planRepo.observeTemplatesForPlan(p2).first().map { it.id })

        // Validação numérica de prescrição
        try {
            planRepo.addExerciseToWorkout(t1, ex1, 0, 10, 60)
            fail("sets=0 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            planRepo.addExerciseToWorkout(t1, ex1, 3, 0, 60)
            fail("reps=0 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            planRepo.addExerciseToWorkout(t1, ex1, 3, 10, -1)
            fail("rest=-1 deve falhar")
        } catch (_: IllegalArgumentException) {
        }

        val we1 = planRepo.addExerciseToWorkout(t1, ex1, 3, 10, 60)
        val we2 = planRepo.addExerciseToWorkout(t1, ex2, 4, 12, 0)
        planRepo.updateWorkoutExercise(we1, 5, 8, 120)
        planRepo.updateWorkoutExercise(9999L, 3, 10, 60) // no-op
        assertEquals(5, planRepo.observeWorkoutExercises(t1).first().first { it.id == we1 }.targetSets)

        planRepo.moveWorkoutExercise(t1, we1, moveUp = true) // boundary no-op
        planRepo.moveWorkoutExercise(t1, we2, moveUp = false) // boundary no-op
        planRepo.moveWorkoutExercise(t1, 9999L, moveUp = true) // unknown no-op
        planRepo.moveWorkoutExercise(t1, we2, moveUp = true)
        assertEquals(listOf(we2, we1), planRepo.observeWorkoutExercises(t1).first().map { it.id })

        // Cronograma fora do intervalo 1..7 ou template de outro plano deve falhar
        try {
            planRepo.setScheduleDay(p2, 0, t1)
            fail("dayOfWeek=0 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            planRepo.setScheduleDay(p2, 8, t1)
            fail("dayOfWeek=8 deve falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            planRepo.setScheduleDay(p1, 1, t1)
            fail("Template de outro plano deveria falhar")
        } catch (_: IllegalArgumentException) {
        }
        try {
            planRepo.setScheduleDay(p2, 1, 9999L)
            fail("Template inexistente deveria falhar")
        } catch (_: IllegalArgumentException) {
        }
        planRepo.setScheduleDay(p2, 1, t1)
        assertEquals(t1, db.scheduleDao().getScheduleEntry(p2, 1)?.workoutTemplateId)

        // Excluir template transforma o dia agendado em Descanso (null via ON DELETE SET NULL)
        planRepo.deleteWorkoutTemplate(t1)
        assertNull(db.scheduleDao().getScheduleEntry(p2, 1)?.workoutTemplateId)

        // Excluir o plano ativo (p2) promove automaticamente o plano restante (p1) para ativo
        planRepo.deletePlan(p2)
        assertNull(planRepo.getPlanById(p2))
        assertEquals(p1, db.planDao().getActivePlan()?.id)

        // Excluir último plano deixa 0 planos ativos; criar novo ativa novamente
        planRepo.deletePlan(p1)
        assertNull(db.planDao().getActivePlan())
        val p3 = planRepo.createPlan("Plano C", createdAtEpochMs = 300L)
        assertEquals(p3, db.planDao().getActivePlan()?.id)
    }

    @Test
    fun planRepository_rejectsDuplicateTemplateNamesAndEmptyExports() = runTest {
        val planId = planRepo.createPlan("Plano de testes")
        val firstTemplateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        val secondTemplateId = planRepo.createWorkoutTemplate(planId, "Treino B")

        try {
            planRepo.createWorkoutTemplate(planId, " treino a ")
            fail("Nome duplicado ignorando caixa e espaços deveria falhar")
        } catch (_: DuplicateResourceException) {
        }

        try {
            planRepo.renameWorkoutTemplate(secondTemplateId, "TREINO A")
            fail("Renomear para uma ficha existente ignorando caixa deveria falhar")
        } catch (_: DuplicateResourceException) {
        }

        planRepo.renameWorkoutTemplate(firstTemplateId, "treino a")
        assertEquals("treino a", planRepo.getTemplateById(firstTemplateId)?.name)

        // Unicidade PT-BR (normalizePtBrUniqueKey) preserva acentos e ignora caixa/espaços
        planRepo.createWorkoutTemplate(planId, "Treino Pés")
        try {
            planRepo.createWorkoutTemplate(planId, " treino pés ")
            fail("Nome duplicado com acento em PT-BR deveria falhar")
        } catch (_: DuplicateResourceException) {
        }

        val emptyPlanId = planRepo.createPlan("Plano sem fichas")
        try {
            planRepo.exportPlanToJson(emptyPlanId)
            fail("Exportar plano sem fichas deveria falhar")
        } catch (_: IllegalArgumentException) {
        }

        val emptyTemplateId = planRepo.createWorkoutTemplate(emptyPlanId, "Ficha vazia")
        assertNotNull(planRepo.getTemplateById(emptyTemplateId))
        try {
            planRepo.exportPlanToJson(emptyPlanId)
            fail("Exportar plano com ficha sem exercícios deveria falhar")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun planDao_concurrentDisjointReordersPreserveOrderAndIndexes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val queryExecutor = Executors.newFixedThreadPool(4)
        val transactionExecutor = Executors.newSingleThreadExecutor()
        val concurrentDb = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .setQueryExecutor(queryExecutor)
            .setTransactionExecutor(transactionExecutor)
            .allowMainThreadQueries()
            .build()

        try {
            val concurrentCatalogRepo = RoomCatalogRepository(
                concurrentDb.equipmentDao(),
                concurrentDb.exerciseDao()
            )
            val concurrentPlanRepo = RoomPlanRepository(
                concurrentDb.planDao(),
                concurrentDb.scheduleDao()
            )
            val planId = concurrentPlanRepo.createPlan("Plano concorrente")
            val templateIds = listOf("A", "B", "C", "D").map { name ->
                concurrentPlanRepo.createWorkoutTemplate(planId, "Treino $name")
            }
            val equipmentId = concurrentCatalogRepo.createEquipment(
                "Aparelho concorrente",
                EquipmentCategory.BENCH_RACK
            )
            val exerciseIds = listOf("A", "B", "C", "D").map { name ->
                concurrentCatalogRepo.createExercise("Exercício $name", MuscleGroup.CHEST, null, equipmentId)
            }
            val exerciseTemplateId = templateIds.first()
            val workoutExerciseIds = exerciseIds.map { exerciseId ->
                concurrentPlanRepo.addExerciseToWorkout(
                    exerciseTemplateId,
                    exerciseId,
                    targetSets = 3,
                    targetReps = 10,
                    restSeconds = 60
                )
            }

            suspend fun runTogether(first: suspend () -> Unit, second: suspend () -> Unit) = coroutineScope {
                val start = CompletableDeferred<Unit>()
                val firstMove = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                    start.await()
                    first()
                }
                val secondMove = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
                    start.await()
                    second()
                }
                start.complete(Unit)
                firstMove.await()
                secondMove.await()
            }

            repeat(20) {
                runTogether(
                    first = { concurrentPlanRepo.moveWorkoutTemplate(planId, templateIds[1], moveUp = true) },
                    second = { concurrentPlanRepo.moveWorkoutTemplate(planId, templateIds[3], moveUp = true) }
                )
                val reorderedTemplates = concurrentDb.planDao().getTemplatesForPlan(planId)
                assertEquals(
                    listOf("Treino B", "Treino A", "Treino D", "Treino C"),
                    reorderedTemplates.map { it.name }
                )
                assertEquals(listOf(0, 1, 2, 3), reorderedTemplates.map { it.orderIndex })

                runTogether(
                    first = { concurrentPlanRepo.moveWorkoutTemplate(planId, templateIds[1], moveUp = false) },
                    second = { concurrentPlanRepo.moveWorkoutTemplate(planId, templateIds[3], moveUp = false) }
                )
                assertEquals(
                    listOf("Treino A", "Treino B", "Treino C", "Treino D"),
                    concurrentDb.planDao().getTemplatesForPlan(planId).map { it.name }
                )

                runTogether(
                    first = { concurrentPlanRepo.moveWorkoutExercise(exerciseTemplateId, workoutExerciseIds[1], moveUp = true) },
                    second = { concurrentPlanRepo.moveWorkoutExercise(exerciseTemplateId, workoutExerciseIds[3], moveUp = true) }
                )
                val reorderedExercises = concurrentDb.planDao().getWorkoutExercises(exerciseTemplateId)
                assertEquals(
                    listOf(exerciseIds[1], exerciseIds[0], exerciseIds[3], exerciseIds[2]),
                    reorderedExercises.map { it.exerciseId }
                )
                assertEquals(listOf(0, 1, 2, 3), reorderedExercises.map { it.orderIndex })

                runTogether(
                    first = { concurrentPlanRepo.moveWorkoutExercise(exerciseTemplateId, workoutExerciseIds[1], moveUp = false) },
                    second = { concurrentPlanRepo.moveWorkoutExercise(exerciseTemplateId, workoutExerciseIds[3], moveUp = false) }
                )
                val restoredExercises = concurrentDb.planDao().getWorkoutExercises(exerciseTemplateId)
                assertEquals(exerciseIds, restoredExercises.map { it.exerciseId })
                assertEquals(listOf(0, 1, 2, 3), restoredExercises.map { it.orderIndex })
            }
        } finally {
            concurrentDb.close()
            queryExecutor.shutdownNow()
            transactionExecutor.shutdownNow()
        }
    }

    @Test
    fun sessionRepository_suggestionsFallbackHistoryAndDeletionEdgeCases() = runTest {
        val eqId = catalogRepo.createEquipment("Supino Teste", EquipmentCategory.BENCH_RACK)
        val exId = catalogRepo.createExercise("Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eqId)
        val planId = planRepo.createPlan("ABC")
        val emptyTemplateId = planRepo.createWorkoutTemplate(planId, "Treino Vazio")
        val templateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        planRepo.addExerciseToWorkout(templateId, exId, targetSets = 3, targetReps = 10, restSeconds = 90)

        // Template inexistente lança erro
        try {
            sessionRepo.startWorkoutSession(9999L)
            fail("Template inexistente deveria lançar erro")
        } catch (_: IllegalArgumentException) {
        }

        // Template vazio não pode iniciar sessão e preserva sessão existente em replaceInProgressSessionWithNewWorkout
        try {
            sessionRepo.startWorkoutSession(emptyTemplateId, startedAtEpochMs = 500L)
            fail("Template vazio deveria lançar erro")
        } catch (_: IllegalArgumentException) {
        }

        // Sessão 1 concluída com apenas 1 série concluída (série 2 não concluída)
        val s1 = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 1000L)
        val s1Sets = db.sessionDao().getSetsForSession(s1)
        assertEquals(3, s1Sets.size)
        assertEquals(0.0, s1Sets[0].weightKg, 0.001)
        sessionRepo.updateSetWeight(s1Sets[0].id, 80.0)
        sessionRepo.updateSetReps(s1Sets[0].id, 10)
        sessionRepo.updateSetCompleted(s1Sets[0].id, completed = true, completedAtEpochMs = 1100L)
        val refreshedFirst = db.sessionDao().getSetsForSession(s1).first()
        assertEquals(80.0, refreshedFirst.weightKg, 0.001)
        assertEquals(10, refreshedFirst.reps)
        assertTrue(refreshedFirst.completed)
        // Série 2 fica completed = false (não deve entrar na sugestão)
        sessionRepo.finishSession(s1, finishedAtEpochMs = 1300L)
        sessionRepo.finishSession(9999L, finishedAtEpochMs = 1300L) // no-op seguro

        // Sessão 2 em aberto não deve contaminar sugestões nem histórico concluído
        val s2 = db.sessionDao().insertSession(
            WorkoutSessionEntity(
                planId = planId,
                workoutTemplateId = templateId,
                workoutNameSnapshot = "Treino A",
                startedAtEpochMs = 2000L,
                finishedAtEpochMs = null
            )
        )
        db.sessionDao().insertSet(
            SessionSetEntity(
                sessionId = s2,
                exerciseId = exId,
                exerciseNameSnapshot = "Supino Reto",
                equipmentNameSnapshot = "Supino Teste",
                exerciseOrderIndex = 0,
                setNumber = 1,
                weightKg = 999.0,
                reps = 1,
                completed = true,
                completedAtEpochMs = 2100L
            )
        )
        assertNotNull(sessionRepo.observeInProgressSession().first())

        // Sessão 3 recebe sugestão da série 1 para S1, e fallbackLastSet (80.0) para S2 e S3!
        val s3 = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 3000L)
        val s3Sets = sessionRepo.observeSetsForSession(s3).first()
        assertEquals(80.0, s3Sets[0].weightKg, 0.001)
        assertEquals(80.0, s3Sets[1].weightKg, 0.001)
        assertEquals(80.0, s3Sets[2].weightKg, 0.001)

        // addExtraSet + removeSet (inclusive série intermediária renumerando 1..N) + erro para exerciseOrderIndex inexistente
        val extraId = sessionRepo.addExtraSet(s3, exerciseOrderIndex = 0)
        val fourSets = sessionRepo.observeSetsForSession(s3).first()
        assertEquals(listOf(1, 2, 3, 4), fourSets.map { it.setNumber })
        sessionRepo.updateSetWeight(fourSets[2].id, 92.5)
        // Remover a série intermediária S2 renumera as restantes para 1, 2, 3 sem lacunas
        sessionRepo.removeSet(fourSets[1].id)
        val afterMiddleRemove = sessionRepo.observeSetsForSession(s3).first()
        assertEquals(listOf(1, 2, 3), afterMiddleRemove.map { it.setNumber })
        assertEquals(92.5, afterMiddleRemove[1].weightKg, 0.001)
        sessionRepo.removeSet(extraId)
        assertEquals(listOf(1, 2), sessionRepo.observeSetsForSession(s3).first().map { it.setNumber })
        sessionRepo.removeSet(9999L) // no-op seguro

        try {
            sessionRepo.addExtraSet(s3, exerciseOrderIndex = 99)
            fail("exerciseOrderIndex inexistente deveria lançar erro")
        } catch (_: IllegalArgumentException) {
        }

        // replaceInProgressSessionWithNewWorkout preserva sessão em andamento se novo template for vazio/inválido
        val activeSessionId = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 9_000L)
        try {
            sessionRepo.replaceInProgressSessionWithNewWorkout(activeSessionId, emptyTemplateId, startedAtEpochMs = 9_500L)
            fail("Troca para template vazio deveria lançar erro")
        } catch (_: IllegalArgumentException) {
        }
        assertNotNull(sessionRepo.observeInProgressSession().first())
        sessionRepo.discardSession(activeSessionId)

        // Excluir s2 e s3; histórico concluído e por exercício preservam snapshots mesmo apagando o plano
        sessionRepo.discardSession(s2)
        sessionRepo.discardSession(s3)
        planRepo.deletePlan(planId)

        val completedSummaries = sessionRepo.observeCompletedSessionsWithSets().first()
        assertEquals(1, completedSummaries.size)
        assertEquals("Treino A", completedSummaries.first().session.workoutNameSnapshot)
        assertEquals(1, sessionRepo.observeCompletedSessions().first().size)

        val exHistory = sessionRepo.observeExerciseHistory(exId).first()
        assertEquals(1, exHistory.size)
        assertTrue(exHistory.single().completed)
        assertEquals("Supino Reto", exHistory.first().exerciseNameSnapshot)
    }

    @Test
    fun sessionRepository_appliesDoubleProgressionAndStartsRepRangeAtFloor() = runTest {
        val equipmentId = catalogRepo.createEquipment("Barra Progressão", EquipmentCategory.BENCH_RACK)
        val exerciseId = catalogRepo.createExercise(
            "Agachamento Progressão",
            MuscleGroup.QUADS,
            null,
            equipmentId
        )
        val planId = planRepo.createPlan("Progressão")
        val templateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        planRepo.addExerciseToWorkout(
            workoutTemplateId = templateId,
            exerciseId = exerciseId,
            targetSets = 2,
            targetReps = 12,
            restSeconds = 90,
            targetRepsMin = 8
        )

        val previousSessionId = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 1_000L)
        val previousSets = sessionRepo.observeSetsForSession(previousSessionId).first()
        previousSets.forEach { set ->
            sessionRepo.updateSetWeight(set.id, 39.5)
            sessionRepo.updateSetReps(set.id, 12)
            sessionRepo.updateSetCompleted(set.id, true, 2_000L + set.setNumber)
        }
        sessionRepo.finishSession(previousSessionId, finishedAtEpochMs = 3_000L)

        val consolidatingSessionId = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 4_000L)
        val consolidatingSets = sessionRepo.observeSetsForSession(consolidatingSessionId).first()
        assertEquals(listOf(39.5, 39.5), consolidatingSets.map { it.weightKg })
        assertEquals(listOf(12, 12), consolidatingSets.map { it.reps })
        consolidatingSets.forEach { set ->
            sessionRepo.updateSetCompleted(set.id, true, 5_000L + set.setNumber)
        }
        sessionRepo.finishSession(consolidatingSessionId, finishedAtEpochMs = 6_000L)

        val nextSessionId = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 7_000L)
        val nextSets = sessionRepo.observeSetsForSession(nextSessionId).first()
        assertEquals(listOf(41.5, 41.5), nextSets.map { it.weightKg })
        assertEquals(listOf(8, 8), nextSets.map { it.reps })
        assertTrue(nextSets.none { it.completed })

        sessionRepo.discardSession(nextSessionId)
        val preferences = DataStorePreferencesRepository(ApplicationProvider.getApplicationContext<Context>())
        preferences.resetToDefaults()
        preferences.setProgressionCooldownSession(exerciseId, consolidatingSessionId)
        val cooldownRepo = RoomSessionRepository(
            db.sessionDao(),
            db.planDao(),
            object : DatabaseTransactionRunner {
                override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
            },
            preferences
        )
        val cooldownSessionId = cooldownRepo.startWorkoutSession(templateId, startedAtEpochMs = 8_000L)
        val cooldownSets = cooldownRepo.observeSetsForSession(cooldownSessionId).first()
        assertEquals(listOf(39.5, 39.5), cooldownSets.map { it.weightKg })
        assertEquals(listOf(12, 12), cooldownSets.map { it.reps })
        cooldownRepo.discardSession(cooldownSessionId)
    }

    @Test
    fun sessionRepository_mixedTrackingModesPrefillAndSetUpdates() = runTest {
        val bwEq = catalogRepo.createEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT)
        val bwEx = catalogRepo.createExercise(
            "Flexão", MuscleGroup.CHEST, MuscleGroup.TRICEPS, bwEq,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
        )
        val durEx = catalogRepo.createExercise(
            "Prancha", MuscleGroup.CORE, null, bwEq,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )
        val cardioEx = catalogRepo.createExercise(
            "Esteira", MuscleGroup.FULL_BODY, null, bwEq,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )

        val planId = planRepo.createPlan("Misto", createdAtEpochMs = 100L)
        val tplId = planRepo.createWorkoutTemplate(planId, "Treino Misto")
        planRepo.addExerciseToWorkout(tplId, bwEx, targetSets = 2, targetReps = 15, restSeconds = 60)
        planRepo.addExerciseToWorkout(tplId, durEx, targetSets = 2, targetReps = 1, restSeconds = 45, targetDurationSeconds = 45)
        planRepo.addExerciseToWorkout(tplId, cardioEx, targetSets = 1, targetReps = 1, restSeconds = 0, targetDurationSeconds = 1200, targetDistanceKm = 2.5)

        val s1 = sessionRepo.startWorkoutSession(tplId, startedAtEpochMs = 1_000L)
        val s1Sets = sessionRepo.observeSetsForSession(s1).first()
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS, s1Sets[0].trackingTypeSnapshot)
        assertEquals(15, s1Sets[0].reps)
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION, s1Sets[2].trackingTypeSnapshot)
        assertEquals(45, s1Sets[2].durationSeconds)
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE, s1Sets[4].trackingTypeSnapshot)
        assertEquals(1200, s1Sets[4].durationSeconds)
        assertEquals(2.5, s1Sets[4].distanceKm!!, 0.001)

        // Edita e conclui s1
        sessionRepo.updateSetReps(s1Sets[0].id, 20)
        sessionRepo.updateSetDurationSeconds(s1Sets[2].id, 60)
        sessionRepo.updateSetDurationSeconds(s1Sets[4].id, 1500)
        sessionRepo.updateSetDistanceKm(s1Sets[4].id, 3.1)
        s1Sets.forEach { sessionRepo.updateSetCompleted(it.id, true, 2_000L) }
        sessionRepo.finishSession(s1, finishedAtEpochMs = 2_500L)

        // Após 1 sessão batendo a meta, s2 consolida valores anteriores (regra de 2 sessões); cardio herda última sessão
        val s2 = sessionRepo.startWorkoutSession(tplId, startedAtEpochMs = 5_000L)
        val s2Sets = sessionRepo.observeSetsForSession(s2).first()
        assertEquals(20, s2Sets[0].reps)
        assertEquals(60, s2Sets[2].durationSeconds)
        assertEquals(1500, s2Sets[4].durationSeconds)
        assertEquals(3.1, s2Sets[4].distanceKm!!, 0.001)

        // Série extra preserva trackingTypeSnapshot, durationSeconds e distanceKm
        val extraId = sessionRepo.addExtraSet(s2, exerciseOrderIndex = 2)
        val extraSet = sessionRepo.observeSetsForSession(s2).first().first { it.id == extraId }
        assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE, extraSet.trackingTypeSnapshot)
        assertEquals(1500, extraSet.durationSeconds)
        assertEquals(3.1, extraSet.distanceKm!!, 0.001)

        // Sessão concluída sem séries marcadas como concluídas para flexão não aparece em observeExerciseHistory
        sessionRepo.finishSession(s2, finishedAtEpochMs = 6_000L)
        val bwHistory = sessionRepo.observeExerciseHistory(bwEx).first()
        assertEquals(listOf(s1), bwHistory.map { it.sessionId }.distinct())
        assertTrue(bwHistory.all { it.completed })
    }

    @Test
    fun planRepository_importPlanIsAdditiveAndRoundTripsExport() = runTest {
        val eqId = catalogRepo.createEquipment("Barra Reta", EquipmentCategory.FREE_WEIGHT)
        val ex1 = catalogRepo.createExercise("Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eqId)
        val ex2 = catalogRepo.createExercise("Remada Curvada", MuscleGroup.BACK, MuscleGroup.BICEPS, eqId)

        // Plano e sessão existentes que NÃO devem ser afetados pela importação aditiva
        val existingPlanId = planRepo.createPlan("Plano Existente", createdAtEpochMs = 100L)
        val existingTplId = planRepo.createWorkoutTemplate(existingPlanId, "Treino Original")
        planRepo.addExerciseToWorkout(existingTplId, ex1, 3, 10, 90)
        val existingSessionId = sessionRepo.startWorkoutSession(existingTplId, startedAtEpochMs = 200L)
        sessionRepo.finishSession(existingSessionId, finishedAtEpochMs = 300L)

        val rawJson = """
            {
              "schemaVersion": 1,
              "planName": "Importado Upper/Lower",
              "workouts": [
                {
                  "name": "Upper",
                  "exercises": [
                    { "name": "supino reto", "equipmentName": "Barra Reta", "sets": 4, "reps": 8, "restSeconds": 90 },
                    { "name": "remada curvada", "sets": 3, "reps": 10, "restSeconds": 75 }
                  ]
                }
              ],
              "weeklySchedule": {
                "MON": "Upper",
                "THU": "Upper"
              }
            }
        """.trimIndent()

        val catalog = catalogRepo.observeExercisesWithEquipment().first()
        val parsed = com.gymslut.app.data.repository.PlanTransferManager.parseAndValidate(rawJson)
        val preview = com.gymslut.app.data.repository.PlanTransferManager.buildPreview(parsed, catalog)
        assertTrue(preview.canConfirm)

        val importedPlanId = planRepo.importPlan(preview, activateOnImport = false, createdAtEpochMs = 500L)
        val allPlans = planRepo.observeAllPlans().first()
        assertEquals(2, allPlans.size)
        assertTrue(allPlans.first { it.id == existingPlanId }.isActive)
        assertEquals(false, allPlans.first { it.id == importedPlanId }.isActive)
        assertEquals(1, sessionRepo.observeCompletedSessions().first().size)

        // Round-trip export -> parse -> preview
        val exportedJson = planRepo.exportPlanToJson(importedPlanId)
        val reparsed = com.gymslut.app.data.repository.PlanTransferManager.parseAndValidate(exportedJson)
        assertEquals("Importado Upper/Lower", reparsed.payload.planName)
        assertEquals(2, reparsed.payload.workouts.first().exercises.size)
        assertEquals("Upper", reparsed.normalizedSchedule[1])
        assertEquals("Upper", reparsed.normalizedSchedule[4])
    }

    @Test
    fun planRepository_importAndExportRoundTripPreservesDurationAndDistanceV2() = runTest {
        val bwEq = catalogRepo.createEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT)
        val macEq = catalogRepo.createEquipment("Esteira", EquipmentCategory.MACHINE)
        catalogRepo.createExercise("Prancha", MuscleGroup.CORE, null, bwEq, trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION)
        catalogRepo.createExercise("Esteira Corrida", MuscleGroup.FULL_BODY, null, macEq, trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE)

        val v2Json = """
            {
              "schemaVersion": 2,
              "planName": "Misto V2",
              "workouts": [
                {
                  "name": "Cardio e Core",
                  "exercises": [
                    { "name": "Prancha", "sets": 3, "durationSeconds": 45, "restSeconds": 45 },
                    { "name": "Esteira Corrida", "sets": 1, "durationMinutes": 25, "distanceKm": 3.5, "restSeconds": 0 }
                  ]
                }
              ],
              "weeklySchedule": { "TUE": "Cardio e Core" }
            }
        """.trimIndent()

        val catalog = catalogRepo.observeExercisesWithEquipment().first()
        val preview = com.gymslut.app.data.repository.PlanTransferManager.buildPreview(
            com.gymslut.app.data.repository.PlanTransferManager.parseAndValidate(v2Json),
            catalog
        )
        val planId = planRepo.importPlan(preview, activateOnImport = true, createdAtEpochMs = 1_000L)
        val exported = planRepo.exportPlanToJson(planId)
        assertTrue(exported.contains("\"schemaVersion\": 2"))
        assertTrue(exported.contains("\"durationSeconds\": 45"))
        assertTrue(exported.contains("\"durationMinutes\": 25"))
        assertTrue(exported.contains("\"distanceKm\": 3.5"))

        val reparsed = com.gymslut.app.data.repository.PlanTransferManager.parseAndValidate(exported)
        assertEquals(25 * 60, reparsed.payload.workouts.first().exercises[1].durationMinutes!! * 60)
        assertEquals(3.5, reparsed.payload.workouts.first().exercises[1].distanceKm!!, 0.001)
    }

    @Test
    fun trackingModeReconciliation_catalogUpdate_crossModeReplace_contiguousRemove_andHistoryFilter() = runTest {
        val txRunner = com.gymslut.app.data.local.RoomDatabaseTransactionRunner(db)
        val fullCatalogRepo = RoomCatalogRepository(
            equipmentDao = db.equipmentDao(),
            exerciseDao = db.exerciseDao(),
            planDao = db.planDao(),
            transactionRunner = txRunner
        )
        val fullSessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao(), txRunner)

        val eqId = fullCatalogRepo.createEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT)
        val plankId = fullCatalogRepo.createExercise(
            "Prancha", MuscleGroup.CORE, null, eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )
        val pushupId = fullCatalogRepo.createExercise(
            "Flexão", MuscleGroup.CHEST, null, eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
        )
        val isoHoldId = fullCatalogRepo.createExercise(
            "Isometria", MuscleGroup.CORE, null, eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )

        val planId = planRepo.createPlan("Treino Misto")
        planRepo.setActivePlan(planId)
        val templateId = planRepo.createWorkoutTemplate(planId, "Dia A")
        val we1 = planRepo.addExerciseToWorkout(templateId, plankId, targetSets = 2, targetReps = 1, restSeconds = 45, targetDurationSeconds = 60)
        val we2 = planRepo.addExerciseToWorkout(templateId, pushupId, targetSets = 2, targetReps = 12, restSeconds = 60)
        val we3 = planRepo.addExerciseToWorkout(templateId, isoHoldId, targetSets = 2, targetReps = 1, restSeconds = 45, targetDurationSeconds = 30)

        // 1. removeWorkoutExercise mantém orderIndex contíguo (0..1)
        planRepo.removeWorkoutExercise(we2)
        assertEquals(listOf(0, 1), db.planDao().getWorkoutExercises(templateId).map { it.orderIndex })

        // 2. Trocar trackingType no catálogo sanitiza workout_exercises vinculados atomicamente
        fullCatalogRepo.updateExercise(
            id = plankId,
            name = "Prancha",
            primaryMuscle = MuscleGroup.CORE,
            secondaryMuscle = null,
            equipmentId = eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
        )
        val sanitizedWe1 = db.planDao().getWorkoutExerciseById(we1)!!
        assertEquals(com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer.DEFAULT_REPS, sanitizedWe1.targetReps)
        assertNull(sanitizedWe1.targetDurationSeconds)

        // 3. Substituir DURATION -> BODYWEIGHT_REPS sem histórico usa DEFAULT_REPS (nunca 1) e sanitiza ficha
        val sessionId = fullSessionRepo.startWorkoutSession(templateId)
        fullSessionRepo.replaceSessionExercise(
            sessionId = sessionId,
            exerciseOrderIndex = 1,
            newExerciseId = pushupId,
            fallbackRestSeconds = 45,
            alsoUpdateTemplate = true
        )
        val replacedSets = db.sessionDao().getSetsForSession(sessionId).filter { it.exerciseOrderIndex == 1 }
        assertEquals(2, replacedSets.size)
        assertEquals(com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer.DEFAULT_REPS, replacedSets[0].reps)
        assertNull(replacedSets[0].durationSeconds)
        val updatedWe3 = db.planDao().getWorkoutExerciseById(we3)!!
        assertEquals(pushupId, updatedWe3.exerciseId)
        assertEquals(com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer.DEFAULT_REPS, updatedWe3.targetReps)
        assertNull(updatedWe3.targetDurationSeconds)

        // 4. getLatestCompletedSetsForExercise filtra por trackingTypeSnapshot no SQL
        val firstSet = db.sessionDao().getSetsForSession(sessionId).first { it.exerciseOrderIndex == 1 }
        fullSessionRepo.updateSetReps(firstSet.id, 18)
        fullSessionRepo.updateSetCompleted(firstSet.id, true, 5_000L)
        fullSessionRepo.finishSession(sessionId, finishedAtEpochMs = 6_000L)

        val bwHistory = db.sessionDao().getLatestCompletedSetsForExercise(
            pushupId,
            com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
        )
        assertEquals(1, bwHistory.size)
        assertEquals(18, bwHistory[0].reps)

        val durationHistory = db.sessionDao().getLatestCompletedSetsForExercise(
            pushupId,
            com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )
        assertTrue(durationHistory.isEmpty())
    }

    @Test
    fun addSessionExercise_handlesTrackingTypesHistoryTemplatesAndValidation() = runTest {
        val txRunner = com.gymslut.app.data.local.RoomDatabaseTransactionRunner(db)
        val fullCatalogRepo = RoomCatalogRepository(
            equipmentDao = db.equipmentDao(),
            exerciseDao = db.exerciseDao(),
            planDao = db.planDao(),
            transactionRunner = txRunner
        )
        val fullSessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao(), txRunner)

        val eqId = fullCatalogRepo.createEquipment("Geral", EquipmentCategory.BODYWEIGHT)
        val benchId = fullCatalogRepo.createExercise(
            "Supino",
            MuscleGroup.CHEST,
            null,
            eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS
        )
        val plankId = fullCatalogRepo.createExercise(
            "Prancha",
            MuscleGroup.CORE,
            null,
            eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )
        val runId = fullCatalogRepo.createExercise(
            "Corrida",
            MuscleGroup.FULL_BODY,
            null,
            eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        val planId = planRepo.createPlan("Plano Add")
        planRepo.setActivePlan(planId)
        val templateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        planRepo.addExerciseToWorkout(templateId, benchId, targetSets = 1, targetReps = 10, restSeconds = 60)

        // Sessão prévia para gerar histórico de carga no Supino
        val prevSession = fullSessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 1_000L)
        val prevSet = db.sessionDao().getSetsForSession(prevSession).first()
        fullSessionRepo.updateSetWeight(prevSet.id, 75.0)
        fullSessionRepo.updateSetReps(prevSet.id, 8)
        fullSessionRepo.updateSetCompleted(prevSet.id, true, 1_500L)
        fullSessionRepo.finishSession(prevSession, finishedAtEpochMs = 2_000L)

        // Nova sessão ativa
        val activeSession = fullSessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 3_000L)

        // 1. Adicionar exercício repetido (Supino) somente na sessão: aplica histórico e preserva ficha
        fullSessionRepo.addSessionExercise(
            sessionId = activeSession,
            exerciseId = benchId,
            targetSets = 2,
            restSeconds = 90,
            alsoUpdateTemplate = false
        )
        val afterRepeat = db.sessionDao().getSetsForSession(activeSession)
        val repeatedSets = afterRepeat.filter { it.exerciseOrderIndex == 1 }
        assertEquals(2, repeatedSets.size)
        assertEquals(75.0, repeatedSets[0].weightKg, 0.001)
        assertEquals(8, repeatedSets[0].reps)
        assertEquals(90, repeatedSets[0].restSeconds)
        assertEquals(1, db.planDao().getWorkoutExercises(templateId).size)

        // 2. Adicionar Prancha (DURATION) atualizando a ficha original
        fullSessionRepo.addSessionExercise(
            sessionId = activeSession,
            exerciseId = plankId,
            targetSets = 3,
            restSeconds = 45,
            alsoUpdateTemplate = true
        )
        val plankSets = db.sessionDao().getSetsForSession(activeSession).filter { it.exerciseOrderIndex == 2 }
        assertEquals(3, plankSets.size)
        assertEquals(1, plankSets[0].reps)
        assertEquals(45, plankSets[0].durationSeconds)
        val templateExercises = db.planDao().getWorkoutExercises(templateId)
        assertEquals(2, templateExercises.size)
        assertEquals(plankId, templateExercises[1].exerciseId)
        assertEquals(3, templateExercises[1].targetSets)
        assertEquals(45, templateExercises[1].targetDurationSeconds)

        // 3. Excluir ficha original após início da sessão e adicionar Corrida (CARDIO_TIME_DISTANCE) com alsoUpdateTemplate = true
        db.planDao().deleteTemplateById(templateId)
        fullSessionRepo.addSessionExercise(
            sessionId = activeSession,
            exerciseId = runId,
            targetSets = 1,
            restSeconds = 0,
            alsoUpdateTemplate = true
        )
        val cardioSets = db.sessionDao().getSetsForSession(activeSession).filter { it.exerciseOrderIndex == 3 }
        assertEquals(1, cardioSets.size)
        assertEquals(1200, cardioSets[0].durationSeconds)
        assertEquals(0, cardioSets[0].restSeconds)

        // 4. Validações de parâmetros inválidos
        assertTrue(runCatching {
            fullSessionRepo.addSessionExercise(activeSession, benchId, targetSets = 0, restSeconds = 60, alsoUpdateTemplate = false)
        }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching {
            fullSessionRepo.addSessionExercise(activeSession, benchId, targetSets = 21, restSeconds = 60, alsoUpdateTemplate = false)
        }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching {
            fullSessionRepo.addSessionExercise(activeSession, benchId, targetSets = 3, restSeconds = 601, alsoUpdateTemplate = false)
        }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun sanitizeTargetRepsMin_onImportPlan_and_cardioReplace_zeroesRestSeconds() = runTest {
        val txRunner = com.gymslut.app.data.local.RoomDatabaseTransactionRunner(db)
        val catalogRepo = RoomCatalogRepository(
            equipmentDao = db.equipmentDao(),
            exerciseDao = db.exerciseDao(),
            planDao = db.planDao(),
            transactionRunner = txRunner
        )
        val planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
        val sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao(), txRunner)

        val eqId = catalogRepo.createEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT)
        val plankId = catalogRepo.createExercise(
            name = "Prancha",
            primaryMuscle = MuscleGroup.CORE,
            secondaryMuscle = null,
            equipmentId = eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION
        )
        val benchId = catalogRepo.createExercise(
            name = "Supino",
            primaryMuscle = MuscleGroup.CHEST,
            secondaryMuscle = null,
            equipmentId = eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS
        )
        val runId = catalogRepo.createExercise(
            name = "Esteira",
            primaryMuscle = MuscleGroup.FULL_BODY,
            secondaryMuscle = null,
            equipmentId = eqId,
            trackingType = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )

        val json = """
            {
              "schemaVersion": 2,
              "planName": "Teste RepsMin",
              "workouts": [
                {
                  "name": "Dia A",
                  "exercises": [
                    { "name": "Prancha", "sets": 3, "reps": 10, "repsMin": 8, "durationSeconds": 45, "restSeconds": 45 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val catalog = catalogRepo.observeExercisesWithEquipment().first()
        val preview = com.gymslut.app.data.repository.PlanTransferManager.buildPreview(
            com.gymslut.app.data.repository.PlanTransferManager.parseAndValidate(json),
            catalog
        )
        val planId = planRepo.importPlan(preview, activateOnImport = true, createdAtEpochMs = 1_000L)
        val importedTemplate = db.planDao().getTemplatesForPlan(planId).single()
        val importedEx = db.planDao().getWorkoutExercises(importedTemplate.id).single()
        assertEquals(plankId, importedEx.exerciseId)
        assertEquals(1, importedEx.targetReps)
        assertNull(importedEx.targetRepsMin)

        val weightTemplateId = planRepo.createWorkoutTemplate(planId, "Dia B")
        planRepo.addExerciseToWorkout(
            weightTemplateId,
            benchId,
            targetSets = 3,
            targetReps = 12,
            restSeconds = 90,
            targetRepsMin = 8
        )
        val sessionId = sessionRepo.startWorkoutSession(weightTemplateId)
        sessionRepo.replaceSessionExercise(
            sessionId = sessionId,
            exerciseOrderIndex = 0,
            newExerciseId = runId,
            fallbackRestSeconds = 90,
            alsoUpdateTemplate = true
        )
        val cardioSets = db.sessionDao().getSetsForSession(sessionId)
        assertTrue(cardioSets.isNotEmpty())
        assertTrue(cardioSets.all { it.restSeconds == 0 })
        val updatedTemplateEx = db.planDao().getWorkoutExercises(weightTemplateId).single()
        assertEquals(1, updatedTemplateEx.targetReps)
        assertNull(updatedTemplateEx.targetRepsMin)
        assertEquals(0, updatedTemplateEx.restSeconds)
    }
}
