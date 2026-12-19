package com.gymslut.app.feature.academy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

data class AcademySettingsUiState(
    val dailyNewLimit: Int = AcademyPreferences.DEFAULT_DAILY_NEW_LIMIT,
    val desiredRetentionPercent: Int = (AcademyPreferences.DEFAULT_DESIRED_RETENTION * 100.0).roundToInt(),
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val desiredRetention: Double
        get() = desiredRetentionPercent / 100.0
}

@HiltViewModel
class AcademySettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AcademySettingsUiState> = combine(
        preferencesRepository.academyPreferences,
        feedbackMessage,
        errorMessage
    ) { prefs, feedback, error ->
        AcademySettingsUiState(
            dailyNewLimit = prefs.dailyNewLimit,
            desiredRetentionPercent = (prefs.desiredRetention * 100.0).roundToInt()
                .coerceIn(MIN_RETENTION_PERCENT, MAX_RETENTION_PERCENT),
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

    companion object {
        const val MIN_RETENTION_PERCENT: Int = 70
        const val MAX_RETENTION_PERCENT: Int = 97
    }
}
