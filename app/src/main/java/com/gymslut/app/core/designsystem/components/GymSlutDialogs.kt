package com.gymslut.app.core.designsystem.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme

@Composable
fun GymSlutDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null
) {
    val colors = GymSlutTheme.colors
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = colors.surfaceContainerHigh,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton
    )
}

@Composable
fun GymSlutConfirmDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "Cancelar",
    isDestructive: Boolean = false
) {
    val colors = GymSlutTheme.colors
    GymSlutDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = onConfirm,
                destructive = isDestructive
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismissRequest) {
                Text(
                    text = dismissLabel,
                    color = colors.onSurfaceVariant
                )
            }
        }
    )
}
