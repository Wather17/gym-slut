package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import kotlinx.coroutines.flow.Flow

@Dao
interface HydrationEntryDao {

    @Query("SELECT * FROM hydration_entries ORDER BY dateEpochDay DESC, COALESCE(recordedAtEpochMs, createdAtEpochMs) DESC, id DESC")
    fun observeAll(): Flow<List<HydrationEntryEntity>>

    @Query(
        "SELECT * FROM hydration_entries " +
            "WHERE dateEpochDay = :dateEpochDay " +
            "ORDER BY COALESCE(recordedAtEpochMs, createdAtEpochMs) DESC, id DESC"
    )
    fun observeByDate(dateEpochDay: Long): Flow<List<HydrationEntryEntity>>

    @Query("SELECT * FROM hydration_entries ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getAll(): List<HydrationEntryEntity>

    @Query("SELECT * FROM hydration_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): HydrationEntryEntity?

    @Query("SELECT * FROM hydration_entries WHERE dateEpochDay = :dateEpochDay ORDER BY createdAtEpochMs ASC, id ASC")
    suspend fun getByDate(dateEpochDay: Long): List<HydrationEntryEntity>

    @Query("SELECT * FROM hydration_entries WHERE dateEpochDay IN (:dates) ORDER BY dateEpochDay ASC, id ASC")
    suspend fun getByDates(dates: List<Long>): List<HydrationEntryEntity>

    @Query("SELECT * FROM hydration_entries WHERE externalId IN (:externalIds)")
    suspend fun getByExternalIds(externalIds: List<String>): List<HydrationEntryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: HydrationEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<HydrationEntryEntity>)

    @Query("DELETE FROM hydration_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM hydration_entries WHERE dateEpochDay = :dateEpochDay AND source = :source")
    suspend fun deleteByDateAndSource(dateEpochDay: Long, source: HydrationEntrySource)

    @Query("DELETE FROM hydration_entries")
    suspend fun deleteAll()
}
