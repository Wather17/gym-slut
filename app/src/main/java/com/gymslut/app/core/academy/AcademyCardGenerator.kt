package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.data.local.AcademyAccessoryGuide
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomyEntry
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologyEntry
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.util.Locale

/**
 * Plano determinístico e idempotente de sincronização entre o catálogo, os datasets curados
 * e os cartões da Gym Academy.
 */
data class AcademySyncPlan(
    val cardsToInsert: List<AcademyCardEntity> = emptyList(),
    val cardIdsToReactivate: List<Long> = emptyList(),
    val cardIdsToArchive: List<Long> = emptyList(),
    val cardsToRebind: List<AcademyCardEntity> = emptyList()
) {
    val hasChanges: Boolean
        get() = cardsToInsert.isNotEmpty() ||
            cardIdsToReactivate.isNotEmpty() ||
            cardIdsToArchive.isNotEmpty() ||
            cardsToRebind.isNotEmpty()
}

/**
 * Resumo factual de uma sincronização aplicada no repositório.
 */
data class AcademySyncResult(
    val insertedCount: Int = 0,
    val reactivatedCount: Int = 0,
    val archivedCount: Int = 0,
    val reboundCount: Int = 0
)

/**
 * Gerador puro e idempotente de cartões da Gym Academy para todas as 6 categorias:
 * - Derivadas do catálogo: [AcademyCardCategory.EQUIPMENT], [AcademyCardCategory.EXERCISE] e
 *   [AcademyCardCategory.MUSCLE_GROUP];
 * - Curadas localmente: [AcademyCardCategory.ACCESSORY] (reaproveitando itens existentes de
 *   `equipment` sem duplicá-los), [AcademyCardCategory.ANATOMY] (11 valores de `MuscleGroup`) e
 *   [AcademyCardCategory.TERMINOLOGY] (termos essenciais em pt-BR).
 *
 * A identidade de cada cartão depende exclusivamente de sua `stableKey` determinística (nunca de
 * índice de lista), preservando o progresso FSRS quando um item é renomeado ou o app é reiniciado.
 * Itens removidos são marcados como [AcademyCardStatus.ARCHIVED], preservando `academy_review_logs`.
 */
object AcademyCardGenerator {

    val MANAGED_SOURCE_TYPES: Set<AcademyCardSourceType> = setOf(
        AcademyCardSourceType.EQUIPMENT,
        AcademyCardSourceType.EXERCISE,
        AcademyCardSourceType.MUSCLE_GROUP,
        AcademyCardSourceType.TERMINOLOGY,
        AcademyCardSourceType.ANATOMY
    )

    val MANAGED_CATEGORIES: Set<AcademyCardCategory> = setOf(
        AcademyCardCategory.EQUIPMENT,
        AcademyCardCategory.EXERCISE,
        AcademyCardCategory.MUSCLE_GROUP,
        AcademyCardCategory.ACCESSORY,
        AcademyCardCategory.ANATOMY,
        AcademyCardCategory.TERMINOLOGY
    )

    fun buildStableKey(
        sourceType: AcademyCardSourceType,
        sourceId: Long,
        category: AcademyCardCategory
    ): String {
        require(sourceId > 0L) { "sourceId deve ser positivo: $sourceId." }
        return "${sourceType.name.lowercase(Locale.ROOT)}:$sourceId:${category.name.lowercase(Locale.ROOT)}"
    }

    fun computeSyncPlan(
        equipment: List<EquipmentEntity>,
        exercises: List<ExerciseWithEquipment>,
        existingCards: List<AcademyCardEntity>,
        nowEpochMs: Long,
        accessoryGuides: List<AcademyAccessoryGuide> = AcademyAccessoryGuideSeedData.defaultGuides,
        anatomyEntries: List<AcademyAnatomyEntry> = AcademyAnatomySeedData.defaultEntries,
        terminologyEntries: List<AcademyTerminologyEntry> = AcademyTerminologySeedData.defaultTerms
    ): AcademySyncPlan {
        require(nowEpochMs >= 0L) { "Timestamp de sincronização deve ser não negativo." }

        val existingByStableKey = existingCards.associateBy { it.stableKey }
        val desiredDescriptors = LinkedHashMap<String, DesiredCardDescriptor>()

        val validEquipment = equipment
            .asSequence()
            .filter { it.id > 0L }
            .sortedBy { it.id }
            .toList()
        val equipmentById = validEquipment.associateBy { it.id }
        val eligibleEquipmentByNormalizedName = linkedMapOf<String, EquipmentEntity>()
        validEquipment.forEach { eq ->
            if (eq.category in AcademyAccessoryGuideSeedData.ELIGIBLE_CATEGORIES) {
                val normalized = AcademyFallbackPromptBuilder.normalizeForComparison(eq.name)
                if (normalized.isNotEmpty() && normalized !in eligibleEquipmentByNormalizedName) {
                    eligibleEquipmentByNormalizedName[normalized] = eq
                }
            }
        }

        validEquipment.forEach { eq ->
            val key = buildStableKey(
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = eq.id,
                category = AcademyCardCategory.EQUIPMENT
            )
            desiredDescriptors[key] = DesiredCardDescriptor(
                stableKey = key,
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = eq.id,
                category = AcademyCardCategory.EQUIPMENT
            )
        }

        exercises
            .asSequence()
            .filter { it.exercise.id > 0L }
            .sortedBy { it.exercise.id }
            .forEach { item ->
                val exerciseId = item.exercise.id
                val exerciseKey = buildStableKey(
                    sourceType = AcademyCardSourceType.EXERCISE,
                    sourceId = exerciseId,
                    category = AcademyCardCategory.EXERCISE
                )
                desiredDescriptors[exerciseKey] = DesiredCardDescriptor(
                    stableKey = exerciseKey,
                    sourceType = AcademyCardSourceType.EXERCISE,
                    sourceId = exerciseId,
                    category = AcademyCardCategory.EXERCISE
                )

                val muscleKey = buildStableKey(
                    sourceType = AcademyCardSourceType.MUSCLE_GROUP,
                    sourceId = exerciseId,
                    category = AcademyCardCategory.MUSCLE_GROUP
                )
                desiredDescriptors[muscleKey] = DesiredCardDescriptor(
                    stableKey = muscleKey,
                    sourceType = AcademyCardSourceType.MUSCLE_GROUP,
                    sourceId = exerciseId,
                    category = AcademyCardCategory.MUSCLE_GROUP
                )
            }

        accessoryGuides.forEach { guide ->
            val normalizedGuideName = AcademyFallbackPromptBuilder.normalizeForComparison(guide.equipmentName)
            val existingCard = existingByStableKey[guide.stableKey]
            val existingBoundEquipment = existingCard?.sourceId
                ?.let { equipmentById[it] }
                ?.takeIf { it.category in AcademyAccessoryGuideSeedData.ELIGIBLE_CATEGORIES }
            val matchedEquipment = eligibleEquipmentByNormalizedName[normalizedGuideName]
                ?: existingBoundEquipment
            if (matchedEquipment != null) {
                desiredDescriptors[guide.stableKey] = DesiredCardDescriptor(
                    stableKey = guide.stableKey,
                    sourceType = AcademyCardSourceType.EQUIPMENT,
                    sourceId = matchedEquipment.id,
                    category = AcademyCardCategory.ACCESSORY
                )
            }
        }

        anatomyEntries.forEach { entry ->
            desiredDescriptors[entry.stableKey] = DesiredCardDescriptor(
                stableKey = entry.stableKey,
                sourceType = AcademyCardSourceType.ANATOMY,
                sourceId = null,
                category = AcademyCardCategory.ANATOMY
            )
        }

        terminologyEntries.forEach { entry ->
            desiredDescriptors[entry.stableKey] = DesiredCardDescriptor(
                stableKey = entry.stableKey,
                sourceType = AcademyCardSourceType.TERMINOLOGY,
                sourceId = null,
                category = AcademyCardCategory.TERMINOLOGY
            )
        }

        val cardsToInsert = mutableListOf<AcademyCardEntity>()
        val cardIdsToReactivate = mutableListOf<Long>()
        val cardsToRebind = mutableListOf<AcademyCardEntity>()

        desiredDescriptors.values.forEach { descriptor ->
            val existing = existingByStableKey[descriptor.stableKey]
            when {
                existing == null -> {
                    cardsToInsert += AcademyCardEntity(
                        stableKey = descriptor.stableKey,
                        sourceType = descriptor.sourceType,
                        sourceId = descriptor.sourceId,
                        category = descriptor.category,
                        status = AcademyCardStatus.ACTIVE,
                        state = AcademyCardState.NEW,
                        stability = 0.0,
                        difficulty = 0.0,
                        reps = 0,
                        lapses = 0,
                        lastReviewEpochMs = null,
                        dueEpochMs = nowEpochMs,
                        schedulerVersion = Fsrs6Parameters.SCHEDULER_VERSION,
                        parametersJson = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                }

                existing.sourceId != descriptor.sourceId ||
                    existing.sourceType != descriptor.sourceType ||
                    existing.category != descriptor.category -> {
                    cardsToRebind += existing.copy(
                        sourceType = descriptor.sourceType,
                        sourceId = descriptor.sourceId,
                        category = descriptor.category,
                        status = AcademyCardStatus.ACTIVE,
                        updatedAtEpochMs = nowEpochMs
                    )
                }

                existing.status == AcademyCardStatus.ARCHIVED -> {
                    cardIdsToReactivate += existing.id
                }
            }
        }

        val cardIdsToArchive = existingCards
            .asSequence()
            .filter { card ->
                card.status == AcademyCardStatus.ACTIVE &&
                    card.sourceType in MANAGED_SOURCE_TYPES &&
                    card.category in MANAGED_CATEGORIES &&
                    card.stableKey !in desiredDescriptors
            }
            .sortedBy { it.id }
            .map { it.id }
            .toList()

        return AcademySyncPlan(
            cardsToInsert = cardsToInsert,
            cardIdsToReactivate = cardIdsToReactivate.sorted(),
            cardIdsToArchive = cardIdsToArchive,
            cardsToRebind = cardsToRebind.sortedBy { it.id }
        )
    }

    private data class DesiredCardDescriptor(
        val stableKey: String,
        val sourceType: AcademyCardSourceType,
        val sourceId: Long?,
        val category: AcademyCardCategory
    )
}
