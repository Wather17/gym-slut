package com.gymslut.app.feature.meals

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.meals.ShoppingListResult
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.MealPlanEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h800dp-xxhdpi")
class MealsHubLayoutRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mealPlansButtons_haveEqualHeight_atLargeFontScale() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        MealPlansListContent(
                            state = MealPlansUiState(
                                plans = listOf(MealPlanEntity(id = 1L, name = "Bulk", notes = "", isActive = true))
                            ),
                            onOpenMealPlan = {},
                            onClearEditorError = {},
                            onConsumeBanner = {},
                            onSavePlan = { _, _, _, _, _ -> },
                            onActivatePlan = {},
                            onDeletePlan = {}
                        )
                    }
                }
            }
        }

        val importBounds = composeRule.onNodeWithTag("meals_import_json_button").getUnclippedBoundsInRoot()
        val promptBounds = composeRule.onNodeWithTag("meals_ai_prompt_button").getUnclippedBoundsInRoot()
        val importHeight = importBounds.bottom - importBounds.top
        val promptHeight = promptBounds.bottom - promptBounds.top
        assertEquals(importHeight.value, promptHeight.value, 1f)
    }

    @Test
    fun shoppingList_emptyStateAndEqualButtonHeights_atLargeFontScale() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        ShoppingListScreenContent(
                            state = ShoppingListUiState(
                                activePlanName = null,
                                periodWeeks = 1,
                                listResult = ShoppingListResult(
                                    periodWeeks = 1,
                                    hasPlannedFrequencies = false,
                                    essentialItems = emptyList(),
                                    optionalPlannedItems = emptyList(),
                                    manualOptionalItems = emptyList()
                                )
                            ),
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
            }
        }

        composeRule.onNodeWithText("Lista de compras vazia").assertIsDisplayed()
        val manualBounds = composeRule.onNodeWithTag("shopping_add_manual_button").getUnclippedBoundsInRoot()
        val newTripBounds = composeRule.onNodeWithTag("shopping_new_trip_button").getUnclippedBoundsInRoot()
        val manualHeight = manualBounds.bottom - manualBounds.top
        val newTripHeight = newTripBounds.bottom - newTripBounds.top
        assertEquals(manualHeight.value, newTripHeight.value, 1f)
        assertTrue(manualHeight.value >= 48f)
    }

    @Test
    fun mealBudget_noPlan_showsEmptyStateAndInvokesGoToPlans() {
        var goToPlansClicks = 0
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                    MealBudgetScreenContent(
                        state = MealBudgetUiState(projection = null),
                        onMonthlyDaysChange = {},
                        onSelectDaysPreset = {},
                        onOpenFood = {},
                        onGoToPlans = { goToPlansClicks++ }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Sem orçamento ativo").assertIsDisplayed()
        composeRule.onNodeWithText("Ir para Planos").assertIsDisplayed().performClick()
        assertEquals(1, goToPlansClicks)
    }

    @Test
    fun mealsTabBar_chipsStaySingleLineAndScroll_atLargeFontScale() {
        var selected: MealsHubTab = MealsHubTab.OVERVIEW
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp)) {
                        MealsHubTabBar(
                            selectedTab = selected,
                            onSelectTab = { selected = it }
                        )
                    }
                }
            }
        }

        val bar = composeRule.onNodeWithTag("meals_tab_bar")
        val tabs = listOf("Resumo", "Planos", "Compras", "Orçamento", "Alimentos")
        val heights = tabs.map { label ->
            bar.performScrollToNode(androidx.compose.ui.test.hasText(label))
            val bounds = composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
            (bounds.bottom - bounds.top).value
        }
        // Single-line chips must all share the same height and not expand vertically
        heights.forEach { h -> assertEquals(heights.first(), h, 1f) }
        assertTrue(bar.fetchSemanticsNode().config.contains(androidx.compose.ui.semantics.SemanticsProperties.HorizontalScrollAxisRange))
    }
}
