package com.gymslut.app.data.repository

import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import java.math.BigDecimal

object MealPlanAiPromptBuilder {

    fun buildPrompt(
        localFoods: List<FoodItemEntity>,
        pricesByFoodId: Map<Long, FoodPriceEntity>,
        metabolicProfile: MetabolicProfileEntity?,
        activePlan: MealPlanEntity?
    ): String = buildString {
        appendLine("Crie um plano alimentar semanal para importação no Gym Slut, usando os dados locais abaixo.")
        appendLine()
        appendLine("REGRAS DE RESPOSTA:")
        appendLine("1. Responda com um único bloco ```json ... ``` válido no contrato MealPlanTransferPayload v1.")
        appendLine("2. Priorize alimentos do catálogo usando exatamente seu stableKey em foodKey; use foods[] somente para alimentos novos ausentes do catálogo.")
        appendLine("3. Preencha assignedDays com dias ISO 1 (segunda) a 7 (domingo), sem colisões entre opções da mesma refeição; organize o cardápio para cobrir a semana.")
        appendLine("4. Respeite as metas nutricionais por dia quando configuradas. Se não houver meta, proponha valores coerentes com o perfil e deixe claro que são sugestões editáveis.")
        appendLine("5. Inclua todos os campos obrigatórios do schema e quantidades positivas. Não invente stableKeys para alimentos locais.")
        appendLine()
        appendLine("CONTRATO JSON v1 — EXEMPLO VÁLIDO:")
        appendLine("```json")
        appendLine(
            """
            {
              "schemaVersion": 1,
              "plan": {
                "name": "Plano semanal sugerido",
                "notes": "Sugestão editável",
                "targetKcal": 2000,
                "targetProteinGrams": 150,
                "targetCarbsGrams": 220,
                "targetFatGrams": 65,
                "meals": [
                  {
                    "mealType": "BREAKFAST",
                    "label": "Café da manhã",
                    "options": [
                      {
                        "name": "Exemplo com alimento novo",
                        "occurrencesPerWeek": 7,
                        "assignedDays": [1, 2, 3, 4, 5, 6, 7],
                        "items": [
                          {
                            "foodKey": "alimento_exemplo",
                            "foodName": "Alimento exemplo",
                            "quantity": 100,
                            "unit": "GRAM",
                            "prepState": "RAW"
                          }
                        ]
                      }
                    ]
                  }
                ]
              },
              "foods": [
                {
                  "stableKey": "alimento_exemplo",
                  "name": "Alimento exemplo",
                  "category": "OTHER",
                  "referenceQuantity": 100,
                  "referenceUnit": "GRAM",
                  "referencePrepState": "RAW",
                  "kcal": 100,
                  "proteinGrams": 5,
                  "carbsGrams": 10,
                  "fatGrams": 2
                }
              ]
            }
            """.trimIndent()
        )
        appendLine("```")
        appendLine()
        appendLine("PERFIL METABÓLICO SALVO:")
        if (metabolicProfile == null) {
            appendLine("- Nenhum perfil salvo; considere o objetivo e os dados que o usuário preencher.")
        } else {
            appendLine(
                "- Sexo biológico: ${metabolicProfile.biologicalSex.name}; idade: ${metabolicProfile.ageYears}; " +
                    "altura: ${metabolicProfile.heightCm} cm; atividade: ${metabolicProfile.activityLevel.labelPtBr}; " +
                    "objetivo: ${metabolicProfile.goal.labelPtBr}."
            )
        }
        appendLine()
        appendLine("PLANO ATIVO E METAS:")
        if (activePlan == null) {
            appendLine("- Nenhum plano ativo. Metas diárias editáveis: [kcal], proteína [g], carboidratos [g] e gordura [g].")
        } else {
            appendLine("- Plano ativo: ${activePlan.name}.")
            appendLine(
                "- Metas diárias: ${activePlan.targetKcal?.let { "${formatNumber(it)} kcal" } ?: "[kcal]"}; " +
                    "proteína ${activePlan.targetProteinGrams?.let { "${formatNumber(it)} g" } ?: "[g]"}; " +
                    "carboidratos ${activePlan.targetCarbsGrams?.let { "${formatNumber(it)} g" } ?: "[g]"}; " +
                    "gordura ${activePlan.targetFatGrams?.let { "${formatNumber(it)} g" } ?: "[g]"}."
            )
        }
        appendLine()
        appendLine("CATÁLOGO LOCAL COMPACTO (macros por quantidade de referência; preço da embalagem quando cadastrado):")
        if (localFoods.isEmpty()) {
            appendLine("- Catálogo vazio.")
        } else {
            val foodsByCategory = localFoods.groupBy { it.category }
            FoodCategory.entries.forEach { category ->
                val foods = foodsByCategory[category].orEmpty().sortedWith(
                    compareBy<FoodItemEntity> { it.name.lowercase() }
                        .thenBy { it.variant.lowercase() }
                        .thenBy { it.stableKey }
                )
                if (foods.isNotEmpty()) {
                    appendLine("### ${category.labelPtBr}")
                    foods.forEach { food ->
                        val variant = food.variant.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        val price = pricesByFoodId[food.id]?.let(::formatPackagePrice)
                            ?.let { " • $it" }
                            .orEmpty()
                        appendLine(
                            "- ${food.stableKey} | ${food.name}$variant; " +
                                "${food.referenceQuantity.compact()} ${food.referenceUnit.symbolPtBr} ${food.referencePrepState.labelPtBr}; " +
                                "${formatNumber(food.kcal)} kcal P${formatNumber(food.proteinGrams)}g " +
                                "C${formatNumber(food.carbsGrams)}g G${formatNumber(food.fatGrams)}g" +
                                price
                        )
                    }
                }
            }
        }
    }.trimEnd()

    private fun formatPackagePrice(price: FoodPriceEntity): String =
        "${BrlCurrencyFormatter.formatCents(price.priceCents)}/${price.packageQuantity.compact()} " +
            "${price.packageUnit.symbolPtBr} ${price.packagePrepState.labelPtBr}"

    private fun formatNumber(value: Double): String = value.compact()

    private fun Double.compact(): String = BigDecimal.valueOf(this)
        .stripTrailingZeros()
        .toPlainString()
        .replace('.', ',')
}
