package com.gymslut.app.feature.academy

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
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
    @StringRes val feedbackMessageRes: Int? = null,
    val feedbackMessageArg: String? = null,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null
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
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val appContext: android.content.Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @dagger.hilt.android.qualifiers.ApplicationContext appContext: android.content.Context,
        preferencesRepository: PreferencesRepository,
        reminderManager: ReminderManager,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        preferencesRepository = preferencesRepository,
        reminderManager = reminderManager,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() },
        appContext = appContext as android.content.Context?
    )

    private fun activeLocale(): java.util.Locale =
        if (appContext != null) {
            com.gymslut.app.core.locale.AppLocaleHelper.activeLocale(appContext)
        } else {
            com.gymslut.app.core.locale.AppLocaleHelper.PT_BR
        }

    private data class MessageState(
        val text: String? = null,
        @StringRes val resId: Int? = null,
        val arg: String? = null
    )

    private val feedbackState = MutableStateFlow(MessageState())
    private val errorState = MutableStateFlow(MessageState())

    private val academyReminderFlow: Flow<ReminderConfig?> =
        reminderManager?.observeAll()?.map { reminders ->
            reminders.firstOrNull { it.id == ReminderManager.ACADEMY_REVIEW_ID }
        } ?: flowOf(null)

    val uiState: StateFlow<AcademySettingsUiState> = combine(
        preferencesRepository.academyPreferences,
        academyReminderFlow,
        feedbackState,
        errorState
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
            feedbackMessage = feedback.text,
            feedbackMessageRes = feedback.resId,
            feedbackMessageArg = feedback.arg,
            errorMessage = error.text,
            errorMessageRes = error.resId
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
                errorState.value = MessageState()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                errorState.value = if (msg != null) {
                    MessageState(text = msg)
                } else {
                    MessageState(
                        text = "Não foi possível salvar o limite diário.", // i18n-ignore: JVM test fallback when appContext is null
                        resId = R.string.academy_settings_error_save_daily_limit
                    )
                }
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
                errorState.value = MessageState()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                errorState.value = if (msg != null) {
                    MessageState(text = msg)
                } else {
                    MessageState(
                        text = "Não foi possível salvar a retenção desejada.", // i18n-ignore: JVM test fallback when appContext is null
                        resId = R.string.academy_settings_error_save_retention
                    )
                }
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
                errorState.value = MessageState()
                val formattedTime = "%02d:%02d".format(updated.localTime.hour, updated.localTime.minute)
                feedbackState.value = if (enabled) {
                    MessageState(
                        text = "Lembrete da Gym Academy ativado para $formattedTime.",
                        resId = R.string.academy_settings_feedback_reminder_enabled,
                        arg = formattedTime
                    )
                } else {
                    MessageState(
                        text = "Lembrete da Gym Academy desativado.",
                        resId = R.string.academy_settings_feedback_reminder_disabled
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                errorState.value = if (msg != null) {
                    MessageState(text = msg)
                } else {
                    MessageState(
                        text = "Não foi possível atualizar o lembrete da Gym Academy.", // i18n-ignore: JVM test fallback when appContext is null
                        resId = R.string.academy_settings_error_update_reminder
                    )
                }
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
                errorState.value = MessageState()
                val formattedTime = "%02d:%02d".format(normalized.hour, normalized.minute)
                feedbackState.value = MessageState(
                    text = "Horário do lembrete atualizado para $formattedTime.", // i18n-ignore: JVM test fallback when appContext is null
                    resId = R.string.academy_settings_feedback_reminder_time_updated,
                    arg = formattedTime
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                errorState.value = if (msg != null) {
                    MessageState(text = msg)
                } else {
                    MessageState(
                        text = "Não foi possível atualizar o horário do lembrete.", // i18n-ignore: JVM test fallback when appContext is null
                        resId = R.string.academy_settings_error_update_reminder_time
                    )
                }
            }
        }
    }

    fun reportReminderPermissionDenied() {
        val manager = reminderManager
        viewModelScope.launch {
            if (manager != null) {
                try {
                    val existing = manager.get(ReminderManager.ACADEMY_REVIEW_ID)
                    if (existing != null && existing.enabled) {
                        manager.save(existing.copy(enabled = false, snoozedUntilEpochMs = null))
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort disable when notification permission is denied.
                }
            }
            errorState.value = MessageState()
            feedbackState.value = MessageState(
                text = "Permissão de notificação negada. Você continua podendo estudar normalmente na Gym Academy.", // i18n-ignore: JVM test fallback when appContext is null
                resId = R.string.academy_settings_feedback_permission_denied
            )
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            try {
                preferencesRepository.setAcademyDailyNewLimit(AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT)
                preferencesRepository.setAcademyDesiredRetention(AcademyPreferences.DEFAULT_DESIRED_RETENTION)
                errorState.value = MessageState()
                feedbackState.value = MessageState(
                    text = "Padrões da Gym Academy restaurados.", // i18n-ignore: JVM test fallback when appContext is null
                    resId = R.string.academy_settings_feedback_defaults_restored
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                errorState.value = if (msg != null) {
                    MessageState(text = msg)
                } else {
                    MessageState(
                        text = "Não foi possível restaurar os padrões.", // i18n-ignore: JVM test fallback when appContext is null
                        resId = R.string.academy_settings_error_reset_defaults
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        feedbackState.value = MessageState()
    }

    fun clearError() {
        errorState.value = MessageState()
    }

    private fun formatNextOccurrence(reminder: ReminderConfig): String? {
        val instant = ReminderScheduleCalculator.nextOccurrence(
            reminder = reminder,
            now = currentTimeProvider.nowInstant(),
            zone = zoneIdProvider()
        ) ?: return null
        return BodyWeightFormatters.formatEpochDateTime(
            instant.toEpochMilli(),
            zoneIdProvider(),
            locale = activeLocale()
        )
    }

    companion object {
        const val MIN_RETENTION_PERCENT: Int = 70
        const val MAX_RETENTION_PERCENT: Int = 97
    }
}
