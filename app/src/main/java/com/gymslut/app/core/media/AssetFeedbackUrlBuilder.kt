package com.gymslut.app.core.media

import com.gymslut.app.core.locale.AppLocaleHelper
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Tipo de item do catálogo elegível para reporte de asset embutido.
 * Os valores de [queryValue] correspondem exatamente às opções do campo `item_type`
 * em `.github/ISSUE_TEMPLATE/asset-feedback.yml`.
 */
enum class AssetFeedbackItemType(
    val queryValue: String,
    val labelPtBr: String
) {
    EQUIPMENT(queryValue = "equipment", labelPtBr = "Aparelho"),
    EXERCISE(queryValue = "exercise", labelPtBr = "Exercício");

    fun localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
        if (!AppLocaleHelper.isEnglish(locale)) labelPtBr else when (this) {
            EQUIPMENT -> "Equipment"
            EXERCISE -> "Exercise"
        }
}

/**
 * Motivos estruturados para reporte de ilustração embutida.
 * Os valores de [optionLabel] correspondem exatamente às opções do campo `reason`
 * em `.github/ISSUE_TEMPLATE/asset-feedback.yml`.
 */
enum class AssetFeedbackReason(val optionLabel: String) {
    WEIRD_MECHANICS("Mecânica/aparelho estranho"),
    WEIRD_POSTURE("Postura/execução estranha"),
    AMBIGUOUS_ITEM("Ambíguo/parece outro item"),
    CROP_OR_LEGIBILITY("Corte/legibilidade"),
    OTHER("Outro");

    fun localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
        if (!AppLocaleHelper.isEnglish(locale)) optionLabel else when (this) {
            WEIRD_MECHANICS -> "Weird mechanics/equipment"
            WEIRD_POSTURE -> "Weird posture/form"
            AMBIGUOUS_ITEM -> "Ambiguous/looks like another item"
            CROP_OR_LEGIBILITY -> "Cropping/legibility"
            OTHER -> "Other"
        }
}

/**
 * Payload de reporte restrito a assets embutidos (`defaultImageKey`).
 * Por privacidade, este contrato não aceita nem transporta `customImagePath`.
 */
data class AssetFeedbackReport(
    val itemName: String,
    val itemType: AssetFeedbackItemType,
    val defaultImageKey: String,
    val reason: AssetFeedbackReason,
    val appVersion: String,
    val comment: String = ""
)

/**
 * Construtor puro (Kotlin/JVM, sem dependência de Android) para URL pré-preenchida de issue no
 * GitHub e relatório Markdown equivalente para fallback offline via área de transferência.
 */
object AssetFeedbackUrlBuilder {

    const val REPOSITORY_URL = "https://github.com/Wather17/gym-slut"
    const val NEW_ISSUE_BASE_URL = "$REPOSITORY_URL/issues/new"
    const val ASSET_BLOB_BASE_URL = "$REPOSITORY_URL/blob/main/app/src/main/res/drawable-nodpi"
    const val ISSUE_TEMPLATE_NAME = "asset-feedback.yml"
    const val MAX_COMMENT_LENGTH = 500

    private val SAFE_DEFAULT_IMAGE_KEY_REGEX = Regex("^[a-z0-9_]+$")

    /**
     * Valida se [defaultImageKey] é uma chave segura (`^[a-z0-9_]+$`), impedindo injeção de
     * caminho ou caracteres inválidos na URL do repositório.
     */
    fun isValidDefaultImageKey(defaultImageKey: String?): Boolean {
        return !defaultImageKey.isNullOrEmpty() && SAFE_DEFAULT_IMAGE_KEY_REGEX.matches(defaultImageKey)
    }

    /**
     * Monta o link direto do asset no branch `main` do repositório.
     *
     * @throws IllegalArgumentException se [defaultImageKey] não atender a `^[a-z0-9_]+$`.
     */
    fun buildAssetBlobUrl(defaultImageKey: String): String {
        val validKey = requireValidDefaultImageKey(defaultImageKey)
        return "$ASSET_BLOB_BASE_URL/$validKey.webp"
    }

    /**
     * Monta a URL pré-preenchida do GitHub Issue Form (`asset-feedback.yml`) com encoding UTF-8
     * seguro (`+` convertido para `%20`) e comentário truncado em [MAX_COMMENT_LENGTH] caracteres.
     *
     * @throws IllegalArgumentException se `report.defaultImageKey` for inválido.
     */
    fun buildIssueUrl(report: AssetFeedbackReport): String {
        val validKey = requireValidDefaultImageKey(report.defaultImageKey)
        val cleanItemName = report.itemName.trim().ifEmpty { validKey }
        val assetPath = buildAssetBlobUrl(validKey)
        val cleanVersion = report.appVersion.trim()
        val sanitizedComment = sanitizeComment(report.comment)
        val title = "[Asset] $cleanItemName ($validKey)"

        val params = buildList {
            add("template" to ISSUE_TEMPLATE_NAME)
            add("title" to title)
            add("item_name" to cleanItemName)
            add("item_type" to report.itemType.queryValue)
            add("default_image_key" to validKey)
            add("asset_path" to assetPath)
            add("reason" to report.reason.optionLabel)
            if (cleanVersion.isNotEmpty()) {
                add("app_version" to cleanVersion)
            }
            if (sanitizedComment.isNotEmpty()) {
                add("comment" to sanitizedComment)
            }
        }

        val query = params.joinToString("&") { (key, value) ->
            "$key=${encodeQueryValue(value)}"
        }
        return "$NEW_ISSUE_BASE_URL?$query"
    }

    /**
     * Monta o relatório em Markdown puro para o fallback "Copiar relatório" (uso offline ou
     * ausência de navegador no dispositivo).
     *
     * @throws IllegalArgumentException se `report.defaultImageKey` for inválido.
     */
    fun buildMarkdownReport(report: AssetFeedbackReport): String {
        val validKey = requireValidDefaultImageKey(report.defaultImageKey)
        val cleanItemName = report.itemName.trim().ifEmpty { validKey }
        val assetPath = buildAssetBlobUrl(validKey)
        val cleanVersion = report.appVersion.trim().ifEmpty { "desconhecida" }
        val sanitizedComment = sanitizeComment(report.comment)

        return buildString {
            appendLine("### Reporte de imagem embutida — $cleanItemName")
            appendLine()
            appendLine("- **Item:** $cleanItemName")
            appendLine("- **Tipo:** ${report.itemType.queryValue} (${report.itemType.labelPtBr})")
            appendLine("- **Chave da imagem (`default_image_key`):** `$validKey`")
            appendLine("- **Asset no repositório:** $assetPath")
            appendLine("- **Motivo:** ${report.reason.optionLabel}")
            appendLine("- **Versão do app:** $cleanVersion")
            if (sanitizedComment.isNotEmpty()) {
                appendLine()
                appendLine("**Comentário:**")
                appendLine(sanitizedComment)
            }
            appendLine()
            append("Abrir formulário no GitHub: $NEW_ISSUE_BASE_URL?template=$ISSUE_TEMPLATE_NAME")
        }
    }

    internal fun sanitizeComment(rawComment: String): String {
        val normalized = rawComment
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        return if (normalized.length <= MAX_COMMENT_LENGTH) {
            normalized
        } else {
            normalized.take(MAX_COMMENT_LENGTH)
        }
    }

    private fun requireValidDefaultImageKey(defaultImageKey: String): String {
        require(isValidDefaultImageKey(defaultImageKey)) {
            "Chave de imagem embutida inválida: '$defaultImageKey'. Esperado padrão ^[a-z0-9_]+$."
        }
        return defaultImageKey
    }

    private fun encodeQueryValue(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }
}
