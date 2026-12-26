package com.gymslut.app.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Escala de espaçamento em múltiplos de 4 dp e dimensões estruturais do design system.
 * `xxs` (2 dp) e `hairline` (1 dp) são exceções estruturais para pares título/subtítulo e bordas finas.
 */
@Immutable
data class GymSlutSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val hairline: Dp = 1.dp,
    val minTouchTarget: Dp = 48.dp
)

val LocalGymSlutSpacing = staticCompositionLocalOf { GymSlutSpacing() }
