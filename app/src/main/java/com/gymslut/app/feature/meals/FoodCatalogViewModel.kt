package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FoodCatalogUiState(
    val allFoods: List<FoodItemEntity> = emptyList(),
    val filteredFoods: List<FoodItemEntity> = emptyList(),
    val pricesByFoodId: Map<Long, FoodPriceEntity> = emptyMap(),
    val searchQuery: String = "",
    val selectedCategory: FoodCategory? = null,
    val editorError: String? = null,
    val bannerMessage: String? = null
)

@HiltViewModel
class FoodCatalogViewModel @Inject constructor(
    private val foodRepository: FoodRepository,
    private val foodPriceRepository: FoodPriceRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<FoodCategory?>(null)
    private val editorError = MutableStateFlow<String?>(null)
    private val bannerMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FoodCatalogUiState> = combine(
        combine(foodRepository.observeAllFoods(), foodPriceRepository.observeAllPrices()) { foods, prices ->
            foods to prices.associateBy { it.foodItemId }
        },
        searchQuery,
        selectedCategory,
        editorError,
        bannerMessage
    ) { (foods, priceMap), query, category, err, banner ->
        val cleanQuery = query.trim().normalizePtBrSearch()
        val filtered = foods.filter { food ->
            val matchesCategory = category == null || food.category == category
            val matchesQuery = food.matchesSearchQuery(cleanQuery)
            matchesCategory && matchesQuery
        }
        FoodCatalogUiState(
            allFoods = foods,
            filteredFoods = filtered,
            pricesByFoodId = priceMap,
            searchQuery = query,
            selectedCategory = category,
            editorError = err,
            bannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FoodCatalogUiState()
    )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(category: FoodCategory?) {
        selectedCategory.value = category
    }

    fun clearEditorError() {
        editorError.value = null
    }

    fun consumeBannerMessage() {
        bannerMessage.value = null
    }

    fun saveFood(
        editingFood: FoodItemEntity?,
        name: String,
        variant: String,
        category: FoodCategory,
        rawReferenceQuantity: String,
        referenceUnit: FoodUnit,
        referencePrepState: FoodPrepState,
        rawKcal: String,
        rawProtein: String,
        rawCarbs: String,
        rawFat: String,
        rawGramsPerUnit: String,
        rawGramsPerMl: String,
        rawPreparedPerRawFactor: String,
        notes: String,
        purchaseUnit: FoodUnit? = null,
        purchasePrepState: FoodPrepState? = null,
        onSaved: () -> Unit
    ) {
        val refQty = parseDecimal(rawReferenceQuantity)
        val kcal = parseDecimal(rawKcal)
        val protein = parseDecimal(rawProtein)
        val carbs = parseDecimal(rawCarbs)
        val fat = parseDecimal(rawFat)
        val gramsPerUnit = parseOptionalDecimal(rawGramsPerUnit)
        val gramsPerMl = parseOptionalDecimal(rawGramsPerMl)
        val prepFactor = parseOptionalDecimal(rawPreparedPerRawFactor)

        val validationError = when {
            name.trim().isBlank() -> encodeMealRes(R.string.meals_err_food_name_required)
            refQty == null || refQty <= 0.0 -> encodeMealRes(R.string.meals_err_food_ref_qty_positive)
            kcal == null || kcal < 0.0 -> encodeMealRes(R.string.meals_err_food_kcal_non_negative)
            protein == null || protein < 0.0 -> encodeMealRes(R.string.meals_err_food_protein_non_negative)
            carbs == null || carbs < 0.0 -> encodeMealRes(R.string.meals_err_food_carbs_non_negative)
            fat == null || fat < 0.0 -> encodeMealRes(R.string.meals_err_food_fat_non_negative)
            gramsPerUnit.isInvalidPositive(rawGramsPerUnit) -> encodeMealRes(R.string.meals_err_food_g_per_unit_positive)
            gramsPerMl.isInvalidPositive(rawGramsPerMl) -> encodeMealRes(R.string.meals_err_food_g_per_ml_positive)
            prepFactor.isInvalidPositive(rawPreparedPerRawFactor) -> encodeMealRes(R.string.meals_err_food_yield_positive)
            (purchaseUnit == null) != (purchasePrepState == null) -> encodeMealRes(R.string.meals_err_food_purchase_incomplete)
            else -> null
        }

        if (validationError != null) {
            editorError.value = validationError
            return
        }

        viewModelScope.launch {
            try {
                if (editingFood == null) {
                    foodRepository.createFood(
                        name = name,
                        variant = variant,
                        category = category,
                        referenceQuantity = refQty!!,
                        referenceUnit = referenceUnit,
                        referencePrepState = referencePrepState,
                        kcal = kcal!!,
                        proteinGrams = protein!!,
                        carbsGrams = carbs!!,
                        fatGrams = fat!!,
                        gramsPerUnit = gramsPerUnit,
                        gramsPerMl = gramsPerMl,
                        preparedPerRawFactor = prepFactor,
                        notes = notes,
                        purchaseUnit = purchaseUnit,
                        purchasePrepState = purchasePrepState
                    )
                    bannerMessage.value = encodeMealRes(R.string.meals_msg_food_added)
                } else {
                    foodRepository.updateFood(
                        editingFood.copy(
                            name = name,
                            variant = variant,
                            category = category,
                            referenceQuantity = refQty!!,
                            referenceUnit = referenceUnit,
                            referencePrepState = referencePrepState,
                            kcal = kcal!!,
                            proteinGrams = protein!!,
                            carbsGrams = carbs!!,
                            fatGrams = fat!!,
                            gramsPerUnit = gramsPerUnit,
                            gramsPerMl = gramsPerMl,
                            preparedPerRawFactor = prepFactor,
                            notes = notes,
                            purchaseUnit = purchaseUnit,
                            purchasePrepState = purchasePrepState
                        )
                    )
                    bannerMessage.value = encodeMealRes(R.string.meals_msg_food_updated)
                }
                usageTelemetry.record(UsageEventType.FOOD_SAVED)
                editorError.value = null
                onSaved()
            } catch (e: DuplicateResourceException) {
                editorError.value = e.message ?: encodeMealRes(R.string.meals_err_food_duplicate)
            } catch (e: IllegalArgumentException) {
                editorError.value = e.message ?: encodeMealRes(R.string.meals_err_invalid_data)
            }
        }
    }

    fun deleteFood(food: FoodItemEntity) {
        viewModelScope.launch {
            try {
                foodRepository.deleteFood(food.id)
                usageTelemetry.record(UsageEventType.FOOD_DELETED)
                bannerMessage.value = encodeMealRes(
                    R.string.meals_msg_food_deleted,
                    encodeMealFoodNameArg(food)
                )
            } catch (e: ResourceInUseException) {
                bannerMessage.value = e.message ?: encodeMealRes(R.string.meals_err_food_in_use)
            }
        }
    }

    fun savePrice(
        foodItemId: Long,
        rawPriceBrl: String,
        rawPackageQuantity: String,
        packageUnit: FoodUnit,
        packagePrepState: FoodPrepState,
        onSaved: () -> Unit
    ) {
        val cents = BrlCurrencyFormatter.parseBrlToCents(rawPriceBrl)
        val pkgQty = parseDecimal(rawPackageQuantity)
        val validationError = when {
            cents == null || cents < 0L -> encodeMealRes(R.string.meals_err_price_invalid)
            pkgQty == null || pkgQty <= 0.0 -> encodeMealRes(R.string.meals_err_price_qty_positive)
            else -> null
        }
        if (validationError != null) {
            editorError.value = validationError
            return
        }
        viewModelScope.launch {
            try {
                foodPriceRepository.upsertPrice(
                    foodItemId = foodItemId,
                    priceCents = cents!!,
                    packageQuantity = pkgQty!!,
                    packageUnit = packageUnit,
                    packagePrepState = packagePrepState
                )
                usageTelemetry.record(UsageEventType.FOOD_PRICE_SAVED)
                editorError.value = null
                bannerMessage.value = encodeMealRes(R.string.meals_msg_price_saved)
                onSaved()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Exception) {
                editorError.value = err.message ?: encodeMealRes(R.string.meals_err_price_save_failed)
            }
        }
    }

    fun removePrice(foodItemId: Long) {
        viewModelScope.launch {
            foodPriceRepository.removePrice(foodItemId)
            usageTelemetry.record(UsageEventType.FOOD_PRICE_DELETED)
            bannerMessage.value = encodeMealRes(R.string.meals_msg_price_removed)
        }
    }

    companion object {
        fun parseDecimal(raw: String): Double? {
            val normalized = raw.trim().replace(',', '.')
            if (normalized.isEmpty()) return null
            return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
        }

        fun parseOptionalDecimal(raw: String): Double? {
            if (raw.trim().isEmpty()) return null
            return parseDecimal(raw)
        }

        private fun Double?.isInvalidPositive(raw: String): Boolean {
            if (raw.trim().isEmpty()) return false
            return this == null || this <= 0.0
        }
    }
}
