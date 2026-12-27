package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gymslut.app.data.local.entity.UsageEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageEventDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(event: UsageEventEntity)

    @Query("SELECT * FROM usage_events ORDER BY occurredAtEpochMs ASC, id ASC")
    fun observeAll(): Flow<List<UsageEventEntity>>

    @Query("SELECT * FROM usage_events ORDER BY occurredAtEpochMs ASC, id ASC")
    suspend fun getAll(): List<UsageEventEntity>

    @Query("SELECT COUNT(*) FROM usage_events")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM usage_events")
    suspend fun deleteAll()

    @Query("DELETE FROM usage_events WHERE occurredAtEpochMs < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long)
}
