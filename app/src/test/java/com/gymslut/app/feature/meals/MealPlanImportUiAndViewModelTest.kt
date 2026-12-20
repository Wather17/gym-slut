package com.gymslut.app.feature.meals

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.repository.MealPlanImportItemAction
import com.gymslut.app.data.repository.MealPlanTransferManager
import com.gymslut.app.data.repository.RoomFoodRepository
import com.gymslut.app.data.repository.RoomFoodPriceRepository
import com.gymslut.app.data.repository.RoomMealPlanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MealPlanImportUiAndViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: GymSlutDatabase
    private lateinit var foodRepo: RoomFoodRepository
    private lateinit var mealPlanRepo: RoomMealPlanRepository
    private lateinit var transferManager: MealPlanTransferManager

    @Before
    fun setup() = runTest {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        val txRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T =
                db.withTransaction { block() }
        }
        foodRepo = RoomFoodRepository(db.foodDao(), txRunner)
        val foodPriceRepo = RoomFoodPriceRepository(db.foodPriceDao(), db.foodDao(), txRunner)
        mealPlanRepo = RoomMealPlanRepository(db.mealPlanDao(), db.foodDao(), txRunner)
        transferManager = MealPlanTransferManager(foodRepo, mealPlanRepo, foodPriceRepo)
        FoodSeedData.defaultFoods.forEach { db.foodDao().insert(it) }
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `viewModel analyzes edits links ignores and confirms meal plan import`() = runTest(testDispatcher) {
        val vm = MealPlansViewModel(mealPlanRepo, foodRepo, transferManager)
        val collector = backgroundScope.launch { vm.uiState.collect() }
        advanceUntilIdle()

        val jsonWithUnresolved = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano via VM",
                "meals": [{
                  "mealType": "BREAKFAST",
                  "label": "Café da manhã",
                  "options": [{
                    "name": "Café completo",
                    "occurrencesPerWeek": 7,
                    "items": [
                      { "foodKey": "tapioca", "foodName": "Tapioca", "quantity": 50, "unit": "GRAM", "prepState": "RAW" },
                      { "foodName": "Item Desconhecido", "quantity": 100, "unit": "GRAM", "prepState": "RAW" }
                    ]
                  }]
                }]
              }
            }
        """.trimIndent()

        vm.analyzeImportJson(jsonWithUnresolved)
        advanceUntilIdle()

        val preview1 = vm.uiState.value.importPreview
        assertNotNull(preview1)
        assertEquals(1, preview1!!.unresolvedCount)

        vm.updateImportPlanName("Plano Editado")
        vm.toggleActivateOnImport(false)
        val pendingItem = preview1.allItems.first { it.action is MealPlanImportItemAction.PendingResolution }
        val banana = foodRepo.getAllFoods().first { it.stableKey == "banana" }
        vm.linkImportItemToLocalFood(pendingItem.key, banana)
        advanceUntilIdle()

        val preview2 = vm.uiState.value.importPreview!!
        assertTrue(preview2.canConfirm)
        assertEquals("Plano Editado", preview2.planName)

        var importedId: Long? = null
        vm.confirmImport { importedId = it }
        advanceUntilIdle()

        assertNotNull(importedId)
        assertNull(vm.uiState.value.importPreview)
        val saved = mealPlanRepo.getPlanById(importedId!!)
        assertEquals("Plano Editado", saved?.name)
        assertEquals(false, saved?.isActive)

        collector.cancel()
    }

    @Test
    fun `mealPlanImportDialog renders input state`() = runTest(testDispatcher) {
        val foods = foodRepo.getAllFoods()

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                MealPlanImportDialog(
                    importPreview = null,
                    activateOnImport = true,
                    importError = null,
                    isImporting = false,
                    localFoods = foods,
                    onAnalyzeJson = {},
                    onUpdatePlanName = {},
                    onLinkLocalFood = { _, _ -> },
                    onCreateNewFood = { _, _ -> },
                    onIgnoreItem = {},
                    onToggleActivateOnImport = {},
                    onBackToInput = {},
                    onConfirmImport = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Importar plano alimentar (JSON)").assertIsDisplayed()
        composeRule.onNodeWithText("Abrir arquivo .json").assertIsDisplayed()
    }

    @Test
    fun `mealPlanImportDialog renders preview state with unresolved and new foods`() = runTest(testDispatcher) {
        val json = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano Preview UI",
                "meals": [{
                  "mealType": "LUNCH",
                  "label": "Almoço",
                  "options": [{
                    "name": "Prato principal",
                    "occurrencesPerWeek": 5,
                    "items": [
                      { "foodKey": "arroz", "foodName": "Arroz", "quantity": 150, "unit": "GRAM", "prepState": "PREPARED" },
                      { "foodName": "Proteína Nova", "quantity": 30, "unit": "GRAM", "prepState": "RAW" },
                      { "foodName": "Alimento Pendente", "quantity": 50, "unit": "GRAM", "prepState": "RAW" }
                    ]
                  }]
                }]
              },
              "foods": [{
                "name": "Proteína Nova",
                "category": "PROTEIN",
                "referenceQuantity": 30,
                "referenceUnit": "GRAM",
                "referencePrepState": "RAW",
                "kcal": 120,
                "proteinGrams": 25,
                "carbsGrams": 2,
                "fatGrams": 1
              }]
            }
        """.trimIndent()

        val preview = managerAnalyze(json)
        val foods = foodRepo.getAllFoods()

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                MealPlanImportDialog(
                    importPreview = preview,
                    activateOnImport = true,
                    importError = null,
                    isImporting = false,
                    localFoods = foods,
                    onAnalyzeJson = {},
                    onUpdatePlanName = {},
                    onLinkLocalFood = { _, _ -> },
                    onCreateNewFood = { _, _ -> },
                    onIgnoreItem = {},
                    onToggleActivateOnImport = {},
                    onBackToInput = {},
                    onConfirmImport = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Prévia do plano alimentar").assertIsDisplayed()
        composeRule.onNodeWithText("1 PENDÊNCIA(S)").assertIsDisplayed()
        composeRule.onNodeWithText("1 NOVO(S) ALIMENTO(S)").assertIsDisplayed()
        composeRule.onNodeWithText("Importar plano").assertIsNotEnabled()
    }

    @Test
    fun `filterLocalFoodsForPicker matches accented names and variants without accents`() {
        val acai = FoodItemEntity(
            id = 999L,
            stableKey = "acai_test",
            name = "Açaí",
            variant = "Polpa pura",
            category = FoodCategory.FRUIT,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 60.0,
            proteinGrams = 1.0,
            carbsGrams = 6.0,
            fatGrams = 3.5
        )
        val pao = acai.copy(id = 1000L, stableKey = "pao_test", name = "Pão francês", variant = "Integral")
        val foods = listOf(acai, pao)

        assertEquals(listOf(acai), filterLocalFoodsForPicker(foods, "acai"))
        assertEquals(listOf(acai), filterLocalFoodsForPicker(foods, "AÇAÍ"))
        assertEquals(listOf(pao), filterLocalFoodsForPicker(foods, "pao frances"))
        assertEquals(listOf(pao), filterLocalFoodsForPicker(foods, "integral"))
        assertEquals(foods, filterLocalFoodsForPicker(foods, "   "))
    }

    private suspend fun managerAnalyze(json: String) = transferManager.analyzeJson(json)
}
