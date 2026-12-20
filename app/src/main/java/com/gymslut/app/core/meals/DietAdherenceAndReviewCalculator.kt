package com.gymslut.app.core.meals

import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.feature.bodyweight.BodyWeightTrendCalculator
import com.gymslut.app.feature.bodyweight.MeasurementTrendCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DietAdherenceWindow(
    val days: Int,
    val adherencePercent: Double?,
    val followedMeals: Int,
    val registeredMeals: Int,
    val activeDays: Int
)

data class DietReview(
    val message: String,
    val weightChangePercentPerWeek: Double? = null,
    val waistChangeCmPerWeek: Double? = null,
    val missingData: List<String> = emptyList(),
    val healthContextNotes: List<String> = emptyList()
)

data class DietAdherenceAndReview(
    val last7Days: DietAdherenceWindow,
    val last14Days: DietAdherenceWindow,
    val last28Days: DietAdherenceWindow,
    val review: DietReview
)

/**
 * Computes adherence from explicitly recorded meals and provides an educational, read-only review.
 * No result changes the meal plan, targets, or schedule.
 */
object DietAdherenceAndReviewCalculator {
    private val windows = listOf(7, 14, 28)

    fun calculate(
        checkIns: List<MealCheckInEntity>,
        bodyWeights: List<BodyWeightEntity>,
        waistMeasurements: List<WaistMeasurementEntity>,
        profile: MetabolicProfileEntity?,
        today: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        healthMetrics: List<DailyHealthMetricEntity> = emptyList()
    ): DietAdherenceAndReview {
        val adherence = windows.associateWith { days ->
            adherenceFor(checkIns, today, days)
        }
        val weightPoints = BodyWeightTrendCalculator.calculate(
            entries = bodyWeights,
            referenceDate = today,
            zoneId = zoneId
        ).dailyPoints.map { it.date to it.movingAverageKg }
        val waistPoints = MeasurementTrendCalculator.calculate(
            entries = waistMeasurements,
            referenceDate = today,
            zoneId = zoneId,
            idSelector = { it.id },
            valueSelector = { it.circumferenceCm },
            measuredAtSelector = { it.measuredAtEpochMs }
        ).dailyPoints
        val weightChange = weeklyPercentChange(weightPoints, today)
        val waistChange = weeklyAbsoluteChange(waistPoints.map { it.date to it.movingAverage }, today)
        val activeDays = adherence.getValue(14).activeDays
        val previousWeightDays = bodyWeights.countDistinctDatesInRange(
            start = today.minusDays(13),
            endInclusive = today.minusDays(7),
            zoneId = zoneId
        )
        val recentWeightDays = bodyWeights.countDistinctDatesInRange(
            start = today.minusDays(6),
            endInclusive = today,
            zoneId = zoneId
        )
        val missing = buildList {
            if (activeDays < MIN_ACTIVE_DAYS_FOR_REVIEW) {
                add("check-ins em pelo menos $MIN_ACTIVE_DAYS_FOR_REVIEW dias nos últimos 14 dias")
            }
            if (previousWeightDays < MIN_WEIGHT_DAYS_PER_WEEK || recentWeightDays < MIN_WEIGHT_DAYS_PER_WEEK) {
                add("pelo menos $MIN_WEIGHT_DAYS_PER_WEEK pesagens válidas em cada uma das duas últimas janelas semanais")
            }
        }
        val currentAdherencePercent = adherence.getValue(14).adherencePercent
        val review = when {
            missing.isNotEmpty() -> DietReview(
                message = "Coletando dados para leitura confiável.",
                weightChangePercentPerWeek = weightChange,
                waistChangeCmPerWeek = waistChange,
                missingData = missing
            )
            profile == null -> DietReview(
                message = "Configure seu objetivo nutricional para receber uma leitura educativa.",
                weightChangePercentPerWeek = weightChange,
                waistChangeCmPerWeek = waistChange
            )
            currentAdherencePercent != null && currentAdherencePercent < ADHERENCE_THRESHOLD_PERCENT -> DietReview(
                message = "Aderência atual em ${formatPercent(currentAdherencePercent)}% — priorize seguir mais refeições do plano antes de ajustar calorias.",
                weightChangePercentPerWeek = weightChange,
                waistChangeCmPerWeek = waistChange
            )
            weightChange == null -> DietReview(
                message = "Coletando dados para leitura confiável da tendência de peso.",
                missingData = listOf("duas médias móveis de peso de 7 dias"),
                waistChangeCmPerWeek = waistChange
            )
            else -> recommendation(profile.goal, weightChange, waistChange)
        }
        val healthNotes = HealthInsightsCalculator.buildDietContextNotes(
            metrics = healthMetrics,
            bodyWeights = bodyWeights,
            today = today,
            zoneId = zoneId
        )
        return DietAdherenceAndReview(
            last7Days = adherence.getValue(7),
            last14Days = adherence.getValue(14),
            last28Days = adherence.getValue(28),
            review = review.copy(healthContextNotes = healthNotes)
        )
    }

    private fun adherenceFor(
        checkIns: List<MealCheckInEntity>,
        today: LocalDate,
        days: Int
    ): DietAdherenceWindow {
        val startEpochDay = today.minusDays(days - 1L).toEpochDay()
        val endEpochDay = today.toEpochDay()
        val included = checkIns.filter { it.dateEpochDay in startEpochDay..endEpochDay }
        val adhered = included.count {
            it.status == MealCheckInStatus.FOLLOWED_PLAN ||
                it.status == MealCheckInStatus.SWAPPED_OPTION
        }
        return DietAdherenceWindow(
            days = days,
            adherencePercent = (adhered * 100.0 / included.size).takeIf { included.isNotEmpty() },
            followedMeals = adhered,
            registeredMeals = included.size,
            activeDays = included.map { it.dateEpochDay }.distinct().size
        )
    }

    private fun recommendation(
        goal: NutritionGoal,
        weightChangePercent: Double,
        waistChangeCm: Double?
    ): DietReview {
        val message = when (goal) {
            NutritionGoal.CUTTING -> when {
                weightChangePercent < -1.2 ->
                    "Queda acelerada — avalie manter ou subir ~150 kcal para preservar massa magra."
                weightChangePercent in -1.0..-0.25 || (waistChangeCm != null && waistChangeCm < 0.0) ->
                    "Ritmo alinhado ao objetivo — mantenha o plano atual."
                else -> "Boa aderência com tendência estável — considere revisar -150 a -250 kcal na meta."
            }
            NutritionGoal.BULKING -> when {
                weightChangePercent > 0.7 ->
                    "Ganho acelerado — avalie moderar o superávit para evitar acúmulo de gordura."
                weightChangePercent in 0.1..0.5 ->
                    "Evolução controlada — mantenha o plano."
                else -> "Tendência estável com boa aderência — considere revisar +150 a +250 kcal."
            }
            NutritionGoal.MAINTENANCE -> if (kotlin.math.abs(weightChangePercent) <= 0.5) {
                "Peso estável na manutenção."
            } else {
                val direction = if (weightChangePercent > 0.0) "reduzir" else "aumentar"
                "Tendência fora da faixa de manutenção — considere revisar ${direction} ~150 kcal."
            }
        }
        return DietReview(
            message = message,
            weightChangePercentPerWeek = weightChangePercent,
            waistChangeCmPerWeek = waistChangeCm
        )
    }

    private fun weeklyPercentChange(points: List<Pair<LocalDate, Double?>>, today: LocalDate): Double? {
        val last = points.lastOrNull { it.first <= today && it.second != null }?.second ?: return null
        val comparison = points.lastOrNull {
            it.first <= today.minusDays(7) && it.second != null
        }?.second ?: return null
        if (comparison <= 0.0) return null
        return (last - comparison) / comparison * 100.0
    }

    private fun weeklyAbsoluteChange(points: List<Pair<LocalDate, Double?>>, today: LocalDate): Double? {
        val last = points.lastOrNull { it.first <= today && it.second != null }?.second ?: return null
        val comparison = points.lastOrNull {
            it.first <= today.minusDays(7) && it.second != null
        }?.second ?: return null
        return last - comparison
    }

    private fun List<BodyWeightEntity>.countDistinctDatesInRange(
        start: LocalDate,
        endInclusive: LocalDate,
        zoneId: ZoneId
    ): Int {
        return mapNotNull { entry ->
            Instant.ofEpochMilli(entry.measuredAtEpochMs).atZone(zoneId).toLocalDate()
                .takeIf { it in start..endInclusive }
        }.distinct().size
    }

    private fun formatPercent(value: Double): String =
        String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.0f", value)

    private const val MIN_ACTIVE_DAYS_FOR_REVIEW = 7
    private const val MIN_WEIGHT_DAYS_PER_WEEK = 2
    private const val ADHERENCE_THRESHOLD_PERCENT = 75.0
}
