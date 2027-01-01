package com.gymslut.app.feature.bodyweight

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.core.notification.ReminderScheduleCalculator
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

enum class BodyMeasurementTab(
    val label: String,
    @StringRes val labelRes: Int
) {
    WEIGHT("Peso", R.string.bodyweight_tab_weight),
    WAIST("Cintura", R.string.bodyweight_tab_waist);

    companion object {
        fun fromRouteArg(raw: String?): BodyMeasurementTab =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WEIGHT
    }
}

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

data class WaistEntryItem(
    val id: Long,
    val circumferenceCm: Double,
    val formattedWaist: String,
    val measuredAtEpochMs: Long,
    val date: LocalDate,
    val time: LocalTime,
    val formattedDateTime: String,
    val isDayRepresentative: Boolean,
    val hasMultipleOnSameDay: Boolean
)

data class BodyWeightUiState(
    val selectedTab: BodyMeasurementTab = BodyMeasurementTab.WEIGHT,
    val effectiveToday: LocalDate,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val dailyPoints: List<BodyWeightDailyPoint> = emptyList(),
    val entries: List<BodyWeightEntryItem> = emptyList(),
    val latestWeightLabel: String? = null,
    val latestDateLabel: String? = null,
    val latestTrendLabel: String? = null,
    val deltaLabel: String? = null,
    val validDaysCount: Int = 0,
    val waistDailyPoints: List<DailyMeasurementPoint> = emptyList(),
    val waistEntries: List<WaistEntryItem> = emptyList(),
    val latestWaistLabel: String? = null,
    val latestWaistDateLabel: String? = null,
    val latestWaistTrendLabel: String? = null,
    val waistDeltaLabel: String? = null,
    val waistSeriesDeltaLabel: String? = null,
    val waistValidDaysCount: Int = 0,
    val formError: String? = null,
    val feedbackMessage: String? = null,
    val reminders: List<ReminderConfig> = emptyList(),
    /**
     * Meses expandidos no histórico por aba.
     * `null` indica o padrão automático (apenas o mês mais recente presente nos registros);
     * `emptySet()` indica que o usuário recolheu explicitamente todos os meses.
     */
    val expandedWeightMonths: Set<YearMonth>? = null,
    val expandedWaistMonths: Set<YearMonth>? = null
)

@HiltViewModel
class BodyWeightViewModel internal constructor(
    private val bodyWeightRepository: BodyWeightRepository,
    private val waistMeasurementRepository: WaistMeasurementRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val zoneIdProvider: () -> ZoneId,
    private val currentTimeProvider: () -> LocalTime,
    initialTab: BodyMeasurementTab = BodyMeasurementTab.WEIGHT,
    private val reminderManager: ReminderManager? = null,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val appContext: Context? = null
) : ViewModel() {

    internal constructor(
        bodyWeightRepository: BodyWeightRepository,
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider,
        zoneId: ZoneId,
        currentTimeProvider: () -> LocalTime,
        initialTab: BodyMeasurementTab = BodyMeasurementTab.WEIGHT,
        reminderManager: ReminderManager? = null
    ) : this(
        bodyWeightRepository = bodyWeightRepository,
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        zoneIdProvider = { zoneId },
        currentTimeProvider = currentTimeProvider,
        initialTab = initialTab,
        reminderManager = reminderManager,
        appContext = null
    )

    internal constructor(
        savedStateHandle: SavedStateHandle,
        bodyWeightRepository: BodyWeightRepository,
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider,
        reminderManager: ReminderManager? = null,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
    ) : this(
        bodyWeightRepository = bodyWeightRepository,
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        zoneIdProvider = { ZoneId.systemDefault() },
        currentTimeProvider = {
            currentTimeProvider.nowInstant().atZone(ZoneId.systemDefault()).toLocalTime()
                .withSecond(0).withNano(0)
        },
        initialTab = BodyMeasurementTab.fromRouteArg(savedStateHandle["tab"]),
        reminderManager = reminderManager,
        usageTelemetry = usageTelemetry,
        appContext = null
    )

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        savedStateHandle: SavedStateHandle,
        bodyWeightRepository: BodyWeightRepository,
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider,
        reminderManager: ReminderManager? = null,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
    ) : this(
        bodyWeightRepository = bodyWeightRepository,
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        zoneIdProvider = { ZoneId.systemDefault() },
        currentTimeProvider = {
            currentTimeProvider.nowInstant().atZone(ZoneId.systemDefault()).toLocalTime()
                .withSecond(0).withNano(0)
        },
        initialTab = BodyMeasurementTab.fromRouteArg(savedStateHandle["tab"]),
        reminderManager = reminderManager,
        usageTelemetry = usageTelemetry,
        appContext = appContext
    )

    private fun localizedContext(): Context? = appContext?.let(AppLocaleHelper::localizedContext)

    private fun activeLocale(): Locale =
        if (appContext != null) AppLocaleHelper.activeLocale(appContext) else AppLocaleHelper.PT_BR

    private fun string(@StringRes resId: Int, fallback: String, vararg args: Any): String {
        val ctx = localizedContext()
        return if (ctx != null) ctx.getString(resId, *args) else fallback
    }

    private val selectedTab = MutableStateFlow(initialTab)
    private val referenceDate = MutableStateFlow(currentDateProvider.today())
    private val formError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val historyMonthOverrides =
        MutableStateFlow<Map<BodyMeasurementTab, Map<YearMonth, Boolean>>>(emptyMap())
    private var isSaving = false
    private val remindersFlow = reminderManager?.observeAll() ?: flowOf(emptyList())

    init {
        viewModelScope.launch {
            reminderManager?.ensureBodyMeasurementDefaults(currentDateProvider.today())
        }
    }

    private data class ControlState(
        val selectedTab: BodyMeasurementTab,
        val referenceDate: LocalDate,
        val formError: String?,
        val feedbackMessage: String?,
        val historyMonthOverrides: Map<BodyMeasurementTab, Map<YearMonth, Boolean>>
    )

    private val controlFlow: Flow<ControlState> = combine(
        selectedTab,
        referenceDate,
        formError,
        feedbackMessage,
        historyMonthOverrides
    ) { tab, today, error, feedback, overrides ->
        ControlState(
            selectedTab = tab,
            referenceDate = today,
            formError = error,
            feedbackMessage = feedback,
            historyMonthOverrides = overrides
        )
    }

    val uiState: StateFlow<BodyWeightUiState> = combine(
        bodyWeightRepository.observeWeights(),
        waistMeasurementRepository.observeMeasurements(),
        remindersFlow,
        controlFlow
    ) { rawWeights, rawWaists, reminders, control ->
        val zoneId = zoneIdProvider()
        val today = control.referenceDate
        val weightAnalysis = BodyWeightTrendCalculator.calculate(
            entries = rawWeights,
            referenceDate = today,
            zoneId = zoneId
        )
        val weightEntriesUi = weightAnalysis.visibleEntries.map { entity ->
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
                isDayRepresentative = entity.id in weightAnalysis.representativeEntryIds,
                hasMultipleOnSameDay = (weightAnalysis.dayEntryCounts[date] ?: 0) > 1
            )
        }
        val latestWeightPoint = weightAnalysis.latestDailyPoint

        val waistAnalysis = MeasurementTrendCalculator.calculate(
            entries = rawWaists,
            referenceDate = today,
            zoneId = zoneId,
            idSelector = { it.id },
            valueSelector = { it.circumferenceCm },
            measuredAtSelector = { it.measuredAtEpochMs }
        )
        val waistEntriesUi = waistAnalysis.visibleEntries.map { entity ->
            val zoned = Instant.ofEpochMilli(entity.measuredAtEpochMs).atZone(zoneId)
            val date = zoned.toLocalDate()
            WaistEntryItem(
                id = entity.id,
                circumferenceCm = entity.circumferenceCm,
                formattedWaist = BodyWeightFormatters.formatWaistCm(entity.circumferenceCm),
                measuredAtEpochMs = entity.measuredAtEpochMs,
                date = date,
                time = zoned.toLocalTime().withSecond(0).withNano(0),
                formattedDateTime = BodyWeightFormatters.formatEpochDateTime(entity.measuredAtEpochMs, zoneId),
                isDayRepresentative = entity.id in waistAnalysis.representativeEntryIds,
                hasMultipleOnSameDay = (waistAnalysis.dayEntryCounts[date] ?: 0) > 1
            )
        }
        val latestWaistPoint = waistAnalysis.latestDailyPoint

        val weightMonths = weightEntriesUi.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        val waistMonths = waistEntriesUi.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        val expandedWeightMonths = resolveExpandedHistoryMonths(
            months = weightMonths,
            overrides = control.historyMonthOverrides[BodyMeasurementTab.WEIGHT].orEmpty()
        )
        val expandedWaistMonths = resolveExpandedHistoryMonths(
            months = waistMonths,
            overrides = control.historyMonthOverrides[BodyMeasurementTab.WAIST].orEmpty()
        )

        BodyWeightUiState(
            selectedTab = control.selectedTab,
            effectiveToday = today,
            zoneId = zoneId,
            dailyPoints = weightAnalysis.dailyPoints,
            entries = weightEntriesUi,
            latestWeightLabel = latestWeightPoint?.let { BodyWeightFormatters.formatWeightKg(it.weightKg) },
            latestDateLabel = latestWeightPoint?.let { BodyWeightFormatters.formatDate(it.date) },
            latestTrendLabel = latestWeightPoint?.movingAverageKg?.let { BodyWeightFormatters.formatTrendKg(it) },
            deltaLabel = weightAnalysis.deltaFromPreviousDayKg?.let { BodyWeightFormatters.formatDeltaKg(it) },
            validDaysCount = weightAnalysis.dailyPoints.size,
            waistDailyPoints = waistAnalysis.dailyPoints,
            waistEntries = waistEntriesUi,
            latestWaistLabel = latestWaistPoint?.let { BodyWeightFormatters.formatWaistCm(it.value) },
            latestWaistDateLabel = latestWaistPoint?.let { BodyWeightFormatters.formatDate(it.date) },
            latestWaistTrendLabel = latestWaistPoint?.movingAverage?.let { BodyWeightFormatters.formatTrendCm(it) },
            waistDeltaLabel = waistAnalysis.deltaFromPreviousDay?.let { BodyWeightFormatters.formatDeltaCm(it) },
            waistSeriesDeltaLabel = waistAnalysis.deltaFromStart?.let { BodyWeightFormatters.formatDeltaCm(it) },
            waistValidDaysCount = waistAnalysis.dailyPoints.size,
            formError = control.formError,
            feedbackMessage = control.feedbackMessage,
            reminders = reminders,
            expandedWeightMonths = expandedWeightMonths,
            expandedWaistMonths = expandedWaistMonths
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BodyWeightUiState(
            selectedTab = initialTab,
            effectiveToday = currentDateProvider.today()
        )
    )

    fun selectTab(tab: BodyMeasurementTab) {
        if (selectedTab.value != tab) {
            selectedTab.value = tab
            formError.value = null
            viewModelScope.launch {
                val event = if (tab == BodyMeasurementTab.WEIGHT) {
                    UsageEventType.SCREEN_BODY_WEIGHT_TAB_OPENED
                } else {
                    UsageEventType.SCREEN_WAIST_TAB_OPENED
                }
                usageTelemetry.record(event)
            }
        }
    }

    fun toggleHistoryMonth(tab: BodyMeasurementTab, yearMonth: YearMonth) {
        val currentMonths = when (tab) {
            BodyMeasurementTab.WEIGHT -> uiState.value.entries.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
            BodyMeasurementTab.WAIST -> uiState.value.waistEntries.mapTo(linkedSetOf()) { YearMonth.from(it.date) }
        }
        if (yearMonth !in currentMonths) return
        val mostRecent = currentMonths.maxOrNull()
        historyMonthOverrides.update { all ->
            val tabOverrides = all[tab].orEmpty().toMutableMap()
            val currentExpanded = tabOverrides[yearMonth] ?: (yearMonth == mostRecent)
            tabOverrides[yearMonth] = !currentExpanded
            all + (tab to tabOverrides)
        }
    }

    fun reminderFor(tab: BodyMeasurementTab = selectedTab.value): ReminderConfig? {
        val id = if (tab == BodyMeasurementTab.WEIGHT) ReminderManager.BODY_WEIGHT_ID
        else ReminderManager.WAIST_MEASUREMENT_ID
        return uiState.value.reminders.firstOrNull { it.id == id }
    }

    fun saveReminder(reminder: ReminderConfig) {
        viewModelScope.launch {
            try {
                reminderManager?.save(reminder)
                if (reminderManager != null) {
                    usageTelemetry.record(UsageEventType.REMINDER_SAVED)
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (it: Exception) {
                feedbackMessage.value = it.message ?: string(
                    R.string.bodyweight_reminder_save_error,
                    "Não foi possível salvar o lembrete." // i18n-ignore: JVM test fallback when appContext is null
                )
            }
        }
    }

    fun reminderNextOccurrence(
        reminder: ReminderConfig,
        locale: Locale = activeLocale()
    ): String {
        if (!reminder.enabled) return string(R.string.bodyweight_reminder_disabled, "Desativado")
        val zone = zoneIdProvider()
        val now = currentDateProvider.today().atTime(currentTimeProvider()).atZone(zone).toInstant()
        val instant = ReminderScheduleCalculator.nextOccurrence(reminder, now, zone)
            ?: return string(R.string.bodyweight_reminder_no_next, "Sem próximas ocorrências") // i18n-ignore: JVM test fallback when appContext is null
        return BodyWeightFormatters.formatEpochDateTime(instant.toEpochMilli(), zone, locale)
    }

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
        saveMeasurementInternal(
            editingId = editingId,
            rawInput = weightInput,
            date = date,
            time = time,
            nounLabel = string(R.string.bodyweight_weight_noun, "Pesagem"),
            parser = { BodyWeightFormatters.parseWeightKgInput(it, activeLocale()) },
            onInsert = bodyWeightRepository::addWeight,
            onUpdate = bodyWeightRepository::updateWeight,
            onMeasurementSavedToday = { reminderManager?.measurementSatisfiedToday(ReminderManager.BODY_WEIGHT_ID, currentDateProvider.today()) },
            eventType = UsageEventType.BODY_WEIGHT_SAVED,
            onSuccess = onSuccess
        )
    }

    fun saveWaist(
        editingId: Long?,
        waistInput: String,
        date: LocalDate,
        time: LocalTime,
        onSuccess: () -> Unit
    ) {
        saveMeasurementInternal(
            editingId = editingId,
            rawInput = waistInput,
            date = date,
            time = time,
            nounLabel = string(R.string.bodyweight_waist_noun, "Medida de cintura"),
            parser = { BodyWeightFormatters.parseWaistCmInput(it, activeLocale()) },
            onInsert = waistMeasurementRepository::addMeasurement,
            onUpdate = waistMeasurementRepository::updateMeasurement,
            onMeasurementSavedToday = { reminderManager?.measurementSatisfiedToday(ReminderManager.WAIST_MEASUREMENT_ID, currentDateProvider.today()) },
            eventType = UsageEventType.WAIST_MEASUREMENT_SAVED,
            onSuccess = onSuccess
        )
    }

    private fun saveMeasurementInternal(
        editingId: Long?,
        rawInput: String,
        date: LocalDate,
        time: LocalTime,
        nounLabel: String,
        parser: (String) -> BodyWeightInputResult,
        onInsert: suspend (Double, Long) -> Long,
        onUpdate: suspend (Long, Double, Long) -> Unit,
        onMeasurementSavedToday: suspend () -> Unit,
        eventType: UsageEventType,
        onSuccess: () -> Unit
    ) {
        if (isSaving) return
        when (val parsed = parser(rawInput)) {
            is BodyWeightInputResult.Invalid -> {
                formError.value = parsed.errorMessage
            }
            is BodyWeightInputResult.Valid -> {
                isSaving = true
                viewModelScope.launch {
                    try {
                        val zoneId = zoneIdProvider()
                        val epochMs = BodyWeightFormatters.combineDateAndTime(date, time, zoneId)
                        val today = currentDateProvider.today()
                        referenceDate.value = today
                        val formattedDate = BodyWeightFormatters.formatDate(date, activeLocale())
                        if (editingId == null) {
                            onInsert(parsed.valueKg, epochMs)
                            feedbackMessage.value = if (date.isAfter(today)) {
                                string(
                                    R.string.bodyweight_saved_future,
                                    "$nounLabel salva para $formattedDate (visível a partir dessa data).", // i18n-ignore: JVM test fallback when appContext is null
                                    nounLabel,
                                    formattedDate
                                )
                            } else {
                                string(
                                    R.string.bodyweight_saved,
                                    "$nounLabel registrada.",
                                    nounLabel
                                )
                            }
                        } else {
                            onUpdate(editingId, parsed.valueKg, epochMs)
                            feedbackMessage.value = if (date.isAfter(today)) {
                                string(
                                    R.string.bodyweight_updated_future,
                                    "$nounLabel atualizada para $formattedDate (visível a partir dessa data).", // i18n-ignore: JVM test fallback when appContext is null
                                    nounLabel,
                                    formattedDate
                                )
                            } else {
                                string(
                                    R.string.bodyweight_updated,
                                    "$nounLabel atualizada.",
                                    nounLabel
                                )
                            }
                        }
                        if (date == today) onMeasurementSavedToday()
                        usageTelemetry.record(eventType)
                        formError.value = null
                        onSuccess()
                    } catch (e: IllegalArgumentException) {
                        formError.value = e.message ?: string(
                            R.string.bodyweight_save_error,
                            "Não foi possível salvar a medição." // i18n-ignore: JVM test fallback when appContext is null
                        )
                    } finally {
                        isSaving = false
                    }
                }
            }
        }
    }

    fun deleteWeight(id: Long) {
        viewModelScope.launch {
            bodyWeightRepository.deleteWeight(id)
            usageTelemetry.record(UsageEventType.BODY_WEIGHT_DELETED)
            feedbackMessage.value = string(R.string.bodyweight_weight_deleted, "Pesagem excluída.") // i18n-ignore: JVM test fallback when appContext is null
        }
    }

    fun deleteWaist(id: Long) {
        viewModelScope.launch {
            waistMeasurementRepository.deleteMeasurement(id)
            usageTelemetry.record(UsageEventType.WAIST_MEASUREMENT_DELETED)
            feedbackMessage.value = string(
                R.string.bodyweight_waist_deleted,
                "Medida de cintura excluída." // i18n-ignore: JVM test fallback when appContext is null
            )
        }
    }

    fun clearFormError() {
        formError.value = null
    }

    fun clearFeedbackMessage() {
        feedbackMessage.value = null
    }

    fun reportReminderPermissionDenied() {
        feedbackMessage.value = string(
            R.string.bodyweight_reminder_permission_denied,
            "Notificações desativadas. Ative a permissão nas configurações do app para receber lembretes; você ainda pode registrar medidas normalmente." // i18n-ignore: JVM test fallback when appContext is null
        )
    }
}

internal fun resolveExpandedHistoryMonths(
    months: Set<YearMonth>,
    overrides: Map<YearMonth, Boolean> = emptyMap()
): Set<YearMonth> {
    if (months.isEmpty()) return emptySet()
    val mostRecent = months.maxOrNull()
    return months.filterTo(linkedSetOf()) { month ->
        overrides[month] ?: (month == mostRecent)
    }
}
