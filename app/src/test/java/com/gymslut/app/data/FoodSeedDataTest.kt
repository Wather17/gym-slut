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
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun defaultFoods_contains150UniqueItemsAcrossAllCategoriesWithCoherentNutrition() {
        val defaults = FoodSeedData.defaultFoods
        assertEquals(150, defaults.size)
        assertEquals(150, defaults.map { it.stableKey }.distinct().size)
        assertEquals(
            150,
            defaults.map { it.name.normalizeForTest() to it.variant.normalizeForTest() }.distinct().size
        )
        val categories = defaults.map { it.category }.toSet()
        assertEquals(FoodCategory.entries.toSet(), categories)
        defaults.forEach { food ->
            assertTrue("${food.stableKey} needs positive reference quantity", food.referenceQuantity > 0.0)
            assertTrue("${food.stableKey} has negative kcal", food.kcal >= 0.0)
            assertTrue("${food.stableKey} has negative protein", food.proteinGrams >= 0.0)
            assertTrue("${food.stableKey} has negative carbs", food.carbsGrams >= 0.0)
            assertTrue("${food.stableKey} has negative fat", food.fatGrams >= 0.0)
            listOf(food.gramsPerUnit, food.gramsPerMl, food.preparedPerRawFactor)
                .filterNotNull()
                .forEach { assertTrue("${food.stableKey} has nonpositive conversion factor", it > 0.0) }
            val calculatedKcal =
                4.0 * food.proteinGrams + 4.0 * food.carbsGrams + 9.0 * food.fatGrams
            assertTrue(
                "${food.stableKey} kcal ${food.kcal} differs from 4P+4C+9G $calculatedKcal",
                kotlin.math.abs(food.kcal - calculatedKcal) <= 15.0
            )
        }
        assertEquals(2, FoodSeedData.SEED_VERSION)
        assertEquals(24, FoodSeedData.seedEntries.count { it.introducedInVersion == 1 })
        assertEquals(126, FoodSeedData.seedEntries.count { it.introducedInVersion == 2 })
        val originalKeys = setOf(
            "carne_bovina", "ovo", "frango", "sardinha", "pao_frances", "pao_de_forma",
            "arroz", "macarrao", "aveia", "tapioca", "batata", "maca", "banana", "mamao",
            "repolho", "tomate", "alface", "cenoura", "couve", "leite_em_po", "buriti",
            "acai", "cafe", "coca_cola"
        )
        assertEquals(originalKeys, FoodSeedData.seedEntries.filter {
            it.introducedInVersion == 1
        }.map { it.entity.stableKey }.toSet())
    }

    @Test
    fun seedCoordinator_seedsIndependentlyAndPreservesUserDeletionsAndEdits() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_food_seed_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val coordinator = CatalogSeedCoordinator(prefs = prefs, databaseProvider = { db })
        coordinator.ensureSeeded()

        val firstLoad = db.foodDao().getAll()
        assertEquals(150, firstLoad.size)
        assertTrue(prefs.getInt(CatalogSeedCoordinator.KEY_FOOD_SEED_VERSION, 0) >= FoodSeedData.SEED_VERSION)

        // Simula edição e remoção pelo usuário
        val rice = firstLoad.first { it.stableKey == "arroz" }
        db.foodDao().update(rice.copy(kcal = 365.0))
        val soda = firstLoad.first { it.stableKey == "coca_cola" }
        db.foodDao().deleteById(soda.id)

        // Reexecução não recria item deletado nem sobrescreve edição
        coordinator.ensureSeeded()
        val afterSecondRun = db.foodDao().getAll()
        assertEquals(149, afterSecondRun.size)
        assertEquals(365.0, afterSecondRun.first { it.stableKey == "arroz" }.kcal, 0.001)

        // restoreDefaults reinsere apenas os ausentes (1 item) mantendo edição
        val restored = FoodSeedData.restoreDefaults(db.foodDao(), txRunner)
        assertEquals(1, restored)
        assertEquals(150, db.foodDao().countAll())
        assertEquals(365.0, db.foodDao().getByStableKey("arroz")!!.kcal, 0.001)
    }

    @Test
    fun upgradingVersionOneAddsOnlyNewFoodsAndPreservesEditsDeletionsAndNameCollisions() = runTest {
        val dao = db.foodDao()
        FoodSeedData.seedEntries.filter { it.introducedInVersion == 1 }
            .forEach { dao.insert(it.entity) }
        val rice = dao.getByStableKey("arroz")!!
        dao.update(rice.copy(kcal = 365.0))
        dao.deleteById(dao.getByStableKey("coca_cola")!!.id)
        dao.insert(
            FoodItemEntity(
                stableKey = "custom_whey",
                name = "Whey protein",
                variant = "Concentrado",
                category = FoodCategory.PROTEIN,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 400.0,
                proteinGrams = 70.0,
                carbsGrams = 20.0,
                fatGrams = 5.0
            )
        )

        FoodSeedData.seedIfNeeded(dao, fromVersion = 1, transactionRunner = txRunner)

        assertEquals(149, dao.countAll())
        assertEquals(365.0, dao.getByStableKey("arroz")!!.kcal, 0.001)
        assertEquals(null, dao.getByStableKey("coca_cola"))
        assertNotNull(dao.getByStableKey("custom_whey"))
        assertEquals(1, dao.getAll().count {
            it.name.normalizeForTest() == "whey protein" &&
                it.variant.normalizeForTest() == "concentrado"
        })
        assertFalse(dao.getAll().any { it.stableKey == "coca_cola" })
    }
}

private fun String.normalizeForTest(): String =
    java.text.Normalizer.normalize(this.trim(), java.text.Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase()
