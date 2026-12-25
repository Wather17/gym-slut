package com.gymslut.app.core.locale

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * Utilitário central de resolução de idioma em tempo de execução.
 *
 * Em API 33+ o sistema já aplica o idioma por app ao `Context` via `LocaleManager`; em API 26–32
 * apenas `AppCompatActivity` recebe a configuração automaticamente, então serviços, workers,
 * receivers e notificações devem usar [localizedContext].
 */
object AppLocaleHelper {

    val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
    val EN: Locale = Locale.ENGLISH

    /**
     * Retorna o [Locale] ativo considerando primeiro a sobreposição manual do AppCompat /
     * `LocaleManager` (API 33+) e, quando ausente ("Seguir idioma do Android"), a configuração
     * de [context] ou do processo.
     */
    fun activeLocale(context: Context? = null): Locale {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            appLocales[0]?.let { return it }
        }
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sysLocales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (sysLocales != null && !sysLocales.isEmpty) {
                sysLocales[0]?.let { return it }
            }
        }
        val configLocales = context?.resources?.configuration?.locales
        if (configLocales != null && !configLocales.isEmpty) {
            configLocales[0]?.let { return it }
        }
        return Locale.getDefault()
    }

    /**
     * Indica se o idioma efetivo é inglês (qualquer variante regional `en*`).
     */
    fun isEnglish(locale: Locale = activeLocale()): Boolean =
        locale.language.equals("en", ignoreCase = true)

    /**
     * Indica se o idioma efetivo do [context] (respeitando AppCompat / LocaleManager) é inglês.
     */
    fun isEnglish(context: Context?): Boolean = isEnglish(activeLocale(context))

    /**
     * Devolve um [Context] cujos `resources` refletem o idioma escolhido para o app.
     * Seguro para uso em `Service`, `BroadcastReceiver`, `Worker` e construtores de notificação
     * na faixa API 26+.
     */
    fun localizedContext(base: Context): Context {
        val targetLocale = resolveExplicitAppLocale(base) ?: return base
        val current = base.resources.configuration.locales.takeIf { !it.isEmpty }?.get(0)
        if (current != null &&
            current.language.equals(targetLocale.language, ignoreCase = true) &&
            (targetLocale.country.isEmpty() || current.country.equals(targetLocale.country, ignoreCase = true))
        ) {
            return base
        }
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLocales(LocaleList(targetLocale))
        return base.createConfigurationContext(config)
    }

    private fun resolveExplicitAppLocale(context: Context): Locale? {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            return appLocales[0]
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sysLocales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (sysLocales != null && !sysLocales.isEmpty) {
                return sysLocales[0]
            }
        }
        return null
    }
}

/**
 * Retorna o [Locale] ativo em composição React/Compose, reagindo a mudanças de configuração.
 */
@Composable
fun rememberAppLocale(): Locale {
    val configuration = LocalConfiguration.current
    val locales = configuration.locales
    return if (!locales.isEmpty) locales[0] ?: Locale.getDefault() else Locale.getDefault()
}

/**
 * Indica se a árvore Compose atual está renderizando em inglês.
 */
@Composable
fun isEnglishUi(): Boolean = AppLocaleHelper.isEnglish(rememberAppLocale())
