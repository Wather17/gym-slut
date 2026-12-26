package com.gymslut.app.feature.meals

import com.gymslut.app.core.locale.AppLocaleHelper
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.round

internal object MealDisplayFormatters {

    private fun resolveLocale(locale: Locale): Locale =
        if (AppLocaleHelper.isEnglish(locale)) AppLocaleHelper.EN else AppLocaleHelper.PT_BR

    /** Read-only display formatter preserving exact persisted precision with locale decimal separator. */
    fun formatNumber(value: Double, locale: Locale): String {
        val separator = DecimalFormatSymbols.getInstance(resolveLocale(locale)).decimalSeparator
        val plain = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        return if (separator == '.') plain else plain.replace('.', separator)
    }

    /** Read-only display formatter rounded to at most 1 decimal place using locale decimal separator. */
    fun formatOneDecimalOrInt(value: Double, locale: Locale): String {
        val rounded = round(value * 10.0) / 10.0
        val normalized = if (rounded == 0.0) 0.0 else rounded
        return if (normalized % 1.0 == 0.0) {
            normalized.toLong().toString()
        } else {
            String.format(resolveLocale(locale), "%.1f", normalized)
        }
    }

    fun formatWhole(value: Double, locale: Locale): String =
        String.format(resolveLocale(locale), "%.0f", value)

    fun formatSignedOneDecimal(value: Double, locale: Locale): String =
        String.format(resolveLocale(locale), "%+.1f", value)
}
