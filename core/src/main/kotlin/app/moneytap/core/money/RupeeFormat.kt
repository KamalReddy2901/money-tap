package app.moneytap.core.money

import kotlin.math.absoluteValue

/**
 * Formats integer paise as Indian Rupees with Indian digit grouping
 * (last three digits, then groups of two): 12345678 paise -> "₹1,23,456.78".
 *
 * Pure Kotlin on purpose: the result is identical on every device and locale,
 * and it is easy to unit test. No floating point is ever involved.
 */
object RupeeFormat {

    enum class Paise {
        /** Show ".50" only when the amount has paise; whole rupees show no decimals. */
        AUTO,
        /** Always show two decimals. */
        ALWAYS,
        /** Never show paise (rounds toward zero). Only for glanceable surfaces. */
        NEVER,
    }

    const val SYMBOL = "₹"

    fun format(paise: Long, paiseMode: Paise = Paise.AUTO, symbol: Boolean = true): String {
        val negative = paise < 0
        // Long.MIN_VALUE cannot be negated; amounts that large are rejected long before here.
        val abs = if (paise == Long.MIN_VALUE) Long.MAX_VALUE else paise.absoluteValue
        val rupees = abs / 100
        val fraction = (abs % 100).toInt()
        val sb = StringBuilder()
        if (negative) sb.append('−') // U+2212 minus sign, reads better next to figures
        if (symbol) sb.append(SYMBOL)
        sb.append(groupIndian(rupees))
        val showFraction = when (paiseMode) {
            Paise.ALWAYS -> true
            Paise.NEVER -> false
            Paise.AUTO -> fraction != 0
        }
        if (showFraction) sb.append('.').append(fraction.toString().padStart(2, '0'))
        return sb.toString()
    }

    /** 1234567 -> "12,34,567". */
    fun groupIndian(value: Long): String {
        require(value >= 0) { "groupIndian expects a non-negative value" }
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val sb = StringBuilder()
        val firstGroupLen = rest.length % 2
        if (firstGroupLen == 1) sb.append(rest[0]).append(',')
        var i = firstGroupLen
        while (i < rest.length) {
            sb.append(rest, i, i + 2).append(',')
            i += 2
        }
        sb.append(lastThree)
        return sb.toString()
    }
}
