package com.gymslut.app.core.notification

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.repository.AcademyRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Verifica elegibilidade de disparo do lembrete opt-in da Gym Academy (`academy_review`).
 *
 * Retorna `true` somente quando o lembrete estiver habilitado e houver ao menos um cartão
 * pendente para estudo naquele momento: revisões vencidas (`dueEpochMs <= nowEpochMs`)
 * ou cartões novos ativos dentro do limite diário configurado.
 */
class AcademyReminderEligibilityChecker internal constructor(
    private val academyRepository: AcademyRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneIdProvider: () -> ZoneId
) : ReminderEligibilityChecker {

    @Inject
    constructor(
        academyRepository: AcademyRepository,
        preferencesRepository: PreferencesRepository,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        academyRepository = academyRepository,
        preferencesRepository = preferencesRepository,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() }
    )

    override val domainKey: String = ReminderManager.ACADEMY_REVIEW_ID

    override suspend fun isEligibleToNotify(
        reminder: ReminderConfig,
        targetDate: LocalDate
    ): Boolean {
        if (!reminder.enabled) return false

        val nowEpochMs = currentTimeProvider.nowEpochMs()
        if (academyRepository.getDueCards(nowEpochMs).isNotEmpty()) {
            return true
        }

        val dailyNewLimit = preferencesRepository.academyPreferences.first().dailyNewLimit
        if (dailyNewLimit <= 0) return false

        val zone = zoneIdProvider()
        val startOfDayEpochMs = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDayEpochMs = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val newReviewedToday = academyRepository.countNewCardReviewsBetween(
            startEpochMs = startOfDayEpochMs,
            endEpochMs = endOfDayEpochMs
        )
        val remainingNewQuota = (dailyNewLimit - newReviewedToday).coerceAtLeast(0)
        if (remainingNewQuota <= 0) return false

        return academyRepository.getNewCards(1).isNotEmpty()
    }
}
