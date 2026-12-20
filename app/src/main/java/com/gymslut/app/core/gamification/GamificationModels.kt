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
 * Patentes discretas de nível exibidas junto ao progresso de XP.
 */
enum class GamificationRankTier(
    val labelPtBr: String,
    val minLevel: Int
) {
    BEGINNER(labelPtBr = "Iniciante", minLevel = 1),
    CONSISTENT(labelPtBr = "Consistente", minLevel = 5),
    DISCIPLINED(labelPtBr = "Disciplinado", minLevel = 10),
    VETERAN(labelPtBr = "Veterano", minLevel = 20),
    REFERENCE(labelPtBr = "Referência", minLevel = 35),
    LEGEND(labelPtBr = "Lenda", minLevel = 50)
}

/**
 * Categorias funcionais usadas para organizar e filtrar as conquistas.
 */
enum class GamificationAchievementCategory(
    val labelPtBr: String
) {
    CONSISTENCY(labelPtBr = "Constância"),
    WORKOUT(labelPtBr = "Treinos"),
    DIET(labelPtBr = "Dieta"),
    BODY_MEASUREMENT(labelPtBr = "Medidas"),
    ACADEMY(labelPtBr = "Gym Academy"),
    MULTI_DOMAIN(labelPtBr = "Dia Completo")
}

/**
 * Identificadores estáveis do catálogo de 35 conquistas derivadas do histórico.
 */
enum class GamificationAchievementId(
    val titlePtBr: String,
    val descriptionPtBr: String,
    val targetValue: Int,
    val category: GamificationAchievementCategory
) {
    FIRST_WORKOUT(
        titlePtBr = "Primeiro treino",
        descriptionPtBr = "Conclua seu primeiro treino registrado.",
        targetValue = 1,
        category = GamificationAchievementCategory.WORKOUT
    ),
    TEN_WORKOUTS(
        titlePtBr = "Ritmo firme",
        descriptionPtBr = "Conclua 10 treinos registrados.",
        targetValue = 10,
        category = GamificationAchievementCategory.WORKOUT
    ),
    TWENTY_FIVE_WORKOUTS(
        titlePtBr = "25 treinos",
        descriptionPtBr = "Conclua 25 treinos registrados.",
        targetValue = 25,
        category = GamificationAchievementCategory.WORKOUT
    ),
    FIFTY_WORKOUTS(
        titlePtBr = "50 treinos",
        descriptionPtBr = "Conclua 50 treinos registrados.",
        targetValue = 50,
        category = GamificationAchievementCategory.WORKOUT
    ),
    HUNDRED_WORKOUTS(
        titlePtBr = "Centurião do treino",
        descriptionPtBr = "Conclua 100 treinos registrados.",
        targetValue = 100,
        category = GamificationAchievementCategory.WORKOUT
    ),
    FIRST_WEEK_STREAK(
        titlePtBr = "Semana consistente",
        descriptionPtBr = "Alcance uma sequência de 7 dias ativos (dias de descanso não quebram).",
        targetValue = 7,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_14_DAYS(
        titlePtBr = "Duas semanas seguidas",
        descriptionPtBr = "Alcance uma sequência de 14 dias ativos.",
        targetValue = 14,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_30_DAYS(
        titlePtBr = "Mês de constância",
        descriptionPtBr = "Alcance uma sequência de 30 dias ativos.",
        targetValue = 30,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_60_DAYS(
        titlePtBr = "Dois meses no ritmo",
        descriptionPtBr = "Alcance uma sequência de 60 dias ativos.",
        targetValue = 60,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_100_DAYS(
        titlePtBr = "Centena ativa",
        descriptionPtBr = "Alcance uma sequência de 100 dias ativos.",
        targetValue = 100,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_180_DAYS(
        titlePtBr = "Semestre firme",
        descriptionPtBr = "Alcance uma sequência de 180 dias ativos.",
        targetValue = 180,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    STREAK_365_DAYS(
        titlePtBr = "Um ano de constância",
        descriptionPtBr = "Alcance uma sequência de 365 dias ativos.",
        targetValue = 365,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    ACTIVE_DAYS_30(
        titlePtBr = "30 dias ativos",
        descriptionPtBr = "Acumule 30 dias com treino, dieta ou estudo.",
        targetValue = 30,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    ACTIVE_DAYS_90(
        titlePtBr = "90 dias ativos",
        descriptionPtBr = "Acumule 90 dias com treino, dieta ou estudo.",
        targetValue = 90,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    ACTIVE_DAYS_180(
        titlePtBr = "180 dias ativos",
        descriptionPtBr = "Acumule 180 dias com treino, dieta ou estudo.",
        targetValue = 180,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    ACTIVE_DAYS_365(
        titlePtBr = "365 dias ativos",
        descriptionPtBr = "Acumule 365 dias com treino, dieta ou estudo.",
        targetValue = 365,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    FIRM_WORKOUT_WEEKS_4(
        titlePtBr = "4 semanas firmes",
        descriptionPtBr = "Complete 4 semanas ISO com pelo menos 3 treinos.",
        targetValue = 4,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    FIRM_WORKOUT_WEEKS_12(
        titlePtBr = "12 semanas firmes",
        descriptionPtBr = "Complete 12 semanas ISO com pelo menos 3 treinos.",
        targetValue = 12,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    ACTIVE_WEEKS_12(
        titlePtBr = "12 semanas ativas",
        descriptionPtBr = "Complete 12 semanas ISO com pelo menos 5 dias ativos.",
        targetValue = 12,
        category = GamificationAchievementCategory.CONSISTENCY
    ),
    FIRST_DIET_CHECK_IN(
        titlePtBr = "Primeiro check-in",
        descriptionPtBr = "Registre seu primeiro check-in de refeição.",
        targetValue = 1,
        category = GamificationAchievementCategory.DIET
    ),
    THIRTY_DIET_CHECK_INS(
        titlePtBr = "Constância na dieta",
        descriptionPtBr = "Registre 30 check-ins de refeições.",
        targetValue = 30,
        category = GamificationAchievementCategory.DIET
    ),
    DIET_REGISTERED_DAYS_7(
        titlePtBr = "7 dias de registro",
        descriptionPtBr = "Registre refeições em 7 dias diferentes.",
        targetValue = 7,
        category = GamificationAchievementCategory.DIET
    ),
    DIET_REGISTERED_DAYS_30(
        titlePtBr = "30 dias de registro",
        descriptionPtBr = "Registre refeições em 30 dias diferentes.",
        targetValue = 30,
        category = GamificationAchievementCategory.DIET
    ),
    DIET_ADHERENT_DAYS_7(
        titlePtBr = "7 dias aderentes",
        descriptionPtBr = "Complete 7 dias de dieta sem registros fora do plano.",
        targetValue = 7,
        category = GamificationAchievementCategory.DIET
    ),
    DIET_ADHERENT_DAYS_30(
        titlePtBr = "30 dias aderentes",
        descriptionPtBr = "Complete 30 dias de dieta sem registros fora do plano.",
        targetValue = 30,
        category = GamificationAchievementCategory.DIET
    ),
    FIRST_BODY_MEASUREMENT(
        titlePtBr = "Primeira medida",
        descriptionPtBr = "Registre um peso corporal ou circunferência de cintura.",
        targetValue = 1,
        category = GamificationAchievementCategory.BODY_MEASUREMENT
    ),
    BODY_MEASUREMENT_DAYS_7(
        titlePtBr = "7 dias medidos",
        descriptionPtBr = "Registre peso ou cintura em 7 dias diferentes.",
        targetValue = 7,
        category = GamificationAchievementCategory.BODY_MEASUREMENT
    ),
    BODY_MEASUREMENT_DAYS_30(
        titlePtBr = "30 dias medidos",
        descriptionPtBr = "Registre peso ou cintura em 30 dias diferentes.",
        targetValue = 30,
        category = GamificationAchievementCategory.BODY_MEASUREMENT
    ),
    TEN_ACADEMY_REVIEWS(
        titlePtBr = "Aprendiz da Academy",
        descriptionPtBr = "Conclua 10 revisões na Gym Academy.",
        targetValue = 10,
        category = GamificationAchievementCategory.ACADEMY
    ),
    FIFTY_ACADEMY_REVIEWS(
        titlePtBr = "Mestre da técnica",
        descriptionPtBr = "Conclua 50 revisões na Gym Academy.",
        targetValue = 50,
        category = GamificationAchievementCategory.ACADEMY
    ),
    TWO_HUNDRED_ACADEMY_REVIEWS(
        titlePtBr = "Erudito do treino",
        descriptionPtBr = "Conclua 200 revisões na Gym Academy.",
        targetValue = 200,
        category = GamificationAchievementCategory.ACADEMY
    ),
    ACADEMY_STUDY_DAYS_14(
        titlePtBr = "14 dias de estudo",
        descriptionPtBr = "Estude na Gym Academy em 14 dias diferentes.",
        targetValue = 14,
        category = GamificationAchievementCategory.ACADEMY
    ),
    COMPLETE_DAY_1(
        titlePtBr = "Primeiro dia completo",
        descriptionPtBr = "Registre treino, dieta e estudo na Academy no mesmo dia.",
        targetValue = 1,
        category = GamificationAchievementCategory.MULTI_DOMAIN
    ),
    COMPLETE_DAY_7(
        titlePtBr = "7 dias completos",
        descriptionPtBr = "Complete 7 dias com treino, dieta e Academy.",
        targetValue = 7,
        category = GamificationAchievementCategory.MULTI_DOMAIN
    ),
    COMPLETE_DAY_30(
        titlePtBr = "30 dias completos",
        descriptionPtBr = "Complete 30 dias com treino, dieta e Academy.",
        targetValue = 30,
        category = GamificationAchievementCategory.MULTI_DOMAIN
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
    val progressFraction: Float,
    val rankTier: GamificationRankTier
)

data class GamificationStreak(
    val currentDays: Int,
    val bestDays: Int,
    val activeDaysCount: Int
)

data class GamificationConsistencyStats(
    val currentFirmWorkoutWeeks: Int,
    val bestFirmWorkoutWeeks: Int,
    val totalFirmWorkoutWeeks: Int,
    val currentActiveWeeks: Int,
    val bestActiveWeeks: Int,
    val totalActiveWeeks: Int,
    val workoutDaysCount: Int,
    val dietRegisteredDaysCount: Int,
    val dietAdherentDaysCount: Int,
    val bodyMeasurementDaysCount: Int,
    val academyStudyDaysCount: Int,
    val completeDaysCount: Int
)

data class GamificationAchievement(
    val id: GamificationAchievementId,
    val titlePtBr: String,
    val descriptionPtBr: String,
    val targetValue: Int,
    val currentValue: Int,
    val unlocked: Boolean,
    val category: GamificationAchievementCategory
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
    val consistency: GamificationConsistencyStats,
    val domainSummaries: List<DomainXpSummary>,
    val achievements: List<GamificationAchievement>,
    val nextMilestones: List<GamificationAchievement>
)
