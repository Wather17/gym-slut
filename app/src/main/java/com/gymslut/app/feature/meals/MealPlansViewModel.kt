package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.MealPlanTransferFoodDto
import com.gymslut.app.data.model.MealPlanTransferValidationException
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealPlanImportItemAction
import com.gymslut.app.data.repository.MealPlanImportPreview
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.MealPlanTransferManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MealPlansUiState(
    val plans: List<MealPlanEntity> = emptyList(),
    val localFoods: List<FoodItemEntity> = emptyList(),
    val editorError: String? = null,
    val bannerMessage: String? = null,
    val importPreview: MealPlanImportPreview? = null,
    val activateOnImport: Boolean = true,
    val importError: String? = null,
    val isImporting: Boolean = false
)

private data class ImportUiSlice(
    val preview: MealPlanImportPreview? = null,
    val activateOnImport: Boolean = true,
    val error: String? = null,
    val isImporting: Boolean = false
)

@HiltViewModel
class MealPlansViewModel private constructor(
    private val mealPlanRepository: MealPlanRepository,
    private val foodRepository: FoodRepository?,
    private val transferManager: MealPlanTransferManager?,
    private val usageTelemetry: UsageTelemetry,
    @Suppress("UNUSED_PARAMETER") marker: Unit
) : ViewModel() {

    @Inject
    constructor(
        mealPlanRepository: MealPlanRepository,
        foodRepository: FoodRepository,
        transferManager: MealPlanTransferManager,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
    ) : this(mealPlanRepository, foodRepository, transferManager, usageTelemetry, Unit)

    constructor(mealPlanRepository: MealPlanRepository) : this(
        mealPlanRepository = mealPlanRepository,
        foodRepository = null,
        transferManager = null,
        usageTelemetry = NoOpUsageTelemetry,
        marker = Unit
    )

    private val editorError = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)
    private val importState = MutableStateFlow(ImportUiSlice())

    val uiState: StateFlow<MealPlansUiState> = combine(
        mealPlanRepository.observeAllPlans(),
        foodRepository?.observeAllFoods() ?: flowOf(emptyList()),
        editorError,
        bannerMessage,
        importState
    ) { plans, foods, err, banner, imp ->
        MealPlansUiState(
            plans = plans,
            localFoods = foods,
            editorError = err,
            bannerMessage = banner,
            importPreview = imp.preview,
            activateOnImport = imp.activateOnImport,
            importError = imp.error,
            isImporting = imp.isImporting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MealPlansUiState()
    )

    fun clearEditorError() {
        editorError.value = null
    }

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun savePlan(
        editingPlan: MealPlanEntity?,
        name: String,
        notes: String,
        activate: Boolean,
        onSaved: (Long?) -> Unit
    ) {
        if (name.trim().isEmpty()) {
            editorError.value = "Informe o nome do plano alimentar."
            return
        }
        viewModelScope.launch {
            try {
                if (editingPlan == null) {
                    val newId = mealPlanRepository.createPlan(
                        name = name,
                        notes = notes,
                        activate = activate
                    )
                    bannerMessage.value = "Plano alimentar criado."
                    editorError.value = null
                    onSaved(newId)
                } else {
                    mealPlanRepository.updatePlan(editingPlan.id, name, notes)
                    bannerMessage.value = "Plano alimentar atualizado."
                    editorError.value = null
                    onSaved(editingPlan.id)
                }
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
            } catch (e: DuplicateResourceException) {
                editorError.value = e.message ?: "Plano alimentar duplicado."
            } catch (e: IllegalArgumentException) {
                editorError.value = e.message ?: "Dados inválidos."
            }
        }
    }

    fun activatePlan(planId: Long) {
        viewModelScope.launch {
            runCatching { mealPlanRepository.activatePlan(planId) }
                .onSuccess { bannerMessage.value = "Plano alimentar ativado." }
        }
    }

    fun deletePlan(plan: MealPlanEntity) {
        viewModelScope.launch {
            mealPlanRepository.deletePlan(plan.id)
            usageTelemetry.record(UsageEventType.MEAL_PLAN_DELETED)
            bannerMessage.value = "Plano \"${plan.name}\" excluído."
        }
    }

    fun analyzeImportJson(rawJson: String) {
        val manager = transferManager ?: return
        viewModelScope.launch {
            try {
                val preview = manager.analyzeJson(rawJson)
                importState.update {
                    it.copy(
                        preview = preview,
                        error = null
                    )
                }
            } catch (e: MealPlanTransferValidationException) {
                importState.update {
                    it.copy(error = e.message ?: "JSON de plano alimentar inválido.")
                }
            } catch (e: IllegalArgumentException) {
                importState.update {
                    it.copy(error = e.message ?: "Erro ao analisar o JSON.")
                }
            }
        }
    }

    fun updateImportPlanName(name: String) {
        importState.update { slice ->
            val current = slice.preview ?: return@update slice
            slice.copy(preview = current.copy(planName = name), error = null)
        }
    }

    fun toggleActivateOnImport(activate: Boolean) {
        importState.update { it.copy(activateOnImport = activate) }
    }

    fun linkImportItemToLocalFood(itemKey: String, food: FoodItemEntity) {
        updateImportItemAction(itemKey, MealPlanImportItemAction.UseLocalFood(food))
    }

    fun createImportItemNewFood(itemKey: String, foodDto: MealPlanTransferFoodDto) {
        updateImportItemAction(itemKey, MealPlanImportItemAction.CreateNewFood(foodDto))
    }

    fun ignoreImportItem(itemKey: String) {
        updateImportItemAction(itemKey, MealPlanImportItemAction.IgnoreItem)
    }

    fun clearImportPreview() {
        importState.update { it.copy(preview = null, error = null) }
    }

    fun clearImportState() {
        importState.value = ImportUiSlice()
    }

    fun buildAiPrompt(onPromptReady: (String) -> Unit) {
        val manager = transferManager ?: return
        viewModelScope.launch {
            runCatching { manager.buildAiPrompt() }
                .onSuccess(onPromptReady)
                .onFailure {
                    bannerMessage.value = it.message ?: "Não foi possível gerar o prompt alimentar."
                }
        }
    }

    fun notifyPromptCopied() {
        bannerMessage.value = "Prompt alimentar copiado para a área de transferência."
    }

    fun confirmImport(onImported: (Long) -> Unit = {}) {
        val manager = transferManager ?: return
        val currentSlice = importState.value
        val preview = currentSlice.preview ?: return
        if (currentSlice.isImporting) return

        viewModelScope.launch {
            importState.update { it.copy(isImporting = true, error = null) }
            try {
                val planId = manager.commitImport(
                    preview = preview,
                    activateOnImport = currentSlice.activateOnImport
                )
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
                importState.value = ImportUiSlice()
                bannerMessage.value = "Plano \"${preview.planName.trim()}\" importado."
                onImported(planId)
            } catch (e: DuplicateResourceException) {
                importState.update {
                    it.copy(isImporting = false, error = e.message ?: "Plano alimentar duplicado.")
                }
            } catch (e: MealPlanTransferValidationException) {
                importState.update {
                    it.copy(isImporting = false, error = e.message ?: "Dados inválidos na importação.")
                }
            } catch (e: IllegalArgumentException) {
                importState.update {
                    it.copy(isImporting = false, error = e.message ?: "Dados inválidos na importação.")
                }
            }
        }
    }

    private fun updateImportItemAction(itemKey: String, newAction: MealPlanImportItemAction) {
        importState.update { slice ->
            val current = slice.preview ?: return@update slice
            val updatedMeals = current.meals.map { meal ->
                meal.copy(
                    options = meal.options.map { option ->
                        option.copy(
                            items = option.items.map { item ->
                                if (item.key == itemKey) item.copy(action = newAction) else item
                            }
                        )
                    }
                )
            }
            slice.copy(preview = current.copy(meals = updatedMeals), error = null)
        }
    }
}
