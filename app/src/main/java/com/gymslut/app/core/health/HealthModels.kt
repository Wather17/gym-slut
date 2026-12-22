package com.gymslut.app.core.health

/**
 * Disponibilidade do Android Health Connect no dispositivo atual.
 */
enum class HealthConnectAvailability {
    AVAILABLE,
    NOT_INSTALLED,
    NOT_SUPPORTED
}

/**
 * Domínios de leitura suportados pelo Gym Slut (somente leitura).
 */
enum class HealthPermissionType {
    SLEEP,
    STEPS,
    HYDRATION
}

/**
 * Estado granular das permissões concedidas no Health Connect.
 */
data class HealthPermissionsState(
    val sleepGranted: Boolean = false,
    val stepsGranted: Boolean = false,
    val hydrationGranted: Boolean = false,
    val historyGranted: Boolean = false
) {
    val hasAnyDataPermission: Boolean
        get() = sleepGranted || stepsGranted || hydrationGranted

    val allDataPermissionsGranted: Boolean
        get() = sleepGranted && stepsGranted && hydrationGranted

    val grantedDataPermissions: Set<HealthPermissionType>
        get() = buildSet {
            if (sleepGranted) add(HealthPermissionType.SLEEP)
            if (stepsGranted) add(HealthPermissionType.STEPS)
            if (hydrationGranted) add(HealthPermissionType.HYDRATION)
        }
}

/**
 * Estágios de sono normalizados (sem acoplamento ao SDK Android nos testes puros).
 */
enum class HealthSleepStageType {
    DEEP,
    REM,
    LIGHT,
    SLEEPING,
    AWAKE,
    AWAKE_IN_BED,
    OUT_OF_BED,
    UNKNOWN
}

data class RawSleepStage(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val type: HealthSleepStageType
)

data class RawSleepSession(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val stages: List<RawSleepStage> = emptyList()
)

data class NormalizedSleepDay(
    val dateEpochDay: Long,
    val sleepDurationMinutes: Int,
    val sleepStartEpochMs: Long,
    val sleepEndEpochMs: Long,
    val sleepDeepMinutes: Int? = null,
    val sleepRemMinutes: Int? = null,
    val sleepLightMinutes: Int? = null,
    val sleepAwakeMinutes: Int? = null
)

/**
 * Contagem agregada de dias com dados retornados por domínio (sem PII).
 */
data class HealthSyncDomainCounts(
    val sleepDays: Int = 0,
    val stepsDays: Int = 0,
    val hydrationDays: Int = 0
)

/**
 * Metadados técnicos de falha isolada por domínio (sem PII).
 */
data class HealthSyncDomainError(
    val domain: HealthPermissionType,
    val errorClass: String,
    val message: String? = null
)

/**
 * Diagnóstico técnico em memória da última tentativa de sincronização (sem PII).
 */
data class HealthSyncDiagnostics(
    val timestampEpochMs: Long,
    val outcome: String,
    val windowDays: Int? = null,
    val isFullBackfill: Boolean = false,
    val syncedDaysCount: Int = 0,
    val domainCounts: HealthSyncDomainCounts = HealthSyncDomainCounts(),
    val failedDomains: List<HealthSyncDomainError> = emptyList()
)

/**
 * Resultado tipado da tentativa de sincronização foreground com o Health Connect.
 */
sealed interface HealthSyncResult {
    data class Success(
        val syncedDaysCount: Int,
        val windowDays: Int,
        val syncedAtEpochMs: Long,
        val permissions: HealthPermissionsState,
        val domainCounts: HealthSyncDomainCounts = HealthSyncDomainCounts()
    ) : HealthSyncResult

    data class PartialSuccess(
        val syncedDaysCount: Int,
        val windowDays: Int,
        val syncedAtEpochMs: Long,
        val permissions: HealthPermissionsState,
        val domainCounts: HealthSyncDomainCounts,
        val failedDomains: List<HealthSyncDomainError>
    ) : HealthSyncResult

    data class Empty(
        val windowDays: Int,
        val checkedAtEpochMs: Long,
        val permissions: HealthPermissionsState
    ) : HealthSyncResult

    data class SkippedThrottled(
        val lastSyncEpochMs: Long,
        val nextAllowedSyncEpochMs: Long
    ) : HealthSyncResult

    data object MissingPermissions : HealthSyncResult

    data class Unavailable(
        val availability: HealthConnectAvailability
    ) : HealthSyncResult

    data class Error(
        val message: String,
        val cause: Throwable? = null,
        val failedDomains: List<HealthSyncDomainError> = emptyList()
    ) : HealthSyncResult
}
