package com.gymslut.app.core.academy.fsrs

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Port puro Kotlin do algoritmo FSRS-6 (21 parâmetros, determinístico, sem dependências Android),
 * baseado em open-spaced-repetition/FSRS-Kotlin (MIT) e na especificação oficial FSRS-6.
 */
@Singleton
class Fsrs6Scheduler internal constructor(
    private val parameters: Fsrs6Parameters
) : SpacedRepetitionScheduler {

    @Inject
    constructor() : this(Fsrs6Parameters.DEFAULT)

    override val schedulerVersion: String = Fsrs6Parameters.SCHEDULER_VERSION

    private val weights: List<Double> = parameters.weights
    private val decay: Double = parameters.decay
    private val factor: Double = parameters.factor
    private val parametersJson: String = parameters.toJson()

    override fun review(
        card: FsrsCardSnapshot,
        rating: AcademyRating,
        reviewedAtEpochMs: Long,
        desiredRetention: Double
    ): FsrsReviewOutcome {
        validateInputs(card, reviewedAtEpochMs, desiredRetention)

        val previousState = card.state
        val stabilityBefore = card.stability
        val difficultyBefore = card.difficulty
        val previousIntervalDays = computePreviousIntervalDays(card)
        val elapsedDays = computeElapsedDays(card.lastReviewEpochMs, reviewedAtEpochMs)

        val nextStability: Double
        val nextDifficulty: Double

        if (previousState == AcademyCardState.NEW || card.lastReviewEpochMs == null || stabilityBefore <= 0.0) {
            nextStability = initialStability(rating)
            nextDifficulty = initialDifficulty(rating, clamp = true)
        } else if (elapsedDays < 1.0) {
            nextStability = shortTermStability(stabilityBefore, rating)
            nextDifficulty = nextDifficulty(difficultyBefore, rating)
        } else {
            val currentRetrievability = forgettingCurve(elapsedDays, stabilityBefore)
            nextStability = nextLongTermStability(
                difficulty = difficultyBefore,
                stability = stabilityBefore,
                retrievability = currentRetrievability,
                rating = rating
            )
            nextDifficulty = nextDifficulty(difficultyBefore, rating)
        }

        val (nextState, scheduledMillis) = computeNextStateAndDurationMillis(
            previousState = previousState,
            rating = rating,
            nextStability = nextStability,
            desiredRetention = desiredRetention
        )

        val scheduledDays = scheduledMillis.toDouble() / MILLIS_PER_DAY
        val nextDueEpochMs = reviewedAtEpochMs + scheduledMillis
        val nextLapses = if (previousState == AcademyCardState.REVIEW && rating == AcademyRating.AGAIN) {
            card.lapses + 1
        } else {
            card.lapses
        }

        val updatedCard = card.copy(
            state = nextState,
            stability = nextStability,
            difficulty = nextDifficulty,
            reps = card.reps + 1,
            lapses = nextLapses,
            lastReviewEpochMs = reviewedAtEpochMs,
            dueEpochMs = nextDueEpochMs
        )

        return FsrsReviewOutcome(
            updatedCard = updatedCard,
            rating = rating,
            reviewedAtEpochMs = reviewedAtEpochMs,
            previousState = previousState,
            nextState = nextState,
            previousIntervalDays = previousIntervalDays,
            nextIntervalDays = scheduledDays,
            stabilityBefore = stabilityBefore,
            stabilityAfter = nextStability,
            difficultyBefore = difficultyBefore,
            difficultyAfter = nextDifficulty,
            elapsedDays = elapsedDays,
            scheduledDays = scheduledDays,
            scheduledMillis = scheduledMillis,
            desiredRetention = desiredRetention,
            schedulerVersion = schedulerVersion,
            parametersJson = parametersJson
        )
    }

    override fun predictIntervals(
        card: FsrsCardSnapshot,
        reviewedAtEpochMs: Long,
        desiredRetention: Double
    ): Map<AcademyRating, FsrsIntervalPrediction> {
        validateInputs(card, reviewedAtEpochMs, desiredRetention)
        return AcademyRating.entries.associateWith { rating ->
            val outcome = review(
                card = card,
                rating = rating,
                reviewedAtEpochMs = reviewedAtEpochMs,
                desiredRetention = desiredRetention
            )
            FsrsIntervalPrediction(
                rating = rating,
                nextState = outcome.nextState,
                scheduledDays = outcome.scheduledDays,
                scheduledMillis = outcome.scheduledMillis,
                nextDueEpochMs = outcome.updatedCard.dueEpochMs
            )
        }
    }

    override fun retrievability(
        card: FsrsCardSnapshot,
        atEpochMs: Long
    ): Double {
        require(atEpochMs >= 0L) { "Timestamp de consulta deve ser não negativo." }
        validateCardState(card)
        if (card.state == AcademyCardState.NEW || card.lastReviewEpochMs == null || card.stability <= 0.0) {
            return 0.0
        }
        val elapsedDays = computeElapsedDays(card.lastReviewEpochMs, atEpochMs)
        return forgettingCurve(elapsedDays, card.stability)
    }

    internal fun forgettingCurve(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        val clampedElapsed = max(0.0, elapsedDays)
        return (1.0 + factor * clampedElapsed / stability).pow(decay)
    }

    internal fun initialStability(rating: AcademyRating): Double =
        max(weights[rating.fsrsValue - 1], Fsrs6Parameters.MIN_STABILITY)

    internal fun initialDifficulty(rating: AcademyRating, clamp: Boolean): Double {
        val raw = weights[4] - exp(weights[5] * (rating.fsrsValue - 1)) + 1.0
        return if (clamp) {
            raw.coerceIn(Fsrs6Parameters.MIN_DIFFICULTY, Fsrs6Parameters.MAX_DIFFICULTY)
        } else {
            raw
        }
    }

    internal fun nextDifficulty(difficulty: Double, rating: AcademyRating): Double {
        val delta = -weights[6] * (rating.fsrsValue - 3)
        val damped = (10.0 - difficulty) * delta / 9.0
        val meanReversionTarget = initialDifficulty(AcademyRating.EASY, clamp = false)
        val reverted = weights[7] * meanReversionTarget + (1.0 - weights[7]) * (difficulty + damped)
        return reverted.coerceIn(Fsrs6Parameters.MIN_DIFFICULTY, Fsrs6Parameters.MAX_DIFFICULTY)
    }

    internal fun shortTermStability(stability: Double, rating: AcademyRating): Double {
        var increase = exp(weights[17] * (rating.fsrsValue - 3 + weights[18])) *
            stability.pow(-weights[19])
        if (rating.fsrsValue >= AcademyRating.GOOD.fsrsValue) {
            increase = max(increase, 1.0)
        }
        return max(stability * increase, Fsrs6Parameters.MIN_STABILITY)
    }

    internal fun nextLongTermStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        rating: AcademyRating
    ): Double {
        val raw = if (rating == AcademyRating.AGAIN) {
            nextForgetStability(difficulty, stability, retrievability)
        } else {
            nextRecallStability(difficulty, stability, retrievability, rating)
        }
        return max(raw, Fsrs6Parameters.MIN_STABILITY)
    }

    internal fun nextForgetStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double
    ): Double {
        val longTerm = weights[11] *
            difficulty.pow(-weights[12]) *
            ((stability + 1.0).pow(weights[13]) - 1.0) *
            exp((1.0 - retrievability) * weights[14])
        val shortTermCap = stability / exp(weights[17] * weights[18])
        return min(longTerm, shortTermCap)
    }

    internal fun nextRecallStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        rating: AcademyRating
    ): Double {
        val hardPenalty = if (rating == AcademyRating.HARD) weights[15] else 1.0
        val easyBonus = if (rating == AcademyRating.EASY) weights[16] else 1.0
        val growth = exp(weights[8]) *
            (11.0 - difficulty) *
            stability.pow(-weights[9]) *
            (exp((1.0 - retrievability) * weights[10]) - 1.0) *
            hardPenalty *
            easyBonus
        return stability * (1.0 + growth)
    }

    internal fun nextIntervalDays(stability: Double, desiredRetention: Double): Int {
        val raw = (stability / factor) * (desiredRetention.pow(1.0 / decay) - 1.0)
        return raw.roundToInt().coerceIn(1, Fsrs6Parameters.MAX_INTERVAL_DAYS)
    }

    private fun computeNextStateAndDurationMillis(
        previousState: AcademyCardState,
        rating: AcademyRating,
        nextStability: Double,
        desiredRetention: Double
    ): Pair<AcademyCardState, Long> = when (previousState) {
        AcademyCardState.NEW -> when (rating) {
            AcademyRating.AGAIN -> AcademyCardState.LEARNING to LEARNING_STEP_AGAIN_MS
            AcademyRating.HARD -> AcademyCardState.LEARNING to LEARNING_STEP_HARD_NEW_MS
            AcademyRating.GOOD -> AcademyCardState.LEARNING to LEARNING_STEP_GOOD_MS
            AcademyRating.EASY -> AcademyCardState.REVIEW to daysToMillis(
                nextIntervalDays(nextStability, desiredRetention)
            )
        }

        AcademyCardState.LEARNING -> when (rating) {
            AcademyRating.AGAIN -> AcademyCardState.LEARNING to LEARNING_STEP_AGAIN_MS
            AcademyRating.HARD -> AcademyCardState.LEARNING to LEARNING_STEP_GOOD_MS
            AcademyRating.GOOD, AcademyRating.EASY -> AcademyCardState.REVIEW to daysToMillis(
                nextIntervalDays(nextStability, desiredRetention)
            )
        }

        AcademyCardState.REVIEW -> when (rating) {
            AcademyRating.AGAIN -> AcademyCardState.RELEARNING to RELEARNING_STEP_AGAIN_MS
            AcademyRating.HARD, AcademyRating.GOOD, AcademyRating.EASY ->
                AcademyCardState.REVIEW to daysToMillis(
                    nextIntervalDays(nextStability, desiredRetention)
                )
        }

        AcademyCardState.RELEARNING -> when (rating) {
            AcademyRating.AGAIN -> AcademyCardState.RELEARNING to RELEARNING_STEP_AGAIN_MS
            AcademyRating.HARD -> AcademyCardState.RELEARNING to RELEARNING_STEP_HARD_MS
            AcademyRating.GOOD, AcademyRating.EASY -> AcademyCardState.REVIEW to daysToMillis(
                nextIntervalDays(nextStability, desiredRetention)
            )
        }
    }

    private fun validateInputs(
        card: FsrsCardSnapshot,
        reviewedAtEpochMs: Long,
        desiredRetention: Double
    ) {
        Fsrs6Parameters.validateDesiredRetention(desiredRetention)
        require(reviewedAtEpochMs >= 0L) { "Timestamp de revisão deve ser não negativo." }
        validateCardState(card)
    }

    private fun validateCardState(card: FsrsCardSnapshot) {
        require(card.stability.isFinite() && card.stability >= 0.0) {
            "Estabilidade inválida: ${card.stability}."
        }
        require(card.difficulty.isFinite()) {
            "Dificuldade inválida: ${card.difficulty}."
        }
        if (card.state == AcademyCardState.NEW) {
            require(
                card.difficulty == 0.0 ||
                    card.difficulty in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY
            ) {
                "Dificuldade inválida para cartão novo: ${card.difficulty}."
            }
        } else {
            require(card.stability > 0.0) {
                "Cartão em estado ${card.state} exige estabilidade positiva."
            }
            require(card.difficulty in Fsrs6Parameters.MIN_DIFFICULTY..Fsrs6Parameters.MAX_DIFFICULTY) {
                "Dificuldade fora dos limites [${Fsrs6Parameters.MIN_DIFFICULTY}, ${Fsrs6Parameters.MAX_DIFFICULTY}]: ${card.difficulty}."
            }
        }
        require(card.reps >= 0) { "Contagem de revisões não pode ser negativa." }
        require(card.lapses >= 0) { "Contagem de lapsos não pode ser negativa." }
        require(card.lastReviewEpochMs == null || card.lastReviewEpochMs >= 0L) {
            "Timestamp da última revisão não pode ser negativo."
        }
        require(card.dueEpochMs >= 0L) { "Timestamp de vencimento não pode ser negativo." }
    }

    private fun computeElapsedDays(lastReviewEpochMs: Long?, nowEpochMs: Long): Double {
        if (lastReviewEpochMs == null) return 0.0
        val deltaMs = max(0L, nowEpochMs - lastReviewEpochMs)
        return deltaMs.toDouble() / MILLIS_PER_DAY
    }

    private fun computePreviousIntervalDays(card: FsrsCardSnapshot): Double {
        val lastReview = card.lastReviewEpochMs ?: return 0.0
        val deltaMs = max(0L, card.dueEpochMs - lastReview)
        return deltaMs.toDouble() / MILLIS_PER_DAY
    }

    private fun daysToMillis(days: Int): Long = days.toLong() * MILLIS_PER_DAY

    companion object {
        const val MILLIS_PER_MINUTE: Long = 60_000L
        const val MILLIS_PER_DAY: Long = 86_400_000L

        const val LEARNING_STEP_AGAIN_MS: Long = 1L * MILLIS_PER_MINUTE
        const val LEARNING_STEP_HARD_NEW_MS: Long = 5L * MILLIS_PER_MINUTE
        const val LEARNING_STEP_GOOD_MS: Long = 10L * MILLIS_PER_MINUTE
        const val RELEARNING_STEP_AGAIN_MS: Long = 10L * MILLIS_PER_MINUTE
        const val RELEARNING_STEP_HARD_MS: Long = 15L * MILLIS_PER_MINUTE
    }
}
