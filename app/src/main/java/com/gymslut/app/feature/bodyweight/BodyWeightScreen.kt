package com.gymslut.app.feature.bodyweight

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
fun BodyWeightScreen(
    viewModel: BodyWeightViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }

    BodyWeightScreenContent(
        state = state,
        defaultFormTime = viewModel::defaultFormTime,
        onSaveWeight = viewModel::saveWeight,
        onDeleteWeight = viewModel::deleteWeight,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage
    )
}

@Composable
internal fun BodyWeightScreenContent(
    state: BodyWeightUiState,
    defaultFormTime: () -> LocalTime = { LocalTime.of(7, 30) },
    onSaveWeight: (editingId: Long?, weightInput: String, date: LocalDate, time: LocalTime, onSuccess: () -> Unit) -> Unit,
    onDeleteWeight: (Long) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }

    var showFormDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<BodyWeightEntryItem?>(null) }
    var deletingEntry by remember { mutableStateOf<BodyWeightEntryItem?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedbackMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(spacing.lg, spacing.md, spacing.lg, spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RESUMO ATUAL",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            state.deltaLabel?.let { delta ->
                                GymSlutStatusBadge(text = delta)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.lg)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Peso do dia",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.latestWeightLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = state.latestDateLabel ?: "Sem registros",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Tendência 7 dias",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.latestTrendLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = if (state.latestTrendLabel != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = if (state.latestTrendLabel != null) {
                                        "Média móvel [D-6..D]"
                                    } else {
                                        "Disponível com 2+ dias na janela"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        GymSlutPrimaryButton(
                            onClick = {
                                onClearFormError()
                                editingEntry = null
                                showFormDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Registrar pesagem")
                        }
                    }
                }
            }

            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    MeasurementTrendChart(
                        title = "Evolução e tendência (7 dias)",
                        points = state.dailyPoints.map { point ->
                            TrendChartPoint(
                                label = BodyWeightFormatters.formatShortDate(point.date),
                                dailyValue = point.weightKg,
                                movingAverage = point.movingAverageKg
                            )
                        },
                        dailyLegendLabel = "1ª pesagem do dia",
                        trendLegendLabel = "Média móvel 7d",
                        emptyStateText = "Registre sua primeira pesagem para visualizar a curva diária e a média móvel de 7 dias.",
                        unitSuffix = "kg",
                        modifier = Modifier.padding(spacing.lg)
                    )
                }
            }

            item {
                GymSlutSectionHeader(
                    title = "Histórico de pesagens",
                    subtitle = "Todas as medições ficam salvas aqui. Apenas a 1ª pesagem do dia representa o dia no gráfico."
                )
            }

            if (state.entries.isEmpty()) {
                item {
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Text(
                                text = "Nenhuma pesagem registrada",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toque em Registrar pesagem para lançar sua primeira medida pela manhã.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(state.entries, key = { it.id }) { entry ->
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.lg, vertical = spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                                ) {
                                    Text(
                                        text = entry.formattedWeight,
                                        style = numeric.metricLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (entry.hasMultipleOnSameDay) {
                                        GymSlutStatusBadge(
                                            text = if (entry.isDayRepresentative) "1ª DO DIA" else "EXTRA DO DIA",
                                            containerColor = if (entry.isDayRepresentative) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (entry.isDayRepresentative) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            borderColor = if (entry.isDayRepresentative) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = entry.formattedDateTime,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    onClearFormError()
                                    editingEntry = entry
                                    showFormDialog = true
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Editar pesagem",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { deletingEntry = entry }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Excluir pesagem",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        val editing = editingEntry
        BodyWeightFormDialog(
            editingEntry = editing,
            defaultDate = editing?.date ?: state.effectiveToday,
            defaultTime = editing?.time ?: defaultFormTime(),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                showFormDialog = false
            },
            onClearError = onClearFormError,
            onConfirm = { weightInput, date, time ->
                onSaveWeight(editing?.id, weightInput, date, time) {
                    showFormDialog = false
                }
            }
        )
    }

    deletingEntry?.let { entry ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingEntry = null },
            title = "Excluir pesagem",
            message = "Deseja excluir o registro de ${entry.formattedWeight} em ${entry.formattedDateTime}?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                deletingEntry = null
                onDeleteWeight(entry.id)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyWeightFormDialog(
    editingEntry: BodyWeightEntryItem?,
    defaultDate: LocalDate,
    defaultTime: LocalTime,
    errorText: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onConfirm: (weightInput: String, date: LocalDate, time: LocalTime) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var weightInput by remember(editingEntry?.id) {
        mutableStateOf(
            editingEntry?.let { BodyWeightFormatters.formatInputWeight(it.weightKg) }.orEmpty()
        )
    }
    var selectedDate by remember(editingEntry?.id, defaultDate) { mutableStateOf(defaultDate) }
    var selectedTime by remember(editingEntry?.id, defaultTime) { mutableStateOf(defaultTime) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (editingEntry == null) "Registrar pesagem" else "Editar pesagem",
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Pesagem padronizada: pese-se pela manhã, após ir ao banheiro, antes de comer, beber ou treinar, usando a mesma balança e roupas semelhantes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.md)
                    )
                }

                GymSlutTextField(
                    value = weightInput,
                    onValueChange = {
                        weightInput = it
                        onClearError()
                    },
                    label = { Text("Peso (kg)") },
                    placeholder = { Text("Ex.: 78,5") },
                    errorText = errorText,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutSecondaryButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                                Text("Data")
                            }
                            Text(
                                text = BodyWeightFormatters.formatDate(selectedDate),
                                style = GymSlutTheme.numericTypography.metricSmall
                            )
                        }
                    }
                    GymSlutSecondaryButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Icon(Icons.Outlined.Schedule, contentDescription = null)
                                Text("Horário")
                            }
                            Text(
                                text = BodyWeightFormatters.formatTime(selectedTime),
                                style = GymSlutTheme.numericTypography.metricSmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = { onConfirm(weightInput, selectedDate, selectedTime) }
            ) {
                Text(if (editingEntry == null) "Salvar" else "Atualizar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                GymSlutTextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = true
        )
        GymSlutDialog(
            onDismissRequest = { showTimePicker = false },
            title = "Selecionar horário",
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                GymSlutTextButton(
                    onClick = {
                        selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
