package com.gymslut.app.feature.academy

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.academy.AcademyCategoryProgress
import com.gymslut.app.core.academy.AcademyDashboardStats
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.RoomAcademyRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import com.gymslut.app.data.repository.RoomPlanRepository
import com.gymslut.app.data.repository.RoomSessionRepository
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademyDashboardCuratedCategoriesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dashboardScreen_rendersIndividualProgressForAll6AcademyCategories() {
        val state = AcademyDashboardUiState(
            isLoading = false,
            stats = AcademyDashboardStats(
                totalActiveCards = 334,
                dueCount = 6,
                newAvailableToday = 5,
                newReviewedToday = 0,
                dailyNewLimit = 5,
                learnedCount = 58,
                learningCount = 9,
                newTotalCount = 267,
                desiredRetention = 0.90,
                observedAccuracy = 0.88,
                totalReviewCount = 40,
                passedReviewCount = 35,
                categoryProgress = listOf(
                    AcademyCategoryProgress(AcademyCardCategory.EQUIPMENT, "Aparelhos", 55, 18, 2, 1),
                    AcademyCategoryProgress(AcademyCardCategory.EXERCISE, "Exercícios", 118, 14, 2, 1),
                    AcademyCategoryProgress(AcademyCardCategory.MUSCLE_GROUP, "Grupos Musculares", 118, 10, 2, 1),
                    AcademyCategoryProgress(AcademyCardCategory.ACCESSORY, "Acessórios", 12, 4, 1, 1),
                    AcademyCategoryProgress(AcademyCardCategory.ANATOMY, "Anatomia", 11, 5, 1, 1),
                    AcademyCategoryProgress(AcademyCardCategory.TERMINOLOGY, "Terminologia", 20, 7, 1, 1)
                )
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyDashboardScreenContent(
                    state = state,
                    onStartStudy = {},
                    onOpenSettings = {}
                )
            }
        }

        val expectedCategories = listOf(
            "Aparelhos" to "Aparelhos: 18 de 55 aprendidos, 1 devidos",
            "Exercícios" to "Exercícios: 14 de 118 aprendidos, 1 devidos",
            "Grupos Musculares" to "Grupos Musculares: 10 de 118 aprendidos, 1 devidos",
            "Acessórios" to "Acessórios: 4 de 12 aprendidos, 1 devidos",
            "Anatomia" to "Anatomia: 5 de 11 aprendidos, 1 devidos",
            "Terminologia" to "Terminologia: 7 de 20 aprendidos, 1 devidos"
        )

        expectedCategories.forEach { (label, contentDesc) ->
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(label))
            composeRule.onNodeWithContentDescription(contentDesc).assertIsDisplayed()
        }
    }

    @Test
    fun dashboardViewModel_withSeededCatalogExposesAll6CategoriesInOrder() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        try {
            val txRunner = RoomDatabaseTransactionRunner(db)
            CatalogSeedData.seedIfNeeded(
                equipmentDao = db.equipmentDao(),
                exerciseDao = db.exerciseDao(),
                fromVersion = 0,
                transactionRunner = txRunner
            )
            val timeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = Instant.parse("2026-12-19T12:00:00Z")
            }
            val prefs = object : PreferencesRepository {
                override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
                override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
                override val academyPreferences: Flow<AcademyPreferences> = MutableStateFlow(AcademyPreferences())
                override suspend fun setThemeMode(mode: ThemeMode) = Unit
                override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
                override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
                override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
                override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
            }
            val catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
            val planRepo = RoomPlanRepository(db.planDao(), db.scheduleDao())
            val sessionRepo = RoomSessionRepository(db.sessionDao(), db.planDao(), txRunner)
            val academyRepo = RoomAcademyRepository(
                academyDao = db.academyDao(),
                transactionRunner = txRunner,
                scheduler = Fsrs6Scheduler(),
                currentTimeProvider = timeProvider,
                preferencesRepository = prefs
            )
            val synchronizer = AcademyCatalogSynchronizer(catalogRepo, academyRepo, timeProvider)

            val vm = AcademyDashboardViewModel(
                academyRepository = academyRepo,
                catalogRepository = catalogRepo,
                planRepository = planRepo,
                sessionRepository = sessionRepo,
                preferencesRepository = prefs,
                synchronizer = synchronizer,
                currentTimeProvider = timeProvider,
                currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 19) },
                zoneId = ZoneOffset.UTC
            )

            val job = launch { vm.uiState.collect() }
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertEquals(6, state.stats.categoryProgress.size)
            assertEquals(
                listOf(
                    AcademyCardCategory.EQUIPMENT,
                    AcademyCardCategory.EXERCISE,
                    AcademyCardCategory.MUSCLE_GROUP,
                    AcademyCardCategory.ACCESSORY,
                    AcademyCardCategory.ANATOMY,
                    AcademyCardCategory.TERMINOLOGY
                ),
                state.stats.categoryProgress.map { it.category }
            )
            val countsByCategory = state.stats.categoryProgress.associate { it.category to it.totalCount }
            assertEquals(CatalogSeedData.defaultEquipment.size, countsByCategory[AcademyCardCategory.EQUIPMENT])
            assertEquals(CatalogSeedData.defaultExercises.size, countsByCategory[AcademyCardCategory.EXERCISE])
            assertEquals(CatalogSeedData.defaultExercises.size, countsByCategory[AcademyCardCategory.MUSCLE_GROUP])
            assertEquals(AcademyAccessoryGuideSeedData.defaultGuides.size, countsByCategory[AcademyCardCategory.ACCESSORY])
            assertEquals(AcademyAnatomySeedData.defaultEntries.size, countsByCategory[AcademyCardCategory.ANATOMY])
            assertEquals(AcademyTerminologySeedData.defaultTerms.size, countsByCategory[AcademyCardCategory.TERMINOLOGY])

            job.cancel()
        } finally {
            db.close()
            Dispatchers.resetMain()
        }
    }
}
