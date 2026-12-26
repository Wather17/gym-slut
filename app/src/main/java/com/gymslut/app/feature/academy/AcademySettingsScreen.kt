package com.gymslut.app.feature.academy

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.preferences.AcademyPreferences
import java.time.LocalTime
import kotlin.math.roundToInt

private val DAILY_NEW_PRESETS = listOf(5, 10, 15, 20, 30)
private val RETENTION_PRESETS = listOf(80, 85, 90, 95)
private val REMINDER_TIME_PRESETS = listOf(
    LocalTime.of(8, 0),
    LocalTime.of(12, 0),
    LocalTime.of(18, 0),
    LocalTime.of(20, 0),
    LocalTime.of(21, 0)
)

@Composable
fun AcademySettingsScreen(
    viewModel: AcademySettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setReminderEnabled(true)
        } else {
            viewModel.reportReminderPermissionDenied()
        }
    }
    val onToggleReminder: (Boolean) -> Unit = { enabled ->
        if (enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setReminderEnabled(enabled)
        }
    }

    AcademySettingsScreenContent(
        state = state,
        onSetDailyNewLimit = viewModel::setDailyNewLimit,
        onStepDailyNewLimit = viewModel::stepDailyNewLimit,
        onSetDesiredRetentionPercent = viewModel::setDesiredRetentionPercent,
        onStepDesiredRetentionPercent = viewModel::stepDesiredRetentionPercent,
        onToggleReminder = onToggleReminder,
        onSetReminderTime = viewModel::setReminderTime,
        onResetDefaults = viewModel::resetToDefaults,
        onClearFeedback = viewModel::clearFeedback,
        onClearError = viewModel::clearError
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AcademySettingsScreenContent(
    state: AcademySettingsUiState,
    onSetDailyNewLimit: (Int) -> Unit,
    onStepDailyNewLimit: (Int) -> Unit,
    onSetDesiredRetentionPercent: (Int) -> Unit,
    onStepDesiredRetentionPercent: (Int) -> Unit,
    onResetDefaults: () -> Unit,
    onToggleReminder: (Boolean) -> Unit = {},
    onSetReminderTime: (LocalTime) -> Unit = {},
    onClearFeedback: () -> Unit = {},
    onClearError: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    var showReminderTimePicker by remember { mutableStateOf(false) }

    val feedbackToShow = when {
        state.feedbackMessageRes != null && state.feedbackMessageArg != null ->
            stringResource(state.feedbackMessageRes, state.feedbackMessageArg)
        state.feedbackMessageRes != null ->
            stringResource(state.feedbackMessageRes)
        else -> state.feedbackMessage
    }
    val errorToShow = state.errorMessageRes?.let { stringResource(it) } ?: state.errorMessage

    LaunchedEffect(feedbackToShow) {
        val msg = feedbackToShow ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearFeedback()
    }

    LaunchedEffect(errorToShow) {
        val msg = errorToShow ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearError()
    }

    Scaffold(
        containerColor = GymSlutTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(GymSlutTheme.colors.background),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                GymSlutSectionHeader(
                    title = stringResource(R.string.academy_settings_pace_title),
                    subtitle = stringResource(R.string.academy_settings_pace_subtitle)
                )
            }

            item {
                val dailyNewSliderCd = stringResource(
                    R.string.academy_settings_daily_new_slider_cd,
                    state.dailyNewLimit
                )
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_settings_daily_new_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.academy_settings_daily_new_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${state.dailyNewLimit}",
                                style = numeric.metricLarge,
                                color = GymSlutTheme.colors.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            IconButton(
                                onClick = { onStepDailyNewLimit(-1) },
                                enabled = state.dailyNewLimit > AcademyPreferences.MIN_DAILY_NEW_LIMIT
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = stringResource(R.string.academy_settings_daily_new_decrease_cd)
                                )
                            }
                            Slider(
                                value = state.dailyNewLimit.toFloat(),
                                onValueChange = { onSetDailyNewLimit(it.roundToInt()) },
                                valueRange = AcademyPreferences.MIN_DAILY_NEW_LIMIT.toFloat()..
                                    AcademyPreferences.MAX_DAILY_NEW_LIMIT.toFloat(),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics {
                                        contentDescription = dailyNewSliderCd
                                    }
                            )
                            IconButton(
                                onClick = { onStepDailyNewLimit(1) },
                                enabled = state.dailyNewLimit < AcademyPreferences.MAX_DAILY_NEW_LIMIT
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.academy_settings_daily_new_increase_cd)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            DAILY_NEW_PRESETS.forEach { preset ->
                                GymSlutFilterChip(
                                    selected = state.dailyNewLimit == preset,
                                    onClick = { onSetDailyNewLimit(preset) },
                                    label = stringResource(R.string.academy_settings_daily_new_preset, preset)
                                )
                            }
                        }
                    }
                }
            }

            item {
                val retentionSliderCd = stringResource(
                    R.string.academy_settings_retention_slider_cd,
                    state.desiredRetentionPercent
                )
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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_settings_retention_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.academy_settings_retention_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${state.desiredRetentionPercent}%",
                                style = numeric.metricLarge,
                                color = GymSlutTheme.colors.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            IconButton(
                                onClick = { onStepDesiredRetentionPercent(-1) },
                                enabled = state.desiredRetentionPercent > AcademySettingsViewModel.MIN_RETENTION_PERCENT
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = stringResource(R.string.academy_settings_retention_decrease_cd)
                                )
                            }
                            Slider(
                                value = state.desiredRetentionPercent.toFloat(),
                                onValueChange = { onSetDesiredRetentionPercent(it.roundToInt()) },
                                valueRange = AcademySettingsViewModel.MIN_RETENTION_PERCENT.toFloat()..
                                    AcademySettingsViewModel.MAX_RETENTION_PERCENT.toFloat(),
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics {
                                        contentDescription = retentionSliderCd
                                    }
                            )
                            IconButton(
                                onClick = { onStepDesiredRetentionPercent(1) },
                                enabled = state.desiredRetentionPercent < AcademySettingsViewModel.MAX_RETENTION_PERCENT
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.academy_settings_retention_increase_cd)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            RETENTION_PRESETS.forEach { preset ->
                                GymSlutFilterChip(
                                    selected = state.desiredRetentionPercent == preset,
                                    onClick = { onSetDesiredRetentionPercent(preset) },
                                    label = "$preset%"
                                )
                            }
                        }
                    }
                }
            }

            item {
                GymSlutSectionHeader(
                    title = stringResource(R.string.academy_reminder_section_title),
                    subtitle = stringResource(R.string.academy_reminder_section_subtitle)
                )
            }

            item {
                val toggleCd = stringResource(R.string.academy_reminder_toggle_cd)
                val formattedTime = "%02d:%02d".format(state.reminderTime.hour, state.reminderTime.minute)
                val statusSubtitle = if (state.reminderEnabled && state.reminderNextOccurrenceLabel != null) {
                    stringResource(R.string.academy_reminder_next_occurrence, state.reminderNextOccurrenceLabel)
                } else {
                    stringResource(R.string.academy_reminder_disabled_status)
                }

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
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_reminder_toggle_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = statusSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.reminderEnabled,
                                onCheckedChange = onToggleReminder,
                                modifier = Modifier.semantics {
                                    contentDescription = toggleCd
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_reminder_time_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = formattedTime,
                                    style = numeric.metricMedium,
                                    color = GymSlutTheme.colors.primary
                                )
                            }
                            GymSlutSecondaryButton(onClick = { showReminderTimePicker = true }) {
                                Text(stringResource(R.string.academy_reminder_time_change))
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            REMINDER_TIME_PRESETS.forEach { preset ->
                                val label = "%02d:%02d".format(preset.hour, preset.minute)
                                GymSlutFilterChip(
                                    selected = state.reminderTime.hour == preset.hour &&
                                        state.reminderTime.minute == preset.minute,
                                    onClick = { onSetReminderTime(preset) },
                                    label = label
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.academy_reminder_permission_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                GymSlutSecondaryButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.academy_settings_reset_defaults))
                }
            }
        }
    }

    if (showReminderTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = state.reminderTime.hour,
            initialMinute = state.reminderTime.minute,
            is24Hour = true
        )
        GymSlutDialog(
            onDismissRequest = { showReminderTimePicker = false },
            title = stringResource(R.string.academy_reminder_time_picker_title),
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                GymSlutPrimaryButton(onClick = {
                    onSetReminderTime(LocalTime.of(timePickerState.hour, timePickerState.minute))
                    showReminderTimePicker = false
                }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showReminderTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
