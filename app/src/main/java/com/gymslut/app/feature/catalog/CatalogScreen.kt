package com.gymslut.app.feature.catalog

import com.gymslut.app.data.model.normalizePtBrSearch

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import kotlinx.coroutines.launch
import java.io.File
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomSheet
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment

@Composable
fun CatalogScreen(
    onOpenAcademy: () -> Unit = {},
    viewModel: CatalogViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshAcademyDueCount()
        onPauseOrDispose {}
    }

    CatalogScreenContent(
        state = state,
        onOpenAcademy = onOpenAcademy,
        onSelectTab = viewModel::selectTab,
        onUpdateSearchQuery = viewModel::updateSearchQuery,
        onClearFilters = viewModel::clearFilters,
        onSelectMuscleFilter = viewModel::selectMuscleFilter,
        onSelectEquipmentFilter = viewModel::selectEquipmentFilter,
        onSelectCategoryFilter = viewModel::selectCategoryFilter,
        onSaveEquipment = viewModel::saveEquipment,
        onDeleteEquipment = viewModel::deleteEquipment,
        onSaveExercise = viewModel::saveExercise,
        onDeleteExercise = viewModel::deleteExercise,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage,
        onResolveMediaFile = viewModel::resolveMediaFile,
        onCreateTempCameraCapture = viewModel::createTempCameraCapture,
        onDeleteTempCaptureFile = viewModel::deleteTempCaptureFile
    )
}

@Composable
internal fun CatalogScreenContent(
    state: CatalogUiState,
    onOpenAcademy: () -> Unit = {},
    onSelectTab: (CatalogTab) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onClearFilters: () -> Unit,
    onSelectMuscleFilter: (MuscleGroup?) -> Unit,
    onSelectEquipmentFilter: (Long?) -> Unit,
    onSelectCategoryFilter: (EquipmentCategory?) -> Unit,
    onSaveEquipment: (
        editingId: Long?,
        name: String,
        category: EquipmentCategory,
        notes: String,
        existingCustomImagePath: String?,
        pendingImageUri: Uri?,
        removeCustomImage: Boolean,
        rawLoadIncrementKg: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteEquipment: (EquipmentEntity) -> Unit,
    onSaveExercise: (
        editingId: Long?,
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long?,
        notes: String,
        youtubeUrl: String?,
        existingCustomImagePath: String?,
        pendingImageUri: Uri?,
        removeCustomImage: Boolean,
        trackingType: ExerciseTrackingType,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteExercise: (ExerciseWithEquipment) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit,
    onOpenYouTubeUrl: ((String) -> Boolean)? = null,
    onResolveMediaFile: (String?) -> File? = { null },
    onCreateTempCameraCapture: () -> Pair<Uri, File>? = { null },
    onDeleteTempCaptureFile: (File?) -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val cameraUnavailableMessage = stringResource(R.string.catalog_error_camera_unavailable)
    val noVideoAppMessage = stringResource(R.string.catalog_error_no_video_app)

    var showEquipmentDialog by rememberSaveable { mutableStateOf(false) }
    var editingEquipmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingEquipment = remember(editingEquipmentId, state.allEquipment) {
        editingEquipmentId?.let { id -> state.allEquipment.firstOrNull { it.id == id } }
    }
    var deletingEquipment by remember { mutableStateOf<EquipmentEntity?>(null) }
    var inspectingEquipment by remember { mutableStateOf<EquipmentEntity?>(null) }

    var showExerciseDialog by rememberSaveable { mutableStateOf(false) }
    var editingExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingExercise = remember(editingExerciseId, state.exercises) {
        editingExerciseId?.let { id -> state.exercises.firstOrNull { it.exercise.id == id } }
    }
    var deletingExercise by remember { mutableStateOf<ExerciseWithEquipment?>(null) }
    var inspectingExercise by remember { mutableStateOf<ExerciseWithEquipment?>(null) }
    var showFiltersSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val message = state.feedbackMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onClearFeedbackMessage()
        }
    }

    Scaffold(
        containerColor = GymSlutTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            GymSlutFab(
                onClick = {
                    onClearFormError()
                    if (state.activeTab == CatalogTab.EXERCISES) {
                        editingExerciseId = null
                        showExerciseDialog = true
                    } else {
                        editingEquipmentId = null
                        showEquipmentDialog = true
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(
                        if (state.activeTab == CatalogTab.EXERCISES) {
                            R.string.catalog_add_exercise_cd
                        } else {
                            R.string.catalog_add_equipment_cd
                        }
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.lg)
        ) {
            val catalogTabs = CatalogTab.entries.map { tab ->
                com.gymslut.app.core.designsystem.components.GymSlutSubTabItem(
                    id = tab.name,
                    label = stringResource(tab.labelRes)
                )
            }
            com.gymslut.app.core.designsystem.components.GymSlutSubTabBar(
                items = catalogTabs,
                selectedId = state.activeTab.name,
                onSelect = { id -> CatalogTab.entries.firstOrNull { it.name == id }?.let(onSelectTab) },
                mode = com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode.SEGMENTED,
                labelStyle = null,
                modifier = Modifier.padding(top = spacing.sm)
            )

            Spacer(modifier = Modifier.height(spacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GymSlutTextField(
                    value = state.searchQuery,
                    onValueChange = onUpdateSearchQuery,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(
                                if (state.activeTab == CatalogTab.EXERCISES) {
                                    R.string.catalog_search_exercise_placeholder
                                } else {
                                    R.string.catalog_search_equipment_placeholder
                                }
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onUpdateSearchQuery("") }) {
                                Icon(
                                    Icons.Outlined.Clear,
                                    contentDescription = stringResource(R.string.catalog_clear_search_cd)
                                )
                            }
                        }
                    }
                )

                val filtersLabel = if (state.activeFilterCount > 0) {
                    stringResource(R.string.catalog_filters_button_count, state.activeFilterCount)
                } else {
                    stringResource(R.string.catalog_filters_button)
                }
                GymSlutSecondaryButton(
                    onClick = { showFiltersSheet = true },
                    modifier = Modifier.testTag("catalog_filters_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = filtersLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.sm))

            if (state.activeTab == CatalogTab.EXERCISES) {
                ExerciseList(
                    items = state.exercises,
                    fileResolver = onResolveMediaFile,
                    onInspect = { item -> inspectingExercise = item }
                )
            } else {
                EquipmentList(
                    items = state.filteredEquipment,
                    fileResolver = onResolveMediaFile,
                    onInspect = { eq -> inspectingEquipment = eq }
                )
            }
        }
    }

    if (showFiltersSheet) {
        CatalogFiltersSheet(
            state = state,
            onDismiss = { showFiltersSheet = false },
            onSelectMuscle = onSelectMuscleFilter,
            onSelectEquipment = onSelectEquipmentFilter,
            onSelectCategory = onSelectCategoryFilter,
            onClearFilters = onClearFilters
        )
    }

    if (showEquipmentDialog) {
        var localCameraError by remember(editingEquipment?.id) { mutableStateOf<String?>(null) }
        EquipmentFormDialog(
            initial = editingEquipment,
            errorText = localCameraError ?: state.formError,
            fileResolver = onResolveMediaFile,
            onCreateTempCameraCapture = onCreateTempCameraCapture,
            onDeleteTempCaptureFile = onDeleteTempCaptureFile,
            onCameraUnavailable = {
                localCameraError = cameraUnavailableMessage
            },
            onDismiss = {
                localCameraError = null
                onClearFormError()
                showEquipmentDialog = false
            },
            onConfirm = { name, category, notes, pendingUri, pendingCameraFile, removeCustom, rawLoadIncrementKg ->
                localCameraError = null
                onSaveEquipment(
                    editingEquipment?.id,
                    name,
                    category,
                    notes,
                    editingEquipment?.customImagePath,
                    pendingUri,
                    removeCustom,
                    rawLoadIncrementKg
                ) {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    showEquipmentDialog = false
                }
            }
        )
    }

    if (showExerciseDialog) {
        var localCameraError by remember(editingExercise?.exercise?.id) { mutableStateOf<String?>(null) }
        ExerciseFormDialog(
            initial = editingExercise,
            equipmentList = state.allEquipment,
            errorText = localCameraError ?: state.formError,
            fileResolver = onResolveMediaFile,
            onCreateTempCameraCapture = onCreateTempCameraCapture,
            onDeleteTempCaptureFile = onDeleteTempCaptureFile,
            onCameraUnavailable = {
                localCameraError = cameraUnavailableMessage
            },
            onDismiss = {
                localCameraError = null
                onClearFormError()
                showExerciseDialog = false
            },
            onConfirm = { name, primary, secondary, equipmentId, notes, youtubeUrl, pendingUri, pendingCameraFile, removeCustom, trackingType ->
                localCameraError = null
                onSaveExercise(
                    editingExercise?.exercise?.id,
                    name,
                    primary,
                    secondary,
                    equipmentId,
                    notes,
                    youtubeUrl,
                    editingExercise?.exercise?.customImagePath,
                    pendingUri,
                    removeCustom,
                    trackingType
                ) {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    showExerciseDialog = false
                }
            }
        )
    }

    inspectingEquipment?.let { target ->
        EquipmentDetailSheet(
            equipment = target,
            linkedExercises = state.allExercises.filter { it.exercise.equipmentId == target.id },
            fileResolver = onResolveMediaFile,
            onDismiss = { inspectingEquipment = null },
            onEditEquipment = {
                inspectingEquipment = null
                onClearFormError()
                editingEquipmentId = target.id
                showEquipmentDialog = true
            },
            onDeleteEquipment = {
                inspectingEquipment = null
                deletingEquipment = target
            }
        )
    }

    inspectingExercise?.let { target ->
        var referenceError by remember(target.exercise.id) { mutableStateOf<String?>(null) }
        ExerciseReferenceSheet(
            data = target.toReferenceUiData(),
            fileResolver = onResolveMediaFile,
            externalErrorMessage = referenceError,
            onDismiss = {
                referenceError = null
                inspectingExercise = null
            },
            onOpenYouTubeUrl = { url ->
                val opened = onOpenYouTubeUrl?.invoke(url)
                    ?: YouTubeLinkHelper.openExternalUrl(context, url)
                referenceError = if (opened) null else noVideoAppMessage
            },
            onEditExercise = {
                inspectingExercise = null
                onClearFormError()
                editingExerciseId = target.exercise.id
                showExerciseDialog = true
            },
            onDeleteExercise = {
                referenceError = null
                inspectingExercise = null
                deletingExercise = target
            }
        )
    }

    deletingEquipment?.let { target ->
        val targetDisplayName = CatalogLocalization.localizeEquipmentName(target, locale)
        GymSlutConfirmDialog(
            onDismissRequest = { deletingEquipment = null },
            title = stringResource(R.string.catalog_delete_equipment_title),
            message = stringResource(R.string.catalog_delete_equipment_message, targetDisplayName),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeleteEquipment(target)
                deletingEquipment = null
            }
        )
    }

    deletingExercise?.let { target ->
        val targetDisplayName = CatalogLocalization.localizeExerciseName(target.exercise, locale)
        GymSlutConfirmDialog(
            onDismissRequest = { deletingExercise = null },
            title = stringResource(R.string.catalog_delete_exercise_title),
            message = stringResource(R.string.catalog_delete_exercise_message, targetDisplayName),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeleteExercise(target)
                deletingExercise = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CatalogFiltersSheet(
    state: CatalogUiState,
    onDismiss: () -> Unit,
    onSelectMuscle: (MuscleGroup?) -> Unit,
    onSelectEquipment: (Long?) -> Unit,
    onSelectCategory: (EquipmentCategory?) -> Unit,
    onClearFilters: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    GymSlutBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg)
                .padding(bottom = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.catalog_filters_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = GymSlutTheme.colors.onSurface
                )
                GymSlutTextButton(
                    onClick = onClearFilters,
                    enabled = state.hasActiveFilters
                ) {
                    Text(
                        text = stringResource(R.string.catalog_clear_filters_cd),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (state.activeTab == CatalogTab.EXERCISES) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.catalog_filters_muscle_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        GymSlutFilterChip(
                            selected = state.selectedMuscle == null,
                            onClick = { onSelectMuscle(null) },
                            label = stringResource(R.string.catalog_filter_all_muscles)
                        )
                        MuscleGroup.entries.forEach { muscle ->
                            GymSlutFilterChip(
                                selected = state.selectedMuscle == muscle,
                                onClick = {
                                    onSelectMuscle(if (state.selectedMuscle == muscle) null else muscle)
                                },
                                label = muscle.localizedLabel(locale)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.catalog_filters_equipment_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        GymSlutFilterChip(
                            selected = state.selectedEquipmentId == null,
                            onClick = { onSelectEquipment(null) },
                            label = stringResource(R.string.catalog_filter_all_equipment)
                        )
                        state.allEquipment.forEach { eq ->
                            GymSlutFilterChip(
                                selected = state.selectedEquipmentId == eq.id,
                                onClick = {
                                    onSelectEquipment(if (state.selectedEquipmentId == eq.id) null else eq.id)
                                },
                                label = CatalogLocalization.localizeEquipmentName(eq, locale)
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.catalog_filters_category_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        GymSlutFilterChip(
                            selected = state.selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = stringResource(R.string.catalog_filter_all_categories)
                        )
                        EquipmentCategory.entries.forEach { category ->
                            GymSlutFilterChip(
                                selected = state.selectedCategory == category,
                                onClick = {
                                    onSelectCategory(if (state.selectedCategory == category) null else category)
                                },
                                label = category.localizedLabel(locale)
                            )
                        }
                    }
                }
            }

            GymSlutPrimaryButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.catalog_filters_apply))
            }
        }
    }
}

@Composable
private fun ExerciseList(
    items: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onInspect: (ExerciseWithEquipment) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    if (items.isEmpty()) {
        GymSlutEmptyState(title = stringResource(R.string.catalog_empty_exercises))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        items(items, key = { it.exercise.id }) { item ->
            val displayName = CatalogLocalization.localizeExerciseName(item.exercise, locale)
            val displayNotes = CatalogLocalization.localizeExerciseNotes(item.exercise, locale)
            val displayEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
                name = item.equipmentName,
                isCustom = item.equipmentIsCustom,
                defaultImageKey = item.equipmentDefaultImageKey,
                locale = locale
            )
            GymSlutCard(
                onClick = { onInspect(item) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md, vertical = spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogMediaThumbnail(
                        resolvedImage = CatalogImageResolver.resolveExercise(item, fileResolver),
                        contentDescription = displayName
                    )
                    Spacer(modifier = Modifier.width(spacing.md))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymSlutTheme.colors.onSurface
                        )
                        val muscles = buildString {
                            append(item.exercise.primaryMuscle.localizedLabel(locale))
                            item.exercise.secondaryMuscle?.let {
                                append(" • ")
                                append(it.localizedLabel(locale))
                            }
                        }
                        val subtitle = buildString {
                            append("$muscles • $displayEquipmentName")
                            if (item.exercise.trackingType != ExerciseTrackingType.WEIGHT_REPS) {
                                val trackingLabel = item.exercise.trackingType.localizedLabel(locale)
                                if (trackingLabel.normalizePtBrSearch() != displayEquipmentName.normalizePtBrSearch()) {
                                    append(" • ")
                                    append(trackingLabel)
                                }
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        if (displayNotes.isNotBlank()) {
                            Text(
                                text = displayNotes,
                                style = MaterialTheme.typography.labelSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EquipmentList(
    items: List<EquipmentEntity>,
    fileResolver: (String?) -> File?,
    onInspect: (EquipmentEntity) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    if (items.isEmpty()) {
        GymSlutEmptyState(title = stringResource(R.string.catalog_empty_equipment))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        items(items, key = { it.id }) { eq ->
            val displayName = CatalogLocalization.localizeEquipmentName(eq, locale)
            val displayNotes = CatalogLocalization.localizeEquipmentNotes(eq, locale)
            GymSlutCard(
                onClick = { onInspect(eq) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md, vertical = spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogMediaThumbnail(
                        resolvedImage = CatalogImageResolver.resolveEquipment(eq, fileResolver),
                        contentDescription = displayName
                    )
                    Spacer(modifier = Modifier.width(spacing.md))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = eq.category.localizedLabel(locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        if (displayNotes.isNotBlank()) {
                            Text(
                                text = displayNotes,
                                style = MaterialTheme.typography.labelSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EquipmentFormDialog(
    initial: EquipmentEntity?,
    errorText: String?,
    fileResolver: (String?) -> File?,
    onCreateTempCameraCapture: () -> Pair<Uri, File>?,
    onDeleteTempCaptureFile: (File?) -> Unit,
    onCameraUnavailable: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        category: EquipmentCategory,
        notes: String,
        pendingImageUri: Uri?,
        pendingCameraFile: File?,
        removeCustomImage: Boolean,
        rawLoadIncrementKg: String
    ) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category ?: EquipmentCategory.MACHINE) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var loadIncrementText by rememberSaveable(initial?.id) {
        mutableStateOf(CatalogViewModel.formatLoadIncrementInput(initial?.loadIncrementKg))
    }
    var categoryExpanded by remember { mutableStateOf(false) }

    var pendingImageUriString by rememberSaveable(initial?.id) { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable(initial?.id) { mutableStateOf<String?>(null) }
    var removeCustomImage by rememberSaveable(initial?.id) { mutableStateOf(false) }
    val pendingImageUri = pendingImageUriString?.let(Uri::parse)
    val pendingCameraFile = pendingCameraFilePath?.let(::File)

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDeleteTempCaptureFile(pendingCameraFile)
            pendingCameraFilePath = null
            pendingImageUriString = uri.toString()
            removeCustomImage = false
        }
    }

    var activeCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var activeCaptureFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captureUri = activeCaptureUriString?.let(Uri::parse)
        val captureFile = activeCaptureFilePath?.let(::File)
        activeCaptureUriString = null
        activeCaptureFilePath = null
        if (success && captureUri != null && captureFile != null) {
            onDeleteTempCaptureFile(pendingCameraFile)
            pendingCameraFilePath = captureFile.absolutePath
            pendingImageUriString = captureUri.toString()
            removeCustomImage = false
        } else {
            onDeleteTempCaptureFile(captureFile)
        }
    }

    val effectiveCustomPath = if (removeCustomImage) null else initial?.customImagePath
    val previewResolved = CatalogImageResolver.resolveEquipment(
        customImagePath = effectiveCustomPath,
        defaultImageKey = initial?.defaultImageKey,
        category = category,
        fileResolver = fileResolver
    )

    GymSlutDialog(
        onDismissRequest = {
            onDeleteTempCaptureFile(pendingCameraFile)
            onDismiss()
        },
        title = stringResource(
            if (initial == null) {
                R.string.catalog_form_new_equipment_title
            } else {
                R.string.catalog_form_edit_equipment_title
            }
        ),
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                MediaFormPickerSection(
                    previewResolved = previewResolved,
                    pendingUri = pendingImageUri,
                    hasCustomPhoto = pendingImageUri != null || (!removeCustomImage && initial?.customImagePath != null),
                    onPickGallery = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTakeCamera = {
                        val capture = onCreateTempCameraCapture()
                        if (capture == null) {
                            onCameraUnavailable()
                        } else {
                            activeCaptureUriString = capture.first.toString()
                            activeCaptureFilePath = capture.second.absolutePath
                            try {
                                cameraLauncher.launch(capture.first)
                            } catch (_: ActivityNotFoundException) {
                                activeCaptureUriString = null
                                activeCaptureFilePath = null
                                onDeleteTempCaptureFile(capture.second)
                                onCameraUnavailable()
                            }
                        }
                    },
                    onRemovePhoto = {
                        onDeleteTempCaptureFile(pendingCameraFile)
                        pendingCameraFilePath = null
                        pendingImageUriString = null
                        removeCustomImage = true
                    }
                )
                GymSlutTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.catalog_form_equipment_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    GymSlutTextField(
                        value = category.localizedLabel(locale),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.label_category)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        EquipmentCategory.entries.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.localizedLabel(locale)) },
                                onClick = {
                                    category = item
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
                GymSlutTextField(
                    value = loadIncrementText,
                    onValueChange = { candidate ->
                        if (candidate.all { it.isDigit() || it == '.' || it == ',' } &&
                            candidate.count { it == '.' || it == ',' } <= 1
                        ) {
                            loadIncrementText = candidate
                        }
                    },
                    label = { Text(stringResource(R.string.catalog_form_load_increment_label)) },
                    placeholder = { Text(stringResource(R.string.catalog_form_load_increment_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.catalog_form_notes_optional_label)) },
                    errorText = errorText,
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = {
                    onConfirm(
                        name,
                        category,
                        notes,
                        pendingImageUri,
                        pendingCameraFile,
                        removeCustomImage,
                        loadIncrementText
                    )
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseFormDialog(
    initial: ExerciseWithEquipment?,
    equipmentList: List<EquipmentEntity>,
    errorText: String?,
    fileResolver: (String?) -> File?,
    onCreateTempCameraCapture: () -> Pair<Uri, File>?,
    onDeleteTempCaptureFile: (File?) -> Unit,
    onCameraUnavailable: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        primary: MuscleGroup,
        secondary: MuscleGroup?,
        equipmentId: Long?,
        notes: String,
        youtubeUrl: String?,
        pendingImageUri: Uri?,
        pendingCameraFile: File?,
        removeCustomImage: Boolean,
        trackingType: ExerciseTrackingType
    ) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    var name by rememberSaveable(initial?.exercise?.id) { mutableStateOf(initial?.exercise?.name ?: "") }
    var primary by rememberSaveable(initial?.exercise?.id) {
        mutableStateOf(initial?.exercise?.primaryMuscle ?: MuscleGroup.CHEST)
    }
    var secondary by rememberSaveable(initial?.exercise?.id) {
        mutableStateOf(initial?.exercise?.secondaryMuscle)
    }
    var selectedEquipmentId by rememberSaveable(initial?.exercise?.id, equipmentList) {
        mutableStateOf(initial?.exercise?.equipmentId ?: equipmentList.firstOrNull()?.id)
    }
    var notes by rememberSaveable(initial?.exercise?.id) { mutableStateOf(initial?.exercise?.notes ?: "") }
    var youtubeUrl by rememberSaveable(initial?.exercise?.id) { mutableStateOf(initial?.exercise?.youtubeUrl ?: "") }
    var trackingType by rememberSaveable(initial?.exercise?.id) {
        mutableStateOf(initial?.exercise?.trackingType ?: ExerciseTrackingType.WEIGHT_REPS)
    }
    var userEditedTrackingType by rememberSaveable(initial?.exercise?.id) { mutableStateOf(false) }

    var pendingImageUriString by rememberSaveable(initial?.exercise?.id) { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable(initial?.exercise?.id) { mutableStateOf<String?>(null) }
    var removeCustomImage by rememberSaveable(initial?.exercise?.id) { mutableStateOf(false) }
    val pendingImageUri = pendingImageUriString?.let(Uri::parse)
    val pendingCameraFile = pendingCameraFilePath?.let(::File)

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onDeleteTempCaptureFile(pendingCameraFile)
            pendingCameraFilePath = null
            pendingImageUriString = uri.toString()
            removeCustomImage = false
        }
    }

    var activeCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var activeCaptureFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captureUri = activeCaptureUriString?.let(Uri::parse)
        val captureFile = activeCaptureFilePath?.let(::File)
        activeCaptureUriString = null
        activeCaptureFilePath = null
        if (success && captureUri != null && captureFile != null) {
            onDeleteTempCaptureFile(pendingCameraFile)
            pendingCameraFilePath = captureFile.absolutePath
            pendingImageUriString = captureUri.toString()
            removeCustomImage = false
        } else {
            onDeleteTempCaptureFile(captureFile)
        }
    }

    var primaryExpanded by remember { mutableStateOf(false) }
    var secondaryExpanded by remember { mutableStateOf(false) }
    var equipmentExpanded by remember { mutableStateOf(false) }
    var trackingExpanded by remember { mutableStateOf(false) }

    val effectiveCustomPath = if (removeCustomImage) null else initial?.exercise?.customImagePath
    val previewResolved = CatalogImageResolver.resolveExercise(
        exerciseCustomPath = effectiveCustomPath,
        exerciseDefaultKey = initial?.exercise?.defaultImageKey,
        equipmentCustomPath = initial?.equipmentCustomImagePath,
        equipmentDefaultKey = initial?.equipmentDefaultImageKey,
        primaryMuscle = primary,
        fileResolver = fileResolver
    )

    GymSlutDialog(
        onDismissRequest = {
            onDeleteTempCaptureFile(pendingCameraFile)
            onDismiss()
        },
        title = stringResource(
            if (initial == null) {
                R.string.catalog_form_new_exercise_title
            } else {
                R.string.catalog_form_edit_exercise_title
            }
        ),
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                MediaFormPickerSection(
                    previewResolved = previewResolved,
                    pendingUri = pendingImageUri,
                    hasCustomPhoto = pendingImageUri != null || (!removeCustomImage && initial?.exercise?.customImagePath != null),
                    onPickGallery = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTakeCamera = {
                        val capture = onCreateTempCameraCapture()
                        if (capture == null) {
                            onCameraUnavailable()
                        } else {
                            activeCaptureUriString = capture.first.toString()
                            activeCaptureFilePath = capture.second.absolutePath
                            try {
                                cameraLauncher.launch(capture.first)
                            } catch (_: ActivityNotFoundException) {
                                activeCaptureUriString = null
                                activeCaptureFilePath = null
                                onDeleteTempCaptureFile(capture.second)
                                onCameraUnavailable()
                            }
                        }
                    },
                    onRemovePhoto = {
                        onDeleteTempCaptureFile(pendingCameraFile)
                        pendingCameraFilePath = null
                        pendingImageUriString = null
                        removeCustomImage = true
                    }
                )
                GymSlutTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.catalog_form_exercise_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = primaryExpanded,
                    onExpandedChange = { primaryExpanded = it }
                ) {
                    GymSlutTextField(
                        value = primary.localizedLabel(locale),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.catalog_form_primary_muscle_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = primaryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = primaryExpanded,
                        onDismissRequest = { primaryExpanded = false }
                    ) {
                        MuscleGroup.entries.forEach { muscle ->
                            DropdownMenuItem(
                                text = { Text(muscle.localizedLabel(locale)) },
                                onClick = {
                                    primary = muscle
                                    if (secondary == muscle) secondary = null
                                    primaryExpanded = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = secondaryExpanded,
                    onExpandedChange = { secondaryExpanded = it }
                ) {
                    GymSlutTextField(
                        value = secondary?.localizedLabel(locale) ?: stringResource(R.string.label_none),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.catalog_form_secondary_muscle_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = secondaryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = secondaryExpanded,
                        onDismissRequest = { secondaryExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.label_none)) },
                            onClick = {
                                secondary = null
                                secondaryExpanded = false
                            }
                        )
                        MuscleGroup.entries
                            .filter { it != primary }
                            .forEach { muscle ->
                                DropdownMenuItem(
                                    text = { Text(muscle.localizedLabel(locale)) },
                                    onClick = {
                                        secondary = muscle
                                        secondaryExpanded = false
                                    }
                                )
                            }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = equipmentExpanded,
                    onExpandedChange = { equipmentExpanded = it }
                ) {
                    val selectedEqName = equipmentList.firstOrNull { it.id == selectedEquipmentId }
                        ?.let { CatalogLocalization.localizeEquipmentName(it, locale) }
                        ?: stringResource(R.string.catalog_form_select_placeholder)
                    GymSlutTextField(
                        value = selectedEqName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.catalog_form_equipment_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = equipmentExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = equipmentExpanded,
                        onDismissRequest = { equipmentExpanded = false }
                    ) {
                        equipmentList.forEach { eq ->
                            DropdownMenuItem(
                                text = { Text(CatalogLocalization.localizeEquipmentName(eq, locale)) },
                                onClick = {
                                    selectedEquipmentId = eq.id
                                    if (initial == null && !userEditedTrackingType && eq.category == EquipmentCategory.BODYWEIGHT) {
                                        trackingType = ExerciseTrackingType.BODYWEIGHT_REPS
                                    }
                                    equipmentExpanded = false
                                }
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = trackingExpanded,
                    onExpandedChange = { trackingExpanded = !trackingExpanded }
                ) {
                    GymSlutTextField(
                        value = trackingType.localizedLabel(locale),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.catalog_form_tracking_type_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = trackingExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = trackingExpanded,
                        onDismissRequest = { trackingExpanded = false }
                    ) {
                        ExerciseTrackingType.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.localizedLabel(locale)) },
                                onClick = {
                                    trackingType = option
                                    userEditedTrackingType = true
                                    trackingExpanded = false
                                }
                            )
                        }
                    }
                }
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.catalog_form_notes_optional_label)) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = youtubeUrl,
                    onValueChange = { youtubeUrl = it },
                    label = { Text(stringResource(R.string.catalog_form_youtube_url_label)) },
                    placeholder = { Text(stringResource(R.string.catalog_form_youtube_url_placeholder)) },
                    errorText = errorText,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = {
                    onConfirm(
                        name,
                        primary,
                        secondary,
                        selectedEquipmentId,
                        notes,
                        youtubeUrl.takeIf { it.isNotBlank() },
                        pendingImageUri,
                        pendingCameraFile,
                        removeCustomImage,
                        trackingType
                    )
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
            }
        }
    )
}
