package com.gymslut.app.core.gamification

import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import java.time.LocalDate
import java.time.ZoneId

/**
 * Domínios que alimentam o motor determinístico de gamificação, com XP por evento
 * e teto diário anti-farming explicitados por domínio.
 */
enum class GamificationDomain(
    val labelPtBr: String,
    val xpPerEvent: Int,
    val dailyCapXp: Int
) {
    WORKOUT(
        labelPtBr = "Treinos",
        xpPerEvent = 50,
        dailyCapXp = 50
    ),
    DIET(
        labelPtBr = "Dieta",
        xpPerEvent = 10,
        dailyCapXp = 30
    ),
    BODY_MEASUREMENT(
        labelPtBr = "Medidas",
        xpPerEvent = 15,
        dailyCapXp = 30
    ),
    ACADEMY(
        labelPtBr = "Gym Academy",
        xpPerEvent = 5,
        dailyCapXp = 25
    );

    companion object {
        val totalDailyCapXp: Int = entries.sumOf { it.dailyCapXp }
    }
}

/**
 * Identificadores estáveis do catálogo inicial de conquistas derivadas do histórico.
 */
enum class GamificationAchievementId(
    val titlePtBr: String,
    val descriptionPtBr: String,
    val targetValue: Int
) {
    FIRST_WORKOUT(
        titlePtBr = "Primeiro treino",
        descriptionPtBr = "Conclua seu primeiro treino registrado.",
        targetValue = 1
    ),
    TEN_WORKOUTS(
        titlePtBr = "Ritmo firme",
        descriptionPtBr = "Conclua 10 treinos registrados.",
        targetValue = 10
    ),
    FIRST_WEEK_STREAK(
        titlePtBr = "Semana consistente",
        descriptionPtBr = "Alcance uma sequência de 7 dias ativos (dias de descanso não quebram).",
        targetValue = 7
    ),
    FIRST_DIET_CHECK_IN(
        titlePtBr = "Primeiro check-in",
        descriptionPtBr = "Registre seu primeiro check-in de refeição.",
        targetValue = 1
    ),
    THIRTY_DIET_CHECK_INS(
        titlePtBr = "Constância na dieta",
        descriptionPtBr = "Registre 30 check-ins de refeições.",
        targetValue = 30
    ),
    FIRST_BODY_MEASUREMENT(
        titlePtBr = "Primeira medida",
        descriptionPtBr = "Registre um peso corporal ou circunferência de cintura.",
        targetValue = 1
    ),
    TEN_ACADEMY_REVIEWS(
        titlePtBr = "Aprendiz da Academy",
        descriptionPtBr = "Conclua 10 revisões na Gym Academy.",
        targetValue = 10
    ),
    FIFTY_ACADEMY_REVIEWS(
        titlePtBr = "Mestre da técnica",
        descriptionPtBr = "Conclua 50 revisões na Gym Academy.",
        targetValue = 50
    )
}

data class DomainXpSummary(
    val domain: GamificationDomain,
    val totalXp: Long,
    val todayXp: Int,
    val dailyCapXp: Int,
    val totalQualifyingEvents: Int,
    val todayQualifyingEvents: Int
)

data class GamificationLevelProgress(
    val level: Int,
    val totalXp: Long,
    val currentLevelMinXp: Long,
    val nextLevelMinXp: Long,
    val xpIntoLevel: Long,
    val xpRequiredForNextLevel: Long,
    val progressFraction: Float
)

data class GamificationStreak(
    val currentDays: Int,
    val bestDays: Int,
    val activeDaysCount: Int
)

data class GamificationAchievement(
    val id: GamificationAchievementId,
    val titlePtBr: String,
    val descriptionPtBr: String,
    val targetValue: Int,
    val currentValue: Int,
    val unlocked: Boolean
)

/**
 * Entrada imutável do motor de gamificação. Data civil e fuso são sempre injetados
 * (via `CurrentDateProvider` / `ZoneId`) para preservar determinismo e Debug time-travel.
 */
data class GamificationInput(
    val today: LocalDate,
    val zoneId: ZoneId,
    val workoutSessions: List<WorkoutSessionEntity> = emptyList(),
    val mealCheckIns: List<MealCheckInEntity> = emptyList(),
    val bodyWeights: List<BodyWeightEntity> = emptyList(),
    val waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
    val academyReviewLogs: List<AcademyReviewLogEntity> = emptyList(),
    val activeWeeklySchedule: List<WeeklyScheduleEntity> = emptyList()
)

data class GamificationSnapshot(
    val totalXp: Long,
    val todayXp: Int,
    val todayCapXp: Int,
    val levelProgress: GamificationLevelProgress,
    val streak: GamificationStreak,
    val domainSummaries: List<DomainXpSummary>,
    val achievements: List<GamificationAchievement>
)
