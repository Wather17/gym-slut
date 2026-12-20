package com.gymslut.app.feature.bodyweight

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.ReminderRecurrence
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GeistMonoFontFamily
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
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.ZoneId

private data class MeasurementEntryRowModel(
    val id: Long,
    val rawValue: Double,
    val formattedValue: String,
    val date: LocalDate,
    val time: LocalTime,
    val formattedDateTime: String,
    val isDayRepresentative: Boolean,
    val hasMultipleOnSameDay: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSettingsDialog(
    reminder: ReminderConfig,
    onDismiss: () -> Unit,
    onSave: (ReminderConfig) -> Unit
) {
    var enabled by remember(reminder.id) { mutableStateOf(reminder.enabled) }
    var recurrence by remember(reminder.id) { mutableStateOf(reminder.recurrence) }
    var localTime by remember(reminder.id) { mutableStateOf(reminder.localTime) }
    var anchorDate by remember(reminder.id) { mutableStateOf(reminder.anchorDate) }
    var interval by remember(reminder.id) { mutableStateOf(reminder.intervalDays.toString()) }
    var weekdays by remember(reminder.id) { mutableStateOf(reminder.weekdays) }
    var suppress by remember(reminder.id) { mutableStateOf(reminder.suppressIfSatisfiedToday) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val timePickerState = rememberTimePickerState(localTime.hour, localTime.minute, is24Hour = true)
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = anchorDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    val recurrenceOptions = listOf(
        ReminderRecurrence.ONCE to "Única",
        ReminderRecurrence.DAILY to "Diária",
        ReminderRecurrence.WEEKLY_DAYS to "Dias da semana",
        ReminderRecurrence.EVERY_N_DAYS to "A cada N dias"
    )
    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Lembrete de ${if (reminder.id == ReminderManager.BODY_WEIGHT_ID) "peso" else "cintura"}",
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ativar lembrete", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Text("Recorrência", style = MaterialTheme.typography.titleSmall)
                recurrenceOptions.forEach { (option, label) ->
                    FilterChip(
                        selected = recurrence == option,
                        onClick = { recurrence = option },
                        label = { Text(label) }
                    )
                }
                if (recurrence == ReminderRecurrence.WEEKLY_DAYS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("S", "T", "Q", "Q", "S", "S", "D").forEachIndexed { index, label ->
                            FilterChip(
                                selected = index + 1 in weekdays,
                                onClick = {
                                    weekdays = if (index + 1 in weekdays) weekdays - (index + 1)
                                    else weekdays + (index + 1)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                if (recurrence == ReminderRecurrence.EVERY_N_DAYS) {
                    GymSlutTextField(
                        value = interval,
                        onValueChange = { interval = it.filter(Char::isDigit).take(3) },
                        label = { Text("Intervalo em dias (1–365)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                GymSlutSecondaryButton(onClick = { showTimePicker = true }) {
                    Text("Horário: %02d:%02d".format(localTime.hour, localTime.minute))
                }
                GymSlutSecondaryButton(onClick = { showDatePicker = true }) {
                    Text("Data inicial: $anchorDate")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = suppress, onCheckedChange = { suppress = it })
                    Text("Não lembrar se já registrei hoje")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(onClick = {
                val days = interval.toIntOrNull()
                error = when {
                    recurrence == ReminderRecurrence.EVERY_N_DAYS && (days == null || days !in 1..365) ->
                        "O intervalo deve estar entre 1 e 365 dias."
                    recurrence == ReminderRecurrence.WEEKLY_DAYS && weekdays.isEmpty() ->
                        "Selecione pelo menos um dia da semana."
                    else -> null
                }
                if (error == null) onSave(
                    reminder.copy(
                        enabled = enabled,
                        recurrence = recurrence,
                        localTime = localTime,
                        anchorDate = anchorDate,
                        intervalDays = days ?: reminder.intervalDays,
                        weekdays = if (recurrence == ReminderRecurrence.WEEKLY_DAYS) weekdays else reminder.weekdays,
                        suppressIfSatisfiedToday = suppress
                    )
                )
            }) { Text("Salvar") }
        },
        dismissButton = { GymSlutTextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
    if (showTimePicker) {
        GymSlutDialog(
            onDismissRequest = { showTimePicker = false },
            title = "Horário do lembrete",
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                GymSlutPrimaryButton(onClick = {
                    localTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                    showTimePicker = false
                }) { Text("OK") }
            }
        )
    }
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                GymSlutPrimaryButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        anchorDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { GymSlutTextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } }
        ) { DatePicker(state = datePickerState) }
    }
}

private data class MeasurementTabRenderModel(
    val currentValueTitle: String,
    val latestValueLabel: String?,
    val latestDateLabel: String?,
    val latestTrendLabel: String?,
    val deltaLabel: String?,
    val seriesDeltaLabel: String?,
    val validDaysCount: Int,
    val primaryButtonLabel: String,
    val chartPoints: List<TrendChartPoint>,
    val dailyLegendLabel: String,
    val chartEmptyStateText: String,
    val unitSuffix: String,
    val historySectionTitle: String,
    val historySectionSubtitle: String,
    val emptyHistoryTitle: String,
    val emptyHistorySubtitle: String,
    val editContentDescription: String,
    val deleteContentDescription: String,
    val dialogCreateTitle: String,
    val dialogEditTitle: String,
    val dialogGuideText: String,
    val fieldLabel: String,
    val fieldPlaceholder: String,
    val deleteDialogTitle: String,
    val entries: List<MeasurementEntryRowModel>,
    val expandedMonths: Set<YearMonth>
)

@Composable
fun BodyWeightScreen(
    viewModel: BodyWeightViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingReminder by remember { mutableStateOf<ReminderConfig?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingReminder?.let { reminder ->
            viewModel.saveReminder(if (granted) reminder else reminder.copy(enabled = false))
            if (!granted) viewModel.reportReminderPermissionDenied()
        }
        pendingReminder = null
    }
    val saveReminder: (ReminderConfig) -> Unit = { reminder ->
        if (reminder.enabled && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminder = reminder
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.saveReminder(reminder)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }

    BodyWeightScreenContent(
        state = state,
        defaultFormTime = viewModel::defaultFormTime,
        onSelectTab = viewModel::selectTab,
        onSaveWeight = viewModel::saveWeight,
        onDeleteWeight = viewModel::deleteWeight,
        onSaveWaist = viewModel::saveWaist,
        onDeleteWaist = viewModel::deleteWaist,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage,
        onSaveReminder = saveReminder,
        nextOccurrenceLabel = viewModel::reminderNextOccurrence,
        onToggleHistoryMonth = viewModel::toggleHistoryMonth
    )
}

@Composable
internal fun BodyWeightScreenContent(
    state: BodyWeightUiState,
    defaultFormTime: () -> LocalTime = { LocalTime.of(7, 30) },
    onSelectTab: (BodyMeasurementTab) -> Unit = {},
    onSaveWeight: (editingId: Long?, weightInput: String, date: LocalDate, time: LocalTime, onSuccess: () -> Unit) -> Unit,
    onDeleteWeight: (Long) -> Unit,
    onSaveWaist: (editingId: Long?, waistInput: String, date: LocalDate, time: LocalTime, onSuccess: () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onDeleteWaist: (Long) -> Unit = {},
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit,
    onSaveReminder: (ReminderConfig) -> Unit = {},
    nextOccurrenceLabel: (ReminderConfig) -> String = { if (it.enabled) "Ativo" else "Desativado" },
    onToggleHistoryMonth: (BodyMeasurementTab, YearMonth) -> Unit = { _, _ -> }
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }

    var showFormDialog by remember(state.selectedTab) { mutableStateOf(false) }
    var editingEntry by remember(state.selectedTab) { mutableStateOf<MeasurementEntryRowModel?>(null) }
    var deletingEntry by remember(state.selectedTab) { mutableStateOf<MeasurementEntryRowModel?>(null) }
    var showReminderDialog by remember(state.selectedTab) { mutableStateOf(false) }
    val reminderId = if (state.selectedTab == BodyMeasurementTab.WEIGHT) ReminderManager.BODY_WEIGHT_ID
    else ReminderManager.WAIST_MEASUREMENT_ID
    val currentReminder = state.reminders.firstOrNull { it.id == reminderId }

    val activeRenderModel = remember(state) { state.toActiveRenderModel() }
    val groupedHistoryEntries = remember(activeRenderModel.entries) {
        activeRenderModel.entries.groupBy { YearMonth.from(it.date) }
    }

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm)
            ) {
                BodyMeasurementTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = state.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = BodyMeasurementTab.entries.size,
                            baseShape = MaterialTheme.shapes.small
                        ),
                        colors = gymSlutSegmentedButtonColors()
                    ) {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(spacing.lg, spacing.xs, spacing.lg, spacing.xl),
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
                            activeRenderModel.deltaLabel?.let { delta ->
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
                                    text = activeRenderModel.currentValueTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = activeRenderModel.latestValueLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = activeRenderModel.latestDateLabel ?: "Sem registros",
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
                                    text = activeRenderModel.latestTrendLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = if (activeRenderModel.latestTrendLabel != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = if (activeRenderModel.latestTrendLabel != null) {
                                        "Média móvel [D-6..D]"
                                    } else {
                                        "Disponível com 2+ dias na janela"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (activeRenderModel.seriesDeltaLabel != null && activeRenderModel.validDaysCount >= 2) {
                            Text(
                                text = "Variação acumulada na série: ${activeRenderModel.seriesDeltaLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GymSlutPrimaryButton(
                            onClick = {
                                onClearFormError()
                                editingEntry = null
                                showFormDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(activeRenderModel.primaryButtonLabel)
                        }
                    }
                }
            }

            item {
                currentReminder?.let { reminder ->
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                Text("Lembrete", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (reminder.enabled) "Próximo: ${nextOccurrenceLabel(reminder)}" else "Desativado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            GymSlutSecondaryButton(onClick = { showReminderDialog = true }) {
                                Text("Configurar")
                            }
                        }
                    }
                }
            }

            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    MeasurementTrendChart(
                        title = "Evolução e tendência (7 dias)",
                        points = activeRenderModel.chartPoints,
                        dailyLegendLabel = activeRenderModel.dailyLegendLabel,
                        trendLegendLabel = "Média móvel 7d",
                        emptyStateText = activeRenderModel.chartEmptyStateText,
                        unitSuffix = activeRenderModel.unitSuffix,
                        modifier = Modifier.padding(spacing.lg)
                    )
                }
            }

            item {
                GymSlutSectionHeader(
                    title = activeRenderModel.historySectionTitle,
                    subtitle = activeRenderModel.historySectionSubtitle
                )
            }

            if (activeRenderModel.entries.isEmpty()) {
                item {
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Text(
                                text = activeRenderModel.emptyHistoryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = activeRenderModel.emptyHistorySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                groupedHistoryEntries.forEach { (yearMonth, monthEntries) ->
                    val isExpanded = yearMonth in activeRenderModel.expandedMonths
                    item(key = "${state.selectedTab.name}:month:$yearMonth") {
                        HistoryMonthHeader(
                            yearMonth = yearMonth,
                            entryCount = monthEntries.size,
                            isExpanded = isExpanded,
                            onClick = { onToggleHistoryMonth(state.selectedTab, yearMonth) }
                        )
                    }
                    if (isExpanded) {
                        items(monthEntries, key = { "${state.selectedTab.name}:${it.id}" }) { entry ->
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
                                                text = entry.formattedValue,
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
                                            contentDescription = activeRenderModel.editContentDescription,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { deletingEntry = entry }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = activeRenderModel.deleteContentDescription,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showFormDialog) {
        val editing = editingEntry
        MeasurementFormDialog(
            editingEntry = editing,
            createTitle = activeRenderModel.dialogCreateTitle,
            editTitle = activeRenderModel.dialogEditTitle,
            guideText = activeRenderModel.dialogGuideText,
            fieldLabel = activeRenderModel.fieldLabel,
            fieldPlaceholder = activeRenderModel.fieldPlaceholder,
            defaultDate = editing?.date ?: state.effectiveToday,
            defaultTime = editing?.time ?: defaultFormTime(),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                showFormDialog = false
            },
            onClearError = onClearFormError,
            onConfirm = { input, date, time ->
                when (state.selectedTab) {
                    BodyMeasurementTab.WEIGHT -> onSaveWeight(editing?.id, input, date, time) {
                        showFormDialog = false
                    }
                    BodyMeasurementTab.WAIST -> onSaveWaist(editing?.id, input, date, time) {
                        showFormDialog = false
                    }
                }
            }
        )
    }

    if (showReminderDialog && currentReminder != null) {
        ReminderSettingsDialog(
            reminder = currentReminder,
            onDismiss = { showReminderDialog = false },
            onSave = { reminder ->
                onSaveReminder(reminder)
                showReminderDialog = false
            }
        )
    }

    deletingEntry?.let { entry ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingEntry = null },
            title = activeRenderModel.deleteDialogTitle,
            message = "Deseja excluir o registro de ${entry.formattedValue} em ${entry.formattedDateTime}?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                deletingEntry = null
                when (state.selectedTab) {
                    BodyMeasurementTab.WEIGHT -> onDeleteWeight(entry.id)
                    BodyMeasurementTab.WAIST -> onDeleteWaist(entry.id)
                }
            }
        )
    }
}

@Composable
private fun HistoryMonthHeader(
    yearMonth: YearMonth,
    entryCount: Int,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val monthLabel = BodyWeightFormatters.formatMonthYear(yearMonth)
    val countLabel = BodyWeightFormatters.formatEntryCount(entryCount)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = if (isExpanded) "Expandido" else "Recolhido"
            },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeistMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun BodyWeightUiState.toActiveRenderModel(): MeasurementTabRenderModel = when (selectedTab) {
    BodyMeasurementTab.WEIGHT -> {
        val rowModels = entries.map {
            MeasurementEntryRowModel(
                id = it.id,
                rawValue = it.weightKg,
                formattedValue = it.formattedWeight,
                date = it.date,
                time = it.time,
                formattedDateTime = it.formattedDateTime,
                isDayRepresentative = it.isDayRepresentative,
                hasMultipleOnSameDay = it.hasMultipleOnSameDay
            )
        }
        val resolvedExpanded = expandedWeightMonths ?: resolveExpandedHistoryMonths(
            months = rowModels.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        )
        MeasurementTabRenderModel(
            currentValueTitle = "Peso do dia",
            latestValueLabel = latestWeightLabel,
            latestDateLabel = latestDateLabel,
            latestTrendLabel = latestTrendLabel,
            deltaLabel = deltaLabel,
            seriesDeltaLabel = null,
            validDaysCount = validDaysCount,
            primaryButtonLabel = "Registrar pesagem",
            chartPoints = dailyPoints.map { point ->
                TrendChartPoint(
                    label = BodyWeightFormatters.formatShortDate(point.date),
                    dailyValue = point.weightKg,
                    movingAverage = point.movingAverageKg
                )
            },
            dailyLegendLabel = "1ª pesagem do dia",
            chartEmptyStateText = "Registre sua primeira pesagem para visualizar a curva diária e a média móvel de 7 dias.",
            unitSuffix = "kg",
            historySectionTitle = "Histórico de pesagens",
            historySectionSubtitle = "Todas as medições ficam salvas aqui. Apenas a 1ª pesagem do dia representa o dia no gráfico.",
            emptyHistoryTitle = "Nenhuma pesagem registrada",
            emptyHistorySubtitle = "Toque em Registrar pesagem para lançar sua primeira medida pela manhã.",
            editContentDescription = "Editar pesagem",
            deleteContentDescription = "Excluir pesagem",
            dialogCreateTitle = "Registrar pesagem",
            dialogEditTitle = "Editar pesagem",
            dialogGuideText = "Pesagem padronizada: pese-se pela manhã, após ir ao banheiro, antes de comer, beber ou treinar, usando a mesma balança e roupas semelhantes.",
            fieldLabel = "Peso (kg)",
            fieldPlaceholder = "Ex.: 78,5",
            deleteDialogTitle = "Excluir pesagem",
            entries = rowModels,
            expandedMonths = resolvedExpanded
        )
    }

    BodyMeasurementTab.WAIST -> {
        val rowModels = waistEntries.map {
            MeasurementEntryRowModel(
                id = it.id,
                rawValue = it.circumferenceCm,
                formattedValue = it.formattedWaist,
                date = it.date,
                time = it.time,
                formattedDateTime = it.formattedDateTime,
                isDayRepresentative = it.isDayRepresentative,
                hasMultipleOnSameDay = it.hasMultipleOnSameDay
            )
        }
        val resolvedExpanded = expandedWaistMonths ?: resolveExpandedHistoryMonths(
            months = rowModels.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        )
        MeasurementTabRenderModel(
            currentValueTitle = "Cintura do dia",
            latestValueLabel = latestWaistLabel,
            latestDateLabel = latestWaistDateLabel,
            latestTrendLabel = latestWaistTrendLabel,
            deltaLabel = waistDeltaLabel,
            seriesDeltaLabel = waistSeriesDeltaLabel,
            validDaysCount = waistValidDaysCount,
            primaryButtonLabel = "Registrar cintura",
            chartPoints = waistDailyPoints.map { point ->
                TrendChartPoint(
                    label = BodyWeightFormatters.formatShortDate(point.date),
                    dailyValue = point.value,
                    movingAverage = point.movingAverage
                )
            },
            dailyLegendLabel = "1ª medida do dia",
            chartEmptyStateText = "Registre sua primeira medida da cintura para visualizar a curva diária e a média móvel de 7 dias.",
            unitSuffix = "cm",
            historySectionTitle = "Histórico de cintura",
            historySectionSubtitle = "Todas as medições ficam salvas aqui. Apenas a 1ª medida do dia representa o dia no gráfico.",
            emptyHistoryTitle = "Nenhuma medida registrada",
            emptyHistorySubtitle = "Toque em Registrar cintura para lançar sua primeira medição padronizada.",
            editContentDescription = "Editar medida",
            deleteContentDescription = "Excluir medida",
            dialogCreateTitle = "Registrar cintura",
            dialogEditTitle = "Editar cintura",
            dialogGuideText = "Medição padronizada: meça pela manhã em jejum, com o abdômen relaxado após expirar normalmente e a fita nivelada na altura do umbigo sem comprimir a pele.",
            fieldLabel = "Cintura (cm)",
            fieldPlaceholder = "Ex.: 93,5",
            deleteDialogTitle = "Excluir medida",
            entries = rowModels,
            expandedMonths = resolvedExpanded
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeasurementFormDialog(
    editingEntry: MeasurementEntryRowModel?,
    createTitle: String,
    editTitle: String,
    guideText: String,
    fieldLabel: String,
    fieldPlaceholder: String,
    defaultDate: LocalDate,
    defaultTime: LocalTime,
    errorText: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onConfirm: (valueInput: String, date: LocalDate, time: LocalTime) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var valueInput by remember(editingEntry?.id, createTitle) {
        mutableStateOf(
            editingEntry?.let { BodyWeightFormatters.formatInputWeight(it.rawValue) }.orEmpty()
        )
    }
    var selectedDate by remember(editingEntry?.id, createTitle) { mutableStateOf(defaultDate) }
    var selectedTime by remember(editingEntry?.id, createTitle) { mutableStateOf(defaultTime) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (editingEntry == null) createTitle else editTitle,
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
                        text = guideText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(spacing.md)
                    )
                }

                GymSlutTextField(
                    value = valueInput,
                    onValueChange = {
                        valueInput = it
                        onClearError()
                    },
                    label = { Text(fieldLabel) },
                    placeholder = { Text(fieldPlaceholder) },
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
                onClick = { onConfirm(valueInput, selectedDate, selectedTime) }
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
                .toEpochMilli(),
            yearRange = 1970..2100,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= 0L
                override fun isSelectableYear(year: Int): Boolean = year >= 1970
            }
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
