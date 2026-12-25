package com.example.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CurrencyOption(val code: String, val symbol: String, val label: String)

object CurrencyUtils {
    val supportedCurrencies = listOf(
        CurrencyOption("PKR", "Rs", "Pakistani Rupee (PKR)"),
        CurrencyOption("INR", "₹", "Indian Rupee (INR)"),
        CurrencyOption("USD", "$", "US Dollar (USD)"),
        CurrencyOption("GBP", "£", "British Pound (GBP)"),
        CurrencyOption("AED", "د.إ", "UAE Dirham (AED)"),
        CurrencyOption("SAR", "﷼", "Saudi Riyal (SAR)")
    )

    val supportedCountries = listOf(
        "Pakistan" to "PKR",
        "India" to "INR",
        "United Arab Emirates" to "AED",
        "Saudi Arabia" to "SAR",
        "United Kingdom" to "GBP",
        "United States" to "USD"
    )

    fun roundMoney(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun symbolFor(code: String): String =
        supportedCurrencies.firstOrNull { it.code.equals(code, ignoreCase = true) }?.symbol ?: code

    fun format(amount: Double, currencyCode: String): String {
        val rounded = roundMoney(amount)
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (rounded % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        val sign = if (rounded < 0) "-" else ""
        return "$sign${symbolFor(currencyCode)} ${nf.format(kotlin.math.abs(rounded))}"
    }

    fun formatQty(qty: Double): String {
        val r = roundMoney(qty)
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
    }

    fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun daysAgoMillis(days: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(millis))
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun isExpiringWithinDays(expiryDate: String, days: Int = 30): Boolean {
        if (expiryDate.isBlank()) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.isLenient = false
            val exp = sdf.parse(expiryDate.trim()) ?: return false
            val cutoff = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }.time
            !exp.after(cutoff)
        } catch (_: Exception) {
            false
        }
    }
}
