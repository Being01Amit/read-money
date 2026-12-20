package me.amitportfolio.readmoney.alerts

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.amitportfolio.readmoney.ReadMoneyApp
import me.amitportfolio.readmoney.core.Channel
import me.amitportfolio.readmoney.core.Senders
import me.amitportfolio.readmoney.data.Incoming

/**
 * Android shows this service every notification. Only those from known payment, bank, message and email apps are looked
 * at, and they are handed on to be checked again before anything is stored. Nothing about any notification is logged.
 */
class AlertListener : NotificationListenerService() {
    private val app get() = application as ReadMoneyApp

    override fun onListenerConnected() {
        connected = this
        connection.value = true
        app.alertsConnected(true)
        // Catches up on what arrived while the service was not running, as long as it is still on screen.
        catchUp()
    }

    override fun onListenerDisconnected() {
        lost()
        requestRebind(component(this))
    }

    override fun onDestroy() {
        if (connected === this) lost()
        super.onDestroy()
    }

    private fun lost() {
        if (connected == null) return
        connected = null
        connection.value = false
        app.alertsConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun catchUp() {
        runCatching { activeNotifications.orEmpty().sortedBy { it.postTime } }.getOrDefault(
            emptyList()
        ).forEach(::handle)
    }

    private fun handle(sbn: StatusBarNotification) {
        val channel = Senders.channel(sbn.packageName)
        // Any other app's notification is left unread.
        if (channel == Channel.OTHER || sbn.isOngoing || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        for (m in messages(sbn.notification)) {
            // Payment and bank apps may put the amount in the title, so it is read as part of the text.
            val titled = !channel.needsSender && m.sender.isNotBlank() && m.sender !in m.text
            app.receive(
                Incoming(
                    channel,
                    sbn.packageName,
                    if (channel.needsSender) m.sender else "",
                    if (titled) m.sender + "\n" + m.text else m.text,
                    sbn.key,
                    m.at,
                    sbn.postTime,
                    hidden = isHidden(m.text),
                ),
            )
        }
    }

    private class Message(val sender: String, val text: String, val at: Long?)

    private fun messages(n: Notification): List<Message> {
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        // Messaging apps can put several messages into one notification, each with its own time.
        val bundled =
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)?.messages.orEmpty()
                .mapNotNull { m ->
                    val text =
                        m.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    Message(m.person?.name?.toString()?.takeIf { it.isNotBlank() } ?: title,
                        text,
                        m.timestamp.takeIf { it > 0 })
                }
        if (bundled.isNotEmpty()) return bundled

        val short = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val long = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body =
            if (short.isNotBlank() && short !in long) listOf(short, long).filter { it.isNotBlank() }
                .joinToString("\n") else long.ifBlank { short }
        return if (title.isBlank() && body.isBlank()) emptyList() else listOf(
            Message(
                title,
                body.ifBlank { title },
                null
            )
        )
    }

    /** Android's own words in place of a text it hides, in the phone's language. */
    private val hiddenText: String? by lazy {
        val res = Resources.getSystem()
        val id = res.getIdentifier("redacted_notification_message", "string", "android")
        if (id == 0) null else res.getString(id)
    }

    private fun isHidden(text: String) =
        text.trim().equals(
            hiddenText,
            ignoreCase = true
        ) || text.contains("sensitive notification content hidden", ignoreCase = true)

    companion object {
        @Volatile
        private var connected: AlertListener? = null
        private val connection = MutableStateFlow(false)

        /** Access can be on while the phone has stopped the service, so this is known separately. */
        val isConnected: StateFlow<Boolean> = connection.asStateFlow()

        /** Android does not always tell when it drops the connection. Asking it for something shows whether it still listens. */
        fun check() {
            val service = connected ?: return
            if (runCatching { service.getActiveNotifications(emptyArray()) }.getOrNull() == null) service.lost()
        }

        /** Looks again at what is still on screen, for use after you allow an app or sender. */
        fun lookAgain() {
            connected?.catchUp()
        }

        fun component(context: Context) = ComponentName(context, AlertListener::class.java)

        /**
         * Asks Android to start a stopped service. Turning it off and on in one go makes Android look at it again, because
         * requestRebind does nothing unless the app itself had asked to be disconnected. Never leave it off in between:
         * Android then forgets the service until you grant access again.
         */
        fun reconnect(context: Context) {
            for (state in listOf(
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            )) {
                context.packageManager.setComponentEnabledSetting(
                    component(context),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
