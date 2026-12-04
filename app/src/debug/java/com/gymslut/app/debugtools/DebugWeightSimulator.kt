package com.gymslut.app.debugtools

import android.content.Context
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class DebugSimulatedSeriesState(
    val trackedIds: List<Long> = emptyList(),
    val anchorDay7Date: LocalDate? = null
)

typealias DebugSimulatedWeightState = DebugSimulatedSeriesState

/**
 * Base compartilhada para persistência em [DEBUG_PREFS_NAME] de IDs simulados pelo Debug,
 * permitindo limpeza seletiva sem alterar schemas ou dados de produção.
 */
open class DebugSimulatedSeriesStore internal constructor(
    private val storage: DebugPrefsStorage,
    private val idsKey: String,
    private val anchorDateKey: String
) {
    private val _state = MutableStateFlow(readPersistedState())
    val state: StateFlow<DebugSimulatedSeriesState> = _state.asStateFlow()

    fun getTrackedIds(): List<Long> = _state.value.trackedIds

    fun replaceTracked(ids: List<Long>, anchorDay7Date: LocalDate?) {
        persist(ids.distinct(), anchorDay7Date)
    }

    fun appendTrackedId(id: Long) {
        val current = _state.value
        persist((current.trackedIds + id).distinct(), current.anchorDay7Date)
    }

    fun clear() {
        persist(emptyList(), null)
    }

    private fun persist(ids: List<Long>, anchorDay7Date: LocalDate?) {
        storage.putString(
            idsKey,
            ids.takeIf { it.isNotEmpty() }?.joinToString(",")
        )
        storage.putString(
            anchorDateKey,
            anchorDay7Date?.toString()
        )
        _state.value = DebugSimulatedSeriesState(
            trackedIds = ids,
            anchorDay7Date = anchorDay7Date
        )
    }

    private fun readPersistedState(): DebugSimulatedSeriesState {
        val rawIds = storage.getString(idsKey)
        val ids = rawIds
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.distinct()
            .orEmpty()
        val rawDate = storage.getString(anchorDateKey)
        val anchorDate = rawDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return DebugSimulatedSeriesState(
            trackedIds = ids,
            anchorDay7Date = anchorDate
        )
    }
}

/**
 * Rastreia em [DEBUG_PREFS_NAME] apenas os IDs das pesagens geradas pelo simulador de Debug,
 * permitindo limpeza seletiva sem alterar o schema Room ou BackupPayload de produção.
 */
@Singleton
class DebugSimulatedWeightStore internal constructor(
    storage: DebugPrefsStorage
) : DebugSimulatedSeriesStore(
    storage = storage,
    idsKey = KEY_SIMULATED_WEIGHT_IDS,
    anchorDateKey = KEY_SIMULATED_WEIGHT_ANCHOR_DATE
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        storage = SharedPrefsDebugStorage(
            context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    companion object {
        internal const val KEY_SIMULATED_WEIGHT_IDS = "simulated_body_weight_ids"
        internal const val KEY_SIMULATED_WEIGHT_ANCHOR_DATE = "simulated_body_weight_anchor_date"

        internal fun inMemory(): DebugSimulatedWeightStore =
            DebugSimulatedWeightStore(storage = InMemoryDebugPrefsStorage())
    }
}

/**
 * Simulador de pesagens exclusivo da variante Debug, reutilizando [BodyWeightRepository]
 * e [CurrentDateProvider] sem alterar regras de negócio ou banco de produção.
 */
@Singleton
class DebugWeightSimulator internal constructor(
    private val bodyWeightRepository: BodyWeightRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val simulatedWeightStore: DebugSimulatedWeightStore,
    private val zoneId: ZoneId,
    private val currentTimeProvider: () -> LocalTime
) {
    @Inject
    constructor(
        bodyWeightRepository: BodyWeightRepository,
        currentDateProvider: CurrentDateProvider,
        simulatedWeightStore: DebugSimulatedWeightStore
    ) : this(
        bodyWeightRepository = bodyWeightRepository,
        currentDateProvider = currentDateProvider,
        simulatedWeightStore = simulatedWeightStore,
        zoneId = ZoneId.systemDefault(),
        currentTimeProvider = { LocalTime.now().withSecond(0).withNano(0) }
    )

    val state: StateFlow<DebugSimulatedWeightState> = simulatedWeightStore.state

    suspend fun insertQuickWeight(weightKg: Double): Long {
        val date = currentDateProvider.today()
        val epochMs = BodyWeightFormatters.combineDateAndTime(
            date = date,
            time = currentTimeProvider(),
            zoneId = zoneId
        )
        val insertedId = bodyWeightRepository.addWeight(weightKg = weightKg, measuredAtEpochMs = epochMs)
        simulatedWeightStore.appendTrackedId(insertedId)
        return insertedId
    }

    suspend fun loadEightDayScenario(): LocalDate {
        val previousIds = simulatedWeightStore.getTrackedIds()
        if (previousIds.isNotEmpty()) {
            bodyWeightRepository.deleteWeightsByIds(previousIds)
            simulatedWeightStore.clear()
        }

        val day7Date = currentDateProvider.today()
        val scenarioEntries = buildEightDayEntries(day7Date)
        val insertedIds = bodyWeightRepository.addWeights(scenarioEntries)
        simulatedWeightStore.replaceTracked(ids = insertedIds, anchorDay7Date = day7Date)
        return day7Date
    }

    suspend fun clearSimulatedWeights(): Int {
        val previousIds = simulatedWeightStore.getTrackedIds()
        if (previousIds.isNotEmpty()) {
            bodyWeightRepository.deleteWeightsByIds(previousIds)
        }
        simulatedWeightStore.clear()
        return previousIds.size
    }

    private fun buildEightDayEntries(day7Date: LocalDate): List<BodyWeightEntity> {
        fun entry(dayOffsetFromDay7: Long, hour: Int, minute: Int, weightKg: Double): BodyWeightEntity {
            val epochMs = BodyWeightFormatters.combineDateAndTime(
                date = day7Date.plusDays(dayOffsetFromDay7),
                time = LocalTime.of(hour, minute),
                zoneId = zoneId
            )
            return BodyWeightEntity(weightKg = weightKg, measuredAtEpochMs = epochMs)
        }

        return listOf(
            entry(-6L, 7, 30, 100.0), // Dia 1
            entry(-5L, 7, 30, 99.8),  // Dia 2 (manhã - 1ª do dia)
            entry(-5L, 19, 30, 99.4), // Dia 2 (após o treino - extra)
            // Dia 3 (-4L): sem pesagem
            entry(-3L, 7, 30, 99.5),  // Dia 4
            entry(-2L, 7, 30, 99.2),  // Dia 5
            entry(-1L, 7, 30, 99.0),  // Dia 6
            entry(0L, 7, 30, 98.9),   // Dia 7 (data efetiva atual -> média 99,40 kg)
            entry(1L, 7, 30, 98.7)    // Dia 8 (+1 dia no Time Travel -> média 99,18 kg)
        )
    }
}
