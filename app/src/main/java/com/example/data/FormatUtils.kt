package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val ruLocale = Locale.forLanguageTag("ru-RU")
    private val symbols = DecimalFormatSymbols(ruLocale).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    }

    private val rubWholeFormat = DecimalFormat("#,##0", symbols)
    private val rubDecimalFormat = DecimalFormat("#,##0.##", symbols)
    private val cnyFormat = DecimalFormat("#,##0.##", symbols)
    private val rateFormat = DecimalFormat("0.00", symbols)
    private val percentFormat = DecimalFormat("0.0", symbols)

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", ruLocale)
    private val dateTimeFormat = SimpleDateFormat("dd.MM.yyyy, HH:mm", ruLocale)
    private val shortDateFormat = SimpleDateFormat("dd MMM", ruLocale)
    private val monthYearFormat = SimpleDateFormat("MMM yy", ruLocale)
    private val monthKeyFormat = SimpleDateFormat("yyyy-MM", Locale.US)

    fun formatRub(amount: Double, showDecimals: Boolean = false): String {
        val formatted = if (showDecimals) rubDecimalFormat.format(amount) else rubWholeFormat.format(amount)
        return "$formatted\u00A0₽"
    }

    fun formatSignedRub(amount: Double): String {
        val prefix = if (amount > 0.0) "+" else ""
        return "$prefix${rubWholeFormat.format(amount)}\u00A0₽"
    }

    fun formatCny(amount: Double): String = "${cnyFormat.format(amount)}\u00A0¥"

    fun formatRate(rate: Double): String = "${rateFormat.format(rate)}\u00A0₽/¥"

    fun formatPercent(value: Double): String = "${percentFormat.format(value)}%"

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return dateFormat.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "ещё не выполнялась"
        return dateTimeFormat.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return shortDateFormat.format(Date(millis))
    }

    fun formatMonthLabel(millis: Long): String {
        if (millis <= 0L) return "—"
        return monthYearFormat.format(Date(millis)).replaceFirstChar { it.uppercase(ruLocale) }
    }

    fun monthKey(millis: Long): String = monthKeyFormat.format(Date(millis))

    fun parseNumberInput(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "").replace(',', '.')
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }
}
