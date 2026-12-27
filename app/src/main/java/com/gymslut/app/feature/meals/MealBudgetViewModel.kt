package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.meals.MealBudgetCalculator
import com.gymslut.app.core.meals.MealPlanBudgetProjection
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.time.CurrentDateProvider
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
import kotlinx.coroutines.launch
import java.time.LocalDate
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
    foodPriceRepository: FoodPriceRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val currentDateProvider: CurrentDateProvider? = null
) : ViewModel() {

    internal constructor(
        mealPlanRepository: MealPlanRepository,
        foodRepository: FoodRepository,
        foodPriceRepository: FoodPriceRepository
    ) : this(
        mealPlanRepository = mealPlanRepository,
        foodRepository = foodRepository,
        foodPriceRepository = foodPriceRepository,
        usageTelemetry = NoOpUsageTelemetry,
        currentDateProvider = null
    )

    private var lastDaysChangeRecordedDate: LocalDate? = null
    private var recordedDaysChangeFallback: Boolean = false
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

    private fun recordDaysChangedOncePerDay() {
        val provider = currentDateProvider
        val shouldRecord = if (provider != null) {
            val today = provider.today()
            if (lastDaysChangeRecordedDate != today) {
                lastDaysChangeRecordedDate = today
                true
            } else {
                false
            }
        } else if (!recordedDaysChangeFallback) {
            recordedDaysChangeFallback = true
            true
        } else {
            false
        }
        if (shouldRecord) {
            viewModelScope.launch {
                usageTelemetry.record(UsageEventType.MEAL_BUDGET_DAYS_CHANGED)
            }
        }
    }

    fun updateMonthlyDaysInput(raw: String) {
        if (monthlyDaysInput.value != raw) {
            monthlyDaysInput.value = raw
            if (raw.trim().toIntOrNull() != null) {
                recordDaysChangedOncePerDay()
            }
        }
    }

    fun selectMonthlyDaysPreset(days: Int) {
        val next = days.coerceIn(1, 90).toString()
        if (monthlyDaysInput.value != next) {
            monthlyDaysInput.value = next
            recordDaysChangedOncePerDay()
        }
    }
}
