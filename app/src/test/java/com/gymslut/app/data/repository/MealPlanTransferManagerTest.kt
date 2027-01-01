package com.gymslut.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.MealPlanTransferValidationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MealPlanTransferManagerTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var foodRepo: RoomFoodRepository
    private lateinit var foodPriceRepo: RoomFoodPriceRepository
    private lateinit var mealPlanRepo: RoomMealPlanRepository
    private lateinit var manager: MealPlanTransferManager

    @Before
    fun setup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val txRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T =
                db.withTransaction { block() }
        }
        foodRepo = RoomFoodRepository(db.foodDao(), txRunner)
        foodPriceRepo = RoomFoodPriceRepository(db.foodPriceDao(), db.foodDao(), txRunner)
        mealPlanRepo = RoomMealPlanRepository(db.mealPlanDao(), db.foodDao(), txRunner)
        manager = MealPlanTransferManager(foodRepo, mealPlanRepo, foodPriceRepo)

        FoodSeedData.defaultFoods.forEach { db.foodDao().insert(it) }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `valid markdown fenced json resolves seed foods and creates embedded food atomically`() = runTest {
        val existingPlanId = mealPlanRepo.createPlan(name = "Plano Antigo", activate = true)
        val initialFoodCount = foodRepo.getAllFoods().size

        val fencedJson = """
            Aqui está seu plano:
            ```json
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano Hipertrofia Importado",
                "notes": "Gerado por IA",
                "meals": [
                  {
                    "mealType": "BREAKFAST",
                    "label": "Café da manhã",
                    "options": [
                      {
                        "name": "Tapioca com ovo e banana",
                        "occurrencesPerWeek": 7,
                        "prepTimeMinutes": 10,
                        "practicalityLevel": "QUICK",
                        "items": [
                          { "foodKey": "tapioca", "foodName": "Tapioca", "quantity": 60, "unit": "GRAM", "prepState": "RAW" },
                          { "foodKey": "ovo", "foodName": "Ovo", "quantity": 3, "unit": "UNIT", "prepState": "PREPARED" },
                          { "foodName": "Caseína Micelar", "quantity": 30, "unit": "GRAM", "prepState": "RAW" }
                        ]
                      }
                    ]
                  }
                ]
              },
              "foods": [
                {
                  "stableKey": "caseina_micelar",
                  "name": "Caseína Micelar",
                  "category": "PROTEIN",
                  "referenceQuantity": 30,
                  "referenceUnit": "GRAM",
                  "referencePrepState": "RAW",
                  "kcal": 116,
                  "proteinGrams": 27,
                  "carbsGrams": 1.2,
                  "fatGrams": 0.3
                }
              ]
            }
            ```
        """.trimIndent()

        val preview = manager.analyzeJson(fencedJson)
        assertTrue(preview.canConfirm)
        assertEquals(2, preview.matchedLocalCount)
        assertEquals(1, preview.newFoodCount)
        assertEquals(0, preview.unresolvedCount)

        val importedId = manager.commitImport(preview, activateOnImport = true)

        val allPlans = db.mealPlanDao().getAllPlans()
        assertEquals(2, allPlans.size)
        val oldPlan = allPlans.first { it.id == existingPlanId }
        val newPlan = allPlans.first { it.id == importedId }
        assertFalse(oldPlan.isActive)
        assertTrue(newPlan.isActive)
        assertEquals("Plano Hipertrofia Importado", newPlan.name)

        val allFoods = foodRepo.getAllFoods()
        assertEquals(initialFoodCount + 1, allFoods.size)
        val createdCasein = allFoods.first { it.stableKey == "caseina_micelar" }
        assertEquals(FoodCategory.PROTEIN, createdCasein.category)

        val slots = mealPlanRepo.getSlotsForPlan(importedId)
        assertEquals(1, slots.size)
        assertEquals(MealType.BREAKFAST, slots.first().mealType)
        val options = db.mealPlanDao().getOptionsForSlot(slots.first().id)
        assertEquals(1, options.size)
        assertEquals(7, options.first().occurrencesPerWeek)
        assertEquals(MealPracticality.QUICK, options.first().practicalityLevel)
        val items = mealPlanRepo.getItemsForOption(options.first().id)
        assertEquals(3, items.size)
    }

    @Test
    fun `missing or unsupported schemaVersion and invalid quantities fail clearly`() = runTest {
        val missingVersion = """{ "plan": { "name": "P", "meals": [] } }"""
        val err1 = runCatching { manager.analyzeJson(missingVersion) }.exceptionOrNull()
        assertTrue(err1 is MealPlanTransferValidationException)

        val futureVersion = """{ "schemaVersion": 2, "plan": { "name": "P", "meals": [] } }"""
        val err2 = runCatching { manager.analyzeJson(futureVersion) }.exceptionOrNull()
        assertTrue(err2 is MealPlanTransferValidationException)
        assertTrue(err2!!.message!!.contains("2"))

        val zeroQty = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "P",
                "meals": [{
                  "mealType": "LUNCH",
                  "label": "Almoço",
                  "options": [{
                    "name": "Op 1",
                    "occurrencesPerWeek": 7,
                    "items": [{ "foodKey": "arroz", "foodName": "Arroz", "quantity": 0, "unit": "GRAM", "prepState": "PREPARED" }]
                  }]
                }]
              }
            }
        """.trimIndent()
        val err3 = runCatching { manager.analyzeJson(zeroQty) }.exceptionOrNull()
        assertTrue(err3 is MealPlanTransferValidationException)
    }

    @Test
    fun `assignedDays is optional validated and synchronizes option weekly occurrences`() = runTest {
        val json = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano com escala",
                "meals": [{
                  "mealType": "BREAKFAST",
                  "label": "Café",
                  "options": [{
                    "name": "Ovos",
                    "occurrencesPerWeek": 1,
                    "assignedDays": [1, 3, 5],
                    "items": [{
                      "foodKey": "ovo",
                      "foodName": "Ovo",
                      "quantity": 2,
                      "unit": "UNIT",
                      "prepState": "PREPARED"
                    }]
                  }]
                }]
              }
            }
        """.trimIndent()
        val preview = manager.analyzeJson(json)
        val planId = manager.commitImport(preview, activateOnImport = true)
        val slot = mealPlanRepo.getSlotsForPlan(planId).single()
        val option = db.mealPlanDao().getOptionsForSlot(slot.id).single()
        assertEquals(3, option.occurrencesPerWeek)
        assertEquals(listOf(1, 3, 5), db.mealPlanDao().getDaySchedulesForSlot(slot.id)
            .filter { it.mealOptionId == option.id }.map { it.dayOfWeek })

        val invalidDay = json.replace("\"assignedDays\": [1, 3, 5]", "\"assignedDays\": [9]")
        assertFalse(runCatching { manager.analyzeJson(invalidDay) }.isSuccess)
        val collision = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano com colisão",
                "meals": [{
                  "mealType": "BREAKFAST",
                  "label": "Café",
                  "options": [
                    {"name": "A", "assignedDays": [1], "items": [{"foodName": "Ovo", "quantity": 1, "unit": "UNIT", "prepState": "RAW"}]},
                    {"name": "B", "assignedDays": [1], "items": [{"foodName": "Ovo", "quantity": 1, "unit": "UNIT", "prepState": "RAW"}]}
                  ]
                }]
              }
            }
        """.trimIndent()
        assertFalse(runCatching { manager.analyzeJson(collision) }.isSuccess)
    }

    @Test
    fun `zero prep time imports and round trips through the meal plan`() = runTest {
        val json = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano sem preparo",
                "meals": [{
                  "mealType": "SNACK",
                  "label": "Lanche",
                  "options": [{
                    "name": "Fruta pronta",
                    "occurrencesPerWeek": 7,
                    "prepTimeMinutes": 0,
                    "items": [{ "foodKey": "banana", "foodName": "Banana", "quantity": 1, "unit": "UNIT", "prepState": "RAW" }]
                  }]
                }]
              }
            }
        """.trimIndent()
        val preview = manager.analyzeJson(json)
        assertTrue(preview.canConfirm)
        val planId = manager.commitImport(preview, activateOnImport = false)
        val slot = mealPlanRepo.getSlotsForPlan(planId).single()
        val option = db.mealPlanDao().getOptionsForSlot(slot.id).single()
        assertEquals(0, option.prepTimeMinutes)
    }

    @Test
    fun `payload over 1 MB is rejected before parsing`() = runTest {
        val oversized = "a".repeat(MealPlanTransferManager.MAX_IMPORT_BYTES + 10)
        val err = runCatching { manager.analyzeJson(oversized) }.exceptionOrNull()
        assertTrue(err is MealPlanTransferValidationException)
        assertTrue(err!!.message!!.contains("1 MB"))
    }

    @Test
    fun `duplicate food in foods array is rejected`() = runTest {
        val dupFoods = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano",
                "meals": [{
                  "mealType": "SNACK",
                  "label": "Lanche",
                  "options": [{
                    "name": "Op",
                    "occurrencesPerWeek": 3,
                    "items": [{ "foodName": "Granola", "quantity": 30, "unit": "GRAM", "prepState": "RAW" }]
                  }]
                }]
              },
              "foods": [
                { "name": "Granola", "referenceQuantity": 30, "referenceUnit": "GRAM", "referencePrepState": "RAW", "kcal": 120, "proteinGrams": 3, "carbsGrams": 20, "fatGrams": 3 },
                { "name": "granola", "referenceQuantity": 30, "referenceUnit": "GRAM", "referencePrepState": "RAW", "kcal": 120, "proteinGrams": 3, "carbsGrams": 20, "fatGrams": 3 }
              ]
            }
        """.trimIndent()
        val err = runCatching { manager.analyzeJson(dupFoods) }.exceptionOrNull()
        assertTrue(err is MealPlanTransferValidationException)
    }

    @Test
    fun `ambiguous local food variants require manual resolution before confirm`() = runTest {
        foodRepo.createFood(
            name = "Arroz",
            variant = "Cateto",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 124.0,
            proteinGrams = 2.6,
            carbsGrams = 25.8,
            fatGrams = 1.0
        )

        val jsonWithoutVariant = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano Ambíguo",
                "meals": [{
                  "mealType": "LUNCH",
                  "label": "Almoço",
                  "options": [{
                    "name": "Arroz e Frango",
                    "occurrencesPerWeek": 5,
                    "items": [
                      { "foodName": "Arroz", "quantity": 150, "unit": "GRAM", "prepState": "PREPARED" },
                      { "foodKey": "frango", "foodName": "Frango", "quantity": 150, "unit": "GRAM", "prepState": "PREPARED" }
                    ]
                  }]
                }]
              }
            }
        """.trimIndent()

        val preview = manager.analyzeJson(jsonWithoutVariant)
        assertFalse(preview.canConfirm)
        assertEquals(1, preview.unresolvedCount)
        val arrozItem = preview.allItems.first { it.sourceFoodName == "Arroz" }
        assertTrue(arrozItem.resolution is FoodCatalogMatcher.FoodResolution.Ambiguous)

        // Ignorar o item resolve a pendência mas mantém a opção válida (pois tem Frango)
        val resolvedPreview = preview.copy(
            meals = preview.meals.map { meal ->
                meal.copy(
                    options = meal.options.map { opt ->
                        opt.copy(
                            items = opt.items.map { item ->
                                if (item.key == arrozItem.key) {
                                    item.copy(action = MealPlanImportItemAction.IgnoreItem)
                                } else {
                                    item
                                }
                            }
                        )
                    }
                )
            }
        )
        assertTrue(resolvedPreview.canConfirm)
        val planId = manager.commitImport(resolvedPreview, activateOnImport = false)
        val slots = mealPlanRepo.getSlotsForPlan(planId)
        val opts = db.mealPlanDao().getOptionsForSlot(slots.first().id)
        val items = mealPlanRepo.getItemsForOption(opts.first().id)
        assertEquals(1, items.size)
    }

    @Test
    fun `stableKey exact match wins and folded collisions stay ambiguous`() {
        val first = FoodSeedData.defaultFoods.first { it.stableKey == "aveia" }
            .copy(id = 100L, stableKey = "MixDoDia", name = "Aveia crocante")
        val second = FoodSeedData.defaultFoods.first { it.stableKey == "cafe" }
            .copy(id = 101L, stableKey = "mixdodia", name = "Zimbro")
        val foods = listOf(first, second)

        val exact = FoodCatalogMatcher.resolve(
            foodKey = "mixdodia",
            foodName = "Zimbro",
            foodVariant = null,
            localFoods = foods
        )
        assertTrue(exact is FoodCatalogMatcher.FoodResolution.MatchedLocal)
        assertEquals(101L, (exact as FoodCatalogMatcher.FoodResolution.MatchedLocal).food.id)

        val foldedCollision = FoodCatalogMatcher.resolve(
            foodKey = "MIXDODIA",
            foodName = "Outro",
            foodVariant = null,
            localFoods = foods
        )
        assertTrue(foldedCollision is FoodCatalogMatcher.FoodResolution.Ambiguous)
        assertEquals(
            setOf(100L, 101L),
            (foldedCollision as FoodCatalogMatcher.FoodResolution.Ambiguous).candidates.map { it.id }.toSet()
        )
    }

    @Test
    fun `food catalog matcher returns Ambiguous when multiple foods share name and variant`() {
        val first = FoodSeedData.defaultFoods.first { it.stableKey == "aveia" }
            .copy(id = 200L, stableKey = "whey_1", name = "Whey", variant = "Chocolate")
        val second = FoodSeedData.defaultFoods.first { it.stableKey == "cafe" }
            .copy(id = 201L, stableKey = "whey_2", name = "Whey", variant = "Chocolate")

        val resolution = FoodCatalogMatcher.resolve(
            foodKey = null,
            foodName = "Whey",
            foodVariant = "Chocolate",
            localFoods = listOf(first, second)
        )
        assertTrue(resolution is FoodCatalogMatcher.FoodResolution.Ambiguous)
        assertEquals(
            setOf(200L, 201L),
            (resolution as FoodCatalogMatcher.FoodResolution.Ambiguous).candidates.map { it.id }.toSet()
        )
    }

    @Test
    fun `transactional rollback leaves foods and plans unchanged on failure`() = runTest {
        mealPlanRepo.createPlan(name = "Plano Existente", activate = true)
        val initialFoods = foodRepo.getAllFoods().size
        val initialPlans = db.mealPlanDao().getAllPlans().size

        val json = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano Existente",
                "meals": [{
                  "mealType": "SNACK",
                  "label": "Lanche",
                  "options": [{
                    "name": "Pasta de amendoim",
                    "occurrencesPerWeek": 4,
                    "items": [{ "foodName": "Pasta de Amendoim", "quantity": 20, "unit": "GRAM", "prepState": "RAW" }]
                  }]
                }]
              },
              "foods": [{
                "name": "Pasta de Amendoim",
                "category": "OTHER",
                "referenceQuantity": 20,
                "referenceUnit": "GRAM",
                "referencePrepState": "RAW",
                "kcal": 120,
                "proteinGrams": 5,
                "carbsGrams": 4,
                "fatGrams": 10
              }]
            }
        """.trimIndent()

        val preview = manager.analyzeJson(json)
        assertTrue(preview.canConfirm)

        val error = runCatching {
            manager.commitImport(preview, activateOnImport = true)
        }.exceptionOrNull()
        assertTrue(error is DuplicateResourceException)

        assertEquals(initialFoods, foodRepo.getAllFoods().size)
        assertEquals(initialPlans, db.mealPlanDao().getAllPlans().size)
    }

    @Test
    fun `export import round trip preserves plan targets weekly assignments and custom foods`() = runTest {
        val planId = mealPlanRepo.createPlan("Plano portátil", notes = "Round-trip", activate = true)
        mealPlanRepo.updateNutritionTargets(planId, 2_050.0, 155.0, 230.0, 65.0)
        val slotId = mealPlanRepo.addSlot(planId, MealType.BREAKFAST, "Café da manhã")
        val customFoodId = foodRepo.createFood(
            name = "Queijo coalho",
            variant = "Artesanal",
            category = FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 321.0,
            proteinGrams = 22.0,
            carbsGrams = 2.0,
            fatGrams = 25.0,
            gramsPerUnit = 30.0,
            notes = "Alimento customizado exportado"
        )
        val seedEgg = foodRepo.getAllFoods().first { it.stableKey == "ovo" }
        val cheeseOptionId = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = slotId,
            name = "Queijo na frigideira",
            occurrencesPerWeek = 0,
            prepTimeMinutes = 5,
            practicalityLevel = MealPracticality.QUICK,
            yieldServings = 1.0,
            notes = "Opção customizada",
            items = listOf(MealOptionItemDraft(customFoodId, 60.0, FoodUnit.GRAM, FoodPrepState.PREPARED))
        )
        val eggOptionId = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = slotId,
            name = "Ovos cozidos",
            occurrencesPerWeek = 0,
            prepTimeMinutes = null,
            practicalityLevel = null,
            yieldServings = null,
            notes = "",
            items = listOf(MealOptionItemDraft(seedEgg.id, 2.0, FoodUnit.UNIT, FoodPrepState.PREPARED))
        )
        mealPlanRepo.assignOptionToDay(slotId, 1, cheeseOptionId)
        mealPlanRepo.assignOptionToDay(slotId, 2, eggOptionId)

        val exportedJson = manager.exportPlanToJson(planId)
        val payload = manager.parseAndValidate(exportedJson)
        assertEquals(1, payload.schemaVersion)
        assertEquals("Round-trip", payload.plan.notes)
        assertEquals(2_050.0, payload.plan.targetKcal!!, 0.001)
        assertEquals(155.0, payload.plan.targetProteinGrams!!, 0.001)
        assertEquals(230.0, payload.plan.targetCarbsGrams!!, 0.001)
        assertEquals(65.0, payload.plan.targetFatGrams!!, 0.001)
        val exportedCheese = payload.foods.single { it.name == "Queijo coalho" }
        assertEquals("Artesanal", exportedCheese.variant)
        assertEquals(FoodCategory.PROTEIN, exportedCheese.category)
        assertEquals(321.0, exportedCheese.kcal, 0.001)
        assertEquals(30.0, exportedCheese.gramsPerUnit!!, 0.001)
        assertEquals("Alimento customizado exportado", exportedCheese.notes)
        assertEquals("Café da manhã", payload.plan.meals.single().label)
        assertEquals(MealType.BREAKFAST, payload.plan.meals.single().mealType)
        assertEquals("Queijo na frigideira", payload.plan.meals.single().options[0].name)
        assertEquals(5, payload.plan.meals.single().options[0].prepTimeMinutes)
        assertEquals(MealPracticality.QUICK, payload.plan.meals.single().options[0].practicalityLevel)
        assertEquals("Opção customizada", payload.plan.meals.single().options[0].notes)
        assertEquals(listOf(1), payload.plan.meals.single().options[0].assignedDays)
        assertEquals(listOf(2), payload.plan.meals.single().options[1].assignedDays)
        assertEquals("gym-slut-dieta-plano-portatil.json", MealPlanTransferManager.suggestExportFileName("Plano portátil"))

        mealPlanRepo.deletePlan(planId)
        foodRepo.deleteFood(customFoodId)
        val preview = manager.analyzeJson(exportedJson)
        assertEquals(2_050.0, preview.targetKcal!!, 0.001)
        assertEquals(2, preview.meals.single().options.size)
        assertEquals(listOf(1), preview.meals.single().options[0].assignedDays)
        assertEquals(listOf(2), preview.meals.single().options[1].assignedDays)
        assertTrue(preview.allItems.any { it.action is MealPlanImportItemAction.CreateNewFood })

        val importedPlanId = manager.commitImport(
            preview.copy(planName = "Plano portátil restaurado"),
            activateOnImport = false
        )
        val importedPlan = mealPlanRepo.getPlanById(importedPlanId)!!
        assertEquals(2_050.0, importedPlan.targetKcal!!, 0.001)
        assertEquals(155.0, importedPlan.targetProteinGrams!!, 0.001)
        assertEquals(230.0, importedPlan.targetCarbsGrams!!, 0.001)
        assertEquals(65.0, importedPlan.targetFatGrams!!, 0.001)
        val importedSlot = mealPlanRepo.getSlotsForPlan(importedPlanId).single()
        val importedOptions = mealPlanRepo.getOptionsForSlot(importedSlot.id)
        assertEquals("Café da manhã", importedSlot.label)
        assertEquals(MealType.BREAKFAST, importedSlot.mealType)
        assertEquals("Queijo na frigideira", importedOptions[0].name)
        assertEquals(1, importedOptions[0].occurrencesPerWeek)
        assertEquals(1, importedOptions[1].occurrencesPerWeek)
        assertEquals("Opção customizada", importedOptions[0].notes)
        assertEquals(listOf(1, 2), mealPlanRepo.getDaySchedulesForPlan(importedPlanId)
            .filter { it.mealOptionId != null }
            .map { it.dayOfWeek }
            .sorted())
        val importedCheeseItem = mealPlanRepo.getItemsForOption(importedOptions[0].id).single()
        val importedCheese = foodRepo.getFoodById(importedCheeseItem.foodItemId)!!
        assertEquals("Queijo coalho", importedCheese.name)
        assertEquals("Artesanal", importedCheese.variant)
        assertEquals(FoodCategory.PROTEIN, importedCheese.category)
        assertEquals(321.0, importedCheese.kcal, 0.001)
        assertEquals(30.0, importedCheese.gramsPerUnit!!, 0.001)
    }

    @Test
    fun `export rejects missing plans empty meals and empty options`() = runTest {
        val missingPlan = runCatching { manager.exportPlanToJson(999L) }.exceptionOrNull()
        assertTrue(missingPlan is IllegalArgumentException)
        assertTrue(missingPlan?.message.orEmpty().contains("não encontrado"))

        val planId = db.mealPlanDao().insertPlan(MealPlanEntity(name = "Plano sem refeições"))
        val noMeals = runCatching { manager.exportPlanToJson(planId) }.exceptionOrNull()
        assertTrue(noMeals is IllegalArgumentException)
        assertTrue(noMeals?.message.orEmpty().contains("não possui refeições"))

        val planWithEmptySlots = mealPlanRepo.createPlan("Plano sem combinações")
        val noOptions = runCatching { manager.exportPlanToJson(planWithEmptySlots) }.exceptionOrNull()
        assertTrue(noOptions is IllegalArgumentException)
        assertTrue(noOptions?.message.orEmpty().contains("não possui combinações com alimentos"))

        val slotId = mealPlanRepo.getSlotsForPlan(planWithEmptySlots).first { it.mealType == MealType.LUNCH }.id
        db.mealPlanDao().insertOption(
            MealOptionEntity(
                mealSlotId = slotId,
                name = "Combinação sem itens",
                orderIndex = 0
            )
        )
        val noItems = runCatching { manager.exportPlanToJson(planWithEmptySlots) }.exceptionOrNull()
        assertTrue(noItems is IllegalArgumentException)
        assertTrue(noItems?.message.orEmpty().contains("não possui alimentos"))
    }

    @Test
    fun `prompt uses active plan targets profile prices and returns an importable v1 example`() = runTest {
        val activePlanId = mealPlanRepo.createPlan("Plano ativo", activate = true)
        mealPlanRepo.updateNutritionTargets(activePlanId, 2_100.0, 160.0, 240.0, 70.0)
        mealPlanRepo.saveMetabolicProfile(
            MetabolicProfileEntity(
                biologicalSex = BiologicalSex.MALE,
                ageYears = 30,
                heightCm = 175,
                activityLevel = ActivityLevel.MODERATE,
                goal = NutritionGoal.MAINTENANCE,
                updatedAtEpochMs = 123L
            )
        )
        val oats = foodRepo.getAllFoods().first { it.stableKey == "aveia" }
        foodPriceRepo.upsertPrice(
            foodItemId = oats.id,
            priceCents = 1_299L,
            packageQuantity = 500.0,
            packageUnit = FoodUnit.GRAM
        )

        val prompt = manager.buildAiPrompt()
        assertTrue(prompt.contains("Plano ativo: Plano ativo"))
        assertTrue(prompt.contains("2100 kcal"))
        assertTrue(prompt.contains("objetivo: Manutenção"))
        assertTrue(prompt.contains("R$ 12,99/500 g Cru"))
        val example = manager.parseAndValidate(prompt)
        assertEquals(1, example.schemaVersion)
        assertEquals("Plano semanal sugerido", example.plan.name)
        assertEquals(2_000.0, example.plan.targetKcal!!, 0.001)
    }

    @Test
    fun `import rejects negative optional nutrition targets`() {
        val json = """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano inválido",
                "targetProteinGrams": -1,
                "meals": [{
                  "mealType": "SNACK",
                  "label": "Lanche",
                  "options": [{
                    "name": "Opção",
                    "items": [{
                      "foodName": "Aveia",
                      "quantity": 30,
                      "unit": "GRAM",
                      "prepState": "RAW"
                    }]
                  }]
                }]
              }
            }
        """.trimIndent()

        val failure = runCatching { manager.parseAndValidate(json) }.exceptionOrNull()
        assertTrue(failure is MealPlanTransferValidationException)
        assertTrue(failure?.message.orEmpty().contains("metas nutricionais"))
    }
}
