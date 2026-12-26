package com.gymslut.app.feature.meals

import com.gymslut.app.core.locale.AppLocaleHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class MealDisplayFormattersTest {

    @Test
    fun formatNumber_respectsLocaleAndPreservesPrecision() {
        assertEquals("52.1", MealDisplayFormatters.formatNumber(52.1, Locale.US))
        assertEquals("52,1", MealDisplayFormatters.formatNumber(52.1, AppLocaleHelper.PT_BR))
        assertEquals("30.125", MealDisplayFormatters.formatNumber(30.125, Locale.US))
        assertEquals("30,125", MealDisplayFormatters.formatNumber(30.125, AppLocaleHelper.PT_BR))
        assertEquals("100", MealDisplayFormatters.formatNumber(100.0, Locale.US))
        assertEquals("100", MealDisplayFormatters.formatNumber(100.0, AppLocaleHelper.PT_BR))
    }

    @Test
    fun formatOneDecimalOrInt_respectsLocaleAndStripsTrailingZero() {
        assertEquals("12.3", MealDisplayFormatters.formatOneDecimalOrInt(12.34, Locale.US))
        assertEquals("12,3", MealDisplayFormatters.formatOneDecimalOrInt(12.34, AppLocaleHelper.PT_BR))
        assertEquals("100", MealDisplayFormatters.formatOneDecimalOrInt(100.0, Locale.US))
        assertEquals("0", MealDisplayFormatters.formatOneDecimalOrInt(-0.01, Locale.US))
    }

    @Test
    fun formatWhole_andFormatSignedOneDecimal_respectLocale() {
        assertEquals("205", MealDisplayFormatters.formatWhole(204.7, Locale.US))
        assertEquals("+0.5", MealDisplayFormatters.formatSignedOneDecimal(0.5, Locale.US))
        assertEquals("+0,5", MealDisplayFormatters.formatSignedOneDecimal(0.5, AppLocaleHelper.PT_BR))
        assertEquals("-1.2", MealDisplayFormatters.formatSignedOneDecimal(-1.2, Locale.US))
        assertEquals("-1,2", MealDisplayFormatters.formatSignedOneDecimal(-1.2, AppLocaleHelper.PT_BR))
    }
}
