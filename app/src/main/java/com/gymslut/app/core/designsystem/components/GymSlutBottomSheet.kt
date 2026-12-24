package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme

private val BottomSheetTopShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)

/**
 * Wrapper visual de BottomSheet do design system Gym Slut.
 *
 * Mantém a física de gesto, foco e acessibilidade do [ModalBottomSheet] como infraestrutura,
 * aplicando casca flat `surfaceContainerHigh`, raio superior `16.dp`, handle `36×4.dp`
 * e elevação tonal zero.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymSlutBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = GymSlutTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = BottomSheetTopShape,
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        scrimColor = colors.scrim,
        dragHandle = if (showDragHandle) {
            {
                Box(
                    modifier = Modifier
                        .padding(vertical = GymSlutTheme.spacing.md)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.outline)
                )
            }
        } else {
            null
        },
        content = content
    )
}
