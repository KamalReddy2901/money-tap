package app.moneytap.core.input

/**
 * Suggests a default category from words in a short description ("lunch", "auto", "stationery").
 * Only a suggestion: the watch always shows it for confirmation. Returns a default category id.
 */
object CategoryGuess {
    private val words: Map<String, String> = buildMap {
        listOf("lunch", "dinner", "breakfast", "tea", "chai", "coffee", "snacks", "snack", "canteen", "mess", "food", "juice",
            "biryani", "dosa", "pizza", "burger", "maggi", "zomato", "swiggy", "water", "samosa", "meal", "drinks").forEach { put(it, "food") }
        listOf("auto", "rickshaw", "metro", "bus", "cab", "uber", "ola", "rapido", "taxi", "train", "petrol", "fuel", "parking", "toll", "ticket")
            .forEach { put(it, "transport") }
        listOf("stationery", "books", "book", "notebook", "pen", "xerox", "photocopy", "printout", "print", "fees", "course", "exam")
            .forEach { put(it, "education") }
        listOf("movie", "movies", "game", "games", "concert", "netflix").forEach { put(it, "entertainment") }
        listOf("medicine", "medicines", "pharmacy", "doctor", "clinic", "tablets").forEach { put(it, "health") }
        listOf("recharge", "electricity", "wifi", "rent", "bill").forEach { put(it, "bills") }
        listOf("gift", "birthday").forEach { put(it, "gifts") }
        listOf("groceries", "grocery", "clothes", "shoes", "amazon", "flipkart", "blinkit", "zepto", "shopping").forEach { put(it, "shopping") }
        listOf("subscription", "spotify", "prime").forEach { put(it, "subscriptions") }
    }

    fun guess(description: String?): String? {
        if (description.isNullOrBlank()) return null
        val tokens = description.lowercase().split(Regex("""[^a-z]+""")).filter { it.isNotEmpty() }
        return tokens.firstNotNullOfOrNull { words[it] }
    }
}
