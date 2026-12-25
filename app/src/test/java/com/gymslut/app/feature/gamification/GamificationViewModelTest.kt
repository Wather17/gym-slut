package com.gymslut.app.feature.gamification

import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.core.gamification.GamificationAchievement
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationAchievementId
import com.gymslut.app.core.gamification.GamificationDomain
import com.gymslut.app.core.gamification.GamificationRankTier
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealOptionItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealPracticality
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.AcademyReviewResult
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.MealOptionItemDraft
import com.gymslut.app.data.repository.MealPlanImportPreview
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.PlanImportPreview
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class GamificationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private var simulatedDate: LocalDate = LocalDate.of(2026, 12, 19)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_computesSnapshotRespectsToggleAndDebugTimeTravel() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository()
        val todayMs = simulatedDate.atTime(LocalTime.of(10, 0)).atZone(zoneId).toInstant().toEpochMilli()
        val sessionsFlow = MutableStateFlow(
            listOf(
                WorkoutSessionEntity(
                    id = 1L,
                    workoutNameSnapshot = "Treino A",
                    startedAtEpochMs = todayMs - 3_600_000L,
                    finishedAtEpochMs = todayMs
                )
            )
        )
        val checkInsFlow = MutableStateFlow(
            listOf(
                MealCheckInEntity(
                    id = 1L,
                    dateEpochDay = simulatedDate.toEpochDay(),
                    mealPlanId = 1L,
                    mealSlotId = 10L,
                    status = MealCheckInStatus.FOLLOWED_PLAN,
                    followedOptionId = 100L,
                    updatedAtEpochMs = todayMs
                )
            )
        )

        val vm = GamificationViewModel(
            preferencesRepository = prefs,
            sessionRepository = FakeSessionRepository(sessionsFlow),
            mealPlanRepository = FakeMealPlanRepository(checkInsFlow),
            bodyWeightRepository = FakeBodyWeightRepository(),
            waistMeasurementRepository = FakeWaistRepository(),
            academyRepository = FakeAcademyRepository(),
            planRepository = FakePlanRepository(),
            currentDateProvider = CurrentDateProvider { simulatedDate }
        )

        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        val initial = vm.uiState.value
        assertFalse(initial.isLoading)
        assertTrue(initial.isEnabled)
        assertNotNull(initial.snapshot)
        assertEquals(60L, initial.snapshot!!.totalXp)
        assertEquals(60, initial.snapshot!!.todayXp)
        assertEquals(1, initial.snapshot!!.streak.currentDays)
        assertEquals(
            50L,
            initial.snapshot!!.domainSummaries.first { it.domain == GamificationDomain.WORKOUT }.totalXp
        )

        // Opt-out disables gamification immediately
        prefs.setGamificationEnabled(false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isEnabled)

        // Re-enable and time-travel forward 1 day -> todayXp drops to 0, streak stays open (1 day)
        prefs.setGamificationEnabled(true)
        simulatedDate = simulatedDate.plusDays(1)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(simulatedDate, vm.uiState.value.today)
        assertEquals(0, vm.uiState.value.snapshot!!.todayXp)
        assertEquals(60L, vm.uiState.value.snapshot!!.totalXp)
        assertEquals(1, vm.uiState.value.snapshot!!.streak.currentDays)

        // Time-travel backwards before the workout -> future record ignored
        simulatedDate = simulatedDate.minusDays(5)
        vm.refreshDate()
        advanceUntilIdle()
        assertEquals(0L, vm.uiState.value.snapshot!!.totalXp)
        assertEquals(0, vm.uiState.value.snapshot!!.streak.currentDays)

        job.cancel()
    }

    @Test
    fun formatters_renderPtBrLabelsCleanly() {
        assertEquals("Sem sequência", GamificationSummaryFormatter.formatStreakLabel(0))
        assertEquals("1 dia seguido", GamificationSummaryFormatter.formatStreakLabel(1))
        assertEquals("7 dias seguidos", GamificationSummaryFormatter.formatStreakLabel(7))

        val normal = GamificationTodayCardState(
            level = 2,
            totalXp = 140L,
            xpIntoLevel = 40L,
            xpRequiredForNextLevel = 150L,
            progressFraction = 0.27f,
            currentStreakDays = 3
        )
        assertEquals("40/150 XP • 3 dias seguidos", GamificationSummaryFormatter.formatLevelXpSubtitle(normal))

        val maxLevel = normal.copy(level = 10_000, xpRequiredForNextLevel = 0L, totalXp = 9_999_999L)
        assertEquals("9999999 XP • nível máximo", GamificationSummaryFormatter.formatLevelXpSubtitle(maxLevel))
        assertEquals("Nível 5", GamificationSummaryFormatter.formatLevelTitle(5, ""))
        assertEquals("Nível 5 • Consistente", GamificationSummaryFormatter.formatLevelTitle(5, "Consistente"))
        assertEquals("Atual 2 • Recorde 4 • Total 5", GamificationSummaryFormatter.formatWeekStreakSummary(2, 4, 5))
        assertEquals("10 reg. • 8 ader.", GamificationSummaryFormatter.formatDietDaysSummary(10, 8))
    }

    @Test
    fun nextRankTier_andUnlockedPercentage_coverBoundaries() {
        assertEquals(GamificationRankTier.CONSISTENT, GamificationSummaryFormatter.nextRankTier(1))
        assertEquals(GamificationRankTier.CONSISTENT, GamificationSummaryFormatter.nextRankTier(4))
        assertEquals(GamificationRankTier.DISCIPLINED, GamificationSummaryFormatter.nextRankTier(5))
        assertEquals(GamificationRankTier.VETERAN, GamificationSummaryFormatter.nextRankTier(19))
        assertEquals(GamificationRankTier.REFERENCE, GamificationSummaryFormatter.nextRankTier(20))
        assertEquals(GamificationRankTier.LEGEND, GamificationSummaryFormatter.nextRankTier(49))
        assertEquals(null, GamificationSummaryFormatter.nextRankTier(50))
        assertEquals(null, GamificationSummaryFormatter.nextRankTier(100))

        assertEquals(0, GamificationSummaryFormatter.unlockedPercentage(0, 0))
        assertEquals(0, GamificationSummaryFormatter.unlockedPercentage(0, 35))
        assertEquals(34, GamificationSummaryFormatter.unlockedPercentage(12, 35))
        assertEquals(100, GamificationSummaryFormatter.unlockedPercentage(35, 35))
        assertEquals(100, GamificationSummaryFormatter.unlockedPercentage(50, 35))
    }

    @Test
    fun achievementFilter_filtersByStatusAndCategoryAndGroupsInOrder() {
        fun sample(id: GamificationAchievementId, unlocked: Boolean) = GamificationAchievement(
            id = id,
            titlePtBr = id.titlePtBr,
            descriptionPtBr = id.descriptionPtBr,
            targetValue = id.targetValue,
            currentValue = if (unlocked) id.targetValue else 0,
            unlocked = unlocked,
            category = id.category
        )

        val all = listOf(
            sample(GamificationAchievementId.FIRST_WORKOUT, unlocked = true),
            sample(GamificationAchievementId.TEN_WORKOUTS, unlocked = false),
            sample(GamificationAchievementId.FIRST_WEEK_STREAK, unlocked = true),
            sample(GamificationAchievementId.FIRST_DIET_CHECK_IN, unlocked = false)
        )

        assertEquals(
            4,
            GamificationAchievementFilter.filter(all, AchievementStatusFilter.ALL, null).size
        )
        assertEquals(
            listOf(GamificationAchievementId.FIRST_WORKOUT, GamificationAchievementId.FIRST_WEEK_STREAK),
            GamificationAchievementFilter.filter(all, AchievementStatusFilter.UNLOCKED, null).map { it.id }
        )
        assertEquals(
            listOf(GamificationAchievementId.TEN_WORKOUTS),
            GamificationAchievementFilter.filter(
                all,
                AchievementStatusFilter.IN_PROGRESS,
                GamificationAchievementCategory.WORKOUT
            ).map { it.id }
        )
        assertTrue(
            GamificationAchievementFilter.filter(
                all,
                AchievementStatusFilter.UNLOCKED,
                GamificationAchievementCategory.DIET
            ).isEmpty()
        )

        val groups = GamificationAchievementFilter.groupByCategory(all)
        assertEquals(
            listOf(
                GamificationAchievementCategory.CONSISTENCY,
                GamificationAchievementCategory.WORKOUT,
                GamificationAchievementCategory.DIET
            ),
            groups.map { it.category }
        )
        val workoutGroup = groups.first { it.category == GamificationAchievementCategory.WORKOUT }
        assertEquals(1, workoutGroup.unlockedCount)
        assertEquals(2, workoutGroup.totalCount)
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val enabled = MutableStateFlow(true)
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
        override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
        override val gamificationEnabled: Flow<Boolean> = enabled
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        override suspend fun setGamificationEnabled(enabled: Boolean) { this.enabled.value = enabled }
    }

    private class FakeSessionRepository(
        private val completed: Flow<List<WorkoutSessionEntity>>
    ) : SessionRepository {
        override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> = flowOf(null)
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> = completed
        override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> = flowOf(emptyList())
        override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> = flowOf(emptyList())
        override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> = flowOf(null)
        override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> = flowOf(emptyList())
        override suspend fun startWorkoutSession(workoutTemplateId: Long, startedAtEpochMs: Long): Long = 0L
        override suspend fun updateSet(set: SessionSetEntity) = Unit
        override suspend fun updateSetWeight(setId: Long, weightKg: Double) = Unit
        override suspend fun updateSetReps(setId: Long, reps: Int) = Unit
        override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) = Unit
        override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) = Unit
        override suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?) = Unit
        override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int): Long = 0L
        override suspend fun removeSet(setId: Long) = Unit
        override suspend fun replaceSessionExercise(sessionId: Long, exerciseOrderIndex: Int, newExerciseId: Long, fallbackRestSeconds: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun removeSessionExercise(sessionId: Long, exerciseOrderIndex: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun addSessionExercise(sessionId: Long, exerciseId: Long, targetSets: Int, restSeconds: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) = Unit
        override suspend fun discardSession(sessionId: Long) = Unit
    }

    private class FakeMealPlanRepository(
        private val checkIns: Flow<List<MealCheckInEntity>>
    ) : MealPlanRepository {
        override fun observeAllPlans(): Flow<List<MealPlanEntity>> = flowOf(emptyList())
        override fun observeActivePlan(): Flow<MealPlanEntity?> = flowOf(null)
        override fun observePlanById(planId: Long): Flow<MealPlanEntity?> = flowOf(null)
        override fun observeSlotsForPlan(planId: Long): Flow<List<MealSlotEntity>> = flowOf(emptyList())
        override fun observeOptionsForPlan(planId: Long): Flow<List<MealOptionEntity>> = flowOf(emptyList())
        override fun observeItemsForPlan(planId: Long): Flow<List<MealOptionItemEntity>> = flowOf(emptyList())
        override fun observeAllMealCheckIns(): Flow<List<MealCheckInEntity>> = checkIns
        override suspend fun getPlanById(planId: Long): MealPlanEntity? = null
        override suspend fun getSlotById(slotId: Long): MealSlotEntity? = null
        override suspend fun getSlotsForPlan(planId: Long): List<MealSlotEntity> = emptyList()
        override suspend fun getOptionById(optionId: Long): MealOptionEntity? = null
        override suspend fun getItemsForOption(optionId: Long): List<MealOptionItemEntity> = emptyList()
        override suspend fun createPlan(name: String, notes: String, activate: Boolean, createdAtEpochMs: Long): Long = 0L
        override suspend fun updatePlan(planId: Long, name: String, notes: String) = Unit
        override suspend fun activatePlan(planId: Long) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override suspend fun addSlot(mealPlanId: Long, mealType: MealType, label: String): Long = 0L
        override suspend fun deleteSlot(slotId: Long) = Unit
        override suspend fun saveOption(optionId: Long?, mealSlotId: Long, name: String, occurrencesPerWeek: Int, prepTimeMinutes: Int?, practicalityLevel: MealPracticality?, yieldServings: Double?, notes: String, items: List<MealOptionItemDraft>): Long = 0L
        override suspend fun updateOptionOccurrences(optionId: Long, occurrencesPerWeek: Int) = Unit
        override suspend fun swapOptionOccurrences(fromOptionId: Long, toOptionId: Long, count: Int) = Unit
        override suspend fun duplicateOptionToSlot(sourceOptionId: Long, targetSlotId: Long, newName: String?): Long = 0L
        override suspend fun replaceOptionItem(optionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState) = Unit
        override suspend fun duplicateOptionWithReplacedItem(sourceOptionId: Long, itemId: Long, newFoodId: Long, newQuantity: Double, newUnit: FoodUnit, newPrepState: FoodPrepState, newName: String?): Long = 0L
        override suspend fun deleteOption(optionId: Long) = Unit
        override suspend fun importMealPlanTransactional(preview: MealPlanImportPreview, activate: Boolean, createdAtEpochMs: Long): Long = 0L
    }

    private class FakeBodyWeightRepository : BodyWeightRepository {
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = flowOf(emptyList())
        override suspend fun getWeightById(id: Long): BodyWeightEntity? = null
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long): Long = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>): List<Long> = emptyList()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private class FakeWaistRepository : WaistMeasurementRepository {
        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = flowOf(emptyList())
        override suspend fun getMeasurementById(id: Long): WaistMeasurementEntity? = null
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long): Long = 0L
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>): List<Long> = emptyList()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }

    private class FakeAcademyRepository : AcademyRepository {
        override fun observeActiveCards(): Flow<List<AcademyCardEntity>> = flowOf(emptyList())
        override fun observeAllReviewLogs(): Flow<List<AcademyReviewLogEntity>> = flowOf(emptyList())
        override suspend fun getCardById(cardId: Long): AcademyCardEntity? = null
        override suspend fun getCardByStableKey(stableKey: String): AcademyCardEntity? = null
        override suspend fun upsertCardByStableKey(card: AcademyCardEntity): AcademyCardEntity = card
        override suspend fun setCardStatus(cardId: Long, status: AcademyCardStatus): AcademyCardEntity? = null
        override suspend fun getDueCards(nowEpochMs: Long?): List<AcademyCardEntity> = emptyList()
        override suspend fun getNewCards(limit: Int): List<AcademyCardEntity> = emptyList()
        override suspend fun getReviewLogsForCard(cardId: Long): List<AcademyReviewLogEntity> = emptyList()
        override suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int = 0
        override suspend fun predictIntervals(cardId: Long, atEpochMs: Long?, desiredRetention: Double?): Map<AcademyRating, FsrsIntervalPrediction> = emptyMap()
        override suspend fun recordReview(cardId: Long, rating: AcademyRating, requestKey: String, reviewedAtEpochMs: Long?, desiredRetention: Double?): AcademyReviewResult = error("unused")
    }

    private class FakePlanRepository : PlanRepository {
        override fun observeAllPlans(): Flow<List<TrainingPlanEntity>> = flowOf(emptyList())
        override fun observeActivePlan(): Flow<TrainingPlanEntity?> = flowOf(null)
        override fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>> = flowOf(emptyList())
        override fun observeWorkoutExercises(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>> = flowOf(emptyList())
        override fun observeScheduleForPlan(planId: Long): Flow<List<WeeklyScheduleEntity>> = flowOf(emptyList())
        override suspend fun getPlanById(planId: Long): TrainingPlanEntity? = null
        override suspend fun getTemplateById(templateId: Long): WorkoutTemplateEntity? = null
        override suspend fun createPlan(name: String, createdAtEpochMs: Long): Long = 0L
        override suspend fun renamePlan(planId: Long, newName: String) = Unit
        override suspend fun deletePlan(planId: Long) = Unit
        override suspend fun setActivePlan(planId: Long) = Unit
        override suspend fun createWorkoutTemplate(planId: Long, name: String): Long = 0L
        override suspend fun renameWorkoutTemplate(templateId: Long, newName: String) = Unit
        override suspend fun deleteWorkoutTemplate(templateId: Long) = Unit
        override suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean) = Unit
        override suspend fun addExerciseToWorkout(workoutTemplateId: Long, exerciseId: Long, targetSets: Int, targetReps: Int, restSeconds: Int, targetDurationSeconds: Int?, targetDistanceKm: Double?, targetRepsMin: Int?): Long = 0L
        override suspend fun updateWorkoutExercise(id: Long, targetSets: Int, targetReps: Int, restSeconds: Int, targetDurationSeconds: Int?, targetDistanceKm: Double?, targetRepsMin: Int?) = Unit
        override suspend fun removeWorkoutExercise(id: Long) = Unit
        override suspend fun moveWorkoutExercise(workoutTemplateId: Long, workoutExerciseId: Long, moveUp: Boolean) = Unit
        override suspend fun setScheduleDay(planId: Long, dayOfWeek: Int, workoutTemplateId: Long?) = Unit
        override suspend fun importPlan(preview: PlanImportPreview, activateOnImport: Boolean, createdAtEpochMs: Long): Long = 0L
        override suspend fun exportPlanToJson(planId: Long): String = ""
    }
}
