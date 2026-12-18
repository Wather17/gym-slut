package com.gymslut.app.debugtools

import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra aplicação atômica de presets mockados e resets seletivos/de fábrica na variante Debug.
 */
@Singleton
class DebugDataManager internal constructor(
    private val backupDao: BackupDao,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val datasetGenerator: DebugMockDatasetGenerator,
    private val simulatedWeightStore: DebugSimulatedWeightStore,
    private val simulatedWaistStore: DebugSimulatedWaistStore,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val debugCloudBackupClient: DebugCloudBackupClient? = null,
    private val r2CredentialsStore: R2CredentialsStore? = null,
    private val cloudBackupPreferencesStore: CloudBackupPreferencesStore? = null,
    private val cloudBackupScheduler: CloudBackupScheduler? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val reminderManager: ReminderManager? = null
) {

    @Inject
    constructor(
        backupDao: BackupDao,
        preferencesRepository: PreferencesRepository,
        currentDateProvider: CurrentDateProvider,
        restTimerSessionManager: RestTimerSessionManager,
        datasetGenerator: DebugMockDatasetGenerator,
        simulatedWeightStore: DebugSimulatedWeightStore,
        simulatedWaistStore: DebugSimulatedWaistStore,
        mediaStorage: CatalogMediaStorage,
        debugCloudBackupClient: DebugCloudBackupClient?,
        r2CredentialsStore: R2CredentialsStore?,
        cloudBackupPreferencesStore: CloudBackupPreferencesStore?,
        cloudBackupScheduler: CloudBackupScheduler?,
        reminderManager: ReminderManager
    ) : this(
        backupDao = backupDao,
        preferencesRepository = preferencesRepository,
        currentDateProvider = currentDateProvider,
        restTimerSessionManager = restTimerSessionManager,
        datasetGenerator = datasetGenerator,
        simulatedWeightStore = simulatedWeightStore,
        simulatedWaistStore = simulatedWaistStore,
        mediaStorage = mediaStorage,
        debugCloudBackupClient = debugCloudBackupClient,
        r2CredentialsStore = r2CredentialsStore,
        cloudBackupPreferencesStore = cloudBackupPreferencesStore,
        cloudBackupScheduler = cloudBackupScheduler,
        ioDispatcher = Dispatchers.IO,
        reminderManager = reminderManager
    )

    suspend fun applyPreset(preset: DebugMockPreset) {
        restTimerSessionManager.cancel()
        reminderManager?.clearAll()
        val snapshot = datasetGenerator.generate(
            preset = preset,
            referenceDate = currentDateProvider.today()
        )
        backupDao.replaceAllData(
            equipment = snapshot.equipment,
            exercises = snapshot.exercises,
            plans = snapshot.plans,
            templates = snapshot.templates,
            workoutExercises = snapshot.workoutExercises,
            weeklySchedule = snapshot.weeklySchedule,
            sessions = snapshot.sessions,
            sessionSets = snapshot.sessionSets,
            bodyWeights = snapshot.bodyWeights,
            waistMeasurements = snapshot.waistMeasurements
        )
        simulatedWeightStore.clear()
        simulatedWaistStore.clear()
        withContext(ioDispatcher) {
            mediaStorage.clearAllCustomMedia()
        }
    }

    suspend fun clearHistoryOnly() {
        restTimerSessionManager.cancel()
        backupDao.clearSessionsOnly()
    }

    suspend fun resetPreferences() {
        preferencesRepository.resetToDefaults()
    }

    suspend fun factoryReset() {
        cloudBackupScheduler?.cancelAll()
        withContext(ioDispatcher) {
            r2CredentialsStore?.clearConfig()
        }
        cloudBackupPreferencesStore?.resetToDefaults()
        applyPreset(DebugMockPreset.EMPTY_FRESH)
        preferencesRepository.resetToDefaults()
        debugCloudBackupClient?.clearFakeBucket()
    }

    suspend fun restoreDefaultFoods(): Int = withContext(ioDispatcher) {
        val existing = backupDao.getAllFoodItems()
        val existingKeys = existing.map { it.stableKey }.toSet()
        val existingPairs = existing.map {
            it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
        }.toSet()
        val missing = FoodSeedData.defaultFoods.filter { food ->
            val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
            food.stableKey !in existingKeys && pair !in existingPairs
        }
        if (missing.isNotEmpty()) {
            backupDao.insertFoodItems(missing)
        }
        missing.size
    }

    suspend fun addTestFoodVariants(): Int = withContext(ioDispatcher) {
        val existing = backupDao.getAllFoodItems()
        val existingKeys = existing.map { it.stableKey }.toSet()
        val existingPairs = existing.map {
            it.name.normalizePtBrUniqueKey() to it.variant.normalizePtBrUniqueKey()
        }.toSet()
        val candidates = listOf(
            FoodItemEntity(
                stableKey = "arroz_vermelho_debug",
                name = "Arroz",
                variant = "Vermelho",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 360.0,
                proteinGrams = 7.3,
                carbsGrams = 77.5,
                fatGrams = 1.9,
                preparedPerRawFactor = 2.6,
                notes = "Variante de teste Debug"
            ),
            FoodItemEntity(
                stableKey = "arroz_negro_debug",
                name = "Arroz",
                variant = "Negro",
                category = FoodCategory.CARB,
                referenceQuantity = 100.0,
                referenceUnit = FoodUnit.GRAM,
                referencePrepState = FoodPrepState.RAW,
                kcal = 355.0,
                proteinGrams = 7.0,
                carbsGrams = 78.0,
                fatGrams = 0.4,
                preparedPerRawFactor = 2.5,
                notes = "Variante de teste Debug"
            )
        ).filter { food ->
            val pair = food.name.normalizePtBrUniqueKey() to food.variant.normalizePtBrUniqueKey()
            food.stableKey !in existingKeys && pair !in existingPairs
        }
        if (candidates.isNotEmpty()) {
            backupDao.insertFoodItems(candidates)
        }
        candidates.size
    }

    suspend fun loadDemoMealPlan(): Long = withContext(ioDispatcher) {
        restoreDefaultFoods()
        val foods = backupDao.getAllFoodItems().associateBy { it.stableKey }
        fun foodId(key: String): Long = foods.getValue(key).id

        val existingPlans = backupDao.getAllMealPlans()
        val clearedPlans = existingPlans.map { it.copy(isActive = false) }
        if (clearedPlans.isNotEmpty()) {
            backupDao.insertMealPlans(clearedPlans)
        }

        val nextPlanId = (existingPlans.maxOfOrNull { it.id } ?: 0L) + 1L
        val existingSlots = backupDao.getAllMealSlots()
        var nextSlotId = (existingSlots.maxOfOrNull { it.id } ?: 0L) + 1L
        val existingOptions = backupDao.getAllMealOptions()
        var nextOptId = (existingOptions.maxOfOrNull { it.id } ?: 0L) + 1L
        val existingItems = backupDao.getAllMealOptionItems()
        var nextItemId = (existingItems.maxOfOrNull { it.id } ?: 0L) + 1L

        val plan = MealPlanEntity(
            id = nextPlanId,
            name = "Plano Alimentar Demo",
            isActive = true,
            notes = "Combinações baseadas no catálogo alimentar base (Buriti, Açaí e Coca-Cola sem frequência).",
            targetKcal = 2_300.0,
            targetProteinGrams = 165.0,
            targetCarbsGrams = 260.0,
            targetFatGrams = 70.0
        )
        backupDao.insertMetabolicProfile(
            MetabolicProfileEntity(
                biologicalSex = BiologicalSex.MALE,
                ageYears = 30,
                heightCm = 175,
                activityLevel = ActivityLevel.MODERATE,
                goal = NutritionGoal.MAINTENANCE,
                updatedAtEpochMs = currentDateProvider.today().toEpochDay() * 86_400_000L
            )
        )

        val slots = mutableListOf<MealSlotEntity>()
        val options = mutableListOf<MealOptionEntity>()
        val items = mutableListOf<MealOptionItemEntity>()

        fun addSlot(type: MealType, label: String): Long {
            val id = nextSlotId++
            slots += MealSlotEntity(id = id, mealPlanId = nextPlanId, mealType = type, label = label, orderIndex = slots.size)
            return id
        }

        fun addOption(
            slotId: Long,
            name: String,
            orderIndex: Int,
            occ: Int,
            prepMin: Int? = null,
            practicality: MealPracticality? = null,
            yieldServings: Double? = null,
            ingredients: List<Triple<String, Double, Pair<FoodUnit, FoodPrepState>>>
        ) {
            val optId = nextOptId++
            options += MealOptionEntity(
                id = optId,
                mealSlotId = slotId,
                name = name,
                orderIndex = orderIndex,
                occurrencesPerWeek = occ,
                prepTimeMinutes = prepMin,
                practicalityLevel = practicality,
                yieldServings = yieldServings
            )
            ingredients.forEachIndexed { idx, (key, qty, unitPrep) ->
                items += MealOptionItemEntity(
                    id = nextItemId++,
                    mealOptionId = optId,
                    foodItemId = foodId(key),
                    orderIndex = idx,
                    quantity = qty,
                    unit = unitPrep.first,
                    prepState = unitPrep.second
                )
            }
        }

        val breakfastId = addSlot(MealType.BREAKFAST, "Café da manhã")
        addOption(breakfastId, "Opção A (Pão + Ovo + Maçã)", 0, 3, 10, MealPracticality.QUICK, null, listOf(
            Triple("pao_frances", 2.0, FoodUnit.UNIT to FoodPrepState.PREPARED),
            Triple("ovo", 2.0, FoodUnit.UNIT to FoodPrepState.RAW),
            Triple("maca", 1.0, FoodUnit.UNIT to FoodPrepState.RAW)
        ))
        addOption(breakfastId, "Opção B (Tapioca + Ovo + Mamão)", 1, 2, 12, MealPracticality.QUICK, null, listOf(
            Triple("tapioca", 70.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("ovo", 2.0, FoodUnit.UNIT to FoodPrepState.RAW),
            Triple("mamao", 150.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))
        addOption(breakfastId, "Opção C (Aveia + Leite em pó + Banana + Ovo)", 2, 2, 10, MealPracticality.QUICK, null, listOf(
            Triple("aveia", 50.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("leite_em_po", 30.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("banana", 1.0, FoodUnit.UNIT to FoodPrepState.RAW),
            Triple("ovo", 2.0, FoodUnit.UNIT to FoodPrepState.RAW)
        ))

        val lunchId = addSlot(MealType.LUNCH, "Almoço")
        addOption(lunchId, "Opção A (Arroz + Frango + Couve)", 0, 2, 30, MealPracticality.MODERATE, 2.0, listOf(
            Triple("arroz", 250.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("frango", 150.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("couve", 80.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))
        addOption(lunchId, "Opção B (Batata + Carne bovina + Cenoura)", 1, 3, 40, MealPracticality.MODERATE, 2.0, listOf(
            Triple("batata", 200.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("carne_bovina", 150.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("cenoura", 80.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))
        addOption(lunchId, "Opção C (Macarrão + Sardinha + Salada)", 2, 0, 25, MealPracticality.QUICK, null, listOf(
            Triple("macarrao", 240.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("sardinha", 120.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("repolho", 50.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("tomate", 60.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("alface", 40.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))

        val snackId = addSlot(MealType.SNACK, "Lanche")
        addOption(snackId, "Banana com Aveia", 0, 5, 5, MealPracticality.QUICK, null, listOf(
            Triple("banana", 1.0, FoodUnit.UNIT to FoodPrepState.RAW),
            Triple("aveia", 30.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))

        val shiftSnackId = addSlot(MealType.SNACK, "Lanche de plantão")
        addOption(shiftSnackId, "Sanduíche + Café", 0, 2, 10, MealPracticality.QUICK, null, listOf(
            Triple("pao_de_forma", 2.0, FoodUnit.UNIT to FoodPrepState.PREPARED),
            Triple("ovo", 2.0, FoodUnit.UNIT to FoodPrepState.RAW),
            Triple("cafe", 150.0, FoodUnit.MILLILITER to FoodPrepState.PREPARED)
        ))

        val dinnerId = addSlot(MealType.DINNER, "Jantar")
        addOption(dinnerId, "Arroz + Frango + Salada", 0, 7, 25, MealPracticality.MODERATE, null, listOf(
            Triple("arroz", 200.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("frango", 150.0, FoodUnit.GRAM to FoodPrepState.PREPARED),
            Triple("tomate", 80.0, FoodUnit.GRAM to FoodPrepState.RAW),
            Triple("alface", 40.0, FoodUnit.GRAM to FoodPrepState.RAW)
        ))

        backupDao.insertMealPlans(listOf(plan))
        backupDao.insertMealSlots(slots)
        backupDao.insertMealOptions(options)
        backupDao.insertMealOptionItems(items)
        val schedules = mutableListOf<MealDayScheduleEntity>()
        slots.forEach { slot ->
            var day = 1
            options.filter { it.mealSlotId == slot.id }.forEach { option ->
                repeat(option.occurrencesPerWeek.coerceIn(0, 7).coerceAtMost(8 - day)) {
                    schedules += MealDayScheduleEntity(
                        mealPlanId = nextPlanId,
                        mealSlotId = slot.id,
                        dayOfWeek = day++,
                        mealOptionId = option.id
                    )
                }
            }
            while (day <= 7) {
                schedules += MealDayScheduleEntity(
                    mealPlanId = nextPlanId,
                    mealSlotId = slot.id,
                    dayOfWeek = day++,
                    mealOptionId = null
                )
            }
        }
        backupDao.insertMealDaySchedules(schedules)
        val scheduleBySlotAndDay = schedules.associateBy { it.mealSlotId to it.dayOfWeek }
        val previousCheckIns = backupDao.getAllMealCheckIns()
        var nextCheckInId = (previousCheckIns.maxOfOrNull { it.id } ?: 0L) + 1L
        val today = currentDateProvider.today()
        val zoneId = java.time.ZoneId.systemDefault()
        val demoCheckIns = buildList {
            for (offset in 13 downTo 0) {
                val date = today.minusDays(offset.toLong())
                slots.forEach { slot ->
                    val scheduledOptionId = scheduleBySlotAndDay[slot.id to date.dayOfWeek.value]
                        ?.mealOptionId ?: return@forEach
                    val alternativeId = options.firstOrNull {
                        it.mealSlotId == slot.id && it.id != scheduledOptionId
                    }?.id
                    val pattern = (offset + slot.orderIndex) % 6
                    val status = when {
                        pattern == 0 -> MealCheckInStatus.OFF_PLAN
                        pattern == 1 && alternativeId != null -> MealCheckInStatus.SWAPPED_OPTION
                        else -> MealCheckInStatus.FOLLOWED_PLAN
                    }
                    val followedOptionId = when (status) {
                        MealCheckInStatus.FOLLOWED_PLAN -> scheduledOptionId
                        MealCheckInStatus.SWAPPED_OPTION -> alternativeId
                        MealCheckInStatus.OFF_PLAN -> null
                    }
                    add(
                        MealCheckInEntity(
                            id = nextCheckInId++,
                            dateEpochDay = date.toEpochDay(),
                            mealPlanId = nextPlanId,
                            mealSlotId = slot.id,
                            status = status,
                            followedOptionId = followedOptionId,
                            updatedAtEpochMs = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
                        )
                    )
                }
            }
        }
        if (demoCheckIns.isNotEmpty()) backupDao.insertMealCheckIns(demoCheckIns)
        nextPlanId
    }

    suspend fun populateSampleFoodPrices(): Int = withContext(ioDispatcher) {
        restoreDefaultFoods()
        val foods = backupDao.getAllFoodItems().associateBy { it.stableKey }
        val now = System.currentTimeMillis()
        // Preços em BRL para itens do plano demo, deixando propositalmente Batata e Maçã sem preço
        val specs = listOf(
            Triple("ovo", 2400L, 30.0 to FoodUnit.UNIT),
            Triple("arroz", 750L, 1000.0 to FoodUnit.GRAM),
            Triple("frango", 2200L, 1000.0 to FoodUnit.GRAM),
            Triple("carne_bovina", 3800L, 1000.0 to FoodUnit.GRAM),
            Triple("tapioca", 950L, 500.0 to FoodUnit.GRAM),
            Triple("aveia", 890L, 500.0 to FoodUnit.GRAM),
            Triple("leite_em_po", 1790L, 400.0 to FoodUnit.GRAM),
            Triple("banana", 790L, 1000.0 to FoodUnit.GRAM),
            Triple("couve", 450L, 250.0 to FoodUnit.GRAM),
            Triple("cenoura", 590L, 1000.0 to FoodUnit.GRAM)
        )
        val prices = specs.mapNotNull { (key, cents, qtyUnit) ->
            foods[key]?.let { food ->
                FoodPriceEntity(
                    foodItemId = food.id,
                    priceCents = cents,
                    packageQuantity = qtyUnit.first,
                    packageUnit = qtyUnit.second,
                    packagePrepState = FoodPrepState.RAW,
                    updatedAtEpochMs = now
                )
            }
        }
        if (prices.isNotEmpty()) {
            backupDao.insertFoodPrices(prices)
        }
        prices.size
    }
}
