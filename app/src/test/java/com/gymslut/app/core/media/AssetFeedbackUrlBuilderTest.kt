package com.gymslut.app.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class AssetFeedbackUrlBuilderTest {

    @Test
    fun isValidDefaultImageKey_acceptsOnlySafeLowercaseAlnumAndUnderscore() {
        assertTrue(AssetFeedbackUrlBuilder.isValidDefaultImageKey("eq_leg_press_45"))
        assertTrue(AssetFeedbackUrlBuilder.isValidDefaultImageKey("ex_supino_reto_01"))
        assertTrue(AssetFeedbackUrlBuilder.isValidDefaultImageKey("a"))
        assertTrue(AssetFeedbackUrlBuilder.isValidDefaultImageKey("12345"))

        val invalidKeys = listOf(
            null,
            "",
            "   ",
            "Eq_Leg_Press",
            "eq-leg-press",
            "../secret",
            "subdir/eq_leg",
            "subdir\\eq_leg",
            "eq_leg press",
            "eq_leg?x=1",
            "eq_leg#frag",
            "eq_supino_é",
            "eq_leg.webp"
        )
        invalidKeys.forEach { key ->
            assertFalse("Chave deveria ser rejeitada: '$key'", AssetFeedbackUrlBuilder.isValidDefaultImageKey(key))
        }
    }

    @Test
    fun buildAssetBlobUrl_pointsToMainDrawableNodpiWebpAndRejectsInvalidKeys() {
        assertEquals(
            "https://github.com/Wather17/gym-slut/blob/main/app/src/main/res/drawable-nodpi/eq_leg_press_45.webp",
            AssetFeedbackUrlBuilder.buildAssetBlobUrl("eq_leg_press_45")
        )

        assertThrows(IllegalArgumentException::class.java) {
            AssetFeedbackUrlBuilder.buildAssetBlobUrl("../etc/passwd")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AssetFeedbackUrlBuilder.buildAssetBlobUrl("")
        }
    }

    @Test
    fun buildIssueUrl_encodesUtf8AccentsSymbolsAndNewlinesWithPercent20Spaces() {
        val report = AssetFeedbackReport(
            itemName = "Banco Reto + Barra (45°) — Peito & Tríceps",
            itemType = AssetFeedbackItemType.EQUIPMENT,
            defaultImageKey = "eq_banco_reto_barra",
            reason = AssetFeedbackReason.WEIRD_MECHANICS,
            appVersion = "1.4.2-beta",
            comment = "Linha 1: cabo impossível com tensão = 100%?\nLinha 2: pegada #estranha & ângulo/corte + pé fora."
        )

        val url = AssetFeedbackUrlBuilder.buildIssueUrl(report)

        assertTrue(url.startsWith("https://github.com/Wather17/gym-slut/issues/new?template=asset-feedback.yml&"))
        assertFalse("URL não deve conter espaços crus", url.contains(" "))
        assertFalse("URL deve usar %20 em vez de + para espaços", url.contains("+"))
        assertTrue("Sinal '+' literal deve ser codificado como %2B", url.contains("%2B"))
        assertTrue("Quebra de linha deve ser codificada como %0A", url.contains("%0A"))

        val params = parseQueryParams(url)
        assertEquals("asset-feedback.yml", params["template"])
        assertEquals(
            "[Asset] Banco Reto + Barra (45°) — Peito & Tríceps (eq_banco_reto_barra)",
            params["title"]
        )
        assertEquals("Banco Reto + Barra (45°) — Peito & Tríceps", params["item_name"])
        assertEquals("equipment", params["item_type"])
        assertEquals("eq_banco_reto_barra", params["default_image_key"])
        assertEquals(
            "https://github.com/Wather17/gym-slut/blob/main/app/src/main/res/drawable-nodpi/eq_banco_reto_barra.webp",
            params["asset_path"]
        )
        assertEquals("Mecânica/aparelho estranho", params["reason"])
        assertEquals("1.4.2-beta", params["app_version"])
        assertEquals(
            "Linha 1: cabo impossível com tensão = 100%?\nLinha 2: pegada #estranha & ângulo/corte + pé fora.",
            params["comment"]
        )
    }

    @Test
    fun buildIssueUrl_truncatesCommentsOver500CharsAndNormalizesCrlf() {
        val rawComment = "  " + "á".repeat(498) + "\r\n" + "z".repeat(120) + "  "
        val report = AssetFeedbackReport(
            itemName = "Puxada Frontal",
            itemType = AssetFeedbackItemType.EXERCISE,
            defaultImageKey = "ex_puxada_frontal",
            reason = AssetFeedbackReason.WEIRD_POSTURE,
            appVersion = "1.0.0",
            comment = rawComment
        )

        val url = AssetFeedbackUrlBuilder.buildIssueUrl(report)
        val params = parseQueryParams(url)
        val decodedComment = params.getValue("comment")

        assertEquals(AssetFeedbackUrlBuilder.MAX_COMMENT_LENGTH, decodedComment.length)
        assertEquals("á".repeat(498) + "\nz", decodedComment)
        assertEquals("exercise", params["item_type"])
    }

    @Test
    fun buildIssueUrl_omitsOptionalBlankParamsAndFallsBackBlankItemNameToKey() {
        val report = AssetFeedbackReport(
            itemName = "   ",
            itemType = AssetFeedbackItemType.EXERCISE,
            defaultImageKey = "ex_agachamento_livre",
            reason = AssetFeedbackReason.AMBIGUOUS_ITEM,
            appVersion = "  ",
            comment = "   \n  "
        )

        val url = AssetFeedbackUrlBuilder.buildIssueUrl(report)
        val params = parseQueryParams(url)

        assertEquals("ex_agachamento_livre", params["item_name"])
        assertEquals("[Asset] ex_agachamento_livre (ex_agachamento_livre)", params["title"])
        assertNull(params["app_version"])
        assertNull(params["comment"])
    }

    @Test
    fun buildIssueUrl_andBuildMarkdownReport_rejectInvalidDefaultImageKey() {
        val invalidReport = AssetFeedbackReport(
            itemName = "Foto Privada",
            itemType = AssetFeedbackItemType.EQUIPMENT,
            defaultImageKey = "/data/user/0/com.gymslut.app/files/private.jpg",
            reason = AssetFeedbackReason.OTHER,
            appVersion = "1.0.0"
        )

        assertThrows(IllegalArgumentException::class.java) {
            AssetFeedbackUrlBuilder.buildIssueUrl(invalidReport)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AssetFeedbackUrlBuilder.buildMarkdownReport(invalidReport)
        }
    }

    @Test
    fun buildMarkdownReport_formatsAllFieldsAndTruncatesLongComment() {
        val longComment = "x".repeat(600)
        val report = AssetFeedbackReport(
            itemName = "Crucifixo Inclinado",
            itemType = AssetFeedbackItemType.EXERCISE,
            defaultImageKey = "ex_crucifixo_inclinado",
            reason = AssetFeedbackReason.CROP_OR_LEGIBILITY,
            appVersion = "2.1.0",
            comment = longComment
        )

        val markdown = AssetFeedbackUrlBuilder.buildMarkdownReport(report)

        assertTrue(markdown.contains("### Reporte de imagem embutida — Crucifixo Inclinado"))
        assertTrue(markdown.contains("- **Item:** Crucifixo Inclinado"))
        assertTrue(markdown.contains("- **Tipo:** exercise (Exercício)"))
        assertTrue(markdown.contains("`ex_crucifixo_inclinado`"))
        assertTrue(
            markdown.contains(
                "https://github.com/Wather17/gym-slut/blob/main/app/src/main/res/drawable-nodpi/ex_crucifixo_inclinado.webp"
            )
        )
        assertTrue(markdown.contains("- **Motivo:** Corte/legibilidade"))
        assertTrue(markdown.contains("- **Versão do app:** 2.1.0"))
        assertTrue(markdown.contains("**Comentário:**"))
        assertTrue(markdown.contains("x".repeat(500)))
        assertFalse(markdown.contains("x".repeat(501)))
        assertTrue(markdown.contains("https://github.com/Wather17/gym-slut/issues/new?template=asset-feedback.yml"))
    }

    @Test
    fun buildMarkdownReport_handlesBlankCommentAndBlankVersionGracefully() {
        val report = AssetFeedbackReport(
            itemName = "Polia Alta",
            itemType = AssetFeedbackItemType.EQUIPMENT,
            defaultImageKey = "eq_polia_alta",
            reason = AssetFeedbackReason.OTHER,
            appVersion = "",
            comment = ""
        )

        val markdown = AssetFeedbackUrlBuilder.buildMarkdownReport(report)

        assertTrue(markdown.contains("- **Tipo:** equipment (Aparelho)"))
        assertTrue(markdown.contains("- **Versão do app:** desconhecida"))
        assertFalse(markdown.contains("**Comentário:**"))
    }

    @Test
    fun issueTemplateYaml_existsAndDefinesAllMappedFieldIdsAndDropdownOptions() {
        val candidates = listOf(
            File(".github/ISSUE_TEMPLATE/asset-feedback.yml"),
            File("../.github/ISSUE_TEMPLATE/asset-feedback.yml")
        )
        val templateFile = candidates.firstOrNull { it.isFile }
        assertTrue(
            "Esperado .github/ISSUE_TEMPLATE/asset-feedback.yml no repositório",
            templateFile != null
        )

        val yaml = templateFile!!.readText(StandardCharsets.UTF_8)
        listOf(
            "id: item_name",
            "id: item_type",
            "id: default_image_key",
            "id: asset_path",
            "id: reason",
            "id: app_version",
            "id: comment",
            "- bug",
            "- area:catalog"
        ).forEach { expected ->
            assertTrue("Template YAML deve conter '$expected'", yaml.contains(expected))
        }

        AssetFeedbackItemType.entries.forEach { itemType ->
            assertTrue(
                "Template YAML deve listar item_type '${itemType.queryValue}'",
                yaml.contains("- ${itemType.queryValue}")
            )
        }

        AssetFeedbackReason.entries.forEach { reason ->
            assertTrue(
                "Template YAML deve listar motivo '${reason.optionLabel}'",
                yaml.contains("- ${reason.optionLabel}")
            )
        }
    }

    private fun parseQueryParams(url: String): Map<String, String> {
        val query = url.substringAfter("?", "")
        if (query.isEmpty()) return emptyMap()
        return query.split("&").associate { pair ->
            val key = pair.substringBefore("=")
            val rawValue = pair.substringAfter("=", "")
            val decoded = URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name())
            key to decoded
        }
    }
}
