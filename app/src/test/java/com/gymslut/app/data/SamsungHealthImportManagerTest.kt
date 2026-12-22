package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.data.repository.SamsungHealthImportManager
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SamsungHealthImportManagerTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var manager: SamsungHealthImportManager
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directExecutor = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        manager = SamsungHealthImportManager(
            hydrationEntryDao = db.hydrationEntryDao(),
            healthMetricDao = db.healthMetricDao(),
            transactionRunner = RoomDatabaseTransactionRunner(db),
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = Instant.ofEpochMilli(1_800_000_000_000L)
            },
            zoneIdProvider = { ZoneOffset.UTC },
            ioDispatcher = dispatcher
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun importedHydration_beatsManual_isIdempotent_andRespectsDomainSelection() = runTest(dispatcher) {
        val dec19 = LocalDate.of(2026, 12, 19).toEpochDay()
        // Dado manual prévio (2.000 mL) + sono e passos que não devem ser sobrescritos
        db.hydrationEntryDao().insert(
            HydrationEntryEntity(
                dateEpochDay = dec19,
                volumeMl = 2_000,
                source = HydrationEntrySource.MANUAL_DAILY_TOTAL,
                createdAtEpochMs = 1_000L
            )
        )
        db.healthMetricDao().upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = dec19,
                    sleepDurationMinutes = 480,
                    stepsCount = 9_999,
                    hydrationMl = 2_000,
                    syncedAtEpochMs = 1_000L
                )
            )
        )

        val waterCsv = """
            com.samsung.health.water_intake,7014003,1
            start_time,amount,time_offset,datauuid
            2026-12-19 10:00:00.000,1500.0,UTC+0000,uuid-1,
            2026-12-19 10:00:00.000,1500.0,UTC+0000,uuid-2,
        """.trimIndent()

        val preview = manager.prepareFromSingleCsv(
            "com.samsung.health.water_intake.csv",
            ByteArrayInputStream(waterCsv.toByteArray())
        )
        assertEquals(1, preview.manualHydrationDaysToReplace)
        assertTrue(preview.defaultSelection.importHydration)
        assertFalse(preview.defaultSelection.importSleep)
        assertFalse(preview.defaultSelection.importSteps)

        val result1 = manager.commitImport(
            preview,
            SamsungHealthDomainSelection(importHydration = true, importSleep = false, importSteps = false)
        )
        assertEquals(1, result1.hydrationDaysImported)
        assertEquals(2, result1.hydrationEntriesImported)
        assertEquals(1, result1.manualHydrationDaysReplaced)

        // Importado (3.000 mL) vence manual (2.000 mL); sono e passos ficam intactos
        val metric = db.healthMetricDao().getByDate(dec19)!!
        assertEquals(3_000, metric.hydrationMl)
        assertEquals(480, metric.sleepDurationMinutes)
        assertEquals(9_999, metric.stepsCount)

        // Reimportar o mesmo arquivo é 100% idempotente (não dobra para 6.000 mL)
        val preview2 = manager.prepareFromSingleCsv(
            "com.samsung.health.water_intake.csv",
            ByteArrayInputStream(waterCsv.toByteArray())
        )
        manager.commitImport(preview2, preview2.defaultSelection)
        assertEquals(3_000, db.healthMetricDao().getByDate(dec19)!!.hydrationMl)
        assertEquals(
            2,
            db.hydrationEntryDao().getByDate(dec19).count {
                it.source == HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH
            }
        )
    }

    @Test
    fun sleepQualityOnly_preservesHealthConnectDurationAndUsesCorrectDefaults() = runTest(dispatcher) {
        val dec20 = LocalDate.of(2026, 12, 20).toEpochDay()
        db.healthMetricDao().upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = dec20,
                    sleepDurationMinutes = 440,
                    sleepDeepMinutes = 95,
                    syncedAtEpochMs = 1_000L
                )
            )
        )
        val sleepCsv = """
            com.samsung.shealth.sleep,7014003,1
            com.samsung.health.sleep.start_time,com.samsung.health.sleep.end_time,com.samsung.health.sleep.time_offset,com.samsung.health.sleep.datauuid,sleep_score,efficiency
            2026-12-20 00:00:00.000,2026-12-20 06:00:00.000,UTC+0000,sleep-x,81,88.0,
        """.trimIndent()

        val preview = manager.prepareFromSingleCsv(
            "com.samsung.shealth.sleep.csv",
            ByteArrayInputStream(sleepCsv.toByteArray())
        )
        // Regra única: fora do HC marcado por padrão, já no HC desmarcado por padrão
        assertFalse(preview.defaultSelection.importSleep)
        assertTrue(preview.defaultSelection.importSleepQuality)

        manager.commitImport(preview, preview.defaultSelection)
        val saved = db.healthMetricDao().getByDate(dec20)!!
        assertEquals(440, saved.sleepDurationMinutes) // preservado do HC
        assertEquals(95, saved.sleepDeepMinutes) // preservado do HC
        assertEquals(81, saved.sleepScore) // atualizado
        assertEquals(88.0, saved.sleepEfficiencyPercent!!, 0.001)
    }
}
