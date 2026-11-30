package app.moneytap.core

import app.moneytap.core.input.QuickEntryParser
import app.moneytap.core.input.QuickEntryParser.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickEntryParserTest {
    private fun parsed(s: String) = QuickEntryParser.parse(s) as Result.Parsed

    @Test fun examplesFromTheBrief() {
        assertEquals(Result.Parsed(8000, "Lunch"), QuickEntryParser.parse("80 rupees for lunch."))
        assertEquals(Result.Parsed(4000, "Auto"), QuickEntryParser.parse("40 for auto"))
        assertEquals(Result.Parsed(15000, "Stationery"), QuickEntryParser.parse("150 rupees for stationery"))
        assertEquals(Result.Parsed(12000, "Coffee"), QuickEntryParser.parse("Coffee 120"))
    }

    @Test fun symbolsAndDecimals() {
        assertEquals(15050, parsed("₹150.50 books").paise)
        assertEquals(120000, parsed("rs 1,200 for shoes").paise)
        assertEquals(null, parsed("80").description)
    }

    @Test fun ambiguityIsReportedNotGuessed() {
        val two = QuickEntryParser.parse("2 coffees 120")
        assertTrue(two is Result.Ambiguous)
        assertEquals(listOf(200L, 12000L), (two as Result.Ambiguous).candidates)
        assertTrue(QuickEntryParser.parse("lunch") is Result.Ambiguous)
        assertTrue(QuickEntryParser.parse("1 thousand for rent") is Result.Ambiguous)
        assertTrue(QuickEntryParser.parse("1.5 lakh laptop") is Result.Ambiguous)
    }
}

class CategoryGuessTest {
    @Test fun guesses() {
        assertEquals("food", app.moneytap.core.input.CategoryGuess.guess("Lunch"))
        assertEquals("transport", app.moneytap.core.input.CategoryGuess.guess("auto to college"))
        assertEquals("education", app.moneytap.core.input.CategoryGuess.guess("Stationery"))
        assertEquals(null, app.moneytap.core.input.CategoryGuess.guess("something"))
        assertEquals(null, app.moneytap.core.input.CategoryGuess.guess(null))
    }
}
