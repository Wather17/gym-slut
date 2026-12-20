package com.gymslut.app.feature.bodyweight

import androidx.lifecycle.SavedStateHandle
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class BodyWeightViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: FakeBodyWeightRepository
    private lateinit var waistRepo: FakeWaistMeasurementRepository
    private var fixedDate: LocalDate = LocalDate.of(2026, 12, 4)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeBodyWeightRepository()
        waistRepo = FakeWaistMeasurementRepository()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveEditDeleteAndDateCutoff_workEndToEnd() = runTest(testDispatcher) {
        val vm = BodyWeightViewModel(
            bodyWeightRepository = repo,
            waistMeasurementRepository = waistRepo,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(7, 30) }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(LocalTime.of(7, 30), vm.defaultFormTime())
        assertTrue(vm.uiState.value.entries.isEmpty())

        // Validação rejeita entrada inválida sem fechar formulário
        var callbackCount = 0
        vm.saveWeight(null, "0", fixedDate, LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        assertEquals(0, callbackCount)
        assertNotNull(vm.uiState.value.formError)

        vm.clearFormError()
        advanceUntilIdle()
        assertNull(vm.uiState.value.formError)

        // Salvar pesagens em dias 03/12 e 04/12 (2 no mesmo dia)
        vm.saveWeight(null, "100,0", fixedDate.minusDays(1), LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        vm.saveWeight(null, "99.6", fixedDate, LocalTime.of(7, 15)) { callbackCount++ }
        advanceUntilIdle()
        vm.saveWeight(null, "99,1", fixedDate, LocalTime.of(20, 0)) { callbackCount++ }
        advanceUntilIdle()

        assertEquals(3, callbackCount)
        assertEquals(3, vm.uiState.value.entries.size)
        assertEquals("99,6 kg", vm.uiState.value.latestWeightLabel)
        assertEquals("99,80 kg", vm.uiState.value.latestTrendLabel)
        assertEquals("-0,4 kg", vm.uiState.value.deltaLabel)

        val latestEntry = vm.uiState.value.entries.first()
        assertFalse(latestEntry.isDayRepresentative)
        assertTrue(latestEntry.hasMultipleOnSameDay)

        val repEntry = vm.uiState.value.entries[1]
        assertTrue(repEntry.isDayRepresentative)
        assertTrue(repEntry.hasMultipleOnSameDay)

        // Salvar pesagem futura: não entra até a data efetiva alcançar 05/12
        vm.saveWeight(null, "99,0", fixedDate.plusDays(1), LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        assertEquals(4, callbackCount)
        assertEquals(3, vm.uiState.value.entries.size)
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("05/12/2026"))
        vm.clearFeedbackMessage()
        advanceUntilIdle()
        assertNull(vm.uiState.value.feedbackMessage)

        // Avançar data revela a pesagem de 05/12
        fixedDate = fixedDate.plusDays(1)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.entries.size)
        assertEquals("99 kg", vm.uiState.value.latestWeightLabel)

        // Editar e excluir pesagem
        val toEdit = vm.uiState.value.entries.first()
        vm.saveWeight(toEdit.id, "98,8", toEdit.date, toEdit.time) { callbackCount++ }
        advanceUntilIdle()
        assertEquals("98,8 kg", vm.uiState.value.latestWeightLabel)

        vm.deleteWeight(toEdit.id)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.entries.size)
        assertEquals("Pesagem excluída.", vm.uiState.value.feedbackMessage)

        job.cancel()
    }

    @Test
    fun waistTab_directNavigationSaveEditDeleteAndCutoff_workEndToEnd() = runTest(testDispatcher) {
        val vm = BodyWeightViewModel(
            savedStateHandle = SavedStateHandle(mapOf("tab" to "WAIST")),
            bodyWeightRepository = repo,
            waistMeasurementRepository = waistRepo,
            currentDateProvider = CurrentDateProvider { fixedDate },
            currentTimeProvider = object : com.gymslut.app.core.time.CurrentTimeProvider {
                override fun nowInstant(): java.time.Instant =
                    fixedDate.atTime(7, 0).atZone(ZoneOffset.UTC).toInstant()
            }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(BodyMeasurementTab.WAIST, vm.uiState.value.selectedTab)

        var callbackCount = 0
        vm.saveWaist(null, "0", fixedDate, LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        assertEquals(0, callbackCount)
        assertNotNull(vm.uiState.value.formError)

        // Trocar aba limpa erro de formulário
        vm.selectTab(BodyMeasurementTab.WEIGHT)
        advanceUntilIdle()
        assertNull(vm.uiState.value.formError)
        vm.selectTab(BodyMeasurementTab.WAIST)

        vm.saveWaist(null, "94,0", fixedDate.minusDays(1), LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        vm.saveWaist(null, "93.6", fixedDate, LocalTime.of(7, 15)) { callbackCount++ }
        advanceUntilIdle()
        vm.saveWaist(null, "94,2", fixedDate, LocalTime.of(20, 0)) { callbackCount++ }
        advanceUntilIdle()

        assertEquals(3, callbackCount)
        assertEquals(3, vm.uiState.value.waistEntries.size)
        assertEquals("93,6 cm", vm.uiState.value.latestWaistLabel)
        assertEquals("93,80 cm", vm.uiState.value.latestWaistTrendLabel)
        assertEquals("-0,4 cm", vm.uiState.value.waistDeltaLabel)
        assertEquals("-0,4 cm", vm.uiState.value.waistSeriesDeltaLabel)

        // Futuro não aparece até a data avançar
        vm.saveWaist(null, "93,0", fixedDate.plusDays(1), LocalTime.of(7, 0)) { callbackCount++ }
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.waistEntries.size)
        fixedDate = fixedDate.plusDays(1)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.waistEntries.size)
        assertEquals("93 cm", vm.uiState.value.latestWaistLabel)

        // Editar e excluir
        val first = vm.uiState.value.waistEntries.first()
        vm.saveWaist(first.id, "92,8", first.date, first.time) { callbackCount++ }
        advanceUntilIdle()
        assertEquals("92,8 cm", vm.uiState.value.latestWaistLabel)

        vm.deleteWaist(first.id)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.waistEntries.size)
        assertEquals("Medida de cintura excluída.", vm.uiState.value.feedbackMessage)

        job.cancel()
    }

    @Test
    fun saveWeight_catchesRepositoryValidationErrorAndBlocksConcurrentSubmit() = runTest(testDispatcher) {
        val rejectingRepo = object : BodyWeightRepository by repo {
            override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long {
                require(measuredAtEpochMs >= 0L) { "Data e hora da pesagem inválidas." }
                return repo.addWeight(weightKg, measuredAtEpochMs)
            }
        }
        val vm = BodyWeightViewModel(
            bodyWeightRepository = rejectingRepo,
            waistMeasurementRepository = waistRepo,
            currentDateProvider = CurrentDateProvider { fixedDate },
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(7, 30) }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        var successCount = 0
        vm.saveWeight(null, "80,0", LocalDate.of(1969, 12, 31), LocalTime.of(7, 0)) {
            successCount++
        }
        advanceUntilIdle()
        assertEquals(0, successCount)
        assertEquals("Data e hora da pesagem inválidas.", vm.uiState.value.formError)

        // Submissão concorrente (duplo clique) não duplica registro
        vm.saveWeight(null, "80,0", fixedDate, LocalTime.of(7, 0)) { successCount++ }
        vm.saveWeight(null, "80,0", fixedDate, LocalTime.of(7, 0)) { successCount++ }
        advanceUntilIdle()
        assertEquals(1, successCount)
        assertEquals(1, vm.uiState.value.entries.size)

        val reminder = com.gymslut.app.core.notification.ReminderConfig(
            id = "body_weight",
            title = "Pesar",
            message = "Hora de registrar o peso",
            domainKey = "body_weight",
            route = "body_weight/WEIGHT",
            recurrence = com.gymslut.app.core.notification.ReminderRecurrence.DAILY,
            anchorDate = fixedDate,
            localTime = LocalTime.of(8, 0),
            enabled = true
        )
        // Com relógio injetado em fixedDate 07:30, a próxima ocorrência é às 08:00 do mesmo dia
        val expectedLabel = BodyWeightFormatters.formatEpochDateTime(
            fixedDate.atTime(8, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli(),
            ZoneOffset.UTC
        )
        assertEquals(expectedLabel, vm.reminderNextOccurrence(reminder))

        job.cancel()
    }

    @Test
    fun historyMonthExpansion_defaultsToMostRecentEntryMonthAndPreservesOverridesPerTab() = runTest(testDispatcher) {
        val dec = YearMonth.of(2026, 12)
        val nov = YearMonth.of(2026, 11)
        val oct = YearMonth.of(2026, 10)
        // Hoje é dezembro/2026, mas os registros mais recentes ainda estão em novembro/2026
        val vm = BodyWeightViewModel(
            bodyWeightRepository = repo,
            waistMeasurementRepository = waistRepo,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 4) },
            zoneId = ZoneOffset.UTC,
            currentTimeProvider = { LocalTime.of(7, 30) }
        )
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(emptySet<YearMonth>(), vm.uiState.value.expandedWeightMonths)
        assertEquals(emptySet<YearMonth>(), vm.uiState.value.expandedWaistMonths)

        var ok = 0
        vm.saveWeight(null, "82,0", LocalDate.of(2026, 10, 15), LocalTime.of(7, 0)) { ok++ }
        advanceUntilIdle()
        vm.saveWeight(null, "81,0", LocalDate.of(2026, 11, 20), LocalTime.of(7, 0)) { ok++ }
        advanceUntilIdle()
        vm.saveWaist(null, "95,0", LocalDate.of(2026, 10, 15), LocalTime.of(7, 0)) { ok++ }
        advanceUntilIdle()
        vm.saveWaist(null, "94,0", LocalDate.of(2026, 11, 20), LocalTime.of(7, 0)) { ok++ }
        advanceUntilIdle()
        assertEquals(4, ok)

        // Mês mais recente presente nos registros (nov/2026) inicia expandido em ambas as abas
        assertEquals(setOf(nov), vm.uiState.value.expandedWeightMonths)
        assertEquals(setOf(nov), vm.uiState.value.expandedWaistMonths)

        // Expande out/2026 e recolhe nov/2026 apenas em Peso; Cintura permanece inalterada
        vm.toggleHistoryMonth(BodyMeasurementTab.WEIGHT, oct)
        advanceUntilIdle()
        assertEquals(setOf(nov, oct), vm.uiState.value.expandedWeightMonths)
        assertEquals(setOf(nov), vm.uiState.value.expandedWaistMonths)

        vm.toggleHistoryMonth(BodyMeasurementTab.WEIGHT, nov)
        advanceUntilIdle()
        assertEquals(setOf(oct), vm.uiState.value.expandedWeightMonths)

        // Trocar de aba e voltar preserva o estado em memória
        vm.selectTab(BodyMeasurementTab.WAIST)
        advanceUntilIdle()
        assertEquals(setOf(nov), vm.uiState.value.expandedWaistMonths)
        vm.selectTab(BodyMeasurementTab.WEIGHT)
        advanceUntilIdle()
        assertEquals(setOf(oct), vm.uiState.value.expandedWeightMonths)

        // Novo registro em dez/2026 expande dez/2026 automaticamente preservando overrides anteriores
        vm.saveWeight(null, "80,0", LocalDate.of(2026, 12, 4), LocalTime.of(7, 0)) { ok++ }
        advanceUntilIdle()
        assertEquals(setOf(dec, oct), vm.uiState.value.expandedWeightMonths)

        // Excluir o único registro de dez/2026 remove o mês da lista de expandidos
        val decEntryId = vm.uiState.value.entries.first { YearMonth.from(it.date) == dec }.id
        vm.deleteWeight(decEntryId)
        advanceUntilIdle()
        assertEquals(setOf(oct), vm.uiState.value.expandedWeightMonths)

        // Recolher explicitamente o último mês aberto resulta em conjunto vazio (não-nulo)
        vm.toggleHistoryMonth(BodyMeasurementTab.WEIGHT, oct)
        advanceUntilIdle()
        assertEquals(emptySet<YearMonth>(), vm.uiState.value.expandedWeightMonths)

        // Ignora toggle de mês inexistente sem poluir o estado
        vm.toggleHistoryMonth(BodyMeasurementTab.WEIGHT, YearMonth.of(2025, 1))
        advanceUntilIdle()
        assertEquals(emptySet<YearMonth>(), vm.uiState.value.expandedWeightMonths)

        job.cancel()
    }

    private class FakeBodyWeightRepository : BodyWeightRepository {
        private val flow = MutableStateFlow<List<BodyWeightEntity>>(emptyList())
        private var nextId = 1L

        override fun observeWeights(): Flow<List<BodyWeightEntity>> = flow
        override suspend fun getWeightById(id: Long) = flow.value.firstOrNull { it.id == id }
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long {
            val id = nextId++
            flow.value = (flow.value + BodyWeightEntity(id, weightKg, measuredAtEpochMs))
                .sortedByDescending { it.measuredAtEpochMs }
            return id
        }

        override suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long> = emptyList()

        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) {
            flow.value = flow.value.map {
                if (it.id == id) it.copy(weightKg = weightKg, measuredAtEpochMs = measuredAtEpochMs) else it
            }.sortedByDescending { it.measuredAtEpochMs }
        }

        override suspend fun deleteWeight(id: Long) {
            flow.value = flow.value.filterNot { it.id == id }
        }

        override suspend fun deleteWeightsByIds(ids: List<Long>) {
            val idSet = ids.toSet()
            flow.value = flow.value.filterNot { it.id in idSet }
        }
    }

    private class FakeWaistMeasurementRepository : WaistMeasurementRepository {
        private val flow = MutableStateFlow<List<WaistMeasurementEntity>>(emptyList())
        private var nextId = 1L

        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = flow
        override suspend fun getMeasurementById(id: Long) = flow.value.firstOrNull { it.id == id }
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long): Long {
            val id = nextId++
            flow.value = (flow.value + WaistMeasurementEntity(id, circumferenceCm, measuredAtEpochMs))
                .sortedByDescending { it.measuredAtEpochMs }
            return id
        }

        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>): List<Long> = emptyList()

        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) {
            flow.value = flow.value.map {
                if (it.id == id) it.copy(circumferenceCm = circumferenceCm, measuredAtEpochMs = measuredAtEpochMs) else it
            }.sortedByDescending { it.measuredAtEpochMs }
        }

        override suspend fun deleteMeasurement(id: Long) {
            flow.value = flow.value.filterNot { it.id == id }
        }

        override suspend fun deleteMeasurementsByIds(ids: List<Long>) {
            val idSet = ids.toSet()
            flow.value = flow.value.filterNot { it.id in idSet }
        }
    }
}
