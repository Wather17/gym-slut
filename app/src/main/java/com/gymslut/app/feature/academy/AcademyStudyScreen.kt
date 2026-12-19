package com.gymslut.app.feature.academy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.feature.catalog.rememberLocalFileBitmap

@Composable
fun AcademyStudyScreen(
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    viewModel: AcademyStudyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AcademyStudyScreenContent(
        state = state,
        onRevealAnswer = viewModel::revealAnswer,
        onSubmitRating = viewModel::submitRating,
        onReloadQueue = viewModel::reloadQueue,
        onClearError = viewModel::clearError,
        onNavigateBack = onNavigateBack,
        onOpenSettings = onOpenSettings
    )
}

@Composable
internal fun AcademyStudyScreenContent(
    state: AcademyStudyUiState,
    onRevealAnswer: () -> Unit,
    onSubmitRating: (AcademyRating) -> Unit,
    onReloadQueue: () -> Unit = {},
    onClearError: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearError()
    }

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (state.currentCard == null) {
        val title = if (state.reviewedInSessionCount > 0) {
            "Sessão concluída por agora"
        } else {
            "Nenhum cartão pendente agora"
        }
        val description = buildString {
            if (state.reviewedInSessionCount > 0) {
                append(
                    if (state.reviewedInSessionCount == 1) {
                        "Você revisou 1 cartão nesta sessão."
                    } else {
                        "Você revisou ${state.reviewedInSessionCount} cartões nesta sessão."
                    }
                )
            } else {
                append("Todos os cartões devidos e novos de hoje já estão em dia.")
            }
            if (!state.nextUpcomingIntervalLabel.isNullOrBlank()) {
                append("\n")
                append(state.nextUpcomingIntervalLabel)
            }
        }
        GymSlutEmptyState(
            title = title,
            description = description,
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            action = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutPrimaryButton(onClick = onNavigateBack) {
                        Text("Voltar ao painel")
                    }
                    GymSlutSecondaryButton(onClick = onReloadQueue) {
                        Text("Verificar fila novamente")
                    }
                    GymSlutTextButton(onClick = onOpenSettings) {
                        Text("Ajustar limite diário")
                    }
                }
            }
        )
        return
    }

    val card = state.currentCard
    val content = card.content
    val cardScrollState = rememberScrollState()

    LaunchedEffect(card.cardId, state.isAnswerRevealed) {
        if (state.isAnswerRevealed) {
            cardScrollState.scrollTo(cardScrollState.maxValue)
        } else {
            cardScrollState.scrollTo(0)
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
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Devidos: ${state.remainingDueCount} • Novos: ${state.remainingNewCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GymSlutStatusBadge(text = cardStateBadgePtBr(card.state))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(cardScrollState),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                StudyFlashcardSurface(
                    content = content,
                    isAnswerRevealed = state.isAnswerRevealed,
                    onRevealAnswer = onRevealAnswer
                )
            }

            if (!state.isAnswerRevealed) {
                GymSlutPrimaryButton(
                    onClick = onRevealAnswer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mostrar resposta")
                }
            } else {
                AcademyRatingButtonsGrid(
                    options = card.ratingOptions,
                    enabled = !state.isSubmitting,
                    onSelectRating = onSubmitRating
                )
            }
        }
    }
}

@Composable
private fun StudyFlashcardSurface(
    content: AcademyCardContent,
    isAnswerRevealed: Boolean,
    onRevealAnswer: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val cardContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GymSlutStatusBadge(
                    text = content.categoryLabelPtBr.uppercase(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                )
                if (content.isTextFallbackMode) {
                    GymSlutStatusBadge(
                        text = "Modo textual • sem foto",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        borderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }

            Text(
                text = content.questionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            val media = content.mediaImage
            if (media != null && media.isRealOrEmbedded) {
                StudyCardMediaImage(
                    resolvedImage = media,
                    contentDescription = "Imagem da pergunta da Gym Academy"
                )
            }

            if (!content.promptHeadline.isNullOrBlank()) {
                Text(
                    text = content.promptHeadline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (content.fallbackClues.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        content.fallbackClues.forEach { clue ->
                            Text(
                                text = clue,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (!isAnswerRevealed) {
                Text(
                    text = "Toque no cartão ou em \"Mostrar resposta\" para conferir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = "RESPOSTA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = content.answerTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    content.answerDetails.forEach { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (!isAnswerRevealed) {
        GymSlutCard(
            onClick = onRevealAnswer,
            modifier = Modifier.fillMaxWidth()
        ) {
            cardContent()
        }
    } else {
        GymSlutCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = MaterialTheme.colorScheme.primary
        ) {
            cardContent()
        }
    }
}

@Composable
private fun StudyCardMediaImage(
    resolvedImage: ResolvedCatalogImage,
    contentDescription: String
) {
    val spacing = GymSlutTheme.spacing
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
    ) {
        when (resolvedImage) {
            is ResolvedCatalogImage.LocalFile -> {
                val bitmap = rememberLocalFileBitmap(resolvedImage.file, targetMaxPx = 1080)
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Não foi possível carregar a foto local.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is ResolvedCatalogImage.EmbeddedDrawable -> {
                Image(
                    painter = painterResource(id = resolvedImage.resId),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            is ResolvedCatalogImage.EquipmentPlaceholder,
            is ResolvedCatalogImage.MusclePlaceholder -> Unit
        }
    }
}

@Composable
private fun AcademyRatingButtonsGrid(
    options: List<AcademyRatingOptionUi>,
    enabled: Boolean,
    onSelectRating: (AcademyRating) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val firstRow = options.take(2)
    val secondRow = options.drop(2).take(2)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            firstRow.forEach { option ->
                AcademyRatingButton(
                    option = option,
                    enabled = enabled,
                    onClick = { onSelectRating(option.rating) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (secondRow.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                secondRow.forEach { option ->
                    AcademyRatingButton(
                        option = option,
                        enabled = enabled,
                        onClick = { onSelectRating(option.rating) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AcademyRatingButton(
    option: AcademyRatingOptionUi,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numeric = GymSlutTheme.numericTypography
    val semanticLabel = "${option.labelPtBr}, próxima revisão em ${option.predictedIntervalLabel}"

    when (option.rating) {
        AcademyRating.GOOD -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                elevation = null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = option.labelPtBr,
                    interval = option.predictedIntervalLabel,
                    intervalStyle = numeric.metricSmall
                )
            }
        }

        AcademyRating.AGAIN -> {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(
                    GymSlutTheme.spacing.hairline,
                    if (enabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.error,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = option.labelPtBr,
                    interval = option.predictedIntervalLabel,
                    intervalStyle = numeric.metricSmall
                )
            }
        }

        AcademyRating.HARD,
        AcademyRating.EASY -> {
            val borderColor = when {
                !enabled -> MaterialTheme.colorScheme.outlineVariant
                option.rating == AcademyRating.EASY -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.outline
            }
            val contentColor = when {
                option.rating == AcademyRating.EASY -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurface
            }
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(GymSlutTheme.spacing.hairline, borderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = contentColor,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = option.labelPtBr,
                    interval = option.predictedIntervalLabel,
                    intervalStyle = numeric.metricSmall
                )
            }
        }
    }
}

@Composable
private fun RatingButtonLabels(
    label: String,
    interval: String,
    intervalStyle: androidx.compose.ui.text.TextStyle
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = interval,
            style = intervalStyle,
            textAlign = TextAlign.Center
        )
    }
}

internal fun cardStateBadgePtBr(state: AcademyCardState): String = when (state) {
    AcademyCardState.NEW -> "NOVO"
    AcademyCardState.LEARNING -> "APRENDENDO"
    AcademyCardState.REVIEW -> "REVISÃO"
    AcademyCardState.RELEARNING -> "REAPRENDENDO"
}
