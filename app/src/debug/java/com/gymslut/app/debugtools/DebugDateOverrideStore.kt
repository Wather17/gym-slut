package com.gymslut.app.debugtools

import android.content.Context
import android.content.SharedPreferences
import com.gymslut.app.core.time.WeekdayLabels
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

internal const val DEBUG_PREFS_NAME = "gym_slut_debug_prefs"

internal interface DebugPrefsStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

internal class SharedPrefsDebugStorage(
    private val prefs: SharedPreferences
) : DebugPrefsStorage {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) {
                remove(key)
            } else {
                putString(key, value)
            }
        }.apply()
    }
}

internal class InMemoryDebugPrefsStorage : DebugPrefsStorage {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String?) {
        if (value == null) {
            values.remove(key)
        } else {
            values[key] = value
        }
    }
}

internal object DebugDateFormatter {
    private val brDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun formatShort(date: LocalDate): String {
        val weekday = WeekdayLabels.shortName(date.dayOfWeek.value)
        return "$weekday, ${date.format(brDateFormatter)}"
    }

    fun formatFull(date: LocalDate): String {
        val weekday = WeekdayLabels.fullName(date.dayOfWeek.value)
        return "$weekday • ${date.format(brDateFormatter)}"
    }
}

/**
 * Armazena e persiste o override de data (Time Travel) exclusivamente no build Debug.
 */
@Singleton
class DebugDateOverrideStore internal constructor(
    private val storage: DebugPrefsStorage,
    private val systemDateProvider: () -> LocalDate = { LocalDate.now() }
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        storage = SharedPrefsDebugStorage(
            context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
        ),
        systemDateProvider = { LocalDate.now() }
    )

    private val _overrideDate = MutableStateFlow(readPersistedDate())
    val overrideDate: StateFlow<LocalDate?> = _overrideDate.asStateFlow()

    fun effectiveDate(): LocalDate = _overrideDate.value ?: systemDateProvider()

    fun setDate(date: LocalDate?) {
        storage.putString(KEY_OVERRIDE_DATE, date?.toString())
        _overrideDate.value = date
    }

    fun shiftDays(deltaDays: Long) {
        setDate(effectiveDate().plusDays(deltaDays))
    }

    fun selectDayOfWeek(dayOfWeek: Int) {
        require(dayOfWeek in 1..7) { "Dia da semana inválido: $dayOfWeek (esperado 1..7)" }
        val current = effectiveDate()
        val monday = current.minusDays((current.dayOfWeek.value - 1).toLong())
        setDate(monday.plusDays((dayOfWeek - 1).toLong()))
    }

    fun clear() {
        setDate(null)
    }

    private fun readPersistedDate(): LocalDate? {
        val raw = storage.getString(KEY_OVERRIDE_DATE) ?: return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    companion object {
        internal const val KEY_OVERRIDE_DATE = "override_date_iso"

        internal fun inMemory(
            systemDateProvider: () -> LocalDate = { LocalDate.now() }
        ): DebugDateOverrideStore = DebugDateOverrideStore(
            storage = InMemoryDebugPrefsStorage(),
            systemDateProvider = systemDateProvider
        )
    }
}
