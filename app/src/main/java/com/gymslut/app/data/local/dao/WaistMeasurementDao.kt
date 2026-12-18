package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WaistMeasurementDao {

    @Query("SELECT * FROM waist_measurements ORDER BY measuredAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<WaistMeasurementEntity>>

    @Query("SELECT * FROM waist_measurements ORDER BY measuredAtEpochMs DESC, id DESC")
    suspend fun getAll(): List<WaistMeasurementEntity>

    @Query("SELECT * FROM waist_measurements WHERE id = :id")
    suspend fun getById(id: Long): WaistMeasurementEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM waist_measurements WHERE measuredAtEpochMs >= :startInclusiveEpochMs AND measuredAtEpochMs < :endExclusiveEpochMs)")
    suspend fun existsInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: WaistMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entries: List<WaistMeasurementEntity>): List<Long>

    @Update
    suspend fun update(entry: WaistMeasurementEntity)

    @Query("DELETE FROM waist_measurements WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM waist_measurements WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Transaction
    suspend fun deleteByIdsChunked(ids: List<Long>, chunkSize: Int = 500) {
        if (ids.isEmpty()) return
        ids.chunked(chunkSize).forEach { chunk ->
            deleteByIds(chunk)
        }
    }
}
