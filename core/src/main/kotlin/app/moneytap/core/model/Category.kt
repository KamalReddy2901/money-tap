package app.moneytap.core.model

data class Category(
    val id: String,
    val name: String,
    /** A short glyph used as an icon so the UI never relies on colour alone. */
    val glyph: String,
    val sortOrder: Int,
    val archived: Boolean = false,
)

/**
 * Defaults created on first launch. Ids are stable strings so merchant associations,
 * backups and the watch keep working after the owner renames a category.
 */
object DefaultCategories {
    const val OTHER_ID = "other"

    val all: List<Category> = listOf(
        Category("food", "Food & drinks", "🍽", 0),
        Category("transport", "Transport", "🛺", 1),
        Category("shopping", "Shopping", "🛍", 2),
        Category("education", "Education", "📚", 3),
        Category("entertainment", "Entertainment", "🎬", 4),
        Category("subscriptions", "Subscriptions", "🔁", 5),
        Category("health", "Health", "➕", 6),
        Category("gifts", "Gifts", "🎁", 7),
        Category("bills", "Bills", "🧾", 8),
        Category(OTHER_ID, "Other", "•", 9),
    )
}
