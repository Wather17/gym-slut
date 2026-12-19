package com.gymslut.app.data.repository

import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters
import com.gymslut.app.core.academy.fsrs.FsrsCardSnapshot
import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.core.academy.fsrs.SpacedRepetitionScheduler
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.AcademyDao
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

data class AcademyReviewResult(
    val card: AcademyCardEntity,
    val reviewLog: AcademyReviewLogEntity,
    val wasDuplicate: Boolean
)

/**
 * Repositório de domínio para cartões e revisões da Gym Academy.
 */
interface AcademyRepository {
    fun observeActiveCards(): Flow<List<AcademyCardEntity>>
    suspend fun getCardById(cardId: Long): AcademyCardEntity?
    suspend fun getCardByStableKey(stableKey: String): AcademyCardEntity?
    suspend fun upsertCardByStableKey(card: AcademyCardEntity): AcademyCardEntity
    suspend fun setCardStatus(cardId: Long, status: AcademyCardStatus): AcademyCardEntity?
    suspend fun getDueCards(nowEpochMs: Long? = null): List<AcademyCardEntity>
    suspend fun getNewCards(limit: Int): List<AcademyCardEntity>
    suspend fun getReviewLogsForCard(cardId: Long): List<AcademyReviewLogEntity>
    suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int
    suspend fun predictIntervals(
        cardId: Long,
        atEpochMs: Long? = null,
        desiredRetention: Double? = null
    ): Map<AcademyRating, FsrsIntervalPrediction>

    suspend fun recordReview(
        cardId: Long,
        rating: AcademyRating,
        requestKey: String,
        reviewedAtEpochMs: Long? = null,
        desiredRetention: Double? = null
    ): AcademyReviewResult
}

@Singleton
class RoomAcademyRepository @Inject constructor(
    private val academyDao: AcademyDao,
    private val transactionRunner: DatabaseTransactionRunner,
    private val scheduler: SpacedRepetitionScheduler,
    private val currentTimeProvider: CurrentTimeProvider,
    private val preferencesRepository: PreferencesRepository
) : AcademyRepository {

    override fun observeActiveCards(): Flow<List<AcademyCardEntity>> =
        academyDao.observeActiveCards()

    override suspend fun getCardById(cardId: Long): AcademyCardEntity? =
        academyDao.getCardById(cardId)

    override suspend fun getCardByStableKey(stableKey: String): AcademyCardEntity? =
        academyDao.getCardByStableKey(stableKey)

    override suspend fun upsertCardByStableKey(card: AcademyCardEntity): AcademyCardEntity {
        val trimmedKey = card.stableKey.trim()
        require(trimmedKey.isNotEmpty()) { "stableKey do cartão não pode estar vazia." }
        return transactionRunner.runInTransaction {
            val existing = academyDao.getCardByStableKey(trimmedKey)
            if (existing != null) {
                existing
            } else {
                val normalized = card.copy(stableKey = trimmedKey)
                val insertedId = academyDao.insertCardIgnore(normalized)
                if (insertedId > 0L) {
                    normalized.copy(id = insertedId)
                } else {
                    requireNotNull(academyDao.getCardByStableKey(trimmedKey)) {
                        "Falha ao recuperar cartão da Academy após inserção ($trimmedKey)."
                    }
                }
            }
        }
    }

    override suspend fun setCardStatus(cardId: Long, status: AcademyCardStatus): AcademyCardEntity? {
        return transactionRunner.runInTransaction {
            val existing = academyDao.getCardById(cardId) ?: return@runInTransaction null
            val now = currentTimeProvider.nowEpochMs()
            academyDao.updateCardStatus(cardId, status, now)
            existing.copy(status = status, updatedAtEpochMs = now)
        }
    }

    override suspend fun getDueCards(nowEpochMs: Long?): List<AcademyCardEntity> =
        academyDao.getDueCards(nowEpochMs ?: currentTimeProvider.nowEpochMs())

    override suspend fun getNewCards(limit: Int): List<AcademyCardEntity> {
        require(limit >= 0) { "Limite de cartões novos deve ser não negativo." }
        if (limit == 0) return emptyList()
        return academyDao.getNewCards(limit)
    }

    override suspend fun getReviewLogsForCard(cardId: Long): List<AcademyReviewLogEntity> =
        academyDao.getReviewLogsForCard(cardId)

    override suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int =
        academyDao.countReviewsBetween(startEpochMs, endEpochMs)

    override suspend fun predictIntervals(
        cardId: Long,
        atEpochMs: Long?,
        desiredRetention: Double?
    ): Map<AcademyRating, FsrsIntervalPrediction> {
        val card = requireNotNull(academyDao.getCardById(cardId)) {
            "Cartão da Academy não encontrado (id=$cardId)."
        }
        val effectiveTime = atEpochMs ?: currentTimeProvider.nowEpochMs()
        val effectiveRetention = resolveDesiredRetention(desiredRetention)
        return scheduler.predictIntervals(
            card = card.toFsrsSnapshot(),
            reviewedAtEpochMs = effectiveTime,
            desiredRetention = effectiveRetention
        )
    }

    override suspend fun recordReview(
        cardId: Long,
        rating: AcademyRating,
        requestKey: String,
        reviewedAtEpochMs: Long?,
        desiredRetention: Double?
    ): AcademyReviewResult {
        val normalizedKey = requestKey.trim()
        require(normalizedKey.isNotEmpty()) { "requestKey da revisão não pode estar vazia." }

        val effectiveTime = reviewedAtEpochMs ?: currentTimeProvider.nowEpochMs()
        val effectiveRetention = resolveDesiredRetention(desiredRetention)

        return transactionRunner.runInTransaction {
            val existingLog = academyDao.getReviewLogByRequestKey(normalizedKey)
            if (existingLog != null) {
                val existingCard = requireNotNull(academyDao.getCardById(existingLog.cardId)) {
                    "Cartão associado à revisão idempotente não encontrado (id=${existingLog.cardId})."
                }
                return@runInTransaction AcademyReviewResult(
                    card = existingCard,
                    reviewLog = existingLog,
                    wasDuplicate = true
                )
            }

            val card = requireNotNull(academyDao.getCardById(cardId)) {
                "Cartão da Academy não encontrado (id=$cardId)."
            }

            val outcome = scheduler.review(
                card = card.toFsrsSnapshot(),
                rating = rating,
                reviewedAtEpochMs = effectiveTime,
                desiredRetention = effectiveRetention
            )

            val logToInsert = AcademyReviewLogEntity(
                cardId = card.id,
                requestKey = normalizedKey,
                rating = rating,
                reviewedAtEpochMs = effectiveTime,
                previousState = outcome.previousState,
                nextState = outcome.nextState,
                previousIntervalDays = outcome.previousIntervalDays,
                nextIntervalDays = outcome.nextIntervalDays,
                stabilityBefore = outcome.stabilityBefore,
                stabilityAfter = outcome.stabilityAfter,
                difficultyBefore = outcome.difficultyBefore,
                difficultyAfter = outcome.difficultyAfter,
                elapsedDays = outcome.elapsedDays,
                scheduledDays = outcome.scheduledDays,
                desiredRetention = outcome.desiredRetention
            )

            val insertedLogId = academyDao.insertReviewLogIgnore(logToInsert)
            if (insertedLogId == -1L) {
                val concurrentLog = requireNotNull(academyDao.getReviewLogByRequestKey(normalizedKey)) {
                    "Falha ao localizar revisão idempotente ($normalizedKey)."
                }
                val currentCard = requireNotNull(academyDao.getCardById(concurrentLog.cardId)) {
                    "Cartão associado à revisão idempotente não encontrado (id=${concurrentLog.cardId})."
                }
                return@runInTransaction AcademyReviewResult(
                    card = currentCard,
                    reviewLog = concurrentLog,
                    wasDuplicate = true
                )
            }

            val updatedCard = card.copy(
                state = outcome.updatedCard.state,
                stability = outcome.updatedCard.stability,
                difficulty = outcome.updatedCard.difficulty,
                reps = outcome.updatedCard.reps,
                lapses = outcome.updatedCard.lapses,
                lastReviewEpochMs = outcome.updatedCard.lastReviewEpochMs,
                dueEpochMs = outcome.updatedCard.dueEpochMs,
                schedulerVersion = outcome.schedulerVersion,
                parametersJson = outcome.parametersJson,
                updatedAtEpochMs = effectiveTime
            )
            academyDao.updateCard(updatedCard)

            AcademyReviewResult(
                card = updatedCard,
                reviewLog = logToInsert.copy(id = insertedLogId),
                wasDuplicate = false
            )
        }
    }

    private suspend fun resolveDesiredRetention(overrideRetention: Double?): Double {
        val candidate = overrideRetention ?: preferencesRepository.academyPreferences.first().desiredRetention
        Fsrs6Parameters.validateDesiredRetention(candidate)
        return candidate
    }
}

internal fun AcademyCardEntity.toFsrsSnapshot(): FsrsCardSnapshot = FsrsCardSnapshot(
    state = state,
    stability = stability,
    difficulty = difficulty,
    reps = reps,
    lapses = lapses,
    lastReviewEpochMs = lastReviewEpochMs,
    dueEpochMs = dueEpochMs
)
