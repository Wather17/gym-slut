package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.repository.RoomBodyWeightRepository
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
    fun migrate1To2_preservesExistingDataAndValidatesSchemaAgainstV1Json() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration-1-to-2-test.db"
        context.deleteDatabase(dbName)

        val v1Schema = loadSchema(1)
        val v2Schema = loadSchema(2)
        assertEquals(2, v2Schema.database.version)
        assertTrue(v2Schema.database.entities.any { it.tableName == "body_weights" })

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
            .addMigrations(GymSlutDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            // Força abertura + execução da MIGRATION_1_2 + validação automática de schema do Room
            val sqliteDb = migratedDb.openHelper.writableDatabase
            assertEquals(2, sqliteDb.version)

            assertEquals("Barra Olímpica", migratedDb.equipmentDao().getById(1L)?.name)
            assertEquals("Supino Reto", migratedDb.exerciseDao().getById(1L)?.name)
            assertEquals("ABC", migratedDb.backupDao().getAllPlans().first().name)
            assertEquals("Treino A", migratedDb.sessionDao().getSessionById(1L)?.workoutNameSnapshot)
            assertEquals(80.0, migratedDb.sessionDao().getSetsForSession(1L).first().weightKg, 0.001)

            val bodyWeightRepo = RoomBodyWeightRepository(migratedDb.bodyWeightDao())
            val insertedId = bodyWeightRepo.addWeight(84.2, 5_000L)
            assertNotNull(bodyWeightRepo.getWeightById(insertedId))
            assertEquals(84.2, bodyWeightRepo.observeWeights().first().first().weightKg, 0.001)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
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
        } finally {
            db.close()
        }
    }
}
