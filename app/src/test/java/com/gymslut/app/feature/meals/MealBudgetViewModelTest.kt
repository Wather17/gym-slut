package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.repository.FoodPriceRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MealBudgetViewModelTest {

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
    fun budgetViewModel_reactsToPriceAndDaysUpdates_andScreenRenders() = runTest(testDispatcher) {
        val egg = FoodSeedData.defaultFoods.first { it.stableKey == "ovo" }.copy(id = 1L)
        val potato = FoodSeedData.defaultFoods.first { it.stableKey == "batata" }.copy(id = 2L)
        val pricesFlow = MutableStateFlow(
            listOf(FoodPriceEntity(1L, 2400L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW))
        )
        val priceRepo = object : FoodPriceRepository {
            override fun observeAllPrices() = pricesFlow
            override suspend fun getAllPrices() = pricesFlow.value
            override suspend fun getPriceForFood(foodItemId: Long) = pricesFlow.value.firstOrNull { it.foodItemId == foodItemId }
            override suspend fun upsertPrice(
                foodItemId: Long, priceCents: Long, packageQuantity: Double,
                packageUnit: FoodUnit, packagePrepState: FoodPrepState, updatedAtEpochMs: Long
            ) = Unit
            override suspend fun removePrice(foodItemId: Long) = Unit
        }
        val foodRepo = object : FoodRepository {
            private val f = MutableStateFlow(listOf(egg, potato))
            override fun observeAllFoods() = f
            override suspend fun getAllFoods() = f.value
            override suspend fun getFoodById(id: Long) = f.value.firstOrNull { it.id == id }
            override suspend fun createFood(
                name: String, variant: String, category: FoodCategory, referenceQuantity: Double,
                referenceUnit: FoodUnit, referencePrepState: FoodPrepState, kcal: Double,
                proteinGrams: Double, carbsGrams: Double, fatGrams: Double,
                gramsPerUnit: Double?, gramsPerMl: Double?, preparedPerRawFactor: Double?,
                purchaseUnit: FoodUnit?, purchasePrepState: FoodPrepState?, notes: String
            ) = 0L
            override suspend fun updateFood(food: FoodItemEntity) = Unit
            override suspend fun deleteFood(id: Long) = Unit
        }
        val planRepo = object : MealPlanRepository {
            private val plan = MutableStateFlow<MealPlanEntity?>(MealPlanEntity(1L, "Demo", isActive = true))
            private val slots = MutableStateFlow(listOf(MealSlotEntity(10L, 1L, MealType.BREAKFAST, "Café", 0)))
            private val opts = MutableStateFlow(listOf(MealOptionEntity(100L, 10L, "A", 0, occurrencesPerWeek = 7)))
            private val items = MutableStateFlow(
                listOf(
                    MealOptionItemEntity(1L, 100L, 1L, 0, 2.0, FoodUnit.UNIT, FoodPrepState.RAW),
                    MealOptionItemEntity(2L, 100L, 2L, 1, 100.0, FoodUnit.GRAM, FoodPrepState.RAW)
                )
            )
            override fun observeAllPlans() = plan.map { listOfNotNull(it) }
            override fun observeActivePlan() = plan
            override fun observePlanById(planId: Long) = plan
            override fun observeSlotsForPlan(planId: Long) = slots
            override fun observeOptionsForPlan(planId: Long) = opts
            override fun observeItemsForPlan(planId: Long) = items
            override suspend fun getPlanById(planId: Long) = plan.value
            override suspend fun getSlotById(slotId: Long) = slots.value.firstOrNull { it.id == slotId }
            override suspend fun getSlotsForPlan(planId: Long) = slots.value
            override suspend fun getOptionById(optionId: Long) = opts.value.firstOrNull { it.id == optionId }
            override suspend fun getItemsForOption(optionId: Long) = items.value
            override suspend fun createPlan(name: String, notes: String, activate: Boolean, createdAtEpochMs: Long) = 1L
            override suspend fun updatePlan(planId: Long, name: String, notes: String) = Unit
            override suspend fun activatePlan(planId: Long) = Unit
            override suspend fun deletePlan(planId: Long) = Unit
            override suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String) = 10L
            override suspend fun deleteSlot(slotId: Long) = Unit
            override suspend fun saveOption(
                optionId: Long?, mealSlotId: Long, name: String, occurrencesPerWeek: Int,
                prepTimeMinutes: Int?, practicalityLevel: MealPracticality?, yieldServings: Double?,
                notes: String, items: List<MealOptionItemDraft>
            ) = 100L
            override suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int) = Unit
            override suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int) = Unit
            override suspend fun duplicateOptionToSlot(sourceOptionId: Long, targetSlotId: Long, newName: String?) = 101L
            override suspend fun replaceOptionItem(optionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState) = Unit
            override suspend fun duplicateOptionWithReplacedItem(sourceOptionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState, newName: String?) = 102L
            override suspend fun deleteOption(optionId: Long) = Unit
            override suspend fun importMealPlanTransactional(
                preview: com.gymslut.app.data.repository.MealPlanImportPreview,
                activate: Boolean,
                createdAtEpochMs: Long
            ): Long = 0L
        }

        val vm = MealBudgetViewModel(planRepo, foodRepo, priceRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val initialProj = vm.uiState.value.projection!!
        assertEquals(true, initialProj.isPartial)
        assertEquals("R$ 11,20", BrlCurrencyFormatter.formatBrl(initialProj.weeklyTotalBrl))

        // Atualizar preço do ovo recalcula automaticamente
        pricesFlow.value = listOf(FoodPriceEntity(1L, 3000L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW))
        vm.selectMonthlyDaysPreset(28)
        advanceUntilIdle()
        val updatedProj = vm.uiState.value.projection!!
        assertEquals("R$ 14,00", BrlCurrencyFormatter.formatBrl(updatedProj.weeklyTotalBrl))
        assertEquals("R$ 56,00", BrlCurrencyFormatter.formatBrl(updatedProj.monthlyTotalBrl))

        var openedFoodId: Long? = null
        val snapshotState = vm.uiState.value
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                MealBudgetScreenContent(
                    state = snapshotState,
                    onMonthlyDaysChange = vm::updateMonthlyDaysInput,
                    onSelectDaysPreset = vm::selectMonthlyDaysPreset,
                    onOpenFood = { openedFoodId = it }
                )
            }
        }
        composeRule.onNodeWithText("Total parcial").assertIsDisplayed()
        composeRule.onNodeWithText("Abrir Alimentos").performClick()
        assertEquals(2L, openedFoodId)

        job.cancel()
    }
}
