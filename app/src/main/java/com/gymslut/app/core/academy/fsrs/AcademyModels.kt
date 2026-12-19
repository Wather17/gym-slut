package com.gymslut.app.core.academy.fsrs

/**
 * Classificação atribuída pelo usuário ao revisar um cartão da Gym Academy.
 * Os valores [fsrsValue] seguem a escala oficial FSRS (1 = Again .. 4 = Easy).
 */
enum class AcademyRating(val fsrsValue: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4)
}

/**
 * Estado do ciclo de vida de repetição espaçada de um cartão.
 */
enum class AcademyCardState {
    NEW,
    LEARNING,
    REVIEW,
    RELEARNING
}

/**
 * Snapshot imutável do estado FSRS de um cartão, desacoplado de Room/Android.
 */
data class FsrsCardSnapshot(
    val state: AcademyCardState = AcademyCardState.NEW,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReviewEpochMs: Long? = null,
    val dueEpochMs: Long = 0L
)

/**
 * Previsão imutável de agendamento para uma possível resposta antes de o usuário confirmar.
 */
data class FsrsIntervalPrediction(
    val rating: AcademyRating,
    val nextState: AcademyCardState,
    val scheduledDays: Double,
    val scheduledMillis: Long,
    val nextDueEpochMs: Long
)

/**
 * Resultado completo e determinístico de uma revisão calculada pelo scheduler FSRS.
 */
data class FsrsReviewOutcome(
    val updatedCard: FsrsCardSnapshot,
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
    val scheduledMillis: Long,
    val desiredRetention: Double,
    val schedulerVersion: String,
    val parametersJson: String
)
