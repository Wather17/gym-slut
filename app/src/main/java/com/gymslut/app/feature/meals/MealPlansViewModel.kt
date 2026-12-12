package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.repository.MealPlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MealPlansUiState(
    val plans: List<MealPlanEntity> = emptyList(),
    val editorError: String? = null,
    val bannerMessage: String? = null
)

@HiltViewModel
class MealPlansViewModel @Inject constructor(
    private val mealPlanRepository: MealPlanRepository
) : ViewModel() {

    private val editorError = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MealPlansUiState> = combine(
        mealPlanRepository.observeAllPlans(),
        editorError,
        bannerMessage
    ) { plans, err, banner ->
        MealPlansUiState(
            plans = plans,
            editorError = err,
            bannerMessage = banner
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
            bannerMessage.value = "Plano \"${plan.name}\" excluído."
        }
    }
}
