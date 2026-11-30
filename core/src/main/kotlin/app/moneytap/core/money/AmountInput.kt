package app.moneytap.core.money

/**
 * Turns what a person typed (or what a keypad produced) into integer paise.
 *
 * Accepts: "80", "80.5", "80.50", "1,200", "₹ 1,23,456.78", "Rs. 40", "INR 40".
 * Rejects rather than guesses: empty input, zero, negatives, more than two
 * decimal places, malformed grouping such as "1,2,3", letters, and amounts above [MAX_PAISE].
 */
object AmountInput {

    /** ₹10,00,000 (ten lakh) per single entry. Anything larger is almost certainly a typo. */
    const val MAX_PAISE: Long = 10_00_000L * 100

    sealed interface Result {
        data class Ok(val paise: Long) : Result
        data class Invalid(val reason: Reason) : Result
    }

    enum class Reason { EMPTY, NOT_A_NUMBER, ZERO, NEGATIVE, TOO_MANY_DECIMALS, TOO_LARGE }

    private val prefix = Regex("""^(₹|rs\.?|inr)\s*""", RegexOption.IGNORE_CASE)
    // Either plain digits, or digits with commas in Indian or international grouping.
    private val number = Regex("""^(\d+|\d{1,3}(,\d{2})*,\d{3}|\d{1,3}(,\d{3})+)(\.(\d*))?$""")

    fun parse(raw: String): Result {
        var s = raw.trim()
        if (s.isEmpty()) return Result.Invalid(Reason.EMPTY)
        if (s.startsWith("-") || s.startsWith("−")) return Result.Invalid(Reason.NEGATIVE)
        s = s.replace(prefix, "").trim()
        if (s.isEmpty()) return Result.Invalid(Reason.EMPTY)
        val m = number.matchEntire(s) ?: return Result.Invalid(Reason.NOT_A_NUMBER)
        val whole = m.groupValues[1].replace(",", "")
        val frac = m.groupValues[5]
        if (frac.length > 2) return Result.Invalid(Reason.TOO_MANY_DECIMALS)
        if (whole.length > 12) return Result.Invalid(Reason.TOO_LARGE)
        val paise = whole.toLong() * 100 + frac.padEnd(2, '0').toLong()
        return when {
            paise == 0L -> Result.Invalid(Reason.ZERO)
            paise > MAX_PAISE -> Result.Invalid(Reason.TOO_LARGE)
            else -> Result.Ok(paise)
        }
    }

    /** For pre-filling an edit field: 8050 -> "80.50", 8000 -> "80". */
    fun toEditable(paise: Long): String {
        val r = paise / 100
        val f = paise % 100
        return if (f == 0L) r.toString() else "$r.${f.toString().padStart(2, '0')}"
    }
}
