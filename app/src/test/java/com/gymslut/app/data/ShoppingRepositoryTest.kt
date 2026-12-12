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
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.repository.RoomShoppingRepository
import kotlinx.coroutines.flow.first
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
class ShoppingRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var repo: RoomShoppingRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomShoppingRepository(
            shoppingDao = db.shoppingDao(),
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
    fun preferencesManualItemsAndNewShoppingTrip_preserveClassifications() = runTest {
        val acaiId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "acai" })

        repo.setFoodPriority(acaiId, ShoppingPriority.OPTIONAL)
        val manualId = repo.addManualItem(acaiId, 500.0, FoodUnit.GRAM, FoodPrepState.PREPARED)
        repo.toggleManualItemChecked(manualId, true)
        repo.setEntryChecked("food_1", true)

        assertEquals(ShoppingPriority.OPTIONAL, repo.observePreferences().first().first().priority)
        assertTrue(repo.observeManualItems().first().first().checked)
        assertEquals(1, repo.observeCheckedStates().first().size)

        // Nova compra limpa checks mas preserva preferências e manuais
        repo.startNewShoppingTrip()
        assertTrue(repo.observeCheckedStates().first().isEmpty())
        assertFalse(repo.observeManualItems().first().first().checked)
        assertEquals(ShoppingPriority.OPTIONAL, repo.observePreferences().first().first().priority)

        repo.removeManualItem(manualId)
        assertTrue(repo.observeManualItems().first().isEmpty())
    }
}
