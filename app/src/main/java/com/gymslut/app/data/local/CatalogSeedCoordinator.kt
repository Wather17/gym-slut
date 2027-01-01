package com.gymslut.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordena o seed inicial/incremental do catálogo fora do pacote `di`, garantindo
 * execução transacional, serializada, com relançamento de [CancellationException] e retry seguro.
 */
class CatalogSeedCoordinator(
    private val prefs: SharedPreferences,
    private val databaseProvider: () -> GymSlutDatabase,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    constructor(
        context: Context,
        databaseProvider: () -> GymSlutDatabase,
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    ) : this(
        prefs = context.getSharedPreferences(SEED_PREFS_NAME, Context.MODE_PRIVATE),
        databaseProvider = databaseProvider,
        scope = scope
    )

    private val seedMutex = Mutex()

    @Volatile
    private var activeSeedJob: Job? = null

    fun triggerSeedIfNeeded() {
        val catalogDone = prefs.getInt(KEY_CATALOG_SEED_VERSION, 0) >= CatalogSeedData.SEED_VERSION
        val foodDone = prefs.getInt(KEY_FOOD_SEED_VERSION, 0) >= FoodSeedData.SEED_VERSION
        if (catalogDone && foodDone) return
        if (activeSeedJob?.isActive == true) return
        activeSeedJob = scope.launch {
            runCatching { ensureSeeded() }.onFailure { error ->
                if (error is CancellationException) throw error
            }
        }
    }

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            val appliedCatalogVersion = prefs.getInt(KEY_CATALOG_SEED_VERSION, 0)
            val appliedFoodVersion = prefs.getInt(KEY_FOOD_SEED_VERSION, 0)
            if (
                appliedCatalogVersion >= CatalogSeedData.SEED_VERSION &&
                appliedFoodVersion >= FoodSeedData.SEED_VERSION
            ) {
                return@withLock
            }
            withContext(Dispatchers.IO) {
                val database = databaseProvider()
                val txRunner = RoomDatabaseTransactionRunner(database)
                if (appliedCatalogVersion < CatalogSeedData.SEED_VERSION) {
                    CatalogSeedData.seedIfNeeded(
                        equipmentDao = database.equipmentDao(),
                        exerciseDao = database.exerciseDao(),
                        fromVersion = appliedCatalogVersion,
                        transactionRunner = txRunner,
                        planDao = database.planDao()
                    )
                    prefs.edit()
                        .putInt(KEY_CATALOG_SEED_VERSION, CatalogSeedData.SEED_VERSION)
                        .commit()
                }
                if (appliedFoodVersion < FoodSeedData.SEED_VERSION) {
                    FoodSeedData.seedIfNeeded(
                        foodDao = database.foodDao(),
                        fromVersion = appliedFoodVersion,
                        transactionRunner = txRunner
                    )
                    prefs.edit()
                        .putInt(KEY_FOOD_SEED_VERSION, FoodSeedData.SEED_VERSION)
                        .commit()
                }
            }
        }
    }

    companion object {
        const val SEED_PREFS_NAME = "gym_slut_seed_prefs"
        const val KEY_CATALOG_SEED_VERSION = "catalog_seed_version"
        const val KEY_FOOD_SEED_VERSION = "food_seed_version"
    }
}
