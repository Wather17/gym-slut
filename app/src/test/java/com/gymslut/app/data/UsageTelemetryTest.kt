package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.preferences.DataStorePreferencesRepository
import com.gymslut.app.core.telemetry.RoomUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.UsageEventEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UsageTelemetryTest {

    @Test
    fun recordPersistsOnlyAllowlistedEventsWhenCollectionIsEnabled() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val preferences = DataStorePreferencesRepository(context)
            preferences.resetToDefaults()
            val instants = ArrayDeque(listOf(Instant.ofEpochMilli(200L), Instant.ofEpochMilli(100L)))
            val telemetry = RoomUsageTelemetry(
                usageEventDao = db.usageEventDao(),
                preferencesRepository = preferences,
                currentTimeProvider = object : CurrentTimeProvider {
                    override fun nowInstant(): Instant = instants.removeFirst()
                }
            )

            telemetry.record(UsageEventType.SCREEN_TODAY_OPENED)
            telemetry.record(UsageEventType.WORKOUT_FINISHED)
            preferences.setTelemetryCollectionEnabled(false)
            telemetry.record(UsageEventType.SCREEN_SETTINGS_OPENED)

            assertEquals(
                listOf(
                    UsageEventType.WORKOUT_FINISHED,
                    UsageEventType.SCREEN_TODAY_OPENED
                ),
                telemetry.getAll().map { it.eventType }
            )
            assertEquals(listOf(100L, 200L), telemetry.getAll().map { it.occurredAtEpochMs })
            assertEquals(2, db.usageEventDao().getAll().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun unknownStoredEventKeysAreIgnoredWhenRead() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val preferences = DataStorePreferencesRepository(context)
            preferences.resetToDefaults()
            db.usageEventDao().insert(
                UsageEventEntity(eventType = "not.allowlisted", occurredAtEpochMs = 100L)
            )
            val telemetry = RoomUsageTelemetry(
                usageEventDao = db.usageEventDao(),
                preferencesRepository = preferences,
                currentTimeProvider = object : CurrentTimeProvider {
                    override fun nowInstant(): Instant = Instant.ofEpochMilli(200L)
                }
            )

            assertEquals(emptyList<com.gymslut.app.core.telemetry.UsageEvent>(), telemetry.getAll())
        } finally {
            db.close()
        }
    }

    @Test
    fun eventCountClearAllAndDeleteOlderThanManageStoredEvents() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val preferences = DataStorePreferencesRepository(context)
            preferences.resetToDefaults()
            val instants = ArrayDeque(
                listOf(Instant.ofEpochMilli(100L), Instant.ofEpochMilli(500L), Instant.ofEpochMilli(1_000L))
            )
            val telemetry = RoomUsageTelemetry(
                usageEventDao = db.usageEventDao(),
                preferencesRepository = preferences,
                currentTimeProvider = object : CurrentTimeProvider {
                    override fun nowInstant(): Instant = instants.removeFirst()
                }
            )

            assertEquals(0, telemetry.eventCount.first())
            telemetry.record(UsageEventType.SCREEN_TODAY_OPENED)
            telemetry.record(UsageEventType.WORKOUT_FINISHED)
            telemetry.record(UsageEventType.SCREEN_SETTINGS_OPENED)
            assertEquals(3, telemetry.eventCount.first())

            db.usageEventDao().deleteOlderThan(500L)
            assertEquals(2, telemetry.eventCount.first())
            assertEquals(listOf(500L, 1_000L), telemetry.getAll().map { it.occurredAtEpochMs })

            telemetry.clearAll()
            assertEquals(0, telemetry.eventCount.first())
            assertEquals(emptyList<com.gymslut.app.core.telemetry.UsageEvent>(), telemetry.getAll())
        } finally {
            db.close()
        }
    }
}
