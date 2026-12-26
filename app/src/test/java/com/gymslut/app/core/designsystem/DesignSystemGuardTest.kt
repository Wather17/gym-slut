package com.gymslut.app.core.designsystem

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guarda estática que impede novos usos de widgets Material 3 crus e violações de token
 * dentro de `feature/` e `core/navigation/`.
 * Os wrappers oficiais vivem em `com.gymslut.app.core.designsystem.components`.
 */
class DesignSystemGuardTest {

    private val bannedPatterns = listOf(
        "widget M3 cru" to Regex(
            """\b(Button|OutlinedButton|TextButton|AlertDialog|FilterChip|ModalBottomSheet|""" +
                """OutlinedTextField|TextField|Card|ElevatedCard|OutlinedCard|""" +
                """FloatingActionButton|SmallFloatingActionButton|LargeFloatingActionButton|ExtendedFloatingActionButton|""" +
                """TopAppBar|CenterAlignedTopAppBar|LargeTopAppBar|MediumTopAppBar|""" +
                """NavigationBar|NavigationBarItem|TabRow|ScrollableTabRow|PrimaryTabRow|SecondaryTabRow|""" +
                """Badge|AssistChip|InputChip|SuggestionChip|ElevatedFilterChip)\s*\("""
        ),
        "MaterialTheme.colorScheme" to Regex("""\bMaterialTheme\.colorScheme\b"""),
        "Color(0x...) hardcoded" to Regex("""\bColor\(0x[0-9A-Fa-f]+\)"""),
        "gradiente decorativo" to Regex("""\bBrush\.(linear|vertical|horizontal|radial|sweep)Gradient\b"""),
        ".shadow()" to Regex("""\.shadow\s*\("""),
        "fontSize literal em sp" to Regex("""\bfontSize\s*=\s*\d+(\.\d+)?\.sp\b"""),
        "RoundedCornerShape literal" to Regex("""\bRoundedCornerShape\s*\(""")
    )

    private val ignoreMarkerPattern = Regex("""//\s*ds-ignore:\s*\S+""")

    /**
     * Allowlist temporária zerada desde a Onda 5 (#296) e expandida na #354.
     */
    private val temporaryAllowlist = emptySet<String>()

    @Test
    fun uiFilesDoNotIntroduceBannedMaterialWidgetsOrHardcodedTokens() {
        val violations = mutableListOf<String>()
        val foundAllowed = mutableSetOf<String>()

        resolveScanRoots().forEach { (prefix, root) ->
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { file ->
                    val relativePath = "$prefix/" + file.relativeTo(root).invariantSeparatorsPath
                    val matches = mutableListOf<String>()
                    file.readLines().forEachIndexed { index, line ->
                        val trimmed = line.trim()
                        if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                        if (ignoreMarkerPattern.containsMatchIn(line)) return@forEachIndexed
                        val codeOnly = line.substringBefore("//")
                        bannedPatterns.forEach { (label, regex) ->
                            regex.findAll(codeOnly).forEach { match ->
                                matches += "L${index + 1} $label (${match.value.trim()})"
                            }
                        }
                    }
                    if (matches.isNotEmpty()) {
                        if (relativePath in temporaryAllowlist) {
                            foundAllowed += relativePath
                        } else {
                            violations += "$relativePath:\n  - ${matches.joinToString("\n  - ")}"
                        }
                    }
                }
        }

        assertTrue(
            "Violações do Design System encontradas em feature/ ou core/navigation/:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )

        val staleAllowlist = temporaryAllowlist - foundAllowed
        assertTrue(
            "Remova da allowlist os arquivos já migrados:\n${staleAllowlist.joinToString("\n")}",
            staleAllowlist.isEmpty()
        )
    }

    private fun resolveScanRoots(): List<Pair<String, File>> {
        val specs = listOf(
            "feature" to listOf("src/main/java/com/gymslut/app/feature", "app/src/main/java/com/gymslut/app/feature"),
            "core/navigation" to listOf("src/main/java/com/gymslut/app/core/navigation", "app/src/main/java/com/gymslut/app/core/navigation")
        )
        return specs.map { (prefix, candidates) ->
            val dir = candidates.map(::File).firstOrNull { it.isDirectory }
                ?: error("Diretório $prefix não encontrado a partir de ${File(".").absolutePath}")
            prefix to dir
        }
    }
}
