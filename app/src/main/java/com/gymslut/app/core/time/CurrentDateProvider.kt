package com.gymslut.app.core.time

import com.gymslut.app.core.locale.AppLocaleHelper
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provedor de data atual injetável para permitir testes determinísticos de cronograma.
 */
fun interface CurrentDateProvider {
    fun today(): LocalDate
}

@Singleton
class SystemCurrentDateProvider @Inject constructor() : CurrentDateProvider {
    override fun today(): LocalDate = LocalDate.now()
}

/**
 * Rótulos localizados (PT-BR e EN) para dias da semana ISO-8601 (1=Segunda .. 7=Domingo).
 */
object WeekdayLabels {
    private val fullNamesPt = mapOf(
        1 to "Segunda-feira",
        2 to "Terça-feira",
        3 to "Quarta-feira",
        4 to "Quinta-feira",
        5 to "Sexta-feira",
        6 to "Sábado",
        7 to "Domingo"
    )

    private val shortNamesPt = mapOf(
        1 to "Seg",
        2 to "Ter",
        3 to "Qua",
        4 to "Qui",
        5 to "Sex",
        6 to "Sáb",
        7 to "Dom"
    )

    private val fullNamesEn = mapOf(
        1 to "Monday",
        2 to "Tuesday",
        3 to "Wednesday",
        4 to "Thursday",
        5 to "Friday",
        6 to "Saturday",
        7 to "Sunday"
    )

    private val shortNamesEn = mapOf(
        1 to "Mon",
        2 to "Tue",
        3 to "Wed",
        4 to "Thu",
        5 to "Fri",
        6 to "Sat",
        7 to "Sun"
    )

    fun fullName(dayOfWeek: Int, locale: Locale = AppLocaleHelper.PT_BR): String =
        if (AppLocaleHelper.isEnglish(locale)) {
            fullNamesEn[dayOfWeek] ?: "Day $dayOfWeek"
        } else {
            fullNamesPt[dayOfWeek] ?: "Dia $dayOfWeek"
        }

    fun shortName(dayOfWeek: Int, locale: Locale = AppLocaleHelper.PT_BR): String =
        if (AppLocaleHelper.isEnglish(locale)) {
            shortNamesEn[dayOfWeek] ?: "$dayOfWeek"
        } else {
            shortNamesPt[dayOfWeek] ?: "$dayOfWeek"
        }
}
