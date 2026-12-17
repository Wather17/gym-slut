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
import com.gymslut.app.data.repository.RoomFoodPriceRepository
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
class FoodPriceRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var repo: RoomFoodPriceRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = RoomFoodPriceRepository(
            foodPriceDao = db.foodPriceDao(),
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
    fun upsertUpdateAndRemovePrice_workAndRejectInvalidInputs() = runTest {
        val eggId = db.foodDao().insert(FoodSeedData.defaultFoods.first { it.stableKey == "ovo" })

        repo.upsertPrice(eggId, 2400L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW, updatedAtEpochMs = 1_000L)
        assertEquals(2400L, repo.getPriceForFood(eggId)!!.priceCents)

        repo.upsertPrice(eggId, 2700L, 30.0, FoodUnit.UNIT, FoodPrepState.RAW, updatedAtEpochMs = 2_000L)
        assertEquals(1, repo.observeAllPrices().first().size)
        assertEquals(2700L, repo.getPriceForFood(eggId)!!.priceCents)

        repo.removePrice(eggId)
        assertNull(repo.getPriceForFood(eggId))

        assertTrue(runCatching {
            repo.upsertPrice(eggId, -100L, 30.0, FoodUnit.UNIT)
        }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching {
            repo.upsertPrice(eggId, 100L, 0.0, FoodUnit.UNIT)
        }.exceptionOrNull() is IllegalArgumentException)
    }
}
