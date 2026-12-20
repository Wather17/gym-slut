package com.gymslut.app.data.repository

import com.gymslut.app.data.local.dao.HealthMetricDao
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de persistência local das métricas diárias de saúde (Sono, Passos e Hidratação).
 */
interface HealthMetricRepository {
    fun observeAll(): Flow<List<DailyHealthMetricEntity>>
    fun observeRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyHealthMetricEntity>>
    fun observeLatest(): Flow<DailyHealthMetricEntity?>
    suspend fun getAll(): List<DailyHealthMetricEntity>
    suspend fun getRange(startEpochDay: Long, endEpochDay: Long): List<DailyHealthMetricEntity>
    suspend fun upsertAll(items: List<DailyHealthMetricEntity>)
    suspend fun deleteAll()
}

@Singleton
class RoomHealthMetricRepository @Inject constructor(
    private val healthMetricDao: HealthMetricDao
) : HealthMetricRepository {

    override fun observeAll(): Flow<List<DailyHealthMetricEntity>> = healthMetricDao.observeAll()

    override fun observeRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<DailyHealthMetricEntity>> = healthMetricDao.observeRange(startEpochDay, endEpochDay)

    override fun observeLatest(): Flow<DailyHealthMetricEntity?> = healthMetricDao.observeLatest()

    override suspend fun getAll(): List<DailyHealthMetricEntity> = healthMetricDao.getAll()

    override suspend fun getRange(
        startEpochDay: Long,
        endEpochDay: Long
    ): List<DailyHealthMetricEntity> = healthMetricDao.getRange(startEpochDay, endEpochDay)

    override suspend fun upsertAll(items: List<DailyHealthMetricEntity>) {
        if (items.isEmpty()) return
        healthMetricDao.upsertAll(items)
    }

    override suspend fun deleteAll() {
        healthMetricDao.deleteAll()
    }
}
