package com.gymslut.app.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.meals.ShoppingListGenerator
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity
import com.gymslut.app.data.local.entity.ShoppingManualItemEntity
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.repository.ShoppingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShoppingListUiAndViewModelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shoppingListScreenContent_displaysEssentialOptionalManualAndPeriodSwitch() {
        val rice = FoodSeedData.defaultFoods.first { it.stableKey == "arroz" }.copy(id = 1L)
        val acai = FoodSeedData.defaultFoods.first { it.stableKey == "acai" }.copy(id = 2L)
        val listResult = ShoppingListGenerator.generate(
            options = emptyList(),
            itemsByOption = emptyMap(),
            foodsById = mapOf(1L to rice, 2L to acai),
            preferencesByFoodId = emptyMap(),
            manualItems = listOf(ShoppingManualItemEntity(1L, 2L, 500.0, FoodUnit.GRAM, FoodPrepState.PREPARED)),
            checkedByKey = emptyMap(),
            periodWeeks = 1
        )
        var selectedPeriod = 1
        var newTripCalls = 0

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ShoppingListScreenContent(
                    state = ShoppingListUiState(
                        activePlanName = "Plano Demo",
                        periodWeeks = 1,
                        listResult = listResult,
                        catalogFoods = listOf(rice, acai)
                    ),
                    onSelectPeriod = { selectedPeriod = it },
                    onPickerSearchChange = {},
                    onPickerCategorySelect = {},
                    onResetPickerFilters = {},
                    onConsumeBanner = {},
                    onTogglePlannedChecked = { _, _ -> },
                    onTogglePriority = { _, _ -> },
                    onAddManualItem = { _, _, _, _ -> },
                    onToggleManualChecked = { _, _ -> },
                    onRemoveManualItem = {},
                    onStartNewTrip = { newTripCalls++ }
                )
            }
        }

        composeRule.onNodeWithText("Plano ativo: Plano Demo").assertIsDisplayed()
        composeRule.onNodeWithText("Açaí").assertIsDisplayed()
        composeRule.onNodeWithText("Manual").assertIsDisplayed()
        composeRule.onNodeWithText("2 semanas").performClick()
        assertEquals(2, selectedPeriod)
        composeRule.onNodeWithText("Nova compra").performClick()
        assertEquals(1, newTripCalls)
    }

    @Suppress("unused")
    private class FakeShoppingRepo : ShoppingRepository {
        private val prefs = MutableStateFlow<List<FoodShoppingPreferenceEntity>>(emptyList())
        private val manuals = MutableStateFlow<List<ShoppingManualItemEntity>>(emptyList())
        private val checks = MutableStateFlow<List<ShoppingCheckedStateEntity>>(emptyList())
        override fun observePreferences(): Flow<List<FoodShoppingPreferenceEntity>> = prefs
        override fun observeManualItems(): Flow<List<ShoppingManualItemEntity>> = manuals
        override fun observeCheckedStates(): Flow<List<ShoppingCheckedStateEntity>> = checks
        override suspend fun setFoodPriority(foodItemId: Long, priority: ShoppingPriority) = Unit
        override suspend fun addManualItem(foodItemId: Long, quantity: Double?, unit: FoodUnit?, prepState: FoodPrepState?) = 1L
        override suspend fun toggleManualItemChecked(id: Long, checked: Boolean) = Unit
        override suspend fun removeManualItem(id: Long) = Unit
        override suspend fun setEntryChecked(entryKey: String, checked: Boolean) = Unit
        override suspend fun startNewShoppingTrip() = Unit
    }
}
