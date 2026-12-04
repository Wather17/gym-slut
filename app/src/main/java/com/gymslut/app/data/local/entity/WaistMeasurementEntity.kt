package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "waist_measurements",
    indices = [Index(value = ["measuredAtEpochMs"])]
)
data class WaistMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val circumferenceCm: Double,
    val measuredAtEpochMs: Long
)
