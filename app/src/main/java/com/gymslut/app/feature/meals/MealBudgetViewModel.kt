package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.meals.MealBudgetCalculator
import com.gymslut.app.core.meals.MealPlanBudgetProjection
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealPlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MealBudgetUiState(
    val activePlanName: String? = null,
    val monthlyDaysInput: String = MealBudgetCalculator.DEFAULT_MONTHLY_DAYS.toString(),
    val projection: MealPlanBudgetProjection? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MealBudgetViewModel @Inject constructor(
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository,
    foodPriceRepository: FoodPriceRepository
) : ViewModel() {

    private val monthlyDaysInput = MutableStateFlow(MealBudgetCalculator.DEFAULT_MONTHLY_DAYS.toString())

    private val planDataFlow = mealPlanRepository.observeActivePlan().flatMapLatest { plan ->
        if (plan == null) {
            flowOf(null)
        } else {
            combine(
                mealPlanRepository.observeSlotsForPlan(plan.id),
                mealPlanRepository.observeOptionsForPlan(plan.id),
                mealPlanRepository.observeItemsForPlan(plan.id)
            ) { slots, options, items ->
                Triple(plan.name, slots, options to items)
            }
        }
    }

    val uiState: StateFlow<MealBudgetUiState> = combine(
        planDataFlow,
        foodRepository.observeAllFoods(),
        foodPriceRepository.observeAllPrices(),
        monthlyDaysInput
    ) { planData, foods, prices, rawDays ->
        if (planData == null) {
            MealBudgetUiState(
                activePlanName = null,
                monthlyDaysInput = rawDays,
                projection = null
            )
        } else {
            val (planName, slots, optionsAndItems) = planData
            val (options, items) = optionsAndItems
            val days = rawDays.trim().toIntOrNull()?.coerceIn(1, 90)
                ?: MealBudgetCalculator.DEFAULT_MONTHLY_DAYS
            val projection = MealBudgetCalculator.projectPlan(
                slots = slots,
                optionsBySlot = options.groupBy { it.mealSlotId },
                itemsByOption = items.groupBy { it.mealOptionId },
                foodsById = foods.associateBy { it.id },
                pricesByFoodId = prices.associateBy { it.foodItemId },
                monthlyDays = days
            )
            MealBudgetUiState(
                activePlanName = planName,
                monthlyDaysInput = rawDays,
                projection = projection
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MealBudgetUiState()
    )

    fun updateMonthlyDaysInput(raw: String) {
        monthlyDaysInput.value = raw
    }

    fun selectMonthlyDaysPreset(days: Int) {
        monthlyDaysInput.value = days.coerceIn(1, 90).toString()
    }
}
