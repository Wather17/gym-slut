package com.gymslut.app.feature.plans

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.PlanTransferValidationException
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanAiPromptBuilder
import com.gymslut.app.data.repository.PlanImportPreview
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.PlanTransferManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlansUiState(
    val plans: List<TrainingPlanEntity> = emptyList(),
    val catalogExercises: List<ExerciseWithEquipment> = emptyList(),
    val importPreview: PlanImportPreview? = null,
    val activateOnImport: Boolean = false,
    val importError: String? = null,
    val formError: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class PlansViewModel internal constructor(
    private val planRepository: PlanRepository,
    catalogRepository: CatalogRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val appContext: Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        planRepository: PlanRepository,
        catalogRepository: CatalogRepository,
        usageTelemetry: UsageTelemetry
    ) : this(
        planRepository = planRepository,
        catalogRepository = catalogRepository,
        usageTelemetry = usageTelemetry,
        appContext = appContext as Context?
    )

    private fun str(@StringRes resId: Int, vararg args: Any, fallback: String): String =
        appContext?.let { AppLocaleHelper.localizedContext(it).getString(resId, *args) } ?: fallback

    private val formError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val importPreview = MutableStateFlow<PlanImportPreview?>(null)
    private val activateOnImport = MutableStateFlow(false)
    private val importError = MutableStateFlow<String?>(null)

    private data class ImportMeta(
        val preview: PlanImportPreview?,
        val activate: Boolean,
        val error: String?
    )

    val uiState: StateFlow<PlansUiState> = combine(
        planRepository.observeAllPlans(),
        catalogRepository.observeExercisesWithEquipment(),
        combine(importPreview, activateOnImport, importError) { p, a, e -> ImportMeta(p, a, e) },
        formError,
        feedbackMessage
    ) { plans, catalog, imp, error, feedback ->
        PlansUiState(
            plans = plans,
            catalogExercises = catalog,
            importPreview = imp.preview,
            activateOnImport = imp.activate,
            importError = imp.error,
            formError = error,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlansUiState()
    )

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    private var isSavingPlan = false
    private var isImportingPlan = false

    fun savePlan(editingId: Long?, name: String, onSuccess: () -> Unit) {
        if (isSavingPlan) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            formError.value = str(R.string.plans_error_name_required, fallback = "Informe o nome do plano.")
            return
        }
        isSavingPlan = true
        viewModelScope.launch {
            try {
                if (editingId == null) {
                    planRepository.createPlan(cleanName)
                    feedbackMessage.value = str(
                        R.string.plans_feedback_plan_created,
                        cleanName,
                        fallback = "Plano \"$cleanName\" criado."
                    )
                } else {
                    planRepository.renamePlan(editingId, cleanName)
                    feedbackMessage.value = str(
                        R.string.plans_feedback_plan_renamed,
                        cleanName,
                        fallback = "Plano renomeado para \"$cleanName\"."
                    )
                }
                usageTelemetry.record(UsageEventType.TRAINING_PLAN_SAVED)
                formError.value = null
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                formError.value = t.message ?: str(
                    R.string.plans_error_save_failed,
                    fallback = "Não foi possível salvar o plano." // i18n-ignore: JVM test fallback when appContext is null
                )
            } finally {
                isSavingPlan = false
            }
        }
    }

    fun activatePlan(plan: TrainingPlanEntity) {
        viewModelScope.launch {
            planRepository.setActivePlan(plan.id)
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_ACTIVATED)
            feedbackMessage.value = str(
                R.string.plans_feedback_plan_activated,
                plan.name,
                fallback = "Plano \"${plan.name}\" definido como ativo."
            )
        }
    }

    fun deletePlan(plan: TrainingPlanEntity) {
        viewModelScope.launch {
            planRepository.deletePlan(plan.id)
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_DELETED)
            feedbackMessage.value = str(
                R.string.plans_feedback_plan_deleted,
                plan.name,
                fallback = "Plano \"${plan.name}\" excluído." // i18n-ignore: JVM test fallback when appContext is null
            )
        }
    }

    fun analyzeImportJson(rawInput: String) {
        try {
            val parsed = PlanTransferManager.parseAndValidate(rawInput)
            val preview = PlanTransferManager.buildPreview(parsed, uiState.value.catalogExercises)
            importPreview.value = preview
            activateOnImport.value = uiState.value.plans.none { it.isActive }
            importError.value = null
        } catch (e: PlanTransferValidationException) {
            importError.value = e.message ?: str(
                R.string.plans_error_invalid_json,
                fallback = "JSON inválido." // i18n-ignore: JVM test fallback when appContext is null
            )
        }
    }

    fun updateImportPlanName(name: String) {
        importPreview.value = importPreview.value?.copy(planName = name)
    }

    fun replaceUnresolvedExercise(itemKey: String, replacement: ExerciseWithEquipment) {
        val current = importPreview.value ?: return
        importPreview.value = current.copy(
            workouts = current.workouts.map { w ->
                w.copy(
                    exercises = w.exercises.map { ex ->
                        if (ex.key == itemKey) {
                            val targetType = replacement.exercise.trackingType
                            val adjustedReps = when (targetType) {
                                com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS,
                                com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS ->
                                    ex.reps ?: 12
                                else -> 1
                            }
                            val adjustedDuration = when (targetType) {
                                com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION ->
                                    ex.durationSeconds ?: 45
                                com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                                    ex.durationSeconds ?: 1200
                                else -> null
                            }
                            val adjustedDistance = if (targetType == com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                                ex.distanceKm
                            } else {
                                null
                            }
                            ex.copy(
                                resolvedExercise = replacement,
                                ignored = false,
                                reps = adjustedReps,
                                durationSeconds = adjustedDuration,
                                distanceKm = adjustedDistance
                            )
                        } else {
                            ex
                        }
                    }
                )
            }
        )
    }

    fun ignoreUnresolvedExercise(itemKey: String) {
        val current = importPreview.value ?: return
        importPreview.value = current.copy(
            workouts = current.workouts.map { w ->
                w.copy(
                    exercises = w.exercises.map { ex ->
                        if (ex.key == itemKey) ex.copy(ignored = true) else ex
                    }
                )
            }
        )
    }

    fun setActivateOnImport(activate: Boolean) {
        activateOnImport.value = activate
    }

    fun clearImportSession() {
        importPreview.value = null
        importError.value = null
    }

    fun confirmImport(onSuccess: () -> Unit) {
        if (isImportingPlan) return
        val preview = importPreview.value ?: return
        if (!preview.canConfirm) {
            importError.value = preview.firstTypeError ?: if (preview.hasEmptyWorkout) {
                str(
                    R.string.plans_error_empty_workout_import,
                    fallback = "Todo treino precisa manter ao menos 1 exercício ativo." // i18n-ignore: JVM test fallback when appContext is null
                )
            } else {
                str(
                    R.string.plans_error_unresolved_exercises,
                    fallback = "Resolva os exercícios não encontrados antes de importar." // i18n-ignore: JVM test fallback when appContext is null
                )
            }
            return
        }
        isImportingPlan = true
        viewModelScope.launch {
            try {
                planRepository.importPlan(preview, activateOnImport.value)
                usageTelemetry.record(UsageEventType.PLAN_IMPORTED)
                val importedName = preview.planName.trim()
                clearImportSession()
                feedbackMessage.value = str(
                    R.string.plans_feedback_plan_imported,
                    importedName,
                    fallback = "Plano \"$importedName\" importado."
                )
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: PlanTransferValidationException) {
                importError.value = e.message ?: str(
                    R.string.plans_error_import_failed,
                    fallback = "Não foi possível importar o plano." // i18n-ignore: JVM test fallback when appContext is null
                )
            } catch (t: Throwable) {
                val reason = t.message ?: str(
                    R.string.label_error_unexpected,
                    fallback = "erro inesperado"
                )
                importError.value = str(
                    R.string.plans_error_import_failed_with_reason,
                    reason,
                    fallback = "Não foi possível importar o plano: $reason." // i18n-ignore: JVM test fallback when appContext is null
                )
            } finally {
                isImportingPlan = false
            }
        }
    }

    fun buildAiPrompt(): String = PlanAiPromptBuilder.buildPrompt(uiState.value.catalogExercises)

    fun notifyPromptCopied() {
        viewModelScope.launch {
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_AI_PROMPT_COPIED)
        }
        feedbackMessage.value = str(
            R.string.plans_feedback_prompt_copied,
            fallback = "Prompt com catálogo copiado para a área de transferência." // i18n-ignore: JVM test fallback when appContext is null
        )
    }
}
