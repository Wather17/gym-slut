package com.gymslut.app.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ClockProviderGuardTest {

    // Allowlist mínima e justificada de ocorrências fora de lógica de negócio.
    private val allowedPaths = setOf(
        // Implementações oficiais dos providers de tempo/data
        "app/src/main/java/com/gymslut/app/core/time/CurrentDateProvider.kt",
        "app/src/main/java/com/gymslut/app/core/time/CurrentTimeProvider.kt",
        // TTL técnico de limpeza de cache temporário de câmera (não é data de negócio)
        "app/src/main/java/com/gymslut/app/core/media/CatalogMediaStorage.kt",
        // Fallback default de assinatura SigV4 e relógio injetável de CloudBackupManager
        "app/src/main/java/com/gymslut/app/core/cloud/AwsSigV4Signer.kt",
        "app/src/main/java/com/gymslut/app/core/cloud/CloudBackupManager.kt",
        // Valores default em parâmetros/entidades quando o caller não injeta timestamp explícito
        "app/src/main/java/com/gymslut/app/data/local/entity/MealPlanEntities.kt",
        "app/src/main/java/com/gymslut/app/data/local/entity/FoodPriceEntity.kt",
        "app/src/main/java/com/gymslut/app/data/repository/BackupManager.kt",
        "app/src/main/java/com/gymslut/app/data/repository/MealPlanRepository.kt",
        "app/src/main/java/com/gymslut/app/data/repository/PlanRepository.kt",
        "app/src/main/java/com/gymslut/app/data/repository/SessionRepository.kt",
        "app/src/main/java/com/gymslut/app/data/repository/FoodPriceRepository.kt"
    )

    private val forbiddenCallRegex = Regex("""\b(LocalDate\.now|Instant\.now|System\.currentTimeMillis)\s*\(""")

    @Test
    fun mainSources_doNotIntroduceDirectSystemClockCalls() {
        val root = ArchitectureTestSupport.findRepoRoot()
        val mainJavaDir = File(root, "app/src/main/java/com/gymslut/app")
        val violations = mutableListOf<String>()

        mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relPath = file.relativeTo(root).invariantSeparatorsPath
                if (relPath in allowedPaths) return@forEach
                val found = findForbiddenClockCalls(file.readText())
                found.forEach { (lineNo, call) ->
                    violations += "$relPath:$lineNo -> $call"
                }
            }

        assertTrue(
            buildString {
                appendLine("Chamadas diretas ao relógio do sistema fora dos providers/allowlist:")
                violations.sorted().forEach { appendLine(" - $it") }
                appendLine("Injete CurrentDateProvider / CurrentTimeProvider para manter compatibilidade com testes e Debug time-travel.")
            },
            violations.isEmpty()
        )
    }

    @Test
    fun detector_ignoresCommentsAndFlagsRealClockCalls() {
        val sample = """
            // LocalDate.now() em comentário não deve disparar
            /* System.currentTimeMillis() em bloco também não */
            fun bad() = Instant.now()
        """.trimIndent()
        val hits = findForbiddenClockCalls(sample)
        assertTrue(hits.size == 1 && hits.single().second.startsWith("Instant.now"))
    }

    internal fun findForbiddenClockCalls(source: String): List<Pair<Int, String>> {
        val stripped = ArchitectureTestSupport.stripKotlinComments(source)
        val hits = mutableListOf<Pair<Int, String>>()
        stripped.lines().forEachIndexed { index, line ->
            forbiddenCallRegex.findAll(line).forEach { match ->
                hits += (index + 1) to match.value
            }
        }
        return hits
    }
}
