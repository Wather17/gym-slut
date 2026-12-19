package com.gymslut.app.core.academy.fsrs

/**
 * Contrato de domínio para agendamento de repetição espaçada, isolando o app dos detalhes do FSRS.
 */
interface SpacedRepetitionScheduler {
    val schedulerVersion: String

    fun review(
        card: FsrsCardSnapshot,
        rating: AcademyRating,
        reviewedAtEpochMs: Long,
        desiredRetention: Double = Fsrs6Parameters.DEFAULT_DESIRED_RETENTION
    ): FsrsReviewOutcome

    fun predictIntervals(
        card: FsrsCardSnapshot,
        reviewedAtEpochMs: Long,
        desiredRetention: Double = Fsrs6Parameters.DEFAULT_DESIRED_RETENTION
    ): Map<AcademyRating, FsrsIntervalPrediction>

    fun retrievability(
        card: FsrsCardSnapshot,
        atEpochMs: Long
    ): Double
}
