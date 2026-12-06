package com.gymslut.app.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.cloud.InMemorySharedPreferences
import com.gymslut.app.data.local.dao.ExerciseDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogSeedCoordinatorTest {

    private lateinit var db: GymSlutDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GymSlutDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun seedIfNeeded_rollsBackEntireTransactionOnFailure() = runTest {
        val failingExerciseDao = object : ExerciseDao by db.exerciseDao() {
            override suspend fun insert(exercise: com.gymslut.app.data.local.entity.ExerciseEntity): Long {
                throw IllegalStateException("Simulated insert failure")
            }
        }

        try {
            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = failingExerciseDao,
                fromVersion = 0,
                transactionRunner = RoomDatabaseTransactionRunner(db)
            )
        } catch (_: IllegalStateException) {
        }

        assertTrue(db.equipmentDao().getAll().isEmpty())
        assertTrue(db.exerciseDao().getAll().isEmpty())
    }

    @Test
    fun ensureSeeded_retriesAfterFailureAndPersistsVersionOnSuccess() = runTest {
        val prefs = InMemorySharedPreferences()
        var shouldThrow = true
        val coordinator = CatalogSeedCoordinator(
            prefs = prefs,
            databaseProvider = {
                if (shouldThrow) throw IllegalStateException("Transient open failure")
                db
            }
        )

        try {
            coordinator.ensureSeeded()
        } catch (_: IllegalStateException) {
        }
        assertEquals(0, prefs.getInt(CatalogSeedCoordinator.KEY_CATALOG_SEED_VERSION, 0))

        shouldThrow = false
        coordinator.ensureSeeded()
        assertEquals(
            CatalogSeedData.SEED_VERSION,
            prefs.getInt(CatalogSeedCoordinator.KEY_CATALOG_SEED_VERSION, 0)
        )
        assertTrue(db.equipmentDao().getAll().isNotEmpty())
        assertTrue(db.exerciseDao().getAll().isNotEmpty())
    }

    @Test(expected = CancellationException::class)
    fun ensureSeeded_rethrowsCancellationException() = runTest {
        val coordinator = CatalogSeedCoordinator(
            prefs = InMemorySharedPreferences(),
            databaseProvider = { throw CancellationException("cancelled") }
        )
        coordinator.ensureSeeded()
    }
}
