package com.gymslut.app.feature.academy

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.AcademyFallbackPromptBuilder
import com.gymslut.app.core.academy.AcademyIntervalFormatter
import com.gymslut.app.core.academy.AcademyQueueBuilder
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.media.AssetFeedbackUrlBuilder
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.AcademyAccessoryGuide
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomyEntry
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologyEntry
import com.gymslut.app.data.local.AcademyTerminologySeedData
import com.gymslut.app.data.local.entity.AcademyCardCategory
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

sealed interface AcademyCardRawSource {
    data class Equipment(
        val equipment: EquipmentEntity,
        val linkedExercises: List<ExerciseWithEquipment>
    ) : AcademyCardRawSource

    data class Exercise(
        val item: ExerciseWithEquipment
    ) : AcademyCardRawSource

    data class MuscleGroup(
        val item: ExerciseWithEquipment
    ) : AcademyCardRawSource

    data class Accessory(
        val equipment: EquipmentEntity,
        val guide: AcademyAccessoryGuide,
        val linkedExercises: List<ExerciseWithEquipment>
    ) : AcademyCardRawSource

    data class Anatomy(
        val entry: AcademyAnatomyEntry,
        val catalogExercisesForMuscle: List<ExerciseWithEquipment>
    ) : AcademyCardRawSource

    data class Terminology(
        val entry: AcademyTerminologyEntry
    ) : AcademyCardRawSource
}

data class AcademyRatingOptionUi(
    val rating: AcademyRating,
    val labelPtBr: String,
    val predictedIntervalLabel: String,
    val predictedDurationMs: Long? = null
)

data class AcademyStudyCardUi(
    val cardId: Long,
    val stableKey: String,
    val state: AcademyCardState,
    val requestKey: String,
    val content: AcademyCardContent,
    val ratingOptions: List<AcademyRatingOptionUi>,
    val defaultImageKey: String? = null,
    val rawSource: AcademyCardRawSource? = null
)

data class AcademyStudyUiState(
    val isLoading: Boolean = true,
    val currentCard: AcademyStudyCardUi? = null,
    val isAnswerRevealed: Boolean = false,
    val isSubmitting: Boolean = false,
    val remainingDueCount: Int = 0,
    val remainingNewCount: Int = 0,
    val reviewedInSessionCount: Int = 0,
    val isSessionCompleted: Boolean = false,
    val nextUpcomingIntervalLabel: String? = null,
    val nextUpcomingDurationMs: Long? = null,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null
) {
    val totalRemainingCount: Int
        get() = remainingDueCount + remainingNewCount
}

@HiltViewModel
class AcademyStudyViewModel internal constructor(
    private val savedStateHandle: SavedStateHandle,
    private val academyRepository: AcademyRepository,
    private val catalogRepository: CatalogRepository,
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val synchronizer: AcademyCatalogSynchronizer,
    private val mediaStorage: CatalogMediaStorage,
    private val currentTimeProvider: CurrentTimeProvider,
    private val currentDateProvider: CurrentDateProvider,
    private val zoneId: ZoneId,
    private val requestKeyFactory: (Long) -> String,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        academyRepository: AcademyRepository,
        catalogRepository: CatalogRepository,
        planRepository: PlanRepository,
        sessionRepository: SessionRepository,
        preferencesRepository: PreferencesRepository,
        synchronizer: AcademyCatalogSynchronizer,
        mediaStorage: CatalogMediaStorage,
        currentTimeProvider: CurrentTimeProvider,
        currentDateProvider: CurrentDateProvider,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
    ) : this(
        savedStateHandle = savedStateHandle,
        academyRepository = academyRepository,
        catalogRepository = catalogRepository,
        planRepository = planRepository,
        sessionRepository = sessionRepository,
        preferencesRepository = preferencesRepository,
        synchronizer = synchronizer,
        mediaStorage = mediaStorage,
        currentTimeProvider = currentTimeProvider,
        currentDateProvider = currentDateProvider,
        zoneId = ZoneId.systemDefault(),
        requestKeyFactory = { cardId -> "academy:$cardId:${UUID.randomUUID()}" },
        usageTelemetry = usageTelemetry
    )

    private val _uiState = MutableStateFlow(
        AcademyStudyUiState(
            isLoading = true,
            reviewedInSessionCount = savedStateHandle.get<Int>(KEY_REVIEWED_IN_SESSION) ?: 0
        )
    )
    val uiState: StateFlow<AcademyStudyUiState> = _uiState.asStateFlow()

    private var submitLock = false

    init {
        loadQueue(syncCatalog = true)
    }

    fun revealAnswer() {
        val current = _uiState.value
        if (current.currentCard == null || current.isSubmitting || current.isAnswerRevealed) return
        savedStateHandle[KEY_IS_ANSWER_REVEALED] = true
        _uiState.update { it.copy(isAnswerRevealed = true) }
    }

    fun submitRating(rating: AcademyRating) {
        if (submitLock) return
        val snapshot = _uiState.value
        val activeCard = snapshot.currentCard ?: return
        if (!snapshot.isAnswerRevealed) return

        submitLock = true
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val result = academyRepository.recordReview(
                    cardId = activeCard.cardId,
                    rating = rating,
                    requestKey = activeCard.requestKey,
                    reviewedAtEpochMs = currentTimeProvider.nowEpochMs()
                )
                if (!result.wasDuplicate) {
                    usageTelemetry.record(UsageEventType.ACADEMY_REVIEW_SUBMITTED)
                }
                val nextReviewedCount = if (result.wasDuplicate) {
                    snapshot.reviewedInSessionCount
                } else {
                    snapshot.reviewedInSessionCount + 1
                }
                savedStateHandle[KEY_REVIEWED_IN_SESSION] = nextReviewedCount
                clearPresentationState()
                loadQueueInternal(syncCatalog = false, reviewedCountOverride = nextReviewedCount)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = msg ?: "Não foi possível registrar a revisão. Tente novamente.", // i18n-ignore: JVM test fallback when appContext is null
                        errorMessageRes = if (msg == null) R.string.academy_study_error_record_review else null
                    )
                }
            } finally {
                submitLock = false
            }
        }
    }

    fun reloadQueue() {
        if (submitLock) return
        loadQueue(syncCatalog = true)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, errorMessageRes = null) }
    }

    private fun loadQueue(syncCatalog: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = it.currentCard == null,
                    errorMessage = null,
                    errorMessageRes = null
                )
            }
            try {
                loadQueueInternal(syncCatalog = syncCatalog)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSubmitting = false,
                        errorMessage = msg ?: "Não foi possível carregar a fila de estudos.", // i18n-ignore: JVM test fallback when appContext is null
                        errorMessageRes = if (msg == null) R.string.academy_study_error_load_queue else null
                    )
                }
            }
        }
    }

    private suspend fun loadQueueInternal(
        syncCatalog: Boolean,
        reviewedCountOverride: Int? = null
    ) {
        if (syncCatalog) {
            synchronizer.syncCatalogCards()
        }

        val nowEpochMs = currentTimeProvider.nowEpochMs()
        val todayDayOfWeek = currentDateProvider.today().dayOfWeek.value
        val reviewedInSession = reviewedCountOverride
            ?: savedStateHandle.get<Int>(KEY_REVIEWED_IN_SESSION)
            ?: _uiState.value.reviewedInSessionCount

        val activeCards = academyRepository.observeActiveCards().first()
        val reviewLogs = academyRepository.observeAllReviewLogs().first()
        val equipment = catalogRepository.observeEquipment().first()
        val exercises = catalogRepository.observeExercisesWithEquipment().first()
        val prefs = preferencesRepository.academyPreferences.first()
        val planSnapshot = observeActivePlanScheduleSnapshot(planRepository).first()
        val historySets = sessionRepository.observeCompletedSessionsWithSets()
            .first()
            .flatMap(SessionWithSets::sets)

        val equipmentById = equipment.associateBy { it.id }
        val exercisesById = exercises.associateBy { it.exercise.id }
        val exercisesByEquipmentId = exercises.groupBy { it.exercise.equipmentId }

        val (dayStart, dayEnd) = AcademyQueueBuilder.localCivilDayBounds(nowEpochMs, zoneId)
        val newReviewedToday = reviewLogs.count { log ->
            log.previousState == AcademyCardState.NEW &&
                log.reviewedAtEpochMs >= dayStart &&
                log.reviewedAtEpochMs < dayEnd
        }

        val nextWorkout = planSnapshot.resolveNextWorkout(todayDayOfWeek, exercisesById)
        val queue = AcademyQueueBuilder.buildDailyQueue(
            cards = activeCards,
            nowEpochMs = nowEpochMs,
            dailyNewLimit = prefs.dailyNewLimit,
            newReviewedToday = newReviewedToday,
            equipmentById = equipmentById,
            exercisesById = exercisesById,
            nextWorkout = nextWorkout,
            historySessionSets = historySets
        )

        val savedCardId = savedStateHandle.get<Long>(KEY_CURRENT_CARD_ID)
        val savedRequestKey = savedStateHandle.get<String>(KEY_CURRENT_REQUEST_KEY)
        val savedRevealed = savedStateHandle.get<Boolean>(KEY_IS_ANSWER_REVEALED) ?: false

        val nextEntity = savedCardId?.let { id ->
            queue.orderedCards.firstOrNull { it.id == id }
        } ?: queue.orderedCards.firstOrNull()

        if (nextEntity == null) {
            clearPresentationState()
            val upcomingDurationMs = queue.nextUpcomingDueEpochMs?.let { nextDue ->
                (nextDue - nowEpochMs).coerceAtLeast(0L)
            }
            val upcomingLabel = upcomingDurationMs?.let { remainingMs ->
                "Próxima revisão em ${AcademyIntervalFormatter.formatDurationMillis(remainingMs)}" // i18n-ignore: JVM test fallback when appContext is null
            }
            _uiState.value = AcademyStudyUiState(
                isLoading = false,
                currentCard = null,
                isAnswerRevealed = false,
                isSubmitting = false,
                remainingDueCount = 0,
                remainingNewCount = 0,
                reviewedInSessionCount = reviewedInSession,
                isSessionCompleted = true,
                nextUpcomingIntervalLabel = upcomingLabel,
                nextUpcomingDurationMs = upcomingDurationMs,
                errorMessage = null,
                errorMessageRes = null
            )
            return
        }

        val content = withContext(ioDispatcher) {
            AcademyFallbackPromptBuilder.buildCardContent(
                card = nextEntity,
                equipmentById = equipmentById,
                exercisesById = exercisesById,
                exercisesByEquipmentId = exercisesByEquipmentId,
                fileResolver = mediaStorage::resolveFile
            )
        }

        if (content == null) {
            clearPresentationState()
            _uiState.value = AcademyStudyUiState(
                isLoading = false,
                currentCard = null,
                isAnswerRevealed = false,
                isSubmitting = false,
                remainingDueCount = 0,
                remainingNewCount = 0,
                reviewedInSessionCount = reviewedInSession,
                isSessionCompleted = true,
                errorMessage = null,
                errorMessageRes = null
            )
            return
        }

        val rawSource = resolveCardRawSource(
            card = nextEntity,
            equipmentById = equipmentById,
            exercisesById = exercisesById,
            exercisesByEquipmentId = exercisesByEquipmentId
        )

        val isResumingSameCard = savedCardId == nextEntity.id && !savedRequestKey.isNullOrBlank()
        val requestKey = if (isResumingSameCard) {
            savedRequestKey!!
        } else {
            requestKeyFactory(nextEntity.id)
        }
        val isRevealed = if (isResumingSameCard) savedRevealed else false

        savedStateHandle[KEY_CURRENT_CARD_ID] = nextEntity.id
        savedStateHandle[KEY_CURRENT_REQUEST_KEY] = requestKey
        savedStateHandle[KEY_IS_ANSWER_REVEALED] = isRevealed

        val predictions = academyRepository.predictIntervals(
            cardId = nextEntity.id,
            atEpochMs = nowEpochMs,
            desiredRetention = prefs.desiredRetention
        )

        val ratingOptions = listOf(
            AcademyRating.AGAIN to "Errei",
            AcademyRating.HARD to "Difícil", // i18n-ignore: JVM test fallback when appContext is null
            AcademyRating.GOOD to "Bom",
            AcademyRating.EASY to "Fácil" // i18n-ignore: JVM test fallback when appContext is null
        ).map { (rating, label) ->
            val prediction = predictions.getValue(rating)
            AcademyRatingOptionUi(
                rating = rating,
                labelPtBr = label,
                predictedIntervalLabel = AcademyIntervalFormatter.formatPrediction(prediction),
                predictedDurationMs = prediction.scheduledMillis
            )
        }

        val embeddedImageKey = resolveReportableDefaultImageKey(
            category = nextEntity.category,
            sourceId = nextEntity.sourceId,
            mediaImage = content.mediaImage,
            equipmentById = equipmentById,
            exercisesById = exercisesById
        )

        _uiState.value = AcademyStudyUiState(
            isLoading = false,
            currentCard = AcademyStudyCardUi(
                cardId = nextEntity.id,
                stableKey = nextEntity.stableKey,
                state = nextEntity.state,
                requestKey = requestKey,
                content = content,
                ratingOptions = ratingOptions,
                defaultImageKey = embeddedImageKey,
                rawSource = rawSource
            ),
            isAnswerRevealed = isRevealed,
            isSubmitting = false,
            remainingDueCount = queue.dueCards.size,
            remainingNewCount = queue.newCards.size,
            reviewedInSessionCount = reviewedInSession,
            isSessionCompleted = false,
            nextUpcomingIntervalLabel = null,
            nextUpcomingDurationMs = null,
            errorMessage = null,
            errorMessageRes = null
        )
    }

    private fun clearPresentationState() {
        savedStateHandle.remove<Long>(KEY_CURRENT_CARD_ID)
        savedStateHandle.remove<String>(KEY_CURRENT_REQUEST_KEY)
        savedStateHandle[KEY_IS_ANSWER_REVEALED] = false
    }

    internal companion object {
        const val KEY_CURRENT_CARD_ID = "academy_study_current_card_id"
        const val KEY_CURRENT_REQUEST_KEY = "academy_study_current_request_key"
        const val KEY_IS_ANSWER_REVEALED = "academy_study_is_answer_revealed"
        const val KEY_REVIEWED_IN_SESSION = "academy_study_reviewed_in_session"
    }
}

internal fun resolveCardRawSource(
    card: AcademyCardEntity,
    equipmentById: Map<Long, EquipmentEntity>,
    exercisesById: Map<Long, ExerciseWithEquipment>,
    exercisesByEquipmentId: Map<Long, List<ExerciseWithEquipment>>
): AcademyCardRawSource? = when (card.category) {
    AcademyCardCategory.EQUIPMENT -> {
        val equipment = card.sourceId?.let { equipmentById[it] } ?: return null
        AcademyCardRawSource.Equipment(
            equipment = equipment,
            linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty()
        )
    }

    AcademyCardCategory.EXERCISE -> {
        val exercise = card.sourceId?.let { exercisesById[it] } ?: return null
        AcademyCardRawSource.Exercise(item = exercise)
    }

    AcademyCardCategory.MUSCLE_GROUP -> {
        val exercise = card.sourceId?.let { exercisesById[it] } ?: return null
        AcademyCardRawSource.MuscleGroup(item = exercise)
    }

    AcademyCardCategory.ACCESSORY -> {
        val equipment = card.sourceId?.let { equipmentById[it] } ?: return null
        val guide = AcademyAccessoryGuideSeedData.findByStableKey(card.stableKey) ?: return null
        AcademyCardRawSource.Accessory(
            equipment = equipment,
            guide = guide,
            linkedExercises = exercisesByEquipmentId[equipment.id].orEmpty()
        )
    }

    AcademyCardCategory.ANATOMY -> {
        val entry = AcademyAnatomySeedData.findByStableKey(card.stableKey) ?: return null
        val catalogExercisesForMuscle = exercisesById.values
            .filter { it.exercise.primaryMuscle == entry.muscleGroup }
        AcademyCardRawSource.Anatomy(
            entry = entry,
            catalogExercisesForMuscle = catalogExercisesForMuscle
        )
    }

    AcademyCardCategory.TERMINOLOGY -> {
        val entry = AcademyTerminologySeedData.findByStableKey(card.stableKey) ?: return null
        AcademyCardRawSource.Terminology(entry = entry)
    }
}

internal fun resolveReportableDefaultImageKey(
    category: AcademyCardCategory,
    sourceId: Long?,
    mediaImage: ResolvedCatalogImage?,
    equipmentById: Map<Long, EquipmentEntity>,
    exercisesById: Map<Long, ExerciseWithEquipment>
): String? {
    if (mediaImage !is ResolvedCatalogImage.EmbeddedDrawable || sourceId == null) {
        return null
    }
    val rawKey = when (category) {
        AcademyCardCategory.EQUIPMENT -> equipmentById[sourceId]?.defaultImageKey
        AcademyCardCategory.EXERCISE -> exercisesById[sourceId]?.exercise?.defaultImageKey
        else -> null
    }
    return rawKey?.takeIf(AssetFeedbackUrlBuilder::isValidDefaultImageKey)
}
