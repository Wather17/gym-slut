package com.gymslut.app.feature.meals

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomFoodRepository
import com.gymslut.app.data.repository.RoomHealthMetricRepository
import com.gymslut.app.data.repository.RoomMealPlanRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import java.time.LocalDate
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MealTodaySummaryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 18)
    private lateinit var database: GymSlutDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            GymSlutDatabase::class.java
        )
            .setQueryExecutor(Executor { it.run() })
            .setTransactionExecutor(Executor { it.run() })
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun checkInsUpdateRealizedNutritionAndTogglingRemovesTheRecord() = runTest(dispatcher) {
        val transactions = RoomDatabaseTransactionRunner(database)
        val mealRepository = RoomMealPlanRepository(database.mealPlanDao(), database.foodDao(), transactions)
        val foodRepository = RoomFoodRepository(database.foodDao(), transactions)
        val planId = database.mealPlanDao().insertPlan(
            MealPlanEntity(name = "Plano", isActive = true, targetKcal = 2_100.0)
        )
        val slotId = database.mealPlanDao().insertSlot(
            MealSlotEntity(
                mealPlanId = planId,
                mealType = MealType.BREAKFAST,
                label = "Café da manhã",
                orderIndex = 0
            )
        )
        val scheduledId = database.mealPlanDao().insertOption(
            MealOptionEntity(mealSlotId = slotId, name = "Programada", orderIndex = 0)
        )
        val alternativeId = database.mealPlanDao().insertOption(
            MealOptionEntity(mealSlotId = slotId, name = "Alternativa", orderIndex = 1)
        )
        val foodId = database.foodDao().insert(
            FoodItemEntity(
                stableKey = "food-test",
                name = "Alimento",
                variant = "",
                category = FoodCategory.PROTEIN,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 100.0,
                proteinGrams = 20.0,
                carbsGrams = 0.0,
                fatGrams = 2.0,
                notes = ""
            )
        )
        database.mealPlanDao().insertOptionItems(
            listOf(
                MealOptionItemEntity(
                    mealOptionId = scheduledId,
                    foodItemId = foodId,
                    orderIndex = 0,
                    quantity = 100.0,
                    unit = FoodUnit.GRAM,
                    prepState = FoodPrepState.RAW
                ),
                MealOptionItemEntity(
                    mealOptionId = alternativeId,
                    foodItemId = foodId,
                    orderIndex = 0,
                    quantity = 200.0,
                    unit = FoodUnit.GRAM,
                    prepState = FoodPrepState.RAW
                )
            )
        )
        database.mealPlanDao().upsertDaySchedule(
            MealDayScheduleEntity(
                mealPlanId = planId,
                mealSlotId = slotId,
                dayOfWeek = today.dayOfWeek.value,
                mealOptionId = scheduledId
            )
        )
        val viewModel = MealTodaySummaryViewModel(
            mealPlanRepository = mealRepository,
            foodRepository = foodRepository,
            bodyWeightRepository = RoomBodyWeightRepository(database.bodyWeightDao()),
            waistMeasurementRepository = RoomWaistMeasurementRepository(database.waistMeasurementDao()),
            currentDateProvider = CurrentDateProvider { today },
            healthMetricRepository = RoomHealthMetricRepository(database.healthMetricDao())
        )
        val collection = backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        val entry = viewModel.uiState.value.entries.single()

        viewModel.selectStatus(entry, MealCheckInStatus.FOLLOWED_PLAN)
        advanceUntilIdle()
        assertEquals(100.0, viewModel.uiState.value.actualNutrition?.kcal)
        assertEquals(MealCheckInStatus.FOLLOWED_PLAN, viewModel.uiState.value.entries.single().status)
        assertEquals(1, database.backupDao().getAllMealCheckIns().size)

        viewModel.selectStatus(viewModel.uiState.value.entries.single(), MealCheckInStatus.FOLLOWED_PLAN)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.actualNutrition)
        assertEquals(0, database.backupDao().getAllMealCheckIns().size)

        viewModel.selectStatus(viewModel.uiState.value.entries.single(), MealCheckInStatus.FOLLOWED_PLAN)
        advanceUntilIdle()
        val followedEntry = viewModel.uiState.value.entries.single()
        assertEquals(100.0, viewModel.uiState.value.actualNutrition?.kcal)
        viewModel.selectStatus(followedEntry, MealCheckInStatus.SWAPPED_OPTION, alternativeId)
        advanceUntilIdle()
        assertEquals(200.0, viewModel.uiState.value.actualNutrition?.kcal)
        assertEquals(alternativeId, viewModel.uiState.value.entries.single().followedOptionId)

        viewModel.selectStatus(viewModel.uiState.value.entries.single(), MealCheckInStatus.SWAPPED_OPTION, alternativeId)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.actualNutrition)
        assertEquals(0, database.backupDao().getAllMealCheckIns().size)
        collection.cancel()
    }
}
