package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.BackupValidationException
import com.gymslut.app.data.repository.RoomBackupRepository
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupManagerTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var catalogRepo: RoomCatalogRepository
    private lateinit var planRepo: RoomPlanRepository
    private lateinit var sessionRepo: RoomSessionRepository
    private lateinit var bodyWeightRepo: RoomBodyWeightRepository
    private lateinit var waistRepo: RoomWaistMeasurementRepository
    private lateinit var backupRepo: RoomBackupRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
        planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
        sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao())
        bodyWeightRepo = RoomBodyWeightRepository(db.bodyWeightDao())
        waistRepo = RoomWaistMeasurementRepository(db.waistMeasurementDao())
        backupRepo = RoomBackupRepository(db.backupDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun exportAndRestore_roundTripPreservesAllTablesAndNullableSnapshots() = runTest {
        val eqId = catalogRepo.createEquipment("Supino Reto", EquipmentCategory.BENCH_RACK)
        val exId = catalogRepo.createExercise("Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eqId)
        val planId = planRepo.createPlan("ABC", createdAtEpochMs = 100L)
        val templateId = planRepo.createWorkoutTemplate(planId, "Treino A")
        planRepo.addExerciseToWorkout(templateId, exId, 3, 10, 90)
        planRepo.setScheduleDay(planId, 1, templateId)

        val sessionId = sessionRepo.startWorkoutSession(templateId, startedAtEpochMs = 1_000L)
        val sets = db.sessionDao().getSetsForSession(sessionId)
        assertEquals(90, sets.first().restSeconds)
        sessionRepo.updateSet(sets.first().copy(weightKg = 80.0, reps = 10, completed = true, completedAtEpochMs = 1_100L))
        sessionRepo.finishSession(sessionId, finishedAtEpochMs = 2_000L)
        bodyWeightRepo.addWeight(weightKg = 84.5, measuredAtEpochMs = 3_000L)
        waistRepo.addMeasurement(circumferenceCm = 93.2, measuredAtEpochMs = 4_000L)

        val exportedJson = backupRepo.exportToJson(exportedAtEpochMs = 5_000L)
        assertTrue(exportedJson.contains("\"schemaVersion\": 4"))
        assertTrue(exportedJson.contains("\"bodyWeights\""))
        assertTrue(exportedJson.contains("\"waistMeasurements\""))
        assertTrue(exportedJson.contains("\"restSeconds\": 90"))

        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(0, db.equipmentDao().getAll().size)

        backupRepo.restoreFromJson(exportedJson)

        assertEquals(1, db.equipmentDao().getAll().size)
        assertEquals(1, db.exerciseDao().getAll().size)
        assertEquals(1, db.backupDao().getAllPlans().size)
        assertEquals(1, db.backupDao().getAllTemplates().size)
        assertEquals(1, db.backupDao().getAllWorkoutExercises().size)
        assertEquals(7, db.backupDao().getAllWeeklySchedules().size)
        assertEquals(1, db.backupDao().getAllSessions().size)
        assertEquals(3, db.backupDao().getAllSessionSets().size)
        assertEquals(90, db.backupDao().getAllSessionSets().first().restSeconds)
        assertEquals(1, db.backupDao().getAllBodyWeights().size)
        assertEquals(84.5, db.backupDao().getAllBodyWeights().first().weightKg, 0.001)
        assertEquals(1, db.backupDao().getAllWaistMeasurements().size)
        assertEquals(93.2, db.backupDao().getAllWaistMeasurements().first().circumferenceCm, 0.001)

        // Backup legado schemaVersion = 3 (sem waistMeasurements, com restSeconds)
        val v3Json = """
            {
              "schemaVersion": 3,
              "exportedAtEpochMs": 300,
              "workoutSessions": [
                {"id": 1, "planId": null, "workoutTemplateId": null, "workoutNameSnapshot": "Treino V3", "startedAtEpochMs": 10, "finishedAtEpochMs": 20}
              ],
              "sessionSets": [
                {"id": 1, "sessionId": 1, "exerciseId": null, "exerciseNameSnapshot": "Supino", "equipmentNameSnapshot": "Barra", "exerciseOrderIndex": 0, "setNumber": 1, "weightKg": 75.0, "reps": 10, "completed": true, "completedAtEpochMs": 15, "restSeconds": 60}
              ],
              "bodyWeights": [
                {"id": 1, "weightKg": 81.5, "measuredAtEpochMs": 100}
              ]
            }
        """.trimIndent()
        backupRepo.restoreFromJson(v3Json)
        assertEquals(1, db.backupDao().getAllSessions().size)
        assertEquals(60, db.backupDao().getAllSessionSets().first().restSeconds)
        assertEquals(1, db.backupDao().getAllBodyWeights().size)
        assertTrue(db.backupDao().getAllWaistMeasurements().isEmpty())

        // Backup legado schemaVersion = 2 (com bodyWeights, sem restSeconds em sessionSets)
        val v2Json = """
            {
              "schemaVersion": 2,
              "exportedAtEpochMs": 200,
              "workoutSessions": [
                {"id": 1, "planId": null, "workoutTemplateId": null, "workoutNameSnapshot": "Treino V2", "startedAtEpochMs": 10, "finishedAtEpochMs": 20}
              ],
              "sessionSets": [
                {"id": 1, "sessionId": 1, "exerciseId": null, "exerciseNameSnapshot": "Supino", "equipmentNameSnapshot": "Barra", "exerciseOrderIndex": 0, "setNumber": 1, "weightKg": 70.0, "reps": 10, "completed": true, "completedAtEpochMs": 15}
              ],
              "bodyWeights": [
                {"id": 1, "weightKg": 82.0, "measuredAtEpochMs": 100}
              ]
            }
        """.trimIndent()
        backupRepo.restoreFromJson(v2Json)
        assertEquals(1, db.backupDao().getAllSessions().size)
        assertEquals(null, db.backupDao().getAllSessionSets().first().restSeconds)
        assertEquals(1, db.backupDao().getAllBodyWeights().size)

        // Backup legado schemaVersion = 1 (sem bodyWeights) com FKs nulas e 0 planos ativos
        val snapshotOnlyJson = """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 100,
              "workoutSessions": [
                {"id": 1, "planId": null, "workoutTemplateId": null, "workoutNameSnapshot": "Antigo", "startedAtEpochMs": 10, "finishedAtEpochMs": 20}
              ],
              "sessionSets": [
                {"id": 1, "sessionId": 1, "exerciseId": null, "exerciseNameSnapshot": "Supino", "equipmentNameSnapshot": "Barra", "exerciseOrderIndex": 0, "setNumber": 1, "weightKg": 60.0, "reps": 10, "completed": true, "completedAtEpochMs": 15}
              ]
            }
        """.trimIndent()
        backupRepo.restoreFromJson(snapshotOnlyJson)
        assertEquals(1, db.backupDao().getAllSessions().size)
        assertEquals(1, db.backupDao().getAllSessionSets().size)
        assertTrue(db.backupDao().getAllBodyWeights().isEmpty())
        assertTrue(db.backupDao().getAllWaistMeasurements().isEmpty())
    }

    @Test
    fun restoreInvalidPayloads_rejectsAllValidationBranchesWithoutCorruptingData() = runTest {
        val eqId = catalogRepo.createEquipment("Polia Alta", EquipmentCategory.CABLE)
        catalogRepo.createExercise("Puxada", MuscleGroup.BACK, null, eqId)

        val invalidInputs = listOf(
            "",
            "   ",
            "{ not valid json",
            """{"schemaVersion":99,"exportedAtEpochMs":1}""",
            // Aparelho duplicado (ID ou nome ignorando caixa/espaços) / sem nome
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"},{"id":1,"name":"B","category":"CABLE"}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Supino","category":"CABLE"},{"id":2,"name":" supino ","category":"CABLE"}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"   ","category":"CABLE"}]}""",
            // Exercício duplicado / FK aparelho inexistente / sem nome
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"}],"exercises":[{"id":1,"name":"X","primaryMuscle":"CHEST","equipmentId":1},{"id":1,"name":"Y","primaryMuscle":"CHEST","equipmentId":1}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[],"exercises":[{"id":1,"name":"X","primaryMuscle":"CHEST","equipmentId":999}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"}],"exercises":[{"id":1,"name":" ","primaryMuscle":"CHEST","equipmentId":1}]}""",
            // Planos duplicados / sem nome / >1 plano ativo
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":false,"createdAtEpochMs":1},{"id":1,"name":"B","isActive":false,"createdAtEpochMs":2}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"   ","isActive":false,"createdAtEpochMs":1}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1},{"id":2,"name":"B","isActive":true,"createdAtEpochMs":2}]}""",
            // Templates duplicados / FK plano inexistente / sem nome / orderIndex negativo
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T1","orderIndex":0},{"id":1,"planId":1,"name":"T2","orderIndex":1}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[],"workoutTemplates":[{"id":1,"planId":99,"name":"T1","orderIndex":0}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T1","orderIndex":-1}]}""",
            // WorkoutExercise duplicado / FK inválida / orderIndex ou bounds inválidos
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"}],"exercises":[{"id":1,"name":"X","primaryMuscle":"CHEST","equipmentId":1}],"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T1","orderIndex":0}],"workoutExercises":[{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":0,"targetSets":3,"targetReps":10,"restSeconds":60},{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":1,"targetSets":3,"targetReps":10,"restSeconds":60}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"}],"exercises":[{"id":1,"name":"X","primaryMuscle":"CHEST","equipmentId":1}],"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T1","orderIndex":0}],"workoutExercises":[{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":0,"targetSets":0,"targetReps":10,"restSeconds":60}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"A","category":"CABLE"}],"exercises":[{"id":1,"name":"X","primaryMuscle":"CHEST","equipmentId":1}],"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T1","orderIndex":0}],"workoutExercises":[{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":-1,"targetSets":3,"targetReps":10,"restSeconds":60}]}""",
            // WeeklySchedule duplicado / dayOfWeek inválido / templateId inválido / cross-plan
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"weeklySchedule":[{"planId":1,"dayOfWeek":1,"workoutTemplateId":null},{"planId":1,"dayOfWeek":1,"workoutTemplateId":null}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"weeklySchedule":[{"planId":1,"dayOfWeek":8,"workoutTemplateId":null}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1}],"weeklySchedule":[{"planId":1,"dayOfWeek":1,"workoutTemplateId":999}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1},{"id":2,"name":"B","isActive":false,"createdAtEpochMs":2}],"workoutTemplates":[{"id":10,"planId":2,"name":"TB","orderIndex":0}],"weeklySchedule":[{"planId":1,"dayOfWeek":1,"workoutTemplateId":10}]}""",
            // Sessões duplicadas / FK inválida / snapshot vazio / finishedAt < startedAt / cross-plan
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1},{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":2}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"planId":999,"workoutNameSnapshot":"T","startedAtEpochMs":1}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"   ","startedAtEpochMs":1}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":500,"finishedAtEpochMs":100}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"trainingPlans":[{"id":1,"name":"A","isActive":true,"createdAtEpochMs":1},{"id":2,"name":"B","isActive":false,"createdAtEpochMs":2}],"workoutTemplates":[{"id":10,"planId":2,"name":"TB","orderIndex":0}],"workoutSessions":[{"id":1,"planId":1,"workoutTemplateId":10,"workoutNameSnapshot":"TB","startedAtEpochMs":100}]}""",
            // Séries duplicadas / FK sessão inválida / peso negativo / setNumber < 1 / orderIndex < 0 / snapshot vazio
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":10.0,"reps":10},{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":2,"weightKg":10.0,"reps":10}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[],"sessionSets":[{"id":1,"sessionId":99,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":10.0,"reps":10}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":-5.0,"reps":10}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":0,"weightKg":10.0,"reps":10}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":-1,"setNumber":1,"weightKg":10.0,"reps":10}]}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"  ","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":10.0,"reps":10}]}""",
            // Versão 0 / Versão 1 com bodyWeights / Pesagens inválidas (ID duplicado, peso <= 0, epoch negativo, chave desconhecida)
            """{"schemaVersion":0,"exportedAtEpochMs":1}""",
            """{"schemaVersion":1,"exportedAtEpochMs":1,"bodyWeights":[{"id":1,"weightKg":80.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":2,"exportedAtEpochMs":1,"bodyWeights":[{"id":1,"weightKg":80.0,"measuredAtEpochMs":100},{"id":1,"weightKg":79.5,"measuredAtEpochMs":200}]}""",
            """{"schemaVersion":2,"exportedAtEpochMs":1,"bodyWeights":[{"id":1,"weightKg":0.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":2,"exportedAtEpochMs":1,"bodyWeights":[{"id":1,"weightKg":-75.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":2,"exportedAtEpochMs":1,"bodyWeights":[{"id":1,"weightKg":75.0,"measuredAtEpochMs":-1}]}""",
            """{"schemaVersion":2,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":10.0,"reps":10,"restSeconds":60}]}""",
            """{"schemaVersion":3,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":10.0,"reps":10,"restSeconds":-5}]}""",
            """{"schemaVersion":3,"exportedAtEpochMs":1,"waistMeasurements":[{"id":1,"circumferenceCm":92.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"waistMeasurements":[{"id":1,"circumferenceCm":92.0,"measuredAtEpochMs":100},{"id":1,"circumferenceCm":91.5,"measuredAtEpochMs":200}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"waistMeasurements":[{"id":1,"circumferenceCm":0.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"waistMeasurements":[{"id":1,"circumferenceCm":-90.0,"measuredAtEpochMs":100}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"waistMeasurements":[{"id":1,"circumferenceCm":90.0,"measuredAtEpochMs":-1}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}],"exercises":[{"id":1,"name":"Supino","primaryMuscle":"CHEST","equipmentId":1,"youtubeUrl":"https://evil.com/video"}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT","customImagePath":"../secret.jpg"}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}],"exercises":[{"id":1,"name":"Supino","primaryMuscle":"CHEST","equipmentId":1,"customImagePath":"/etc/passwd"}]}""",
            """{"schemaVersion":4,"exportedAtEpochMs":1,"unknownField":true}"""
        )

        for (badInput in invalidInputs) {
            try {
                backupRepo.restoreFromJson(badInput)
                fail("Deveria rejeitar backup inválido: $badInput")
            } catch (_: BackupValidationException) {
                // esperado
            }
        }

        assertEquals(1, db.equipmentDao().getAll().size)
        assertEquals(1, db.exerciseDao().getAll().size)
    }

    @Test
    fun exportAndRestore_preservesYoutubeUrlAndAcceptsLegacyV1WithoutYoutubeUrl() = runTest {
        val eqId = catalogRepo.createEquipment("Polia Alta", EquipmentCategory.CABLE)
        val exId = catalogRepo.createExercise(
            name = "Puxada Frontal",
            primaryMuscle = MuscleGroup.BACK,
            secondaryMuscle = MuscleGroup.BICEPS,
            equipmentId = eqId,
            youtubeUrl = "http://youtu.be/test123"
        )

        val exportedJson = backupRepo.exportToJson(exportedAtEpochMs = 10_000L)
        assertTrue(exportedJson.contains("https://youtu.be/test123"))

        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        backupRepo.restoreFromJson(exportedJson)
        assertEquals("https://youtu.be/test123", db.exerciseDao().getById(exId)?.youtubeUrl)

        val legacyV1Json = """{"schemaVersion":1,"exportedAtEpochMs":500,"equipment":[{"id":10,"name":"Barra Reta","category":"FREE_WEIGHT"}],"exercises":[{"id":20,"name":"Rosca Direta","primaryMuscle":"BICEPS","equipmentId":10}]}"""
        backupRepo.restoreFromJson(legacyV1Json)
        val restored = db.exerciseDao().getById(20L)!!
        assertEquals("Rosca Direta", restored.name)
        assertEquals(null, restored.youtubeUrl)
    }
}
