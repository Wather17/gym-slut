package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademyDao {

    @Query("SELECT * FROM academy_cards WHERE status = 'ACTIVE' ORDER BY dueEpochMs ASC, id ASC")
    fun observeActiveCards(): Flow<List<AcademyCardEntity>>

    @Query("SELECT * FROM academy_cards ORDER BY id ASC")
    suspend fun getAllCards(): List<AcademyCardEntity>

    @Query("SELECT * FROM academy_cards WHERE id = :cardId LIMIT 1")
    suspend fun getCardById(cardId: Long): AcademyCardEntity?

    @Query("SELECT * FROM academy_cards WHERE stableKey = :stableKey LIMIT 1")
    suspend fun getCardByStableKey(stableKey: String): AcademyCardEntity?

    @Query(
        "SELECT * FROM academy_cards " +
            "WHERE status = 'ACTIVE' AND state != 'NEW' AND dueEpochMs <= :nowEpochMs " +
            "ORDER BY dueEpochMs ASC, id ASC"
    )
    suspend fun getDueCards(nowEpochMs: Long): List<AcademyCardEntity>

    @Query(
        "SELECT * FROM academy_cards " +
            "WHERE status = 'ACTIVE' AND state = 'NEW' " +
            "ORDER BY createdAtEpochMs ASC, id ASC " +
            "LIMIT :limit"
    )
    suspend fun getNewCards(limit: Int): List<AcademyCardEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCardIgnore(card: AcademyCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCardsIgnore(cards: List<AcademyCardEntity>): List<Long>

    @Update
    suspend fun updateCard(card: AcademyCardEntity)

    @Query("UPDATE academy_cards SET status = :status, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :cardId")
    suspend fun updateCardStatus(cardId: Long, status: AcademyCardStatus, updatedAtEpochMs: Long)

    @Query("UPDATE academy_cards SET status = :status, updatedAtEpochMs = :updatedAtEpochMs WHERE id IN (:cardIds)")
    suspend fun updateCardsStatus(cardIds: List<Long>, status: AcademyCardStatus, updatedAtEpochMs: Long)

    @Query("SELECT * FROM academy_review_logs ORDER BY reviewedAtEpochMs ASC, id ASC")
    fun observeAllReviewLogs(): Flow<List<AcademyReviewLogEntity>>

    @Query("SELECT * FROM academy_review_logs WHERE requestKey = :requestKey LIMIT 1")
    suspend fun getReviewLogByRequestKey(requestKey: String): AcademyReviewLogEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewLogIgnore(log: AcademyReviewLogEntity): Long

    @Query("SELECT * FROM academy_review_logs WHERE cardId = :cardId ORDER BY reviewedAtEpochMs ASC, id ASC")
    suspend fun getReviewLogsForCard(cardId: Long): List<AcademyReviewLogEntity>

    @Query(
        "SELECT COUNT(*) FROM academy_review_logs " +
            "WHERE reviewedAtEpochMs >= :startEpochMs AND reviewedAtEpochMs < :endEpochMs"
    )
    suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int

    @Query(
        "SELECT COUNT(*) FROM academy_review_logs " +
            "WHERE previousState = 'NEW' AND reviewedAtEpochMs >= :startEpochMs AND reviewedAtEpochMs < :endEpochMs"
    )
    suspend fun countNewCardReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int
}
