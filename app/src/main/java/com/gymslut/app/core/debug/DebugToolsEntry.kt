package com.gymslut.app.core.debug

import androidx.compose.runtime.Composable

/**
 * Ponto de extensão de ferramentas de desenvolvimento isolado por build variant.
 * Em `release`, a implementação é no-op (`isAvailable = false`) e nenhuma classe de `app/src/debug/` é empacotada.
 */
interface DebugToolsEntry {
    val isAvailable: Boolean

    @Composable
    fun ActiveOverridesBanner(onOpenDebugTools: () -> Unit)

    @Composable
    fun DebugToolsScreen(onOpenUiShowcase: () -> Unit)

    @Composable
    fun DebugUiShowcaseScreen()
}

object NoOpDebugToolsEntry : DebugToolsEntry {
    override val isAvailable: Boolean = false

    @Composable
    override fun ActiveOverridesBanner(onOpenDebugTools: () -> Unit) = Unit

    @Composable
    override fun DebugToolsScreen(onOpenUiShowcase: () -> Unit) = Unit

    @Composable
    override fun DebugUiShowcaseScreen() = Unit
}
