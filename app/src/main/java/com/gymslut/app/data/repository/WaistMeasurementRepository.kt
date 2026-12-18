package com.gymslut.app.data.repository

import com.gymslut.app.data.local.dao.WaistMeasurementDao
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de persistência local das medições de circunferência da cintura em centímetros.
 */
interface WaistMeasurementRepository {
    fun observeMeasurements(): Flow<List<WaistMeasurementEntity>>
    suspend fun getMeasurementById(id: Long): WaistMeasurementEntity?
    suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean = false
    suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long): Long
    suspend fun addMeasurements(entries: List<WaistMeasurementEntity>): List<Long>
    suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long)
    suspend fun deleteMeasurement(id: Long)
    suspend fun deleteMeasurementsByIds(ids: List<Long>)
}

@Singleton
class RoomWaistMeasurementRepository @Inject constructor(
    private val waistMeasurementDao: WaistMeasurementDao
) : WaistMeasurementRepository {

    override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> =
        waistMeasurementDao.observeAll()

    override suspend fun getMeasurementById(id: Long): WaistMeasurementEntity? =
        waistMeasurementDao.getById(id)

    override suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean =
        waistMeasurementDao.existsInRange(startInclusiveEpochMs, endExclusiveEpochMs)

    override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long): Long {
        validateMeasurement(circumferenceCm, measuredAtEpochMs)
        return waistMeasurementDao.insert(
            WaistMeasurementEntity(
                circumferenceCm = circumferenceCm,
                measuredAtEpochMs = measuredAtEpochMs
            )
        )
    }

    override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>): List<Long> {
        if (entries.isEmpty()) return emptyList()
        entries.forEach { validateMeasurement(it.circumferenceCm, it.measuredAtEpochMs) }
        return waistMeasurementDao.insertAll(entries)
    }

    override suspend fun updateMeasurement(
        id: Long,
        circumferenceCm: Double,
        measuredAtEpochMs: Long
    ) {
        validateMeasurement(circumferenceCm, measuredAtEpochMs)
        val existing = waistMeasurementDao.getById(id)
            ?: throw IllegalArgumentException("Medida de cintura não encontrada.")
        waistMeasurementDao.update(
            existing.copy(
                circumferenceCm = circumferenceCm,
                measuredAtEpochMs = measuredAtEpochMs
            )
        )
    }

    override suspend fun deleteMeasurement(id: Long) {
        waistMeasurementDao.deleteById(id)
    }

    override suspend fun deleteMeasurementsByIds(ids: List<Long>) {
        waistMeasurementDao.deleteByIdsChunked(ids, DELETE_CHUNK_SIZE)
    }

    private fun validateMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long) {
        require(circumferenceCm.isFinite() && circumferenceCm > 0.0) {
            "Informe uma medida de cintura válida maior que zero."
        }
        require(measuredAtEpochMs >= 0L) {
            "Data e hora da medição inválidas."
        }
    }

    private companion object {
        const val DELETE_CHUNK_SIZE = 500
    }
}
