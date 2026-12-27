package com.gymslut.app.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.AcademyCategoryProgress
import com.gymslut.app.core.academy.AcademyDashboardStats
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBar
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode
import com.gymslut.app.core.designsystem.components.GymSlutSubTabItem
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.core.meals.DietAdherenceAndReview
import com.gymslut.app.core.meals.DietAdherenceWindow
import com.gymslut.app.core.meals.DietReview
import com.gymslut.app.core.meals.NutritionSummary
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.core.workout.ExerciseProgressPoint
import com.gymslut.app.core.workout.WorkoutAnalyticsSummary
import com.gymslut.app.core.workout.WorkoutPeriodSummary
import com.gymslut.app.core.workout.SessionComparison
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.feature.academy.AcademyDashboardScreenContent
import com.gymslut.app.feature.academy.AcademyDashboardUiState
import com.gymslut.app.feature.academy.AcademyRatingOptionUi
import com.gymslut.app.feature.academy.AcademySettingsScreenContent
import com.gymslut.app.feature.academy.AcademySettingsUiState
import com.gymslut.app.feature.academy.AcademyStudyCardUi
import com.gymslut.app.feature.academy.AcademyStudyScreenContent
import com.gymslut.app.feature.academy.AcademyStudyUiState
import com.gymslut.app.core.gamification.GamificationEngine
import com.gymslut.app.core.gamification.GamificationInput
import com.gymslut.app.feature.gamification.GamificationScreenContent
import com.gymslut.app.feature.gamification.GamificationSummaryFormatter
import com.gymslut.app.feature.gamification.GamificationTab
import com.gymslut.app.feature.gamification.GamificationUiState
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.feature.health.HealthScreenContent
import com.gymslut.app.feature.health.HealthTodayCardState
import com.gymslut.app.feature.health.HealthUiState
import com.gymslut.app.feature.bodyweight.BodyMeasurementTab
import com.gymslut.app.feature.bodyweight.BodyWeightDailyPoint
import com.gymslut.app.feature.bodyweight.BodyWeightEntryItem
import com.gymslut.app.feature.bodyweight.BodyWeightScreenContent
import com.gymslut.app.feature.bodyweight.BodyWeightUiState
import com.gymslut.app.feature.bodyweight.DailyMeasurementPoint
import com.gymslut.app.feature.bodyweight.WaistEntryItem
import com.gymslut.app.feature.catalog.CatalogScreenContent
import com.gymslut.app.feature.catalog.CatalogTab
import com.gymslut.app.feature.catalog.CatalogUiState
import com.gymslut.app.feature.history.CompletedSessionCard
import com.gymslut.app.feature.history.ExerciseHistoryScreenContent
import com.gymslut.app.feature.history.ExerciseHistoryUiState
import com.gymslut.app.feature.history.ExerciseSessionHistoryCard
import com.gymslut.app.feature.history.HistoryScreenContent
import com.gymslut.app.feature.history.HistoryUiState
import com.gymslut.app.feature.history.SessionDetailScreenContent
import com.gymslut.app.feature.history.SessionDetailUiState
import com.gymslut.app.feature.history.SessionExerciseGroup
import com.gymslut.app.feature.meals.MealPlanDetailScreenContent
import com.gymslut.app.feature.meals.MealPlanDetailUiState
import com.gymslut.app.feature.meals.MealTodayEntry
import com.gymslut.app.feature.meals.MealTodaySummaryCard
import com.gymslut.app.feature.meals.MealTodaySummaryState
import com.gymslut.app.feature.meals.MealPlansListContent
import com.gymslut.app.feature.meals.MealPlansUiState
import com.gymslut.app.feature.plans.PlanDetailScreenContent
import com.gymslut.app.feature.plans.PlanDetailUiState
import com.gymslut.app.feature.plans.PlansScreenContent
import com.gymslut.app.feature.plans.PlansUiState
import com.gymslut.app.feature.plans.WorkoutEditorScreenContent
import com.gymslut.app.feature.plans.WorkoutEditorUiState
import com.gymslut.app.feature.progress.ProgressHubTab
import com.gymslut.app.feature.settings.SettingsScreenContent
import com.gymslut.app.feature.settings.SettingsUiState
import com.gymslut.app.feature.today.TodayScreenContent
import com.gymslut.app.feature.today.TodayUiState
import com.gymslut.app.feature.today.WeekDaySummary
import com.gymslut.app.feature.training.TrainingHubTab
import com.gymslut.app.feature.workout.ActiveExerciseGroup
import com.gymslut.app.feature.workout.ActiveWorkoutScreenContent
import com.gymslut.app.feature.workout.ActiveWorkoutUiState
import com.gymslut.app.feature.workout.RestTimerState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "pt-rBR-w390dp-h844dp-xhdpi")
class ScreensScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var previousTimeZone: TimeZone

    @Before
    fun setUp() {
        previousTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousTimeZone)
    }

    // 1. Hoje
    @Test
    fun todayScreenDark() = renderToday(ThemeMode.DARK)

    @Test
    fun todayScreenLight() = renderToday(ThemeMode.LIGHT)

    // 2. Treino Ativo + RestTimerBar
    @Test
    fun activeWorkoutScreenDark() = renderActiveWorkout(ThemeMode.DARK)

    @Test
    fun activeWorkoutScreenLight() = renderActiveWorkout(ThemeMode.LIGHT)

    @Test
    @Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h800dp-xhdpi", fontScale = 1.5f)
    fun activeWorkoutCompactLargeFontDark() = renderActiveWorkout(ThemeMode.DARK)

    // 3. Planos
    @Test
    fun plansScreenDark() = renderPlans(ThemeMode.DARK)

    @Test
    fun plansScreenLight() = renderPlans(ThemeMode.LIGHT)

    // 4. Detalhe do Plano
    @Test
    fun planDetailScreenDark() = renderPlanDetail(ThemeMode.DARK)

    @Test
    fun planDetailScreenLight() = renderPlanDetail(ThemeMode.LIGHT)

    // 5. Editor de Ficha
    @Test
    fun workoutEditorScreenDark() = renderWorkoutEditor(ThemeMode.DARK)

    @Test
    fun workoutEditorScreenLight() = renderWorkoutEditor(ThemeMode.LIGHT)

    // 6. Catálogo
    @Test
    fun catalogScreenDark() = renderCatalog(ThemeMode.DARK)

    @Test
    fun catalogScreenLight() = renderCatalog(ThemeMode.LIGHT)

    @Test
    fun catalogEquipmentScreenDark() = renderCatalogEquipment(ThemeMode.DARK)

    @Test
    fun catalogEquipmentScreenLight() = renderCatalogEquipment(ThemeMode.LIGHT)

    // 7. Histórico
    @Test
    fun historyScreenDark() = renderHistory(ThemeMode.DARK)

    @Test
    fun historyScreenLight() = renderHistory(ThemeMode.LIGHT)

    // 8. Detalhe da Sessão
    @Test
    fun sessionDetailScreenDark() = renderSessionDetail(ThemeMode.DARK)

    @Test
    fun sessionDetailScreenLight() = renderSessionDetail(ThemeMode.LIGHT)

    // 9. Evolução por Exercício
    @Test
    fun exerciseHistoryScreenDark() = renderExerciseHistory(ThemeMode.DARK)

    @Test
    fun exerciseHistoryScreenLight() = renderExerciseHistory(ThemeMode.LIGHT)

    // 10. Configurações
    @Test
    fun settingsScreenDark() = renderSettings(ThemeMode.DARK)

    @Test
    fun settingsScreenLight() = renderSettings(ThemeMode.LIGHT)

    // 11. Medidas Corporais (Peso e Cintura)
    @Test
    fun bodyWeightScreenDark() = renderBodyWeight(ThemeMode.DARK)

    @Test
    fun bodyWeightScreenLight() = renderBodyWeight(ThemeMode.LIGHT)

    @Test
    fun waistMeasurementScreenDark() = renderWaistMeasurement(ThemeMode.DARK)

    @Test
    fun waistMeasurementScreenLight() = renderWaistMeasurement(ThemeMode.LIGHT)

    // 12. Dieta: perfil metabólico e metas diárias
    @Test
    fun mealPlanDetailTargetsScreenDark() = renderMealPlanDetailTargets(ThemeMode.DARK)

    @Test
    fun mealPlanDetailTargetsScreenLight() = renderMealPlanDetailTargets(ThemeMode.LIGHT)

    @Test
    fun mealsHubPlansWithTargetsScreenDark() = renderMealsHubPlansWithTargets(ThemeMode.DARK)

    @Test
    fun mealsHubPlansWithTargetsScreenLight() = renderMealsHubPlansWithTargets(ThemeMode.LIGHT)

    @Test
    fun shoppingListScreenDark() = renderShoppingList(ThemeMode.DARK)

    @Test
    fun shoppingListScreenLight() = renderShoppingList(ThemeMode.LIGHT)

    @Test
    fun mealBudgetScreenDark() = renderMealBudget(ThemeMode.DARK)

    @Test
    fun mealBudgetScreenLight() = renderMealBudget(ThemeMode.LIGHT)

    @Test
    fun foodCatalogScreenDark() = renderFoodCatalog(ThemeMode.DARK)

    @Test
    fun foodCatalogScreenLight() = renderFoodCatalog(ThemeMode.LIGHT)

    @Test
    fun mealOptionEditorScreenDark() = renderMealOptionEditor(ThemeMode.DARK)

    @Test
    fun mealOptionEditorScreenLight() = renderMealOptionEditor(ThemeMode.LIGHT)

    // 13. Gym Academy (Dashboard, Estudo, Configurações)
    @Test
    fun academyDashboardScreenDark() = renderAcademyDashboard(ThemeMode.DARK)

    @Test
    fun academyDashboardScreenLight() = renderAcademyDashboard(ThemeMode.LIGHT)

    @Test
    fun academyStudyFrontFallbackDark() = renderAcademyStudy(ThemeMode.DARK, revealed = false)

    @Test
    fun academyStudyFrontFallbackLight() = renderAcademyStudy(ThemeMode.LIGHT, revealed = false)

    @Test
    fun academyStudyRevealedDark() = renderAcademyStudy(ThemeMode.DARK, revealed = true)

    @Test
    fun academyStudyRevealedLight() = renderAcademyStudy(ThemeMode.LIGHT, revealed = true)

    @Test
    @Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h800dp-xhdpi", fontScale = 1.5f)
    fun academyStudyRevealedLargeFontDark() = renderAcademyStudy(ThemeMode.DARK, revealed = true)

    @Test
    fun academySettingsScreenDark() = renderAcademySettings(ThemeMode.DARK)

    @Test
    fun academySettingsScreenLight() = renderAcademySettings(ThemeMode.LIGHT)

    // 14. Gamificação (Progresso & Conquistas e card em Hoje)
    @Test
    fun gamificationScreenDark() = renderGamification(ThemeMode.DARK, GamificationTab.OVERVIEW)

    @Test
    fun gamificationScreenLight() = renderGamification(ThemeMode.LIGHT, GamificationTab.OVERVIEW)

    @Test
    fun gamificationConsistencyDark() = renderGamification(ThemeMode.DARK, GamificationTab.CONSISTENCY)

    @Test
    fun gamificationConsistencyLight() = renderGamification(ThemeMode.LIGHT, GamificationTab.CONSISTENCY)

    @Test
    fun gamificationAchievementsDark() = renderGamification(ThemeMode.DARK, GamificationTab.ACHIEVEMENTS)

    @Test
    fun gamificationAchievementsLight() = renderGamification(ThemeMode.LIGHT, GamificationTab.ACHIEVEMENTS)

    @Test
    fun todayWithGamificationDark() = renderTodayWithGamification(ThemeMode.DARK)

    @Test
    fun todayWithGamificationLight() = renderTodayWithGamification(ThemeMode.LIGHT)

    @Test
    fun healthScreenDark() = renderHealthScreen(ThemeMode.DARK)

    @Test
    fun healthScreenLight() = renderHealthScreen(ThemeMode.LIGHT)

    @Test
    fun todayWithHealthDark() = renderTodayWithHealth(ThemeMode.DARK)

    @Test
    fun todayWithHealthLight() = renderTodayWithHealth(ThemeMode.LIGHT)

    @Test
    fun healthConnectPrivacyRationaleDark() = renderHealthConnectPrivacyRationale(ThemeMode.DARK)

    @Test
    fun healthConnectPrivacyRationaleLight() = renderHealthConnectPrivacyRationale(ThemeMode.LIGHT)

    // 13. Estados transversais (Dark)
    @Test
    fun todayEmptyDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(activePlan = null, isLoading = false),
                    todayDietState = MealTodaySummaryState(),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("Nenhum plano de treino ativo").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun todayLoadingDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(activePlan = null, isLoading = true),
                    todayDietState = MealTodaySummaryState(),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithContentDescription("Carregando treino de hoje").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun academyDashboardLoadingDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyDashboardScreenContent(
                    state = AcademyDashboardUiState(isLoading = true),
                    onStartStudy = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithContentDescription("Carregando conteúdo").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun academyDashboardErrorDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyDashboardScreenContent(
                    state = AcademyDashboardUiState(
                        isLoading = false,
                        stats = AcademyDashboardStats.EMPTY,
                        errorMessage = "Falha ao sincronizar o catálogo da Academy."
                    ),
                    onStartStudy = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithText("Não foi possível carregar a Gym Academy").assertIsDisplayed()
        composeRule.onNodeWithText("Tentar novamente").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun plansEmptyDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                PlansScreenContent(
                    state = PlansUiState(plans = emptyList()),
                    onOpenPlan = {},
                    onActivatePlan = {},
                    onSavePlan = { _, _, _ -> },
                    onDeletePlan = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Nenhum plano cadastrado").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun healthNoPermissionDark() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(false, false, false, false),
                        hasAnyMetrics = false
                    )
                )
            }
        }
        composeRule.onNodeWithText("Nenhum dado de saúde ainda").assertIsDisplayed()
        composeRule.onNodeWithText("Conectar em Configurações").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    // 14. Hubs completos com GymSlutSubTabBar (Dark + Light)
    @Test
    fun trainingHubDark() = renderTrainingHub(ThemeMode.DARK)

    @Test
    fun trainingHubLight() = renderTrainingHub(ThemeMode.LIGHT)

    @Test
    fun progressHubDark() = renderProgressHub(ThemeMode.DARK)

    @Test
    fun progressHubLight() = renderProgressHub(ThemeMode.LIGHT)

    // 15. Locale EN (en-rUS, Dark)
    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun todayScreenEnDark() = renderToday(
        mode = ThemeMode.DARK,
        adherenceTitle = "Adherence & Review"
    )

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun activeWorkoutScreenEnDark() = renderActiveWorkout(ThemeMode.DARK)

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun mealsHubPlansEnDark() = renderMealsHubPlansWithTargets(
        mode = ThemeMode.DARK,
        targetSummaryText = "Target: 2100 kcal • 165g P",
        adherenceTitle = "Adherence & Review"
    )

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun settingsScreenEnDark() = renderSettings(
        mode = ThemeMode.DARK,
        appearanceTitle = "Appearance",
        gamificationTitle = "Gamification (XP, levels & streaks)",
        exportBackupTitle = "Export backup (.zip)",
        telemetryTitle = "Usage telemetry",
        footerText = "Local-first • optional R2 sync • MIT License"
    )

    // 16. Escala grande (fontScale = 1.5f, Dark)
    @Test
    @Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h800dp-xhdpi", fontScale = 1.5f)
    fun todayScreenLargeFontDark() = renderToday(ThemeMode.DARK, scrollViaLazyList = true)

    @Test
    @Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h800dp-xhdpi", fontScale = 1.5f)
    fun settingsScreenLargeFontDark() = renderSettings(ThemeMode.DARK)

    private fun renderTrainingHub(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                val spacing = GymSlutTheme.spacing
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GymSlutTheme.colors.background)
                ) {
                    GymSlutSubTabBar(
                        items = TrainingHubTab.entries.map { tab ->
                            GymSlutSubTabItem(id = tab.name, label = stringResource(tab.labelRes))
                        },
                        selectedId = TrainingHubTab.PLANS.name,
                        onSelect = {},
                        mode = GymSlutSubTabBarMode.SEGMENTED,
                        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
                    )
                    PlansScreenContent(
                        state = samplePlansState(),
                        onOpenPlan = {},
                        onActivatePlan = {},
                        onSavePlan = { _, _, _ -> },
                        onDeletePlan = {},
                        onClearFormError = {},
                        onClearFeedbackMessage = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("Planos").assertIsDisplayed()
        composeRule.onNodeWithText("ABC Hipertrofia").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderProgressHub(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                val spacing = GymSlutTheme.spacing
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GymSlutTheme.colors.background)
                ) {
                    GymSlutSubTabBar(
                        items = ProgressHubTab.entries.map { tab ->
                            GymSlutSubTabItem(
                                id = tab.name,
                                label = stringResource(tab.labelRes),
                                contentDescription = stringResource(tab.accessibleLabelRes)
                            )
                        },
                        selectedId = ProgressHubTab.HISTORY.name,
                        onSelect = {},
                        mode = GymSlutSubTabBarMode.SEGMENTED,
                        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
                    )
                    HistoryScreenContent(
                        state = sampleHistoryState(),
                        onOpenSessionDetail = {},
                        onOpenExerciseHistory = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("Histórico").assertIsDisplayed()
        composeRule.onNodeWithText("Treino A — Peito e Tríceps").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderHealthConnectPrivacyRationale(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                com.gymslut.app.feature.health.HealthConnectPrivacyRationaleScreen(onClose = {})
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderHealthScreen(mode: ThemeMode) {
        val sampleDate = LocalDate.of(2026, 12, 19)
        val zone = java.time.ZoneId.of("UTC")
        val dayMs = { offset: Long, h: Int ->
            sampleDate.minusDays(offset).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val metrics = (13 downTo 0).map { offset ->
            DailyHealthMetricEntity(
                dateEpochDay = sampleDate.minusDays(offset.toLong()).toEpochDay(),
                sleepDurationMinutes = if (offset % 3 == 0) 340 else 445,
                sleepStartEpochMs = dayMs(offset.toLong() + 1L, 23),
                sleepEndEpochMs = dayMs(offset.toLong(), 7),
                sleepDeepMinutes = 90,
                sleepRemMinutes = 95,
                sleepLightMinutes = 235,
                sleepAwakeMinutes = 25,
                stepsCount = if (offset < 7) 6_420 else 8_900,
                hydrationMl = if (offset < 7) 2_400 else 2_800,
                syncedAtEpochMs = dayMs(0L, 9)
            )
        }
        val insights = HealthInsightsCalculator.calculate(
            metrics = metrics,
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = listOf(com.gymslut.app.data.local.entity.BodyWeightEntity(1L, 80.0, dayMs(0L, 8))),
            today = sampleDate,
            zoneId = zone
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(true, true, true, true),
                        lastSyncEpochMs = dayMs(0L, 9),
                        insights = insights,
                        hasAnyMetrics = true,
                        zoneId = zone
                    )
                )
            }
        }
        composeRule.onNodeWithText("SONO").assertIsDisplayed()
        composeRule.onNodeWithText("HIDRATAÇÃO").performScrollTo()
        composeRule.onNodeWithText("HIDRATAÇÃO").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderTodayWithHealth(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                TodayScreenContent(
                    state = sampleTodayState().copy(
                        healthCardState = HealthTodayCardState(
                            sleepMinutes = 444,
                            stepsCount = 6_420,
                            hydrationMl = 2_400
                        )
                    ),
                    todayDietState = sampleMealTodaySummaryState(),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("ABC Hipertrofia").assertIsDisplayed()
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("Saúde. Sono:", substring = true))
        composeRule.onNodeWithContentDescription("Saúde. Sono:", substring = true).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderGamification(mode: ThemeMode, tab: GamificationTab) {
        val sampleDate = java.time.LocalDate.of(2026, 12, 19)
        val zone = java.time.ZoneId.of("America/Sao_Paulo")
        val dayMs = { daysAgo: Long ->
            sampleDate.minusDays(daysAgo).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = sampleDate,
                zoneId = zone,
                workoutSessions = listOf(
                    WorkoutSessionEntity(1L, workoutNameSnapshot = "Treino A", startedAtEpochMs = dayMs(0) - 3_600_000L, finishedAtEpochMs = dayMs(0)),
                    WorkoutSessionEntity(2L, workoutNameSnapshot = "Treino B", startedAtEpochMs = dayMs(1) - 3_600_000L, finishedAtEpochMs = dayMs(1)),
                    WorkoutSessionEntity(3L, workoutNameSnapshot = "Treino C", startedAtEpochMs = dayMs(2) - 3_600_000L, finishedAtEpochMs = dayMs(2))
                ),
                mealCheckIns = listOf(
                    com.gymslut.app.data.local.entity.MealCheckInEntity(1L, sampleDate.toEpochDay(), 1L, 1L, MealCheckInStatus.FOLLOWED_PLAN, 1L, dayMs(0)),
                    com.gymslut.app.data.local.entity.MealCheckInEntity(2L, sampleDate.toEpochDay(), 1L, 2L, MealCheckInStatus.SWAPPED_OPTION, 2L, dayMs(0))
                ),
                bodyWeights = listOf(
                    com.gymslut.app.data.local.entity.BodyWeightEntity(1L, 80.2, dayMs(0))
                )
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                GamificationScreenContent(
                    state = GamificationUiState(
                        isEnabled = true,
                        isLoading = false,
                        today = sampleDate,
                        snapshot = snapshot
                    ),
                    initialTab = tab
                )
            }
        }
        when (tab) {
            GamificationTab.OVERVIEW -> {
                composeRule.onNodeWithText("Nível ${snapshot.levelProgress.level}").assertIsDisplayed()
                composeRule.onNodeWithText(snapshot.levelProgress.rankTier.labelPtBr).assertIsDisplayed()
                composeRule.onNodeWithText("Próximos marcos").assertIsDisplayed()
            }
            GamificationTab.CONSISTENCY -> {
                composeRule.onNodeWithText("Sequência diária").assertIsDisplayed()
                composeRule.onNodeWithText("Semanas consistentes (Seg–Dom)").assertIsDisplayed()
                composeRule.onNodeWithText("XP por domínio (hoje vs teto diário)").assertIsDisplayed()
            }
            GamificationTab.ACHIEVEMENTS -> {
                composeRule.onNodeWithText("Em progresso").assertIsDisplayed()
                composeRule.onNodeWithText("Desbloqueadas").assertIsDisplayed()
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderTodayWithGamification(mode: ThemeMode) {
        val sampleDate = java.time.LocalDate.of(2026, 12, 19)
        val zone = java.time.ZoneId.of("America/Sao_Paulo")
        val dayMs = sampleDate.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = sampleDate,
                zoneId = zone,
                workoutSessions = listOf(
                    WorkoutSessionEntity(1L, workoutNameSnapshot = "Treino A", startedAtEpochMs = dayMs - 3_600_000L, finishedAtEpochMs = dayMs)
                ),
                bodyWeights = listOf(
                    com.gymslut.app.data.local.entity.BodyWeightEntity(1L, 80.2, dayMs)
                )
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                TodayScreenContent(
                    state = sampleTodayState().copy(
                        gamificationEnabled = true,
                        gamificationCardState = GamificationSummaryFormatter.toTodayCardState(snapshot)
                    ),
                    todayDietState = sampleMealTodaySummaryState(),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("ABC Hipertrofia").assertIsDisplayed()
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("Progresso e conquistas", substring = true))
        composeRule.onNodeWithContentDescription("Progresso e conquistas", substring = true).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun activeWorkoutMixedModesLargeFontDark() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    ActiveWorkoutScreenContent(
                        state = sampleMixedTrackingWorkoutState(),
                        timerState = RestTimerState(),
                        onWeightChange = { _, _ -> },
                        onRepsChange = { _, _ -> },
                        onToggleCompleted = { _, _ -> },
                        onAddExtraSet = {},
                        onRemoveSet = {},
                        onSubtractTimer15s = {},
                        onAddTimer15s = {},
                        onToggleTimerPause = {},
                        onSkipTimer = {},
                        onConfirmFinish = {},
                        onConfirmDiscard = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("Flexão de Braço").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderToday(
        mode: ThemeMode,
        adherenceTitle: String = "Aderência & Reavaliação",
        scrollViaLazyList: Boolean = false
    ) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                TodayScreenContent(
                    state = sampleTodayState(),
                    todayDietState = sampleMealTodaySummaryState(),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("ABC Hipertrofia").assertIsDisplayed()
        if (scrollViaLazyList) {
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(adherenceTitle))
        } else {
            composeRule.onNodeWithText(adherenceTitle).performScrollTo()
        }
        composeRule.onNodeWithText(adherenceTitle).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderActiveWorkout(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                ActiveWorkoutScreenContent(
                    state = sampleActiveWorkoutState(),
                    timerState = RestTimerState(
                        isActive = true,
                        exerciseName = "Supino reto com barra",
                        remainingSeconds = 75,
                        isPaused = false
                    ),
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }
        composeRule.onNodeWithText("01:15").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun samplePlansState(): PlansUiState = PlansUiState(
        plans = listOf(
            TrainingPlanEntity(1L, "ABC Hipertrofia", isActive = true, createdAtEpochMs = 1_730_000_000_000L),
            TrainingPlanEntity(2L, "Upper / Lower Força", isActive = false, createdAtEpochMs = 1_729_000_000_000L)
        )
    )

    private fun renderPlans(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                PlansScreenContent(
                    state = samplePlansState(),
                    onOpenPlan = {},
                    onActivatePlan = {},
                    onSavePlan = { _, _, _ -> },
                    onDeletePlan = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("ABC Hipertrofia").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderPlanDetail(mode: ThemeMode) {
        val plan = TrainingPlanEntity(1L, "ABC Hipertrofia", isActive = true, createdAtEpochMs = 1_730_000_000_000L)
        val templates = listOf(
            WorkoutTemplateEntity(10L, 1L, "Treino A — Peito e Tríceps", 0),
            WorkoutTemplateEntity(11L, 1L, "Treino B — Costas e Bíceps", 1),
            WorkoutTemplateEntity(12L, 1L, "Treino C — Pernas e Ombros", 2)
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                PlanDetailScreenContent(
                    state = PlanDetailUiState(
                        plan = plan,
                        templates = templates,
                        scheduleByDay = mapOf(
                            1 to 10L,
                            2 to 11L,
                            3 to null,
                            4 to 12L,
                            5 to 10L,
                            6 to 11L,
                            7 to null
                        )
                    ),
                    onOpenWorkoutEditor = {},
                    onActivatePlan = {},
                    onMoveWorkoutTemplate = { _, _ -> },
                    onSaveWorkoutTemplate = { _, _, _ -> },
                    onDeleteWorkoutTemplate = {},
                    onSetScheduleDay = { _, _ -> },
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Treinos da divisão").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderWorkoutEditor(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                WorkoutEditorScreenContent(
                    state = WorkoutEditorUiState(
                        template = WorkoutTemplateEntity(10L, 1L, "Treino A — Peito e Tríceps", 0),
                        workoutExercises = sampleExercises().mapIndexed { index, exercise ->
                            if (index == 0) exercise.copy(targetRepsMin = 6) else exercise
                        }
                    ),
                    onMoveExercise = { _, _ -> },
                    onRemoveExercise = {},
                    onUpdatePickerSearch = {},
                    onSelectPickerMuscle = {},
                    onAddExercise = { _, _, _, _, _, _, _, _, _ -> },
                    onUpdatePrescription = { _, _, _, _, _, _, _, _, _ -> },
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Supino reto com barra").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderCatalog(mode: ThemeMode) {
        val eq1 = EquipmentEntity(1L, "Banco reto + Barra", EquipmentCategory.FREE_WEIGHT)
        val eq2 = EquipmentEntity(2L, "Polia alta", EquipmentCategory.CABLE)
        val exercises = listOf(
            ExerciseWithEquipment(
                exercise = ExerciseEntity(
                    id = 100L,
                    name = "Supino reto com barra",
                    primaryMuscle = MuscleGroup.CHEST,
                    secondaryMuscle = MuscleGroup.TRICEPS,
                    equipmentId = 1L,
                    notes = "Escápulas retraídas"
                ),
                equipmentName = eq1.name,
                equipmentCategory = eq1.category
            ),
            ExerciseWithEquipment(
                exercise = ExerciseEntity(
                    id = 101L,
                    name = "Tríceps corda na polia",
                    primaryMuscle = MuscleGroup.TRICEPS,
                    equipmentId = 2L
                ),
                equipmentName = eq2.name,
                equipmentCategory = eq2.category
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                CatalogScreenContent(
                    state = CatalogUiState(
                        activeTab = CatalogTab.EXERCISES,
                        selectedMuscle = MuscleGroup.CHEST,
                        exercises = exercises,
                        allEquipment = listOf(eq1, eq2),
                        filteredEquipment = listOf(eq1, eq2),
                        academyDueCount = 4
                    ),
                    onSelectTab = {},
                    onUpdateSearchQuery = {},
                    onClearFilters = {},
                    onSelectMuscleFilter = {},
                    onSelectEquipmentFilter = {},
                    onSelectCategoryFilter = {},
                    onSaveEquipment = { _, _, _, _, _, _, _, _, _ -> },
                    onDeleteEquipment = {},
                    onSaveExercise = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteExercise = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Supino reto com barra").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderCatalogEquipment(mode: ThemeMode) {
        val eq1 = EquipmentEntity(1L, "Banco reto + Barra", EquipmentCategory.FREE_WEIGHT, notes = "Regulagem padrão")
        val eq2 = EquipmentEntity(2L, "Polia alta", EquipmentCategory.CABLE, notes = "Cabo regulado para puxada")
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                CatalogScreenContent(
                    state = CatalogUiState(
                        activeTab = CatalogTab.EQUIPMENT,
                        allEquipment = listOf(eq1, eq2),
                        filteredEquipment = listOf(eq1, eq2),
                        academyDueCount = 4
                    ),
                    onSelectTab = {},
                    onUpdateSearchQuery = {},
                    onClearFilters = {},
                    onSelectMuscleFilter = {},
                    onSelectEquipmentFilter = {},
                    onSelectCategoryFilter = {},
                    onSaveEquipment = { _, _, _, _, _, _, _, _, _ -> },
                    onDeleteEquipment = {},
                    onSaveExercise = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteExercise = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Banco reto + Barra").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun sampleHistoryState(): HistoryUiState {
        val eq1 = EquipmentEntity(1L, "Banco reto + Barra", EquipmentCategory.FREE_WEIGHT)
        return HistoryUiState(
            sessions = listOf(
                CompletedSessionCard(
                    sessionId = 1L,
                    workoutName = "Treino A — Peito e Tríceps",
                    startedAtEpochMs = 1_730_000_000_000L,
                    finishedAtEpochMs = 1_730_003_240_000L,
                    formattedDate = "27/10/2024 • 03:33",
                    formattedDuration = "54 min",
                    completedSetsCount = 12,
                    totalVolumeKg = 4820.5
                ),
                CompletedSessionCard(
                    sessionId = 2L,
                    workoutName = "Treino B — Costas e Bíceps",
                    startedAtEpochMs = 1_729_800_000_000L,
                    finishedAtEpochMs = 1_729_802_880_000L,
                    formattedDate = "24/10/2024 • 20:00",
                    formattedDuration = "48 min",
                    completedSetsCount = 14,
                    totalVolumeKg = 5310.0
                )
            ),
            catalogExercises = listOf(
                ExerciseWithEquipment(
                    exercise = ExerciseEntity(100L, "Supino reto com barra", MuscleGroup.CHEST, null, 1L),
                    equipmentName = eq1.name,
                    equipmentCategory = eq1.category
                )
            ),
            bodyWeightSummary = "98,8 kg • Tendência 7d: 99,40 kg",
            waistSummary = "93,0 cm • Tendência 7d: 93,50 cm",
            analytics = WorkoutAnalyticsSummary(
                currentWeek = WorkoutPeriodSummary(2, 12, 3_240, 4_820.5),
                previousWeek = WorkoutPeriodSummary(1, 10, 2_880, 4_370.5),
                last30DaysSessions = 8,
                activeWeekStreak = 3,
                setsByMuscle = mapOf(MuscleGroup.CHEST to 12)
            ),
            muscleDistribution7d = mapOf(MuscleGroup.CHEST to 12),
            muscleDistribution30d = mapOf(MuscleGroup.CHEST to 28, MuscleGroup.BACK to 16)
        )
    }

    private fun renderHistory(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                HistoryScreenContent(
                    state = sampleHistoryState(),
                    onOpenSessionDetail = {},
                    onOpenExerciseHistory = {}
                )
            }
        }
        composeRule.onNodeWithText("Treino A — Peito e Tríceps").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderSessionDetail(mode: ThemeMode) {
        val session = WorkoutSessionEntity(
            id = 1L,
            planId = 1L,
            workoutTemplateId = 10L,
            workoutNameSnapshot = "Treino A — Peito e Tríceps",
            startedAtEpochMs = 1_730_000_000_000L,
            finishedAtEpochMs = 1_730_003_240_000L
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                SessionDetailScreenContent(
                    state = SessionDetailUiState(
                        session = session,
                        groups = listOf(
                            SessionExerciseGroup(
                                exerciseOrderIndex = 0,
                                exerciseId = 100L,
                                exerciseName = "Supino reto com barra",
                                equipmentName = "Banco reto + Barra",
                                sets = listOf(
                                    SessionSetEntity(1L, 1L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 1, 80.0, 10, true),
                                    SessionSetEntity(2L, 1L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 2, 82.5, 8, true),
                                    SessionSetEntity(3L, 1L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 3, 82.5, 8, false)
                                )
                            )
                        ),
                        totalVolumeKg = 1460.0,
                        comparison = SessionComparison(320.0, 2),
                        prExerciseIds = setOf(100L),
                        prCount = 2
                    ),
                    onOpenExerciseHistory = {},
                    onDeleteSession = {}
                )
            }
        }
        composeRule.onNodeWithText("Excluir sessão do histórico").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderExerciseHistory(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                ExerciseHistoryScreenContent(
                    state = ExerciseHistoryUiState(
                        exerciseName = "Supino reto com barra",
                        equipmentName = "Banco reto + Barra",
                        trackingType = ExerciseTrackingType.WEIGHT_REPS,
                        personalRecords = listOf(
                            ExercisePrRecord(ExerciseHistoryMetric.MAX_LOAD, 82.5, 1L, 1_730_000_000_000L),
                            ExercisePrRecord(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX, 104.5, 1L, 1_730_000_000_000L),
                            ExercisePrRecord(ExerciseHistoryMetric.MAX_SET_VOLUME, 800.0, 1L, 1_730_000_000_000L),
                            ExercisePrRecord(ExerciseHistoryMetric.SESSION_VOLUME, 1_460.0, 1L, 1_730_000_000_000L)
                        ),
                        chartMetrics = listOf(
                            ExerciseHistoryMetric.MAX_LOAD,
                            ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX,
                            ExerciseHistoryMetric.SESSION_VOLUME
                        ),
                        selectedChartMetric = ExerciseHistoryMetric.MAX_LOAD,
                        chartPoints = listOf(
                            ExerciseProgressPoint(2L, 1_729_400_000_000L, 80.0),
                            ExerciseProgressPoint(1L, 1_730_000_000_000L, 82.5)
                        ),
                        entries = listOf(
                            ExerciseSessionHistoryCard(
                                sessionId = 1L,
                                workoutName = "Treino A",
                                formattedDate = "27/10/2024",
                                isPersonalRecord = true,
                                sessionSummary = "Volume 1.460 kg",
                                sets = listOf(
                                    ExerciseHistoryRow(1L, "Treino A", 1_730_000_000_000L, 1_730_003_240_000L, "Supino reto com barra", "Banco reto + Barra", 1, 80.0, 10, true),
                                    ExerciseHistoryRow(1L, "Treino A", 1_730_000_000_000L, 1_730_003_240_000L, "Supino reto com barra", "Banco reto + Barra", 2, 82.5, 8, true)
                                )
                            ),
                            ExerciseSessionHistoryCard(
                                sessionId = 2L,
                                workoutName = "Treino A",
                                formattedDate = "20/10/2024",
                                sessionSummary = "Volume 1.400 kg",
                                sets = listOf(
                                    ExerciseHistoryRow(2L, "Treino A", 1_729_400_000_000L, 1_729_403_240_000L, "Supino reto com barra", "Banco reto + Barra", 1, 77.5, 10, true),
                                    ExerciseHistoryRow(2L, "Treino A", 1_729_400_000_000L, 1_729_403_240_000L, "Supino reto com barra", "Banco reto + Barra", 2, 80.0, 8, true)
                                )
                            )
                        )
                    )
                )
            }
        }
        composeRule.onNodeWithText("Supino reto com barra").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderSettings(
        mode: ThemeMode,
        appearanceTitle: String = "Aparência",
        gamificationTitle: String = "Gamificação (XP, níveis e streaks)",
        exportBackupTitle: String = "Exportar backup (.zip)",
        telemetryTitle: String = "Telemetria de uso",
        footerText: String = "Local-first • sync R2 opcional • MIT License"
    ) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                SettingsScreenContent(
                    state = SettingsUiState(
                        themeMode = mode,
                        workoutPreferences = WorkoutPreferences(
                            keepScreenOn = true,
                            hapticFeedbackEnabled = true,
                            autoStartRestTimer = true,
                            restTimerVibrationEnabled = false
                        )
                    ),
                    onSelectThemeMode = {},
                    onSetKeepScreenOn = {},
                    onSetHapticFeedbackEnabled = {},
                    onSetAutoStartRestTimer = {},
                    onSetRestTimerVibrationEnabled = {},
                    onExportBackupClick = {},
                    onRestoreBackupClick = {},
                    onConfirmRestore = {},
                    onCancelRestore = {},
                    onClearFeedback = {}
                )
            }
        }
        composeRule.onNodeWithText(appearanceTitle).assertIsDisplayed()
        composeRule.onNodeWithText(gamificationTitle).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(exportBackupTitle).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(telemetryTitle).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(footerText).performScrollTo().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderBodyWeight(mode: ThemeMode) {
        val baseDate = LocalDate.of(2026, 12, 7)
        val dailyPoints = listOf(
            BodyWeightDailyPoint(baseDate.minusDays(6), 1L, 100.0, 1_733_000_000_000L, null, 1),
            BodyWeightDailyPoint(baseDate.minusDays(5), 2L, 99.8, 1_733_086_400_000L, 99.9, 2),
            BodyWeightDailyPoint(baseDate.minusDays(4), 3L, 99.6, 1_733_172_800_000L, 99.8, 3),
            BodyWeightDailyPoint(baseDate.minusDays(3), 4L, 99.4, 1_733_259_200_000L, 99.7, 4),
            BodyWeightDailyPoint(baseDate.minusDays(2), 5L, 99.2, 1_733_345_600_000L, 99.6, 5),
            BodyWeightDailyPoint(baseDate.minusDays(1), 6L, 99.0, 1_733_432_000_000L, 99.5, 6),
            BodyWeightDailyPoint(baseDate, 7L, 98.8, 1_733_518_400_000L, 99.4, 7)
        )
        val entries = listOf(
            BodyWeightEntryItem(
                id = 8L,
                weightKg = 99.3,
                formattedWeight = "99,3 kg",
                measuredAtEpochMs = 1_733_565_200_000L,
                date = baseDate,
                time = LocalTime.of(20, 15),
                formattedDateTime = "07/12/2026 • 20:15",
                isDayRepresentative = false,
                hasMultipleOnSameDay = true
            ),
            BodyWeightEntryItem(
                id = 7L,
                weightKg = 98.8,
                formattedWeight = "98,8 kg",
                measuredAtEpochMs = 1_733_518_400_000L,
                date = baseDate,
                time = LocalTime.of(7, 15),
                formattedDateTime = "07/12/2026 • 07:15",
                isDayRepresentative = true,
                hasMultipleOnSameDay = true
            ),
            BodyWeightEntryItem(
                id = 6L,
                weightKg = 99.0,
                formattedWeight = "99 kg",
                measuredAtEpochMs = 1_733_432_000_000L,
                date = baseDate.minusDays(1),
                time = LocalTime.of(7, 10),
                formattedDateTime = "06/12/2026 • 07:10",
                isDayRepresentative = true,
                hasMultipleOnSameDay = false
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                BodyWeightScreenContent(
                    state = BodyWeightUiState(
                        effectiveToday = baseDate,
                        dailyPoints = dailyPoints,
                        entries = entries,
                        latestWeightLabel = "98,8 kg",
                        latestDateLabel = "07/12/2026",
                        latestTrendLabel = "99,40 kg",
                        deltaLabel = "-0,2 kg",
                        validDaysCount = 7
                    ),
                    onSaveWeight = { _, _, _, _, _ -> },
                    onDeleteWeight = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Evolução e tendência (7 dias)").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderWaistMeasurement(mode: ThemeMode) {
        val baseDate = LocalDate.of(2026, 12, 7)
        val waistPoints = listOf(
            DailyMeasurementPoint(baseDate.minusDays(6), 1L, 94.0, 1_733_000_000_000L, null, 1),
            DailyMeasurementPoint(baseDate.minusDays(5), 2L, 93.8, 1_733_086_400_000L, 93.9, 2),
            DailyMeasurementPoint(baseDate.minusDays(3), 4L, 93.6, 1_733_259_200_000L, 93.8, 3),
            DailyMeasurementPoint(baseDate.minusDays(2), 5L, 93.4, 1_733_345_600_000L, 93.7, 4),
            DailyMeasurementPoint(baseDate.minusDays(1), 6L, 93.2, 1_733_432_000_000L, 93.6, 5),
            DailyMeasurementPoint(baseDate, 7L, 93.0, 1_733_518_400_000L, 93.5, 6)
        )
        val waistEntries = listOf(
            WaistEntryItem(
                id = 3L,
                circumferenceCm = 94.3,
                formattedWaist = "94,3 cm",
                measuredAtEpochMs = 1_733_129_600_000L,
                date = baseDate.minusDays(5),
                time = LocalTime.of(19, 30),
                formattedDateTime = "02/12/2026 • 19:30",
                isDayRepresentative = false,
                hasMultipleOnSameDay = true
            ),
            WaistEntryItem(
                id = 7L,
                circumferenceCm = 93.0,
                formattedWaist = "93 cm",
                measuredAtEpochMs = 1_733_518_400_000L,
                date = baseDate,
                time = LocalTime.of(7, 30),
                formattedDateTime = "07/12/2026 • 07:30",
                isDayRepresentative = true,
                hasMultipleOnSameDay = false
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                BodyWeightScreenContent(
                    state = BodyWeightUiState(
                        selectedTab = BodyMeasurementTab.WAIST,
                        effectiveToday = baseDate,
                        waistDailyPoints = waistPoints,
                        waistEntries = waistEntries,
                        latestWaistLabel = "93 cm",
                        latestWaistDateLabel = "07/12/2026",
                        latestWaistTrendLabel = "93,50 cm",
                        waistDeltaLabel = "-0,2 cm",
                        waistSeriesDeltaLabel = "-1 cm",
                        waistValidDaysCount = 6
                    ),
                    onSaveWeight = { _, _, _, _, _ -> },
                    onDeleteWeight = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }
        composeRule.onNodeWithText("Cintura do dia").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderMealPlanDetailTargets(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                MealPlanDetailScreenContent(
                    state = MealPlanDetailUiState(
                        plan = MealPlanEntity(
                            id = 1L,
                            name = "Plano Cutting",
                            isActive = true,
                            targetKcal = 2_100.0,
                            targetProteinGrams = 165.0,
                            targetCarbsGrams = 220.0,
                            targetFatGrams = 65.0
                        ),
                        targetComparisonSummary = NutritionSummary(
                            kcal = 2_025.0,
                            proteinGrams = 158.0,
                            carbsGrams = 214.0,
                            fatGrams = 62.0
                        ),
                        targetComparisonIsComplete = true,
                        selectedDay = 2,
                        targetComparisonIsDailyMenu = true
                    ),
                    onEditOption = { _, _ -> },
                    onConsumeBanner = {},
                    onAddSlot = { _, _ -> },
                    onDeleteSlot = {},
                    onAdjustOccurrences = { _, _ -> },
                    onSwapOccurrence = { _, _ -> },
                    onDuplicateOption = { _, _ -> },
                    onDeleteOption = {}
                )
            }
        }
        composeRule.onNodeWithText("Metas diárias").assertIsDisplayed()
        composeRule.onNodeWithText("Cardápio de Terça-feira").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderMealsHubPlansWithTargets(
        mode: ThemeMode,
        targetSummaryText: String = "Meta: 2100 kcal • 165g P",
        adherenceTitle: String = "Aderência & Reavaliação"
    ) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                androidx.compose.foundation.layout.Column {
                    MealTodaySummaryCard(
                        state = sampleMealTodaySummaryState(),
                        onClick = {},
                        onCheckIn = { _, _, _ -> }
                    )
                    MealPlansListContent(
                        state = MealPlansUiState(
                            plans = listOf(
                                MealPlanEntity(
                                    id = 1L,
                                    name = "Plano Cutting",
                                    isActive = true,
                                    notes = "Cardápio com metas definidas",
                                    targetKcal = 2_100.0,
                                    targetProteinGrams = 165.0
                                ),
                                MealPlanEntity(id = 2L, name = "Plano flexível")
                            ),
                        ),
                        onOpenMealPlan = {},
                        onClearEditorError = {},
                        onConsumeBanner = {},
                        onSavePlan = { _, _, _, _, _ -> },
                        onActivatePlan = {},
                        onDeletePlan = {},
                        modifier = androidx.compose.ui.Modifier.weight(1f)
                    )
                }
            }
        }
        composeRule.onNodeWithText(targetSummaryText).assertIsDisplayed()
        composeRule.onNodeWithText(adherenceTitle).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun sampleMealTodaySummaryState() = MealTodaySummaryState(
        plan = MealPlanEntity(
            id = 20L,
            name = "Plano Cutting",
            isActive = true,
            targetKcal = 2_100.0
        ),
        entries = listOf(
            MealTodayEntry(
                slot = MealSlotEntity(
                    id = 30L,
                    mealPlanId = 20L,
                    mealType = MealType.BREAKFAST,
                    label = "Café da manhã",
                    orderIndex = 0
                ),
                scheduledOption = MealOptionEntity(
                    id = 40L,
                    mealSlotId = 30L,
                    name = "Iogurte e aveia",
                    orderIndex = 0
                ),
                options = listOf(
                    MealOptionEntity(id = 40L, mealSlotId = 30L, name = "Iogurte e aveia", orderIndex = 0),
                    MealOptionEntity(id = 41L, mealSlotId = 30L, name = "Ovos e pão", orderIndex = 1)
                ),
                status = MealCheckInStatus.SWAPPED_OPTION,
                followedOptionId = 41L,
                nutritionByOptionId = emptyMap()
            )
        ),
        actualNutrition = NutritionSummary(420.0, 25.0, 48.0, 12.0),
        actualNutritionComplete = true,
        adherence = DietAdherenceAndReview(
            last7Days = DietAdherenceWindow(7, 82.0, 9, 11, 6),
            last14Days = DietAdherenceWindow(14, 78.0, 18, 23, 11),
            last28Days = DietAdherenceWindow(28, 80.0, 36, 45, 20),
            review = DietReview(
                message = "Ritmo alinhado ao objetivo — mantenha o plano atual.",
                weightChangePercentPerWeek = -0.5,
                waistChangeCmPerWeek = -0.4
            )
        )
    )

    private fun sampleTodayState(): TodayUiState {
        val plan = TrainingPlanEntity(1L, "ABC Hipertrofia", isActive = true, createdAtEpochMs = 1_730_000_000_000L)
        val templateA = WorkoutTemplateEntity(10L, 1L, "Treino A — Peito e Tríceps", 0)
        return TodayUiState(
            activePlan = plan,
            todayDayOfWeek = 1,
            weekDays = listOf(
                WeekDaySummary(1, "Seg", isToday = true, workoutName = "Treino A"),
                WeekDaySummary(2, "Ter", isToday = false, workoutName = "Treino B"),
                WeekDaySummary(3, "Qua", isToday = false, workoutName = null),
                WeekDaySummary(4, "Qui", isToday = false, workoutName = "Treino C"),
                WeekDaySummary(5, "Sex", isToday = false, workoutName = "Treino A"),
                WeekDaySummary(6, "Sáb", isToday = false, workoutName = "Treino B"),
                WeekDaySummary(7, "Dom", isToday = false, workoutName = null)
            ),
            scheduledTemplate = templateA,
            scheduledExercises = sampleExercises(),
            allTemplates = listOf(templateA),
            inProgressSession = WorkoutSessionEntity(
                id = 99L,
                planId = 1L,
                workoutTemplateId = 10L,
                workoutNameSnapshot = "Treino A — Peito e Tríceps",
                startedAtEpochMs = 1_730_000_000_000L
            ),
            bodyWeightSummary = "98,8 kg • Tendência 7d: 99,40 kg",
            waistSummary = "93,0 cm • Tendência 7d: 93,50 cm",
            academyDueCount = 4
        )
    }

    private fun renderAcademyDashboard(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                AcademyDashboardScreenContent(
                    state = AcademyDashboardUiState(
                        isLoading = false,
                        stats = AcademyDashboardStats(
                            totalActiveCards = 291,
                            dueCount = 4,
                            newAvailableToday = 5,
                            newReviewedToday = 0,
                            dailyNewLimit = 5,
                            learnedCount = 42,
                            learningCount = 6,
                            newTotalCount = 243,
                            desiredRetention = 0.90,
                            observedAccuracy = 0.84,
                            totalReviewCount = 50,
                            passedReviewCount = 42,
                            categoryProgress = listOf(
                                AcademyCategoryProgress(AcademyCardCategory.EQUIPMENT, "Aparelhos", 55, 18, 2, 2),
                                AcademyCategoryProgress(AcademyCardCategory.EXERCISE, "Exercícios", 118, 14, 2, 1),
                                AcademyCategoryProgress(AcademyCardCategory.MUSCLE_GROUP, "Grupos Musculares", 118, 10, 2, 1)
                            )
                        ),
                        nextWorkoutHint = "Treino A — Peito e Tríceps"
                    ),
                    onStartStudy = {},
                    onOpenSettings = {}
                )
            }
        }
        composeRule.onNodeWithText("Estudar agora (9)").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderAcademyStudy(mode: ThemeMode, revealed: Boolean) {
        val sampleCard = AcademyStudyCardUi(
            cardId = 1L,
            stableKey = "exercise:100:exercise",
            state = AcademyCardState.REVIEW,
            requestKey = "snapshot-req-1",
            content = AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = "Exercícios",
                questionTitle = "Identifique o exercício",
                isTextFallbackMode = true,
                fallbackClues = listOf(
                    "Músculo principal: Peito",
                    "Músculo secundário: Tríceps",
                    "Aparelho: Banco Regulável",
                    "Rastreamento: Carga × Repetições",
                    "Dica: Escápulas retraídas e descida controlada até a linha do peito"
                ),
                answerTitle = "Supino Inclinado com Halteres",
                answerDetails = listOf(
                    "Músculo principal: Peito",
                    "Músculo secundário: Tríceps",
                    "Aparelho: Banco Regulável",
                    "Rastreamento: Carga × Repetições"
                )
            ),
            ratingOptions = listOf(
                AcademyRatingOptionUi(AcademyRating.AGAIN, "Errei", "10 min"),
                AcademyRatingOptionUi(AcademyRating.HARD, "Difícil", "2 dias"),
                AcademyRatingOptionUi(AcademyRating.GOOD, "Bom", "6 dias"),
                AcademyRatingOptionUi(AcademyRating.EASY, "Fácil", "14 dias")
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                AcademyStudyScreenContent(
                    state = AcademyStudyUiState(
                        isLoading = false,
                        currentCard = sampleCard,
                        isAnswerRevealed = revealed,
                        remainingDueCount = 4,
                        remainingNewCount = 5
                    ),
                    onRevealAnswer = {},
                    onSubmitRating = {}
                )
            }
        }
        if (revealed) {
            composeRule.onNodeWithText("Supino Inclinado com Halteres").performScrollTo().assertIsDisplayed()
        } else {
            composeRule.onNodeWithText("Mostrar resposta").assertIsDisplayed()
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderAcademySettings(mode: ThemeMode) {
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                AcademySettingsScreenContent(
                    state = AcademySettingsUiState(
                        dailyNewLimit = 10,
                        desiredRetentionPercent = 90
                    ),
                    onSetDailyNewLimit = {},
                    onStepDailyNewLimit = {},
                    onSetDesiredRetentionPercent = {},
                    onStepDesiredRetentionPercent = {},
                    onResetDefaults = {}
                )
            }
        }
        composeRule.onNodeWithText("Cartões novos por dia").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    private fun sampleExercises(): List<WorkoutExerciseDetail> = listOf(
        WorkoutExerciseDetail(1L, 10L, 100L, 0, 4, 8, 90, "Supino reto com barra", "Banco reto + Barra"),
        WorkoutExerciseDetail(2L, 10L, 101L, 1, 3, 12, 60, "Crucifixo inclinado", "Halteres"),
        WorkoutExerciseDetail(3L, 10L, 102L, 2, 3, 12, 60, "Tríceps corda na polia", "Polia alta")
    )

    private fun sampleActiveWorkoutState(): ActiveWorkoutUiState = ActiveWorkoutUiState(
        session = WorkoutSessionEntity(
            id = 99L,
            planId = 1L,
            workoutTemplateId = 10L,
            workoutNameSnapshot = "Treino A — Peito e Tríceps",
            startedAtEpochMs = 1_730_000_000_000L
        ),
        exerciseGroups = listOf(
            ActiveExerciseGroup(
                exerciseOrderIndex = 0,
                exerciseId = 100L,
                exerciseName = "Supino reto com barra",
                equipmentName = "Banco reto + Barra",
                restSeconds = 90,
                sets = listOf(
                    SessionSetEntity(1L, 99L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 1, 100.0, 10, true),
                    SessionSetEntity(2L, 99L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 2, 122.5, 8, false),
                    SessionSetEntity(3L, 99L, 100L, "Supino reto com barra", "Banco reto + Barra", 0, 3, 122.5, 8, false)
                ),
                progressionBySetId = mapOf(
                    1L to WorkoutSetProgressionEvaluator.SetProgression(
                        previousSummary = "97,5 kg × 10",
                        deltaLabel = "+2,5 kg",
                        isPr = true,
                        prReasonLabel = "carga"
                    ),
                    2L to WorkoutSetProgressionEvaluator.SetProgression("120 kg × 8", null, false, null),
                    3L to WorkoutSetProgressionEvaluator.SetProgression("115 kg × 8", null, false, null)
                ),
                targetSets = 3,
                targetReps = 12,
                targetRepsMin = 8,
                progressionSuggestion = ProgressionSuggestionEngine.Suggestion(
                    suggestedWeightKg = 125.0,
                    suggestedReps = 8,
                    guidance = ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD
                )
            ),
            ActiveExerciseGroup(
                exerciseOrderIndex = 1,
                exerciseId = 102L,
                exerciseName = "Tríceps corda na polia",
                equipmentName = "Polia alta",
                restSeconds = 60,
                sets = listOf(
                    SessionSetEntity(4L, 99L, 102L, "Tríceps corda na polia", "Polia alta", 1, 1, 35.0, 12, false)
                )
            )
        )
    )

    private fun sampleMixedTrackingWorkoutState(): ActiveWorkoutUiState = ActiveWorkoutUiState(
        session = WorkoutSessionEntity(
            id = 100L,
            planId = 1L,
            workoutTemplateId = 10L,
            workoutNameSnapshot = "Treino Misto — 4 Modos",
            startedAtEpochMs = 1_730_000_000_000L
        ),
        exerciseGroups = listOf(
            ActiveExerciseGroup(
                exerciseOrderIndex = 0,
                exerciseId = 201L,
                exerciseName = "Flexão de Braço",
                equipmentName = "Peso Corporal",
                restSeconds = 60,
                trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
                sets = listOf(
                    SessionSetEntity(
                        10L, 100L, 201L, "Flexão de Braço", "Peso Corporal", 0, 1,
                        weightKg = 0.0, reps = 15, completed = true,
                        trackingTypeSnapshot = ExerciseTrackingType.BODYWEIGHT_REPS
                    )
                )
            ),
            ActiveExerciseGroup(
                exerciseOrderIndex = 1,
                exerciseId = 202L,
                exerciseName = "Prancha Isométrica",
                equipmentName = "Peso Corporal",
                restSeconds = 45,
                trackingType = ExerciseTrackingType.DURATION,
                sets = listOf(
                    SessionSetEntity(
                        11L, 100L, 202L, "Prancha Isométrica", "Peso Corporal", 1, 1,
                        weightKg = 0.0, reps = 1, completed = false,
                        trackingTypeSnapshot = ExerciseTrackingType.DURATION, durationSeconds = 45
                    )
                )
            ),
            ActiveExerciseGroup(
                exerciseOrderIndex = 2,
                exerciseId = 203L,
                exerciseName = "Caminhada / Trote na Esteira",
                equipmentName = "Esteira",
                restSeconds = 0,
                trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                sets = listOf(
                    SessionSetEntity(
                        12L, 100L, 203L, "Caminhada / Trote na Esteira", "Esteira", 2, 1,
                        weightKg = 0.0, reps = 1, completed = false,
                        trackingTypeSnapshot = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
                        durationSeconds = 1200, distanceKm = 2.5
                    )
                )
            )
        )
    )

    private fun renderShoppingList(themeMode: ThemeMode) {
        val sampleFood = com.gymslut.app.data.local.entity.FoodItemEntity(
            id = 1L,
            stableKey = "frango",
            name = "Peito de Frango",
            category = com.gymslut.app.data.local.entity.FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
            referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
            kcal = 110.0,
            proteinGrams = 23.0,
            carbsGrams = 0.0,
            fatGrams = 2.0
        )
        val riceFood = sampleFood.copy(
            id = 2L,
            stableKey = "arroz",
            name = "Arroz Branco",
            category = com.gymslut.app.data.local.entity.FoodCategory.CARB,
            kcal = 130.0,
            proteinGrams = 2.7,
            carbsGrams = 28.0,
            fatGrams = 0.3
        )
        val state = com.gymslut.app.feature.meals.ShoppingListUiState(
            activePlanName = "Dieta Hipertrofia",
            periodWeeks = 1,
            listResult = com.gymslut.app.core.meals.ShoppingListResult(
                periodWeeks = 1,
                hasPlannedFrequencies = true,
                essentialItems = listOf(
                    com.gymslut.app.core.meals.ShoppingListItem(
                        entryKey = "frango:RAW:G",
                        food = sampleFood,
                        priority = com.gymslut.app.data.local.entity.ShoppingPriority.ESSENTIAL,
                        portions = listOf(
                            com.gymslut.app.core.meals.ShoppingPortion(
                                quantity = 1200.0,
                                unit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                                prepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW
                            )
                        ),
                        hasPendingConversion = false,
                        checked = false
                    ),
                    com.gymslut.app.core.meals.ShoppingListItem(
                        entryKey = "arroz:RAW:G",
                        food = riceFood,
                        priority = com.gymslut.app.data.local.entity.ShoppingPriority.ESSENTIAL,
                        portions = listOf(
                            com.gymslut.app.core.meals.ShoppingPortion(
                                quantity = 900.0,
                                unit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                                prepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW
                            )
                        ),
                        hasPendingConversion = false,
                        checked = true
                    )
                ),
                optionalPlannedItems = emptyList(),
                manualOptionalItems = emptyList()
            ),
            catalogFoods = listOf(sampleFood, riceFood)
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = themeMode) {
                com.gymslut.app.feature.meals.ShoppingListScreenContent(
                    state = state,
                    onSelectPeriod = {},
                    onPickerSearchChange = {},
                    onPickerCategorySelect = {},
                    onResetPickerFilters = {},
                    onConsumeBanner = {},
                    onTogglePlannedChecked = { _, _ -> },
                    onTogglePriority = { _, _ -> },
                    onAddManualItem = { _, _, _, _ -> },
                    onToggleManualChecked = { _, _ -> },
                    onRemoveManualItem = {},
                    onStartNewTrip = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderMealBudget(themeMode: ThemeMode) {
        val slot = MealSlotEntity(
            id = 1L,
            mealPlanId = 1L,
            mealType = MealType.LUNCH,
            label = "Almoço",
            orderIndex = 0
        )
        val option = MealOptionEntity(
            id = 1L,
            mealSlotId = 1L,
            name = "Arroz e Frango",
            orderIndex = 0,
            occurrencesPerWeek = 7
        )
        val state = com.gymslut.app.feature.meals.MealBudgetUiState(
            activePlanName = "Dieta Hipertrofia",
            monthlyDaysInput = "30",
            projection = com.gymslut.app.core.meals.MealPlanBudgetProjection(
                weeklyTotalBrl = java.math.BigDecimal("142.50"),
                biweeklyTotalBrl = java.math.BigDecimal("285.00"),
                monthlyDays = 30,
                monthlyTotalBrl = java.math.BigDecimal("610.71"),
                isPartial = false,
                missingItems = emptyList(),
                slots = listOf(
                    com.gymslut.app.core.meals.MealSlotBudget(
                        slot = slot,
                        options = listOf(
                            com.gymslut.app.core.meals.MealOptionBudget(
                                option = option,
                                totalCostBrl = java.math.BigDecimal("20.36"),
                                isPartial = false,
                                missingItems = emptyList(),
                                itemCosts = emptyList()
                            )
                        ),
                        weeklyTotalBrl = java.math.BigDecimal("142.50"),
                        isPartial = false
                    )
                )
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = themeMode) {
                com.gymslut.app.feature.meals.MealBudgetScreenContent(
                    state = state,
                    onMonthlyDaysChange = {},
                    onSelectDaysPreset = {},
                    onOpenFood = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderFoodCatalog(themeMode: ThemeMode) {
        val chicken = com.gymslut.app.data.local.entity.FoodItemEntity(
            id = 1L,
            stableKey = "frango",
            name = "Peito de Frango",
            category = com.gymslut.app.data.local.entity.FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
            referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
            kcal = 110.0,
            proteinGrams = 23.0,
            carbsGrams = 0.0,
            fatGrams = 2.0
        )
        val rice = chicken.copy(
            id = 2L,
            stableKey = "arroz",
            name = "Arroz Branco",
            category = com.gymslut.app.data.local.entity.FoodCategory.CARB,
            kcal = 130.0,
            proteinGrams = 2.7,
            carbsGrams = 28.0,
            fatGrams = 0.3
        )
        val state = com.gymslut.app.feature.meals.FoodCatalogUiState(
            allFoods = listOf(chicken, rice),
            filteredFoods = listOf(chicken, rice),
            pricesByFoodId = mapOf(
                1L to com.gymslut.app.data.local.entity.FoodPriceEntity(
                    foodItemId = 1L,
                    priceCents = 2290L,
                    packageQuantity = 1000.0,
                    packageUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                    packagePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW
                )
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = themeMode) {
                com.gymslut.app.feature.meals.FoodCatalogScreenContent(
                    state = state,
                    onSearchChange = {},
                    onSelectCategory = {},
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteFood = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderMealOptionEditor(themeMode: ThemeMode) {
        val chicken = com.gymslut.app.data.local.entity.FoodItemEntity(
            id = 1L,
            stableKey = "frango",
            name = "Peito de Frango",
            category = com.gymslut.app.data.local.entity.FoodCategory.PROTEIN,
            referenceQuantity = 100.0,
            referenceUnit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
            referencePrepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
            kcal = 110.0,
            proteinGrams = 23.0,
            carbsGrams = 0.0,
            fatGrams = 2.0
        )
        val itemNutrition = NutritionSummary(kcal = 198.0, proteinGrams = 41.4, carbsGrams = 0.0, fatGrams = 3.6)
        val state = com.gymslut.app.feature.meals.MealOptionEditorUiState(
            isEditing = true,
            slotLabel = "Almoço",
            name = "Arroz e Frango",
            occurrencesText = "5",
            prepTimeText = "25",
            practicality = com.gymslut.app.data.local.entity.MealPracticality.MODERATE,
            items = listOf(
                com.gymslut.app.feature.meals.MealOptionEditorItemUi(
                    localId = 1L,
                    food = chicken,
                    quantityText = "180",
                    unit = com.gymslut.app.data.local.entity.FoodUnit.GRAM,
                    prepState = com.gymslut.app.data.local.entity.FoodPrepState.RAW,
                    nutritionResult = com.gymslut.app.core.meals.FoodNutritionResult.Success(
                        summary = itemNutrition,
                        equivalentReferenceQuantity = 180.0
                    )
                )
            ),
            previewNutrition = com.gymslut.app.core.meals.MealOptionNutrition(
                totalSummary = itemNutrition,
                isComplete = true,
                unavailableItems = emptyList(),
                itemBreakdowns = emptyList()
            ),
            allFoods = listOf(chicken),
            catalogFoods = listOf(chicken)
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = themeMode) {
                com.gymslut.app.feature.meals.MealOptionEditorScreenContent(
                    state = state,
                    onNameChange = {},
                    onOccurrencesChange = {},
                    onPrepTimeChange = {},
                    onPracticalityChange = {},
                    onYieldServingsChange = {},
                    onNotesChange = {},
                    onPickerSearchChange = {},
                    onPickerCategorySelect = {},
                    onResetPickerFilters = {},
                    onAddFood = {},
                    onItemQuantityChange = { _, _ -> },
                    onItemUnitChange = { _, _ -> },
                    onItemPrepStateChange = { _, _ -> },
                    onRemoveItem = {},
                    onSave = {}
                )
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun aiPromptSheetDark() = renderAiPromptSheet(ThemeMode.DARK, emptyWindow = false)

    @Test
    fun aiPromptSheetLight() = renderAiPromptSheet(ThemeMode.LIGHT, emptyWindow = false)

    @Test
    fun aiPromptSheetEmptyDark() = renderAiPromptSheet(ThemeMode.DARK, emptyWindow = true)

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
    fun aiPromptSheetEnDark() = renderAiPromptSheet(ThemeMode.DARK, emptyWindow = false)

    @Test
    @Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h800dp-xhdpi", fontScale = 1.5f)
    fun aiPromptSheetLargeFontDark() = renderAiPromptSheet(ThemeMode.DARK, emptyWindow = false)

    private fun renderAiPromptSheet(mode: ThemeMode, emptyWindow: Boolean) {
        val stats = if (emptyWindow) {
            com.gymslut.app.core.workout.AiPromptPreviewStats(0, 0, 0)
        } else {
            com.gymslut.app.core.workout.AiPromptPreviewStats(12, 184, 1)
        }
        composeRule.setContent {
            GymSlutTheme(themeMode = mode) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .background(GymSlutTheme.colors.surfaceContainerHigh)
                        .padding(top = GymSlutTheme.spacing.lg)
                ) {
                    com.gymslut.app.feature.plans.AiPromptSheetContent(
                        options = com.gymslut.app.core.workout.AiPromptOptions(),
                        previewStats = stats,
                        activePlanName = "ABC Hipertrofia",
                        onSelectWindow = {},
                        onToggleIncludeActivePlan = {},
                        onToggleIncludeLoadAndSignals = {},
                        onCopyPrompt = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
