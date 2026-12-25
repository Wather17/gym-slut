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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.core.content.ContextCompat
import com.gymslut.app.R
import com.gymslut.app.core.locale.rememberAppLocale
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
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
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
    val locale = rememberAppLocale()
    val recurrenceOptions = listOf(
        ReminderRecurrence.ONCE to stringResource(R.string.bodyweight_reminder_recurrence_once),
        ReminderRecurrence.DAILY to stringResource(R.string.bodyweight_reminder_recurrence_daily),
        ReminderRecurrence.WEEKLY_DAYS to stringResource(R.string.bodyweight_reminder_recurrence_weekly),
        ReminderRecurrence.EVERY_N_DAYS to stringResource(R.string.bodyweight_reminder_recurrence_every_n)
    )
    val weekdayLabels = listOf(
        R.string.bodyweight_reminder_weekday_mon to R.string.bodyweight_reminder_weekday_mon_cd,
        R.string.bodyweight_reminder_weekday_tue to R.string.bodyweight_reminder_weekday_tue_cd,
        R.string.bodyweight_reminder_weekday_wed to R.string.bodyweight_reminder_weekday_wed_cd,
        R.string.bodyweight_reminder_weekday_thu to R.string.bodyweight_reminder_weekday_thu_cd,
        R.string.bodyweight_reminder_weekday_fri to R.string.bodyweight_reminder_weekday_fri_cd,
        R.string.bodyweight_reminder_weekday_sat to R.string.bodyweight_reminder_weekday_sat_cd,
        R.string.bodyweight_reminder_weekday_sun to R.string.bodyweight_reminder_weekday_sun_cd
    )
    val intervalErrorText = stringResource(R.string.bodyweight_reminder_error_interval)
    val weekdaysErrorText = stringResource(R.string.bodyweight_reminder_error_weekdays)
    val dialogTitle = stringResource(
        if (reminder.id == ReminderManager.BODY_WEIGHT_ID) {
            R.string.bodyweight_reminder_dialog_title_weight
        } else {
            R.string.bodyweight_reminder_dialog_title_waist
        }
    )
    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = dialogTitle,
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bodyweight_reminder_enable_toggle),
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Text(
                    stringResource(R.string.bodyweight_reminder_recurrence_title),
                    style = MaterialTheme.typography.titleSmall
                )
                recurrenceOptions.forEach { (option, label) ->
                    GymSlutFilterChip(
                        selected = recurrence == option,
                        onClick = { recurrence = option },
                        label = label
                    )
                }
                if (recurrence == ReminderRecurrence.WEEKLY_DAYS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        weekdayLabels.forEachIndexed { index, (labelRes, cdRes) ->
                            val cd = stringResource(cdRes)
                            GymSlutFilterChip(
                                selected = index + 1 in weekdays,
                                onClick = {
                                    weekdays = if (index + 1 in weekdays) weekdays - (index + 1)
                                    else weekdays + (index + 1)
                                },
                                label = stringResource(labelRes),
                                modifier = Modifier.semantics { contentDescription = cd }
                            )
                        }
                    }
                }
                if (recurrence == ReminderRecurrence.EVERY_N_DAYS) {
                    GymSlutTextField(
                        value = interval,
                        onValueChange = { interval = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.bodyweight_reminder_interval_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                GymSlutSecondaryButton(onClick = { showTimePicker = true }) {
                    Text(
                        stringResource(
                            R.string.bodyweight_reminder_time_button,
                            BodyWeightFormatters.formatTime(localTime)
                        )
                    )
                }
                GymSlutSecondaryButton(onClick = { showDatePicker = true }) {
                    Text(
                        stringResource(
                            R.string.bodyweight_reminder_date_button,
                            BodyWeightFormatters.formatDate(anchorDate, locale)
                        )
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = suppress, onCheckedChange = { suppress = it })
                    Text(stringResource(R.string.bodyweight_reminder_suppress_today))
                }
                error?.let { Text(it, color = GymSlutTheme.colors.error) }
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(onClick = {
                val days = interval.toIntOrNull()
                error = when {
                    recurrence == ReminderRecurrence.EVERY_N_DAYS && (days == null || days !in 1..365) ->
                        intervalErrorText
                    recurrence == ReminderRecurrence.WEEKLY_DAYS && weekdays.isEmpty() ->
                        weekdaysErrorText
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
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
    if (showTimePicker) {
        GymSlutDialog(
            onDismissRequest = { showTimePicker = false },
            title = stringResource(R.string.bodyweight_reminder_time_picker_title),
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                GymSlutPrimaryButton(onClick = {
                    localTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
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
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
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
    nextOccurrenceLabel: (ReminderConfig) -> String = { "" },
    onToggleHistoryMonth: (BodyMeasurementTab, YearMonth) -> Unit = { _, _ -> }
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val locale = rememberAppLocale()

    var showFormDialog by remember(state.selectedTab) { mutableStateOf(false) }
    var editingEntry by remember(state.selectedTab) { mutableStateOf<MeasurementEntryRowModel?>(null) }
    var deletingEntry by remember(state.selectedTab) { mutableStateOf<MeasurementEntryRowModel?>(null) }
    var showReminderDialog by remember(state.selectedTab) { mutableStateOf(false) }
    val reminderId = if (state.selectedTab == BodyMeasurementTab.WEIGHT) ReminderManager.BODY_WEIGHT_ID
    else ReminderManager.WAIST_MEASUREMENT_ID
    val currentReminder = state.reminders.firstOrNull { it.id == reminderId }

    val activeRenderModel = remember(state, locale) { state.toActiveRenderModel(context, locale) }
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
        containerColor = GymSlutTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(GymSlutTheme.colors.background)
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
                            text = stringResource(tab.labelRes),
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
                                text = stringResource(R.string.bodyweight_summary_eyebrow),
                                style = MaterialTheme.typography.labelMedium,
                                color = GymSlutTheme.colors.primary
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
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                                Text(
                                    text = activeRenderModel.latestValueLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = activeRenderModel.latestDateLabel
                                        ?: stringResource(R.string.bodyweight_no_records),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.bodyweight_trend_7d_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                                Text(
                                    text = activeRenderModel.latestTrendLabel ?: "—",
                                    style = numeric.metricLarge,
                                    color = if (activeRenderModel.latestTrendLabel != null) {
                                        GymSlutTheme.colors.primary
                                    } else {
                                        GymSlutTheme.colors.onSurface
                                    }
                                )
                                Text(
                                    text = if (activeRenderModel.latestTrendLabel != null) {
                                        stringResource(R.string.bodyweight_trend_moving_avg_range)
                                    } else {
                                        stringResource(R.string.bodyweight_trend_unavailable_hint)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                        if (activeRenderModel.seriesDeltaLabel != null && activeRenderModel.validDaysCount >= 2) {
                            Text(
                                text = stringResource(
                                    R.string.bodyweight_series_delta,
                                    activeRenderModel.seriesDeltaLabel
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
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
                                Text(
                                    stringResource(R.string.bodyweight_reminder_card_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (reminder.enabled) {
                                        val label = nextOccurrenceLabel(reminder).ifBlank {
                                            stringResource(R.string.bodyweight_reminder_enabled)
                                        }
                                        stringResource(R.string.bodyweight_reminder_next, label)
                                    } else {
                                        stringResource(R.string.bodyweight_reminder_disabled)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            GymSlutSecondaryButton(onClick = { showReminderDialog = true }) {
                                Text(stringResource(R.string.bodyweight_reminder_configure))
                            }
                        }
                    }
                }
            }

            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    MeasurementTrendChart(
                        title = stringResource(R.string.bodyweight_chart_title),
                        points = activeRenderModel.chartPoints,
                        dailyLegendLabel = activeRenderModel.dailyLegendLabel,
                        trendLegendLabel = stringResource(R.string.bodyweight_chart_trend_legend),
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
                                color = GymSlutTheme.colors.onSurface
                            )
                            Text(
                                text = activeRenderModel.emptyHistorySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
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
                                                color = GymSlutTheme.colors.onSurface
                                            )
                                            if (entry.hasMultipleOnSameDay) {
                                                GymSlutStatusBadge(
                                                    text = stringResource(
                                                        if (entry.isDayRepresentative) {
                                                            R.string.bodyweight_badge_first_of_day
                                                        } else {
                                                            R.string.bodyweight_badge_extra_of_day
                                                        }
                                                    ),
                                                    containerColor = if (entry.isDayRepresentative) {
                                                        GymSlutTheme.colors.primaryContainer
                                                    } else {
                                                        GymSlutTheme.colors.surfaceContainerHigh
                                                    },
                                                    contentColor = if (entry.isDayRepresentative) {
                                                        GymSlutTheme.colors.onPrimaryContainer
                                                    } else {
                                                        GymSlutTheme.colors.onSurfaceVariant
                                                    },
                                                    borderColor = if (entry.isDayRepresentative) {
                                                        GymSlutTheme.colors.primary
                                                    } else {
                                                        GymSlutTheme.colors.outlineVariant
                                                    }
                                                )
                                            }
                                        }
                                        Text(
                                            text = entry.formattedDateTime,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GymSlutTheme.colors.onSurfaceVariant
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
                                            tint = GymSlutTheme.colors.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { deletingEntry = entry }) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = activeRenderModel.deleteContentDescription,
                                            tint = GymSlutTheme.colors.onSurfaceVariant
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
            message = stringResource(
                R.string.bodyweight_delete_message,
                entry.formattedValue,
                entry.formattedDateTime
            ),
            confirmLabel = stringResource(R.string.action_delete),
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
    val locale = rememberAppLocale()
    val monthLabel = BodyWeightFormatters.formatMonthYear(yearMonth, locale)
    val countLabel = pluralStringResource(R.plurals.bodyweight_entry_count, entryCount, entryCount)
    val expandedStateText = stringResource(
        if (isExpanded) R.string.bodyweight_month_expanded else R.string.bodyweight_month_collapsed
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = expandedStateText
            },
        shape = MaterialTheme.shapes.medium,
        color = GymSlutTheme.colors.surfaceContainerLow,
        border = BorderStroke(1.dp, GymSlutTheme.colors.outlineVariant)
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
                    color = GymSlutTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = GeistMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

private fun BodyWeightUiState.toActiveRenderModel(
    context: android.content.Context,
    locale: java.util.Locale
): MeasurementTabRenderModel = when (selectedTab) {
    BodyMeasurementTab.WEIGHT -> {
        val rowModels = entries.map {
            MeasurementEntryRowModel(
                id = it.id,
                rawValue = it.weightKg,
                formattedValue = BodyWeightFormatters.formatWeightKg(it.weightKg, locale),
                date = it.date,
                time = it.time,
                formattedDateTime = BodyWeightFormatters.formatEpochDateTime(
                    it.measuredAtEpochMs,
                    locale = locale
                ),
                isDayRepresentative = it.isDayRepresentative,
                hasMultipleOnSameDay = it.hasMultipleOnSameDay
            )
        }
        val latestPoint = dailyPoints.lastOrNull()
        val prevPoint = if (dailyPoints.size >= 2) dailyPoints[dailyPoints.lastIndex - 1] else null
        val resolvedExpanded = expandedWeightMonths ?: resolveExpandedHistoryMonths(
            months = rowModels.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        )
        MeasurementTabRenderModel(
            currentValueTitle = context.getString(R.string.bodyweight_weight_current_title),
            latestValueLabel = latestPoint?.let {
                BodyWeightFormatters.formatWeightKg(it.weightKg, locale)
            } ?: latestWeightLabel,
            latestDateLabel = latestPoint?.let {
                BodyWeightFormatters.formatDate(it.date, locale)
            } ?: latestDateLabel,
            latestTrendLabel = latestPoint?.movingAverageKg?.let {
                BodyWeightFormatters.formatTrendKg(it, locale)
            } ?: latestTrendLabel,
            deltaLabel = if (latestPoint != null && prevPoint != null) {
                BodyWeightFormatters.formatDeltaKg(latestPoint.weightKg - prevPoint.weightKg, locale)
            } else {
                deltaLabel
            },
            seriesDeltaLabel = null,
            validDaysCount = validDaysCount,
            primaryButtonLabel = context.getString(R.string.bodyweight_weight_primary_action),
            chartPoints = dailyPoints.map { point ->
                TrendChartPoint(
                    label = BodyWeightFormatters.formatShortDate(point.date, locale),
                    dailyValue = point.weightKg,
                    movingAverage = point.movingAverageKg
                )
            },
            dailyLegendLabel = context.getString(R.string.bodyweight_weight_daily_legend),
            chartEmptyStateText = context.getString(R.string.bodyweight_weight_chart_empty),
            unitSuffix = "kg",
            historySectionTitle = context.getString(R.string.bodyweight_weight_history_title),
            historySectionSubtitle = context.getString(R.string.bodyweight_weight_history_subtitle),
            emptyHistoryTitle = context.getString(R.string.bodyweight_weight_empty_title),
            emptyHistorySubtitle = context.getString(R.string.bodyweight_weight_empty_subtitle),
            editContentDescription = context.getString(R.string.bodyweight_weight_edit_cd),
            deleteContentDescription = context.getString(R.string.bodyweight_weight_delete_cd),
            dialogCreateTitle = context.getString(R.string.bodyweight_weight_dialog_create_title),
            dialogEditTitle = context.getString(R.string.bodyweight_weight_dialog_edit_title),
            dialogGuideText = context.getString(R.string.bodyweight_weight_dialog_guide),
            fieldLabel = context.getString(R.string.bodyweight_weight_field_label),
            fieldPlaceholder = context.getString(R.string.bodyweight_weight_field_placeholder),
            deleteDialogTitle = context.getString(R.string.bodyweight_weight_delete_dialog_title),
            entries = rowModels,
            expandedMonths = resolvedExpanded
        )
    }

    BodyMeasurementTab.WAIST -> {
        val rowModels = waistEntries.map {
            MeasurementEntryRowModel(
                id = it.id,
                rawValue = it.circumferenceCm,
                formattedValue = BodyWeightFormatters.formatWaistCm(it.circumferenceCm, locale),
                date = it.date,
                time = it.time,
                formattedDateTime = BodyWeightFormatters.formatEpochDateTime(
                    it.measuredAtEpochMs,
                    locale = locale
                ),
                isDayRepresentative = it.isDayRepresentative,
                hasMultipleOnSameDay = it.hasMultipleOnSameDay
            )
        }
        val latestPoint = waistDailyPoints.lastOrNull()
        val prevPoint = if (waistDailyPoints.size >= 2) waistDailyPoints[waistDailyPoints.lastIndex - 1] else null
        val firstPoint = if (waistDailyPoints.size >= 2) waistDailyPoints.first() else null
        val resolvedExpanded = expandedWaistMonths ?: resolveExpandedHistoryMonths(
            months = rowModels.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        )
        MeasurementTabRenderModel(
            currentValueTitle = context.getString(R.string.bodyweight_waist_current_title),
            latestValueLabel = latestPoint?.let {
                BodyWeightFormatters.formatWaistCm(it.value, locale)
            } ?: latestWaistLabel,
            latestDateLabel = latestPoint?.let {
                BodyWeightFormatters.formatDate(it.date, locale)
            } ?: latestWaistDateLabel,
            latestTrendLabel = latestPoint?.movingAverage?.let {
                BodyWeightFormatters.formatTrendCm(it, locale)
            } ?: latestWaistTrendLabel,
            deltaLabel = if (latestPoint != null && prevPoint != null) {
                BodyWeightFormatters.formatDeltaCm(latestPoint.value - prevPoint.value, locale)
            } else {
                waistDeltaLabel
            },
            seriesDeltaLabel = if (latestPoint != null && firstPoint != null) {
                BodyWeightFormatters.formatDeltaCm(latestPoint.value - firstPoint.value, locale)
            } else {
                waistSeriesDeltaLabel
            },
            validDaysCount = waistValidDaysCount,
            primaryButtonLabel = context.getString(R.string.bodyweight_waist_primary_action),
            chartPoints = waistDailyPoints.map { point ->
                TrendChartPoint(
                    label = BodyWeightFormatters.formatShortDate(point.date, locale),
                    dailyValue = point.value,
                    movingAverage = point.movingAverage
                )
            },
            dailyLegendLabel = context.getString(R.string.bodyweight_waist_daily_legend),
            chartEmptyStateText = context.getString(R.string.bodyweight_waist_chart_empty),
            unitSuffix = "cm",
            historySectionTitle = context.getString(R.string.bodyweight_waist_history_title),
            historySectionSubtitle = context.getString(R.string.bodyweight_waist_history_subtitle),
            emptyHistoryTitle = context.getString(R.string.bodyweight_waist_empty_title),
            emptyHistorySubtitle = context.getString(R.string.bodyweight_waist_empty_subtitle),
            editContentDescription = context.getString(R.string.bodyweight_waist_edit_cd),
            deleteContentDescription = context.getString(R.string.bodyweight_waist_delete_cd),
            dialogCreateTitle = context.getString(R.string.bodyweight_waist_dialog_create_title),
            dialogEditTitle = context.getString(R.string.bodyweight_waist_dialog_edit_title),
            dialogGuideText = context.getString(R.string.bodyweight_waist_dialog_guide),
            fieldLabel = context.getString(R.string.bodyweight_waist_field_label),
            fieldPlaceholder = context.getString(R.string.bodyweight_waist_field_placeholder),
            deleteDialogTitle = context.getString(R.string.bodyweight_waist_delete_dialog_title),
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
    val locale = rememberAppLocale()
    var valueInput by remember(editingEntry?.id, createTitle) {
        mutableStateOf(
            editingEntry?.let { BodyWeightFormatters.formatInputWeight(it.rawValue, locale) }.orEmpty()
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
                    color = GymSlutTheme.colors.surfaceContainerLow,
                    border = BorderStroke(spacing.hairline, GymSlutTheme.colors.outlineVariant)
                ) {
                    Text(
                        text = guideText,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant,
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
                    color = GymSlutTheme.colors.outlineVariant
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
                                Text(stringResource(R.string.bodyweight_form_date_label))
                            }
                            Text(
                                text = BodyWeightFormatters.formatDate(selectedDate, locale),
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
                                Text(stringResource(R.string.bodyweight_form_time_label))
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
                Text(
                    stringResource(
                        if (editingEntry == null) R.string.action_save else R.string.bodyweight_form_update_action
                    )
                )
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.action_cancel),
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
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
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showDatePicker = false }) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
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
            title = stringResource(R.string.bodyweight_time_picker_title),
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
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showTimePicker = false }) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        )
    }
}
