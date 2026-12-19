package com.gymslut.app.data.repository

import com.gymslut.app.core.academy.AcademyCardGenerator
import com.gymslut.app.core.academy.AcademySyncResult
import com.gymslut.app.core.time.CurrentTimeProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordena a sincronização idempotente dos cartões da Gym Academy para todas as 6 categorias
 * (catálogo de aparelhos/exercícios/grupos musculares + conteúdos curados de acessórios,
 * anatomia textual e terminologia), serializando execuções concorrentes via [Mutex].
 */
@Singleton
class AcademyCatalogSynchronizer @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val academyRepository: AcademyRepository,
    private val currentTimeProvider: CurrentTimeProvider
) {
    private val syncMutex = Mutex()

    suspend fun syncCatalogCards(): AcademySyncResult = syncMutex.withLock {
        val equipment = catalogRepository.observeEquipment().first()
        val exercises = catalogRepository.observeExercisesWithEquipment().first()
        val existingCards = academyRepository.getAllCards()
        val now = currentTimeProvider.nowEpochMs()

        val plan = AcademyCardGenerator.computeSyncPlan(
            equipment = equipment,
            exercises = exercises,
            existingCards = existingCards,
            nowEpochMs = now
        )
        if (!plan.hasChanges) {
            return@withLock AcademySyncResult()
        }
        academyRepository.applySyncPlan(plan, updatedAtEpochMs = now)
    }
}
