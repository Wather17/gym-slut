package com.gymslut.app.feature.plans

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.PlanTransferManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TemplateSummary(
    val exerciseCount: Int,
    val totalSets: Int
)

data class PlanDetailUiState(
    val plan: TrainingPlanEntity? = null,
    val templates: List<WorkoutTemplateEntity> = emptyList(),
    val templateSummaries: Map<Long, TemplateSummary> = emptyMap(),
    val scheduleByDay: Map<Int, Long?> = (1..7).associateWith { null },
    val isLoading: Boolean = true,
    val formError: String? = null,
    val feedbackMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanDetailViewModel internal constructor(
    savedStateHandle: SavedStateHandle,
    private val planRepository: PlanRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val appContext: Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        savedStateHandle: SavedStateHandle,
        planRepository: PlanRepository,
        usageTelemetry: UsageTelemetry
    ) : this(
        savedStateHandle = savedStateHandle,
        planRepository = planRepository,
        usageTelemetry = usageTelemetry,
        appContext = appContext as Context?
    )

    private fun str(@StringRes resId: Int, vararg args: Any, fallback: String): String =
        appContext?.let { AppLocaleHelper.localizedContext(it).getString(resId, *args) } ?: fallback

    private val planId: Long = checkNotNull(savedStateHandle["planId"])
    private val formError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private var pendingExportJson: String? = null
    private var isSavingTemplate = false

    private val templatesFlow = planRepository.observeTemplatesForPlan(planId)
    private val templateSummariesFlow = templatesFlow.flatMapLatest { templates ->
        if (templates.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(
                templates.map { template ->
                    planRepository.observeWorkoutExercises(template.id).map { items ->
                        template.id to TemplateSummary(
                            exerciseCount = items.size,
                            totalSets = items.sumOf { it.targetSets }
                        )
                    }
                }
            ) { pairs -> pairs.toMap() }
        }
    }

    val uiState: StateFlow<PlanDetailUiState> = combine(
        planRepository.observeAllPlans().map { plans -> plans.firstOrNull { it.id == planId } },
        templatesFlow,
        templateSummariesFlow,
        planRepository.observeScheduleForPlan(planId),
        combine(formError, feedbackMessage) { err, fb -> err to fb }
    ) { plan, templates, summaries, schedule, (error, feedback) ->
        val scheduleMap = (1..7).associateWith { day ->
            schedule.firstOrNull { it.dayOfWeek == day }?.workoutTemplateId
        }
        PlanDetailUiState(
            plan = plan,
            templates = templates,
            templateSummaries = summaries,
            scheduleByDay = scheduleMap,
            isLoading = false,
            formError = error,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanDetailUiState(isLoading = true)
    )

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    fun activatePlan() {
        viewModelScope.launch {
            planRepository.setActivePlan(planId)
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_ACTIVATED)
            feedbackMessage.value = str(
                R.string.plan_detail_feedback_plan_activated,
                fallback = "Plano definido como ativo."
            )
        }
    }

    fun saveWorkoutTemplate(editingId: Long?, name: String, onSuccess: () -> Unit) {
        if (isSavingTemplate) return
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            formError.value = str(
                R.string.plan_detail_error_workout_name_required,
                fallback = "Informe o nome do treino."
            )
            return
        }
        isSavingTemplate = true
        viewModelScope.launch {
            try {
                if (editingId == null) {
                    planRepository.createWorkoutTemplate(planId, cleanName)
                    feedbackMessage.value = str(
                        R.string.plan_detail_feedback_workout_created,
                        cleanName,
                        fallback = "Treino \"$cleanName\" criado."
                    )
                } else {
                    planRepository.renameWorkoutTemplate(editingId, cleanName)
                    feedbackMessage.value = str(
                        R.string.plan_detail_feedback_workout_renamed,
                        cleanName,
                        fallback = "Treino renomeado para \"$cleanName\"."
                    )
                }
                usageTelemetry.record(UsageEventType.WORKOUT_TEMPLATE_SAVED)
                formError.value = null
                onSuccess()
            } catch (e: DuplicateResourceException) {
                formError.value = e.message
            } catch (e: IllegalArgumentException) {
                formError.value = e.message ?: str(
                    R.string.plan_detail_error_save_workout_failed,
                    fallback = "Não foi possível salvar o treino." // i18n-ignore: JVM test fallback when appContext is null
                )
            } finally {
                isSavingTemplate = false
            }
        }
    }

    fun deleteWorkoutTemplate(template: WorkoutTemplateEntity) {
        viewModelScope.launch {
            planRepository.deleteWorkoutTemplate(template.id)
            usageTelemetry.record(UsageEventType.WORKOUT_TEMPLATE_DELETED)
            feedbackMessage.value = str(
                R.string.plan_detail_feedback_workout_deleted,
                template.name,
                fallback = "Treino \"${template.name}\" excluído." // i18n-ignore: JVM test fallback when appContext is null
            )
        }
    }

    fun moveWorkoutTemplate(template: WorkoutTemplateEntity, moveUp: Boolean) {
        viewModelScope.launch {
            planRepository.moveWorkoutTemplate(planId, template.id, moveUp)
        }
    }

    fun setScheduleDay(dayOfWeek: Int, workoutTemplateId: Long?) {
        viewModelScope.launch {
            planRepository.setScheduleDay(planId, dayOfWeek, workoutTemplateId)
            usageTelemetry.record(UsageEventType.WORKOUT_SCHEDULE_UPDATED)
        }
    }

    fun exportPlanJson(onReady: (json: String, suggestedFileName: String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = planRepository.exportPlanToJson(planId)
                val planName = uiState.value.plan?.name
                    ?: str(R.string.plan_detail_default_export_name, fallback = "plano")
                val fileName = PlanTransferManager.suggestExportFileName(planName)
                pendingExportJson = json
                onReady(json, fileName)
            } catch (e: IllegalArgumentException) {
                feedbackMessage.value = e.message ?: str(
                    R.string.plan_detail_error_export_failed,
                    fallback = "Não foi possível exportar o plano." // i18n-ignore: JVM test fallback when appContext is null
                )
            }
        }
    }

    fun consumePendingExportJson(): String? {
        val json = pendingExportJson
        pendingExportJson = null
        return json
    }

    fun clearPendingExportJson() {
        pendingExportJson = null
    }

    fun notifyJsonCopied() {
        pendingExportJson = null
        viewModelScope.launch {
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_EXPORTED)
        }
        feedbackMessage.value = str(
            R.string.plan_detail_feedback_json_copied,
            fallback = "JSON do plano copiado para a área de transferência." // i18n-ignore: JVM test fallback when appContext is null
        )
    }

    fun notifyJsonSaved() {
        viewModelScope.launch {
            usageTelemetry.record(UsageEventType.TRAINING_PLAN_EXPORTED)
        }
        feedbackMessage.value = str(
            R.string.plan_detail_feedback_json_saved,
            fallback = "Plano exportado em JSON."
        )
    }

    fun notifyJsonSaveFailed(errorMessage: String?) {
        feedbackMessage.value = errorMessage?.takeIf { it.isNotBlank() }
            ?: str(
                R.string.plan_detail_error_save_json,
                fallback = "Não foi possível salvar o arquivo JSON." // i18n-ignore: JVM test fallback when appContext is null
            )
    }
}
