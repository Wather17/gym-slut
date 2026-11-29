package com.gymslut.app.debugtools

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugCurrentDateProviderTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun withoutOverrideReturnsSystemDate() {
        val systemToday = LocalDate.of(2026, 11, 29) // Domingo
        val store = DebugDateOverrideStore.inMemory { systemToday }
        val provider = DebugCurrentDateProvider(store)

        assertNull(store.overrideDate.value)
        assertEquals(systemToday, provider.today())
    }

    @Test
    fun setDateShiftDaysSelectDayOfWeekAndClearBehaveDeterministically() {
        val systemToday = LocalDate.of(2026, 11, 25) // Quarta-feira (dayOfWeek = 3)
        val store = DebugDateOverrideStore.inMemory { systemToday }
        val provider = DebugCurrentDateProvider(store)

        // Selecionar segunda-feira da semana corrente (23/11/2026)
        store.selectDayOfWeek(1)
        assertEquals(LocalDate.of(2026, 11, 23), provider.today())
        assertEquals(LocalDate.of(2026, 11, 23), store.overrideDate.value)

        // Selecionar domingo da mesma semana (29/11/2026)
        store.selectDayOfWeek(7)
        assertEquals(LocalDate.of(2026, 11, 29), provider.today())

        // Avançar 2 dias (virada de mês para 01/12/2026)
        store.shiftDays(2L)
        assertEquals(LocalDate.of(2026, 12, 1), provider.today())

        // Voltar 1 dia (30/11/2026)
        store.shiftDays(-1L)
        assertEquals(LocalDate.of(2026, 11, 30), provider.today())

        // Definir data explícita e limpar
        store.setDate(LocalDate.of(2027, 1, 15))
        assertEquals(LocalDate.of(2027, 1, 15), provider.today())

        store.clear()
        assertNull(store.overrideDate.value)
        assertEquals(systemToday, provider.today())
    }

    @Test(expected = IllegalArgumentException::class)
    fun selectDayOfWeekRejectsInvalidValue() {
        val store = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) }
        store.selectDayOfWeek(8)
    }

    @Test
    fun persistedOverrideSurvivesReinstantiationAndIgnoresCorruptedValue() {
        val firstStore = DebugDateOverrideStore(context)
        assertNull(firstStore.overrideDate.value)

        val target = LocalDate.of(2026, 12, 25)
        firstStore.setDate(target)

        // Nova instância simulando reinício do app
        val restoredStore = DebugDateOverrideStore(context)
        assertEquals(target, restoredStore.overrideDate.value)
        assertEquals(target, DebugCurrentDateProvider(restoredStore).today())

        // Clear remove a chave persistida
        restoredStore.clear()
        val afterClearStore = DebugDateOverrideStore(context)
        assertNull(afterClearStore.overrideDate.value)

        // Valor corrompido no SharedPreferences não quebra o app
        context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(DebugDateOverrideStore.KEY_OVERRIDE_DATE, "data-invalida")
            .commit()
        val resilientStore = DebugDateOverrideStore(context)
        assertNull(resilientStore.overrideDate.value)
    }

    @Test
    fun dateFormatterFormatsPortugueseShortAndFullLabels() {
        val monday = LocalDate.of(2026, 11, 30)
        assertEquals("Seg, 30/11/2026", DebugDateFormatter.formatShort(monday))
        assertEquals("Segunda-feira • 30/11/2026", DebugDateFormatter.formatFull(monday))
    }
}
