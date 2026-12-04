package com.gymslut.app.debugtools

import android.content.Context
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rastreia em [DEBUG_PREFS_NAME] apenas os IDs das medidas de cintura geradas pelo simulador
 * de Debug, permitindo limpeza seletiva sem alterar o schema Room ou dados de produção.
 */
@Singleton
class DebugSimulatedWaistStore internal constructor(
    storage: DebugPrefsStorage
) : DebugSimulatedSeriesStore(
    storage = storage,
    idsKey = KEY_SIMULATED_WAIST_IDS,
    anchorDateKey = KEY_SIMULATED_WAIST_ANCHOR_DATE
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        storage = SharedPrefsDebugStorage(
            context.getSharedPreferences(DEBUG_PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    companion object {
        internal const val KEY_SIMULATED_WAIST_IDS = "simulated_waist_measurement_ids"
        internal const val KEY_SIMULATED_WAIST_ANCHOR_DATE = "simulated_waist_measurement_anchor_date"

        internal fun inMemory(): DebugSimulatedWaistStore =
            DebugSimulatedWaistStore(storage = InMemoryDebugPrefsStorage())
    }
}

/**
 * Simulador de medidas da cintura exclusivo da variante Debug, reutilizando [WaistMeasurementRepository]
 * e [CurrentDateProvider] para validação determinística via Time Travel.
 */
@Singleton
class DebugWaistSimulator internal constructor(
    private val waistMeasurementRepository: WaistMeasurementRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val simulatedWaistStore: DebugSimulatedWaistStore,
    private val zoneId: ZoneId,
    private val currentTimeProvider: () -> LocalTime
) {
    @Inject
    constructor(
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider,
        simulatedWaistStore: DebugSimulatedWaistStore
    ) : this(
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        simulatedWaistStore = simulatedWaistStore,
        zoneId = ZoneId.systemDefault(),
        currentTimeProvider = { LocalTime.now().withSecond(0).withNano(0) }
    )

    val state: StateFlow<DebugSimulatedSeriesState> = simulatedWaistStore.state

    suspend fun insertQuickWaist(circumferenceCm: Double): Long {
        val date = currentDateProvider.today()
        val epochMs = BodyWeightFormatters.combineDateAndTime(
            date = date,
            time = currentTimeProvider(),
            zoneId = zoneId
        )
        val insertedId = waistMeasurementRepository.addMeasurement(
            circumferenceCm = circumferenceCm,
            measuredAtEpochMs = epochMs
        )
        simulatedWaistStore.appendTrackedId(insertedId)
        return insertedId
    }

    suspend fun loadEightDayScenario(): LocalDate {
        val previousIds = simulatedWaistStore.getTrackedIds()
        if (previousIds.isNotEmpty()) {
            waistMeasurementRepository.deleteMeasurementsByIds(previousIds)
            simulatedWaistStore.clear()
        }

        val day7Date = currentDateProvider.today()
        val scenarioEntries = buildEightDayEntries(day7Date)
        val insertedIds = waistMeasurementRepository.addMeasurements(scenarioEntries)
        simulatedWaistStore.replaceTracked(ids = insertedIds, anchorDay7Date = day7Date)
        return day7Date
    }

    suspend fun clearSimulatedWaistMeasurements(): Int {
        val previousIds = simulatedWaistStore.getTrackedIds()
        if (previousIds.isNotEmpty()) {
            waistMeasurementRepository.deleteMeasurementsByIds(previousIds)
        }
        simulatedWaistStore.clear()
        return previousIds.size
    }

    private fun buildEightDayEntries(day7Date: LocalDate): List<WaistMeasurementEntity> {
        fun entry(dayOffsetFromDay7: Long, hour: Int, minute: Int, circumferenceCm: Double): WaistMeasurementEntity {
            val epochMs = BodyWeightFormatters.combineDateAndTime(
                date = day7Date.plusDays(dayOffsetFromDay7),
                time = LocalTime.of(hour, minute),
                zoneId = zoneId
            )
            return WaistMeasurementEntity(circumferenceCm = circumferenceCm, measuredAtEpochMs = epochMs)
        }

        return listOf(
            entry(-6L, 7, 30, 94.0), // Dia 1
            entry(-5L, 7, 30, 93.8), // Dia 2 (manhã - 1ª do dia)
            entry(-5L, 19, 30, 94.3), // Dia 2 (pós-refeição/treino - extra)
            // Dia 3 (-4L): sem medição
            entry(-3L, 7, 30, 93.6), // Dia 4
            entry(-2L, 7, 30, 93.4), // Dia 5
            entry(-1L, 7, 30, 93.2), // Dia 6
            entry(0L, 7, 30, 93.0),  // Dia 7 (média móvel = 93,50 cm)
            entry(1L, 7, 30, 92.8)   // Dia 8 (+1 dia Time Travel -> média móvel = 93,30 cm)
        )
    }
}
