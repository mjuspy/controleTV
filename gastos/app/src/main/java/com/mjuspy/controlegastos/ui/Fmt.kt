package com.mjuspy.controlegastos.ui

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object Fmt {
    private val locale: Locale = Locale.forLanguageTag("pt-BR")
    private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(locale)
    private val plainFormat: NumberFormat = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    private val dayFormat = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", locale)
    private val fullFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)

    fun money(cents: Long): String = currencyFormat.format(BigDecimal.valueOf(cents, 2))

    fun plain(cents: Long): String = plainFormat.format(BigDecimal.valueOf(cents, 2))

    fun percent(fraction: Float): String = "${(fraction * 100).roundToInt()}%"

    fun monthTitle(month: YearMonth): String =
        month.month.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.uppercase() } + " " + month.year

    fun monthShort(month: YearMonth): String =
        month.month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")

    fun dayTitle(day: LocalDate): String {
        val today = LocalDate.now()
        return when (day) {
            today -> "Hoje"
            today.minusDays(1) -> "Ontem"
            else -> day.format(dayFormat)
        }
    }

    fun fullDate(day: LocalDate): String = day.format(fullFormat)
}
