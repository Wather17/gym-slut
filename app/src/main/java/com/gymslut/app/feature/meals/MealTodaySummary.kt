package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.meals.MealDailyMenuCalculator
import com.gymslut.app.core.meals.MealNutritionCalculator
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.MealPlanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class MealTodaySummaryState(
    val plan: MealPlanEntity? = null,
    val mealNames: List<String> = emptyList(),
    val kcal: Double? = null,
    val macrosComplete: Boolean = false
)

private data class MealTodaySource(
    val slots: List<com.gymslut.app.data.local.entity.MealSlotEntity>,
    val options: List<com.gymslut.app.data.local.entity.MealOptionEntity>,
    val items: List<com.gymslut.app.data.local.entity.MealOptionItemEntity>,
    val schedules: List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>,
    val foods: List<com.gymslut.app.data.local.entity.FoodItemEntity>
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class MealTodaySummaryViewModel @Inject constructor(
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository,
    private val currentDateProvider: CurrentDateProvider
) : ViewModel() {
    private val today = MutableStateFlow(currentDateProvider.today().dayOfWeek.value)
    val uiState: StateFlow<MealTodaySummaryState> = mealPlanRepository.observeActivePlan()
        .flatMapLatest { plan ->
            if (plan == null) return@flatMapLatest flowOf(MealTodaySummaryState())
            val content = combine(
                mealPlanRepository.observeSlotsForPlan(plan.id),
                mealPlanRepository.observeOptionsForPlan(plan.id),
                mealPlanRepository.observeItemsForPlan(plan.id),
                mealPlanRepository.observeDaySchedulesForPlan(plan.id),
                foodRepository.observeAllFoods()
            ) { slots, options, items, schedules, foods ->
                MealTodaySource(slots, options, items, schedules, foods)
            }
            combine(content, today) { source, day ->
                val foodsById = source.foods.associateBy { it.id }
                val itemsByOption = source.items.groupBy { it.mealOptionId }
                val nutrition = source.options.associate { option ->
                    option.id to MealNutritionCalculator.calculateOption(
                        itemsByOption[option.id].orEmpty().mapNotNull { item ->
                            foodsById[item.foodItemId]?.let { item to it }
                        }
                    )
                }
                val menu = MealDailyMenuCalculator.calculate(
                    day, source.slots, source.schedules, source.options.associateBy { it.id }, nutrition
                )
                val assigned = menu.entries.filter { it.option != null }
                MealTodaySummaryState(
                    plan = plan,
                    mealNames = assigned.map { "${it.slot.label}: ${it.option!!.name}" },
                    kcal = menu.total.kcal.takeIf { assigned.isNotEmpty() },
                    macrosComplete = assigned.isNotEmpty() && menu.isComplete
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealTodaySummaryState())

    fun refreshDate() {
        today.value = currentDateProvider.today().dayOfWeek.value
    }
}

@Composable
fun MealTodaySummaryCard(state: MealTodaySummaryState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(modifier = modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text("Dieta de hoje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(state.plan?.name ?: "Nenhum plano alimentar ativo", style = MaterialTheme.typography.bodyMedium)
            when {
                state.plan == null -> Text("Ative um plano na aba Dieta.", style = MaterialTheme.typography.bodySmall)
                state.mealNames.isEmpty() -> Text("Nenhuma refeição definida para hoje.", style = MaterialTheme.typography.bodySmall)
                else -> {
                    Text(state.mealNames.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    state.kcal?.let { kcal ->
                        Text("${String.format(Locale.forLanguageTag("pt-BR"), "%.0f", kcal)} kcal${if (state.macrosComplete) " • macros completos" else " • macros parciais"}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

