package com.gymslut.app.debugtools

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class DebugHealthSimulationMode(
    val badgeLabel: String,
    val chipLabel: String
) {
    REAL("REAL", "Real (HC)"),
    NO_PERMISSION("SEM PERM", "Sem permissão"),
    UNAVAILABLE("INDISP.", "Unavailable"),
    STALE("DEFASADO", "Stale (6d)")
}

@Singleton
class DebugHealthOverrideStore internal constructor(
    private val prefs: SharedPreferences
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val _mode = MutableStateFlow(readMode())
    val mode: StateFlow<DebugHealthSimulationMode> = _mode.asStateFlow()

    fun setMode(newMode: DebugHealthSimulationMode) {
        prefs.edit().putString(KEY_MODE, newMode.name).apply()
        _mode.value = newMode
    }

    fun clear() {
        setMode(DebugHealthSimulationMode.REAL)
    }

    private fun readMode(): DebugHealthSimulationMode {
        val raw = prefs.getString(KEY_MODE, null) ?: return DebugHealthSimulationMode.REAL
        return runCatching { DebugHealthSimulationMode.valueOf(raw) }
            .getOrDefault(DebugHealthSimulationMode.REAL)
    }

    companion object {
        private const val PREFS_NAME = "gym_slut_debug_health_override"
        private const val KEY_MODE = "health_simulation_mode"
    }
}
