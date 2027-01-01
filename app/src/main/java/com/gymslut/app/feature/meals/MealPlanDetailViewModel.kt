package com.gymslut.app.feature.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.meals.MealBudgetCalculator
import com.gymslut.app.core.meals.MealNutritionCalculator
import com.gymslut.app.core.meals.MealOptionBudget
import com.gymslut.app.core.meals.MealOptionNutrition
import com.gymslut.app.core.meals.MealWeeklyAverage
import com.gymslut.app.core.meals.MealDailyMenu
import com.gymslut.app.core.meals.MealDailyMenuCalculator
import com.gymslut.app.core.meals.NutritionSummary
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.time.SystemCurrentTimeProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.MealPlanTransferManager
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
    val nutrition: MealOptionNutrition,
    val budget: MealOptionBudget? = null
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
    val dailyMenu: MealDailyMenu? = null,
    val daySchedules: List<MealDayScheduleEntity> = emptyList(),
    val selectedDay: Int = 1,
    val metabolicProfile: MetabolicProfileEntity? = null,
    val latestWeightKg: Double? = null,
    val targetComparisonSummary: NutritionSummary? = null,
    val targetComparisonIsDailyMenu: Boolean = false,
    val targetComparisonIsComplete: Boolean = false,
    val bannerMessage: String? = null
)

@HiltViewModel
class MealPlanDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mealPlanRepository: MealPlanRepository,
    private val transferManager: MealPlanTransferManager,
    foodRepository: FoodRepository,
    foodPriceRepository: FoodPriceRepository,
    bodyWeightRepository: BodyWeightRepository,
    private val currentDateProvider: CurrentDateProvider = com.gymslut.app.core.time.SystemCurrentDateProvider(),
    private val currentTimeProvider: CurrentTimeProvider = SystemCurrentTimeProvider(),
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    private val mealPlanId: Long = checkNotNull(savedStateHandle["mealPlanId"])
    private val bannerMessage = MutableStateFlow<String?>(null)
    private var pendingExportJson: String? = null
    private val selectedDay = MutableStateFlow(currentDateProvider.today().dayOfWeek.value)
    private val schedulesFlow = mealPlanRepository.observeDaySchedulesForPlan(mealPlanId)
    private val metabolicDataFlow = combine(
        mealPlanRepository.observeMetabolicProfile(),
        bodyWeightRepository.observeWeights()
    ) { profile, weights ->
        val latestWeight = weights.maxWithOrNull(
            compareBy<BodyWeightEntity> { it.measuredAtEpochMs }.thenBy { it.id }
        )?.weightKg
        profile to latestWeight
    }

    private val planContentFlow = combine(
        combine(
            mealPlanRepository.observePlanById(mealPlanId),
            mealPlanRepository.observeSlotsForPlan(mealPlanId),
            mealPlanRepository.observeOptionsForPlan(mealPlanId),
            mealPlanRepository.observeItemsForPlan(mealPlanId)
        ) { plan, slots, options, items -> listOf(plan, slots, options, items) },
        foodRepository.observeAllFoods(),
        foodPriceRepository.observeAllPrices()
    ) { planBundle, foods, prices ->
        val plan = planBundle[0] as MealPlanEntity?
        @Suppress("UNCHECKED_CAST")
        val slots = planBundle[1] as List<MealSlotEntity>
        @Suppress("UNCHECKED_CAST")
        val options = planBundle[2] as List<MealOptionEntity>
        @Suppress("UNCHECKED_CAST")
        val items = planBundle[3] as List<com.gymslut.app.data.local.entity.MealOptionItemEntity>

        val foodsById = foods.associateBy { it.id }
        val pricesByFoodId = prices.associateBy { it.foodItemId }
        val itemsByOption = items.groupBy { it.mealOptionId }
        val optionsBySlot = options.groupBy { it.mealSlotId }

        val allOptionPairs = mutableListOf<Pair<MealOptionEntity, MealOptionNutrition>>()
        val slotUiList = slots.map { slot ->
            val slotOptions = optionsBySlot[slot.id].orEmpty().map { option ->
                val optionItems = itemsByOption[option.id].orEmpty()
                val paired = optionItems.mapNotNull { item ->
                    foodsById[item.foodItemId]?.let { food -> item to food }
                }
                val nutrition = MealNutritionCalculator.calculateOption(paired)
                val budget = MealBudgetCalculator.calculateOption(option, optionItems, foodsById, pricesByFoodId)
                allOptionPairs += option to nutrition
                MealOptionDetailUi(option = option, nutrition = nutrition, budget = budget)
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
        schedulesFlow,
        selectedDay,
        bannerMessage,
        metabolicDataFlow
    ) { content, schedules, day, banner, metabolicData ->
        val allOptions = content.slots.flatMap { it.options }
        val dailyMenu = MealDailyMenuCalculator.calculate(
            dayOfWeek = day,
            slots = content.slots.map { it.slot },
            schedules = schedules,
            optionsById = allOptions.associate { it.option.id to it.option },
            nutritionByOptionId = allOptions.associate { it.option.id to it.nutrition }
        )
        val hasScheduledMenuForDay = schedules.any { it.dayOfWeek == day }
        content.copy(
            dailyMenu = dailyMenu,
            daySchedules = schedules,
            selectedDay = day,
            metabolicProfile = metabolicData.first,
            latestWeightKg = metabolicData.second,
            targetComparisonSummary = if (hasScheduledMenuForDay) {
                dailyMenu.total
            } else {
                content.planWeeklyAverage?.dailyAverageSummary
            },
            targetComparisonIsDailyMenu = hasScheduledMenuForDay,
            targetComparisonIsComplete = if (hasScheduledMenuForDay) {
                dailyMenu.isComplete
            } else {
                content.planWeeklyAverage?.isComplete == true
            },
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MealPlanDetailUiState()
    )

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun saveNutritionTargets(
        targetKcal: Double?,
        targetProteinGrams: Double?,
        targetCarbsGrams: Double?,
        targetFatGrams: Double?
    ) {
        viewModelScope.launch {
            try {
                mealPlanRepository.updateNutritionTargets(
                    mealPlanId,
                    targetKcal,
                    targetProteinGrams,
                    targetCarbsGrams,
                    targetFatGrams
                )
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
                bannerMessage.value = if (
                    targetKcal == null && targetProteinGrams == null &&
                    targetCarbsGrams == null && targetFatGrams == null
                ) {
                    encodeMealRes(R.string.meals_msg_targets_removed)
                } else {
                    encodeMealRes(R.string.meals_msg_targets_updated)
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_targets_save_failed)
            }
        }
    }

    fun saveMetabolicProfile(profile: MetabolicProfileEntity) {
        viewModelScope.launch {
            try {
                mealPlanRepository.saveMetabolicProfile(
                    profile.copy(updatedAtEpochMs = currentTimeProvider.nowEpochMs())
                )
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
                bannerMessage.value = encodeMealRes(R.string.meals_msg_profile_saved)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_profile_save_failed)
            }
        }
    }

    fun exportPlanJson(onReady: (json: String, suggestedFileName: String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = transferManager.exportPlanToJson(mealPlanId)
                val planName = uiState.value.plan?.name ?: "plano"
                pendingExportJson = json
                onReady(json, MealPlanTransferManager.suggestExportFileName(planName))
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_export_failed)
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
        bannerMessage.value = encodeMealRes(R.string.meals_msg_json_copied)
    }

    fun notifyJsonSaved() {
        bannerMessage.value = encodeMealRes(R.string.meals_msg_json_saved)
    }

    fun notifyJsonSaveFailed(errorMessage: String?) {
        bannerMessage.value = errorMessage?.takeIf { it.isNotBlank() }
            ?: encodeMealRes(R.string.meals_err_json_save_failed)
    }

    fun selectDay(dayOfWeek: Int) {
        if (dayOfWeek in 1..7) selectedDay.value = dayOfWeek
    }

    fun assignOptionToDay(slotId: Long, optionId: Long?) {
        viewModelScope.launch {
            try {
                mealPlanRepository.assignOptionToDay(slotId, selectedDay.value, optionId)
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_menu_update_failed)
            }
        }
    }

    fun distributeWeek(slotId: Long) {
        viewModelScope.launch {
            try {
                mealPlanRepository.autoDistributeSlotOptions(slotId)
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_distribute_failed)
            }
        }
    }

    fun addSlot(mealType: MealType, label: String) {
        viewModelScope.launch {
            try {
                mealPlanRepository.addSlot(mealPlanId, mealType, label)
                usageTelemetry.record(UsageEventType.MEAL_PLAN_SAVED)
                bannerMessage.value = encodeMealRes(R.string.meals_msg_slot_added)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Exception) {
                bannerMessage.value = err.message ?: encodeMealRes(R.string.meals_err_slot_add_failed)
            }
        }
    }

    fun deleteSlot(slotId: Long) {
        viewModelScope.launch {
            mealPlanRepository.deleteSlot(slotId)
            usageTelemetry.record(UsageEventType.MEAL_OPTION_DELETED)
            bannerMessage.value = encodeMealRes(R.string.meals_msg_slot_removed)
        }
    }

    fun adjustOccurrences(option: MealOptionEntity, delta: Int) {
        val next = (option.occurrencesPerWeek + delta).coerceIn(0, 21)
        if (next == option.occurrencesPerWeek) return
        viewModelScope.launch {
            try {
                mealPlanRepository.updateOptionOccurrences(option.id, next)
                usageTelemetry.record(UsageEventType.MEAL_OPTION_SAVED)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_frequency_update_failed)
            }
        }
    }

    fun swapOccurrence(fromOptionId: Long, toOptionId: Long, count: Int = 1) {
        viewModelScope.launch {
            try {
                mealPlanRepository.swapOptionOccurrences(fromOptionId, toOptionId, count)
                usageTelemetry.record(UsageEventType.MEAL_OPTION_SAVED)
                bannerMessage.value = encodeMealRes(R.string.meals_msg_occurrence_swapped)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Exception) {
                bannerMessage.value = err.message ?: encodeMealRes(R.string.meals_err_occurrence_swap_failed)
            }
        }
    }

    fun duplicateOption(sourceOptionId: Long, targetSlotId: Long) {
        viewModelScope.launch {
            try {
                mealPlanRepository.duplicateOptionToSlot(sourceOptionId, targetSlotId)
                usageTelemetry.record(UsageEventType.MEAL_OPTION_SAVED)
                bannerMessage.value = encodeMealRes(R.string.meals_msg_option_duplicated)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Exception) {
                bannerMessage.value = err.message ?: encodeMealRes(R.string.meals_err_option_duplicate_failed)
            }
        }
    }

    fun deleteOption(optionId: Long) {
        viewModelScope.launch {
            mealPlanRepository.deleteOption(optionId)
            usageTelemetry.record(UsageEventType.MEAL_OPTION_DELETED)
            bannerMessage.value = encodeMealRes(R.string.meals_msg_option_removed)
        }
    }
}
