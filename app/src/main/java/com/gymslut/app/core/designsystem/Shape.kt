package com.gymslut.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Geometria discreta Cold Monochrome + Razor Pink:
 * - Botões, inputs e chips: 8 dp
 * - Cards e containers de destaque: 12 dp
 * - Diálogos: 16 dp
 */
val GymSlutShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)
