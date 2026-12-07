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
import com.gymslut.app.feature.bodyweight.MeasurementTrendCalculator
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
class DebugWaistSimulatorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: GymSlutDatabase
    private lateinit var bodyWeightRepo: RoomBodyWeightRepository
    private lateinit var waistRepo: RoomWaistMeasurementRepository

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
        waistRepo = RoomWaistMeasurementRepository(db.waistMeasurementDao())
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
            val simulatedStore = DebugSimulatedWaistStore.inMemory()
            val simulator = DebugWaistSimulator(
                waistMeasurementRepository = waistRepo,
                currentDateProvider = currentDateProvider,
                simulatedWaistStore = simulatedStore,
                zoneId = ZoneOffset.UTC,
                currentTimeProvider = { LocalTime.of(8, 0) }
            )

            // 1. Medição manual fora da janela [Dia 1..Dia 8]
            val manualEpoch = BodyWeightFormatters.combineDateAndTime(
                date = day7Date.minusDays(20),
                time = LocalTime.of(7, 0),
                zoneId = ZoneOffset.UTC
            )
            val manualId = waistRepo.addMeasurement(96.0, manualEpoch)

            // 2. Cenário de 8 dias ancorado na data efetiva = Dia 7
            val anchor = simulator.loadEightDayScenario()
            assertEquals(day7Date, anchor)
            assertEquals(8, simulatedStore.getTrackedIds().size)

            // Dia 7 -> 93,50 cm (6 dias válidos: Dias 1, 2, 4, 5, 6, 7)
            val allOnDay7 = waistRepo.observeMeasurements().first()
            assertEquals(9, allOnDay7.size)
            val day7Analysis = MeasurementTrendCalculator.calculate(
                entries = allOnDay7,
                referenceDate = currentDateProvider.today(),
                zoneId = ZoneOffset.UTC,
                idSelector = { it.id },
                valueSelector = { it.circumferenceCm },
                measuredAtSelector = { it.measuredAtEpochMs }
            )
            assertEquals(8, day7Analysis.visibleEntries.size)
            assertEquals(7, day7Analysis.dailyPoints.size)
            assertEquals(2, day7Analysis.dayEntryCounts[day7Date.minusDays(5)])
            assertNull(day7Analysis.dayEntryCounts[day7Date.minusDays(4)]) // Dia 3 sem medição
            assertEquals(93.0, day7Analysis.latestDailyPoint!!.value, 0.001)
            assertEquals("93,50 cm", BodyWeightFormatters.formatTrendCm(day7Analysis.latestDailyPoint!!.movingAverage!!))

            // 3. Avançar +1 dia no Time Travel -> Dia 8 entra com média 93,30 cm
            dateOverrideStore.shiftDays(1L)
            val day8Analysis = MeasurementTrendCalculator.calculate(
                entries = waistRepo.observeMeasurements().first(),
                referenceDate = currentDateProvider.today(),
                zoneId = ZoneOffset.UTC,
                idSelector = { it.id },
                valueSelector = { it.circumferenceCm },
                measuredAtSelector = { it.measuredAtEpochMs }
            )
            assertEquals(9, day8Analysis.visibleEntries.size)
            assertEquals(92.8, day8Analysis.latestDailyPoint!!.value, 0.001)
            assertEquals("93,30 cm", BodyWeightFormatters.formatTrendCm(day8Analysis.latestDailyPoint!!.movingAverage!!))

            // 4. Recarregar cenário é idempotente e mantém registro manual intacto
            dateOverrideStore.clear()
            simulator.loadEightDayScenario()
            assertEquals(9, waistRepo.observeMeasurements().first().size)
            assertEquals(8, simulatedStore.getTrackedIds().size)

            // 5. Excluir manualmente um registro simulado não quebra limpeza seletiva
            waistRepo.deleteMeasurement(simulatedStore.getTrackedIds().first())

            // 6. Limpar simulados preserva registro manual
            simulator.clearSimulatedWaistMeasurements()
            val remaining = waistRepo.observeMeasurements().first()
            assertEquals(1, remaining.size)
            assertEquals(manualId, remaining.first().id)
            assertEquals(96.0, remaining.first().circumferenceCm, 0.001)
            assertTrue(simulatedStore.getTrackedIds().isEmpty())
            assertNull(simulatedStore.state.value.anchorDay7Date)
        }

    @Test
    fun viewModelQuickWaistValidationAndDataManagerReset_workAsExpected() = runTest(testDispatcher) {
        val dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 12, 7) }
        val currentDateProvider = DebugCurrentDateProvider(dateOverrideStore)
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = bodyWeightRepo,
            currentDateProvider = currentDateProvider,
            simulatedWeightStore = simulatedWeightStore,
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(8, 0) }
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = waistRepo,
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
            simulatedWeightStore = simulatedWeightStore,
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

        viewModel.insertQuickWaist("0")
        advanceUntilIdle()
        assertEquals("A medida da cintura deve ser maior que zero.", viewModel.uiState.value.feedbackMessage)
        assertTrue(waistRepo.observeMeasurements().first().isEmpty())

        viewModel.insertQuickWaist("93,2")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.diagnostics.tableCounts.waistMeasurements)
        assertEquals(1, viewModel.uiState.value.simulatedWaistState.trackedIds.size)

        viewModel.loadEightDayWaistScenario()
        advanceUntilIdle()
        assertEquals(8, viewModel.uiState.value.diagnostics.tableCounts.waistMeasurements)
        assertEquals(8, viewModel.uiState.value.simulatedWaistState.trackedIds.size)

        viewModel.factoryReset()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.waistMeasurements)
        assertTrue(viewModel.uiState.value.simulatedWaistState.trackedIds.isEmpty())

        viewModel.insertQuickWaist("92.9")
        advanceUntilIdle()
        viewModel.clearSimulatedWaistMeasurements()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.waistMeasurements)
    }

    @Test
    fun debugToolsScreen_displaysWaistSimulatorControlsAndCallbacks() {
        var quickWaistReceived: String? = null
        var loadCalled = false
        var clearCalled = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                DebugToolsScreenContent(
                    state = DebugToolsUiState(
                        effectiveDate = LocalDate.of(2026, 12, 7),
                        simulatedWaistState = DebugSimulatedSeriesState(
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
                    onInsertQuickWeight = {},
                    onLoadEightDayWeightScenario = {},
                    onClearSimulatedWeights = {},
                    onInsertQuickWaist = { quickWaistReceived = it },
                    onLoadEightDayWaistScenario = { loadCalled = true },
                    onClearSimulatedWaistMeasurements = { clearCalled = true },
                    onApplyPreset = {},
                    onClearHistoryOnly = {},
                    onResetPreferences = {},
                    onFactoryReset = {},
                    onOpenUiShowcase = {},
                    onClearFeedback = {}
                )
            }
        }

        composeRule.onNodeWithText("Simulador de Cintura").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2 CINTURAS").assertIsDisplayed()
        composeRule.onNodeWithText("Lançar cintura hoje").performScrollTo().performClick()
        assertEquals("93,0", quickWaistReceived)

        composeRule.onNodeWithText("Carregar cenário de cintura (8 dias)").performScrollTo().performClick()
        assertTrue(loadCalled)

        composeRule.onNodeWithText("Limpar cintura simulada").performScrollTo().assertIsEnabled().performClick()
        assertTrue(clearCalled)
    }

    @Test
    fun debugToolsScreen_disablesClearWaistButtonWhenEmpty() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                DebugToolsScreenContent(
                    state = DebugToolsUiState(
                        effectiveDate = LocalDate.of(2026, 12, 7),
                        simulatedWaistState = DebugSimulatedSeriesState()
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

        composeRule.onNodeWithText("Limpar cintura simulada").performScrollTo().assertIsNotEnabled()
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
