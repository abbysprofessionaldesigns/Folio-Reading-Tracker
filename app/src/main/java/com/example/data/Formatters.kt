package com.example.data

import java.text.DecimalFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FolioFormatters {

    private val dateFormatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
    private val shortDateFormatter = SimpleDateFormat("MMM d", Locale.US)

    fun formatCurrency(amount: Double, currency: CurrencyCode = CurrencyCode.USD, signed: Boolean = false): String {
        val decimals = if (currency == CurrencyCode.JPY) 0 else 2
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        val formattedAbs = formatter.format(abs(amount))
        val prefix = when {
            amount < 0 -> "-${currency.symbol}"
            signed && amount > 0 -> "+${currency.symbol}"
            else -> currency.symbol
        }
        return "$prefix$formattedAbs"
    }

    fun formatCompactCurrency(amount: Double, currency: CurrencyCode = CurrencyCode.USD): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000 -> String.format(Locale.US, "%s%s%.2fB", sign, currency.symbol, absVal / 1_000_000_000.0)
            absVal >= 1_000_000 -> String.format(Locale.US, "%s%s%.2fM", sign, currency.symbol, absVal / 1_000_000.0)
            absVal >= 10_000 -> String.format(Locale.US, "%s%s%.1fK", sign, currency.symbol, absVal / 1_000.0)
            else -> formatCurrency(amount, currency)
        }
    }

    fun formatPercent(value: Double, signed: Boolean = true): String {
        val sign = when {
            value < 0 -> "-"
            signed && value > 0 -> "+"
            else -> ""
        }
        return String.format(Locale.US, "%s%.2f%%", sign, abs(value))
    }

    fun formatQuantity(quantity: Double): String {
        val df = DecimalFormat("#,##0.####")
        return df.format(quantity)
    }

    fun formatDate(millis: Long): String = dateFormatter.format(Date(millis))

    fun formatShortDate(millis: Long): String = shortDateFormatter.format(Date(millis))
}
