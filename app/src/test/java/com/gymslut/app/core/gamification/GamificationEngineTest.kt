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
        status: MealCheckInStatus = MealCheckInStatus.FOLLOWED_PLAN,
        updatedAtEpochMs: Long = epochMsAt(date, 12, 0)
    ): MealCheckInEntity = MealCheckInEntity(
        id = id,
        dateEpochDay = date.toEpochDay(),
        mealPlanId = 1L,
        mealSlotId = slotId,
        status = status,
        followedOptionId = if (status == MealCheckInStatus.OFF_PLAN) null else 1L,
        updatedAtEpochMs = updatedAtEpochMs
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
        assertEquals(GamificationRankTier.BEGINNER, snapshot.levelProgress.rankTier)
        assertEquals(
            GamificationConsistencyStats(
                currentFirmWorkoutWeeks = 0,
                bestFirmWorkoutWeeks = 0,
                totalFirmWorkoutWeeks = 0,
                currentActiveWeeks = 0,
                bestActiveWeeks = 0,
                totalActiveWeeks = 0,
                workoutDaysCount = 0,
                dietRegisteredDaysCount = 0,
                dietAdherentDaysCount = 0,
                bodyMeasurementDaysCount = 0,
                academyStudyDaysCount = 0,
                completeDaysCount = 0
            ),
            snapshot.consistency
        )
        assertEquals(4, snapshot.domainSummaries.size)
        assertEquals(35, snapshot.achievements.size)
        assertTrue(snapshot.achievements.none { it.unlocked })
        assertEquals(3, snapshot.nextMilestones.size)
        assertTrue(snapshot.nextMilestones.none { it.unlocked })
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

        assertEquals(10, snapshot.streak.currentDays)
        assertEquals(10, snapshot.streak.bestDays)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.FIRST_WORKOUT }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.TEN_WORKOUTS }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.FIRST_WEEK_STREAK }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.FIRST_DIET_CHECK_IN }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.THIRTY_DIET_CHECK_INS }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.FIRST_BODY_MEASUREMENT }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.TEN_ACADEMY_REVIEWS }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.FIFTY_ACADEMY_REVIEWS }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.DIET_REGISTERED_DAYS_7 }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.DIET_ADHERENT_DAYS_7 }.unlocked)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.COMPLETE_DAY_7 }.unlocked)
        assertFalse(snapshot.achievements.first { it.id == GamificationAchievementId.TWENTY_FIVE_WORKOUTS }.unlocked)
        assertFalse(snapshot.achievements.first { it.id == GamificationAchievementId.STREAK_14_DAYS }.unlocked)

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

    @Test
    fun levelCurve_assignsRankTierAtAllExactBoundaries() {
        val expectedByLevel = listOf(
            1 to GamificationRankTier.BEGINNER,
            4 to GamificationRankTier.BEGINNER,
            5 to GamificationRankTier.CONSISTENT,
            9 to GamificationRankTier.CONSISTENT,
            10 to GamificationRankTier.DISCIPLINED,
            19 to GamificationRankTier.DISCIPLINED,
            20 to GamificationRankTier.VETERAN,
            34 to GamificationRankTier.VETERAN,
            35 to GamificationRankTier.REFERENCE,
            49 to GamificationRankTier.REFERENCE,
            50 to GamificationRankTier.LEGEND,
            GamificationLevelCurve.MAX_LEVEL to GamificationRankTier.LEGEND
        )
        expectedByLevel.forEach { (level, expectedTier) ->
            val minXp = GamificationLevelCurve.minXpForLevel(level)
            val evaluated = GamificationLevelCurve.evaluate(minXp)
            assertEquals("level at $minXp XP", level, evaluated.level)
            assertEquals("rankTier at level $level", expectedTier, evaluated.rankTier)
        }
        assertEquals(GamificationRankTier.BEGINNER, GamificationLevelCurve.evaluate(-10L).rankTier)
    }

    @Test
    fun bodyMeasurementOnly_awardsXpAndOwnAchievementsWithoutAffectingConsistencyOrCompleteDay() {
        val days = (0L until 7L).map { today.minusDays(it) }
        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                bodyWeights = days.mapIndexed { idx, d -> weight(idx + 1L, d) },
                waistMeasurements = listOf(waist(1L, today))
            )
        )

        // 7 weight days (15 XP each) + 1 waist day (15 XP) = 120 XP; today has 30 XP
        assertEquals(120L, snapshot.totalXp)
        assertEquals(30, snapshot.todayXp)
        assertEquals(GamificationStreak(currentDays = 0, bestDays = 0, activeDaysCount = 0), snapshot.streak)
        assertEquals(0, snapshot.consistency.totalActiveWeeks)
        assertEquals(0, snapshot.consistency.completeDaysCount)
        assertEquals(7, snapshot.consistency.bodyMeasurementDaysCount)

        val byId = snapshot.achievements.associateBy { it.id }
        assertTrue(byId.getValue(GamificationAchievementId.FIRST_BODY_MEASUREMENT).unlocked)
        assertTrue(byId.getValue(GamificationAchievementId.BODY_MEASUREMENT_DAYS_7).unlocked)
        assertFalse(byId.getValue(GamificationAchievementId.BODY_MEASUREMENT_DAYS_30).unlocked)
        assertEquals(7, byId.getValue(GamificationAchievementId.BODY_MEASUREMENT_DAYS_7).currentValue)
        assertFalse(byId.getValue(GamificationAchievementId.FIRST_WEEK_STREAK).unlocked)
        assertFalse(byId.getValue(GamificationAchievementId.COMPLETE_DAY_1).unlocked)
    }

    @Test
    fun weeklyStreaks_handleIsoYearRolloverOpenCurrentWeekAndMissedWeek() {
        // ISO year rollover: 2025-12-29 (Mon) .. 2026-01-04 (Sun) is ISO week 2026-W01
        val w0Mon = LocalDate.of(2025, 12, 22) // 2025-W52
        val w1Mon = LocalDate.of(2025, 12, 29) // 2026-W01 (spans Dec/Jan!)
        val w2Mon = LocalDate.of(2026, 1, 5)   // 2026-W02 (open current week)

        val workouts = listOf(
            // 2025-W52: 3 workouts (firm!)
            workout(1L, w0Mon),
            workout(2L, w0Mon.plusDays(2)),
            workout(3L, w0Mon.plusDays(4)),
            // 2026-W01: 3 workouts across year boundary (Dec 29, Dec 31, Jan 2) (firm!)
            workout(4L, w1Mon),
            workout(5L, w1Mon.plusDays(2)),
            workout(6L, w1Mon.plusDays(4)),
            // 2026-W02: only 1 workout so far (current week still open)
            workout(7L, w2Mon)
        )
        // Add diet on Tue/Thu of W52 and W01 to hit 5 active days in both weeks
        val diet = listOf(
            mealCheckIn(1L, w0Mon.plusDays(1), 1L),
            mealCheckIn(2L, w0Mon.plusDays(3), 1L),
            mealCheckIn(3L, w1Mon.plusDays(1), 1L),
            mealCheckIn(4L, w1Mon.plusDays(3), 1L),
            // Future workout on Wed of W02 must be ignored
        )
        val futureWorkout = workout(99L, w2Mon.plusDays(2))

        val openWeekSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = w2Mon.plusDays(1), // Tue 2026-01-06
                zoneId = spZone,
                workoutSessions = workouts + futureWorkout,
                mealCheckIns = diet
            )
        )
        assertEquals(2, openWeekSnapshot.consistency.currentFirmWorkoutWeeks)
        assertEquals(2, openWeekSnapshot.consistency.bestFirmWorkoutWeeks)
        assertEquals(2, openWeekSnapshot.consistency.totalFirmWorkoutWeeks)
        assertEquals(2, openWeekSnapshot.consistency.currentActiveWeeks)
        assertEquals(2, openWeekSnapshot.consistency.bestActiveWeeks)
        assertEquals(2, openWeekSnapshot.consistency.totalActiveWeeks)

        // When week W02 ends without qualifying and we move into W03, current drops to 0 while best/total stay 2
        val missedWeekSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = LocalDate.of(2026, 1, 13), // Tue 2026-W03
                zoneId = spZone,
                workoutSessions = workouts,
                mealCheckIns = diet
            )
        )
        assertEquals(0, missedWeekSnapshot.consistency.currentFirmWorkoutWeeks)
        assertEquals(2, missedWeekSnapshot.consistency.bestFirmWorkoutWeeks)
        assertEquals(2, missedWeekSnapshot.consistency.totalFirmWorkoutWeeks)
        assertEquals(0, missedWeekSnapshot.consistency.currentActiveWeeks)
        assertEquals(2, missedWeekSnapshot.consistency.bestActiveWeeks)
        assertEquals(2, missedWeekSnapshot.consistency.totalActiveWeeks)

        // Completing a qualifying week in W03 restarts current at 1 while total becomes 3 and best stays 2
        val restarted = GamificationEngine.calculate(
            GamificationInput(
                today = LocalDate.of(2026, 1, 18), // Sun 2026-W03
                zoneId = spZone,
                workoutSessions = workouts + listOf(
                    workout(8L, LocalDate.of(2026, 1, 12)),
                    workout(9L, LocalDate.of(2026, 1, 14)),
                    workout(10L, LocalDate.of(2026, 1, 16))
                ),
                mealCheckIns = diet
            )
        )
        assertEquals(1, restarted.consistency.currentFirmWorkoutWeeks)
        assertEquals(2, restarted.consistency.bestFirmWorkoutWeeks)
        assertEquals(3, restarted.consistency.totalFirmWorkoutWeeks)
    }

    @Test
    fun dietAdherence_usesLatestTimestampThenHighestIdPerDateAndSlot() {
        val d1 = today.minusDays(3) // OFF_PLAN updated later to FOLLOWED_PLAN -> adherent
        val d2 = today.minusDays(2) // tie timestamp on slot 1: id=20 (OFF_PLAN) beats id=10 (FOLLOWED_PLAN) -> NOT adherent
        val d3 = today.minusDays(1) // slot 1 FOLLOWED_PLAN, slot 2 OFF_PLAN -> NOT adherent
        val d4 = today               // slot 1 SWAPPED_OPTION -> adherent

        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                mealCheckIns = listOf(
                    mealCheckIn(1L, d1, 1L, MealCheckInStatus.OFF_PLAN, updatedAtEpochMs = epochMsAt(d1, 10, 0)),
                    mealCheckIn(2L, d1, 1L, MealCheckInStatus.FOLLOWED_PLAN, updatedAtEpochMs = epochMsAt(d1, 11, 0)),
                    mealCheckIn(10L, d2, 1L, MealCheckInStatus.FOLLOWED_PLAN, updatedAtEpochMs = epochMsAt(d2, 12, 0)),
                    mealCheckIn(20L, d2, 1L, MealCheckInStatus.OFF_PLAN, updatedAtEpochMs = epochMsAt(d2, 12, 0)),
                    mealCheckIn(30L, d3, 1L, MealCheckInStatus.FOLLOWED_PLAN),
                    mealCheckIn(31L, d3, 2L, MealCheckInStatus.OFF_PLAN),
                    mealCheckIn(40L, d4, 1L, MealCheckInStatus.SWAPPED_OPTION),
                    mealCheckIn(50L, today.plusDays(1), 1L, MealCheckInStatus.FOLLOWED_PLAN)
                )
            )
        )

        assertEquals(4, snapshot.consistency.dietRegisteredDaysCount)
        assertEquals(2, snapshot.consistency.dietAdherentDaysCount)
        // XP counts unique (date, slot) regardless of status -> 5 events (d1:1, d2:1, d3:2, d4:1)
        val dietSummary = snapshot.domainSummaries.first { it.domain == GamificationDomain.DIET }
        assertEquals(5, dietSummary.totalQualifyingEvents)
        assertEquals(50L, dietSummary.totalXp)
    }

    @Test
    fun completeDays_requireWorkoutDietAndAcademyOnSameLocalDateWithoutMeasurement() {
        val completeDay = today.minusDays(1)
        val onlyWorkoutAndDiet = today.minusDays(2)
        // 2026-12-19 01:30 UTC == 2026-12-18 22:30 America/Sao_Paulo (-03:00)
        val lateNightUtcMs = epochMsAt(LocalDate.of(2026, 12, 19), hour = 1, minute = 30, zoneId = ZoneId.of("UTC"))
        val lateNightWorkout = WorkoutSessionEntity(
            id = 1L,
            workoutNameSnapshot = "Treino Noturno",
            startedAtEpochMs = lateNightUtcMs - 3_600_000L,
            finishedAtEpochMs = lateNightUtcMs
        )
        val lateNightReview = academyReview(1L, "r1", LocalDate.of(2026, 12, 19), hour = 1, minute = 45)
            .copy(reviewedAtEpochMs = lateNightUtcMs + 60_000L)

        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                workoutSessions = listOf(lateNightWorkout, workout(2L, onlyWorkoutAndDiet)),
                mealCheckIns = listOf(
                    mealCheckIn(1L, completeDay, 1L, MealCheckInStatus.OFF_PLAN),
                    mealCheckIn(2L, onlyWorkoutAndDiet, 1L)
                ),
                academyReviewLogs = listOf(
                    lateNightReview,
                    academyReview(2L, "r-future", today.plusDays(1))
                )
            )
        )

        assertEquals(1, snapshot.consistency.completeDaysCount)
        assertTrue(snapshot.achievements.first { it.id == GamificationAchievementId.COMPLETE_DAY_1 }.unlocked)
        assertFalse(snapshot.achievements.first { it.id == GamificationAchievementId.COMPLETE_DAY_7 }.unlocked)
    }

    @Test
    fun allThirtyFiveAchievements_haveValidCategoriesAndZeroBonusXp() {
        val ids = GamificationAchievementId.entries
        assertEquals(35, ids.size)

        val countsByCategory = ids.groupingBy { it.category }.eachCount()
        assertEquals(14, countsByCategory[GamificationAchievementCategory.CONSISTENCY])
        assertEquals(5, countsByCategory[GamificationAchievementCategory.WORKOUT])
        assertEquals(6, countsByCategory[GamificationAchievementCategory.DIET])
        assertEquals(3, countsByCategory[GamificationAchievementCategory.BODY_MEASUREMENT])
        assertEquals(4, countsByCategory[GamificationAchievementCategory.ACADEMY])
        assertEquals(3, countsByCategory[GamificationAchievementCategory.MULTI_DOMAIN])

        val originalEight = setOf(
            "FIRST_WORKOUT",
            "TEN_WORKOUTS",
            "FIRST_WEEK_STREAK",
            "FIRST_DIET_CHECK_IN",
            "THIRTY_DIET_CHECK_INS",
            "FIRST_BODY_MEASUREMENT",
            "TEN_ACADEMY_REVIEWS",
            "FIFTY_ACADEMY_REVIEWS"
        )
        assertTrue(originalEight.all { name -> ids.any { it.name == name } })
        assertTrue(ids.all { it.titlePtBr.isNotBlank() && it.descriptionPtBr.isNotBlank() && it.targetValue > 0 })

        // Unlock all 35 achievements with 365 full days + 1 review/day (365 reviews >= 200)
        val days = (0L until 365L).map { today.minusDays(it) }
        val fullSnapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = spZone,
                workoutSessions = days.mapIndexed { i, d -> workout(i + 1L, d) },
                mealCheckIns = days.mapIndexed { i, d -> mealCheckIn(i + 1L, d, 1L) },
                bodyWeights = days.mapIndexed { i, d -> weight(i + 1L, d) },
                academyReviewLogs = days.mapIndexed { i, d -> academyReview(i + 1L, "k-$i", d) }
            )
        )
        assertTrue(fullSnapshot.achievements.all { it.unlocked })
        assertTrue(fullSnapshot.nextMilestones.isEmpty())

        // Verify zero bonus XP: totalXp equals sum of domain totals strictly
        val expectedXp = 365L * (50L + 10L + 15L + 5L)
        assertEquals(expectedXp, fullSnapshot.totalXp)
        assertEquals(expectedXp, fullSnapshot.domainSummaries.sumOf { it.totalXp })
    }

    @Test
    fun nextMilestones_sortsByFractionThenRemainingDistanceThenEnumOrdinal() {
        fun ach(id: GamificationAchievementId, current: Int, unlocked: Boolean = false) =
            GamificationAchievement(
                id = id,
                titlePtBr = id.titlePtBr,
                descriptionPtBr = id.descriptionPtBr,
                targetValue = id.targetValue,
                currentValue = current,
                unlocked = unlocked,
                category = id.category
            )

        val list = listOf(
            ach(GamificationAchievementId.FIRST_WORKOUT, 1, unlocked = true),
            // 0.5 fraction, remaining = 5
            ach(GamificationAchievementId.TEN_WORKOUTS, 5),
            // 0.5 fraction, remaining = 7
            ach(GamificationAchievementId.STREAK_14_DAYS, 7),
            // 0.75 fraction, remaining = 1
            ach(GamificationAchievementId.FIRM_WORKOUT_WEEKS_4, 3),
            // 0.5 fraction, remaining = 5 (later ordinal than TEN_WORKOUTS)
            ach(GamificationAchievementId.TEN_ACADEMY_REVIEWS, 5)
        )

        val selected = GamificationEngine.selectNextMilestones(list)
        assertEquals(
            listOf(
                GamificationAchievementId.FIRM_WORKOUT_WEEKS_4,
                GamificationAchievementId.TEN_WORKOUTS,
                GamificationAchievementId.TEN_ACADEMY_REVIEWS
            ),
            selected.map { it.id }
        )
    }
}
