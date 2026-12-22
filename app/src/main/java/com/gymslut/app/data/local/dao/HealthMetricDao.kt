package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthMetricDao {

    @Query("SELECT * FROM daily_health_metrics ORDER BY dateEpochDay DESC")
    fun observeAll(): Flow<List<DailyHealthMetricEntity>>

    @Query(
        "SELECT * FROM daily_health_metrics " +
            "WHERE dateEpochDay >= :startEpochDay AND dateEpochDay <= :endEpochDay " +
            "ORDER BY dateEpochDay ASC"
    )
    fun observeRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyHealthMetricEntity>>

    @Query("SELECT * FROM daily_health_metrics ORDER BY dateEpochDay DESC LIMIT 1")
    fun observeLatest(): Flow<DailyHealthMetricEntity?>

    @Query("SELECT * FROM daily_health_metrics ORDER BY dateEpochDay ASC")
    suspend fun getAll(): List<DailyHealthMetricEntity>

    @Query("SELECT * FROM daily_health_metrics WHERE dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun getByDate(dateEpochDay: Long): DailyHealthMetricEntity?

    @Query(
        "SELECT * FROM daily_health_metrics " +
            "WHERE dateEpochDay >= :startEpochDay AND dateEpochDay <= :endEpochDay " +
            "ORDER BY dateEpochDay ASC"
    )
    suspend fun getRange(startEpochDay: Long, endEpochDay: Long): List<DailyHealthMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<DailyHealthMetricEntity>)

    @Query("DELETE FROM daily_health_metrics")
    suspend fun deleteAll()
}
