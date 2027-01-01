package com.gymslut.app.data.repository

import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.data.local.dao.ReminderDao
import com.gymslut.app.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

interface ReminderRepository {
    fun observeAll(): Flow<List<ReminderConfig>>
    suspend fun get(id: String): ReminderConfig?
    suspend fun getEnabled(): List<ReminderConfig>
    suspend fun upsert(reminder: ReminderConfig)
    suspend fun delete(id: String)
}

@Singleton
class RoomReminderRepository @Inject constructor(
    private val dao: ReminderDao
) : ReminderRepository {
    override fun observeAll() = dao.observeAll().map { reminders -> reminders.map(ReminderEntity::toConfig) }
    override suspend fun get(id: String) = dao.getById(id)?.toConfig()
    override suspend fun getEnabled() = dao.getEnabled().map(ReminderEntity::toConfig)
    override suspend fun upsert(reminder: ReminderConfig) = dao.upsert(reminder.toEntity())
    override suspend fun delete(id: String) = dao.delete(id)
}

internal fun ReminderEntity.toConfig() = ReminderConfig(
    id = id, title = title, message = message, domainKey = domainKey, route = route,
    recurrence = runCatching { ReminderRecurrence.valueOf(recurrence) }
        .getOrDefault(ReminderRecurrence.DAILY),
    anchorDate = LocalDate.ofEpochDay(anchorDateEpochDay),
    localTime = runCatching { LocalTime.parse(localTime) }.getOrDefault(LocalTime.of(9, 0)),
    weekdays = weekdays.split(',').mapNotNull(String::toIntOrNull).toSet(),
    intervalDays = intervalDays, enabled = enabled, snoozeEnabled = snoozeEnabled,
    suppressIfSatisfiedToday = suppressIfSatisfiedToday,
    snoozedUntilEpochMs = snoozedUntilEpochMs,
    lastNotifiedDate = lastNotifiedDateEpochDay?.let(LocalDate::ofEpochDay)
)

private fun ReminderConfig.toEntity() = ReminderEntity(
    id = id, title = title, message = message, domainKey = domainKey, route = route,
    recurrence = recurrence.name, anchorDateEpochDay = anchorDate.toEpochDay(),
    localTime = localTime.toString(), weekdays = weekdays.sorted().joinToString(","),
    intervalDays = intervalDays, enabled = enabled, snoozeEnabled = snoozeEnabled,
    suppressIfSatisfiedToday = suppressIfSatisfiedToday,
    snoozedUntilEpochMs = snoozedUntilEpochMs,
    lastNotifiedDateEpochDay = lastNotifiedDate?.toEpochDay()
)
