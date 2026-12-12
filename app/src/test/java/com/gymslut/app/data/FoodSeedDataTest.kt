package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.data.local.CatalogSeedCoordinator
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.FoodCategory
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FoodSeedDataTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var txRunner: DatabaseTransactionRunner

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        txRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T =
                db.withTransaction { block() }
        }
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun defaultFoods_contains24ItemsAcross7CategoriesWithUniqueKeys() {
        val defaults = FoodSeedData.defaultFoods
        assertEquals(24, defaults.size)
        assertEquals(24, defaults.map { it.stableKey }.distinct().size)
        val categories = defaults.map { it.category }.toSet()
        assertEquals(
            setOf(
                FoodCategory.PROTEIN,
                FoodCategory.CARB,
                FoodCategory.FRUIT,
                FoodCategory.VEGETABLE,
                FoodCategory.DAIRY,
                FoodCategory.REGIONAL,
                FoodCategory.BEVERAGE
            ),
            categories
        )
    }

    @Test
    fun seedCoordinator_seedsIndependentlyAndPreservesUserDeletionsAndEdits() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_food_seed_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val coordinator = CatalogSeedCoordinator(prefs = prefs, databaseProvider = { db })
        coordinator.ensureSeeded()

        val firstLoad = db.foodDao().getAll()
        assertEquals(24, firstLoad.size)
        assertTrue(prefs.getInt(CatalogSeedCoordinator.KEY_FOOD_SEED_VERSION, 0) >= FoodSeedData.SEED_VERSION)

        // Simula edição e remoção pelo usuário
        val rice = firstLoad.first { it.stableKey == "arroz" }
        db.foodDao().update(rice.copy(kcal = 365.0))
        val soda = firstLoad.first { it.stableKey == "coca_cola" }
        db.foodDao().deleteById(soda.id)

        // Reexecução não recria item deletado nem sobrescreve edição
        coordinator.ensureSeeded()
        val afterSecondRun = db.foodDao().getAll()
        assertEquals(23, afterSecondRun.size)
        assertEquals(365.0, afterSecondRun.first { it.stableKey == "arroz" }.kcal, 0.001)

        // restoreDefaults reinsere apenas os ausentes (1 item) mantendo edição
        val restored = FoodSeedData.restoreDefaults(db.foodDao(), txRunner)
        assertEquals(1, restored)
        assertEquals(24, db.foodDao().countAll())
        assertEquals(365.0, db.foodDao().getByStableKey("arroz")!!.kcal, 0.001)
    }
}
