package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import java.time.Instant
import java.time.ZoneId

/**
 * Contexto de priorização para cartões novos na fila diária da Gym Academy.
 */
data class AcademyNextWorkoutContext(
    val templateName: String? = null,
    val orderedExerciseIds: List<Long> = emptyList(),
    val orderedEquipmentIds: List<Long> = emptyList()
)

/**
 * Fila diária calculada de forma pura e determinística, sem alterar vencimentos FSRS.
 */
data class AcademyDailyQueue(
    val dueCards: List<AcademyCardEntity> = emptyList(),
    val newCards: List<AcademyCardEntity> = emptyList(),
    val dailyNewLimit: Int = 5,
    val newReviewedToday: Int = 0,
    val remainingNewQuota: Int = 5,
    val nextUpcomingDueEpochMs: Long? = null
) {
    val orderedCards: List<AcademyCardEntity>
        get() = dueCards + newCards

    val totalCount: Int
        get() = dueCards.size + newCards.size
}

/**
 * Montador puro e determinístico da fila diária de estudos da Gym Academy.
 *
 * Regras:
 * 1. Apenas cartões ativos ([AcademyCardStatus.ACTIVE]) com item de catálogo válido (sem órfãos).
 * 2. Revisões devidas (`state != NEW && dueEpochMs <= nowEpochMs`, inclusive intradiárias) vêm
 *    primeiro, ordenadas por `dueEpochMs` crescente e desempate por `id`.
 * 3. Cartões novos (`state == NEW`) respeitam `dailyNewLimit - newReviewedToday` no dia civil local;
 *    revisões vencidas nunca reduzem o limite de novos.
 * 4. Novos são priorizados deterministicamente por:
 *    (1) exercícios/aparelhos da próxima ficha do plano ativo,
 *    (2) frequência no histórico de sessões ([SessionSetEntity]),
 *    (3) nome normalizado e `id`.
 * 5. Nunca altera `dueEpochMs` FSRS.
 */
object AcademyQueueBuilder {

    /**
     * Retorna os limites `[startEpochMs, endEpochMs)` do dia civil local para [nowEpochMs].
     */
    fun localCivilDayBounds(
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val localDate = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val startEpochMs = localDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endEpochMs = localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return startEpochMs to endEpochMs
    }

    /**
     * Resolve a próxima ficha do plano ativo a partir do dia atual da semana (`1..7`, seg..dom),
     * respeitando o cronograma semanal e, como fallback, a ordem das fichas do plano.
     */
    fun resolveNextWorkoutContext(
        todayDayOfWeek: Int,
        schedule: List<WeeklyScheduleEntity>,
        templates: List<WorkoutTemplateEntity>,
        exercisesByTemplateId: Map<Long, List<WorkoutExerciseDetail>>,
        exercisesById: Map<Long, ExerciseWithEquipment>
    ): AcademyNextWorkoutContext {
        if (templates.isEmpty()) return AcademyNextWorkoutContext()

        val templatesById = templates.associateBy { it.id }
        val scheduleByDay = schedule.associateBy { it.dayOfWeek }
        val normalizedToday = todayDayOfWeek.coerceIn(1, 7)

        var chosenTemplate: WorkoutTemplateEntity? = null
        var chosenExercises: List<WorkoutExerciseDetail> = emptyList()

        for (offset in 0..6) {
            val day = ((normalizedToday - 1 + offset) % 7) + 1
            val templateId = scheduleByDay[day]?.workoutTemplateId ?: continue
            val template = templatesById[templateId] ?: continue
            val details = exercisesByTemplateId[templateId].orEmpty()
            if (details.isNotEmpty()) {
                chosenTemplate = template
                chosenExercises = details
                break
            }
        }

        if (chosenTemplate == null) {
            for (template in templates.sortedWith(compareBy<WorkoutTemplateEntity> { it.orderIndex }.thenBy { it.id })) {
                val details = exercisesByTemplateId[template.id].orEmpty()
                if (details.isNotEmpty()) {
                    chosenTemplate = template
                    chosenExercises = details
                    break
                }
            }
        }

        if (chosenTemplate == null) return AcademyNextWorkoutContext()

        val sortedDetails = chosenExercises.sortedWith(
            compareBy<WorkoutExerciseDetail> { it.orderIndex }.thenBy { it.id }
        )
        val orderedExerciseIds = sortedDetails.map { it.exerciseId }.distinct()
        val orderedEquipmentIds = sortedDetails
            .mapNotNull { detail -> exercisesById[detail.exerciseId]?.exercise?.equipmentId }
            .distinct()

        return AcademyNextWorkoutContext(
            templateName = chosenTemplate.name,
            orderedExerciseIds = orderedExerciseIds,
            orderedEquipmentIds = orderedEquipmentIds
        )
    }

    /**
     * Calcula a frequência de uso de cada exercício (e indiretamente aparelho) a partir das séries
     * registradas no histórico ([SessionSetEntity]).
     */
    fun computeHistoryFrequencies(
        sessionSets: List<SessionSetEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>
    ): Pair<Map<Long, Int>, Map<Long, Int>> {
        if (sessionSets.isEmpty()) return emptyMap<Long, Int>() to emptyMap()

        val exerciseCounts = HashMap<Long, Int>()
        val equipmentCounts = HashMap<Long, Int>()

        sessionSets.forEach { set ->
            val exerciseId = set.exerciseId ?: return@forEach
            exerciseCounts[exerciseId] = (exerciseCounts[exerciseId] ?: 0) + 1
            val equipmentId = exercisesById[exerciseId]?.exercise?.equipmentId
            if (equipmentId != null) {
                equipmentCounts[equipmentId] = (equipmentCounts[equipmentId] ?: 0) + 1
            }
        }
        return exerciseCounts to equipmentCounts
    }

    fun buildDailyQueue(
        cards: List<AcademyCardEntity>,
        nowEpochMs: Long,
        dailyNewLimit: Int,
        newReviewedToday: Int,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>,
        nextWorkout: AcademyNextWorkoutContext = AcademyNextWorkoutContext(),
        historySessionSets: List<SessionSetEntity> = emptyList()
    ): AcademyDailyQueue {
        val safeLimit = dailyNewLimit.coerceAtLeast(0)
        val safeReviewedToday = newReviewedToday.coerceAtLeast(0)
        val remainingNewQuota = (safeLimit - safeReviewedToday).coerceAtLeast(0)

        val validActiveCards = cards.filter { card ->
            card.status == AcademyCardStatus.ACTIVE &&
                hasValidCatalogSource(card, equipmentById, exercisesById)
        }

        val dueCards = validActiveCards
            .filter { card ->
                card.state != AcademyCardState.NEW && card.dueEpochMs <= nowEpochMs
            }
            .sortedWith(compareBy<AcademyCardEntity> { it.dueEpochMs }.thenBy { it.id })

        val nextUpcomingDueEpochMs = validActiveCards
            .asSequence()
            .filter { card ->
                card.state != AcademyCardState.NEW && card.dueEpochMs > nowEpochMs
            }
            .minOfOrNull { it.dueEpochMs }

        val nextExerciseIndex = nextWorkout.orderedExerciseIds
            .withIndex()
            .associate { (index, id) -> id to index }
        val nextEquipmentIndex = nextWorkout.orderedEquipmentIds
            .withIndex()
            .associate { (index, id) -> id to index }

        val (exerciseFreq, equipmentFreq) = computeHistoryFrequencies(historySessionSets, exercisesById)

        val prioritizedNewCards = if (remainingNewQuota == 0) {
            emptyList()
        } else {
            validActiveCards
                .filter { it.state == AcademyCardState.NEW }
                .sortedWith(
                    compareBy<AcademyCardEntity>(
                        { card ->
                            newCardTier(card, nextExerciseIndex, nextEquipmentIndex, exerciseFreq, equipmentFreq)
                        },
                        { card ->
                            nextWorkoutPosition(card, nextExerciseIndex, nextEquipmentIndex)
                        },
                        { card ->
                            -historyFrequency(card, exerciseFreq, equipmentFreq)
                        },
                        { card ->
                            displayNameKey(card, equipmentById, exercisesById)
                        },
                        { card ->
                            categoryTieBreakOrder(card.category)
                        },
                        { card ->
                            card.id
                        }
                    )
                )
                .take(remainingNewQuota)
        }

        return AcademyDailyQueue(
            dueCards = dueCards,
            newCards = prioritizedNewCards,
            dailyNewLimit = safeLimit,
            newReviewedToday = safeReviewedToday,
            remainingNewQuota = remainingNewQuota,
            nextUpcomingDueEpochMs = nextUpcomingDueEpochMs
        )
    }

    internal fun hasValidCatalogSource(
        card: AcademyCardEntity,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>
    ): Boolean {
        return when (card.category) {
            AcademyCardCategory.EQUIPMENT -> {
                val sourceId = card.sourceId ?: return false
                sourceId in equipmentById
            }

            AcademyCardCategory.EXERCISE,
            AcademyCardCategory.MUSCLE_GROUP -> {
                val sourceId = card.sourceId ?: return false
                sourceId in exercisesById
            }

            AcademyCardCategory.ACCESSORY -> {
                val sourceId = card.sourceId ?: return false
                sourceId in equipmentById &&
                    AcademyAccessoryGuideSeedData.findByStableKey(card.stableKey) != null
            }

            AcademyCardCategory.ANATOMY -> {
                AcademyAnatomySeedData.findByStableKey(card.stableKey) != null
            }

            AcademyCardCategory.TERMINOLOGY -> {
                AcademyTerminologySeedData.findByStableKey(card.stableKey) != null
            }
        }
    }

    private fun newCardTier(
        card: AcademyCardEntity,
        nextExerciseIndex: Map<Long, Int>,
        nextEquipmentIndex: Map<Long, Int>,
        exerciseFreq: Map<Long, Int>,
        equipmentFreq: Map<Long, Int>
    ): Int {
        if (nextWorkoutPosition(card, nextExerciseIndex, nextEquipmentIndex) != Int.MAX_VALUE) {
            return 0
        }
        if (historyFrequency(card, exerciseFreq, equipmentFreq) > 0) {
            return 1
        }
        return 2
    }

    private fun nextWorkoutPosition(
        card: AcademyCardEntity,
        nextExerciseIndex: Map<Long, Int>,
        nextEquipmentIndex: Map<Long, Int>
    ): Int {
        val sourceId = card.sourceId ?: return Int.MAX_VALUE
        return when (card.category) {
            AcademyCardCategory.EQUIPMENT,
            AcademyCardCategory.ACCESSORY -> nextEquipmentIndex[sourceId] ?: Int.MAX_VALUE
            AcademyCardCategory.EXERCISE,
            AcademyCardCategory.MUSCLE_GROUP -> nextExerciseIndex[sourceId] ?: Int.MAX_VALUE
            else -> Int.MAX_VALUE
        }
    }

    private fun historyFrequency(
        card: AcademyCardEntity,
        exerciseFreq: Map<Long, Int>,
        equipmentFreq: Map<Long, Int>
    ): Int {
        val sourceId = card.sourceId ?: return 0
        return when (card.category) {
            AcademyCardCategory.EQUIPMENT,
            AcademyCardCategory.ACCESSORY -> equipmentFreq[sourceId] ?: 0
            AcademyCardCategory.EXERCISE,
            AcademyCardCategory.MUSCLE_GROUP -> exerciseFreq[sourceId] ?: 0
            else -> 0
        }
    }

    private fun displayNameKey(
        card: AcademyCardEntity,
        equipmentById: Map<Long, EquipmentEntity>,
        exercisesById: Map<Long, ExerciseWithEquipment>
    ): String {
        val sourceId = card.sourceId
        val raw = when (card.category) {
            AcademyCardCategory.EQUIPMENT,
            AcademyCardCategory.ACCESSORY -> sourceId?.let { equipmentById[it]?.name }
            AcademyCardCategory.EXERCISE,
            AcademyCardCategory.MUSCLE_GROUP -> sourceId?.let { exercisesById[it]?.exercise?.name }
            AcademyCardCategory.ANATOMY -> AcademyAnatomySeedData.findByStableKey(card.stableKey)?.muscleGroup?.labelPtBr
            AcademyCardCategory.TERMINOLOGY -> AcademyTerminologySeedData.findByStableKey(card.stableKey)?.term
        }.orEmpty()
        return AcademyFallbackPromptBuilder.normalizeForComparison(raw)
    }

    private fun categoryTieBreakOrder(category: AcademyCardCategory): Int = when (category) {
        AcademyCardCategory.EQUIPMENT -> 0
        AcademyCardCategory.EXERCISE -> 1
        AcademyCardCategory.MUSCLE_GROUP -> 2
        AcademyCardCategory.ACCESSORY -> 3
        AcademyCardCategory.ANATOMY -> 4
        AcademyCardCategory.TERMINOLOGY -> 5
    }
}
