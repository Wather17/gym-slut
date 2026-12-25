package com.gymslut.app.feature.health

import android.content.Context
import com.gymslut.app.R
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthPermissionType
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncDomainCounts
import com.gymslut.app.core.health.HealthSyncDomainError
import com.gymslut.app.core.health.HealthSyncResult
import com.gymslut.app.core.locale.AppLocaleHelper
import java.util.Locale

/**
 * Formata feedback determinístico e transparente para cada resultado de [HealthSyncResult].
 */
object HealthSyncFeedbackFormatter {

    fun format(context: Context, result: HealthSyncResult): Pair<String, Boolean> {
        val localized = AppLocaleHelper.localizedContext(context)
        val en = AppLocaleHelper.isEnglish(localized)
        return when (result) {
            is HealthSyncResult.Success -> formatSuccess(localized, result, en) to false
            is HealthSyncResult.PartialSuccess -> formatPartialSuccess(localized, result, en) to false
            is HealthSyncResult.Empty ->
                localized.getString(R.string.health_sync_empty, result.windowDays) to false
            is HealthSyncResult.SkippedThrottled ->
                localized.getString(R.string.health_sync_throttled) to false
            HealthSyncResult.MissingPermissions ->
                localized.getString(R.string.health_sync_missing_permissions) to true
            is HealthSyncResult.Unavailable -> when (result.availability) {
                HealthConnectAvailability.NOT_INSTALLED ->
                    localized.getString(R.string.health_sync_not_installed)
                else -> localized.getString(R.string.health_sync_not_supported)
            } to true
            is HealthSyncResult.Error ->
                localized.getString(R.string.health_sync_error, result.message) to true
        }
    }

    fun format(
        result: HealthSyncResult,
        locale: Locale = AppLocaleHelper.PT_BR
    ): Pair<String, Boolean> {
        val en = AppLocaleHelper.isEnglish(locale)
        return when (result) {
            is HealthSyncResult.Success -> formatSuccessFallback(result, en) to false
            is HealthSyncResult.PartialSuccess -> formatPartialSuccessFallback(result, en) to false
            is HealthSyncResult.Empty -> (
                if (en) {
                    "Health Connect checked — no records found in the last ${result.windowDays} days. " +
                        "Make sure the source app (e.g. Samsung Health) is synced."
                } else {
                    "Health Connect consultado — nenhum registro encontrado nos últimos ${result.windowDays} dias. " + // i18n-ignore: JVM PT-BR formatter fallback
                        "Confira se o app de origem (ex.: Samsung Health) está sincronizado." // i18n-ignore: JVM PT-BR formatter fallback
                }
                ) to false
            is HealthSyncResult.SkippedThrottled -> (
                if (en) "Wait a few minutes before syncing again."
                else "Aguarde alguns minutos antes de sincronizar novamente."
                ) to false
            HealthSyncResult.MissingPermissions -> (
                if (en) "Grant at least one permission in Health Connect."
                else "Autorize ao menos uma permissão no Health Connect." // i18n-ignore: JVM PT-BR formatter fallback
                ) to true
            is HealthSyncResult.Unavailable -> when (result.availability) {
                HealthConnectAvailability.NOT_INSTALLED ->
                    if (en) "Health Connect is not installed on this device."
                    else "Health Connect não está instalado neste dispositivo." // i18n-ignore: JVM PT-BR formatter fallback
                else ->
                    if (en) "Health Connect is not supported on this device."
                    else "Health Connect não está suportado neste dispositivo." // i18n-ignore: JVM PT-BR formatter fallback
            } to true
            is HealthSyncResult.Error -> (
                if (en) "Error syncing health data: ${result.message}"
                else "Erro ao sincronizar saúde: ${result.message}" // i18n-ignore: JVM PT-BR formatter fallback
                ) to true
        }
    }

    private fun formatSuccess(context: Context, result: HealthSyncResult.Success, en: Boolean): String {
        val withData = domainsWithData(result.permissions, result.domainCounts) { resId, _ ->
            context.getString(resId)
        }
        val missingData = grantedDomainsWithoutData(result.permissions, result.domainCounts) { resId, _ ->
            context.getString(resId)
        }
        return when {
            withData.isNotEmpty() && missingData.isEmpty() ->
                context.getString(R.string.health_sync_success_full, result.syncedDaysCount, joinList(withData, en))
            withData.isNotEmpty() ->
                context.getString(
                    R.string.health_sync_success_partial_data,
                    result.syncedDaysCount,
                    joinList(withData, en),
                    joinList(missingData, en)
                )
            else ->
                context.getString(R.string.health_sync_success_generic, result.syncedDaysCount)
        }
    }

    private fun formatPartialSuccess(
        context: Context,
        result: HealthSyncResult.PartialSuccess,
        en: Boolean
    ): String {
        val withData = domainsWithData(result.permissions, result.domainCounts) { resId, _ ->
            context.getString(resId)
        }
        val failedNames = result.failedDomains.map { context.getString(domainLabelRes(it.domain)) }
        val dataPart = if (withData.isNotEmpty()) {
            context.getString(R.string.health_sync_partial_data_prefix, result.syncedDaysCount, joinList(withData, en))
        } else {
            context.getString(R.string.health_sync_partial_days_prefix, result.syncedDaysCount)
        }
        val failurePart = if (failedNames.isNotEmpty()) {
            context.getString(R.string.health_sync_partial_failure_domains, joinList(failedNames, en))
        } else {
            context.getString(R.string.health_sync_partial_failure_generic)
        }
        return context.getString(R.string.health_sync_partial_wrapper, dataPart, failurePart)
    }

    private fun formatSuccessFallback(result: HealthSyncResult.Success, en: Boolean): String {
        val withData = domainsWithData(result.permissions, result.domainCounts) { _, fallback -> fallback(en) }
        val missingData = grantedDomainsWithoutData(result.permissions, result.domainCounts) { _, fallback -> fallback(en) }
        return when {
            withData.isNotEmpty() && missingData.isEmpty() ->
                if (en) "Synced (${result.syncedDaysCount} days: ${joinList(withData, true)})."
                else "Sincronizado (${result.syncedDaysCount} dias: ${joinList(withData, false)})."
            withData.isNotEmpty() ->
                if (en) {
                    "Synced (${result.syncedDaysCount} days: ${joinList(withData, true)}; " +
                        "no ${joinList(missingData, true)} records in Health Connect)."
                } else {
                    "Sincronizado (${result.syncedDaysCount} dias: ${joinList(withData, false)}; " +
                        "sem registros de ${joinList(missingData, false)} no Health Connect)."
                }
            else ->
                if (en) "Synced (${result.syncedDaysCount} days updated)."
                else "Sincronizado (${result.syncedDaysCount} dias atualizados)."
        }
    }

    private fun formatPartialSuccessFallback(result: HealthSyncResult.PartialSuccess, en: Boolean): String {
        val withData = domainsWithData(result.permissions, result.domainCounts) { _, fallback -> fallback(en) }
        val failedNames = result.failedDomains.map { domainFallback(it.domain, en) }
        val dataPart = if (withData.isNotEmpty()) {
            if (en) "${result.syncedDaysCount} days: ${joinList(withData, true)}; "
            else "${result.syncedDaysCount} dias: ${joinList(withData, false)}; "
        } else {
            if (en) "${result.syncedDaysCount} days; "
            else "${result.syncedDaysCount} dias; "
        }
        val failurePart = if (failedNames.isNotEmpty()) {
            if (en) "failed to read ${joinList(failedNames, true)}"
            else "falha ao ler ${joinList(failedNames, false)}"
        } else {
            if (en) "partial failure" else "falha parcial"
        }
        return if (en) "Partial sync ($dataPart$failurePart)."
        else "Sincronização parcial ($dataPart$failurePart)." // i18n-ignore: JVM PT-BR formatter fallback
    }

    private inline fun domainsWithData(
        permissions: HealthPermissionsState,
        counts: HealthSyncDomainCounts,
        label: (Int, (Boolean) -> String) -> String
    ): List<String> = buildList {
        if (permissions.sleepGranted && counts.sleepDays > 0) {
            add(label(R.string.health_domain_sleep) { if (it) "Sleep" else "Sono" })
        }
        if (permissions.stepsGranted && counts.stepsDays > 0) {
            add(label(R.string.health_domain_steps) { if (it) "Steps" else "Passos" })
        }
        if (permissions.hydrationGranted && counts.hydrationDays > 0) {
            add(label(R.string.health_domain_hydration) { if (it) "Hydration" else "Hidratação" }) // i18n-ignore: JVM PT-BR formatter fallback
        }
    }

    private inline fun grantedDomainsWithoutData(
        permissions: HealthPermissionsState,
        counts: HealthSyncDomainCounts,
        label: (Int, (Boolean) -> String) -> String
    ): List<String> = buildList {
        if (permissions.sleepGranted && counts.sleepDays == 0) {
            add(label(R.string.health_domain_sleep) { if (it) "Sleep" else "Sono" })
        }
        if (permissions.stepsGranted && counts.stepsDays == 0) {
            add(label(R.string.health_domain_steps) { if (it) "Steps" else "Passos" })
        }
        if (permissions.hydrationGranted && counts.hydrationDays == 0) {
            add(label(R.string.health_domain_hydration) { if (it) "Hydration" else "Hidratação" }) // i18n-ignore: JVM PT-BR formatter fallback
        }
    }

    private fun domainLabelRes(domain: HealthPermissionType): Int = when (domain) {
        HealthPermissionType.SLEEP -> R.string.health_domain_sleep
        HealthPermissionType.STEPS -> R.string.health_domain_steps
        HealthPermissionType.HYDRATION -> R.string.health_domain_hydration
    }

    private fun domainFallback(domain: HealthPermissionType, en: Boolean): String = when (domain) {
        HealthPermissionType.SLEEP -> if (en) "Sleep" else "Sono"
        HealthPermissionType.STEPS -> if (en) "Steps" else "Passos"
        HealthPermissionType.HYDRATION -> if (en) "Hydration" else "Hidratação" // i18n-ignore: JVM PT-BR formatter fallback
    }

    internal fun formatFailures(
        failedDomains: List<HealthSyncDomainError>,
        locale: Locale = AppLocaleHelper.PT_BR
    ): String =
        if (failedDomains.isEmpty()) {
            if (AppLocaleHelper.isEnglish(locale)) "none" else "nenhuma"
        } else {
            failedDomains.joinToString(",") { "${it.domain.name}:${it.errorClass}" }
        }

    private fun joinList(items: List<String>, en: Boolean): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> if (en) "${items[0]} and ${items[1]}" else "${items[0]} e ${items[1]}"
        else -> {
            val conj = if (en) " and " else " e "
            items.dropLast(1).joinToString(", ") + conj + items.last()
        }
    }
}
