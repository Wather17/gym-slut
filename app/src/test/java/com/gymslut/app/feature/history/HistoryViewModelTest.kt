package com.gymslut.app.feature.history

import androidx.lifecycle.SavedStateHandle
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var sessionRepo: FakeHistorySessionRepository
    private lateinit var catalogRepo: FakeHistoryCatalogRepository
    private lateinit var bodyWeightRepo: FakeHistoryBodyWeightRepository
    private lateinit var waistRepo: FakeHistoryWaistMeasurementRepository
    private var fixedDate: LocalDate = LocalDate.of(2026, 12, 4)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        sessionRepo = FakeHistorySessionRepository()
        catalogRepo = FakeHistoryCatalogRepository()
        bodyWeightRepo = FakeHistoryBodyWeightRepository()
        waistRepo = FakeHistoryWaistMeasurementRepository()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun formatters_calculateDurationWeightAndEpochCorrectly() {
        assertEquals("45 min", HistoryFormatters.formatDuration(0L, 45 * 60_000L))
        assertEquals("1h 15min", HistoryFormatters.formatDuration(0L, 75 * 60_000L))
        assertEquals("< 1 min", HistoryFormatters.formatDuration(0L, 15_000L))
        assertEquals("< 1 min", HistoryFormatters.formatDuration(5_000L, 1_000L))

        assertEquals("80 kg", HistoryFormatters.formatKg(80.0))
        assertEquals("82,5 kg", HistoryFormatters.formatKg(82.5))
        assertEquals("3.365 kg", HistoryFormatters.formatKg(3365.0, java.util.Locale.forLanguageTag("pt-BR")))
        assertEquals("3,365 kg", HistoryFormatters.formatKg(3365.0, java.util.Locale.US))
        assertEquals("-9.595 kg", HistoryFormatters.formatKg(-9595.0, java.util.Locale.forLanguageTag("pt-BR")))
        assertEquals("-9,595 kg", HistoryFormatters.formatKg(-9595.0, java.util.Locale.US))
        assertEquals("4,820.5 kg", HistoryFormatters.formatKg(4820.5, java.util.Locale.US))
        assertEquals("4.820,5 kg", HistoryFormatters.formatKg(4820.5, java.util.Locale.forLanguageTag("pt-BR")))
        assertEquals("0 kg", HistoryFormatters.formatKg(-0.0, java.util.Locale.US))
        assertEquals("01/01/1970 • 00:00", HistoryFormatters.formatEpochMs(0L, ZoneOffset.UTC))

        val sets = listOf(
            SessionSetEntity(1L, 1L, 10L, "Supino", "Barra", 0, 1, 80.0, 10, completed = true),
            SessionSetEntity(2L, 1L, 10L, "Supino", "Barra", 0, 2, 80.0, 8, completed = false)
        )
        assertEquals(800.0, HistoryFormatters.calculateTotalVolumeKg(sets), 0.001)
    }

    @Test
    fun historyAndSessionDetailAndExerciseHistory_workEndToEnd() = runTest(testDispatcher) {
        val historyVm = HistoryViewModel(
            sessionRepo,
            catalogRepo,
            bodyWeightRepo,
            waistRepo,
            CurrentDateProvider { fixedDate }
        )
        val job1 = launch { historyVm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(2, historyVm.uiState.value.sessions.size)
        assertEquals(20L, historyVm.uiState.value.sessions.first().sessionId)
        assertEquals(1000.0, historyVm.uiState.value.sessions.first().totalVolumeKg, 0.001)
        assertEquals(null, historyVm.uiState.value.bodyWeightSummary)

        val day1Ms = LocalDate.of(2026, 12, 3).atTime(7, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val day2Ms = LocalDate.of(2026, 12, 4).atTime(7, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        bodyWeightRepo.addWeight(80.0, day1Ms)
        bodyWeightRepo.addWeight(79.6, day2Ms)
        waistRepo.addMeasurement(94.0, day1Ms)
        waistRepo.addMeasurement(93.5, day2Ms)
        advanceUntilIdle()
        assertEquals("79,6 kg • Tendência 7d: 79,8 kg", historyVm.uiState.value.bodyWeightSummary)
        assertEquals("93,5 cm • Tendência 7d: 93,8 cm", historyVm.uiState.value.waistSummary)

        fixedDate = LocalDate.of(2026, 12, 5)
        historyVm.refreshDate()
        advanceUntilIdle()

        val detailVm = SessionDetailViewModel(SavedStateHandle(mapOf("sessionId" to 20L)), sessionRepo)
        val job2 = launch { detailVm.uiState.collect() }
        advanceUntilIdle()

        assertEquals("Treino B", detailVm.uiState.value.session?.workoutNameSnapshot)
        assertEquals(1, detailVm.uiState.value.groups.size)

        val exVm = ExerciseHistoryViewModel(SavedStateHandle(mapOf("exerciseId" to 5L)), sessionRepo)
        val job3 = launch { exVm.uiState.collect() }
        advanceUntilIdle()

        assertEquals("Supino Reto", exVm.uiState.value.exerciseName)
        assertEquals(2, exVm.uiState.value.entries.size)
        assertEquals(100.0, exVm.uiState.value.personalRecords.single {
            it.metric == ExerciseHistoryMetric.MAX_LOAD
        }.value, 0.001)
        assertEquals(
            listOf(10L, 20L),
            exVm.uiState.value.chartPoints.map { it.sessionId }
        )
        assertEquals(
            listOf(80.0, 100.0),
            exVm.uiState.value.chartPoints.map { it.value }
        )
        exVm.selectChartMetric(ExerciseHistoryMetric.SESSION_VOLUME)
        advanceUntilIdle()
        assertEquals(ExerciseHistoryMetric.SESSION_VOLUME, exVm.uiState.value.selectedChartMetric)
        assertEquals(listOf(800.0, 1000.0), exVm.uiState.value.chartPoints.map { it.value })

        var deleted = false
        detailVm.deleteSession { deleted = true }
        advanceUntilIdle()
        assertTrue(deleted)
        assertEquals(1, historyVm.uiState.value.sessions.size)

        job1.cancel()
        job2.cancel()
        job3.cancel()
    }

    @Test
    fun historyFormatters_onlyCountWeightedSetsInVolumeAndFormatAllTrackingTypes() {
        val sets = listOf(
            SessionSetEntity(
                id = 1L, sessionId = 1L, exerciseId = 1L,
                exerciseNameSnapshot = "Supino", equipmentNameSnapshot = "Barra",
                exerciseOrderIndex = 0, setNumber = 1, weightKg = 60.0, reps = 10,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS
            ),
            SessionSetEntity(
                id = 2L, sessionId = 1L, exerciseId = 2L,
                exerciseNameSnapshot = "Flexão", equipmentNameSnapshot = "Peso Corporal",
                exerciseOrderIndex = 1, setNumber = 1, weightKg = 100.0, reps = 15,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
            ),
            SessionSetEntity(
                id = 3L, sessionId = 1L, exerciseId = 3L,
                exerciseNameSnapshot = "Prancha", equipmentNameSnapshot = "Peso Corporal",
                exerciseOrderIndex = 2, setNumber = 1, weightKg = 0.0, reps = 1,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION,
                durationSeconds = 45
            ),
            SessionSetEntity(
                id = 4L, sessionId = 1L, exerciseId = 4L,
                exerciseNameSnapshot = "Esteira", equipmentNameSnapshot = "Esteira",
                exerciseOrderIndex = 3, setNumber = 1, weightKg = 0.0, reps = 1,
                completed = true,
                trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                durationSeconds = 1200, distanceKm = 2.5
            )
        )

        assertEquals(600.0, HistoryFormatters.calculateTotalVolumeKg(sets), 0.001)
        assertEquals("20 min • 2,5 km", HistoryFormatters.formatCardioSessionSummary(sets))
        assertEquals("60 kg × 10", HistoryFormatters.formatSetSummary(sets[0]))
        assertEquals("15 reps (Peso Corporal)", HistoryFormatters.formatSetSummary(sets[1]))
        assertEquals("45s", HistoryFormatters.formatSetSummary(sets[2]))
        assertEquals("20 min • 2,5 km", HistoryFormatters.formatSetSummary(sets[3]))
    }

    @Test
    fun historyViewModels_handleAllTrackingModesAndFilterIncompleteSetsInExerciseHistory() = runTest(testDispatcher) {
        val bwSet = SessionSetEntity(
            id = 301L, sessionId = 30L, exerciseId = 9L,
            exerciseNameSnapshot = "Flexão", equipmentNameSnapshot = "Peso Corporal",
            exerciseOrderIndex = 0, setNumber = 1, weightKg = 0.0, reps = 15,
            completed = true,
            trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS
        )
        val durSet = SessionSetEntity(
            id = 302L, sessionId = 30L, exerciseId = 10L,
            exerciseNameSnapshot = "Prancha", equipmentNameSnapshot = "Peso Corporal",
            exerciseOrderIndex = 1, setNumber = 1, weightKg = 0.0, reps = 1,
            completed = true,
            trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION,
            durationSeconds = 60
        )
        val cardioSet = SessionSetEntity(
            id = 303L, sessionId = 30L, exerciseId = 11L,
            exerciseNameSnapshot = "Esteira", equipmentNameSnapshot = "Esteira",
            exerciseOrderIndex = 2, setNumber = 1, weightKg = 0.0, reps = 1,
            completed = true,
            trackingTypeSnapshot = com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            durationSeconds = 900, distanceKm = 1.5
        )
        val incompleteCardioSet = cardioSet.copy(id = 304L, setNumber = 2, completed = false)

        sessionRepo.setSessions(
            listOf(
                SessionWithSets(
                    session = WorkoutSessionEntity(30L, 1L, 3L, "Treino Cardio/BW", 3_000_000L, 3_000_000L + 25 * 60_000L),
                    sets = listOf(bwSet, durSet, cardioSet, incompleteCardioSet)
                )
            )
        )

        val historyVm = HistoryViewModel(
            sessionRepo,
            catalogRepo,
            bodyWeightRepo,
            waistRepo,
            CurrentDateProvider { fixedDate }
        )
        val job1 = launch { historyVm.uiState.collect() }
        val detailVm = SessionDetailViewModel(SavedStateHandle(mapOf("sessionId" to 30L)), sessionRepo)
        val job2 = launch { detailVm.uiState.collect() }
        val exVm = ExerciseHistoryViewModel(SavedStateHandle(mapOf("exerciseId" to 11L)), sessionRepo)
        val job3 = launch { exVm.uiState.collect() }
        advanceUntilIdle()

        val card = historyVm.uiState.value.sessions.single()
        assertEquals(3, card.completedSetsCount)
        assertEquals(false, card.hasWeightedVolume)
        assertEquals("15 min • 1,5 km", card.cardioSummary)

        val detail = detailVm.uiState.value
        assertEquals(false, detail.hasWeightedVolume)
        assertEquals("15 min • 1,5 km", detail.cardioSummary)
        assertEquals(3, detail.completedSetsCount)

        val entries = exVm.uiState.value.entries
        assertEquals(1, entries.size)
        assertEquals(1, entries.single().sets.size)
        assertEquals(
            com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            entries.single().sets.single().trackingTypeSnapshot
        )
        assertEquals("15 min • 1,5 km", HistoryFormatters.formatSetSummary(entries.single().sets.single()))

        job1.cancel()
        job2.cancel()
        job3.cancel()
    }

    private class FakeHistorySessionRepository : SessionRepository {
        private val sessionsFlow = MutableStateFlow(
            listOf(
                SessionWithSets(
                    session = WorkoutSessionEntity(20L, 1L, 2L, "Treino B", 2_000_000L, 2_000_000L + 30 * 60_000L),
                    sets = listOf(
                        SessionSetEntity(201L, 20L, 5L, "Supino Reto", "Barra", 0, 1, 100.0, 10, completed = true)
                    )
                ),
                SessionWithSets(
                    session = WorkoutSessionEntity(10L, 1L, 1L, "Treino A", 1_000_000L, 1_000_000L + 40 * 60_000L),
                    sets = listOf(
                        SessionSetEntity(101L, 10L, 5L, "Supino Reto", "Barra", 0, 1, 80.0, 10, completed = true)
                    )
                )
            )
        )

        fun setSessions(newSessions: List<SessionWithSets>) {
            sessionsFlow.value = newSessions
        }

        override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> = flowOf(null)
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
            sessionsFlow.map { list -> list.map { it.session } }

        override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> = sessionsFlow

        override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> =
            sessionsFlow.map { list ->
                list.flatMap { sws ->
                    sws.sets
                        .filter { it.exerciseId == exerciseId && it.completed }
                        .sortedWith(compareBy({ it.exerciseOrderIndex }, { it.setNumber }, { it.id }))
                        .map { set ->
                            ExerciseHistoryRow(
                                sessionId = sws.session.id,
                                workoutNameSnapshot = sws.session.workoutNameSnapshot,
                                startedAtEpochMs = sws.session.startedAtEpochMs,
                                finishedAtEpochMs = sws.session.finishedAtEpochMs ?: 0L,
                                exerciseNameSnapshot = set.exerciseNameSnapshot,
                                equipmentNameSnapshot = set.equipmentNameSnapshot,
                                setNumber = set.setNumber,
                                weightKg = set.weightKg,
                                reps = set.reps,
                                completed = set.completed,
                                trackingTypeSnapshot = set.trackingTypeSnapshot,
                                durationSeconds = set.durationSeconds,
                                distanceKm = set.distanceKm
                            )
                        }
                }
            }

        override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> =
            sessionsFlow.map { list -> list.firstOrNull { it.session.id == sessionId }?.session }

        override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> =
            sessionsFlow.map { list -> list.firstOrNull { it.session.id == sessionId }?.sets.orEmpty() }

        override suspend fun startWorkoutSession(workoutTemplateId: Long, startedAtEpochMs: Long) = 0L
        override suspend fun updateSet(set: SessionSetEntity) = Unit
        override suspend fun updateSetWeight(setId: Long, weightKg: Double) = Unit
        override suspend fun updateSetReps(setId: Long, reps: Int) = Unit
        override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) = Unit
        override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) = Unit
        override suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?) = Unit
        override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int) = 0L
        override suspend fun removeSet(setId: Long) = Unit
        override suspend fun replaceSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            newExerciseId: Long,
            fallbackRestSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun removeSessionExercise(
            sessionId: Long,
            exerciseOrderIndex: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun addSessionExercise(
            sessionId: Long,
            exerciseId: Long,
            targetSets: Int,
            restSeconds: Int,
            alsoUpdateTemplate: Boolean
        ) = Unit
        override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) = Unit
        override suspend fun discardSession(sessionId: Long) {
            sessionsFlow.value = sessionsFlow.value.filterNot { it.session.id == sessionId }
        }
    }

    private class FakeHistoryCatalogRepository : CatalogRepository {
        override fun observeEquipment(): Flow<List<EquipmentEntity>> = flowOf(emptyList())
        override fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>> = flowOf(emptyList())
        override suspend fun createEquipment(name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = 0L
        override suspend fun updateEquipment(id: Long, name: String, category: EquipmentCategory, notes: String, customImagePath: String?, loadIncrementKg: Double?) = Unit
        override suspend fun deleteEquipment(id: Long) = Unit
        override suspend fun createExercise(name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: com.gymslut.app.data.local.entity.ExerciseTrackingType) = 0L
        override suspend fun updateExercise(id: Long, name: String, primaryMuscle: MuscleGroup, secondaryMuscle: MuscleGroup?, equipmentId: Long, notes: String, youtubeUrl: String?, customImagePath: String?, trackingType: com.gymslut.app.data.local.entity.ExerciseTrackingType) = Unit
        override suspend fun deleteExercise(id: Long) = Unit
    }

    private class FakeHistoryBodyWeightRepository : BodyWeightRepository {
        private val entries = MutableStateFlow<List<BodyWeightEntity>>(emptyList())
        private var nextId = 1L

        override fun observeWeights(): Flow<List<BodyWeightEntity>> = entries
        override suspend fun getWeightById(id: Long) = entries.value.firstOrNull { it.id == id }
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long {
            val id = nextId++
            entries.value = entries.value + BodyWeightEntity(id, weightKg, measuredAtEpochMs)
            return id
        }
        override suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long> = emptyList()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private class FakeHistoryWaistMeasurementRepository : WaistMeasurementRepository {
        private val entries = MutableStateFlow<List<WaistMeasurementEntity>>(emptyList())
        private var nextId = 1L

        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = entries
        override suspend fun getMeasurementById(id: Long) = entries.value.firstOrNull { it.id == id }
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long): Long {
            val id = nextId++
            entries.value = entries.value + WaistMeasurementEntity(id, circumferenceCm, measuredAtEpochMs)
            return id
        }
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>): List<Long> = emptyList()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }
}
