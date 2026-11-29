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
class DebugRestTimerDurationResolverTest {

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
    fun resolverUsesOverrideWhenActiveAndPreservesZeroOrNormalOtherwise() {
        val store = DebugTimerOverrideStore.inMemory()
        val resolver = DebugRestTimerDurationResolver(store)

        // Sem override mantém duração original
        assertNull(store.overrideSeconds.value)
        assertEquals(90, resolver.resolve(90))
        assertEquals(0, resolver.resolve(0))

        // Com override aplica para durações positivas e preserva <= 0
        store.setOverrideSeconds(5)
        assertEquals(5, resolver.resolve(90))
        assertEquals(5, resolver.resolve(120))
        assertEquals(0, resolver.resolve(0))
        assertEquals(-1, resolver.resolve(-1))

        // Clear volta ao normal
        store.clear()
        assertNull(store.overrideSeconds.value)
        assertEquals(60, resolver.resolve(60))
    }

    @Test(expected = IllegalArgumentException::class)
    fun setOverrideSecondsRejectsZeroOrNegative() {
        val store = DebugTimerOverrideStore.inMemory()
        store.setOverrideSeconds(0)
    }

    @Test
    fun persistedOverrideSurvivesReinstantiationAndIgnoresInvalidValues() {
        val firstStore = DebugTimerOverrideStore(context)
        assertNull(firstStore.overrideSeconds.value)

        firstStore.setOverrideSeconds(10)

        val restoredStore = DebugTimerOverrideStore(context)
        assertEquals(10, restoredStore.overrideSeconds.value)
        assertEquals(10, DebugRestTimerDurationResolver(restoredStore).resolve(90))

        restoredStore.clear()
        val afterClearStore = DebugTimerOverrideStore(context)
        assertNull(afterClearStore.overrideSeconds.value)

        // Valor inválido ou não-positivo persistido é ignorado com segurança
        context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(DebugTimerOverrideStore.KEY_OVERRIDE_TIMER_SECONDS, "-5")
            .commit()
        assertNull(DebugTimerOverrideStore(context).overrideSeconds.value)

        context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(DebugTimerOverrideStore.KEY_OVERRIDE_TIMER_SECONDS, "abc")
            .commit()
        assertNull(DebugTimerOverrideStore(context).overrideSeconds.value)
    }

    @Test
    fun formatActiveOverridesBannerCoversAllCombinations() {
        val monday = LocalDate.of(2026, 11, 30)

        assertNull(formatActiveOverridesBanner(null, null))
        assertEquals(
            "DEBUG • Data simulada: Seg, 30/11/2026",
            formatActiveOverridesBanner(monday, null)
        )
        assertEquals(
            "DEBUG • Timer forçado: 5s",
            formatActiveOverridesBanner(null, 5)
        )
        assertEquals(
            "DEBUG • Data: Seg, 30/11/2026 • Timer: 10s",
            formatActiveOverridesBanner(monday, 10)
        )
    }
}
