package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ResourceInUseException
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
        val cleanQuery = query.trim().lowercase()
        val filtered = foods.filter { food ->
            val matchesCategory = category == null || food.category == category
            val matchesQuery = cleanQuery.isEmpty() ||
                food.name.lowercase().contains(cleanQuery) ||
                food.variant.lowercase().contains(cleanQuery)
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
            name.trim().isBlank() -> "Informe o nome do alimento."
            refQty == null || refQty <= 0.0 -> "A quantidade de referência deve ser maior que zero."
            kcal == null || kcal < 0.0 -> "Calorias devem ser maiores ou iguais a zero."
            protein == null || protein < 0.0 -> "Proteínas devem ser maiores ou iguais a zero."
            carbs == null || carbs < 0.0 -> "Carboidratos devem ser maiores ou iguais a zero."
            fat == null || fat < 0.0 -> "Gorduras devem ser maiores ou iguais a zero."
            gramsPerUnit.isInvalidPositive(rawGramsPerUnit) -> "Gramas por unidade deve ser maior que zero."
            gramsPerMl.isInvalidPositive(rawGramsPerMl) -> "Densidade (g/ml) deve ser maior que zero."
            prepFactor.isInvalidPositive(rawPreparedPerRawFactor) -> "Rendimento deve ser maior que zero."
            (purchaseUnit == null) != (purchasePrepState == null) -> "Informe unidade e estado da forma de compra."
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
                    bannerMessage.value = "Alimento adicionado ao catálogo."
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
                    bannerMessage.value = "Alimento atualizado."
                }
                usageTelemetry.record(UsageEventType.FOOD_SAVED)
                editorError.value = null
                onSaved()
            } catch (e: DuplicateResourceException) {
                editorError.value = e.message ?: "Alimento duplicado."
            } catch (e: IllegalArgumentException) {
                editorError.value = e.message ?: "Dados inválidos."
            }
        }
    }

    fun deleteFood(food: FoodItemEntity) {
        viewModelScope.launch {
            try {
                foodRepository.deleteFood(food.id)
                usageTelemetry.record(UsageEventType.FOOD_DELETED)
                bannerMessage.value = "\"${food.name}\" removido do catálogo."
            } catch (e: ResourceInUseException) {
                bannerMessage.value = e.message ?: "Alimento em uso não pode ser excluído."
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
            cents == null || cents < 0L -> "Informe um preço válido em R$ (ex.: 24,00)."
            pkgQty == null || pkgQty <= 0.0 -> "A quantidade comercial deve ser maior que zero."
            else -> null
        }
        if (validationError != null) {
            editorError.value = validationError
            return
        }
        viewModelScope.launch {
            runCatching {
                foodPriceRepository.upsertPrice(
                    foodItemId = foodItemId,
                    priceCents = cents!!,
                    packageQuantity = pkgQty!!,
                    packageUnit = packageUnit,
                    packagePrepState = packagePrepState
                )
            }.onSuccess {
                usageTelemetry.record(UsageEventType.FOOD_PRICE_SAVED)
                editorError.value = null
                bannerMessage.value = "Preço de referência salvo."
                onSaved()
            }.onFailure { err ->
                editorError.value = err.message ?: "Erro ao salvar preço."
            }
        }
    }

    fun removePrice(foodItemId: Long) {
        viewModelScope.launch {
            foodPriceRepository.removePrice(foodItemId)
            usageTelemetry.record(UsageEventType.FOOD_PRICE_DELETED)
            bannerMessage.value = "Preço de referência removido."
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
