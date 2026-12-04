package com.gymslut.app.feature.bodyweight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.repository.BodyWeightRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

data class BodyWeightEntryItem(
    val id: Long,
    val weightKg: Double,
    val formattedWeight: String,
    val measuredAtEpochMs: Long,
    val date: LocalDate,
    val time: LocalTime,
    val formattedDateTime: String,
    val isDayRepresentative: Boolean,
    val hasMultipleOnSameDay: Boolean
)

data class BodyWeightUiState(
    val effectiveToday: LocalDate = LocalDate.now(),
    val dailyPoints: List<BodyWeightDailyPoint> = emptyList(),
    val entries: List<BodyWeightEntryItem> = emptyList(),
    val latestWeightLabel: String? = null,
    val latestDateLabel: String? = null,
    val latestTrendLabel: String? = null,
    val deltaLabel: String? = null,
    val validDaysCount: Int = 0,
    val formError: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class BodyWeightViewModel internal constructor(
    private val bodyWeightRepository: BodyWeightRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val zoneId: ZoneId,
    private val currentTimeProvider: () -> LocalTime
) : ViewModel() {

    @Inject
    constructor(
        bodyWeightRepository: BodyWeightRepository,
        currentDateProvider: CurrentDateProvider
    ) : this(
        bodyWeightRepository = bodyWeightRepository,
        currentDateProvider = currentDateProvider,
        zoneId = ZoneId.systemDefault(),
        currentTimeProvider = { LocalTime.now().withSecond(0).withNano(0) }
    )

    private val referenceDate = MutableStateFlow(currentDateProvider.today())
    private val formError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BodyWeightUiState> = combine(
        bodyWeightRepository.observeWeights(),
        referenceDate,
        formError,
        feedbackMessage
    ) { rawWeights, today, error, feedback ->
        val analysis = BodyWeightTrendCalculator.calculate(
            entries = rawWeights,
            referenceDate = today,
            zoneId = zoneId
        )

        val entriesUi = analysis.visibleEntries.map { entity ->
            val zoned = Instant.ofEpochMilli(entity.measuredAtEpochMs).atZone(zoneId)
            val date = zoned.toLocalDate()
            BodyWeightEntryItem(
                id = entity.id,
                weightKg = entity.weightKg,
                formattedWeight = BodyWeightFormatters.formatWeightKg(entity.weightKg),
                measuredAtEpochMs = entity.measuredAtEpochMs,
                date = date,
                time = zoned.toLocalTime().withSecond(0).withNano(0),
                formattedDateTime = BodyWeightFormatters.formatEpochDateTime(entity.measuredAtEpochMs, zoneId),
                isDayRepresentative = entity.id in analysis.representativeEntryIds,
                hasMultipleOnSameDay = (analysis.dayEntryCounts[date] ?: 0) > 1
            )
        }

        val latestPoint = analysis.latestDailyPoint
        BodyWeightUiState(
            effectiveToday = today,
            dailyPoints = analysis.dailyPoints,
            entries = entriesUi,
            latestWeightLabel = latestPoint?.let { BodyWeightFormatters.formatWeightKg(it.weightKg) },
            latestDateLabel = latestPoint?.let { BodyWeightFormatters.formatDate(it.date) },
            latestTrendLabel = latestPoint?.movingAverageKg?.let { BodyWeightFormatters.formatTrendKg(it) },
            deltaLabel = analysis.deltaFromPreviousDayKg?.let { BodyWeightFormatters.formatDeltaKg(it) },
            validDaysCount = analysis.dailyPoints.size,
            formError = error,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BodyWeightUiState(effectiveToday = currentDateProvider.today())
    )

    fun refreshDate() {
        val latest = currentDateProvider.today()
        if (referenceDate.value != latest) {
            referenceDate.value = latest
        }
    }

    fun defaultFormTime(): LocalTime = currentTimeProvider().withSecond(0).withNano(0)

    fun saveWeight(
        editingId: Long?,
        weightInput: String,
        date: LocalDate,
        time: LocalTime,
        onSuccess: () -> Unit
    ) {
        when (val parsed = BodyWeightFormatters.parseWeightKgInput(weightInput)) {
            is BodyWeightInputResult.Invalid -> {
                formError.value = parsed.errorMessage
            }
            is BodyWeightInputResult.Valid -> {
                viewModelScope.launch {
                    val epochMs = BodyWeightFormatters.combineDateAndTime(date, time, zoneId)
                    val today = currentDateProvider.today()
                    referenceDate.value = today
                    if (editingId == null) {
                        bodyWeightRepository.addWeight(parsed.valueKg, epochMs)
                        feedbackMessage.value = if (date.isAfter(today)) {
                            "Pesagem salva para ${BodyWeightFormatters.formatDate(date)} (visível a partir dessa data)."
                        } else {
                            "Pesagem registrada."
                        }
                    } else {
                        bodyWeightRepository.updateWeight(editingId, parsed.valueKg, epochMs)
                        feedbackMessage.value = if (date.isAfter(today)) {
                            "Pesagem atualizada para ${BodyWeightFormatters.formatDate(date)} (visível a partir dessa data)."
                        } else {
                            "Pesagem atualizada."
                        }
                    }
                    formError.value = null
                    onSuccess()
                }
            }
        }
    }

    fun deleteWeight(id: Long) {
        viewModelScope.launch {
            bodyWeightRepository.deleteWeight(id)
            feedbackMessage.value = "Pesagem excluída."
        }
    }

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }
}
