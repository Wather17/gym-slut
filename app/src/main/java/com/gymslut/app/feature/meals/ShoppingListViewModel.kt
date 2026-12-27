package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.meals.ShoppingListGenerator
import com.gymslut.app.core.meals.ShoppingListResult
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.ShoppingRepository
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
import javax.inject.Inject

data class ShoppingListUiState(
    val activePlanName: String? = null,
    val periodWeeks: Int = 1,
    val listResult: ShoppingListResult = ShoppingListResult(
        periodWeeks = 1,
        hasPlannedFrequencies = false,
        essentialItems = emptyList(),
        optionalPlannedItems = emptyList(),
        manualOptionalItems = emptyList()
    ),
    val catalogFoods: List<FoodItemEntity> = emptyList(),
    val pickerSearch: String = "",
    val pickerCategory: FoodCategory? = null,
    val bannerMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShoppingListViewModel @Inject constructor(
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository,
    foodPriceRepository: FoodPriceRepository,
    private val shoppingRepository: ShoppingRepository,
    private val usageTelemetry: com.gymslut.app.core.telemetry.UsageTelemetry = com.gymslut.app.core.telemetry.NoOpUsageTelemetry,
    private val currentDateProvider: com.gymslut.app.core.time.CurrentDateProvider? = null
) : ViewModel() {

    internal constructor(
        mealPlanRepository: MealPlanRepository,
        foodRepository: FoodRepository,
        foodPriceRepository: FoodPriceRepository,
        shoppingRepository: ShoppingRepository
    ) : this(
        mealPlanRepository = mealPlanRepository,
        foodRepository = foodRepository,
        foodPriceRepository = foodPriceRepository,
        shoppingRepository = shoppingRepository,
        usageTelemetry = com.gymslut.app.core.telemetry.NoOpUsageTelemetry,
        currentDateProvider = null
    )

    private var lastCheckedRecordedDate: java.time.LocalDate? = null
    private var recordedItemCheckedFallback: Boolean = false

    private val periodWeeks = MutableStateFlow(1)
    private val pickerSearch = MutableStateFlow("")
    private val pickerCategory = MutableStateFlow<FoodCategory?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)

    private val activePlanFlow = mealPlanRepository.observeActivePlan()

    private val planDataFlow = activePlanFlow.flatMapLatest { plan ->
        if (plan == null) {
            flowOf(Triple(null as String?, emptyList(), emptyMap<Long, List<com.gymslut.app.data.local.entity.MealOptionItemEntity>>()))
        } else {
            combine(
                mealPlanRepository.observeOptionsForPlan(plan.id),
                mealPlanRepository.observeItemsForPlan(plan.id)
            ) { options, items ->
                Triple(plan.name, options, items.groupBy { it.mealOptionId })
            }
        }
    }

    val uiState: StateFlow<ShoppingListUiState> = combine(
        planDataFlow,
        foodRepository.observeAllFoods(),
        foodPriceRepository.observeAllPrices(),
        combine(
            shoppingRepository.observePreferences(),
            shoppingRepository.observeManualItems(),
            shoppingRepository.observeCheckedStates()
        ) { prefs, manuals, checks -> Triple(prefs, manuals, checks) },
        combine(periodWeeks, pickerSearch, pickerCategory, bannerMessage) { p, s, c, b ->
            listOf(p, s, c, b)
        }
    ) { (planName, options, itemsByOption), foods, prices, (prefs, manuals, checks), uiInputs ->
        val period = uiInputs[0] as Int
        val search = uiInputs[1] as String
        val category = uiInputs[2] as FoodCategory?
        val banner = uiInputs[3] as String?

        val foodsById = foods.associateBy { it.id }
        val prefsMap = prefs.associate { it.foodItemId to it.priority }
        val checksMap = checks.associate { it.entryKey to it.checked }
        val pricesByFoodId = prices.associateBy { it.foodItemId }
        val purchaseForms = foods.associate { food ->
            food.id to ShoppingListGenerator.resolvePurchaseForm(food, pricesByFoodId[food.id])
        }

        val generated = ShoppingListGenerator.generate(
            options = options,
            itemsByOption = itemsByOption,
            foodsById = foodsById,
            preferencesByFoodId = prefsMap,
            manualItems = manuals,
            checkedByKey = checksMap,
            periodWeeks = period,
            purchaseFormsByFoodId = purchaseForms
        )

        val cleanSearch = search.trim().normalizePtBrSearch()
        val filteredCatalog = foods.filter { food ->
            (category == null || food.category == category) && food.matchesSearchQuery(cleanSearch)
        }

        ShoppingListUiState(
            activePlanName = planName,
            periodWeeks = period,
            listResult = generated,
            catalogFoods = filteredCatalog,
            pickerSearch = search,
            pickerCategory = category,
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingListUiState()
    )

    private fun recordItemCheckedOncePerDay() {
        val provider = currentDateProvider
        val shouldRecord = if (provider != null) {
            val today = provider.today()
            if (lastCheckedRecordedDate != today) {
                lastCheckedRecordedDate = today
                true
            } else {
                false
            }
        } else if (!recordedItemCheckedFallback) {
            recordedItemCheckedFallback = true
            true
        } else {
            false
        }
        if (shouldRecord) {
            viewModelScope.launch {
                usageTelemetry.record(com.gymslut.app.core.telemetry.UsageEventType.SHOPPING_ITEM_CHECKED)
            }
        }
    }

    fun selectPeriodWeeks(weeks: Int) {
        if (weeks in listOf(1, 2, 4) && periodWeeks.value != weeks) {
            periodWeeks.value = weeks
            viewModelScope.launch {
                usageTelemetry.record(com.gymslut.app.core.telemetry.UsageEventType.SHOPPING_PERIOD_CHANGED)
            }
        }
    }

    fun updatePickerSearch(query: String) {
        pickerSearch.value = query
    }

    fun selectPickerCategory(category: FoodCategory?) {
        pickerCategory.value = category
    }

    fun resetPickerFilters() {
        pickerSearch.value = ""
        pickerCategory.value = null
    }

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun togglePlannedItemChecked(entryKey: String, checked: Boolean) {
        viewModelScope.launch {
            shoppingRepository.setEntryChecked(entryKey, checked)
            if (checked) recordItemCheckedOncePerDay()
        }
    }

    fun togglePriority(foodId: Long, currentPriority: ShoppingPriority) {
        val next = if (currentPriority == ShoppingPriority.ESSENTIAL) {
            ShoppingPriority.OPTIONAL
        } else {
            ShoppingPriority.ESSENTIAL
        }
        viewModelScope.launch {
            shoppingRepository.setFoodPriority(foodId, next)
        }
    }

    fun addManualItem(
        food: FoodItemEntity,
        rawQuantity: String,
        unit: FoodUnit?,
        prepState: FoodPrepState?
    ) {
        val qty = if (rawQuantity.trim().isEmpty()) {
            null
        } else {
            FoodCatalogViewModel.parseDecimal(rawQuantity)?.takeIf { it > 0.0 } ?: run {
                bannerMessage.value = encodeMealRes(R.string.meals_err_shopping_qty_positive)
                return
            }
        }
        viewModelScope.launch {
            shoppingRepository.addManualItem(food.id, qty, unit, prepState)
            usageTelemetry.record(com.gymslut.app.core.telemetry.UsageEventType.SHOPPING_MANUAL_ITEM_ADDED)
            bannerMessage.value = encodeMealRes(
                R.string.meals_msg_shopping_manual_added,
                encodeMealFoodNameArg(food)
            )
        }
    }

    fun toggleManualItemChecked(id: Long, checked: Boolean) {
        viewModelScope.launch {
            shoppingRepository.toggleManualItemChecked(id, checked)
            if (checked) recordItemCheckedOncePerDay()
        }
    }

    fun removeManualItem(id: Long) {
        viewModelScope.launch {
            shoppingRepository.removeManualItem(id)
        }
    }

    fun startNewShoppingTrip() {
        viewModelScope.launch {
            shoppingRepository.startNewShoppingTrip()
            usageTelemetry.record(com.gymslut.app.core.telemetry.UsageEventType.SHOPPING_TRIP_RESET)
            bannerMessage.value = encodeMealRes(R.string.meals_msg_shopping_new_trip)
        }
    }
}
