package app.moneytap.phone.detect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import app.moneytap.phone.container
import kotlinx.coroutines.launch

/**
 * Receives incoming SMS (RECEIVE_SMS). Only senders on the bank allowlist are parsed;
 * every other message is ignored before its body is even assembled.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val c = context.container
        if (!c.settings.current.smsDetection) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val bySender = parts.groupBy { it.originatingAddress.orEmpty() }
            .filterKeys { app.moneytap.core.detect.BankSmsParser.bankFor(it) != null }
        if (bySender.isEmpty()) return
        val pending = goAsync()
        c.scope.launch {
            try {
                for ((sender, msgs) in bySender) {
                    val body = msgs.joinToString("") { it.messageBody.orEmpty() }
                    val at = msgs.minOf { it.timestampMillis }
                    c.detection.process(sender, body, at, DetectionProcessor.Channel.SMS)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
