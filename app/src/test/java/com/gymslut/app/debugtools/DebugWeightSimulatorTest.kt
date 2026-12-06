package com.gymslut.app.debugtools

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.bodyweight.BodyWeightTrendCalculator
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugWeightSimulatorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: GymSlutDatabase
    private lateinit var bodyWeightRepo: RoomBodyWeightRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directExecutor = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        bodyWeightRepo = RoomBodyWeightRepository(db.bodyWeightDao())
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun eightDayScenario_reproducesReferenceTrendAndPreservesManualEntriesAcrossTimeTravelAndCleanup() =
        runTest(testDispatcher) {
            val day7Date = LocalDate.of(2026, 12, 7)
            val dateOverrideStore = DebugDateOverrideStore.inMemory { day7Date }
            val currentDateProvider = DebugCurrentDateProvider(dateOverrideStore)
            val simulatedStore = DebugSimulatedWeightStore.inMemory()
            val simulator = DebugWeightSimulator(
                bodyWeightRepository = bodyWeightRepo,
                currentDateProvider = currentDateProvider,
                simulatedWeightStore = simulatedStore,
                zoneId = ZoneOffset.UTC,
                currentTimeProvider = { LocalTime.of(8, 0) }
            )

            // 1. Pesagem manual bem anterior (fora da janela [Dia 1..Dia 8]) para não alterar a média da janela
            val manualEpoch = BodyWeightFormatters.combineDateAndTime(
                date = day7Date.minusDays(20),
                time = LocalTime.of(7, 0),
                zoneId = ZoneOffset.UTC
            )
            val manualId = bodyWeightRepo.addWeight(85.0, manualEpoch)

            // 2. Carregar cenário de 8 dias na data efetiva = Dia 7
            val anchor = simulator.loadEightDayScenario()
            assertEquals(day7Date, anchor)
            assertEquals(8, simulatedStore.getTrackedIds().size)

            // No Dia 7: 1 manual + 7 simuladas visíveis (Dia 2 tem 2 pesagens; Dia 3 ausente; Dia 8 oculto)
            val allOnDay7 = bodyWeightRepo.observeWeights().first()
            assertEquals(9, allOnDay7.size) // 1 manual + 8 registros simulados no banco
            val day7Analysis = BodyWeightTrendCalculator.calculate(
                entries = allOnDay7,
                referenceDate = currentDateProvider.today(),
                zoneId = ZoneOffset.UTC
            )
            assertEquals(8, day7Analysis.visibleEntries.size) // manual + 7 do cenário até Dia 7
            assertEquals(7, day7Analysis.dailyPoints.size) // manual + 6 dias válidos do cenário
            assertEquals(2, day7Analysis.dayEntryCounts[day7Date.minusDays(5)])
            assertNull(day7Analysis.dayEntryCounts[day7Date.minusDays(4)]) // Dia 3 ausente
            assertEquals(98.9, day7Analysis.latestDailyPoint!!.weightKg, 0.001)
            assertEquals("99,40 kg", BodyWeightFormatters.formatTrendKg(day7Analysis.latestDailyPoint!!.movingAverageKg!!))

            // 3. Avançar +1 dia no Time Travel -> Dia 8 entra com média 99,18 kg
            dateOverrideStore.shiftDays(1L)
            val day8Analysis = BodyWeightTrendCalculator.calculate(
                entries = bodyWeightRepo.observeWeights().first(),
                referenceDate = currentDateProvider.today(),
                zoneId = ZoneOffset.UTC
            )
            assertEquals(9, day8Analysis.visibleEntries.size)
            assertEquals(98.7, day8Analysis.latestDailyPoint!!.weightKg, 0.001)
            assertEquals("99,18 kg", BodyWeightFormatters.formatTrendKg(day8Analysis.latestDailyPoint!!.movingAverageKg!!))

            // 4. Recarregar cenário não duplica registros e mantém manual intacto
            dateOverrideStore.clear()
            simulator.loadEightDayScenario()
            assertEquals(9, bodyWeightRepo.observeWeights().first().size)
            assertEquals(8, simulatedStore.getTrackedIds().size)

            // 5. Excluir manualmente um registro simulado não quebra a limpeza seletiva
            val oneSimulatedId = simulatedStore.getTrackedIds().first()
            bodyWeightRepo.deleteWeight(oneSimulatedId)

            // 6. Limpar cenário simulado remove apenas simulados restantes e preserva manual
            simulator.clearSimulatedWeights()
            val remainingAfterClear = bodyWeightRepo.observeWeights().first()
            assertEquals(1, remainingAfterClear.size)
            assertEquals(manualId, remainingAfterClear.first().id)
            assertEquals(85.0, remainingAfterClear.first().weightKg, 0.001)
            assertTrue(simulatedStore.getTrackedIds().isEmpty())
            assertNull(simulatedStore.state.value.anchorDay7Date)
        }

    @Test
    fun viewModelQuickWeightValidationAndDataManagerReset_workAsExpected() = runTest(testDispatcher) {
        val dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 12, 7) }
        val currentDateProvider = DebugCurrentDateProvider(dateOverrideStore)
        val simulatedStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = bodyWeightRepo,
            currentDateProvider = currentDateProvider,
            simulatedWeightStore = simulatedStore,
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(8, 0) }
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = RoomWaistMeasurementRepository(db.waistMeasurementDao()),
            currentDateProvider = currentDateProvider,
            simulatedWaistStore = simulatedWaistStore,
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(8, 0) }
        )
        val prefs = InMemoryPrefs()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val dataManager = DebugDataManager(
            backupDao = db.backupDao(),
            preferencesRepository = prefs,
            currentDateProvider = currentDateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedStore,
            simulatedWaistStore = simulatedWaistStore,
            ioDispatcher = testDispatcher
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = DebugDiagnosticsRepository(db.backupDao(), prefs, timerManager, ioDispatcher = testDispatcher),
            debugDataManager = dataManager,
            dateOverrideStore = dateOverrideStore,
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = weightSimulator,
            waistSimulator = waistSimulator,
            restTimerSessionManager = timerManager,
            restAlertNotifier = notifier,
            preferencesRepository = prefs
        )
        advanceUntilIdle()

        // Entrada inválida exibe feedback e não grava
        viewModel.insertQuickWeight("0")
        advanceUntilIdle()
        assertEquals("O peso deve ser maior que zero.", viewModel.uiState.value.feedbackMessage)
        assertTrue(bodyWeightRepo.observeWeights().first().isEmpty())

        // Pesagem rápida válida na data simulada
        viewModel.insertQuickWeight("81,4")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.diagnostics.tableCounts.bodyWeights)
        assertEquals(1, viewModel.uiState.value.simulatedWeightState.trackedIds.size)

        // Carregar cenário substitui simulações anteriores pelos 8 registros do cenário
        viewModel.loadEightDayWeightScenario()
        advanceUntilIdle()
        assertEquals(8, viewModel.uiState.value.diagnostics.tableCounts.bodyWeights)
        assertEquals(8, viewModel.uiState.value.simulatedWeightState.trackedIds.size)

        // Factory reset também zera os IDs rastreados para evitar colisão futura
        viewModel.factoryReset()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.bodyWeights)
        assertTrue(viewModel.uiState.value.simulatedWeightState.trackedIds.isEmpty())

        // Lançar rápida + limpar apenas simulados
        viewModel.insertQuickWeight("79.5")
        advanceUntilIdle()
        viewModel.clearSimulatedWeights()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.bodyWeights)
    }

    @Test
    fun debugToolsScreen_displaysWeightSimulatorControlsAndCallbacks() {
        var quickWeightInputReceived: String? = null
        var loadCalled = false
        var clearCalled = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                DebugToolsScreenContent(
                    state = DebugToolsUiState(
                        effectiveDate = LocalDate.of(2026, 12, 7),
                        simulatedWeightState = DebugSimulatedWeightState(
                            trackedIds = listOf(1L, 2L),
                            anchorDay7Date = LocalDate.of(2026, 12, 7)
                        )
                    ),
                    onRefreshDiagnostics = {},
                    onCopyDiagnostics = {},
                    onSelectDayOfWeek = {},
                    onShiftDateDays = {},
                    onClearDateOverride = {},
                    onSelectTimerOverride = {},
                    onStartTestTimer5s = {},
                    onTriggerAlertNow = {},
                    onCancelActiveTimer = {},
                    onInsertQuickWeight = { quickWeightInputReceived = it },
                    onLoadEightDayWeightScenario = { loadCalled = true },
                    onClearSimulatedWeights = { clearCalled = true },
                    onApplyPreset = {},
                    onClearHistoryOnly = {},
                    onResetPreferences = {},
                    onFactoryReset = {},
                    onOpenUiShowcase = {},
                    onClearFeedback = {}
                )
            }
        }

        composeRule.onNodeWithText("Simulador de Peso").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2 SIMULADAS").assertIsDisplayed()
        composeRule.onNodeWithText("Lançar hoje").performScrollTo().performClick()
        assertEquals("80,0", quickWeightInputReceived)

        composeRule.onNodeWithText("Carregar cenário de 8 dias").performScrollTo().performClick()
        assertTrue(loadCalled)

        composeRule.onNodeWithText("Limpar cenário simulado").performScrollTo().assertIsEnabled().performClick()
        assertTrue(clearCalled)
    }

    @Test
    fun debugToolsScreen_disablesClearButtonWhenEmpty() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                DebugToolsScreenContent(
                    state = DebugToolsUiState(
                        effectiveDate = LocalDate.of(2026, 12, 7),
                        simulatedWeightState = DebugSimulatedWeightState()
                    ),
                    onRefreshDiagnostics = {},
                    onCopyDiagnostics = {},
                    onSelectDayOfWeek = {},
                    onShiftDateDays = {},
                    onClearDateOverride = {},
                    onSelectTimerOverride = {},
                    onStartTestTimer5s = {},
                    onTriggerAlertNow = {},
                    onCancelActiveTimer = {},
                    onInsertQuickWeight = {},
                    onLoadEightDayWeightScenario = {},
                    onClearSimulatedWeights = {},
                    onApplyPreset = {},
                    onClearHistoryOnly = {},
                    onResetPreferences = {},
                    onFactoryReset = {},
                    onOpenUiShowcase = {},
                    onClearFeedback = {}
                )
            }
        }

        composeRule.onNodeWithText("Limpar cenário simulado").performScrollTo().assertIsNotEnabled()
    }

    private class InMemoryPrefs : PreferencesRepository {
        private val theme = MutableStateFlow(ThemeMode.DARK)
        private val workout = MutableStateFlow(WorkoutPreferences())
        override val themeMode: Flow<ThemeMode> = theme
        override val workoutPreferences: Flow<WorkoutPreferences> = workout
        override suspend fun setThemeMode(mode: ThemeMode) { theme.value = mode }
        override suspend fun setKeepScreenOn(enabled: Boolean) { workout.value = workout.value.copy(keepScreenOn = enabled) }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) { workout.value = workout.value.copy(hapticFeedbackEnabled = enabled) }
        override suspend fun setAutoStartRestTimer(enabled: Boolean) { workout.value = workout.value.copy(autoStartRestTimer = enabled) }
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) { workout.value = workout.value.copy(restTimerVibrationEnabled = enabled) }
    }
}
