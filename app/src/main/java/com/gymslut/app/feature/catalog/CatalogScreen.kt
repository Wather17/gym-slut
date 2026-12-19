package com.gymslut.app.feature.catalog

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.feature.academy.AcademyCatalogShortcutCard
import kotlinx.coroutines.launch
import java.io.File
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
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
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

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

    LaunchedEffect(state.feedbackMessage) {
        val message = state.feedbackMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onClearFeedbackMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                    contentDescription = if (state.activeTab == CatalogTab.EXERCISES) {
                        "Adicionar exercício"
                    } else {
                        "Adicionar aparelho"
                    }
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
            AcademyCatalogShortcutCard(
                dueCount = state.academyDueCount,
                onClick = onOpenAcademy,
                modifier = Modifier.padding(top = spacing.sm)
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.xs)
            ) {
                CatalogTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = state.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CatalogTab.entries.size,
                            baseShape = MaterialTheme.shapes.small
                        ),
                        colors = gymSlutSegmentedButtonColors()
                    ) {
                        Text(text = tab.labelPtBr)
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.md))

            GymSlutTextField(
                value = state.searchQuery,
                onValueChange = onUpdateSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        if (state.activeTab == CatalogTab.EXERCISES) {
                            "Buscar exercício ou aparelho..."
                        } else {
                            "Buscar aparelho..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (state.hasActiveFilters) {
                        IconButton(onClick = onClearFilters) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Limpar filtros")
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(spacing.sm))

            if (state.activeTab == CatalogTab.EXERCISES) {
                ExerciseFilterRow(
                    selectedMuscle = state.selectedMuscle,
                    onSelectMuscle = onSelectMuscleFilter,
                    selectedEquipmentId = state.selectedEquipmentId,
                    equipmentList = state.allEquipment,
                    onSelectEquipment = onSelectEquipmentFilter
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                ExerciseList(
                    items = state.exercises,
                    fileResolver = onResolveMediaFile,
                    onInspect = { item -> inspectingExercise = item },
                    onEdit = { item ->
                        onClearFormError()
                        editingExerciseId = item.exercise.id
                        showExerciseDialog = true
                    },
                    onDelete = { item -> deletingExercise = item }
                )
            } else {
                EquipmentFilterRow(
                    selectedCategory = state.selectedCategory,
                    onSelectCategory = onSelectCategoryFilter
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                EquipmentList(
                    items = state.filteredEquipment,
                    fileResolver = onResolveMediaFile,
                    onInspect = { eq -> inspectingEquipment = eq },
                    onEdit = { eq ->
                        onClearFormError()
                        editingEquipmentId = eq.id
                        showEquipmentDialog = true
                    },
                    onDelete = { eq -> deletingEquipment = eq }
                )
            }
        }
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
                localCameraError = "Nenhum aplicativo de câmera disponível."
            },
            onDismiss = {
                localCameraError = null
                onClearFormError()
                showEquipmentDialog = false
            },
            onConfirm = { name, category, notes, pendingUri, pendingCameraFile, removeCustom ->
                localCameraError = null
                onSaveEquipment(
                    editingEquipment?.id,
                    name,
                    category,
                    notes,
                    editingEquipment?.customImagePath,
                    pendingUri,
                    removeCustom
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
                localCameraError = "Nenhum aplicativo de câmera disponível."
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
                referenceError = if (opened) null else "Nenhum aplicativo encontrado para abrir o vídeo."
            },
            onEditExercise = {
                inspectingExercise = null
                onClearFormError()
                editingExerciseId = target.exercise.id
                showExerciseDialog = true
            }
        )
    }

    deletingEquipment?.let { target ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingEquipment = null },
            title = "Excluir aparelho",
            message = "Deseja excluir \"${target.name}\"?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                onDeleteEquipment(target)
                deletingEquipment = null
            }
        )
    }

    deletingExercise?.let { target ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingExercise = null },
            title = "Excluir exercício",
            message = "Deseja excluir \"${target.exercise.name}\"?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                onDeleteExercise(target)
                deletingExercise = null
            }
        )
    }
}

@Composable
private fun ExerciseFilterRow(
    selectedMuscle: MuscleGroup?,
    onSelectMuscle: (MuscleGroup?) -> Unit,
    selectedEquipmentId: Long?,
    equipmentList: List<EquipmentEntity>,
    onSelectEquipment: (Long?) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            GymSlutFilterChip(
                selected = selectedMuscle == null,
                onClick = { onSelectMuscle(null) },
                label = "Todos músculos"
            )
            MuscleGroup.entries.forEach { muscle ->
                GymSlutFilterChip(
                    selected = selectedMuscle == muscle,
                    onClick = { onSelectMuscle(if (selectedMuscle == muscle) null else muscle) },
                    label = muscle.labelPtBr
                )
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            GymSlutFilterChip(
                selected = selectedEquipmentId == null,
                onClick = { onSelectEquipment(null) },
                label = "Todos aparelhos"
            )
            equipmentList.forEach { eq ->
                GymSlutFilterChip(
                    selected = selectedEquipmentId == eq.id,
                    onClick = { onSelectEquipment(if (selectedEquipmentId == eq.id) null else eq.id) },
                    label = eq.name
                )
            }
        }
    }
}

@Composable
private fun EquipmentFilterRow(
    selectedCategory: EquipmentCategory?,
    onSelectCategory: (EquipmentCategory?) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        GymSlutFilterChip(
            selected = selectedCategory == null,
            onClick = { onSelectCategory(null) },
            label = "Todas categorias"
        )
        EquipmentCategory.entries.forEach { category ->
            GymSlutFilterChip(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(if (selectedCategory == category) null else category) },
                label = category.labelPtBr
            )
        }
    }
}

@Composable
private fun ExerciseList(
    items: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onInspect: (ExerciseWithEquipment) -> Unit,
    onEdit: (ExerciseWithEquipment) -> Unit,
    onDelete: (ExerciseWithEquipment) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    if (items.isEmpty()) {
        GymSlutEmptyState(title = "Nenhum exercício encontrado com os filtros atuais.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        items(items, key = { it.exercise.id }) { item ->
            GymSlutCard(
                onClick = { onInspect(item) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.md, end = spacing.xs, top = spacing.md, bottom = spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogMediaThumbnail(
                        resolvedImage = CatalogImageResolver.resolveExercise(item, fileResolver),
                        contentDescription = item.exercise.name
                    )
                    Spacer(modifier = Modifier.width(spacing.md))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val muscles = buildString {
                            append(item.exercise.primaryMuscle.labelPtBr)
                            item.exercise.secondaryMuscle?.let {
                                append(" • ")
                                append(it.labelPtBr)
                            }
                        }
                        val subtitle = buildString {
                            append("$muscles • ${item.equipmentName}")
                            if (item.exercise.trackingType != ExerciseTrackingType.WEIGHT_REPS) {
                                append(" • ")
                                append(item.exercise.trackingType.labelPtBr)
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.exercise.notes.isNotBlank()) {
                            Text(
                                text = item.exercise.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onEdit(item) }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Editar exercício",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Excluir exercício",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipmentList(
    items: List<EquipmentEntity>,
    fileResolver: (String?) -> File?,
    onInspect: (EquipmentEntity) -> Unit,
    onEdit: (EquipmentEntity) -> Unit,
    onDelete: (EquipmentEntity) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    if (items.isEmpty()) {
        GymSlutEmptyState(title = "Nenhum aparelho encontrado com os filtros atuais.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        items(items, key = { it.id }) { eq ->
            GymSlutCard(
                onClick = { onInspect(eq) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = spacing.md, end = spacing.xs, top = spacing.md, bottom = spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CatalogMediaThumbnail(
                        resolvedImage = CatalogImageResolver.resolveEquipment(eq, fileResolver),
                        contentDescription = eq.name
                    )
                    Spacer(modifier = Modifier.width(spacing.md))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = eq.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = eq.category.labelPtBr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (eq.notes.isNotBlank()) {
                            Text(
                                text = eq.notes,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onEdit(eq) }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Editar aparelho",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDelete(eq) }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Excluir aparelho",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
        removeCustomImage: Boolean
    ) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category ?: EquipmentCategory.MACHINE) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes ?: "") }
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
        title = if (initial == null) "Novo aparelho" else "Editar aparelho",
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
                    label = { Text("Nome do aparelho") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    GymSlutTextField(
                        value = category.labelPtBr,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoria") },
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
                                text = { Text(item.labelPtBr) },
                                onClick = {
                                    category = item
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    errorText = errorText,
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = { onConfirm(name, category, notes, pendingImageUri, pendingCameraFile, removeCustomImage) }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    onDismiss()
                }
            ) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        title = if (initial == null) "Novo exercício" else "Editar exercício",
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
                    label = { Text("Nome do exercício") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = primaryExpanded,
                    onExpandedChange = { primaryExpanded = it }
                ) {
                    GymSlutTextField(
                        value = primary.labelPtBr,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Músculo principal") },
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
                                text = { Text(muscle.labelPtBr) },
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
                        value = secondary?.labelPtBr ?: "Nenhum",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Músculo secundário (opcional)") },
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
                            text = { Text("Nenhum") },
                            onClick = {
                                secondary = null
                                secondaryExpanded = false
                            }
                        )
                        MuscleGroup.entries
                            .filter { it != primary }
                            .forEach { muscle ->
                                DropdownMenuItem(
                                    text = { Text(muscle.labelPtBr) },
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
                    val selectedEqName = equipmentList.firstOrNull { it.id == selectedEquipmentId }?.name
                        ?: "Selecione"
                    GymSlutTextField(
                        value = selectedEqName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Aparelho") },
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
                                text = { Text(eq.name) },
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
                        value = trackingType.labelPtBr,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tipo de registro") },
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
                                text = { Text(option.labelPtBr) },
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
                    label = { Text("Observações (opcional)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = youtubeUrl,
                    onValueChange = { youtubeUrl = it },
                    label = { Text("Link do YouTube (opcional)") },
                    placeholder = { Text("https://youtu.be/...") },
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
                Text("Salvar")
            }
        },
        dismissButton = {
            GymSlutTextButton(
                onClick = {
                    onDeleteTempCaptureFile(pendingCameraFile)
                    onDismiss()
                }
            ) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
