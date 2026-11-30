package app.moneytap.phone.detect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.moneytap.phone.container
import kotlinx.coroutines.launch

/** Handles category taps on review notifications (on the phone or bridged to the watch). */
class ReviewActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_TX) ?: return
        val c = context.container
        val pending = goAsync()
        c.scope.launch {
            try {
                when (intent.action) {
                    ACTION_CONFIRM -> c.real.confirm(id, intent.getStringExtra(EXTRA_CATEGORY))
                    ACTION_REJECT -> c.real.reject(id)
                }
                NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NID, id.hashCode()))
                c.publisher.requestPublish()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM = "app.moneytap.REVIEW_CONFIRM"
        const val ACTION_REJECT = "app.moneytap.REVIEW_REJECT"
        const val EXTRA_TX = "tx"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_NID = "nid"
    }
}
