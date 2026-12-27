package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.SessionWithSets
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek

data class WorkoutPeriodSummary(
    val sessions: Int,
    val completedSets: Int,
    val durationSeconds: Long,
    val volumeKg: Double
)

data class WorkoutAnalyticsSummary(
    val currentWeek: WorkoutPeriodSummary,
    val previousWeek: WorkoutPeriodSummary,
    val last30DaysSessions: Int,
    val activeWeekStreak: Int,
    val setsByMuscle: Map<MuscleGroup?, Int>
)

data class SessionComparison(val volumeDeltaKg: Double, val completedSetsDelta: Int)

/** Deterministic date-window and workload aggregation for completed workout sessions. */
object WorkoutAnalyticsCalculator {
    fun calculate(
        sessions: List<SessionWithSets>,
        primaryMuscleByExerciseId: Map<Long, MuscleGroup>,
        today: LocalDate,
        zoneId: ZoneId
    ): WorkoutAnalyticsSummary {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val currentStart = monday.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val nextWeekStart = monday.plusWeeks(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val previousStart = monday.minusWeeks(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val current = sessions.filter { it.session.finishedAtEpochMs in currentStart until nextWeekStart }
        val previous = sessions.filter { it.session.finishedAtEpochMs in previousStart until currentStart }
        val from30Days = today.minusDays(29).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val untilTomorrow = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val recent = sessions.filter { it.session.finishedAtEpochMs in from30Days until untilTomorrow }
        val streak = activeWeekStreak(sessions, today, zoneId)
        val muscleSets = recent.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING }
            .groupingBy { set -> set.exerciseId?.let(primaryMuscleByExerciseId::get) }
            .eachCount()
        return WorkoutAnalyticsSummary(
            currentWeek = summarize(current),
            previousWeek = summarize(previous),
            last30DaysSessions = recent.size,
            activeWeekStreak = streak,
            setsByMuscle = muscleSets
        )
    }

    fun muscleDistribution(
        sessions: List<SessionWithSets>,
        primaryMuscleByExerciseId: Map<Long, MuscleGroup>,
        today: LocalDate,
        zoneId: ZoneId,
        days: Long
    ): Map<MuscleGroup?, Int> {
        require(days > 0)
        val start = today.minusDays(days - 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return sessions.asSequence()
            .filter { it.session.finishedAtEpochMs in start until end }
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING }
            .groupingBy { it.exerciseId?.let(primaryMuscleByExerciseId::get) }
            .eachCount()
    }

    fun compareSessions(current: List<SessionSetEntity>, previous: List<SessionSetEntity>): SessionComparison =
        SessionComparison(
            volumeDeltaKg = volume(current) - volume(previous),
            completedSetsDelta = current.count {
                it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
            } - previous.count {
                it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
            }
        )

    fun previousComparableSession(
        current: WorkoutSessionEntity,
        completed: List<WorkoutSessionEntity>
    ): WorkoutSessionEntity? {
        val templateId = current.workoutTemplateId ?: return null
        val finishedAt = current.finishedAtEpochMs ?: return null
        return completed.asSequence()
            .filter {
                it.id != current.id &&
                    it.workoutTemplateId == templateId &&
                    it.finishedAtEpochMs != null &&
                    it.finishedAtEpochMs < finishedAt
            }
            .maxWithOrNull(compareBy<WorkoutSessionEntity>({ it.finishedAtEpochMs }, { it.id }))
    }

    private fun activeWeekStreak(sessions: List<SessionWithSets>, today: LocalDate, zoneId: ZoneId): Int {
        val activeWeeks = sessions.mapNotNull { item ->
            item.session.finishedAtEpochMs?.let {
                java.time.Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            }
        }.toSet()
        var week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (week !in activeWeeks) week = week.minusWeeks(1)
        var count = 0
        while (week in activeWeeks) {
            count++
            week = week.minusWeeks(1)
        }
        return count
    }

    private fun summarize(items: List<SessionWithSets>): WorkoutPeriodSummary {
        val sets = items.flatMap { it.sets }
        val duration = items.sumOf { item ->
            val end = item.session.finishedAtEpochMs ?: return@sumOf 0L
            ((end - item.session.startedAtEpochMs).coerceAtLeast(0L) / 1000L)
        }
        return WorkoutPeriodSummary(
            sessions = items.size,
            completedSets = sets.count {
                it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
            },
            durationSeconds = duration,
            volumeKg = volume(sets)
        )
    }

    private fun volume(sets: List<SessionSetEntity>): Double =
        sets.asSequence()
            .filter {
                it.completed &&
                    it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING &&
                    it.trackingTypeSnapshot == ExerciseTrackingType.WEIGHT_REPS &&
                    it.weightKg.isFinite() && it.weightKg > 0.0 && it.reps > 0
            }
            .sumOf { it.weightKg * it.reps }
}
