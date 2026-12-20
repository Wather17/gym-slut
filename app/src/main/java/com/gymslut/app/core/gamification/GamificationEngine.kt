package com.gymslut.app.core.gamification

import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min

/**
 * Motor puro e determinístico de gamificação (sem I/O, sem acesso direto ao relógio do sistema).
 *
 * Todo XP, nível, streak e conquista é derivado dos registros reais deduplicados por chave
 * natural / data civil local. Edições, replays ou restauração do mesmo backup geram exatamente
 * o mesmo resultado (zero XP extra).
 */
object GamificationEngine {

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

        // 2. Check-ins de dieta deduplicados por (dateEpochDay, mealSlotId), com teto diário.
        val dietKeysByDate = input.mealCheckIns
            .asSequence()
            .map { checkIn -> LocalDate.ofEpochDay(checkIn.dateEpochDay) to checkIn.mealSlotId }
            .filter { (date, _) -> !date.isAfter(today) }
            .distinct()
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

        val dietTotalEvents = dietKeysByDate.values.sumOf { it.size }
        val dietTotalXp = dietKeysByDate.values.sumOf { slots ->
            min(
                slots.size.toLong() * GamificationDomain.DIET.xpPerEvent,
                GamificationDomain.DIET.dailyCapXp.toLong()
            )
        }
        val dietTodayEvents = dietKeysByDate[today]?.size ?: 0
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

        val activeDates = workoutDates + dietKeysByDate.keys + measurementDates + academyCountsByDate.keys
        val restDaysOfWeek = extractRestDaysOfWeek(input.activeWeeklySchedule)
        val streak = calculateStreak(
            today = today,
            activeDates = activeDates,
            restDaysOfWeek = restDaysOfWeek
        )

        val achievements = evaluateAchievements(
            workoutCount = workoutDates.size,
            bestStreakDays = streak.bestDays,
            dietCheckInCount = dietTotalEvents,
            bodyMeasurementCount = measurementTotalEvents,
            academyReviewCount = uniqueAcademyReviews.size
        )

        return GamificationSnapshot(
            totalXp = totalXp,
            todayXp = todayXp,
            todayCapXp = GamificationDomain.totalDailyCapXp,
            levelProgress = levelProgress,
            streak = streak,
            domainSummaries = domainSummaries,
            achievements = achievements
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

    private fun evaluateAchievements(
        workoutCount: Int,
        bestStreakDays: Int,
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
                unlocked = clamped >= id.targetValue
            )
        }

        return listOf(
            build(GamificationAchievementId.FIRST_WORKOUT, workoutCount),
            build(GamificationAchievementId.TEN_WORKOUTS, workoutCount),
            build(GamificationAchievementId.FIRST_WEEK_STREAK, bestStreakDays),
            build(GamificationAchievementId.FIRST_DIET_CHECK_IN, dietCheckInCount),
            build(GamificationAchievementId.THIRTY_DIET_CHECK_INS, dietCheckInCount),
            build(GamificationAchievementId.FIRST_BODY_MEASUREMENT, bodyMeasurementCount),
            build(GamificationAchievementId.TEN_ACADEMY_REVIEWS, academyReviewCount),
            build(GamificationAchievementId.FIFTY_ACADEMY_REVIEWS, academyReviewCount)
        )
    }

    private fun epochMsToLocalDate(epochMs: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
}
