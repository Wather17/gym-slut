package com.gymslut.app.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupCoverageGuardTest {

    private val excludedEntities: Map<String, String> = mapOf(
        "UsageEventEntity" to "A telemetria fica local neste issue; #276 adiciona inclusão opcional ao backup."
    )

    @Test
    fun allDatabaseEntities_areCoveredByBackupDaoOrExplicitlyExcluded() {
        val root = ArchitectureTestSupport.findRepoRoot()
        val dbFile = File(
            root,
            "app/src/main/java/com/gymslut/app/data/local/GymSlutDatabase.kt"
        )
        val backupDaoFile = File(
            root,
            "app/src/main/java/com/gymslut/app/data/local/dao/BackupDao.kt"
        )
        val backupDaoSource = ArchitectureTestSupport.stripKotlinComments(backupDaoFile.readText())
        val entityNames = ArchitectureTestSupport.parseDatabaseEntities(dbFile.readText())
        assertTrue("Nenhuma @Entity encontrada em @Database(entities = [...]) de GymSlutDatabase.kt.", entityNames.isNotEmpty())
        val violations = findUncoveredEntities(
            entitySimpleNames = entityNames,
            backupDaoSource = backupDaoSource,
            excluded = excludedEntities
        )

        assertTrue(
            buildString {
                appendLine("Entidades Room sem cobertura verificada em BackupDao:")
                violations.forEach { appendLine(" - $it") }
                appendLine(
                    "Atualize BackupDao.kt (DatabaseBackupSnapshot, readFullSnapshot e replaceAllData) " +
                        "e BackupPayload.kt/BackupManager.kt, ou registre a exclusão justificada em " +
                        "BackupCoverageGuardTest.excludedEntities."
                )
            },
            violations.isEmpty()
        )
    }

    @Test
    fun detector_flagsMissingEntityInReplaceAllDataOrSnapshot() {
        val fakeDao = """
            data class DatabaseBackupSnapshot(
                val known: List<KnownEntity>
            )
            suspend fun replaceAllData(known: List<KnownEntity>) {}
        """.trimIndent()

        val uncovered = findUncoveredEntities(
            entitySimpleNames = setOf("KnownEntity", "NewEntity"),
            backupDaoSource = fakeDao,
            excluded = emptyMap()
        )
        assertTrue(uncovered.any { it.contains("NewEntity") })
        assertTrue(uncovered.none { it.contains("KnownEntity") })
    }

    internal fun findUncoveredEntities(
        entitySimpleNames: Set<String>,
        backupDaoSource: String,
        excluded: Map<String, String>
    ): List<String> {
        val snapshotBody = extractBalancedSection(backupDaoSource, "data class DatabaseBackupSnapshot(")
        val replaceBody = extractBalancedSection(backupDaoSource, "suspend fun replaceAllData(")
        val violations = mutableListOf<String>()

        for (entity in entitySimpleNames.sorted()) {
            val exclusionReason = excluded[entity]
            if (exclusionReason != null) {
                if (exclusionReason.isBlank()) {
                    violations += "$entity (excluída sem justificativa)"
                }
                continue
            }
            val typePattern = Regex("""\b${Regex.escape(entity)}\b""")
            val inSnapshot = typePattern.containsMatchIn(snapshotBody)
            val inReplace = typePattern.containsMatchIn(replaceBody)
            if (!inSnapshot || !inReplace) {
                val missing = buildList {
                    if (!inSnapshot) add("DatabaseBackupSnapshot")
                    if (!inReplace) add("replaceAllData")
                }.joinToString(" e ")
                violations += "$entity (ausente em $missing)"
            }
        }
        return violations
    }

    private fun extractBalancedSection(source: String, marker: String): String {
        val start = source.indexOf(marker)
        if (start < 0) return ""
        val openIdx = source.indexOf('(', start)
        if (openIdx < 0) return ""
        var depth = 0
        for (i in openIdx until source.length) {
            when (source[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return source.substring(openIdx, i + 1)
                }
            }
        }
        return ""
    }
}
