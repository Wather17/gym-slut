package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.repository.RoomFoodRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FoodRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var repo: RoomFoodRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomFoodRepository(
            foodDao = db.foodDao(),
            transactionRunner = object : DatabaseTransactionRunner {
                override suspend fun <T> runInTransaction(block: suspend () -> T): T =
                    db.withTransaction { block() }
            }
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun createUpdateDelete_allowsVariantsRejectsDuplicatesAndPreservesStableKey() = runTest {
        val id1 = repo.createFood(
            name = "Arroz",
            variant = "Parboilizado",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 355.0,
            proteinGrams = 7.0,
            carbsGrams = 78.0,
            fatGrams = 0.4,
            preparedPerRawFactor = 2.5
        )
        val id2 = repo.createFood(
            name = "Arroz",
            variant = "Integral",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 360.0,
            proteinGrams = 7.3,
            carbsGrams = 77.5,
            fatGrams = 1.9,
            preparedPerRawFactor = 2.6
        )

        assertEquals(2, repo.observeAllFoods().first().size)
        val first = repo.getFoodById(id1)!!
        val originalStableKey = first.stableKey

        // Duplicar mesmo par (nome, variante) com caixa/espaços diferentes falha
        assertTrue(runCatching {
            repo.createFood(
                name = "  arroz  ",
                variant = "parboilizado",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 350.0,
                proteinGrams = 7.0,
                carbsGrams = 77.0,
                fatGrams = 0.5
            )
        }.exceptionOrNull() is DuplicateResourceException)

        // Atualizar preserva stableKey
        repo.updateFood(first.copy(name = "Arroz Branco", kcal = 358.0))
        val updated = repo.getFoodById(id1)!!
        assertEquals(originalStableKey, updated.stableKey)
        assertEquals("Arroz Branco", updated.name)

        // Excluir remove item
        repo.deleteFood(id2)
        assertNull(repo.getFoodById(id2))
    }

    @Test
    fun createFood_rejectsInvalidFields() = runTest {
        assertTrue(runCatching {
            repo.createFood(
                name = "   ",
                category = FoodCategory.OTHER,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 10.0,
                proteinGrams = 1.0,
                carbsGrams = 1.0,
                fatGrams = 1.0
            )
        }.exceptionOrNull() is IllegalArgumentException)

        assertTrue(runCatching {
            repo.createFood(
                name = "Forma incompleta",
                category = FoodCategory.OTHER,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 10.0,
                proteinGrams = 1.0,
                carbsGrams = 1.0,
                fatGrams = 1.0,
                purchaseUnit = FoodUnit.GRAM
            )
        }.exceptionOrNull() is IllegalArgumentException)

        assertTrue(runCatching {
            repo.createFood(
                name = "Item",
                category = FoodCategory.OTHER,
                referenceQuantity = 0.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 10.0,
                proteinGrams = 1.0,
                carbsGrams = 1.0,
                fatGrams = 1.0
            )
        }.exceptionOrNull() is IllegalArgumentException)

        assertTrue(runCatching {
            repo.createFood(
                name = "Item",
                category = FoodCategory.OTHER,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = -1.0,
                proteinGrams = 1.0,
                carbsGrams = 1.0,
                fatGrams = 1.0
            )
        }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun createFood_normalizesPtBrAccentsInStableKey() = runTest {
        val feijaoId = repo.createFood(
            name = "Feijão Carioca",
            category = FoodCategory.CARB,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.PREPARED,
            kcal = 76.0,
            proteinGrams = 4.8,
            carbsGrams = 13.6,
            fatGrams = 0.5
        )
        val acaiId = repo.createFood(
            name = "Açaí",
            category = FoodCategory.OTHER,
            referenceQuantity = 100.0,
            referenceUnit = FoodUnit.GRAM,
            referencePrepState = FoodPrepState.RAW,
            kcal = 58.0,
            proteinGrams = 0.8,
            carbsGrams = 6.2,
            fatGrams = 3.9
        )
        assertEquals("feijao_carioca", repo.getFoodById(feijaoId)!!.stableKey)
        assertEquals("acai", repo.getFoodById(acaiId)!!.stableKey)
    }
}
