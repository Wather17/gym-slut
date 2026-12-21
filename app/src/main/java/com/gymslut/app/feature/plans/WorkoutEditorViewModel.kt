package com.gymslut.app.feature.plans

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.model.filterCatalog
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class WorkoutEditorUiState(
    val template: WorkoutTemplateEntity? = null,
    val workoutExercises: List<WorkoutExerciseDetail> = emptyList(),
    val catalogExercises: List<ExerciseWithEquipment> = emptyList(),
    val catalogById: Map<Long, ExerciseWithEquipment> = emptyMap(),
    val pickerSearchQuery: String = "",
    val pickerMuscleFilter: MuscleGroup? = null,
    val isLoading: Boolean = true,
    val formError: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class WorkoutEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val planRepository: PlanRepository,
    catalogRepository: CatalogRepository,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    fun resolveMediaFile(relativePath: String?): File? = mediaStorage.resolveFile(relativePath)

    private val workoutTemplateId: Long = checkNotNull(savedStateHandle["workoutTemplateId"])
    private val templateFlow = MutableStateFlow<WorkoutTemplateEntity?>(null)
    private val templateLoadedFlow = MutableStateFlow(false)
    private val pickerSearch = MutableStateFlow("")
    private val pickerMuscle = MutableStateFlow<MuscleGroup?>(null)
    private val formError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private var isSavingPrescription = false

    init {
        viewModelScope.launch {
            templateFlow.value = planRepository.getTemplateById(workoutTemplateId)
            templateLoadedFlow.value = true
        }
    }

    val uiState: StateFlow<WorkoutEditorUiState> = combine(
        templateFlow,
        templateLoadedFlow,
        planRepository.observeWorkoutExercises(workoutTemplateId),
        catalogRepository.observeExercisesWithEquipment(),
        combine(pickerSearch, pickerMuscle, formError, feedbackMessage) { q, m, err, fb ->
            FilterMeta(q, m, err, fb)
        }
    ) { template, loaded, workoutExercises, catalog, meta ->
        val filteredCatalog = catalog.filterCatalog(meta.searchQuery, meta.muscle)
        WorkoutEditorUiState(
            template = template,
            workoutExercises = workoutExercises,
            catalogExercises = filteredCatalog,
            catalogById = catalog.associateBy { it.exercise.id },
            pickerSearchQuery = meta.searchQuery,
            pickerMuscleFilter = meta.muscle,
            isLoading = !loaded,
            formError = meta.formError,
            feedbackMessage = meta.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutEditorUiState(isLoading = true)
    )

    fun updatePickerSearch(query: String) {
        pickerSearch.value = query
    }

    fun selectPickerMuscle(muscle: MuscleGroup?) {
        pickerMuscle.value = muscle
    }

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    fun addExercise(
        exerciseId: Long,
        targetSetsRaw: String,
        targetRepsRaw: String,
        restSecondsRaw: String,
        targetRepsMinRaw: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        targetDurationRaw: String = "",
        targetDistanceKmRaw: String = "",
        onSuccess: () -> Unit
    ) {
        if (isSavingPrescription) return
        val validated = validatePrescription(
            trackingType = trackingType,
            targetSetsRaw = targetSetsRaw,
            targetRepsRaw = targetRepsRaw,
            targetRepsMinRaw = targetRepsMinRaw,
            restSecondsRaw = restSecondsRaw,
            targetDurationRaw = targetDurationRaw,
            targetDistanceKmRaw = targetDistanceKmRaw
        ) ?: return
        isSavingPrescription = true
        viewModelScope.launch {
            try {
                planRepository.addExerciseToWorkout(
                    workoutTemplateId = workoutTemplateId,
                    exerciseId = exerciseId,
                    targetSets = validated.sets,
                    targetReps = validated.reps,
                    targetRepsMin = validated.repsMin,
                    restSeconds = validated.restSeconds,
                    targetDurationSeconds = validated.targetDurationSeconds,
                    targetDistanceKm = validated.targetDistanceKm
                )
                usageTelemetry.record(UsageEventType.WORKOUT_TEMPLATE_SAVED)
                formError.value = null
                feedbackMessage.value = "Exercício adicionado ao treino."
                onSuccess()
            } catch (e: Exception) {
                formError.value = e.message ?: "Não foi possível adicionar o exercício."
            } finally {
                isSavingPrescription = false
            }
        }
    }

    fun updatePrescription(
        workoutExerciseId: Long,
        targetSetsRaw: String,
        targetRepsRaw: String,
        restSecondsRaw: String,
        targetRepsMinRaw: String = "",
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
        targetDurationRaw: String = "",
        targetDistanceKmRaw: String = "",
        onSuccess: () -> Unit
    ) {
        if (isSavingPrescription) return
        val validated = validatePrescription(
            trackingType = trackingType,
            targetSetsRaw = targetSetsRaw,
            targetRepsRaw = targetRepsRaw,
            targetRepsMinRaw = targetRepsMinRaw,
            restSecondsRaw = restSecondsRaw,
            targetDurationRaw = targetDurationRaw,
            targetDistanceKmRaw = targetDistanceKmRaw
        ) ?: return
        isSavingPrescription = true
        viewModelScope.launch {
            try {
                planRepository.updateWorkoutExercise(
                    id = workoutExerciseId,
                    targetSets = validated.sets,
                    targetReps = validated.reps,
                    targetRepsMin = validated.repsMin,
                    restSeconds = validated.restSeconds,
                    targetDurationSeconds = validated.targetDurationSeconds,
                    targetDistanceKm = validated.targetDistanceKm
                )
                usageTelemetry.record(UsageEventType.WORKOUT_TEMPLATE_SAVED)
                formError.value = null
                feedbackMessage.value = "Prescrição atualizada."
                onSuccess()
            } catch (e: Exception) {
                formError.value = e.message ?: "Não foi possível atualizar a prescrição."
            } finally {
                isSavingPrescription = false
            }
        }
    }

    fun removeExercise(workoutExerciseId: Long) {
        viewModelScope.launch {
            planRepository.removeWorkoutExercise(workoutExerciseId)
            usageTelemetry.record(UsageEventType.WORKOUT_TEMPLATE_SAVED)
            feedbackMessage.value = "Exercício removido do treino."
        }
    }

    fun moveExercise(workoutExerciseId: Long, moveUp: Boolean) {
        viewModelScope.launch {
            planRepository.moveWorkoutExercise(workoutTemplateId, workoutExerciseId, moveUp)
        }
    }

    private fun validatePrescription(
        trackingType: ExerciseTrackingType,
        targetSetsRaw: String,
        targetRepsRaw: String,
        targetRepsMinRaw: String,
        restSecondsRaw: String,
        targetDurationRaw: String,
        targetDistanceKmRaw: String
    ): PrescriptionValues? {
        val sets = targetSetsRaw.trim().toIntOrNull()
        if (sets == null || sets !in 1..com.gymslut.app.data.repository.PlanTransferManager.MAX_SETS) {
            formError.value = "Informe um número de séries válido (1..${com.gymslut.app.data.repository.PlanTransferManager.MAX_SETS})."
            return null
        }
        val rest = restSecondsRaw.trim().toIntOrNull()
        if (rest == null || rest !in 0..com.gymslut.app.data.repository.PlanTransferManager.MAX_REST_SECONDS) {
            formError.value = "Informe um descanso válido em segundos (0..${com.gymslut.app.data.repository.PlanTransferManager.MAX_REST_SECONDS})."
            return null
        }
        return when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val reps = targetRepsRaw.trim().toIntOrNull()
                if (reps == null || reps !in 1..com.gymslut.app.data.repository.PlanTransferManager.MAX_REPS) {
                    formError.value = "Informe um número de repetições válido (1..${com.gymslut.app.data.repository.PlanTransferManager.MAX_REPS})."
                    return null
                }
                val repsMin = if (targetRepsMinRaw.isBlank()) {
                    null
                } else {
                    targetRepsMinRaw.trim().toIntOrNull()?.takeIf { it in 1..reps }
                        ?: run {
                            formError.value = "Informe o mínimo de repetições entre 1 e $reps."
                            return null
                        }
                }
                PrescriptionValues(sets = sets, reps = reps, restSeconds = rest, repsMin = repsMin)
            }

            ExerciseTrackingType.DURATION -> {
                val durationSeconds = targetDurationRaw.trim().toIntOrNull()
                if (durationSeconds == null || durationSeconds !in 1..com.gymslut.app.data.repository.PlanTransferManager.MAX_DURATION_SECONDS) {
                    formError.value = "Informe um tempo alvo válido em segundos (1..${com.gymslut.app.data.repository.PlanTransferManager.MAX_DURATION_SECONDS})."
                    return null
                }
                PrescriptionValues(
                    sets = sets,
                    reps = 1,
                    restSeconds = rest,
                    targetDurationSeconds = durationSeconds
                )
            }

            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                val durationSeconds = ExerciseMetricsFormatter.parseMinutesToSeconds(targetDurationRaw)
                if (durationSeconds == null || durationSeconds !in 1..com.gymslut.app.data.repository.PlanTransferManager.MAX_DURATION_SECONDS) {
                    formError.value = "Informe um tempo válido em minutos (1..${com.gymslut.app.data.repository.PlanTransferManager.MAX_DURATION_MINUTES})."
                    return null
                }
                val distanceKm = if (targetDistanceKmRaw.isBlank()) {
                    null
                } else {
                    val parsed = ExerciseMetricsFormatter.parseDecimalInput(targetDistanceKmRaw)
                    if (parsed == null || parsed < 0.0 || parsed > com.gymslut.app.data.repository.PlanTransferManager.MAX_DISTANCE_KM) {
                        formError.value = "Informe uma distância válida em km (0..${com.gymslut.app.data.repository.PlanTransferManager.MAX_DISTANCE_KM.toInt()})."
                        return null
                    }
                    parsed
                }
                PrescriptionValues(
                    sets = sets,
                    reps = 1,
                    restSeconds = rest,
                    targetDurationSeconds = durationSeconds,
                    targetDistanceKm = distanceKm
                )
            }
        }
    }

    private data class PrescriptionValues(
        val sets: Int,
        val reps: Int,
        val restSeconds: Int,
        val targetDurationSeconds: Int? = null,
        val targetDistanceKm: Double? = null,
        val repsMin: Int? = null
    )

    private data class FilterMeta(
        val searchQuery: String,
        val muscle: MuscleGroup?,
        val formError: String?,
        val feedbackMessage: String?
    )
}
