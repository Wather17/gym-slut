package com.gymslut.app.debugtools

import androidx.compose.runtime.Composable
import com.gymslut.app.core.debug.DebugToolsEntry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugToolsEntryImpl @Inject constructor() : DebugToolsEntry {

    override val isAvailable: Boolean = true

    @Composable
    override fun ActiveOverridesBanner(onOpenDebugTools: () -> Unit) {
        // Preenchido pelas issues de Time Travel (#54) e Override de Timer (#55).
    }

    @Composable
    override fun DebugToolsScreen(onOpenUiShowcase: () -> Unit) {
        com.gymslut.app.debugtools.DebugToolsScreen(onOpenUiShowcase = onOpenUiShowcase)
    }

    @Composable
    override fun DebugUiShowcaseScreen() {
        com.gymslut.app.debugtools.DebugUiShowcaseScreen()
    }
}
