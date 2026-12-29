package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MealTodaySummaryUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun followedChipRecordsScheduledOption() {
        var selected: Triple<MealCheckInStatus, Long?, Long>? = null
        composeRule.setContent {
            GymSlutTheme {
                MealTodaySummaryCard(
                    state = sampleState(),
                    onClick = {},
                    onCheckIn = { entry, status, optionId ->
                        selected = Triple(status, optionId, entry.scheduledOption.id)
                    }
                )
            }
        }

        composeRule.onNodeWithText("Segui").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals(
                Triple(MealCheckInStatus.FOLLOWED_PLAN, null, 10L),
                selected
            )
        }
    }

    @Test
    fun swapChipOpensDialogAndRecordsAnotherOption() {
        var selected: Pair<MealCheckInStatus, Long?>? = null
        composeRule.setContent {
            GymSlutTheme {
                MealTodaySummaryCard(
                    state = sampleState(),
                    onClick = {},
                    onCheckIn = { _, status, optionId -> selected = status to optionId }
                )
            }
        }

        composeRule.onNodeWithText("Troquei").performClick()
        composeRule.onNodeWithText("Escolher outra combinação").assertIsDisplayed()
        composeRule.onNodeWithText("Alternativa").performClick()
        composeRule.runOnIdle {
            assertEquals(MealCheckInStatus.SWAPPED_OPTION to 11L, selected)
        }
    }

    @Test
    fun compactCardShowsProgressNextMealAndOpenDietWithoutMealList() {
        var opened = false
        composeRule.setContent {
            GymSlutTheme {
                MealTodayCompactCard(state = sampleState(), onClick = { opened = true })
            }
        }
        composeRule.onNode(hasText("0/1 registradas", substring = true)).assertIsDisplayed()
        composeRule.onNode(hasText("próxima: Café da manhã", substring = true)).assertIsDisplayed()
        composeRule.onNodeWithText("Programada").assertDoesNotExist()
        composeRule.onNodeWithText("Abrir Dieta ›").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(true, opened) }
    }

    @Test
    fun overviewWithoutPlanOffersRouteToPlans() {
        var wentToPlans = false
        composeRule.setContent {
            GymSlutTheme {
                MealDietOverviewContent(
                    state = MealTodaySummaryState(),
                    onCheckIn = { _, _, _ -> },
                    onGoToPlans = { wentToPlans = true }
                )
            }
        }
        composeRule.onNodeWithText("Nenhum plano alimentar ativo").assertIsDisplayed()
        composeRule.onNodeWithText("Planos").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(true, wentToPlans) }
    }

    private fun sampleState() = MealTodaySummaryState(
        plan = MealPlanEntity(id = 1L, name = "Plano demo", isActive = true),
        entries = listOf(
            MealTodayEntry(
                slot = MealSlotEntity(
                    id = 2L,
                    mealPlanId = 1L,
                    mealType = MealType.BREAKFAST,
                    label = "Café da manhã",
                    orderIndex = 0
                ),
                scheduledOption = MealOptionEntity(
                    id = 10L,
                    mealSlotId = 2L,
                    name = "Programada",
                    orderIndex = 0
                ),
                options = listOf(
                    MealOptionEntity(id = 10L, mealSlotId = 2L, name = "Programada", orderIndex = 0),
                    MealOptionEntity(id = 11L, mealSlotId = 2L, name = "Alternativa", orderIndex = 1)
                ),
                status = null,
                followedOptionId = null,
                nutritionByOptionId = emptyMap()
            )
        )
    )
}
