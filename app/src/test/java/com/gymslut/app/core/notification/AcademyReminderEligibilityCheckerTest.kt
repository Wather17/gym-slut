package com.gymslut.app.core.notification

import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyCardSourceType
import com.gymslut.app.data.local.entity.AcademyCardStatus
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.AcademyReviewResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class AcademyReminderEligibilityCheckerTest {

    private val fixedNow = Instant.parse("2026-12-19T20:00:00Z")
    private val targetDate = LocalDate.of(2026, 12, 19)

    @Test
    fun domainKeyMatchesAcademyReviewId() {
        val checker = AcademyReminderEligibilityChecker(
            academyRepository = FakeAcademyRepository(),
            preferencesRepository = FakePreferencesRepository(),
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = fixedNow
            }
        )
        assertEquals(ReminderManager.ACADEMY_REVIEW_ID, checker.domainKey)
    }

    @Test
    fun disabledReminderReturnsFalseEvenWithDueAndNewCards() = runBlocking {
        val repo = FakeAcademyRepository(
            dueCards = listOf(sampleCard(id = 1L, state = AcademyCardState.REVIEW, dueEpochMs = fixedNow.toEpochMilli() - 1_000L)),
            newCards = listOf(sampleCard(id = 2L, state = AcademyCardState.NEW, dueEpochMs = fixedNow.toEpochMilli()))
        )
        val checker = createChecker(academyRepository = repo)
        val disabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            enabled = false
        )

        assertFalse(checker.isEligibleToNotify(disabledReminder, targetDate))
    }

    @Test
    fun emptyQueueReturnsFalse() = runBlocking {
        val checker = createChecker(academyRepository = FakeAcademyRepository())
        val enabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            enabled = true
        )

        assertFalse(checker.isEligibleToNotify(enabledReminder, targetDate))
    }

    @Test
    fun dueCardsReturnTrueEvenWhenDailyNewQuotaIsExhausted() = runBlocking {
        val repo = FakeAcademyRepository(
            dueCards = listOf(sampleCard(id = 1L, state = AcademyCardState.REVIEW, dueEpochMs = fixedNow.toEpochMilli() - 60_000L)),
            newCards = emptyList(),
            newReviewedTodayCount = 5
        )
        val prefs = FakePreferencesRepository(AcademyPreferences(dailyNewLimit = 5))
        val checker = createChecker(academyRepository = repo, preferencesRepository = prefs)
        val enabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            enabled = true
        )

        assertTrue(checker.isEligibleToNotify(enabledReminder, targetDate))
        assertEquals(fixedNow.toEpochMilli(), repo.lastDueQueryEpochMs)
    }

    @Test
    fun availableNewCardsWithinDailyQuotaReturnTrueAndQueryLocalDayBounds() = runBlocking {
        val repo = FakeAcademyRepository(
            dueCards = emptyList(),
            newCards = listOf(sampleCard(id = 10L, state = AcademyCardState.NEW, dueEpochMs = fixedNow.toEpochMilli())),
            newReviewedTodayCount = 2
        )
        val prefs = FakePreferencesRepository(AcademyPreferences(dailyNewLimit = 5))
        val checker = createChecker(academyRepository = repo, preferencesRepository = prefs)
        val enabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            enabled = true
        )

        assertTrue(checker.isEligibleToNotify(enabledReminder, targetDate))
        val expectedStart = targetDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val expectedEnd = targetDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(expectedStart to expectedEnd, repo.lastNewReviewsRange)
    }

    @Test
    fun newCardsReturnFalseWhenDailyNewQuotaExhaustedAndNoDueCards() = runBlocking {
        val repo = FakeAcademyRepository(
            dueCards = emptyList(),
            newCards = listOf(sampleCard(id = 10L, state = AcademyCardState.NEW, dueEpochMs = fixedNow.toEpochMilli())),
            newReviewedTodayCount = 5
        )
        val prefs = FakePreferencesRepository(AcademyPreferences(dailyNewLimit = 5))
        val checker = createChecker(academyRepository = repo, preferencesRepository = prefs)
        val enabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            enabled = true
        )

        assertFalse(checker.isEligibleToNotify(enabledReminder, targetDate))
    }

    @Test
    fun newCardsReturnFalseWhenDailyNewLimitIsZeroAndNoDueCards() = runBlocking {
        val repo = FakeAcademyRepository(
            dueCards = emptyList(),
            newCards = listOf(sampleCard(id = 10L, state = AcademyCardState.NEW, dueEpochMs = fixedNow.toEpochMilli()))
        )
        val prefs = FakePreferencesRepository(AcademyPreferences(dailyNewLimit = 0))
        val checker = createChecker(academyRepository = repo, preferencesRepository = prefs)
        val enabledReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = targetDate,
            localTime = LocalTime.of(20, 0),
            enabled = true
        )

        assertFalse(checker.isEligibleToNotify(enabledReminder, targetDate))
    }

    private fun createChecker(
        academyRepository: AcademyRepository = FakeAcademyRepository(),
        preferencesRepository: PreferencesRepository = FakePreferencesRepository()
    ): AcademyReminderEligibilityChecker = AcademyReminderEligibilityChecker(
        academyRepository = academyRepository,
        preferencesRepository = preferencesRepository,
        currentTimeProvider = object : CurrentTimeProvider {
            override fun nowInstant(): Instant = fixedNow
        },
        zoneIdProvider = { ZoneOffset.UTC }
    )

    private fun sampleCard(
        id: Long,
        state: AcademyCardState,
        dueEpochMs: Long
    ) = AcademyCardEntity(
        id = id,
        stableKey = "equipment:$id:equipment",
        sourceType = AcademyCardSourceType.EQUIPMENT,
        sourceId = id,
        category = AcademyCardCategory.EQUIPMENT,
        status = AcademyCardStatus.ACTIVE,
        state = state,
        dueEpochMs = dueEpochMs,
        createdAtEpochMs = 1_000L,
        updatedAtEpochMs = 1_000L
    )

    private class FakeAcademyRepository(
        private val dueCards: List<AcademyCardEntity> = emptyList(),
        private val newCards: List<AcademyCardEntity> = emptyList(),
        private val newReviewedTodayCount: Int = 0
    ) : AcademyRepository {
        var lastDueQueryEpochMs: Long? = null
        var lastNewReviewsRange: Pair<Long, Long>? = null

        override fun observeActiveCards(): Flow<List<AcademyCardEntity>> = emptyFlow()
        override suspend fun getCardById(cardId: Long): AcademyCardEntity? = null
        override suspend fun getCardByStableKey(stableKey: String): AcademyCardEntity? = null
        override suspend fun upsertCardByStableKey(card: AcademyCardEntity): AcademyCardEntity = card
        override suspend fun setCardStatus(cardId: Long, status: AcademyCardStatus): AcademyCardEntity? = null
        override suspend fun getDueCards(nowEpochMs: Long?): List<AcademyCardEntity> {
            lastDueQueryEpochMs = nowEpochMs
            return dueCards
        }
        override suspend fun getNewCards(limit: Int): List<AcademyCardEntity> = newCards.take(limit)
        override suspend fun getReviewLogsForCard(cardId: Long): List<AcademyReviewLogEntity> = emptyList()
        override suspend fun countReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int = 0
        override suspend fun countNewCardReviewsBetween(startEpochMs: Long, endEpochMs: Long): Int {
            lastNewReviewsRange = startEpochMs to endEpochMs
            return newReviewedTodayCount
        }
        override suspend fun predictIntervals(
            cardId: Long,
            atEpochMs: Long?,
            desiredRetention: Double?
        ): Map<AcademyRating, FsrsIntervalPrediction> = emptyMap()
        override suspend fun recordReview(
            cardId: Long,
            rating: AcademyRating,
            requestKey: String,
            reviewedAtEpochMs: Long?,
            desiredRetention: Double?
        ): AcademyReviewResult = error("unused")
    }

    private class FakePreferencesRepository(
        initialAcademy: AcademyPreferences = AcademyPreferences()
    ) : PreferencesRepository {
        private val academyFlow = MutableStateFlow(initialAcademy)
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
