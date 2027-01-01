package com.gymslut.app.debugtools

import com.gymslut.app.core.academy.AcademyCardGenerator
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.academy.fsrs.FsrsCardSnapshot
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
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
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class DebugAcademyDatasetResult(
    val totalCards: Int,
    val activeCards: Int,
    val archivedCards: Int,
    val newCards: Int,
    val dueCards: Int,
    val learnedCards: Int,
    val relearningCards: Int,
    val reviewLogsCount: Int
)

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
    private val reminderManager: ReminderManager? = null,
    private val currentTimeProvider: CurrentTimeProvider = object : CurrentTimeProvider {
        override fun nowInstant(): java.time.Instant =
            currentDateProvider.today().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()
    },
    private val healthSyncManager: HealthSyncManager? = null,
    private val healthOverrideStore: DebugHealthOverrideStore? = null,
    private val dateOverrideStore: DebugDateOverrideStore? = null,
    private val timerOverrideStore: DebugTimerOverrideStore? = null,
    private val cloudBackupOverrideStore: DebugCloudBackupOverrideStore? = null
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
        reminderManager: ReminderManager,
        currentTimeProvider: CurrentTimeProvider,
        healthSyncManager: HealthSyncManager,
        healthOverrideStore: DebugHealthOverrideStore?,
        dateOverrideStore: DebugDateOverrideStore,
        timerOverrideStore: DebugTimerOverrideStore,
        cloudBackupOverrideStore: DebugCloudBackupOverrideStore?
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
        reminderManager = reminderManager,
        currentTimeProvider = currentTimeProvider,
        healthSyncManager = healthSyncManager,
        healthOverrideStore = healthOverrideStore,
        dateOverrideStore = dateOverrideStore,
        timerOverrideStore = timerOverrideStore,
        cloudBackupOverrideStore = cloudBackupOverrideStore
    )

    suspend fun applyPreset(preset: DebugMockPreset, clearTelemetry: Boolean = false) {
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
            waistMeasurements = snapshot.waistMeasurements,
            foodItems = snapshot.foodItems,
            mealPlans = snapshot.mealPlans,
            mealSlots = snapshot.mealSlots,
            mealOptions = snapshot.mealOptions,
            mealOptionItems = snapshot.mealOptionItems,
            foodPrices = snapshot.foodPrices,
            foodShoppingPreferences = snapshot.foodShoppingPreferences,
            shoppingManualItems = snapshot.shoppingManualItems,
            shoppingCheckedStates = snapshot.shoppingCheckedStates,
            mealDaySchedules = snapshot.mealDaySchedules,
            mealCheckIns = snapshot.mealCheckIns,
            reminders = snapshot.reminders,
            metabolicProfile = snapshot.metabolicProfile,
            academyCards = snapshot.academyCards,
            academyReviewLogs = snapshot.academyReviewLogs,
            usageEvents = if (clearTelemetry) emptyList() else null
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

    suspend fun clearTelemetryOnly() {
        backupDao.clearUsageEvents()
    }

    suspend fun seedTelemetrySixMonths(): Int {
        val now = currentTimeProvider.nowInstant()
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        val generated = mutableListOf<com.gymslut.app.data.local.entity.UsageEventEntity>()

        fun addEvent(eventType: com.gymslut.app.core.telemetry.UsageEventType, daysAgo: Long, hour: Int) {
            val epochMs = today.minusDays(daysAgo).atTime(hour, 15).atZone(zone).toInstant().toEpochMilli()
            generated += com.gymslut.app.data.local.entity.UsageEventEntity(
                eventType = eventType.storageKey,
                occurredAtEpochMs = epochMs
            )
        }

        for (daysAgo in 0L..179L) {
            // Frequent foreground sessions (~5 days/week)
            if (daysAgo % 7L != 6L && daysAgo % 7L != 3L) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.APP_FOREGROUND_OPENED, daysAgo, 8)
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.SCREEN_TODAY_OPENED, daysAgo, 8)
            }
            // Frequent workouts (~4 days/week)
            if (daysAgo % 7L in listOf(0L, 1L, 3L, 5L)) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.SCREEN_ACTIVE_WORKOUT_OPENED, daysAgo, 18)
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.WORKOUT_FINISHED, daysAgo, 19)
            }
            // Occasional meals & hydration
            if (daysAgo % 3L == 0L) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.SCREEN_MEALS_OPENED, daysAgo, 12)
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.HYDRATION_QUICK_ADDED, daysAgo, 14)
            }
            // Declining feature (used often >90d ago, rarely recently)
            if (daysAgo > 90L && daysAgo % 4L == 0L) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.SCREEN_ACADEMY_OPENED, daysAgo, 20)
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.ACADEMY_REVIEW_SUBMITTED, daysAgo, 20)
            }
            // Occasional shopping every 2 weeks
            if (daysAgo % 14L == 0L) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.SCREEN_MEAL_SHOPPING_OPENED, daysAgo, 10)
            }
            // Rare R2 backup monthly
            if (daysAgo % 30L == 5L) {
                addEvent(com.gymslut.app.core.telemetry.UsageEventType.R2_BACKUP_COMPLETED, daysAgo, 22)
            }
        }
        // Intentionally leaves budget, reminders, Samsung Health, etc. at 0 for testing UNUSED detection.
        backupDao.clearUsageEvents()
        backupDao.insertUsageEvents(generated)
        return generated.size
    }

    suspend fun resetPreferences() {
        preferencesRepository.resetToDefaults()
    }

    suspend fun factoryReset() {
        dateOverrideStore?.clear()
        timerOverrideStore?.clear()
        cloudBackupOverrideStore?.clear()
        cloudBackupScheduler?.cancelAll()
        withContext(ioDispatcher) {
            r2CredentialsStore?.clearConfig()
        }
        cloudBackupPreferencesStore?.resetToDefaults()
        applyPreset(DebugMockPreset.EMPTY_FRESH, clearTelemetry = true)
        preferencesRepository.resetToDefaults()
        preferencesRepository.setHealthConnectLastSyncEpochMs(null)
        preferencesRepository.setHealthConnectInitialBackfillCompleted(false)
        healthSyncManager?.clearDiagnostics()
        healthOverrideStore?.clear()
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
        val now = currentTimeProvider.nowEpochMs()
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

    /**
     * Popula um dataset determinístico da Gym Academy ancorado na data/hora efetiva atual
     * (compatível com Time Travel), cobrindo cartões novos, vencidos, aprendidos, em aprendizagem,
     * em reaprendizado após erro, arquivado e histórico em `academy_review_logs`.
     */
    suspend fun populateAcademyDataset(): DebugAcademyDatasetResult = withContext(ioDispatcher) {
        var equipment = backupDao.getAllEquipment()
        var exercises = backupDao.getAllExercises()
        if (equipment.isEmpty() && exercises.isEmpty()) {
            val freshCatalog = datasetGenerator.generate(
                preset = DebugMockPreset.EMPTY_FRESH,
                referenceDate = currentDateProvider.today()
            )
            backupDao.insertEquipment(freshCatalog.equipment)
            backupDao.insertExercises(freshCatalog.exercises)
            equipment = backupDao.getAllEquipment()
            exercises = backupDao.getAllExercises()
        }

        val nowEpochMs = currentTimeProvider.nowEpochMs()
        val scheduler = Fsrs6Scheduler()
        val desiredRetention = 0.90

        val descriptors = buildList {
            equipment.sortedBy { it.id }.forEach { eq ->
                add(
                    Triple(
                        AcademyCardGenerator.buildStableKey(
                            AcademyCardSourceType.EQUIPMENT,
                            eq.id,
                            AcademyCardCategory.EQUIPMENT
                        ),
                        AcademyCardSourceType.EQUIPMENT to eq.id,
                        AcademyCardCategory.EQUIPMENT
                    )
                )
            }
            exercises.sortedBy { it.id }.forEach { ex ->
                add(
                    Triple(
                        AcademyCardGenerator.buildStableKey(
                            AcademyCardSourceType.EXERCISE,
                            ex.id,
                            AcademyCardCategory.EXERCISE
                        ),
                        AcademyCardSourceType.EXERCISE to ex.id,
                        AcademyCardCategory.EXERCISE
                    )
                )
                add(
                    Triple(
                        AcademyCardGenerator.buildStableKey(
                            AcademyCardSourceType.MUSCLE_GROUP,
                            ex.id,
                            AcademyCardCategory.MUSCLE_GROUP
                        ),
                        AcademyCardSourceType.MUSCLE_GROUP to ex.id,
                        AcademyCardCategory.MUSCLE_GROUP
                    )
                )
            }
        }

        val cards = mutableListOf<AcademyCardEntity>()
        val logs = mutableListOf<AcademyReviewLogEntity>()
        var nextCardId = 1L
        var nextLogId = 1L

        fun buildSimulatedCard(
            stableKey: String,
            sourceType: AcademyCardSourceType,
            sourceId: Long?,
            category: AcademyCardCategory,
            status: AcademyCardStatus,
            createdAtEpochMs: Long,
            reviews: List<Pair<Long, AcademyRating>>
        ) {
            val cardId = nextCardId++
            var snapshot = FsrsCardSnapshot(dueEpochMs = createdAtEpochMs)
            var lastUpdated = createdAtEpochMs

            reviews.forEachIndexed { idx, (reviewedAt, rating) ->
                val outcome = scheduler.review(
                    card = snapshot,
                    rating = rating,
                    reviewedAtEpochMs = reviewedAt,
                    desiredRetention = desiredRetention
                )
                logs += AcademyReviewLogEntity(
                    id = nextLogId++,
                    cardId = cardId,
                    requestKey = "debug-academy-$cardId-${idx + 1}",
                    rating = rating,
                    reviewedAtEpochMs = reviewedAt,
                    previousState = outcome.previousState,
                    nextState = outcome.nextState,
                    previousIntervalDays = outcome.previousIntervalDays,
                    nextIntervalDays = outcome.nextIntervalDays,
                    stabilityBefore = outcome.stabilityBefore,
                    stabilityAfter = outcome.stabilityAfter,
                    difficultyBefore = outcome.difficultyBefore,
                    difficultyAfter = outcome.difficultyAfter,
                    elapsedDays = outcome.elapsedDays,
                    scheduledDays = outcome.scheduledDays,
                    desiredRetention = outcome.desiredRetention
                )
                snapshot = outcome.updatedCard
                lastUpdated = reviewedAt
            }

            cards += AcademyCardEntity(
                id = cardId,
                stableKey = stableKey,
                sourceType = sourceType,
                sourceId = sourceId,
                category = category,
                status = status,
                state = snapshot.state,
                stability = snapshot.stability,
                difficulty = snapshot.difficulty,
                reps = snapshot.reps,
                lapses = snapshot.lapses,
                lastReviewEpochMs = snapshot.lastReviewEpochMs,
                dueEpochMs = snapshot.dueEpochMs,
                schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
                parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
                createdAtEpochMs = createdAtEpochMs,
                updatedAtEpochMs = lastUpdated
            )
        }

        // Seleciona itens distribuídos entre equipamentos, exercícios e grupos musculares
        val byCategory = descriptors.groupBy { it.third }
        val orderedSeedList = buildList {
            val eqList = byCategory[AcademyCardCategory.EQUIPMENT].orEmpty()
            val exList = byCategory[AcademyCardCategory.EXERCISE].orEmpty()
            val mgList = byCategory[AcademyCardCategory.MUSCLE_GROUP].orEmpty()
            val maxLen = maxOf(eqList.size, exList.size, mgList.size)
            for (i in 0 until maxLen) {
                if (i < eqList.size) add(eqList[i])
                if (i < exList.size) add(exList[i])
                if (i < mgList.size) add(mgList[i])
            }
        }

        val scenarioSpecs: List<Pair<Long, List<Pair<Long, AcademyRating>>>> = listOf(
            // 0..3: Vencidos em REVIEW (dueEpochMs no passado)
            (nowEpochMs - 20 * DAY_MS) to listOf((nowEpochMs - 18 * DAY_MS) to AcademyRating.EASY),
            (nowEpochMs - 18 * DAY_MS) to listOf((nowEpochMs - 15 * DAY_MS) to AcademyRating.EASY),
            (nowEpochMs - 16 * DAY_MS) to listOf((nowEpochMs - 13 * DAY_MS) to AcademyRating.EASY),
            (nowEpochMs - 14 * DAY_MS) to listOf((nowEpochMs - 11 * DAY_MS) to AcademyRating.EASY),
            // 4..6: Reaprendizado após erro (REVIEW -> AGAIN => RELEARNING, lapses = 1)
            (nowEpochMs - 16 * DAY_MS) to listOf(
                (nowEpochMs - 14 * DAY_MS) to AcademyRating.EASY,
                (nowEpochMs - 2 * HOUR_MS) to AcademyRating.AGAIN
            ),
            (nowEpochMs - 15 * DAY_MS) to listOf(
                (nowEpochMs - 12 * DAY_MS) to AcademyRating.EASY,
                (nowEpochMs - 45 * MINUTE_MS) to AcademyRating.AGAIN
            ),
            (nowEpochMs - 12 * DAY_MS) to listOf(
                (nowEpochMs - 10 * DAY_MS) to AcademyRating.EASY,
                (nowEpochMs - 25 * MINUTE_MS) to AcademyRating.AGAIN
            ),
            // 7..8: Em aprendizagem (LEARNING) — um vencido agora e um próximo intradiário
            (nowEpochMs - 2 * DAY_MS) to listOf((nowEpochMs - 30 * MINUTE_MS) to AcademyRating.GOOD),
            (nowEpochMs - 2 * DAY_MS) to listOf((nowEpochMs - 1 * MINUTE_MS) to AcademyRating.HARD),
            // 9..12: Aprendidos com revisão futura (para testar Time Travel +1d/+7d)
            (nowEpochMs - 8 * DAY_MS) to listOf((nowEpochMs - 6 * DAY_MS) to AcademyRating.EASY),
            (nowEpochMs - 5 * DAY_MS) to listOf((nowEpochMs - 2 * DAY_MS) to AcademyRating.EASY),
            (nowEpochMs - 14 * DAY_MS) to listOf(
                (nowEpochMs - 12 * DAY_MS) to AcademyRating.EASY,
                (nowEpochMs - 1 * DAY_MS) to AcademyRating.GOOD
            ),
            (nowEpochMs - 25 * DAY_MS) to listOf(
                (nowEpochMs - 20 * DAY_MS) to AcademyRating.EASY,
                (nowEpochMs - 10 * DAY_MS) to AcademyRating.GOOD,
                (nowEpochMs - 1 * DAY_MS) to AcademyRating.EASY
            )
        )

        orderedSeedList.forEachIndexed { index, (stableKey, sourcePair, category) ->
            val spec = scenarioSpecs.getOrNull(index)
            if (spec != null) {
                buildSimulatedCard(
                    stableKey = stableKey,
                    sourceType = sourcePair.first,
                    sourceId = sourcePair.second,
                    category = category,
                    status = AcademyCardStatus.ACTIVE,
                    createdAtEpochMs = spec.first,
                    reviews = spec.second
                )
            } else {
                buildSimulatedCard(
                    stableKey = stableKey,
                    sourceType = sourcePair.first,
                    sourceId = sourcePair.second,
                    category = category,
                    status = AcademyCardStatus.ACTIVE,
                    createdAtEpochMs = nowEpochMs - DAY_MS,
                    reviews = emptyList()
                )
            }
        }

        // 1 cartão arquivado simulando item removido do catálogo com histórico preservado
        buildSimulatedCard(
            stableKey = "equipment:999999:equipment",
            sourceType = AcademyCardSourceType.EQUIPMENT,
            sourceId = null,
            category = AcademyCardCategory.EQUIPMENT,
            status = AcademyCardStatus.ARCHIVED,
            createdAtEpochMs = nowEpochMs - 30 * DAY_MS,
            reviews = listOf((nowEpochMs - 20 * DAY_MS) to AcademyRating.EASY)
        )

        backupDao.clearAcademyReviewLogs()
        backupDao.clearAcademyCards()
        if (cards.isNotEmpty()) {
            backupDao.insertAcademyCards(cards)
        }
        if (logs.isNotEmpty()) {
            backupDao.insertAcademyReviewLogs(logs)
        }

        val active = cards.filter { it.status == AcademyCardStatus.ACTIVE }
        DebugAcademyDatasetResult(
            totalCards = cards.size,
            activeCards = active.size,
            archivedCards = cards.count { it.status == AcademyCardStatus.ARCHIVED },
            newCards = active.count { it.state == AcademyCardState.NEW },
            dueCards = active.count { it.state != AcademyCardState.NEW && it.dueEpochMs <= nowEpochMs },
            learnedCards = active.count { it.state == AcademyCardState.REVIEW && it.dueEpochMs > nowEpochMs },
            relearningCards = active.count { it.state == AcademyCardState.RELEARNING },
            reviewLogsCount = logs.size
        )
    }

    /**
     * Limpa exclusivamente os dados da Gym Academy (`academy_cards` e `academy_review_logs`),
     * preservando catálogo, treinos, dieta, medições e lembretes.
     */
    suspend fun resetAcademyOnly() = withContext(ioDispatcher) {
        backupDao.clearAcademyReviewLogs()
        backupDao.clearAcademyCards()
    }

    private companion object {
        const val MINUTE_MS = 60_000L
        const val HOUR_MS = 60 * MINUTE_MS
        const val DAY_MS = 24 * HOUR_MS
    }
}
