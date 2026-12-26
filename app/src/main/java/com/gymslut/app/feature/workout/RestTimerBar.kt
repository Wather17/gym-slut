package com.gymslut.app.feature.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.localization.CatalogLocalization
import java.util.Locale

@Composable
fun RestTimerBar(
    state: RestTimerState,
    onSubtract15s: () -> Unit,
    onAdd15s: () -> Unit,
    onTogglePause: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.isActive) return

    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val displayExerciseName = CatalogLocalization.localizeExerciseSnapshotName(
        name = state.exerciseName,
        locale = locale
    )

    GymSlutCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        containerColor = GymSlutTheme.colors.surfaceContainerHigh,
        borderColor = GymSlutTheme.colors.primary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = spacing.sm)
                ) {
                    Text(
                        text = stringResource(
                            if (state.isPaused) {
                                R.string.rest_timer_status_paused
                            } else {
                                R.string.rest_timer_status_active
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.primary
                    )
                    Text(
                        text = displayExerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatCountdown(state.remainingSeconds),
                    style = numeric.timerDisplay,
                    color = GymSlutTheme.colors.primary
                )
            }

            val isLargeFont = LocalDensity.current.fontScale >= 1.3f
            if (isLargeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GymSlutPrimaryButton(
                            onClick = onTogglePause,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm)
                        ) {
                            Text(
                                text = stringResource(
                                    if (state.isPaused) {
                                        R.string.rest_timer_action_resume
                                    } else {
                                        R.string.rest_timer_action_pause
                                    }
                                ),
                                maxLines = 1
                            )
                        }
                        GymSlutTextButton(
                            onClick = onSkip,
                            contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm)
                        ) {
                            Text(
                                text = stringResource(R.string.rest_timer_action_skip),
                                color = GymSlutTheme.colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = onSubtract15s,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                        ) {
                            Text(
                                text = stringResource(R.string.rest_timer_subtract_15s),
                                style = numeric.metricSmall,
                                maxLines = 1
                            )
                        }
                        GymSlutSecondaryButton(
                            onClick = onAdd15s,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                        ) {
                            Text(
                                text = stringResource(R.string.rest_timer_add_15s),
                                style = numeric.metricSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GymSlutSecondaryButton(
                        onClick = onSubtract15s,
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Text(
                            text = stringResource(R.string.rest_timer_subtract_15s),
                            style = numeric.metricSmall,
                            maxLines = 1
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = onAdd15s,
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Text(
                            text = stringResource(R.string.rest_timer_add_15s),
                            style = numeric.metricSmall,
                            maxLines = 1
                        )
                    }
                    GymSlutPrimaryButton(
                        onClick = onTogglePause,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm)
                    ) {
                        Text(
                            text = stringResource(
                                if (state.isPaused) {
                                    R.string.rest_timer_action_resume
                                } else {
                                    R.string.rest_timer_action_pause
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GymSlutTextButton(
                        onClick = onSkip,
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Text(
                            text = stringResource(R.string.rest_timer_action_skip),
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun formatCountdown(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
