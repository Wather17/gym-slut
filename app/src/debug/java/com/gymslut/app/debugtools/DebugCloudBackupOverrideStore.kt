package com.gymslut.app.debugtools

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class DebugCloudBackupMode(
    val badgeLabel: String,
    val chipLabel: String
) {
    REAL("REAL", "Real (R2)"),
    MOCK_SUCCESS("MOCK OK", "Mock OK"),
    MOCK_NETWORK_ERROR("ERRO REDE", "Erro Rede"),
    MOCK_AUTH_ERROR("ERRO 403", "Erro 403")
}

@Singleton
class DebugCloudBackupOverrideStore internal constructor(
    private val prefs: SharedPreferences
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val _mode = MutableStateFlow(readMode())
    val mode: StateFlow<DebugCloudBackupMode> = _mode.asStateFlow()

    fun setMode(newMode: DebugCloudBackupMode) {
        prefs.edit().putString(KEY_MODE, newMode.name).apply()
        _mode.value = newMode
    }

    fun clear() {
        setMode(DebugCloudBackupMode.REAL)
    }

    private fun readMode(): DebugCloudBackupMode {
        val raw = prefs.getString(KEY_MODE, null) ?: return DebugCloudBackupMode.REAL
        return runCatching { DebugCloudBackupMode.valueOf(raw) }
            .getOrDefault(DebugCloudBackupMode.REAL)
    }

    companion object {
        private const val PREFS_NAME = "gym_slut_debug_cloud_override"
        private const val KEY_MODE = "cloud_backup_mode"
    }
}
