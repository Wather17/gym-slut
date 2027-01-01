package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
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
import kotlinx.coroutines.CancellationException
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
            editorError.value = encodeMealRes(R.string.meals_err_plan_name_required)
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
                    bannerMessage.value = encodeMealRes(R.string.meals_msg_plan_created)
                    editorError.value = null
                    onSaved(newId)
                } else {
                    mealPlanRepository.updatePlan(editingPlan.id, name, notes)
                    bannerMessage.value = encodeMealRes(R.string.meals_msg_plan_updated)
                    editorError.value = null
                    onSaved(editingPlan.id)
                }
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
            } catch (e: DuplicateResourceException) {
                editorError.value = e.message ?: encodeMealRes(R.string.meals_err_plan_duplicate)
            } catch (e: IllegalArgumentException) {
                editorError.value = e.message ?: encodeMealRes(R.string.meals_err_invalid_data)
            }
        }
    }

    fun activatePlan(planId: Long) {
        viewModelScope.launch {
            try {
                mealPlanRepository.activatePlan(planId)
                usageTelemetry.record(UsageEventType.MEAL_PLAN_ACTIVATED)
                bannerMessage.value = encodeMealRes(R.string.meals_msg_plan_activated)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Keep prior active plan unchanged on failure.
            }
        }
    }

    fun deletePlan(plan: MealPlanEntity) {
        viewModelScope.launch {
            mealPlanRepository.deletePlan(plan.id)
            usageTelemetry.record(UsageEventType.MEAL_PLAN_DELETED)
            bannerMessage.value = encodeMealRes(R.string.meals_msg_plan_deleted, plan.name)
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
                    it.copy(error = e.message ?: encodeMealRes(R.string.meals_err_import_json_invalid))
                }
            } catch (e: IllegalArgumentException) {
                importState.update {
                    it.copy(error = e.message ?: encodeMealRes(R.string.meals_err_import_json_analyze_failed))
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
            try {
                val prompt = manager.buildAiPrompt()
                onPromptReady(prompt)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Exception) {
                bannerMessage.value = t.message ?: encodeMealRes(R.string.meals_err_ai_prompt_failed)
            }
        }
    }

    fun notifyPromptCopied() {
        viewModelScope.launch {
            usageTelemetry.record(UsageEventType.MEAL_PLAN_AI_PROMPT_COPIED)
        }
        bannerMessage.value = encodeMealRes(R.string.meals_msg_ai_prompt_copied)
    }

    fun confirmImport(onImported: (Long) -> Unit = {}) {
        val manager = transferManager ?: return
        val currentSlice = importState.value
        val preview = currentSlice.preview ?: return
        if (currentSlice.isImporting) return

        viewModelScope.launch {
            var importSucceeded = false
            importState.update { it.copy(isImporting = true, error = null) }
            try {
                val planId = manager.commitImport(
                    preview = preview,
                    activateOnImport = currentSlice.activateOnImport
                )
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
                usageTelemetry.record(UsageEventType.MEAL_PLAN_IMPORTED)
                importSucceeded = true
                importState.value = ImportUiSlice()
                bannerMessage.value = encodeMealRes(R.string.meals_msg_plan_imported, preview.planName.trim())
                onImported(planId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: DuplicateResourceException) {
                importState.update {
                    it.copy(error = e.message ?: encodeMealRes(R.string.meals_err_plan_duplicate))
                }
            } catch (e: MealPlanTransferValidationException) {
                importState.update {
                    it.copy(error = e.message ?: encodeMealRes(R.string.meals_err_import_invalid_data))
                }
            } catch (e: IllegalArgumentException) {
                importState.update {
                    it.copy(error = e.message ?: encodeMealRes(R.string.meals_err_import_invalid_data))
                }
            } finally {
                if (!importSucceeded) {
                    importState.update { it.copy(isImporting = false) }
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
