package com.gymslut.app.data.repository

import com.gymslut.app.data.local.dao.BodyWeightDao
import com.gymslut.app.data.local.entity.BodyWeightEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de persistência local das medições de peso corporal.
 */
interface BodyWeightRepository {
    fun observeWeights(): Flow<List<BodyWeightEntity>>
    suspend fun getWeightById(id: Long): BodyWeightEntity?
    suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean = false
    suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long
    suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long>
    suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long)
    suspend fun deleteWeight(id: Long)
    suspend fun deleteWeightsByIds(ids: List<Long>)
}

@Singleton
class RoomBodyWeightRepository @Inject constructor(
    private val bodyWeightDao: BodyWeightDao
) : BodyWeightRepository {

    override fun observeWeights(): Flow<List<BodyWeightEntity>> = bodyWeightDao.observeAll()

    override suspend fun getWeightById(id: Long): BodyWeightEntity? = bodyWeightDao.getById(id)
    override suspend fun hasMeasurementInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean =
        bodyWeightDao.existsInRange(startInclusiveEpochMs, endExclusiveEpochMs)

    override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long {
        validateMeasurement(weightKg, measuredAtEpochMs)
        return bodyWeightDao.insert(
            BodyWeightEntity(
                weightKg = weightKg,
                measuredAtEpochMs = measuredAtEpochMs
            )
        )
    }

    override suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long> {
        if (entries.isEmpty()) return emptyList()
        entries.forEach { validateMeasurement(it.weightKg, it.measuredAtEpochMs) }
        return bodyWeightDao.insertAll(entries)
    }

    override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) {
        validateMeasurement(weightKg, measuredAtEpochMs)
        val existing = bodyWeightDao.getById(id)
            ?: throw IllegalArgumentException("Pesagem não encontrada.")
        bodyWeightDao.update(
            existing.copy(
                weightKg = weightKg,
                measuredAtEpochMs = measuredAtEpochMs
            )
        )
    }

    override suspend fun deleteWeight(id: Long) {
        bodyWeightDao.deleteById(id)
    }

    override suspend fun deleteWeightsByIds(ids: List<Long>) {
        bodyWeightDao.deleteByIdsChunked(ids, DELETE_CHUNK_SIZE)
    }

    private fun validateMeasurement(weightKg: Double, measuredAtEpochMs: Long) {
        require(weightKg.isFinite() && weightKg > 0.0) {
            "Informe um peso válido maior que zero."
        }
        require(measuredAtEpochMs >= 0L) {
            "Data e hora da pesagem inválidas."
        }
    }

    private companion object {
        const val DELETE_CHUNK_SIZE = 500
    }
}
