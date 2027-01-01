package com.gymslut.app.feature.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.DietAdherenceAndReview
import com.gymslut.app.core.meals.DietAdherenceAndReviewCalculator
import com.gymslut.app.core.meals.MealDailyMenuCalculator
import com.gymslut.app.core.meals.MealNutritionCalculator
import com.gymslut.app.core.meals.NutritionSummary
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.time.SystemCurrentTimeProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealDayScheduleEntity
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.FoodRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject

data class MealTodayEntry(
    val slot: MealSlotEntity,
    val scheduledOption: MealOptionEntity,
    val options: List<MealOptionEntity>,
    val status: MealCheckInStatus?,
    val followedOptionId: Long?,
    val nutritionByOptionId: Map<Long, com.gymslut.app.core.meals.MealOptionNutrition>
)

data class MealTodaySummaryState(
    val date: LocalDate? = null,
    val plan: MealPlanEntity? = null,
    val entries: List<MealTodayEntry> = emptyList(),
    val actualNutrition: NutritionSummary? = null,
    val actualNutritionComplete: Boolean = false,
    val adherence: DietAdherenceAndReview? = null,
)

private data class MealTodayContent(
    val slots: List<MealSlotEntity>,
    val options: List<MealOptionEntity>,
    val items: List<com.gymslut.app.data.local.entity.MealOptionItemEntity>,
    val schedules: List<MealDayScheduleEntity>,
    val foods: List<com.gymslut.app.data.local.entity.FoodItemEntity>
)

private data class MealTodaySource(
    val content: MealTodayContent,
    val checkIns: List<MealCheckInEntity>,
    val weights: List<BodyWeightEntity>,
    val waistMeasurements: List<WaistMeasurementEntity>,
    val profile: MetabolicProfileEntity?,
    val healthMetrics: List<DailyHealthMetricEntity> = emptyList()
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class MealTodaySummaryViewModel internal constructor(
    private val mealPlanRepository: MealPlanRepository,
    foodRepository: FoodRepository,
    bodyWeightRepository: BodyWeightRepository,
    waistMeasurementRepository: WaistMeasurementRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val currentTimeProvider: CurrentTimeProvider = SystemCurrentTimeProvider(),
    healthMetricRepository: HealthMetricRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val appContext: android.content.Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @dagger.hilt.android.qualifiers.ApplicationContext appContext: android.content.Context,
        mealPlanRepository: MealPlanRepository,
        foodRepository: FoodRepository,
        bodyWeightRepository: BodyWeightRepository,
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider,
        healthMetricRepository: HealthMetricRepository,
        usageTelemetry: UsageTelemetry
    ) : this(
        mealPlanRepository = mealPlanRepository,
        foodRepository = foodRepository,
        bodyWeightRepository = bodyWeightRepository,
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        healthMetricRepository = healthMetricRepository,
        usageTelemetry = usageTelemetry,
        appContext = appContext as android.content.Context?
    )

    private fun activeLocale(): java.util.Locale =
        if (appContext != null) {
            com.gymslut.app.core.locale.AppLocaleHelper.activeLocale(appContext)
        } else {
            com.gymslut.app.core.locale.AppLocaleHelper.PT_BR
        }
    private val today = MutableStateFlow(currentDateProvider.today())
    private val allWeights = bodyWeightRepository.observeWeights()
    private val allWaistMeasurements = waistMeasurementRepository.observeMeasurements()
    private val allHealthMetrics = healthMetricRepository.observeAll()

    val uiState: StateFlow<MealTodaySummaryState> = mealPlanRepository.observeActivePlan()
        .flatMapLatest { plan ->
            if (plan == null) return@flatMapLatest flowOf(MealTodaySummaryState(date = today.value))
            val content = combine(
                mealPlanRepository.observeSlotsForPlan(plan.id),
                mealPlanRepository.observeOptionsForPlan(plan.id),
                mealPlanRepository.observeItemsForPlan(plan.id),
                mealPlanRepository.observeDaySchedulesForPlan(plan.id),
                foodRepository.observeAllFoods()
            ) { slots, options, items, schedules, foods ->
                MealTodayContent(slots, options, items, schedules, foods)
            }
            val checkIns = today.flatMapLatest { date ->
                mealPlanRepository.observeMealCheckIns(
                    planId = plan.id,
                    startEpochDay = date.minusDays(27).toEpochDay(),
                    endEpochDay = date.toEpochDay()
                )
            }
            combine(content, checkIns, allWeights, allWaistMeasurements, mealPlanRepository.observeMetabolicProfile()) {
                    source, records, weights, waist, profile ->
                MealTodaySource(source, records, weights, waist, profile)
            }.let { baseSource ->
                combine(baseSource, allHealthMetrics, today) { source, healthMetrics, date ->
                    buildState(
                        plan = plan,
                        content = source.content,
                        checkIns = source.checkIns,
                        weights = source.weights,
                        waist = source.waistMeasurements,
                        profile = source.profile,
                        healthMetrics = healthMetrics,
                        date = date
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealTodaySummaryState())

    fun refreshDate() {
        today.value = currentDateProvider.today()
    }

    fun selectStatus(entry: MealTodayEntry, status: MealCheckInStatus, optionId: Long? = null) {
        val date = today.value
        viewModelScope.launch {
            val planId = uiState.value.plan?.id ?: return@launch
            if (status == entry.status &&
                (status != MealCheckInStatus.SWAPPED_OPTION || optionId == entry.followedOptionId)
            ) {
                mealPlanRepository.deleteMealCheckIn(date.toEpochDay(), entry.slot.id)
                usageTelemetry.record(UsageEventType.MEAL_CHECK_IN_DELETED)
                return@launch
            }
            val followedOptionId = when (status) {
                MealCheckInStatus.FOLLOWED_PLAN -> entry.scheduledOption.id
                MealCheckInStatus.SWAPPED_OPTION -> optionId
                MealCheckInStatus.OFF_PLAN -> null
            }
            mealPlanRepository.saveMealCheckIn(
                MealCheckInEntity(
                    dateEpochDay = date.toEpochDay(),
                    mealPlanId = planId,
                    mealSlotId = entry.slot.id,
                    status = status,
                    followedOptionId = followedOptionId,
                    updatedAtEpochMs = currentTimeProvider.nowEpochMs()
                )
            )
            usageTelemetry.record(UsageEventType.MEAL_CHECK_IN_SAVED)
        }
    }

    private fun buildState(
        plan: MealPlanEntity,
        content: MealTodayContent,
        checkIns: List<MealCheckInEntity>,
        weights: List<BodyWeightEntity>,
        waist: List<WaistMeasurementEntity>,
        profile: MetabolicProfileEntity?,
        healthMetrics: List<DailyHealthMetricEntity>,
        date: LocalDate
    ): MealTodaySummaryState {
        val foodsById = content.foods.associateBy { it.id }
        val itemsByOption = content.items.groupBy { it.mealOptionId }
        val nutrition = content.options.associate { option ->
            option.id to MealNutritionCalculator.calculateOption(
                itemsByOption[option.id].orEmpty().mapNotNull { item ->
                    foodsById[item.foodItemId]?.let { item to it }
                }
            )
        }
        val dailyMenu = MealDailyMenuCalculator.calculate(
            date.dayOfWeek.value,
            content.slots,
            content.schedules,
            content.options.associateBy { it.id },
            nutrition
        )
        val todayCheckIns = checkIns.filter { it.dateEpochDay == date.toEpochDay() }
            .associateBy { it.mealSlotId }
        val entries = dailyMenu.entries.mapNotNull { menuEntry ->
            val scheduled = menuEntry.option ?: return@mapNotNull null
            val checkIn = todayCheckIns[menuEntry.slot.id]
            MealTodayEntry(
                slot = menuEntry.slot,
                scheduledOption = scheduled,
                options = content.options.filter { it.mealSlotId == menuEntry.slot.id },
                status = checkIn?.status,
                followedOptionId = checkIn?.followedOptionId,
                nutritionByOptionId = nutrition
            )
        }
        var actual = NutritionSummary.ZERO
        var hasActualNutrition = false
        var actualComplete = true
        entries.forEach { entry ->
            if (entry.status == MealCheckInStatus.FOLLOWED_PLAN ||
                entry.status == MealCheckInStatus.SWAPPED_OPTION
            ) {
                val selected = entry.followedOptionId?.let(entry.nutritionByOptionId::get)
                if (selected != null) {
                    actual += selected.totalSummary
                    actualComplete = actualComplete && selected.isComplete
                    hasActualNutrition = true
                }
            }
        }
        val adherence = DietAdherenceAndReviewCalculator.calculate(
            checkIns = checkIns,
            bodyWeights = weights,
            waistMeasurements = waist,
            profile = profile,
            today = date,
            healthMetrics = healthMetrics,
            locale = activeLocale()
        )
        return MealTodaySummaryState(
            date = date,
            plan = plan,
            entries = entries,
            actualNutrition = actual.takeIf { hasActualNutrition },
            actualNutritionComplete = actualComplete,
            adherence = adherence
        )
    }
}

@Composable
fun MealTodaySummaryCard(
    state: MealTodaySummaryState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCheckIn: ((MealTodayEntry, MealCheckInStatus, Long?) -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    var swappingEntry by remember { mutableStateOf<MealTodayEntry?>(null) }
    if (state.plan == null) {
        GymSlutCard(
            onClick = onClick,
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = spacing.minTouchTarget)
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.meals_today_no_active_plan),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.meals_today_setup_cta),
                    style = MaterialTheme.typography.labelLarge,
                    color = GymSlutTheme.colors.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        return
    }
    GymSlutCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(
            Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                stringResource(R.string.meals_today_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Text(state.plan.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.meals_overview_meals_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            when {
                state.entries.isEmpty() -> {
                    Text(stringResource(R.string.meals_today_no_meals), style = MaterialTheme.typography.bodySmall)
                    state.adherence?.let {
                        MealAdherenceSummary(it, showOpenDietHint = onCheckIn == null)
                    }
                }
                else -> {
                    state.entries.forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            val performedSuffix = entry.followedOptionId
                                ?.takeIf { it != entry.scheduledOption.id }
                                ?.let { id -> entry.options.firstOrNull { it.id == id } }
                                ?.let { stringResource(R.string.meals_today_performed_suffix, it.name) }
                                ?: ""
                            Text(
                                "${entry.slot.label}: ${entry.scheduledOption.name}$performedSuffix",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (onCheckIn != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                    GymSlutFilterChip(
                                        selected = entry.status == MealCheckInStatus.FOLLOWED_PLAN,
                                        onClick = { onCheckIn(entry, MealCheckInStatus.FOLLOWED_PLAN, null) },
                                        label = stringResource(R.string.meals_checkin_followed)
                                    )
                                    GymSlutFilterChip(
                                        selected = entry.status == MealCheckInStatus.SWAPPED_OPTION,
                                        onClick = {
                                            if (entry.status == MealCheckInStatus.SWAPPED_OPTION) {
                                                onCheckIn(entry, MealCheckInStatus.SWAPPED_OPTION, entry.followedOptionId)
                                            } else {
                                                swappingEntry = entry
                                            }
                                        },
                                        label = stringResource(R.string.meals_checkin_swapped)
                                    )
                                    GymSlutFilterChip(
                                        selected = entry.status == MealCheckInStatus.OFF_PLAN,
                                        onClick = { onCheckIn(entry, MealCheckInStatus.OFF_PLAN, null) },
                                        label = stringResource(R.string.meals_checkin_off_plan)
                                    )
                                }
                            } else {
                                Text(
                                    stringResource(
                                        R.string.meals_today_status_label,
                                        entry.status?.localizedLabel() ?: stringResource(R.string.meals_today_status_pending)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (state.actualNutrition != null) {
                        val locale = rememberAppLocale()
                        val targetKcalSuffix = state.plan?.targetKcal
                            ?.let { stringResource(R.string.meals_today_target_kcal_suffix, formatMealNumber(it, locale)) }
                            ?: ""
                        Text(
                            stringResource(R.string.meals_today_actual_kcal, formatNutrition(state.actualNutrition, locale)) + targetKcalSuffix,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val partialSuffix = if (state.actualNutritionComplete) "" else stringResource(R.string.meals_today_macros_partial_suffix)
                        Text(
                            stringResource(
                                R.string.meals_today_actual_macros,
                                formatMealNumber(state.actualNutrition.proteinGrams, locale),
                                targetSuffix(state.plan?.targetProteinGrams, locale),
                                formatMealNumber(state.actualNutrition.carbsGrams, locale),
                                targetSuffix(state.plan?.targetCarbsGrams, locale),
                                formatMealNumber(state.actualNutrition.fatGrams, locale),
                                targetSuffix(state.plan?.targetFatGrams, locale),
                                partialSuffix
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    state.adherence?.let { MealAdherenceSummary(it, showOpenDietHint = onCheckIn == null) }
                }
            }
        }
    }
    swappingEntry?.let { entry ->
        val alternatives = entry.options.filter { it.id != entry.scheduledOption.id }
        GymSlutDialog(
            onDismissRequest = { swappingEntry = null },
            title = stringResource(R.string.meals_swap_dialog_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    if (alternatives.isEmpty()) {
                        Text(
                            text = stringResource(R.string.meals_swap_dialog_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    } else {
                        alternatives.forEach { option ->
                            GymSlutSecondaryButton(
                                onClick = {
                                    onCheckIn?.invoke(entry, MealCheckInStatus.SWAPPED_OPTION, option.id)
                                    swappingEntry = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(option.name, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = {
                GymSlutTextButton(onClick = { swappingEntry = null }) {
                    Text(stringResource(R.string.action_close), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
fun MealTodayCompactCard(
    state: MealTodaySummaryState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val plan = state.plan
    if (plan == null) {
        MealTodaySummaryCard(state = state, onClick = onClick, modifier = modifier)
        return
    }
    val registered = state.entries.count { it.status != null }
    val pending = state.entries.firstOrNull { it.status == null }
    val metric = when {
        state.actualNutrition != null -> stringResource(
            R.string.meals_today_compact_kcal,
            MealDisplayFormatters.formatWhole(state.actualNutrition.kcal, locale),
            plan.targetKcal?.let { MealDisplayFormatters.formatWhole(it, locale) }
                ?: stringResource(R.string.meals_today_metric_no_target)
        )
        state.adherence?.last7Days?.adherencePercent != null -> stringResource(
            R.string.meals_today_compact_adherence,
            MealDisplayFormatters.formatWhole(state.adherence.last7Days.adherencePercent, locale)
        )
        else -> stringResource(R.string.meals_today_compact_insufficient)
    }
    GymSlutCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(stringResource(R.string.meals_today_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(plan.name, style = MaterialTheme.typography.bodyMedium)
            val progress = if (state.entries.isEmpty()) {
                stringResource(R.string.meals_today_compact_no_meals)
            } else if (pending == null) {
                stringResource(R.string.meals_today_compact_all_registered, registered, state.entries.size)
            } else {
                stringResource(R.string.meals_today_compact_progress, registered, state.entries.size) +
                    " · " + stringResource(R.string.meals_today_compact_next, pending.slot.label)
            }
            Text(progress, style = MaterialTheme.typography.bodySmall, color = GymSlutTheme.colors.onSurfaceVariant)
            Text(metric, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            GymSlutPrimaryButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.meals_today_open_diet))
            }
        }
    }
}

@Composable
fun MealDietOverviewContent(
    state: MealTodaySummaryState,
    onCheckIn: (MealTodayEntry, MealCheckInStatus, Long?) -> Unit,
    onGoToPlans: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.plan == null) {
        GymSlutEmptyState(
            title = stringResource(R.string.meals_today_no_active_plan),
            description = stringResource(R.string.meals_overview_empty_description),
            modifier = modifier,
            action = {
                GymSlutPrimaryButton(onClick = onGoToPlans) {
                    Text(stringResource(R.string.meals_tab_plans))
                }
            }
        )
    } else {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(GymSlutTheme.spacing.lg)
        ) {
            MealTodaySummaryCard(
                state = state,
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                onCheckIn = onCheckIn
            )
        }
    }
}

@Composable
private fun MealAdherenceSummary(adherence: DietAdherenceAndReview, showOpenDietHint: Boolean) {
    val locale = rememberAppLocale()
    Column(verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xs)) {
        Text(
            stringResource(R.string.meals_adherence_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() }
        )
        val pct7d = adherence.last7Days.adherencePercent
            ?.let { stringResource(R.string.meals_adherence_7d_value, formatMealNumber(it, locale)) }
            ?: stringResource(R.string.meals_adherence_7d_empty)
        val pct14d = adherence.last14Days.adherencePercent
            ?.let { stringResource(R.string.meals_adherence_14d_value, formatMealNumber(it, locale)) }
            ?: stringResource(R.string.meals_adherence_14d_empty)
        Text(
            stringResource(R.string.meals_adherence_summary, pct7d, pct14d),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
        val weight = adherence.review.weightChangePercentPerWeek
            ?.let { stringResource(R.string.meals_adherence_trend_weight, formatSigned(it, locale)) }
        val waist = adherence.review.waistChangeCmPerWeek
            ?.let { stringResource(R.string.meals_adherence_trend_waist, formatSigned(it, locale)) }
        if (weight != null || waist != null) {
            Text(
                stringResource(R.string.meals_adherence_trend_label, listOfNotNull(weight, waist).joinToString(" • ")),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text(adherence.review.message, style = MaterialTheme.typography.bodySmall)
        if (adherence.review.healthContextNotes.isNotEmpty()) {
            adherence.review.healthContextNotes.forEach { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
        if (showOpenDietHint) {
            Text(stringResource(R.string.meals_adherence_open_diet_hint), style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun formatNutrition(value: NutritionSummary, locale: Locale): String = formatMealNumber(value.kcal, locale)

@Composable
private fun targetSuffix(target: Double?, locale: Locale): String =
    target?.let { stringResource(R.string.meals_today_macro_target_suffix, formatMealNumber(it, locale)) }.orEmpty()

private fun formatMealNumber(value: Double, locale: Locale): String =
    MealDisplayFormatters.formatWhole(value, locale)

private fun formatSigned(value: Double, locale: Locale): String =
    MealDisplayFormatters.formatSignedOneDecimal(value, locale)
