package com.gymslut.app.core.gamification

import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import kotlin.math.min

/**
 * Motor puro e determinístico de gamificação (sem I/O, sem acesso direto ao relógio do sistema).
 *
 * Todo XP, nível, streak, métrica de constância e conquista é derivado dos registros reais
 * deduplicados por chave natural / data civil local. Edições, replays ou restauração do mesmo
 * backup geram exatamente o mesmo resultado (zero XP extra).
 */
object GamificationEngine {

    const val FIRM_WORKOUT_WEEK_MIN_DAYS: Int = 3
    const val ACTIVE_WEEK_MIN_DAYS: Int = 5
    const val MAX_NEXT_MILESTONES: Int = 3

    fun calculate(input: GamificationInput): GamificationSnapshot {
        val today = input.today
        val zoneId = input.zoneId

        // 1. Treinos concluídos (finishedAtEpochMs != null), deduplicados por dia civil local.
        val workoutDates = input.workoutSessions
            .asSequence()
            .mapNotNull { it.finishedAtEpochMs }
            .map { epochMsToLocalDate(it, zoneId) }
            .filter { !it.isAfter(today) }
            .toSet()

        val workoutSummary = DomainXpSummary(
            domain = GamificationDomain.WORKOUT,
            totalXp = workoutDates.size.toLong() * GamificationDomain.WORKOUT.xpPerEvent,
            todayXp = if (today in workoutDates) GamificationDomain.WORKOUT.xpPerEvent else 0,
            dailyCapXp = GamificationDomain.WORKOUT.dailyCapXp,
            totalQualifyingEvents = workoutDates.size,
            todayQualifyingEvents = if (today in workoutDates) 1 else 0
        )

        // 2. Check-ins de dieta deduplicados por (dateEpochDay, mealSlotId), mantendo o mais recente
        //    por (updatedAtEpochMs, id) para classificar dias aderentes vs OFF_PLAN.
        val dedupedDietByDate = input.mealCheckIns
            .asSequence()
            .map { checkIn -> LocalDate.ofEpochDay(checkIn.dateEpochDay) to checkIn }
            .filter { (date, _) -> !date.isAfter(today) }
            .groupBy { (date, checkIn) -> date to checkIn.mealSlotId }
            .values
            .map { entries ->
                entries.maxWith(compareBy({ it.second.updatedAtEpochMs }, { it.second.id }))
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

        val dietRegisteredDates = dedupedDietByDate.keys
        val dietAdherentDates = dedupedDietByDate
            .filterValues { checkIns ->
                checkIns.isNotEmpty() && checkIns.all { it.status != MealCheckInStatus.OFF_PLAN }
            }
            .keys

        val dietTotalEvents = dedupedDietByDate.values.sumOf { it.size }
        val dietTotalXp = dedupedDietByDate.values.sumOf { slots ->
            min(
                slots.size.toLong() * GamificationDomain.DIET.xpPerEvent,
                GamificationDomain.DIET.dailyCapXp.toLong()
            )
        }
        val dietTodayEvents = dedupedDietByDate[today]?.size ?: 0
        val dietTodayXp = min(
            dietTodayEvents * GamificationDomain.DIET.xpPerEvent,
            GamificationDomain.DIET.dailyCapXp
        )

        val dietSummary = DomainXpSummary(
            domain = GamificationDomain.DIET,
            totalXp = dietTotalXp,
            todayXp = dietTodayXp,
            dailyCapXp = GamificationDomain.DIET.dailyCapXp,
            totalQualifyingEvents = dietTotalEvents,
            todayQualifyingEvents = dietTodayEvents
        )

        // 3. Medidas corporais: 1x/dia para peso + 1x/dia para cintura (teto 30 XP/dia).
        //    Somam XP e conquistas próprias, mas ficam fora de activeDates e Dia Completo.
        val weightDates = input.bodyWeights
            .asSequence()
            .map { epochMsToLocalDate(it.measuredAtEpochMs, zoneId) }
            .filter { !it.isAfter(today) }
            .toSet()

        val waistDates = input.waistMeasurements
            .asSequence()
            .map { epochMsToLocalDate(it.measuredAtEpochMs, zoneId) }
            .filter { !it.isAfter(today) }
            .toSet()

        val measurementDates = weightDates + waistDates
        val measurementTotalEvents = weightDates.size + waistDates.size
        val measurementTotalXp = measurementDates.sumOf { date ->
            val countOnDate = (if (date in weightDates) 1 else 0) + (if (date in waistDates) 1 else 0)
            min(
                countOnDate.toLong() * GamificationDomain.BODY_MEASUREMENT.xpPerEvent,
                GamificationDomain.BODY_MEASUREMENT.dailyCapXp.toLong()
            )
        }
        val measurementTodayEvents =
            (if (today in weightDates) 1 else 0) + (if (today in waistDates) 1 else 0)
        val measurementTodayXp = min(
            measurementTodayEvents * GamificationDomain.BODY_MEASUREMENT.xpPerEvent,
            GamificationDomain.BODY_MEASUREMENT.dailyCapXp
        )

        val bodySummary = DomainXpSummary(
            domain = GamificationDomain.BODY_MEASUREMENT,
            totalXp = measurementTotalXp,
            todayXp = measurementTodayXp,
            dailyCapXp = GamificationDomain.BODY_MEASUREMENT.dailyCapXp,
            totalQualifyingEvents = measurementTotalEvents,
            todayQualifyingEvents = measurementTodayEvents
        )

        // 4. Revisões Gym Academy deduplicadas por requestKey único (ordem determinística por timestamp).
        val uniqueAcademyReviews = input.academyReviewLogs
            .asSequence()
            .filter { it.requestKey.isNotBlank() }
            .sortedWith(compareBy({ it.reviewedAtEpochMs }, { it.requestKey }))
            .distinctBy { it.requestKey }
            .map { epochMsToLocalDate(it.reviewedAtEpochMs, zoneId) }
            .filter { !it.isAfter(today) }
            .toList()

        val academyCountsByDate = uniqueAcademyReviews.groupingBy { it }.eachCount()
        val academyStudyDates = academyCountsByDate.keys
        val academyTotalXp = academyCountsByDate.values.sumOf { count ->
            min(
                count.toLong() * GamificationDomain.ACADEMY.xpPerEvent,
                GamificationDomain.ACADEMY.dailyCapXp.toLong()
            )
        }
        val academyTodayEvents = academyCountsByDate[today] ?: 0
        val academyTodayXp = min(
            academyTodayEvents * GamificationDomain.ACADEMY.xpPerEvent,
            GamificationDomain.ACADEMY.dailyCapXp
        )

        val academySummary = DomainXpSummary(
            domain = GamificationDomain.ACADEMY,
            totalXp = academyTotalXp,
            todayXp = academyTodayXp,
            dailyCapXp = GamificationDomain.ACADEMY.dailyCapXp,
            totalQualifyingEvents = uniqueAcademyReviews.size,
            todayQualifyingEvents = academyTodayEvents
        )

        val domainSummaries = listOf(workoutSummary, dietSummary, bodySummary, academySummary)
        val totalXp = domainSummaries.sumOf { it.totalXp }
        val todayXp = domainSummaries.sumOf { it.todayXp }
        val levelProgress = GamificationLevelCurve.evaluate(totalXp)

        // Constância global exclui BODY_MEASUREMENT para não incentivar pesagem diária artificial.
        val activeDates = workoutDates + dietRegisteredDates + academyStudyDates
        val restDaysOfWeek = extractRestDaysOfWeek(input.activeWeeklySchedule)
        val streak = calculateStreak(
            today = today,
            activeDates = activeDates,
            restDaysOfWeek = restDaysOfWeek
        )

        val firmWorkoutWeeks = calculateWeeklyStreak(
            today = today,
            dates = workoutDates,
            minDaysPerWeek = FIRM_WORKOUT_WEEK_MIN_DAYS
        )
        val activeWeeks = calculateWeeklyStreak(
            today = today,
            dates = activeDates,
            minDaysPerWeek = ACTIVE_WEEK_MIN_DAYS
        )
        val completeDates = workoutDates
            .intersect(dietRegisteredDates)
            .intersect(academyStudyDates)

        val consistency = GamificationConsistencyStats(
            currentFirmWorkoutWeeks = firmWorkoutWeeks.current,
            bestFirmWorkoutWeeks = firmWorkoutWeeks.best,
            totalFirmWorkoutWeeks = firmWorkoutWeeks.total,
            currentActiveWeeks = activeWeeks.current,
            bestActiveWeeks = activeWeeks.best,
            totalActiveWeeks = activeWeeks.total,
            workoutDaysCount = workoutDates.size,
            dietRegisteredDaysCount = dietRegisteredDates.size,
            dietAdherentDaysCount = dietAdherentDates.size,
            bodyMeasurementDaysCount = measurementDates.size,
            academyStudyDaysCount = academyStudyDates.size,
            completeDaysCount = completeDates.size
        )

        val achievements = evaluateAchievements(
            streak = streak,
            consistency = consistency,
            dietCheckInCount = dietTotalEvents,
            bodyMeasurementCount = measurementTotalEvents,
            academyReviewCount = uniqueAcademyReviews.size
        )
        val nextMilestones = selectNextMilestones(achievements)

        return GamificationSnapshot(
            totalXp = totalXp,
            todayXp = todayXp,
            todayCapXp = GamificationDomain.totalDailyCapXp,
            levelProgress = levelProgress,
            streak = streak,
            consistency = consistency,
            domainSummaries = domainSummaries,
            achievements = achievements,
            nextMilestones = nextMilestones
        )
    }

    internal data class WeeklyStreakResult(
        val current: Int,
        val best: Int,
        val total: Int
    )

    internal fun weekStartMonday(date: LocalDate): LocalDate =
        date.with(WeekFields.ISO.dayOfWeek(), 1L)

    /**
     * Calcula sequência atual, recorde e total de semanas calendário ISO (Seg–Dom) que
     * atingem `minDaysPerWeek` dias distintos.
     *
     * Se a semana corrente ainda não atingiu o limiar, ela não quebra a sequência atual
     * vinda da semana ISO imediatamente anterior.
     */
    internal fun calculateWeeklyStreak(
        today: LocalDate,
        dates: Set<LocalDate>,
        minDaysPerWeek: Int
    ): WeeklyStreakResult {
        val validDates = dates.filter { !it.isAfter(today) }.toSet()
        if (validDates.isEmpty()) {
            return WeeklyStreakResult(current = 0, best = 0, total = 0)
        }

        val qualifyingWeeks = validDates
            .groupBy { weekStartMonday(it) }
            .filterValues { it.size >= minDaysPerWeek }
            .keys

        if (qualifyingWeeks.isEmpty()) {
            return WeeklyStreakResult(current = 0, best = 0, total = 0)
        }

        val currentWeek = weekStartMonday(today)
        val firstWeek = qualifyingWeeks.min()

        var running = 0
        var best = 0
        var cursor = firstWeek
        while (!cursor.isAfter(currentWeek)) {
            when {
                cursor in qualifyingWeeks -> {
                    running += 1
                    if (running > best) best = running
                }
                cursor != currentWeek -> {
                    running = 0
                }
            }
            cursor = cursor.plusWeeks(1)
        }

        var current = 0
        var backCursor = currentWeek
        while (!backCursor.isBefore(firstWeek)) {
            when {
                backCursor in qualifyingWeeks -> {
                    current += 1
                }
                backCursor == currentWeek -> {
                    // Semana ISO corrente ainda está em aberto.
                }
                else -> break
            }
            backCursor = backCursor.minusWeeks(1)
        }

        return WeeklyStreakResult(
            current = current,
            best = maxOf(best, current),
            total = qualifyingWeeks.size
        )
    }

    internal fun extractRestDaysOfWeek(schedule: List<WeeklyScheduleEntity>): Set<Int> {
        if (schedule.isEmpty()) return emptySet()
        return schedule
            .asSequence()
            .filter { it.workoutTemplateId == null && it.dayOfWeek in 1..7 }
            .map { it.dayOfWeek }
            .toSet()
    }

    /**
     * Calcula a sequência atual e recorde sobre dias civis locais.
     *
     * - Dias anteriores ao primeiro registro não quebram nem contam.
     * - Dias de descanso do cronograma semanal ativo preservam a sequência sem inflar a contagem.
     * - Se `today` ainda não tem registro, não quebra a sequência atual (o dia ainda está em aberto).
     */
    internal fun calculateStreak(
        today: LocalDate,
        activeDates: Set<LocalDate>,
        restDaysOfWeek: Set<Int>
    ): GamificationStreak {
        val validDates = activeDates.filter { !it.isAfter(today) }.toSet()
        if (validDates.isEmpty()) {
            return GamificationStreak(currentDays = 0, bestDays = 0, activeDaysCount = 0)
        }

        val firstDate = validDates.min()
        var running = 0
        var best = 0
        var cursor = firstDate
        while (!cursor.isAfter(today)) {
            when {
                cursor in validDates -> {
                    running += 1
                    if (running > best) best = running
                }
                cursor.dayOfWeek.value in restDaysOfWeek -> {
                    // Dia de descanso preserva a sequência sem somar pontos extras.
                }
                cursor != today -> {
                    running = 0
                }
            }
            cursor = cursor.plusDays(1)
        }

        var current = 0
        var backCursor = today
        while (!backCursor.isBefore(firstDate)) {
            when {
                backCursor in validDates -> {
                    current += 1
                }
                backCursor == today -> {
                    // Dia corrente ainda pode ser registrado até o fim do dia civil local.
                }
                backCursor.dayOfWeek.value in restDaysOfWeek -> {
                    // Dia de descanso preserva a sequência.
                }
                else -> break
            }
            backCursor = backCursor.minusDays(1)
        }

        return GamificationStreak(
            currentDays = current,
            bestDays = maxOf(best, current),
            activeDaysCount = validDates.size
        )
    }

    internal fun selectNextMilestones(
        achievements: List<GamificationAchievement>,
        limit: Int = MAX_NEXT_MILESTONES
    ): List<GamificationAchievement> = achievements
        .asSequence()
        .filterNot { it.unlocked }
        .sortedWith(
            compareByDescending<GamificationAchievement> {
                it.currentValue.toDouble() / it.targetValue.coerceAtLeast(1).toDouble()
            }
                .thenBy { it.targetValue - it.currentValue }
                .thenBy { it.id.ordinal }
        )
        .take(limit.coerceAtLeast(0))
        .toList()

    private fun evaluateAchievements(
        streak: GamificationStreak,
        consistency: GamificationConsistencyStats,
        dietCheckInCount: Int,
        bodyMeasurementCount: Int,
        academyReviewCount: Int
    ): List<GamificationAchievement> {
        fun build(id: GamificationAchievementId, rawProgress: Int): GamificationAchievement {
            val clamped = rawProgress.coerceAtLeast(0)
            return GamificationAchievement(
                id = id,
                titlePtBr = id.titlePtBr,
                descriptionPtBr = id.descriptionPtBr,
                targetValue = id.targetValue,
                currentValue = min(clamped, id.targetValue),
                unlocked = clamped >= id.targetValue,
                category = id.category
            )
        }

        return GamificationAchievementId.entries.map { id ->
            val rawProgress = when (id) {
                GamificationAchievementId.FIRST_WORKOUT,
                GamificationAchievementId.TEN_WORKOUTS,
                GamificationAchievementId.TWENTY_FIVE_WORKOUTS,
                GamificationAchievementId.FIFTY_WORKOUTS,
                GamificationAchievementId.HUNDRED_WORKOUTS -> consistency.workoutDaysCount

                GamificationAchievementId.FIRST_WEEK_STREAK,
                GamificationAchievementId.STREAK_14_DAYS,
                GamificationAchievementId.STREAK_30_DAYS,
                GamificationAchievementId.STREAK_60_DAYS,
                GamificationAchievementId.STREAK_100_DAYS,
                GamificationAchievementId.STREAK_180_DAYS,
                GamificationAchievementId.STREAK_365_DAYS -> streak.bestDays

                GamificationAchievementId.ACTIVE_DAYS_30,
                GamificationAchievementId.ACTIVE_DAYS_90,
                GamificationAchievementId.ACTIVE_DAYS_180,
                GamificationAchievementId.ACTIVE_DAYS_365 -> streak.activeDaysCount

                GamificationAchievementId.FIRM_WORKOUT_WEEKS_4,
                GamificationAchievementId.FIRM_WORKOUT_WEEKS_12 -> consistency.totalFirmWorkoutWeeks

                GamificationAchievementId.ACTIVE_WEEKS_12 -> consistency.totalActiveWeeks

                GamificationAchievementId.FIRST_DIET_CHECK_IN,
                GamificationAchievementId.THIRTY_DIET_CHECK_INS -> dietCheckInCount

                GamificationAchievementId.DIET_REGISTERED_DAYS_7,
                GamificationAchievementId.DIET_REGISTERED_DAYS_30 -> consistency.dietRegisteredDaysCount

                GamificationAchievementId.DIET_ADHERENT_DAYS_7,
                GamificationAchievementId.DIET_ADHERENT_DAYS_30 -> consistency.dietAdherentDaysCount

                GamificationAchievementId.FIRST_BODY_MEASUREMENT -> bodyMeasurementCount

                GamificationAchievementId.BODY_MEASUREMENT_DAYS_7,
                GamificationAchievementId.BODY_MEASUREMENT_DAYS_30 -> consistency.bodyMeasurementDaysCount

                GamificationAchievementId.TEN_ACADEMY_REVIEWS,
                GamificationAchievementId.FIFTY_ACADEMY_REVIEWS,
                GamificationAchievementId.TWO_HUNDRED_ACADEMY_REVIEWS -> academyReviewCount

                GamificationAchievementId.ACADEMY_STUDY_DAYS_14 -> consistency.academyStudyDaysCount

                GamificationAchievementId.COMPLETE_DAY_1,
                GamificationAchievementId.COMPLETE_DAY_7,
                GamificationAchievementId.COMPLETE_DAY_30 -> consistency.completeDaysCount
            }
            build(id, rawProgress)
        }
    }

    private fun epochMsToLocalDate(epochMs: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
}
