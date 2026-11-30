package app.moneytap.phone.detect

import android.app.Notification
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.moneytap.core.detect.BankSmsParser
import app.moneytap.phone.container
import kotlinx.coroutines.launch

/**
 * Optional alternative to SMS permission: reads bank alerts from the notifications of the
 * owner's SMS app (Google Messages or Samsung Messages) after they grant notification access.
 *
 * Every notification from any other app is ignored immediately. From the allowed apps, only
 * conversations whose title is a bank sender id are parsed. Nothing is stored or logged.
 */
class MessagesNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in ALLOWED_PACKAGES) return
        val c = applicationContext.container
        if (!c.settings.current.notificationDetection) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        if (BankSmsParser.bankFor(title) == null) return
        val text = latestMessage(sbn.notification)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: return
        val at = sbn.postTime
        c.scope.launch { c.detection.process(title, text, at, DetectionProcessor.Channel.NOTIFICATION) }
    }

    private fun latestMessage(n: Notification): String? {
        val msgs = if (Build.VERSION.SDK_INT >= 33) {
            n.extras.getParcelableArray(Notification.EXTRA_MESSAGES, android.os.Parcelable::class.java)
        } else {
            @Suppress("DEPRECATION") n.extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        } ?: return null
        val last = msgs.lastOrNull() as? android.os.Bundle ?: return null
        return last.getCharSequence("text")?.toString()
    }

    companion object {
        val ALLOWED_PACKAGES = setOf("com.google.android.apps.messaging", "com.samsung.android.messaging")
    }
}
