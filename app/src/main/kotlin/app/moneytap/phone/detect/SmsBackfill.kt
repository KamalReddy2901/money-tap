package app.moneytap.phone.detect

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import app.moneytap.core.detect.BankSmsParser

/**
 * One-time, owner-initiated import of recent bank SMS already in the inbox (needs READ_SMS).
 * The query asks the system only for messages from bank sender ids; nothing else is read.
 * Imported records always land in Review, never straight into totals.
 */
object SmsBackfill {
    data class Report(val scanned: Int, val added: Int, val alreadyRecorded: Int, val unrecognised: Int)

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    suspend fun run(context: Context, processor: DetectionProcessor, days: Int, now: Long = System.currentTimeMillis()): Report {
        if (!hasPermission(context)) return Report(0, 0, 0, 0)
        val since = now - days * 24L * 60 * 60 * 1000
        val rows = ArrayList<Triple<String, String, Long>>()
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.ADDRESS} LIKE ?",
            arrayOf(since.toString(), "%AXISBK%"),
            "${Telephony.Sms.DATE} ASC",
        )?.use { cur ->
            while (cur.moveToNext()) {
                val addr = cur.getString(0) ?: continue
                if (BankSmsParser.bankFor(addr) == null) continue
                rows += Triple(addr, cur.getString(1).orEmpty(), cur.getLong(2))
            }
        }
        var added = 0; var dup = 0; var unk = 0
        for ((addr, body, at) in rows) {
            when (processor.process(addr, body, at, DetectionProcessor.Channel.BACKFILL)) {
                is DetectionProcessor.Result.Added -> added++
                is DetectionProcessor.Result.AlreadyRecorded -> dup++
                DetectionProcessor.Result.Unrecognised -> unk++
                else -> Unit
            }
        }
        return Report(rows.size, added, dup, unk)
    }
}
