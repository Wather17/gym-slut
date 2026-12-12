package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanRepository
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
class MealPlanUiAndViewModelTest {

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
    fun mealPlansViewModel_andDetailAndEditorViewModels_workEndToEnd() = runTest(testDispatcher) {
        val foodRepo = InMemoryFoodRepo()
        val planRepo = InMemoryMealPlanRepo()

        val plansVm = MealPlansViewModel(planRepo)
        val plansJob = launch { plansVm.uiState.collect() }
        advanceUntilIdle()

        var createdId: Long? = null
        plansVm.savePlan(null, "Plano Cutting", "2200 kcal", activate = true) { createdId = it }
        advanceUntilIdle()
        assertNotNull(createdId)
        assertEquals(1, plansVm.uiState.value.plans.size)

        val slotId = planRepo.getSlotsForPlan(createdId!!).first().id
        val editorVm = MealOptionEditorViewModel(
            SavedStateHandle(mapOf("mealSlotId" to slotId, "optionId" to -1L)),
            planRepo,
            foodRepo
        )
        val editorJob = launch { editorVm.uiState.collect() }
        advanceUntilIdle()

        editorVm.updateName("Café A")
        editorVm.updateOccurrences("3")
        editorVm.updatePrepTime("10")
        editorVm.updatePracticality(MealPracticality.QUICK)
        editorVm.addFoodItem(foodRepo.getAllFoods().first())
        advanceUntilIdle()

        var savedOption = false
        editorVm.save { savedOption = true }
        advanceUntilIdle()
        assertEquals(true, savedOption)

        val detailVm = MealPlanDetailViewModel(
            SavedStateHandle(mapOf("mealPlanId" to createdId)),
            planRepo,
            foodRepo
        )
        val detailJob = launch { detailVm.uiState.collect() }
        advanceUntilIdle()

        assertEquals("Plano Cutting", detailVm.uiState.value.plan?.name)
        val opt = detailVm.uiState.value.slots.first().options.first().option
        detailVm.adjustOccurrences(opt, 1)
        advanceUntilIdle()
        assertEquals(4, detailVm.uiState.value.slots.first().options.first().option.occurrencesPerWeek)

        plansJob.cancel()
        editorJob.cancel()
        detailJob.cancel()
    }

    @Test
    fun mealPlansListContent_displaysPlansAndOpensDialog() {
        val state = MealPlansUiState(
            plans = listOf(MealPlanEntity(1L, "Plano Hipertrofia", isActive = true, notes = "3000 kcal"))
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                MealPlansListContent(
                    state = state,
                    onOpenMealPlan = {},
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSavePlan = { _, _, _, _, _ -> },
                    onActivatePlan = {},
                    onDeletePlan = {}
                )
            }
        }
        composeRule.onNodeWithText("Plano Hipertrofia").assertIsDisplayed()
        composeRule.onNodeWithText("Ativo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Novo plano alimentar").performClick()
        composeRule.onNodeWithText("Novo plano alimentar").assertIsDisplayed()
    }

    private class InMemoryFoodRepo : FoodRepository {
        private val items = MutableStateFlow(
            FoodSeedData.defaultFoods.mapIndexed { idx, f -> f.copy(id = idx + 1L) }
        )

        override fun observeAllFoods(): Flow<List<FoodItemEntity>> = items
        override suspend fun getAllFoods(): List<FoodItemEntity> = items.value
        override suspend fun getFoodById(id: Long): FoodItemEntity? = items.value.firstOrNull { it.id == id }
        override suspend fun createFood(
            name: String, variant: String, category: FoodCategory, referenceQuantity: Double,
            referenceUnit: FoodUnit, referencePrepState: FoodPrepState, kcal: Double,
            proteinGrams: Double, carbsGrams: Double, fatGrams: Double,
            gramsPerUnit: Double?, gramsPerMl: Double?, preparedPerRawFactor: Double?, notes: String
        ) = 0L
        override suspend fun updateFood(food: FoodItemEntity) = Unit
        override suspend fun deleteFood(id: Long) = Unit
    }

    private class InMemoryMealPlanRepo : MealPlanRepository {
        private val plans = MutableStateFlow<List<MealPlanEntity>>(emptyList())
        private val slots = MutableStateFlow<List<MealSlotEntity>>(emptyList())
        private val options = MutableStateFlow<List<MealOptionEntity>>(emptyList())
        private val items = MutableStateFlow<List<MealOptionItemEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllPlans() = plans
        override fun observeActivePlan(): Flow<MealPlanEntity?> = plans.map { it.firstOrNull { p -> p.isActive } }
        override fun observePlanById(planId: Long): Flow<MealPlanEntity?> = plans.map { it.firstOrNull { p -> p.id == planId } }
        override fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>> = slots.map { it.filter { s -> s.mealPlanId == planId } }
        override fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>> = options.map { list ->
            val slotIds = slots.value.filter { it.mealPlanId == planId }.map { it.id }.toSet()
            list.filter { it.mealSlotId in slotIds }
        }
        override fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>> = items
        override suspend fun getPlanById(planId: Long) = plans.value.firstOrNull { it.id == planId }
        override suspend fun getSlotById(slotId: Long) = slots.value.firstOrNull { it.id == slotId }
        override suspend fun getSlotsForPlan(planId: Long) = slots.value.filter { it.mealPlanId == planId }
        override suspend fun getOptionById(optionId: Long) = options.value.firstOrNull { it.id == optionId }
        override suspend fun getItemsForOption(optionId: Long) = items.value.filter { it.mealOptionId == optionId }

        override suspend fun createPlan(name: String, notes: String, activate: Boolean, createdAtEpochMs: Long): Long {
            val id = nextId++
            plans.value = plans.value + MealPlanEntity(id, name, activate, notes, createdAtEpochMs)
            slots.value = slots.value + MealSlotEntity(nextId++, id, MealType.BREAKFAST, "Café da manhã", 0)
            return id
        }

        override suspend fun updatePlan(planId: Long, name: String, notes: String) = Unit
        override suspend fun activatePlan(planId: Long) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String) = nextId++
        override suspend fun deleteSlot(slotId: Long) = Unit

        override suspend fun saveOption(
            optionId: Long?, mealSlotId: Long, name: String, occurrencesPerWeek: Int,
            prepTimeMinutes: Int?, practicalityLevel: MealPracticality?, yieldServings: Double?,
            notes: String, items: List<MealOptionItemDraft>
        ): Long {
            val id = optionId ?: nextId++
            val entity = MealOptionEntity(id, mealSlotId, name, 0, occurrencesPerWeek, prepTimeMinutes, practicalityLevel, yieldServings, notes)
            options.value = options.value.filterNot { it.id == id } + entity
            this.items.value = this.items.value.filterNot { it.mealOptionId == id } + items.mapIndexed { idx, d ->
                MealOptionItemEntity(nextId++, id, d.foodItemId, idx, d.quantity, d.unit, d.prepState)
            }
            return id
        }

        override suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int) {
            options.value = options.value.map { if (it.id == optionId) it.copy(occurrencesPerWeek = occurrencesPerWeek) else it }
        }

        override suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int) = Unit
        override suspend fun duplicateOptionToSlot(sourceOptionId: Long, targetSlotId: Long, newName: String?) = nextId++
        override suspend fun deleteOption(optionId: Long) = Unit
    }
}
