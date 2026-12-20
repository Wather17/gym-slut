package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.repository.RoomHealthMetricRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthMetricRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var repo: RoomHealthMetricRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomHealthMetricRepository(db.healthMetricDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun upsertRangeLatestAndDeleteAll_workCorrectly() = runTest {
        assertNull(repo.observeLatest().first())
        repo.upsertAll(emptyList())

        val d1 = DailyHealthMetricEntity(dateEpochDay = 20_500L, sleepDurationMinutes = 400, stepsCount = 5000, hydrationMl = 1800, syncedAtEpochMs = 100L)
        val d2 = DailyHealthMetricEntity(dateEpochDay = 20_501L, sleepDurationMinutes = 460, stepsCount = 8200, hydrationMl = 2500, syncedAtEpochMs = 200L)
        val d3 = DailyHealthMetricEntity(dateEpochDay = 20_502L, sleepDurationMinutes = 430, stepsCount = 6100, hydrationMl = 2100, syncedAtEpochMs = 300L)
        repo.upsertAll(listOf(d1, d2, d3))

        assertEquals(listOf(d3, d2, d1), repo.observeAll().first())
        assertEquals(listOf(d1, d2, d3), repo.getAll())
        assertEquals(listOf(d2), repo.observeRange(20_501L, 20_501L).first())
        assertEquals(listOf(d1, d2), repo.getRange(20_500L, 20_501L))
        assertEquals(d3, repo.observeLatest().first())

        val updated = d2.copy(stepsCount = 9100, syncedAtEpochMs = 400L)
        repo.upsertAll(listOf(updated))
        assertEquals(9100, repo.getRange(20_501L, 20_501L).single().stepsCount)

        repo.deleteAll()
        assertTrue(repo.getAll().isEmpty())
    }
}
