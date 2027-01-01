package com.gymslut.app.feature.catalog

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyQueueBuilder
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.MediaKind
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CatalogViewModel internal constructor(
    private val catalogRepository: CatalogRepository,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val academyRepository: AcademyRepository? = null,
    private val currentTimeProvider: CurrentTimeProvider? = null,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val appContext: Context? = null,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        catalogRepository: CatalogRepository,
        mediaStorage: CatalogMediaStorage,
        academyRepository: AcademyRepository,
        currentTimeProvider: CurrentTimeProvider,
        usageTelemetry: UsageTelemetry
    ) : this(
        catalogRepository = catalogRepository,
        mediaStorage = mediaStorage,
        academyRepository = academyRepository,
        currentTimeProvider = currentTimeProvider,
        usageTelemetry = usageTelemetry,
        appContext = appContext as Context?
    )

    private fun str(@StringRes resId: Int, vararg args: Any, fallback: String): String =
        appContext?.let { AppLocaleHelper.localizedContext(it).getString(resId, *args) } ?: fallback

    private data class FilterState(
        val activeTab: CatalogTab = CatalogTab.EXERCISES,
        val searchQuery: String = "",
        val selectedMuscle: MuscleGroup? = null,
        val selectedEquipmentId: Long? = null,
        val selectedCategory: EquipmentCategory? = null
    )

    private val filters = MutableStateFlow(FilterState())
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val formError = MutableStateFlow<String?>(null)
    private val academyRefreshTick = MutableStateFlow(0L)

    private val academyCardsFlow: Flow<List<AcademyCardEntity>> =
        academyRepository?.observeActiveCards() ?: flowOf(emptyList())

    private val academyMetaFlow = combine(
        academyCardsFlow,
        academyRefreshTick
    ) { cards, _ -> cards }

    val uiState: StateFlow<CatalogUiState> = combine(
        catalogRepository.observeExercisesWithEquipment(),
        catalogRepository.observeEquipment(),
        filters,
        combine(feedbackMessage, formError) { feedback, error -> feedback to error },
        academyMetaFlow
    ) { exercises, equipment, filterState, statusPair, academyCards ->
        val (feedback, error) = statusPair
        val query = filterState.searchQuery.normalizePtBrSearch()
        val effectiveEquipmentId = filterState.selectedEquipmentId
            ?.takeIf { id -> equipment.any { it.id == id } }
        val filteredExercises = filterExercises(exercises, query, filterState.selectedMuscle, effectiveEquipmentId)
        val filteredEquipment = filterEquipment(equipment, query, filterState.selectedCategory)
        val equipmentById = equipment.associateBy { it.id }
        val exercisesById = exercises.associateBy { it.exercise.id }
        val nowEpochMs = currentTimeProvider?.nowEpochMs() ?: Long.MIN_VALUE
        val dueCount = if (currentTimeProvider == null) {
            0
        } else {
            academyCards.count { card ->
                card.state != AcademyCardState.NEW &&
                    card.dueEpochMs <= nowEpochMs &&
                    AcademyQueueBuilder.hasValidCatalogSource(card, equipmentById, exercisesById)
            }
        }
        CatalogUiState(
            activeTab = filterState.activeTab,
            searchQuery = filterState.searchQuery,
            selectedMuscle = filterState.selectedMuscle,
            selectedEquipmentId = effectiveEquipmentId,
            selectedCategory = filterState.selectedCategory,
            exercises = filteredExercises,
            allExercises = exercises,
            allEquipment = equipment,
            filteredEquipment = filteredEquipment,
            academyDueCount = dueCount,
            feedbackMessage = feedback,
            formError = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CatalogUiState()
    )

    fun refreshAcademyDueCount() {
        academyRefreshTick.value += 1L
    }

    fun selectTab(tab: CatalogTab) {
        if (filters.value.activeTab != tab) {
            filters.value = filters.value.copy(activeTab = tab)
            viewModelScope.launch {
                val event = if (tab == CatalogTab.EQUIPMENT) {
                    UsageEventType.SCREEN_EQUIPMENT_TAB_OPENED
                } else {
                    UsageEventType.SCREEN_EXERCISES_TAB_OPENED
                }
                usageTelemetry.record(event)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        filters.value = filters.value.copy(searchQuery = query)
    }

    fun selectMuscleFilter(muscle: MuscleGroup?) {
        filters.value = filters.value.copy(selectedMuscle = muscle)
    }

    fun selectEquipmentFilter(equipmentId: Long?) {
        filters.value = filters.value.copy(selectedEquipmentId = equipmentId)
    }

    fun selectCategoryFilter(category: EquipmentCategory?) {
        filters.value = filters.value.copy(selectedCategory = category)
    }

    fun clearFilters() {
        filters.value = filters.value.copy(
            searchQuery = "",
            selectedMuscle = null,
            selectedEquipmentId = null,
            selectedCategory = null
        )
    }

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    fun resolveMediaFile(relativePath: String?): File? = mediaStorage.resolveFile(relativePath)

    fun createTempCameraCapture(): Pair<Uri, File>? = mediaStorage.createTempCameraCapture()

    fun deleteTempCaptureFile(file: File?) {
        if (file == null) return
        viewModelScope.launch(Dispatchers.IO) {
            mediaStorage.deleteTempFile(file)
        }
    }

    private var isSaving = false

    fun saveEquipment(
        editingId: Long?,
        name: String,
        category: EquipmentCategory,
        notes: String,
        existingCustomImagePath: String? = null,
        pendingImageUri: Uri? = null,
        removeCustomImage: Boolean = false,
        rawLoadIncrementKg: String = "",
        onSuccess: () -> Unit
    ) {
        if (isSaving) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            formError.value = str(
                R.string.catalog_error_equipment_name_required,
                fallback = "Informe o nome do aparelho."
            )
            return
        }
        val parsedLoadIncrement = try {
            parseOptionalLoadIncrementKg(rawLoadIncrementKg)
        } catch (_: IllegalArgumentException) {
            formError.value = str(
                R.string.catalog_error_load_increment_invalid,
                fallback = "Informe um salto de carga válido maior que zero." // i18n-ignore: JVM test fallback when appContext is null
            )
            return
        }
        isSaving = true
        viewModelScope.launch {
            var newlySavedPath: String? = null
            try {
                val targetImagePath = when {
                    pendingImageUri != null -> {
                        mediaStorage.saveFromUri(MediaKind.EQUIPMENT, pendingImageUri).getOrElse { err ->
                            formError.value = err.message ?: str(
                                R.string.catalog_error_photo_save_failed,
                                fallback = "Não foi possível salvar a foto." // i18n-ignore: JVM test fallback when appContext is null
                            )
                            return@launch
                        }.also { newlySavedPath = it }
                    }
                    removeCustomImage -> null
                    else -> existingCustomImagePath
                }

                if (editingId == null) {
                    catalogRepository.createEquipment(
                        name = cleanName,
                        category = category,
                        notes = notes,
                        customImagePath = targetImagePath,
                        loadIncrementKg = parsedLoadIncrement
                    )
                    feedbackMessage.value = str(
                        R.string.catalog_feedback_equipment_added,
                        cleanName,
                        fallback = "Aparelho \"$cleanName\" adicionado."
                    )
                } else {
                    catalogRepository.updateEquipment(
                        id = editingId,
                        name = cleanName,
                        category = category,
                        notes = notes,
                        customImagePath = targetImagePath,
                        loadIncrementKg = parsedLoadIncrement
                    )
                    feedbackMessage.value = str(
                        R.string.catalog_feedback_equipment_updated,
                        cleanName,
                        fallback = "Aparelho \"$cleanName\" atualizado."
                    )
                }
                usageTelemetry.record(UsageEventType.EQUIPMENT_SAVED)
                formError.value = null
                onSuccess()
            } catch (ce: CancellationException) {
                if (newlySavedPath != null) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        mediaStorage.deleteImage(newlySavedPath)
                    }
                }
                throw ce
            } catch (t: Throwable) {
                if (newlySavedPath != null) {
                    withContext(ioDispatcher) {
                        mediaStorage.deleteImage(newlySavedPath)
                    }
                }
                formError.value = t.message ?: str(
                    R.string.catalog_error_invalid_data,
                    fallback = "Dados inválidos." // i18n-ignore: JVM test fallback when appContext is null
                )
            } finally {
                isSaving = false
            }
        }
    }

    fun deleteEquipment(equipment: EquipmentEntity) {
        viewModelScope.launch {
            try {
                catalogRepository.deleteEquipment(equipment.id)
                usageTelemetry.record(UsageEventType.EQUIPMENT_DELETED)
                feedbackMessage.value = str(
                    R.string.catalog_feedback_equipment_deleted,
                    equipment.name,
                    fallback = "Aparelho \"${equipment.name}\" excluído." // i18n-ignore: JVM test fallback when appContext is null
                )
            } catch (e: ResourceInUseException) {
                feedbackMessage.value = e.message
            }
        }
    }

    fun saveExercise(
        editingId: Long?,
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long?,
        notes: String,
        youtubeUrl: String? = null,
        existingCustomImagePath: String? = null,
        pendingImageUri: Uri? = null,
        removeCustomImage: Boolean = false,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        onSuccess: () -> Unit
    ) {
        if (isSaving) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            formError.value = str(
                R.string.catalog_error_exercise_name_required,
                fallback = "Informe o nome do exercício." // i18n-ignore: JVM test fallback when appContext is null
            )
            return
        }
        if (equipmentId == null) {
            formError.value = str(
                R.string.catalog_error_equipment_required,
                fallback = "Selecione um aparelho."
            )
            return
        }
        isSaving = true
        viewModelScope.launch {
            var newlySavedPath: String? = null
            try {
                val targetImagePath = when {
                    pendingImageUri != null -> {
                        mediaStorage.saveFromUri(MediaKind.EXERCISES, pendingImageUri).getOrElse { err ->
                            formError.value = err.message ?: str(
                                R.string.catalog_error_photo_save_failed,
                                fallback = "Não foi possível salvar a foto." // i18n-ignore: JVM test fallback when appContext is null
                            )
                            return@launch
                        }.also { newlySavedPath = it }
                    }
                    removeCustomImage -> null
                    else -> existingCustomImagePath
                }

                if (editingId == null) {
                    catalogRepository.createExercise(
                        name = cleanName,
                        primaryMuscle = primaryMuscle,
                        secondaryMuscle = secondaryMuscle,
                        equipmentId = equipmentId,
                        notes = notes,
                        youtubeUrl = youtubeUrl,
                        customImagePath = targetImagePath,
                        trackingType = trackingType
                    )
                    feedbackMessage.value = str(
                        R.string.catalog_feedback_exercise_added,
                        cleanName,
                        fallback = "Exercício \"$cleanName\" adicionado." // i18n-ignore: JVM test fallback when appContext is null
                    )
                } else {
                    catalogRepository.updateExercise(
                        id = editingId,
                        name = cleanName,
                        primaryMuscle = primaryMuscle,
                        secondaryMuscle = secondaryMuscle,
                        equipmentId = equipmentId,
                        notes = notes,
                        youtubeUrl = youtubeUrl,
                        customImagePath = targetImagePath,
                        trackingType = trackingType
                    )
                    feedbackMessage.value = str(
                        R.string.catalog_feedback_exercise_updated,
                        cleanName,
                        fallback = "Exercício \"$cleanName\" atualizado." // i18n-ignore: JVM test fallback when appContext is null
                    )
                }
                usageTelemetry.record(UsageEventType.EXERCISE_SAVED)
                formError.value = null
                onSuccess()
            } catch (ce: CancellationException) {
                if (newlySavedPath != null) {
                    withContext(NonCancellable + Dispatchers.IO) {
                        mediaStorage.deleteImage(newlySavedPath)
                    }
                }
                throw ce
            } catch (t: Throwable) {
                if (newlySavedPath != null) {
                    withContext(ioDispatcher) {
                        mediaStorage.deleteImage(newlySavedPath)
                    }
                }
                formError.value = t.message ?: str(
                    R.string.catalog_error_invalid_data,
                    fallback = "Dados inválidos." // i18n-ignore: JVM test fallback when appContext is null
                )
            } finally {
                isSaving = false
            }
        }
    }

    fun deleteExercise(item: ExerciseWithEquipment) {
        viewModelScope.launch {
            try {
                catalogRepository.deleteExercise(item.exercise.id)
                usageTelemetry.record(UsageEventType.EXERCISE_DELETED)
                feedbackMessage.value = str(
                    R.string.catalog_feedback_exercise_deleted,
                    item.exercise.name,
                    fallback = "Exercício \"${item.exercise.name}\" excluído." // i18n-ignore: JVM test fallback when appContext is null
                )
            } catch (e: ResourceInUseException) {
                feedbackMessage.value = e.message
            }
        }
    }

    private fun filterExercises(
        items: List<ExerciseWithEquipment>,
        query: String,
        muscle: MuscleGroup?,
        equipmentId: Long?
    ): List<ExerciseWithEquipment> {
        return items.filter { item ->
            val matchesQuery = query.isEmpty() ||
                CatalogLocalization.exerciseSearchTerms(item).any { it.contains(query) } ||
                item.exercise.notes.normalizePtBrSearch().contains(query)
            val matchesMuscle = muscle == null ||
                item.exercise.primaryMuscle == muscle ||
                item.exercise.secondaryMuscle == muscle
            val matchesEquipment = equipmentId == null || item.exercise.equipmentId == equipmentId
            matchesQuery && matchesMuscle && matchesEquipment
        }
    }

    private fun filterEquipment(
        items: List<EquipmentEntity>,
        query: String,
        category: EquipmentCategory?
    ): List<EquipmentEntity> {
        return items.filter { item ->
            val matchesQuery = query.isEmpty() ||
                CatalogLocalization.equipmentSearchTerms(item).any { it.contains(query) } ||
                item.notes.normalizePtBrSearch().contains(query)
            val matchesCategory = category == null || item.category == category
            matchesQuery && matchesCategory
        }
    }

    companion object {
        fun parseOptionalLoadIncrementKg(raw: String): Double? {
            val normalized = raw.trim().replace(',', '.')
            if (normalized.isEmpty()) return null
            val decimal = normalized.toBigDecimalOrNull()
                ?: throw IllegalArgumentException("Salto de carga inválido.") // i18n-ignore: mapped to localized resource in saveEquipment
            require(decimal.signum() > 0) { "Salto de carga deve ser maior que zero." } // i18n-ignore: mapped to localized resource in saveEquipment
            val asDouble = decimal.toDouble()
            require(asDouble.isFinite() && asDouble > 0.0) { "Salto de carga inválido." } // i18n-ignore: mapped to localized resource in saveEquipment
            return asDouble
        }

        fun formatLoadIncrementInput(value: Double?): String {
            if (value == null || !value.isFinite() || value <= 0.0) return ""
            return java.math.BigDecimal.valueOf(value)
                .stripTrailingZeros()
                .toPlainString()
        }
    }
}
