package com.example.ui.util

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.preferences.LedgerCurrency
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object FormatUtils {
    var activeCurrency: LedgerCurrency by mutableStateOf(LedgerCurrency.USD)
        private set

    fun setCurrency(currency: LedgerCurrency) {
        if (activeCurrency != currency) {
            activeCurrency = currency
        }
    }

    private fun buildNumberFormat(currency: LedgerCurrency, cents: Long): NumberFormat {
        return NumberFormat.getCurrencyInstance(currency.formattingLocale).apply {
            this.currency = Currency.getInstance(currency.code)
            maximumFractionDigits = 2
            minimumFractionDigits = if (currency == LedgerCurrency.JPY && cents % 100L == 0L) 0 else 2
        }
    }

    fun formatCents(cents: Long, currency: LedgerCurrency = activeCurrency): String {
        val majorUnits = cents / 100.0
        return buildNumberFormat(currency, cents).format(majorUnits)
    }

    fun formatCentsCompact(cents: Long, currency: LedgerCurrency = activeCurrency): String {
        val majorUnits = cents / 100.0
        val sign = if (majorUnits < 0.0) "-" else ""
        val value = abs(majorUnits)
        val prefix = if (currency.symbol.length > 2) "${currency.symbol} " else currency.symbol

        if (currency == LedgerCurrency.INR) {
            return when {
                value >= 10_000_000.0 -> String.format(Locale.US, "%s%s%.1fCr", sign, prefix, value / 10_000_000.0)
                value >= 100_000.0 -> String.format(Locale.US, "%s%s%.1fL", sign, prefix, value / 100_000.0)
                value >= 1_000.0 -> String.format(Locale.US, "%s%s%.1fk", sign, prefix, value / 1_000.0)
                else -> String.format(Locale.US, "%s%s%d", sign, prefix, value.roundToLong())
            }
        }

        return when {
            value >= 1_000_000.0 -> String.format(Locale.US, "%s%s%.1fM", sign, prefix, value / 1_000_000.0)
            value >= 1_000.0 -> String.format(Locale.US, "%s%s%.1fk", sign, prefix, value / 1_000.0)
            else -> String.format(Locale.US, "%s%s%d", sign, prefix, value.roundToLong())
        }
    }

    fun formatPlainDecimal(cents: Long): String {
        return String.format(Locale.US, "%.2f", cents / 100.0)
    }

    fun centsToInputString(cents: Long): String {
        if (cents <= 0L) return ""
        val whole = cents / 100
        val rem = cents % 100
        return if (rem == 0L) whole.toString() else String.format(Locale.US, "%d.%02d", whole, rem)
    }

    fun stripCurrencySymbols(input: String): String {
        var cleaned = input.trim().replace(",", "").replace(" ", "")
        val tokens = (LedgerCurrency.entries.map { it.symbol } + LedgerCurrency.entries.map { it.code })
            .distinct()
            .sortedByDescending { it.length }
        for (token in tokens) {
            if (cleaned.startsWith(token, ignoreCase = true)) {
                cleaned = cleaned.removeRange(0, token.length).trim()
                break
            }
        }
        return cleaned
    }

    fun parseAmountToCents(input: String): Long? {
        val cleaned = stripCurrencySymbols(input)
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value <= 0.0) return null
        val cents = (value * 100.0).roundToLong()
        return if (cents in 1L..1_000_000_000L) cents else null
    }

    fun parseDollarsToCents(input: String): Long? = parseAmountToCents(input)

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun monthKeyFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(
            Locale.US,
            "%04d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    fun formatMonthDisplay(monthKey: String, short: Boolean = false): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val pattern = if (short) "MMM yyyy" else "MMMM yyyy"
        return SimpleDateFormat(pattern, Locale.US).format(cal.time)
    }

    fun formatShortMonthOnly(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", Locale.US).format(cal.time)
    }

    fun formatDateShort(millis: Long): String {
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
    }

    fun formatDateIso(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun formatDateChip(millis: Long): String {
        return SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
    }

    fun dayOfMonth(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}
