package com.gymslut.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.academy.AcademyCardGenerator
import com.gymslut.app.core.academy.AcademySyncPlan
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Scheduler
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.Converters
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.RoomDatabaseTransactionRunner
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.RoomAcademyRepository
import com.gymslut.app.data.repository.RoomCatalogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademyRepositoryTest {

    private lateinit var db: GymSlutDatabase
    private lateinit var timeProvider: MutableTimeProvider
    private lateinit var prefsRepo: FakeAcademyPreferencesRepository
    private lateinit var repo: RoomAcademyRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        timeProvider = MutableTimeProvider(1_700_000_000_000L)
        prefsRepo = FakeAcademyPreferencesRepository()
        repo = RoomAcademyRepository(
            academyDao = db.academyDao(),
            transactionRunner = RoomDatabaseTransactionRunner(db),
            scheduler = Fsrs6Scheduler(),
            currentTimeProvider = timeProvider,
            preferencesRepository = prefsRepo
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun upsertAndQueries_handleStableKeyIdempotencyAndArchiving() = runTest {
        val now = timeProvider.nowEpochMs()
        val inserted = repo.upsertCardByStableKey(
            AcademyCardEntity(
                stableKey = "  equipment:1:identify  ",
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = 1L,
                category = AcademyCardCategory.EQUIPMENT,
                dueEpochMs = now,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
        assertTrue(inserted.id > 0L)
        assertEquals("equipment:1:identify", inserted.stableKey)

        // Second upsert with same stableKey returns existing card without creating duplicate
        val duplicate = repo.upsertCardByStableKey(
            inserted.copy(id = 0L, dueEpochMs = now + 999L)
        )
        assertEquals(inserted.id, duplicate.id)
        assertEquals(now, duplicate.dueEpochMs)
        assertEquals(inserted, repo.getCardById(inserted.id))
        assertEquals(inserted, repo.getCardByStableKey("equipment:1:identify"))
        assertEquals(1, repo.observeActiveCards().first().size)
        assertEquals(1, repo.getNewCards(limit = 5).size)
        assertEquals(0, repo.getNewCards(limit = 0).size)

        // Archive card -> excluded from active & new queries
        timeProvider.epochMs = now + 5_000L
        val archived = repo.setCardStatus(inserted.id, AcademyCardStatus.ARCHIVED)
        assertNotNull(archived)
        assertEquals(AcademyCardStatus.ARCHIVED, archived!!.status)
        assertEquals(now + 5_000L, archived.updatedAtEpochMs)
        assertTrue(repo.observeActiveCards().first().isEmpty())
        assertTrue(repo.getNewCards(limit = 5).isEmpty())
        assertNull(repo.setCardStatus(999L, AcademyCardStatus.ARCHIVED))

        try {
            repo.upsertCardByStableKey(inserted.copy(stableKey = "   "))
            fail("stableKey vazia deve ser rejeitada")
        } catch (_: IllegalArgumentException) {
        }
        try {
            repo.getNewCards(-1)
            fail("limit negativo deve ser rejeitado")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun recordReview_isTransactionalAndIdempotentByRequestKey() = runTest {
        val t0 = timeProvider.nowEpochMs()
        val card = repo.upsertCardByStableKey(
            AcademyCardEntity(
                stableKey = "exercise:10:muscle",
                sourceType = AcademyCardSourceType.EXERCISE,
                sourceId = 10L,
                category = AcademyCardCategory.EXERCISE,
                dueEpochMs = t0,
                createdAtEpochMs = t0,
                updatedAtEpochMs = t0
            )
        )

        val predictions = repo.predictIntervals(card.id)
        assertEquals(AcademyRating.entries.toSet(), predictions.keys)
        // predictIntervals must not mutate card or insert review logs
        assertEquals(AcademyCardState.NEW, repo.getCardById(card.id)!!.state)
        assertTrue(repo.getReviewLogsForCard(card.id).isEmpty())

        // First submission (EASY -> graduates to REVIEW)
        val first = repo.recordReview(
            cardId = card.id,
            rating = AcademyRating.EASY,
            requestKey = "rev-key-1"
        )
        assertFalse(first.wasDuplicate)
        assertEquals(AcademyCardState.REVIEW, first.card.state)
        assertEquals(1, first.card.reps)
        assertEquals(predictions.getValue(AcademyRating.EASY).nextDueEpochMs, first.card.dueEpochMs)
        assertEquals(1, repo.getReviewLogsForCard(card.id).size)

        // Duplicate submission (double tap) with same requestKey -> idempotent no-op
        val duplicate = repo.recordReview(
            cardId = card.id,
            rating = AcademyRating.AGAIN,
            requestKey = "  rev-key-1  ",
            reviewedAtEpochMs = t0 + 60_000L
        )
        assertTrue(duplicate.wasDuplicate)
        assertEquals(first.reviewLog.id, duplicate.reviewLog.id)
        assertEquals(1, duplicate.card.reps)
        assertEquals(first.card.dueEpochMs, duplicate.card.dueEpochMs)
        assertEquals(1, repo.getReviewLogsForCard(card.id).size)

        // Card is not due immediately, becomes due once clock reaches dueEpochMs
        assertTrue(repo.getDueCards(nowEpochMs = t0 + 1_000L).isEmpty())
        timeProvider.epochMs = first.card.dueEpochMs
        assertEquals(listOf(first.card.id), repo.getDueCards().map { it.id })

        // Second distinct review uses desiredRetention from PreferencesRepository
        prefsRepo.academyFlow.value = AcademyPreferences(desiredRetention = 0.85)
        val second = repo.recordReview(
            cardId = card.id,
            rating = AcademyRating.GOOD,
            requestKey = "rev-key-2"
        )
        assertFalse(second.wasDuplicate)
        assertEquals(0.85, second.reviewLog.desiredRetention, 1e-6)
        assertEquals(2, second.card.reps)
        assertEquals(2, repo.getReviewLogsForCard(card.id).size)
        assertEquals(2, repo.countReviewsBetween(t0, first.card.dueEpochMs + 1L))
        assertEquals(1, repo.countReviewsBetween(t0, t0 + 1L))
    }

    @Test
    fun recordReview_rejectsBlankKeyOrMissingCard() = runTest {
        try {
            repo.recordReview(1L, AcademyRating.GOOD, "   ")
            fail("requestKey vazia deve ser rejeitada")
        } catch (_: IllegalArgumentException) {
        }
        try {
            repo.recordReview(999L, AcademyRating.GOOD, "valid-key")
            fail("cardId inexistente deve ser rejeitado")
        } catch (_: IllegalArgumentException) {
        }
        try {
            repo.predictIntervals(999L)
            fail("predictIntervals para cardId inexistente deve falhar")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun catalogDeletionPreservesAcademyCardAndCardDeletionCascadesReviewLogs() = runTest {
        val equipmentId = db.equipmentDao().insert(
            EquipmentEntity(name = "Polia Alta", category = EquipmentCategory.CABLE)
        )
        val t0 = timeProvider.nowEpochMs()
        val card = repo.upsertCardByStableKey(
            AcademyCardEntity(
                stableKey = "equipment:$equipmentId:name",
                sourceType = AcademyCardSourceType.EQUIPMENT,
                sourceId = equipmentId,
                category = AcademyCardCategory.EQUIPMENT,
                dueEpochMs = t0,
                createdAtEpochMs = t0,
                updatedAtEpochMs = t0
            )
        )
        repo.recordReview(card.id, AcademyRating.GOOD, "req-cascade-check")

        // Removing catalog equipment must NOT delete academy card or its review history
        db.equipmentDao().delete(db.equipmentDao().getById(equipmentId)!!)
        assertNotNull(repo.getCardById(card.id))
        assertEquals(1, repo.getReviewLogsForCard(card.id).size)

        // Deleting academy card directly cascades to academy_review_logs
        db.openHelper.writableDatabase.execSQL("DELETE FROM academy_cards WHERE id = ${card.id}")
        assertNull(repo.getCardById(card.id))
        assertTrue(repo.getReviewLogsForCard(card.id).isEmpty())
    }

    @Test
    fun catalogSynchronizer_syncsIdempotentlyPreservesProgressOnRenameAndArchivesDeletedItems() = runTest {
        val catalogRepo = RoomCatalogRepository(db.equipmentDao(), db.exerciseDao())
        val synchronizer = AcademyCatalogSynchronizer(
            catalogRepository = catalogRepo,
            academyRepository = repo,
            currentTimeProvider = timeProvider
        )

        val eqId = catalogRepo.createEquipment("Polia Alta", EquipmentCategory.CABLE, "Ajuste a altura")
        val exId = catalogRepo.createExercise(
            name = "Puxada Frontal",
            primaryMuscle = MuscleGroup.BACK,
            secondaryMuscle = MuscleGroup.BICEPS,
            equipmentId = eqId
        )

        val expectedInitialCount = 3 +
            AcademyAnatomySeedData.defaultEntries.size +
            AcademyTerminologySeedData.defaultTerms.size
        val firstSync = synchronizer.syncCatalogCards()
        // 1 equipment + 1 exercise + 1 muscle_group + curated anatomy & terminology cards
        assertEquals(expectedInitialCount, firstSync.insertedCount)
        assertEquals(0, firstSync.archivedCount)
        assertEquals(0, firstSync.reactivatedCount)
        assertEquals(expectedInitialCount, repo.getAllCards().size)

        // Second sync is a complete no-op
        val secondSync = synchronizer.syncCatalogCards()
        assertEquals(0, secondSync.insertedCount)
        assertEquals(0, secondSync.archivedCount)
        assertEquals(0, secondSync.reactivatedCount)

        // Review the exercise card once (NEW -> LEARNING/REVIEW)
        val exerciseCardKey = AcademyCardGenerator.buildStableKey(
            AcademyCardSourceType.EXERCISE,
            exId,
            AcademyCardCategory.EXERCISE
        )
        val exerciseCard = repo.getCardByStableKey(exerciseCardKey)!!
        val reviewRes = repo.recordReview(exerciseCard.id, AcademyRating.GOOD, "sync-rev-1")
        assertEquals(1, repo.observeAllReviewLogs().first().size)
        assertEquals(
            1,
            repo.countNewCardReviewsBetween(
                timeProvider.nowEpochMs() - 1_000L,
                timeProvider.nowEpochMs() + 1_000L
            )
        )

        // Rename exercise -> sync must NOT duplicate nor reset FSRS progress
        catalogRepo.updateExercise(
            id = exId,
            name = "Puxada Frontal Aberta",
            primaryMuscle = MuscleGroup.BACK,
            secondaryMuscle = MuscleGroup.BICEPS,
            equipmentId = eqId
        )
        val renameSync = synchronizer.syncCatalogCards()
        assertEquals(0, renameSync.insertedCount)
        assertEquals(0, renameSync.archivedCount)
        val afterRename = repo.getCardById(exerciseCard.id)!!
        assertEquals(1, afterRename.reps)
        assertEquals(reviewRes.card.dueEpochMs, afterRename.dueEpochMs)

        // Delete exercise -> sync archives both EXERCISE and MUSCLE_GROUP cards while preserving review logs
        catalogRepo.deleteExercise(exId)
        val deleteSync = synchronizer.syncCatalogCards()
        assertEquals(2, deleteSync.archivedCount)
        assertEquals(AcademyCardStatus.ARCHIVED, repo.getCardById(exerciseCard.id)!!.status)
        assertEquals(1, repo.getReviewLogsForCard(exerciseCard.id).size)
        assertEquals(expectedInitialCount - 2, repo.observeActiveCards().first().size)

        // Reactivate via applySyncPlan directly
        val reactivate = repo.applySyncPlan(
            AcademySyncPlan(cardIdsToReactivate = listOf(exerciseCard.id))
        )
        assertEquals(1, reactivate.reactivatedCount)
        assertEquals(AcademyCardStatus.ACTIVE, repo.getCardById(exerciseCard.id)!!.status)

        // Empty applySyncPlan is a no-op
        val empty = repo.applySyncPlan(AcademySyncPlan())
        assertEquals(0, empty.insertedCount)
    }

    @Test
    fun academyConverters_roundTripAndFallbackSafely() {
        val converters = Converters()
        AcademyCardSourceType.entries.forEach { value ->
            assertEquals(value, converters.toAcademyCardSourceType(converters.fromAcademyCardSourceType(value)))
        }
        assertEquals(AcademyCardSourceType.TERMINOLOGY, converters.toAcademyCardSourceType("UNKNOWN"))
        assertEquals(AcademyCardSourceType.TERMINOLOGY, converters.toAcademyCardSourceType(null))

        AcademyCardCategory.entries.forEach { value ->
            assertEquals(value, converters.toAcademyCardCategory(converters.fromAcademyCardCategory(value)))
        }
        assertEquals(AcademyCardCategory.TERMINOLOGY, converters.toAcademyCardCategory("UNKNOWN"))
        assertEquals(AcademyCardCategory.TERMINOLOGY, converters.toAcademyCardCategory(null))

        AcademyCardStatus.entries.forEach { value ->
            assertEquals(value, converters.toAcademyCardStatus(converters.fromAcademyCardStatus(value)))
        }
        assertEquals(AcademyCardStatus.ACTIVE, converters.toAcademyCardStatus("UNKNOWN"))
        assertEquals(AcademyCardStatus.ACTIVE, converters.toAcademyCardStatus(null))

        AcademyCardState.entries.forEach { value ->
            assertEquals(value, converters.toAcademyCardState(converters.fromAcademyCardState(value)))
        }
        assertEquals(AcademyCardState.NEW, converters.toAcademyCardState("UNKNOWN"))
        assertEquals(AcademyCardState.NEW, converters.toAcademyCardState(null))

        AcademyRating.entries.forEach { value ->
            assertEquals(value, converters.toAcademyRating(converters.fromAcademyRating(value)))
        }
        assertEquals(AcademyRating.GOOD, converters.toAcademyRating("UNKNOWN"))
        assertEquals(AcademyRating.GOOD, converters.toAcademyRating(null))
    }

    private class MutableTimeProvider(var epochMs: Long) : CurrentTimeProvider {
        override fun nowInstant(): Instant = Instant.ofEpochMilli(epochMs)
    }

    private class FakeAcademyPreferencesRepository : PreferencesRepository {
        val academyFlow = MutableStateFlow(AcademyPreferences())
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
        override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
        override val academyPreferences: Flow<AcademyPreferences> = academyFlow
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
    }
}
