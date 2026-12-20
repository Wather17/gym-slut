package com.gymslut.app.core.gamification

/**
 * Curva de nível progressiva, determinística e estritamente monotônica em aritmética inteira (`Long`).
 *
 * - Nível 1 inicia em `0 XP`.
 * - Custo para avançar do nível `L` para `L + 1`: `100 + (L - 1) * 50` XP
 *   (ex.: N1→N2: 100, N2→N3: 150, N3→N4: 200, N4→N5: 250).
 * - Fórmula fechada acumulada para atingir o nível `L`:
 *   `minXpForLevel(L) = 25 * (L - 1) * (L + 2)` (em `Long`, sem arredondamento de ponto flutuante).
 */
object GamificationLevelCurve {
    const val BASE_LEVEL_XP: Long = 100L
    const val LEVEL_STEP_XP: Long = 50L
    const val MAX_LEVEL: Int = 10_000

    fun minXpForLevel(level: Int): Long {
        val clamped = level.coerceIn(1, MAX_LEVEL).toLong()
        val steps = clamped - 1L
        return BASE_LEVEL_XP * steps + LEVEL_STEP_XP * (steps * (steps - 1L) / 2L)
    }

    fun xpRequiredToAdvance(level: Int): Long {
        val clamped = level.coerceIn(1, MAX_LEVEL).toLong()
        return BASE_LEVEL_XP + (clamped - 1L) * LEVEL_STEP_XP
    }

    fun rankTierForLevel(level: Int): GamificationRankTier {
        val clamped = level.coerceIn(1, MAX_LEVEL)
        return GamificationRankTier.entries.last { clamped >= it.minLevel }
    }

    fun evaluate(rawTotalXp: Long): GamificationLevelProgress {
        val totalXp = rawTotalXp.coerceAtLeast(0L)
        val maxLevelMinXp = minXpForLevel(MAX_LEVEL)

        if (totalXp >= maxLevelMinXp) {
            return GamificationLevelProgress(
                level = MAX_LEVEL,
                totalXp = totalXp,
                currentLevelMinXp = maxLevelMinXp,
                nextLevelMinXp = maxLevelMinXp,
                xpIntoLevel = totalXp - maxLevelMinXp,
                xpRequiredForNextLevel = 0L,
                progressFraction = 1f,
                rankTier = rankTierForLevel(MAX_LEVEL)
            )
        }

        // Busca binária inteira evita imprecisão de sqrt() em valores altos de XP.
        var low = 1
        var high = MAX_LEVEL
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (minXpForLevel(mid) <= totalXp) {
                low = mid
            } else {
                high = mid - 1
            }
        }

        val currentMin = minXpForLevel(low)
        val nextMin = minXpForLevel(low + 1)
        val intoLevel = (totalXp - currentMin).coerceAtLeast(0L)
        val required = (nextMin - currentMin).coerceAtLeast(1L)
        val fraction = (intoLevel.toDouble() / required.toDouble()).toFloat().coerceIn(0f, 1f)

        return GamificationLevelProgress(
            level = low,
            totalXp = totalXp,
            currentLevelMinXp = currentMin,
            nextLevelMinXp = nextMin,
            xpIntoLevel = intoLevel,
            xpRequiredForNextLevel = required,
            progressFraction = fraction,
            rankTier = rankTierForLevel(low)
        )
    }
}
