package com.gymslut.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.UsageEventEntity
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GymSlutDatabaseMigrationTest {

    @Serializable
    private data class ExportedSchemaFile(
        val formatVersion: Int,
        val database: ExportedDatabaseSchema
    )

    @Serializable
    private data class ExportedDatabaseSchema(
        val version: Int,
        val identityHash: String,
        val entities: List<ExportedEntitySchema>,
        val setupQueries: List<String> = emptyList()
    )

    @Serializable
    private data class ExportedEntitySchema(
        val tableName: String,
        val createSql: String,
        val indices: List<ExportedIndexSchema> = emptyList()
    )

    @Serializable
    private data class ExportedIndexSchema(
        val createSql: String
    )

    private val schemaJson = Json { ignoreUnknownKeys = true }

    private fun loadSchema(version: Int): ExportedSchemaFile {
        val raw = requireNotNull(
            javaClass.classLoader?.getResourceAsStream(
                "com.gymslut.app.data.local.GymSlutDatabase/$version.json"
            )
        ) {
            "Schema $version.json não encontrado nos recursos de teste."
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return schemaJson.decodeFromString(ExportedSchemaFile.serializer(), raw)
    }

    @Test
    fun migrate16To18PreservesMealPlansAndAddsCheckInTable() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-16-to-18-test.db"
        context.deleteDatabase(dbName)
        val schema16 = loadSchema(16)

        val oldOpenHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(16) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema16.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema16.database.setupQueries.forEach { query -> db.execSQL(query) }
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int
                        ) = Unit
                    }
                )
                .build()
        )
        oldOpenHelper.writableDatabase.use { db ->
            db.execSQL(
                "INSERT INTO meal_plans (id, name, isActive, notes, createdAtEpochMs) VALUES (42, 'Plano antigo', 1, 'Preservar', 1234)"
            )
        }
        oldOpenHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val migratedPlan = migratedDb.mealPlanDao().getPlanById(42L)!!
            assertEquals("Plano antigo", migratedPlan.name)
            assertEquals("Preservar", migratedPlan.notes)
            assertNull(migratedPlan.targetKcal)
            assertNull(migratedPlan.targetProteinGrams)
            assertNull(migratedPlan.targetCarbsGrams)
            assertNull(migratedPlan.targetFatGrams)
            assertNull(migratedDb.mealPlanDao().getMetabolicProfile())
            assertEquals(
                1,
                migratedDb.openHelper.writableDatabase.query(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'meal_check_ins'"
                ).use { cursor -> cursor.moveToFirst(); cursor.getInt(0) }
            )
            val slotId = migratedDb.mealPlanDao().insertSlot(
                com.gymslut.app.data.local.entity.MealSlotEntity(
                    mealPlanId = 42L,
                    mealType = com.gymslut.app.data.local.entity.MealType.BREAKFAST,
                    label = "Café",
                    orderIndex = 0
                )
            )
            val optionId = migratedDb.mealPlanDao().insertOption(
                com.gymslut.app.data.local.entity.MealOptionEntity(
                    mealSlotId = slotId,
                    name = "Opção",
                    orderIndex = 0
                )
            )
            val checkInDate = java.time.LocalDate.of(2025, 1, 6)
            migratedDb.mealPlanDao().upsertMealCheckIn(
                com.gymslut.app.data.local.entity.MealCheckInEntity(
                    dateEpochDay = checkInDate.toEpochDay(),
                    mealPlanId = 42L,
                    mealSlotId = slotId,
                    status = com.gymslut.app.data.local.entity.MealCheckInStatus.SWAPPED_OPTION,
                    followedOptionId = optionId,
                    updatedAtEpochMs = 2_000L
                )
            )
            try {
                migratedDb.openHelper.writableDatabase.execSQL(
                    "INSERT INTO meal_check_ins (id, dateEpochDay, mealPlanId, mealSlotId, status, followedOptionId, updatedAtEpochMs) " +
                        "VALUES (999, ${checkInDate.toEpochDay()}, 42, $slotId, 'OFF_PLAN', NULL, 2001)"
                )
                fail("Um segundo check-in no mesmo dia e refeição deve ser rejeitado.")
            } catch (_: SQLiteConstraintException) {
            }
            migratedDb.mealPlanDao().deleteOptionById(optionId)
            assertNull(migratedDb.mealPlanDao().getMealCheckIn(checkInDate.toEpochDay(), slotId)?.followedOptionId)
            assertNotNull(migratedDb.mealPlanDao().getMealCheckIn(checkInDate.toEpochDay(), slotId))
            migratedDb.mealPlanDao().deletePlanById(42L)
            assertNull(migratedDb.mealPlanDao().getMealCheckIn(checkInDate.toEpochDay(), slotId))
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate1To2_preservesExistingDataAndValidatesSchemaAgainstV1Json() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-1-to-2-test.db"
        context.deleteDatabase(dbName)

        val v1Schema = loadSchema(1)
        val v2Schema = loadSchema(2)
        val v3Schema = loadSchema(3)
        val v4Schema = loadSchema(4)
        assertEquals(2, v2Schema.database.version)
        assertTrue(v2Schema.database.entities.any { it.tableName == "body_weights" })
        assertEquals(3, v3Schema.database.version)
        assertEquals(4, v4Schema.database.version)
        assertTrue(v4Schema.database.entities.any { it.tableName == "waist_measurements" })

        val v1OpenHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v1Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            v1Schema.database.setupQueries.forEach { sql ->
                                db.execSQL(sql)
                            }
                        }

                        override fun onUpgrade(
                            db: SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int
                        ) = Unit
                    }
                )
                .build()
        )
        v1OpenHelper.writableDatabase.use { v1Db ->
            v1Db.execSQL(
                "INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra Olímpica', 'FREE_WEIGHT', '20kg', 0)"
            )
            v1Db.execSQL(
                "INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom) VALUES (1, 'Supino Reto', 'CHEST', 'TRICEPS', 1, '', 0)"
            )
            v1Db.execSQL(
                "INSERT INTO training_plans (id, name, isActive, createdAtEpochMs) VALUES (1, 'ABC', 1, 1000)"
            )
            v1Db.execSQL(
                "INSERT INTO workout_templates (id, planId, name, orderIndex) VALUES (1, 1, 'Treino A', 0)"
            )
            v1Db.execSQL(
                "INSERT INTO workout_exercises (id, workoutTemplateId, exerciseId, orderIndex, targetSets, targetReps, restSeconds) VALUES (1, 1, 1, 0, 3, 10, 60)"
            )
            v1Db.execSQL(
                "INSERT INTO weekly_schedule (planId, dayOfWeek, workoutTemplateId) VALUES (1, 1, 1)"
            )
            v1Db.execSQL(
                "INSERT INTO workout_sessions (id, planId, workoutTemplateId, workoutNameSnapshot, startedAtEpochMs, finishedAtEpochMs) VALUES (1, 1, 1, 'Treino A', 2000, 3000)"
            )
            v1Db.execSQL(
                "INSERT INTO session_sets (id, sessionId, exerciseId, exerciseNameSnapshot, equipmentNameSnapshot, exerciseOrderIndex, setNumber, weightKg, reps, completed, completedAtEpochMs) VALUES (1, 1, 1, 'Supino Reto', 'Barra Olímpica', 0, 1, 80.0, 10, 1, 2500)"
            )
        }
        v1OpenHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_1_2,
                GymSlutDatabase.MIGRATION_2_3,
                GymSlutDatabase.MIGRATION_3_4,
                GymSlutDatabase.MIGRATION_4_5,
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            // Força a cadeia completa de migrações e a validação do schema atual do Room.
            val sqliteDb = migratedDb.openHelper.writableDatabase
            assertEquals(24, sqliteDb.version)

            assertEquals("Barra Olímpica", migratedDb.equipmentDao().getById(1L)?.name)
            val migratedExercise = migratedDb.exerciseDao().getById(1L)
            assertEquals("Supino Reto", migratedExercise?.name)
            assertNull(migratedExercise?.youtubeUrl)
            assertEquals("ABC", migratedDb.backupDao().getAllPlans().first().name)
            assertEquals("Treino A", migratedDb.sessionDao().getSessionById(1L)?.workoutNameSnapshot)
            val migratedSet = migratedDb.sessionDao().getSetsForSession(1L).first()
            assertEquals(80.0, migratedSet.weightKg, 0.001)
            assertNull(migratedSet.restSeconds)

            val bodyWeightRepo = RoomBodyWeightRepository(migratedDb.bodyWeightDao())
            val insertedId = bodyWeightRepo.addWeight(84.2, 5_000L)
            assertNotNull(bodyWeightRepo.getWeightById(insertedId))
            assertEquals(84.2, bodyWeightRepo.observeWeights().first().first().weightKg, 0.001)

            val waistRepo = RoomWaistMeasurementRepository(migratedDb.waistMeasurementDao())
            val waistId = waistRepo.addMeasurement(93.4, 6_000L)
            assertEquals(93.4, waistRepo.getMeasurementById(waistId)!!.circumferenceCm, 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate3To4_preservesBodyWeightAndSessionsAndCreatesWaistTable() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-3-to-4-test.db"
        context.deleteDatabase(dbName)

        val v3Schema = loadSchema(3)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v3Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            v3Schema.database.setupQueries.forEach { db.execSQL(it) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.use { v3Db ->
            v3Db.execSQL("INSERT INTO body_weights (id, weightKg, measuredAtEpochMs) VALUES (1, 82.4, 1500)")
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_3_4,
                GymSlutDatabase.MIGRATION_4_5,
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            assertEquals(82.4, migratedDb.bodyWeightDao().getById(1L)!!.weightKg, 0.001)

            val waistRepo = RoomWaistMeasurementRepository(migratedDb.waistMeasurementDao())
            val inserted = waistRepo.addMeasurement(92.8, 2_500L)
            assertEquals(92.8, waistRepo.observeMeasurements().first().first { it.id == inserted }.circumferenceCm, 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate4To5_preservesExercisesAndAddsYoutubeUrlColumn() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-4-to-5-test.db"
        context.deleteDatabase(dbName)

        val v4Schema = loadSchema(4)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v4Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            v4Schema.database.setupQueries.forEach { db.execSQL(it) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.use { v4Db ->
            v4Db.execSQL("INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Banco', 'BENCH_RACK', 'Estável', 0)")
            v4Db.execSQL("INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom) VALUES (1, 'Supino', 'CHEST', 'TRICEPS', 1, 'Controle', 0)")
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_4_5,
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val ex = migratedDb.exerciseDao().getById(1L)!!
            assertEquals("Supino", ex.name)
            assertNull(ex.youtubeUrl)

            val catalogRepo = RoomCatalogRepository(migratedDb.equipmentDao(), migratedDb.exerciseDao())
            catalogRepo.updateExercise(
                id = 1L,
                name = "Supino",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscle = MuscleGroup.TRICEPS,
                equipmentId = 1L,
                notes = "Controle",
                youtubeUrl = "http://youtu.be/abc123"
            )
            assertEquals("https://youtu.be/abc123", migratedDb.exerciseDao().getById(1L)?.youtubeUrl)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate5To6_preservesEquipmentAndExercisesAndAddsMediaColumns() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-5-to-6-test.db"
        context.deleteDatabase(dbName)

        val v5Schema = loadSchema(5)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v5Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            v5Schema.database.setupQueries.forEach { db.execSQL(it) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.use { v5Db ->
            v5Db.execSQL("INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Polia', 'CABLE', 'Ajuste', 0)")
            v5Db.execSQL("INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom, youtubeUrl) VALUES (1, 'Tríceps Corda', 'TRICEPS', NULL, 1, 'Cotovelos fixos', 0, 'https://youtu.be/xyz')")
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val eq = migratedDb.equipmentDao().getById(1L)!!
            val ex = migratedDb.exerciseDao().getById(1L)!!
            assertNull(eq.defaultImageKey)
            assertNull(eq.customImagePath)
            assertNull(ex.defaultImageKey)
            assertNull(ex.customImagePath)
            assertEquals("https://youtu.be/xyz", ex.youtubeUrl)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate6To7_preservesDataAndAddsTrackingTypeAndNullableMetrics() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-6-to-7-test.db"
        context.deleteDatabase(dbName)

        val v6Schema = loadSchema(6)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(6) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v6Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            v6Schema.database.setupQueries.forEach { db.execSQL(it) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.use { v6Db ->
            v6Db.execSQL("INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)")
            v6Db.execSQL("INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom) VALUES (1, 'Supino', 'CHEST', 'TRICEPS', 1, '', 0)")
            v6Db.execSQL("INSERT INTO training_plans (id, name, isActive, createdAtEpochMs) VALUES (1, 'Plano A', 1, 1000)")
            v6Db.execSQL("INSERT INTO workout_templates (id, planId, name, orderIndex) VALUES (1, 1, 'Treino A', 0)")
            v6Db.execSQL("INSERT INTO workout_exercises (id, workoutTemplateId, exerciseId, orderIndex, targetSets, targetReps, restSeconds) VALUES (1, 1, 1, 0, 3, 10, 90)")
            v6Db.execSQL("INSERT INTO workout_sessions (id, workoutTemplateId, workoutNameSnapshot, startedAtEpochMs, finishedAtEpochMs) VALUES (1, 1, 'Treino A', 1000, 2000)")
            v6Db.execSQL("INSERT INTO session_sets (id, sessionId, exerciseId, exerciseNameSnapshot, equipmentNameSnapshot, exerciseOrderIndex, setNumber, weightKg, reps, restSeconds, completed, completedAtEpochMs) VALUES (1, 1, 1, 'Supino', 'Barra', 0, 1, 60.0, 10, 90, 1, 1500)")
        }
        helper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val ex = migratedDb.exerciseDao().getById(1L)!!
            assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS, ex.trackingType)

            val we = migratedDb.backupDao().getAllWorkoutExercises().first()
            assertNull(we.targetDurationSeconds)
            assertNull(we.targetDistanceKm)

            val ss = migratedDb.sessionDao().getSetsForSession(1L).first()
            assertEquals(com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS, ss.trackingTypeSnapshot)
            assertNull(ss.durationSeconds)
            assertNull(ss.distanceKm)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun sessionRepository_replaceAndRemoveExerciseInTransactionAndUpdateHistoryCorrectly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
            val planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
            val sessionRepo = RoomSessionRepository(
                sessionDao = db.sessionDao(),
                planDao = db.planDao(),
                transactionRunner = RoomDatabaseTransactionRunner(db)
            )

            val eq1 = catalogRepo.createEquipment("Barra", EquipmentCategory.FREE_WEIGHT)
            val eq2 = catalogRepo.createEquipment("Máquina", EquipmentCategory.MACHINE)
            val supino = catalogRepo.createExercise("Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, eq1)
            val supinoMaq = catalogRepo.createExercise("Supino Máquina", MuscleGroup.CHEST, null, eq2)
            val triceps = catalogRepo.createExercise("Tríceps Corda", MuscleGroup.TRICEPS, null, eq2)

            // Histórico prévio para Supino Máquina (deve pré-preencher carga/reps ao substituir!)
            val planId = planRepo.createPlan("ABC")
            val prevTpl = planRepo.createWorkoutTemplate(planId, "Prev")
            planRepo.addExerciseToWorkout(prevTpl, supinoMaq, targetSets = 2, targetReps = 12, restSeconds = 45)
            val prevSession = sessionRepo.startWorkoutSession(prevTpl, startedAtEpochMs = 1_000L)
            val prevSets = db.sessionDao().getSetsForSession(prevSession)
            sessionRepo.updateSet(prevSets[0].copy(weightKg = 55.0, reps = 11, completed = true, completedAtEpochMs = 1_100L))
            sessionRepo.updateSet(prevSets[1].copy(weightKg = 57.5, reps = 10, completed = true, completedAtEpochMs = 1_200L))
            sessionRepo.finishSession(prevSession, finishedAtEpochMs = 1_500L)

            // Ficha principal: Supino Reto (3x10, 90s) + Tríceps Corda (2x12, 60s)
            val tplId = planRepo.createWorkoutTemplate(planId, "Treino A")
            planRepo.addExerciseToWorkout(tplId, supino, targetSets = 3, targetReps = 10, restSeconds = 90)
            planRepo.addExerciseToWorkout(tplId, triceps, targetSets = 2, targetReps = 12, restSeconds = 60)

            val activeSession = sessionRepo.startWorkoutSession(tplId, startedAtEpochMs = 2_000L)
            val initialSets = db.sessionDao().getSetsForSession(activeSession)
            // Conclui série 1 do Supino Reto antes de substituir
            sessionRepo.updateSet(initialSets[0].copy(weightKg = 80.0, reps = 10, completed = true, completedAtEpochMs = 2_100L))

            // 1. Substituir Supino Reto por Supino Máquina SEM atualizar ficha original
            sessionRepo.replaceSessionExercise(
                sessionId = activeSession,
                exerciseOrderIndex = 0,
                newExerciseId = supinoMaq,
                fallbackRestSeconds = 90,
                alsoUpdateTemplate = false
            )
            val afterReplace1 = db.sessionDao().getSetsForSession(activeSession).filter { it.exerciseOrderIndex == 0 }
            assertEquals(3, afterReplace1.size)
            assertTrue(afterReplace1.all { it.exerciseId == supinoMaq && it.exerciseNameSnapshot == "Supino Máquina" })
            assertTrue(afterReplace1.all { !it.completed && it.completedAtEpochMs == null && it.restSeconds == 90 })
            assertEquals(55.0, afterReplace1[0].weightKg, 0.001)
            assertEquals(11, afterReplace1[0].reps)
            assertEquals(57.5, afterReplace1[1].weightKg, 0.001)
            assertEquals(57.5, afterReplace1[2].weightKg, 0.001) // fallback última série concluída
            // Ficha preservada com Supino Reto
            assertEquals(supino, db.planDao().getWorkoutExercises(tplId).first().exerciseId)

            // 2. Substituir Tríceps Corda por Supino Máquina (mesmo exercício já presente no card 0) SEM histórico -> 0.0 kg e reps do substituído
            val customEx = catalogRepo.createExercise("Tríceps Testa", MuscleGroup.TRICEPS, null, eq1)
            sessionRepo.replaceSessionExercise(
                sessionId = activeSession,
                exerciseOrderIndex = 1,
                newExerciseId = customEx,
                fallbackRestSeconds = 60,
                alsoUpdateTemplate = true
            )
            val afterReplace2 = db.sessionDao().getSetsForSession(activeSession).filter { it.exerciseOrderIndex == 1 }
            assertEquals(2, afterReplace2.size)
            assertTrue(afterReplace2.all { it.weightKg == 0.0 && it.reps == 12 && it.restSeconds == 60 && !it.completed })
            // Ficha atualizada no item 1 mantendo targetSets/reps/restSeconds
            val updatedTemplateExercises = db.planDao().getWorkoutExercises(tplId)
            assertEquals(customEx, updatedTemplateExercises[1].exerciseId)
            assertEquals(2, updatedTemplateExercises[1].targetSets)
            assertEquals(60, updatedTemplateExercises[1].restSeconds)

            // 3. Excluir grupo 0 (Supino Máquina) sem atualizar ficha -> grupo 1 renumera para orderIndex = 0
            sessionRepo.removeSessionExercise(
                sessionId = activeSession,
                exerciseOrderIndex = 0,
                alsoUpdateTemplate = false
            )
            val remainingSets = db.sessionDao().getSetsForSession(activeSession)
            assertEquals(2, remainingSets.size)
            assertTrue(remainingSets.all { it.exerciseOrderIndex == 0 && it.exerciseId == customEx })
            assertEquals(2, db.planDao().getWorkoutExercises(tplId).size)

            // 4. Excluir último exercício restante deve falhar
            try {
                sessionRepo.removeSessionExercise(activeSession, 0, alsoUpdateTemplate = false)
                fail("Deveria impedir remoção do último exercício")
            } catch (_: IllegalStateException) {
            }

            // 5. Finalizar sessão e confirmar histórico consistente apenas com o exercício mantido
            sessionRepo.updateSetCompleted(remainingSets.first().id, true, 2_500L)
            sessionRepo.finishSession(activeSession, finishedAtEpochMs = 3_000L)
            val completedSummaries = sessionRepo.observeCompletedSessionsWithSets().first()
            val finishedActive = completedSummaries.first { it.session.id == activeSession }
            assertTrue(finishedActive.sets.all { it.exerciseNameSnapshot == "Tríceps Testa" })
            assertTrue(sessionRepo.observeExerciseHistory(supino).first().isEmpty())
            val customExHistory = sessionRepo.observeExerciseHistory(customEx).first()
            assertEquals(1, customExHistory.size)
            assertTrue(customExHistory.all { it.completed })
        } finally {
            db.close()
        }
    }

    @Test
    fun bodyWeightRepository_crudBatchAndValidationEdgeCases() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomBodyWeightRepository(db.bodyWeightDao())

            val id1 = repo.addWeight(82.5, 1_000L)
            val id2 = repo.addWeight(81.8, 2_000L)
            assertEquals(listOf(id2, id1), repo.observeWeights().first().map { it.id })
            assertEquals(82.5, repo.getWeightById(id1)!!.weightKg, 0.001)

            repo.updateWeight(id1, 82.0, 1_500L)
            assertEquals(82.0, repo.getWeightById(id1)!!.weightKg, 0.001)
            assertEquals(1_500L, repo.getWeightById(id1)!!.measuredAtEpochMs)

            try {
                repo.addWeight(0.0, 1_000L)
                fail("Esperado erro para peso 0")
            } catch (_: IllegalArgumentException) {
            }
            try {
                repo.addWeight(-10.0, 1_000L)
                fail("Esperado erro para peso negativo")
            } catch (_: IllegalArgumentException) {
            }
            try {
                repo.addWeight(Double.NaN, 1_000L)
                fail("Esperado erro para NaN")
            } catch (_: IllegalArgumentException) {
            }
            try {
                repo.addWeight(80.0, -1L)
                fail("Esperado erro para epoch negativo")
            } catch (_: IllegalArgumentException) {
            }
            try {
                repo.updateWeight(9999L, 80.0, 1_000L)
                fail("Esperado erro para id inexistente")
            } catch (_: IllegalArgumentException) {
            }

            assertTrue(repo.addWeights(emptyList()).isEmpty())
            val batchIds = repo.addWeights(
                listOf(
                    BodyWeightEntity(weightKg = 81.2, measuredAtEpochMs = 3_000L),
                    BodyWeightEntity(weightKg = 81.0, measuredAtEpochMs = 4_000L)
                )
            )
            assertEquals(2, batchIds.size)

            repo.deleteWeightsByIds(emptyList())
            repo.deleteWeightsByIds(batchIds)
            assertEquals(2, repo.observeWeights().first().size)

            repo.deleteWeight(id1)
            assertNull(repo.getWeightById(id1))
            assertEquals(1, repo.observeWeights().first().size)

            val waistRepo = RoomWaistMeasurementRepository(db.waistMeasurementDao())
            val wId1 = waistRepo.addMeasurement(94.0, 1_000L)
            val wId2 = waistRepo.addMeasurement(93.6, 2_000L)
            assertEquals(listOf(wId2, wId1), waistRepo.observeMeasurements().first().map { it.id })
            waistRepo.updateMeasurement(wId1, 93.8, 1_500L)
            assertEquals(93.8, waistRepo.getMeasurementById(wId1)!!.circumferenceCm, 0.001)

            try {
                waistRepo.addMeasurement(0.0, 1_000L)
                fail("Esperado erro para cintura 0")
            } catch (_: IllegalArgumentException) {
            }
            try {
                waistRepo.addMeasurement(-5.0, 1_000L)
                fail("Esperado erro para cintura negativa")
            } catch (_: IllegalArgumentException) {
            }
            try {
                waistRepo.addMeasurement(Double.NaN, 1_000L)
                fail("Esperado erro para NaN")
            } catch (_: IllegalArgumentException) {
            }
            try {
                waistRepo.addMeasurement(90.0, -1L)
                fail("Esperado erro para epoch negativo")
            } catch (_: IllegalArgumentException) {
            }
            try {
                waistRepo.updateMeasurement(9999L, 90.0, 1_000L)
                fail("Esperado erro para id inexistente")
            } catch (_: IllegalArgumentException) {
            }

            assertTrue(waistRepo.addMeasurements(emptyList()).isEmpty())
            val batchWaistIds = waistRepo.addMeasurements(
                listOf(
                    WaistMeasurementEntity(circumferenceCm = 93.4, measuredAtEpochMs = 3_000L),
                    WaistMeasurementEntity(circumferenceCm = 93.2, measuredAtEpochMs = 4_000L)
                )
            )
            assertEquals(2, batchWaistIds.size)
            waistRepo.deleteMeasurementsByIds(emptyList())
            waistRepo.deleteMeasurementsByIds(batchWaistIds)
            assertEquals(2, waistRepo.observeMeasurements().first().size)
            waistRepo.deleteMeasurement(wId1)
            assertNull(waistRepo.getMeasurementById(wId1))
        } finally {
            db.close()
        }
    }

    @Test
    fun migrate2To7_preservesBodyWeightAndMigratesThroughAllVersions() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-2-to-7-test.db"
        context.deleteDatabase(dbName)

        val v2Schema = loadSchema(2)
        val v2OpenHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v2Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL(
                                "INSERT INTO body_weights (id, weightKg, measuredAtEpochMs) VALUES (1, 80.5, 5000)"
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        v2OpenHelper.writableDatabase.close()
        v2OpenHelper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_1_2,
                GymSlutDatabase.MIGRATION_2_3,
                GymSlutDatabase.MIGRATION_3_4,
                GymSlutDatabase.MIGRATION_4_5,
                GymSlutDatabase.MIGRATION_5_6,
                GymSlutDatabase.MIGRATION_6_7,
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            val weights = db.bodyWeightDao().observeAll().first()
            assertEquals(1, weights.size)
            assertEquals(80.5, weights[0].weightKg, 0.001)
            val cols = mutableListOf<String>()
            db.openHelper.writableDatabase.query("PRAGMA table_info(exercises)").use { c ->
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) cols.add(c.getString(nameIdx))
            }
            assertTrue(cols.contains("trackingType"))
            assertTrue(cols.contains("customImagePath"))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration7To8_createsFoodItemsTableAndPreservesExistingData() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)

        val v7Schema = loadSchema(7)
        val v7Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(7) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v7Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL("INSERT INTO `equipment` (`id`, `name`, `category`, `notes`, `isCustom`) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        v7Helper.writableDatabase.close()
        v7Helper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_7_8,
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(1, db.equipmentDao().getAll().size)
            assertEquals(0, db.foodDao().countAll())
            val insertedId = db.foodDao().insert(
                com.gymslut.app.data.local.entity.FoodItemEntity(
                    stableKey = "aveia_teste",
                    name = "Aveia",
                    category = com.gymslut.app.data.local.entity.FoodCategory.CARB,
                    referenceQuantity = 100.0,
                    referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                    referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
                    kcal = 394.0,
                    proteinGrams = 13.9,
                    carbsGrams = 66.6,
                    fatGrams = 8.5
                )
            )
            assertTrue(insertedId > 0L)
            assertEquals(1, db.foodDao().countAll())
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration8To9_createsMealPlanTablesAndPreservesFoodItems() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_8_9_test.db"
        context.deleteDatabase(dbName)

        val v8Schema = loadSchema(8)
        val v8Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(8) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v8Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL("INSERT INTO `food_items` (`id`, `stableKey`, `name`, `variant`, `category`, `referenceQuantity`, `referenceUnit`, `referencePrepState`, `kcal`, `proteinGrams`, `carbsGrams`, `fatGrams`, `notes`) VALUES (1, 'arroz', 'Arroz', '', 'CARB', 100.0, 'GRAM', 'RAW', 358.0, 7.2, 78.8, 0.3, '')")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        v8Helper.writableDatabase.close()
        v8Helper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_8_9,
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(24, db.openHelper.writableDatabase.version)
            assertEquals(1, db.foodDao().countAll())
            val planId = db.mealPlanDao().insertPlan(
                com.gymslut.app.data.local.entity.MealPlanEntity(name = "Plano Migrado", isActive = true)
            )
            assertTrue(planId > 0L)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration9To10_createsFoodPricesTableAndPreservesMealPlans() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)

        val v9Schema = loadSchema(9)
        val v9Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(9) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v9Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL("INSERT INTO `food_items` (`id`, `stableKey`, `name`, `variant`, `category`, `referenceQuantity`, `referenceUnit`, `referencePrepState`, `kcal`, `proteinGrams`, `carbsGrams`, `fatGrams`, `notes`) VALUES (1, 'ovo', 'Ovo', '', 'PROTEIN', 1.0, 'UNIT', 'RAW', 72.0, 6.3, 0.4, 4.8, '')")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        v9Helper.writableDatabase.close()
        v9Helper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_9_10,
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(24, db.openHelper.writableDatabase.version)
            db.foodPriceDao().upsert(
                com.gymslut.app.data.local.entity.FoodPriceEntity(
                    foodItemId = 1L,
                    priceCents = 2400L,
                    packageQuantity = 30.0,
                    packageUnit = com.gymslut.app.data.local.entity.FoodUnit.UNIT
                )
            )
            assertEquals(2400L, db.foodPriceDao().getByFoodId(1L)!!.priceCents)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration10To14_createsShoppingTablesAndPreservesFoodPrices() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_10_11_test.db"
        context.deleteDatabase(dbName)

        val v10Schema = loadSchema(10)
        val v10Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(10) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            v10Schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL("INSERT INTO `food_items` (`id`, `stableKey`, `name`, `variant`, `category`, `referenceQuantity`, `referenceUnit`, `referencePrepState`, `kcal`, `proteinGrams`, `carbsGrams`, `fatGrams`, `notes`) VALUES (1, 'ovo', 'Ovo', '', 'PROTEIN', 1.0, 'UNIT', 'RAW', 72.0, 6.3, 0.4, 4.8, '')")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        v10Helper.writableDatabase.close()
        v10Helper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_10_11,
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(24, db.openHelper.writableDatabase.version)
            db.shoppingDao().upsertPreference(
                com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity(
                    foodItemId = 1L,
                    priority = com.gymslut.app.data.local.entity.ShoppingPriority.OPTIONAL
                )
            )
            assertEquals(1, db.backupDao().getAllFoodShoppingPreferences().size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration11To14_addsOptionalRepRangeAndPreservesExistingPrescription() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_11_12_test.db"
        context.deleteDatabase(dbName)
        val schema = loadSchema(11)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(11) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            db.execSQL(
                                "INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)"
                            )
                            db.execSQL(
                                "INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom, trackingType) VALUES (1, 'Supino', 'CHEST', NULL, 1, '', 0, 'WEIGHT_REPS')"
                            )
                            db.execSQL(
                                "INSERT INTO training_plans (id, name, isActive, createdAtEpochMs) VALUES (1, 'Plano', 1, 1)"
                            )
                            db.execSQL(
                                "INSERT INTO workout_templates (id, planId, name, orderIndex) VALUES (1, 1, 'Treino A', 0)"
                            )
                            db.execSQL(
                                "INSERT INTO workout_exercises (id, workoutTemplateId, exerciseId, orderIndex, targetSets, targetReps, restSeconds, targetDurationSeconds, targetDistanceKm) VALUES (1, 1, 1, 0, 3, 10, 90, NULL, NULL)"
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val db = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_11_12,
                GymSlutDatabase.MIGRATION_12_13,
                GymSlutDatabase.MIGRATION_13_14,
                GymSlutDatabase.MIGRATION_14_15,
                GymSlutDatabase.MIGRATION_15_16,
                GymSlutDatabase.MIGRATION_16_17,
                GymSlutDatabase.MIGRATION_17_18,
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, db.openHelper.writableDatabase.version)
            val existing = db.planDao().getWorkoutExercises(1L).single()
            assertEquals(3, existing.targetSets)
            assertEquals(10, existing.targetReps)
            assertNull(existing.targetRepsMin)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate18To19_createsAcademyTablesAndPreservesAllExistingData() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_18_19_test.db"
        context.deleteDatabase(dbName)

        val schema18 = loadSchema(18)
        val schema19 = loadSchema(19)
        assertEquals(19, schema19.database.version)
        assertTrue(schema19.database.entities.any { it.tableName == "academy_cards" })
        assertTrue(schema19.database.entities.any { it.tableName == "academy_review_logs" })

        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(18) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema18.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema18.database.setupQueries.forEach { sql -> db.execSQL(sql) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)")
            db.execSQL("INSERT INTO exercises (id, name, primaryMuscle, secondaryMuscle, equipmentId, notes, isCustom, trackingType) VALUES (1, 'Supino', 'CHEST', NULL, 1, '', 0, 'WEIGHT_REPS')")
            db.execSQL("INSERT INTO training_plans (id, name, isActive, createdAtEpochMs) VALUES (1, 'ABC', 1, 1000)")
            db.execSQL("INSERT INTO body_weights (id, weightKg, measuredAtEpochMs) VALUES (1, 82.0, 2000)")
            db.execSQL("INSERT INTO food_items (id, stableKey, name, variant, category, referenceQuantity, referenceUnit, referencePrepState, kcal, proteinGrams, carbsGrams, fatGrams, notes) VALUES (1, 'arroz', 'Arroz', '', 'CARB', 100.0, 'GRAM', 'RAW', 360.0, 7.0, 78.0, 1.0, '')")
            db.execSQL("INSERT INTO meal_plans (id, name, isActive, notes, createdAtEpochMs) VALUES (1, 'Dieta', 1, '', 3000)")
            db.execSQL("INSERT INTO reminders (id, title, message, domainKey, route, recurrence, anchorDateEpochDay, localTime, weekdays, intervalDays, enabled, snoozeEnabled, suppressIfSatisfiedToday) VALUES ('r1', 'Peso', 'Msg', 'bodyweight', 'body_weight', 'DAILY', 20000, '08:00', '', 1, 1, 0, 0)")
        }
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_18_19,
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            assertEquals(1, migratedDb.equipmentDao().getAll().size)
            assertEquals(1, migratedDb.exerciseDao().getAll().size)
            assertEquals(1, migratedDb.backupDao().getAllPlans().size)
            assertEquals(1, migratedDb.backupDao().getAllBodyWeights().size)
            assertEquals(1, migratedDb.foodDao().countAll())
            assertEquals(1, migratedDb.mealPlanDao().getAllPlans().size)
            assertEquals(1, migratedDb.backupDao().getAllReminders().size)

            val cardId = migratedDb.academyDao().insertCardIgnore(
                com.gymslut.app.data.local.entity.AcademyCardEntity(
                    stableKey = "equipment:1:name",
                    sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                    sourceId = 1L,
                    category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                    dueEpochMs = 5_000L,
                    createdAtEpochMs = 5_000L,
                    updatedAtEpochMs = 5_000L
                )
            )
            assertTrue(cardId > 0L)
            assertEquals(
                -1L,
                migratedDb.academyDao().insertCardIgnore(
                    com.gymslut.app.data.local.entity.AcademyCardEntity(
                        stableKey = "equipment:1:name",
                        sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                        sourceId = 1L,
                        category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                        dueEpochMs = 6_000L,
                        createdAtEpochMs = 6_000L,
                        updatedAtEpochMs = 6_000L
                    )
                )
            )
            val logId = migratedDb.academyDao().insertReviewLogIgnore(
                com.gymslut.app.data.local.entity.AcademyReviewLogEntity(
                    cardId = cardId,
                    requestKey = "mig-req-1",
                    rating = com.gymslut.app.core.academy.fsrs.AcademyRating.GOOD,
                    reviewedAtEpochMs = 5_000L,
                    previousState = com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW,
                    nextState = com.gymslut.app.core.academy.fsrs.AcademyCardState.LEARNING,
                    previousIntervalDays = 0.0,
                    nextIntervalDays = 10.0 / 1440.0,
                    stabilityBefore = 0.0,
                    stabilityAfter = 2.3065,
                    difficultyBefore = 0.0,
                    difficultyAfter = 2.1181,
                    elapsedDays = 0.0,
                    scheduledDays = 10.0 / 1440.0,
                    desiredRetention = 0.90
                )
            )
            assertTrue(logId > 0L)
            assertEquals(
                -1L,
                migratedDb.academyDao().insertReviewLogIgnore(
                    com.gymslut.app.data.local.entity.AcademyReviewLogEntity(
                        cardId = cardId,
                        requestKey = "mig-req-1",
                        rating = com.gymslut.app.core.academy.fsrs.AcademyRating.EASY,
                        reviewedAtEpochMs = 6_000L,
                        previousState = com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW,
                        nextState = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                        previousIntervalDays = 0.0,
                        nextIntervalDays = 8.0,
                        stabilityBefore = 0.0,
                        stabilityAfter = 8.2956,
                        difficultyBefore = 0.0,
                        difficultyAfter = 1.0,
                        elapsedDays = 0.0,
                        scheduledDays = 8.0,
                        desiredRetention = 0.90
                    )
                )
            )
            migratedDb.openHelper.writableDatabase.execSQL("DELETE FROM academy_cards WHERE id = $cardId")
            assertTrue(migratedDb.academyDao().getReviewLogsForCard(cardId).isEmpty())
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate19To20_createsDailyHealthMetricsAndPreservesAllExistingData() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_19_20_test.db"
        context.deleteDatabase(dbName)

        val schema19 = loadSchema(19)
        val schema20 = loadSchema(20)
        assertEquals(20, schema20.database.version)
        assertTrue(schema20.database.entities.any { it.tableName == "daily_health_metrics" })

        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(19) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema19.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema19.database.setupQueries.forEach { sql -> db.execSQL(sql) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)")
            db.execSQL("INSERT INTO body_weights (id, weightKg, measuredAtEpochMs) VALUES (1, 82.0, 2000)")
        }
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_19_20,
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            assertEquals(1, migratedDb.equipmentDao().getAll().size)
            assertEquals(1, migratedDb.backupDao().getAllBodyWeights().size)

            val entity = com.gymslut.app.data.local.entity.DailyHealthMetricEntity(
                dateEpochDay = 20_500L,
                sleepDurationMinutes = 435,
                sleepStartEpochMs = 1_000L,
                sleepEndEpochMs = 28_000_000L,
                sleepDeepMinutes = 90,
                sleepRemMinutes = 100,
                sleepLightMinutes = 245,
                sleepAwakeMinutes = 20,
                stepsCount = 8_200,
                hydrationMl = 2_400,
                syncedAtEpochMs = 30_000_000L
            )
            migratedDb.healthMetricDao().upsertAll(listOf(entity))
            assertEquals(listOf(entity), migratedDb.healthMetricDao().getAll())
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migrate20To21CreatesUsageEventsAndPreservesExistingData() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_20_21_test.db"
        context.deleteDatabase(dbName)

        val schema20 = loadSchema(20)
        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(20) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema20.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema20.database.setupQueries.forEach { query -> db.execSQL(query) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Barra', 'FREE_WEIGHT', '', 0)"
        )
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_20_21,
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            assertEquals(1, migratedDb.equipmentDao().getAll().size)

            val event = UsageEventEntity(
                eventType = "screen.today.opened",
                occurredAtEpochMs = 1234L
            )
            migratedDb.usageEventDao().insert(event)
            assertEquals(event.eventType, migratedDb.usageEventDao().getAll().single().eventType)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration21To22_preservesDataAndCreatesHydrationEntriesTable() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-21-22-test.db"
        context.deleteDatabase(dbName)

        val schema21 = loadSchema(21)
        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(21) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema21.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema21.database.setupQueries.forEach { query -> db.execSQL(query) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO daily_health_metrics (dateEpochDay, stepsCount, hydrationMl, syncedAtEpochMs) VALUES (20600, 8000, 1800, 1234)"
        )
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(
                GymSlutDatabase.MIGRATION_21_22,
                GymSlutDatabase.MIGRATION_22_23,
                GymSlutDatabase.MIGRATION_23_24
            )
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            assertEquals(1800, migratedDb.healthMetricDao().getByDate(20600L)?.hydrationMl)

            migratedDb.hydrationEntryDao().upsertAll(
                listOf(
                    com.gymslut.app.data.local.entity.HydrationEntryEntity(
                        dateEpochDay = 20600L,
                        volumeMl = 500,
                        recordedAtEpochMs = 1000L,
                        source = com.gymslut.app.data.local.entity.HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                        externalId = "uuid-1",
                        createdAtEpochMs = 1000L
                    ),
                    com.gymslut.app.data.local.entity.HydrationEntryEntity(
                        dateEpochDay = 20600L,
                        volumeMl = 300,
                        recordedAtEpochMs = 1000L,
                        source = com.gymslut.app.data.local.entity.HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                        externalId = "uuid-2",
                        createdAtEpochMs = 1000L
                    )
                )
            )
            assertEquals(2, migratedDb.hydrationEntryDao().getByDate(20600L).size)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration22To23_preservesDataAndAddsExtraHealthColumns() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-22-23-test.db"
        context.deleteDatabase(dbName)

        val schema22 = loadSchema(22)
        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(22) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema22.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema22.database.setupQueries.forEach { query -> db.execSQL(query) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO daily_health_metrics (dateEpochDay, stepsCount, hydrationMl, syncedAtEpochMs) VALUES (20600, 8000, 2200, 1234)"
        )
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(GymSlutDatabase.MIGRATION_22_23, GymSlutDatabase.MIGRATION_23_24)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val row = migratedDb.healthMetricDao().getByDate(20600L)!!
            assertEquals(8000, row.stepsCount)
            assertEquals(2200, row.hydrationMl)
            assertNull(row.sleepScore)
            assertNull(row.activeCaloriesKcal)
            assertNull(row.minHeartRateBpm)

            migratedDb.healthMetricDao().upsertAll(
                listOf(row.copy(sleepScore = 82, activeCaloriesKcal = 550.5, restCaloriesKcal = 1600.0, minHeartRateBpm = 53, avgHeartRateBpm = 69))
            )
            val updated = migratedDb.healthMetricDao().getByDate(20600L)!!
            assertEquals(82, updated.sleepScore)
            assertEquals(550.5, updated.activeCaloriesKcal!!, 0.001)
            assertEquals(53, updated.minHeartRateBpm)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration23To24_preservesDataAndAddsProgressionColumns() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-23-24-test.db"
        context.deleteDatabase(dbName)

        val schema23 = loadSchema(23)
        val oldHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(23) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            schema23.database.entities.forEach { entity ->
                                db.execSQL(entity.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                entity.indices.forEach { index ->
                                    db.execSQL(index.createSql.replace("\${TABLE_NAME}", entity.tableName))
                                }
                            }
                            schema23.database.setupQueries.forEach { query -> db.execSQL(query) }
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO equipment (id, name, category, notes, isCustom) VALUES (1, 'Polia', 'CABLE', '', 0)"
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO workout_sessions (id, workoutNameSnapshot, startedAtEpochMs, finishedAtEpochMs) VALUES (10, 'Treino A', 1000, 2000)"
        )
        oldHelper.writableDatabase.execSQL(
            "INSERT INTO session_sets (id, sessionId, exerciseNameSnapshot, equipmentNameSnapshot, exerciseOrderIndex, setNumber, weightKg, reps, completed, trackingTypeSnapshot) VALUES (100, 10, 'Tríceps', 'Polia', 0, 1, 20.0, 12, 1, 'WEIGHT_REPS')"
        )
        oldHelper.close()

        val migratedDb = Room.databaseBuilder(context, GymSlutDatabase::class.java, dbName)
            .addMigrations(GymSlutDatabase.MIGRATION_23_24)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(24, migratedDb.openHelper.writableDatabase.version)
            val eq = migratedDb.equipmentDao().getById(1L)!!
            assertNull(eq.loadIncrementKg)
            val session = migratedDb.sessionDao().getSessionById(10L)!!
            assertNull(session.readiness)
            val set = migratedDb.sessionDao().getSetById(100L)!!
            assertNull(set.rir)
            assertEquals(com.gymslut.app.data.local.entity.SessionSetType.WORKING, set.setType)
            assertEquals(false, set.hasDiscomfort)

            migratedDb.equipmentDao().update(eq.copy(loadIncrementKg = 5.0))
            migratedDb.sessionDao().updateSessionReadiness(10L, com.gymslut.app.data.local.entity.SessionReadiness.LOW)
            migratedDb.sessionDao().updateSetRir(100L, 2)
            migratedDb.sessionDao().updateSetType(100L, com.gymslut.app.data.local.entity.SessionSetType.WARMUP)
            migratedDb.sessionDao().updateExerciseGroupDiscomfort(10L, 0, true)

            assertEquals(5.0, migratedDb.equipmentDao().getById(1L)!!.loadIncrementKg!!, 0.001)
            assertEquals(com.gymslut.app.data.local.entity.SessionReadiness.LOW, migratedDb.sessionDao().getSessionById(10L)!!.readiness)
            val updatedSet = migratedDb.sessionDao().getSetById(100L)!!
            assertEquals(2, updatedSet.rir)
            assertEquals(com.gymslut.app.data.local.entity.SessionSetType.WARMUP, updatedSet.setType)
            assertEquals(true, updatedSet.hasDiscomfort)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
