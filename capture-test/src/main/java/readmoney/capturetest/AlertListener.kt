package readmoney.capturetest

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Receives every notification, and keeps only those from apps and senders you approved. */
class AlertListener : NotificationListenerService() {
    // One thread, so alerts are handled in order and never on the main thread.
    private val worker = Executors.newSingleThreadExecutor()
    private val store by lazy { Store.get(this) }

    override fun onListenerConnected() {
        connected = this
        connection.value = true
        val current = runCatching { activeNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        run { store.addEvent("Connected") }
        current.forEach { handle(it, caughtUp = true) }
    }

    override fun onListenerDisconnected() {
        connected = null
        connection.value = false
        run { store.addEvent("Disconnected") }
        requestRebind(ComponentName(this, AlertListener::class.java))
    }

    override fun onDestroy() {
        if (connected === this) {
            connected = null
            connection.value = false
        }
        worker.shutdown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, caughtUp = false)

    /** Looks again at what is still showing, for use after you approve an app or sender. */
    private fun rescan() = runCatching { activeNotifications.orEmpty().forEach { handle(it, caughtUp = true) } }

    private fun handle(sbn: StatusBarNotification, caughtUp: Boolean) = run { process(sbn, caughtUp) }

    private fun process(sbn: StatusBarNotification, caughtUp: Boolean) {
        val pkg = sbn.packageName
        val n = sbn.notification
        if (pkg == packageName || sbn.isOngoing || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        store.sawApp(pkg)
        if (store.apps()[pkg] != true) return

        for (m in messages(n)) {
            if (isHidden(m.text)) {
                // The sender may be hidden as well, so this comes before the sender check. No text is stored.
                store.addAlert(pkg, "", m.text, sbn.key, m.at, sbn.postTime, Reading(Outcome.HIDDEN), caughtUp)
            } else if (store.senderAllowed(pkg, m.sender)) {
                // Payment and bank apps may put the amount in the title, so it is read as part of the text.
                val titled = !Senders.needsSenderApproval(pkg) && m.sender.isNotBlank() && m.sender !in m.text
                val text = if (titled) m.sender + "\n" + m.text else m.text
                store.addAlert(pkg, if (titled) "" else m.sender, text, sbn.key, m.at, sbn.postTime, AlertReader.read(text), caughtUp)
            }
        }
    }

    private data class Message(val sender: String, val text: String, val at: Long?)

    private fun messages(n: Notification): List<Message> {
        val extras: Bundle = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()

        // Messaging apps can bundle several messages into one notification, each with its own time.
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val bundled = style?.messages.orEmpty().mapNotNull { m ->
            val text = m.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Message(m.person?.name?.toString()?.takeIf { it.isNotBlank() } ?: title, text, m.timestamp.takeIf { it > 0 })
        }
        if (bundled.isNotEmpty()) return bundled

        val short = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val long = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = if (short.isNotBlank() && short !in long) listOf(short, long).filter { it.isNotBlank() }.joinToString("\n") else long.ifBlank { short }
        return if (title.isBlank() && body.isBlank()) emptyList() else listOf(Message(title, if (body.isBlank()) title else body, null))
    }

    private val hiddenText: String? by lazy {
        val res = Resources.getSystem()
        val id = res.getIdentifier("redacted_notification_message", "string", "android")
        if (id == 0) null else res.getString(id)
    }

    private fun isHidden(text: String) =
        text.trim().equals(hiddenText, ignoreCase = true) || text.contains("sensitive notification content hidden", ignoreCase = true)

    private fun run(block: () -> Unit) {
        runCatching {
            worker.execute {
                // Log the kind of failure only. Messages can contain alert text.
                runCatching(block).onFailure { Log.w("CaptureTest", "Could not process: ${it.javaClass.simpleName}") }
            }
        }
    }

    companion object {
        @Volatile private var connected: AlertListener? = null
        private val connection = MutableStateFlow(false)

        /** Access can be on while the phone has stopped the listener, so this is tracked separately. */
        val isConnected: StateFlow<Boolean> = connection.asStateFlow()
        fun rescan() { connected?.rescan() }
        fun component(context: Context) = ComponentName(context, AlertListener::class.java)

        /**
         * Asks Android to start a stopped listener. Turning the service off and on is needed because
         * requestRebind does nothing unless the app itself had asked to be disconnected.
         */
        fun reconnect(context: Context) {
            val service = component(context)
            for (state in listOf(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)) {
                context.packageManager.setComponentEnabledSetting(service, state, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
