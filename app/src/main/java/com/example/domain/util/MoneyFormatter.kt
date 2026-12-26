package com.example.domain.util

import com.example.domain.model.CurrencyCode
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object MoneyFormatter {

    const val RATE_SCALE = 10_000L
    const val DEFAULT_USD_TO_LKR_RATE_SCALED = 3_000_000L // 300.0000 LKR per USD

    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    fun format(
        cents: Long,
        currency: CurrencyCode,
        showSign: Boolean = false,
        hidden: Boolean = false
    ): String {
        if (hidden) return "${currency.symbol} ••••••"
        val isNegative = cents < 0
        val absValue = abs(cents)
        val major = absValue / 100
        val minor = absValue % 100
        val formatter = DecimalFormat("#,##0", symbols)
        val formattedMajor = formatter.format(major)
        val minorStr = minor.toString().padStart(2, '0')
        val prefix = when {
            isNegative -> "-"
            showSign && cents > 0 -> "+"
            else -> ""
        }
        return "$prefix${currency.symbol} $formattedMajor.$minorStr"
    }

    fun formatCompact(
        cents: Long,
        currency: CurrencyCode,
        hidden: Boolean = false
    ): String {
        if (hidden) return "••••"
        val isNegative = cents < 0
        val absMajor = abs(cents) / 100.0
        val sign = if (isNegative) "-" else ""
        return when {
            absMajor >= 1_000_000 -> "$sign${currency.symbol} ${String.format(Locale.US, "%.1fM", absMajor / 1_000_000)}"
            absMajor >= 1_000 -> "$sign${currency.symbol} ${String.format(Locale.US, "%.1fK", absMajor / 1_000)}"
            else -> format(cents, currency)
        }
    }

    /**
     * Parses a user-typed decimal string (e.g. "1250.5", "500", "-2500.75") strictly into integer cents
     * using BigDecimal arithmetic (never Float/Double). Returns null on invalid input.
     */
    fun parseToCents(input: String, allowNegative: Boolean = false): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == ".") return null
        return try {
            val bd = BigDecimal(cleaned)
            if (!allowNegative && bd < BigDecimal.ZERO) return null
            bd.movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun centsToInputString(cents: Long): String {
        if (cents == 0L) return ""
        val absCents = abs(cents)
        val major = absCents / 100
        val minor = absCents % 100
        val sign = if (cents < 0) "-" else ""
        return if (minor == 0L) {
            "$sign$major"
        } else {
            val minorStr = minor.toString().padStart(2, '0').trimEnd('0')
            "$sign$major.$minorStr"
        }
    }

    /**
     * Converts integer cents from [from] currency to [to] currency using a scaled USD->LKR rate
     * (rateScaled = rate * 10_000, e.g. 300.50 LKR/USD = 3_005_000L).
     */
    fun convert(
        amountCents: Long,
        from: CurrencyCode,
        to: CurrencyCode,
        usdToLkrRateScaled: Long
    ): Long {
        if (from == to) return amountCents
        val safeRate = if (usdToLkrRateScaled > 0L) usdToLkrRateScaled else DEFAULT_USD_TO_LKR_RATE_SCALED
        val amountBd = BigDecimal.valueOf(amountCents)
        val rateBd = BigDecimal.valueOf(safeRate)
        val scaleBd = BigDecimal.valueOf(RATE_SCALE)
        return when {
            from == CurrencyCode.USD && to == CurrencyCode.LKR -> {
                amountBd.multiply(rateBd).divide(scaleBd, 0, RoundingMode.HALF_UP).longValueExact()
            }
            from == CurrencyCode.LKR && to == CurrencyCode.USD -> {
                amountBd.multiply(scaleBd).divide(rateBd, 0, RoundingMode.HALF_UP).longValueExact()
            }
            else -> amountCents
        }
    }
}
