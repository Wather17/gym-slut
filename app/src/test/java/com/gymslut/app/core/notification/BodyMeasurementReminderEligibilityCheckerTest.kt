package com.gymslut.app.core.notification

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BodyMeasurementReminderEligibilityCheckerTest {
    @Test
    fun weightCheckerUsesLocalCivilDayAndOnlyItsOwnMeasurementStore() = runBlocking {
        var queriedRange: LongRange? = null
        val repo = object : BodyWeightRepository by EmptyBodyWeightRepository {
            override suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean {
                queriedRange = startInclusiveEpochMs until endExclusiveEpochMs
                return true
            }
        }
        val date = LocalDate.of(2026, 12, 18)
        val checker = BodyWeightReminderEligibilityChecker(repo)
        assertFalse(checker.isEligibleToNotify(config(ReminderManager.BODY_WEIGHT_ID), date))
        val zone = ZoneId.systemDefault()
        assertEquals(
            date.atStartOfDay(zone).toInstant().toEpochMilli() until
                date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            queriedRange
        )
    }

    @Test
    fun waistCheckerDoesNotSuppressForWeightReminderOrWhenSuppressionIsOff() = runBlocking {
        var hasWaistMeasurement = false
        val repo = object : WaistMeasurementRepository by EmptyWaistMeasurementRepository {
            override suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long) =
                hasWaistMeasurement
        }
        val checker = WaistReminderEligibilityChecker(repo)
        val date = LocalDate.of(2026, 12, 18)
        assertTrue(checker.isEligibleToNotify(config(ReminderManager.WAIST_MEASUREMENT_ID), date))
        hasWaistMeasurement = true
        assertFalse(checker.isEligibleToNotify(config(ReminderManager.WAIST_MEASUREMENT_ID), date))
        assertTrue(checker.isEligibleToNotify(config(ReminderManager.WAIST_MEASUREMENT_ID).copy(suppressIfSatisfiedToday = false), date))
    }

    private fun config(id: String) = ReminderConfig(
        id = id,
        title = "test",
        message = "test",
        domainKey = id,
        route = "body_weight/WEIGHT",
        recurrence = ReminderRecurrence.DAILY,
        anchorDate = LocalDate.of(2026, 1, 1),
        localTime = java.time.LocalTime.NOON,
        suppressIfSatisfiedToday = true
    )

    private object EmptyBodyWeightRepository : BodyWeightRepository {
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = emptyFlow()
        override suspend fun getWeightById(id: Long): BodyWeightEntity? = null
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>) = emptyList<Long>()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private object EmptyWaistMeasurementRepository : WaistMeasurementRepository {
        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = emptyFlow()
        override suspend fun getMeasurementById(id: Long): WaistMeasurementEntity? = null
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>) = emptyList<Long>()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }
}
