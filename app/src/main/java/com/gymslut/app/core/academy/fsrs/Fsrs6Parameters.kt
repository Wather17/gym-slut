package com.gymslut.app.core.academy.fsrs

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Parâmetros do algoritmo FSRS-6 (vetor oficial de 21 pesos w[0]..w[20]).
 */
data class Fsrs6Parameters(
    val weights: List<Double> = DEFAULT_WEIGHTS
) {
    init {
        validateWeights(weights)
    }

    val decay: Double = -weights[20]
    val factor: Double = Math.pow(0.9, 1.0 / decay) - 1.0

    fun toJson(): String = json.encodeToString(DoubleListSerializer, weights)

    companion object {
        const val SCHEDULER_VERSION: String = "fsrs-6"
        const val PARAMETER_COUNT: Int = 21

        const val MIN_DESIRED_RETENTION: Double = 0.70
        const val MAX_DESIRED_RETENTION: Double = 0.97
        const val DEFAULT_DESIRED_RETENTION: Double = 0.90

        const val MIN_DIFFICULTY: Double = 1.0
        const val MAX_DIFFICULTY: Double = 10.0
        const val MIN_STABILITY: Double = 0.001
        const val MAX_INTERVAL_DAYS: Int = 36_500

        /**
         * 21 pesos padrão oficiais do FSRS-6 (open-spaced-repetition/FSRS-Kotlin & py-fsrs).
         */
        val DEFAULT_WEIGHTS: List<Double> = listOf(
            0.212,
            1.2931,
            2.3065,
            8.2956,
            6.4133,
            0.8334,
            3.0194,
            0.001,
            1.8722,
            0.1666,
            0.796,
            1.4835,
            0.0614,
            0.2629,
            1.6483,
            0.6014,
            1.8729,
            0.5425,
            0.0912,
            0.0658,
            0.1542
        )

        val LOWER_BOUNDS: List<Double> = listOf(
            MIN_STABILITY,
            MIN_STABILITY,
            MIN_STABILITY,
            MIN_STABILITY,
            1.0,
            0.001,
            0.001,
            0.001,
            0.0,
            0.0,
            0.001,
            0.001,
            0.001,
            0.001,
            0.0,
            0.0,
            1.0,
            0.0,
            0.0,
            0.0,
            0.1
        )

        val UPPER_BOUNDS: List<Double> = listOf(
            100.0,
            100.0,
            100.0,
            100.0,
            10.0,
            4.0,
            4.0,
            0.75,
            4.5,
            0.8,
            3.5,
            5.0,
            0.25,
            0.9,
            4.0,
            1.0,
            6.0,
            2.0,
            2.0,
            0.8,
            0.8
        )

        private val json = Json { ignoreUnknownKeys = false }
        private val DoubleListSerializer = ListSerializer(Double.serializer())

        val DEFAULT: Fsrs6Parameters = Fsrs6Parameters(DEFAULT_WEIGHTS)
        val DEFAULT_PARAMETERS_JSON: String = DEFAULT.toJson()

        fun validateWeights(weights: List<Double>) {
            require(weights.size == PARAMETER_COUNT) {
                "FSRS-6 exige exatamente $PARAMETER_COUNT parâmetros, recebido ${weights.size}."
            }
            weights.forEachIndexed { index, value ->
                require(value.isFinite()) {
                    "Parâmetro FSRS-6 w[$index] deve ser finito."
                }
                val min = LOWER_BOUNDS[index]
                val max = UPPER_BOUNDS[index]
                require(value in min..max) {
                    "Parâmetro FSRS-6 w[$index]=$value fora dos limites [$min, $max]."
                }
            }
        }

        fun validateDesiredRetention(desiredRetention: Double) {
            require(desiredRetention.isFinite()) {
                "Retenção desejada deve ser finita."
            }
            require(desiredRetention in MIN_DESIRED_RETENTION..MAX_DESIRED_RETENTION) {
                "Retenção desejada ($desiredRetention) fora do intervalo [$MIN_DESIRED_RETENTION, $MAX_DESIRED_RETENTION]."
            }
        }

        fun fromJson(raw: String): Fsrs6Parameters {
            val decoded = json.decodeFromString(DoubleListSerializer, raw)
            return Fsrs6Parameters(decoded)
        }

        fun fromJsonOrNull(raw: String): Fsrs6Parameters? = runCatching { fromJson(raw) }.getOrNull()
    }
}
