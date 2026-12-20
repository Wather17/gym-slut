package com.gymslut.app.core.gamification

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class GamificationEngineTest {

    private val spZone: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val today: LocalDate = LocalDate.of(2026, 12, 19)

    private fun epochMsAt(date: LocalDate, hour: Int = 10, minute: Int = 0, zoneId: ZoneId = spZone): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zoneId).toInstant().toEpochMilli()

    private fun workout(id: Long, finishedDate: LocalDate?, name: String = "Treino A"): WorkoutSessionEntity =
        WorkoutSessionEntity(
            id = id,
            workoutNameSnapshot = name,
            startedAtEpochMs = epochMsAt(finishedDate ?: today, 8, 0),
            finishedAtEpochMs = finishedDate?.let { epochMsAt(it, 9, 0) }
        )

    private fun mealCheckIn(
        id: Long,
        date: LocalDate,
        slotId: Long,
        status: MealCheckInStatus = MealCheckInStatus.FOLLOWED_PLAN
    ): MealCheckInEntity = MealCheckInEntity(
        id = id,
        dateEpochDay = date.toEpochDay(),
        mealPlanId = 1L,
        mealSlotId = slotId,
        status = status,
        followedOptionId = if (status == MealCheckInStatus.OFF_PLAN) null else 1L,
        updatedAtEpochMs = epochMsAt(date, 12, 0)
    )

    private fun weight(id: Long, date: LocalDate, kg: Double = 80.0, hour: Int = 7): BodyWeightEntity =
        BodyWeightEntity(id = id, weightKg = kg, measuredAtEpochMs = epochMsAt(date, hour, 0))

    private fun waist(id: Long, date: LocalDate, cm: Double = 82.0, hour: Int = 7): WaistMeasurementEntity =
        WaistMeasurementEntity(id = id, circumferenceCm = cm, measuredAtEpochMs = epochMsAt(date, hour, 30))

    private fun academyReview(
        id: Long,
        requestKey: String,
        date: LocalDate,
        hour: Int = 19,
        minute: Int = 0
    ): AcademyReviewLogEntity = AcademyReviewLogEntity(
        id = id,
        cardId = 1L,
        requestKey = requestKey,
        rating = AcademyRating.GOOD,
        reviewedAtEpochMs = epochMsAt(date, hour, minute),
        previousState = AcademyCardState.NEW,
        nextState = AcademyCardState.REVIEW,
        previousIntervalDays = 0.0,
        nextIntervalDays = 3.0,
        stabilityBefore = 0.0,
        stabilityAfter = 2.0,
        difficultyBefore = 5.0,
        difficultyAfter = 5.0,
        elapsedDays = 0.0,
        scheduledDays = 3.0,
        desiredRetention = 0.90
    )

    @Test
    fun emptyHistory_returnsZeroXpLevelOneZeroStreakAndLockedAchievements() {
        val snapshot = GamificationEngine.calculate(GamificationInput(today = today, zoneId = spZone))

        assertEquals(0L, snapshot.totalXp)
        assertEquals(0, snapshot.todayXp)
        assertEquals(135, snapshot.todayCapXp)
        assertEquals(1, snapshot.levelProgress.level)
        assertEquals(0L, snapshot.levelProgress.currentLevelMinXp)
        assertEquals(100L, snapshot.levelProgress.nextLevelMinXp)
        assertEquals(0f, snapshot.levelProgress.progressFraction, 0.0001f)
        assertEquals(GamificationStreak(0, 0, 0), snapshot.streak)
        assertEquals(4, snapshot.domainSummaries.size)
        assertTrue(snapshot.achievements.isNotEmpty())
        assertTrue(snapshot.achievements.none { it.unlocked })
    }

    @Test
    fun allFourDomains_enforceDailyCapsAndAntiFarmingDeduplication() {
        val input = GamificationInput(
            today = today,
            zoneId = spZone,
            // 2 completed sessions today + 1 in-progress -> only 50 XP (1/day cap)
            workoutSessions = listOf(
                workout(1L, today, "Treino A"),
                workout(2L, today, "Treino B"),
                workout(3L, null, "Em andamento")
            ),
            // 4 unique meal slots today + 1 duplicate slot edit -> capped at 30 XP (3 * 10)
            mealCheckIns = listOf(
                mealCheckIn(1L, today, 10L, MealCheckInStatus.FOLLOWED_PLAN),
                mealCheckIn(2L, today, 10L, MealCheckInStatus.SWAPPED_OPTION),
                mealCheckIn(3L, today, 11L, MealCheckInStatus.OFF_PLAN),
                mealCheckIn(4L, today, 12L, MealCheckInStatus.FOLLOWED_PLAN),
                mealCheckIn(5L, today, 13L, MealCheckInStatus.FOLLOWED_PLAN)
            ),
            // 3 weight entries + 2 waist entries today -> 1 weight + 1 waist = 30 XP cap
            bodyWeights = listOf(
                weight(1L, today, 80.0, hour = 7),
                weight(2L, today, 80.2, hour = 12),
                weight(3L, today, 79.9, hour = 20)
            ),
            waistMeasurements = listOf(
                waist(1L, today, 82.0, hour = 7),
                waist(2L, today, 81.8, hour = 18)
            ),
            // 6 unique reviews + 1 replayed requestKey + 1 blank key -> capped at 25 XP (5 * 5)
            academyReviewLogs = listOf(
                academyReview(1L, "k1", today, minute = 1),
                academyReview(2L, "k1", today, minute = 2),
                academyReview(3L, " ", today, minute = 3),
                academyReview(4L, "k2", today, minute = 4),
                academyReview(5L, "k3", today, minute = 5),
                academyReview(6L, "k4", today, minute = 6),
                academyReview(7L, "k5", today, minute = 7),
                academyReview(8L, "k6", today, minute = 8)
            )
        )

        val snapshot = GamificationEngine.calculate(input)

        assertEquals(135L, snapshot.totalXp)
        assertEquals(135, snapshot.todayXp)
        val byDomain = snapshot.domainSummaries.associateBy { it.domain }
        assertEquals(50L, byDomain.getValue(GamificationDomain.WORKOUT).totalXp)
        assertEquals(1, byDomain.getValue(GamificationDomain.WORKOUT).todayQualifyingEvents)
        assertEquals(30L, byDomain.getValue(GamificationDomain.DIET).totalXp)
        assertEquals(4, byDomain.getValue(GamificationDomain.DIET).todayQualifyingEvents)
        assertEquals(30L, byDomain.getValue(GamificationDomain.BODY_MEASUREMENT).totalXp)
        assertEquals(2, byDomain.getValue(GamificationDomain.BODY_MEASUREMENT).todayQualifyingEvents)
        assertEquals(25L, byDomain.getValue(GamificationDomain.ACADEMY).totalXp)
        assertEquals(6, byDomain.getValue(GamificationDomain.ACADEMY).todayQualifyingEvents)

        // Determinism: editing metadata or re-evaluating identical backup snapshot yields exact same XP
        val edited = input.copy(
            workoutSessions = input.workoutSessions.map { it.copy(workoutNameSnapshot = "Editado") },
            bodyWeights = input.bodyWeights.map { it.copy(weightKg = 79.0) }
        )
        assertEquals(snapshot, GamificationEngine.calculate(edited))
    }

    @Test
    fun timezoneBoundaryAndFutureDates_followInjectedTodayAndZone() {
        // 2026-12-19 01:30 UTC == 2026-12-18 22:30 America/Sao_Paulo (-03:00)
        val utcInstantMs = epochMsAt(LocalDate.of(2026, 12, 19), hour = 1, minute = 30, zoneId = ZoneId.of("UTC"))
        val session = WorkoutSessionEntity(
            id = 1L,
            workoutNameSnapshot = "Treino Noturno",
            startedAtEpochMs = utcInstantMs - 3_600_000L,
            finishedAtEpochMs = utcInstantMs
        )
        val futureWeight = weight(1L, today.plusDays(2))

        val spSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = LocalDate.of(2026, 12, 18),
                zoneId = spZone,
                workoutSessions = listOf(session),
                bodyWeights = listOf(futureWeight)
            )
        )
        assertEquals(50L, spSnapshot.totalXp)
        assertEquals(50, spSnapshot.todayXp)
        assertEquals(1, spSnapshot.streak.currentDays)

        // Under UTC on 2026-12-18, that session is in the future (2026-12-19) -> ignored
        val utcSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = LocalDate.of(2026, 12, 18),
                zoneId = ZoneId.of("UTC"),
                workoutSessions = listOf(session),
                bodyWeights = listOf(futureWeight)
            )
        )
        assertEquals(0L, utcSnapshot.totalXp)
        assertEquals(0, utcSnapshot.streak.currentDays)
    }

    @Test
    fun streak_preservesAcrossRestDaysAndOpenTodayWithoutInflatingCount() {
        // Mon(1)=Train, Tue(2)=Rest, Wed(3)=Train, Thu(4)=Rest, Fri(5)=Train, Sat(6)=Rest, Sun(7)=Rest
        val schedule = listOf(
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 1, workoutTemplateId = 10L),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 2, workoutTemplateId = null),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 3, workoutTemplateId = 11L),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 4, workoutTemplateId = null),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 5, workoutTemplateId = 12L),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 6, workoutTemplateId = null),
            WeeklyScheduleEntity(planId = 1L, dayOfWeek = 7, workoutTemplateId = null)
        )
        val mon = LocalDate.of(2026, 12, 14) // Monday
        val wed = LocalDate.of(2026, 12, 16) // Wednesday
        val fri = LocalDate.of(2026, 12, 18) // Friday
        val sat = LocalDate.of(2026, 12, 19) // Saturday (rest day)

        val onRestDay = GamificationEngine.calculate(
            GamificationInput(
                today = sat,
                zoneId = spZone,
                workoutSessions = listOf(workout(1L, mon), workout(2L, wed), workout(3L, fri)),
                activeWeeklySchedule = schedule
            )
        )
        assertEquals(GamificationStreak(currentDays = 3, bestDays = 3, activeDaysCount = 3), onRestDay.streak)

        // Missing a scheduled non-rest day (Wednesday) breaks the streak back to 1 (Friday)
        val missedWednesday = GamificationEngine.calculate(
            GamificationInput(
                today = sat,
                zoneId = spZone,
                workoutSessions = listOf(workout(1L, mon), workout(3L, fri)),
                activeWeeklySchedule = schedule
            )
        )
        assertEquals(GamificationStreak(currentDays = 1, bestDays = 1, activeDaysCount = 2), missedWednesday.streak)

        // Today (Monday next week) has no record yet, but streak from last week stays open
        val nextMon = LocalDate.of(2026, 12, 21)
        val openToday = GamificationEngine.calculate(
            GamificationInput(
                today = nextMon,
                zoneId = spZone,
                workoutSessions = listOf(workout(1L, mon), workout(2L, wed), workout(3L, fri)),
                activeWeeklySchedule = schedule
            )
        )
        assertEquals(GamificationStreak(currentDays = 3, bestDays = 3, activeDaysCount = 3), openToday.streak)
    }

    @Test
    fun achievements_unlockDeterministicallyAtExactThresholds() {
        val workouts = (0 until 10).map { offset -> workout(offset + 1L, today.minusDays(offset.toLong())) }
        val diet = (0 until 30).map { idx ->
            mealCheckIn(idx + 1L, today.minusDays((idx / 3).toLong()), (idx % 3) + 1L)
        }
        val reviews = (1..50).map { idx ->
            academyReview(idx.toLong(), "req-$idx", today.minusDays(((idx - 1) / 5).toLong()), minute = idx % 60)
        }

        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                workoutSessions = workouts,
                mealCheckIns = diet,
                bodyWeights = listOf(weight(1L, today)),
                academyReviewLogs = reviews
            )
        )

        assertTrue(snapshot.achievements.all { it.unlocked })
        assertEquals(10, snapshot.streak.currentDays)
        assertEquals(10, snapshot.streak.bestDays)

        // Just below thresholds stays locked
        val partial = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                workoutSessions = workouts.take(1),
                mealCheckIns = diet.take(1),
                academyReviewLogs = reviews.take(9)
            )
        ).achievements.associateBy { it.id }

        assertTrue(partial.getValue(GamificationAchievementId.FIRST_WORKOUT).unlocked)
        assertFalse(partial.getValue(GamificationAchievementId.TEN_WORKOUTS).unlocked)
        assertFalse(partial.getValue(GamificationAchievementId.FIRST_WEEK_STREAK).unlocked)
        assertTrue(partial.getValue(GamificationAchievementId.FIRST_DIET_CHECK_IN).unlocked)
        assertFalse(partial.getValue(GamificationAchievementId.THIRTY_DIET_CHECK_INS).unlocked)
        assertFalse(partial.getValue(GamificationAchievementId.FIRST_BODY_MEASUREMENT).unlocked)
        assertFalse(partial.getValue(GamificationAchievementId.TEN_ACADEMY_REVIEWS).unlocked)
        assertEquals(9, partial.getValue(GamificationAchievementId.TEN_ACADEMY_REVIEWS).currentValue)
    }

    @Test
    fun levelCurve_isMonotonicAcrossZeroThresholdsAndHugeXp() {
        assertEquals(0L, GamificationLevelCurve.minXpForLevel(1))
        assertEquals(100L, GamificationLevelCurve.minXpForLevel(2))
        assertEquals(250L, GamificationLevelCurve.minXpForLevel(3))
        assertEquals(450L, GamificationLevelCurve.minXpForLevel(4))
        assertEquals(100L, GamificationLevelCurve.xpRequiredToAdvance(1))
        assertEquals(150L, GamificationLevelCurve.xpRequiredToAdvance(2))

        val negative = GamificationLevelCurve.evaluate(-500L)
        assertEquals(1, negative.level)
        assertEquals(0L, negative.totalXp)

        val exactL2 = GamificationLevelCurve.evaluate(100L)
        assertEquals(2, exactL2.level)
        assertEquals(0L, exactL2.xpIntoLevel)
        assertEquals(150L, exactL2.xpRequiredForNextLevel)
        assertEquals(0f, exactL2.progressFraction, 0.0001f)

        val justBelowL3 = GamificationLevelCurve.evaluate(249L)
        assertEquals(2, justBelowL3.level)
        assertEquals(149L, justBelowL3.xpIntoLevel)

        val maxPlus = GamificationLevelCurve.evaluate(1_000_000_000_000L)
        assertEquals(GamificationLevelCurve.MAX_LEVEL, maxPlus.level)
        assertEquals(1f, maxPlus.progressFraction, 0.0001f)

        // Monotonicity check across range
        var prevLevel = 1
        for (xp in listOf(0L, 1L, 99L, 100L, 249L, 250L, 450L, 700L, 10_000L, 500_000L, 9_999_999L)) {
            val evaluated = GamificationLevelCurve.evaluate(xp)
            assertTrue("Expected level >= $prevLevel at $xp XP", evaluated.level >= prevLevel)
            prevLevel = evaluated.level
        }
    }
}
