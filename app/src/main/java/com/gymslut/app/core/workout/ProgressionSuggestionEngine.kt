package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round

/**
 * Produces a conservative, reversible next-session suggestion from recent completed working sets,
 * passive context signals (break length, estimated real rest, exercise order), and optional
 * Phase B signals (RIR, warmup exclusion, discomfort safety lock, readiness, and equipment increment).
 */
object ProgressionSuggestionEngine {
    const val LONG_BREAK_DAYS: Long = 14L
    const val MILLIS_PER_DAY: Long = 86_400_000L
    const val LARGE_JUMP_THRESHOLD: Double = 0.10
    const val MIN_VALID_REST_SECONDS: Double = 10.0
    const val MAX_VALID_REST_SECONDS: Double = 600.0
    const val ORDER_SHIFT_THRESHOLD: Int = 2
    const val CONSOLIDATION_LOOKBACK_LIMIT: Int = 6
    const val ESTIMATED_SET_EXECUTION_SECONDS: Double = 45.0
    const val LOAD_MATCH_EPSILON_KG: Double = 0.01

    data class SessionSnapshot(
        val sets: List<SessionSetEntity>,
        val finishedAtEpochMs: Long? = null,
        val exerciseOrderIndex: Int? = null,
        val prescribedRestSeconds: Int? = null,
        val readiness: SessionReadiness? = null
    )

    data class Suggestion(
        val suggestedWeightKg: Double? = null,
        val suggestedReps: Int? = null,
        val suggestedDurationSeconds: Int? = null,
        val guidance: Guidance,
        val consolidationReason: ConsolidationReason? = null,
        val consolidatedSessions: Int? = null,
        val requiredSessions: Int? = null,
        val orderChangedContext: Boolean = false,
        val readinessContext: SessionReadiness? = null
    ) {
        enum class Guidance {
            INCREASE_LOAD,
            INCREASE_REPS,
            INCREASE_DURATION,
            CONSOLIDATE,
            KEEP_WORKING,
            PREVIOUS_SESSION_ONLY
        }

        enum class ConsolidationReason {
            NEEDS_MORE_SESSIONS,
            LONG_BREAK,
            EXCESSIVE_REST,
            DISCOMFORT_REPORTED,
            LOW_RIR,
            RECENTLY_KEPT_PREVIOUS
        }
    }

    /**
     * Groups flat history rows (already ordered newest-first) into up to [limit] completed sessions
     * for [trackingType], excluding warmup sets and keeping the first exercise slot per session when duplicated.
     */
    fun groupRecentSessions(
        rows: List<ExerciseHistoryRow>,
        trackingType: ExerciseTrackingType,
        excludeSessionId: Long? = null,
        limit: Int = CONSOLIDATION_LOOKBACK_LIMIT
    ): List<SessionSnapshot> {
        val grouped = LinkedHashMap<Long, MutableList<ExerciseHistoryRow>>()
        for (row in rows) {
            if (!row.completed || row.trackingTypeSnapshot != trackingType) continue
            if (row.setType == SessionSetType.WARMUP) continue
            if (excludeSessionId != null && row.sessionId == excludeSessionId) continue
            val bucket = grouped[row.sessionId]
            if (bucket == null) {
                if (grouped.size >= limit) break
                grouped[row.sessionId] = mutableListOf(row)
            } else {
                bucket += row
            }
        }
        return grouped.values.map { sessionRows ->
            val firstOrder = sessionRows.minOf { it.exerciseOrderIndex }
            val slotRows = sessionRows
                .filter { it.exerciseOrderIndex == firstOrder }
                .sortedWith(compareBy<ExerciseHistoryRow> { it.setNumber })
            val sets = slotRows.map { row ->
                SessionSetEntity(
                    sessionId = row.sessionId,
                    exerciseNameSnapshot = row.exerciseNameSnapshot,
                    equipmentNameSnapshot = row.equipmentNameSnapshot,
                    exerciseOrderIndex = row.exerciseOrderIndex,
                    setNumber = row.setNumber,
                    weightKg = row.weightKg,
                    reps = row.reps,
                    completed = row.completed,
                    completedAtEpochMs = row.completedAtEpochMs,
                    restSeconds = row.restSeconds,
                    trackingTypeSnapshot = row.trackingTypeSnapshot,
                    durationSeconds = row.durationSeconds,
                    distanceKm = row.distanceKm,
                    rir = row.rir,
                    setType = row.setType,
                    hasDiscomfort = row.hasDiscomfort
                )
            }
            SessionSnapshot(
                sets = sets,
                finishedAtEpochMs = slotRows.firstOrNull()?.finishedAtEpochMs,
                exerciseOrderIndex = firstOrder,
                prescribedRestSeconds = slotRows.firstOrNull { it.restSeconds != null }?.restSeconds,
                readiness = slotRows.firstOrNull()?.readiness
            )
        }
    }

    fun evaluate(
        trackingType: ExerciseTrackingType,
        targetSets: Int,
        targetReps: Int,
        targetRepsMin: Int? = null,
        targetDurationSeconds: Int? = null,
        previousSets: List<SessionSetEntity>,
        customLoadIncrementKg: Double? = null,
        nowEpochMs: Long? = null,
        currentExerciseOrderIndex: Int? = null,
        prescribedRestSeconds: Int? = null,
        previousReadiness: SessionReadiness? = null
    ): Suggestion? = evaluateSessions(
        trackingType = trackingType,
        targetSets = targetSets,
        targetReps = targetReps,
        targetRepsMin = targetRepsMin,
        targetDurationSeconds = targetDurationSeconds,
        recentSessions = if (previousSets.isEmpty()) emptyList() else listOf(
            SessionSnapshot(sets = previousSets, readiness = previousReadiness)
        ),
        customLoadIncrementKg = customLoadIncrementKg,
        nowEpochMs = nowEpochMs,
        currentExerciseOrderIndex = currentExerciseOrderIndex,
        prescribedRestSeconds = prescribedRestSeconds
    )

    fun evaluateSessions(
        trackingType: ExerciseTrackingType,
        targetSets: Int,
        targetReps: Int,
        targetRepsMin: Int? = null,
        targetDurationSeconds: Int? = null,
        recentSessions: List<SessionSnapshot>,
        customLoadIncrementKg: Double? = null,
        nowEpochMs: Long? = null,
        currentExerciseOrderIndex: Int? = null,
        prescribedRestSeconds: Int? = null,
        isInCooldown: Boolean = false
    ): Suggestion? {
        if (recentSessions.isEmpty()) return null
        val latestSession = recentSessions.first()
        val latestPrescribed = prescribedSetsOf(latestSession.sets, targetSets)
        if (latestPrescribed.isEmpty() && trackingType != ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
            return null
        }

        val repFloor = targetRepsMin?.takeIf { it in 1..targetReps } ?: targetReps
        val hasLongBreak = isLongBreak(latestSession.finishedAtEpochMs, nowEpochMs)
        val orderChanged = currentExerciseOrderIndex != null &&
            latestSession.exerciseOrderIndex != null &&
            abs(currentExerciseOrderIndex - latestSession.exerciseOrderIndex) >= ORDER_SHIFT_THRESHOLD

        val suggestion = when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> evaluateWeightReps(
                recentSessions = recentSessions,
                targetSets = targetSets,
                targetReps = targetReps,
                targetRepsMin = targetRepsMin,
                startingReps = repFloor,
                customLoadIncrementKg = customLoadIncrementKg,
                hasLongBreak = hasLongBreak,
                orderChanged = orderChanged,
                prescribedRestSeconds = prescribedRestSeconds
            )

            ExerciseTrackingType.BODYWEIGHT_REPS -> evaluateBodyweight(
                recentSessions = recentSessions,
                targetSets = targetSets,
                targetReps = targetReps,
                hasLongBreak = hasLongBreak,
                orderChanged = orderChanged
            )

            ExerciseTrackingType.DURATION -> evaluateDuration(
                recentSessions = recentSessions,
                targetSets = targetSets,
                targetDurationSeconds = targetDurationSeconds,
                hasLongBreak = hasLongBreak,
                orderChanged = orderChanged
            )

            ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                Suggestion(
                    guidance = Suggestion.Guidance.PREVIOUS_SESSION_ONLY,
                    readinessContext = latestSession.readiness
                )
        }
        if (suggestion == null || !isInCooldown || suggestion.guidance !in setOf(
                Suggestion.Guidance.INCREASE_LOAD,
                Suggestion.Guidance.INCREASE_REPS,
                Suggestion.Guidance.INCREASE_DURATION
            )
        ) return suggestion

        val latestPrescribedSets = prescribedSetsOf(latestSession.sets, targetSets)
        val validCooldownWeightSets = latestPrescribedSets.filter { it.weightKg.isFinite() && it.weightKg > 0.0 }
        return suggestion.copy(
            suggestedWeightKg = if (trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                validCooldownWeightSets.minOfOrNull { it.weightKg }
            } else {
                null
            },
            suggestedReps = if (trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                validCooldownWeightSets.minOfOrNull { it.reps }
            } else if (trackingType == ExerciseTrackingType.BODYWEIGHT_REPS) {
                latestPrescribedSets.minOfOrNull { it.reps }
            } else {
                null
            },
            suggestedDurationSeconds = if (trackingType == ExerciseTrackingType.DURATION) {
                latestPrescribedSets.minOfOrNull { it.durationSeconds ?: 0 }
            } else {
                null
            },
            guidance = Suggestion.Guidance.CONSOLIDATE,
            consolidationReason = Suggestion.ConsolidationReason.RECENTLY_KEPT_PREVIOUS
        )
    }

    private fun evaluateWeightReps(
        recentSessions: List<SessionSnapshot>,
        targetSets: Int,
        targetReps: Int,
        targetRepsMin: Int?,
        startingReps: Int,
        customLoadIncrementKg: Double?,
        hasLongBreak: Boolean,
        orderChanged: Boolean,
        prescribedRestSeconds: Int?
    ): Suggestion? {
        val latest = recentSessions.first()
        val latestPrescribed = prescribedSetsOf(latest.sets, targetSets)
        if (latestPrescribed.isEmpty()) return null

        val validSets = latestPrescribed.filter { it.weightKg.isFinite() && it.weightKg > 0.0 }
        val allPrescriptionCompleted = latestPrescribed.size >= targetSets && validSets.size >= targetSets
        val baseLoad = validSets.minOfOrNull { it.weightKg }

        if (hasDiscomfortReported(latest.sets)) {
            return Suggestion(
                suggestedWeightKg = baseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.DISCOMFORT_REPORTED,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        if (!allPrescriptionCompleted) {
            return Suggestion(
                suggestedWeightKg = baseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.KEEP_WORKING,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        val resolvedBaseLoad = baseLoad ?: return null
        val customInc = customLoadIncrementKg?.takeIf { it.isFinite() && it > 0.0 }
        val increment = customInc ?: loadIncrement(resolvedBaseLoad)
        val jumpPercent = increment / resolvedBaseLoad
        val baseRequiredSessions = if (jumpPercent >= LARGE_JUMP_THRESHOLD) 3 else 2
        val requiredSessions = baseRequiredSessions
        val hasLowRir = hasLowRir(latest.sets)
        val belowTopReps = validSets.any { it.reps < targetReps }

        if (belowTopReps && (targetRepsMin == null || targetRepsMin >= targetReps)) {
            return Suggestion(
                suggestedWeightKg = resolvedBaseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.KEEP_WORKING,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        if (hasLongBreak) {
            return Suggestion(
                suggestedWeightKg = resolvedBaseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.LONG_BREAK,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        if (hasExcessiveRest(latest.sets, latest.prescribedRestSeconds ?: prescribedRestSeconds)) {
            return Suggestion(
                suggestedWeightKg = resolvedBaseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.EXCESSIVE_REST,
                consolidatedSessions = 0,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        if (hasLowRir) {
            return Suggestion(
                suggestedWeightKg = resolvedBaseLoad,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.LOW_RIR,
                consolidatedSessions = 0,
                requiredSessions = baseRequiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        if (belowTopReps) {
            val nextReps = (validSets.minOf { it.reps } + 1).coerceAtMost(targetReps)
            return Suggestion(
                suggestedWeightKg = resolvedBaseLoad,
                suggestedReps = nextReps,
                guidance = Suggestion.Guidance.INCREASE_REPS,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        val consolidated = countConsolidatedWeightSessions(
            recentSessions = recentSessions,
            latestOrderIndex = latest.exerciseOrderIndex,
            targetSets = targetSets,
            targetReps = targetReps,
            minBaseLoad = resolvedBaseLoad,
            requiredSessions = requiredSessions
        )

        if (consolidated >= requiredSessions) {
            val suggestedLoad = if (customInc != null) {
                addDecimalLoad(resolvedBaseLoad, customInc)
            } else {
                roundToHalfKg(resolvedBaseLoad + increment)
            }
            return Suggestion(
                suggestedWeightKg = suggestedLoad,
                suggestedReps = startingReps,
                guidance = Suggestion.Guidance.INCREASE_LOAD,
                consolidatedSessions = consolidated,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        return Suggestion(
            suggestedWeightKg = resolvedBaseLoad,
            suggestedReps = targetReps,
            guidance = Suggestion.Guidance.CONSOLIDATE,
            consolidationReason = Suggestion.ConsolidationReason.NEEDS_MORE_SESSIONS,
            consolidatedSessions = consolidated,
            requiredSessions = requiredSessions,
            orderChangedContext = orderChanged,
            readinessContext = latest.readiness
        )
    }

    private fun evaluateBodyweight(
        recentSessions: List<SessionSnapshot>,
        targetSets: Int,
        targetReps: Int,
        hasLongBreak: Boolean,
        orderChanged: Boolean
    ): Suggestion? {
        val latest = recentSessions.first()
        val latestPrescribed = prescribedSetsOf(latest.sets, targetSets)
        if (latestPrescribed.isEmpty()) return null

        if (hasDiscomfortReported(latest.sets)) {
            return Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.DISCOMFORT_REPORTED,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        val reachedCeiling = latestPrescribed.size >= targetSets && latestPrescribed.all { it.reps >= targetReps }
        if (!reachedCeiling) {
            return Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.KEEP_WORKING,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
        if (hasLongBreak) {
            return Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.LONG_BREAK,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
        if (hasLowRir(latest.sets)) {
            return Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.LOW_RIR,
                consolidatedSessions = 0,
                requiredSessions = 2,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
        val requiredSessions = 2
        val consolidated = countConsolidatedSessions(
            recentSessions = recentSessions,
            latestOrderIndex = latest.exerciseOrderIndex,
            requiredSessions = requiredSessions,
            qualifies = { session ->
                val prescribed = prescribedSetsOf(session.sets, targetSets)
                prescribed.size >= targetSets && prescribed.all { it.reps >= targetReps }
            },
            isClean = { session -> hasCleanWorkingSets(session.sets, requireLowRirBlock = true) }
        )
        return if (consolidated >= requiredSessions) {
            Suggestion(
                suggestedReps = targetReps + 1,
                guidance = Suggestion.Guidance.INCREASE_REPS,
                consolidatedSessions = consolidated,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        } else {
            Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.NEEDS_MORE_SESSIONS,
                consolidatedSessions = consolidated,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
    }

    private fun evaluateDuration(
        recentSessions: List<SessionSnapshot>,
        targetSets: Int,
        targetDurationSeconds: Int?,
        hasLongBreak: Boolean,
        orderChanged: Boolean
    ): Suggestion? {
        val latest = recentSessions.first()
        val latestPrescribed = prescribedSetsOf(latest.sets, targetSets)
        if (latestPrescribed.isEmpty()) return null
        val target = targetDurationSeconds ?: return Suggestion(
            guidance = Suggestion.Guidance.PREVIOUS_SESSION_ONLY,
            readinessContext = latest.readiness
        )

        if (hasDiscomfortReported(latest.sets)) {
            return Suggestion(
                suggestedDurationSeconds = target,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.DISCOMFORT_REPORTED,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }

        val reachedTarget = latestPrescribed.size >= targetSets &&
            latestPrescribed.all { (it.durationSeconds ?: 0) >= target }
        if (!reachedTarget) {
            return Suggestion(
                suggestedDurationSeconds = target,
                guidance = Suggestion.Guidance.KEEP_WORKING,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
        if (hasLongBreak) {
            return Suggestion(
                suggestedDurationSeconds = target,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.LONG_BREAK,
                consolidatedSessions = 0,
                requiredSessions = 1,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
        val requiredSessions = 2
        val consolidated = countConsolidatedSessions(
            recentSessions = recentSessions,
            latestOrderIndex = latest.exerciseOrderIndex,
            requiredSessions = requiredSessions,
            qualifies = { session ->
                val prescribed = prescribedSetsOf(session.sets, targetSets)
                prescribed.size >= targetSets && prescribed.all { (it.durationSeconds ?: 0) >= target }
            },
            isClean = { session -> hasCleanWorkingSets(session.sets, requireLowRirBlock = false) }
        )
        return if (consolidated >= requiredSessions) {
            Suggestion(
                suggestedDurationSeconds = target + DURATION_INCREMENT_SECONDS,
                guidance = Suggestion.Guidance.INCREASE_DURATION,
                consolidatedSessions = consolidated,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        } else {
            Suggestion(
                suggestedDurationSeconds = target,
                guidance = Suggestion.Guidance.CONSOLIDATE,
                consolidationReason = Suggestion.ConsolidationReason.NEEDS_MORE_SESSIONS,
                consolidatedSessions = consolidated,
                requiredSessions = requiredSessions,
                orderChangedContext = orderChanged,
                readinessContext = latest.readiness
            )
        }
    }

    private fun countConsolidatedWeightSessions(
        recentSessions: List<SessionSnapshot>,
        latestOrderIndex: Int?,
        targetSets: Int,
        targetReps: Int,
        minBaseLoad: Double,
        requiredSessions: Int
    ): Int = countConsolidatedSessions(
        recentSessions = recentSessions,
        latestOrderIndex = latestOrderIndex,
        requiredSessions = requiredSessions,
        qualifies = { session ->
            val prescribed = prescribedSetsOf(session.sets, targetSets)
            val sessionBaseLoad = prescribed.minOfOrNull { it.weightKg }
            prescribed.size >= targetSets &&
                prescribed.all { it.weightKg > 0.0 && it.reps >= targetReps } &&
                sessionBaseLoad != null && abs(sessionBaseLoad - minBaseLoad) <= LOAD_MATCH_EPSILON_KG
        },
        isClean = { session ->
            hasCleanWorkingSets(session.sets, requireLowRirBlock = true) &&
                !hasExcessiveRest(session.sets, session.prescribedRestSeconds)
        }
    )

    private fun countConsolidatedSessions(
        recentSessions: List<SessionSnapshot>,
        latestOrderIndex: Int?,
        requiredSessions: Int,
        qualifies: (SessionSnapshot) -> Boolean,
        isClean: (SessionSnapshot) -> Boolean = { hasCleanWorkingSets(it.sets, requireLowRirBlock = false) }
    ): Int {
        var count = 0
        var newerAcceptedFinishedAt: Long? = null
        for ((index, session) in recentSessions.withIndex()) {
            // Skip older displaced sessions so comparing very different exercise orders
            // does not silently penalize an active consolidation streak.
            if (index > 0 &&
                latestOrderIndex != null &&
                session.exerciseOrderIndex != null &&
                abs(session.exerciseOrderIndex - latestOrderIndex) >= ORDER_SHIFT_THRESHOLD
            ) {
                continue
            }
            if (!isClean(session) || !qualifies(session)) break
            val newerFinished = newerAcceptedFinishedAt
            val olderFinished = session.finishedAtEpochMs
            if (newerFinished != null && olderFinished != null &&
                newerFinished - olderFinished >= LONG_BREAK_DAYS * MILLIS_PER_DAY
            ) break
            count++
            newerAcceptedFinishedAt = olderFinished ?: newerFinished
            if (count >= requiredSessions) break
        }
        return count
    }

    private fun hasCleanWorkingSets(
        sets: List<SessionSetEntity>,
        requireLowRirBlock: Boolean
    ): Boolean {
        val working = sets.filter { it.completed && it.setType == SessionSetType.WORKING }
        return working.none { it.hasDiscomfort } && (!requireLowRirBlock || !hasLowRir(sets))
    }

    private fun hasLowRir(sets: List<SessionSetEntity>): Boolean =
        sets.any { it.completed && it.setType == SessionSetType.WORKING && it.rir == 0 }

    private fun hasDiscomfortReported(sets: List<SessionSetEntity>): Boolean =
        sets.any { it.completed && it.setType == SessionSetType.WORKING && it.hasDiscomfort }

    private fun prescribedSetsOf(sets: List<SessionSetEntity>, targetSets: Int): List<SessionSetEntity> =
        sets.asSequence()
            .filter { it.completed && it.setType == SessionSetType.WORKING }
            .sortedBy { it.setNumber }
            .take(targetSets)
            .toList()

    private fun isLongBreak(lastFinishedEpochMs: Long?, nowEpochMs: Long?): Boolean {
        if (lastFinishedEpochMs == null || nowEpochMs == null) return false
        return (nowEpochMs - lastFinishedEpochMs) >= LONG_BREAK_DAYS * MILLIS_PER_DAY
    }

    private fun hasExcessiveRest(
        sets: List<SessionSetEntity>,
        fallbackRestSeconds: Int?
    ): Boolean {
        val workingSets = sets
            .filter { it.completed && it.setType == SessionSetType.WORKING }
            .sortedBy { it.setNumber }
        for (i in 1 until workingSets.size) {
            val prevCompletedAt = workingSets[i - 1].completedAtEpochMs ?: continue
            val currSet = workingSets[i]
            val currCompletedAt = currSet.completedAtEpochMs ?: continue
            val intervalSeconds = (currCompletedAt - prevCompletedAt) / 1000.0
            if (intervalSeconds < MIN_VALID_REST_SECONDS || intervalSeconds > MAX_VALID_REST_SECONDS) {
                continue
            }
            val targetRest = currSet.restSeconds ?: fallbackRestSeconds ?: continue
            if (targetRest <= 0) continue
            val estimatedRest = intervalSeconds - ESTIMATED_SET_EXECUTION_SECONDS
            val maxAllowedRest = max(targetRest * 1.5, targetRest + 60.0)
            if (estimatedRest > maxAllowedRest) return true
        }
        return false
    }

    private fun loadIncrement(weightKg: Double): Double = when {
        weightKg < 15.0 -> 1.0
        weightKg < 40.0 -> 2.0
        weightKg < 100.0 -> 2.5
        else -> 5.0
    }

    private fun roundToHalfKg(weightKg: Double): Double = round(weightKg * 2.0) / 2.0

    private fun addDecimalLoad(baseKg: Double, incrementKg: Double): Double =
        BigDecimal.valueOf(baseKg)
            .add(BigDecimal.valueOf(incrementKg))
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toDouble()

    private const val DURATION_INCREMENT_SECONDS = 5
}
