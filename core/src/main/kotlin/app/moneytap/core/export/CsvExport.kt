package app.moneytap.core.export

import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import java.time.Instant
import java.time.format.DateTimeFormatter

/** Spreadsheet-friendly export. Amounts are written in rupees with two decimals (exact, from paise). */
object CsvExport {
    val HEADER = listOf(
        "id", "date_ist", "time_ist", "direction", "status", "review", "amount_inr", "merchant",
        "category", "payment_method", "source", "reference", "note",
    )
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun write(transactions: List<Transaction>, categoryNames: Map<String, String>): String {
        val sb = StringBuilder()
        sb.append(HEADER.joinToString(",")).append("\r\n")
        for (t in transactions.sortedBy { it.occurredAt }) {
            if (t.deletedAt != null) continue
            val z = Instant.ofEpochMilli(t.occurredAt).atZone(IndiaTime.ZONE)
            val row = listOf(
                t.id, dateFmt.format(z), timeFmt.format(z), t.direction.name, t.paymentStatus.name, t.reviewState.name,
                rupees(t.amountPaise), t.merchant.orEmpty(), t.categoryId?.let { categoryNames[it] ?: it }.orEmpty(),
                t.paymentMethod.name, t.source.name, t.externalRef.orEmpty(), t.note.orEmpty(),
            )
            sb.append(row.joinToString(",") { escape(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun rupees(paise: Long): String = "${paise / 100}.${(paise % 100).toString().padStart(2, '0')}"

    /** RFC 4180 quoting, plus a leading quote on cells that a spreadsheet would run as a formula. */
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
