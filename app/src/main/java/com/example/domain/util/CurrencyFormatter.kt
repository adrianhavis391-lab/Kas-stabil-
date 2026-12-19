package com.example.domain.util

import kotlin.math.abs

object CurrencyFormatter {

    fun formatGroupedDigits(amount: Long): String {
        val positive = abs(amount)
        val digits = positive.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in digits.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) {
                sb.append('.')
            }
            sb.append(digits[i])
            count++
        }
        return sb.reverse().toString()
    }

    fun formatRupiah(amount: Long): String {
        val prefix = if (amount < 0L) "-Rp" else "Rp"
        return prefix + formatGroupedDigits(amount)
    }

    fun formatSignedRupiah(amount: Long): String = when {
        amount > 0L -> "+Rp${formatGroupedDigits(amount)}"
        amount < 0L -> "-Rp${formatGroupedDigits(amount)}"
        else -> "Rp0"
    }

    fun formatCompactRupiah(amount: Long): String {
        val absVal = abs(amount)
        val sign = if (amount < 0L) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> "${sign}${formatDecimal(absVal / 1_000_000_000.0)}M"
            absVal >= 1_000_000L -> "${sign}${formatDecimal(absVal / 1_000_000.0)}jt"
            absVal >= 1_000L -> "${sign}${formatDecimal(absVal / 1_000.0)}rb"
            else -> "${sign}$absVal"
        }
    }

    private fun formatDecimal(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString().replace('.', ',')
        }
    }

    fun parseDigitsToAmount(rawDigits: String): Long {
        val clean = rawDigits.filter { it.isDigit() }
        if (clean.isEmpty()) return 0L
        return clean.take(12).toLongOrNull() ?: 0L
    }
}
