package com.gymslut.app.core.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URI
import java.net.URLEncoder

/**
 * Utilitário puro para validação, normalização e abertura externa de links do YouTube.
 */
object YouTubeLinkHelper {

    const val INVALID_YOUTUBE_URL_MESSAGE =
        "Informe um link válido do YouTube (youtube.com ou youtu.be)."

    private val ALLOWED_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val ALLOWED_VIDEO_PREFIXES = listOf(
        "/shorts/",
        "/live/",
        "/embed/"
    )

    /**
     * Valida e normaliza uma URL opcional do YouTube.
     * - String nula ou em branco retorna sucesso com `null`.
     * - Aceita apenas `http://` ou `https://` (normalizando para `https://`) em domínios oficiais do YouTube.
     */
    fun normalizeAndValidateUrl(rawUrl: String?): Result<String?> {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return Result.success(null)
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }

        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }

        if (uri.rawUserInfo != null) {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }

        val host = uri.host?.lowercase()
        if (host == null || host !in ALLOWED_HOSTS) {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }

        val path = uri.rawPath.orEmpty()
        val isValidVideoTarget = if (host == "youtu.be") {
            val videoId = path.removePrefix("/").substringBefore("/")
            path.startsWith("/") && videoId.isNotBlank()
        } else {
            when {
                path == "/watch" -> hasNonEmptyQueryParam(uri.rawQuery, "v")
                else -> ALLOWED_VIDEO_PREFIXES.any { prefix ->
                    path.startsWith(prefix) && path.removePrefix(prefix).substringBefore("/").isNotBlank()
                }
            }
        }

        if (!isValidVideoTarget) {
            return Result.failure(IllegalArgumentException(INVALID_YOUTUBE_URL_MESSAGE))
        }

        val normalized = buildString {
            append("https://")
            append(host)
            append(path)
            if (!uri.rawQuery.isNullOrEmpty()) {
                append('?')
                append(uri.rawQuery)
            }
            if (!uri.rawFragment.isNullOrEmpty()) {
                append('#')
                append(uri.rawFragment)
            }
        }

        return Result.success(normalized)
    }

    /**
     * Gera URL de busca no YouTube em PT-BR para o exercício informado.
     */
    fun buildSearchUrl(exerciseName: String): String {
        val cleanName = exerciseName.trim()
        val query = if (cleanName.isEmpty()) {
            "como fazer exercício execução correta"
        } else {
            "como fazer $cleanName execução correta"
        }
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        return "https://www.youtube.com/results?search_query=$encoded"
    }

    /**
     * Abre uma URL externa via `Intent.ACTION_VIEW`.
     * Retorna `false` caso nenhum aplicativo ou navegador esteja disponível.
     */
    fun openExternalUrl(context: Context, url: String): Boolean {
        val parsedUri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = parsedUri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun hasNonEmptyQueryParam(rawQuery: String?, key: String): Boolean {
        if (rawQuery.isNullOrBlank()) return false
        return rawQuery.split("&").any { pair ->
            val name = pair.substringBefore("=")
            val value = pair.substringAfter("=", "")
            name == key && value.isNotBlank()
        }
    }
}
