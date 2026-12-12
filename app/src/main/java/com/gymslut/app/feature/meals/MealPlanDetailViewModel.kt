package com.gymslut.app.feature.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.meals.MealNutritionCalculator
import com.gymslut.app.core.meals.MealOptionNutrition
import com.gymslut.app.core.meals.MealWeeklyAverage
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealPlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MealOptionDetailUi(
    val option: MealOptionEntity,
    val nutrition: MealOptionNutrition
)

data class MealSlotDetailUi(
    val slot: MealSlotEntity,
    val options: List<MealOptionDetailUi>,
    val weeklyAverage: MealWeeklyAverage
)

data class MealPlanDetailUiState(
    val plan: MealPlanEntity? = null,
    val slots: List<MealSlotDetailUi> = emptyList(),
    val planWeeklyAverage: MealWeeklyAverage? = null,
    val bannerMessage: String? = null
)

@HiltViewModel
class MealPlanDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository
) : ViewModel() {

    private val mealPlanId: Long = checkNotNull(savedStateHandle["mealPlanId"])
    private val bannerMessage = MutableStateFlow<String?>(null)

    private val planContentFlow = combine(
        mealPlanRepository.observePlanById(mealPlanId),
        mealPlanRepository.observeSlotsForPlan(mealPlanId),
        mealPlanRepository.observeOptionsForPlan(mealPlanId),
        mealPlanRepository.observeItemsForPlan(mealPlanId),
        foodRepository.observeAllFoods()
    ) { plan, slots, options, items, foods ->
        val foodsById = foods.associateBy { it.id }
        val itemsByOption = items.groupBy { it.mealOptionId }
        val optionsBySlot = options.groupBy { it.mealSlotId }

        val allOptionPairs = mutableListOf<Pair<MealOptionEntity, MealOptionNutrition>>()
        val slotUiList = slots.map { slot ->
            val slotOptions = optionsBySlot[slot.id].orEmpty().map { option ->
                val paired = itemsByOption[option.id].orEmpty().mapNotNull { item ->
                    foodsById[item.foodItemId]?.let { food -> item to food }
                }
                val nutrition = MealNutritionCalculator.calculateOption(paired)
                allOptionPairs += option to nutrition
                MealOptionDetailUi(option = option, nutrition = nutrition)
            }
            val slotAverage = MealNutritionCalculator.calculateWeeklyDailyAverage(
                slotOptions.map { it.option to it.nutrition }
            )
            MealSlotDetailUi(slot = slot, options = slotOptions, weeklyAverage = slotAverage)
        }

        val planAverage = MealNutritionCalculator.calculateWeeklyDailyAverage(allOptionPairs)
        MealPlanDetailUiState(
            plan = plan,
            slots = slotUiList,
            planWeeklyAverage = planAverage.takeIf { it.totalWeeklyOccurrences > 0 }
        )
    }

    val uiState: StateFlow<MealPlanDetailUiState> = combine(
        planContentFlow,
        bannerMessage
    ) { content, banner ->
        content.copy(bannerMessage = banner)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MealPlanDetailUiState()
    )

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun addSlot(mealType: MealType, label: String) {
        viewModelScope.launch {
            runCatching {
                mealPlanRepository.addSlot(mealPlanId, mealType, label)
            }.onSuccess {
                bannerMessage.value = "Refeição adicionada."
            }.onFailure { err ->
                bannerMessage.value = err.message ?: "Não foi possível adicionar a refeição."
            }
        }
    }

    fun deleteSlot(slotId: Long) {
        viewModelScope.launch {
            mealPlanRepository.deleteSlot(slotId)
            bannerMessage.value = "Refeição removida."
        }
    }

    fun adjustOccurrences(option: MealOptionEntity, delta: Int) {
        val next = (option.occurrencesPerWeek + delta).coerceIn(0, 21)
        if (next == option.occurrencesPerWeek) return
        viewModelScope.launch {
            mealPlanRepository.updateOptionOccurrences(option.id, next)
        }
    }

    fun swapOccurrence(fromOptionId: Long, toOptionId: Long, count: Int = 1) {
        viewModelScope.launch {
            runCatching {
                mealPlanRepository.swapOptionOccurrences(fromOptionId, toOptionId, count)
            }.onSuccess {
                bannerMessage.value = "Ocorrência transferida sem alterar ingredientes."
            }.onFailure { err ->
                bannerMessage.value = err.message ?: "Não foi possível trocar ocorrência."
            }
        }
    }

    fun duplicateOption(sourceOptionId: Long, targetSlotId: Long) {
        viewModelScope.launch {
            runCatching {
                mealPlanRepository.duplicateOptionToSlot(sourceOptionId, targetSlotId)
            }.onSuccess {
                bannerMessage.value = "Combinação duplicada com 0×/semana."
            }.onFailure { err ->
                bannerMessage.value = err.message ?: "Não foi possível duplicar a combinação."
            }
        }
    }

    fun deleteOption(optionId: Long) {
        viewModelScope.launch {
            mealPlanRepository.deleteOption(optionId)
            bannerMessage.value = "Combinação removida."
        }
    }
}
