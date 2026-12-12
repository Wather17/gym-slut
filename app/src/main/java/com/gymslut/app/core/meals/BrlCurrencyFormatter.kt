package com.gymslut.app.core.meals

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Parsing e formatação de valores monetários em Real (BRL).
 */
object BrlCurrencyFormatter {

    private val ptBrSymbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-BR")).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }

    fun parseBrlToCents(raw: String): Long? {
        val cleaned = raw.trim()
            .removePrefix("R$")
            .removePrefix("r$")
            .trim()
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        val normalized = if (cleaned.contains(',')) {
            cleaned.replace(".", "").replace(',', '.')
        } else {
            cleaned
        }
        val decimal = normalized.toBigDecimalOrNull() ?: return null
        if (decimal < BigDecimal.ZERO) return null
        if (decimal.scale() > 2) return null
        return runCatching {
            decimal.movePointRight(2).longValueExact()
        }.getOrNull()
    }

    fun formatCents(cents: Long): String =
        formatBrl(BigDecimal(cents).movePointLeft(2))

    fun formatBrl(value: BigDecimal): String {
        val scaled = value.setScale(2, RoundingMode.HALF_UP)
        val formatter = DecimalFormat("#,##0.00", ptBrSymbols)
        return "R$ ${formatter.format(scaled)}"
    }
}
