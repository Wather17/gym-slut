package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymslut.app.data.local.entity.BodyWeightEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyWeightDao {

    @Query("SELECT * FROM body_weights ORDER BY measuredAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<BodyWeightEntity>>

    @Query("SELECT * FROM body_weights ORDER BY measuredAtEpochMs DESC, id DESC")
    suspend fun getAll(): List<BodyWeightEntity>

    @Query("SELECT * FROM body_weights WHERE id = :id")
    suspend fun getById(id: Long): BodyWeightEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM body_weights WHERE measuredAtEpochMs >= :startInclusiveEpochMs AND measuredAtEpochMs < :endExclusiveEpochMs)")
    suspend fun existsInRange(startInclusiveEpochMs: Long, endExclusiveEpochMs: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: BodyWeightEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entries: List<BodyWeightEntity>): List<Long>

    @Update
    suspend fun update(entry: BodyWeightEntity)

    @Query("DELETE FROM body_weights WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM body_weights WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Transaction
    suspend fun deleteByIdsChunked(ids: List<Long>, chunkSize: Int = 500) {
        if (ids.isEmpty()) return
        ids.chunked(chunkSize).forEach { chunk ->
            deleteByIds(chunk)
        }
    }
}
