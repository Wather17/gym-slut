package com.gymslut.app.data.repository

import com.gymslut.app.core.health.HydrationAggregationResolver
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.HealthMetricDao
import com.gymslut.app.data.local.dao.HydrationEntryDao
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface HydrationEntryRepository {
    fun observeAll(): Flow<List<HydrationEntryEntity>>
    fun observeByDate(dateEpochDay: Long): Flow<List<HydrationEntryEntity>>
    suspend fun getAll(): List<HydrationEntryEntity>
    suspend fun getByDate(dateEpochDay: Long): List<HydrationEntryEntity>
    suspend fun getByDates(dates: List<Long>): List<HydrationEntryEntity>
    suspend fun addManualLog(
        dateEpochDay: Long,
        volumeMl: Int,
        recordedAtEpochMs: Long?,
        createdAtEpochMs: Long
    ): Long

    suspend fun setManualDailyTotal(
        dateEpochDay: Long,
        volumeMl: Int,
        createdAtEpochMs: Long
    ): Long

    suspend fun deleteManualEntry(entryId: Long, nowEpochMs: Long): Boolean
    suspend fun recalculateDayMetric(
        dateEpochDay: Long,
        nowEpochMs: Long,
        fallbackHealthConnectMl: Int? = null
    )

    suspend fun upsertAll(entries: List<HydrationEntryEntity>)
    suspend fun deleteAll()
}

@Singleton
class RoomHydrationEntryRepository @Inject constructor(
    private val hydrationEntryDao: HydrationEntryDao,
    private val healthMetricDao: HealthMetricDao,
    private val transactionRunner: DatabaseTransactionRunner
) : HydrationEntryRepository {

    override fun observeAll(): Flow<List<HydrationEntryEntity>> =
        hydrationEntryDao.observeAll()

    override fun observeByDate(dateEpochDay: Long): Flow<List<HydrationEntryEntity>> =
        hydrationEntryDao.observeByDate(dateEpochDay)

    override suspend fun getAll(): List<HydrationEntryEntity> =
        hydrationEntryDao.getAll()

    override suspend fun getByDate(dateEpochDay: Long): List<HydrationEntryEntity> =
        hydrationEntryDao.getByDate(dateEpochDay)

    override suspend fun getByDates(dates: List<Long>): List<HydrationEntryEntity> =
        dates.distinct().chunked(500).flatMap { hydrationEntryDao.getByDates(it) }

    override suspend fun addManualLog(
        dateEpochDay: Long,
        volumeMl: Int,
        recordedAtEpochMs: Long?,
        createdAtEpochMs: Long
    ): Long {
        require(volumeMl in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML) {
            "Volume inválido: $volumeMl mL (esperado ${HydrationEntrySource.MIN_VOLUME_ML}..${HydrationEntrySource.MAX_VOLUME_ML})."
        }
        return transactionRunner.runInTransaction {
            val id = hydrationEntryDao.insert(
                HydrationEntryEntity(
                    dateEpochDay = dateEpochDay,
                    volumeMl = volumeMl,
                    recordedAtEpochMs = recordedAtEpochMs,
                    source = HydrationEntrySource.MANUAL_LOG,
                    externalId = null,
                    createdAtEpochMs = createdAtEpochMs
                )
            )
            recalculateDayMetricInternal(dateEpochDay, createdAtEpochMs, fallbackHealthConnectMl = null)
            id
        }
    }

    override suspend fun setManualDailyTotal(
        dateEpochDay: Long,
        volumeMl: Int,
        createdAtEpochMs: Long
    ): Long {
        require(volumeMl in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML) {
            "Volume inválido: $volumeMl mL (esperado ${HydrationEntrySource.MIN_VOLUME_ML}..${HydrationEntrySource.MAX_VOLUME_ML})."
        }
        return transactionRunner.runInTransaction {
            hydrationEntryDao.deleteByDateAndSource(dateEpochDay, HydrationEntrySource.MANUAL_DAILY_TOTAL)
            val id = hydrationEntryDao.insert(
                HydrationEntryEntity(
                    dateEpochDay = dateEpochDay,
                    volumeMl = volumeMl,
                    recordedAtEpochMs = null,
                    source = HydrationEntrySource.MANUAL_DAILY_TOTAL,
                    externalId = null,
                    createdAtEpochMs = createdAtEpochMs
                )
            )
            recalculateDayMetricInternal(dateEpochDay, createdAtEpochMs, fallbackHealthConnectMl = null)
            id
        }
    }

    override suspend fun deleteManualEntry(entryId: Long, nowEpochMs: Long): Boolean =
        transactionRunner.runInTransaction {
            val existing = hydrationEntryDao.getById(entryId) ?: return@runInTransaction false
            if (!existing.source.isManual) return@runInTransaction false
            hydrationEntryDao.deleteById(entryId)
            recalculateDayMetricInternal(existing.dateEpochDay, nowEpochMs, fallbackHealthConnectMl = null)
            true
        }

    override suspend fun recalculateDayMetric(
        dateEpochDay: Long,
        nowEpochMs: Long,
        fallbackHealthConnectMl: Int?
    ) {
        transactionRunner.runInTransaction {
            recalculateDayMetricInternal(dateEpochDay, nowEpochMs, fallbackHealthConnectMl)
        }
    }

    override suspend fun upsertAll(entries: List<HydrationEntryEntity>) {
        if (entries.isEmpty()) return
        hydrationEntryDao.upsertAll(entries)
    }

    override suspend fun deleteAll() {
        hydrationEntryDao.deleteAll()
    }

    private suspend fun recalculateDayMetricInternal(
        dateEpochDay: Long,
        nowEpochMs: Long,
        fallbackHealthConnectMl: Int?
    ) {
        val entries = hydrationEntryDao.getByDate(dateEpochDay)
        val resolved = HydrationAggregationResolver.resolve(entries, fallbackHealthConnectMl)
        val current = healthMetricDao.getByDate(dateEpochDay)
        val updated = if (current != null) {
            current.copy(
                hydrationMl = resolved.volumeMl,
                syncedAtEpochMs = maxOf(current.syncedAtEpochMs, nowEpochMs)
            )
        } else {
            DailyHealthMetricEntity(
                dateEpochDay = dateEpochDay,
                hydrationMl = resolved.volumeMl,
                syncedAtEpochMs = nowEpochMs
            )
        }
        if (current != null || resolved.volumeMl != null) {
            healthMetricDao.upsertAll(listOf(updated))
        }
    }
}
