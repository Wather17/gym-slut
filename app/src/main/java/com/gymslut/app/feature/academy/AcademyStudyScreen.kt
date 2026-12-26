package com.gymslut.app.feature.academy

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.BuildConfig
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.AcademyFallbackPromptBuilder
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.AssetFeedbackItemType
import com.gymslut.app.core.media.AssetFeedbackReason
import com.gymslut.app.core.media.AssetFeedbackReport
import com.gymslut.app.core.media.AssetFeedbackUrlBuilder
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.localization.AcademyLocalization
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.feature.catalog.rememberLocalFileBitmap
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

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
    onOpenSettings: () -> Unit = {},
    onOpenExternalUrl: ((String) -> Boolean)? = null,
    onCopyToClipboard: ((String) -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val snackbarHostState = remember { SnackbarHostState() }
    val resolvedError = state.errorMessageRes?.let { stringResource(it) } ?: state.errorMessage

    LaunchedEffect(resolvedError) {
        val message = resolvedError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearError()
    }

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GymSlutTheme.colors.background),
            contentAlignment = Alignment.Center
        ) {
            GymSlutLoadingState(
                rows = 2,
                contentDescription = stringResource(R.string.academy_study_loading_cd)
            )
        }
        return
    }

    if (state.currentCard == null) {
        val title = if (state.reviewedInSessionCount > 0) {
            stringResource(R.string.academy_study_done_title)
        } else {
            stringResource(R.string.academy_study_empty_title)
        }
        val mainDescription = if (state.reviewedInSessionCount > 0) {
            pluralStringResource(
                R.plurals.academy_study_reviewed_in_session,
                state.reviewedInSessionCount,
                state.reviewedInSessionCount
            )
        } else {
            stringResource(R.string.academy_study_all_up_to_date)
        }
        val upcomingLine = when {
            state.nextUpcomingDurationMs != null -> stringResource(
                R.string.academy_study_next_review_in,
                formatAcademyInterval(state.nextUpcomingDurationMs, locale)
            )
            !state.nextUpcomingIntervalLabel.isNullOrBlank() -> state.nextUpcomingIntervalLabel
            else -> null
        }
        val description = buildString {
            append(mainDescription)
            if (!upcomingLine.isNullOrBlank()) {
                append("\n")
                append(upcomingLine)
            }
        }
        GymSlutEmptyState(
            title = title,
            description = description,
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutPrimaryButton(onClick = onNavigateBack) {
                        Text(stringResource(R.string.academy_study_back_to_dashboard))
                    }
                    GymSlutSecondaryButton(onClick = onReloadQueue) {
                        Text(stringResource(R.string.academy_study_check_queue_again))
                    }
                    GymSlutTextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.academy_study_adjust_daily_limit))
                    }
                }
            }
        )
        return
    }

    val card = state.currentCard
    val content = card.rawSource?.let { source ->
        buildLocalizedCardContent(
            source = source,
            mediaImage = card.content.mediaImage,
            locale = locale
        )
    } ?: card.content
    val cardScrollState = rememberScrollState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val feedbackTarget = remember(
        card.cardId,
        card.defaultImageKey,
        card.content.mediaImage,
        card.content.category,
        card.content.answerTitle
    ) {
        card.resolveAssetFeedbackTarget()
    }
    var showReportDialog by remember(card.cardId) { mutableStateOf(false) }
    val copiedMessage = stringResource(R.string.asset_feedback_copied_snackbar)
    val clipboardLabel = stringResource(R.string.asset_feedback_clipboard_label)

    LaunchedEffect(card.cardId, state.isAnswerRevealed) {
        if (state.isAnswerRevealed) {
            cardScrollState.scrollTo(cardScrollState.maxValue)
        } else {
            cardScrollState.scrollTo(0)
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
                .padding(innerPadding)
                .background(GymSlutTheme.colors.background)
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.academy_study_queue_counts,
                        state.remainingDueCount,
                        state.remainingNewCount
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    GymSlutStatusBadge(text = localizedCardStateBadge(card.state))
                    if (feedbackTarget != null) {
                        var menuExpanded by remember(card.cardId) { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.asset_feedback_menu_content_description),
                                    tint = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.asset_feedback_menu_report_image)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.OutlinedFlag,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        showReportDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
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
                    Text(stringResource(R.string.academy_study_show_answer))
                }
            } else {
                AcademyRatingButtonsGrid(
                    options = card.ratingOptions,
                    enabled = !state.isSubmitting,
                    locale = locale,
                    onSelectRating = onSubmitRating
                )
            }
        }
    }

    if (showReportDialog && feedbackTarget != null) {
        AssetFeedbackDialog(
            target = feedbackTarget,
            appVersion = BuildConfig.VERSION_NAME,
            onDismiss = { showReportDialog = false },
            onOpenGitHubIssue = { report ->
                val url = AssetFeedbackUrlBuilder.buildIssueUrl(report)
                val opened = onOpenExternalUrl?.invoke(url) ?: openAssetFeedbackUrl(context, url)
                if (opened) {
                    showReportDialog = false
                }
                opened
            },
            onCopyReport = { report ->
                val markdown = AssetFeedbackUrlBuilder.buildMarkdownReport(report)
                if (onCopyToClipboard != null) {
                    onCopyToClipboard(markdown)
                } else {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, markdown))
                }
                showReportDialog = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(copiedMessage)
                }
            }
        )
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
                    containerColor = GymSlutTheme.colors.surfaceContainerHigh,
                    contentColor = GymSlutTheme.colors.onSurfaceVariant,
                    borderColor = GymSlutTheme.colors.outlineVariant
                )
                if (content.isTextFallbackMode) {
                    GymSlutStatusBadge(
                        text = stringResource(R.string.academy_study_text_mode_badge),
                        containerColor = GymSlutTheme.colors.surfaceContainerLow,
                        contentColor = GymSlutTheme.colors.onSurfaceVariant,
                        borderColor = GymSlutTheme.colors.outlineVariant
                    )
                }
            }

            Text(
                text = content.questionTitle,
                style = MaterialTheme.typography.titleMedium,
                color = GymSlutTheme.colors.primary
            )

            val media = content.mediaImage
            if (media != null && media.isRealOrEmbedded) {
                StudyCardMediaImage(
                    resolvedImage = media,
                    contentDescription = stringResource(R.string.academy_study_question_image_cd)
                )
            }

            if (!content.promptHeadline.isNullOrBlank()) {
                Text(
                    text = content.promptHeadline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = GymSlutTheme.colors.onSurface
                )
            }

            if (content.fallbackClues.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = GymSlutTheme.colors.surfaceContainerLow,
                    border = BorderStroke(spacing.hairline, GymSlutTheme.colors.outlineVariant),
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
                                color = GymSlutTheme.colors.onSurface
                            )
                        }
                    }
                }
            }

            if (!isAnswerRevealed) {
                Text(
                    text = stringResource(R.string.academy_study_reveal_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            } else {
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = GymSlutTheme.colors.outlineVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.academy_study_answer_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.primary
                    )
                    Text(
                        text = content.answerTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = GymSlutTheme.colors.onSurface
                    )
                    content.answerDetails.forEach { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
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
            borderColor = GymSlutTheme.colors.primary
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
        color = GymSlutTheme.colors.surfaceContainerLow,
        border = BorderStroke(spacing.hairline, GymSlutTheme.colors.outlineVariant)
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
                            text = stringResource(R.string.academy_study_local_photo_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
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
    locale: Locale,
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
                    locale = locale,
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
                        locale = locale,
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
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numeric = GymSlutTheme.numericTypography
    val label = localizedRatingLabel(option.rating)
    val interval = option.predictedDurationMs?.let { formatAcademyInterval(it, locale) }
        ?: option.predictedIntervalLabel
    val semanticLabel = stringResource(R.string.academy_study_rating_cd, label, interval)

    when (option.rating) {
        AcademyRating.GOOD -> {
            GymSlutPrimaryButton(
                onClick = onClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = label,
                    interval = interval,
                    intervalStyle = numeric.metricSmall
                )
            }
        }

        AcademyRating.AGAIN -> {
            GymSlutDestructiveButton(
                onClick = onClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = label,
                    interval = interval,
                    intervalStyle = numeric.metricSmall
                )
            }
        }

        AcademyRating.HARD,
        AcademyRating.EASY -> {
            GymSlutSecondaryButton(
                onClick = onClick,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = GymSlutTheme.spacing.md, vertical = GymSlutTheme.spacing.sm),
                modifier = modifier
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = semanticLabel }
            ) {
                RatingButtonLabels(
                    label = label,
                    interval = interval,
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
        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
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
    AcademyCardState.REVIEW -> "REVISÃO" // i18n-ignore: legacy non-Context helper
    AcademyCardState.RELEARNING -> "REAPRENDENDO"
}

@Composable
private fun localizedCardStateBadge(state: AcademyCardState): String = when (state) {
    AcademyCardState.NEW -> stringResource(R.string.academy_state_new)
    AcademyCardState.LEARNING -> stringResource(R.string.academy_state_learning)
    AcademyCardState.REVIEW -> stringResource(R.string.academy_state_review)
    AcademyCardState.RELEARNING -> stringResource(R.string.academy_state_relearning)
}

@Composable
private fun localizedRatingLabel(rating: AcademyRating): String = when (rating) {
    AcademyRating.AGAIN -> stringResource(R.string.academy_rating_again)
    AcademyRating.HARD -> stringResource(R.string.academy_rating_hard)
    AcademyRating.GOOD -> stringResource(R.string.academy_rating_good)
    AcademyRating.EASY -> stringResource(R.string.academy_rating_easy)
}

@Composable
private fun formatAcademyInterval(durationMillis: Long, locale: Locale): String {
    val millisPerMinute = 60_000L
    val millisPerHour = 3_600_000L
    val millisPerDay = 86_400_000L
    val safeMs = durationMillis.coerceAtLeast(0L)
    return when {
        safeMs < millisPerMinute -> stringResource(R.string.academy_interval_less_than_min)
        safeMs < millisPerHour -> {
            val minutes = (safeMs.toDouble() / millisPerMinute).roundToInt().coerceAtLeast(1)
            if (minutes >= 60) {
                stringResource(R.string.academy_interval_hours, 1)
            } else {
                stringResource(R.string.academy_interval_minutes, minutes)
            }
        }
        safeMs < millisPerDay -> {
            val hours = (safeMs.toDouble() / millisPerHour).roundToInt().coerceAtLeast(1)
            if (hours >= 24) {
                pluralStringResource(R.plurals.academy_interval_days, 1, 1)
            } else {
                stringResource(R.string.academy_interval_hours, hours)
            }
        }
        else -> {
            val days = (safeMs.toDouble() / millisPerDay).roundToInt().coerceAtLeast(1)
            when {
                days < 30 -> pluralStringResource(R.plurals.academy_interval_days, days, days)
                days < 365 -> {
                    val months = (days / 30.0).roundToInt().coerceAtLeast(1)
                    if (months >= 12) {
                        pluralStringResource(R.plurals.academy_interval_years, 1, 1)
                    } else {
                        pluralStringResource(R.plurals.academy_interval_months, months, months)
                    }
                }
                else -> {
                    val years = days / 365.0
                    val roundedTenths = (years * 10.0).roundToInt() / 10.0
                    if (roundedTenths == roundedTenths.toInt().toDouble()) {
                        val wholeYears = roundedTenths.toInt()
                        pluralStringResource(R.plurals.academy_interval_years, wholeYears, wholeYears)
                    } else {
                        stringResource(
                            R.string.academy_interval_years_decimal,
                            String.format(locale, "%.1f", roundedTenths)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun buildLocalizedCardContent(
    source: AcademyCardRawSource,
    mediaImage: ResolvedCatalogImage?,
    locale: Locale
): AcademyCardContent = when (source) {
    is AcademyCardRawSource.Equipment -> {
        val equipment = source.equipment
        val localizedEquipmentName = CatalogLocalization.localizeEquipmentName(equipment, locale)
        val localizedEquipmentNotes = CatalogLocalization.localizeEquipmentNotes(equipment, locale)
        val localizedCategoryLabel = equipment.category.localizedLabel(locale)
        val visualImage = mediaImage?.takeIf { it.isRealOrEmbedded }

        val muscles = source.linkedExercises
            .flatMap { listOfNotNull(it.exercise.primaryMuscle, it.exercise.secondaryMuscle) }
            .distinct()
            .take(4)
        val detailCategory = stringResource(R.string.academy_card_detail_category, localizedCategoryLabel)
        val detailNotes = localizedEquipmentNotes.trim().takeIf { it.isNotEmpty() }?.let {
            stringResource(R.string.academy_card_detail_notes, it)
        }
        val detailMuscles = muscles.takeIf { it.isNotEmpty() }?.let { list ->
            stringResource(
                R.string.academy_card_detail_muscles_served,
                list.joinToString(", ") { it.localizedLabel(locale) }
            )
        }
        val answerDetails = listOfNotNull(detailCategory, detailNotes, detailMuscles)

        if (visualImage != null) {
            AcademyCardContent(
                category = AcademyCardCategory.EQUIPMENT,
                categoryLabelPtBr = AcademyCardCategory.EQUIPMENT.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_equipment_photo),
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = localizedEquipmentName,
                answerDetails = answerDetails
            )
        } else {
            val clueCategory = if (!AcademyFallbackPromptBuilder.leaksAnswerName(localizedCategoryLabel, localizedEquipmentName)) {
                detailCategory
            } else {
                stringResource(R.string.academy_card_clue_type_free_weight)
            }
            val clueTip = AcademyFallbackPromptBuilder.sanitizeHintText(
                rawText = localizedEquipmentNotes,
                forbiddenAnswer = localizedEquipmentName
            )?.let { stringResource(R.string.academy_card_clue_usage_tip, it) }
            val primaryMuscles = source.linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            val clueMuscleFocus = primaryMuscles.takeIf { it.isNotEmpty() }?.let { list ->
                stringResource(
                    R.string.academy_card_clue_muscle_focus,
                    list.joinToString(", ") { it.localizedLabel(locale) }
                )
            }
            val safeExerciseNames = source.linkedExercises
                .asSequence()
                .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
                .sorted()
                .filter { !AcademyFallbackPromptBuilder.leaksAnswerName(it, localizedEquipmentName) }
                .take(2)
                .toList()
            val clueExamples = safeExerciseNames.takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.academy_card_clue_usage_examples, it.joinToString(" • "))
            }
            val rawClues = listOfNotNull(clueCategory, clueTip, clueMuscleFocus, clueExamples)
            val clues = if (rawClues.size == 1) {
                rawClues + stringResource(R.string.academy_card_clue_no_photo)
            } else {
                rawClues
            }
            AcademyCardContent(
                category = AcademyCardCategory.EQUIPMENT,
                categoryLabelPtBr = AcademyCardCategory.EQUIPMENT.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_equipment_text),
                mediaImage = null,
                isTextFallbackMode = true,
                fallbackClues = clues,
                answerTitle = localizedEquipmentName,
                answerDetails = answerDetails
            )
        }
    }

    is AcademyCardRawSource.Exercise -> {
        val item = source.item
        val exercise = item.exercise
        val localizedExerciseName = CatalogLocalization.localizeExerciseName(exercise, locale)
        val localizedExerciseNotes = CatalogLocalization.localizeExerciseNotes(exercise, locale)
        val localizedEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
            name = item.equipmentName,
            isCustom = item.equipmentIsCustom,
            defaultImageKey = item.equipmentDefaultImageKey,
            locale = locale
        )
        val localizedPrimaryMuscle = exercise.primaryMuscle.localizedLabel(locale)
        val localizedSecondaryMuscle = exercise.secondaryMuscle?.localizedLabel(locale)
        val localizedTracking = exercise.trackingType.localizedLabel(locale)
        val visualImage = mediaImage?.takeIf { it.isRealOrEmbedded && !it.isInheritedFromEquipment }

        val detailPrimary = stringResource(R.string.academy_card_detail_primary_muscle, localizedPrimaryMuscle)
        val detailSecondary = localizedSecondaryMuscle?.let {
            stringResource(R.string.academy_card_detail_secondary_muscle, it)
        }
        val detailEquipment = stringResource(R.string.academy_card_detail_equipment, localizedEquipmentName)
        val detailTracking = stringResource(R.string.academy_card_detail_tracking, localizedTracking)
        val detailNotes = localizedExerciseNotes.trim().takeIf { it.isNotEmpty() }?.let {
            stringResource(R.string.academy_card_detail_notes, it)
        }
        val answerDetails = listOfNotNull(detailPrimary, detailSecondary, detailEquipment, detailTracking, detailNotes)

        if (visualImage != null) {
            AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = AcademyCardCategory.EXERCISE.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_exercise_photo),
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = localizedExerciseName,
                answerDetails = answerDetails
            )
        } else {
            val clueEquipment = if (AcademyFallbackPromptBuilder.leaksAnswerName(localizedEquipmentName, localizedExerciseName)) {
                stringResource(
                    R.string.academy_card_detail_equipment,
                    item.equipmentCategory.localizedLabel(locale)
                )
            } else {
                detailEquipment
            }
            val localizedEquipNotes = if (
                com.gymslut.app.core.locale.AppLocaleHelper.isEnglish(locale)
            ) {
                CatalogLocalization.findEquipmentEntry(
                    name = item.equipmentName,
                    isCustom = item.equipmentIsCustom,
                    defaultImageKey = item.equipmentDefaultImageKey
                )?.takeIf { it.ptNotes.isNotEmpty() && item.equipmentNotes.trim() == it.ptNotes }
                    ?.enNotes ?: item.equipmentNotes
            } else {
                item.equipmentNotes
            }
            val clueTip = AcademyFallbackPromptBuilder.sanitizeHintText(
                rawText = localizedExerciseNotes,
                forbiddenAnswer = localizedExerciseName
            )?.let { stringResource(R.string.academy_card_clue_tip, it) }
                ?: AcademyFallbackPromptBuilder.sanitizeHintText(
                    rawText = localizedEquipNotes,
                    forbiddenAnswer = localizedExerciseName
                )?.let { stringResource(R.string.academy_card_clue_equipment_tip, it) }
            val clues = listOfNotNull(detailPrimary, detailSecondary, clueEquipment, detailTracking, clueTip)
            AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = AcademyCardCategory.EXERCISE.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_exercise_text),
                mediaImage = null,
                isTextFallbackMode = true,
                fallbackClues = clues,
                answerTitle = localizedExerciseName,
                answerDetails = answerDetails
            )
        }
    }

    is AcademyCardRawSource.MuscleGroup -> {
        val item = source.item
        val exercise = item.exercise
        val localizedExerciseName = CatalogLocalization.localizeExerciseName(exercise, locale)
        val localizedEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
            name = item.equipmentName,
            isCustom = item.equipmentIsCustom,
            defaultImageKey = item.equipmentDefaultImageKey,
            locale = locale
        )
        val localizedPrimaryMuscle = exercise.primaryMuscle.localizedLabel(locale)
        val localizedSecondaryMuscle = exercise.secondaryMuscle?.localizedLabel(locale)
        val answerDetails = listOfNotNull(
            stringResource(R.string.academy_card_detail_primary_muscle, localizedPrimaryMuscle),
            localizedSecondaryMuscle?.let {
                stringResource(R.string.academy_card_detail_secondary_muscle, it)
            },
            stringResource(R.string.academy_card_detail_equipment, localizedEquipmentName)
        )
        AcademyCardContent(
            category = AcademyCardCategory.MUSCLE_GROUP,
            categoryLabelPtBr = AcademyCardCategory.MUSCLE_GROUP.localizedLabel(locale),
            questionTitle = stringResource(R.string.academy_card_question_muscle_group),
            promptHeadline = localizedExerciseName,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = localizedPrimaryMuscle,
            answerDetails = answerDetails
        )
    }

    is AcademyCardRawSource.Accessory -> {
        val equipment = source.equipment
        val localizedGuide = AcademyLocalization.localize(source.guide, locale)
        val localizedEquipmentName = CatalogLocalization.localizeEquipmentName(equipment, locale)
        val localizedEquipmentNotes = CatalogLocalization.localizeEquipmentNotes(equipment, locale)
        val localizedCategoryLabel = equipment.category.localizedLabel(locale)
        val visualImage = mediaImage?.takeIf { it.isRealOrEmbedded }

        val exampleExercises = source.linkedExercises
            .asSequence()
            .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
            .distinct()
            .sorted()
            .take(3)
            .toList()
        val answerDetails = listOfNotNull(
            stringResource(R.string.academy_card_detail_purpose, localizedGuide.purpose),
            stringResource(R.string.academy_card_detail_safety, localizedGuide.safetyNote),
            stringResource(R.string.academy_card_detail_category, localizedCategoryLabel),
            localizedEquipmentNotes.trim().takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.academy_card_detail_notes, it)
            },
            exampleExercises.takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.academy_card_detail_catalog_examples, it.joinToString(" • "))
            }
        )

        if (visualImage != null) {
            AcademyCardContent(
                category = AcademyCardCategory.ACCESSORY,
                categoryLabelPtBr = AcademyCardCategory.ACCESSORY.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_accessory_photo),
                mediaImage = visualImage,
                isTextFallbackMode = false,
                fallbackClues = emptyList(),
                answerTitle = localizedEquipmentName,
                answerDetails = answerDetails
            )
        } else {
            val safeCue = if (AcademyFallbackPromptBuilder.leaksAnswerName(localizedGuide.frontCue, localizedEquipmentName)) {
                AcademyFallbackPromptBuilder.sanitizeHintText(localizedGuide.frontCue, localizedEquipmentName)
            } else {
                localizedGuide.frontCue.trim().takeIf { it.isNotEmpty() }
            }
            val clueCategory = if (!AcademyFallbackPromptBuilder.leaksAnswerName(localizedCategoryLabel, localizedEquipmentName)) {
                stringResource(R.string.academy_card_detail_category, localizedCategoryLabel)
            } else {
                stringResource(R.string.academy_card_clue_type_no_external_load)
            }
            val primaryMuscles = source.linkedExercises
                .map { it.exercise.primaryMuscle }
                .distinct()
                .take(3)
            val clueMuscleFocus = primaryMuscles.takeIf { it.isNotEmpty() }?.let { list ->
                stringResource(
                    R.string.academy_card_clue_muscle_focus,
                    list.joinToString(", ") { it.localizedLabel(locale) }
                )
            }
            val safeExerciseNames = source.linkedExercises
                .asSequence()
                .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
                .distinct()
                .sorted()
                .filter { !AcademyFallbackPromptBuilder.leaksAnswerName(it, localizedEquipmentName) }
                .take(2)
                .toList()
            val clueExamples = safeExerciseNames.takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.academy_card_clue_usage_examples, it.joinToString(" • "))
            }
            val clues = listOfNotNull(
                safeCue?.let { stringResource(R.string.academy_card_clue_description, it) },
                clueCategory,
                clueMuscleFocus,
                clueExamples
            )
            AcademyCardContent(
                category = AcademyCardCategory.ACCESSORY,
                categoryLabelPtBr = AcademyCardCategory.ACCESSORY.localizedLabel(locale),
                questionTitle = stringResource(R.string.academy_card_question_accessory_text),
                mediaImage = null,
                isTextFallbackMode = true,
                fallbackClues = clues,
                answerTitle = localizedEquipmentName,
                answerDetails = answerDetails
            )
        }
    }

    is AcademyCardRawSource.Anatomy -> {
        val rawEntry = source.entry
        val localizedEntry = AcademyLocalization.localize(rawEntry, locale)
        val catalogByNormalizedPtName = source.catalogExercisesForMuscle.associateBy {
            AcademyFallbackPromptBuilder.normalizeForComparison(it.exercise.name)
        }
        val preferredFromCatalog = rawEntry.catalogExampleExercises.mapNotNull { exampleName ->
            catalogByNormalizedPtName[AcademyFallbackPromptBuilder.normalizeForComparison(exampleName)]?.let {
                CatalogLocalization.localizeExerciseName(it.exercise, locale)
            }
        }
        val extraFromCatalog = source.catalogExercisesForMuscle
            .map { CatalogLocalization.localizeExerciseName(it.exercise, locale) }
            .distinct()
            .sorted()
            .filter { it !in preferredFromCatalog }
        val resolvedExamples = (preferredFromCatalog + extraFromCatalog)
            .distinct()
            .take(3)
            .ifEmpty { localizedEntry.catalogExampleExercises.take(3) }

        val answerDetails = listOfNotNull(
            stringResource(R.string.academy_card_detail_key_muscles, localizedEntry.keyMuscles),
            stringResource(R.string.academy_card_detail_primary_function, localizedEntry.primaryFunction),
            resolvedExamples.takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.academy_card_detail_example_exercises, it.joinToString(" • "))
            }
        )
        AcademyCardContent(
            category = AcademyCardCategory.ANATOMY,
            categoryLabelPtBr = AcademyCardCategory.ANATOMY.localizedLabel(locale),
            questionTitle = stringResource(R.string.academy_card_question_anatomy),
            mediaImage = mediaImage?.takeIf { it.isRealOrEmbedded },
            isTextFallbackMode = false,
            fallbackClues = listOf(
                stringResource(R.string.academy_card_clue_location, localizedEntry.locationSummary),
                stringResource(R.string.academy_card_detail_primary_function, localizedEntry.primaryFunction)
            ),
            answerTitle = rawEntry.muscleGroup.localizedLabel(locale),
            answerDetails = answerDetails
        )
    }

    is AcademyCardRawSource.Terminology -> {
        val localizedEntry = AcademyLocalization.localize(source.entry, locale)
        val answerDetails = listOfNotNull(
            localizedEntry.definition,
            localizedEntry.practicalExample?.trim()?.takeIf { it.isNotEmpty() }?.let { example ->
                stringResource(R.string.academy_card_detail_practical_example, example)
            }
        )
        AcademyCardContent(
            category = AcademyCardCategory.TERMINOLOGY,
            categoryLabelPtBr = AcademyCardCategory.TERMINOLOGY.localizedLabel(locale),
            questionTitle = stringResource(R.string.academy_card_question_terminology),
            promptHeadline = localizedEntry.question,
            mediaImage = null,
            isTextFallbackMode = false,
            fallbackClues = emptyList(),
            answerTitle = localizedEntry.term,
            answerDetails = answerDetails
        )
    }
}

@Composable
private fun localizedAssetFeedbackReasonLabel(reason: AssetFeedbackReason): String = when (reason) {
    AssetFeedbackReason.WEIRD_MECHANICS -> stringResource(R.string.asset_feedback_reason_weird_mechanics)
    AssetFeedbackReason.WEIRD_POSTURE -> stringResource(R.string.asset_feedback_reason_weird_posture)
    AssetFeedbackReason.AMBIGUOUS_ITEM -> stringResource(R.string.asset_feedback_reason_ambiguous_item)
    AssetFeedbackReason.CROP_OR_LEGIBILITY -> stringResource(R.string.asset_feedback_reason_crop_or_legibility)
    AssetFeedbackReason.OTHER -> stringResource(R.string.asset_feedback_reason_other)
}

internal data class AssetFeedbackTarget(
    val itemName: String,
    val itemType: AssetFeedbackItemType,
    val defaultImageKey: String
)

internal fun AcademyStudyCardUi.resolveAssetFeedbackTarget(): AssetFeedbackTarget? {
    if (content.mediaImage !is ResolvedCatalogImage.EmbeddedDrawable) return null
    val key = defaultImageKey?.takeIf(AssetFeedbackUrlBuilder::isValidDefaultImageKey) ?: return null
    val itemType = when (content.category) {
        AcademyCardCategory.EQUIPMENT -> AssetFeedbackItemType.EQUIPMENT
        AcademyCardCategory.EXERCISE -> AssetFeedbackItemType.EXERCISE
        else -> return null
    }
    return AssetFeedbackTarget(
        itemName = content.answerTitle,
        itemType = itemType,
        defaultImageKey = key
    )
}

internal fun openAssetFeedbackUrl(context: Context, url: String): Boolean {
    val parsedUri = try {
        Uri.parse(url)
    } catch (_: Exception) {
        return false
    }
    val scheme = parsedUri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") {
        return false
    }
    val intent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@Composable
private fun AssetFeedbackDialog(
    target: AssetFeedbackTarget,
    appVersion: String,
    onDismiss: () -> Unit,
    onOpenGitHubIssue: (AssetFeedbackReport) -> Boolean,
    onCopyReport: (AssetFeedbackReport) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var selectedReason by remember(target.defaultImageKey) {
        mutableStateOf(AssetFeedbackReason.WEIRD_MECHANICS)
    }
    var comment by remember(target.defaultImageKey) { mutableStateOf("") }
    var noBrowserError by remember(target.defaultImageKey) { mutableStateOf(false) }

    fun buildReport(): AssetFeedbackReport = AssetFeedbackReport(
        itemName = target.itemName,
        itemType = target.itemType,
        defaultImageKey = target.defaultImageKey,
        reason = selectedReason,
        appVersion = appVersion,
        comment = comment
    )

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.asset_feedback_dialog_title),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.asset_feedback_dialog_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                Text(
                    text = stringResource(R.string.asset_feedback_reason_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = GymSlutTheme.colors.onSurface
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                ) {
                    AssetFeedbackReason.entries.forEach { reason ->
                        val selected = reason == selectedReason
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .selectable(
                                    selected = selected,
                                    onClick = { selectedReason = reason },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null
                            )
                            Text(
                                text = localizedAssetFeedbackReasonLabel(reason),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurface
                            )
                        }
                    }
                }

                GymSlutTextField(
                    value = comment,
                    onValueChange = { comment = it.take(AssetFeedbackUrlBuilder.MAX_COMMENT_LENGTH) },
                    label = { Text(stringResource(R.string.asset_feedback_comment_label)) },
                    placeholder = { Text(stringResource(R.string.asset_feedback_comment_placeholder)) },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "${comment.length}/${AssetFeedbackUrlBuilder.MAX_COMMENT_LENGTH}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )

                if (noBrowserError) {
                    Text(
                        text = stringResource(R.string.asset_feedback_no_browser_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }

                GymSlutPrimaryButton(
                    onClick = {
                        val opened = onOpenGitHubIssue(buildReport())
                        noBrowserError = !opened
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.asset_feedback_action_open_github))
                }

                GymSlutSecondaryButton(
                    onClick = { onCopyReport(buildReport()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.asset_feedback_action_copy_report))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.asset_feedback_action_cancel),
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    )
}
