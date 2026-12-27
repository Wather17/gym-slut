package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.model.normalizePtBrSearch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class HistoryWindow(val days: Int) {
    NONE(0),
    TWO_WEEKS(14),
    FOUR_WEEKS(28),
    EIGHT_WEEKS(56)
}

data class AiPromptOptions(
    val historyWindow: HistoryWindow = HistoryWindow.FOUR_WEEKS,
    val includeActivePlan: Boolean = true,
    val includeLoadAndSignals: Boolean = true
)

data class AiPromptPreviewStats(
    val sessionCount: Int,
    val workingSetCount: Int,
    val discomfortExerciseCount: Int
)

data class ActivePlanWorkoutContext(
    val name: String,
    val exercises: List<WorkoutExerciseDetail>
)

data class ActivePlanAiContext(
    val planName: String,
    val workouts: List<ActivePlanWorkoutContext>,
    val weeklyScheduleByDay: Map<Int, String>
)

data class RecentSessionTimelineItem(
    val date: LocalDate,
    val workoutName: String,
    val durationMinutes: Long,
    val workingSetCount: Int,
    val readiness: SessionReadiness?
)

data class MuscleVolumeRow(
    val muscle: MuscleGroup,
    val directSets: Int,
    val indirectSets: Int,
    val directSetsPerWeek: Double,
    val indirectSetsPerWeek: Double
)

data class ExerciseHistoryAiRow(
    val exerciseName: String,
    val equipmentName: String,
    val trackingType: ExerciseTrackingType,
    val sessionCount: Int,
    val totalWorkingSets: Int,
    val warmupSetsCount: Int,
    val setsPerSessionMin: Int,
    val setsPerSessionMax: Int,
    val repsMin: Int?,
    val repsMax: Int?,
    val latestWeightKg: Double?,
    val weightMinKg: Double?,
    val weightMaxKg: Double?,
    val durationMinSeconds: Int?,
    val durationMaxSeconds: Int?,
    val distanceMinKm: Double?,
    val distanceMaxKm: Double?,
    val restMedianSeconds: Int?,
    val rirMin: Int?,
    val rirMax: Int?,
    val setsWithRirCount: Int,
    val discomfortSessionCount: Int,
    val lastDiscomfortDate: LocalDate?
)

data class WorkoutHistoryAiSummary(
    val windowDays: Int,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val totalSessions: Int,
    val activeWeeks: Int,
    val distinctPlanCount: Int,
    val medianDurationMinutes: Long,
    val minDurationMinutes: Long,
    val maxDurationMinutes: Long,
    val shortSessionCount: Int,
    val workingSetsTotal: Int,
    val warmupSetsTotal: Int,
    val unmappedExerciseSets: Int,
    val setsWithRirCount: Int,
    val setsWithRestCount: Int,
    val readinessCounts: Map<SessionReadiness, Int>,
    val sessionsWithoutReadiness: Int,
    val recentTimeline: List<RecentSessionTimelineItem>,
    val muscleDistribution: List<MuscleVolumeRow>,
    val exercises: List<ExerciseHistoryAiRow>,
    val omittedExerciseCount: Int,
    val dataQualityNotes: List<String>
) {
    val discomfortExerciseCount: Int
        get() = exercises.count { it.discomfortSessionCount > 0 }
}

/**
 * Agrega sessões concluídas em um resumo compacto, determinístico e factual (sem rótulos opinativos)
 * para contextualizar prompts de IA de treino.
 */
object WorkoutHistoryAiSummaryBuilder {

    const val MAX_EXERCISES_IN_PROMPT = 30
    const val MAX_RECENT_TIMELINE = 5
    const val SHORT_SESSION_THRESHOLD_MINUTES = 15L
    const val SMALL_SAMPLE_SESSION_THRESHOLD = 4

    private data class ExerciseGroupKey(
        val normalizedName: String,
        val normalizedEquipment: String,
        val trackingType: ExerciseTrackingType
    )

    private data class CompletedSessionEntry(
        val sessionId: Long,
        val planId: Long?,
        val workoutName: String,
        val finishedAtEpochMs: Long,
        val date: LocalDate,
        val durationMinutes: Long,
        val readiness: SessionReadiness?,
        val sets: List<SessionSetEntity>
    )

    fun previewStats(
        sessions: List<SessionWithSets>,
        window: HistoryWindow,
        today: LocalDate,
        zoneId: ZoneId
    ): AiPromptPreviewStats {
        if (window == HistoryWindow.NONE) {
            return AiPromptPreviewStats(0, 0, 0)
        }
        val filtered = filterCompletedInWindow(sessions, window.days, today, zoneId)
        var workingSetCount = 0
        val discomfortKeys = mutableSetOf<ExerciseGroupKey>()
        for (entry in filtered) {
            for (set in entry.sets) {
                if (!set.completed) continue
                if (set.setType == SessionSetType.WORKING) {
                    workingSetCount++
                    if (set.hasDiscomfort) {
                        discomfortKeys += ExerciseGroupKey(
                            normalizedName = set.exerciseNameSnapshot.normalizePtBrSearch(),
                            normalizedEquipment = set.equipmentNameSnapshot.normalizePtBrSearch(),
                            trackingType = set.trackingTypeSnapshot
                        )
                    }
                }
            }
        }
        return AiPromptPreviewStats(
            sessionCount = filtered.size,
            workingSetCount = workingSetCount,
            discomfortExerciseCount = discomfortKeys.size
        )
    }

    fun buildSummary(
        sessions: List<SessionWithSets>,
        catalogByExerciseId: Map<Long, ExerciseWithEquipment>,
        window: HistoryWindow,
        today: LocalDate,
        zoneId: ZoneId
    ): WorkoutHistoryAiSummary? {
        if (window == HistoryWindow.NONE) return null
        val filtered = filterCompletedInWindow(sessions, window.days, today, zoneId)
        if (filtered.isEmpty()) return null

        val fromDate = today.minusDays((window.days - 1).toLong())
        val weeksInWindow = window.days / 7.0
        val durations = filtered.map { it.durationMinutes }.sorted()
        val activeWeeks = filtered.map {
            it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }.toSet().size
        val distinctPlanCount = filtered.mapNotNull { it.planId }.toSet().size
        val shortSessionCount = filtered.count { it.durationMinutes < SHORT_SESSION_THRESHOLD_MINUTES }

        val readinessCounts = filtered.mapNotNull { it.readiness }.groupingBy { it }.eachCount()
        val sessionsWithoutReadiness = filtered.count { it.readiness == null }

        var workingSetsTotal = 0
        var warmupSetsTotal = 0
        var unmappedExerciseSets = 0
        var setsWithRirCount = 0
        var setsWithRestCount = 0

        val directSetsByMuscle = mutableMapOf<MuscleGroup, Int>()
        val indirectSetsByMuscle = mutableMapOf<MuscleGroup, Int>()

        val groupedSets = linkedMapOf<ExerciseGroupKey, MutableList<Pair<CompletedSessionEntry, SessionSetEntity>>>()

        for (entry in filtered) {
            for (set in entry.sets) {
                if (!set.completed) continue
                if (set.setType == SessionSetType.WARMUP) {
                    warmupSetsTotal++
                } else {
                    workingSetsTotal++
                    if (set.rir != null) setsWithRirCount++
                    if (set.restSeconds != null) setsWithRestCount++
                    val exerciseInfo = set.exerciseId?.let(catalogByExerciseId::get)?.exercise
                    if (exerciseInfo == null) {
                        unmappedExerciseSets++
                    } else {
                        directSetsByMuscle[exerciseInfo.primaryMuscle] =
                            (directSetsByMuscle[exerciseInfo.primaryMuscle] ?: 0) + 1
                        exerciseInfo.secondaryMuscle?.let { secondary ->
                            indirectSetsByMuscle[secondary] =
                                (indirectSetsByMuscle[secondary] ?: 0) + 1
                        }
                    }
                }
                val key = ExerciseGroupKey(
                    normalizedName = set.exerciseNameSnapshot.normalizePtBrSearch(),
                    normalizedEquipment = set.equipmentNameSnapshot.normalizePtBrSearch(),
                    trackingType = set.trackingTypeSnapshot
                )
                groupedSets.getOrPut(key) { mutableListOf() }.add(entry to set)
            }
        }

        val recentTimeline = filtered.take(MAX_RECENT_TIMELINE).map { entry ->
            RecentSessionTimelineItem(
                date = entry.date,
                workoutName = entry.workoutName,
                durationMinutes = entry.durationMinutes,
                workingSetCount = entry.sets.count { it.completed && it.setType == SessionSetType.WORKING },
                readiness = entry.readiness
            )
        }

        val muscleDistribution = MuscleGroup.entries.mapNotNull { muscle ->
            val direct = directSetsByMuscle[muscle] ?: 0
            val indirect = indirectSetsByMuscle[muscle] ?: 0
            if (direct == 0 && indirect == 0) {
                null
            } else {
                MuscleVolumeRow(
                    muscle = muscle,
                    directSets = direct,
                    indirectSets = indirect,
                    directSetsPerWeek = direct / weeksInWindow,
                    indirectSetsPerWeek = indirect / weeksInWindow
                )
            }
        }

        val allExercises = groupedSets.values
            .mapNotNull(::buildExerciseRow)
            .sortedWith(
                compareByDescending<ExerciseHistoryAiRow> { it.sessionCount }
                    .thenByDescending { it.totalWorkingSets }
                    .thenBy { it.exerciseName.normalizePtBrSearch() }
            )

        val omittedCount = (allExercises.size - MAX_EXERCISES_IN_PROMPT).coerceAtLeast(0)
        val visibleExercises = allExercises.take(MAX_EXERCISES_IN_PROMPT)

        val qualityNotes = buildDataQualityNotes(
            totalSessions = filtered.size,
            windowDays = window.days,
            shortSessionCount = shortSessionCount,
            distinctPlanCount = distinctPlanCount,
            workingSetsTotal = workingSetsTotal,
            setsWithRirCount = setsWithRirCount,
            setsWithRestCount = setsWithRestCount,
            sessionsWithoutReadiness = sessionsWithoutReadiness,
            unmappedExerciseSets = unmappedExerciseSets,
            omittedExerciseCount = omittedCount
        )

        return WorkoutHistoryAiSummary(
            windowDays = window.days,
            fromDate = fromDate,
            toDate = today,
            totalSessions = filtered.size,
            activeWeeks = activeWeeks,
            distinctPlanCount = distinctPlanCount,
            medianDurationMinutes = medianLong(durations),
            minDurationMinutes = durations.first(),
            maxDurationMinutes = durations.last(),
            shortSessionCount = shortSessionCount,
            workingSetsTotal = workingSetsTotal,
            warmupSetsTotal = warmupSetsTotal,
            unmappedExerciseSets = unmappedExerciseSets,
            setsWithRirCount = setsWithRirCount,
            setsWithRestCount = setsWithRestCount,
            readinessCounts = readinessCounts,
            sessionsWithoutReadiness = sessionsWithoutReadiness,
            recentTimeline = recentTimeline,
            muscleDistribution = muscleDistribution,
            exercises = visibleExercises,
            omittedExerciseCount = omittedCount,
            dataQualityNotes = qualityNotes
        )
    }

    private fun filterCompletedInWindow(
        sessions: List<SessionWithSets>,
        days: Int,
        today: LocalDate,
        zoneId: ZoneId
    ): List<CompletedSessionEntry> {
        val startMs = today.minusDays((days - 1).toLong()).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMs = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return sessions.asSequence()
            .mapNotNull { item ->
                val finishedAt = item.session.finishedAtEpochMs ?: return@mapNotNull null
                if (finishedAt !in startMs until endMs) return@mapNotNull null
                val durationMinutes = ((finishedAt - item.session.startedAtEpochMs).coerceAtLeast(0L)) / 60_000L
                val date = Instant.ofEpochMilli(finishedAt).atZone(zoneId).toLocalDate()
                CompletedSessionEntry(
                    sessionId = item.session.id,
                    planId = item.session.planId,
                    workoutName = item.session.workoutNameSnapshot,
                    finishedAtEpochMs = finishedAt,
                    date = date,
                    durationMinutes = durationMinutes,
                    readiness = item.session.readiness,
                    sets = item.sets
                )
            }
            .sortedWith(compareByDescending<CompletedSessionEntry> { it.finishedAtEpochMs }.thenByDescending { it.sessionId })
            .toList()
    }

    private fun buildExerciseRow(
        entries: List<Pair<CompletedSessionEntry, SessionSetEntity>>
    ): ExerciseHistoryAiRow? {
        val workingEntries = entries.filter { it.second.setType == SessionSetType.WORKING }
        if (workingEntries.isEmpty()) return null

        val orderedLatestFirst = workingEntries.sortedWith(
            compareByDescending<Pair<CompletedSessionEntry, SessionSetEntity>> { it.first.finishedAtEpochMs }
                .thenByDescending { it.first.sessionId }
                .thenByDescending { it.second.setNumber }
        )
        val latestSet = orderedLatestFirst.first().second
        val trackingType = latestSet.trackingTypeSnapshot

        val workingSetsBySession = workingEntries.groupBy { it.first.sessionId }
        val perSessionCounts = workingSetsBySession.values.map { it.size }.sorted()
        val warmupCount = entries.count { it.second.setType == SessionSetType.WARMUP }

        val repsValues = when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> workingEntries.mapNotNull { (_, set) -> set.reps.takeIf { it > 0 } }
            ExerciseTrackingType.DURATION,
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> emptyList()
        }

        val weightValues = if (trackingType == ExerciseTrackingType.WEIGHT_REPS) {
            orderedLatestFirst.mapNotNull { (_, set) -> set.weightKg.takeIf { it.isFinite() && it > 0.0 } }
        } else {
            emptyList()
        }

        val durationValues = when (trackingType) {
            ExerciseTrackingType.DURATION,
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> workingEntries.mapNotNull { (_, set) -> set.durationSeconds?.takeIf { it > 0 } }
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> emptyList()
        }

        val distanceValues = if (trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
            workingEntries.mapNotNull { (_, set) -> set.distanceKm?.takeIf { it.isFinite() && it >= 0.0 } }
        } else {
            emptyList()
        }

        val restValues = workingEntries.mapNotNull { (_, set) -> set.restSeconds?.takeIf { it >= 0 } }.sorted()
        val rirValues = workingEntries.mapNotNull { (_, set) -> set.rir }

        val discomfortSessions = workingEntries
            .filter { it.second.hasDiscomfort }
            .distinctBy { it.first.sessionId }
            .sortedByDescending { it.first.finishedAtEpochMs }

        return ExerciseHistoryAiRow(
            exerciseName = latestSet.exerciseNameSnapshot.trim(),
            equipmentName = latestSet.equipmentNameSnapshot.trim(),
            trackingType = trackingType,
            sessionCount = workingSetsBySession.size,
            totalWorkingSets = workingEntries.size,
            warmupSetsCount = warmupCount,
            setsPerSessionMin = perSessionCounts.first(),
            setsPerSessionMax = perSessionCounts.last(),
            repsMin = repsValues.minOrNull(),
            repsMax = repsValues.maxOrNull(),
            latestWeightKg = weightValues.firstOrNull(),
            weightMinKg = weightValues.minOrNull(),
            weightMaxKg = weightValues.maxOrNull(),
            durationMinSeconds = durationValues.minOrNull(),
            durationMaxSeconds = durationValues.maxOrNull(),
            distanceMinKm = distanceValues.minOrNull(),
            distanceMaxKm = distanceValues.maxOrNull(),
            restMedianSeconds = restValues.takeIf { it.isNotEmpty() }?.let(::medianInt),
            rirMin = rirValues.minOrNull(),
            rirMax = rirValues.maxOrNull(),
            setsWithRirCount = rirValues.size,
            discomfortSessionCount = discomfortSessions.size,
            lastDiscomfortDate = discomfortSessions.firstOrNull()?.first?.date
        )
    }

    private fun buildDataQualityNotes(
        totalSessions: Int,
        windowDays: Int,
        shortSessionCount: Int,
        distinctPlanCount: Int,
        workingSetsTotal: Int,
        setsWithRirCount: Int,
        setsWithRestCount: Int,
        sessionsWithoutReadiness: Int,
        unmappedExerciseSets: Int,
        omittedExerciseCount: Int
    ): List<String> = buildList {
        if (totalSessions < SMALL_SAMPLE_SESSION_THRESHOLD) {
            add("Amostra pequena: $totalSessions sessão(ões) concluída(s) nos últimos $windowDays dias.")
        }
        if (shortSessionCount > 0) {
            add("$shortSessionCount sessão(ões) com duração inferior a $SHORT_SESSION_THRESHOLD_MINUTES min (incluídas nos totais; podem representar treino parcial ou registro rápido).")
        }
        if (distinctPlanCount > 1) {
            add("A janela contém sessões de $distinctPlanCount planos diferentes.")
        }
        if (workingSetsTotal > 0 && setsWithRirCount == 0) {
            add("RIR não registrado em nenhuma série de trabalho da janela.")
        } else if (workingSetsTotal > 0 && setsWithRirCount < workingSetsTotal) {
            add("RIR registrado em $setsWithRirCount de $workingSetsTotal séries de trabalho.")
        }
        if (workingSetsTotal > 0 && setsWithRestCount < workingSetsTotal) {
            add("Descanso registrado em $setsWithRestCount de $workingSetsTotal séries de trabalho.")
        }
        if (sessionsWithoutReadiness > 0) {
            add("Prontidão não informada em $sessionsWithoutReadiness de $totalSessions sessão(ões).")
        }
        if (unmappedExerciseSets > 0) {
            add("$unmappedExerciseSets série(s) de trabalho pertencem a exercícios removidos do catálogo atual (fora da contagem muscular).")
        }
        if (omittedExerciseCount > 0) {
            add("$omittedExerciseCount exercício(s) adicional(is) omitido(s) por limite de compactação (top $MAX_EXERCISES_IN_PROMPT).")
        }
    }

    private fun medianLong(sorted: List<Long>): Long {
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
    }

    private fun medianInt(sorted: List<Int>): Int {
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }
}
