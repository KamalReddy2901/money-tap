package app.moneytap.core.input

import app.moneytap.core.money.AmountInput

/**
 * Conservative parser for short spoken or typed phrases such as
 * "80 rupees for lunch", "40 for auto", "coffee 120", "₹150 stationery".
 *
 * It never guesses: if there is no amount, or more than one candidate amount,
 * it returns [Result.Ambiguous] so the UI can ask the person to confirm or correct.
 * Used by the watch voice entry in v0.2; it lives in core so it is unit tested.
 */
object QuickEntryParser {

    sealed interface Result {
        data class Parsed(val paise: Long, val description: String?) : Result
        data class Ambiguous(val candidates: List<Long>, val description: String?, val reason: String) : Result
    }

    private val amountToken = Regex("""(?:₹|rs\.?\s*|inr\s*)?(\d{1,3}(?:,\d{2,3})+|\d+)(?:\.(\d{1,2}))?(?![\d.])""", RegexOption.IGNORE_CASE)
    private val fillers = setOf("rupees", "rupee", "rs", "rs.", "inr", "₹", "for", "on", "at", "spent", "paid", "the", "a", "an", "of", "bucks")
    private val scaleWords = setOf("lakh", "lakhs", "crore", "crores", "thousand", "hundred", "k")

    fun parse(phrase: String): Result {
        val text = phrase.trim()
        val matches = amountToken.findAll(text).toList()
        val candidates = matches.mapNotNull { m ->
            when (val r = AmountInput.parse(m.value)) {
                is AmountInput.Result.Ok -> r.paise
                is AmountInput.Result.Invalid -> null
            }
        }
        var rest = text
        for (m in matches.asReversed()) rest = rest.removeRange(m.range)
        val words = rest.split(Regex("""\s+""")).map { it.trim(',', '.', '!', '?').lowercase() }.filter { it.isNotEmpty() }
        val description = words.filter { it !in fillers }.joinToString(" ").ifBlank { null }
            ?.replaceFirstChar { it.uppercase() }

        if (words.any { it in scaleWords }) {
            return Result.Ambiguous(candidates, description, "Amount uses words like 'thousand' or 'lakh'; please confirm the number")
        }
        return when (candidates.size) {
            1 -> Result.Parsed(candidates.single(), description)
            0 -> Result.Ambiguous(emptyList(), description, "No amount heard")
            else -> Result.Ambiguous(candidates, description, "More than one number heard")
        }
    }
}
