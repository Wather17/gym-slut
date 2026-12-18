package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val domainKey: String,
    val route: String,
    val recurrence: String,
    val anchorDateEpochDay: Long,
    val localTime: String,
    val weekdays: String = "",
    val intervalDays: Int = 1,
    val enabled: Boolean = true,
    val snoozeEnabled: Boolean = false,
    val suppressIfSatisfiedToday: Boolean = false,
    val snoozedUntilEpochMs: Long? = null,
    val lastNotifiedDateEpochDay: Long? = null
) {
    init {
        require(id.isNotBlank())
        require(domainKey.isNotBlank())
        require(intervalDays >= 1)
    }
}
