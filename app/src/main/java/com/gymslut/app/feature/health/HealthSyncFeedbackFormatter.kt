package com.gymslut.app.feature.health

import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthPermissionType
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncDomainCounts
import com.gymslut.app.core.health.HealthSyncDomainError
import com.gymslut.app.core.health.HealthSyncResult

/**
 * Formata feedback PT-BR determinístico e transparente para cada resultado de [HealthSyncResult].
 */
object HealthSyncFeedbackFormatter {

    fun format(result: HealthSyncResult): Pair<String, Boolean> = when (result) {
        is HealthSyncResult.Success -> formatSuccess(result) to false
        is HealthSyncResult.PartialSuccess -> formatPartialSuccess(result) to false
        is HealthSyncResult.Empty ->
            "Health Connect consultado — nenhum registro encontrado nos últimos ${result.windowDays} dias. " +
                "Confira se o app de origem (ex.: Samsung Health) está sincronizado." to false
        is HealthSyncResult.SkippedThrottled ->
            "Aguarde alguns minutos antes de sincronizar novamente." to false
        HealthSyncResult.MissingPermissions ->
            "Autorize ao menos uma permissão no Health Connect." to true
        is HealthSyncResult.Unavailable -> when (result.availability) {
            HealthConnectAvailability.NOT_INSTALLED ->
                "Health Connect não está instalado neste dispositivo."
            else -> "Health Connect não está suportado neste dispositivo."
        } to true
        is HealthSyncResult.Error ->
            "Erro ao sincronizar saúde: ${result.message}" to true
    }

    private fun formatSuccess(result: HealthSyncResult.Success): String {
        val withData = domainsWithData(result.permissions, result.domainCounts)
        val missingData = grantedDomainsWithoutData(result.permissions, result.domainCounts)
        return when {
            withData.isNotEmpty() && missingData.isEmpty() ->
                "Sincronizado (${result.syncedDaysCount} dias: ${joinPtBr(withData)})."
            withData.isNotEmpty() ->
                "Sincronizado (${result.syncedDaysCount} dias: ${joinPtBr(withData)}; " +
                    "sem registros de ${joinPtBr(missingData)} no Health Connect)."
            else ->
                "Sincronizado (${result.syncedDaysCount} dias atualizados)."
        }
    }

    private fun formatPartialSuccess(result: HealthSyncResult.PartialSuccess): String {
        val withData = domainsWithData(result.permissions, result.domainCounts)
        val failedNames = result.failedDomains.map { domainLabel(it.domain) }
        val dataPart = if (withData.isNotEmpty()) {
            "${result.syncedDaysCount} dias: ${joinPtBr(withData)}; "
        } else {
            "${result.syncedDaysCount} dias; "
        }
        val failurePart = if (failedNames.isNotEmpty()) {
            "falha ao ler ${joinPtBr(failedNames)}"
        } else {
            "falha parcial"
        }
        return "Sincronização parcial ($dataPart$failurePart)."
    }

    private fun domainsWithData(
        permissions: HealthPermissionsState,
        counts: HealthSyncDomainCounts
    ): List<String> = buildList {
        if (permissions.sleepGranted && counts.sleepDays > 0) add("Sono")
        if (permissions.stepsGranted && counts.stepsDays > 0) add("Passos")
        if (permissions.hydrationGranted && counts.hydrationDays > 0) add("Hidratação")
    }

    private fun grantedDomainsWithoutData(
        permissions: HealthPermissionsState,
        counts: HealthSyncDomainCounts
    ): List<String> = buildList {
        if (permissions.sleepGranted && counts.sleepDays == 0) add("Sono")
        if (permissions.stepsGranted && counts.stepsDays == 0) add("Passos")
        if (permissions.hydrationGranted && counts.hydrationDays == 0) add("Hidratação")
    }

    private fun domainLabel(domain: HealthPermissionType): String = when (domain) {
        HealthPermissionType.SLEEP -> "Sono"
        HealthPermissionType.STEPS -> "Passos"
        HealthPermissionType.HYDRATION -> "Hidratação"
    }

    internal fun formatFailures(failedDomains: List<HealthSyncDomainError>): String =
        if (failedDomains.isEmpty()) "nenhuma"
        else failedDomains.joinToString(",") { "${it.domain.name}:${it.errorClass}" }

    private fun joinPtBr(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items[0]} e ${items[1]}"
        else -> items.dropLast(1).joinToString(", ") + " e " + items.last()
    }
}
