package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Origem de um registro granular de hidratação.
 *
 * A precedência diária é estritamente:
 * [IMPORTED_SAMSUNG_HEALTH] > [MANUAL_DAILY_TOTAL] > [MANUAL_LOG] > [HEALTH_CONNECT].
 */
enum class HydrationEntrySource(val priority: Int, val labelPtBr: String) {
    IMPORTED_SAMSUNG_HEALTH(priority = 1, labelPtBr = "Importado"),
    MANUAL_DAILY_TOTAL(priority = 2, labelPtBr = "Total do dia"),
    MANUAL_LOG(priority = 3, labelPtBr = "Manual"),
    HEALTH_CONNECT(priority = 4, labelPtBr = "Health Connect");

    val isManual: Boolean
        get() = this == MANUAL_LOG || this == MANUAL_DAILY_TOTAL

    companion object {
        const val MIN_VOLUME_ML: Int = 1
        const val MAX_VOLUME_ML: Int = 30_000
    }
}

/**
 * Registro granular de hidratação associado a um dia civil local (`dateEpochDay`).
 *
 * `externalId` garante idempotência para importações (ex.: `datauuid` do Samsung Health).
 * Nunca há índice único em `(dateEpochDay, recordedAtEpochMs)` porque exports reais contêm
 * múltiplos registros no mesmo segundo.
 */
@Entity(
    tableName = "hydration_entries",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["externalId"], unique = true)
    ]
)
data class HydrationEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateEpochDay: Long,
    val volumeMl: Int,
    val recordedAtEpochMs: Long? = null,
    val source: HydrationEntrySource,
    val externalId: String? = null,
    val createdAtEpochMs: Long
)
