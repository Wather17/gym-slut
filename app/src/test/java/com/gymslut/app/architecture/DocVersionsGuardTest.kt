package com.gymslut.app.architecture

import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.FoodSeedData
import com.gymslut.app.data.model.BackupPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DocVersionsGuardTest {

    @Test
    fun architectureDocSummaryVersions_matchSourceConstants() {
        val root = ArchitectureTestSupport.findRepoRoot()
        val docText = File(root, "docs/ARCHITECTURE.md").readText()
        val dbText = File(root, "app/src/main/java/com/gymslut/app/data/local/GymSlutDatabase.kt").readText()

        val roomVersion = ArchitectureTestSupport.parseDatabaseVersion(dbText)
        val backupVersion = BackupPayload.CURRENT_SCHEMA_VERSION
        val catalogSeedVersion = CatalogSeedData.SEED_VERSION
        val foodSeedVersion = FoodSeedData.SEED_VERSION

        val mismatches = compareVersions(
            docText = docText,
            expectedRoomVersion = roomVersion,
            expectedBackupVersion = backupVersion,
            expectedCatalogSeedVersion = catalogSeedVersion,
            expectedFoodSeedVersion = foodSeedVersion
        )

        assertTrue(
            buildString {
                appendLine("Versões em docs/ARCHITECTURE.md divergem das constantes reais:")
                mismatches.forEach { appendLine(" - $it") }
                appendLine("Atualize as linhas-resumo correspondentes em docs/ARCHITECTURE.md.")
            },
            mismatches.isEmpty()
        )
    }

    @Test
    fun comparator_detectsStaleDocVersion() {
        val staleDoc = """
            ### Banco Room (`gym_slut.db`, `version = 18`)
            ### Backup e Restauração Portátil (`.zip` `schemaVersion = 18` e `.json` legado)
            - `CatalogSeedData` (`SEED_VERSION = 6`) e `FoodSeedData` (`SEED_VERSION = 1`).
        """.trimIndent()
        val mismatches = compareVersions(staleDoc, 19, 19, 7, 2)
        assertEquals(4, mismatches.size)
        assertNotNull(mismatches.firstOrNull { it.contains("Room") })
    }

    internal fun compareVersions(
        docText: String,
        expectedRoomVersion: Int,
        expectedBackupVersion: Int,
        expectedCatalogSeedVersion: Int,
        expectedFoodSeedVersion: Int
    ): List<String> {
        val checks = listOf(
            "Room (### Banco Room)" to (
                Regex("""###\s+Banco Room\s*\(`gym_slut\.db`,\s*`version\s*=\s*(\d+)`\)""") to expectedRoomVersion
                ),
            "Backup (### Backup e Restauração Portátil)" to (
                Regex("""###\s+Backup e Restauração Portátil\s*\(`\.zip`\s*`schemaVersion\s*=\s*(\d+)`""") to expectedBackupVersion
                ),
            "CatalogSeedData.SEED_VERSION" to (
                Regex("""`CatalogSeedData`\s*\(`SEED_VERSION\s*=\s*(\d+)`\)""") to expectedCatalogSeedVersion
                ),
            "FoodSeedData.SEED_VERSION" to (
                Regex("""`FoodSeedData`\s*\(`SEED_VERSION\s*=\s*(\d+)`\)""") to expectedFoodSeedVersion
                )
        )

        val mismatches = mutableListOf<String>()
        for ((label, pair) in checks) {
            val (regex, expected) = pair
            val found = regex.find(docText)?.groupValues?.get(1)?.toIntOrNull()
            if (found == null) {
                mismatches += "$label: linha-resumo não encontrada em docs/ARCHITECTURE.md (esperado $expected)"
            } else if (found != expected) {
                mismatches += "$label: doc=$found, código=$expected"
            }
        }
        return mismatches
    }
}
