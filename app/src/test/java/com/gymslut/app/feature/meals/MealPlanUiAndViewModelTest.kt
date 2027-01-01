package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.BodyWeightEntity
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
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.MealPlanTransferManager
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
        val bodyWeightRepo = InMemoryBodyWeightRepo()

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
        editorVm.addFoodItem(foodRepo.getAllFoods()[1])
        advanceUntilIdle()

        var savedOption = false
        editorVm.save { savedOption = true }
        advanceUntilIdle()
        assertEquals(true, savedOption)
        assertEquals("1,25", editorVm.formatEditNumber(1.25))
        assertEquals("10", editorVm.formatEditNumber(10.0))
        assertEquals("0", editorVm.formatEditNumber(0.0))

        val foodPriceRepo = object : com.gymslut.app.data.repository.FoodPriceRepository {
            override fun observeAllPrices(): Flow<List<com.gymslut.app.data.local.entity.FoodPriceEntity>> =
                MutableStateFlow(emptyList())
            override suspend fun getAllPrices() = emptyList<com.gymslut.app.data.local.entity.FoodPriceEntity>()
            override suspend fun getPriceForFood(foodItemId: Long): com.gymslut.app.data.local.entity.FoodPriceEntity? = null
            override suspend fun upsertPrice(
                foodItemId: Long,
                priceCents: Long,
                packageQuantity: Double,
                packageUnit: FoodUnit,
                packagePrepState: FoodPrepState,
                updatedAtEpochMs: Long
            ) = Unit
            override suspend fun removePrice(foodItemId: Long) = Unit
        }
        val transferManager = MealPlanTransferManager(foodRepo, planRepo, foodPriceRepo)
        val detailVm = MealPlanDetailViewModel(
            SavedStateHandle(mapOf("mealPlanId" to createdId)),
            planRepo,
            transferManager,
            foodRepo,
            foodPriceRepo,
            bodyWeightRepo
        )
        val detailJob = launch { detailVm.uiState.collect() }
        advanceUntilIdle()

        assertEquals("Plano Cutting", detailVm.uiState.value.plan?.name)
        detailVm.saveNutritionTargets(2_300.0, 165.0, 260.0, 70.0)
        detailVm.saveMetabolicProfile(
            MetabolicProfileEntity(
                biologicalSex = BiologicalSex.FEMALE,
                ageYears = 32,
                heightCm = 168,
                activityLevel = ActivityLevel.LIGHT,
                goal = NutritionGoal.CUTTING,
                updatedAtEpochMs = 0L
            )
        )
        advanceUntilIdle()
        assertEquals(2_300.0, detailVm.uiState.value.plan?.targetKcal)
        assertEquals(165.0, detailVm.uiState.value.plan?.targetProteinGrams)
        assertEquals(NutritionGoal.CUTTING, detailVm.uiState.value.metabolicProfile?.goal)
        assertEquals(82.5, detailVm.uiState.value.latestWeightKg)
        assertEquals(2, bodyWeightRepo.entries.value.size)
        assertEquals(false, detailVm.uiState.value.targetComparisonIsDailyMenu)
        val opt = detailVm.uiState.value.slots.first().options.first().option
        detailVm.selectDay(2)
        detailVm.assignOptionToDay(slotId, opt.id)
        advanceUntilIdle()
        assertEquals(true, detailVm.uiState.value.targetComparisonIsDailyMenu)
        assertEquals(2, detailVm.uiState.value.dailyMenu?.dayOfWeek)
        assertNotNull(detailVm.uiState.value.targetComparisonSummary)
        detailVm.adjustOccurrences(opt, 1)
        advanceUntilIdle()
        assertEquals(4, detailVm.uiState.value.slots.first().options.first().option.occurrencesPerWeek)

        detailVm.addSlot(MealType.SNACK, "Lanche Extra")
        detailVm.duplicateOption(opt.id, slotId)
        detailVm.swapOccurrence(opt.id, opt.id)
        detailVm.deleteOption(opt.id)
        detailVm.deleteSlot(slotId)
        detailVm.consumeBannerMessage()
        advanceUntilIdle()

        // Editor com opção existente e atualização de item
        val editExistingVm = MealOptionEditorViewModel(
            SavedStateHandle(mapOf("mealSlotId" to slotId, "optionId" to opt.id)),
            planRepo,
            foodRepo
        )
        val editExistingJob = launch { editExistingVm.uiState.collect() }
        advanceUntilIdle()
        editExistingVm.updatePickerSearch("arr")
        editExistingVm.selectPickerCategory(FoodCategory.CARB)
        editExistingVm.resetPickerFilters()
        editExistingVm.updateNotes("Nota")
        editExistingVm.updateYieldServings("2")
        advanceUntilIdle()
        val loadedItems = editExistingVm.uiState.value.items
        val removedLocalId = loadedItems.first().localId
        val targetLocalId = loadedItems[1].localId
        val targetPersistedId = planRepo.getItemsForOption(opt.id)[1].id
        editExistingVm.removeItem(removedLocalId)
        val beef = foodRepo.getAllFoods().first { it.stableKey == "carne_bovina" }
        editExistingVm.applySubstituteInPlace(targetLocalId, beef, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        editExistingVm.saveSubstituteAsVariation(targetLocalId, beef, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        editExistingVm.consumeBannerMessage()
        advanceUntilIdle()
        assertEquals(targetPersistedId, planRepo.lastDuplicatedItemId)

        plansJob.cancel()
        editorJob.cancel()
        detailJob.cancel()
        editExistingJob.cancel()
    }

    @Test
    fun mealPlansListContent_displaysPlansAndOpensDialog() {
        var promptCopied = false
        val state = MealPlansUiState(
            plans = listOf(
                MealPlanEntity(
                    1L,
                    "Plano Hipertrofia",
                    isActive = true,
                    notes = "3000 kcal",
                    targetKcal = 2_300.0,
                    targetProteinGrams = 165.0
                )
            )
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
                    onDeletePlan = {},
                    onBuildAiPrompt = { onReady -> onReady("prompt alimentar de teste") },
                    onNotifyPromptCopied = { promptCopied = true }
                )
            }
        }
        composeRule.onNodeWithText("Plano Hipertrofia").assertIsDisplayed()
        composeRule.onNodeWithText("Ativo").assertIsDisplayed()
        composeRule.onNodeWithText("Meta: 2300 kcal • 165g P").assertIsDisplayed()
        composeRule.onNodeWithText("Prompt para IA").performClick()
        assertEquals(true, promptCopied)
        composeRule.onNodeWithContentDescription("Novo plano alimentar").performClick()
        composeRule.onNodeWithText("Novo plano alimentar").assertIsDisplayed()
    }

    @Test
    fun mealPlanDetailScreenContent_andOptionEditorScreenContent_renderAndInteract() {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 1L)
        val potato = FoodSeedData.defaultFoods.first { it.stableKey == "batata" }.copy(id = 2L)
        val optA = MealOptionEntity(10L, 100L, "Opção A", 0, 2, 20, MealPracticality.QUICK, 2.0)
        val optB = MealOptionEntity(11L, 100L, "Opção B", 1, 3)
        val nutA = com.gymslut.app.core.meals.MealNutritionCalculator.calculateOption(
            listOf(MealOptionItemEntity(1L, 10L, 1L, 0, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to rice)
        )
        val nutB = com.gymslut.app.core.meals.MealNutritionCalculator.calculateOption(
            listOf(MealOptionItemEntity(2L, 11L, 2L, 0, 200.0, FoodUnit.GRAM, FoodPrepState.PREPARED) to potato)
        )
        val slotUi = MealSlotDetailUi(
            slot = MealSlotEntity(100L, 1L, MealType.LUNCH, "Almoço", 0),
            options = listOf(MealOptionDetailUi(optA, nutA), MealOptionDetailUi(optB, nutB)),
            weeklyAverage = com.gymslut.app.core.meals.MealNutritionCalculator.calculateWeeklyDailyAverage(
                listOf(optA to nutA, optB to nutB)
            )
        )
        var swapped = false
        var duplicated = false
        var addedSlot = false
        var exportCopied = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                MealPlanDetailScreenContent(
                    state = MealPlanDetailUiState(
                        plan = MealPlanEntity(
                            1L,
                            "Plano Demo",
                            isActive = true,
                            targetKcal = 2_300.0,
                            targetProteinGrams = 165.0
                        ),
                        slots = listOf(slotUi),
                        planWeeklyAverage = slotUi.weeklyAverage,
                        targetComparisonSummary = com.gymslut.app.core.meals.NutritionSummary(
                            2_000.0,
                            140.0,
                            250.0,
                            65.0
                        ),
                        targetComparisonIsComplete = true
                    ),
                    onEditOption = { _, _ -> },
                    onConsumeBanner = {},
                    onAddSlot = { _, _ -> addedSlot = true },
                    onDeleteSlot = {},
                    onAdjustOccurrences = { _, _ -> },
                    onSwapOccurrence = { _, _ -> swapped = true },
                    onDuplicateOption = { _, _ -> duplicated = true },
                    onDeleteOption = {},
                    onRequestExportJson = { onReady ->
                        onReady("""{"schemaVersion":1}""", "plano.json")
                    },
                    onNotifyJsonCopied = { exportCopied = true }
                )
            }
        }

        composeRule.onNodeWithText("Plano Demo").assertIsDisplayed()
        composeRule.onNodeWithText("Metas diárias").assertIsDisplayed()
        composeRule.onNodeWithText("Energia: 2000 / 2300 kcal (-300)").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Exportar JSON").performClick()
        composeRule.onNodeWithText("Salvar arquivo .json").assertIsDisplayed()
        composeRule.onNodeWithText("Copiar JSON").performClick()
        assertEquals(true, exportCopied)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Parcial / Indisponível"))
        composeRule.onNodeWithText("Parcial / Indisponível").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Trocar ocorrência").onFirst().performClick()
        composeRule.onNodeWithText("Opção B (3×/sem)").performClick()
        assertEquals(true, swapped)

        composeRule.onAllNodesWithContentDescription("Duplicar combinação").onFirst().performClick()
        composeRule.onNode(hasText("Almoço") and hasClickAction()).performClick()
        assertEquals(true, duplicated)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("+ Adicionar refeição / lanche"))
        composeRule.onNodeWithText("+ Adicionar refeição / lanche").performClick()
        composeRule.onNodeWithText("Adicionar").performClick()
        assertEquals(true, addedSlot)
    }

    @Test
    fun mealPlanTargetsDialogCalculatesFromLatestWeightAndSavesProfileAndTargets() {
        var savedProfile: MetabolicProfileEntity? = null
        var savedTargets: List<Double?>? = null
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                MealPlanDetailScreenContent(
                    state = MealPlanDetailUiState(
                        plan = MealPlanEntity(1L, "Plano da calculadora"),
                        latestWeightKg = 82.5
                    ),
                    onEditOption = { _, _ -> },
                    onConsumeBanner = {},
                    onAddSlot = { _, _ -> },
                    onDeleteSlot = {},
                    onAdjustOccurrences = { _, _ -> },
                    onSwapOccurrence = { _, _ -> },
                    onDuplicateOption = { _, _ -> },
                    onDeleteOption = {},
                    onSaveNutritionTargets = { kcal, protein, carbs, fat ->
                        savedTargets = listOf(kcal, protein, carbs, fat)
                    },
                    onSaveMetabolicProfile = { savedProfile = it }
                )
            }
        }

        composeRule.onNodeWithText("Configurar metas").performClick()
        composeRule.onNodeWithText("82,5").assertExists()
        composeRule.onNodeWithText("Calcular metas (Mifflin-St Jeor)")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText("TMB 1742,5 kcal • GET 2700,9 kcal").assertExists()
        composeRule.onNodeWithText("Salvar perfil metabólico")
            .performScrollTo()
            .performClick()
        assertEquals(NutritionGoal.MAINTENANCE, savedProfile?.goal)

        composeRule.onNodeWithText("Salvar metas").performClick()
        assertNotNull(savedTargets)
        assertEquals(2_700.9, savedTargets!![0]!!, 0.1)
        assertEquals(148.5, savedTargets!![1]!!, 0.1)
        assertEquals(70.1, savedTargets!![3]!!, 0.1)
    }

    @Test
    fun mealOptionEditorScreenContent_rendersItemsAndOpensFoodPicker() {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 1L)
        var saved = false
        var addedFood = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                MealOptionEditorScreenContent(
                    state = MealOptionEditorUiState(
                        slotLabel = "Almoço",
                        name = "Opção Teste",
                        occurrencesText = "3",
                        items = listOf(
                            MealOptionEditorItemUi(
                                localId = 1L,
                                food = rice,
                                quantityText = "250",
                                unit = FoodUnit.GRAM,
                                prepState = FoodPrepState.PREPARED,
                                nutritionResult = com.gymslut.app.core.meals.FoodNutritionCalculator.calculateForPortion(
                                    rice, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED
                                )
                            )
                        ),
                        catalogFoods = listOf(rice)
                    ),
                    onNameChange = {},
                    onOccurrencesChange = {},
                    onPrepTimeChange = {},
                    onPracticalityChange = {},
                    onYieldServingsChange = {},
                    onNotesChange = {},
                    onPickerSearchChange = {},
                    onPickerCategorySelect = {},
                    onResetPickerFilters = {},
                    onAddFood = { addedFood = true },
                    onItemQuantityChange = { _, _ -> },
                    onItemUnitChange = { _, _ -> },
                    onItemPrepStateChange = { _, _ -> },
                    onRemoveItem = {},
                    onSave = { saved = true }
                )
            }
        }

        composeRule.onNodeWithText("Refeição: Almoço").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("+ Adicionar alimento"))
        composeRule.onNodeWithText("+ Adicionar alimento").performClick()
        composeRule.onNodeWithText("Selecionar alimento").assertIsDisplayed()
        composeRule.onNode(hasText("Arroz") and hasClickAction()).performClick()
        assertEquals(true, addedFood)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Salvar combinação"))
        composeRule.onNodeWithText("Salvar combinação").performClick()
        assertEquals(true, saved)
    }

    @Test
    fun mealPlansListContent_emptyState_showsPrompt() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                MealPlansListContent(
                    state = MealPlansUiState(plans = emptyList()),
                    onOpenMealPlan = {},
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSavePlan = { _, _, _, _, _ -> },
                    onActivatePlan = {},
                    onDeletePlan = {}
                )
            }
        }
        composeRule.onNodeWithText("Nenhum plano alimentar criado.").assertIsDisplayed()
    }

    @Test
    fun ingredientSubstituteSheet_filtersByCategoryAndAppliesSubstitution() {
        val chicken = FoodSeedData.defaultFoods.first { it.stableKey == "frango" }.copy(id = 1L)
        val beef = FoodSeedData.defaultFoods.first { it.stableKey == "carne_bovina" }.copy(id = 2L)
        val coffee = FoodSeedData.defaultFoods.first { it.stableKey == "cafe" }.copy(id = 3L)
        var appliedCandidate: FoodItemEntity? = null

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                IngredientSubstituteSheet(
                    sourceItem = MealOptionEditorItemUi(
                        localId = 1L,
                        food = chicken,
                        quantityText = "100",
                        unit = FoodUnit.GRAM,
                        prepState = FoodPrepState.RAW,
                        nutritionResult = null
                    ),
                    sourceQuantity = 100.0,
                    allFoods = listOf(chicken, beef, coffee),
                    canSaveAsVariation = true,
                    onDismiss = {},
                    onApplyInPlace = { candidate, _, _, _ -> appliedCandidate = candidate },
                    onSaveAsVariation = { _, _, _, _ -> }
                )
            }
        }

        // Por padrão mostra mesma categoria (Carne bovina visível, Café oculto)
        composeRule.onNodeWithText("Carne bovina").assertIsDisplayed()
        composeRule.onNodeWithText("Carne bovina").performClick()
        composeRule.onNodeWithText("Aplicar nesta combinação").performScrollTo().performClick()
        assertEquals("Carne bovina", appliedCandidate?.name)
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
            gramsPerUnit: Double?, gramsPerMl: Double?, preparedPerRawFactor: Double?,
            purchaseUnit: FoodUnit?, purchasePrepState: FoodPrepState?, notes: String
        ) = 0L
        override suspend fun updateFood(food: FoodItemEntity) = Unit
        override suspend fun deleteFood(id: Long) = Unit
    }

    private class InMemoryMealPlanRepo : MealPlanRepository {
        private val plans = MutableStateFlow<List<MealPlanEntity>>(emptyList())
        private val slots = MutableStateFlow<List<MealSlotEntity>>(emptyList())
        private val options = MutableStateFlow<List<MealOptionEntity>>(emptyList())
        private val items = MutableStateFlow<List<MealOptionItemEntity>>(emptyList())
        private val profile = MutableStateFlow<MetabolicProfileEntity?>(null)
        private val daySchedules = MutableStateFlow<List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>>(emptyList())
        private var nextId = 1L
        var lastDuplicatedItemId: Long? = null

        override fun observeAllPlans() = plans
        override fun observeActivePlan(): Flow<MealPlanEntity?> = plans.map { it.firstOrNull { p -> p.isActive } }
        override fun observePlanById(planId: Long): Flow<MealPlanEntity?> = plans.map { it.firstOrNull { p -> p.id == planId } }
        override fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>> = slots.map { it.filter { s -> s.mealPlanId == planId } }
        override fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>> = options.map { list ->
            val slotIds = slots.value.filter { it.mealPlanId == planId }.map { it.id }.toSet()
            list.filter { it.mealSlotId in slotIds }
        }
        override fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>> = items
        override fun observeDaySchedulesForPlan(
            planId: Long
        ): Flow<List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>> =
            daySchedules.map { schedules -> schedules.filter { it.mealPlanId == planId } }
        override fun observeMetabolicProfile(): Flow<MetabolicProfileEntity?> = profile
        override suspend fun saveMetabolicProfile(profile: MetabolicProfileEntity) {
            this.profile.value = profile
        }
        override suspend fun updateNutritionTargets(
            planId: Long,
            targetKcal: Double?,
            targetProteinGrams: Double?,
            targetCarbsGrams: Double?,
            targetFatGrams: Double?
        ) {
            plans.value = plans.value.map { plan ->
                if (plan.id == planId) {
                    plan.copy(
                        targetKcal = targetKcal,
                        targetProteinGrams = targetProteinGrams,
                        targetCarbsGrams = targetCarbsGrams,
                        targetFatGrams = targetFatGrams
                    )
                } else {
                    plan
                }
            }
        }
        override suspend fun getPlanById(planId: Long) = plans.value.firstOrNull { it.id == planId }
        override suspend fun getSlotById(slotId: Long) = slots.value.firstOrNull { it.id == slotId }
        override suspend fun getSlotsForPlan(planId: Long) = slots.value.filter { it.mealPlanId == planId }
        override suspend fun getOptionById(optionId: Long) = options.value.firstOrNull { it.id == optionId }
        override suspend fun getItemsForOption(optionId: Long) = items.value.filter { it.mealOptionId == optionId }
        override suspend fun assignOptionToDay(slotId: Long, dayOfWeek: Int, optionId: Long?) {
            val slot = slots.value.first { it.id == slotId }
            daySchedules.value = daySchedules.value.filterNot {
                it.mealSlotId == slotId && it.dayOfWeek == dayOfWeek
            } + com.gymslut.app.data.local.entity.MealDayScheduleEntity(
                mealPlanId = slot.mealPlanId,
                mealSlotId = slotId,
                dayOfWeek = dayOfWeek,
                mealOptionId = optionId
            )
        }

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
        override suspend fun replaceOptionItem(
            optionId: Long,
            itemId: Long,
            newFoodId: Long,
            newQuantity: Double,
            newUnit: FoodUnit,
            newPrepState: FoodPrepState
        ) = Unit

        override suspend fun duplicateOptionWithReplacedItem(
            sourceOptionId: Long,
            itemId: Long,
            newFoodId: Long,
            newQuantity: Double,
            newUnit: FoodUnit,
            newPrepState: FoodPrepState,
            newName: String?
        ) = nextId++.also { lastDuplicatedItemId = itemId }

        override suspend fun deleteOption(optionId: Long) = Unit
        override suspend fun importMealPlanTransactional(
            preview: com.gymslut.app.data.repository.MealPlanImportPreview,
            activate: Boolean,
            createdAtEpochMs: Long
        ): Long = 0L
    }

    private class InMemoryBodyWeightRepo : BodyWeightRepository {
        val entries = MutableStateFlow(
            listOf(
                BodyWeightEntity(id = 1L, weightKg = 80.0, measuredAtEpochMs = 1_000L),
                BodyWeightEntity(id = 2L, weightKg = 82.5, measuredAtEpochMs = 2_000L)
            )
        )
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = entries
        override suspend fun getWeightById(id: Long): BodyWeightEntity? = entries.value.firstOrNull { it.id == id }
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long> = emptyList()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }
}
