package com.gymslut.app.feature.telemetry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.telemetry.TelemetryAnalysisReport
import com.gymslut.app.core.telemetry.TelemetryFeatureGroup
import com.gymslut.app.core.telemetry.TelemetryWindow
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.telemetry.UsageTelemetryAnalytics
import com.gymslut.app.core.time.CurrentTimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.ZoneId
import javax.inject.Inject

data class TelemetrySummaryUiState(
    val isLoading: Boolean = true,
    val selectedWindow: TelemetryWindow = TelemetryWindow.DAYS_90,
    val collectionEnabled: Boolean = true,
    val expandedGroups: Set<TelemetryFeatureGroup> = emptySet(),
    val report: TelemetryAnalysisReport? = null,
    val totalStoredEvents: Int = 0
)

@HiltViewModel
class TelemetrySummaryViewModel internal constructor(
    usageTelemetry: UsageTelemetry,
    preferencesRepository: PreferencesRepository,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneIdProvider: () -> ZoneId
) : ViewModel() {

    @Inject
    constructor(
        usageTelemetry: UsageTelemetry,
        preferencesRepository: PreferencesRepository,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        usageTelemetry = usageTelemetry,
        preferencesRepository = preferencesRepository,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() }
    )

    private val selectedWindow = MutableStateFlow(TelemetryWindow.DAYS_90)
    private val expandedGroups = MutableStateFlow<Set<TelemetryFeatureGroup>>(emptySet())

    val uiState: StateFlow<TelemetrySummaryUiState> = combine(
        usageTelemetry.events,
        preferencesRepository.telemetryCollectionEnabled,
        selectedWindow,
        expandedGroups
    ) { events, collectionEnabled, window, expanded ->
        val report = UsageTelemetryAnalytics.analyze(
            events = events,
            nowInstant = currentTimeProvider.nowInstant(),
            zoneId = zoneIdProvider(),
            window = window
        )
        TelemetrySummaryUiState(
            isLoading = false,
            selectedWindow = window,
            collectionEnabled = collectionEnabled,
            expandedGroups = expanded,
            report = report,
            totalStoredEvents = events.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TelemetrySummaryUiState()
    )

    fun selectWindow(window: TelemetryWindow) {
        selectedWindow.value = window
    }

    fun toggleGroupExpanded(group: TelemetryFeatureGroup) {
        expandedGroups.update { current ->
            if (group in current) current - group else current + group
        }
    }
}
