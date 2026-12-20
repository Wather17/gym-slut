package com.gymslut.app.feature.academy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.ReminderScheduleCalculator
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.time.SystemCurrentDateProvider
import com.gymslut.app.core.time.SystemCurrentTimeProvider
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlin.math.roundToInt

data class AcademySettingsUiState(
    val dailyNewLimit: Int = AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT,
    val desiredRetentionPercent: Int = (AcademyPreferences.DEFAULT_DESIRED_RETENTION * 100.0).roundToInt(),
    val reminderEnabled: Boolean = false,
    val reminderTime: LocalTime = ReminderManager.DEFAULT_ACADEMY_REMINDER_TIME,
    val reminderNextOccurrenceLabel: String? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val desiredRetention: Double
        get() = desiredRetentionPercent / 100.0
}

@HiltViewModel
class AcademySettingsViewModel internal constructor(
    private val preferencesRepository: PreferencesRepository,
    private val reminderManager: ReminderManager? = null,
    private val currentDateProvider: CurrentDateProvider = SystemCurrentDateProvider(),
    private val currentTimeProvider: CurrentTimeProvider = SystemCurrentTimeProvider(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) : ViewModel() {

    @Inject
    constructor(
        preferencesRepository: PreferencesRepository,
        reminderManager: ReminderManager,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        preferencesRepository = preferencesRepository,
        reminderManager = reminderManager,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() }
    )

    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val academyReminderFlow: Flow<ReminderConfig?> =
        reminderManager?.observeAll()?.map { reminders ->
            reminders.firstOrNull { it.id == ReminderManager.ACADEMY_REVIEW_ID }
        } ?: flowOf(null)

    val uiState: StateFlow<AcademySettingsUiState> = combine(
        preferencesRepository.academyPreferences,
        academyReminderFlow,
        feedbackMessage,
        errorMessage
    ) { prefs, reminder, feedback, error ->
        val reminderEnabled = reminder?.enabled == true
        val reminderTime = reminder?.localTime ?: ReminderManager.DEFAULT_ACADEMY_REMINDER_TIME
        val nextOccurrenceLabel = reminder?.takeIf { it.enabled }?.let(::formatNextOccurrence)
        AcademySettingsUiState(
            dailyNewLimit = prefs.dailyNewLimit,
            desiredRetentionPercent = (prefs.desiredRetention * 100.0).roundToInt()
                .coerceIn(MIN_RETENTION_PERCENT, MAX_RETENTION_PERCENT),
            reminderEnabled = reminderEnabled,
            reminderTime = reminderTime,
            reminderNextOccurrenceLabel = nextOccurrenceLabel,
            feedbackMessage = feedback,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AcademySettingsUiState()
    )

    fun setDailyNewLimit(limit: Int) {
        val clamped = limit.coerceIn(
            AcademyPreferences.MIN_DAILY_NEW_LIMIT,
            AcademyPreferences.MAX_DAILY_NEW_LIMIT
        )
        viewModelScope.launch {
            try {
                preferencesRepository.setAcademyDailyNewLimit(clamped)
                errorMessage.value = null
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Não foi possível salvar o limite diário."
            }
        }
    }

    fun stepDailyNewLimit(delta: Int) {
        setDailyNewLimit(uiState.value.dailyNewLimit + delta)
    }

    fun setDesiredRetentionPercent(percent: Int) {
        val clamped = percent.coerceIn(MIN_RETENTION_PERCENT, MAX_RETENTION_PERCENT)
        viewModelScope.launch {
            try {
                preferencesRepository.setAcademyDesiredRetention(clamped / 100.0)
                errorMessage.value = null
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Não foi possível salvar a retenção desejada."
            }
        }
    }

    fun stepDesiredRetentionPercent(delta: Int) {
        setDesiredRetentionPercent(uiState.value.desiredRetentionPercent + delta)
    }

    fun setReminderEnabled(enabled: Boolean) {
        val manager = reminderManager ?: return
        viewModelScope.launch {
            try {
                val today = currentDateProvider.today()
                val existing = manager.get(ReminderManager.ACADEMY_REVIEW_ID)
                val updated = if (existing == null) {
                    ReminderManager.defaultAcademyReminder(
                        anchorDate = today,
                        localTime = uiState.value.reminderTime,
                        enabled = enabled
                    )
                } else {
                    existing.copy(
                        enabled = enabled,
                        anchorDate = if (enabled && existing.anchorDate.isAfter(today)) today else existing.anchorDate,
                        snoozedUntilEpochMs = if (enabled) existing.snoozedUntilEpochMs else null
                    )
                }
                manager.save(updated)
                errorMessage.value = null
                feedbackMessage.value = if (enabled) {
                    "Lembrete da Gym Academy ativado para %02d:%02d."
                        .format(updated.localTime.hour, updated.localTime.minute)
                } else {
                    "Lembrete da Gym Academy desativado."
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Não foi possível atualizar o lembrete da Gym Academy."
            }
        }
    }

    fun setReminderTime(time: LocalTime) {
        val manager = reminderManager ?: return
        val normalized = time.withSecond(0).withNano(0)
        viewModelScope.launch {
            try {
                val today = currentDateProvider.today()
                val existing = manager.get(ReminderManager.ACADEMY_REVIEW_ID)
                val updated = if (existing == null) {
                    ReminderManager.defaultAcademyReminder(
                        anchorDate = today,
                        localTime = normalized,
                        enabled = uiState.value.reminderEnabled
                    )
                } else {
                    existing.copy(
                        localTime = normalized,
                        snoozedUntilEpochMs = null
                    )
                }
                manager.save(updated)
                errorMessage.value = null
                feedbackMessage.value = "Horário do lembrete atualizado para %02d:%02d."
                    .format(normalized.hour, normalized.minute)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Não foi possível atualizar o horário do lembrete."
            }
        }
    }

    fun reportReminderPermissionDenied() {
        val manager = reminderManager
        viewModelScope.launch {
            if (manager != null) {
                runCatching {
                    val existing = manager.get(ReminderManager.ACADEMY_REVIEW_ID)
                    if (existing != null && existing.enabled) {
                        manager.save(existing.copy(enabled = false, snoozedUntilEpochMs = null))
                    }
                }
            }
            errorMessage.value = null
            feedbackMessage.value = "Permissão de notificação negada. Você continua podendo estudar normalmente na Gym Academy."
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            try {
                preferencesRepository.setAcademyDailyNewLimit(AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT)
                preferencesRepository.setAcademyDesiredRetention(AcademyPreferences.DEFAULT_DESIRED_RETENTION)
                errorMessage.value = null
                feedbackMessage.value = "Padrões da Gym Academy restaurados."
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Não foi possível restaurar os padrões."
            }
        }
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    fun clearError() {
        errorMessage.value = null
    }

    private fun formatNextOccurrence(reminder: ReminderConfig): String? {
        val instant = ReminderScheduleCalculator.nextOccurrence(
            reminder = reminder,
            now = currentTimeProvider.nowInstant(),
            zone = zoneIdProvider()
        ) ?: return null
        return BodyWeightFormatters.formatEpochDateTime(instant.toEpochMilli(), zoneIdProvider())
    }

    companion object {
        const val MIN_RETENTION_PERCENT: Int = 70
        const val MAX_RETENTION_PERCENT: Int = 97
    }
}
