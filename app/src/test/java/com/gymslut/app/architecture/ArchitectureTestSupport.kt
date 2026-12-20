package com.gymslut.app.architecture

import java.io.File

internal object ArchitectureTestSupport {

    fun findRepoRoot(startDir: File = File(System.getProperty("user.dir") ?: ".")): File {
        var current: File? = startDir.canonicalFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").isFile &&
                File(current, "app/src/main").isDirectory
            ) {
                return current
            }
            current = current.parentFile
        }
        error(
            "Não foi possível localizar a raiz do repositório (settings.gradle.kts) " +
                "a partir de '${startDir.absolutePath}'."
        )
    }

    /**
     * Remove comentários de linha (`// ...`) e de bloco (`/* ... */`), preservando quebras de linha
     * para manter números de linha fiéis nas mensagens de falha.
     */
    fun stripKotlinComments(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        var inString = false
        var inTripleString = false
        var inLineComment = false
        var inBlockComment = false

        while (i < source.length) {
            val ch = source[i]
            val next = source.getOrNull(i + 1)

            when {
                inLineComment -> {
                    if (ch == '\n') {
                        inLineComment = false
                        out.append('\n')
                    }
                    i++
                }
                inBlockComment -> {
                    if (ch == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                    } else {
                        if (ch == '\n') out.append('\n')
                        i++
                    }
                }
                inTripleString -> {
                    if (ch == '"' && source.startsWith("\"\"\"", i)) {
                        inTripleString = false
                        out.append("\"\"\"")
                        i += 3
                    } else {
                        out.append(ch)
                        i++
                    }
                }
                inString -> {
                    if (ch == '\\' && next != null) {
                        out.append(ch).append(next)
                        i += 2
                    } else {
                        if (ch == '"') inString = false
                        out.append(ch)
                        i++
                    }
                }
                else -> {
                    when {
                        ch == '/' && next == '/' -> {
                            inLineComment = true
                            i += 2
                        }
                        ch == '/' && next == '*' -> {
                            inBlockComment = true
                            i += 2
                        }
                        ch == '"' && source.startsWith("\"\"\"", i) -> {
                            inTripleString = true
                            out.append("\"\"\"")
                            i += 3
                        }
                        ch == '"' -> {
                            inString = true
                            out.append(ch)
                            i++
                        }
                        else -> {
                            out.append(ch)
                            i++
                        }
                    }
                }
            }
        }
        return out.toString()
    }

    /**
     * Extrai os nomes simples das entidades declaradas em `@Database(entities = [...])`.
     */
    fun parseDatabaseEntities(dbSource: String): Set<String> {
        val clean = stripKotlinComments(dbSource)
        val match = Regex("""@Database\s*\((.*?)\)\s*(?:@|\babstract\b)""", RegexOption.DOT_MATCHES_ALL)
            .find(clean)
            ?: error("Anotação @Database não encontrada em GymSlutDatabase.kt.")
        val entitiesBlock = Regex("""entities\s*=\s*\[([^\]]*)\]""", RegexOption.DOT_MATCHES_ALL)
            .find(match.groupValues[1])
            ?.groupValues?.get(1)
            ?: error("Parâmetro entities = [...] não encontrado em @Database.")
        return Regex("""\b([A-Z]\w*)::class\b""")
            .findAll(entitiesBlock)
            .map { it.groupValues[1] }
            .toSet()
    }

    /**
     * Extrai a versão declarada em `@Database(..., version = N, ...)`.
     */
    fun parseDatabaseVersion(dbSource: String): Int {
        val clean = stripKotlinComments(dbSource)
        val match = Regex("""@Database\s*\((.*?)\)\s*(?:@|\babstract\b)""", RegexOption.DOT_MATCHES_ALL)
            .find(clean)
            ?: error("Anotação @Database não encontrada em GymSlutDatabase.kt.")
        return Regex("""\bversion\s*=\s*(\d+)""")
            .find(match.groupValues[1])
            ?.groupValues?.get(1)
            ?.toIntOrNull()
            ?: error("Parâmetro version = N não encontrado em @Database.")
    }
}
