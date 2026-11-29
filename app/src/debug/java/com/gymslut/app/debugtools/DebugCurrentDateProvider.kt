package com.gymslut.app.debugtools

import com.gymslut.app.core.time.CurrentDateProvider
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementação Debug de [CurrentDateProvider] com suporte a Time Travel via [DebugDateOverrideStore].
 */
@Singleton
class DebugCurrentDateProvider @Inject constructor(
    private val dateOverrideStore: DebugDateOverrideStore
) : CurrentDateProvider {

    override fun today(): LocalDate = dateOverrideStore.effectiveDate()
}
