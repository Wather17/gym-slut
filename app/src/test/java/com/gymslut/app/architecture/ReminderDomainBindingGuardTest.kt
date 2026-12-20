package com.gymslut.app.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReminderDomainBindingGuardTest {

    @Test
    fun everyReminderDomainId_hasEligibilityCheckerAndIntoSetBinding() {
        val root = ArchitectureTestSupport.findRepoRoot()
        val schedulerFile = File(
            root,
            "app/src/main/java/com/gymslut/app/core/notification/ReminderScheduler.kt"
        )
        val moduleFile = File(
            root,
            "app/src/main/java/com/gymslut/app/di/RepositoryModule.kt"
        )
        val notificationDir = File(root, "app/src/main/java/com/gymslut/app/core/notification")

        val schedulerClean = ArchitectureTestSupport.stripKotlinComments(schedulerFile.readText())
        val moduleClean = ArchitectureTestSupport.stripKotlinComments(moduleFile.readText())

        // Extrai apenas as constantes de domínio *_ID definidas dentro de class ReminderManager
        val reminderManagerStart = schedulerClean.indexOf("class ReminderManager")
        assertTrue("class ReminderManager não encontrada em ReminderScheduler.kt.", reminderManagerStart >= 0)
        val reminderManagerSlice = schedulerClean.substring(reminderManagerStart)

        val domainConstants = Regex("""const\s+val\s+([A-Z0-9_]+_ID)\s*=\s*"([^"]+)"""")
            .findAll(reminderManagerSlice)
            .map { it.groupValues[1] to it.groupValues[2] }
            .filterNot { (name, _) -> name.startsWith("EXTRA_") || name.startsWith("CHANNEL_") }
            .toList()

        assertTrue("Nenhuma constante de domínio *_ID encontrada em ReminderManager.", domainConstants.isNotEmpty())

        // Descobre checkers implementando ReminderEligibilityChecker e qual domainKey declaram
        val checkerClassByDomain = mutableMapOf<String, String>()
        notificationDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val clean = ArchitectureTestSupport.stripKotlinComments(file.readText())
                val classMatches = Regex("""class\s+(\w+)[^{]*:\s*ReminderEligibilityChecker\s*\{""")
                    .findAll(clean)
                    .toList()
                classMatches.forEachIndexed { idx, match ->
                    val className = match.groupValues[1]
                    val start = match.range.last
                    val end = classMatches.getOrNull(idx + 1)?.range?.first ?: clean.length
                    val body = clean.substring(start, end)
                    val keyMatch = Regex("""override\s+val\s+domainKey(?:\s*:\s*String)?\s*=\s*(ReminderManager\.\w+|"[^"]+")""")
                        .find(body)
                    if (keyMatch != null) {
                        checkerClassByDomain[keyMatch.groupValues[1]] = className
                    }
                }
            }

        val boundImpls = parseIntoSetCheckerBindings(moduleClean)

        val violations = findMissingBindings(
            domainConstants = domainConstants,
            checkerClassByDomain = checkerClassByDomain,
            boundImpls = boundImpls
        )

        assertTrue(
            buildString {
                appendLine("Domínios de lembrete sem ReminderEligibilityChecker ou binding @IntoSet em RepositoryModule.kt:")
                violations.forEach { appendLine(" - $it") }
                appendLine("Sem @Binds @IntoSet em RepositoryModule.kt, ReminderDispatchWorker avalia eligible = false em silêncio.")
            },
            violations.isEmpty()
        )
    }

    @Test
    fun detector_flagsUnboundReminderDomain() {
        val violations = findMissingBindings(
            domainConstants = listOf("NEW_HABIT_ID" to "new_habit"),
            checkerClassByDomain = emptyMap(),
            boundImpls = emptySet()
        )
        assertTrue(violations.any { it.contains("NEW_HABIT_ID") })
    }

    internal fun parseIntoSetCheckerBindings(moduleSource: String): Set<String> {
        val regex = Regex(
            """@Binds\s+@IntoSet\s+abstract\s+fun\s+\w+\s*\(\s*impl\s*:\s*(\w+)\s*\)\s*:\s*ReminderEligibilityChecker""",
            RegexOption.MULTILINE
        )
        return regex.findAll(moduleSource).map { it.groupValues[1] }.toSet()
    }

    internal fun findMissingBindings(
        domainConstants: List<Pair<String, String>>,
        checkerClassByDomain: Map<String, String>,
        boundImpls: Set<String>
    ): List<String> {
        val violations = mutableListOf<String>()
        for ((constName, constValue) in domainConstants) {
            val checkerClass = checkerClassByDomain["ReminderManager.$constName"]
                ?: checkerClassByDomain["\"$constValue\""]
            if (checkerClass == null) {
                violations += "$constName (\"$constValue\"): nenhum ReminderEligibilityChecker com domainKey correspondente"
            } else if (checkerClass !in boundImpls) {
                violations += "$constName (\"$constValue\"): $checkerClass não possui @Binds @IntoSet em RepositoryModule.kt"
            }
        }
        return violations
    }
}
