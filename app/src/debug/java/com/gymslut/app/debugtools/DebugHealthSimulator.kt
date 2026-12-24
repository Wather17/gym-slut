package com.gymslut.app.debugtools

import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.HydrationEntryRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Simulador determinístico de métricas de Saúde (Sono, Passos e Hidratação) exclusivo da variante Debug.
 *
 * Reutiliza [HealthMetricRepository], [PreferencesRepository], [CurrentDateProvider] e
 * [CurrentTimeProvider] sem alterar regras de negócio nem a variante `release`.
 */
@Singleton
class DebugHealthSimulator internal constructor(
    private val healthMetricRepository: HealthMetricRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneId: ZoneId,
    private val healthSyncManager: HealthSyncManager? = null,
    private val hydrationEntryRepository: HydrationEntryRepository? = null,
    private val overrideStore: DebugHealthOverrideStore? = null
) {
    @Inject
    constructor(
        healthMetricRepository: HealthMetricRepository,
        preferencesRepository: PreferencesRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider,
        healthSyncManager: HealthSyncManager,
        hydrationEntryRepository: HydrationEntryRepository,
        overrideStore: DebugHealthOverrideStore
    ) : this(
        healthMetricRepository = healthMetricRepository,
        preferencesRepository = preferencesRepository,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        zoneId = ZoneId.systemDefault(),
        healthSyncManager = healthSyncManager,
        hydrationEntryRepository = hydrationEntryRepository,
        overrideStore = overrideStore
    )

    fun setSimulationMode(mode: DebugHealthSimulationMode) {
        overrideStore?.setMode(mode)
    }

    /**
     * Popula 28 dias determinísticos em `daily_health_metrics` (ancorados em [CurrentDateProvider.today])
     * exercitando:
     * - Noites adequadas (`7h20–8h15`) com estágios realistas atravessando a meia-noite;
     * - `>= 5` noites curtas (`4h50–5h40`), incluindo média `< 6h` nos últimos 7 dias;
     * - Queda intencional de passos nos últimos 7 dias (`~4.500/dia`) vs semana anterior (`~8.500/dia`);
     * - Dias bem hidratados (`2.500–3.200 mL`) e dias de baixa hidratação (`1.100–1.400 mL`);
     * - Pelo menos 1 dia sem estágios de sono (`offset = 4`) e 1 dia parcial sem água (`offset = 3`).
     */
    suspend fun loadTwentyEightDayScenario(daysBackOffset: Long = 0L): Int {
        val anchorDate = currentDateProvider.today().minusDays(daysBackOffset.coerceAtLeast(0L))
        val syncedAtEpochMs = currentTimeProvider.nowEpochMs() - (daysBackOffset.coerceAtLeast(0L) * 86_400_000L)
        val entries = buildTwentyEightDayScenario(
            today = anchorDate,
            syncedAtEpochMs = syncedAtEpochMs,
            zoneId = zoneId
        )
        hydrationEntryRepository?.deleteAll()
        healthMetricRepository.deleteAll()
        healthMetricRepository.upsertAll(entries)
        val hydrationEntries = buildHydrationEntriesForScenario(entries, anchorDate, syncedAtEpochMs, zoneId)
        if (hydrationEntries.isNotEmpty()) {
            hydrationEntryRepository?.upsertAll(hydrationEntries)
        }
        preferencesRepository.setHealthConnectLastSyncEpochMs(syncedAtEpochMs)
        preferencesRepository.setHealthConnectInitialBackfillCompleted(true)
        return entries.size
    }

    /**
     * Popula o cenário determinístico de 28 dias encerrado há [STALE_DAYS_BACK] dias para
     * facilitar a inspeção visual do estado calmo de dados defasados (stale data).
     */
    suspend fun loadStaleHealthScenario(): Int {
        overrideStore?.setMode(DebugHealthSimulationMode.STALE)
        return loadTwentyEightDayScenario(daysBackOffset = STALE_DAYS_BACK)
    }

    /**
     * Remove apenas os dados de Saúde (`daily_health_metrics`, `hydration_entries`,
     * `healthConnectLastSyncEpochMs` e `healthConnectInitialBackfillCompleted`), além de
     * restaurar o modo de simulação para [DebugHealthSimulationMode.REAL], preservando
     * treinos, dieta, catálogo e demais preferências.
     */
    suspend fun clearHealthDataOnly() {
        hydrationEntryRepository?.deleteAll()
        healthMetricRepository.deleteAll()
        preferencesRepository.setHealthConnectLastSyncEpochMs(null)
        preferencesRepository.setHealthConnectInitialBackfillCompleted(false)
        healthSyncManager?.clearDiagnostics()
        overrideStore?.clear()
    }

    internal fun buildHydrationEntriesForScenario(
        metrics: List<DailyHealthMetricEntity>,
        today: LocalDate,
        createdAtEpochMs: Long,
        zoneId: ZoneId = this.zoneId
    ): List<HydrationEntryEntity> = buildList {
        metrics.forEach { metric ->
            val totalMl = metric.hydrationMl ?: return@forEach
            val date = LocalDate.ofEpochDay(metric.dateEpochDay)
            val offset = (today.toEpochDay() - metric.dateEpochDay).toInt()
            if (offset % 2 == 0) {
                val firstMl = (totalMl / 2).coerceAtLeast(1)
                val secondMl = (totalMl - firstMl).coerceAtLeast(1)
                add(
                    HydrationEntryEntity(
                        dateEpochDay = metric.dateEpochDay,
                        volumeMl = firstMl,
                        recordedAtEpochMs = date.atTime(9, 30).atZone(zoneId).toInstant().toEpochMilli(),
                        source = HydrationEntrySource.MANUAL_LOG,
                        createdAtEpochMs = createdAtEpochMs
                    )
                )
                add(
                    HydrationEntryEntity(
                        dateEpochDay = metric.dateEpochDay,
                        volumeMl = secondMl,
                        recordedAtEpochMs = date.atTime(15, 45).atZone(zoneId).toInstant().toEpochMilli(),
                        source = HydrationEntrySource.MANUAL_LOG,
                        createdAtEpochMs = createdAtEpochMs
                    )
                )
            } else {
                add(
                    HydrationEntryEntity(
                        dateEpochDay = metric.dateEpochDay,
                        volumeMl = totalMl,
                        recordedAtEpochMs = null,
                        source = HydrationEntrySource.MANUAL_DAILY_TOTAL,
                        createdAtEpochMs = createdAtEpochMs
                    )
                )
            }
        }
    }

    internal fun buildTwentyEightDayScenario(
        today: LocalDate,
        syncedAtEpochMs: Long,
        zoneId: ZoneId = this.zoneId
    ): List<DailyHealthMetricEntity> = (SCENARIO_DAYS - 1 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val spec = SCENARIO_SPECS_BY_OFFSET.getValue(offset)
        val wakeDateTime = date.atTime(LocalTime.of(spec.wakeHour, spec.wakeMinute))
        val awakeExtraMinutes = spec.awakeMinutes ?: 0
        val sleepStartDateTime = wakeDateTime.minusMinutes(
            (spec.sleepDurationMinutes + awakeExtraMinutes).toLong()
        )
        val isShort = spec.sleepDurationMinutes < 360
        DailyHealthMetricEntity(
            dateEpochDay = date.toEpochDay(),
            sleepDurationMinutes = spec.sleepDurationMinutes,
            sleepStartEpochMs = sleepStartDateTime.atZone(zoneId).toInstant().toEpochMilli(),
            sleepEndEpochMs = wakeDateTime.atZone(zoneId).toInstant().toEpochMilli(),
            sleepDeepMinutes = spec.deepMinutes,
            sleepRemMinutes = spec.remMinutes,
            sleepLightMinutes = spec.lightMinutes,
            sleepAwakeMinutes = spec.awakeMinutes,
            stepsCount = spec.stepsCount,
            hydrationMl = spec.hydrationMl,
            syncedAtEpochMs = syncedAtEpochMs,
            sleepScore = if (isShort) 58 + (offset % 9) else 76 + (offset % 11),
            sleepEfficiencyPercent = if (isShort) 78.5 else 89.2,
            activeCaloriesKcal = 320.0 + (spec.stepsCount * 0.04),
            restCaloriesKcal = 1_650.0,
            exerciseCaloriesKcal = if (offset % 2 == 0) 280.0 else 120.0,
            activeTimeMinutes = (spec.stepsCount / 95).coerceIn(20, 180),
            exerciseTimeMinutes = if (offset % 2 == 0) 50 else 20,
            dynamicActiveTimeMinutes = (spec.stepsCount / 160).coerceIn(10, 90),
            floorsClimbed = 4 + (offset % 8),
            minHeartRateBpm = if (isShort) 58 + (offset % 4) else 51 + (offset % 4),
            avgHeartRateBpm = if (isShort) 74 + (offset % 5) else 67 + (offset % 5)
        )
    }

    private data class DaySpec(
        val sleepDurationMinutes: Int,
        val wakeHour: Int,
        val wakeMinute: Int,
        val deepMinutes: Int?,
        val remMinutes: Int?,
        val lightMinutes: Int?,
        val awakeMinutes: Int?,
        val stepsCount: Int,
        val hydrationMl: Int?
    )

    companion object {
        const val SCENARIO_DAYS = 28
        const val STALE_DAYS_BACK = 6L

        private fun adequate(
            sleepMin: Int,
            wakeHour: Int,
            wakeMin: Int,
            steps: Int,
            hydrationMl: Int?,
            includeStages: Boolean = true
        ): DaySpec {
            if (!includeStages) {
                return DaySpec(
                    sleepDurationMinutes = sleepMin,
                    wakeHour = wakeHour,
                    wakeMinute = wakeMin,
                    deepMinutes = null,
                    remMinutes = null,
                    lightMinutes = null,
                    awakeMinutes = null,
                    stepsCount = steps,
                    hydrationMl = hydrationMl
                )
            }
            val deep = (sleepMin * 0.20).toInt()
            val rem = (sleepMin * 0.23).toInt()
            val light = sleepMin - deep - rem
            val awake = 18 + (sleepMin % 11)
            return DaySpec(
                sleepDurationMinutes = sleepMin,
                wakeHour = wakeHour,
                wakeMinute = wakeMin,
                deepMinutes = deep,
                remMinutes = rem,
                lightMinutes = light,
                awakeMinutes = awake,
                stepsCount = steps,
                hydrationMl = hydrationMl
            )
        }

        private fun shortNight(
            sleepMin: Int,
            wakeHour: Int,
            wakeMin: Int,
            steps: Int,
            hydrationMl: Int?
        ): DaySpec {
            val deep = (sleepMin * 0.16).toInt()
            val rem = (sleepMin * 0.19).toInt()
            val light = sleepMin - deep - rem
            val awake = 22 + (sleepMin % 9)
            return DaySpec(
                sleepDurationMinutes = sleepMin,
                wakeHour = wakeHour,
                wakeMinute = wakeMin,
                deepMinutes = deep,
                remMinutes = rem,
                lightMinutes = light,
                awakeMinutes = awake,
                stepsCount = steps,
                hydrationMl = hydrationMl
            )
        }

        // offset = 0 é hoje; offset = 27 é há 27 dias.
        // Semanas 1-2 (27..14): linha de base saudável (~8.300 passos, água 2.500-3.200 mL, maioria sono adequado).
        // Semana 3 (13..7): ~8.500 passos/dia (ex.: média exata 8.500), água adequada, sono adequado.
        // Semana 4 (6..0): ~4.500 passos/dia (ex.: média exata 4.500 -> queda de -47,1%),
        //   5 noites curtas (média 7d = 351 min < 6h), água baixa (1.100-1.400 mL),
        //   offset 4 sem estágios e offset 3 sem hidratação registrada.
        private val SCENARIO_SPECS_BY_OFFSET: Map<Int, DaySpec> = mapOf(
            27 to adequate(465, 7, 10, 8_100, 2_750),
            26 to adequate(480, 7, 20, 8_400, 2_900),
            25 to adequate(450, 6, 55, 7_900, 2_600),
            24 to adequate(495, 7, 35, 9_100, 3_150),
            23 to adequate(445, 6, 50, 8_050, 2_550),
            22 to adequate(470, 7, 15, 8_350, 2_800),
            21 to shortNight(315, 5, 0, 7_800, 1_350),
            20 to adequate(460, 7, 5, 8_600, 3_050),
            19 to adequate(485, 7, 25, 8_250, 2_700),
            18 to adequate(440, 6, 45, 8_950, 3_100),
            17 to adequate(475, 7, 10, 8_150, 2_650),
            16 to shortNight(330, 5, 10, 7_950, 1_250),
            15 to adequate(490, 7, 30, 8_700, 3_200),
            14 to adequate(455, 7, 0, 8_300, 2_500),
            // Semana anterior (13..7): média exata = 8.500 passos/dia
            13 to adequate(470, 7, 10, 8_200, 2_850),
            12 to adequate(460, 7, 0, 8_600, 3_000),
            11 to adequate(480, 7, 15, 8_900, 3_100),
            10 to adequate(450, 6, 50, 8_400, 2_600),
            9 to adequate(495, 7, 30, 8_700, 3_200),
            8 to adequate(445, 6, 45, 8_100, 2_550),
            7 to adequate(475, 7, 15, 8_600, 2_950),
            // Últimos 7 dias (6..0): média exata = 4.500 passos/dia (-47,1% vs semana anterior)
            6 to shortNight(300, 4, 50, 4_700, 1_200),
            5 to shortNight(325, 5, 5, 4_400, 1_350),
            4 to adequate(455, 6, 50, 4_600, 1_150, includeStages = false), // sem estágios
            3 to shortNight(295, 4, 45, 4_200, null), // parcial: sem água registrada
            2 to shortNight(335, 5, 15, 4_800, 1_400),
            1 to adequate(445, 6, 45, 4_500, 1_100),
            0 to shortNight(310, 4, 55, 4_300, 1_300)
        )
    }
}
