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
    val feedbackMessage: String? = null
)

@HiltViewModel
class DebugToolsViewModel @Inject constructor(
    private val diagnosticsRepository: DebugDiagnosticsRepository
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

    fun buildClipboardReport(): String = _uiState.value.diagnostics.formatAsClipboardReport()

    fun reportCopiedToClipboard() {
        _uiState.update { it.copy(feedbackMessage = "Resumo de diagnóstico copiado.") }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
