package com.gymslut.app.core.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class AndroidHealthConnectGateway @Inject constructor(
    @ApplicationContext private val context: Context
) : HealthConnectGateway {

    override fun getAvailability(): HealthConnectAvailability = try {
        val status = HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PROVIDER_PACKAGE)
        val availability = when (status) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.NOT_INSTALLED
            else -> HealthConnectAvailability.NOT_SUPPORTED
        }
        logDebug("getAvailability=$availability")
        availability
    } catch (t: Throwable) {
        logDebug("getAvailability error=${t::class.java.simpleName}")
        HealthConnectAvailability.NOT_SUPPORTED
    }

    override fun isHistoryFeatureAvailable(): Boolean {
        val client = getClientOrNull() ?: return false
        return try {
            val available = client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
            logDebug("historyFeatureAvailable=$available")
            available
        } catch (t: Throwable) {
            logDebug("historyFeatureAvailable error=${t::class.java.simpleName}")
            false
        }
    }

    override suspend fun getGrantedPermissions(): HealthPermissionsState {
        val client = getClientOrNull() ?: return HealthPermissionsState()
        val granted = try {
            client.permissionController.getGrantedPermissions()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logDebug("getGrantedPermissions error=${t::class.java.simpleName}")
            return HealthPermissionsState()
        }

        val state = HealthPermissionsState(
            sleepGranted = SLEEP_PERMISSION in granted,
            stepsGranted = STEPS_PERMISSION in granted,
            hydrationGranted = HYDRATION_PERMISSION in granted,
            historyGranted = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted
        )
        logDebug(
            "permissions sleep=${state.sleepGranted} steps=${state.stepsGranted} " +
                "hydration=${state.hydrationGranted} history=${state.historyGranted}"
        )
        return state
    }

    override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean): Set<String> = buildSet {
        add(SLEEP_PERMISSION)
        add(STEPS_PERMISSION)
        add(HYDRATION_PERMISSION)
        if (includeHistoryIfAvailable && isHistoryFeatureAvailable()) {
            add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
    }

    override suspend fun readSleepSessions(
        startInstant: Instant,
        endInstant: Instant
    ): List<RawSleepSession> {
        val client = getClientOrNull() ?: return emptyList()
        val results = mutableListOf<RawSleepSession>()
        var pageToken: String? = null

        try {
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(startInstant, endInstant),
                        pageToken = pageToken
                    )
                )
                response.records.forEach { record ->
                    results += RawSleepSession(
                        startEpochMs = record.startTime.toEpochMilli(),
                        endEpochMs = record.endTime.toEpochMilli(),
                        stages = record.stages.map { stage ->
                            RawSleepStage(
                                startEpochMs = stage.startTime.toEpochMilli(),
                                endEpochMs = stage.endTime.toEpochMilli(),
                                type = mapStageType(stage.stage)
                            )
                        }
                    )
                }
                pageToken = response.pageToken
            } while (pageToken != null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logDebug("readSleepSessions error=${t::class.java.simpleName}")
            throw t
        }
        logDebug("readSleepSessions count=${results.size}")
        return results
    }

    override suspend fun readDailySteps(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int> {
        val client = getClientOrNull() ?: return emptyMap()
        if (endDateInclusive.isBefore(startDate)) return emptyMap()

        return try {
            val response = client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    // OBRIGATÓRIO: aggregateGroupByPeriod exige LocalDateTime (não Instant).
                    timeRangeFilter = TimeRangeFilter.between(
                        startDate.atStartOfDay(),
                        endDateInclusive.plusDays(1).atStartOfDay()
                    ),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
            val buckets = buildMap {
                response.forEach { bucket ->
                    val count = bucket.result[StepsRecord.COUNT_TOTAL] ?: return@forEach
                    val day = bucket.startTime.toLocalDate().toEpochDay()
                    put(day, count.coerceIn(0L, MAX_STEPS_VALUE).toInt())
                }
            }
            logDebug("readDailySteps days=${buckets.size}")
            buckets
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logDebug("readDailySteps error=${t::class.java.simpleName}")
            throw t
        }
    }

    override suspend fun readDailyHydrationMl(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int> {
        val client = getClientOrNull() ?: return emptyMap()
        if (endDateInclusive.isBefore(startDate)) return emptyMap()

        return try {
            val response = client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(HydrationRecord.VOLUME_TOTAL),
                    // OBRIGATÓRIO: aggregateGroupByPeriod exige LocalDateTime (não Instant).
                    timeRangeFilter = TimeRangeFilter.between(
                        startDate.atStartOfDay(),
                        endDateInclusive.plusDays(1).atStartOfDay()
                    ),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
            val buckets = buildMap {
                response.forEach { bucket ->
                    val volume = bucket.result[HydrationRecord.VOLUME_TOTAL] ?: return@forEach
                    val day = bucket.startTime.toLocalDate().toEpochDay()
                    put(day, volume.inMilliliters.roundToInt().coerceIn(0, MAX_HYDRATION_ML_VALUE))
                }
            }
            logDebug("readDailyHydrationMl days=${buckets.size}")
            buckets
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            logDebug("readDailyHydrationMl error=${t::class.java.simpleName}")
            throw t
        }
    }

    override fun openHealthConnectSettingsOrStore(): Boolean {
        val settingsIntent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedSettings = runCatching {
            context.startActivity(settingsIntent)
            true
        }.getOrDefault(false)
        if (startedSettings) return true

        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$HEALTH_CONNECT_PROVIDER_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val startedMarket = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (startedMarket) return true

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PROVIDER_PACKAGE")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
    }

    private fun getClientOrNull(): HealthConnectClient? =
        if (getAvailability() == HealthConnectAvailability.AVAILABLE) {
            try {
                HealthConnectClient.getOrCreate(context)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

    private fun mapStageType(stage: Int): HealthSleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_DEEP -> HealthSleepStageType.DEEP
        SleepSessionRecord.STAGE_TYPE_REM -> HealthSleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_LIGHT -> HealthSleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> HealthSleepStageType.SLEEPING
        SleepSessionRecord.STAGE_TYPE_AWAKE -> HealthSleepStageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> HealthSleepStageType.AWAKE_IN_BED
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> HealthSleepStageType.OUT_OF_BED
        else -> HealthSleepStageType.UNKNOWN
    }

    private fun logDebug(message: String) {
        runCatching { Log.d(LOG_TAG, message) }
    }

    companion object {
        const val HEALTH_CONNECT_PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        private const val LOG_TAG = "HealthConnectGateway"
        private const val MAX_STEPS_VALUE = 300_000L
        private const val MAX_HYDRATION_ML_VALUE = 30_000

        val SLEEP_PERMISSION: String = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val STEPS_PERMISSION: String = HealthPermission.getReadPermission(StepsRecord::class)
        val HYDRATION_PERMISSION: String = HealthPermission.getReadPermission(HydrationRecord::class)
    }
}
