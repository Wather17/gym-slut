package com.gymslut.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HydrationEntryRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var repo: RoomHydrationEntryRepository
    private val day = 20_600L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directExecutor = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        repo = RoomHydrationEntryRepository(
            hydrationEntryDao = db.hydrationEntryDao(),
            healthMetricDao = db.healthMetricDao(),
            transactionRunner = RoomDatabaseTransactionRunner(db)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun manualLogsDailyTotalDeleteAndImportedPrecedence_keepDailyMetricInSync() = runTest {
        val id1 = repo.addManualLog(day, 250, recordedAtEpochMs = 1_000L, createdAtEpochMs = 1_000L)
        val id2 = repo.addManualLog(day, 500, recordedAtEpochMs = 1_000L, createdAtEpochMs = 2_000L) // mesmo timestamp
        assertEquals(750, db.healthMetricDao().getByDate(day)?.hydrationMl)

        // Fecha total do dia -> vence MANUAL_LOG
        val totalId = repo.setManualDailyTotal(day, 2_200, createdAtEpochMs = 3_000L)
        assertEquals(2_200, db.healthMetricDao().getByDate(day)?.hydrationMl)

        // Remove fechamento -> volta a somar MANUAL_LOG
        assertTrue(repo.deleteManualEntry(totalId, nowEpochMs = 4_000L))
        assertEquals(750, db.healthMetricDao().getByDate(day)?.hydrationMl)

        // Remove os logs manuais -> hydrationMl vira null
        assertTrue(repo.deleteManualEntry(id1, nowEpochMs = 5_000L))
        assertTrue(repo.deleteManualEntry(id2, nowEpochMs = 6_000L))
        assertNull(db.healthMetricDao().getByDate(day)?.hydrationMl)

        // Múltiplas entradas importadas com mesmo recordedAtEpochMs e externalId distintos funcionam
        repo.upsertAll(
            listOf(
                HydrationEntryEntity(
                    dateEpochDay = day,
                    volumeMl = 400,
                    recordedAtEpochMs = 10_000L,
                    source = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                    externalId = "uuid-a",
                    createdAtEpochMs = 10_000L
                ),
                HydrationEntryEntity(
                    dateEpochDay = day,
                    volumeMl = 600,
                    recordedAtEpochMs = 10_000L,
                    source = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                    externalId = "uuid-b",
                    createdAtEpochMs = 10_000L
                )
            )
        )
        repo.recalculateDayMetric(day, nowEpochMs = 11_000L)
        assertEquals(1_000, db.healthMetricDao().getByDate(day)?.hydrationMl)

        // Não permite excluir entrada importada manualmente
        val importedId = repo.getByDate(day).first().id
        assertFalse(repo.deleteManualEntry(importedId, nowEpochMs = 12_000L))
        assertEquals(1_000, db.healthMetricDao().getByDate(day)?.hydrationMl)
    }

    @Test(expected = IllegalArgumentException::class)
    fun addManualLog_rejectsInvalidVolume() = runTest {
        repo.addManualLog(day, 0, recordedAtEpochMs = null, createdAtEpochMs = 1_000L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun setManualDailyTotal_rejectsVolumeAboveLimit() = runTest {
        repo.setManualDailyTotal(day, 30_001, createdAtEpochMs = 1_000L)
    }
}
