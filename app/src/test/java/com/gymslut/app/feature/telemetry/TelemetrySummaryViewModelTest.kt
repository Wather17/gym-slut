package com.gymslut.app.feature.telemetry

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.telemetry.TelemetryFeatureGroup
import com.gymslut.app.core.telemetry.TelemetryWindow
import com.gymslut.app.core.telemetry.UsageEvent
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.time.CurrentTimeProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetrySummaryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emitsReportSwitchesWindowAndTogglesExpandedGroups() = runTest(testDispatcher) {
        val eventsFlow = MutableStateFlow(
            listOf(
                UsageEvent(UsageEventType.WORKOUT_FINISHED, Instant.parse("2027-01-10T12:00:00Z").toEpochMilli()),
                UsageEvent(UsageEventType.WORKOUT_FINISHED, Instant.parse("2026-10-01T12:00:00Z").toEpochMilli())
            )
        )
        val telemetry = object : UsageTelemetry {
            override val events: Flow<List<UsageEvent>> = eventsFlow
            override val eventCount: Flow<Int> = flowOf(eventsFlow.value.size)
            override suspend fun record(eventType: UsageEventType) = Unit
            override suspend fun getAll(): List<UsageEvent> = eventsFlow.value
            override suspend fun clearAll() {
                eventsFlow.value = emptyList()
            }
        }
        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DARK)
            override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
            override val telemetryCollectionEnabled: Flow<Boolean> = flowOf(false)
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        }
        val vm = TelemetrySummaryViewModel(
            usageTelemetry = telemetry,
            preferencesRepository = prefs,
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = Instant.parse("2027-01-20T15:00:00Z")
            },
            zoneIdProvider = { ZoneId.of("America/Sao_Paulo") }
        )

        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.collectionEnabled)
        assertEquals(1, vm.uiState.value.report?.totalEvents)

        vm.selectWindow(TelemetryWindow.ALL_TIME)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.report?.totalEvents)

        vm.toggleGroupExpanded(TelemetryFeatureGroup.ACTIVE_WORKOUT)
        advanceUntilIdle()
        assertTrue(TelemetryFeatureGroup.ACTIVE_WORKOUT in vm.uiState.value.expandedGroups)

        vm.toggleGroupExpanded(TelemetryFeatureGroup.ACTIVE_WORKOUT)
        advanceUntilIdle()
        assertFalse(TelemetryFeatureGroup.ACTIVE_WORKOUT in vm.uiState.value.expandedGroups)

        collector.cancel()
    }
}
