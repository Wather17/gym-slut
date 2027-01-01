package com.gymslut.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.media.AndroidCatalogMediaStorage
import com.gymslut.app.core.media.MediaKind
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudBackupStatus
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.entity.UsageEventEntity
import com.gymslut.app.data.model.AcademyCardBackupDto
import com.gymslut.app.data.model.AcademyPreferencesBackupDto
import com.gymslut.app.data.model.AcademyReviewLogBackupDto
import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.data.model.UsageEventBackupDto
import com.gymslut.app.data.model.DailyHealthMetricBackupDto
import com.gymslut.app.data.model.toEntity
import com.gymslut.app.data.model.FoodItemBackupDto
import com.gymslut.app.data.model.FoodPriceBackupDto
import com.gymslut.app.data.model.FoodShoppingPreferenceBackupDto
import com.gymslut.app.data.model.MealDayScheduleBackupDto
import com.gymslut.app.data.model.MealOptionBackupDto
import com.gymslut.app.data.model.MealOptionItemBackupDto
import com.gymslut.app.data.model.MealPlanBackupDto
import com.gymslut.app.data.model.MealSlotBackupDto
import com.gymslut.app.data.model.ShoppingCheckedStateBackupDto
import com.gymslut.app.data.model.ShoppingManualItemBackupDto
import com.gymslut.app.data.repository.BackupValidationException
import com.gymslut.app.data.repository.RoomBackupRepository
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupManagerTest {

    private lateinit var context: Context
    private lateinit var db: GymSlutDatabase
    private lateinit var mediaStorage: AndroidCatalogMediaStorage
    private lateinit var catalogRepo: RoomCatalogRepository
    private lateinit var planRepo: RoomPlanRepository
    private lateinit var sessionRepo: RoomSessionRepository
    private lateinit var bodyWeightRepo: RoomBodyWeightRepository
    private lateinit var waistRepo: RoomWaistMeasurementRepository
    private lateinit var backupRepo: RoomBackupRepository
    private lateinit var preferences: FakePreferencesRepository
    private lateinit var cloudPreferences: FakeCloudBackupPreferencesStore
    private lateinit var cloudScheduler: FakeCloudBackupScheduler
    private val validationJson = Json { allowSpecialFloatingPointValues = true }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mediaStorage = AndroidCatalogMediaStorage(context)
        mediaStorage.clearAllCustomMedia()
        catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao(), mediaStorage)
        planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
        sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao())
        bodyWeightRepo = RoomBodyWeightRepository(db.bodyWeightDao())
        waistRepo = RoomWaistMeasurementRepository(db.waistMeasurementDao())
        preferences = FakePreferencesRepository()
        cloudPreferences = FakeCloudBackupPreferencesStore()
        cloudScheduler = FakeCloudBackupScheduler()
        backupRepo = RoomBackupRepository(
            backupDao = db.backupDao(),
            mediaStorage = mediaStorage,
            context = context,
            preferencesRepository = preferences,
            cloudBackupPreferencesStore = cloudPreferences,
            cloudBackupScheduler = cloudScheduler
        )
    }

    @After
    fun teardown() {
        mediaStorage.clearAllCustomMedia()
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
        val riceId = db.foodDao().insert(
            com.gymslut.app.data.local.FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }
        )
        val rice = db.foodDao().getById(riceId)!!
        db.foodDao().update(rice.copy(purchaseUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM, purchasePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW))
        val mealPlanId = db.mealPlanDao().insertPlan(
            com.gymslut.app.data.local.entity.MealPlanEntity(
                name = "Dieta",
                targetKcal = 2_250.0,
                targetProteinGrams = 160.0,
                targetCarbsGrams = 240.0,
                targetFatGrams = 70.0
            )
        )
        db.mealPlanDao().upsertMetabolicProfile(
            com.gymslut.app.data.local.entity.MetabolicProfileEntity(
                biologicalSex = com.gymslut.app.data.local.entity.BiologicalSex.FEMALE,
                ageYears = 34,
                heightCm = 168,
                activityLevel = com.gymslut.app.data.local.entity.ActivityLevel.LIGHT,
                goal = com.gymslut.app.data.local.entity.NutritionGoal.CUTTING,
                updatedAtEpochMs = 4_500L
            )
        )
        val mealSlotId = db.mealPlanDao().insertSlot(
            com.gymslut.app.data.local.entity.MealSlotEntity(
                mealPlanId = mealPlanId,
                mealType = com.gymslut.app.data.local.entity.MealType.BREAKFAST,
                label = "Café",
                orderIndex = 0
            )
        )
        val mealOptionId = db.mealPlanDao().insertOption(
            com.gymslut.app.data.local.entity.MealOptionEntity(mealSlotId = mealSlotId, name = "Ovos", orderIndex = 0)
        )
        db.mealPlanDao().upsertDaySchedule(
            com.gymslut.app.data.local.entity.MealDayScheduleEntity(
                mealPlanId = mealPlanId,
                mealSlotId = mealSlotId,
                dayOfWeek = 2,
                mealOptionId = mealOptionId
            )
        )
        val checkInDate = java.time.LocalDate.of(2025, 1, 7)
        db.mealPlanDao().upsertMealCheckIn(
            com.gymslut.app.data.local.entity.MealCheckInEntity(
                dateEpochDay = checkInDate.toEpochDay(),
                mealPlanId = mealPlanId,
                mealSlotId = mealSlotId,
                status = com.gymslut.app.data.local.entity.MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = mealOptionId,
                updatedAtEpochMs = 4_750L
            )
        )
        db.reminderDao().upsert(
            com.gymslut.app.data.local.entity.ReminderEntity(
                id = "daily-weight",
                title = "Registrar peso",
                message = "Hoje é dia de medir",
                domainKey = "bodyweight.weight",
                route = "body_weight/WEIGHT",
                recurrence = "DAILY",
                anchorDateEpochDay = 20_000L,
                localTime = "06:00",
                enabled = true
            )
        )

        val exportedJson = backupRepo.exportToJson(exportedAtEpochMs = 5_000L)
        assertTrue(exportedJson.contains("\"schemaVersion\": 24"))
        assertTrue(exportedJson.contains("\"bodyWeights\""))
        assertTrue(exportedJson.contains("\"waistMeasurements\""))
        assertTrue(exportedJson.contains("\"restSeconds\": 90"))
        assertTrue(exportedJson.contains("\"mealCheckIns\""))

        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(0, db.equipmentDao().getAll().size)

        preferences.setProgressionCooldownSession(exId, sessionId)
        backupRepo.restoreFromJson(exportedJson)
        assertEquals(emptyMap<Long, Long>(), preferences.progressionCooldownSessions)

        assertEquals(1, db.equipmentDao().getAll().size)
        val restoredPlan = db.mealPlanDao().getAllPlans().single()
        assertEquals(2_250.0, restoredPlan.targetKcal!!, 0.001)
        assertEquals(160.0, restoredPlan.targetProteinGrams!!, 0.001)
        assertEquals(
            com.gymslut.app.data.local.entity.NutritionGoal.CUTTING,
            db.mealPlanDao().getMetabolicProfile()?.goal
        )
        assertEquals(
            com.gymslut.app.data.local.entity.FoodPrepState.RAW,
            db.foodDao().getById(riceId)?.purchasePrepState
        )
        assertEquals(
            com.gymslut.app.data.local.entity.FoodUnit.GRAM,
            db.foodDao().getById(riceId)?.purchaseUnit
        )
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
        assertEquals(mealOptionId, db.backupDao().getAllMealDaySchedules().single().mealOptionId)
        val restoredCheckIn = db.backupDao().getAllMealCheckIns().single()
        assertEquals(checkInDate.toEpochDay(), restoredCheckIn.dateEpochDay)
        assertEquals(com.gymslut.app.data.local.entity.MealCheckInStatus.FOLLOWED_PLAN, restoredCheckIn.status)
        assertEquals(mealOptionId, restoredCheckIn.followedOptionId)
        assertEquals("daily-weight", db.backupDao().getAllReminders().single().id)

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
    fun backupRoundTripPreservesCheckInAfterItsOptionIsDeleted() = runTest {
        val planId = db.mealPlanDao().insertPlan(
            com.gymslut.app.data.local.entity.MealPlanEntity(name = "Histórico")
        )
        val slotId = db.mealPlanDao().insertSlot(
            com.gymslut.app.data.local.entity.MealSlotEntity(
                mealPlanId = planId,
                mealType = MealType.LUNCH,
                label = "Almoço",
                orderIndex = 0
            )
        )
        val optionId = db.mealPlanDao().insertOption(
            com.gymslut.app.data.local.entity.MealOptionEntity(
                mealSlotId = slotId,
                name = "Combinação removida",
                orderIndex = 0
            )
        )
        val date = java.time.LocalDate.of(2026, 12, 18)
        db.mealPlanDao().upsertMealCheckIn(
            com.gymslut.app.data.local.entity.MealCheckInEntity(
                dateEpochDay = date.toEpochDay(),
                mealPlanId = planId,
                mealSlotId = slotId,
                status = com.gymslut.app.data.local.entity.MealCheckInStatus.SWAPPED_OPTION,
                followedOptionId = optionId,
                updatedAtEpochMs = 10_000L
            )
        )
        db.mealPlanDao().deleteOptionById(optionId)
        assertNull(db.backupDao().getAllMealCheckIns().single().followedOptionId)

        val backup = backupRepo.exportToJson(11_000L)
        backupRepo.restoreFromJson(backup)
        val restored = db.backupDao().getAllMealCheckIns().single()
        assertEquals(com.gymslut.app.data.local.entity.MealCheckInStatus.SWAPPED_OPTION, restored.status)
        assertNull(restored.followedOptionId)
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
            """{"schemaVersion":4,"exportedAtEpochMs":1,"unknownField":true}""",
            """{"schemaVersion":6,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"BODYWEIGHT"}],"exercises":[{"id":1,"name":"Prancha","primaryMuscle":"CORE","equipmentId":1,"trackingType":"DURATION"}],"trainingPlans":[{"id":1,"name":"P","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T","orderIndex":0}],"workoutExercises":[{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":0,"targetSets":3,"targetReps":10,"targetDurationSeconds":0}]}""",
            """{"schemaVersion":6,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Esteira","category":"MACHINE"}],"exercises":[{"id":1,"name":"Corrida","primaryMuscle":"FULL_BODY","equipmentId":1,"trackingType":"CARDIO_TIME_DISTANCE"}],"trainingPlans":[{"id":1,"name":"P","isActive":true,"createdAtEpochMs":1}],"workoutTemplates":[{"id":1,"planId":1,"name":"T","orderIndex":0}],"workoutExercises":[{"id":1,"workoutTemplateId":1,"exerciseId":1,"orderIndex":0,"targetSets":1,"targetReps":1,"targetDistanceKm":-1.5}]}""",
            """{"schemaVersion":6,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":0.0,"reps":0,"durationSeconds":-1}]}""",
            """{"schemaVersion":6,"exportedAtEpochMs":1,"workoutSessions":[{"id":1,"workoutNameSnapshot":"T","startedAtEpochMs":1}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"X","equipmentNameSnapshot":"Y","exerciseOrderIndex":0,"setNumber":1,"weightKg":0.0,"reps":0,"distanceKm":-0.2}]}"""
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

    @Test
    fun exportAndRestoreZip_roundTripPreservesMediaAndCleansStaging() = runTest {
        val eqBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        val eqPath = mediaStorage.saveBitmap(MediaKind.EQUIPMENT, eqBitmap)
        eqBitmap.recycle()

        val exBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
        val exPath = mediaStorage.saveBitmap(MediaKind.EXERCISES, exBitmap)
        exBitmap.recycle()

        val eqId = catalogRepo.createEquipment("Leg Press", EquipmentCategory.MACHINE, customImagePath = eqPath)
        val exId = catalogRepo.createExercise(
            name = "Leg Press 45",
            primaryMuscle = MuscleGroup.QUADS,
            secondaryMuscle = MuscleGroup.GLUTES,
            equipmentId = eqId,
            youtubeUrl = "https://youtu.be/leg123",
            customImagePath = exPath
        )

        // Registro com foto apagada no disco deve ser sanitizado para null no exportToZip
        val missingExId = catalogRepo.createExercise(
            name = "Extensora",
            primaryMuscle = MuscleGroup.QUADS,
            secondaryMuscle = null,
            equipmentId = eqId,
            customImagePath = "exercises/deleted_on_disk.jpg"
        )

        val zipBytes = ByteArrayOutputStream()
        backupRepo.exportToZip(zipBytes, exportedAtEpochMs = 20_000L)

        // Limpa banco e mídia local
        mediaStorage.clearAllCustomMedia()
        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(0, mediaStorage.inspectStats().fileCount)

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipBytes.toByteArray()))
        assertFalse(prepared.summary.isLegacyJson)
        assertEquals(2, prepared.summary.customPhotoCount)
        assertNotNull(prepared.stagingDir)
        assertTrue(prepared.stagingDir!!.exists())

        backupRepo.confirmRestore(prepared)

        assertFalse(prepared.stagingDir!!.exists())
        assertEquals(2, mediaStorage.inspectStats().fileCount)
        assertNotNull(mediaStorage.resolveFile(eqPath))
        assertNotNull(mediaStorage.resolveFile(exPath))
        assertEquals(eqPath, db.equipmentDao().getById(eqId)?.customImagePath)
        assertEquals(exPath, db.exerciseDao().getById(exId)?.customImagePath)
        assertNull(db.exerciseDao().getById(missingExId)?.customImagePath)
    }

    @Test
    fun prepareRestore_rejectsZipSlipAndMissingBackupJson_andLegacyJsonClearsOldPhotos() = runTest {
        val eqBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val existingPath = mediaStorage.saveBitmap(MediaKind.EQUIPMENT, eqBitmap)
        eqBitmap.recycle()
        catalogRepo.createEquipment("Banco", EquipmentCategory.BENCH_RACK, customImagePath = existingPath)

        // 1. Zip Slip deve ser rejeitado
        val zipSlipOut = ByteArrayOutputStream()
        ZipOutputStream(zipSlipOut).use { zos ->
            zos.putNextEntry(ZipEntry("../evil.txt"))
            zos.write("hack".toByteArray())
            zos.closeEntry()
        }
        try {
            backupRepo.prepareRestore(ByteArrayInputStream(zipSlipOut.toByteArray()))
            fail("Deveria rejeitar Zip Slip")
        } catch (_: BackupValidationException) {
        }

        // 2. ZIP sem backup.json deve ser rejeitado
        val noJsonOut = ByteArrayOutputStream()
        ZipOutputStream(noJsonOut).use { zos ->
            zos.putNextEntry(ZipEntry("media/equipment/a.jpg"))
            zos.write(byteArrayOf(1, 2, 3))
            zos.closeEntry()
        }
        try {
            backupRepo.prepareRestore(ByteArrayInputStream(noJsonOut.toByteArray()))
            fail("Deveria rejeitar ZIP sem backup.json")
        } catch (_: BackupValidationException) {
        }

        // 3. Cancelamento limpa staging e preserva fotos atuais
        val validZip = ByteArrayOutputStream()
        backupRepo.exportToZip(validZip)
        val preparedToCancel = backupRepo.prepareRestore(ByteArrayInputStream(validZip.toByteArray()))
        val stagingDir = preparedToCancel.stagingDir!!
        assertTrue(stagingDir.exists())
        backupRepo.discardPreparedRestore(preparedToCancel)
        assertFalse(stagingDir.exists())
        assertNotNull(mediaStorage.resolveFile(existingPath))

        // 4. JSON legado v1 limpa fotos antigas ao confirmar
        val legacyV1 = """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}]}"""
        val preparedLegacy = backupRepo.prepareRestore(ByteArrayInputStream(legacyV1.toByteArray()))
        assertTrue(preparedLegacy.summary.isLegacyJson)
        assertEquals(0, preparedLegacy.summary.customPhotoCount)
        backupRepo.confirmRestore(preparedLegacy)
        assertEquals(0, mediaStorage.inspectStats().fileCount)
        assertNull(mediaStorage.resolveFile(existingPath))
    }

    @Test
    fun exportAndRestore_preservesTrackingTypesAndExtendedMetrics_andAcceptsLegacyJson() = runTest {
        val eqId = catalogRepo.createEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT, "")
        val exId = catalogRepo.createExercise(
            name = "Corrida",
            primaryMuscle = MuscleGroup.FULL_BODY,
            secondaryMuscle = MuscleGroup.QUADS,
            equipmentId = eqId,
            notes = "",
            trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        val planId = planRepo.createPlan("Cardio Plan", createdAtEpochMs = 100L)
        val templateId = planRepo.createWorkoutTemplate(planId, "Treino Cardio")
        db.planDao().insertWorkoutExercise(
            com.gymslut.app.data.local.entity.WorkoutExerciseEntity(
                workoutTemplateId = templateId,
                exerciseId = exId,
                orderIndex = 0,
                targetSets = 1,
                targetReps = 1,
                restSeconds = 60,
                targetDurationSeconds = 1800,
                targetDistanceKm = 5.25
            )
        )
        val sessionId = db.sessionDao().insertSession(
            com.gymslut.app.data.local.entity.WorkoutSessionEntity(
                workoutTemplateId = templateId,
                workoutNameSnapshot = "Treino Cardio",
                startedAtEpochMs = 1_000L,
                finishedAtEpochMs = 2_000L
            )
        )
        db.sessionDao().insertSets(
            listOf(
                com.gymslut.app.data.local.entity.SessionSetEntity(
                    sessionId = sessionId,
                    exerciseId = exId,
                    exerciseNameSnapshot = "Corrida",
                    equipmentNameSnapshot = "Peso Corporal",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 0.0,
                    reps = 1,
                    restSeconds = 60,
                    trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                    durationSeconds = 1750,
                    distanceKm = 5.3,
                    completed = true,
                    completedAtEpochMs = 2_000L
                )
            )
        )

        val exported = backupRepo.exportToJson(exportedAtEpochMs = 9_000L)
        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
        )
        backupRepo.restoreFromJson(exported)

        val restoredEx = db.exerciseDao().getAll().first { it.name == "Corrida" }
        assertEquals(ExerciseTrackingType.CARDIO_TIME_DISTANCE, restoredEx.trackingType)
        val restoredWe = db.backupDao().getAllWorkoutExercises().first()
        assertEquals(1800, restoredWe.targetDurationSeconds)
        assertEquals(5.25, restoredWe.targetDistanceKm!!, 0.001)
        val restoredSet = db.backupDao().getAllSessionSets().first()
        assertEquals(ExerciseTrackingType.CARDIO_TIME_DISTANCE, restoredSet.trackingTypeSnapshot)
        assertEquals(1750, restoredSet.durationSeconds)
        assertEquals(5.3, restoredSet.distanceKm!!, 0.001)

        // JSON legado v5 sem trackingType/targetDurationSeconds/distanceKm -> defaults seguros
        val legacyV5Json = """{"schemaVersion":5,"exportedAtEpochMs":500,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}],"exercises":[{"id":1,"name":"Supino","primaryMuscle":"CHEST","equipmentId":1}]}"""
        backupRepo.restoreFromJson(legacyV5Json)
        assertEquals(ExerciseTrackingType.WEIGHT_REPS, db.exerciseDao().getAll().first().trackingType)
    }

    @Test
    fun validateJson_rejectsZeroIds() {
        val zeroEqJson = """{"schemaVersion":6,"exportedAtEpochMs":1,"equipment":[{"id":0,"name":"Barra","category":"FREE_WEIGHT"}]}"""
        try {
            backupRepo.validateJson(zeroEqJson)
            fail("Deveria rejeitar id <= 0")
        } catch (_: BackupValidationException) {
        }
    }

    @Test
    fun validateJson_rejectsDietRowsInSchemasThatPrecedeTheirIntroduction() {
        val valid = validDietPayload()
        backupRepo.validateJson(encodePayload(valid))

        assertBackupRejected(valid.copy(schemaVersion = 6), "não suporta o catálogo de alimentos")
        assertBackupRejected(valid.copy(schemaVersion = 7), "não suporta planos alimentares")
        assertBackupRejected(valid.copy(schemaVersion = 8), "não suporta preços de alimentos")
        assertBackupRejected(valid.copy(schemaVersion = 9), "não suporta dados da lista de compras")
        assertBackupRejected(valid.copy(schemaVersion = 11), "não suporta o cronograma alimentar")
    }

    @Test
    fun validateJson_rejectsInvalidFoodCatalogAndMealPlanRows() {
        val valid = validDietPayload()
        val food = valid.foodItems.single()
        val plan = valid.mealPlans.single()

        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(id = 0L))), "IDs de alimentos devem ser positivos")
        assertBackupRejected(valid.copy(foodItems = listOf(food, food.copy(stableKey = "outra"))),
            "IDs de alimentos duplicados")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(stableKey = "  "))),
            "chave estável")
        assertBackupRejected(valid.copy(foodItems = listOf(food, food.copy(id = 2L))),
            "chaves estáveis de alimentos duplicadas")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(name = ""))), "alimento sem nome")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(referenceQuantity = 0.0))),
            "dados nutricionais")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(kcal = -1.0))),
            "dados nutricionais")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(proteinGrams = Double.NaN))),
            "Arquivo JSON inválido")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(gramsPerUnit = 0.0))),
            "dados nutricionais")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(preparedPerRawFactor = Double.POSITIVE_INFINITY))),
            "Arquivo JSON inválido")
        assertBackupRejected(valid.copy(foodItems = listOf(food.copy(purchaseUnit = FoodUnit.UNIT))),
            "dados nutricionais")

        assertBackupRejected(valid.copy(mealPlans = listOf(plan.copy(id = 0L))),
            "IDs de planos alimentares devem ser positivos")
        assertBackupRejected(valid.copy(mealPlans = listOf(plan, plan.copy(name = "Outro"))),
            "IDs de planos alimentares duplicados")
        assertBackupRejected(valid.copy(mealPlans = listOf(plan, plan.copy(name = "Outro", id = 2L))),
            "mais de um plano alimentar ativo")
        assertBackupRejected(valid.copy(mealPlans = listOf(plan.copy(name = " "))),
            "plano alimentar sem nome")
        assertBackupRejected(valid.copy(mealPlans = listOf(plan.copy(createdAtEpochMs = -1L))),
            "data inválida")
    }

    @Test
    fun validateJson_rejectsInvalidMealSlotsOptionsAndItems() {
        val valid = validDietPayload()
        val slot = valid.mealSlots.single()
        val option = valid.mealOptions.single()
        val item = valid.mealOptionItems.single()

        assertBackupRejected(valid.copy(mealSlots = listOf(slot.copy(id = 0L))),
            "IDs de refeições devem ser positivos")
        assertBackupRejected(valid.copy(mealSlots = listOf(slot, slot.copy(label = "Outra refeição"))),
            "IDs de refeições duplicados")
        assertBackupRejected(valid.copy(mealSlots = listOf(slot.copy(mealPlanId = 999L))),
            "refeição sem plano")
        assertBackupRejected(valid.copy(mealSlots = listOf(slot.copy(label = ""))), "refeição sem plano")
        assertBackupRejected(valid.copy(mealSlots = listOf(slot.copy(orderIndex = -1))), "refeição sem plano")

        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(id = 0L))),
            "IDs de opções alimentares devem ser positivos")
        assertBackupRejected(valid.copy(mealOptions = listOf(option, option.copy(name = "Outra opção"))),
            "IDs de opções alimentares duplicados")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(mealSlotId = 999L))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(name = ""))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(orderIndex = -1))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(occurrencesPerWeek = -1))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(prepTimeMinutes = -1))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(yieldServings = 0.0))),
            "opção alimentar sem refeição")
        assertBackupRejected(valid.copy(mealOptions = listOf(option.copy(yieldServings = Double.NaN))),
            "Arquivo JSON inválido")

        assertBackupRejected(valid.copy(mealOptionItems = listOf(item.copy(id = 0L))),
            "IDs de ingredientes devem ser positivos")
        assertBackupRejected(valid.copy(mealOptionItems = listOf(item, item.copy(quantity = 2.0))),
            "IDs de ingredientes duplicados")
        assertBackupRejected(valid.copy(mealOptionItems = listOf(item.copy(mealOptionId = 999L))),
            "ingrediente sem referência")
        assertBackupRejected(valid.copy(mealOptionItems = listOf(item.copy(foodItemId = 999L))),
            "ingrediente sem referência")
        assertBackupRejected(valid.copy(mealOptionItems = listOf(item.copy(orderIndex = -1))),
            "ingrediente sem referência")
        assertBackupRejected(valid.copy(mealOptionItems = listOf(item.copy(quantity = 0.0))),
            "ingrediente sem referência")
    }

    @Test
    fun validateJson_rejectsInvalidPricesAndShoppingRowsButAllowsNullableManualQuantity() {
        val valid = validDietPayload()
        val price = valid.foodPrices.single()
        val preference = valid.foodShoppingPreferences.single()
        val manualItem = valid.shoppingManualItems.single()
        val checkedState = valid.shoppingCheckedStates.single()

        assertBackupRejected(valid.copy(foodPrices = listOf(price.copy(foodItemId = 999L))),
            "preço sem alimento")
        assertBackupRejected(valid.copy(foodPrices = listOf(price.copy(priceCents = -1L))),
            "preço sem alimento")
        assertBackupRejected(valid.copy(foodPrices = listOf(price.copy(packageQuantity = 0.0))),
            "preço sem alimento")
        assertBackupRejected(valid.copy(foodPrices = listOf(price.copy(updatedAtEpochMs = -1L))),
            "preço sem alimento")
        assertBackupRejected(valid.copy(foodPrices = listOf(price, price.copy(priceCents = 2L))),
            "mais de um preço")

        assertBackupRejected(valid.copy(foodShoppingPreferences = listOf(preference.copy(foodItemId = 999L))),
            "preferência de compra sem alimento")
        assertBackupRejected(valid.copy(foodShoppingPreferences = listOf(preference, preference)),
            "preferências de compra duplicadas")

        assertBackupRejected(valid.copy(shoppingManualItems = listOf(manualItem.copy(id = 0L))),
            "IDs de itens manuais devem ser positivos")
        assertBackupRejected(valid.copy(shoppingManualItems = listOf(manualItem.copy(foodItemId = 999L))),
            "item manual sem alimento")
        assertBackupRejected(valid.copy(shoppingManualItems = listOf(manualItem.copy(quantity = 0.0))),
            "item manual sem alimento")
        assertBackupRejected(valid.copy(shoppingManualItems = listOf(manualItem, manualItem.copy(quantity = 3.0))),
            "IDs de itens manuais duplicados")
        backupRepo.validateJson(encodePayload(valid.copy(
            shoppingManualItems = listOf(manualItem.copy(quantity = null))
        )))

        assertBackupRejected(valid.copy(shoppingCheckedStates = listOf(checkedState.copy(entryKey = " "))),
            "chave de item marcado vazia")
        assertBackupRejected(valid.copy(shoppingCheckedStates = listOf(checkedState, checkedState.copy(checked = false))),
            "chaves de itens marcados duplicadas")
    }

    @Test
    fun validateJson_rejectsBrokenMealDaySchedulesAndDuplicateScheduleKeys() {
        val valid = validDietPayload()
        val schedule = valid.mealDaySchedules.single()

        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule.copy(id = 0L))),
            "IDs de cronogramas alimentares")
        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule, schedule.copy(dayOfWeek = 3))),
            "IDs de cronogramas alimentares")
        assertBackupRejected(
            valid.copy(mealDaySchedules = listOf(schedule, schedule.copy(id = 2L))),
            "cronogramas alimentares duplicados"
        )
        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule.copy(mealPlanId = 999L))),
            "cronograma alimentar sem referência")
        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule.copy(mealSlotId = 999L))),
            "cronograma alimentar sem referência")
        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule.copy(mealOptionId = 999L))),
            "cronograma alimentar sem referência")
        assertBackupRejected(valid.copy(mealDaySchedules = listOf(schedule.copy(dayOfWeek = 0))),
            "cronograma alimentar sem referência")
    }

    @Test
    fun prepareRestore_closesStreamAndDetectsFragmentedZipMagicAndRejectsExcessEntries() = runTest {
        val validZip = ByteArrayOutputStream()
        backupRepo.exportToZip(validZip)
        val zipBytes = validZip.toByteArray()

        var zipClosed = false
        val oneByteZipStream = object : java.io.FilterInputStream(ByteArrayInputStream(zipBytes)) {
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val single = super.read()
                if (single == -1) return -1
                b[off] = single.toByte()
                return 1
            }

            override fun close() {
                zipClosed = true
                super.close()
            }
        }
        val preparedZip = backupRepo.prepareRestore(oneByteZipStream)
        assertTrue(zipClosed)
        assertFalse(preparedZip.summary.isLegacyJson)
        backupRepo.discardPreparedRestore(preparedZip)

        var jsonClosed = false
        val jsonBytes = """{"schemaVersion":1,"exportedAtEpochMs":1,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}]}""".toByteArray()
        val jsonStream = object : java.io.FilterInputStream(ByteArrayInputStream(jsonBytes)) {
            override fun close() {
                jsonClosed = true
                super.close()
            }
        }
        val preparedJson = backupRepo.prepareRestore(jsonStream)
        assertTrue(jsonClosed)
        assertTrue(preparedJson.summary.isLegacyJson)

        val tooManyZip = ByteArrayOutputStream()
        ZipOutputStream(tooManyZip).use { zos ->
            repeat(RoomBackupRepository.MAX_ZIP_ENTRIES + 1) { idx ->
                zos.putNextEntry(ZipEntry("media/equipment/file_$idx.jpg"))
                zos.write(byteArrayOf(1))
                zos.closeEntry()
            }
        }
        try {
            backupRepo.prepareRestore(ByteArrayInputStream(tooManyZip.toByteArray()))
            fail("Deveria rejeitar excesso de entradas no ZIP")
        } catch (_: BackupValidationException) {
        }
    }

    @Test
    fun confirmRestore_rollsBackMediaOnDatabaseFailureAndCleansStaging() = runTest {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val existingPath = mediaStorage.saveBitmap(MediaKind.EQUIPMENT, bmp)
        bmp.recycle()
        catalogRepo.createEquipment("Polia", EquipmentCategory.CABLE, customImagePath = existingPath)

        val validZip = ByteArrayOutputStream()
        backupRepo.exportToZip(validZip)

        val failingDao = object : com.gymslut.app.data.local.dao.BackupDao by db.backupDao() {
            override suspend fun replaceAllData(
                equipment: List<com.gymslut.app.data.local.entity.EquipmentEntity>,
                exercises: List<com.gymslut.app.data.local.entity.ExerciseEntity>,
                plans: List<com.gymslut.app.data.local.entity.TrainingPlanEntity>,
                templates: List<com.gymslut.app.data.local.entity.WorkoutTemplateEntity>,
                workoutExercises: List<com.gymslut.app.data.local.entity.WorkoutExerciseEntity>,
                weeklySchedule: List<com.gymslut.app.data.local.entity.WeeklyScheduleEntity>,
                sessions: List<com.gymslut.app.data.local.entity.WorkoutSessionEntity>,
                sessionSets: List<com.gymslut.app.data.local.entity.SessionSetEntity>,
                bodyWeights: List<com.gymslut.app.data.local.entity.BodyWeightEntity>,
                waistMeasurements: List<com.gymslut.app.data.local.entity.WaistMeasurementEntity>,
                foodItems: List<com.gymslut.app.data.local.entity.FoodItemEntity>,
                mealPlans: List<com.gymslut.app.data.local.entity.MealPlanEntity>,
                mealSlots: List<com.gymslut.app.data.local.entity.MealSlotEntity>,
                mealOptions: List<com.gymslut.app.data.local.entity.MealOptionEntity>,
                mealOptionItems: List<com.gymslut.app.data.local.entity.MealOptionItemEntity>,
                foodPrices: List<com.gymslut.app.data.local.entity.FoodPriceEntity>,
                foodShoppingPreferences: List<com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity>,
                shoppingManualItems: List<com.gymslut.app.data.local.entity.ShoppingManualItemEntity>,
                shoppingCheckedStates: List<com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity>,
                mealDaySchedules: List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>,
                mealCheckIns: List<com.gymslut.app.data.local.entity.MealCheckInEntity>,
                reminders: List<com.gymslut.app.data.local.entity.ReminderEntity>,
                metabolicProfile: com.gymslut.app.data.local.entity.MetabolicProfileEntity?,
                academyCards: List<com.gymslut.app.data.local.entity.AcademyCardEntity>,
                academyReviewLogs: List<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>,
                dailyHealthMetrics: List<com.gymslut.app.data.local.entity.DailyHealthMetricEntity>,
                usageEvents: List<com.gymslut.app.data.local.entity.UsageEventEntity>?,
                hydrationEntries: List<com.gymslut.app.data.local.entity.HydrationEntryEntity>
            ) {
                throw IllegalStateException("Simulated DB failure")
            }
        }
        val failingRepo = RoomBackupRepository(
            backupDao = failingDao,
            mediaStorage = mediaStorage,
            context = ApplicationProvider.getApplicationContext(),
            preferencesRepository = preferences,
            cloudBackupPreferencesStore = cloudPreferences,
            cloudBackupScheduler = cloudScheduler
        )
        val prepared = failingRepo.prepareRestore(ByteArrayInputStream(validZip.toByteArray()))
        val stagingDir = prepared.stagingDir!!
        val themeBeforeFailure = preferences.theme
        val workoutBeforeFailure = preferences.workout
        val cloudSettingsBeforeFailure = cloudPreferences.current

        try {
            failingRepo.confirmRestore(prepared)
            fail("Deveria propagar falha do banco")
        } catch (_: IllegalStateException) {
        }

        assertFalse(stagingDir.exists())
        assertNotNull(mediaStorage.resolveFile(existingPath))
        assertEquals(1, mediaStorage.inspectStats().fileCount)
        assertEquals(themeBeforeFailure, preferences.theme)
        assertEquals(workoutBeforeFailure, preferences.workout)
        assertEquals(cloudSettingsBeforeFailure, cloudPreferences.current)
        assertEquals(0, cloudScheduler.syncCalls)
    }

    @Test
    fun backupExportAndRestore_preservesFoodItemsAndAcceptsLegacyV6Payload() = runTest {
        db.foodDao().insert(
            com.gymslut.app.data.local.entity.FoodItemEntity(
                stableKey = "arroz_backup",
                name = "Arroz",
                variant = "Integral",
                category = com.gymslut.app.data.local.entity.FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
                kcal = 360.0,
                proteinGrams = 7.3,
                carbsGrams = 77.5,
                fatGrams = 1.9,
                preparedPerRawFactor = 2.6
            )
        )

        val exportedJson = backupRepo.exportToJson(123_456L)
        db.backupDao().clearFoodItems()
        assertEquals(0, db.foodDao().countAll())

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(exportedJson.toByteArray(Charsets.UTF_8)))
        backupRepo.confirmRestore(prepared)

        val restoredFoods = db.foodDao().getAll()
        assertEquals(1, restoredFoods.size)
        assertEquals("arroz_backup", restoredFoods[0].stableKey)
        assertEquals(2.6, restoredFoods[0].preparedPerRawFactor!!, 0.001)

        // Um backup atual vazio representa um catálogo intencionalmente vazio.
        val currentEmpty = """{"schemaVersion":10,"exportedAtEpochMs":1001}"""
        val preparedCurrentEmpty = backupRepo.prepareRestore(
            ByteArrayInputStream(currentEmpty.toByteArray(Charsets.UTF_8))
        )
        backupRepo.confirmRestore(preparedCurrentEmpty)
        assertEquals(0, db.foodDao().countAll())

        // Backup legado v6 sem foodItems repõe o catálogo base da Dieta.
        val legacyV6 = """{"schemaVersion":6,"exportedAtEpochMs":1000}"""
        val preparedV6 = backupRepo.prepareRestore(ByteArrayInputStream(legacyV6.toByteArray(Charsets.UTF_8)))
        backupRepo.confirmRestore(preparedV6)
        assertEquals(150, db.foodDao().countAll())
    }

    @Test
    fun backupExportAndRestore_preservesMealPlansSlotsOptionsAndItems() = runTest {
        val foodId = db.foodDao().insert(
            com.gymslut.app.data.local.entity.FoodItemEntity(
                stableKey = "ovo_bkp",
                name = "Ovo",
                category = com.gymslut.app.data.local.entity.FoodCategory.PROTEIN,
                referenceQuantity = 1.0,
                referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.UNIT,
                referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
                kcal = 72.0,
                proteinGrams = 6.3,
                carbsGrams = 0.4,
                fatGrams = 4.8,
                gramsPerUnit = 50.0
            )
        )
        val planId = db.mealPlanDao().insertPlan(
            com.gymslut.app.data.local.entity.MealPlanEntity(name = "Dieta Backup", isActive = true)
        )
        val slotId = db.mealPlanDao().insertSlot(
            com.gymslut.app.data.local.entity.MealSlotEntity(
                mealPlanId = planId,
                mealType = com.gymslut.app.data.local.entity.MealType.BREAKFAST,
                label = "Café da manhã",
                orderIndex = 0
            )
        )
        val optionId = db.mealPlanDao().insertOption(
            com.gymslut.app.data.local.entity.MealOptionEntity(
                mealSlotId = slotId,
                name = "Opção A",
                orderIndex = 0,
                occurrencesPerWeek = 4,
                prepTimeMinutes = 10,
                practicalityLevel = com.gymslut.app.data.local.entity.MealPracticality.QUICK
            )
        )
        db.mealPlanDao().insertOptionItems(
            listOf(
                com.gymslut.app.data.local.entity.MealOptionItemEntity(
                    mealOptionId = optionId,
                    foodItemId = foodId,
                    orderIndex = 0,
                    quantity = 2.0,
                    unit = com.gymslut.app.data.local.entity.FoodUnit.UNIT,
                    prepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW
                )
            )
        )
        db.foodPriceDao().upsert(
            com.gymslut.app.data.local.entity.FoodPriceEntity(
                foodItemId = foodId,
                priceCents = 2400L,
                packageQuantity = 30.0,
                packageUnit = com.gymslut.app.data.local.entity.FoodUnit.UNIT,
                updatedAtEpochMs = 1_000L
            )
        )
        db.shoppingDao().upsertPreference(
            com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity(
                foodItemId = foodId,
                priority = com.gymslut.app.data.local.entity.ShoppingPriority.OPTIONAL
            )
        )

        val exportedJson = backupRepo.exportToJson(999_000L)
        db.backupDao().clearShoppingCheckedStates()
        db.backupDao().clearShoppingManualItems()
        db.backupDao().clearFoodShoppingPreferences()
        db.backupDao().clearFoodPrices()
        db.backupDao().clearMealOptionItems()
        db.backupDao().clearMealOptions()
        db.backupDao().clearMealSlots()
        db.backupDao().clearMealPlans()
        db.backupDao().clearFoodItems()

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(exportedJson.toByteArray(Charsets.UTF_8)))
        backupRepo.confirmRestore(prepared)

        assertEquals(1, db.mealPlanDao().getAllPlans().size)
        assertEquals(1, db.mealPlanDao().getSlotsForPlan(planId).size)
        assertEquals(4, db.mealPlanDao().getOptionById(optionId)!!.occurrencesPerWeek)
        assertEquals(1, db.mealPlanDao().getItemsForOption(optionId).size)
        assertEquals(2400L, db.foodPriceDao().getByFoodId(foodId)!!.priceCents)
        assertEquals(1, db.backupDao().getAllFoodShoppingPreferences().size)
    }

    @Test
    fun completeDietAndShoppingBackupRoundTripIncludesSeedsAndExpandedRestoreSummary() = runTest {
        val seededFoodIds = FoodSeedData.defaultFoods.map { db.foodDao().insert(it) }
        val foodId = seededFoodIds.first()
        val mealPlanId = db.mealPlanDao().insertPlan(
            com.gymslut.app.data.local.entity.MealPlanEntity(
                name = "Plano alimentar completo",
                isActive = true,
                createdAtEpochMs = 1_000L,
                targetKcal = 2_400.0,
                targetProteinGrams = 175.0,
                targetCarbsGrams = 280.0,
                targetFatGrams = 75.0
            )
        )
        val metabolicProfile = com.gymslut.app.data.local.entity.MetabolicProfileEntity(
            biologicalSex = com.gymslut.app.data.local.entity.BiologicalSex.MALE,
            ageYears = 29,
            heightCm = 181,
            activityLevel = com.gymslut.app.data.local.entity.ActivityLevel.INTENSE,
            goal = com.gymslut.app.data.local.entity.NutritionGoal.BULKING,
            updatedAtEpochMs = 1_500L
        )
        db.mealPlanDao().upsertMetabolicProfile(metabolicProfile)
        val mealSlotId = db.mealPlanDao().insertSlot(
            com.gymslut.app.data.local.entity.MealSlotEntity(
                mealPlanId = mealPlanId,
                mealType = MealType.BREAKFAST,
                label = "Café da manhã",
                orderIndex = 0
            )
        )
        val mealOptionId = db.mealPlanDao().insertOption(
            com.gymslut.app.data.local.entity.MealOptionEntity(
                mealSlotId = mealSlotId,
                name = "Opção completa",
                orderIndex = 0,
                occurrencesPerWeek = 0,
                prepTimeMinutes = 0,
                practicalityLevel = MealPracticality.QUICK,
                yieldServings = 1.0
            )
        )
        db.mealPlanDao().insertOptionItems(
            listOf(
                com.gymslut.app.data.local.entity.MealOptionItemEntity(
                    mealOptionId = mealOptionId,
                    foodItemId = foodId,
                    orderIndex = 0,
                    quantity = 1.0,
                    unit = FoodUnit.GRAM,
                    prepState = FoodPrepState.RAW
                )
            )
        )
        db.mealPlanDao().upsertDaySchedule(
            com.gymslut.app.data.local.entity.MealDayScheduleEntity(
                mealPlanId = mealPlanId,
                mealSlotId = mealSlotId,
                dayOfWeek = 2,
                mealOptionId = mealOptionId
            )
        )
        db.foodPriceDao().upsert(
            com.gymslut.app.data.local.entity.FoodPriceEntity(
                foodItemId = foodId,
                priceCents = 0L,
                packageQuantity = 1.0,
                packageUnit = FoodUnit.GRAM,
                updatedAtEpochMs = 1_000L
            )
        )
        db.shoppingDao().upsertPreference(
            com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity(
                foodItemId = foodId,
                priority = ShoppingPriority.ESSENTIAL
            )
        )
        val manualItemId = db.shoppingDao().insertManualItem(
            com.gymslut.app.data.local.entity.ShoppingManualItemEntity(foodItemId = foodId)
        )
        db.shoppingDao().upsertCheckedState(
            com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity(
                entryKey = "food:$foodId",
                checked = true
            )
        )
        bodyWeightRepo.addWeight(weightKg = 82.5, measuredAtEpochMs = 2_000L)
        waistRepo.addMeasurement(circumferenceCm = 91.0, measuredAtEpochMs = 3_000L)

        val exportedJson = backupRepo.exportToJson(exportedAtEpochMs = 4_000L)
        assertEquals(150, backupRepo.validateJson(exportedJson).foodItems.size)
        assertEquals(metabolicProfile.goal, backupRepo.validateJson(exportedJson).metabolicProfile?.goal)
        assertEquals(2_400.0, backupRepo.validateJson(exportedJson).mealPlans.single().targetKcal!!, 0.001)
        val preparedJson = backupRepo.prepareRestore(
            ByteArrayInputStream(exportedJson.toByteArray(Charsets.UTF_8))
        )
        assertEquals(1, preparedJson.summary.bodyWeightCount)
        assertEquals(1, preparedJson.summary.waistMeasurementCount)
        assertEquals(150, preparedJson.summary.foodItemCount)
        assertEquals(1, preparedJson.summary.mealPlanCount)
        backupRepo.discardPreparedRestore(preparedJson)

        val zipBytes = ByteArrayOutputStream()
        backupRepo.exportToZip(zipBytes, exportedAtEpochMs = 4_001L)
        val preparedZip = backupRepo.prepareRestore(ByteArrayInputStream(zipBytes.toByteArray()))
        assertEquals(1, preparedZip.summary.bodyWeightCount)
        assertEquals(1, preparedZip.summary.waistMeasurementCount)
        assertEquals(150, preparedZip.summary.foodItemCount)
        assertEquals(1, preparedZip.summary.mealPlanCount)

        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList()
        )
        backupRepo.confirmRestore(preparedZip)

        assertEquals(150, db.foodDao().countAll())
        assertEquals(1, db.mealPlanDao().getAllPlans().size)
        assertEquals(2_400.0, db.mealPlanDao().getPlanById(mealPlanId)!!.targetKcal!!, 0.001)
        assertEquals(175.0, db.mealPlanDao().getPlanById(mealPlanId)!!.targetProteinGrams!!, 0.001)
        assertEquals(metabolicProfile, db.mealPlanDao().getMetabolicProfile())
        assertEquals(1, db.mealPlanDao().getItemsForOption(mealOptionId).size)
        assertEquals(mealOptionId, db.backupDao().getAllMealDaySchedules().single().mealOptionId)
        assertEquals(0L, db.foodPriceDao().getByFoodId(foodId)!!.priceCents)
        assertEquals(ShoppingPriority.ESSENTIAL, db.backupDao().getAllFoodShoppingPreferences().single().priority)
        assertEquals(manualItemId, db.backupDao().getAllShoppingManualItems().single().id)
        assertNull(db.backupDao().getAllShoppingManualItems().single().quantity)
        assertEquals("food:$foodId", db.backupDao().getAllShoppingCheckedStates().single().entryKey)
        assertEquals(1, db.backupDao().getAllBodyWeights().size)
        assertEquals(1, db.backupDao().getAllWaistMeasurements().size)
    }

    @Test
    fun portableJsonAndZipRoundTripIncludeUserAndCloudBackupSettings() = runTest {
        preferences.theme = ThemeMode.LIGHT
        preferences.workout = WorkoutPreferences(false, false, false, false, false)
        preferences.gamification = false
        preferences.telemetryCollection = false
        preferences.includeTelemetryInBackupEnabled = false
        cloudPreferences.current = CloudBackupSettings(false, false, 20)

        val json = backupRepo.exportToJson(2_000L)
        assertTrue(json.contains("\"schemaVersion\": 24"))
        assertTrue(json.contains("\"themeMode\": \"LIGHT\""))
        assertTrue(json.contains("\"gamificationEnabled\": false"))
        assertTrue(json.contains("\"telemetryCollectionEnabled\": false"))
        assertTrue(json.contains("\"includeTelemetryInBackup\": false"))
        assertTrue(json.contains("\"telemetryEvents\": null"))
        assertTrue(json.contains("\"retentionCount\": 20"))

        val zipBytes = ByteArrayOutputStream()
        backupRepo.exportToZip(zipBytes, 2_001L)
        preferences.theme = ThemeMode.DARK
        preferences.workout = WorkoutPreferences()
        preferences.gamification = true
        preferences.telemetryCollection = true
        preferences.includeTelemetryInBackupEnabled = true
        cloudPreferences.current = CloudBackupSettings()

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipBytes.toByteArray()))
        assertTrue(prepared.summary.includesUserPreferences)
        backupRepo.confirmRestore(prepared)

        assertEquals(ThemeMode.LIGHT, preferences.theme)
        assertEquals(WorkoutPreferences(false, false, false, false, false), preferences.workout)
        assertEquals(false, preferences.gamification)
        assertEquals(false, preferences.telemetryCollection)
        assertEquals(false, preferences.includeTelemetryInBackupEnabled)
        assertEquals(CloudBackupSettings(false, false, 20), cloudPreferences.current)
        assertEquals(1, cloudScheduler.syncCalls)
    }

    @Test
    fun telemetryBackupIncludesEventsWhenEnabledAndRestorePreservesWhenOmittedOrLegacy() = runTest {
        val existing = UsageEventEntity(
            eventType = UsageEventType.SCREEN_TODAY_OPENED.storageKey,
            occurredAtEpochMs = 1_700_000_000_000L
        )
        db.usageEventDao().insert(existing)
        db.usageEventDao().insert(UsageEventEntity(eventType = "untrusted.freeform", occurredAtEpochMs = 2L))
        preferences.telemetryCollection = false
        preferences.includeTelemetryInBackupEnabled = true

        val exportedJson = backupRepo.exportToJson(8_000L)
        assertTrue(exportedJson.contains("\"schemaVersion\": 24"))
        assertTrue(exportedJson.contains("\"eventId\": \"${UsageEventType.SCREEN_TODAY_OPENED.storageKey}\""))
        assertTrue(exportedJson.contains("\"occurredAtEpochMs\": 1700000000000"))
        assertFalse(exportedJson.contains("untrusted.freeform"))

        preferences.includeTelemetryInBackupEnabled = false
        val omittedJson = backupRepo.exportToJson(8_001L)
        assertTrue(omittedJson.contains("\"telemetryEvents\": null"))
        val omittedZipBytes = ByteArrayOutputStream()
        backupRepo.exportToZip(omittedZipBytes, 8_001L)
        val omittedZip = backupRepo.prepareRestore(ByteArrayInputStream(omittedZipBytes.toByteArray()))
        assertNull(omittedZip.payload.telemetryEvents)
        backupRepo.discardPreparedRestore(omittedZip)

        preferences.includeTelemetryInBackupEnabled = true
        val includedZipBytes = ByteArrayOutputStream()
        backupRepo.exportToZip(includedZipBytes, 8_002L)
        val includedZip = backupRepo.prepareRestore(ByteArrayInputStream(includedZipBytes.toByteArray()))
        assertEquals(1, includedZip.payload.telemetryEvents?.size)
        backupRepo.discardPreparedRestore(includedZip)

        backupRepo.restoreFromJson(
            """{"schemaVersion":20,"exportedAtEpochMs":1,"userPreferences":{"themeMode":"LIGHT","keepScreenOn":true,"hapticFeedbackEnabled":true,"autoStartRestTimer":true,"restTimerVibrationEnabled":true,"workoutNotificationControlEnabled":true,"gamificationEnabled":false}}"""
        )
        assertTrue(db.usageEventDao().getAll().any { it.eventType == existing.eventType })
        assertEquals(false, preferences.telemetryCollection)
        assertEquals(true, preferences.includeTelemetryInBackupEnabled)

        val replacement = UsageEventBackupDto(
            eventId = UsageEventType.WORKOUT_FINISHED.storageKey,
            occurredAtEpochMs = 1_700_000_001_000L
        )
        val payloadWithEvents = BackupPayload(
            schemaVersion = 21,
            exportedAtEpochMs = 8_002L,
            telemetryEvents = listOf(replacement)
        )
        backupRepo.restoreFromJson(validationJson.encodeToString(BackupPayload.serializer(), payloadWithEvents))
        assertEquals(replacement.eventId, db.usageEventDao().getAll().single().eventType)
        assertEquals(replacement.occurredAtEpochMs, db.usageEventDao().getAll().single().occurredAtEpochMs)

        val payloadWithoutEvents = payloadWithEvents.copy(telemetryEvents = null)
        backupRepo.restoreFromJson(validationJson.encodeToString(BackupPayload.serializer(), payloadWithoutEvents))
        assertEquals(replacement.eventId, db.usageEventDao().getAll().single().eventType)
    }

    @Test
    fun backupValidationRejectsNewSettingsInOldSchemaAndInvalidRetention() = runTest {
        val legacyV16 = backupRepo.validateJson("""{"schemaVersion":16,"exportedAtEpochMs":1}""")
        assertTrue(legacyV16.mealCheckIns.isEmpty())

        val current = backupRepo.exportToJson(3_000L)
        val oldVersionWithSettings = current.replaceFirst("\"schemaVersion\": 24", "\"schemaVersion\": 14")
        try {
            backupRepo.validateJson(oldVersionWithSettings)
            fail("v14 não pode conter os novos campos de preferências")
        } catch (_: BackupValidationException) {
        }

        val v18WithGamification = current.replaceFirst("\"schemaVersion\": 24", "\"schemaVersion\": 18")
        try {
            backupRepo.validateJson(v18WithGamification)
            fail("v18 não pode conter gamificationEnabled")
        } catch (_: BackupValidationException) {
        }

        val v18WithoutGamification = """
            {
              "schemaVersion": 18,
              "exportedAtEpochMs": 3001,
              "userPreferences": {
                "themeMode": "LIGHT",
                "keepScreenOn": true,
                "hapticFeedbackEnabled": true,
                "autoStartRestTimer": true,
                "restTimerVibrationEnabled": true,
                "workoutNotificationControlEnabled": true
              }
            }
        """.trimIndent()
        preferences.gamification = false
        val preparedV18 = backupRepo.prepareRestore(ByteArrayInputStream(v18WithoutGamification.toByteArray()))
        backupRepo.confirmRestore(preparedV18)
        assertEquals(false, preferences.gamification)
        assertEquals(ThemeMode.LIGHT, preferences.theme)

        val invalidRetention = current.replace("\"retentionCount\": 5", "\"retentionCount\": 51")
        try {
            backupRepo.validateJson(invalidRetention)
            fail("retenção fora do limite deve ser rejeitada")
        } catch (_: BackupValidationException) {
        }
    }

    @Test
    fun backupValidationAllowsValidTelemetryAndRejectsUnknownIdsInvalidTimestampsAndLegacyUse() = runTest {
        val valid = BackupPayload(
            schemaVersion = 21,
            exportedAtEpochMs = 9_001L,
            telemetryEvents = listOf(
                UsageEventBackupDto(UsageEventType.WORKOUT_FINISHED.storageKey, 0L)
            )
        )
        assertEquals(valid.telemetryEvents, backupRepo.validateJson(encodePayload(valid)).telemetryEvents)

        listOf(
            valid.copy(telemetryEvents = listOf(UsageEventBackupDto("custom.user.text", 1L))),
            valid.copy(telemetryEvents = listOf(UsageEventBackupDto(UsageEventType.WORKOUT_FINISHED.storageKey, -1L))),
            valid.copy(schemaVersion = 20)
        ).forEach { invalid ->
            try {
                backupRepo.validateJson(encodePayload(invalid))
                fail("O backup de telemetria inválido deveria ser recusado.")
            } catch (_: BackupValidationException) {
            }
        }
    }

    @Test
    fun restoringLegacyBackupPreservesCurrentUserAndCloudSettings() = runTest {
        preferences.theme = ThemeMode.LIGHT
        preferences.workout = WorkoutPreferences(keepScreenOn = false)
        cloudPreferences.current = CloudBackupSettings(false, false, 20)

        val prepared = backupRepo.prepareRestore(
            ByteArrayInputStream("""{"schemaVersion":14,"exportedAtEpochMs":4}""".toByteArray())
        )
        assertFalse(prepared.summary.includesUserPreferences)
        backupRepo.confirmRestore(prepared)

        assertEquals(ThemeMode.LIGHT, preferences.theme)
        assertEquals(WorkoutPreferences(keepScreenOn = false), preferences.workout)
        assertEquals(CloudBackupSettings(false, false, 20), cloudPreferences.current)
        assertEquals(0, cloudScheduler.syncCalls)
    }

    private fun validDietPayload() = BackupPayload(
        schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
        exportedAtEpochMs = 100L,
        foodItems = listOf(
            FoodItemBackupDto(
                id = 1L,
                stableKey = "arroz",
                name = "Arroz",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 360.0,
                proteinGrams = 7.0,
                carbsGrams = 78.0,
                fatGrams = 1.0
            )
        ),
        mealPlans = listOf(MealPlanBackupDto(id = 1L, name = "Plano alimentar", isActive = true, createdAtEpochMs = 0L)),
        mealSlots = listOf(
            MealSlotBackupDto(id = 1L, mealPlanId = 1L, mealType = MealType.BREAKFAST, label = "Café", orderIndex = 0)
        ),
        mealOptions = listOf(
            MealOptionBackupDto(
                id = 1L,
                mealSlotId = 1L,
                name = "Opção",
                orderIndex = 0,
                occurrencesPerWeek = 0,
                prepTimeMinutes = 0,
                practicalityLevel = MealPracticality.QUICK,
                yieldServings = 1.0
            )
        ),
        mealOptionItems = listOf(
            MealOptionItemBackupDto(
                id = 1L,
                mealOptionId = 1L,
                foodItemId = 1L,
                orderIndex = 0,
                quantity = 100.0,
                unit = FoodUnit.GRAM,
                prepState = FoodPrepState.RAW
            )
        ),
        foodPrices = listOf(
            FoodPriceBackupDto(
                foodItemId = 1L,
                priceCents = 0L,
                packageQuantity = 1.0,
                packageUnit = FoodUnit.GRAM,
                updatedAtEpochMs = 0L
            )
        ),
        foodShoppingPreferences = listOf(
            FoodShoppingPreferenceBackupDto(foodItemId = 1L, priority = ShoppingPriority.ESSENTIAL)
        ),
        shoppingManualItems = listOf(ShoppingManualItemBackupDto(id = 1L, foodItemId = 1L, quantity = 2.0)),
        shoppingCheckedStates = listOf(ShoppingCheckedStateBackupDto(entryKey = "food:1", checked = true)),
        mealDaySchedules = listOf(
            MealDayScheduleBackupDto(
                id = 1L,
                mealPlanId = 1L,
                mealSlotId = 1L,
                dayOfWeek = 2,
                mealOptionId = 1L
            )
        )
    )

    private fun encodePayload(payload: BackupPayload): String =
        validationJson.encodeToString(BackupPayload.serializer(), payload)

    private fun assertBackupRejected(payload: BackupPayload, expectedMessage: String) {
        try {
            backupRepo.validateJson(encodePayload(payload))
            fail("Deveria rejeitar o backup: $expectedMessage")
        } catch (e: BackupValidationException) {
            assertTrue(
                "Mensagem inesperada para '$expectedMessage': ${e.message}",
                e.message?.contains(expectedMessage) == true
            )
        }
    }

    @Test
    fun validateJson_rejectsMetabolicFieldsBeforeSchema16AndOutOfRangeValues() {
        val valid = validDietPayload()
        val plan = valid.mealPlans.single()
        val profile = com.gymslut.app.data.model.MetabolicProfileBackupDto(
            biologicalSex = com.gymslut.app.data.local.entity.BiologicalSex.MALE,
            ageYears = 30,
            heightCm = 180,
            activityLevel = com.gymslut.app.data.local.entity.ActivityLevel.MODERATE,
            goal = com.gymslut.app.data.local.entity.NutritionGoal.MAINTENANCE,
            updatedAtEpochMs = 0L
        )

        assertBackupRejected(
            valid.copy(schemaVersion = 15, metabolicProfile = profile),
            "não suporta perfil metabólico"
        )
        assertBackupRejected(
            valid.copy(schemaVersion = 15, mealPlans = listOf(plan.copy(targetKcal = 2_000.0))),
            "não suporta perfil metabólico"
        )
        assertBackupRejected(
            valid.copy(metabolicProfile = profile.copy(id = 2)),
            "perfil metabólico fora dos limites"
        )
        assertBackupRejected(
            valid.copy(metabolicProfile = profile.copy(ageYears = 13)),
            "perfil metabólico fora dos limites"
        )
        assertBackupRejected(
            valid.copy(metabolicProfile = profile.copy(heightCm = 251)),
            "perfil metabólico fora dos limites"
        )
        assertBackupRejected(
            valid.copy(metabolicProfile = profile.copy(updatedAtEpochMs = -1L)),
            "perfil metabólico fora dos limites"
        )
        assertBackupRejected(
            valid.copy(mealPlans = listOf(plan.copy(targetProteinGrams = -0.1))),
            "metas nutricionais devem ser finitas"
        )
        assertBackupRejected(
            valid.copy(mealPlans = listOf(plan.copy(targetFatGrams = Double.NaN))),
            "Arquivo JSON inválido"
        )
    }

    @Test
    fun academyBackupRoundTripAndLegacyCompatibilityWorkInJsonAndZip() = runTest {
        preferences.academy = AcademyPreferences(
            dailyNewLimit = 12,
            desiredRetention = 0.87,
            reminderEnabled = true,
            reminderTimeLocal = "19:30"
        )
        val cardId = db.academyDao().insertCardIgnore(
            AcademyCardEntity(
                stableKey = "terminology:hypertrophy:def",
                sourceType = AcademyCardSourceType.TERMINOLOGY,
                sourceId = null,
                category = AcademyCardCategory.TERMINOLOGY,
                status = AcademyCardStatus.ACTIVE,
                state = AcademyCardState.REVIEW,
                stability = 6.5,
                difficulty = 4.2,
                reps = 2,
                lapses = 0,
                lastReviewEpochMs = 10_000L,
                dueEpochMs = 50_000L,
                schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
                parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
                createdAtEpochMs = 1_000L,
                updatedAtEpochMs = 10_000L
            )
        )
        db.academyDao().insertReviewLogIgnore(
            AcademyReviewLogEntity(
                cardId = cardId,
                requestKey = "backup-req-1",
                rating = AcademyRating.GOOD,
                reviewedAtEpochMs = 10_000L,
                previousState = AcademyCardState.LEARNING,
                nextState = AcademyCardState.REVIEW,
                previousIntervalDays = 10.0 / 1440.0,
                nextIntervalDays = 6.0,
                stabilityBefore = 2.3,
                stabilityAfter = 6.5,
                difficultyBefore = 4.5,
                difficultyAfter = 4.2,
                elapsedDays = 0.01,
                scheduledDays = 6.0,
                desiredRetention = 0.87
            )
        )

        val jsonExport = backupRepo.exportToJson(exportedAtEpochMs = 60_000L)
        assertTrue(jsonExport.contains("\"schemaVersion\": 24"))
        assertTrue(jsonExport.contains("\"academyCards\""))
        assertTrue(jsonExport.contains("\"academyReviewLogs\""))
        assertTrue(jsonExport.contains("\"academyPreferences\""))

        val preparedJson = backupRepo.prepareRestore(ByteArrayInputStream(jsonExport.toByteArray()))
        assertEquals(1, preparedJson.summary.academyCardCount)
        assertEquals(1, preparedJson.summary.academyReviewLogCount)
        assertTrue(preparedJson.summary.includesUserPreferences)
        backupRepo.discardPreparedRestore(preparedJson)

        val zipOut = ByteArrayOutputStream()
        backupRepo.exportToZip(zipOut, exportedAtEpochMs = 60_001L)

        // Wipe DB and reset preferences before restoring from ZIP
        db.backupDao().replaceAllData(
            emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList(), emptyList()
        )
        preferences.academy = AcademyPreferences()
        assertTrue(db.backupDao().getAllAcademyCards().isEmpty())
        assertTrue(db.backupDao().getAllAcademyReviewLogs().isEmpty())

        val preparedZip = backupRepo.prepareRestore(ByteArrayInputStream(zipOut.toByteArray()))
        assertEquals(1, preparedZip.summary.academyCardCount)
        assertEquals(1, preparedZip.summary.academyReviewLogCount)
        backupRepo.confirmRestore(preparedZip)

        val restoredCards = db.backupDao().getAllAcademyCards()
        val restoredLogs = db.backupDao().getAllAcademyReviewLogs()
        assertEquals(1, restoredCards.size)
        assertEquals("terminology:hypertrophy:def", restoredCards.single().stableKey)
        assertEquals(1, restoredLogs.size)
        assertEquals("backup-req-1", restoredLogs.single().requestKey)
        assertEquals(12, preferences.academy.dailyNewLimit)
        assertEquals(0.87, preferences.academy.desiredRetention, 1e-6)
        assertTrue(preferences.academy.reminderEnabled)
        assertEquals("19:30", preferences.academy.reminderTimeLocal)

        // Legacy v17 backup restores cleanly with empty Academy data and preserves Academy prefs
        val legacyPrepared = backupRepo.prepareRestore(
            ByteArrayInputStream("""{"schemaVersion":17,"exportedAtEpochMs":70000}""".toByteArray())
        )
        assertEquals(0, legacyPrepared.summary.academyCardCount)
        assertEquals(0, legacyPrepared.summary.academyReviewLogCount)
        backupRepo.confirmRestore(legacyPrepared)
        assertTrue(db.backupDao().getAllAcademyCards().isEmpty())
        assertEquals(12, preferences.academy.dailyNewLimit)
    }

    @Test
    fun validateJson_rejectsInvalidAcademyFieldsReferencesAndLegacyVersions() {
        val validCard = AcademyCardBackupDto(
            id = 1L,
            stableKey = "anatomy:deltoid:anterior",
            sourceType = AcademyCardSourceType.ANATOMY,
            sourceId = null,
            category = AcademyCardCategory.ANATOMY,
            status = AcademyCardStatus.ACTIVE,
            state = AcademyCardState.REVIEW,
            stability = 5.0,
            difficulty = 4.0,
            reps = 2,
            lapses = 0,
            lastReviewEpochMs = 1_000L,
            dueEpochMs = 2_000L,
            schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
            parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
            createdAtEpochMs = 500L,
            updatedAtEpochMs = 1_000L
        )
        val validLog = AcademyReviewLogBackupDto(
            id = 1L,
            cardId = 1L,
            requestKey = "req-1",
            rating = AcademyRating.GOOD,
            reviewedAtEpochMs = 1_000L,
            previousState = AcademyCardState.LEARNING,
            nextState = AcademyCardState.REVIEW,
            previousIntervalDays = 0.01,
            nextIntervalDays = 5.0,
            stabilityBefore = 2.0,
            stabilityAfter = 5.0,
            difficultyBefore = 4.2,
            difficultyAfter = 4.0,
            elapsedDays = 0.01,
            scheduledDays = 5.0,
            desiredRetention = 0.90
        )
        val validPrefs = AcademyPreferencesBackupDto(
            dailyNewLimit = 5,
            desiredRetention = 0.90,
            reminderEnabled = false,
            reminderTimeLocal = "20:00"
        )
        val basePayload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 5_000L,
            academyCards = listOf(validCard),
            academyReviewLogs = listOf(validLog),
            academyPreferences = validPrefs
        )

        // Valid payload passes
        backupRepo.validateJson(encodePayload(basePayload))

        // Academy fields rejected before schema 18
        assertBackupRejected(basePayload.copy(schemaVersion = 17), "não suporta dados da Gym Academy")
        assertBackupRejected(
            BackupPayload(schemaVersion = 17, exportedAtEpochMs = 1L, academyPreferences = validPrefs),
            "não suporta dados da Gym Academy"
        )

        // Invalid Academy preferences
        assertBackupRejected(
            basePayload.copy(academyPreferences = validPrefs.copy(dailyNewLimit = 0)),
            "preferências da Gym Academy"
        )
        assertBackupRejected(
            basePayload.copy(academyPreferences = validPrefs.copy(dailyNewLimit = 101)),
            "preferências da Gym Academy"
        )
        assertBackupRejected(
            basePayload.copy(academyPreferences = validPrefs.copy(desiredRetention = 0.69)),
            "preferências da Gym Academy"
        )
        assertBackupRejected(
            basePayload.copy(academyPreferences = validPrefs.copy(desiredRetention = 0.98)),
            "preferências da Gym Academy"
        )
        assertBackupRejected(
            basePayload.copy(academyPreferences = validPrefs.copy(reminderTimeLocal = "25:00")),
            "preferências da Gym Academy"
        )

        // Invalid Academy cards
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(id = 0L)), academyReviewLogs = emptyList()),
            "IDs de cartões da Academy devem ser positivos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard, validCard.copy(stableKey = "other"))),
            "IDs de cartões da Academy duplicados"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(stableKey = "  "))),
            "sem stableKey"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard, validCard.copy(id = 2L))),
            "stableKey duplicada"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(stability = -1.0))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(difficulty = 10.5))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(difficulty = 0.0))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(reps = -1))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(lapses = -1))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(parametersJson = "[1.0]"))),
            "estado ou parâmetros FSRS inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyCards = listOf(validCard.copy(sourceId = 0L))),
            "estado ou parâmetros FSRS inválidos"
        )

        // Invalid Academy review logs
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(id = 0L))),
            "IDs de revisões da Academy devem ser positivos"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog, validLog.copy(requestKey = "req-2"))),
            "IDs de revisões da Academy duplicados"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(requestKey = " "))),
            "sem requestKey"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog, validLog.copy(id = 2L))),
            "requestKey duplicada"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(cardId = 999L))),
            "referencia cartão inexistente"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(desiredRetention = 0.50))),
            "valores numéricos inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(stabilityAfter = 0.0))),
            "valores numéricos inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(difficultyAfter = 11.0))),
            "valores numéricos inválidos"
        )
        assertBackupRejected(
            basePayload.copy(academyReviewLogs = listOf(validLog.copy(elapsedDays = -0.1))),
            "valores numéricos inválidos"
        )
    }

    @Test
    fun healthMetrics_backupV21RoundTripLegacyV19AndValidation() = runTest {
        val validMetric = DailyHealthMetricBackupDto(
            dateEpochDay = 20_500L,
            sleepDurationMinutes = 435,
            sleepStartEpochMs = 1_700_000_000_000L,
            sleepEndEpochMs = 1_700_026_100_000L,
            sleepDeepMinutes = 95,
            sleepRemMinutes = 100,
            sleepLightMinutes = 240,
            sleepAwakeMinutes = 25,
            stepsCount = 8_420,
            hydrationMl = 2_400,
            syncedAtEpochMs = 1_700_030_000_000L
        )
        val payloadV20 = BackupPayload(
            schemaVersion = 20,
            exportedAtEpochMs = 10_000L,
            dailyHealthMetrics = listOf(validMetric)
        )

        // Round-trip ZIP v21
        val zipBytes = ByteArrayOutputStream().use { out ->
            db.backupDao().insertDailyHealthMetrics(listOf(validMetric.toEntity()))
            backupRepo.exportToZip(out, exportedAtEpochMs = 10_000L)
            out.toByteArray()
        }
        db.backupDao().clearDailyHealthMetrics()
        assertTrue(db.backupDao().getAllDailyHealthMetrics().isEmpty())

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipBytes))
        assertEquals(24, prepared.summary.schemaVersion)
        assertEquals(1, prepared.summary.dailyHealthMetricCount)
        backupRepo.confirmRestore(prepared)
        assertEquals(listOf(validMetric.toEntity()), db.backupDao().getAllDailyHealthMetrics())

        // Retrocompatibilidade: payload v19 sem dailyHealthMetrics é aceito e restaura lista vazia
        val legacyV19 = BackupPayload(
            schemaVersion = 19,
            exportedAtEpochMs = 10_000L,
            dailyHealthMetrics = emptyList()
        )
        val validatedV19 = backupRepo.validateJson(encodePayload(legacyV19))
        assertTrue(validatedV19.dailyHealthMetrics.isEmpty())

        // Rejeições de schema < 20 e faixas inválidas
        assertBackupRejected(
            payloadV20.copy(schemaVersion = 19),
            "não suporta métricas de saúde"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric, validMetric.copy(stepsCount = 5_000))),
            "datas duplicadas"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(sleepDurationMinutes = 1_500))),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(sleepDurationMinutes = -1))),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(sleepDeepMinutes = 1_500))),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(stepsCount = 300_001))),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(hydrationMl = 30_001))),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(
                dailyHealthMetrics = listOf(
                    validMetric.copy(
                        sleepStartEpochMs = 1_700_050_000_000L,
                        sleepEndEpochMs = 1_700_020_000_000L
                    )
                )
            ),
            "limites permitidos"
        )
        assertBackupRejected(
            payloadV20.copy(dailyHealthMetrics = listOf(validMetric.copy(syncedAtEpochMs = -5L))),
            "limites permitidos"
        )
    }

    private class FakePreferencesRepository : PreferencesRepository {
        var theme = ThemeMode.SYSTEM
        var workout = WorkoutPreferences()
        var academy = AcademyPreferences()
        var gamification = true
        var telemetryCollection = true
        var includeTelemetryInBackupEnabled = true
        var progressionCooldownSessions = emptyMap<Long, Long>()
        override val themeMode: Flow<ThemeMode> get() = flowOf(theme)
        override val workoutPreferences: Flow<WorkoutPreferences> get() = flowOf(workout)
        override val academyPreferences: Flow<AcademyPreferences> get() = flowOf(academy)
        override val gamificationEnabled: Flow<Boolean> get() = flowOf(gamification)
        override val telemetryCollectionEnabled: Flow<Boolean> get() = flowOf(telemetryCollection)
        override val includeTelemetryInBackup: Flow<Boolean> get() = flowOf(includeTelemetryInBackupEnabled)
        override suspend fun setThemeMode(mode: ThemeMode) {
            theme = mode
        }
        override suspend fun setKeepScreenOn(enabled: Boolean) {
            workout = workout.copy(keepScreenOn = enabled)
        }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
            workout = workout.copy(hapticFeedbackEnabled = enabled)
        }
        override suspend fun setAutoStartRestTimer(enabled: Boolean) {
            workout = workout.copy(autoStartRestTimer = enabled)
        }
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) {
            workout = workout.copy(restTimerVibrationEnabled = enabled)
        }
        override suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) {
            workout = workout.copy(workoutNotificationControlEnabled = enabled)
        }
        override suspend fun setAcademyDailyNewLimit(limit: Int) {
            academy = academy.copy(dailyNewLimit = limit)
        }
        override suspend fun setAcademyDesiredRetention(retention: Double) {
            academy = academy.copy(desiredRetention = retention)
        }
        override suspend fun setAcademyReminderEnabled(enabled: Boolean) {
            academy = academy.copy(reminderEnabled = enabled)
        }
        override suspend fun setAcademyReminderTimeLocal(timeLocal: String) {
            academy = academy.copy(reminderTimeLocal = timeLocal)
        }
        override suspend fun setGamificationEnabled(enabled: Boolean) {
            gamification = enabled
        }
        override suspend fun setTelemetryCollectionEnabled(enabled: Boolean) {
            telemetryCollection = enabled
        }
        override suspend fun setIncludeTelemetryInBackup(enabled: Boolean) {
            includeTelemetryInBackupEnabled = enabled
        }
        override fun observeProgressionCooldownSessions(): Flow<Map<Long, Long>> = flowOf(progressionCooldownSessions)
        override suspend fun setProgressionCooldownSession(exerciseId: Long, sessionId: Long) {
            progressionCooldownSessions = progressionCooldownSessions + (exerciseId to sessionId)
        }
        override suspend fun clearProgressionCooldownSession(exerciseId: Long) {
            progressionCooldownSessions = progressionCooldownSessions - exerciseId
        }
        override suspend fun clearAllProgressionCooldowns() {
            progressionCooldownSessions = emptyMap()
        }
    }

    private class FakeCloudBackupPreferencesStore : CloudBackupPreferencesStore {
        var current = CloudBackupSettings()
        override val settings: Flow<CloudBackupSettings> get() = flowOf(current)
        override val status: Flow<CloudBackupStatus> = flowOf(CloudBackupStatus())
        override suspend fun getSettings() = current
        override suspend fun setAutoBackupEnabled(enabled: Boolean) {
            current = current.copy(autoBackupEnabled = enabled)
        }
        override suspend fun setWifiOnly(wifiOnly: Boolean) {
            current = current.copy(wifiOnly = wifiOnly)
        }
        override suspend fun setRetentionCount(count: Int) {
            current = current.copy(retentionCount = count)
        }
        override suspend fun updateStatus(status: CloudBackupStatus) = Unit
        override suspend fun clearStatus() = Unit
        override suspend fun resetToDefaults() {
            current = CloudBackupSettings()
        }
    }

    private class FakeCloudBackupScheduler : CloudBackupScheduler {
        var syncCalls = 0
        override suspend fun schedulePostWorkoutBackup() = false
        override suspend fun syncPeriodicSchedule() {
            syncCalls++
        }
        override fun cancelAll() = Unit
    }

    @Test
    fun hydrationEntries_roundTripV22_andRejectLegacyOrInvalidEntries() = runTest {
        val day = 20_610L
        db.hydrationEntryDao().upsertAll(
            listOf(
                com.gymslut.app.data.local.entity.HydrationEntryEntity(
                    id = 1L,
                    dateEpochDay = day,
                    volumeMl = 500,
                    recordedAtEpochMs = 1_000L,
                    source = com.gymslut.app.data.local.entity.HydrationEntrySource.MANUAL_LOG,
                    externalId = null,
                    createdAtEpochMs = 1_000L
                ),
                com.gymslut.app.data.local.entity.HydrationEntryEntity(
                    id = 2L,
                    dateEpochDay = day,
                    volumeMl = 400,
                    recordedAtEpochMs = 1_000L,
                    source = com.gymslut.app.data.local.entity.HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                    externalId = "sh-uuid-1",
                    createdAtEpochMs = 2_000L
                )
            )
        )
        val zipOut = ByteArrayOutputStream()
        backupRepo.exportToZip(zipOut, exportedAtEpochMs = 5_000L)
        db.hydrationEntryDao().deleteAll()

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipOut.toByteArray()))
        assertEquals(24, prepared.summary.schemaVersion)
        assertEquals(2, prepared.summary.hydrationEntryCount)
        backupRepo.confirmRestore(prepared)
        assertEquals(2, db.hydrationEntryDao().getAll().size)

        // Backup v21 sem hydrationEntries restaura normalmente
        val v21Json = """{"schemaVersion":21,"exportedAtEpochMs":5000}"""
        val v21Validated = backupRepo.validateJson(v21Json)
        assertTrue(v21Validated.hydrationEntries.isEmpty())

        // Rejeita v21 com hydrationEntries preenchido
        val badV21 = """{"schemaVersion":21,"exportedAtEpochMs":5000,"hydrationEntries":[{"id":1,"dateEpochDay":20610,"volumeMl":250,"source":"MANUAL_LOG","createdAtEpochMs":1000}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badV21) }.exceptionOrNull() is BackupValidationException)

        // Rejeita volume inválido e externalId duplicado
        val badVol = """{"schemaVersion":22,"exportedAtEpochMs":5000,"hydrationEntries":[{"id":1,"dateEpochDay":20610,"volumeMl":0,"source":"MANUAL_LOG","createdAtEpochMs":1000}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badVol) }.exceptionOrNull() is BackupValidationException)

        val dupExt = """{"schemaVersion":22,"exportedAtEpochMs":5000,"hydrationEntries":[{"id":1,"dateEpochDay":20610,"volumeMl":250,"source":"IMPORTED_SAMSUNG_HEALTH","externalId":"x","createdAtEpochMs":1000},{"id":2,"dateEpochDay":20610,"volumeMl":300,"source":"IMPORTED_SAMSUNG_HEALTH","externalId":"x","createdAtEpochMs":1000}]}"""
        assertTrue(runCatching { backupRepo.validateJson(dupExt) }.exceptionOrNull() is BackupValidationException)
    }

    @Test
    fun healthExtras_roundTripV23_legacyV22AndValidation() = runTest {
        val day = 20_620L
        db.healthMetricDao().upsertAll(
            listOf(
                com.gymslut.app.data.local.entity.DailyHealthMetricEntity(
                    dateEpochDay = day,
                    sleepDurationMinutes = 430,
                    stepsCount = 9_100,
                    hydrationMl = 2_400,
                    syncedAtEpochMs = 5_000L,
                    sleepScore = 84,
                    sleepEfficiencyPercent = 91.5,
                    activeCaloriesKcal = 620.0,
                    restCaloriesKcal = 1_680.0,
                    exerciseCaloriesKcal = 310.0,
                    activeTimeMinutes = 75,
                    exerciseTimeMinutes = 45,
                    dynamicActiveTimeMinutes = 40,
                    floorsClimbed = 8,
                    minHeartRateBpm = 52,
                    avgHeartRateBpm = 68
                )
            )
        )
        val zipOut = ByteArrayOutputStream()
        backupRepo.exportToZip(zipOut, exportedAtEpochMs = 6_000L)
        db.healthMetricDao().deleteAll()

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipOut.toByteArray()))
        assertEquals(24, prepared.summary.schemaVersion)
        backupRepo.confirmRestore(prepared)
        val restored = db.healthMetricDao().getByDate(day)!!
        assertEquals(84, restored.sleepScore)
        assertEquals(91.5, restored.sleepEfficiencyPercent!!, 0.001)
        assertEquals(620.0, restored.activeCaloriesKcal!!, 0.001)
        assertEquals(52, restored.minHeartRateBpm)

        val v22Json = """{"schemaVersion":22,"exportedAtEpochMs":5000,"dailyHealthMetrics":[{"dateEpochDay":20620,"stepsCount":1000,"syncedAtEpochMs":1000}]}"""
        val v22 = backupRepo.validateJson(v22Json)
        assertNull(v22.dailyHealthMetrics.single().sleepScore)

        val badV22 = """{"schemaVersion":22,"exportedAtEpochMs":5000,"dailyHealthMetrics":[{"dateEpochDay":20620,"sleepScore":80,"syncedAtEpochMs":1000}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badV22) }.exceptionOrNull() is BackupValidationException)

        val badHr = """{"schemaVersion":23,"exportedAtEpochMs":5000,"dailyHealthMetrics":[{"dateEpochDay":20620,"minHeartRateBpm":10,"syncedAtEpochMs":1000}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badHr) }.exceptionOrNull() is BackupValidationException)
    }

    @Test
    fun progressionSignals_roundTripV24_legacyV23AndValidation() = runTest {
        val eqId = db.equipmentDao().insert(
            com.gymslut.app.data.local.entity.EquipmentEntity(
                name = "Polia Cabo",
                category = EquipmentCategory.CABLE,
                isCustom = true,
                loadIncrementKg = 5.0
            )
        )
        val exId = db.exerciseDao().insert(
            com.gymslut.app.data.local.entity.ExerciseEntity(
                name = "Tríceps Corda",
                primaryMuscle = MuscleGroup.TRICEPS,
                equipmentId = eqId
            )
        )
        val sessionId = db.sessionDao().insertSession(
            com.gymslut.app.data.local.entity.WorkoutSessionEntity(
                workoutNameSnapshot = "Treino B",
                startedAtEpochMs = 1_000L,
                finishedAtEpochMs = 5_000L,
                readiness = com.gymslut.app.data.local.entity.SessionReadiness.LOW
            )
        )
        db.sessionDao().insertSets(
            listOf(
                com.gymslut.app.data.local.entity.SessionSetEntity(
                    sessionId = sessionId,
                    exerciseId = exId,
                    exerciseNameSnapshot = "Tríceps Corda",
                    equipmentNameSnapshot = "Polia Cabo",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 10.0,
                    reps = 10,
                    completed = true,
                    setType = com.gymslut.app.data.local.entity.SessionSetType.WARMUP
                ),
                com.gymslut.app.data.local.entity.SessionSetEntity(
                    sessionId = sessionId,
                    exerciseId = exId,
                    exerciseNameSnapshot = "Tríceps Corda",
                    equipmentNameSnapshot = "Polia Cabo",
                    exerciseOrderIndex = 0,
                    setNumber = 2,
                    weightKg = 25.0,
                    reps = 12,
                    completed = true,
                    rir = 2,
                    setType = com.gymslut.app.data.local.entity.SessionSetType.WORKING,
                    hasDiscomfort = true
                )
            )
        )

        val zipOut = ByteArrayOutputStream()
        backupRepo.exportToZip(zipOut, exportedAtEpochMs = 10_000L)
        db.clearAllTables()

        val prepared = backupRepo.prepareRestore(ByteArrayInputStream(zipOut.toByteArray()))
        assertEquals(24, prepared.summary.schemaVersion)
        backupRepo.confirmRestore(prepared)

        val restoredEq = db.equipmentDao().getById(eqId)!!
        assertEquals(5.0, restoredEq.loadIncrementKg!!, 0.001)
        val restoredSession = db.sessionDao().getSessionById(sessionId)!!
        assertEquals(com.gymslut.app.data.local.entity.SessionReadiness.LOW, restoredSession.readiness)
        val restoredSets = db.sessionDao().getSetsForSession(sessionId).sortedBy { it.setNumber }
        assertEquals(com.gymslut.app.data.local.entity.SessionSetType.WARMUP, restoredSets[0].setType)
        assertNull(restoredSets[0].rir)
        assertEquals(com.gymslut.app.data.local.entity.SessionSetType.WORKING, restoredSets[1].setType)
        assertEquals(2, restoredSets[1].rir)
        assertEquals(true, restoredSets[1].hasDiscomfort)

        // Legacy v23 JSON without Phase B fields remains restorable
        val v23Json = """{"schemaVersion":23,"exportedAtEpochMs":5000,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}]}"""
        val v23 = backupRepo.validateJson(v23Json)
        assertNull(v23.equipment.single().loadIncrementKg)

        // Rejects Phase B fields in schema v23
        val badV23 = """{"schemaVersion":23,"exportedAtEpochMs":5000,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT","loadIncrementKg":2.5}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badV23) }.exceptionOrNull() is BackupValidationException)

        // Rejects invalid loadIncrementKg (<= 0) and out-of-range RIR in v24
        val badInc = """{"schemaVersion":24,"exportedAtEpochMs":5000,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT","loadIncrementKg":0.0}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badInc) }.exceptionOrNull() is BackupValidationException)

        val badRir = """{"schemaVersion":24,"exportedAtEpochMs":5000,"equipment":[{"id":1,"name":"Barra","category":"FREE_WEIGHT"}],"workoutSessions":[{"id":1,"workoutNameSnapshot":"A","startedAtEpochMs":1000}],"sessionSets":[{"id":1,"sessionId":1,"exerciseNameSnapshot":"Supino","equipmentNameSnapshot":"Barra","exerciseOrderIndex":0,"setNumber":1,"weightKg":60.0,"reps":10,"rir":5}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badRir) }.exceptionOrNull() is BackupValidationException)
    }

    @Test
    fun validateJson_and_prepareRestore_rejectNegativeSessionStartMalformedWeekdaysAndDuplicateZipEntries() = runTest {
        val negStart = """{"schemaVersion":24,"exportedAtEpochMs":5000,"workoutSessions":[{"id":1,"workoutNameSnapshot":"A","startedAtEpochMs":-1}]}"""
        assertTrue(runCatching { backupRepo.validateJson(negStart) }.exceptionOrNull() is BackupValidationException)

        val badWeekday = """{"schemaVersion":24,"exportedAtEpochMs":5000,"reminders":[{"id":"r1","domainKey":"body_weight","title":"Peso","route":"body_weight/WEIGHT","recurrence":"WEEKLY_DAYS","anchorDateEpochDay":20000,"intervalDays":1,"weekdays":"1,abc","localTime":"08:00"}]}"""
        assertTrue(runCatching { backupRepo.validateJson(badWeekday) }.exceptionOrNull() is BackupValidationException)

        val validJson = """{"schemaVersion":24,"exportedAtEpochMs":5000}""".toByteArray(Charsets.UTF_8)
        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(validJson)
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("backup.jsoX"))
            zos.write(validJson)
            zos.closeEntry()
        }
        val rawZip = zipOut.toByteArray()
        val marker = "backup.jsoX".toByteArray(Charsets.UTF_8)
        val replacement = "backup.json".toByteArray(Charsets.UTF_8)
        for (i in 0..(rawZip.size - marker.size)) {
            if (marker.indices.all { rawZip[i + it] == marker[it] }) {
                System.arraycopy(replacement, 0, rawZip, i, replacement.size)
            }
        }
        val err = runCatching { backupRepo.prepareRestore(ByteArrayInputStream(rawZip)) }.exceptionOrNull()
        assertTrue("Esperava BackupValidationException para entrada duplicada, obteve: $err", err is BackupValidationException)
        assertTrue(err!!.message.orEmpty().contains("duplicada", ignoreCase = true))
    }
}
