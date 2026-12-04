package com.gymslut.app.feature.bodyweight

import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.repository.BodyWeightRepository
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
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class BodyWeightViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repo: FakeBodyWeightRepository
    private var fixedDate: LocalDate = LocalDate.of(2026, 12, 4)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repo = FakeBodyWeightRepository()
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveEditDeleteAndDateCutoff_workEndToEnd() = runTest(testDispatcher) {
        val vm = BodyWeightViewModel(
            bodyWeightRepository = repo,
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
        vm.saveWeight(null, "99.6", fixedDate, LocalTime.of(7, 15)) { callbackCount++ }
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
}
