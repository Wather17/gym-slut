package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.meals.ShoppingListGenerator
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.ShoppingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShoppingListUiAndViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun shoppingListViewModel_aggregatesAndMutatesState() = runTest(testDispatcher) {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 1L)
        val acai = FoodSeedData.defaultFoods.first { it.stableKey == "acai" }.copy(id = 2L)
        val foodRepo = object : FoodRepository {
            private val flow = MutableStateFlow(listOf(rice, acai))
            override fun observeAllFoods() = flow
            override suspend fun getAllFoods() = flow.value
            override suspend fun getFoodById(id: Long) = flow.value.firstOrNull { it.id == id }
            override suspend fun createFood(
                name: String, variant: String, category: com.gymslut.app.data.local.entity.FoodCategory,
                referenceQuantity: Double, referenceUnit: FoodUnit, referencePrepState: FoodPrepState,
                kcal: Double, proteinGrams: Double, carbsGrams: Double, fatGrams: Double,
                gramsPerUnit: Double?, gramsPerMl: Double?, preparedPerRawFactor: Double?,
                purchaseUnit: FoodUnit?, purchasePrepState: FoodPrepState?, notes: String
            ) = 0L
            override suspend fun updateFood(food: com.gymslut.app.data.local.entity.FoodItemEntity) = Unit
            override suspend fun deleteFood(id: Long) = Unit
        }
        val priceRepo = object : FoodPriceRepository {
            override fun observeAllPrices(): Flow<List<FoodPriceEntity>> = MutableStateFlow(emptyList())
            override suspend fun getAllPrices() = emptyList<FoodPriceEntity>()
            override suspend fun getPriceForFood(foodItemId: Long): FoodPriceEntity? = null
            override suspend fun upsertPrice(
                foodItemId: Long, priceCents: Long, packageQuantity: Double,
                packageUnit: FoodUnit, packagePrepState: FoodPrepState, updatedAtEpochMs: Long
            ) = Unit
            override suspend fun removePrice(foodItemId: Long) = Unit
        }
        val planRepo = object : MealPlanRepository {
            private val plan = MutableStateFlow<MealPlanEntity?>(MealPlanEntity(1L, "Demo", isActive = true))
            private val opts = MutableStateFlow(listOf(MealOptionEntity(10L, 1L, "A", 0, occurrencesPerWeek = 2)))
            private val items = MutableStateFlow(listOf(MealOptionItemEntity(1L, 10L, 1L, 0, 100.0, FoodUnit.GRAM, FoodPrepState.RAW)))
            override fun observeAllPlans() = plan.map { listOfNotNull(it) }
            override fun observeActivePlan() = plan
            override fun observePlanById(planId: Long) = plan
            override fun observeSlotsForPlan(planId: Long) = MutableStateFlow(emptyList<MealSlotEntity>())
            override fun observeOptionsForPlan(planId: Long) = opts
            override fun observeItemsForPlan(planId: Long) = items
            override suspend fun getPlanById(planId: Long) = plan.value
            override suspend fun getSlotById(slotId: Long): MealSlotEntity? = null
            override suspend fun getSlotsForPlan(planId: Long) = emptyList<MealSlotEntity>()
            override suspend fun getOptionById(optionId: Long) = opts.value.firstOrNull { it.id == optionId }
            override suspend fun getItemsForOption(optionId: Long) = items.value
            override suspend fun createPlan(name: String, notes: String, activate: Boolean, createdAtEpochMs: Long) = 1L
            override suspend fun updatePlan(planId: Long, name: String, notes: String) = Unit
            override suspend fun activatePlan(planId: Long) = Unit
            override suspend fun deletePlan(planId: Long) = Unit
            override suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String) = 1L
            override suspend fun deleteSlot(slotId: Long) = Unit
            override suspend fun saveOption(
                optionId: Long?, mealSlotId: Long, name: String, occurrencesPerWeek: Int,
                prepTimeMinutes: Int?, practicalityLevel: MealPracticality?, yieldServings: Double?,
                notes: String, items: List<MealOptionItemDraft>
            ) = 10L
            override suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int) = Unit
            override suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int) = Unit
            override suspend fun duplicateOptionToSlot(sourceOptionId: Long, targetSlotId: Long, newName: String?) = 11L
            override suspend fun replaceOptionItem(optionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState) = Unit
            override suspend fun duplicateOptionWithReplacedItem(sourceOptionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState, newName: String?) = 12L
            override suspend fun deleteOption(optionId: Long) = Unit
            override suspend fun importMealPlanTransactional(
                preview: com.gymslut.app.data.repository.MealPlanImportPreview,
                activate: Boolean,
                createdAtEpochMs: Long
            ): Long = 0L
        }
        val shopRepo = FakeShoppingRepo()
        val vm = ShoppingListViewModel(planRepo, foodRepo, priceRepo, shopRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        assertEquals(200.0, vm.uiState.value.listResult.essentialItems.first().portions.first().quantity, 0.001)
        vm.selectPeriodWeeks(4)
        advanceUntilIdle()
        assertEquals(800.0, vm.uiState.value.listResult.essentialItems.first().portions.first().quantity, 0.001)

        vm.togglePriority(1L, ShoppingPriority.ESSENTIAL)
        vm.togglePlannedItemChecked("food_1", true)
        vm.addManualItem(acai, "500", FoodUnit.GRAM, FoodPrepState.PREPARED)
        vm.updatePickerSearch("ac")
        vm.selectPickerCategory(com.gymslut.app.data.local.entity.FoodCategory.REGIONAL)
        vm.resetPickerFilters()
        vm.startNewShoppingTrip()
        vm.consumeBannerMessage()
        advanceUntilIdle()

        job.cancel()
    }

    @Test
    fun shoppingListScreenContent_displaysEssentialOptionalManualAndPeriodSwitch() {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 1L)
        val acai = FoodSeedData.defaultFoods.first { it.stableKey == "acai" }.copy(id = 2L)
        val listResult = ShoppingListGenerator.generate(
            options = emptyList(),
            itemsByOption = emptyMap(),
            foodsById = mapOf(1L to rice, 2L to acai),
            preferencesByFoodId = emptyMap(),
            manualItems = listOf(ShoppingManualItemEntity(1L, 2L, 500.0, FoodUnit.GRAM, FoodPrepState.PREPARED)),
            checkedByKey = emptyMap(),
            periodWeeks = 1
        )
        var selectedPeriod = 1
        var newTripCalls = 0

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ShoppingListScreenContent(
                    state = ShoppingListUiState(
                        activePlanName = "Plano Demo",
                        periodWeeks = 1,
                        listResult = listResult,
                        catalogFoods = listOf(rice, acai)
                    ),
                    onSelectPeriod = { selectedPeriod = it },
                    onPickerSearchChange = {},
                    onPickerCategorySelect = {},
                    onResetPickerFilters = {},
                    onConsumeBanner = {},
                    onTogglePlannedChecked = { _, _ -> },
                    onTogglePriority = { _, _ -> },
                    onAddManualItem = { _, _, _, _ -> },
                    onToggleManualChecked = { _, _ -> },
                    onRemoveManualItem = {},
                    onStartNewTrip = { newTripCalls++ }
                )
            }
        }

        composeRule.onNodeWithText("Plano ativo: Plano Demo").assertIsDisplayed()
        composeRule.onNodeWithText("Açaí").assertIsDisplayed()
        composeRule.onNodeWithText("Manual").assertIsDisplayed()
        composeRule.onNodeWithText("2 semanas").performClick()
        assertEquals(2, selectedPeriod)
        composeRule.onNodeWithText("Nova compra").performClick()
        assertEquals(1, newTripCalls)

        composeRule.onNodeWithText("+ Opcional manual").performClick()
        composeRule.onNodeWithText("Adicionar opcional manual").assertIsDisplayed()
        composeRule.onNodeWithText("Arroz").performClick()
        composeRule.onNodeWithText("Adicionar").performClick()
    }

    @Suppress("unused")
    private class FakeShoppingRepo : ShoppingRepository {
        private val prefs = MutableStateFlow<List<FoodShoppingPreferenceEntity>>(emptyList())
        private val manuals = MutableStateFlow<List<ShoppingManualItemEntity>>(emptyList())
        private val checks = MutableStateFlow<List<ShoppingCheckedStateEntity>>(emptyList())
        override fun observePreferences(): Flow<List<FoodShoppingPreferenceEntity>> = prefs
        override fun observeManualItems(): Flow<List<ShoppingManualItemEntity>> = manuals
        override fun observeCheckedStates(): Flow<List<ShoppingCheckedStateEntity>> = checks
        override suspend fun setFoodPriority(foodItemId: Long, priority: ShoppingPriority) = Unit
        override suspend fun addManualItem(foodItemId: Long, quantity: Double?, unit: FoodUnit?, prepState: FoodPrepState?) = 1L
        override suspend fun toggleManualItemChecked(id: Long, checked: Boolean) = Unit
        override suspend fun removeManualItem(id: Long) = Unit
        override suspend fun setEntryChecked(entryKey: String, checked: Boolean) = Unit
        override suspend fun startNewShoppingTrip() = Unit
    }
}
