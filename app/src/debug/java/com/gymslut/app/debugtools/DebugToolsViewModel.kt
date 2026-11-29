package com.gymslut.app.debugtools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DebugToolsUiState(
    val diagnostics: DebugDiagnosticsSnapshot = DebugDiagnosticsSnapshot(),
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class DebugToolsViewModel @Inject constructor(
    private val diagnosticsRepository: DebugDiagnosticsRepository,
    private val debugDataManager: DebugDataManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DebugToolsUiState(isLoading = true))
    val uiState: StateFlow<DebugToolsUiState> = _uiState.asStateFlow()

    init {
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val snapshot = diagnosticsRepository.loadSnapshot()
                _uiState.update { it.copy(diagnostics = snapshot, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        feedbackMessage = "Falha ao carregar diagnóstico: ${e.message ?: "erro"}"
                    )
                }
            }
        }
    }

    fun applyPreset(preset: DebugMockPreset) {
        runDataAction(successMessage = "Cenário \"${preset.title}\" aplicado.") {
            debugDataManager.applyPreset(preset)
        }
    }

    fun clearHistoryOnly() {
        runDataAction(successMessage = "Histórico e sessões limpos.") {
            debugDataManager.clearHistoryOnly()
        }
    }

    fun resetPreferences() {
        runDataAction(successMessage = "Preferências restauradas para o padrão.") {
            debugDataManager.resetPreferences()
        }
    }

    fun factoryReset() {
        runDataAction(successMessage = "Reset de fábrica concluído.") {
            debugDataManager.factoryReset()
        }
    }

    fun buildClipboardReport(): String = _uiState.value.diagnostics.formatAsClipboardReport()

    fun reportCopiedToClipboard() {
        _uiState.update { it.copy(feedbackMessage = "Resumo de diagnóstico copiado.") }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    private fun runDataAction(successMessage: String, block: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                block()
                val snapshot = diagnosticsRepository.loadSnapshot()
                _uiState.update {
                    it.copy(
                        diagnostics = snapshot,
                        isBusy = false,
                        feedbackMessage = successMessage
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedbackMessage = "Erro ao executar ação de debug: ${e.message ?: "erro"}"
                    )
                }
            }
        }
    }
}
