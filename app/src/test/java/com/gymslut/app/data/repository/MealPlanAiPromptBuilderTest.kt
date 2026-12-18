package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.model.MealPlanTransferPayload
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MealPlanAiPromptBuilderTest {

    @Test
    fun `prompt includes v1 contract catalog prices profile goal and active plan targets`() {
        val food = sampleFood(id = 7L)
        val profile = MetabolicProfileEntity(
            biologicalSex = BiologicalSex.FEMALE,
            ageYears = 34,
            heightCm = 168,
            activityLevel = ActivityLevel.LIGHT,
            goal = NutritionGoal.CUTTING,
            updatedAtEpochMs = 123L
        )
        val plan = MealPlanEntity(
            id = 3L,
            name = "Plano Cutting",
            isActive = true,
            targetKcal = 2_050.0,
            targetProteinGrams = 155.0,
            targetCarbsGrams = 230.0,
            targetFatGrams = 65.0
        )
        val prompt = MealPlanAiPromptBuilder.buildPrompt(
            localFoods = listOf(food),
            pricesByFoodId = mapOf(
                food.id to FoodPriceEntity(
                    foodItemId = food.id,
                    priceCents = 1_234L,
                    packageQuantity = 500.0,
                    packageUnit = FoodUnit.GRAM,
                    packagePrepState = FoodPrepState.RAW
                )
            ),
            metabolicProfile = profile,
            activePlan = plan
        )

        assertTrue(prompt.contains("MealPlanTransferPayload v1"))
        assertTrue(prompt.contains("assignedDays"))
        assertTrue(prompt.contains("aveia | Aveia integral"))
        assertTrue(prompt.contains("321 kcal P22g C2g G25g"))
        assertTrue(prompt.contains("R$ 12,34/500 g Cru"))
        assertTrue(prompt.contains("objetivo: Cutting"))
        assertTrue(prompt.contains("Plano ativo: Plano Cutting"))
        assertTrue(prompt.contains("2050 kcal"))
        assertTrue(prompt.contains("proteína 155 g"))
        assertFalse(prompt.contains("nota interna do catálogo"))

        val exampleJson = prompt.substringAfter("```json\n").substringBefore("\n```")
        val example = Json { ignoreUnknownKeys = true }
            .decodeFromString<MealPlanTransferPayload>(exampleJson)
        assertEquals(MealPlanTransferPayload.CURRENT_SCHEMA_VERSION, example.schemaVersion)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), example.plan.meals.single().options.single().assignedDays)
        assertEquals("alimento_exemplo", example.foods.single().stableKey)
    }

    @Test
    fun `prompt keeps a large food catalog compact and shows placeholders without profile or active plan`() {
        val foods = (1..150).map { id ->
            sampleFood(id.toLong()).copy(
                stableKey = "food_$id",
                name = "Alimento $id",
                category = FoodCategory.entries[id % FoodCategory.entries.size],
                notes = "nota interna do catálogo ".repeat(20)
            )
        }
        val prompt = MealPlanAiPromptBuilder.buildPrompt(
            localFoods = foods,
            pricesByFoodId = emptyMap(),
            metabolicProfile = null,
            activePlan = null
        )

        assertTrue(prompt.length < 50_000)
        assertTrue(prompt.contains("food_150 | Alimento 150"))
        assertTrue(prompt.contains("Metas diárias editáveis: [kcal]"))
        assertTrue(prompt.contains("Nenhum perfil salvo"))
        assertFalse(prompt.contains("nota interna do catálogo"))
    }

    private fun sampleFood(id: Long) = FoodItemEntity(
        id = id,
        stableKey = "aveia",
        name = "Aveia integral",
        category = FoodCategory.CARB,
        referenceQuantity = 100.0,
        referenceUnit = FoodUnit.GRAM,
        referencePrepState = FoodPrepState.RAW,
        kcal = 321.0,
        proteinGrams = 22.0,
        carbsGrams = 2.0,
        fatGrams = 25.0,
        notes = "nota interna do catálogo"
    )
}
