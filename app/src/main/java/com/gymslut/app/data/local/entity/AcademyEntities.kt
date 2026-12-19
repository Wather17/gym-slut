package com.gymslut.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.academy.fsrs.Fsrs6Parameters

/**
 * Tipo de origem de um cartão de estudo da Gym Academy.
 */
enum class AcademyCardSourceType {
    EQUIPMENT,
    EXERCISE,
    MUSCLE_GROUP,
    TERMINOLOGY,
    ANATOMY
}

/**
 * Categoria pedagógica do cartão na Gym Academy.
 */
enum class AcademyCardCategory {
    EQUIPMENT,
    EXERCISE,
    MUSCLE_GROUP,
    ACCESSORY,
    ANATOMY,
    TERMINOLOGY
}

/**
 * Estado editorial do cartão (ativo na fila ou arquivado preservando histórico).
 */
enum class AcademyCardStatus {
    ACTIVE,
    ARCHIVED
}

/**
 * Cartão persistido da Gym Academy com estado FSRS-6.
 *
 * Nota: [sourceId] é intencionalmente anulável e sem FK CASCADE para preservar
 * o histórico de revisões caso o item de catálogo de origem seja removido.
 */
@Entity(
    tableName = "academy_cards",
    indices = [
        Index(value = ["stableKey"], unique = true),
        Index(value = ["status", "dueEpochMs"]),
        Index(value = ["sourceType", "sourceId"])
    ]
)
data class AcademyCardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val stableKey: String,
    val sourceType: AcademyCardSourceType,
    val sourceId: Long? = null,
    val category: AcademyCardCategory,
    val status: AcademyCardStatus = AcademyCardStatus.ACTIVE,
    val state: AcademyCardState = AcademyCardState.NEW,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReviewEpochMs: Long? = null,
    val dueEpochMs: Long,
    val schedulerVersion: String = Fsrs6Parameters.SCHEDULER_VERSION,
    val parametersJson: String = Fsrs6Parameters.DEFAULT_PARAMETERS_JSON,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

/**
 * Registro imutável de cada revisão executada em um cartão da Gym Academy.
 * [requestKey] garante idempotência contra duplo toque ou retentativas.
 */
@Entity(
    tableName = "academy_review_logs",
    foreignKeys = [
        ForeignKey(
            entity = AcademyCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["requestKey"], unique = true),
        Index(value = ["cardId"]),
        Index(value = ["reviewedAtEpochMs"])
    ]
)
data class AcademyReviewLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val cardId: Long,
    val requestKey: String,
    val rating: AcademyRating,
    val reviewedAtEpochMs: Long,
    val previousState: AcademyCardState,
    val nextState: AcademyCardState,
    val previousIntervalDays: Double,
    val nextIntervalDays: Double,
    val stabilityBefore: Double,
    val stabilityAfter: Double,
    val difficultyBefore: Double,
    val difficultyAfter: Double,
    val elapsedDays: Double,
    val scheduledDays: Double,
    val desiredRetention: Double
)
