package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A minimal, allowlisted usage record with no domain identifiers or user-entered values. */
@Entity(
    tableName = "usage_events",
    indices = [Index(value = ["eventType", "occurredAtEpochMs"])]
)
data class UsageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String,
    val occurredAtEpochMs: Long
)
