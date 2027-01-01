package com.gymslut.app.feature.meals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.meals.FoodNutritionCalculator
import com.gymslut.app.core.meals.FoodNutritionResult
import com.gymslut.app.core.meals.MealNutritionCalculator
import com.gymslut.app.core.meals.MealOptionNutrition
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class MealOptionEditorItemUi(
    val localId: Long,
    val food: FoodItemEntity,
    val quantityText: String,
    val unit: FoodUnit,
    val prepState: FoodPrepState,
    val nutritionResult: FoodNutritionResult?
)

data class MealOptionEditorUiState(
    val isEditing: Boolean = false,
    val slotLabel: String = "",
    val name: String = "",
    val occurrencesText: String = "0",
    val prepTimeText: String = "",
    val practicality: MealPracticality? = null,
    val yieldServingsText: String = "",
    val notes: String = "",
    val items: List<MealOptionEditorItemUi> = emptyList(),
    val previewNutrition: MealOptionNutrition? = null,
    val allFoods: List<FoodItemEntity> = emptyList(),
    val catalogFoods: List<FoodItemEntity> = emptyList(),
    val pickerSearch: String = "",
    val pickerCategory: FoodCategory? = null,
    val errorMessage: String? = null,
    val bannerMessage: String? = null
)

@HiltViewModel
class MealOptionEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    private val mealSlotId: Long = checkNotNull(savedStateHandle["mealSlotId"])
    private val rawOptionId: Long = savedStateHandle["optionId"] ?: -1L
    private val editingOptionId: Long? = rawOptionId.takeIf { it > 0L }

    private var nextLocalId = 1L

    private data class DraftForm(
        val slotLabel: String = "",
        val name: String = "",
        val occurrencesText: String = "0",
        val prepTimeText: String = "",
        val practicality: MealPracticality? = null,
        val yieldServingsText: String = "",
        val notes: String = "",
        val items: List<DraftItem> = emptyList()
    )

    private data class DraftItem(
        val localId: Long,
        val persistedItemId: Long?,
        val foodId: Long,
        val quantityText: String,
        val unit: FoodUnit,
        val prepState: FoodPrepState
    )

    private val formState = MutableStateFlow(DraftForm())
    private val pickerSearch = MutableStateFlow("")
    private val pickerCategory = MutableStateFlow<FoodCategory?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val slot = mealPlanRepository.getSlotById(mealSlotId)
            if (editingOptionId != null) {
                val opt = mealPlanRepository.getOptionById(editingOptionId)
                val items = mealPlanRepository.getItemsForOption(editingOptionId)
                if (opt != null) {
                    formState.value = DraftForm(
                        slotLabel = slot?.label ?: "",
                        name = opt.name,
                        occurrencesText = opt.occurrencesPerWeek.toString(),
                        prepTimeText = opt.prepTimeMinutes?.toString() ?: "",
                        practicality = opt.practicalityLevel,
                        yieldServingsText = opt.yieldServings?.let(::formatEditNumber) ?: "",
                        notes = opt.notes,
                        items = items.map { item ->
                            DraftItem(
                                localId = nextLocalId++,
                                persistedItemId = item.id,
                                foodId = item.foodItemId,
                                quantityText = formatEditNumber(item.quantity),
                                unit = item.unit,
                                prepState = item.prepState
                            )
                        }
                    )
                    return@launch
                }
            }
            formState.value = formState.value.copy(slotLabel = slot?.label ?: "")
        }
    }

    val uiState: StateFlow<MealOptionEditorUiState> = combine(
        formState,
        foodRepository.observeAllFoods(),
        pickerSearch,
        pickerCategory,
        combine(errorMessage, bannerMessage) { err, banner -> err to banner }
    ) { form, allFoods, search, category, (err, banner) ->
        val foodsById = allFoods.associateBy { it.id }
        val itemUiList = form.items.mapNotNull { draft ->
            val food = foodsById[draft.foodId] ?: return@mapNotNull null
            val qty = FoodCatalogViewModel.parseDecimal(draft.quantityText)?.takeIf { it > 0.0 }
            val result = qty?.let {
                FoodNutritionCalculator.calculateForPortion(food, it, draft.unit, draft.prepState)
            }
            MealOptionEditorItemUi(
                localId = draft.localId,
                food = food,
                quantityText = draft.quantityText,
                unit = draft.unit,
                prepState = draft.prepState,
                nutritionResult = result
            )
        }
        val validPairs = itemUiList.mapNotNull { ui ->
            val qty = FoodCatalogViewModel.parseDecimal(ui.quantityText)?.takeIf { it > 0.0 } ?: return@mapNotNull null
            MealOptionItemEntity(
                mealOptionId = 0L,
                foodItemId = ui.food.id,
                orderIndex = 0,
                quantity = qty,
                unit = ui.unit,
                prepState = ui.prepState
            ) to ui.food
        }
        val preview = if (validPairs.isNotEmpty()) MealNutritionCalculator.calculateOption(validPairs) else null

        val cleanSearch = search.trim().normalizePtBrSearch()
        val filteredCatalog = allFoods.filter { food ->
            (category == null || food.category == category) && food.matchesSearchQuery(cleanSearch)
        }

        MealOptionEditorUiState(
            isEditing = editingOptionId != null,
            slotLabel = form.slotLabel,
            name = form.name,
            occurrencesText = form.occurrencesText,
            prepTimeText = form.prepTimeText,
            practicality = form.practicality,
            yieldServingsText = form.yieldServingsText,
            notes = form.notes,
            items = itemUiList,
            previewNutrition = preview,
            allFoods = allFoods,
            catalogFoods = filteredCatalog,
            pickerSearch = search,
            pickerCategory = category,
            errorMessage = err,
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MealOptionEditorUiState(isEditing = editingOptionId != null)
    )

    fun updateName(value: String) { formState.value = formState.value.copy(name = value) }
    fun updateOccurrences(value: String) { formState.value = formState.value.copy(occurrencesText = value) }
    fun updatePrepTime(value: String) { formState.value = formState.value.copy(prepTimeText = value) }
    fun updatePracticality(value: MealPracticality?) { formState.value = formState.value.copy(practicality = value) }
    fun updateYieldServings(value: String) { formState.value = formState.value.copy(yieldServingsText = value) }
    fun updateNotes(value: String) { formState.value = formState.value.copy(notes = value) }
    fun updatePickerSearch(value: String) { pickerSearch.value = value }
    fun selectPickerCategory(value: FoodCategory?) { pickerCategory.value = value }
    fun resetPickerFilters() {
        pickerSearch.value = ""
        pickerCategory.value = null
    }

    fun addFoodItem(food: FoodItemEntity) {
        val newItem = DraftItem(
            localId = nextLocalId++,
            persistedItemId = null,
            foodId = food.id,
            quantityText = formatEditNumber(food.referenceQuantity),
            unit = food.referenceUnit,
            prepState = food.referencePrepState
        )
        formState.value = formState.value.copy(items = formState.value.items + newItem)
    }

    fun updateItemQuantity(localId: Long, quantityText: String) {
        formState.value = formState.value.copy(
            items = formState.value.items.map { if (it.localId == localId) it.copy(quantityText = quantityText) else it }
        )
    }

    fun updateItemUnit(localId: Long, unit: FoodUnit) {
        formState.value = formState.value.copy(
            items = formState.value.items.map { if (it.localId == localId) it.copy(unit = unit) else it }
        )
    }

    fun updateItemPrepState(localId: Long, prepState: FoodPrepState) {
        formState.value = formState.value.copy(
            items = formState.value.items.map { if (it.localId == localId) it.copy(prepState = prepState) else it }
        )
    }

    fun removeItem(localId: Long) {
        formState.value = formState.value.copy(
            items = formState.value.items.filterNot { it.localId == localId }
        )
    }

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun applySubstituteInPlace(
        localId: Long,
        candidate: FoodItemEntity,
        quantity: Double,
        unit: FoodUnit,
        prepState: FoodPrepState
    ) {
        formState.value = formState.value.copy(
            items = formState.value.items.map { item ->
                if (item.localId == localId) {
                    item.copy(
                        foodId = candidate.id,
                        quantityText = formatEditNumber(quantity),
                        unit = unit,
                        prepState = prepState
                    )
                } else {
                    item
                }
            }
        )
        bannerMessage.value = encodeMealRes(
            R.string.meals_msg_ingredient_substituted,
            encodeMealFoodNameArg(candidate)
        )
    }

    fun saveSubstituteAsVariation(
        localId: Long,
        candidate: FoodItemEntity,
        quantity: Double,
        unit: FoodUnit,
        prepState: FoodPrepState
    ) {
        val optId = editingOptionId ?: return
        val draft = formState.value.items.firstOrNull { it.localId == localId }
        val persistedItemId = draft?.persistedItemId
        if (persistedItemId == null) {
            errorMessage.value = encodeMealRes(R.string.meals_err_save_option_before_variation)
            return
        }
        viewModelScope.launch {
            try {
                mealPlanRepository.duplicateOptionWithReplacedItem(
                    sourceOptionId = optId,
                    itemId = persistedItemId,
                    newFoodId = candidate.id,
                    newQuantity = quantity,
                    newUnit = unit,
                    newPrepState = prepState
                )
                bannerMessage.value = encodeMealRes(
                    R.string.meals_msg_variation_saved,
                    encodeMealFoodNameArg(candidate)
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Exception) {
                errorMessage.value = err.message ?: encodeMealRes(R.string.meals_err_save_variation_failed)
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        val form = formState.value
        val occ = form.occurrencesText.trim().toIntOrNull()
        val prepTime = if (form.prepTimeText.trim().isEmpty()) {
            null
        } else {
            form.prepTimeText.trim().toIntOrNull()?.takeIf { it >= 0 } ?: run {
                errorMessage.value = encodeMealRes(R.string.meals_err_prep_time_invalid)
                return
            }
        }
        val yieldServings = if (form.yieldServingsText.trim().isEmpty()) {
            null
        } else {
            FoodCatalogViewModel.parseDecimal(form.yieldServingsText)?.takeIf { it > 0.0 } ?: run {
                errorMessage.value = encodeMealRes(R.string.meals_err_yield_servings_positive)
                return
            }
        }

        if (form.name.trim().isEmpty()) {
            errorMessage.value = encodeMealRes(R.string.meals_err_option_name_required)
            return
        }
        if (occ == null || occ !in 0..21) {
            errorMessage.value = encodeMealRes(R.string.meals_err_option_occurrences_range)
            return
        }
        if (form.items.isEmpty()) {
            errorMessage.value = encodeMealRes(R.string.meals_err_option_empty_items)
            return
        }

        val drafts = mutableListOf<MealOptionItemDraft>()
        for (item in form.items) {
            val qty = FoodCatalogViewModel.parseDecimal(item.quantityText)?.takeIf { it > 0.0 } ?: run {
                errorMessage.value = encodeMealRes(R.string.meals_err_option_item_qty_positive)
                return
            }
            drafts += MealOptionItemDraft(
                foodItemId = item.foodId,
                quantity = qty,
                unit = item.unit,
                prepState = item.prepState
            )
        }

        viewModelScope.launch {
            try {
                mealPlanRepository.saveOption(
                    optionId = editingOptionId,
                    mealSlotId = mealSlotId,
                    name = form.name,
                    occurrencesPerWeek = occ,
                    prepTimeMinutes = prepTime,
                    practicalityLevel = form.practicality,
                    yieldServings = yieldServings,
                    notes = form.notes,
                    items = drafts
                )
                usageTelemetry.record(UsageEventType.MEAL_OPTION_SAVED)
                errorMessage.value = null
                onSaved()
            } catch (e: IllegalArgumentException) {
                errorMessage.value = e.message ?: encodeMealRes(R.string.meals_err_invalid_data)
            }
        }
    }

    internal fun formatEditNumber(value: Double): String {
        if (!value.isFinite()) return "0"
        if (value == 0.0) return "0"
        return java.math.BigDecimal.valueOf(value)
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
    }
}
