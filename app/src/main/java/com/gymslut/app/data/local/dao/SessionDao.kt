package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseSnapshotInfo
import com.gymslut.app.data.model.SessionWithSets
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Query("SELECT * FROM workout_sessions WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeInProgressSession(): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE finishedAtEpochMs IS NULL ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getInProgressSession(): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE finishedAtEpochMs IS NOT NULL ORDER BY startedAtEpochMs DESC")
    fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>>

    @Transaction
    @Query("SELECT * FROM workout_sessions WHERE finishedAtEpochMs IS NOT NULL ORDER BY finishedAtEpochMs DESC, startedAtEpochMs DESC")
    fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>>

    @Query(
        """
        SELECT ws.id AS sessionId,
               ws.workoutNameSnapshot AS workoutNameSnapshot,
               ws.startedAtEpochMs AS startedAtEpochMs,
               ws.finishedAtEpochMs AS finishedAtEpochMs,
               ss.exerciseNameSnapshot AS exerciseNameSnapshot,
               ss.equipmentNameSnapshot AS equipmentNameSnapshot,
               ss.setNumber AS setNumber,
               ss.weightKg AS weightKg,
               ss.reps AS reps,
               ss.completed AS completed,
               ss.trackingTypeSnapshot AS trackingTypeSnapshot,
               ss.durationSeconds AS durationSeconds,
               ss.distanceKm AS distanceKm,
               ss.completedAtEpochMs AS completedAtEpochMs,
               ss.restSeconds AS restSeconds,
               ss.exerciseOrderIndex AS exerciseOrderIndex,
               ss.rir AS rir,
               ss.setType AS setType,
               ss.hasDiscomfort AS hasDiscomfort,
               ws.readiness AS readiness
        FROM session_sets ss
        INNER JOIN workout_sessions ws ON ss.sessionId = ws.id
        WHERE ss.exerciseId = :exerciseId
          AND ss.completed = 1
          AND ws.finishedAtEpochMs IS NOT NULL
        ORDER BY ws.finishedAtEpochMs DESC, ws.id DESC, ss.exerciseOrderIndex ASC, ss.setNumber ASC, ss.id ASC
        """
    )
    fun observeCompletedExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>>

    @Query(
        """
        SELECT ws.id AS sessionId,
               ws.workoutNameSnapshot AS workoutNameSnapshot,
               ws.startedAtEpochMs AS startedAtEpochMs,
               ws.finishedAtEpochMs AS finishedAtEpochMs,
               ss.exerciseNameSnapshot AS exerciseNameSnapshot,
               ss.equipmentNameSnapshot AS equipmentNameSnapshot,
               ss.setNumber AS setNumber,
               ss.weightKg AS weightKg,
               ss.reps AS reps,
               ss.completed AS completed,
               ss.trackingTypeSnapshot AS trackingTypeSnapshot,
               ss.durationSeconds AS durationSeconds,
               ss.distanceKm AS distanceKm,
               ss.completedAtEpochMs AS completedAtEpochMs,
               ss.restSeconds AS restSeconds,
               ss.exerciseOrderIndex AS exerciseOrderIndex,
               ss.rir AS rir,
               ss.setType AS setType,
               ss.hasDiscomfort AS hasDiscomfort,
               ws.readiness AS readiness
        FROM session_sets ss
        INNER JOIN workout_sessions ws ON ss.sessionId = ws.id
        WHERE ss.exerciseId = :exerciseId
          AND ss.completed = 1
          AND ss.trackingTypeSnapshot = :trackingType
          AND ws.finishedAtEpochMs IS NOT NULL
        ORDER BY ws.finishedAtEpochMs DESC, ws.id DESC, ss.exerciseOrderIndex ASC, ss.setNumber ASC, ss.id ASC
        """
    )
    suspend fun getCompletedExerciseHistory(
        exerciseId: Long,
        trackingType: ExerciseTrackingType
    ): List<ExerciseHistoryRow>

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: Long): Flow<WorkoutSessionEntity?>

    @Query("SELECT * FROM session_sets WHERE sessionId = :sessionId ORDER BY exerciseOrderIndex ASC, setNumber ASC, id ASC")
    fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>>

    @Query("SELECT * FROM session_sets WHERE sessionId = :sessionId ORDER BY exerciseOrderIndex ASC, setNumber ASC, id ASC")
    suspend fun getSetsForSession(sessionId: Long): List<SessionSetEntity>

    @Query(
        """
        SELECT ss.*
        FROM session_sets ss
        INNER JOIN workout_sessions ws ON ss.sessionId = ws.id
        WHERE ss.exerciseId = :exerciseId
          AND ss.completed = 1
          AND ss.setType = 'WORKING'
          AND ss.trackingTypeSnapshot = :trackingType
          AND ws.finishedAtEpochMs IS NOT NULL
          AND ws.id = (
              SELECT ws2.id
              FROM workout_sessions ws2
              INNER JOIN session_sets ss2 ON ss2.sessionId = ws2.id
              WHERE ss2.exerciseId = :exerciseId
                AND ss2.completed = 1
                AND ss2.setType = 'WORKING'
                AND ss2.trackingTypeSnapshot = :trackingType
                AND ws2.finishedAtEpochMs IS NOT NULL
              ORDER BY ws2.finishedAtEpochMs DESC, ws2.id DESC
              LIMIT 1
          )
          AND ss.exerciseOrderIndex = (
              SELECT MIN(ss3.exerciseOrderIndex)
              FROM session_sets ss3
              WHERE ss3.sessionId = ws.id
                AND ss3.exerciseId = :exerciseId
                AND ss3.completed = 1
                AND ss3.setType = 'WORKING'
                AND ss3.trackingTypeSnapshot = :trackingType
          )
        ORDER BY ss.setNumber ASC, ss.id ASC
        """
    )
    suspend fun getLatestCompletedSetsForExercise(
        exerciseId: Long,
        trackingType: ExerciseTrackingType
    ): List<SessionSetEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Transaction
    suspend fun insertSessionWithSets(
        session: WorkoutSessionEntity,
        sets: List<SessionSetEntity>
    ): Long {
        val sessionId = insertSession(session)
        if (sets.isNotEmpty()) {
            insertSets(sets.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Query("UPDATE workout_sessions SET readiness = :readiness WHERE id = :sessionId")
    suspend fun updateSessionReadiness(
        sessionId: Long,
        readiness: com.gymslut.app.data.local.entity.SessionReadiness?
    )

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSets(sets: List<SessionSetEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSet(set: SessionSetEntity): Long

    @Update
    suspend fun updateSet(set: SessionSetEntity)

    @Query("UPDATE session_sets SET weightKg = :weightKg WHERE id = :setId")
    suspend fun updateSetWeight(setId: Long, weightKg: Double)

    @Query("UPDATE session_sets SET reps = :reps WHERE id = :setId")
    suspend fun updateSetReps(setId: Long, reps: Int)

    @Query("UPDATE session_sets SET durationSeconds = :durationSeconds WHERE id = :setId")
    suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?)

    @Query("UPDATE session_sets SET distanceKm = :distanceKm WHERE id = :setId")
    suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?)

    @Query("UPDATE session_sets SET completed = :completed, completedAtEpochMs = :completedAtEpochMs WHERE id = :setId")
    suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?)

    @Query("UPDATE session_sets SET rir = :rir WHERE id = :setId")
    suspend fun updateSetRir(setId: Long, rir: Int?)

    @Query("UPDATE session_sets SET setType = :setType WHERE id = :setId")
    suspend fun updateSetType(
        setId: Long,
        setType: com.gymslut.app.data.local.entity.SessionSetType
    )

    @Query("UPDATE session_sets SET hasDiscomfort = :hasDiscomfort WHERE sessionId = :sessionId AND exerciseOrderIndex = :exerciseOrderIndex")
    suspend fun updateExerciseGroupDiscomfort(
        sessionId: Long,
        exerciseOrderIndex: Int,
        hasDiscomfort: Boolean
    )

    @Query("SELECT * FROM session_sets WHERE id = :setId")
    suspend fun getSetById(setId: Long): SessionSetEntity?

    @Update
    suspend fun updateSets(sets: List<SessionSetEntity>)

    @Query("DELETE FROM session_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM session_sets WHERE sessionId = :sessionId AND exerciseOrderIndex = :exerciseOrderIndex")
    suspend fun deleteSetsForExerciseGroup(sessionId: Long, exerciseOrderIndex: Int)

    @Query(
        """
        SELECT e.id AS exerciseId,
               e.name AS exerciseName,
               eq.name AS equipmentName,
               e.trackingType AS trackingType
        FROM exercises e
        INNER JOIN equipment eq ON e.equipmentId = eq.id
        WHERE e.id = :exerciseId
        LIMIT 1
        """
    )
    suspend fun getExerciseSnapshotInfo(exerciseId: Long): ExerciseSnapshotInfo?

    @Transaction
    suspend fun deleteSetAndRenumber(setId: Long) {
        val target = getSetById(setId) ?: return
        val groupSets = getSetsForSession(target.sessionId)
            .filter { it.exerciseOrderIndex == target.exerciseOrderIndex }
        if (groupSets.size <= 1) return
        deleteSetById(setId)
        val remaining = groupSets.filterNot { it.id == setId }
        val renumbered = remaining.mapIndexedNotNull { index, set ->
            val expectedNumber = index + 1
            if (set.setNumber == expectedNumber) null else set.copy(setNumber = expectedNumber)
        }
        if (renumbered.isNotEmpty()) {
            updateSets(renumbered)
        }
    }
}
