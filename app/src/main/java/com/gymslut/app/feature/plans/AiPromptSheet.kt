package com.gymslut.app.feature.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomSheet
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutInsetSurface
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.workout.AiPromptOptions
import com.gymslut.app.core.workout.AiPromptPreviewStats
import com.gymslut.app.core.workout.HistoryWindow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiPromptSheet(
    options: AiPromptOptions,
    previewStats: AiPromptPreviewStats?,
    activePlanName: String?,
    onSelectWindow: (HistoryWindow) -> Unit,
    onToggleIncludeActivePlan: (Boolean) -> Unit,
    onToggleIncludeLoadAndSignals: (Boolean) -> Unit,
    onCopyPrompt: () -> Unit,
    onDismiss: () -> Unit
) {
    GymSlutBottomSheet(onDismissRequest = onDismiss) {
        AiPromptSheetContent(
            options = options,
            previewStats = previewStats,
            activePlanName = activePlanName,
            onSelectWindow = onSelectWindow,
            onToggleIncludeActivePlan = onToggleIncludeActivePlan,
            onToggleIncludeLoadAndSignals = onToggleIncludeLoadAndSignals,
            onCopyPrompt = onCopyPrompt,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiPromptSheetContent(
    options: AiPromptOptions,
    previewStats: AiPromptPreviewStats?,
    activePlanName: String?,
    onSelectWindow: (HistoryWindow) -> Unit,
    onToggleIncludeActivePlan: (Boolean) -> Unit,
    onToggleIncludeLoadAndSignals: (Boolean) -> Unit,
    onCopyPrompt: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                text = stringResource(R.string.plans_ai_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.plans_ai_sheet_description),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                text = stringResource(R.string.plans_ai_sheet_window_label),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                WindowChip(
                    label = stringResource(R.string.plans_ai_window_none),
                    selected = options.historyWindow == HistoryWindow.NONE,
                    onClick = { onSelectWindow(HistoryWindow.NONE) },
                    modifier = Modifier.testTag("ai_prompt_window_none")
                )
                WindowChip(
                    label = stringResource(R.string.plans_ai_window_2w),
                    selected = options.historyWindow == HistoryWindow.TWO_WEEKS,
                    onClick = { onSelectWindow(HistoryWindow.TWO_WEEKS) },
                    modifier = Modifier.testTag("ai_prompt_window_2w")
                )
                WindowChip(
                    label = stringResource(R.string.plans_ai_window_4w),
                    selected = options.historyWindow == HistoryWindow.FOUR_WEEKS,
                    onClick = { onSelectWindow(HistoryWindow.FOUR_WEEKS) },
                    modifier = Modifier.testTag("ai_prompt_window_4w")
                )
                WindowChip(
                    label = stringResource(R.string.plans_ai_window_8w),
                    selected = options.historyWindow == HistoryWindow.EIGHT_WEEKS,
                    onClick = { onSelectWindow(HistoryWindow.EIGHT_WEEKS) },
                    modifier = Modifier.testTag("ai_prompt_window_8w")
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            val hasActivePlan = activePlanName != null
            AiPromptToggleRow(
                title = stringResource(R.string.plans_ai_option_active_plan_title),
                subtitle = if (activePlanName != null) {
                    stringResource(R.string.plans_ai_option_active_plan_subtitle, activePlanName)
                } else {
                    stringResource(R.string.plans_ai_option_active_plan_empty)
                },
                checked = hasActivePlan && options.includeActivePlan,
                enabled = hasActivePlan,
                onCheckedChange = onToggleIncludeActivePlan,
                modifier = Modifier.testTag("ai_prompt_toggle_active_plan")
            )
            AiPromptToggleRow(
                title = stringResource(R.string.plans_ai_option_signals_title),
                subtitle = stringResource(R.string.plans_ai_option_signals_subtitle),
                checked = options.includeLoadAndSignals,
                enabled = options.historyWindow != HistoryWindow.NONE,
                onCheckedChange = onToggleIncludeLoadAndSignals,
                modifier = Modifier.testTag("ai_prompt_toggle_signals")
            )
        }

        GymSlutInsetSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs)
            ) {
                val stats = previewStats
                when {
                    options.historyWindow == HistoryWindow.NONE -> {
                        Text(
                            text = stringResource(R.string.plans_ai_preview_catalog_only),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    stats == null || stats.sessionCount == 0 -> {
                        Text(
                            text = stringResource(R.string.plans_ai_preview_empty_window),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.plans_ai_preview_summary_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        val sessionsText = pluralStringResource(
                            R.plurals.plans_ai_preview_sessions,
                            stats.sessionCount,
                            stats.sessionCount
                        )
                        val setsText = pluralStringResource(
                            R.plurals.plans_ai_preview_working_sets,
                            stats.workingSetCount,
                            stats.workingSetCount
                        )
                        val line = buildString {
                            append(sessionsText)
                            append(" • ")
                            append(setsText)
                            if (options.includeLoadAndSignals && stats.discomfortExerciseCount > 0) {
                                append(" • ")
                                append(
                                    pluralStringResource(
                                        R.plurals.plans_ai_preview_discomfort,
                                        stats.discomfortExerciseCount,
                                        stats.discomfortExerciseCount
                                    )
                                )
                            }
                        }
                        Text(
                            text = line,
                            style = GymSlutTheme.numericTypography.metricSmall,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GymSlutTextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("ai_prompt_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            GymSlutPrimaryButton(
                onClick = onCopyPrompt,
                modifier = Modifier.testTag("ai_prompt_copy_button")
            ) {
                Text(text = stringResource(R.string.plans_ai_sheet_copy_action))
            }
        }
    }
}

@Composable
private fun WindowChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GymSlutFilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier
    )
}

@Composable
private fun AiPromptToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = GymSlutTheme.colors
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}
