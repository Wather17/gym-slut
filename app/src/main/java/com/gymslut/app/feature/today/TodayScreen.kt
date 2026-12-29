package com.gymslut.app.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.time.WeekdayLabels
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.feature.academy.AcademyTodayDueCard
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.bodyweight.BodyWeightShortcutCard
import com.gymslut.app.feature.health.HealthTodayCard
import com.gymslut.app.feature.meals.MealTodaySummaryCard
import com.gymslut.app.feature.meals.MealTodaySummaryState
import com.gymslut.app.feature.meals.MealTodaySummaryViewModel

@Composable
fun TodayScreen(
    onNavigateToPlans: () -> Unit,
    onNavigateToMeals: () -> Unit = onNavigateToPlans,
    onOpenActiveSession: (Long) -> Unit,
    onOpenBodyWeight: () -> Unit = {},
    onOpenAcademy: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
    mealTodaySummaryViewModel: MealTodaySummaryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val todayDietState by mealTodaySummaryViewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        mealTodaySummaryViewModel.refreshDate()
        onPauseOrDispose {}
    }

    TodayScreenContent(
        state = state,
        onNavigateToPlans = onNavigateToPlans,
        onOpenActiveSession = onOpenActiveSession,
        onOpenBodyWeight = onOpenBodyWeight,
        onOpenAcademy = onOpenAcademy,
        onOpenHealth = onOpenHealth,
        onQuickAddHydration = viewModel::addQuickHydration,
        todayDietState = todayDietState,
        onOpenMeals = onNavigateToMeals,
        onStartWorkout = { templateId ->
            viewModel.startWorkout(templateId, onOpenActiveSession)
        },
        onDiscardAndStartWorkout = { openSessionId, newTemplateId ->
            viewModel.discardAndStartWorkout(openSessionId, newTemplateId, onOpenActiveSession)
        },
        onDiscardInProgressSession = viewModel::discardInProgressSession,
        onClearError = viewModel::clearError,
        onSelectDay = viewModel::selectDayOfWeek,
        onResetToToday = viewModel::resetToToday
    )
}

@Composable
internal fun TodayScreenContent(
    state: TodayUiState,
    onNavigateToPlans: () -> Unit,
    onOpenActiveSession: (Long) -> Unit,
    onOpenBodyWeight: () -> Unit = {},
    onOpenAcademy: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    onQuickAddHydration: (Int) -> Unit = {},
    todayDietState: MealTodaySummaryState = MealTodaySummaryState(),
    onOpenMeals: () -> Unit = {},
    onStartWorkout: (Long) -> Unit,
    onDiscardAndStartWorkout: (openSessionId: Long, newTemplateId: Long) -> Unit,
    onDiscardInProgressSession: (Long) -> Unit,
    onClearError: () -> Unit = {},
    onSelectDay: (Int) -> Unit = {},
    onResetToToday: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val context = LocalContext.current
    var showOtherWorkoutsDialog by remember { mutableStateOf(false) }
    var pendingTemplateToStart by remember { mutableStateOf<WorkoutTemplateEntity?>(null) }
    var pendingDiscardSession by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    val hasInProgressSession = state.inProgressSession != null
    var scheduledExercisesExpanded by remember(
        state.scheduledTemplate?.id,
        state.selectedDayOfWeek,
        hasInProgressSession
    ) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val resolvedError = state.errorMessageRes?.let { stringResource(it) } ?: state.errorMessage

    LaunchedEffect(resolvedError) {
        val message = resolvedError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearError()
    }

    fun handleStartTemplate(template: WorkoutTemplateEntity) {
        if (state.inProgressSession != null) {
            pendingTemplateToStart = template
        } else {
            onStartWorkout(template.id)
        }
    }

    val activePlan = state.activePlan
    val isPreviewingOtherDay = state.isPreviewingOtherDay
    if (state.isLoading && activePlan == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GymSlutTheme.colors.background),
            contentAlignment = Alignment.TopCenter
        ) {
            GymSlutLoadingState(
                rows = 3,
                contentDescription = stringResource(R.string.today_loading_cd)
            )
        }
        return
    }
    if (activePlan == null) {
        GymSlutEmptyState(
            title = stringResource(R.string.today_empty_title),
            description = stringResource(R.string.today_empty_description),
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                Column(verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.md)) {
                    GymSlutPrimaryButton(onClick = onNavigateToPlans) {
                        Text(stringResource(R.string.today_go_to_plans))
                    }
                    state.healthCardState?.let { healthCard ->
                        HealthTodayCard(
                            state = healthCard,
                            onClick = onOpenHealth,
                            onQuickAddHydration = onQuickAddHydration
                        )
                    }
                    if (state.academyDueCount > 0) {
                        AcademyTodayDueCard(
                            dueCount = state.academyDueCount,
                            onClick = onOpenAcademy
                        )
                    }
                    if (todayDietState.plan != null) {
                        MealTodaySummaryCard(todayDietState, onOpenMeals)
                    }
                    if (todayDietState.plan == null) {
                        MealTodaySummaryCard(todayDietState, onOpenMeals)
                    }
                }
            }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = GymSlutTheme.colors.background,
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
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = localizedWeekdayFullName(state.todayDayOfWeek).uppercase(locale),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.primary
                )
                Text(
                    text = activePlan.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = GymSlutTheme.colors.onBackground
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                state.weekDays.forEach { day ->
                    val containerColor = if (day.isSelected) {
                        GymSlutTheme.colors.primaryContainer
                    } else {
                        GymSlutTheme.colors.surface
                    }
                    val borderColor = if (day.isToday || day.isSelected) {
                        GymSlutTheme.colors.primary
                    } else {
                        GymSlutTheme.colors.outlineVariant
                    }
                    val fullDayName = localizedWeekdayFullName(day.dayOfWeek)
                    val shortDayLabel = localizedWeekdayShortName(day.dayOfWeek, day.shortLabel)
                    val todaySuffix = stringResource(R.string.today_day_cd_today_suffix)
                    val selectedSuffix = stringResource(R.string.today_day_cd_selected_suffix)
                    val restLabel = stringResource(R.string.today_day_rest_label)
                    val selectDayLabel = stringResource(R.string.today_day_select_action)
                    val dayDescription = buildString {
                        append(fullDayName)
                        if (day.isToday) append(todaySuffix)
                        if (day.isSelected) append(selectedSuffix)
                        append(", ")
                        append(day.workoutName ?: restLabel)
                    }
                    com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.RadioButton) {
                                onSelectDay(day.dayOfWeek)
                            }
                            .clearAndSetSemantics {
                                contentDescription = dayDescription
                                selected = day.isSelected
                                role = Role.RadioButton
                                onClick(label = selectDayLabel) {
                                    onSelectDay(day.dayOfWeek)
                                    true
                                }
                            },
                        containerColor = containerColor,
                        borderColor = borderColor
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.sm, horizontal = spacing.xxs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                        ) {
                            Text(
                                text = shortDayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (day.isToday || day.isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (day.isSelected) {
                                    GymSlutTheme.colors.onPrimaryContainer
                                } else {
                                    GymSlutTheme.colors.onSurfaceVariant
                                },
                                maxLines = 1
                            )
                            Text(
                                text = if (day.workoutName != null) "•" else "—",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (day.workoutName != null) {
                                    if (day.isSelected) {
                                        GymSlutTheme.colors.onPrimaryContainer
                                    } else {
                                        GymSlutTheme.colors.primary
                                    }
                                } else {
                                    GymSlutTheme.colors.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        state.inProgressSession?.let { openSession ->
            item {
                GymSlutAccentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        var showSessionMenu by remember(openSession.id) { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GymSlutStatusBadge(
                                text = stringResource(R.string.today_in_progress_badge),
                                containerColor = GymSlutTheme.colors.secondary,
                                contentColor = GymSlutTheme.colors.onSecondary,
                                borderColor = GymSlutTheme.colors.secondary
                            )
                            Box {
                                IconButton(
                                    onClick = { showSessionMenu = true },
                                    modifier = Modifier.semantics {
                                        contentDescription = context.getString(R.string.today_session_options_cd)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = null,
                                        tint = GymSlutTheme.colors.onSecondaryContainer
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSessionMenu,
                                    onDismissRequest = { showSessionMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.today_discard),
                                                color = GymSlutTheme.colors.error
                                            )
                                        },
                                        onClick = {
                                            showSessionMenu = false
                                            pendingDiscardSession = openSession
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            text = openSession.workoutNameSnapshot,
                            style = MaterialTheme.typography.titleLarge,
                            color = GymSlutTheme.colors.onSecondaryContainer
                        )
                        GymSlutPrimaryButton(
                            onClick = { onOpenActiveSession(openSession.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.today_resume_workout))
                        }
                    }
                }
            }
        }

        item {
            val scheduled = state.scheduledTemplate
            if (scheduled != null) {
                GymSlutCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isPreviewingOtherDay) {
                        GymSlutTheme.colors.outlineVariant
                    } else {
                        GymSlutTheme.colors.primary
                    }
                ) {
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
                                text = if (isPreviewingOtherDay) {
                                    stringResource(
                                        R.string.today_preview_label,
                                        localizedWeekdayFullName(state.selectedDayOfWeek).uppercase(locale)
                                    )
                                } else {
                                    stringResource(R.string.today_workout_label)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = GymSlutTheme.colors.primary
                            )
                            if (state.scheduledExercises.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.today_exercise_count_short,
                                        state.scheduledExercises.size
                                    ),
                                    style = numeric.metricSmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = scheduled.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        val visibleExerciseCount = when {
                            scheduledExercisesExpanded -> state.scheduledExercises.size
                            hasInProgressSession -> 0
                            else -> minOf(3, state.scheduledExercises.size)
                        }
                        if (state.scheduledExercises.isEmpty()) {
                            Text(
                                text = stringResource(R.string.today_no_exercises_in_template),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        } else {
                            HorizontalDivider(
                                thickness = spacing.hairline,
                                color = GymSlutTheme.colors.outlineVariant
                            )
                            state.scheduledExercises.take(visibleExerciseCount).forEach { ex ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = CatalogLocalization.localizeExerciseSnapshotName(
                                            name = ex.exerciseName,
                                            locale = locale
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GymSlutTheme.colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = spacing.sm)
                                    )
                                    Text(
                                        text = ExerciseMetricsFormatter.formatPrescription(ex, includeRest = false),
                                        style = numeric.metricSmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                            if (state.scheduledExercises.isNotEmpty() && (state.scheduledExercises.size > 3 || hasInProgressSession)) {
                                val isExpanded = scheduledExercisesExpanded
                                val remaining = (state.scheduledExercises.size - visibleExerciseCount).coerceAtLeast(0)
                                GymSlutTextButton(
                                    onClick = { scheduledExercisesExpanded = !scheduledExercisesExpanded },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            stateDescription = context.getString(
                                                if (isExpanded) R.string.today_exercises_expanded else R.string.today_exercises_collapsed
                                            )
                                        }
                                ) {
                                    Text(
                                        text = when {
                                            isExpanded -> stringResource(R.string.today_collapse_exercises)
                                            hasInProgressSession -> pluralStringResource(
                                                R.plurals.today_show_scheduled_exercises,
                                                state.scheduledExercises.size,
                                                state.scheduledExercises.size
                                            )
                                            else -> pluralStringResource(
                                                R.plurals.today_show_more_exercises,
                                                remaining,
                                                remaining
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(spacing.xs))
                        if (isPreviewingOtherDay) {
                            GymSlutTextButton(
                                onClick = onResetToToday,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.today_back_to_today))
                            }
                        } else {
                            GymSlutPrimaryButton(
                                onClick = { handleStartTemplate(scheduled) },
                                enabled = state.scheduledExercises.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.today_start_workout))
                            }
                        }
                    }
                }
            } else {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Text(
                            text = if (isPreviewingOtherDay) {
                                stringResource(
                                    R.string.today_rest_preview_label,
                                    localizedWeekdayFullName(state.selectedDayOfWeek).uppercase(locale)
                                )
                            } else {
                                stringResource(R.string.today_rest_scheduled_label)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.today_rest_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = if (isPreviewingOtherDay) {
                                stringResource(R.string.today_rest_preview_description)
                            } else {
                                stringResource(R.string.today_rest_description)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        if (isPreviewingOtherDay) {
                            GymSlutTextButton(
                                onClick = onResetToToday,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.today_back_to_today))
                            }
                        }
                    }
                }
            }
        }

        if (state.allTemplates.isNotEmpty()) {
            item {
                GymSlutSecondaryButton(
                    onClick = { showOtherWorkoutsDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.today_choose_other_workout))
                }
            }
        } else {
            item {
                GymSlutSecondaryButton(
                    onClick = onNavigateToPlans,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.today_configure_in_plans))
                }
            }
        }

        state.healthCardState?.let { healthCard ->
            item {
                HealthTodayCard(
                    state = healthCard,
                    onClick = onOpenHealth,
                    onQuickAddHydration = onQuickAddHydration
                )
            }
        }

        if (state.academyDueCount > 0) {
            item {
                AcademyTodayDueCard(
                    dueCount = state.academyDueCount,
                    onClick = onOpenAcademy
                )
            }
        }

        item {
            val localizedWeightSummary = state.effectiveToday?.let { today ->
                BodyWeightFormatters.formatCompactSummary(state.bodyWeights, today, locale = locale)
            } ?: state.bodyWeightSummary
            val localizedWaistSummary = state.effectiveToday?.let { today ->
                BodyWeightFormatters.formatCompactWaistSummary(state.waistMeasurements, today, locale = locale)
            } ?: state.waistSummary
            BodyWeightShortcutCard(
                subtitle = BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                    weightSummary = localizedWeightSummary,
                    waistSummary = localizedWaistSummary,
                    emptyFallback = stringResource(R.string.today_body_measurements_empty),
                    locale = locale
                ),
                onClick = onOpenBodyWeight
            )
        }

        if (todayDietState.plan != null) {
            item {
                MealTodaySummaryCard(todayDietState, onOpenMeals)
            }
        }


        if (todayDietState.plan == null) {
            item {
                MealTodaySummaryCard(todayDietState, onOpenMeals)
            }
        }
    }
    }

    if (showOtherWorkoutsDialog) {
        GymSlutDialog(
            onDismissRequest = { showOtherWorkoutsDialog = false },
            title = stringResource(R.string.today_choose_other_workout),
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    items(state.allTemplates, key = { it.id }) { template ->
                        val exerciseCount = state.templateExerciseCounts[template.id] ?: 0
                        val hasExercises = exerciseCount > 0
                        GymSlutCard(
                            onClick = {
                                if (hasExercises) {
                                    showOtherWorkoutsDialog = false
                                    handleStartTemplate(template)
                                }
                            },
                            enabled = hasExercises,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                            ) {
                                Text(
                                    text = template.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hasExercises) {
                                        GymSlutTheme.colors.onSurface
                                    } else {
                                        GymSlutTheme.colors.onSurfaceVariant
                                    }
                                )
                                if (!hasExercises) {
                                    Text(
                                        text = stringResource(R.string.today_template_no_exercises),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { showOtherWorkoutsDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        )
    }

    pendingTemplateToStart?.let { newTemplate ->
        val openSession = state.inProgressSession
        GymSlutConfirmDialog(
            onDismissRequest = { pendingTemplateToStart = null },
            title = stringResource(R.string.today_dialog_in_progress_title),
            message = stringResource(
                R.string.today_dialog_in_progress_message,
                openSession?.workoutNameSnapshot ?: "",
                newTemplate.name
            ),
            confirmLabel = stringResource(R.string.today_dialog_discard_and_start),
            isDestructive = true,
            onConfirm = {
                pendingTemplateToStart = null
                if (openSession != null) {
                    onDiscardAndStartWorkout(openSession.id, newTemplate.id)
                }
            }
        )
    }

    pendingDiscardSession?.let { sessionToDiscard ->
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDiscardSession = null },
            title = stringResource(R.string.today_dialog_discard_title),
            message = stringResource(
                R.string.today_dialog_discard_message,
                sessionToDiscard.workoutNameSnapshot
            ),
            confirmLabel = stringResource(R.string.today_discard),
            isDestructive = true,
            onConfirm = {
                pendingDiscardSession = null
                onDiscardInProgressSession(sessionToDiscard.id)
            }
        )
    }
}

@Composable
private fun localizedWeekdayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> stringResource(R.string.today_weekday_full_1)
    2 -> stringResource(R.string.today_weekday_full_2)
    3 -> stringResource(R.string.today_weekday_full_3)
    4 -> stringResource(R.string.today_weekday_full_4)
    5 -> stringResource(R.string.today_weekday_full_5)
    6 -> stringResource(R.string.today_weekday_full_6)
    7 -> stringResource(R.string.today_weekday_full_7)
    else -> WeekdayLabels.fullName(dayOfWeek)
}

@Composable
private fun localizedWeekdayShortName(dayOfWeek: Int, fallback: String): String = when (dayOfWeek) {
    1 -> stringResource(R.string.today_weekday_short_1)
    2 -> stringResource(R.string.today_weekday_short_2)
    3 -> stringResource(R.string.today_weekday_short_3)
    4 -> stringResource(R.string.today_weekday_short_4)
    5 -> stringResource(R.string.today_weekday_short_5)
    6 -> stringResource(R.string.today_weekday_short_6)
    7 -> stringResource(R.string.today_weekday_short_7)
    else -> fallback
}
