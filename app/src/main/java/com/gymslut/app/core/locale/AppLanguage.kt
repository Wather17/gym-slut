package com.gymslut.app.core.locale

import androidx.annotation.StringRes
import androidx.core.os.LocaleListCompat
import com.gymslut.app.R

/**
 * Idiomas suportados na seleção interna de idioma do aplicativo.
 *
 * A escolha efetiva é persistida e sincronizada com o sistema operacional via
 * [androidx.appcompat.app.AppCompatDelegate.setApplicationLocales], cobrindo API 26+
 * e as configurações de idioma por app do Android 13+.
 */
enum class AppLanguage(
    val languageTag: String,
    @StringRes val labelRes: Int
) {
    SYSTEM("", R.string.settings_language_system),
    PORTUGUESE("pt-BR", R.string.settings_language_portuguese),
    ENGLISH("en", R.string.settings_language_english);

    fun toLocaleListCompat(): LocaleListCompat =
        if (languageTag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageTag)
        }

    companion object {
        fun fromLanguageTags(languageTags: String?): AppLanguage {
            val normalized = languageTags.orEmpty().trim()
            if (normalized.isEmpty()) return SYSTEM
            val primary = normalized.substringBefore(',').trim().lowercase()
            return when {
                primary == "en" || primary.startsWith("en-") -> ENGLISH
                primary == "pt" || primary.startsWith("pt-") -> PORTUGUESE
                else -> SYSTEM
            }
        }

        fun fromLocaleList(locales: LocaleListCompat): AppLanguage =
            fromLanguageTags(locales.toLanguageTags())
    }
}
