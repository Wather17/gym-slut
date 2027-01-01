package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.model.ResourceInUseException
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.RoomFoodRepository
import com.gymslut.app.data.repository.RoomMealPlanRepository
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MealPlanRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var foodRepo: RoomFoodRepository
    private lateinit var mealPlanRepo: RoomMealPlanRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val txRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T =
                db.withTransaction { block() }
        }
        foodRepo = RoomFoodRepository(db.foodDao(), txRunner)
        mealPlanRepo = RoomMealPlanRepository(db.mealPlanDao(), db.foodDao(), txRunner)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun mealPlanLifecycle_swapOccurrences_duplicateToOtherSlot_andFoodDeleteProtection() = runTest {
        val riceId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "arroz" })
        val chickenId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "frango" })
        val bananaId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "banana" })

        val planId = mealPlanRepo.createPlan("Cutting 2400", activate = true)
        val slots = mealPlanRepo.getSlotsForPlan(planId)
        assertEquals(4, slots.size)
        val lunchSlot = slots.first { it.mealType == MealType.LUNCH }
        val snackSlot = slots.first { it.mealType == MealType.SNACK }
        val shiftSnackSlotId = mealPlanRepo.addSlot(planId, MealType.SNACK, "Lanche de plantão")

        val optA = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = lunchSlot.id,
            name = "Opção A",
            occurrencesPerWeek = 2,
            prepTimeMinutes = 25,
            practicalityLevel = MealPracticality.MODERATE,
            yieldServings = 2.0,
            notes = "",
            items = listOf(
                MealOptionItemDraft(riceId, 250.0, FoodUnit.GRAM, FoodPrepState.PREPARED),
                MealOptionItemDraft(chickenId, 150.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
            )
        )
        val optB = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = lunchSlot.id,
            name = "Opção B",
            occurrencesPerWeek = 3,
            prepTimeMinutes = null,
            practicalityLevel = null,
            yieldServings = null,
            notes = "",
            items = listOf(MealOptionItemDraft(bananaId, 1.0, FoodUnit.UNIT, FoodPrepState.RAW))
        )

        // Trocar ocorrência transfere 1x de A -> B sem alterar itens
        mealPlanRepo.swapOptionOccurrences(optA, optB, count = 1)
        assertEquals(1, mealPlanRepo.getOptionById(optA)!!.occurrencesPerWeek)
        assertEquals(4, mealPlanRepo.getOptionById(optB)!!.occurrencesPerWeek)
        assertEquals(2, mealPlanRepo.getItemsForOption(optA).size)
        assertEquals(1, mealPlanRepo.getItemsForOption(optB).size)

        // Duplicar combinação de Lanche para Lanche de plantão cria cópia com 0x/sem
        val snackOpt = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = snackSlot.id,
            name = "Banana rápida",
            occurrencesPerWeek = 5,
            prepTimeMinutes = 5,
            practicalityLevel = MealPracticality.QUICK,
            yieldServings = null,
            notes = "",
            items = listOf(MealOptionItemDraft(bananaId, 1.0, FoodUnit.UNIT, FoodPrepState.RAW))
        )
        val duplicatedId = mealPlanRepo.duplicateOptionToSlot(snackOpt, shiftSnackSlotId)
        val duplicated = mealPlanRepo.getOptionById(duplicatedId)!!
        assertEquals(shiftSnackSlotId, duplicated.mealSlotId)
        assertEquals(0, duplicated.occurrencesPerWeek)
        assertEquals(1, mealPlanRepo.getItemsForOption(duplicatedId).size)

        // Excluir alimento em uso lança ResourceInUseException
        assertTrue(runCatching { foodRepo.deleteFood(riceId) }.exceptionOrNull() is ResourceInUseException)

        // Zero representa preparo imediato e deve ser persistido; negativos continuam inválidos.
        val zeroPrepOptionId = mealPlanRepo.saveOption(
            optionId = null,
            mealSlotId = lunchSlot.id,
            name = "Sem preparo",
            occurrencesPerWeek = 1,
            prepTimeMinutes = 0,
            practicalityLevel = null,
            yieldServings = null,
            notes = "",
            items = listOf(MealOptionItemDraft(bananaId, 1.0, FoodUnit.UNIT, FoodPrepState.RAW))
        )
        assertEquals(0, mealPlanRepo.getOptionById(zeroPrepOptionId)!!.prepTimeMinutes)
        assertTrue(runCatching {
            mealPlanRepo.saveOption(
                optionId = null,
                mealSlotId = lunchSlot.id,
                name = "Inválida",
                occurrencesPerWeek = 1,
                prepTimeMinutes = -1,
                practicalityLevel = null,
                yieldServings = null,
                notes = "",
                items = listOf(MealOptionItemDraft(bananaId, 1.0, FoodUnit.UNIT, FoodPrepState.RAW))
            )
        }.exceptionOrNull() is IllegalArgumentException)

        // Substituição in-place e duplicação como nova alternativa
        val beefId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "carne_bovina" })
        val chickenItemId = mealPlanRepo.getItemsForOption(optA)[1].id
        val variationId = mealPlanRepo.duplicateOptionWithReplacedItem(
            sourceOptionId = optA,
            itemId = chickenItemId,
            newFoodId = beefId,
            newQuantity = 160.0,
            newUnit = FoodUnit.GRAM,
            newPrepState = FoodPrepState.PREPARED
        )
        val variation = mealPlanRepo.getOptionById(variationId)!!
        assertEquals(0, variation.occurrencesPerWeek)
        assertEquals("Opção A (variação)", variation.name)
        assertEquals(beefId, mealPlanRepo.getItemsForOption(variationId)[1].foodItemId)
        assertEquals(chickenId, mealPlanRepo.getItemsForOption(optA)[1].foodItemId)

        mealPlanRepo.replaceOptionItem(optA, chickenItemId, beefId, 160.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        assertEquals(beefId, mealPlanRepo.getItemsForOption(optA)[1].foodItemId)
    }

    @Test
    fun nutritionTargetsAreIndependentPerPlanAndMetabolicProfileIsSavedAsSingleton() = runTest {
        val cuttingId = mealPlanRepo.createPlan("Cutting")
        val maintenanceId = mealPlanRepo.createPlan("Manutenção")

        mealPlanRepo.updateNutritionTargets(cuttingId, 2_100.0, 160.0, 210.0, 70.0)
        mealPlanRepo.updateNutritionTargets(maintenanceId, null, 150.0, null, 80.0)
        val profile = MetabolicProfileEntity(
            biologicalSex = BiologicalSex.FEMALE,
            ageYears = 34,
            heightCm = 168,
            activityLevel = ActivityLevel.LIGHT,
            goal = NutritionGoal.CUTTING,
            updatedAtEpochMs = 10_000L
        )
        mealPlanRepo.saveMetabolicProfile(profile)

        val cutting = mealPlanRepo.getPlanById(cuttingId)!!
        val maintenance = mealPlanRepo.getPlanById(maintenanceId)!!
        assertEquals(2_100.0, cutting.targetKcal!!, 0.001)
        assertEquals(160.0, cutting.targetProteinGrams!!, 0.001)
        assertEquals(150.0, maintenance.targetProteinGrams!!, 0.001)
        assertNull(maintenance.targetKcal)
        assertEquals(profile, mealPlanRepo.observeMetabolicProfile().first())

        mealPlanRepo.saveMetabolicProfile(profile.copy(goal = NutritionGoal.BULKING))
        assertEquals(NutritionGoal.BULKING, mealPlanRepo.observeMetabolicProfile().first()?.goal)

        try {
            mealPlanRepo.updateNutritionTargets(cuttingId, Double.NaN, null, null, null)
            fail("Meta não finita deveria ser rejeitada.")
        } catch (_: IllegalArgumentException) {
        }
        try {
            mealPlanRepo.saveMetabolicProfile(profile.copy(id = 2))
            fail("Perfil fora do singleton deveria ser rejeitado.")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun weeklyAssignmentSynchronizesOccurrencesAndDistributionIsDeterministic() = runTest {
        val riceId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "arroz" })
        val planId = mealPlanRepo.createPlan("Cardápio")
        val slot = mealPlanRepo.getSlotsForPlan(planId).first()
        val optionA = mealPlanRepo.saveOption(
            null, slot.id, "A", 3, null, null, null, "",
            listOf(MealOptionItemDraft(riceId, 100.0, FoodUnit.GRAM, FoodPrepState.RAW))
        )
        val optionB = mealPlanRepo.saveOption(
            null, slot.id, "B", 2, null, null, null, "",
            listOf(MealOptionItemDraft(riceId, 150.0, FoodUnit.GRAM, FoodPrepState.RAW))
        )
        mealPlanRepo.autoDistributeSlotOptions(slot.id)
        assertEquals(3, mealPlanRepo.getOptionById(optionA)!!.occurrencesPerWeek)
        assertEquals(2, mealPlanRepo.getOptionById(optionB)!!.occurrencesPerWeek)
        assertEquals(3, db.mealPlanDao().getDaySchedulesForSlot(slot.id).count { it.mealOptionId == optionA })
        mealPlanRepo.assignOptionToDay(slot.id, 2, optionA)
        assertEquals(3, mealPlanRepo.getOptionById(optionA)!!.occurrencesPerWeek)
        mealPlanRepo.assignOptionToDay(slot.id, 2, null)
        assertEquals(2, mealPlanRepo.getOptionById(optionA)!!.occurrencesPerWeek)
        assertEquals(2, mealPlanRepo.getOptionById(optionB)!!.occurrencesPerWeek)
        val schedules = db.mealPlanDao().getDaySchedulesForSlot(slot.id)
        assertEquals((1..7).toList(), schedules.map { it.dayOfWeek })
        assertEquals(listOf(optionA, optionA, optionB, optionB), schedules.mapNotNull { it.mealOptionId })
    }

    @Test
    fun saveOption_rejectsOptionFromDifferentMealSlot() = runTest {
        val riceId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "arroz" })
        val planId = mealPlanRepo.createPlan("Cardápio Validação")
        val slotA = mealPlanRepo.getSlotsForPlan(planId).first()
        val slotB = mealPlanRepo.addSlot(planId, MealType.LUNCH, "Almoço")
        val optionInA = mealPlanRepo.saveOption(
            null, slotA.id, "Opção A", 1, null, null, null, "",
            listOf(MealOptionItemDraft(riceId, 100.0, FoodUnit.GRAM, FoodPrepState.RAW))
        )

        try {
            mealPlanRepo.saveOption(
                optionInA, slotB, "Tentativa cruzada", 1, null, null, null, "",
                listOf(MealOptionItemDraft(riceId, 120.0, FoodUnit.GRAM, FoodPrepState.RAW))
            )
            fail("saveOption deveria rejeitar optionId pertencente a outro mealSlotId.")
        } catch (_: IllegalArgumentException) {
            // expected
        }
        assertEquals(slotA.id, mealPlanRepo.getOptionById(optionInA)!!.mealSlotId)
    }
}
