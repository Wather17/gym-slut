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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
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
import com.gymslut.app.feature.academy.AcademyTodayDueCard
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.bodyweight.BodyWeightShortcutCard
import com.gymslut.app.feature.gamification.GamificationTodayCard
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
    onOpenGamification: () -> Unit = {},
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
        onOpenGamification = onOpenGamification,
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
    onOpenGamification: () -> Unit = {},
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
    var showOtherWorkoutsDialog by remember { mutableStateOf(false) }
    var pendingTemplateToStart by remember { mutableStateOf<WorkoutTemplateEntity?>(null) }
    var pendingDiscardSession by remember { mutableStateOf<WorkoutSessionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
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
                contentDescription = "Carregando treino de hoje"
            )
        }
        return
    }
    if (activePlan == null) {
        GymSlutEmptyState(
            title = "Nenhum plano de treino ativo",
            description = "Crie ou ative um plano de treino para organizar seu cronograma semanal.",
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                Column(verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.md)) {
                    GymSlutPrimaryButton(onClick = onNavigateToPlans) {
                        Text("Ir para Planos")
                    }
                    if (state.academyDueCount > 0) {
                        AcademyTodayDueCard(
                            dueCount = state.academyDueCount,
                            onClick = onOpenAcademy
                        )
                    }
                    val gamificationCard = state.gamificationCardState
                    if (state.gamificationEnabled && gamificationCard != null) {
                        GamificationTodayCard(
                            state = gamificationCard,
                            onClick = onOpenGamification
                        )
                    }
                    state.healthCardState?.let { healthCard ->
                        HealthTodayCard(
                            state = healthCard,
                            onClick = onOpenHealth,
                            onQuickAddHydration = onQuickAddHydration
                        )
                    }
                    MealTodaySummaryCard(todayDietState, onOpenMeals)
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
                    text = WeekdayLabels.fullName(state.todayDayOfWeek).uppercase(),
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
                    val fullDayName = when (day.dayOfWeek) {
                        1 -> "Segunda-feira"
                        2 -> "Terça-feira"
                        3 -> "Quarta-feira"
                        4 -> "Quinta-feira"
                        5 -> "Sexta-feira"
                        6 -> "Sábado"
                        7 -> "Domingo"
                        else -> day.shortLabel
                    }
                    val dayDescription = buildString {
                        append(fullDayName)
                        if (day.isToday) append(", hoje")
                        if (day.isSelected) append(", selecionado")
                        append(", ")
                        append(day.workoutName ?: "Descanso")
                    }
                    Surface(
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
                                onClick(label = "Selecionar dia") {
                                    onSelectDay(day.dayOfWeek)
                                    true
                                }
                            },
                        shape = MaterialTheme.shapes.small,
                        color = containerColor,
                        border = BorderStroke(spacing.hairline, borderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.sm, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = day.shortLabel,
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
                        GymSlutStatusBadge(
                            text = "EM ANDAMENTO",
                            containerColor = GymSlutTheme.colors.secondary,
                            contentColor = GymSlutTheme.colors.onSecondary,
                            borderColor = GymSlutTheme.colors.secondary
                        )
                        Text(
                            text = openSession.workoutNameSnapshot,
                            style = MaterialTheme.typography.titleLarge,
                            color = GymSlutTheme.colors.onSecondaryContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GymSlutPrimaryButton(
                                onClick = { onOpenActiveSession(openSession.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Retomar treino")
                            }
                            GymSlutTextButton(
                                onClick = { pendingDiscardSession = openSession },
                                destructive = true
                            ) {
                                Text("Descartar")
                            }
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
                                    "PRÉVIA • ${WeekdayLabels.fullName(state.selectedDayOfWeek).uppercase()}"
                                } else {
                                    "TREINO DE HOJE"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = GymSlutTheme.colors.primary
                            )
                            if (state.scheduledExercises.isNotEmpty()) {
                                Text(
                                    text = "${state.scheduledExercises.size} exerc.",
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
                        if (state.scheduledExercises.isEmpty()) {
                            Text(
                                text = "Esta ficha ainda não possui exercícios cadastrados.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        } else {
                            HorizontalDivider(
                                thickness = spacing.hairline,
                                color = GymSlutTheme.colors.outlineVariant
                            )
                            state.scheduledExercises.forEach { ex ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ex.exerciseName,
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
                        }
                        Spacer(modifier = Modifier.height(spacing.xs))
                        if (isPreviewingOtherDay) {
                            GymSlutTextButton(
                                onClick = onResetToToday,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Voltar para hoje")
                            }
                        } else {
                            GymSlutPrimaryButton(
                                onClick = { handleStartTemplate(scheduled) },
                                enabled = state.scheduledExercises.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Iniciar treino")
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
                                "DESCANSO • ${WeekdayLabels.fullName(state.selectedDayOfWeek).uppercase()}"
                            } else {
                                "DESCANSO PROGRAMADO"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        Text(
                            text = "Dia de descanso",
                            style = MaterialTheme.typography.headlineSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = if (isPreviewingOtherDay) {
                                "Este dia está marcado como descanso no cronograma. Você pode voltar para hoje ou escolher outro treino abaixo."
                            } else {
                                "Hoje está marcado como descanso no cronograma. Se quiser compensar uma falta, você pode iniciar qualquer outro treino do plano."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        if (isPreviewingOtherDay) {
                            GymSlutTextButton(
                                onClick = onResetToToday,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Voltar para hoje")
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
                    Text("Escolher outro treino")
                }
            }
        } else {
            item {
                GymSlutSecondaryButton(
                    onClick = onNavigateToPlans,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Configurar fichas em Planos")
                }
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
            BodyWeightShortcutCard(
                subtitle = BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                    weightSummary = state.bodyWeightSummary,
                    waistSummary = state.waistSummary,
                    emptyFallback = "Registrar peso e cintura de hoje"
                ),
                onClick = onOpenBodyWeight
            )
        }
        item {
            MealTodaySummaryCard(todayDietState, onOpenMeals)
        }

        val gamificationCard = state.gamificationCardState
        if (state.gamificationEnabled && gamificationCard != null) {
            item {
                GamificationTodayCard(
                    state = gamificationCard,
                    onClick = onOpenGamification
                )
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
    }
    }

    if (showOtherWorkoutsDialog) {
        GymSlutDialog(
            onDismissRequest = { showOtherWorkoutsDialog = false },
            title = "Escolher outro treino",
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
                                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                                        text = "Sem exercícios",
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
                    Text("Cancelar", color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    }

    pendingTemplateToStart?.let { newTemplate ->
        val openSession = state.inProgressSession
        GymSlutConfirmDialog(
            onDismissRequest = { pendingTemplateToStart = null },
            title = "Treino em andamento",
            message = "Você já possui uma sessão aberta (${openSession?.workoutNameSnapshot ?: ""}). Deseja descartá-la e iniciar \"${newTemplate.name}\"?",
            confirmLabel = "Descartar e iniciar",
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
            title = "Descartar treino",
            message = "Tem certeza que deseja descartar o treino em andamento \"${sessionToDiscard.workoutNameSnapshot}\"? Os dados registrados nele serão perdidos.",
            confirmLabel = "Descartar",
            isDestructive = true,
            onConfirm = {
                pendingDiscardSession = null
                onDiscardInProgressSession(sessionToDiscard.id)
            }
        )
    }
}
