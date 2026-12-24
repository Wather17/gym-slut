package com.gymslut.app.core.designsystem

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guarda estática que impede novos usos de widgets Material 3 crus dentro de `feature/`.
 * Os wrappers oficiais vivem em `com.gymslut.app.core.designsystem.components`.
 */
class DesignSystemGuardTest {

    private val rawMaterialWidgetPattern = Regex("""\b(Button|OutlinedButton|TextButton|AlertDialog|FilterChip|ModalBottomSheet)\(""")

    /**
     * Allowlist temporária dos 7 arquivos existentes mapeados na Onda 0 (#291).
     * Cada onda subsequente (1, 4 e 5) deve remover seus respectivos arquivos desta lista.
     */
    private val temporaryAllowlist = setOf(
        "feature/meals/MealTodaySummary.kt",
        "feature/academy/AcademyStudyScreen.kt",
        "feature/catalog/CatalogMediaComponents.kt",
        "feature/catalog/EquipmentDetailSheet.kt",
        "feature/catalog/ExerciseReferenceSheet.kt",
        "feature/bodyweight/BodyWeightScreen.kt",
        "feature/health/HealthConnectPrivacyRationaleActivity.kt"
    )

    @Test
    fun featureFilesDoNotIntroduceNewRawMaterialWidgets() {
        val featureRoot = resolveFeatureRoot()
        val violations = mutableListOf<String>()
        val foundAllowed = mutableSetOf<String>()

        featureRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val relativePath = "feature/" + file.relativeTo(featureRoot).invariantSeparatorsPath
                val content = file.readText()
                val matches = rawMaterialWidgetPattern.findAll(content).map { it.value }.distinct().toList()
                if (matches.isNotEmpty()) {
                    if (relativePath in temporaryAllowlist) {
                        foundAllowed += relativePath
                    } else {
                        violations += "$relativePath usa ${matches.joinToString(", ")}"
                    }
                }
            }

        assertTrue(
            "Novos widgets Material 3 crus encontrados em feature/:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )

        val staleAllowlist = temporaryAllowlist - foundAllowed
        assertTrue(
            "Remova da allowlist os arquivos já migrados:\n${staleAllowlist.joinToString("\n")}",
            staleAllowlist.isEmpty()
        )
    }

    private fun resolveFeatureRoot(): File {
        val candidates = listOf(
            File("src/main/java/com/gymslut/app/feature"),
            File("app/src/main/java/com/gymslut/app/feature")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Diretório feature não encontrado a partir de ${File(".").absolutePath}")
    }
}
