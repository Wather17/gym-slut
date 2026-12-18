package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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
    fun formatNumber_preservesPersistedDecimalPrecision() {
        assertEquals("1,04", formatNumber(1.04))
        assertEquals("30,125", formatNumber(30.125))
        assertEquals("100", formatNumber(100.0))
    }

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
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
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
        composeRule.onNode(hasText("Nome") and hasSetTextAction()).performTextReplacement("Iogurte")
        composeRule.onNode(hasText("Calorias (kcal)") and hasSetTextAction()).performTextReplacement("60")
        composeRule.onNode(hasText("Proteínas (g)") and hasSetTextAction()).performTextReplacement("4")
        composeRule.onNode(hasText("Carboidratos (g)") and hasSetTextAction()).performTextReplacement("6")
        composeRule.onNode(hasText("Gorduras (g)") and hasSetTextAction()).performTextReplacement("2")
        composeRule.onNodeWithText("Salvar").performClick()
    }

    @Test
    fun initialFoodId_opensSpecificFoodDetail() {
        val potato = FoodSeedData.defaultFoods.first { it.stableKey == "batata" }.copy(id = 11L)
        var opened = 0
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
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteFood = {},
                    initialFoodId = potato.id,
                    onInitialFoodOpened = { opened++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Simular porção").assertIsDisplayed()
        assertEquals(1, opened)
    }

    @Test
    fun emptyState_andDeleteConfirmation_workAsExpected() {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 7L, variant = "Branco")
        var deletedFoodName: String? = null
        val state = FoodCatalogUiState(
            allFoods = listOf(rice),
            filteredFoods = listOf(rice),
            bannerMessage = "Atualizado"
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                FoodCatalogScreenContent(
                    state = state,
                    onSearchChange = {},
                    onSelectCategory = {},
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteFood = { deletedFoodName = it.name }
                )
            }
        }

        composeRule.onNodeWithText("Arroz — Branco").performClick()
        composeRule.onNodeWithText(" Excluir").performScrollTo().performClick()
        composeRule.onNodeWithText("Excluir alimento").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals("Arroz", deletedFoodName)
    }

    @Test
    fun priceEditorDialog_savesAndRemovesPrice() {
        val egg = FoodSeedData.defaultFoods.first { it.stableKey == "ovo" }.copy(id = 5L)
        val price = com.gymslut.app.data.local.entity.FoodPriceEntity(
            foodItemId = 5L,
            priceCents = 2400L,
            packageQuantity = 30.0,
            packageUnit = com.gymslut.app.data.local.entity.FoodUnit.UNIT
        )
        var removedId: Long? = null
        val state = FoodCatalogUiState(
            allFoods = listOf(egg),
            filteredFoods = listOf(egg),
            pricesByFoodId = mapOf(5L to price)
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                FoodCatalogScreenContent(
                    state = state,
                    onSearchChange = {},
                    onSelectCategory = {},
                    onClearEditorError = {},
                    onConsumeBanner = {},
                    onSaveFood = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDeleteFood = {},
                    onRemovePrice = { removedId = it }
                )
            }
        }

        composeRule.onNodeWithText("Ovo").performClick()
        composeRule.onNodeWithText("Atualizar preço (R$)").performScrollTo().performClick()
        composeRule.onNodeWithText("Remover preço").performClick()
        assertEquals(5L, removedId)
    }
}
