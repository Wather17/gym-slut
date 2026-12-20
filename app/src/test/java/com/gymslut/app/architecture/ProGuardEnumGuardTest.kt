package com.gymslut.app.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProGuardEnumGuardTest {

    private val nonEnumValueOfOwners = setOf("BigDecimal", "Integer", "Long", "Double", "Float", "Boolean", "String", "Short", "Byte")

    @Test
    fun allPersistedAndValueOfEnums_haveProGuardKeepClassMembersRule() {
        val root = ArchitectureTestSupport.findRepoRoot()
        val mainJavaDir = File(root, "app/src/main/java/com/gymslut/app")
        val proguardText = File(root, "app/proguard-rules.pro").readText()
        val keptEnums = parseKeptEnumFqns(proguardText)

        // Mapeia SimpleName -> FQNs de todos os enums declarados em app/src/main/java
        val enumFqnsBySimpleName = mutableMapOf<String, MutableSet<String>>()
        mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val clean = ArchitectureTestSupport.stripKotlinComments(file.readText())
                val pkg = Regex("""(?m)^package\s+([\w.]+)""").find(clean)?.groupValues?.get(1) ?: return@forEach
                Regex("""\benum\s+class\s+(\w+)""").findAll(clean).forEach { match ->
                    val name = match.groupValues[1]
                    enumFqnsBySimpleName.getOrPut(name) { mutableSetOf() }.add("$pkg.$name")
                }
            }

        val requiredEnumFqns = linkedSetOf<String>()

        // 1. Enums importados em Converters.kt e BackupPayload.kt
        listOf(
            "app/src/main/java/com/gymslut/app/data/local/Converters.kt",
            "app/src/main/java/com/gymslut/app/data/model/BackupPayload.kt"
        ).forEach { relPath ->
            val clean = ArchitectureTestSupport.stripKotlinComments(File(root, relPath).readText())
            Regex("""(?m)^import\s+([\w.]+)""").findAll(clean).forEach { match ->
                val fqn = match.groupValues[1]
                val simple = fqn.substringAfterLast('.')
                if (enumFqnsBySimpleName[simple]?.contains(fqn) == true) {
                    requiredEnumFqns += fqn
                }
            }
        }

        // 2. Enums lidos via <Enum>.valueOf(...) em qualquer fonte de produção
        val valueOfRegex = Regex("""\b([A-Z]\w*)\.valueOf\s*\(""")
        mainJavaDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val clean = ArchitectureTestSupport.stripKotlinComments(file.readText())
                val imports = Regex("""(?m)^import\s+([\w.]+)""").findAll(clean)
                    .map { it.groupValues[1] }
                    .associateBy { it.substringAfterLast('.') }
                val pkg = Regex("""(?m)^package\s+([\w.]+)""").find(clean)?.groupValues?.get(1).orEmpty()

                valueOfRegex.findAll(clean).forEach { match ->
                    val simple = match.groupValues[1]
                    if (simple in nonEnumValueOfOwners) return@forEach
                    val candidates = enumFqnsBySimpleName[simple] ?: return@forEach
                    val resolved = imports[simple]?.takeIf { it in candidates }
                        ?: "$pkg.$simple".takeIf { it in candidates }
                        ?: candidates.singleOrNull()
                    if (resolved != null) {
                        requiredEnumFqns += resolved
                    }
                }
            }

        val missing = requiredEnumFqns.filterNot { it in keptEnums }.sorted()
        assertTrue(
            buildString {
                appendLine("Enums persistidos ou usados com .valueOf() sem regra -keepclassmembers em app/proguard-rules.pro:")
                missing.forEach { appendLine(" - $it") }
                appendLine("Adicione em app/proguard-rules.pro:")
                missing.forEach {
                    appendLine("-keepclassmembers enum $it { public static **[] values(); public static ** valueOf(java.lang.String); }")
                }
            },
            missing.isEmpty()
        )
    }

    @Test
    fun parser_extractsOnlyCompleteEnumKeepRules() {
        val sample = """
            -keepclassmembers enum com.gymslut.app.Foo {
                public static **[] values();
                public static ** valueOf(java.lang.String);
            }
            -keepclassmembers enum com.gymslut.app.Incomplete {
                public static **[] values();
            }
        """.trimIndent()
        val kept = parseKeptEnumFqns(sample)
        assertTrue("com.gymslut.app.Foo" in kept)
        assertTrue("com.gymslut.app.Incomplete" !in kept)
    }

    internal fun parseKeptEnumFqns(proguardContent: String): Set<String> {
        val blockRegex = Regex(
            """-keepclassmembers\s+enum\s+([\w.$]+)\s*\{([^}]*)\}""",
            setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL)
        )
        return blockRegex.findAll(proguardContent)
            .filter { match ->
                val body = match.groupValues[2]
                body.contains("values()") && body.contains("valueOf(java.lang.String)")
            }
            .map { it.groupValues[1] }
            .toSet()
    }
}
