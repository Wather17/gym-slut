package com.gymslut.app.debugtools

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Armazena e persiste o override de duração do timer de descanso exclusivamente no build Debug.
 */
@Singleton
class DebugTimerOverrideStore internal constructor(
    private val storage: DebugPrefsStorage
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        storage = SharedPrefsDebugStorage(
            context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    private val _overrideSeconds = MutableStateFlow(readPersistedSeconds())
    val overrideSeconds: StateFlow<Int?> = _overrideSeconds.asStateFlow()

    fun setOverrideSeconds(seconds: Int?) {
        if (seconds != null) {
            require(seconds > 0) { "Duração de override deve ser positiva: $seconds" }
        }
        storage.putString(KEY_OVERRIDE_TIMER_SECONDS, seconds?.toString())
        _overrideSeconds.value = seconds
    }

    fun clear() {
        setOverrideSeconds(null)
    }

    private fun readPersistedSeconds(): Int? {
        val raw = storage.getString(KEY_OVERRIDE_TIMER_SECONDS) ?: return null
        return raw.toIntOrNull()?.takeIf { it > 0 }
    }

    companion object {
        internal const val KEY_OVERRIDE_TIMER_SECONDS = "override_timer_seconds"
        val PRESET_OPTIONS: List<Int?> = listOf(null, 5, 10, 15)

        internal fun inMemory(): DebugTimerOverrideStore = DebugTimerOverrideStore(
            storage = InMemoryDebugPrefsStorage()
        )
    }
}
