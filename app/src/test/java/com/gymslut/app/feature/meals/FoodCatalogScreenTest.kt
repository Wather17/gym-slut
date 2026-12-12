package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FoodCatalogScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detailSimulation_showsUnavailableWhenFactorMissing_andOpensEditorOnFab() {
        val potato = FoodSeedData.defaultFoods.first { it.stableKey == "batata" }.copy(id = 11L)
        var clearedError = 0
        val state = FoodCatalogUiState(
            allFoods = listOf(potato),
            filteredFoods = listOf(potato)
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                FoodCatalogScreenContent(
                    state = state,
                    onSearchChange = {},
                    onSelectCategory = {},
                    onClearEditorError = { clearedError++ },
                    onConsumeBanner = {},
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteFood = {}
                )
            }
        }

        composeRule.onNodeWithText("Batata").performClick()
        composeRule.onNodeWithText("Simular porção").assertIsDisplayed()
        composeRule.onNodeWithText("Preparado").performClick()
        composeRule.onNodeWithText("Conversão indisponível: falta rendimento cru → preparado.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Fechar").performClick()

        composeRule.onNodeWithContentDescription("Adicionar alimento").performClick()
        assertEquals(1, clearedError)
        composeRule.onNodeWithText("Novo alimento").assertIsDisplayed()
    }
}
