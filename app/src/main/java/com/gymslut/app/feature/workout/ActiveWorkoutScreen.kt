package com.gymslut.app.feature.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.data.local.entity.SessionSetEntity
import java.util.Locale

@Composable
fun ActiveWorkoutScreen(
    onFinished: () -> Unit,
    onDiscarded: () -> Unit,
    onNavigateBack: () -> Unit = {},
    viewModel: ActiveWorkoutViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    var showLeaveDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = state.session != null) {
        showLeaveDialog = true
    }

    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var askedNotificationPermission by remember { mutableStateOf(false) }

    DisposableEffect(view, state.workoutPreferences.keepScreenOn) {
        view.keepScreenOn = state.workoutPreferences.keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(timerState.isActive) {
        if (timerState.isActive && !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    ActiveWorkoutScreenContent(
        state = state,
        timerState = timerState,
        onWeightChange = viewModel::updateSetWeight,
        onRepsChange = viewModel::updateSetReps,
        onToggleCompleted = { set, restSeconds ->
            if (!set.completed && state.workoutPreferences.hapticFeedbackEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            viewModel.toggleSetCompleted(set, restSeconds)
        },
        onAddExtraSet = viewModel::addExtraSet,
        onRemoveSet = viewModel::removeSet,
        onSubtractTimer15s = { viewModel.addTimerSeconds(-15) },
        onAddTimer15s = { viewModel.addTimerSeconds(15) },
        onToggleTimerPause = viewModel::toggleTimerPause,
        onSkipTimer = viewModel::skipTimer,
        onConfirmFinish = { viewModel.finishWorkout(onFinished) },
        onConfirmDiscard = { viewModel.discardWorkout(onDiscarded) }
    )

    if (showLeaveDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = "Sair da tela de treino?",
            message = "Sua sessão continua salva em andamento na aba Hoje para retomar quando quiser.",
            confirmLabel = "Sair por agora",
            dismissLabel = "Continuar treino",
            onConfirm = {
                showLeaveDialog = false
                onNavigateBack()
            }
        )
    }
}

@Composable
internal fun ActiveWorkoutScreenContent(
    state: ActiveWorkoutUiState,
    timerState: RestTimerState,
    onWeightChange: (SessionSetEntity, String) -> Unit,
    onRepsChange: (SessionSetEntity, String) -> Unit,
    onToggleCompleted: (SessionSetEntity, Int) -> Unit,
    onAddExtraSet: (Int) -> Unit,
    onRemoveSet: (Long) -> Unit,
    onSubtractTimer15s: () -> Unit,
    onAddTimer15s: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onSkipTimer: () -> Unit,
    onConfirmFinish: () -> Unit,
    onConfirmDiscard: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val session = state.session
    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Carregando treino...",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val progress = if (state.totalSetsCount > 0) {
        state.completedSetsCount.toFloat() / state.totalSetsCount.toFloat()
    } else {
        0f
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            RestTimerBar(
                state = timerState,
                onSubtract15s = onSubtractTimer15s,
                onAdd15s = onAddTimer15s,
                onTogglePause = onToggleTimerPause,
                onSkip = onSkipTimer
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = session.workoutNameSnapshot,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = spacing.sm)
                        )
                        Text(
                            text = "${state.completedSetsCount}/${state.totalSetsCount} séries",
                            style = numeric.metricSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {}
                    )
                }
            }

            items(state.exerciseGroups, key = { it.exerciseOrderIndex }) { group ->
                ActiveExerciseCard(
                    group = group,
                    onWeightChange = onWeightChange,
                    onRepsChange = onRepsChange,
                    onToggleCompleted = { set -> onToggleCompleted(set, group.restSeconds) },
                    onAddExtraSet = { onAddExtraSet(group.exerciseOrderIndex) },
                    onRemoveSet = onRemoveSet
                )
            }

            item {
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutDestructiveButton(
                        onClick = { showDiscardDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Descartar")
                    }
                    GymSlutPrimaryButton(
                        onClick = { showFinishDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Finalizar treino")
                    }
                }
            }
        }
    }

    if (showFinishDialog) {
        val pendingCount = state.totalSetsCount - state.completedSetsCount
        val message = if (pendingCount > 0) {
            "Ainda há $pendingCount série(s) não marcada(s) como concluída(s). Deseja finalizar o treino mesmo assim?"
        } else {
            "Concluir e salvar este treino no histórico?"
        }
        GymSlutConfirmDialog(
            onDismissRequest = { showFinishDialog = false },
            title = "Finalizar treino",
            message = message,
            confirmLabel = "Finalizar",
            dismissLabel = "Continuar treino",
            onConfirm = {
                showFinishDialog = false
                onConfirmFinish()
            }
        )
    }

    if (showDiscardDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Descartar treino",
            message = "Tem certeza que deseja descartar esta sessão? Os dados registrados nela serão perdidos.",
            confirmLabel = "Descartar",
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                onConfirmDiscard()
            }
        )
    }
}

@Composable
private fun ActiveExerciseCard(
    group: ActiveExerciseGroup,
    onWeightChange: (SessionSetEntity, String) -> Unit,
    onRepsChange: (SessionSetEntity, String) -> Unit,
    onToggleCompleted: (SessionSetEntity) -> Unit,
    onAddExtraSet: () -> Unit,
    onRemoveSet: (Long) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val canRemove = group.sets.size > 1

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = group.exerciseName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = group.equipmentName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Descanso ${group.restSeconds}s",
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Cabeçalho único de colunas (ergonomia Hevy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = "#",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    text = "KG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.3f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    text = "REPS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(48.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (canRemove) {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            group.sets.forEach { set ->
                key(set.id) {
                    ActiveSetRow(
                        set = set,
                        canRemove = canRemove,
                        onWeightChange = { onWeightChange(set, it) },
                        onRepsChange = { onRepsChange(set, it) },
                        onToggleCompleted = { onToggleCompleted(set) },
                        onRemove = { onRemoveSet(set.id) }
                    )
                }
            }

            GymSlutTextButton(
                onClick = onAddExtraSet,
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(spacing.xs))
                Text("Adicionar série")
            }
        }
    }
}

@Composable
private fun ActiveSetRow(
    set: SessionSetEntity,
    canRemove: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onToggleCompleted: () -> Unit,
    onRemove: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var weightText by remember(set.id) { mutableStateOf(formatWeightInput(set.weightKg)) }
    var repsText by remember(set.id) { mutableStateOf(set.reps.toString()) }

    val rowBackground = if (set.completed) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground, MaterialTheme.shapes.small)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Text(
            text = "S${set.setNumber}",
            style = numeric.metricSmall,
            color = if (set.completed) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        CompactNumericInput(
            value = weightText,
            onValueChange = { value ->
                weightText = value
                onWeightChange(value)
            },
            placeholder = "0",
            contentDescriptionText = "Carga em kg da série ${set.setNumber}",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.weight(1.3f)
        )

        CompactNumericInput(
            value = repsText,
            onValueChange = { value ->
                repsText = value
                onRepsChange(value)
            },
            placeholder = "0",
            contentDescriptionText = "Repetições da série ${set.setNumber}",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.weight(0.85f)
        )

        Box(
            modifier = Modifier.width(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Checkbox(
                checked = set.completed,
                onCheckedChange = { onToggleCompleted() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                )
            )
        }

        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remover série",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescriptionText: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val isLargeFont = LocalDensity.current.fontScale >= 1.3f
    val inputTextStyle = if (isLargeFont) numeric.metricSmall else numeric.metricMedium
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier.heightIn(min = spacing.minTouchTarget),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else spacing.hairline,
            color = borderColor
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xs, vertical = spacing.sm),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = inputTextStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics { contentDescription = contentDescriptionText },
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = inputTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

private fun formatWeightInput(weightKg: Double): String {
    return if (weightKg % 1.0 == 0.0) {
        weightKg.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", weightKg)
    }
}
